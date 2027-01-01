/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.social

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Lightweight Supabase Auth + PostgREST client for Cubiq Account & Friends Ecosystem.
 */
object CubiqFriendsClient {

    suspend fun signUp(
        email: String,
        password: String,
        username: String
    ): Result<CubiqSocialSession> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUser = username.trim()
            require(cleanUser.length >= 3) { "Username must be at least 3 characters." }
            require(password.length >= 6) { "Password must be at least 6 characters." }

            val body = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
                put("data", JSONObject().apply { put("username", cleanUser) })
            }
            val res = request(
                method = "POST",
                path = "/auth/v1/signup",
                body = body.toString(),
                bearerToken = null
            )
            val json = JSONObject(res)
            val accessToken = json.optString("access_token", "")
            val refreshToken = json.optString("refresh_token", "")
            val userObj = json.optJSONObject("user")
            val userId = userObj?.optString("id", "").orEmpty()

            if (accessToken.isBlank() || userId.isBlank()) {
                error("Account created! Please check your email to confirm, or disable 'Confirm email' in Supabase Auth settings.")
            }

            // Create profile row
            val profileBody = JSONObject().apply {
                put("id", userId)
                put("username", cleanUser)
                put("status", "online")
            }
            request(
                method = "POST",
                path = "/rest/v1/profiles",
                body = profileBody.toString(),
                bearerToken = accessToken,
                extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates")
            )

            val session = CubiqSocialSession(
                userId = userId,
                email = email.trim(),
                username = cleanUser,
                accessToken = accessToken,
                refreshToken = refreshToken
            )
            CubiqSessionStore.save(session)
            CubiqCloudSync.appContext?.let { CubiqCloudSync.pullAndApply(it, force = true) }
            session
        }
    }

    suspend fun signIn(
        email: String,
        password: String
    ): Result<CubiqSocialSession> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("email", email.trim())
                put("password", password)
            }
            val res = request(
                method = "POST",
                path = "/auth/v1/token?grant_type=password",
                body = body.toString(),
                bearerToken = null
            )
            val json = JSONObject(res)
            val accessToken = json.getString("access_token")
            val refreshToken = json.optString("refresh_token", "")
            val userObj = json.getJSONObject("user")
            val userId = userObj.getString("id")
            val metaUsername = userObj.optJSONObject("user_metadata")?.optString("username").orEmpty()

            val profilesRaw = request(
                method = "GET",
                path = "/rest/v1/profiles?id=eq.${encode(userId)}&select=*",
                bearerToken = accessToken
            )
            val profilesArr = JSONArray(profilesRaw)
            val username = if (profilesArr.length() > 0) {
                profilesArr.getJSONObject(0).optString("username", metaUsername.ifBlank { "Player" })
            } else {
                val fallback = metaUsername.ifBlank { email.substringBefore("@") }
                val profileBody = JSONObject().apply {
                    put("id", userId)
                    put("username", fallback)
                    put("status", "online")
                }
                request(
                    method = "POST",
                    path = "/rest/v1/profiles",
                    body = profileBody.toString(),
                    bearerToken = accessToken
                )
                fallback
            }

            val session = CubiqSocialSession(
                userId = userId,
                email = email.trim(),
                username = username,
                accessToken = accessToken,
                refreshToken = refreshToken
            )
            CubiqSessionStore.save(session)
            updatePresence(session, status = "online", playingVersion = null, terracottaCode = null)
            CubiqCloudSync.appContext?.let { CubiqCloudSync.pullAndApply(it, force = true) }
            session
        }
    }

    @Volatile
    private var useAuthMetadataSyncFallback = false

    private class SupabaseHttpException(val statusCode: Int, message: String) : IllegalStateException(message)

    private fun isMissingSyncColumnError(e: Throwable): Boolean {
        val msg = e.message.orEmpty()
        return msg.contains("cubiq_sync", ignoreCase = true) &&
            (msg.contains("does not exist", ignoreCase = true) ||
                msg.contains("could not find", ignoreCase = true) ||
                msg.contains("schema cache", ignoreCase = true))
    }

    suspend fun pushCloudSync(
        session: CubiqSocialSession,
        syncPayload: JSONObject
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val activeSession = ensureFreshSession(session)
            if (!useAuthMetadataSyncFallback) {
                try {
                    val body = JSONObject().apply {
                        put("cubiq_sync", syncPayload)
                    }
                    requestWithRefresh(
                        session = activeSession,
                        method = "PATCH",
                        path = "/rest/v1/profiles?id=eq.${encode(activeSession.userId)}",
                        body = body.toString()
                    )
                    return@runCatching
                } catch (e: Throwable) {
                    if (isMissingSyncColumnError(e)) {
                        useAuthMetadataSyncFallback = true
                    } else {
                        throw e
                    }
                }
            }
            val body = JSONObject().apply {
                put("data", JSONObject().apply {
                    put("cubiq_sync", syncPayload)
                })
            }
            requestWithRefresh(
                session = activeSession,
                method = "PUT",
                path = "/auth/v1/user",
                body = body.toString()
            )
            Unit
        }
    }

    suspend fun pullCloudSync(
        session: CubiqSocialSession
    ): Result<JSONObject?> = withContext(Dispatchers.IO) {
        runCatching {
            val activeSession = ensureFreshSession(session)
            if (!useAuthMetadataSyncFallback) {
                try {
                    val res = requestWithRefresh(
                        session = activeSession,
                        method = "GET",
                        path = "/rest/v1/profiles?id=eq.${encode(activeSession.userId)}&select=cubiq_sync"
                    )
                    val arr = JSONArray(res)
                    return@runCatching if (arr.length() > 0) {
                        arr.getJSONObject(0).optJSONObject("cubiq_sync")
                    } else {
                        null
                    }
                } catch (e: Throwable) {
                    if (isMissingSyncColumnError(e)) {
                        useAuthMetadataSyncFallback = true
                    } else {
                        throw e
                    }
                }
            }
            val res = requestWithRefresh(
                session = activeSession,
                method = "GET",
                path = "/auth/v1/user"
            )
            val root = JSONObject(res)
            root.optJSONObject("user_metadata")?.optJSONObject("cubiq_sync")
        }
    }

    private fun ensureFreshSession(session: CubiqSocialSession): CubiqSocialSession {
        return CubiqSessionStore.session.value?.takeIf { it.userId == session.userId } ?: session
    }

    private fun refreshSession(session: CubiqSocialSession): CubiqSocialSession? {
        if (session.refreshToken.isBlank()) return null
        return runCatching {
            val body = JSONObject().apply {
                put("refresh_token", session.refreshToken)
            }
            val res = request(
                method = "POST",
                path = "/auth/v1/token?grant_type=refresh_token",
                body = body.toString(),
                bearerToken = null
            )
            val json = JSONObject(res)
            val newAccess = json.optString("access_token", "")
            if (newAccess.isBlank()) return null
            val newRefresh = json.optString("refresh_token", session.refreshToken).ifBlank { session.refreshToken }
            val updated = session.copy(accessToken = newAccess, refreshToken = newRefresh)
            CubiqSessionStore.save(updated)
            updated
        }.getOrNull()
    }

    private fun requestWithRefresh(
        session: CubiqSocialSession,
        method: String,
        path: String,
        body: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        return try {
            request(method = method, path = path, body = body, bearerToken = session.accessToken, extraHeaders = extraHeaders)
        } catch (e: SupabaseHttpException) {
            if (e.statusCode != 401) throw e
            val refreshed = refreshSession(session) ?: throw e
            request(method = method, path = path, body = body, bearerToken = refreshed.accessToken, extraHeaders = extraHeaders)
        }
    }

    suspend fun updatePresence(
        session: CubiqSocialSession,
        status: String,
        playingVersion: String? = null,
        terracottaCode: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("status", status)
                if (playingVersion != null) put("playing_version", playingVersion) else put("playing_version", JSONObject.NULL)
                if (!terracottaCode.isNullOrBlank()) put("terracotta_code", terracottaCode) else put("terracotta_code", JSONObject.NULL)
            }
            request(
                method = "PATCH",
                path = "/rest/v1/profiles?id=eq.${encode(session.userId)}",
                body = body.toString(),
                bearerToken = session.accessToken
            )
            Unit
        }
    }

    suspend fun sendFriendRequest(
        session: CubiqSocialSession,
        targetQuery: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = targetQuery.trim().removePrefix("#").removePrefix("@")
            require(clean.isNotEmpty()) { "Enter a friend's Unique ID or Cubiq username." }
            require(!clean.equals(session.username, ignoreCase = true) &&
                !clean.equals(session.userId, ignoreCase = true) &&
                !clean.equals(session.shortId(), ignoreCase = true)
            ) { "You cannot add yourself." }

            var targetId: String? = null
            var targetName: String? = null

            // 1. Exact UUID match
            val uuidRegex = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
            if (uuidRegex.matches(clean)) {
                val raw = request(
                    method = "GET",
                    path = "/rest/v1/profiles?id=eq.${encode(clean.lowercase())}&select=id,username",
                    bearerToken = session.accessToken
                )
                val arr = JSONArray(raw)
                if (arr.length() > 0) {
                    targetId = arr.getJSONObject(0).getString("id")
                    targetName = arr.getJSONObject(0).optString("username", clean)
                }
            }

            // 2. Case-insensitive username lookup
            if (targetId == null) {
                val foundRaw = request(
                    method = "GET",
                    path = "/rest/v1/profiles?username=ilike.${encode(clean)}&select=id,username",
                    bearerToken = session.accessToken
                )
                val arr = JSONArray(foundRaw)
                if (arr.length() > 0) {
                    targetId = arr.getJSONObject(0).getString("id")
                    targetName = arr.getJSONObject(0).optString("username", clean)
                }
            }

            // 3. Short Unique ID prefix lookup (strictly hex, e.g. 8-char Cubiq ID)
            if (targetId == null && clean.length in 6..12 && clean.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }) {
                val normalized = clean.lowercase()
                val allRaw = request(
                    method = "GET",
                    path = "/rest/v1/profiles?select=id,username&limit=500",
                    bearerToken = session.accessToken
                )
                val allArr = JSONArray(allRaw)
                for (i in 0 until allArr.length()) {
                    val o = allArr.getJSONObject(i)
                    val uid = o.optString("id")
                    if (uid.replace("-", "").startsWith(normalized, ignoreCase = true)) {
                        targetId = uid
                        targetName = o.optString("username", uid.take(8))
                        break
                    }
                }
            }

            val resolvedId = targetId ?: error("No Cubiq player found for '$clean'.")
            if (resolvedId == session.userId) error("You cannot add yourself.")

            val body = JSONObject().apply {
                put("requester_id", session.userId)
                put("addressee_id", resolvedId)
                put("status", "pending")
            }
            request(
                method = "POST",
                path = "/rest/v1/friendships",
                body = body.toString(),
                bearerToken = session.accessToken
            )
            targetName ?: clean
        }
    }

    suspend fun lookupPartyByCode(
        session: CubiqSocialSession,
        partyCode: String
    ): Result<FriendProfile?> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = partyCode.trim().uppercase()
            require(clean.isNotEmpty()) { "Enter a Party Code." }
            val raw = request(
                method = "GET",
                path = "/rest/v1/profiles?playing_version=ilike.${encode("PARTY:$clean%")}&select=*",
                bearerToken = session.accessToken
            )
            val arr = JSONArray(raw)
            if (arr.length() == 0) return@runCatching null
            val p = arr.getJSONObject(0)
            FriendProfile(
                id = p.getString("id"),
                username = p.optString("username", "Player"),
                status = p.optString("status", "online"),
                playingVersion = p.optString("playing_version", "").takeIf { it.isNotBlank() && it != "null" },
                terracottaCode = p.optString("terracotta_code", "").takeIf { it.isNotBlank() && it != "null" }
            )
        }
    }

    suspend fun acceptFriendRequest(
        session: CubiqSocialSession,
        friendshipId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply { put("status", "accepted") }
            request(
                method = "PATCH",
                path = "/rest/v1/friendships?id=eq.${encode(friendshipId)}",
                body = body.toString(),
                bearerToken = session.accessToken
            )
            Unit
        }
    }

    suspend fun removeFriendship(
        session: CubiqSocialSession,
        friendshipId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            request(
                method = "DELETE",
                path = "/rest/v1/friendships?id=eq.${encode(friendshipId)}",
                bearerToken = session.accessToken
            )
            Unit
        }
    }

    suspend fun fetchFriendsSnapshot(
        session: CubiqSocialSession
    ): Result<FriendsSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val uid = session.userId
            val friendshipsRaw = request(
                method = "GET",
                path = "/rest/v1/friendships?or=(requester_id.eq.${encode(uid)},addressee_id.eq.${encode(uid)})&select=*",
                bearerToken = session.accessToken
            )
            val friendships = JSONArray(friendshipsRaw)
            if (friendships.length() == 0) {
                return@runCatching FriendsSnapshot()
            }

            val otherIds = linkedSetOf<String>()
            for (i in 0 until friendships.length()) {
                val f = friendships.getJSONObject(i)
                val req = f.getString("requester_id")
                val add = f.getString("addressee_id")
                otherIds.add(if (req == uid) add else req)
            }

            val inFilter = otherIds.joinToString(",") { encode(it) }
            val profilesRaw = request(
                method = "GET",
                path = "/rest/v1/profiles?id=in.($inFilter)&select=*",
                bearerToken = session.accessToken
            )
            val profilesArr = JSONArray(profilesRaw)
            val profileMap = mutableMapOf<String, FriendProfile>()
            for (i in 0 until profilesArr.length()) {
                val p = profilesArr.getJSONObject(i)
                val profile = FriendProfile(
                    id = p.getString("id"),
                    username = p.optString("username", "Player"),
                    status = p.optString("status", "offline"),
                    playingVersion = p.optString("playing_version", "").takeIf { it.isNotBlank() && it != "null" },
                    terracottaCode = p.optString("terracotta_code", "").takeIf { it.isNotBlank() && it != "null" }
                )
                profileMap[profile.id] = profile
            }

            val friends = mutableListOf<FriendProfile>()
            val incoming = mutableListOf<FriendRequestItem>()
            val outgoing = mutableListOf<FriendRequestItem>()

            for (i in 0 until friendships.length()) {
                val f = friendships.getJSONObject(i)
                val fId = f.getString("id")
                val req = f.getString("requester_id")
                val add = f.getString("addressee_id")
                val fStatus = f.optString("status", "pending")
                val otherId = if (req == uid) add else req
                val otherProfile = profileMap[otherId] ?: continue

                if (fStatus == "accepted") {
                    friends.add(otherProfile)
                } else if (add == uid) {
                    incoming.add(FriendRequestItem(fId, otherProfile, isIncoming = true))
                } else {
                    outgoing.add(FriendRequestItem(fId, otherProfile, isIncoming = false))
                }
            }

            FriendsSnapshot(
                friends = friends.sortedByDescending { it.status == "playing" },
                incomingRequests = incoming,
                outgoingRequests = outgoing
            )
        }
    }

    private fun request(
        method: String,
        path: String,
        body: String? = null,
        bearerToken: String? = null,
        extraHeaders: Map<String, String> = emptyMap()
    ): String {
        val url = URL("${SupabaseConfig.PROJECT_URL}$path")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("apikey", SupabaseConfig.PUBLISHABLE_KEY)
            setRequestProperty("Authorization", "Bearer ${bearerToken ?: SupabaseConfig.PUBLISHABLE_KEY}")
            setRequestProperty("Content-Type", "application/json")
            extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            if (body != null) {
                doOutput = true
                outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val msg = runCatching {
                val err = JSONObject(text)
                err.optString("msg").ifBlank {
                    err.optString("message").ifBlank {
                        err.optString("error_description").ifBlank { text }
                    }
                }
            }.getOrDefault(text)
            val finalMsg = when {
                code == 429 && msg.isBlank() -> "Too many requests. Please wait a moment and try again."
                msg.isBlank() -> "HTTP $code"
                else -> msg
            }
            throw SupabaseHttpException(code, finalMsg)
        }
        return text
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
}
