package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.*
import com.example.ui.components.ChamferSmall
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.LocalTacticalPalette
import kotlin.math.PI
import kotlin.math.roundToInt

@Composable
fun GameplayHud(
    hud: HudSnapshot,
    settings: GameSettings,
    editingHud: Boolean,
    onMoveInput: (Float, Float) -> Unit,
    onLookDelta: (Float, Float) -> Unit,
    onFireChanged: (Boolean) -> Unit,
    onAdsChanged: (Boolean) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onCrouchSlide: () -> Unit,
    onJump: () -> Unit,
    onReload: () -> Unit,
    onInspect: () -> Unit,
    onMelee: () -> Unit,
    onBreathChanged: (Boolean) -> Unit,
    onInteract: () -> Unit,
    onGrenade: () -> Unit,
    onSwitchWeapon: (WeaponId) -> Unit,
    onSkipIntro: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onCheckpointRetry: () -> Unit,
    onNextMission: (Int) -> Unit,
    onExitToMenu: () -> Unit,
    onSetEditingHud: (Boolean) -> Unit,
    onUpdateHudOffset: (String, Float, Float) -> Unit,
    onResetHudOffsets: () -> Unit,
) {
    BackHandler {
        when {
            editingHud -> onSetEditingHud(false)
            hud.introActive -> onSkipIntro()
            hud.outcome == null -> onPause()
            else -> onExitToMenu()
        }
    }
    val pal = LocalTacticalPalette.current

    val effectiveLeftHanded = settings.leftHandedHud || settings.hudLayoutPreset == HudLayoutPreset.LEFT_HANDED
    val scale = settings.hudScale.coerceIn(0.75f, 1.25f)
    val btnSize = (48f * scale).coerceAtLeast(48f).dp
    val adsSize = (54f * scale).coerceAtLeast(48f).dp
    val fireSize = (76f * scale * settings.fireButtonScale.coerceIn(0.75f, 1.35f)).coerceIn(58f, 114f).dp
    val joySize = (114f * scale * settings.joystickScale.coerceIn(0.75f, 1.35f)).coerceIn(88f, 168f).dp
    val hudAlpha = if (editingHud) 1f else settings.buttonOpacity.coerceIn(0.45f, 1.0f)
    val edgePadH = if (settings.hudLayoutPreset == HudLayoutPreset.COMPACT) 8.dp else 14.dp
    val edgePadV = if (settings.hudLayoutPreset == HudLayoutPreset.COMPACT) 6.dp else 10.dp
    val clusterGap = if (settings.hudLayoutPreset == HudLayoutPreset.COMPACT) 5.dp else 8.dp
    val clawLift = if (settings.hudLayoutPreset == HudLayoutPreset.CLAW) 22.dp else 0.dp

    val pulseTransition = rememberInfiniteTransition(label = "hud_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(480, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse_alpha",
    )

    val isHighOptic = hud.activeOptic == OpticAttachment.SCOPE_4X || hud.activeOptic == OpticAttachment.SCOPE_6X

    Box(modifier = Modifier.fillMaxSize()) {
        // Touch-look surface underneath HUD controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(hud.isPaused, hud.outcome, hud.introActive, editingHud) {
                    if (hud.isPaused || hud.outcome != null || hud.introActive || editingHud) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var prev = down.position
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change != null) {
                                val delta = change.position - prev
                                prev = change.position
                                onLookDelta(delta.x, delta.y)
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
        )

        // Realistic Optic & Scope Overlays (RED_DOT / HOLO / 2X / 3X / 4X / 6X)
        if (!hud.introActive && !editingHud) {
            OpticOverlay(
                optic = hud.activeOptic,
                adsTransition = hud.adsTransition,
                isBreathHeld = hud.isBreathHeld,
                breathStamina = hud.breathStamina,
                accent = pal.primary,
            )
        }

        // Subtle sprint / slide motion blur edge vignette
        if (settings.motionBlur && hud.motionBlurStrength > 0.05f && !hud.introActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color.Transparent, Color(0xFF0A1220).copy(alpha = (hud.motionBlurStrength * 0.48f).coerceAtMost(0.45f)))
                        )
                    )
            )
        }

        // Damage directional vignette + arc
        if (hud.damageFlashAlpha > 0.02f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            listOf(Color.Transparent, Color(0xFFEF4444).copy(alpha = hud.damageFlashAlpha * 0.45f))
                        )
                    )
            )
            if (hud.damageFlashAlpha > 0.05f) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension * 0.28f
                    val topLeft = Offset(size.width / 2f - r, size.height / 2f - r)
                    val angleDeg = (hud.damageAngleRad * 180f / PI.toFloat()) - 90f
                    drawArc(
                        color = Color(0xFFFF3B30).copy(alpha = hud.damageFlashAlpha.coerceIn(0f, 0.92f)),
                        startAngle = angleDeg - 26f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
        }

        // Dynamic Center Crosshair + Hitmarker + Floating Damage Number
        if (hud.outcome == null && (!hud.isPaused || editingHud) && !hud.introActive) {
            Box(modifier = Modifier.align(Alignment.Center), contentAlignment = Alignment.Center) {
                CrosshairOverlay(
                    spread = hud.crosshairSpread,
                    hitAlpha = hud.hitMarkerAlpha,
                    hitCrit = hud.hitMarkerCrit,
                    isAds = hud.isAds,
                    optic = hud.activeOptic,
                    accent = pal.primary,
                )
                if (hud.hitDamageAlpha > 0.06f && hud.hitDamageValue > 0) {
                    Text(
                        text = if (hud.hitMarkerCrit) "${hud.hitDamageValue}!" else "${hud.hitDamageValue}",
                        style = MaterialTheme.typography.titleMedium,
                        color = (if (hud.hitMarkerCrit) Color(0xFFFF3B30) else Color(0xFFFDE047)).copy(alpha = hud.hitDamageAlpha.coerceIn(0f, 1f)),
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.offset(x = 28.dp, y = (-20 - (1f - hud.hitDamageAlpha) * 18f).dp),
                    )
                }
            }
        }

        // Skippable Mission Intro Cinematic Overlay
        if (hud.introActive) {
            Box(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxWidth().height(54.dp).background(Color.Black.copy(alpha = 0.88f)).align(Alignment.TopCenter))
                Box(modifier = Modifier.fillMaxWidth().height(54.dp).background(Color.Black.copy(alpha = 0.88f)).align(Alignment.BottomCenter))
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(start = 24.dp, bottom = 68.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(hud.introTitle.uppercase(), style = MaterialTheme.typography.displaySmall, color = pal.primaryBright, letterSpacing = 2.sp)
                    Text(hud.introSubtitle, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f))
                }
                TacticalButton(
                    label = "Skip",
                    onClick = onSkipIntro,
                    testTag = "hud_skip_intro",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(end = 22.dp, bottom = 68.dp),
                )
            }
        }

        // Main HUD Safe-Area Controls
        if (!hud.introActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = edgePadH, vertical = edgePadV),
            ) {
                // HUD Editor Floating Banner
                if (editingHud) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .clip(ChamferSmall)
                            .background(Color(0xEE08101C))
                            .border(1.5.dp, pal.primaryBright, ChamferSmall)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Filled.OpenWith, contentDescription = null, tint = pal.primaryBright, modifier = Modifier.size(18.dp))
                        Text("DRAG BUTTONS TO REPOSITION", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary)
                        TacticalButton("Reset", onClick = onResetHudOffsets, testTag = "hud_editor_reset")
                        TacticalButton("Save", isPrimary = true, onClick = {
                            onSetEditingHud(false)
                            onResume()
                        }, testTag = "hud_editor_save")
                    }
                }

                // Top-left Pause + Status Badges
                if (!editingHud) {
                    Column(
                        modifier = Modifier.align(Alignment.TopStart),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            RoundHudButton(
                                icon = Icons.Filled.Pause,
                                desc = "Pause",
                                size = 48.dp,
                                bg = Color(0xBA0C1320),
                                border = pal.panelBorder,
                                alpha = hudAlpha,
                                onClick = onPause,
                                testTag = "hud_pause",
                            )
                            if (hud.gyroActive) {
                                StatusPill("GYRO", pal.secondary)
                            }
                            if (settings.autoSprint) {
                                StatusPill("AUTO-SPR", pal.primary)
                            }
                            if (settings.showPerfStats) {
                                StatusPill("${hud.fps} FPS • PT ${hud.activeParticles} • CS ${hud.activeCasings} • CL ${hud.culledObjects}", pal.secondary)
                            }
                        }
                        if (hud.killFeedText.isNotEmpty()) {
                            Text(hud.killFeedText, style = MaterialTheme.typography.labelSmall, color = pal.primaryBright, fontWeight = FontWeight.Bold)
                        }
                        if (hud.isTrainingMode) {
                            val acc = if (hud.trainingShots > 0) ((hud.trainingHits * 100f) / hud.trainingShots).toInt() else 0
                            StatusPill("RANGE ${hud.trainingHits}/${hud.trainingShots} (${acc}%) • HS ${hud.trainingHeadshots} • ${hud.surfaceName.uppercase()}", pal.gold)
                        }
                    }

                    // Top-center Wave Counter, Boss Bar & LOS-checked Targeted Enemy Health Bar
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(ChamferSmall)
                                .background(Color(0xC80B1320))
                                .border(1.dp, pal.panelBorder, ChamferSmall)
                                .padding(horizontal = 14.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    hud.isTrainingMode -> "TRAINING"
                                    hud.totalWaves >= 99 -> "WAVE ${hud.waveIndex}"
                                    else -> "WAVE ${hud.waveIndex}/${hud.totalWaves}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = pal.textPrimary,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(modifier = Modifier.size(8.dp).background(pal.danger, CircleShape))
                                Text("ENEMIES: ${hud.enemiesAlive}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFFCA5A5))
                            }
                            Text("SCORE ${hud.score}", style = MaterialTheme.typography.labelMedium, color = pal.gold)
                            if (hud.combo > 1) {
                                Text("${hud.combo}X", style = MaterialTheme.typography.labelLarge, color = pal.primary)
                            }
                        }

                        if (hud.bossName != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(260.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${hud.bossName} • PHASE ${hud.bossPhase}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hud.bossOverheated) pal.primaryBright else pal.danger,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (hud.bossOverheated) {
                                        Text(
                                            text = "OVERHEATED!",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = pal.gold,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.alpha(pulseAlpha),
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                        .clip(CutCornerShape(2.dp))
                                        .background(Color(0xFF1A1015))
                                        .border(if (hud.bossOverheated) 2.dp else 1.dp, if (hud.bossOverheated) pal.gold else pal.danger, CutCornerShape(2.dp)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(hud.bossHealthFraction)
                                            .background(Brush.horizontalGradient(listOf(Color(0xFFB91C1C), Color(0xFFEF4444), Color(0xFFF97316)))),
                                    )
                                }
                            }
                        } else if (hud.targetedEnemyName != null) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(196.dp)) {
                                Text(hud.targetedEnemyName.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CutCornerShape(2.dp))
                                        .background(Color(0xAA161015))
                                        .border(1.dp, Color(0xFFEF4444).copy(alpha = 0.7f), CutCornerShape(2.dp)),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(hud.targetedEnemyHealthFraction.coerceIn(0f, 1f))
                                            .background(Color(0xFFEF4444)),
                                    )
                                }
                            }
                        }
                    }

                    // Top-right Live Rotating Radar Mini-Map
                    RadarMiniMap(
                        hud = hud,
                        accent = pal.secondary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size((90f * scale.coerceAtMost(1.12f)).dp),
                    )

                    hud.waveBannerText?.let { banner ->
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.headlineLarge,
                            color = pal.primaryBright,
                            letterSpacing = 2.sp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 74.dp)
                                .background(Color(0x99070B12), ChamferSmall)
                                .padding(horizontal = 18.dp, vertical = 6.dp),
                        )
                    }

                    hud.tutorialHint?.let { hint ->
                        if (hud.waveBannerText == null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = if (hud.bossName != null) 82.dp else 54.dp)
                                    .clip(ChamferSmall)
                                    .background(Color(0xC009121F))
                                    .border(1.dp, pal.secondary.copy(alpha = 0.6f), ChamferSmall)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(hint, style = MaterialTheme.typography.labelSmall, color = pal.textPrimary)
                            }
                        }
                    }

                    hud.interactPrompt?.let { prompt ->
                        Row(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(top = 112.dp)
                                .heightIn(min = 48.dp)
                                .testTag("hud_interact")
                                .clip(ChamferSmall)
                                .background(pal.primary.copy(alpha = 0.92f))
                                .border(1.5.dp, Color.White, ChamferSmall)
                                .clickable(onClick = onInteract)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.TouchApp, contentDescription = "Interact", tint = Color(0xFF0A0E16), modifier = Modifier.size(18.dp))
                            Text(prompt.uppercase(), style = MaterialTheme.typography.labelLarge, color = Color(0xFF0A0E16), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Bottom-left Health + Armor + Draggable Virtual Joystick
                val lowHealth = hud.health < 35f
                Column(
                    modifier = Modifier
                        .align(if (effectiveLeftHanded) Alignment.BottomEnd else Alignment.BottomStart)
                        .alpha(hudAlpha),
                    verticalArrangement = Arrangement.spacedBy(clusterGap),
                    horizontalAlignment = if (effectiveLeftHanded) Alignment.End else Alignment.Start,
                ) {
                    VirtualJoystick(
                        accent = pal.secondary,
                        sensitivity = settings.joystickSensitivity,
                        enabled = !editingHud,
                        onMove = onMoveInput,
                        modifier = Modifier
                            .hudDraggable("joystick", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset)
                            .size(joySize),
                    )
                    TacticalPanel(
                        accentColor = if (lowHealth) pal.danger else pal.shield,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.width(190.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "Health",
                                tint = if (lowHealth) pal.danger else pal.shield,
                                modifier = Modifier.size(20.dp).alpha(if (lowHealth) pulseAlpha else 1f),
                            )
                            Text(
                                "${hud.health.toInt()}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (lowHealth) Color(0xFFFCA5A5) else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.weight(1f))
                            Text("AP ${hud.armor.toInt()}", style = MaterialTheme.typography.labelSmall, color = pal.shield)
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(7.dp).clip(CutCornerShape(2.dp)).background(Color(0xFF162030))) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((hud.health / hud.maxHealth).coerceIn(0f, 1f))
                                    .background(Brush.horizontalGradient(listOf(if (lowHealth) Color(0xFFB91C1C) else pal.shield, if (lowHealth) pal.danger else pal.health))),
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(modifier = Modifier.fillMaxWidth().height(4.dp).clip(CutCornerShape(1.dp)).background(Color(0xFF162030))) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((hud.armor / hud.maxArmor).coerceIn(0f, 1f))
                                    .background(pal.secondary),
                            )
                        }
                    }
                }

                // Bottom-center quick weapon switcher strip (1–4)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .alpha(hudAlpha),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    hud.loadout.forEachIndexed { idx, w ->
                        val active = w == hud.activeWeapon
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .widthIn(min = 54.dp)
                                .clip(ChamferSmall)
                                .background(if (active) pal.primary.copy(alpha = 0.88f) else Color(0xB80B1320))
                                .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                                .clickable(enabled = !editingHud) { onSwitchWeapon(w) }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = if (active) Color(0xFF0A0E16) else pal.secondary, fontSize = 9.sp)
                                Text(w.shortName, style = MaterialTheme.typography.labelSmall, color = if (active) Color(0xFF0A0E16) else Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Bottom-right Blood Strike–inspired Combat Cluster + Ammo Readout
                val lowAmmo = hud.ammoInMag <= (hud.magSize / 4).coerceAtLeast(3) && !hud.isReloading
                Column(
                    modifier = Modifier
                        .align(if (effectiveLeftHanded) Alignment.BottomStart else Alignment.BottomEnd)
                        .padding(bottom = clawLift)
                        .alpha(hudAlpha),
                    horizontalAlignment = if (effectiveLeftHanded) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(clusterGap),
                ) {
                    // Digital ammo readout + fire mode + suppressed + reload stage
                    Row(
                        modifier = Modifier
                            .clip(ChamferSmall)
                            .background(Color(0xC80B1320))
                            .border(1.dp, if (lowAmmo) pal.danger.copy(alpha = pulseAlpha) else pal.secondary.copy(alpha = 0.65f), ChamferSmall)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = hud.activeWeapon.fireMode.label + (if (hud.isSuppressed) " • SUPP" else ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hud.isSuppressed) pal.secondary else pal.textSecondary,
                                fontSize = 9.sp,
                            )
                            if (hud.isReloading && hud.reloadStage.isNotEmpty()) {
                                Text(hud.reloadStage.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.primaryBright, fontSize = 9.sp)
                            }
                        }
                        Text(
                            text = when {
                                hud.isReloading -> "RLD"
                                hud.isInspecting -> "INSP"
                                hud.isMeleeing -> "CUT"
                                else -> "${hud.ammoInMag}"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = when {
                                lowAmmo -> pal.danger
                                hud.isInspecting || hud.isMeleeing -> pal.primaryBright
                                else -> pal.secondary
                            },
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.alpha(if (lowAmmo) pulseAlpha else 1f),
                        )
                        Text("/ ${hud.reserveAmmo}", style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                    }

                    // Secondary row: Breath (scoped), Inspect, Melee, Sprint, Crouch/Slide, Jump
                    Row(horizontalArrangement = Arrangement.spacedBy(clusterGap), verticalAlignment = Alignment.CenterVertically) {
                        if (isHighOptic && hud.adsTransition > 0.35f && !editingHud) {
                            Box(
                                modifier = Modifier
                                    .size(btnSize)
                                    .testTag("hud_breath")
                                    .clip(CircleShape)
                                    .background(if (hud.isBreathHeld) pal.secondary.copy(alpha = 0.85f) else Color(0xBA0C1320))
                                    .border(1.4.dp, if (hud.isBreathHeld) Color.White else pal.secondary, CircleShape)
                                    .pointerInput(Unit) {
                                        awaitEachGesture {
                                            awaitFirstDown(requireUnconsumed = true)
                                            onBreathChanged(true)
                                            do {
                                                val ev = awaitPointerEvent()
                                            } while (ev.changes.any { it.pressed })
                                            onBreathChanged(false)
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Air, contentDescription = "Hold Breath", tint = Color.White, modifier = Modifier.size(btnSize * 0.40f))
                                    Text("HOLD", style = MaterialTheme.typography.labelSmall, color = Color.White, fontSize = 8.sp)
                                }
                            }
                        }
                        RoundHudButton(
                            icon = Icons.Filled.Visibility,
                            desc = "Inspect Weapon",
                            size = btnSize,
                            bg = if (hud.isInspecting) pal.primary.copy(alpha = 0.85f) else Color(0xBA0C1320),
                            border = if (hud.isInspecting) pal.primaryBright else pal.panelBorder,
                            modifier = Modifier.hudDraggable("inspect", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = onInspect,
                            testTag = "hud_inspect",
                        )
                        RoundHudButton(
                            icon = Icons.Filled.Bolt,
                            desc = "Melee Strike",
                            size = btnSize,
                            bg = if (hud.isMeleeing) pal.danger.copy(alpha = 0.85f) else Color(0xBA0C1320),
                            border = if (hud.meleeCooldownProgress >= 0.99f) pal.primary else pal.panelBorder,
                            modifier = Modifier.hudDraggable("melee", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = onMelee,
                            testTag = "hud_melee",
                        )
                        RoundHudButton(
                            icon = Icons.Filled.DirectionsRun,
                            desc = "Sprint",
                            size = btnSize,
                            bg = if (hud.isSprinting) pal.primary.copy(alpha = 0.85f) else Color(0xBA0C1320),
                            border = if (hud.isSprinting) pal.primaryBright else pal.panelBorder,
                            modifier = Modifier.hudDraggable("sprint", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = { onSprintChanged(!hud.isSprinting) },
                            testTag = "hud_sprint",
                        )
                        RoundHudButton(
                            icon = Icons.Filled.KeyboardDoubleArrowDown,
                            desc = "Crouch/Slide",
                            size = btnSize,
                            bg = if (hud.isCrouching || hud.isSliding) pal.secondary.copy(alpha = 0.78f) else Color(0xBA0C1320),
                            border = pal.panelBorder,
                            modifier = Modifier.hudDraggable("crouch", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = onCrouchSlide,
                            testTag = "hud_crouch",
                        )
                        RoundHudButton(
                            icon = Icons.Filled.ArrowUpward,
                            desc = "Jump",
                            size = btnSize,
                            bg = Color(0xBA0C1320),
                            border = pal.panelBorder,
                            modifier = Modifier.hudDraggable("jump", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = onJump,
                            testTag = "hud_jump",
                        )
                    }

                    // Primary row: Grenade, Reload, ADS, Fire Trigger
                    Row(horizontalArrangement = Arrangement.spacedBy(clusterGap), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.hudDraggable("grenade", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            contentAlignment = Alignment.TopEnd,
                        ) {
                            RoundHudButton(
                                icon = Icons.Filled.Brightness7,
                                desc = "Grenade",
                                size = btnSize,
                                bg = Color(0xBA0C1320),
                                border = pal.gold.copy(alpha = 0.7f),
                                enabled = !editingHud,
                                onClick = onGrenade,
                                testTag = "hud_grenade",
                            )
                            Text(
                                "${hud.grenades}",
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.gold,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.background(Color(0xEE080D16), CircleShape).padding(horizontal = 4.dp),
                            )
                        }
                        RoundHudButton(
                            icon = Icons.Filled.Refresh,
                            desc = "Reload",
                            size = btnSize,
                            bg = Color(0xBA0C1320),
                            border = pal.panelBorder,
                            modifier = Modifier.hudDraggable("reload", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = onReload,
                            testTag = "hud_reload",
                        )
                        RoundHudButton(
                            icon = Icons.Filled.FilterCenterFocus,
                            desc = "Aim Down Sights",
                            size = adsSize,
                            bg = if (hud.isAds) pal.secondary.copy(alpha = 0.85f) else Color(0xC80E182A),
                            border = if (hud.isAds) Color.White else pal.secondary,
                            modifier = Modifier.hudDraggable("ads", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset),
                            enabled = !editingHud,
                            onClick = { onAdsChanged(!hud.isAds) },
                            testTag = "hud_ads",
                        )
                        Box(
                            modifier = Modifier
                                .hudDraggable("fire", editingHud, settings.customHudOffsets, pal.primaryBright, onUpdateHudOffset)
                                .size(fireSize)
                                .testTag("hud_fire")
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(pal.primaryBright, pal.primary, pal.primaryDark)))
                                .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                .pointerInput(editingHud) {
                                    if (editingHud) return@pointerInput
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = true)
                                        onFireChanged(true)
                                        do {
                                            val ev = awaitPointerEvent()
                                        } while (ev.changes.any { it.pressed })
                                        onFireChanged(false)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.GpsFixed, contentDescription = "Fire", tint = Color(0xFF0A0E16), modifier = Modifier.size(fireSize * 0.44f))
                        }
                    }
                }
            }
        }

        // Pause Overlay (hidden while editing HUD so controls stay draggable!)
        if (hud.isPaused && hud.outcome == null && !editingHud) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xBB060B12)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(
                    highlighted = true,
                    accentColor = pal.primary,
                    contentPadding = PaddingValues(24.dp),
                    modifier = Modifier.width(330.dp),
                ) {
                    Text("PAUSED", style = MaterialTheme.typography.displayMedium, color = pal.textPrimary, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(4.dp))
                    Text(hud.missionTitle.uppercase(), style = MaterialTheme.typography.labelMedium, color = pal.secondary, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(16.dp))
                    TacticalButton("Resume", isPrimary = true, icon = Icons.Filled.PlayArrow, onClick = onResume, modifier = Modifier.fillMaxWidth(), testTag = "pause_resume")
                    Spacer(Modifier.height(8.dp))
                    TacticalButton("Customize HUD", icon = Icons.Filled.OpenWith, onClick = { onSetEditingHud(true) }, modifier = Modifier.fillMaxWidth(), testTag = "pause_customize_hud")
                    Spacer(Modifier.height(8.dp))
                    TacticalButton("Restart", icon = Icons.Filled.Refresh, onClick = onRestart, modifier = Modifier.fillMaxWidth(), testTag = "pause_restart")
                    Spacer(Modifier.height(8.dp))
                    TacticalButton("Main Menu", icon = Icons.Filled.Home, onClick = onExitToMenu, modifier = Modifier.fillMaxWidth(), testTag = "pause_menu")
                }
            }
        }

        // Victory / Defeat Overlay
        hud.outcome?.let { out ->
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xC8050912)),
                contentAlignment = Alignment.Center,
            ) {
                TacticalPanel(
                    highlighted = true,
                    accentColor = if (out.victory) pal.gold else pal.danger,
                    contentPadding = PaddingValues(26.dp),
                    modifier = Modifier.widthIn(max = 480.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (out.victory) Icons.Filled.EmojiEvents else Icons.Filled.Warning,
                            contentDescription = null,
                            tint = if (out.victory) pal.gold else pal.danger,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(out.title, style = MaterialTheme.typography.displayMedium, color = if (out.victory) pal.gold else pal.danger, letterSpacing = 3.sp)
                        Text(out.subtitle, style = MaterialTheme.typography.titleMedium, color = pal.textPrimary)

                        if (out.victory && out.starsEarned > 0) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(3) { i ->
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = if (i < out.starsEarned) pal.gold else Color(0xFF334155),
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                            RewardChip("+${out.creditsEarned}", "CR", pal.gold)
                            RewardChip("+${out.coresEarned}", "CORE", pal.secondary)
                            RewardChip("+${out.xpEarned}", "XP", pal.primary)
                        }
                        Text(
                            "Score ${out.score} • Kills ${out.kills} • Headshots ${out.headshots} • Wave ${out.waveReached}",
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.textSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TacticalButton("Continue", isPrimary = out.victory, onClick = onExitToMenu, testTag = "outcome_continue")
                            if (!out.victory && out.canCheckpointRetry) {
                                TacticalButton("Checkpoint (W${hud.checkpointWave})", isPrimary = true, onClick = onCheckpointRetry, testTag = "outcome_checkpoint")
                            } else if (out.hasNextMission && out.nextMissionId != null) {
                                TacticalButton("Next Mission", onClick = { onNextMission(out.nextMissionId) }, testTag = "outcome_next")
                            } else {
                                TacticalButton("Play Again", onClick = onRestart, testTag = "outcome_retry")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(ChamferSmall)
            .background(Color(0xB80A1422))
            .border(1.dp, color.copy(alpha = 0.65f), ChamferSmall)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun Modifier.hudDraggable(
    key: String,
    editingHud: Boolean,
    offsets: Map<String, HudOffset>,
    highlight: Color,
    onUpdateOffset: (String, Float, Float) -> Unit,
): Modifier {
    val density = LocalDensity.current.density
    val cur = offsets[key] ?: HudOffset()
    val latestOffset by rememberUpdatedState(cur)
    val latestUpdate by rememberUpdatedState(onUpdateOffset)

    return this
        .offset { IntOffset((cur.xDp * density).roundToInt(), (cur.yDp * density).roundToInt()) }
        .then(
            if (editingHud) {
                Modifier
                    .border(2.dp, highlight, CircleShape)
                    .pointerInput(key, density) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val base = latestOffset
                            latestUpdate(
                                key,
                                base.xDp + dragAmount.x / density,
                                base.yDp + dragAmount.y / density,
                            )
                        }
                    }
            } else Modifier
        )
}
