package com.example.game.engine

import com.example.game.audio.SoundEngine
import com.example.game.data.*
import kotlin.math.*
import kotlin.random.Random

enum class RenderMode {
    MENU_CINEMATIC,
    HERO_PREVIEW,
    WEAPON_PREVIEW,
    GAMEPLAY,
}

enum class EnemyAiState {
    IDLE,
    PATROL,
    ALERT,
    ADVANCE,
    SEEK_COVER,
    FLANK,
    TELEGRAPH,
    ATTACK,
    RETREAT,
    STAGGER,
    DEAD,
}

class ActiveEnemy(
    val id: Int,
    val type: EnemyType,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float,
    var health: Float,
    val maxHealth: Float,
) {
    var state: EnemyAiState = EnemyAiState.PATROL
    var stateTimer: Float = 0.8f + Random.nextFloat() * 1.4f
    var fireTimer: Float = 0.9f + Random.nextFloat() * 1.2f
    var strafeDir: Float = if (Random.nextBoolean()) 1f else -1f
    var hurtFlash: Float = 0f
    var walkCycle: Float = Random.nextFloat() * 6.28f
    var telegraphProgress: Float = 0f
    var deathTimer: Float = 0f
    var alerted: Boolean = false
    var staggerTimer: Float = 0f
    var retreatCooldown: Float = 0f
    var coverX: Float = x
    var coverZ: Float = z
    var hasCoverTarget: Boolean = false
    var bossPhase: Int = 1
    var bossAttackCycle: Int = 0
    var bossSlamTimer: Float = 6.5f
    var bossOverheatTimer: Float = 0f
    var bossStepTimer: Float = 0.7f
    var muzzleFlash: Float = 0f
    var chargeSoundPlayed: Boolean = false
    var patrolAngle: Float = Random.nextFloat() * 6.28f
    var stuckTimer: Float = 0f
    var lastCheckX: Float = x
    var lastCheckZ: Float = z
    var stepSoundTimer: Float = 0.35f + Random.nextFloat() * 0.35f
    var recoilKick: Float = 0f
    var isTrainingTarget: Boolean = false
    var isMovingTarget: Boolean = false
    var targetBaseX: Float = x
    var targetBaseZ: Float = z
    var targetPatrolSpan: Float = 0f
    var targetPatrolSpeed: Float = 1.6f
    var targetPhase: Float = Random.nextFloat() * 6.28f
}

class ActiveProjectile(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val isPlayer: Boolean,
    val isExplosive: Boolean,
    val isGrenade: Boolean,
    val damage: Float,
    val splashRadius: Float,
    val r: Float, val g: Float, val b: Float,
    var life: Float,
)

class PooledTracer {
    var active = false
    var x0 = 0f; var y0 = 0f; var z0 = 0f
    var x1 = 0f; var y1 = 0f; var z1 = 0f
    var r = 1f; var g = 0.7f; var b = 0.2f
    var life = 0f; var maxLife = 0.1f
}

class PooledParticle {
    var active = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var size = 0.15f
    var r = 1f; var g = 0.6f; var b = 0.2f
    var life = 0f; var maxLife = 0.5f
    var gravity = 9.8f
}

class PooledCasing {
    var active = false
    var x = 0f; var y = 0f; var z = 0f
    var vx = 0f; var vy = 0f; var vz = 0f
    var rotX = 0f; var rotZ = 0f
    var r = 0.85f; var g = 0.68f; var b = 0.26f
    var life = 0f
    var bounced = false
}

class PooledDecal {
    var active = false
    var x = 0f; var y = 0.04f; var z = 0f
    var size = 0.4f
    var alpha = 0.8f
}

class PooledShockwave {
    var active = false
    var x = 0f; var y = 0.12f; var z = 0f
    var radius = 0.5f
    var maxRadius = 10f
    var speed = 14f
    var r = 1f; var g = 0.4f; var b = 0.1f
    var isBossAttack = false
    var damagedPlayer = false
}

class ActivePickup(
    val id: Int,
    var x: Float,
    var y: Float,
    var z: Float,
    val isHealth: Boolean,
    var active: Boolean = true,
    var respawnTimer: Float = 0f,
)

class ActiveAircraft(
    var x: Float,
    var y: Float,
    var z: Float,
    var speed: Float,
    var dir: Float,
    val scale: Float,
)

