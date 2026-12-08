# Revert: sidebar rail redesign + Millida slide transition + lobby card text fix
# Round of 2026-12-08. Reverts ONLY this round's edits; leaves all earlier uncommitted work intact.
#
#   Dry run (checks every anchor is present, writes nothing):
#       powershell -ExecutionPolicy Bypass -File .cubiq-revert\revert-round3.ps1
#   Apply:
#       powershell -ExecutionPolicy Bypass -File .cubiq-revert\revert-round3.ps1 -Apply
#
# Exit code 0 = all anchors found (and written when -Apply).

param([switch]$Apply)

$ErrorActionPreference = 'Stop'
$root = (Get-Location).Path
$nl = "`n"

function RepoPath([string]$p) { Join-Path $root $p }

$ops = New-Object System.Collections.ArrayList

function AddOp($file, $from, $to, [switch]$All) {
    [void]$ops.Add([pscustomobject]@{ File = $file; From = $from; To = $to; All = [bool]$All })
}

$LAYOUT = 'CubiqLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/content/CubiqLandscapeLayout.kt'
$STAGE  = 'CubiqLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/content/CubiqLandscapeStageComponents.kt'
$NAV    = 'CubiqLauncher/src/main/java/com/movtery/zalithlauncher/ui/screens/_Navigation.kt'
$TAT    = 'CubiqLauncher/src/main/java/com/movtery/zalithlauncher/utils/animation/TransitionAnimationType.kt'
$STRS   = 'CubiqLauncher/src/main/res/values/strings.xml'

# ---- 1. sidebar width / padding -------------------------------------------------
AddOp $LAYOUT '        targetValue = if (customState.sidebarCollapsed) 62.dp else 198.dp,' '        targetValue = if (customState.sidebarCollapsed) 58.dp else 198.dp,'
AddOp $LAYOUT '                .padding(vertical = if (customState.sidebarCollapsed) 8.dp else 8.dp, horizontal = 8.dp),' '                .padding(vertical = if (customState.sidebarCollapsed) 6.dp else 8.dp, horizontal = if (customState.sidebarCollapsed) 5.dp else 8.dp),'

# ---- 2. imports ----------------------------------------------------------------
$importsNew = @'
import com.movtery.zalithlauncher.setting.AllSettings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
'@
$importsOld = @'
import com.movtery.zalithlauncher.setting.AllSettings
'@
AddOp $LAYOUT $importsNew $importsOld

