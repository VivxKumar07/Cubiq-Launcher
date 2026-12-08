/*
 * Cubiq Launcher
 * News Screen: Official Mojang Minecraft News & Cubiq GitHub Releases / Announcements
 */

package com.movtery.zalithlauncher.ui.screens.content.minecraft

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.versioninfo.CubiqGitHubManager
import com.movtery.zalithlauncher.game.versioninfo.CubiqReleaseItem
import com.movtery.zalithlauncher.game.versioninfo.MinecraftOfficialContentManager
import com.movtery.zalithlauncher.game.versioninfo.OfficialNewsItem
import com.movtery.zalithlauncher.ui.components.MinecraftButton
import com.movtery.zalithlauncher.ui.components.MinecraftButtonStyle
import com.movtery.zalithlauncher.ui.components.verticalScrollWithBar
import com.movtery.zalithlauncher.ui.theme.CubiqCustomizationManager
import com.movtery.zalithlauncher.ui.theme.MinecraftFontFamily

@Composable
fun MinecraftNewsScreen(
    onOpenLink: (String) -> Unit,
    onBackClick: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Minecraft News, 1: Cubiq News

    val liveNews by MinecraftOfficialContentManager.news.collectAsStateWithLifecycle()
    val cubiqReleases by CubiqGitHubManager.releases.collectAsStateWithLifecycle()
    val isGitHubLoading by CubiqGitHubManager.isLoading.collectAsStateWithLifecycle()

    val fallbackNews = remember {
        listOf(
            OfficialNewsItem(
                title = "Minecraft Java Edition Updates & Features",
                category = "MINECRAFT JAVA EDITION",
                imageUrl = "https://launchercontent.mojang.com/v2/images/1-21-patchnotes.jpg",
                readMoreUrl = "https://www.minecraft.net/en-us/article"
            ),
            OfficialNewsItem(
                title = "Security Vulnerability Advisory in Java Edition",
                category = "SECURITY ADVISORY",
                imageUrl = "",
                readMoreUrl = "https://www.minecraft.net/en-us/article/important-message--security-vulnerability-java-edition"
            ),
            OfficialNewsItem(
                title = "Tricky Trials Drop: Discover Trial Chambers and the Mace",
                category = "GAME UPDATE",
                imageUrl = "",
                readMoreUrl = "https://www.minecraft.net/en-us/article/minecraft-java-edition-1-21"
            )
        )
    }

    val displayNews = if (liveNews.isNotEmpty()) liveNews else fallbackNews
    val gridState = rememberLazyGridState()
    val customColors = CubiqCustomizationManager.state.resolveColors()
    val accent = customColors.accent
    var selectedReleaseForDetail by remember { mutableStateOf<CubiqReleaseItem?>(null) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1) {
            CubiqGitHubManager.fetchReleases(force = true)
        }
    }

    selectedReleaseForDetail?.let { rel ->
        AlertDialog(
            onDismissRequest = { selectedReleaseForDetail = null },
            containerColor = Color(0xFF1A1A1D),
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = rel.tagName.uppercase(),
                        color = accent,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                    Text(
                        text = rel.title,
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .verticalScrollWithBar(rememberScrollState())
                ) {
                    Text(
                        text = rel.body.ifBlank { "No changelog provided." },
                        color = Color(0xFFE0E0E0),
                        fontFamily = MinecraftFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val url = rel.htmlUrl.ifBlank { "https://github.com/VivxKumar07/Cubiq-Launcher/releases" }
                    selectedReleaseForDetail = null
                    onOpenLink(url)
                }) {
                    Text("OPEN ON GITHUB", color = accent, fontFamily = MinecraftFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedReleaseForDetail = null }) {
                    Text("CLOSE", color = Color(0xFFAAAAAA), fontFamily = MinecraftFontFamily)
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF141414))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Top Tabs: [ MINECRAFT NEWS ] | [ CUBIQ NEWS ]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Minecraft News Tab Button
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selectedTab == 0) accent.copy(alpha = 0.24f) else Color(0xFF222428))
                        .border(
                            BorderStroke(1.dp, if (selectedTab == 0) accent else Color(0xFF3A3A3E)),
                            RoundedCornerShape(3.dp)
                        )
                        .clickable {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            selectedTab = 0
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "MINECRAFT NEWS",
                        color = if (selectedTab == 0) Color.White else Color(0xFFAAAAAA),
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                // Cubiq News Tab Button
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (selectedTab == 1) accent.copy(alpha = 0.24f) else Color(0xFF222428))
                        .border(
                            BorderStroke(1.dp, if (selectedTab == 1) accent else Color(0xFF3A3A3E)),
                            RoundedCornerShape(3.dp)
                        )
                        .clickable {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            selectedTab = 1
                            CubiqGitHubManager.fetchReleases(force = true)
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "CUBIQ NEWS & UPDATES",
                            color = if (selectedTab == 1) Color.White else Color(0xFFAAAAAA),
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        if (CubiqGitHubManager.newUpdate.value != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                            )
                        }
                    }
                }

                if (selectedTab == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color(0xFF222428))
                            .border(BorderStroke(1.dp, Color(0xFF3A3A3E)), RoundedCornerShape(3.dp))
                            .clickable(enabled = !isGitHubLoading) {
                                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                                CubiqGitHubManager.fetchReleases(force = true)
                            }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isGitHubLoading) "SYNCING..." else "REFRESH",
                            color = accent,
                            fontFamily = MinecraftFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Lazy News Grid (composes only visible cards instead of everything at once)
            LazyVerticalGrid(
                columns = GridCells.Fixed(if (isLandscape) 2 else 1),
                state = gridState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedTab == 0) {
                    items(displayNews, key = { "${it.title}:${it.readMoreUrl}" }) { item ->
                        NewsArticleCard(
                            news = item,
                            isLandscape = isLandscape,
                            onClick = { onOpenLink(item.readMoreUrl) }
                        )
                    }
                } else {
                    if (cubiqReleases.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isGitHubLoading) "Fetching announcements from GitHub..." else "No announcements found. Check back later!",
                                    color = Color(0xFF888888),
                                    fontFamily = MinecraftFontFamily,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    } else {
                        items(cubiqReleases, key = { it.tagName.ifBlank { it.title } }) { release ->
                            CubiqReleaseCard(
                                release = release,
                                accent = accent,
                                onReadMore = { selectedReleaseForDetail = release },
                                onClick = { onOpenLink(release.htmlUrl.ifBlank { "https://github.com/VivxKumar07/Cubiq-Launcher/releases" }) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsArticleCard(
    news: OfficialNewsItem,
    isLandscape: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1E1E20))
            .border(BorderStroke(1.dp, Color(0xFF333333)), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
    ) {
        val aspect = if (isLandscape) 16f / 8.5f else 16f / 9f
        if (news.imageUrl.isNotBlank()) {
            AsyncImage(
                model = news.imageUrl,
                contentDescription = news.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                contentScale = ContentScale.Crop
            )
        } else {
            Image(
                painter = painterResource(R.drawable.img_mc_news_cave),
                contentDescription = "News Banner",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Column(modifier = Modifier.fillMaxWidth().weight(1f, fill = false).padding(12.dp)) {
            val badgeAccent = CubiqCustomizationManager.state.resolveColors().accent
            // Category Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(badgeAccent.copy(alpha = 0.16f))
                    .border(BorderStroke(1.dp, badgeAccent.copy(alpha = 0.55f)), RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = news.category.uppercase(),
                    color = badgeAccent,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Title
            Text(
                text = news.title,
                color = Color.White,
                fontFamily = MinecraftFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.weight(1f))
            Spacer(modifier = Modifier.height(10.dp))

            // Read More Button
            MinecraftButton(
                onClick = onClick,
                style = MinecraftButtonStyle.GREEN,
                text = "READ ON MINECRAFT.NET",
                fontSize = 10.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
            )
        }
    }
}

@Composable
private fun CubiqReleaseCard(
    release: CubiqReleaseItem,
    accent: Color,
    onReadMore: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1E1E20))
            .border(BorderStroke(1.dp, Color(0xFF383838)), RoundedCornerShape(4.dp))
            .clickable {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onReadMore()
            }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Tag / Version Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(accent.copy(alpha = 0.18f))
                    .border(BorderStroke(1.dp, accent.copy(alpha = 0.6f)), RoundedCornerShape(2.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = release.tagName.uppercase(),
                    color = accent,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            }

            if (release.publishedAt.isNotBlank()) {
                Text(
                    text = release.publishedAt,
                    color = Color(0xFF888888),
                    fontFamily = MinecraftFontFamily,
                    fontSize = 10.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Title
        Text(
            text = release.title,
            color = Color.White,
            fontFamily = MinecraftFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.5.sp,
            lineHeight = 18.sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Changelog preview
        Text(
            text = release.body.ifBlank { "No changelog provided." },
            color = Color(0xFFCCCCCC),
            fontFamily = MinecraftFontFamily,
            fontSize = 10.5.sp,
            lineHeight = 15.sp,
            maxLines = 7,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(12.dp))

        // Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MinecraftButton(
                onClick = onReadMore,
                style = MinecraftButtonStyle.DARK,
                text = "READ FULL",
                fontSize = 10.sp,
                modifier = Modifier
                    .weight(0.9f)
                    .height(34.dp)
            )
            MinecraftButton(
                onClick = onClick,
                style = MinecraftButtonStyle.GREEN,
                text = "GITHUB / APK",
                fontSize = 10.sp,
                modifier = Modifier
                    .weight(1.1f)
                    .height(34.dp)
            )
        }
    }
}