class GameEngine(
    private val sound: SoundEngine,
    private val onVibrate: (Long) -> Unit,
    private val onMatchFinished: (MatchOutcome) -> Unit,
) {
    @Volatile var renderMode: RenderMode = RenderMode.MENU_CINEMATIC
    @Volatile var previewHero: HeroId = HeroId.RANGER
    @Volatile var previewWeapon: WeaponId = WeaponId.ASSAULT_RIFLE
    @Volatile var previewAccentHex: Long = HeroId.RANGER.armorAccentHex
    @Volatile var previewYaw: Float = 0.55f
    @Volatile var previewPitch: Float = 0.08f
    @Volatile var previewZoom: Float = 1.0f
    @Volatile var worldTime: Float = 0f

    // Current match configuration
    @Volatile var currentMap: MapLayout = GameMaps.buildLayout(MapId.SECTOR_07)
    var currentMode: GameMode = GameMode.CAMPAIGN
    var currentMission: CampaignMission? = CampaignData.missions.first()
    var activeHero: HeroId = HeroId.RANGER
    var settings: GameSettings = GameSettings()
    var progress: PlayerProgress = PlayerProgress()

    // Player physics & inertia
    var playerX = 0f
    var playerY = 0f
    var playerZ = 24f
    private var playerVx = 0f
    private var playerVz = 0f
    var playerVy = 0f
    var playerYaw = 0f
    var playerPitch = 0f
    var isGrounded = true
    var landingDip = 0f
    var strafeTilt = 0f
    var swayX = 0f
    var swayY = 0f
    var playerHealth = 100f
    var playerMaxHealth = 100f
    var playerArmor = 100f
    var playerMaxArmor = 100f
    private var lastDamageTakenTimer = 0f
    private var footstepTimer = 0f
    private var motionBlurStrength = 0f

    // Input state
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var firingHeld = false
    @Volatile var adsHeld = false
    @Volatile var sprintHeld = false
    @Volatile var crouchHeld = false

    var slideTimer = 0f
    private var slideCooldown = 0f
    private var slideDirX = 0f
    private var slideDirZ = 0f
    private var jumpQueued = false
    private var reloadQueued = false
    private var grenadeQueued = false
    private var inspectQueued = false
    private var interactQueued = false
    private var meleeQueued = false
    private var switchWeaponQueued: WeaponId? = null

    // Trigger buffering & fire-mode state
    private var fireBufferTimer = 0f
    private var semiTriggerReleased = true
    private var emptyClickCooldown = 0f

    // Weapon state
    var loadout: List<WeaponId> = listOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL)
    var activeWeapon: WeaponId = WeaponId.ASSAULT_RIFLE
    private val magAmmo = mutableMapOf<WeaponId, Int>()
    private val reserveAmmo = mutableMapOf<WeaponId, Int>()
    private var fireCooldown = 0f
    var isReloading = false
    var reloadTimer = 0f
    var reloadDuration = 1.5f
    var reloadStage = ""
    private var reloadCueMask = 0
    private var shellInsertTimer = 0f
    var isInspecting = false
    var inspectTimer = 0f
    val inspectDuration = 1.9f
    var isMeleeing = false
    var meleeTimer = 0f
    private var meleeCooldown = 0f
    private val meleeDuration = 0.34f
    private val meleeCooldownDuration = 0.72f
    private var meleeHitDone = false
    var adsTransition = 0f
    private var lastAdsState = false
    var breathHeld = false
    var breathStamina = 1.0f
    private var breathSoundPlayed = false
    var scopeSwayPhase = 0f
    var scopeSwayX = 0f
    var scopeSwayY = 0f
    var weaponKick = 0f
    var weaponMuzzleFlash = 0f
    var muzzleLightX = 0f; var muzzleLightY = 0f; var muzzleLightZ = 0f
    var muzzleLightIntensity = 0f
    var muzzleLightR = 1f; var muzzleLightG = 0.65f; var muzzleLightB = 0.2f
    var recoilPitchOffset = 0f
    var recoilYawOffset = 0f
    var screenShakeAmount = 0f
    var walkBobTime = 0f
    var weaponSwitchAnim = 0f
    var currentFov = 74f
    var currentCrosshairSpread = 1f

    // Grenades
    var grenades = 3
    var maxGrenades = 3

    // Feedback & Cinematics
    var hitMarkerAlpha = 0f
    var hitMarkerCrit = false
    var hitDamageValue = 0
    var hitDamageAlpha = 0f
    var targetedEnemyName: String? = null
    var targetedEnemyHealthFraction = 0f
    var targetedEnemyIsBoss = false
    var damageFlashAlpha = 0f
    var damageAngleRad = 0f
    var killFeedText = ""
    private var killFeedTimer = 0f
    var waveBannerText: String? = null
    private var waveBannerTimer = 0f
    var interactPrompt: String? = null
    var introTimer = 0f
    var introDuration = 2.6f
    var introTitle = ""
    var introSubtitle = ""
    var introCamX = 0f; var introCamY = 4f; var introCamZ = 20f
    var introLookX = 0f; var introLookY = 2f; var introLookZ = 0f
    private var tutorialTimer = 0f
    var tutorialHint: String? = null

    // Match tracking & Checkpoints
    var isPaused = false
    var matchOutcome: MatchOutcome? = null
    var waveIndex = 1
    var totalWaves = 3
    var checkpointWave = 1
    private var waveClearDelay = 0f
    var score = 0
    var combo = 1
    private var comboTimer = 0f
    var kills = 0
    var headshots = 0
    var bossKills = 0
    var trainingShots = 0
    var trainingHits = 0
    var trainingHeadshots = 0
    private var nextEnemyId = 1
    private var gunAlertRadius = 0f

    // Dynamic world entities & pre-allocated Object Pools (zero GC churn!)
    val entityLock = Any()
    val enemies = mutableListOf<ActiveEnemy>()
    val projectiles = mutableListOf<ActiveProjectile>()
    val pickups = mutableListOf<ActivePickup>()
    val aircraft = mutableListOf<ActiveAircraft>()

    val particlePool = Array(160) { PooledParticle() }
    val tracerPool = Array(36) { PooledTracer() }
    val casingPool = Array(28) { PooledCasing() }
    val decalPool = Array(32) { PooledDecal() }
    val shockwavePool = Array(10) { PooledShockwave() }
    private var particleCursor = 0
    private var tracerCursor = 0
    private var casingCursor = 0
    private var decalCursor = 0
    private var shockwaveCursor = 0

    // Perf telemetry
    private var fpsCounter = 0
    private var fpsTimer = 0f
    var currentFps = 60
    @Volatile var lastCulledCount = 0
    @Volatile var adaptiveScaleFactor = 1.0f

    init {
        initAircraft()
    }

    private fun initAircraft() {
        aircraft.clear()
        aircraft += ActiveAircraft(-32f, 24f, -38f, 11f, 1f, 1.35f)
        aircraft += ActiveAircraft(26f, 30f, -48f, 14f, -1f, 1.15f)
        aircraft += ActiveAircraft(-8f, 21f, -26f, 8.5f, 1f, 0.9f)
    }

    fun startMatch(
        mode: GameMode,
        mission: CampaignMission?,
        mapId: MapId,
        hero: HeroId,
        chosenLoadout: List<WeaponId>,
        playerProgress: PlayerProgress,
        gameSettings: GameSettings,
        startWave: Int = 1,
    ) {
        synchronized(entityLock) {
            currentMode = mode
            currentMission = mission
            currentMap = GameMaps.buildLayout(mapId)
            activeHero = hero
            progress = playerProgress
            settings = gameSettings

            loadout = chosenLoadout.ifEmpty { listOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL) }
            activeWeapon = loadout.first()
            magAmmo.clear()
            reserveAmmo.clear()
            loadout.forEach { w ->
                magAmmo[w] = effectiveMagSize(w)
                reserveAmmo[w] = w.reserveAmmo
            }
            sound.setAcousticEnvironment(currentMap.mapId.isIndoorAcoustic)

            playerX = currentMap.playerSpawnX
            playerZ = currentMap.playerSpawnZ
            playerY = 0f
            playerVx = 0f; playerVz = 0f; playerVy = 0f
            playerYaw = currentMap.playerSpawnYaw
            playerPitch = 0f
            isGrounded = true
            landingDip = 0f; strafeTilt = 0f; swayX = 0f; swayY = 0f

            playerMaxHealth = hero.maxHealth
            playerMaxArmor = hero.maxArmor
            playerHealth = playerMaxHealth
            playerArmor = playerMaxArmor
            maxGrenades = if (hero == HeroId.VALKYRIE) 4 else 3
            grenades = maxGrenades

            enemies.clear()
            projectiles.clear()
            pickups.clear()
            clearPools()
            initAircraft()

            currentMap.pickupSpawns.forEachIndexed { idx, (px, pz) ->
                pickups += ActivePickup(idx + 1, px, 0.7f, pz, isHealth = idx % 2 == 0)
            }

            isPaused = false
            matchOutcome = null
            isReloading = false
            reloadStage = ""
            reloadCueMask = 0
            isInspecting = false
            isMeleeing = false
            meleeTimer = 0f
            meleeCooldown = 0f
            adsHeld = false
            adsTransition = 0f
            lastAdsState = false
            breathHeld = false
            breathStamina = 1f
            firingHeld = false
            fireBufferTimer = 0f
            semiTriggerReleased = true
            fireCooldown = 0f
            weaponKick = 0f
            weaponMuzzleFlash = 0f
            muzzleLightIntensity = 0f
            recoilPitchOffset = 0f
            recoilYawOffset = 0f
            screenShakeAmount = 0f
            hitMarkerAlpha = 0f
            hitDamageAlpha = 0f
            targetedEnemyName = null
            damageFlashAlpha = 0f
            killFeedText = ""
            if (startWave <= 1) {
                score = 0; kills = 0; headshots = 0; bossKills = 0
                trainingShots = 0; trainingHits = 0; trainingHeadshots = 0
            }
            combo = 1; comboTimer = 0f
            waveIndex = startWave
            checkpointWave = startWave
            totalWaves = when (mode) {
                GameMode.CAMPAIGN -> mission?.waves?.size ?: 3
                GameMode.SURVIVAL -> 99
                GameMode.TRAINING -> 99
            }
            waveClearDelay = 0f

            tutorialTimer = if (mode == GameMode.TRAINING || (mode == GameMode.CAMPAIGN && mission?.id == 1 && startWave == 1)) 9f else 0f
            tutorialHint = if (tutorialTimer > 0f) "Drag to aim • Sprint + Crouch to Slide • [E] Supply Cache" else null

            // Cinematic skippable intro sweep
            if (!settings.skipIntros && startWave == 1) {
                introTimer = 2.6f
                introDuration = 2.6f
                introTitle = if (mode == GameMode.CAMPAIGN) (mission?.title?.uppercase() ?: "MISSION START") else mode.name
                introSubtitle = currentMap.mapId.environmentTag.uppercase()
                sound.playAlarm()
            } else {
                introTimer = 0f
            }

            spawnCurrentWave()
            renderMode = RenderMode.GAMEPLAY
            sound.setGameplayActive(true)
        }
    }

    fun respawnAtCheckpoint() {
        startMatch(
            mode = currentMode,
            mission = currentMission,
            mapId = currentMap.mapId,
            hero = activeHero,
            chosenLoadout = loadout,
            playerProgress = progress,
            gameSettings = settings,
            startWave = checkpointWave,
        )
    }

    private fun clearPools() {
        particlePool.forEach { it.active = false }
        tracerPool.forEach { it.active = false }
        casingPool.forEach { it.active = false }
        decalPool.forEach { it.active = false }
        shockwavePool.forEach { it.active = false }
    }

    fun stopToMenu() {
        renderMode = RenderMode.MENU_CINEMATIC
        isPaused = false
        firingHeld = false
        adsHeld = false
        moveInputX = 0f
        moveInputY = 0f
        introTimer = 0f
        sound.setGameplayActive(false)
    }

    fun skipIntro() {
        introTimer = 0f
    }

    fun addLookDelta(dx: Float, dy: Float) {
        if (renderMode == RenderMode.HERO_PREVIEW) {
            previewYaw += dx * 0.0085f
            return
        }
        if (renderMode == RenderMode.WEAPON_PREVIEW) {
            previewYaw += dx * 0.0095f
            previewPitch = (previewPitch + dy * 0.0055f).coerceIn(-0.48f, 0.48f)
            return
        }
        if (renderMode != RenderMode.GAMEPLAY || isPaused || matchOutcome != null) return
        if (introTimer > 0f) {
            introTimer = 0f
            return
        }
        val optic = activeOptic()
        val zoomMul = if (adsHeld) {
            settings.adsSensitivity * (optic.fovFactor / 0.78f).coerceIn(0.32f, 1.0f)
        } else 1.0f
        val speedMag = hypot(dx, dy)
        val accelBoost = 1f + settings.aimAcceleration * (speedMag / 24f).coerceIn(0f, 1.15f)
        val sens = settings.lookSensitivity * zoomMul * accelBoost * 0.0036f
        val dYaw = dx * sens
        val ySign = if (settings.invertY) -1f else 1f
        val dPitch = -dy * sens * ySign
        playerYaw += dYaw
        playerPitch = (playerPitch + dPitch).coerceIn(-1.18f, 1.18f)
        val swayScale = if (adsHeld) 0.25f else 1.0f
        swayX = (swayX - dYaw * 0.55f * swayScale).coerceIn(-0.08f, 0.08f)
        swayY = (swayY - dPitch * 0.45f * swayScale).coerceIn(-0.06f, 0.06f)
        if (settings.motionBlur) {
            motionBlurStrength = (motionBlurStrength + (abs(dx) + abs(dy)) * 0.003f).coerceAtMost(0.45f)
        }
    }

    fun adjustPreviewZoom(delta: Float) {
        previewZoom = (previewZoom + delta).coerceIn(0.75f, 1.85f)
    }

    fun addGyroDelta(dYawRad: Float, dPitchRad: Float) {
        if (!settings.gyroEnabled || renderMode != RenderMode.GAMEPLAY || isPaused || matchOutcome != null || introTimer > 0f) return
        val optic = activeOptic()
        val gMul = settings.gyroSensitivity * if (adsHeld) settings.adsSensitivity * (optic.fovFactor / 0.72f).coerceIn(0.35f, 1.0f) else 1.0f
        val ySign = if (settings.invertY) -1f else 1f
        playerYaw += dYawRad * gMul
        playerPitch = (playerPitch + dPitchRad * gMul * ySign).coerceIn(-1.18f, 1.18f)
    }

    fun setFireInput(pressed: Boolean) {
        if (pressed && !firingHeld) {
            fireBufferTimer = 0.14f
            // Allow immediate tap-fire shot even if previous tap happened rapidly
            if (activeWeapon.fireMode != FireMode.AUTO) {
                semiTriggerReleased = true
            }
        }
        firingHeld = pressed
        if (!pressed) {
            semiTriggerReleased = true
        }
    }

    fun setBreathInput(held: Boolean) {
        if (held && !breathHeld && adsHeld && breathStamina > 0.15f) {
            if (!breathSoundPlayed) {
                sound.playBreathHold()
                breathSoundPlayed = true
            }
        }
        if (!held) breathSoundPlayed = false
        breathHeld = held
    }

    fun queueJump() { jumpQueued = true }
    fun queueReload() { reloadQueued = true; isInspecting = false }
    fun queueGrenade() { grenadeQueued = true; isInspecting = false }
    fun queueInteract() { interactQueued = true }
    fun queueMelee() {
        if (!isMeleeing && meleeCooldown <= 0f && weaponSwitchAnim < 0.35f) {
            meleeQueued = true
            isInspecting = false
        }
    }
    fun queueInspect() {
        if (!isReloading && !firingHeld && !isMeleeing && weaponSwitchAnim <= 0.1f) {
            inspectQueued = true
        }
    }

    fun selectWeapon(w: WeaponId) {
        if (w in loadout && w != activeWeapon) {
            switchWeaponQueued = w
            isInspecting = false
            isMeleeing = false
        }
    }

    fun toggleCrouchSlide() {
        if (sprintHeld && slideCooldown <= 0f && isGrounded && slideTimer <= 0f && (abs(moveInputX) + abs(moveInputY) > 0.1f)) {
            slideTimer = 0.56f
            slideCooldown = 1.35f
            val fwdX = sin(playerYaw); val fwdZ = -cos(playerYaw)
            val rightX = cos(playerYaw); val rightZ = sin(playerYaw)
            slideDirX = fwdX * moveInputY + rightX * moveInputX
            slideDirZ = fwdZ * moveInputY + rightZ * moveInputX
            val len = hypot(slideDirX, slideDirZ).coerceAtLeast(0.01f)
            slideDirX /= len; slideDirZ /= len
        } else {
            crouchHeld = !crouchHeld
        }
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        fpsCounter++
        fpsTimer += dt
        if (fpsTimer >= 0.5f) {
            currentFps = (fpsCounter / fpsTimer).roundToInt().coerceIn(1, 240)
            fpsCounter = 0
            fpsTimer = 0f
            if (settings.adaptiveResolution) {
                adaptiveScaleFactor = when {
                    currentFps < 32 -> (adaptiveScaleFactor - 0.08f).coerceAtLeast(0.72f)
                    currentFps > 54 -> (adaptiveScaleFactor + 0.04f).coerceAtMost(1.0f)
                    else -> adaptiveScaleFactor
                }
            } else {
                adaptiveScaleFactor = 1.0f
            }
        }

        synchronized(entityLock) {
            aircraft.forEach { ship ->
                ship.x += ship.speed * ship.dir * dt
                if (ship.x > 68f) ship.x = -68f
                if (ship.x < -68f) ship.x = 68f
            }
        }

        if (renderMode == RenderMode.HERO_PREVIEW) {
            previewYaw += dt * 0.25f
            return
        }
        if (renderMode == RenderMode.WEAPON_PREVIEW) {
            previewYaw += dt * 0.28f
            return
        }
        if (renderMode != RenderMode.GAMEPLAY || isPaused || matchOutcome != null) return

        synchronized(entityLock) {
            if (introTimer > 0f) {
                introTimer = (introTimer - dt).coerceAtLeast(0f)
                val p = 1f - (introTimer / introDuration.coerceAtLeast(0.1f))
                val boss = enemies.firstOrNull { it.type.isBoss && it.state != EnemyAiState.DEAD }
                if (boss != null) {
                    val ang = (p - 0.5f) * 1.4f
                    introCamX = boss.x + sin(ang) * 12f
                    introCamY = 4.2f + sin(p * PI.toFloat()) * 1.6f
                    introCamZ = boss.z + cos(ang) * 12f
                    introLookX = boss.x; introLookY = 2.8f; introLookZ = boss.z
                } else {
                    introCamX = -16f + p * 32f
                    introCamY = 6.2f - p * 3.8f
                    introCamZ = 22f + p * 4f
                    introLookX = 0f; introLookY = 3.2f; introLookZ = -18f
                }
                stepAmbientEffects(dt)
                return
            }

            if (tutorialTimer > 0f) {
                tutorialTimer -= dt
                if (tutorialTimer <= 0f) tutorialHint = null
            }
            motionBlurStrength = (motionBlurStrength - dt * 1.8f).coerceAtLeast(0f)

            stepPlayer(dt)
            stepInteractables(dt)
            stepWeapon(dt)
            stepEnemies(dt)
            updateTargetedEnemy()
            stepProjectiles(dt)
            stepPools(dt)
            stepPickups(dt)
            stepAmbientEffects(dt)
            stepWaveProgression(dt)
            gunAlertRadius = (gunAlertRadius - dt * 25f).coerceAtLeast(0f)
        }
    }

    private fun stepPlayer(dt: Float) {
        lastDamageTakenTimer += dt
        val regenDelay = if (activeHero == HeroId.VALKYRIE) 2.8f else 4.5f
        val regenRate = if (activeHero == HeroId.VALKYRIE) 14f else 8f
        if (lastDamageTakenTimer > regenDelay && playerArmor < playerMaxArmor) {
            playerArmor = (playerArmor + regenRate * dt).coerceAtMost(playerMaxArmor)
        }

        if (slideCooldown > 0f) slideCooldown -= dt
        if (comboTimer > 0f) {
            comboTimer -= dt
            if (comboTimer <= 0f) combo = 1
        }
        if (hitMarkerAlpha > 0f) hitMarkerAlpha = (hitMarkerAlpha - dt * 3.8f).coerceAtLeast(0f)
        if (hitDamageAlpha > 0f) hitDamageAlpha = (hitDamageAlpha - dt * 1.9f).coerceAtLeast(0f)
        if (damageFlashAlpha > 0f) damageFlashAlpha = (damageFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        if (killFeedTimer > 0f) {
            killFeedTimer -= dt
            if (killFeedTimer <= 0f) killFeedText = ""
        }
        if (waveBannerTimer > 0f) {
            waveBannerTimer -= dt
            if (waveBannerTimer <= 0f) waveBannerText = null
        }

        // Smooth inertia acceleration/deceleration
        val fwdX = sin(playerYaw); val fwdZ = -cos(playerYaw)
        val rightX = cos(playerYaw); val rightZ = sin(playerYaw)

        val ixRaw = (moveInputX * settings.joystickSensitivity).coerceIn(-1f, 1f)
        val iyRaw = (moveInputY * settings.joystickSensitivity).coerceIn(-1f, 1f)
        val effectiveSprint = sprintHeld || (settings.autoSprint && iyRaw > 0.72f && !crouchHeld && !adsHeld && !firingHeld)

        val heroSpeed = activeHero.moveSpeed
        val speedMul = when {
            slideTimer > 0f -> 1.88f
            crouchHeld -> 0.58f
            adsHeld -> 0.65f
            effectiveSprint -> if (activeHero == HeroId.SHADOW) 1.54f else 1.38f
            else -> 1.0f
        }

        val targetVx: Float
        val targetVz: Float
        if (slideTimer > 0f) {
            slideTimer -= dt
            targetVx = slideDirX * heroSpeed * speedMul
            targetVz = slideDirZ * heroSpeed * speedMul
            if (Random.nextFloat() < 0.4f) {
                spawnParticle(playerX, 0.1f, playerZ, (Random.nextFloat() - 0.5f) * 2f, 1.0f, (Random.nextFloat() - 0.5f) * 2f, 0.16f, 0.72f, 0.74f, 0.78f, 0.3f, 2f)
            }
        } else {
            val mag = hypot(ixRaw, iyRaw).coerceAtMost(1f)
            val normX = if (mag > 0.05f) ixRaw / max(1f, mag) else 0f
            val normY = if (mag > 0.05f) iyRaw / max(1f, mag) else 0f
            targetVx = (fwdX * normY + rightX * normX) * heroSpeed * speedMul
            targetVz = (fwdZ * normY + rightZ * normX) * heroSpeed * speedMul

            if (mag > 0.2f && isGrounded) {
                walkBobTime += dt * (if (effectiveSprint) 12.8f else 8.4f)
                footstepTimer -= dt
                if (footstepTimer <= 0f) {
                    footstepTimer = if (effectiveSprint) 0.28f else if (crouchHeld) 0.56f else 0.43f
                    sound.playFootstep(currentMap.mapId.surfaceType, speedMul = speedMul)
                }
            }
        }

        val accel = if (isGrounded) 14f else 5.5f
        playerVx += (targetVx - playerVx) * (dt * accel).coerceAtMost(1f)
        playerVz += (targetVz - playerVz) * (dt * accel).coerceAtMost(1f)

        // Subtle strafe camera roll & sway decay
        val targetTilt = (-moveInputX * 2.1f) + (if (slideTimer > 0f) 4.2f else 0f)
        strafeTilt += (targetTilt - strafeTilt) * (dt * 10f).coerceAtMost(1f)
        swayX *= (1f - (dt * 8f).coerceAtMost(1f))
        swayY *= (1f - (dt * 8f).coerceAtMost(1f))
        landingDip *= (1f - (dt * 9f).coerceAtMost(1f))

        // Sliding collision with obstacles, closed doors, AND enemies!
        val radius = 0.65f
        val nextX = playerX + playerVx * dt
        if (!collidesWorld(nextX, playerY, playerZ, radius)) {
            playerX = nextX
        } else {
            playerVx = 0f
        }
        val nextZ = playerZ + playerVz * dt
        if (!collidesWorld(playerX, playerY, nextZ, radius)) {
            playerZ = nextZ
        } else {
            playerVz = 0f
        }

        // Player-vs-Enemy body separation so players can't walk right through robots
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD || e.type.isFlying) continue
            val dx = playerX - e.x; val dz = playerZ - e.z
            val d = hypot(dx, dz).coerceAtLeast(0.001f)
            val minD = radius + e.type.radius
            if (d < minD) {
                val push = minD - d
                val px = playerX + (dx / d) * push
                val pz = playerZ + (dz / d) * push
                if (!collidesWorld(px, playerY, pz, radius)) {
                    playerX = px; playerZ = pz
                }
            }
        }

        // Clamp strictly inside arena perimeter
        val bound = currentMap.halfSize - 1.2f
        playerX = playerX.coerceIn(-bound, bound)
        playerZ = playerZ.coerceIn(-bound, bound)

        // Vertical jump / gravity + landing impact dip
        val wasAirborne = !isGrounded
        val prevVy = playerVy
        if (jumpQueued && isGrounded) {
            playerVy = 8.6f
            isGrounded = false
        }
        jumpQueued = false

        val floorY = sampleWalkableFloor(playerX, playerZ, playerY)
        playerVy -= 22.0f * dt
        playerY += playerVy * dt
        if (playerY <= floorY) {
            if (wasAirborne && prevVy < -5f) {
                landingDip = ((-prevVy) * 0.016f).coerceIn(0.06f, 0.24f)
                sound.playLandThud(((-prevVy) / 14f).coerceIn(0.4f, 1.0f))
                spawnImpactSparks(playerX, floorY + 0.05f, playerZ, 0.65f, 0.68f, 0.72f, 4)
            }
            playerY = floorY
            playerVy = 0f
            isGrounded = true
        }
        if (playerY < -0.5f) { playerY = 0f; playerVy = 0f; isGrounded = true }

        val optic = activeOptic()
        val adsFov = settings.fov * optic.fovFactor.coerceAtMost(0.92f)
        val targetFov = when {
            adsTransition > 0.01f -> settings.fov + (adsFov - settings.fov) * adsTransition
            slideTimer > 0f -> settings.fov + 12f
            (sprintHeld || settings.autoSprint) && moveInputY > 0.3f && !crouchHeld -> settings.fov + 6f
            else -> settings.fov
        }
        currentFov += (targetFov - currentFov) * (dt * 14f).coerceAtMost(1f)
    }

    private fun stepInteractables(dt: Float) {
        var prompt: String? = null
        for (door in currentMap.doors) {
            val targetOpen = if (door.isOpen) 1f else 0f
            door.openAmount += (targetOpen - door.openAmount) * (dt * 4.5f).coerceAtMost(1f)
            val dx = playerX - (door.x + if (door.isHorizontal) door.width * 0.5f else 0f)
            val dz = playerZ - (door.z + if (!door.isHorizontal) door.width * 0.5f else 0f)
            if (hypot(dx, dz) < 6.5f) {
                prompt = if (door.isOpen) "[E] Close ${door.label}" else "[E] Open ${door.label}"
                if (interactQueued) {
                    door.isOpen = !door.isOpen
                    sound.playDoor(computePan(door.x, door.z))
                    interactQueued = false
                }
            }
        }
        for (cache in currentMap.supplyCaches) {
            if (cache.cooldown > 0f) cache.cooldown -= dt
            val d = hypot(playerX - cache.x, playerZ - cache.z)
            if (d < 3.6f && cache.cooldown <= 0f) {
                prompt = "[E] ${cache.label}"
                if (interactQueued) {
                    cache.cooldown = 28f
                    playerHealth = (playerHealth + 45f).coerceAtMost(playerMaxHealth)
                    playerArmor = playerMaxArmor
                    loadout.forEach { w -> reserveAmmo[w] = w.reserveAmmo }
                    grenades = maxGrenades
                    sound.playPickup()
                    killFeedText = "RESUPPLIED // FULL ARMOR & AMMO"
                    killFeedTimer = 2.4f
                    interactQueued = false
                }
            }
        }
        interactQueued = false
        interactPrompt = prompt
    }

    private fun activeConfig(w: WeaponId = activeWeapon): WeaponAttachmentLoadout = progress.getWeaponConfig(w)

    fun activeOptic(w: WeaponId = activeWeapon): OpticAttachment {
        val cfg = activeConfig(w)
        return cfg.optic
    }

    fun isWeaponSuppressed(w: WeaponId = activeWeapon): Boolean {
        val cfg = activeConfig(w)
        return w.isBuiltInSuppressed || cfg.muzzle.isSuppressed
    }

    fun effectiveMagSize(w: WeaponId = activeWeapon): Int {
        val cfg = activeConfig(w)
        val bonus = (w.magSize * cfg.magazine.magBonusPct).roundToInt()
        val legacy = if (progress.weaponAttachments[w] == WeaponAttachment.EXTENDED_MAG && cfg.magazine == MagazineAttachment.STANDARD) {
            (w.magSize * 0.25f).toInt().coerceAtLeast(1)
        } else 0
        return (w.magSize + bonus + legacy).coerceAtLeast(1)
    }

    private fun stepWeapon(dt: Float) {
        switchWeaponQueued?.let { newW ->
            activeWeapon = newW
            switchWeaponQueued = null
            isReloading = false
            reloadStage = ""
            reloadCueMask = 0
            isInspecting = false
            reloadTimer = 0f
            fireBufferTimer = 0f
            semiTriggerReleased = true
            weaponSwitchAnim = 1.0f
            sound.playWeaponSwitch()
        }
        if (weaponSwitchAnim > 0f) weaponSwitchAnim = (weaponSwitchAnim - dt * 4.8f).coerceAtLeast(0f)
        if (fireCooldown > 0f) fireCooldown -= dt
        if (fireBufferTimer > 0f) fireBufferTimer -= dt
        if (emptyClickCooldown > 0f) emptyClickCooldown -= dt
        if (meleeCooldown > 0f) meleeCooldown -= dt
        if (weaponKick > 0f) weaponKick = (weaponKick - dt * 8.6f).coerceAtLeast(0f)
        if (weaponMuzzleFlash > 0f) weaponMuzzleFlash = (weaponMuzzleFlash - dt * 19f).coerceAtLeast(0f)
        if (muzzleLightIntensity > 0f) muzzleLightIntensity = (muzzleLightIntensity - dt * 12f).coerceAtLeast(0f)
        if (screenShakeAmount > 0f) screenShakeAmount = (screenShakeAmount - dt * 5.0f).coerceAtLeast(0f)
        recoilPitchOffset *= (1f - (dt * 10.5f).coerceAtMost(1f))
        recoilYawOffset *= (1f - (dt * 10.5f).coerceAtMost(1f))

        val cfg = activeConfig()
        val optic = cfg.optic

        // ADS transition & Foley
        val canAds = !isReloading && !isMeleeing && weaponSwitchAnim < 0.25f
        val targetAds = if (adsHeld && canAds) 1f else 0f
        if (adsHeld && canAds && !lastAdsState) sound.playAds(true)
        else if ((!adsHeld || !canAds) && lastAdsState) sound.playAds(false)
        lastAdsState = adsHeld && canAds
        val adsSpeed = activeWeapon.adsSpeed * optic.adsSpeedMul * cfg.underbarrel.adsSpeedMul
        adsTransition += (targetAds - adsTransition) * (dt * adsSpeed).coerceAtMost(1f)
        if (abs(targetAds - adsTransition) < 0.005f) adsTransition = targetAds

        // Sniper scope sway & breath stabilization
        val isHighZoom = optic == OpticAttachment.SCOPE_4X || optic == OpticAttachment.SCOPE_6X
        if (isHighZoom && adsTransition > 0.7f && breathHeld && breathStamina > 0f) {
            breathStamina = (breathStamina - dt * 0.28f).coerceAtLeast(0f)
        } else {
            breathStamina = (breathStamina + dt * 0.20f).coerceAtMost(1f)
            if (breathStamina <= 0.01f) breathHeld = false
        }
        scopeSwayPhase += dt * (if (crouchHeld) 1.35f else 1.95f)
        val swayAmp = when {
            !isHighZoom || adsTransition < 0.6f -> 0f
            breathHeld && breathStamina > 0.05f -> 0.0005f
            else -> if (optic == OpticAttachment.SCOPE_6X) 0.0052f else 0.0032f
        }
        scopeSwayX = sin(scopeSwayPhase * 1.1f) * swayAmp
        scopeSwayY = cos(scopeSwayPhase * 0.8f) * swayAmp * 0.72f

        // Melee attack lunge & cone hit
        if (meleeQueued) {
            meleeQueued = false
            isMeleeing = true
            isReloading = false
            reloadStage = ""
            meleeTimer = meleeDuration
            meleeCooldown = meleeCooldownDuration
            meleeHitDone = false
            sound.playMeleeSwing()
        }
        if (isMeleeing) {
            meleeTimer -= dt
            if (!meleeHitDone && meleeTimer <= meleeDuration * 0.62f) {
                meleeHitDone = true
                performMeleeHit()
            }
            if (meleeTimer <= 0f) isMeleeing = false
        }

        if (inspectQueued) {
            inspectQueued = false
            isInspecting = true
            inspectTimer = inspectDuration
            sound.playInspect()
        }
        if (isInspecting) {
            inspectTimer -= dt
            if (inspectTimer <= 0f || firingHeld || adsHeld || isMeleeing) isInspecting = false
        }

        if (grenadeQueued && grenades > 0) {
            grenadeQueued = false
            grenades--
            val dir = lookDir()
            projectiles += ActiveProjectile(
                x = playerX + dir.first * 0.9f,
                y = getEyeY() - 0.15f,
                z = playerZ + dir.third * 0.9f,
                vx = dir.first * 22f,
                vy = dir.second * 22f + 5.5f,
                vz = dir.third * 22f,
                isPlayer = true,
                isExplosive = true,
                isGrenade = true,
                damage = 185f,
                splashRadius = 7.8f,
                r = 1.0f, g = 0.55f, b = 0.1f,
                life = 2.0f,
            )
            sound.playUiClick()
        } else {
            grenadeQueued = false
        }

        val maxMag = effectiveMagSize()
        val inMag = magAmmo[activeWeapon] ?: maxMag
        val reserve = reserveAmmo[activeWeapon] ?: activeWeapon.reserveAmmo

        // Interruptible shell-by-shell shotgun reload when player taps fire!
        if (isReloading && activeWeapon.reloadStyle == ReloadStyle.SHOTGUN_SHELLS && inMag > 0 && (firingHeld || fireBufferTimer > 0f)) {
            isReloading = false
            reloadStage = ""
            reloadCueMask = 0
        }

        if ((reloadQueued || (inMag == 0 && !isReloading)) && !isReloading && inMag < maxMag && reserve > 0 && !isMeleeing) {
            reloadQueued = false
            isReloading = true
            isInspecting = false
            reloadCueMask = 0
            val heroReloadMul = if (activeHero == HeroId.RANGER) 0.90f else 1.0f
            reloadDuration = activeWeapon.reloadSeconds * cfg.magazine.reloadFactor * heroReloadMul
            reloadTimer = reloadDuration
            shellInsertTimer = 0.34f * cfg.magazine.reloadFactor
            reloadStage = when (activeWeapon.reloadStyle) {
                ReloadStyle.SHOTGUN_SHELLS -> "LOADING SHELL"
                ReloadStyle.MG_BOX -> "OPENING FEED"
                ReloadStyle.ROCKET_TUBE -> "ARMING WARHEAD"
                ReloadStyle.ENERGY_CELL -> "VENTING CELL"
                else -> "EJECTING MAG"
            }
            val startCue = when (activeWeapon.reloadStyle) {
                ReloadStyle.SHOTGUN_SHELLS -> "shell_load"
                ReloadStyle.MG_BOX -> "cover_open"
                ReloadStyle.ROCKET_TUBE -> "cover_open"
                else -> "mag_out"
            }
            sound.playReloadStage(startCue)
        }
        reloadQueued = false

        if (isReloading) {
            if (activeWeapon.reloadStyle == ReloadStyle.SHOTGUN_SHELLS) {
                shellInsertTimer -= dt
                reloadTimer = (reloadTimer - dt).coerceAtLeast(0.05f)
                if (shellInsertTimer <= 0f) {
                    val curMag = magAmmo[activeWeapon] ?: 0
                    val avail = reserveAmmo[activeWeapon] ?: 0
                    if (curMag < maxMag && avail > 0) {
                        magAmmo[activeWeapon] = curMag + 1
                        reserveAmmo[activeWeapon] = avail - 1
                        reloadStage = "SHELL ${curMag + 1}/$maxMag"
                        sound.playReloadStage("shell_load")
                        shellInsertTimer = 0.38f * cfg.magazine.reloadFactor
                    } else {
                        isReloading = false
                        reloadStage = ""
                        sound.playReloadStage("bolt_rack")
                    }
                }
                return
            }

            reloadTimer -= dt
            val prog = (1f - reloadTimer / reloadDuration.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
            if (prog >= 0.45f && (reloadCueMask and 1) == 0) {
                reloadCueMask = reloadCueMask or 1
                reloadStage = when (activeWeapon.reloadStyle) {
                    ReloadStyle.MG_BOX -> "LOCKING BOX"
                    ReloadStyle.ENERGY_CELL -> "LOCKING CELL"
                    ReloadStyle.ROCKET_TUBE -> "LOADING TUBE"
                    else -> "INSERTING MAG"
                }
                sound.playReloadStage("mag_in")
            }
            if (prog >= 0.78f && (reloadCueMask and 2) == 0) {
                reloadCueMask = reloadCueMask or 2
                reloadStage = when (activeWeapon.reloadStyle) {
                    ReloadStyle.PISTOL_SLIDE -> "RACKING SLIDE"
                    ReloadStyle.SNIPER_BOLT -> "CYCLING BOLT"
                    ReloadStyle.ROCKET_TUBE -> "LOCKED"
                    else -> "CHAMBERING"
                }
                val cue = if (activeWeapon.reloadStyle == ReloadStyle.PISTOL_SLIDE) "slide_rack" else "bolt_rack"
                sound.playReloadStage(cue)
            }

            if (reloadTimer <= 0f) {
                isReloading = false
                reloadStage = ""
                val needed = maxMag - (magAmmo[activeWeapon] ?: 0)
                val avail = reserveAmmo[activeWeapon] ?: 0
                val take = min(needed, avail)
                magAmmo[activeWeapon] = (magAmmo[activeWeapon] ?: 0) + take
                reserveAmmo[activeWeapon] = avail - take
            }
            return
        }

        // Responsive firing: hold-to-fire for AUTO, buffered tap-to-fire for SEMI/PUMP/BOLT/LAUNCHER
        val autoTarget = settings.autoFire && isEnemyUnderCrosshair()
        val triggerActive = when (activeWeapon.fireMode) {
            FireMode.AUTO -> firingHeld || autoTarget
            else -> (fireBufferTimer > 0f) || (firingHeld && semiTriggerReleased) || autoTarget
        }

        if (triggerActive && !isMeleeing && weaponSwitchAnim < 0.22f) {
            if (inMag <= 0) {
                if (emptyClickCooldown <= 0f) {
                    emptyClickCooldown = 0.35f
                    sound.playEmptyClick()
                }
                fireBufferTimer = 0f
            } else if (fireCooldown <= 0f) {
                isInspecting = false
                fireBufferTimer = 0f
                if (activeWeapon.fireMode != FireMode.AUTO) semiTriggerReleased = false
                fireActiveWeapon(cfg)
            }
        }

        val moveFactor = if (hypot(moveInputX, moveInputY) > 0.2f) 1.32f else 1.0f
        val hipMul = cfg.underbarrel.hipSpreadMul * cfg.accessory.hipSpreadMul
        val adsMul = (optic.spreadFactor * 0.55f).coerceIn(0.18f, 0.55f)
        val targetSpread = (if (adsTransition > 0.5f) adsMul else hipMul) * moveFactor + weaponKick * 1.05f
        currentCrosshairSpread += (targetSpread - currentCrosshairSpread) * (dt * 15f).coerceAtMost(1f)
    }

    private fun performMeleeHit() {
        val dir = lookDir()
        var hitAny = false
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            val dx = e.x - playerX; val dz = e.z - playerZ
            val dist = hypot(dx, dz)
            if (dist <= 3.1f + e.type.radius) {
                val dot = (dx * dir.first + dz * dir.third) / dist.coerceAtLeast(0.01f)
                if (dot > 0.40f || dist < 1.5f) {
                    damageEnemy(e, 92f, false, e.x, e.y + e.type.height * 0.6f, e.z)
                    if (!e.type.isBoss && e.state != EnemyAiState.DEAD) {
                        e.state = EnemyAiState.STAGGER
                        e.staggerTimer = 0.65f
                    }
                    hitAny = true
                }
            }
        }
        if (hitAny) {
            sound.playMeleeHit()
            screenShakeAmount = (screenShakeAmount + 0.32f).coerceAtMost(0.85f)
            onVibrate(22L)
        }
    }

    private fun fireActiveWeapon(cfg: WeaponAttachmentLoadout) {
        val w = activeWeapon
        val suppressed = isWeaponSuppressed(w)
        fireCooldown = 1f / w.fireRatePerSec
        magAmmo[w] = ((magAmmo[w] ?: 1) - 1).coerceAtLeast(0)
        gunAlertRadius = if (suppressed) 16f else 44f
        if (currentMode == GameMode.TRAINING) trainingShots++

        weaponKick = 1.0f
        weaponMuzzleFlash = if (suppressed) 0.32f else cfg.muzzle.flashScale.coerceIn(0.2f, 1.25f)
        val shakeBase = if (w.isExplosive) 0.62f else if (w.categoryEnum == WeaponCategory.SHOTGUN || w.categoryEnum == WeaponCategory.SNIPER) 0.38f else 0.11f
        screenShakeAmount = (screenShakeAmount + shakeBase * settings.screenShake.coerceIn(0f, 1.5f)).coerceAtMost(0.95f)

        val gripRec = cfg.underbarrel.recoilMul * cfg.accessory.recoilMul
        val adsRec = if (adsTransition > 0.5f) 0.78f else 1.0f
        recoilPitchOffset = (recoilPitchOffset + w.recoilPitch * cfg.muzzle.recoilPitchMul * gripRec * adsRec * 0.011f).coerceAtMost(0.16f)
        recoilYawOffset += (Random.nextFloat() * 2f - 1f) * w.recoilYaw * cfg.muzzle.recoilYawMul * gripRec * adsRec * 0.008f

        val eyeX = playerX; val eyeY = getEyeY(); val eyeZ = playerZ
        val baseDir = lookDir()
        val rightX = cos(playerYaw); val rightZ = sin(playerYaw)
        val muzzleX = eyeX + baseDir.first * 1.15f + rightX * (if (adsTransition > 0.5f) 0f else 0.22f)
        val muzzleY = eyeY + baseDir.second * 1.15f - (if (adsTransition > 0.5f) 0.06f else 0.13f)
        val muzzleZ = eyeZ + baseDir.third * 1.15f + rightZ * (if (adsTransition > 0.5f) 0f else 0.22f)

        muzzleLightX = muzzleX; muzzleLightY = muzzleY; muzzleLightZ = muzzleZ
        muzzleLightIntensity = 3.8f * cfg.muzzle.flashScale.coerceIn(0.22f, 1.2f)
        muzzleLightR = w.muzzleColorRgb.first
        muzzleLightG = w.muzzleColorRgb.second
        muzzleLightB = w.muzzleColorRgb.third

        sound.playWeaponFire(w, suppressed = suppressed, indoor = currentMap.mapId.isIndoorAcoustic)
        if (w.reloadStyle != ReloadStyle.ROCKET_TUBE) {
            ejectShellCasing(
                x = eyeX + baseDir.first * 0.55f + rightX * 0.28f,
                y = eyeY - 0.14f,
                z = eyeZ + baseDir.third * 0.55f + rightZ * 0.28f,
                rightX = rightX, rightZ = rightZ,
                isPlasma = w.categoryEnum == WeaponCategory.SPECIAL,
            )
        }
        if (w.isExplosive || w.categoryEnum == WeaponCategory.SHOTGUN || w.categoryEnum == WeaponCategory.SNIPER) onVibrate(18L) else onVibrate(6L)

        val levelBonus = 1f + ((progress.weaponLevels[w] ?: 1) - 1) * 0.12f
        val finalDmg = w.damage * cfg.muzzle.damageMul * levelBonus
        val spreadBase = if (adsTransition > 0.5f) {
            w.adsSpread * cfg.optic.spreadFactor
        } else {
            w.hipSpread * cfg.underbarrel.hipSpreadMul * cfg.accessory.hipSpreadMul
        }

        if (w.isProjectile) {
            val speed = if (w == WeaponId.ROCKET_LAUNCHER) 42f else 66f
            projectiles += ActiveProjectile(
                x = muzzleX, y = muzzleY, z = muzzleZ,
                vx = baseDir.first * speed, vy = baseDir.second * speed, vz = baseDir.third * speed,
                isPlayer = true,
                isExplosive = w.isExplosive,
                isGrenade = false,
                damage = finalDmg,
                splashRadius = w.splashRadius,
                r = w.muzzleColorRgb.first, g = w.muzzleColorRgb.second, b = w.muzzleColorRgb.third,
                life = 3.5f,
            )
            return
        }

        var pelletHitRecorded = false
        var pelletHsRecorded = false
        repeat(w.pellets) {
            val sx = (Random.nextFloat() * 2f - 1f) * spreadBase
            val sy = (Random.nextFloat() * 2f - 1f) * spreadBase
            val dx = baseDir.first + rightX * sx
            val dy = baseDir.second + sy
            val dz = baseDir.third + rightZ * sx
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val rdx = dx / len; val rdy = dy / len; val rdz = dz / len

            val wallDist = raycastObstacles(eyeX, eyeY, eyeZ, rdx, rdy, rdz, w.range)
            var hitEnemy: ActiveEnemy? = null
            var hitDist = wallDist
            var isHeadshot = false

            for (e in enemies) {
                if (e.state == EnemyAiState.DEAD) continue
                val d = raycastCylinderEnemy(eyeX, eyeY, eyeZ, rdx, rdy, rdz, e)
                if (d != null && d < hitDist) {
                    hitDist = d
                    hitEnemy = e
                    val hitY = eyeY + rdy * d
                    isHeadshot = if (e.type.isBoss && e.bossOverheatTimer > 0f) {
                        hitY >= e.y + e.type.height * 0.55f
                    } else {
                        hitY >= e.y + e.type.height * (e.type.headHeightRatio - 0.14f)
                    }
                }
            }

            val endX = eyeX + rdx * hitDist
            val endY = eyeY + rdy * hitDist
            val endZ = eyeZ + rdz * hitDist

            spawnTracer(muzzleX, muzzleY, muzzleZ, endX, endY, endZ, w.muzzleColorRgb.first, w.muzzleColorRgb.second, w.muzzleColorRgb.third, 0.095f)

            if (hitEnemy != null) {
                pelletHitRecorded = true
                if (isHeadshot) pelletHsRecorded = true
                val critMul = if (hitEnemy.type.isBoss && hitEnemy.bossOverheatTimer > 0f && isHeadshot) 2.5f else w.headshotMultiplier
                val dmg = if (isHeadshot) finalDmg * critMul else finalDmg
                damageEnemy(hitEnemy, dmg, isHeadshot, endX, endY, endZ)
            } else if (hitDist < w.range) {
                spawnImpactSparks(endX, endY, endZ, 0.95f, 0.72f, 0.35f, 5)
                if (endY <= 0.18f) spawnDecal(endX, endZ, 0.36f, 0.75f)
            }
        }
        if (currentMode == GameMode.TRAINING) {
            if (pelletHitRecorded) trainingHits++
            if (pelletHsRecorded) trainingHeadshots++
        }
    }

    private fun ejectShellCasing(x: Float, y: Float, z: Float, rightX: Float, rightZ: Float, isPlasma: Boolean) {
        val c = casingPool[casingCursor]
        casingCursor = (casingCursor + 1) % casingPool.size
        c.active = true
        c.x = x; c.y = y; c.z = z
        c.vx = rightX * (2.6f + Random.nextFloat() * 1.4f) + (Random.nextFloat() - 0.5f) * 0.6f
        c.vy = 2.1f + Random.nextFloat() * 1.1f
        c.vz = rightZ * (2.6f + Random.nextFloat() * 1.4f) + (Random.nextFloat() - 0.5f) * 0.6f
        c.rotX = Random.nextFloat() * 360f
        c.rotZ = Random.nextFloat() * 360f
        c.r = if (isPlasma) 0.28f else 0.88f
        c.g = if (isPlasma) 0.78f else 0.68f
        c.b = if (isPlasma) 1.0f else 0.24f
        c.life = 1.6f
        c.bounced = false
    }

    private fun spawnParticle(x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float, size: Float, r: Float, g: Float, b: Float, life: Float, gravity: Float) {
        val pt = particlePool[particleCursor]
        particleCursor = (particleCursor + 1) % particlePool.size
        pt.active = true
        pt.x = x; pt.y = y; pt.z = z
        pt.vx = vx; pt.vy = vy; pt.vz = vz
        pt.size = size; pt.r = r; pt.g = g; pt.b = b
        pt.life = life; pt.maxLife = life; pt.gravity = gravity
    }

    private fun spawnTracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, g: Float, b: Float, life: Float) {
        val tr = tracerPool[tracerCursor]
        tracerCursor = (tracerCursor + 1) % tracerPool.size
        tr.active = true
        tr.x0 = x0; tr.y0 = y0; tr.z0 = z0
        tr.x1 = x1; tr.y1 = y1; tr.z1 = z1
        tr.r = r; tr.g = g; tr.b = b
        tr.life = life; tr.maxLife = life
    }

    private fun spawnDecal(x: Float, z: Float, size: Float, alpha: Float) {
        val d = decalPool[decalCursor]
        decalCursor = (decalCursor + 1) % decalPool.size
        d.active = true
        d.x = x; d.y = 0.035f; d.z = z
        d.size = size; d.alpha = alpha
    }

    private fun spawnShockwave(x: Float, z: Float, maxR: Float, speed: Float, r: Float, g: Float, b: Float, bossAtk: Boolean) {
        val s = shockwavePool[shockwaveCursor]
        shockwaveCursor = (shockwaveCursor + 1) % shockwavePool.size
        s.active = true
        s.x = x; s.y = 0.14f; s.z = z
        s.radius = 0.6f; s.maxRadius = maxR; s.speed = speed
        s.r = r; s.g = g; s.b = b
        s.isBossAttack = bossAtk
        s.damagedPlayer = false
    }

    private fun damageEnemy(e: ActiveEnemy, damage: Float, headshot: Boolean, hx: Float, hy: Float, hz: Float) {
        e.health -= damage
        e.hurtFlash = 1.0f
        e.alerted = true
        hitMarkerAlpha = 1.0f
        hitMarkerCrit = headshot
        hitDamageValue = damage.roundToInt().coerceAtLeast(1)
        hitDamageAlpha = 1.0f
        sound.playHit(headshot)
        spawnImpactSparks(hx, hy, hz, if (headshot) 1.0f else 1.0f, if (headshot) 0.25f else 0.55f, 0.15f, if (headshot) 9 else 5)

        // Heavy hit or headshot causes stagger reaction
        if (!e.type.isBoss && (headshot || damage >= 60f) && e.state != EnemyAiState.DEAD && e.staggerTimer <= 0f) {
            e.state = EnemyAiState.STAGGER
            e.staggerTimer = 0.38f
            sound.playStagger(computePan(e.x, e.z), computeAtten(e.x, e.z))
        }

        // Low-health tactical retreat/reposition trigger
        if (!e.type.isBoss && e.health > 0f && e.health < e.maxHealth * 0.34f && e.retreatCooldown <= 0f) {
            e.retreatCooldown = 6.5f
            chooseCoverTarget(e)?.let { (cx, cz) ->
                e.coverX = cx; e.coverZ = cz; e.hasCoverTarget = true
                e.state = EnemyAiState.RETREAT
                e.stateTimer = 2.6f
            }
        }

        // Boss Phase 2 transition
        if (e.type.isBoss && e.health < e.maxHealth * 0.52f && e.bossPhase == 1) {
            e.bossPhase = 2
            e.bossOverheatTimer = 3.2f
            waveBannerText = "TITAN PHASE 2 — CORE EXPOSED!"
            waveBannerTimer = 2.8f
            sound.playAlarm()
            spawnExplosion(e.x, e.y + 2.5f, e.z, 3.6f, 1.0f, 0.25f, 0.1f)
            spawnShockwave(e.x, e.z, 18f, 15f, 1f, 0.25f, 0.1f, bossAtk = true)
        }

        if (e.health <= 0f && e.state != EnemyAiState.DEAD) {
            e.state = EnemyAiState.DEAD
            e.deathTimer = 0.72f
            kills++
            if (headshot) headshots++
            if (e.type.isBoss) bossKills++
            combo = (combo + 1).coerceAtMost(8)
            comboTimer = 5.0f
            score += e.type.scoreValue * combo
            killFeedText = if (headshot) "CRIT // ${e.type.displayName.uppercase()}" else "DOWN // ${e.type.displayName.uppercase()}"
            killFeedTimer = 2.2f
            sound.playExplosion(computePan(e.x, e.z), computeAtten(e.x, e.z))
            spawnExplosion(e.x, e.y + e.type.height * 0.5f, e.z, if (e.type.isBoss) 5.8f else 2.2f, 1.0f, 0.48f, 0.12f)
            spawnDecal(e.x, e.z, if (e.type.isBoss) 3.8f else 1.5f, 0.85f)
        }
    }

    private fun chooseCoverTarget(e: ActiveEnemy): Pair<Float, Float>? {
        val anchors = currentMap.coverAnchors
        if (anchors.isEmpty()) return null
        var best: CoverAnchor? = null
        var bestScore = Float.MAX_VALUE
        for (a in anchors) {
            val dEnemy = hypot(a.x - e.x, a.z - e.z)
            if (dEnemy > 24f) continue
            val dPlayer = hypot(a.x - playerX, a.z - playerZ)
            if (dPlayer < 5f) continue
            // Prefer anchors facing away from player (true cover!)
            val toPlayerX = (playerX - a.x) / dPlayer.coerceAtLeast(0.1f)
            val toPlayerZ = (playerZ - a.z) / dPlayer.coerceAtLeast(0.1f)
            val facingAway = a.normalX * toPlayerX + a.normalZ * toPlayerZ
            val score = dEnemy + if (facingAway < -0.15f) -6f else 8f
            if (score < bestScore) {
                bestScore = score
                best = a
            }
        }
        return best?.let { it.x to it.z }
    }

    private fun spawnExplosion(x: Float, y: Float, z: Float, radius: Float, r: Float, g: Float, b: Float) {
        val fxMul = settings.graphicsPreset.particleMultiplier * when (settings.effectsQuality) {
            QualityLevel.OFF, QualityLevel.LOW -> 0.45f
            QualityLevel.MEDIUM -> 0.78f
            QualityLevel.HIGH -> 1.1f
        }
        val count = ((16 + radius * 5) * fxMul).toInt().coerceIn(8, 38)
        muzzleLightX = x; muzzleLightY = y; muzzleLightZ = z
        muzzleLightR = r; muzzleLightG = g; muzzleLightB = b
        muzzleLightIntensity = 6.2f
        screenShakeAmount = (screenShakeAmount + radius * 0.10f).coerceAtMost(1.1f)
        spawnShockwave(x, z, radius * 2.1f, 16f, r, g, b, bossAtk = false)
        spawnDecal(x, z, radius * 1.1f, 0.9f)

        repeat(count) {
            val ang = Random.nextFloat() * 6.28f
            val elev = Random.nextFloat() * 1.4f - 0.2f
            val spd = 2f + Random.nextFloat() * radius * 2.4f
            val isSmoke = it % 3 == 0
            spawnParticle(
                x = x, y = y, z = z,
                vx = cos(ang) * spd, vy = sin(elev) * spd + 2.2f, vz = sin(ang) * spd,
                size = if (isSmoke) 0.52f + Random.nextFloat() * 0.55f else 0.16f + Random.nextFloat() * 0.24f,
                r = if (isSmoke) 0.22f else r,
                g = if (isSmoke) 0.22f else g + Random.nextFloat() * 0.32f,
                b = if (isSmoke) 0.25f else b,
                life = 0.45f + Random.nextFloat() * 0.45f,
                gravity = if (isSmoke) -1.4f else 9.8f,
            )
        }
    }

    private fun spawnImpactSparks(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        val n = (count * settings.graphicsPreset.particleMultiplier).toInt().coerceAtLeast(2)
        repeat(n) {
            spawnParticle(
                x = x, y = y, z = z,
                vx = (Random.nextFloat() * 2f - 1f) * 5.2f,
                vy = Random.nextFloat() * 4.2f + 1.0f,
                vz = (Random.nextFloat() * 2f - 1f) * 5.2f,
                size = 0.10f + Random.nextFloat() * 0.08f,
                r = r, g = g, b = b,
                life = 0.20f + Random.nextFloat() * 0.18f,
                gravity = 12f,
            )
        }
    }

    private fun stepEnemies(dt: Float) {
        val toRemove = mutableListOf<ActiveEnemy>()
        for (e in enemies) {
            if (e.hurtFlash > 0f) e.hurtFlash = (e.hurtFlash - dt * 5f).coerceAtLeast(0f)
            if (e.muzzleFlash > 0f) e.muzzleFlash = (e.muzzleFlash - dt * 10f).coerceAtLeast(0f)
            if (e.recoilKick > 0f) e.recoilKick = (e.recoilKick - dt * 8f).coerceAtLeast(0f)
            if (e.retreatCooldown > 0f) e.retreatCooldown -= dt

            if (e.state == EnemyAiState.DEAD) {
                e.deathTimer -= dt
                if (e.deathTimer <= 0f) toRemove += e
                continue
            }

            // Training range moving & stationary targets
            if (e.isTrainingTarget) {
                if (e.isMovingTarget) {
                    e.targetPhase += dt * e.targetPatrolSpeed
                    e.x = (e.targetBaseX + sin(e.targetPhase) * e.targetPatrolSpan).coerceIn(-currentMap.halfSize + 3f, currentMap.halfSize - 3f)
                    e.walkCycle += dt * 6f
                }
                e.yaw = atan2(playerX - e.x, -(playerZ - e.z))
                if (e.type.isFlying) e.y = 2.65f + sin(worldTime * 2.8f + e.id) * 0.45f
                continue
            }

            if (e.state == EnemyAiState.STAGGER) {
                e.staggerTimer -= dt
                if (e.staggerTimer <= 0f) e.state = EnemyAiState.ADVANCE
                continue
            }

            val dx = playerX - e.x; val dz = playerZ - e.z
            val dist = hypot(dx, dz).coerceAtLeast(0.01f)
            val targetYaw = atan2(dx, -dz)
            val canSee = dist < e.type.visionRange && hasLineOfSight(e.x, e.y + e.type.height * 0.65f, e.z, playerX, getEyeY(), playerZ)
            val hearsGunfire = dist < gunAlertRadius

            if ((canSee || hearsGunfire) && !e.alerted) {
                e.alerted = true
                e.state = EnemyAiState.ALERT
                sound.playAlert(computePan(e.x, e.z), computeAtten(e.x, e.z))
            }

            e.yaw = targetYaw
            e.stateTimer -= dt
            e.fireTimer -= dt

            // Anti-stuck watchdog for ground units
            if (!e.type.isFlying && e.alerted) {
                e.stuckTimer += dt
                if (e.stuckTimer > 1.25f) {
                    val moved = hypot(e.x - e.lastCheckX, e.z - e.lastCheckZ)
                    if (moved < 0.35f) {
                        val safe = findSafeEnemySpawn(e.x, e.z, e.type)
                        e.x = safe.first; e.z = safe.second
                        e.strafeDir = -e.strafeDir
                    }
                    e.lastCheckX = e.x; e.lastCheckZ = e.z
                    e.stuckTimer = 0f
                }
                e.stepSoundTimer -= dt
                if (e.stepSoundTimer <= 0f && dist < 24f) {
                    e.stepSoundTimer = if (e.type == EnemyType.ASSASSIN_UNIT) 0.34f else 0.55f
                    sound.playEnemyFootstep(computePan(e.x, e.z), computeAtten(e.x, e.z))
                }
            }

            val speedMul = if (e.type.isBoss && e.bossPhase == 2) 1.32f else 1.0f
            val moveSpd = e.type.moveSpeed * speedMul

            // Boss special mechanics: heavy footsteps, shockwave ground slam, overheat window!
            if (e.type.isBoss) {
                stepBossMechanics(e, dt, dist, moveSpd, dx, dz, canSee)
            } else {
                when {
                    !e.alerted -> {
                        e.state = EnemyAiState.PATROL
                        e.patrolAngle += dt * 0.65f
                        moveEnemyWithAvoidance(e, cos(e.patrolAngle) * moveSpd * 0.35f * dt, sin(e.patrolAngle) * moveSpd * 0.35f * dt)
                        e.walkCycle += dt * 3f
                    }
                    e.state == EnemyAiState.RETREAT || e.state == EnemyAiState.SEEK_COVER -> {
                        if (e.hasCoverTarget) {
                            val cdx = e.coverX - e.x; val cdz = e.coverZ - e.z
                            val cd = hypot(cdx, cdz)
                            if (cd > 1.1f && e.stateTimer > 0f) {
                                moveEnemyWithAvoidance(e, (cdx / cd) * moveSpd * 1.12f * dt, (cdz / cd) * moveSpd * 1.12f * dt)
                                e.walkCycle += dt * 8f
                            } else {
                                e.state = EnemyAiState.ATTACK
                                e.hasCoverTarget = false
                                e.stateTimer = 1.6f
                            }
                        } else {
                            e.state = EnemyAiState.ADVANCE
                        }
                    }
                    !canSee || dist > e.type.preferredRange * 1.18f -> {
                        e.state = EnemyAiState.ADVANCE
                        moveEnemyWithAvoidance(e, (dx / dist) * moveSpd * dt, (dz / dist) * moveSpd * dt)
                        e.walkCycle += dt * 7f
                    }
                    e.type == EnemyType.ASSASSIN_UNIT -> {
                        e.state = EnemyAiState.FLANK
                        val perpX = -dz / dist * e.strafeDir
                        val perpZ = dx / dist * e.strafeDir
                        val approach = if (dist > e.type.preferredRange) 0.55f else -0.15f
                        moveEnemyWithAvoidance(e, (perpX * 0.88f + (dx / dist) * approach) * moveSpd * dt, (perpZ * 0.88f + (dz / dist) * approach) * moveSpd * dt)
                        e.walkCycle += dt * 11f
                    }
                    else -> {
                        e.state = EnemyAiState.ATTACK
                        val perpX = -dz / dist * e.strafeDir
                        val perpZ = dx / dist * e.strafeDir
                        val backoff = if (dist < e.type.preferredRange * 0.62f) -0.45f else 0f
                        moveEnemyWithAvoidance(e, (perpX * 0.62f + (dx / dist) * backoff) * moveSpd * dt, (perpZ * 0.62f + (dz / dist) * backoff) * moveSpd * dt)
                        e.walkCycle += dt * 5f
                    }
                }
            }

            if (e.stateTimer <= 0f) {
                e.strafeDir = -e.strafeDir
                // Tactical robots periodically duck toward cover mid-fight
                if (!e.type.isBoss && e.alerted && e.type == EnemyType.COMBAT_ANDROID && Random.nextFloat() < 0.35f) {
                    chooseCoverTarget(e)?.let { (cx, cz) ->
                        e.coverX = cx; e.coverZ = cz; e.hasCoverTarget = true
                        e.state = EnemyAiState.SEEK_COVER
                    }
                }
                e.stateTimer = 1.6f + Random.nextFloat() * 1.6f
            }

            if (e.type.isFlying) {
                e.y = 2.65f + sin(worldTime * 3.2f + e.id) * 0.55f
            }

            // Enemy firing & telegraphing (never fires through solid walls!)
            if (canSee && e.fireTimer <= 0f && e.bossOverheatTimer <= 0f) {
                if (e.type == EnemyType.SNIPER_BOT && e.telegraphProgress < 1f) {
                    e.state = EnemyAiState.TELEGRAPH
                    if (!e.chargeSoundPlayed) {
                        e.chargeSoundPlayed = true
                        sound.playSniperCharge(computePan(e.x, e.z), computeAtten(e.x, e.z))
                    }
                    e.telegraphProgress += dt * 0.92f
                } else {
                    e.telegraphProgress = 0f
                    e.chargeSoundPlayed = false
                    e.muzzleFlash = 1.0f
                    e.recoilKick = 1.0f
                    fireEnemyWeapon(e)
                    val enemySound = when (e.type) {
                        EnemyType.SNIPER_BOT -> "sniper"
                        EnemyType.HEAVY_MECH, EnemyType.TITAN_BOSS -> "hmg"
                        EnemyType.ASSASSIN_UNIT -> "smg"
                        EnemyType.SCOUT_DRONE -> "plasma"
                        else -> "ar"
                    }
                    sound.playEnemyWeaponFire(enemySound, computePan(e.x, e.z), computeAtten(e.x, e.z))
                    val cdMul = if (e.type.isBoss && e.bossPhase == 2) 0.66f else 1.0f
                    e.fireTimer = e.type.fireCooldown * cdMul * (0.85f + Random.nextFloat() * 0.3f)
                }
            } else if (!canSee) {
                e.telegraphProgress = 0f
                e.chargeSoundPlayed = false
            }
        }
        enemies.removeAll(toRemove)
    }

    private fun stepBossMechanics(e: ActiveEnemy, dt: Float, dist: Float, moveSpd: Float, dx: Float, dz: Float, canSee: Boolean) {
        if (e.bossOverheatTimer > 0f) {
            e.bossOverheatTimer -= dt
            if (Random.nextFloat() < 0.35f) {
                spawnParticle(e.x + (Random.nextFloat() - 0.5f) * 2f, 3.2f, e.z + (Random.nextFloat() - 0.5f) * 2f, 0f, 3.0f, 0f, 0.25f, 1f, 0.35f, 0.12f, 0.45f, -1f)
            }
            return
        }

        e.bossStepTimer -= dt
        if (e.bossStepTimer <= 0f) {
            e.bossStepTimer = if (e.bossPhase == 2) 0.72f else 0.95f
            val atten = computeAtten(e.x, e.z)
            sound.playTitanStomp(computePan(e.x, e.z), atten)
            if (atten > 0.25f) screenShakeAmount = (screenShakeAmount + 0.16f * atten).coerceAtMost(0.8f)
        }

        e.bossSlamTimer -= dt
        if (e.bossSlamTimer <= 0f) {
            e.bossSlamTimer = if (e.bossPhase == 2) 5.8f else 8.2f
            sound.playShockwave(computePan(e.x, e.z), computeAtten(e.x, e.z))
            spawnShockwave(e.x, e.z, 22f, 13.5f, 1f, 0.28f, 0.08f, bossAtk = true)
            e.bossAttackCycle++
            if (e.bossAttackCycle % 3 == 0) {
                e.bossOverheatTimer = 2.8f
                waveBannerText = "TITAN OVERHEATED — HIT CHEST CORE!"
                waveBannerTimer = 2.4f
            }
        }

        if (!canSee || dist > e.type.preferredRange * 0.9f) {
            moveEnemyWithAvoidance(e, (dx / dist) * moveSpd * dt, (dz / dist) * moveSpd * dt)
            e.walkCycle += dt * 4.5f
        } else {
            val perpX = -dz / dist * e.strafeDir
            val perpZ = dx / dist * e.strafeDir
            moveEnemyWithAvoidance(e, perpX * moveSpd * 0.55f * dt, perpZ * moveSpd * 0.55f * dt)
            e.walkCycle += dt * 3.8f
        }
    }

    private fun fireEnemyWeapon(e: ActiveEnemy) {
        val sx = e.x; val sy = e.y + e.type.height * 0.72f; val sz = e.z
        val tx = playerX; val ty = getEyeY() - 0.15f; val tz = playerZ
        val dx = tx - sx; val dy = ty - sy; val dz = tz - sz
        val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        val spread = when (e.type) {
            EnemyType.SNIPER_BOT -> 0.015f
            EnemyType.ASSASSIN_UNIT -> 0.055f
            else -> 0.085f
        }
        val rdx = dx / dist + (Random.nextFloat() * 2f - 1f) * spread
        val rdy = dy / dist + (Random.nextFloat() * 2f - 1f) * spread * 0.4f
        val rdz = dz / dist + (Random.nextFloat() * 2f - 1f) * spread
        val nLen = sqrt(rdx * rdx + rdy * rdy + rdz * rdz).coerceAtLeast(0.01f)

        val boltSpeed = when (e.type) {
            EnemyType.SNIPER_BOT -> 56f
            EnemyType.HEAVY_MECH -> 30f
            EnemyType.TITAN_BOSS -> 32f
            else -> 36f
        }
        val vol = if (e.type.isBoss) 2 else 1
        repeat(vol) { idx ->
            val offset = if (vol == 2) (if (idx == 0) -1.0f else 1.0f) else 0f
            projectiles += ActiveProjectile(
                x = sx + cos(e.yaw) * offset, y = sy, z = sz + sin(e.yaw) * offset,
                vx = (rdx / nLen) * boltSpeed, vy = (rdy / nLen) * boltSpeed, vz = (rdz / nLen) * boltSpeed,
                isPlayer = false,
                isExplosive = e.type.isBoss && e.bossPhase == 2,
                isGrenade = false,
                damage = e.type.attackDamage,
                splashRadius = if (e.type.isBoss) 3.4f else 0f,
                r = 1.0f, g = 0.22f, b = 0.16f,
                life = 3.0f,
            )
        }
    }

    private fun moveEnemyWithAvoidance(e: ActiveEnemy, mx: Float, mz: Float) {
        val r = e.type.radius
        val bound = currentMap.halfSize - 2.0f
        // Soft separation from other enemies so squads fan out cleanly instead of stacking
        var sepX = 0f; var sepZ = 0f
        for (other in enemies) {
            if (other.id == e.id || other.state == EnemyAiState.DEAD) continue
            val ddx = e.x - other.x; val ddz = e.z - other.z
            val d = hypot(ddx, ddz)
            val minD = r + other.type.radius + 0.55f
            if (d in 0.01f..minD) {
                sepX += (ddx / d) * (minD - d) * 0.25f
                sepZ += (ddz / d) * (minD - d) * 0.25f
            }
        }
        val tmx = mx + sepX * 0.12f
        val tmz = mz + sepZ * 0.12f

        if (e.type.isFlying) {
            e.x = (e.x + tmx).coerceIn(-bound, bound)
            e.z = (e.z + tmz).coerceIn(-bound, bound)
            return
        }
        val nx = (e.x + tmx).coerceIn(-bound, bound)
        val nz = (e.z + tmz).coerceIn(-bound, bound)
        if (!collidesWorld(nx, e.y, e.z, r)) e.x = nx
        else {
            // Wall-slide steering nudge to avoid getting stuck on corners
            val sidestep = e.z + (if (e.strafeDir > 0) 1f else -1f) * abs(tmx) * 0.9f
            if (!collidesWorld(e.x, e.y, sidestep, r)) e.z = sidestep.coerceIn(-bound, bound)
        }
        if (!collidesWorld(e.x, e.y, nz, r)) e.z = nz
    }

    private fun stepProjectiles(dt: Float) {
        val remove = mutableListOf<ActiveProjectile>()
        for (p in projectiles) {
            p.life -= dt
            if (p.isGrenade) p.vy -= 18f * dt
            val nx = p.x + p.vx * dt; val ny = p.y + p.vy * dt; val nz = p.z + p.vz * dt

            var hit = false
            if (p.isGrenade && ny <= 0.25f) {
                p.y = 0.25f; p.vy = -p.vy * 0.42f; p.vx *= 0.65f; p.vz *= 0.65f
            } else {
                p.x = nx; p.y = ny; p.z = nz
                if (p.y <= 0.05f || collidesWorld(p.x, p.y, p.z, 0.2f)) hit = true
            }

            if (p.isPlayer && !p.isGrenade) {
                for (e in enemies) {
                    if (e.state == EnemyAiState.DEAD) continue
                    if (hypot(p.x - e.x, p.z - e.z) < e.type.radius + 0.35f &&
                        p.y >= e.y && p.y <= e.y + e.type.height
                    ) {
                        hit = true
                        if (!p.isExplosive) damageEnemy(e, p.damage, false, p.x, p.y, p.z)
                        break
                    }
                }
            } else if (!p.isPlayer) {
                val distP = hypot(p.x - playerX, p.z - playerZ)
                if (distP < 0.78f && p.y >= playerY && p.y <= getEyeY() + 0.35f) {
                    hit = true
                    damagePlayer(p.damage, p.x, p.z)
                }
            }

            if (p.life <= 0f || hit) {
                if (p.isExplosive || p.isGrenade) detonate(p)
                else spawnImpactSparks(p.x, p.y, p.z, p.r, p.g, p.b, 4)
                remove += p
            }
        }
        projectiles.removeAll(remove)
    }

    private fun detonate(p: ActiveProjectile) {
        sound.playExplosion(computePan(p.x, p.z), computeAtten(p.x, p.z))
        spawnExplosion(p.x, p.y + 0.3f, p.z, p.splashRadius, 1.0f, 0.45f, 0.12f)
        if (p.isPlayer) {
            for (e in enemies) {
                if (e.state == EnemyAiState.DEAD) continue
                val d = sqrt((e.x - p.x).pow(2) + (e.y + 1f - p.y).pow(2) + (e.z - p.z).pow(2))
                if (d <= p.splashRadius + e.type.radius) {
                    val falloff = (1f - d / (p.splashRadius + e.type.radius + 0.5f)).coerceIn(0.35f, 1f)
                    damageEnemy(e, p.damage * falloff, false, e.x, e.y + 1.2f, e.z)
                }
            }
        } else {
            val d = hypot(playerX - p.x, playerZ - p.z)
            if (d <= p.splashRadius) damagePlayer(p.damage * (1f - d / (p.splashRadius + 1f)), p.x, p.z)
        }
    }

    private fun damagePlayer(rawDmg: Float, srcX: Float, srcZ: Float) {
        if (matchOutcome != null) return
        val dmg = if (activeHero == HeroId.TITAN) rawDmg * 0.78f else rawDmg
        lastDamageTakenTimer = 0f
        damageFlashAlpha = (damageFlashAlpha + 0.65f).coerceAtMost(0.95f)
        damageAngleRad = atan2(srcX - playerX, -(srcZ - playerZ)) - playerYaw
        screenShakeAmount = (screenShakeAmount + 0.28f).coerceAtMost(0.9f)
        sound.playPlayerHurt()
        onVibrate(32L)

        if (playerArmor > 0f) {
            val absorb = min(playerArmor, dmg * 0.72f)
            playerArmor -= absorb
            playerHealth -= (dmg - absorb)
        } else {
            playerHealth -= dmg
        }

        if (playerHealth <= 0f) {
            playerHealth = 0f
            finishMatch(victory = false)
        }
    }

    private fun stepPools(dt: Float) {
        for (tr in tracerPool) {
            if (!tr.active) continue
            tr.life -= dt
            if (tr.life <= 0f) tr.active = false
        }
        for (pt in particlePool) {
            if (!pt.active) continue
            pt.life -= dt
            pt.vy -= pt.gravity * dt
            pt.x += pt.vx * dt; pt.y += pt.vy * dt; pt.z += pt.vz * dt
            if (pt.y < 0.05f) { pt.y = 0.05f; pt.vy *= -0.3f }
            if (pt.life <= 0f) pt.active = false
        }
        for (c in casingPool) {
            if (!c.active) continue
            c.life -= dt
            c.vy -= 14f * dt
            c.x += c.vx * dt; c.y += c.vy * dt; c.z += c.vz * dt
            c.rotX += 540f * dt; c.rotZ += 360f * dt
            if (c.y <= 0.06f) {
                c.y = 0.06f
                c.vy = -c.vy * 0.42f
                c.vx *= 0.55f; c.vz *= 0.55f
                if (!c.bounced) {
                    c.bounced = true
                    sound.playCasingClink()
                }
            }
            if (c.life <= 0f) c.active = false
        }
        for (s in shockwavePool) {
            if (!s.active) continue
            s.radius += s.speed * dt
            if (s.isBossAttack && !s.damagedPlayer) {
                val dist = hypot(playerX - s.x, playerZ - s.z)
                // Player can dodge Titan ground-slam shockwave by jumping over it!
                if (abs(dist - s.radius) < 1.35f && playerY < 0.9f) {
                    s.damagedPlayer = true
                    damagePlayer(22f, s.x, s.z)
                }
            }
            if (s.radius >= s.maxRadius) s.active = false
        }
    }

    private fun stepAmbientEffects(dt: Float) {
        val activeCount = particlePool.count { it.active }
        val maxAmbient = (56 * settings.graphicsPreset.particleMultiplier).toInt()
        if (activeCount < maxAmbient && Random.nextFloat() < 0.45f) {
            val w = currentMap.mapId.weatherType
            val (r, g, b, grav, size) = when (w) {
                WeatherType.SNOW -> arrayOf(0.88f, 0.94f, 1.0f, 1.8f, 0.09f)
                WeatherType.SAND -> arrayOf(0.88f, 0.66f, 0.36f, 0.6f, 0.10f)
                WeatherType.ASH -> arrayOf(0.68f, 0.70f, 0.66f, 1.1f, 0.08f)
                WeatherType.SPARKS -> arrayOf(1.0f, 0.56f, 0.18f, 2.2f, 0.07f)
            }
            spawnParticle(
                x = playerX + (Random.nextFloat() * 2f - 1f) * 24f,
                y = if (w == WeatherType.SPARKS) 0.5f + Random.nextFloat() * 4f else 10f + Random.nextFloat() * 6f,
                z = playerZ + (Random.nextFloat() * 2f - 1f) * 24f,
                vx = if (w == WeatherType.SAND) 5.5f else (Random.nextFloat() * 2f - 1f) * 1.2f,
                vy = if (w == WeatherType.SPARKS) 1.2f else -1.5f,
                vz = (Random.nextFloat() * 2f - 1f) * 1.2f,
                size = size, r = r, g = g, b = b, life = 2.6f, gravity = grav,
            )
        }
        // Subtle rising steam plumes from map vents
        if (Random.nextFloat() < dt * 7f) {
            for (p in currentMap.glowProps) {
                if (p.kind == PropKind.STEAM_VENT) {
                    spawnParticle(
                        p.x + (Random.nextFloat() - 0.5f) * 0.4f,
                        p.y + 0.5f,
                        p.z + (Random.nextFloat() - 0.5f) * 0.4f,
                        (Random.nextFloat() - 0.5f) * 0.6f,
                        2.1f,
                        (Random.nextFloat() - 0.5f) * 0.6f,
                        0.42f, 0.80f, 0.88f, 0.96f, 1.1f, -0.8f,
                    )
                }
            }
        }
    }

    private fun stepPickups(dt: Float) {
        for (pk in pickups) {
            if (!pk.active) {
                pk.respawnTimer -= dt
                if (pk.respawnTimer <= 0f) pk.active = true
                continue
            }
            if (hypot(playerX - pk.x, playerZ - pk.z) < 1.85f) {
                pk.active = false
                pk.respawnTimer = 18f
                sound.playPickup()
                if (pk.isHealth) {
                    playerHealth = (playerHealth + 35f).coerceAtMost(playerMaxHealth)
                    playerArmor = (playerArmor + 35f).coerceAtMost(playerMaxArmor)
                    killFeedText = "+35 HEALTH / ARMOR"
                } else {
                    loadout.forEach { w ->
                        reserveAmmo[w] = ((reserveAmmo[w] ?: 0) + w.magSize * 2).coerceAtMost(w.reserveAmmo)
                    }
                    grenades = (grenades + 1).coerceAtMost(maxGrenades)
                    killFeedText = "+AMMO & +1 GRENADE"
                }
                killFeedTimer = 1.8f
            }
        }
    }

    private fun stepWaveProgression(dt: Float) {
        val aliveCount = enemies.count { it.state != EnemyAiState.DEAD }
        if (aliveCount > 0) return

        waveClearDelay += dt
        if (waveClearDelay < 1.6f) return
        waveClearDelay = 0f

        if (currentMode == GameMode.CAMPAIGN) {
            val total = currentMission?.waves?.size ?: 1
            if (waveIndex >= total) {
                finishMatch(victory = true)
            } else {
                waveIndex++
                if (waveIndex >= 2) checkpointWave = waveIndex
                spawnCurrentWave()
            }
        } else {
            waveIndex++
            playerHealth = (playerHealth + 25f).coerceAtMost(playerMaxHealth)
            playerArmor = playerMaxArmor
            grenades = (grenades + 1).coerceAtMost(maxGrenades)
            spawnCurrentWave()
        }
    }

    private fun findSafeEnemySpawn(prefX: Float, prefZ: Float, type: EnemyType): Pair<Float, Float> {
        val bound = currentMap.halfSize - 2.6f
        val baseX = prefX.coerceIn(-bound, bound)
        val baseZ = prefZ.coerceIn(-bound, bound)
        val r = type.radius + 0.3f
        if (type.isFlying || !collidesWorld(baseX, 0f, baseZ, r)) {
            return baseX to baseZ
        }
        // Spiral search outward until clear walkable ground outside solid geometry
        for (ring in 1..8) {
            val dist = ring * 1.45f
            for (step in 0 until 12) {
                val ang = step * (PI.toFloat() * 2f / 12f)
                val cx = (baseX + cos(ang) * dist).coerceIn(-bound, bound)
                val cz = (baseZ + sin(ang) * dist).coerceIn(-bound, bound)
                if (!collidesWorld(cx, 0f, cz, r)) return cx to cz
            }
        }
        return 0f to -6f
    }

    private fun updateTargetedEnemy() {
        val dir = lookDir()
        val ex = playerX; val ey = getEyeY(); val ez = playerZ
        val wall = raycastObstacles(ex, ey, ez, dir.first, dir.second, dir.third, 95f)
        var best: ActiveEnemy? = null
        var bestDist = wall
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            val d = raycastCylinderEnemy(ex, ey, ez, dir.first, dir.second, dir.third, e)
            if (d != null && d < bestDist) {
                bestDist = d
                best = e
            }
        }
        if (best != null) {
            targetedEnemyName = best.type.displayName
            targetedEnemyHealthFraction = (best.health / best.maxHealth).coerceIn(0f, 1f)
            targetedEnemyIsBoss = best.type.isBoss
        } else {
            targetedEnemyName = null
            targetedEnemyHealthFraction = 0f
            targetedEnemyIsBoss = false
        }
    }

    private fun spawnCurrentWave() {
        val spawns = currentMap.enemySpawns
        var spawnIdx = 0
        var spawnedBoss = false
        fun place(type: EnemyType, overridePos: Pair<Float, Float>? = null, training: Boolean = false, moving: Boolean = false, span: Float = 0f) {
            val pt = overridePos ?: spawns[spawnIdx % spawns.size]
            spawnIdx++
            val jitterX = if (overridePos != null) 0f else (Random.nextFloat() * 2f - 1f) * 1.4f
            val jitterZ = if (overridePos != null) 0f else (Random.nextFloat() * 2f - 1f) * 1.4f
            val (sx, sz) = findSafeEnemySpawn(pt.first + jitterX, pt.second + jitterZ, type)
            val hpScale = if (currentMode == GameMode.SURVIVAL) 1f + (waveIndex - 1) * 0.14f else 1f
            enemies += ActiveEnemy(
                id = nextEnemyId++,
                type = type,
                x = sx,
                y = if (type.isFlying) 2.8f else 0f,
                z = sz,
                yaw = 0f,
                health = type.maxHealth * hpScale,
                maxHealth = type.maxHealth * hpScale,
            ).apply {
                isTrainingTarget = training
                isMovingTarget = moving
                targetBaseX = sx
                targetBaseZ = sz
                targetPatrolSpan = span
                targetPatrolSpeed = if (type.isFlying) 2.1f else 1.5f
            }
            if (type.isBoss) spawnedBoss = true
        }

        if (currentMode == GameMode.CAMPAIGN) {
            val wave = currentMission?.waves?.getOrNull(waveIndex - 1)
            wave?.enemies?.forEach { (type, count) -> repeat(count) { place(type) } }
            waveBannerText = "WAVE $waveIndex / ${currentMission?.waves?.size ?: 1}"
        } else if (currentMode == GameMode.TRAINING) {
            // Stationary close/mid targets, moving strafe targets, and long-range sniper target
            place(EnemyType.COMBAT_ANDROID, overridePos = -5.5f to 8f, training = true, moving = false)
            place(EnemyType.COMBAT_ANDROID, overridePos = 5.5f to 8f, training = true, moving = false)
            place(EnemyType.SCOUT_DRONE, overridePos = 0f to 2f, training = true, moving = true, span = 8f)
            place(EnemyType.ASSASSIN_UNIT, overridePos = 0f to -6f, training = true, moving = true, span = 9f)
            place(EnemyType.SNIPER_BOT, overridePos = 0f to -20f, training = true, moving = false)
            waveBannerText = "TRAINING RANGE // DRILL $waveIndex"
        } else {
            val base = 3 + waveIndex
            repeat(min(base, 5)) { place(EnemyType.COMBAT_ANDROID) }
            repeat(min(waveIndex, 4)) { place(EnemyType.SCOUT_DRONE) }
            if (waveIndex >= 2) repeat(min(waveIndex - 1, 3)) { place(EnemyType.ASSASSIN_UNIT) }
            if (waveIndex >= 3) place(EnemyType.SNIPER_BOT)
            if (waveIndex >= 3) repeat(min((waveIndex - 1) / 2, 2)) { place(EnemyType.HEAVY_MECH) }
            if (waveIndex % 5 == 0) place(EnemyType.TITAN_BOSS)
            waveBannerText = if (waveIndex % 5 == 0) "BOSS WAVE $waveIndex!" else "SURVIVAL WAVE $waveIndex"
        }
        waveBannerTimer = 2.6f

        if (spawnedBoss && !settings.skipIntros) {
            introTimer = 2.4f
            introDuration = 2.4f
            introTitle = "WARNING: ZERO-TITAN"
            introSubtitle = "JUMP SHOCKWAVES • TARGET OVERHEATED CHEST CORE"
            sound.playAlarm()
        }
    }

    private fun finishMatch(victory: Boolean) {
        val hpPct = ((playerHealth / playerMaxHealth) * 100f).roundToInt().coerceIn(0, 100)
        val stars = when {
            !victory -> 0
            hpPct >= 65 -> 3
            hpPct >= 30 -> 2
            else -> 1
        }
        val m = currentMission
        val credits = when {
            currentMode == GameMode.CAMPAIGN && victory -> m?.creditReward ?: 500
            currentMode == GameMode.SURVIVAL -> kills * 28 + waveIndex * 100
            else -> kills * 12
        }
        val cores = when {
            currentMode == GameMode.CAMPAIGN && victory -> m?.coreReward ?: 50
            currentMode == GameMode.SURVIVAL -> waveIndex * 12
            else -> 10
        }
        val xp = when {
            currentMode == GameMode.CAMPAIGN && victory -> m?.xpReward ?: 260
            else -> kills * 22 + waveIndex * 60
        }
        val nextMissionId = if (currentMode == GameMode.CAMPAIGN && victory && m != null && m.id < CampaignData.missions.size) {
            m.id + 1
        } else null

        val outcome = MatchOutcome(
            victory = victory,
            title = if (victory) "VICTORY" else "SIGNAL LOST",
            subtitle = when {
                victory && currentMode == GameMode.CAMPAIGN -> "Mission Complete!"
                victory -> "Sector Cleared!"
                else -> "Survived to Wave $waveIndex"
            },
            score = score,
            kills = kills,
            headshots = headshots,
            waveReached = waveIndex,
            starsEarned = stars,
            creditsEarned = credits,
            coresEarned = cores,
            xpEarned = xp,
            hasNextMission = nextMissionId != null,
            nextMissionId = nextMissionId,
            healthPercentLeft = hpPct,
            canCheckpointRetry = !victory && currentMode == GameMode.CAMPAIGN && checkpointWave > 1,
        )
        matchOutcome = outcome
        if (victory) sound.playVictory() else sound.playDefeat()
        onMatchFinished(outcome)
    }

    private fun computePan(wx: Float, wz: Float): Float {
        val dx = wx - playerX; val dz = wz - playerZ
        val rx = cos(playerYaw); val rz = sin(playerYaw)
        val dot = (dx * rx + dz * rz) / hypot(dx, dz).coerceAtLeast(0.5f)
        return dot.coerceIn(-1f, 1f)
    }

    private fun computeAtten(wx: Float, wz: Float): Float {
        val d = hypot(wx - playerX, wz - playerZ)
        return (1f - d / 56f).coerceIn(0.12f, 1f)
    }

    fun getEyeY(): Float = playerY - landingDip + when {
        slideTimer > 0f -> 1.0f
        crouchHeld -> 1.18f
        else -> 1.72f
    }

    fun lookDir(): Triple<Float, Float, Float> {
        val cp = cos(playerPitch + recoilPitchOffset + scopeSwayY)
        val sp = sin(playerPitch + recoilPitchOffset + scopeSwayY)
        val y = playerYaw + recoilYawOffset + scopeSwayX
        return Triple(sin(y) * cp, sp, -cos(y) * cp)
    }

    private fun collidesWorld(x: Float, y: Float, z: Float, radius: Float): Boolean {
        for (o in currentMap.obstacles) {
            if (!o.blocksBullets) continue
            if (y + 1.5f <= o.minY || y >= o.maxY) continue
            if (o.isWalkable && y >= o.maxY - 0.8f) continue
            val cx = x.coerceIn(o.minX, o.maxX)
            val cz = z.coerceIn(o.minZ, o.maxZ)
            if (hypot(x - cx, z - cz) < radius) return true
        }
        // Closed interactive blast doors block movement
        for (door in currentMap.doors) {
            if (door.openAmount > 0.72f) continue
            val minX = door.x; val maxX = if (door.isHorizontal) door.x + door.width else door.x + 1.0f
            val minZ = door.z; val maxZ = if (door.isHorizontal) door.z + 1.0f else door.z + door.width
            val cx = x.coerceIn(minX, maxX); val cz = z.coerceIn(minZ, maxZ)
            if (hypot(x - cx, z - cz) < radius) return true
        }
        return false
    }

    private fun sampleWalkableFloor(x: Float, z: Float, curY: Float): Float {
        var best = 0f
        for (o in currentMap.obstacles) {
            if (o.isWalkable && x in o.minX..o.maxX && z in o.minZ..o.maxZ && curY >= o.maxY - 1.0f) {
                if (o.maxY > best) best = o.maxY
            }
        }
        return best
    }

    private fun isEnemyUnderCrosshair(): Boolean {
        val d = lookDir()
        val ex = playerX; val ey = getEyeY(); val ez = playerZ
        val wall = raycastObstacles(ex, ey, ez, d.first, d.second, d.third, activeWeapon.range)
        for (e in enemies) {
            if (e.state == EnemyAiState.DEAD) continue
            val hd = raycastCylinderEnemy(ex, ey, ez, d.first, d.second, d.third, e)
            if (hd != null && hd < wall) return true
        }
        return false
    }

    private fun hasLineOfSight(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float): Boolean {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)
        return raycastObstacles(x0, y0, z0, dx / dist, dy / dist, dz / dist, dist) >= dist - 0.3f
    }

    private fun raycastObstacles(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, maxDist: Float): Float {
        var best = maxDist
        for (o in currentMap.obstacles) {
            if (!o.blocksBullets) continue
            var tmin = 0f; var tmax = best
            fun slab(orig: Float, dir: Float, minB: Float, maxB: Float): Boolean {
                if (abs(dir) < 0.0001f) return orig in minB..maxB
                var t1 = (minB - orig) / dir; var t2 = (maxB - orig) / dir
                if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
                tmin = max(tmin, t1); tmax = min(tmax, t2)
                return tmin <= tmax
            }
            if (slab(ox, dx, o.minX, o.maxX) && slab(oy, dy, o.minY, o.maxY) && slab(oz, dz, o.minZ, o.maxZ)) {
                if (tmin in 0f..best) best = tmin
            }
        }
        if (dy < -0.0001f) {
            val tg = -oy / dy
            if (tg in 0f..best) best = tg
        }
        return best
    }

    private fun raycastCylinderEnemy(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, e: ActiveEnemy): Float? {
        val ex = e.x - ox; val ez = e.z - oz
        val a = dx * dx + dz * dz
        if (a < 0.0001f) return null
        val tProj = (ex * dx + ez * dz) / a
        if (tProj < 0f) return null
        val px = ox + dx * tProj - e.x; val pz = oz + dz * tProj - e.z
        val r = e.type.radius * 1.15f
        if (px * px + pz * pz > r * r) return null
        val hitY = oy + dy * tProj
        return if (hitY in (e.y - 0.1f)..(e.y + e.type.height + 0.15f)) tProj else null
    }

    fun buildHudSnapshot(): HudSnapshot {
        synchronized(entityLock) {
            val boss = enemies.firstOrNull { it.type.isBoss && it.state != EnemyAiState.DEAD }
            val maxMag = effectiveMagSize()
            val optic = activeOptic()
            return HudSnapshot(
                health = playerHealth, maxHealth = playerMaxHealth,
                armor = playerArmor, maxArmor = playerMaxArmor,
                ammoInMag = magAmmo[activeWeapon] ?: maxMag, magSize = maxMag,
                reserveAmmo = reserveAmmo[activeWeapon] ?: 0,
                isReloading = isReloading,
                reloadProgress = if (isReloading && reloadDuration > 0f) 1f - (reloadTimer / reloadDuration).coerceIn(0f, 1f) else 0f,
                reloadStage = reloadStage,
                isInspecting = isInspecting,
                isMeleeing = isMeleeing,
                meleeCooldownProgress = (1f - (meleeCooldown / meleeCooldownDuration)).coerceIn(0f, 1f),
                isAds = adsHeld,
                adsTransition = adsTransition,
                activeOptic = optic,
                isSuppressed = isWeaponSuppressed(),
                isBreathHeld = breathHeld && adsTransition > 0.5f,
                breathStamina = breathStamina,
                isSprinting = sprintHeld || (settings.autoSprint && moveInputY > 0.72f),
                isCrouching = crouchHeld, isSliding = slideTimer > 0f,
                grenades = grenades, maxGrenades = maxGrenades,
                dashCooldownProgress = (1f - (slideCooldown / 1.35f)).coerceIn(0f, 1f),
                activeWeapon = activeWeapon, loadout = loadout,
                crosshairSpread = currentCrosshairSpread,
                hitMarkerAlpha = hitMarkerAlpha, hitMarkerCrit = hitMarkerCrit,
                hitDamageValue = hitDamageValue, hitDamageAlpha = hitDamageAlpha,
                targetedEnemyName = targetedEnemyName,
                targetedEnemyHealthFraction = targetedEnemyHealthFraction,
                targetedEnemyIsBoss = targetedEnemyIsBoss,
                damageFlashAlpha = damageFlashAlpha, damageAngleRad = damageAngleRad,
                killFeedText = killFeedText,
                objectiveBanner = currentMission?.objectives?.firstOrNull() ?: if (currentMode == GameMode.TRAINING) "Test Optics, Recoil & Accuracy" else "Eliminate Hostile Machines",
                waveIndex = waveIndex, totalWaves = totalWaves,
                enemiesAlive = enemies.count { it.state != EnemyAiState.DEAD },
                score = score, combo = combo, kills = kills, headshots = headshots,
                bossName = boss?.type?.displayName,
                bossHealthFraction = boss?.let { (it.health / it.maxHealth).coerceIn(0f, 1f) } ?: 0f,
                bossOverheated = (boss?.bossOverheatTimer ?: 0f) > 0f,
                bossPhase = boss?.bossPhase ?: 1,
                playerX = playerX, playerZ = playerZ, playerYaw = playerYaw,
                radarBlips = enemies.filter { it.state != EnemyAiState.DEAD }.map { RadarBlip(it.x, it.z, it.type.isBoss, it.alerted) },
                radarPickups = pickups.filter { it.active }.map { RadarPickup(it.x, it.z, it.isHealth) },
                fps = currentFps,
                activeParticles = particlePool.count { it.active },
                activeCasings = casingPool.count { it.active },
                culledObjects = lastCulledCount,
                isPaused = isPaused, outcome = matchOutcome,
                isTrainingMode = currentMode == GameMode.TRAINING,
                trainingShots = trainingShots,
                trainingHits = trainingHits,
                trainingHeadshots = trainingHeadshots,
                interactPrompt = interactPrompt,
                missionTitle = if (currentMode == GameMode.CAMPAIGN) (currentMission?.title ?: "Campaign") else if (currentMode == GameMode.SURVIVAL) "Survival" else "Training Range",
                objectives = currentMission?.objectives ?: if (currentMode == GameMode.TRAINING) listOf("Clear Moving & Long-Range Targets") else listOf("Survive Endless Waves"),
                waveBannerText = waveBannerText,
                introActive = introTimer > 0f,
                introTitle = introTitle, introSubtitle = introSubtitle,
                tutorialHint = tutorialHint,
                canRespawnCheckpoint = currentMode == GameMode.CAMPAIGN && checkpointWave > 1,
                checkpointWave = checkpointWave,
                motionBlurStrength = motionBlurStrength,
                gyroActive = settings.gyroEnabled,
                surfaceName = currentMap.mapId.surfaceType.displayName,
            )
        }
    }
}
