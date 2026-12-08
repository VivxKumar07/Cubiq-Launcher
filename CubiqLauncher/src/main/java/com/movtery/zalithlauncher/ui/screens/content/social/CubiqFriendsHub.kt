/*
 * Cubiq Launcher
 * Copyright (C) 2025-2026 MovTery, Cubiq Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.movtery.zalithlauncher.ui.screens.content.social

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.movtery.zalithlauncher.social.CubiqFriendsClient
import com.movtery.zalithlauncher.social.CubiqPartyInfo
import com.movtery.zalithlauncher.social.CubiqSessionStore
import com.movtery.zalithlauncher.social.CubiqSocialSession
import com.movtery.zalithlauncher.social.FriendsSnapshot
import com.movtery.zalithlauncher.ui.components.BackgroundCard
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily
import com.movtery.zalithlauncher.utils.copyText
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
fun CubiqAccountAuthDialog(
    onDismiss: () -> Unit,
    onSuccess: (CubiqSocialSession) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSignUp by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(min = 320.dp, max = 460.dp)
                .fillMaxWidth(0.88f),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF181A1E),
            border = BorderStroke(1.5.dp, Color(0xFF3E4652)),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = if (isSignUp) "CREATE CUBIQ ACCOUNT" else "CUBIQ ACCOUNT SIGN IN",
                            color = Color.White,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                        )
                        Text(
                            text = "Unlocks Unique ID, Friends, Party Invites & Presence",
                            color = Color(0xFF8BE28B),
                            fontSize = 11.sp,
                        )
                    }
                }

                // Mode Switch Tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MinecraftButton(
                        onClick = { isSignUp = false; errorMsg = null },
                        style = if (!isSignUp) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
                        text = "SIGN IN",
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f).height(34.dp),
                    )
                    MinecraftButton(
                        onClick = { isSignUp = true; errorMsg = null },
                        style = if (isSignUp) MinecraftButtonStyle.GREEN else MinecraftButtonStyle.STONE,
                        text = "SIGN UP",
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f).height(34.dp),
                    )
                }

                if (isSignUp) {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it; errorMsg = null },
                        label = { Text("Cubiq Username (3+ chars)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMsg = null },
                    label = { Text("Email Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = { Text("Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                errorMsg?.let { err ->
                    Text(
                        text = err,
                        color = Color(0xFFFF6E6A),
                        fontSize = 12.sp,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                ) {
                    MinecraftButton(
                        onClick = { if (!isLoading) onDismiss() },
                        style = MinecraftButtonStyle.STONE,
                        text = "CANCEL",
                        fontSize = 11.sp,
                        modifier = Modifier.height(38.dp).widthIn(min = 84.dp),
                    )
                    MinecraftButton(
                        onClick = {
                            if (isLoading) return@MinecraftButton
                            val trimmedEmail = email.trim()
                            val trimmedUser = username.trim()
                            if (isSignUp && trimmedUser.length < 3) {
                                errorMsg = "Cubiq Username must be at least 3 characters."
                                return@MinecraftButton
                            }
                            if (!trimmedEmail.contains("@") || !trimmedEmail.contains(".")) {
                                errorMsg = "Please enter a valid email address."
                                return@MinecraftButton
                            }
                            if (password.length < 6) {
                                errorMsg = "Password must be at least 6 characters."
                                return@MinecraftButton
                            }
                            isLoading = true
                            errorMsg = null
                            scope.launch {
                                val res = if (isSignUp) {
                                    CubiqFriendsClient.signUp(trimmedEmail, password, trimmedUser)
                                } else {
                                    CubiqFriendsClient.signIn(trimmedEmail, password)
                                }
                                isLoading = false
                                res.onSuccess { session ->
                                    Toast.makeText(
                                        context,
                                        "Signed in as ${session.username} (#${session.shortId()})",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    onSuccess(session)
                                }.onFailure { th ->
                                    errorMsg = th.message ?: "Authentication failed"
                                }
                            }
                        },
                        style = MinecraftButtonStyle.GREEN,
                        isLoading = isLoading,
                        text = if (isSignUp) "CREATE ACCOUNT" else "SIGN IN",
                        fontSize = 11.sp,
                        modifier = Modifier.height(38.dp).widthIn(min = 120.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CubiqFriendsHub(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by CubiqSessionStore.session.collectAsState()

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (session == null) {
            AuthCard(
                onSuccess = {
                    Toast.makeText(context, "Welcome, ${it.username} (#${it.shortId()})!", Toast.LENGTH_SHORT).show()
                },
                onError = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                },
            )
        } else {
            val activeSession = session!!
            var snapshot by remember { mutableStateOf(FriendsSnapshot()) }
            var isRefreshing by remember { mutableStateOf(false) }
            var friendQueryInput by remember { mutableStateOf("") }
            var shareCodeInput by remember { mutableStateOf("") }
            var activePartyCode by remember { mutableStateOf<String?>(null) }
            var joinPartyCodeInput by remember { mutableStateOf("") }
            var joinedPartyHost by remember { mutableStateOf<String?>(null) }

            fun refresh() {
                if (isRefreshing) return
                isRefreshing = true
                scope.launch {
                    CubiqFriendsClient.fetchFriendsSnapshot(activeSession)
                        .onSuccess { snapshot = it }
                        .onFailure { Toast.makeText(context, it.message ?: "Refresh failed", Toast.LENGTH_SHORT).show() }
                    isRefreshing = false
                }
            }

            LaunchedEffect(activeSession.userId) {
                CubiqFriendsClient.updatePresence(activeSession, status = "online")
                refresh()
            }

            // 1. Profile & Unique Cubiq ID Card
            BackgroundCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = activeSession.username,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1F3824),
                                    border = BorderStroke(1.dp, Color(0xFF40C463)),
                                    modifier = Modifier.clickable {
                                        copyText("Cubiq Unique ID", activeSession.shortId(), context)
                                        Toast.makeText(context, "Copied Unique ID: #${activeSession.shortId()}", Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Text(
                                        text = "ID: #${activeSession.shortId()}",
                                        color = Color(0xFF7BFF8A),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = "Online • ${activeSession.email}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF40C463),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                copyText("Full Cubiq ID", activeSession.userId, context)
                                Toast.makeText(context, "Full UUID copied!", Toast.LENGTH_SHORT).show()
                            }) {
                                Text("Copy ID")
                            }
                            OutlinedButton(onClick = { refresh() }, enabled = !isRefreshing) {
                                Text(if (isRefreshing) "..." else "Refresh")
                            }
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        CubiqFriendsClient.updatePresence(activeSession, status = "offline")
                                        CubiqSessionStore.save(null)
                                    }
                                },
                            ) {
                                Text("Sign Out")
                            }
                        }
                    }
                }
            }

            // 2. Party & Squad Lobby Card
            BackgroundCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Party & Multiplayer Squad",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val partyDesc = when {
                                activePartyCode != null -> "Hosting Party #$activePartyCode — invite friends below!"
                                joinedPartyHost != null -> "Joined $joinedPartyHost"
                                else -> "Create a Party room or enter a Party Code / Server IP to play together"
                            }
                            Text(
                                text = partyDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (activePartyCode != null || joinedPartyHost != null) Color(0xFF7BFF8A) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (activePartyCode == null) {
                            MinecraftButton(
                                onClick = {
                                    val code = "CUBIQ-${(1000 + Random.nextInt(9000))}"
                                    activePartyCode = code
                                    joinedPartyHost = null
                                    val encoded = CubiqPartyInfo(code, activeSession.username, "Lobby").encode()
                                    scope.launch {
                                        CubiqFriendsClient.updatePresence(
                                            session = activeSession,
                                            status = "playing",
                                            playingVersion = encoded,
                                            terracottaCode = shareCodeInput.trim().takeIf { it.isNotEmpty() },
                                        ).onSuccess {
                                            copyText("Cubiq Party Code", code, context)
                                            Toast.makeText(context, "Party $code created & copied!", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                style = MinecraftButtonStyle.GREEN,
                                text = "CREATE PARTY",
                                fontSize = 10.sp,
                                modifier = Modifier.height(34.dp).widthIn(min = 112.dp),
                            )
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = {
                                    copyText("Party Code", activePartyCode!!, context)
                                    Toast.makeText(context, "Copied $activePartyCode", Toast.LENGTH_SHORT).show()
                                }) {
                                    Text("Copy ${activePartyCode}")
                                }
                                TextButton(onClick = {
                                    activePartyCode = null
                                    scope.launch {
                                        CubiqFriendsClient.updatePresence(activeSession, status = "online")
                                    }
                                }) {
                                    Text("Leave")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = shareCodeInput,
                            onValueChange = { shareCodeInput = it },
                            label = { Text("Share Terracotta P2P / Server Address") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val partyMeta = activePartyCode?.let {
                                    CubiqPartyInfo(it, activeSession.username, "Playing").encode()
                                }
                                scope.launch {
                                    CubiqFriendsClient.updatePresence(
                                        session = activeSession,
                                        status = if (shareCodeInput.isNotBlank() || activePartyCode != null) "playing" else "online",
                                        playingVersion = partyMeta,
                                        terracottaCode = shareCodeInput.trim().takeIf { it.isNotEmpty() },
                                    ).onSuccess {
                                        Toast.makeText(
                                            context,
                                            if (shareCodeInput.isNotBlank()) "Updated invite code!" else "Cleared invite code",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            },
                        ) {
                            Text("Share")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = joinPartyCodeInput,
                            onValueChange = { joinPartyCodeInput = it },
                            label = { Text("Enter Friend's Party Code (e.g. CUBIQ-1234)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val code = joinPartyCodeInput.trim()
                                if (code.isNotEmpty()) {
                                    scope.launch {
                                        CubiqFriendsClient.lookupPartyByCode(activeSession, code)
                                            .onSuccess { host ->
                                                if (host == null) {
                                                    Toast.makeText(context, "No active party found for '$code'", Toast.LENGTH_SHORT).show()
                                                } else {
                                                    joinedPartyHost = "${host.username}'s Party ($code)"
                                                    val pCode = host.terracottaCode
                                                    if (!pCode.isNullOrBlank()) {
                                                        copyText("Party Join Code", pCode, context)
                                                        Toast.makeText(context, "Joined ${host.username}'s Party! Server/P2P code copied.", Toast.LENGTH_LONG).show()
                                                    } else {
                                                        Toast.makeText(context, "Joined ${host.username}'s Party!", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            }
                                            .onFailure {
                                                Toast.makeText(context, it.message ?: "Lookup failed", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                }
                            },
                        ) {
                            Text("Join Party")
                        }
                    }
                }
            }

            // 3. Add Friend by Unique ID or Username Card
            BackgroundCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = friendQueryInput,
                        onValueChange = { friendQueryInput = it },
                        label = { Text("Add Friend by Unique ID (#...) or Username") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = {
                            val target = friendQueryInput.trim()
                            if (target.isNotEmpty()) {
                                scope.launch {
                                    CubiqFriendsClient.sendFriendRequest(activeSession, target)
                                        .onSuccess { resolvedName ->
                                            friendQueryInput = ""
                                            Toast.makeText(context, "Friend request sent to $resolvedName!", Toast.LENGTH_SHORT).show()
                                            refresh()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, it.message ?: "Failed", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            }
                        },
                    ) {
                        Text("Add")
                    }
                }
            }

            // 4. Incoming Requests
            if (snapshot.incomingRequests.isNotEmpty()) {
                BackgroundCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Friend Requests (${snapshot.incomingRequests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        snapshot.incomingRequests.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${req.otherUser.username} (#${req.otherUser.shortId()})", style = MaterialTheme.typography.bodyMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                CubiqFriendsClient.acceptFriendRequest(activeSession, req.friendshipId)
                                                    .onSuccess { refresh() }
                                            }
                                        },
                                    ) { Text("Accept") }
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                CubiqFriendsClient.removeFriendship(activeSession, req.friendshipId)
                                                    .onSuccess { refresh() }
                                            }
                                        },
                                    ) { Text("Decline") }
                                }
                            }
                        }
                    }
                }
            }

            // 4b. Outgoing Pending Requests
            if (snapshot.outgoingRequests.isNotEmpty()) {
                BackgroundCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.extraLarge,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Sent Requests (${snapshot.outgoingRequests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        snapshot.outgoingRequests.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${req.otherUser.username} (#${req.otherUser.shortId()}) • Pending", style = MaterialTheme.typography.bodySmall)
                                OutlinedButton(
                                    onClick = {
                                        scope.launch {
                                            CubiqFriendsClient.removeFriendship(activeSession, req.friendshipId)
                                                .onSuccess { refresh() }
                                        }
                                    },
                                ) { Text("Cancel") }
                            }
                        }
                    }
                }
            }

            // 5. Friends List
            BackgroundCard(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Friends (${snapshot.friends.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (snapshot.friends.isEmpty()) {
                        Text(
                            text = "No friends yet. Share your ID (#${activeSession.shortId()}) or add someone above!",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    } else {
                        snapshot.friends.forEach { friend ->
                            val friendParty = friend.partyInfo()
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF1F2024),
                                border = BorderStroke(1.dp, Color(0xFF34363D)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        val dotColor = when {
                                            friendParty != null -> Color(0xFFF5C93B)
                                            friend.status == "playing" -> Color(0xFF40C463)
                                            friend.status == "online" -> Color(0xFF38BDF8)
                                            else -> Color(0xFF71717A)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(dotColor),
                                        )
                                        Column {
                                            Text(
                                                text = "${friend.username}  #${friend.shortId()}",
                                                color = Color.White,
                                                fontFamily = MinecraftFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                            )
                                            val subtitle = when {
                                                friendParty != null -> "In Party #${friendParty.partyCode}"
                                                friend.status == "playing" && !friend.playingVersion.isNullOrBlank() ->
                                                    "Playing ${friend.playingVersion}"
                                                friend.status == "playing" -> "In Game"
                                                friend.status == "online" -> "Online"
                                                else -> "Offline"
                                            }
                                            Text(
                                                text = subtitle,
                                                color = if (friendParty != null) Color(0xFFF5C93B) else Color(0xFFA1A1AA),
                                                fontSize = 11.sp,
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (activePartyCode != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    copyText("Cubiq Party Invite", activePartyCode!!, context)
                                                    Toast.makeText(
                                                        context,
                                                        "Copied Party Invite ($activePartyCode) for ${friend.username}!",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                            ) {
                                                Text("Invite", fontSize = 11.sp)
                                            }
                                        }
                                        if (friendParty != null) {
                                            MinecraftButton(
                                                onClick = {
                                                    joinedPartyHost = "${friend.username}'s Party (${friendParty.partyCode})"
                                                    friend.terracottaCode?.let { copyText("Terracotta Code", it, context) }
                                                    Toast.makeText(
                                                        context,
                                                        if (!friend.terracottaCode.isNullOrBlank()) {
                                                            "Joined ${friend.username}'s party & copied join code!"
                                                        } else {
                                                            "Joined ${friend.username}'s party (${friendParty.partyCode})!"
                                                        },
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                style = MinecraftButtonStyle.GREEN,
                                                text = "JOIN PARTY",
                                                fontSize = 10.sp,
                                                modifier = Modifier
                                                    .width(96.dp)
                                                    .height(32.dp),
                                            )
                                        } else if (!friend.terracottaCode.isNullOrBlank()) {
                                            MinecraftButton(
                                                onClick = {
                                                    copyText("Terracotta Code", friend.terracottaCode, context)
                                                    Toast.makeText(
                                                        context,
                                                        "Copied ${friend.username}'s P2P invite code!",
                                                        Toast.LENGTH_SHORT,
                                                    ).show()
                                                },
                                                style = MinecraftButtonStyle.GREEN,
                                                text = "COPY P2P",
                                                fontSize = 10.sp,
                                                modifier = Modifier
                                                    .width(88.dp)
                                                    .height(32.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthCard(
    onSuccess: (CubiqSocialSession) -> Unit,
    onError: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var isSignUp by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    BackgroundCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = if (isSignUp) "Create Your Cubiq ID" else "Sign In to Cubiq Friends",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Get your Unique Cubiq ID, add friends, create parties, and share Terracotta P2P or server invites.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (isSignUp) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Cubiq Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password (6+ chars)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { isSignUp = !isSignUp }) {
                    Text(if (isSignUp) "Already have a Cubiq ID? Sign In" else "New here? Create Cubiq ID")
                }
                Button(
                    enabled = !isLoading,
                    onClick = {
                        isLoading = true
                        scope.launch {
                            val res = if (isSignUp) {
                                CubiqFriendsClient.signUp(email, password, username)
                            } else {
                                CubiqFriendsClient.signIn(email, password)
                            }
                            isLoading = false
                            res.onSuccess(onSuccess).onFailure {
                                onError(it.message ?: "Authentication failed")
                            }
                        }
                    },
                ) {
                    Text(if (isLoading) "Please wait..." else if (isSignUp) "Create Account" else "Sign In")
                }
            }
        }
    }
}
