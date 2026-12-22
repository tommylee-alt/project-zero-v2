package com.example

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.KeyEvent
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.data.AppScreen
import com.example.game.engine.GameRenderer
import com.example.ui.components.ChamferSmall
import com.example.ui.screens.*
import com.example.ui.theme.LocalTacticalPalette
import com.example.ui.theme.ProjectZeroTheme

class MainActivity : ComponentActivity(), SensorEventListener {
    private val viewModel: GameViewModel by viewModels()
    private var glView: GLSurfaceView? = null
    private val keysDown = mutableSetOf<Int>()

    private var sensorManager: SensorManager? = null
    private var gyroSensor: Sensor? = null
    private var gyroRegistered = false
    private var lastGyroNs = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        applyImmersiveMode()

        sensorManager = getSystemService(SensorManager::class.java)
        gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.settings.gyroEnabled, state.screen) {
                syncGyroRegistration()
            }

            ProjectZeroTheme(themeId = state.settings.themeId) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Persistent live real-time OpenGL ES 3D viewport underneath EVERY screen
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(2)
                                preserveEGLContextOnPause = true
                                setRenderer(GameRenderer(viewModel.engine))
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                            }
                        },
                    )

                    when (state.screen) {
                        AppScreen.MAIN_MENU -> MainMenuScreen(
                            state = state,
                            onContinue = { viewModel.continueCampaign() },
                            onNewCampaign = { viewModel.navigate(AppScreen.CAMPAIGN) },
                            onNavigate = { viewModel.navigate(it) },
                            onTraining = { viewModel.launchTraining() },
                            onExitClick = { viewModel.setExitConfirm(true) },
                            onDismissExit = { viewModel.setExitConfirm(false) },
                            onConfirmExit = { finish() },
                        )
                        AppScreen.CAMPAIGN -> CampaignScreen(
                            state = state,
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                            onLaunchMission = { viewModel.launchCampaignMission(it) },
                        )
                        AppScreen.SURVIVAL_SETUP -> SurvivalSetupScreen(
                            state = state,
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                            onSelectMap = { viewModel.selectMap(it) },
                            onLaunchSurvival = { viewModel.launchSurvival(it) },
                        )
                        AppScreen.MAP_SELECT -> SurvivalSetupScreen(
                            state = state,
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                            onSelectMap = { viewModel.selectMap(it) },
                            onLaunchSurvival = { viewModel.launchSurvival(it) },
                        )
                        AppScreen.LOADOUT -> LoadoutScreen(
                            state = state,
                            onRotatePreview = { dx, dy -> viewModel.engine.addLookDelta(dx, dy) },
                            onZoomPreview = { delta -> viewModel.adjustPreviewZoom(delta) },
                            onSelectTab = { viewModel.setLoadoutTab(it) },
                            onSelectHero = { viewModel.selectHero(it) },
                            onSetHeroColor = { h, c -> viewModel.setHeroArmorColor(h, c) },
                            onInspectWeapon = { viewModel.inspectWeapon(it) },
                            onUnlockOrEquipWeapon = { viewModel.unlockOrEquipWeapon(it) },
                            onUpgradeWeapon = { viewModel.upgradeWeapon(it) },
                            onUnlockOrEquipSkin = { w, s -> viewModel.unlockOrEquipSkin(w, s) },
                            onUnlockOrEquipOptic = { w, o -> viewModel.unlockOrEquipOptic(w, o) },
                            onUnlockOrEquipMuzzle = { w, m -> viewModel.unlockOrEquipMuzzle(w, m) },
                            onUnlockOrEquipUnderbarrel = { w, u -> viewModel.unlockOrEquipUnderbarrel(w, u) },
                            onUnlockOrEquipMagazine = { w, mg -> viewModel.unlockOrEquipMagazine(w, mg) },
                            onUnlockOrEquipAccessory = { w, a -> viewModel.unlockOrEquipAccessory(w, a) },
                            onTestInRange = { w -> viewModel.launchRangeWithWeapon(w) },
                            onSelectMap = { viewModel.selectMap(it) },
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.SETTINGS -> SettingsScreen(
                            state = state,
                            onSelectTab = { viewModel.setSettingsTab(it) },
                            onApplyPreset = { viewModel.applyGraphicsPreset(it) },
                            onAutoRecommend = { viewModel.autoRecommendSettings() },
                            onUpdateSettings = { viewModel.updateSettings(it) },
                            onCustomizeHud = {
                                viewModel.setEditingHud(true)
                                viewModel.launchTraining()
                            },
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.ACHIEVEMENTS -> AchievementsScreen(
                            state = state,
                            getProgress = { id, p -> viewModel.getAchievementProgress(id, p) },
                            onClaim = { viewModel.claimAchievement(it) },
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.LEADERBOARDS -> LeaderboardsScreen(
                            state = state,
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                        )
                        AppScreen.MULTIPLAYER -> MultiplayerScreen(
                            onBack = { viewModel.navigate(AppScreen.MAIN_MENU) },
                            onLaunchSurvival = { viewModel.launchSurvival() },
                            onLaunchTraining = { viewModel.launchTraining() },
                        )
                        AppScreen.LOADING -> LoadingScreen(state = state)
                        AppScreen.PLAYING -> GameplayHud(
                            hud = state.hud,
                            settings = state.settings,
                            editingHud = state.editingHud,
                            onMoveInput = { x, y ->
                                viewModel.engine.moveInputX = x
                                viewModel.engine.moveInputY = y
                            },
                            onLookDelta = { dx, dy -> viewModel.engine.addLookDelta(dx, dy) },
                            onFireChanged = { viewModel.engine.setFireInput(it) },
                            onAdsChanged = { viewModel.engine.adsHeld = it },
                            onSprintChanged = { viewModel.engine.sprintHeld = it },
                            onCrouchSlide = { viewModel.engine.toggleCrouchSlide() },
                            onJump = { viewModel.engine.queueJump() },
                            onReload = { viewModel.engine.queueReload() },
                            onInspect = { viewModel.inspectWeaponInGame() },
                            onMelee = { viewModel.meleeInGame() },
                            onBreathChanged = { viewModel.setBreathHeld(it) },
                            onInteract = { viewModel.interactInGame() },
                            onGrenade = { viewModel.engine.queueGrenade() },
                            onSwitchWeapon = { viewModel.engine.selectWeapon(it) },
                            onSkipIntro = { viewModel.skipIntro() },
                            onPause = { viewModel.togglePause() },
                            onResume = { viewModel.resumeGame() },
                            onRestart = { viewModel.restartMatch() },
                            onCheckpointRetry = { viewModel.respawnCheckpoint() },
                            onNextMission = { viewModel.launchCampaignMission(it) },
                            onExitToMenu = { viewModel.navigate(AppScreen.MAIN_MENU) },
                            onSetEditingHud = { editing -> viewModel.setEditingHud(editing) },
                            onUpdateHudOffset = { key, xDp, yDp -> viewModel.updateCustomHudOffset(key, xDp, yDp) },
                            onResetHudOffsets = { viewModel.resetHudOffsets() },
                        )
                    }

                    // Toast Notification Banner
                    AnimatedVisibility(
                        visible = state.toastMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 12.dp),
                    ) {
                        val pal = LocalTacticalPalette.current
                        Box(
                            modifier = Modifier
                                .clip(ChamferSmall)
                                .background(pal.panelBgElevated)
                                .border(1.2.dp, pal.primary, ChamferSmall)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = (state.toastMessage ?: "").uppercase(),
                                style = MaterialTheme.typography.labelLarge,
                                color = pal.textPrimary,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun syncGyroRegistration() {
        val st = viewModel.uiState.value
        val shouldListen = st.settings.gyroEnabled && st.screen == AppScreen.PLAYING && gyroSensor != null
        if (shouldListen && !gyroRegistered) {
            lastGyroNs = 0L
            sensorManager?.registerListener(this, gyroSensor, SensorManager.SENSOR_DELAY_GAME)
            gyroRegistered = true
        } else if (!shouldListen && gyroRegistered) {
            sensorManager?.unregisterListener(this)
            gyroRegistered = false
            lastGyroNs = 0L
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_GYROSCOPE) return
        val st = viewModel.uiState.value
        if (!st.settings.gyroEnabled || st.screen != AppScreen.PLAYING || viewModel.engine.isPaused) {
            lastGyroNs = 0L
            return
        }
        val ts = event.timestamp
        if (lastGyroNs == 0L) {
            lastGyroNs = ts
            return
        }
        val dt = ((ts - lastGyroNs) * 1e-9f).coerceIn(0f, 0.05f)
        lastGyroNs = ts

        val rotation = getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val rx = event.values[0]
        val ry = event.values[1]
        val (yawRate, pitchRate) = when (rotation) {
            Surface.ROTATION_90 -> Pair(-rx, ry)
            Surface.ROTATION_270 -> Pair(rx, -ry)
            Surface.ROTATION_180 -> Pair(-ry, -rx)
            else -> Pair(ry, rx)
        }
        val sens = st.settings.gyroSensitivity
        val signY = if (st.settings.invertY) -1f else 1f
        viewModel.engine.addGyroDelta(yawRate * dt * sens, pitchRate * dt * sens * signY)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    // Hardware keyboard support for desktop/emulator play (WASD, Space, Shift, C, R, G, I, E, 1-4, Esc)
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (viewModel.uiState.value.screen != AppScreen.PLAYING) return super.onKeyDown(keyCode, event)
        if (viewModel.engine.introTimer > 0f && (keyCode == KeyEvent.KEYCODE_SPACE || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
            viewModel.skipIntro()
            return true
        }
        keysDown.add(keyCode)
        syncKeyboardMovement()
        when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> viewModel.engine.queueJump()
            KeyEvent.KEYCODE_R -> viewModel.engine.queueReload()
            KeyEvent.KEYCODE_G -> viewModel.engine.queueGrenade()
            KeyEvent.KEYCODE_I -> viewModel.inspectWeaponInGame()
            KeyEvent.KEYCODE_E -> viewModel.interactInGame()
            KeyEvent.KEYCODE_V, KeyEvent.KEYCODE_Q -> viewModel.meleeInGame()
            KeyEvent.KEYCODE_B -> viewModel.setBreathHeld(true)
            KeyEvent.KEYCODE_C -> viewModel.engine.toggleCrouchSlide()
            KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> viewModel.engine.sprintHeld = true
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_ENTER -> viewModel.engine.setFireInput(true)
            KeyEvent.KEYCODE_ESCAPE -> viewModel.togglePause()
            KeyEvent.KEYCODE_1 -> viewModel.engine.loadout.getOrNull(0)?.let { viewModel.engine.selectWeapon(it) }
            KeyEvent.KEYCODE_2 -> viewModel.engine.loadout.getOrNull(1)?.let { viewModel.engine.selectWeapon(it) }
            KeyEvent.KEYCODE_3 -> viewModel.engine.loadout.getOrNull(2)?.let { viewModel.engine.selectWeapon(it) }
            KeyEvent.KEYCODE_4 -> viewModel.engine.loadout.getOrNull(3)?.let { viewModel.engine.selectWeapon(it) }
        }
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        keysDown.remove(keyCode)
        if (viewModel.uiState.value.screen == AppScreen.PLAYING) {
            syncKeyboardMovement()
            when (keyCode) {
                KeyEvent.KEYCODE_SHIFT_LEFT, KeyEvent.KEYCODE_SHIFT_RIGHT -> viewModel.engine.sprintHeld = false
                KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_ENTER -> viewModel.engine.setFireInput(false)
                KeyEvent.KEYCODE_B -> viewModel.setBreathHeld(false)
            }
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun syncKeyboardMovement() {
        var x = 0f; var y = 0f
        if (KeyEvent.KEYCODE_A in keysDown || KeyEvent.KEYCODE_DPAD_LEFT in keysDown) x -= 1f
        if (KeyEvent.KEYCODE_D in keysDown || KeyEvent.KEYCODE_DPAD_RIGHT in keysDown) x += 1f
        if (KeyEvent.KEYCODE_W in keysDown || KeyEvent.KEYCODE_DPAD_UP in keysDown) y += 1f
        if (KeyEvent.KEYCODE_S in keysDown || KeyEvent.KEYCODE_DPAD_DOWN in keysDown) y -= 1f
        viewModel.engine.moveInputX = x
        viewModel.engine.moveInputY = y
    }

    private fun applyImmersiveMode() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyImmersiveMode()
        }
    }

    override fun onResume() {
        super.onResume()
        applyImmersiveMode()
        glView?.onResume()
        syncGyroRegistration()
    }

    override fun onPause() {
        super.onPause()
        if (gyroRegistered) {
            sensorManager?.unregisterListener(this)
            gyroRegistered = false
        }
        lastGyroNs = 0L
        glView?.onPause()
    }
}
