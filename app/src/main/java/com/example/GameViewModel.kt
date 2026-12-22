package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.audio.SoundEngine
import com.example.game.data.*
import com.example.game.engine.GameEngine
import com.example.game.engine.RenderMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repo = ProgressionRepository(application)
    val sound = SoundEngine(application)

    private val _uiState = MutableStateFlow(
        UiState(
            progress = repo.loadProgress(),
            settings = repo.loadSettings(),
        )
    )
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    val engine: GameEngine = GameEngine(
        sound = sound,
        onVibrate = { ms -> triggerHaptic(ms) },
        onMatchFinished = { outcome -> handleMatchOutcome(outcome) },
    )

    init {
        engine.settings = _uiState.value.settings
        engine.progress = _uiState.value.progress
        applyAudioVolumes(_uiState.value.settings)
        syncPreview()
        // Smooth 30Hz HUD snapshot polling loop during active gameplay
        viewModelScope.launch {
            while (true) {
                if (_uiState.value.screen == AppScreen.PLAYING) {
                    val snap = engine.buildHudSnapshot()
                    _uiState.update { it.copy(hud = snap) }
                }
                delay(33L)
            }
        }
    }

    fun navigate(screen: AppScreen) {
        sound.playUiClick()
        _uiState.update {
            it.copy(
                screen = screen,
                exitConfirmOpen = false,
                editingHud = if (screen == AppScreen.PLAYING) it.editingHud else false,
            )
        }
        when (screen) {
            AppScreen.MAIN_MENU -> engine.stopToMenu()
            AppScreen.LOADOUT -> {
                syncPreview()
                engine.renderMode = if (_uiState.value.loadoutTab == 1) RenderMode.WEAPON_PREVIEW else RenderMode.HERO_PREVIEW
                sound.setGameplayActive(false)
            }
            AppScreen.PLAYING -> {
                engine.renderMode = RenderMode.GAMEPLAY
                sound.setGameplayActive(true)
            }
            else -> {
                if (engine.renderMode == RenderMode.GAMEPLAY) engine.stopToMenu()
                else engine.renderMode = RenderMode.MENU_CINEMATIC
            }
        }
    }

    fun continueCampaign() {
        val last = _uiState.value.progress.lastCampaignMissionId.coerceIn(1, CampaignData.missions.size)
        launchCampaignMission(last)
    }

    fun launchCampaignMission(missionId: Int) {
        val mission = CampaignData.missions.firstOrNull { it.id == missionId } ?: CampaignData.missions.first()
        startWithLoading(
            mode = GameMode.CAMPAIGN,
            mission = mission,
            mapId = mission.mapId,
            title = "${mission.code} // ${mission.title.uppercase()}",
            objectives = mission.objectives,
        )
    }

    fun launchSurvival(mapId: MapId = _uiState.value.progress.selectedMap) {
        updateProgress { it.copy(selectedMap = mapId) }
        startWithLoading(
            mode = GameMode.SURVIVAL,
            mission = null,
            mapId = mapId,
            title = "SURVIVAL // ${mapId.displayName.uppercase()}",
            objectives = listOf(
                "Eliminate Endless Robot Waves",
                "Defeat ZERO-TITAN Every 5th Wave",
                "Beat High Score: ${_uiState.value.progress.survivalBestScore}",
            ),
        )
    }

    fun launchTraining() {
        startWithLoading(
            mode = GameMode.TRAINING,
            mission = null,
            mapId = MapId.SECTOR_07,
            title = "TRAINING // SECTOR 07",
            objectives = listOf(
                "Test Weapons, ADS, & Sliding",
                "Aim for Red Optics for Critical Hits",
                "Practice Grenades & Cover Timing",
            ),
        )
    }

    private fun startWithLoading(
        mode: GameMode,
        mission: CampaignMission?,
        mapId: MapId,
        title: String,
        objectives: List<String>,
    ) {
        sound.playUiClick()
        val tip = CampaignData.tips.random()
        _uiState.update {
            it.copy(
                screen = AppScreen.LOADING,
                selectedMode = mode,
                selectedMissionId = mission?.id ?: it.selectedMissionId,
                loadingProgress = 0f,
                loadingTitle = title,
                loadingObjectives = objectives,
                loadingTip = tip,
            )
        }
        viewModelScope.launch {
            var p = 0f
            while (p < 1f) {
                delay(45L)
                p = (p + 0.08f).coerceAtMost(1f)
                _uiState.update { it.copy(loadingProgress = p) }
            }
            val s = _uiState.value
            engine.startMatch(
                mode = mode,
                mission = mission,
                mapId = mapId,
                hero = s.progress.selectedHero,
                chosenLoadout = s.progress.selectedLoadout,
                playerProgress = s.progress,
                gameSettings = s.settings,
            )
            if (s.editingHud) {
                engine.isPaused = true
                engine.setFireInput(false)
                engine.setBreathInput(false)
            }
            _uiState.update {
                it.copy(
                    screen = AppScreen.PLAYING,
                    hud = engine.buildHudSnapshot(),
                )
            }
        }
    }

    fun togglePause() {
        sound.playUiClick()
        engine.isPaused = !engine.isPaused
        engine.setFireInput(false)
        engine.setBreathInput(false)
        if (!engine.isPaused) {
            _uiState.update { it.copy(editingHud = false, hud = engine.buildHudSnapshot()) }
        } else {
            _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
        }
    }

    fun resumeGame() {
        sound.playUiClick()
        engine.isPaused = false
        _uiState.update { it.copy(editingHud = false, hud = engine.buildHudSnapshot()) }
    }

    fun restartMatch() {
        val st = _uiState.value
        when (st.selectedMode) {
            GameMode.CAMPAIGN -> launchCampaignMission(st.selectedMissionId)
            GameMode.SURVIVAL -> launchSurvival(st.progress.selectedMap)
            GameMode.TRAINING -> launchTraining()
        }
    }

    fun respawnCheckpoint() {
        sound.playUiClick()
        engine.respawnAtCheckpoint()
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    fun skipIntro() {
        engine.skipIntro()
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    fun inspectWeaponInGame() {
        engine.queueInspect()
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    fun meleeInGame() {
        engine.queueMelee()
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    fun setBreathHeld(held: Boolean) {
        engine.setBreathInput(held)
    }

    fun setEditingHud(editing: Boolean) {
        sound.playUiClick()
        if (editing) {
            engine.setFireInput(false)
            engine.setBreathInput(false)
            engine.isPaused = true
        }
        _uiState.update { it.copy(editingHud = editing, hud = engine.buildHudSnapshot()) }
    }

    fun updateCustomHudOffset(key: String, xDp: Float, yDp: Float) {
        updateSettings { s ->
            val clamped = HudOffset(xDp.coerceIn(-280f, 280f), yDp.coerceIn(-200f, 200f))
            s.copy(customHudOffsets = s.customHudOffsets + (key to clamped))
        }
    }

    fun resetHudOffsets() {
        sound.playUiClick()
        updateSettings {
            it.copy(
                customHudOffsets = emptyMap(),
                hudScale = 1.0f,
                joystickScale = 1.0f,
                fireButtonScale = 1.0f,
            )
        }
        showToast("HUD layout reset to default")
    }

    fun adjustPreviewZoom(delta: Float) {
        engine.adjustPreviewZoom(delta)
    }

    fun launchRangeWithWeapon(weapon: WeaponId) {
        val p = _uiState.value.progress
        if (weapon in p.unlockedWeapons) {
            val current = p.selectedLoadout.toMutableList()
            current.remove(weapon)
            current.add(0, weapon)
            if (current.size > 4) current.removeAt(current.lastIndex)
            updateProgress { it.copy(selectedLoadout = current) }
        } else {
            showToast("Previewing ${weapon.shortName} in Training Range")
        }
        launchTraining()
        if (weapon !in p.unlockedWeapons) {
            viewModelScope.launch {
                delay(700L)
                engine.selectWeapon(weapon)
            }
        }
    }

    fun interactInGame() {
        engine.queueInteract()
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    fun setExitConfirm(open: Boolean) {
        sound.playUiClick()
        _uiState.update { it.copy(exitConfirmOpen = open) }
    }

    fun selectHero(hero: HeroId) {
        sound.playUiClick()
        updateProgress { it.copy(selectedHero = hero) }
        syncPreview()
    }

    fun setHeroArmorColor(hero: HeroId, colorHex: Long) {
        sound.playUiClick()
        updateProgress {
            it.copy(heroArmorColors = it.heroArmorColors + (hero to colorHex))
        }
        syncPreview()
    }

    fun inspectWeapon(weapon: WeaponId) {
        sound.playUiClick()
        _uiState.update { it.copy(inspectingWeapon = weapon) }
        engine.previewWeapon = weapon
        if (_uiState.value.screen == AppScreen.LOADOUT && _uiState.value.loadoutTab == 1) {
            engine.renderMode = RenderMode.WEAPON_PREVIEW
        }
    }

    fun unlockOrEquipWeapon(weapon: WeaponId) {
        val p = _uiState.value.progress
        if (weapon in p.unlockedWeapons) {
            val current = p.selectedLoadout.toMutableList()
            if (weapon in current) {
                current.remove(weapon)
                current.add(0, weapon)
            } else {
                current.add(0, weapon)
                if (current.size > 4) current.removeAt(current.lastIndex)
            }
            sound.playUiClick()
            updateProgress { it.copy(selectedLoadout = current) }
            showToast("${weapon.shortName} equipped to Slot 1")
            syncPreview()
        } else {
            if (p.credits < weapon.unlockCost) {
                showToast("Need ${weapon.unlockCost} credits")
                return
            }
            sound.playPickup()
            updateProgress {
                val newUnlocked = it.unlockedWeapons + weapon
                val newLoadout = (listOf(weapon) + it.selectedLoadout).distinct().take(4)
                it.copy(
                    credits = it.credits - weapon.unlockCost,
                    unlockedWeapons = newUnlocked,
                    selectedLoadout = newLoadout,
                )
            }
            showToast("Unlocked ${weapon.displayName}!")
            syncPreview()
        }
    }

    fun upgradeWeapon(weapon: WeaponId) {
        val p = _uiState.value.progress
        if (weapon !in p.unlockedWeapons) return
        val lvl = p.weaponLevels[weapon] ?: 1
        if (lvl >= 5) {
            showToast("Max level reached")
            return
        }
        val cost = 200 * lvl
        if (p.credits < cost) {
            showToast("Need $cost credits")
            return
        }
        sound.playPickup()
        updateProgress {
            it.copy(
                credits = it.credits - cost,
                weaponLevels = it.weaponLevels + (weapon to (lvl + 1)),
            )
        }
        showToast("${weapon.shortName} upgraded to LV ${lvl + 1}")
    }

    fun unlockOrEquipSkin(weapon: WeaponId, skin: WeaponSkin) {
        val p = _uiState.value.progress
        if (skin in p.unlockedSkins) {
            sound.playUiClick()
            updateProgress { it.copy(weaponSkins = it.weaponSkins + (weapon to skin)) }
            showToast("Applied ${skin.displayName}")
        } else if (p.credits >= skin.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - skin.cost,
                    unlockedSkins = it.unlockedSkins + skin,
                    weaponSkins = it.weaponSkins + (weapon to skin),
                )
            }
            showToast("Unlocked ${skin.displayName}")
        } else {
            showToast("Need ${skin.cost} credits")
        }
    }

    fun unlockOrEquipAttachment(weapon: WeaponId, att: WeaponAttachment) {
        val p = _uiState.value.progress
        if (att in p.unlockedAttachments) {
            sound.playUiClick()
            updateProgress { it.copy(weaponAttachments = it.weaponAttachments + (weapon to att)) }
            showToast("Mounted ${att.displayName}")
        } else if (p.credits >= att.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - att.cost,
                    unlockedAttachments = it.unlockedAttachments + att,
                    weaponAttachments = it.weaponAttachments + (weapon to att),
                )
            }
            showToast("Unlocked ${att.displayName}")
        } else {
            showToast("Need ${att.cost} credits")
        }
    }

    fun unlockOrEquipOptic(weapon: WeaponId, optic: OpticAttachment) {
        val p = _uiState.value.progress
        val cur = p.getWeaponConfig(weapon)
        if (optic in p.unlockedOptics) {
            sound.playUiClick()
            updateProgress { it.copy(weaponConfigs = it.weaponConfigs + (weapon to cur.copy(optic = optic))) }
            showToast("Mounted ${optic.displayName}")
        } else if (p.credits >= optic.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - optic.cost,
                    unlockedOptics = it.unlockedOptics + optic,
                    weaponConfigs = it.weaponConfigs + (weapon to cur.copy(optic = optic)),
                )
            }
            showToast("Unlocked ${optic.displayName}")
        } else {
            showToast("Need ${optic.cost} credits")
        }
    }

    fun unlockOrEquipMuzzle(weapon: WeaponId, muzzle: MuzzleAttachment) {
        val p = _uiState.value.progress
        val cur = p.getWeaponConfig(weapon)
        if (muzzle in p.unlockedMuzzles) {
            sound.playUiClick()
            updateProgress { it.copy(weaponConfigs = it.weaponConfigs + (weapon to cur.copy(muzzle = muzzle))) }
            showToast("Mounted ${muzzle.displayName}")
        } else if (p.credits >= muzzle.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - muzzle.cost,
                    unlockedMuzzles = it.unlockedMuzzles + muzzle,
                    weaponConfigs = it.weaponConfigs + (weapon to cur.copy(muzzle = muzzle)),
                )
            }
            showToast("Unlocked ${muzzle.displayName}")
        } else {
            showToast("Need ${muzzle.cost} credits")
        }
    }

    fun unlockOrEquipUnderbarrel(weapon: WeaponId, grip: UnderbarrelAttachment) {
        val p = _uiState.value.progress
        val cur = p.getWeaponConfig(weapon)
        if (grip in p.unlockedUnderbarrels) {
            sound.playUiClick()
            updateProgress { it.copy(weaponConfigs = it.weaponConfigs + (weapon to cur.copy(underbarrel = grip))) }
            showToast("Mounted ${grip.displayName}")
        } else if (p.credits >= grip.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - grip.cost,
                    unlockedUnderbarrels = it.unlockedUnderbarrels + grip,
                    weaponConfigs = it.weaponConfigs + (weapon to cur.copy(underbarrel = grip)),
                )
            }
            showToast("Unlocked ${grip.displayName}")
        } else {
            showToast("Need ${grip.cost} credits")
        }
    }

    fun unlockOrEquipMagazine(weapon: WeaponId, mag: MagazineAttachment) {
        val p = _uiState.value.progress
        val cur = p.getWeaponConfig(weapon)
        if (mag in p.unlockedMagazines) {
            sound.playUiClick()
            updateProgress { it.copy(weaponConfigs = it.weaponConfigs + (weapon to cur.copy(magazine = mag))) }
            showToast("Equipped ${mag.displayName}")
        } else if (p.credits >= mag.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - mag.cost,
                    unlockedMagazines = it.unlockedMagazines + mag,
                    weaponConfigs = it.weaponConfigs + (weapon to cur.copy(magazine = mag)),
                )
            }
            showToast("Unlocked ${mag.displayName}")
        } else {
            showToast("Need ${mag.cost} credits")
        }
    }

    fun unlockOrEquipAccessory(weapon: WeaponId, acc: AccessoryAttachment) {
        val p = _uiState.value.progress
        val cur = p.getWeaponConfig(weapon)
        if (acc in p.unlockedAccessories) {
            sound.playUiClick()
            updateProgress { it.copy(weaponConfigs = it.weaponConfigs + (weapon to cur.copy(accessory = acc))) }
            showToast("Mounted ${acc.displayName}")
        } else if (p.credits >= acc.cost) {
            sound.playPickup()
            updateProgress {
                it.copy(
                    credits = it.credits - acc.cost,
                    unlockedAccessories = it.unlockedAccessories + acc,
                    weaponConfigs = it.weaponConfigs + (weapon to cur.copy(accessory = acc)),
                )
            }
            showToast("Unlocked ${acc.displayName}")
        } else {
            showToast("Need ${acc.cost} credits")
        }
    }

    fun selectMap(mapId: MapId) {
        sound.playUiClick()
        updateProgress { it.copy(selectedMap = mapId) }
    }

    fun setSettingsTab(tab: Int) {
        sound.playUiClick()
        _uiState.update { it.copy(settingsTab = tab) }
    }

    fun setLoadoutTab(tab: Int) {
        sound.playUiClick()
        _uiState.update { it.copy(loadoutTab = tab) }
        if (_uiState.value.screen == AppScreen.LOADOUT) {
            syncPreview()
            engine.renderMode = if (tab == 1) RenderMode.WEAPON_PREVIEW else RenderMode.HERO_PREVIEW
        }
    }

    fun updateSettings(transform: (GameSettings) -> GameSettings) {
        val next = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = next) }
        engine.settings = next
        applyAudioVolumes(next)
        repo.saveSettings(next)
    }

    fun applyGraphicsPreset(preset: GraphicsPreset) {
        sound.playUiClick()
        val (shadowQ, texQ, fxQ, adaptive) = when (preset) {
            GraphicsPreset.LOW -> Quad(QualityLevel.OFF, QualityLevel.LOW, QualityLevel.LOW, true)
            GraphicsPreset.MEDIUM -> Quad(QualityLevel.LOW, QualityLevel.MEDIUM, QualityLevel.MEDIUM, true)
            GraphicsPreset.HIGH -> Quad(QualityLevel.MEDIUM, QualityLevel.HIGH, QualityLevel.HIGH, true)
            GraphicsPreset.ULTRA -> Quad(QualityLevel.HIGH, QualityLevel.HIGH, QualityLevel.HIGH, false)
        }
        updateSettings {
            it.copy(
                graphicsPreset = preset,
                resolutionScale = preset.resolutionScale,
                shadowsEnabled = preset.shadowsEnabled,
                shadowQuality = shadowQ,
                textureQuality = texQ,
                effectsQuality = fxQ,
                adaptiveResolution = adaptive,
                antiAliasing = preset.antiAliasing,
                motionBlur = preset.motionBlur,
            )
        }
        showToast("Graphics preset: ${preset.displayName}")
    }

    fun autoRecommendSettings() {
        val ctx = getApplication<Application>()
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val cores = Runtime.getRuntime().availableProcessors()
        val preset = when {
            totalRamMb >= 7500L && cores >= 8 -> GraphicsPreset.ULTRA
            totalRamMb >= 5000L && cores >= 6 -> GraphicsPreset.HIGH
            totalRamMb >= 3000L && cores >= 4 -> GraphicsPreset.MEDIUM
            else -> GraphicsPreset.LOW
        }
        applyGraphicsPreset(preset)
        showToast("Recommended: ${preset.displayName} (${totalRamMb / 1024}GB • ${cores} cores)")
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    fun claimAchievement(def: AchievementDef) {
        val p = _uiState.value.progress
        if (def.id in p.claimedAchievements) return
        if (getAchievementProgress(def.id, p) < def.target) return
        sound.playVictory()
        updateProgress {
            it.copy(
                credits = it.credits + def.rewardCredits,
                claimedAchievements = it.claimedAchievements + def.id,
            )
        }
        showToast("+${def.rewardCredits} Credits claimed!")
    }

    fun getAchievementProgress(id: String, p: PlayerProgress): Int = when (id) {
        "first_blood", "hunter_25", "slayer_100" -> p.totalKills
        "mission_1" -> if (p.missionsCompleted.containsKey(1)) 1 else 0
        "campaign_all" -> p.missionsCompleted.size
        "headshots_15" -> p.totalHeadshots
        "survival_5" -> p.survivalBestWave
        "boss_killer" -> p.totalBossKills
        "arsenal" -> p.unlockedWeapons.size
        else -> 0
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2000L)
            if (_uiState.value.toastMessage == msg) _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun handleMatchOutcome(outcome: MatchOutcome) {
        val mode = _uiState.value.selectedMode
        val missionId = _uiState.value.selectedMissionId
        updateProgress { old ->
            var newXp = old.xp + outcome.xpEarned
            var newLvl = old.level
            while (newXp >= 250 + (newLvl - 1) * 180) {
                newXp -= 250 + (newLvl - 1) * 180
                newLvl++
            }
            val newMissions = if (mode == GameMode.CAMPAIGN && outcome.victory) {
                val prev = old.missionsCompleted[missionId] ?: 0
                old.missionsCompleted + (missionId to maxOf(prev, outcome.starsEarned))
            } else old.missionsCompleted

            val nextLast = if (mode == GameMode.CAMPAIGN && outcome.victory && outcome.nextMissionId != null) {
                outcome.nextMissionId
            } else old.lastCampaignMissionId

            old.copy(
                level = newLvl,
                xp = newXp,
                credits = old.credits + outcome.creditsEarned,
                cores = old.cores + outcome.coresEarned,
                totalKills = old.totalKills + outcome.kills,
                totalHeadshots = old.totalHeadshots + outcome.headshots,
                totalBossKills = old.totalBossKills + engine.bossKills,
                missionsCompleted = newMissions,
                survivalBestWave = if (mode == GameMode.SURVIVAL) maxOf(old.survivalBestWave, outcome.waveReached) else old.survivalBestWave,
                survivalBestScore = if (mode == GameMode.SURVIVAL) maxOf(old.survivalBestScore, outcome.score) else old.survivalBestScore,
                lastCampaignMissionId = nextLast,
                matchesPlayed = old.matchesPlayed + 1,
            )
        }
        _uiState.update { it.copy(hud = engine.buildHudSnapshot()) }
    }

    private fun updateProgress(transform: (PlayerProgress) -> PlayerProgress) {
        val next = transform(_uiState.value.progress)
        _uiState.update { it.copy(progress = next) }
        engine.progress = next
        repo.saveProgress(next)
    }

    private fun syncPreview() {
        val st = _uiState.value
        val p = st.progress
        engine.previewHero = p.selectedHero
        engine.previewAccentHex = p.heroArmorColors[p.selectedHero] ?: p.selectedHero.armorAccentHex
        engine.previewWeapon = if (st.loadoutTab == 1) st.inspectingWeapon else (p.selectedLoadout.firstOrNull() ?: WeaponId.ASSAULT_RIFLE)
    }

    private fun applyAudioVolumes(s: GameSettings) {
        sound.musicVolume = s.musicVolume
        sound.sfxVolume = s.sfxVolume
        sound.ambienceVolume = s.ambienceVolume
    }

    private fun triggerHaptic(ms: Long) {
        runCatching {
            val ctx = getApplication<Application>()
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vib?.vibrate(ms)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sound.release()
    }
}
