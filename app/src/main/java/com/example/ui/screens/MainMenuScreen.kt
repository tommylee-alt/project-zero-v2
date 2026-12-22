package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.AppScreen
import com.example.game.data.UiState
import com.example.ui.components.ChamferSmall
import com.example.ui.components.CurrencyChip
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.LocalTacticalPalette

@Composable
fun MainMenuScreen(
    state: UiState,
    onContinue: () -> Unit,
    onNewCampaign: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onTraining: () -> Unit,
    onExitClick: () -> Unit,
    onDismissExit: () -> Unit,
    onConfirmExit: () -> Unit,
) {
    val pal = LocalTacticalPalette.current
    val p = state.progress

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(Color(0x55060A12), Color(0x22060A12), Color(0xBB060B14))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Top-left tagline + Operator status bar
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "FIGHT. SURVIVE. WIN.",
                style = MaterialTheme.typography.titleMedium,
                color = pal.textPrimary,
                letterSpacing = 2.4.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(4.dp)
                            .background(pal.primary, CutCornerShape(1.dp))
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CurrencyChip(label = "LV", value = "${p.level}", color = pal.primary)
                CurrencyChip(label = "CR", value = "${p.credits}", color = pal.gold)
                CurrencyChip(label = "CORE", value = "${p.cores}", color = pal.secondary)
            }
        }

        // Bottom-left dramatic story tag
        Text(
            text = "A NEW THREAT AWAKENS...",
            style = MaterialTheme.typography.labelLarge,
            color = pal.textPrimary.copy(alpha = 0.85f),
            letterSpacing = 2.sp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 22.dp, vertical = 18.dp),
        )

        // Adaptive layout: Balanced landscape stage (logo left, compact 2-column tactical rail right)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 560.dp

            if (isWide) {
                // Left hero branding column leaving the live 3D soldier clear in center-left
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 24.dp, bottom = 46.dp),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProjectZeroLogo(
                        accent = pal.primary,
                        horizontalAlignment = Alignment.Start,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(if (isWide) Alignment.CenterEnd else Alignment.BottomCenter)
                    .width(if (isWide) 364.dp else maxWidth)
                    .padding(horizontal = if (isWide) 20.dp else 18.dp, vertical = 12.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = if (isWide) Alignment.End else Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (!isWide) {
                    ProjectZeroLogo(
                        accent = pal.primary,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }

                // Primary full-width Continue CTA
                MenuTile(
                    label = "CONTINUE",
                    icon = Icons.Filled.PlayArrow,
                    isPrimary = true,
                    testTag = "menu_continue",
                    onClick = onContinue,
                )

                // Compact 2-column tactical action grid fits cleanly on short landscape heights
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    MenuTile(
                        label = "CAMPAIGN",
                        icon = Icons.Filled.Shield,
                        testTag = "menu_campaign",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = onNewCampaign,
                    )
                    MenuTile(
                        label = "SURVIVAL",
                        icon = Icons.Filled.Whatshot,
                        testTag = "menu_survival",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.SURVIVAL_SETUP) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    MenuTile(
                        label = "MULTIPLAYER",
                        icon = Icons.Filled.Groups,
                        testTag = "menu_multiplayer",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.MULTIPLAYER) },
                    )
                    MenuTile(
                        label = "TRAINING",
                        icon = Icons.Filled.GpsFixed,
                        testTag = "menu_training",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = onTraining,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    MenuTile(
                        label = "LOADOUT",
                        icon = Icons.Filled.Tune,
                        testTag = "menu_loadout",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.LOADOUT) },
                    )
                    MenuTile(
                        label = "ACHIEVEMENTS",
                        icon = Icons.Filled.EmojiEvents,
                        testTag = "menu_achievements",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.ACHIEVEMENTS) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    MenuTile(
                        label = "RANKS",
                        icon = Icons.Filled.Leaderboard,
                        testTag = "menu_leaderboards",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.LEADERBOARDS) },
                    )
                    MenuTile(
                        label = "SETTINGS",
                        icon = Icons.Filled.Settings,
                        testTag = "menu_settings",
                        modifier = Modifier.weight(1f),
                        compact = true,
                        onClick = { onNavigate(AppScreen.SETTINGS) },
                    )
                }
                MenuTile(
                    label = "EXIT",
                    icon = Icons.Filled.PowerSettingsNew,
                    testTag = "menu_exit",
                    onClick = onExitClick,
                )
            }
        }
    }

    if (state.exitConfirmOpen) {
        AlertDialog(
            onDismissRequest = onDismissExit,
            containerColor = pal.panelBgElevated,
            title = {
                Text("EXIT PROJECT ZERO?", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
            },
            text = {
                Text("All campaign progress, unlocks, and settings are saved locally.", color = pal.textSecondary)
            },
            confirmButton = {
                TextButton(onClick = onConfirmExit) {
                    Text("EXIT", color = pal.primary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissExit) {
                    Text("CANCEL", color = pal.textPrimary)
                }
            },
        )
    }
}

@Composable
private fun ProjectZeroLogo(
    accent: Color,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlignment,
    ) {
        Text(
            text = "PROJECT",
            style = MaterialTheme.typography.titleMedium,
            color = Color(0xFFE2E8F0),
            letterSpacing = 7.sp,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "ZER",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                fontSize = 44.sp,
                letterSpacing = 3.sp,
            )
            // Custom crosshair 'O'
            Canvas(modifier = Modifier.size(40.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.36f
                drawCircle(accent, radius = r, center = c, style = Stroke(width = 7f))
                drawCircle(Color.White, radius = r * 0.32f, center = c)
                drawLine(accent, Offset(c.x, 0f), Offset(c.x, c.y - r * 0.55f), strokeWidth = 5f)
                drawLine(accent, Offset(c.x, c.y + r * 0.55f), Offset(c.x, size.height), strokeWidth = 5f)
                drawLine(accent, Offset(0f, c.y), Offset(c.x - r * 0.55f, c.y), strokeWidth = 5f)
                drawLine(accent, Offset(c.x + r * 0.55f, c.y), Offset(size.width, c.y), strokeWidth = 5f)
            }
        }
        Box(
            modifier = Modifier
                .width(196.dp)
                .height(2.dp)
                .background(Brush.horizontalGradient(listOf(if (horizontalAlignment == Alignment.Start) accent else Color.Transparent, accent, Color.Transparent)))
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "ROBOT UPRISING",
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            letterSpacing = 4.2.sp,
            fontSize = 13.sp,
        )
    }
}

@Composable
private fun MenuTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
    compact: Boolean = false,
    testTag: String,
) {
    val pal = LocalTacticalPalette.current
    val shape = ChamferSmall
    val bg = if (isPrimary) {
        Brush.horizontalGradient(listOf(pal.primaryDark, pal.primary, pal.primaryBright))
    } else {
        Brush.horizontalGradient(listOf(Color(0xD80B1320), Color(0xDF162235)))
    }
    val border = if (isPrimary) pal.primaryBright else pal.panelBorder
    val fg = if (isPrimary) Color(0xFF0A0E16) else pal.textPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 48.dp else 48.dp)
            .testTag(testTag)
            .clip(shape)
            .background(bg)
            .border(if (isPrimary) 1.5.dp else 1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isPrimary) Color(0xFF0A0E16) else pal.secondary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            fontSize = if (compact) 11.5.sp else 14.sp,
            letterSpacing = if (compact) 0.5.sp else 1.5.sp,
            maxLines = 1,
        )
        if (!compact && isPrimary) {
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = Icons.Filled.DoubleArrow,
                contentDescription = null,
                tint = Color(0xFF0A0E16),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
