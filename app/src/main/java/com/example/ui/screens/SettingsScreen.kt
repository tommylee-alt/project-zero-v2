package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.*
import com.example.ui.components.ChamferSmall
import com.example.ui.components.SubScreenTopBar
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.LocalTacticalPalette

@Composable
fun SettingsScreen(
    state: UiState,
    onSelectTab: (Int) -> Unit,
    onApplyPreset: (GraphicsPreset) -> Unit,
    onAutoRecommend: () -> Unit,
    onUpdateSettings: ((GameSettings) -> GameSettings) -> Unit,
    onCustomizeHud: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val s = state.settings

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xDA060B13))
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        SubScreenTopBar(
            title = "Settings",
            subtitle = "Graphics • Controls • Audio • Themes",
            onBack = onBack,
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("GRAPHICS", "CONTROLS", "AUDIO", "THEMES").forEachIndexed { idx, label ->
                val active = state.settingsTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_tab_$idx")
                        .clip(ChamferSmall)
                        .background(if (active) pal.primary else pal.panelBgElevated)
                        .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                        .clickable { onSelectTab(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) Color(0xFF0A0E16) else pal.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.settingsTab) {
                0 -> {
                    TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("GRAPHICS QUALITY", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                            TacticalButton(
                                label = "Auto-Detect",
                                onClick = onAutoRecommend,
                                testTag = "settings_auto_detect",
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GraphicsPreset.entries.forEach { preset ->
                                val active = s.graphicsPreset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(ChamferSmall)
                                        .background(if (active) pal.primary else pal.panelBg)
                                        .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                                        .clickable { onApplyPreset(preset) }
                                        .testTag("preset_${preset.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        preset.displayName.uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (active) Color(0xFF0A0E16) else pal.textPrimary,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("FRAME RATE CAP", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FpsCap.entries.forEach { cap ->
                                val active = s.fpsCap == cap
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(ChamferSmall)
                                        .background(if (active) pal.primary else pal.panelBg)
                                        .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                                        .clickable { onUpdateSettings { it.copy(fpsCap = cap) } },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(cap.label, style = MaterialTheme.typography.labelLarge, color = if (active) Color(0xFF0A0E16) else pal.textPrimary)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        QualityLevelSelectorRow(
                            label = "Shadow Quality",
                            selected = s.shadowQuality,
                            testTagPrefix = "shadow_q",
                            onSelect = { q ->
                                onUpdateSettings { it.copy(shadowQuality = q, shadowsEnabled = q != QualityLevel.OFF) }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        QualityLevelSelectorRow(
                            label = "Texture Detail",
                            selected = s.textureQuality,
                            testTagPrefix = "tex_q",
                            onSelect = { q ->
                                onUpdateSettings { it.copy(textureQuality = if (q == QualityLevel.OFF) QualityLevel.LOW else q) }
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        QualityLevelSelectorRow(
                            label = "Effects & Debris",
                            selected = s.effectsQuality,
                            testTagPrefix = "fx_q",
                            onSelect = { q ->
                                onUpdateSettings { it.copy(effectsQuality = q) }
                            },
                        )

                        Spacer(Modifier.height(12.dp))
                        SettingSliderRow("Resolution Scale", "${(s.resolutionScale * 100).toInt()}%", s.resolutionScale, 0.55f..1.0f) { v ->
                            onUpdateSettings { it.copy(resolutionScale = v) }
                        }
                        SettingSliderRow("Field of View (FOV)", "${s.fov.toInt()}°", s.fov, 60f..100f) { v ->
                            onUpdateSettings { it.copy(fov = v) }
                        }
                        SettingToggleRow("Adaptive Resolution Scaling", s.adaptiveResolution) { v -> onUpdateSettings { it.copy(adaptiveResolution = v) } }
                        SettingToggleRow("Dynamic Shadows", s.shadowsEnabled) { v ->
                            onUpdateSettings {
                                it.copy(
                                    shadowsEnabled = v,
                                    shadowQuality = if (v && it.shadowQuality == QualityLevel.OFF) QualityLevel.MEDIUM else if (!v) QualityLevel.OFF else it.shadowQuality,
                                )
                            }
                        }
                        SettingToggleRow("Anti-Aliasing", s.antiAliasing) { v -> onUpdateSettings { it.copy(antiAliasing = v) } }
                        SettingToggleRow("VSync", s.vsync) { v -> onUpdateSettings { it.copy(vsync = v) } }
                        SettingToggleRow("Motion Blur", s.motionBlur) { v -> onUpdateSettings { it.copy(motionBlur = v) } }
                        SettingToggleRow("Show Performance Stats (FPS)", s.showPerfStats) { v -> onUpdateSettings { it.copy(showPerfStats = v) } }
                    }
                }
                1 -> {
                    TacticalPanel(highlighted = true, accentColor = pal.secondary, modifier = Modifier.fillMaxWidth()) {
                        Text("AIM & MOVEMENT", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                        Spacer(Modifier.height(8.dp))
                        SettingSliderRow("Look Sensitivity", "${"%.2f".format(s.lookSensitivity)}x", s.lookSensitivity, 0.35f..2.5f) { v ->
                            onUpdateSettings { it.copy(lookSensitivity = v) }
                        }
                        SettingSliderRow("ADS Sensitivity", "${"%.2f".format(s.adsSensitivity)}x", s.adsSensitivity, 0.25f..1.5f) { v ->
                            onUpdateSettings { it.copy(adsSensitivity = v) }
                        }
                        SettingSliderRow("Joystick Sensitivity", "${"%.2f".format(s.joystickSensitivity)}x", s.joystickSensitivity, 0.6f..1.8f) { v ->
                            onUpdateSettings { it.copy(joystickSensitivity = v) }
                        }
                        SettingSliderRow("Aim Acceleration", "${(s.aimAcceleration * 100).toInt()}%", s.aimAcceleration, 0f..1.0f) { v ->
                            onUpdateSettings { it.copy(aimAcceleration = v) }
                        }
                        SettingToggleRow("Gyroscope Aiming", s.gyroEnabled) { v ->
                            onUpdateSettings { it.copy(gyroEnabled = v) }
                        }
                        if (s.gyroEnabled) {
                            SettingSliderRow("Gyro Sensitivity", "${"%.2f".format(s.gyroSensitivity)}x", s.gyroSensitivity, 0.3f..2.5f) { v ->
                                onUpdateSettings { it.copy(gyroSensitivity = v) }
                            }
                        }
                        SettingSliderRow("Screen Shake", "${(s.screenShake * 100).toInt()}%", s.screenShake, 0f..1.5f) { v ->
                            onUpdateSettings { it.copy(screenShake = v) }
                        }
                        SettingToggleRow("Auto-Sprint (Full Forward Tilt)", s.autoSprint) { v -> onUpdateSettings { it.copy(autoSprint = v) } }
                        SettingToggleRow("Invert Y-Axis", s.invertY) { v -> onUpdateSettings { it.copy(invertY = v) } }
                        SettingToggleRow("Auto-Fire on Target Lock", s.autoFire) { v -> onUpdateSettings { it.copy(autoFire = v) } }
                        SettingToggleRow("Skip Mission Intro Cameras", s.skipIntros) { v -> onUpdateSettings { it.copy(skipIntros = v) } }
                    }

                    TacticalPanel(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("HUD LAYOUT & SCALE", style = MaterialTheme.typography.labelLarge, color = pal.primary)
                            TacticalButton(
                                label = "Customize HUD Layout",
                                isPrimary = true,
                                onClick = onCustomizeHud,
                                testTag = "settings_customize_hud",
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HudLayoutPreset.entries.forEach { preset ->
                                val active = s.hudLayoutPreset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clip(ChamferSmall)
                                        .background(if (active) pal.primary else pal.panelBg)
                                        .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                                        .clickable {
                                            onUpdateSettings {
                                                it.copy(
                                                    hudLayoutPreset = preset,
                                                    leftHandedHud = preset == HudLayoutPreset.LEFT_HANDED,
                                                )
                                            }
                                        }
                                        .testTag("hud_preset_${preset.name.lowercase()}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        preset.label.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) Color(0xFF0A0E16) else pal.textPrimary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            s.hudLayoutPreset.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.textSecondary,
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingSliderRow("HUD Button Scale", "${(s.hudScale * 100).toInt()}%", s.hudScale, 0.75f..1.25f) { v ->
                            onUpdateSettings { it.copy(hudScale = v) }
                        }
                        SettingSliderRow("Joystick Scale", "${(s.joystickScale * 100).toInt()}%", s.joystickScale, 0.75f..1.35f) { v ->
                            onUpdateSettings { it.copy(joystickScale = v) }
                        }
                        SettingSliderRow("Fire Button Scale", "${(s.fireButtonScale * 100).toInt()}%", s.fireButtonScale, 0.75f..1.35f) { v ->
                            onUpdateSettings { it.copy(fireButtonScale = v) }
                        }
                        SettingSliderRow("Button Opacity", "${(s.buttonOpacity * 100).toInt()}%", s.buttonOpacity, 0.45f..1.0f) { v ->
                            onUpdateSettings { it.copy(buttonOpacity = v) }
                        }
                        SettingToggleRow("Left-Handed HUD Layout", s.leftHandedHud) { v ->
                            onUpdateSettings {
                                it.copy(
                                    leftHandedHud = v,
                                    hudLayoutPreset = if (v) HudLayoutPreset.LEFT_HANDED else if (it.hudLayoutPreset == HudLayoutPreset.LEFT_HANDED) HudLayoutPreset.DEFAULT else it.hudLayoutPreset,
                                )
                            }
                        }
                    }

                    TacticalPanel(modifier = Modifier.fillMaxWidth()) {
                        Text("DESKTOP / KEYBOARD BINDINGS", style = MaterialTheme.typography.labelLarge, color = pal.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "WASD Move • Space Jump • Shift Sprint • C Crouch/Slide • F/Enter Fire • V/Q Melee • B Hold Breath (Scoped) • R Reload • G Grenade • I Inspect • E Interact • 1–4 Switch • Esc Pause",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary,
                        )
                    }
                }
                2 -> {
                    TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth()) {
                        Text("AUDIO MIXER", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                        Spacer(Modifier.height(8.dp))
                        SettingSliderRow("Music Volume", "${(s.musicVolume * 100).toInt()}%", s.musicVolume, 0f..1f) { v ->
                            onUpdateSettings { it.copy(musicVolume = v) }
                        }
                        SettingSliderRow("Sound Effects (SFX)", "${(s.sfxVolume * 100).toInt()}%", s.sfxVolume, 0f..1f) { v ->
                            onUpdateSettings { it.copy(sfxVolume = v) }
                        }
                        SettingSliderRow("Industrial Ambience", "${(s.ambienceVolume * 100).toInt()}%", s.ambienceVolume, 0f..1f) { v ->
                            onUpdateSettings { it.copy(ambienceVolume = v) }
                        }
                    }
                }
                else -> {
                    TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth()) {
                        Text("INTERFACE THEMES", style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            UiThemeId.entries.forEach { tId ->
                                val active = s.themeId == tId
                                val acc = Color(tId.accentHex)
                                val sec = Color(tId.secondaryHex)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(155.dp)
                                        .clip(ChamferSmall)
                                        .background(Brush.verticalGradient(listOf(acc.copy(alpha = 0.38f), sec.copy(alpha = 0.16f), Color(0xFF0A0F18))))
                                        .border(if (active) 2.5.dp else 1.dp, if (active) acc else pal.panelBorder, ChamferSmall)
                                        .clickable { onUpdateSettings { it.copy(themeId = tId) } }
                                        .padding(10.dp)
                                        .testTag("theme_${tId.name.lowercase()}"),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Box(modifier = Modifier.size(16.dp).background(acc, CutCornerShape(2.dp)))
                                        Box(modifier = Modifier.size(16.dp).background(sec, CutCornerShape(2.dp)))
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(tId.displayName, style = MaterialTheme.typography.labelLarge, color = Color.White, fontSize = 12.sp)
                                        if (active) Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = acc, fontWeight = FontWeight.Bold)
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
private fun QualityLevelSelectorRow(
    label: String,
    selected: QualityLevel,
    testTagPrefix: String,
    onSelect: (QualityLevel) -> Unit,
) {
    val pal = LocalTacticalPalette.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            QualityLevel.entries.forEach { q ->
                val active = selected == q
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(ChamferSmall)
                        .background(if (active) pal.secondary else pal.panelBg)
                        .border(1.dp, if (active) Color.White.copy(alpha = 0.7f) else pal.panelBorder, ChamferSmall)
                        .clickable { onSelect(q) }
                        .testTag("${testTagPrefix}_${q.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        q.label.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color(0xFF0A0E16) else pal.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val pal = LocalTacticalPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = pal.textPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = pal.primary,
                uncheckedThumbColor = Color(0xFF94A3B8),
                uncheckedTrackColor = Color(0xFF1E293B),
            ),
        )
    }
}

@Composable
private fun SettingSliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val pal = LocalTacticalPalette.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = pal.textPrimary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = pal.primary, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = pal.primaryBright,
                activeTrackColor = pal.primary,
                inactiveTrackColor = Color(0xFF1E293B),
            ),
        )
    }
}
