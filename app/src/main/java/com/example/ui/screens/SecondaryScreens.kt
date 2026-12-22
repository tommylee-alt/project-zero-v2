package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.*
import com.example.ui.components.*
import com.example.ui.theme.LocalTacticalPalette

@Composable
fun CampaignScreen(
    state: UiState,
    onBack: () -> Unit,
    onLaunchMission: (Int) -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val p = state.progress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Campaign",
            subtitle = "ZERO Uprising Operations // 6 Missions",
            credits = p.credits,
            cores = p.cores,
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(CampaignData.missions) { m ->
                val stars = p.missionsCompleted[m.id] ?: 0
                val isRecommended = m.id == p.lastCampaignMissionId
                TacticalPanel(
                    highlighted = isRecommended,
                    accentColor = pal.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLaunchMission(m.id) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MapThumbnailArt(
                            mapId = m.mapId,
                            modifier = Modifier
                                .size(width = 110.dp, height = 84.dp)
                                .clip(ChamferSmall)
                                .border(1.dp, Color(m.mapId.accentHex).copy(alpha = 0.65f), ChamferSmall),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(m.code, style = MaterialTheme.typography.labelSmall, color = pal.primary)
                                Text(m.title.uppercase(), style = MaterialTheme.typography.titleLarge, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = m.briefing,
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    repeat(3) { idx ->
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = if (idx < stars) pal.gold else Color(0xFF334155),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${m.mapId.displayName} • ${m.waves.size} Waves",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pal.secondary,
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "+${m.creditReward} CR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = pal.gold,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        TacticalButton(
                            label = if (stars > 0) "Replay" else "Deploy",
                            isPrimary = isRecommended,
                            onClick = { onLaunchMission(m.id) },
                            testTag = "deploy_mission_${m.id}",
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SurvivalSetupScreen(
    state: UiState,
    onBack: () -> Unit,
    onSelectMap: (MapId) -> Unit,
    onLaunchSurvival: (MapId) -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val p = state.progress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Survival Mode",
            subtitle = "Endless Waves • Best Wave: ${p.survivalBestWave} • High Score: ${p.survivalBestScore}",
            credits = p.credits,
            cores = p.cores,
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("SELECT COMBAT ARENA", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MapId.entries.forEach { mapId ->
                    val selected = p.selectedMap == mapId
                    TacticalPanel(
                        highlighted = selected,
                        accentColor = Color(mapId.accentHex),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectMap(mapId) },
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        MapThumbnailArt(
                            mapId = mapId,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(ChamferSmall),
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(mapId.displayName.uppercase(), style = MaterialTheme.typography.titleMedium, color = pal.textPrimary, maxLines = 1)
                        Text(mapId.subtitle.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(mapId.accentHex))
                        Text(mapId.environmentTag, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TacticalPanel(modifier = Modifier.weight(1f), contentPadding = PaddingValues(12.dp)) {
                    Text("ZERO-TITAN BOSS EVERY 5TH WAVE • AUTO AMMO/HEALTH DROPS • COMBO MULTIPLIERS UP TO 8X", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                }
                TacticalButton(
                    label = "Start Survival",
                    icon = Icons.Filled.Whatshot,
                    isPrimary = true,
                    onClick = { onLaunchSurvival(p.selectedMap) },
                    testTag = "start_survival_button",
                )
            }
        }
    }
}

@Composable
fun AchievementsScreen(
    state: UiState,
    getProgress: (String, PlayerProgress) -> Int,
    onClaim: (AchievementDef) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val p = state.progress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Achievements",
            subtitle = "${p.claimedAchievements.size} / ${AchievementCatalog.all.size} Claimed",
            credits = p.credits,
            cores = p.cores,
            onBack = onBack,
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(AchievementCatalog.all) { def ->
                val cur = getProgress(def.id, p).coerceAtMost(def.target)
                val complete = cur >= def.target
                val claimed = def.id in p.claimedAchievements
                TacticalPanel(
                    highlighted = complete && !claimed,
                    accentColor = pal.gold,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ChamferSmall)
                                .background(if (complete) pal.gold.copy(alpha = 0.2f) else Color(0xFF162030))
                                .border(1.dp, if (complete) pal.gold else pal.panelBorder, ChamferSmall),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EmojiEvents,
                                contentDescription = null,
                                tint = if (complete) pal.gold else Color(0xFF4B5C74),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(def.title.uppercase(), style = MaterialTheme.typography.titleMedium, color = pal.textPrimary)
                            Text(def.description, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                            StatBar(
                                label = "Progress",
                                valueFraction = cur.toFloat() / def.target.toFloat(),
                                valueText = "$cur / ${def.target}",
                                color = if (complete) pal.gold else pal.secondary,
                            )
                        }
                        when {
                            claimed -> Text("CLAIMED", style = MaterialTheme.typography.labelSmall, color = pal.health, fontWeight = FontWeight.Bold)
                            complete -> TacticalButton(
                                label = "+${def.rewardCredits}",
                                isPrimary = true,
                                onClick = { onClaim(def) },
                                testTag = "claim_${def.id}",
                            )
                            else -> Text("${def.rewardCredits} CR", style = MaterialTheme.typography.labelSmall, color = pal.gold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardsScreen(
    state: UiState,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val p = state.progress

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Records & Stats",
            subtitle = "Local Operator Dossier",
            credits = p.credits,
            cores = p.cores,
            onBack = onBack,
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TacticalPanel(modifier = Modifier.weight(1f).fillMaxHeight(), highlighted = true, accentColor = pal.secondary) {
                Text("COMBAT SUMMARY", style = MaterialTheme.typography.titleLarge, color = pal.secondary)
                Spacer(Modifier.height(10.dp))
                RecordRow("Operator Level", "LV ${p.level}")
                RecordRow("XP Progress", "${p.xp} / ${p.xpForNextLevel}")
                RecordRow("Total Kills", "${p.totalKills}")
                RecordRow("Critical Headshots", "${p.totalHeadshots}")
                RecordRow("Titans Destroyed", "${p.totalBossKills}")
                RecordRow("Matches Played", "${p.matchesPlayed}")
            }
            TacticalPanel(modifier = Modifier.weight(1f).fillMaxHeight(), highlighted = true, accentColor = pal.primary) {
                Text("CAMPAIGN & SURVIVAL", style = MaterialTheme.typography.titleLarge, color = pal.primary)
                Spacer(Modifier.height(10.dp))
                RecordRow("Survival High Score", "${p.survivalBestScore}")
                RecordRow("Survival Best Wave", "Wave ${p.survivalBestWave}")
                RecordRow("Missions Cleared", "${p.missionsCompleted.size} / ${CampaignData.missions.size}")
                RecordRow("Total Stars Earned", "${p.missionsCompleted.values.sum()} / ${CampaignData.missions.size * 3}")
                RecordRow("Weapons Unlocked", "${p.unlockedWeapons.size} / ${WeaponId.entries.size}")
                RecordRow("Active Hero", p.selectedHero.displayName)
                Spacer(Modifier.weight(1f))
                Text(
                    "Global cloud leaderboards require optional backend server sync configuration.",
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun RecordRow(label: String, value: String) {
    val pal = LocalTacticalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label.uppercase(), style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = pal.textPrimary, fontWeight = FontWeight.Bold)
    }
    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(pal.panelBorder.copy(alpha = 0.5f)))
}

@Composable
fun MultiplayerScreen(
    onBack: () -> Unit,
    onLaunchSurvival: () -> Unit,
    onLaunchTraining: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Multiplayer",
            subtitle = "Server-Authoritative Network Architecture",
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.CloudOff, contentDescription = null, tint = pal.primary)
                    Column {
                        Text("DEDICATED SERVER NOT CONFIGURED", style = MaterialTheme.typography.titleLarge, color = pal.primary)
                        Text(
                            "Live matchmaking, private room codes, Team Deathmatch, Free-For-All, and Co-op Survival require an active backend game server. Offline Campaign, Survival, and Training modes are fully playable right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary,
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    Triple("TEAM DEATHMATCH", "5v5 Squad Elimination", "Requires Server"),
                    Triple("FREE-FOR-ALL", "8-Player Arena Combat", "Requires Server"),
                    Triple("CO-OP SURVIVAL", "4-Player Endless Waves", "Requires Server"),
                ).forEach { (title, desc, badge) ->
                    TacticalPanel(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = pal.textPrimary)
                        Spacer(Modifier.height(4.dp))
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        Spacer(Modifier.height(8.dp))
                        Text(badge.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.secondary)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TacticalButton(
                    label = "Play Offline Survival",
                    icon = Icons.Filled.Whatshot,
                    isPrimary = true,
                    onClick = onLaunchSurvival,
                    testTag = "mp_offline_survival",
                )
                TacticalButton(
                    label = "Combat Training",
                    icon = Icons.Filled.GpsFixed,
                    onClick = onLaunchTraining,
                    testTag = "mp_training",
                )
            }
        }
    }
}

@Composable
fun LoadingScreen(state: UiState) {
    val pal = LocalTacticalPalette.current
    val pct = (state.loadingProgress * 100f).toInt().coerceIn(0, 100)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xBB070B14), Color(0x880B1220), Color(0xEE070A12)))
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
    ) {
        Column(modifier = Modifier.align(Alignment.TopStart), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(state.loadingTitle, style = MaterialTheme.typography.displayMedium, color = pal.textPrimary)
            state.loadingObjectives.forEach { obj ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(6.dp).background(pal.primary, CutCornerShape(1.dp)))
                    Text(obj, style = MaterialTheme.typography.bodyMedium, color = pal.secondary)
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("LOADING...", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary, letterSpacing = 4.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(14.dp)
                        .clip(CutCornerShape(3.dp))
                        .background(Color(0xFF151E2E))
                        .border(1.dp, pal.panelBorder, CutCornerShape(3.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(state.loadingProgress.coerceIn(0.02f, 1f))
                            .background(Brush.horizontalGradient(listOf(pal.primaryDark, pal.primary, pal.primaryBright))),
                    )
                }
                Text("$pct%", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = pal.gold, modifier = Modifier.size(16.dp))
                Text("Tip: ${state.loadingTip}", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
            }
        }
    }
}