# ---- 3. expand handle moved out of the header ----------------------------------
$chipOld = @'
            if (customState.sidebarCollapsed) {
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(15.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(customColors.accent.copy(alpha = 0.16f))
                        .border(BorderStroke(1.dp, customColors.accent.copy(alpha = 0.55f)), RoundedCornerShape(4.dp))
                        .clickable {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            CubiqCustomizationManager.update { it.copy(sidebarCollapsed = false) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(
                            if (customState.sidebarSide == SidebarSide.RIGHT) R.drawable.ic_arrow_left_rounded
                            else R.drawable.ic_arrow_right_rounded
                        ),
                        contentDescription = "Expand Sidebar",
                        tint = customColors.accentText,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            } else {
                Spacer(modifier = Modifier.height(6.dp))
            }
'@
AddOp $LAYOUT '            Spacer(modifier = Modifier.height(if (customState.sidebarCollapsed) 8.dp else 6.dp))' $chipOld

# ---- 4. nav list wrapper -------------------------------------------------------
$wrapNew = @'
            // Navigation rail — tiles shrink to fit so all 7 items stay visible on short screens
            val sidebarScrollState = rememberScrollState()
            val railAccentRight = customState.sidebarSide == SidebarSide.LEFT

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                val navCount = 7
                val railGap = 2.dp
                val railTile = ((maxHeight - railGap * (navCount - 1)) / navCount)
                    .coerceIn(26.dp, 44.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (customState.sidebarCollapsed) Modifier else Modifier.verticalScroll(sidebarScrollState)),
                    verticalArrangement = Arrangement.spacedBy(railGap, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
'@
$wrapOld = @'
            // Compact Navigation Items List — sized to fit all 7 options in one view cleanly without scrolling
            val sidebarScrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(if (customState.sidebarCollapsed) Modifier else Modifier.verticalScroll(sidebarScrollState)),
                verticalArrangement = if (customState.sidebarCollapsed) Arrangement.SpaceEvenly else Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
'@
AddOp $LAYOUT $wrapNew $wrapOld

AddOp $LAYOUT @'
                    collapsed = customState.sidebarCollapsed,
                    collapsedTile = railTile,
                    railAccentRight = railAccentRight,
                    accentColor = customColors.accent,
'@ @'
                    collapsed = customState.sidebarCollapsed,
                    accentColor = customColors.accent,
'@ -All

# ---- 5. bottom expand handle + extra brace -------------------------------------
$handleNew = @'
                    onClick = { onSelectTab(3, -1) }
                )
                }
            }

            if (customState.sidebarCollapsed) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .width(46.dp)
                        .height(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(customColors.accent.copy(alpha = 0.14f))
                        .border(BorderStroke(1.dp, customColors.accent.copy(alpha = 0.55f)), RoundedCornerShape(7.dp))
                        .clickable {
                            com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                            CubiqCustomizationManager.update { it.copy(sidebarCollapsed = false) }
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        painter = painterResource(
                            if (customState.sidebarSide == SidebarSide.RIGHT) R.drawable.ic_arrow_left_rounded
                            else R.drawable.ic_arrow_right_rounded
                        ),
                        contentDescription = "Expand Sidebar",
                        tint = customColors.accentText,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
'@
$handleOld = @'
                    onClick = { onSelectTab(3, -1) }
                )
            }
'@
AddOp $LAYOUT $handleNew $handleOld

# ---- 6. LandscapeNavButton -----------------------------------------------------
$navBtnNew = @'
private fun LandscapeNavButton(
    label: String,
    iconRes: Int,
    isActive: Boolean,
    collapsed: Boolean = false,
    collapsedTile: Dp = 44.dp,
    railAccentRight: Boolean = true,
    accentColor: Color = Color(0xFFE53935),
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (collapsed) 9.dp else 6.dp)
    val iconSize = if (collapsed) (collapsedTile - 20.dp).coerceIn(13.dp, 22.dp) else 20.dp

    Row(
        modifier = Modifier
            .then(if (collapsed) Modifier.size(collapsedTile) else Modifier.fillMaxWidth())
            .clip(shape)
            .then(
                if (isActive) Modifier
                    .background(accentColor.copy(alpha = if (collapsed) 0.20f else 0.22f), shape)
                    .border(
                        BorderStroke(1.dp, accentColor.copy(alpha = if (collapsed) 0.72f else 0.9f)),
                        shape
                    )
                else Modifier
            )
            .then(
                if (isActive && collapsed) Modifier.drawBehind {
                    val barWidth = 3.dp.toPx()
                    val barHeight = size.height * 0.52f
                    val top = (size.height - barHeight) / 2f
                    val left = if (railAccentRight) size.width - barWidth else 0f
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f)
                    )
                } else Modifier
            )
            .clickable {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onClick()
            }
            .padding(horizontal = if (collapsed) 0.dp else 10.dp, vertical = if (collapsed) 0.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            modifier = Modifier.size(iconSize)
        )
        AnimatedVisibility(
            visible = !collapsed,
            enter = fadeIn(tween(140)) + expandHorizontally(tween(160)),
            exit = fadeOut(tween(80)) + shrinkHorizontally(tween(80)),
        ) {
            Text(
                text = label,
                color = if (isActive) Color.White else Color(0xFFC5CCD4),
                fontFamily = MinecraftFontFamily,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
'@
$navBtnOld = @'
private fun LandscapeNavButton(
    label: String,
    iconRes: Int,
    isActive: Boolean,
    collapsed: Boolean = false,
    accentColor: Color = Color(0xFFE53935),
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(if (collapsed) 7.dp else 6.dp)
    val bgModifier = if (isActive) {
        Modifier
            .background(accentColor.copy(alpha = if (collapsed) 0.24f else 0.22f), shape)
            .border(BorderStroke(1.dp, accentColor.copy(alpha = 0.9f)), shape)
    } else {
        Modifier.background(Color.Transparent, shape)
    }

    Row(
        modifier = Modifier
            .then(if (collapsed) Modifier.size(width = 42.dp, height = 32.dp) else Modifier.fillMaxWidth())
            .clip(shape)
            .then(bgModifier)
            .clickable {
                com.movtery.zalithlauncher.ui.sound.MinecraftSoundHelper.playClickSound()
                onClick()
            }
            .padding(horizontal = if (collapsed) 0.dp else 10.dp, vertical = if (collapsed) 0.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (collapsed) Arrangement.Center else Arrangement.spacedBy(10.dp)
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = label,
            modifier = Modifier.size(if (collapsed) 20.dp else 20.dp)
        )
        if (!collapsed) {
            Text(
                text = label,
                color = if (isActive) Color.White else Color(0xFFC5CCD4),
                fontFamily = MinecraftFontFamily,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
'@
AddOp $LAYOUT $navBtnNew $navBtnOld

# ---- 7. LobbyShortcutCard ------------------------------------------------------
AddOp $STAGE @'
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
'@ @'
import androidx.compose.foundation.layout.Arrangement
'@

$cardNew = @'
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Short cards get tighter type so the label can never be sliced by the card edge.
            val tiny = maxHeight < 78.dp
            val compact = maxHeight < 104.dp
            val cardPadding = when {
                tiny -> 8.dp
                compact -> 10.dp
                else -> 14.dp
            }
            val iconBox = when {
                tiny -> 20.dp
                compact -> 27.dp
                else -> 34.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(cardPadding),
                verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(iconBox)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = Color.Unspecified,
                        modifier = Modifier.size(iconBox * 0.62f),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontFamily = MinecraftFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (compact) 11.5.sp else 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!tiny) {
                        Text(
                            text = subtitle,
                            color = Color(0xFFB8C0C8),
                            fontSize = if (compact) 10.sp else 11.sp,
                            maxLines = if (compact) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
'@
$cardOld = @'
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = Color.Unspecified,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontFamily = MinecraftFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFB8C0C8),
                    fontSize = 11.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
'@
AddOp $STAGE $cardNew $cardOld

# ---- 8. _Navigation.kt ---------------------------------------------------------
AddOp $NAV @'
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.animation.StepsEasing
import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType
'@ @'
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType
'@

$specNew = @'
@Composable
fun <T : Any> rememberTransitionSpec(
    reverse: Boolean = false
): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val type = AllSettings.launcherSwapAnimateType.state
    val speed = AllSettings.launcherAnimateSpeed.state
    return remember(type, speed, reverse) {
        val durationMs: Int = (getAnimateSpeed() / 5) * 2
        val fadeSpec: FiniteAnimationSpec<Float> = when (type) {
            TransitionAnimationType.CLOSE -> snap()
            else -> tween(durationMillis = durationMs)
        }
        val millida = type == TransitionAnimationType.MILLIDA_SLIDE
        // Millida's screen hop is short and quantised; keep it inside that window even if
        // the global animation speed slider is wired to something much longer.
        val millidaMs: Int = when {
            durationMs < 120 -> 120
            durationMs > 260 -> 260
            else -> durationMs
        }

        {
            if (millida) {
                val direction = if (reverse) -1 else 1
                val steppedSpec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = millidaMs,
                    easing = StepsEasing(4)
                )
                ContentTransform(
                    targetContentEnter = slideInHorizontally(
                        animationSpec = steppedSpec,
                        initialOffsetX = { full -> direction * (full / 8) }
                    ) + fadeIn(animationSpec = tween(durationMillis = millidaMs)),
                    initialContentExit = slideOutHorizontally(
                        animationSpec = steppedSpec,
                        targetOffsetX = { full -> -direction * (full / 14) }
                    ) + fadeOut(animationSpec = tween(durationMillis = millidaMs)),
                )
            } else {
                ContentTransform(
                    fadeIn(animationSpec = fadeSpec),
                    fadeOut(animationSpec = fadeSpec),
                )
            }
        }
    }
}
'@
$specOld = @'
@Composable
fun <T : Any> rememberTransitionSpec(): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val type = AllSettings.launcherSwapAnimateType.state
    val speed = AllSettings.launcherAnimateSpeed.state
    return remember(type, speed) {
        val tween: FiniteAnimationSpec<Float> = when (type) {
            TransitionAnimationType.CLOSE -> snap()
            else -> tween(durationMillis = (getAnimateSpeed() / 5) * 2)
        }

        {
            ContentTransform(
                fadeIn(animationSpec = tween),
                fadeOut(animationSpec = tween),
            )
        }
    }
}
'@
AddOp $NAV $specNew $specOld

# ---- 9. enum + string ----------------------------------------------------------
AddOp $TAT @'
    /** 切入 */
    SLICE_IN(R.string.animate_type_slice_in),
    /** 米莉达式切换：台阶缓动 + 横向滑动 */
    MILLIDA_SLIDE(R.string.animate_type_millida_slide)
}
'@ @'
    /** 切入 */
    SLICE_IN(R.string.animate_type_slice_in)
}
'@

AddOp $STRS @'
    <string name="animate_type_slice_in">Slice In</string>
    <string name="animate_type_millida_slide">Millida Slide</string>
'@ @'
    <string name="animate_type_slice_in">Slice In</string>
'@

# ---- apply ---------------------------------------------------------------------
$missing = 0
$touched = New-Object System.Collections.Generic.HashSet[string]

foreach ($op in $ops) {
    $path = RepoPath $op.File
    $from = ($op.From -replace "`r`n", $nl)
    $to = ($op.To -replace "`r`n", $nl)

    if (-not (Test-Path $path)) { Write-Host "MISSING FILE  $($op.File)"; $missing++; continue }

    $raw = [System.IO.File]::ReadAllText($path)
    $crlf = $raw.Contains("`r`n")
    $text = $raw -replace "`r`n", $nl

    $count = ([regex]::Matches($text, [regex]::Escape($from))).Count
    if ($count -eq 0) {
        $head = ($from -split "`n")[0]
        Write-Host "ANCHOR NOT FOUND in $($op.File) :: $head"
        $missing++
        continue
    }
    if (-not $op.All -and $count -gt 1) {
        Write-Host "AMBIGUOUS ($count hits) in $($op.File)"
        $missing++
        continue
    }

    $newText = if ($op.All) { $text.Replace($from, $to) } else { $text.Replace($from, $to) }
    if ($crlf) { $newText = $newText -replace "`n", "`r`n" }

    if ($Apply) {
        [System.IO.File]::WriteAllText($path, $newText, (New-Object System.Text.UTF8Encoding($false)))
    }
    [void]$touched.Add($op.File)
    Write-Host "OK   $($op.File)  ($count hit(s))"
}

# ---- 10. pop transition call sites ---------------------------------------------
$javaRoot = RepoPath 'CubiqLauncher/src/main/java'
$popNew = 'popTransitionSpec = rememberTransitionSpec(reverse = true)'
$popOld = 'popTransitionSpec = rememberTransitionSpec()'
$popFiles = Get-ChildItem -Path $javaRoot -Recurse -Filter *.kt |
    Select-String -Pattern ([regex]::Escape($popNew)) -List |
    Select-Object -ExpandProperty Path -Unique

if ($popFiles.Count -eq 0) { Write-Host "OK   (no reverse=true pop sites left)" }
foreach ($f in $popFiles) {
    $raw = [System.IO.File]::ReadAllText($f)
    $crlf = $raw.Contains("`r`n")
    $text = $raw -replace "`r`n", $nl
    $newText = $text.Replace($popNew, $popOld)
    if ($crlf) { $newText = $newText -replace "`n", "`r`n" }
    if ($Apply) { [System.IO.File]::WriteAllText($f, $newText, (New-Object System.Text.UTF8Encoding($false))) }
    Write-Host "OK   $(Resolve-Path -Relative $f)"
}

# ---- 11. delete new file -------------------------------------------------------
$steps = RepoPath 'CubiqLauncher/src/main/java/com/movtery/zalithlauncher/utils/animation/StepsEasing.kt'
if (Test-Path $steps) {
    if ($Apply) { Remove-Item $steps -Force }
    Write-Host "OK   StepsEasing.kt (delete)"
}

Write-Host ""
if ($missing -gt 0) {
    Write-Host "FAILED: $missing anchor(s) not found. Nothing was written for those." -ForegroundColor Red
    exit 1
}
if ($Apply) { Write-Host "Reverted. Files restored to pre-round state." -ForegroundColor Green }
else { Write-Host "Dry run passed: all anchors present. Re-run with -Apply to revert." -ForegroundColor Green }
exit 0
