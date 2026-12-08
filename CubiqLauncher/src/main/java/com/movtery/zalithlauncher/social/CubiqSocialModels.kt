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

import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.GSON
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

object SupabaseConfig {
    const val PROJECT_URL = "https://ignhgkpxkynthlqbsrso.supabase.co"
    const val PUBLISHABLE_KEY = "sb_publishable_HOxDvdjB9vn7LH6fc4esng_eeFSh5l4"
}

data class CubiqSocialSession(
    val userId: String,
    val email: String,
    val username: String,
    val accessToken: String,
    val refreshToken: String
) {
    fun shortId(): String = userId.replace("-", "").take(8).uppercase()

    fun toJson(): String = GSON.toJson(this)

    companion object {
        fun fromJson(raw: String): CubiqSocialSession? {
            if (raw.isBlank()) return null
            return runCatching {
                val parsed = GSON.fromJson(raw, CubiqSocialSession::class.java) ?: return null
                if (parsed.userId.isBlank() || parsed.accessToken.isBlank()) null else parsed
            }.getOrNull()
        }
    }
}

data class FriendProfile(
    val id: String,
    val username: String,
    val status: String,
    val playingVersion: String?,
    val terracottaCode: String?
) {
    fun shortId(): String = id.replace("-", "").take(8).uppercase()
    fun partyInfo(): CubiqPartyInfo? = CubiqPartyInfo.parse(playingVersion)
}

data class CubiqPartyInfo(
    val partyCode: String,
    val hostName: String,
    val gameVersion: String
) {
    fun encode(): String = "PARTY:$partyCode|$hostName|$gameVersion"

    companion object {
        fun parse(raw: String?): CubiqPartyInfo? {
            if (raw.isNullOrBlank() || !raw.startsWith("PARTY:")) return null
            val parts = raw.removePrefix("PARTY:").split("|")
            if (parts.isEmpty() || parts[0].isBlank()) return null
            return CubiqPartyInfo(
                partyCode = parts[0],
                hostName = parts.getOrElse(1) { "Host" },
                gameVersion = parts.getOrElse(2) { "Lobby" }
            )
        }
    }
}

data class FriendRequestItem(
    val friendshipId: String,
    val otherUser: FriendProfile,
    val isIncoming: Boolean
)

data class FriendsSnapshot(
    val friends: List<FriendProfile> = emptyList(),
    val incomingRequests: List<FriendRequestItem> = emptyList(),
    val outgoingRequests: List<FriendRequestItem> = emptyList()
)

object CubiqSessionStore {
    private val _session = MutableStateFlow(
        runCatching { CubiqSocialSession.fromJson(AllSettings.cubiqSocialSessionJson.getValue()) }.getOrNull()
    )
    val session = _session.asStateFlow()

    fun save(session: CubiqSocialSession?) {
        _session.value = session
        AllSettings.cubiqSocialSessionJson.save(session?.toJson().orEmpty())
        if (session != null) {
            CubiqCloudSync.ensureLinkedRoomAccount(session, selectIfUnsetOrCubiq = true)
        }
    }
}
