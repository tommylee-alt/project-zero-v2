package com.example.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.example.game.data.SurfaceType
import com.example.game.data.WeaponCategory
import com.example.game.data.WeaponId
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

data class AudioAssetInfo(
    val key: String,
    val category: String,
    val source: String,
    val license: String,
    val variants: Int,
)

class SoundEngine(private val context: Context) {
    private val sampleRate = 44100
    private var soundPool: SoundPool? = null
    private val soundIds = ConcurrentHashMap<String, Int>()
    private val variantCounts = ConcurrentHashMap<String, Int>()

    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var musicVolume: Float = 0.45f
    @Volatile var ambienceVolume: Float = 0.50f
    @Volatile private var inGameplay: Boolean = false
    @Volatile private var released: Boolean = false
    @Volatile private var currentIndoor: Boolean = true

    private var musicThread: Thread? = null
    private var initThread: Thread? = null

    val assetRegistry: List<AudioAssetInfo> = listOf(
        AudioAssetInfo("ar", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("bullpup", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("heavy_ar", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("smg", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("rapid_smg", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("shotgun", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("auto_shotgun", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("sniper", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("semi_sniper", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("lmg", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("hmg", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("pistol", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 3),
        AudioAssetInfo("heavy_pistol", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("plasma", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("energy", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("rocket", "Weapon Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("suppressed_light", "Suppressed Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("suppressed_heavy", "Suppressed Fire", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("distant_shot", "Acoustic Tail", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("mag_out", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("mag_in", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("bolt_rack", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("shell_load", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("slide_rack", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("cover_open", "Reload Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("empty_click", "Handling Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("weapon_switch", "Handling Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("ads_in", "Handling Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("ads_out", "Handling Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("melee_swing", "Combat Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("melee_hit", "Combat Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("breath_hold", "Combat Foley", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("step_concrete", "Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("step_metal", "Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("step_gravel", "Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("step_snow", "Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("step_sand", "Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 2),
        AudioAssetInfo("land_thud", "Movement", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
        AudioAssetInfo("enemy_step", "Spatial Footstep", "Original 44.1kHz Procedural Foley", "Project-Zero Generated", 1),
    )

    init {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(28)
                .setAudioAttributes(attrs)
                .build()

            initThread = Thread({
                runCatching {
                    val dir = File(context.cacheDir, "pz_sfx_v3").apply { mkdirs() }
                    // Primary weapons with layered transients & variations
                    registerVariations(dir, "ar", 3) { v ->
                        synthLayeredGunshot(0.24f, 185f + v * 12f, 44f, 0.72f, 0.88f, boltDelay = 0.048f, crackHz = 2150f + v * 180f, indoorTail = 0.14f)
                    }
                    registerVariations(dir, "bullpup", 3) { v ->
                        synthLayeredGunshot(0.21f, 225f + v * 14f, 52f, 0.68f, 0.84f, boltDelay = 0.042f, crackHz = 2500f + v * 200f, indoorTail = 0.12f)
                    }
                    registerVariations(dir, "heavy_ar", 3) { v ->
                        synthLayeredGunshot(0.30f, 152f + v * 8f, 34f, 0.78f, 0.96f, boltDelay = 0.058f, crackHz = 1780f + v * 140f, indoorTail = 0.18f)
                    }
                    registerVariations(dir, "smg", 3) { v ->
                        synthLayeredGunshot(0.14f, 295f + v * 20f, 82f, 0.66f, 0.68f, boltDelay = 0.032f, crackHz = 2850f + v * 220f, indoorTail = 0.08f)
                    }
                    registerVariations(dir, "rapid_smg", 3) { v ->
                        synthLayeredGunshot(0.11f, 330f + v * 22f, 96f, 0.64f, 0.62f, boltDelay = 0.025f, crackHz = 3150f + v * 210f, indoorTail = 0.06f)
                    }
                    registerVariations(dir, "shotgun", 2) { v ->
                        synthShotgunBlast(heavy = true, seed = v)
                    }
                    registerVariations(dir, "auto_shotgun", 2) { v ->
                        synthShotgunBlast(heavy = false, seed = v)
                    }
                    registerVariations(dir, "sniper", 2) { v ->
                        synthRailSniper(boltAction = true, seed = v)
                    }
                    registerVariations(dir, "semi_sniper", 2) { v ->
                        synthRailSniper(boltAction = false, seed = v)
                    }
                    registerVariations(dir, "lmg", 2) { v ->
                        synthLayeredGunshot(0.26f, 168f + v * 10f, 40f, 0.76f, 0.90f, boltDelay = 0.050f, crackHz = 1950f + v * 150f, indoorTail = 0.15f)
                    }
                    registerVariations(dir, "hmg", 2) { v ->
                        synthLayeredGunshot(0.34f, 118f + v * 7f, 28f, 0.84f, 1.0f, boltDelay = 0.064f, crackHz = 1480f + v * 120f, indoorTail = 0.20f)
                    }
                    registerVariations(dir, "pistol", 3) { v ->
                        synthLayeredGunshot(0.16f, 265f + v * 18f, 68f, 0.62f, 0.74f, boltDelay = 0.036f, crackHz = 2700f + v * 190f, indoorTail = 0.09f)
                    }
                    registerVariations(dir, "heavy_pistol", 2) { v ->
                        synthLayeredGunshot(0.28f, 162f + v * 10f, 36f, 0.78f, 0.94f, boltDelay = 0.054f, crackHz = 1860f + v * 140f, indoorTail = 0.16f)
                    }
                    registerVariations(dir, "plasma", 2) { v -> synthPlasma(heavy = false, seed = v) }
                    registerVariations(dir, "energy", 2) { v -> synthPlasma(heavy = true, seed = v) }
                    registerSynth(dir, "rocket", synthRocketLaunch())

                    // Suppressed & distant acoustic layers
                    registerVariations(dir, "suppressed_light", 2) { v -> synthSuppressed(heavy = false, seed = v) }
                    registerVariations(dir, "suppressed_heavy", 2) { v -> synthSuppressed(heavy = true, seed = v) }
                    registerSynth(dir, "distant_shot", synthDistantTail())

                    // Core combat & feedback
                    registerSynth(dir, "explosion", synthExplosion())
                    registerSynth(dir, "reload", synthMagIn())
                    registerSynth(dir, "hit", synthHitMarker(false))
                    registerSynth(dir, "crit", synthHitMarker(true))
                    registerSynth(dir, "alert", synthAlert())
                    registerSynth(dir, "pickup", synthPickup())
                    registerSynth(dir, "victory", synthVictory())
                    registerSynth(dir, "defeat", synthDefeat())
                    registerSynth(dir, "ui", synthUiClick())
                    registerSynth(dir, "hurt", synthPlayerHurt())
                    registerSynth(dir, "inspect", synthInspectServo())
                    registerSynth(dir, "casing", synthCasingClink())
                    registerSynth(dir, "stomp", synthTitanStomp())
                    registerSynth(dir, "shockwave", synthShockwave())
                    registerSynth(dir, "door", synthDoorHydraulic())
                    registerSynth(dir, "charge", synthSniperCharge())
                    registerSynth(dir, "stagger", synthStaggerSpark())
                    registerSynth(dir, "alarm", synthFacilityAlarm())

                    // Synchronized reload & handling Foley
                    registerSynth(dir, "mag_out", synthMagOut())
                    registerSynth(dir, "mag_in", synthMagIn())
                    registerSynth(dir, "bolt_rack", synthBoltRack())
                    registerSynth(dir, "shell_load", synthShellLoad())
                    registerSynth(dir, "slide_rack", synthSlideRack())
                    registerSynth(dir, "cover_open", synthCoverOpen())
                    registerSynth(dir, "empty_click", synthEmptyClick())
                    registerSynth(dir, "weapon_switch", synthWeaponSwitch())
                    registerSynth(dir, "ads_in", synthAdsRustle(inward = true))
                    registerSynth(dir, "ads_out", synthAdsRustle(inward = false))
                    registerSynth(dir, "melee_swing", synthMeleeSwing())
                    registerSynth(dir, "melee_hit", synthMeleeHit())
                    registerSynth(dir, "breath_hold", synthBreathHold())

                    // Surface-specific footsteps
                    registerVariations(dir, "step_concrete", 2) { v -> synthSurfaceStep(SurfaceType.CONCRETE, v) }
                    registerVariations(dir, "step_metal", 2) { v -> synthSurfaceStep(SurfaceType.METAL, v) }
                    registerVariations(dir, "step_gravel", 2) { v -> synthSurfaceStep(SurfaceType.GRAVEL, v) }
                    registerVariations(dir, "step_snow", 2) { v -> synthSurfaceStep(SurfaceType.SNOW, v) }
                    registerVariations(dir, "step_sand", 2) { v -> synthSurfaceStep(SurfaceType.SAND, v) }
                    registerSynth(dir, "land_thud", synthLandThud())
                    registerSynth(dir, "enemy_step", synthEnemyStep())
                }
            }, "PzAudioGen").apply {
                isDaemon = true
                start()
            }

            startMusicLoop()
        }
    }

    fun setGameplayActive(active: Boolean) {
        inGameplay = active
    }

    fun setAcousticEnvironment(indoor: Boolean) {
        currentIndoor = indoor
    }

    fun playWeaponFire(weapon: WeaponId, suppressed: Boolean = weapon.isBuiltInSuppressed, indoor: Boolean = currentIndoor) {
        val isHeavy = weapon.categoryEnum == WeaponCategory.SNIPER ||
            weapon.categoryEnum == WeaponCategory.SHOTGUN ||
            weapon.categoryEnum == WeaponCategory.MG ||
            weapon == WeaponId.HEAVY_RIFLE ||
            weapon == WeaponId.HEAVY_PISTOL

        val baseKey = when {
            suppressed && weapon.categoryEnum != WeaponCategory.SPECIAL ->
                if (isHeavy) "suppressed_heavy" else "suppressed_light"
            else -> weapon.soundKey
        }
        val pitch = (if (indoor) 0.96f else 1.03f) + (Random.nextFloat() - 0.5f) * 0.08f
        val gain = when {
            suppressed -> 0.72f
            indoor -> 1.0f
            else -> 0.92f
        }
        playVariant(baseKey, pitch = pitch, gain = gain, pan = 0f)
        if (!suppressed && weapon.categoryEnum != WeaponCategory.SPECIAL) {
            play("distant_shot", pitch = if (indoor) 0.88f else 1.06f, gain = if (indoor) 0.28f else 0.16f, pan = 0f)
        }
    }

    fun playEnemyWeaponFire(soundKey: String, pan: Float, distAtten: Float) {
        if (distAtten <= 0.05f) return
        val key = if (distAtten < 0.35f) "distant_shot" else soundKey
        playVariant(key, pitch = 0.90f + Random.nextFloat() * 0.16f, gain = (distAtten * 0.78f).coerceIn(0f, 0.85f), pan = pan)
    }

    fun playReloadStage(stage: String) {
        when (stage) {
            "mag_out" -> play("mag_out", 0.97f + Random.nextFloat() * 0.06f, 0.74f, 0.08f)
            "mag_in" -> play("mag_in", 0.98f + Random.nextFloat() * 0.05f, 0.80f, 0.05f)
            "bolt_rack" -> play("bolt_rack", 0.96f + Random.nextFloat() * 0.08f, 0.84f, 0.08f)
            "shell_load" -> play("shell_load", 0.94f + Random.nextFloat() * 0.12f, 0.78f, 0.10f)
            "slide_rack" -> play("slide_rack", 0.97f + Random.nextFloat() * 0.07f, 0.82f, 0.06f)
            "cover_open" -> play("cover_open", 0.95f + Random.nextFloat() * 0.08f, 0.82f, 0.05f)
        }
    }

    fun playEmptyClick() = play("empty_click", 0.96f + Random.nextFloat() * 0.08f, 0.65f, 0f)
    fun playWeaponSwitch() = play("weapon_switch", 0.95f + Random.nextFloat() * 0.10f, 0.62f, 0.06f)
    fun playAds(entering: Boolean) = play(if (entering) "ads_in" else "ads_out", 0.95f + Random.nextFloat() * 0.10f, 0.44f, 0f)
    fun playMeleeSwing() = play("melee_swing", 0.92f + Random.nextFloat() * 0.14f, 0.78f, 0.12f)
    fun playMeleeHit() = play("melee_hit", 0.94f + Random.nextFloat() * 0.12f, 0.90f, 0.08f)
    fun playBreathHold() = play("breath_hold", 1.0f, 0.42f, 0f)

    fun playExplosion(pan: Float = 0f, distAtten: Float = 1f) =
        play("explosion", 0.88f + Random.nextFloat() * 0.22f, distAtten, pan)

    fun playReload() = play("mag_in", 1.0f, 0.78f, 0f)
    fun playInspect() = play("inspect", 1.0f, 0.72f, 0.1f)
    fun playCasingClink() = play("casing", 0.9f + Random.nextFloat() * 0.28f, 0.30f, 0.35f)
    fun playHit(crit: Boolean) = play(if (crit) "crit" else "hit", if (crit) 1.06f else 0.95f + Random.nextFloat() * 0.12f, 0.80f, 0f)
    fun playAlert(pan: Float = 0f, distAtten: Float = 1f) = play("alert", 1.0f, 0.58f * distAtten, pan)
    fun playPickup() = play("pickup", 1.0f, 0.78f, 0f)
    fun playVictory() = play("victory", 1.0f, 0.92f, 0f)
    fun playDefeat() = play("defeat", 1.0f, 0.88f, 0f)

    fun playFootstep(surface: SurfaceType = SurfaceType.CONCRETE, speedMul: Float = 1f, pan: Float = 0f, distAtten: Float = 1f) {
        val key = when (surface) {
            SurfaceType.CONCRETE -> "step_concrete"
            SurfaceType.METAL -> "step_metal"
            SurfaceType.GRAVEL -> "step_gravel"
            SurfaceType.SNOW -> "step_snow"
            SurfaceType.SAND -> "step_sand"
        }
        val gain = (0.30f * speedMul.coerceIn(0.45f, 1.35f) * distAtten).coerceIn(0f, 0.55f)
        val pitch = (0.90f + speedMul * 0.12f + (Random.nextFloat() - 0.5f) * 0.14f).coerceIn(0.75f, 1.28f)
        playVariant(key, pitch = pitch, gain = gain, pan = pan)
    }

    fun playEnemyFootstep(pan: Float, distAtten: Float) {
        if (distAtten <= 0.08f) return
        play("enemy_step", 0.88f + Random.nextFloat() * 0.20f, (0.34f * distAtten).coerceIn(0f, 0.45f), pan)
    }

    fun playLandThud(intensity: Float = 1f) =
        play("land_thud", 0.92f + Random.nextFloat() * 0.12f, (0.48f * intensity).coerceIn(0.18f, 0.82f), 0f)

    fun playUiClick() = play("ui", 1.0f, 0.52f, 0f)
    fun playPlayerHurt() = play("hurt", 0.95f + Random.nextFloat() * 0.1f, 0.76f, 0f)
    fun playTitanStomp(pan: Float = 0f, distAtten: Float = 1f) = play("stomp", 0.94f + Random.nextFloat() * 0.12f, 0.95f * distAtten, pan)
    fun playShockwave(pan: Float = 0f, distAtten: Float = 1f) = play("shockwave", 1.0f, 1.0f * distAtten, pan)
    fun playDoor(pan: Float = 0f) = play("door", 1.0f, 0.72f, pan)
    fun playSniperCharge(pan: Float = 0f, distAtten: Float = 1f) = play("charge", 1.0f, 0.58f * distAtten, pan)
    fun playStagger(pan: Float = 0f, distAtten: Float = 1f) = play("stagger", 0.95f + Random.nextFloat() * 0.15f, 0.65f * distAtten, pan)
    fun playAlarm() = play("alarm", 1.0f, 0.52f, 0f)

    private fun playVariant(baseKey: String, pitch: Float, gain: Float, pan: Float) {
        val count = variantCounts[baseKey] ?: 0
        if (count > 1) {
            val idx = Random.nextInt(count)
            play("${baseKey}_$idx", pitch, gain, pan)
        } else {
            play(baseKey, pitch, gain, pan)
        }
    }

    private fun play(key: String, pitch: Float, gain: Float, pan: Float) {
        if (released) return
        val clampedPan = pan.coerceIn(-1f, 1f)
        val base = (sfxVolume * gain).coerceIn(0f, 1f)
        if (base <= 0.01f) return
        val left = base * (1f - clampedPan.coerceAtLeast(0f) * 0.68f)
        val right = base * (1f - (-clampedPan).coerceAtLeast(0f) * 0.68f)
        val id = soundIds[key] ?: return
        runCatching { soundPool?.play(id, left, right, 1, 0, pitch) }
    }

    private fun registerVariations(dir: File, baseKey: String, count: Int, gen: (Int) -> ShortArray) {
        variantCounts[baseKey] = count
        for (i in 0 until count) {
            registerSynth(dir, "${baseKey}_$i", gen(i))
        }
    }

    private fun registerSynth(dir: File, key: String, pcm: ShortArray) {
        if (released) return
        val file = File(dir, "$key.wav")
        if (!file.exists()) writeWav(file, pcm)
        soundPool?.load(file.absolutePath, 1)?.let { soundIds[key] = it }
    }

    private fun writeWav(file: File, samples: ShortArray) {
        val dataSize = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(sampleRate)
            putInt(sampleRate * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize)
        }
        val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { body.putShort(it) }
        FileOutputStream(file).use {
            it.write(header.array())
            it.write(body.array())
        }
    }

    private fun synthLayeredGunshot(
        dur: Float,
        fStart: Float,
        fEnd: Float,
        noiseMix: Float,
        punch: Float,
        boltDelay: Float,
        crackHz: Float,
        indoorTail: Float,
    ): ShortArray {
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0f
        var hp = 0f
        var prevNoise = 0f
        val rng = Random((fStart * 100f).toInt())
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val p = i.toFloat() / n
            val freq = fStart + (fEnd - fStart) * p * p
            phase += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.84f + noise * 0.16f
            hp = (noise - prevNoise) * 0.65f + hp * 0.35f
            prevNoise = noise

            // Layer 1: sub/body punch
            val bodyEnv = exp(-t * (22f - dur * 16f).coerceAtLeast(10f))
            val body = (sin(phase).toFloat() * 0.72f + lp * 0.95f) * bodyEnv

            // Layer 2: supersonic muzzle crack transient
            val crackEnv = exp(-t * 92f)
            val crack = (hp * 0.85f + sin(2.0 * PI * crackHz * t).toFloat() * 0.30f) * crackEnv

            // Layer 3: mechanical bolt return click
            val bt = t - boltDelay
            val bolt = if (bt in 0f..0.032f) {
                exp(-bt * 135f) * (hp * 0.45f + sin(2.0 * PI * 3200.0 * bt).toFloat() * 0.25f) * 0.42f
            } else 0f

            // Layer 4: subtle chamber tail
            val tailEnv = exp(-t * (6.2f / (indoorTail + 0.08f).coerceIn(0.18f, 0.55f)) * 0.35f) * (t / 0.025f).coerceAtMost(1f)
            val tail = lp * tailEnv * indoorTail * 1.4f

            val mixed = ((body * (1f - noiseMix * 0.35f) + crack * (0.65f + noiseMix * 0.45f)) * punch + bolt + tail)
            out[i] = (tanh(mixed * 1.25).toFloat() * 30500f).toInt().toShort()
        }
        return out
    }

    private fun synthShotgunBlast(heavy: Boolean, seed: Int): ShortArray {
        val dur = if (heavy) 0.44f else 0.34f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0f
        val rng = Random(701 + seed * 37)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val freq = (if (heavy) 130f else 155f) * exp(-t * 9.5f) + 28f
            phase += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.87f + noise * 0.13f
            val sub = sin(phase).toFloat() * exp(-t * 9.5f) * 0.85f
            val boom = lp * 2.15f * exp(-t * (if (heavy) 6.5f else 8.2f))
            val crack = noise * exp(-t * 58f) * 0.92f
            val tail = lp * exp(-t * 4.1f) * (t / 0.04f).coerceAtMost(1f) * 0.48f
            out[i] = (tanh((sub + boom + crack + tail) * 1.3).toFloat() * 31000f).toInt().toShort()
        }
        return out
    }

    private fun synthRailSniper(boltAction: Boolean, seed: Int): ShortArray {
        val dur = if (boltAction) 0.54f else 0.40f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p1 = 0.0
        var lp = 0f
        val rng = Random(911 + seed * 53)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val freq = (if (boltAction) 1180f else 880f) * exp(-t * 8.2f) + 52f
            p1 += 2.0 * PI * freq / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.89f + noise * 0.11f
            val rail = sin(p1).toFloat() * exp(-t * 7.2f) * 0.72f
            val crack = noise * exp(-t * 36f) * 0.92f
            val boom = lp * 2.2f * exp(-t * 4.4f)
            val tail = if (t > 0.08f) lp * exp(-(t - 0.08f) * 3.8f) * 0.65f else 0f
            out[i] = (tanh((rail + crack + boom + tail) * 1.25).toFloat() * 31200f).toInt().toShort()
        }
        return out
    }

    private fun synthSuppressed(heavy: Boolean, seed: Int): ShortArray {
        val dur = if (heavy) 0.16f else 0.12f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0f
        val rng = Random(444 + seed * 19)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = (if (heavy) 160f else 220f) * exp(-t * 16f) + 55f
            phase += 2.0 * PI * f / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.72f + noise * 0.28f
            val thump = sin(phase).toFloat() * exp(-t * 32f) * (if (heavy) 0.68f else 0.50f)
            val puff = lp * exp(-t * 42f) * 0.62f
            val click = if (t in 0.032f..0.055f) exp(-(t - 0.032f) * 150f) * sin(2.0 * PI * 2850.0 * t).toFloat() * 0.28f else 0f
            out[i] = (tanh((thump + puff + click) * 1.2).toFloat() * 25000f).toInt().toShort()
        }
        return out
    }

    private fun synthDistantTail(): ShortArray {
        val dur = 0.42f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        val rng = Random(1234)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.94f + noise * 0.06f
            val env = (t / 0.035f).coerceAtMost(1f) * exp(-t * 5.2f)
            out[i] = (lp * env * 1.85f * 26000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    private fun synthPlasma(heavy: Boolean, seed: Int): ShortArray {
        val dur = if (heavy) 0.28f else 0.21f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        val rng = Random(510 + seed * 29)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val freq = (if (heavy) 1820f else 1480f) * exp(-t * 11.5f) + if (heavy) 140f else 185f
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * (if (heavy) 8.5f else 11f))
            val arc = (rng.nextFloat() * 2f - 1f) * exp(-t * 28f) * 0.25f
            val s = (sin(phase).toFloat() + 0.46f * sin(phase * 2.01).toFloat() + arc) * env * 0.72f
            out[i] = (tanh(s * 1.2).toFloat() * 28500f).toInt().toShort()
        }
        return out
    }

    private fun synthRocketLaunch(): ShortArray {
        val dur = 0.56f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var low = 0f
        var p = 0.0
        val rng = Random(808)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            low = low * 0.87f + noise * 0.13f
            p += 2.0 * PI * (128f - 66f * t) / sampleRate
            val env = (t / 0.035f).coerceAtMost(1f) * exp(-t * 3.4f)
            val whoosh = low * 1.95f * env
            val thump = sin(p).toFloat() * 0.62f * exp(-t * 8.5f)
            out[i] = (tanh((whoosh + thump) * 1.25).toFloat() * 30500f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(): ShortArray {
        val dur = 0.86f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        var p = 0.0
        val rng = Random(999)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.91f + noise * 0.09f
            p += 2.0 * PI * (82f * exp(-t * 3.2f) + 26f) / sampleRate
            val env = exp(-t * 3.6f)
            val crack = noise * exp(-t * 36f) * 0.55f
            val s = (lp * 2.25f + sin(p).toFloat() * 0.72f + crack) * env
            out[i] = (tanh(s * 1.3).toFloat() * 31500f).toInt().toShort()
        }
        return out
    }

    private fun synthMagOut(): ShortArray {
        val dur = 0.18f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(201)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val latch = if (t < 0.04f) exp(-t * 95f) * sin(2.0 * PI * 1450.0 * t).toFloat() else 0f
            val slide = if (t in 0.04f..0.15f) {
                val u = (t - 0.04f) / 0.11f
                sin(u * PI).toFloat() * ((rng.nextFloat() * 2f - 1f) * 0.35f + sin(2.0 * PI * (680.0 - u * 260.0) * t).toFloat() * 0.25f)
            } else 0f
            out[i] = ((latch + slide) * 0.72f * 24000f).toInt().toShort()
        }
        return out
    }

    private fun synthMagIn(): ShortArray {
        val dur = 0.22f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(202)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val thud = if (t < 0.08f) exp(-t * 52f) * (sin(2.0 * PI * 380.0 * t).toFloat() * 0.55f + (rng.nextFloat() * 2f - 1f) * 0.35f) else 0f
            val click = if (t in 0.08f..0.16f) exp(-(t - 0.08f) * 90f) * sin(2.0 * PI * 1820.0 * t).toFloat() * 0.65f else 0f
            out[i] = ((thud + click) * 0.85f * 26500f).toInt().toShort()
        }
        return out
    }

    private fun synthBoltRack(): ShortArray {
        val dur = 0.28f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(203)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val pull = if (t in 0.0f..0.11f) exp(-t * 28f) * ((rng.nextFloat() * 2f - 1f) * 0.42f + sin(2.0 * PI * 1120.0 * t).toFloat() * 0.35f) else 0f
            val slam = if (t in 0.13f..0.24f) exp(-(t - 0.13f) * 58f) * ((rng.nextFloat() * 2f - 1f) * 0.55f + sin(2.0 * PI * 1640.0 * t).toFloat() * 0.45f) else 0f
            out[i] = ((pull + slam) * 0.85f * 27000f).toInt().toShort()
        }
        return out
    }

    private fun synthShellLoad(): ShortArray {
        val dur = 0.14f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(204)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 48f)
            val snap = sin(2.0 * PI * 860.0 * t).toFloat() * 0.45f + (rng.nextFloat() * 2f - 1f) * 0.45f
            val click = if (t in 0.055f..0.095f) exp(-(t - 0.055f) * 115f) * sin(2.0 * PI * 2120.0 * t).toFloat() * 0.65f else 0f
            out[i] = ((snap * env + click) * 0.78f * 25500f).toInt().toShort()
        }
        return out
    }

    private fun synthSlideRack(): ShortArray {
        val dur = 0.18f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(205)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val s1 = if (t < 0.07f) exp(-t * 65f) * ((rng.nextFloat() * 2f - 1f) * 0.5f + sin(2.0 * PI * 2400.0 * t).toFloat() * 0.4f) else 0f
            val s2 = if (t in 0.08f..0.16f) exp(-(t - 0.08f) * 75f) * sin(2.0 * PI * 2950.0 * t).toFloat() * 0.65f else 0f
            out[i] = ((s1 + s2) * 0.78f * 25500f).toInt().toShort()
        }
        return out
    }

    private fun synthCoverOpen(): ShortArray {
        val dur = 0.24f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(206)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val clank = exp(-t * 32f) * (sin(2.0 * PI * 520.0 * t).toFloat() * 0.55f + sin(2.0 * PI * 1180.0 * t).toFloat() * 0.30f + (rng.nextFloat() * 2f - 1f) * 0.35f)
            out[i] = (clank * 0.80f * 26000f).toInt().toShort()
        }
        return out
    }

    private fun synthEmptyClick(): ShortArray {
        val dur = 0.055f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val s = exp(-t * 140f) * (sin(2.0 * PI * 2650.0 * t).toFloat() * 0.65f + sin(2.0 * PI * 4120.0 * t).toFloat() * 0.35f)
            out[i] = (s * 24000f).toInt().toShort()
        }
        return out
    }

    private fun synthWeaponSwitch(): ShortArray {
        val dur = 0.16f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(207)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val rustle = (rng.nextFloat() * 2f - 1f) * 0.38f * env
            val clack = if (t in 0.08f..0.13f) exp(-(t - 0.08f) * 95f) * sin(2.0 * PI * 1720.0 * t).toFloat() * 0.48f else 0f
            out[i] = ((rustle + clack) * 21000f).toInt().toShort()
        }
        return out
    }

    private fun synthAdsRustle(inward: Boolean): ShortArray {
        val dur = 0.09f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(if (inward) 208 else 209)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val tone = sin(2.0 * PI * (if (inward) 880.0 else 640.0) * t).toFloat() * 0.22f
            val cloth = (rng.nextFloat() * 2f - 1f) * 0.28f
            out[i] = ((tone + cloth) * env * 15500f).toInt().toShort()
        }
        return out
    }

    private fun synthMeleeSwing(): ShortArray {
        val dur = 0.22f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        val rng = Random(210)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.78f + noise * 0.22f
            out[i] = (lp * env * 1.45f * 24000f).toInt().coerceIn(-32000, 32000).toShort()
        }
        return out
    }

    private fun synthMeleeHit(): ShortArray {
        val dur = 0.18f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(211)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val thud = exp(-t * 28f) * sin(2.0 * PI * (185.0 * exp(-t * 8.0) + 55.0) * t).toFloat() * 0.8f
            val clang = exp(-t * 42f) * sin(2.0 * PI * 1240.0 * t).toFloat() * 0.45f
            val grit = exp(-t * 50f) * (rng.nextFloat() * 2f - 1f) * 0.4f
            out[i] = (tanh((thud + clang + grit) * 1.2).toFloat() * 28500f).toInt().toShort()
        }
        return out
    }

    private fun synthBreathHold(): ShortArray {
        val dur = 0.22f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        val rng = Random(212)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.90f + noise * 0.10f
            out[i] = (lp * env * 1.3f * 14500f).toInt().coerceIn(-25000, 25000).toShort()
        }
        return out
    }

    private fun synthSurfaceStep(surface: SurfaceType, seed: Int): ShortArray {
        val dur = when (surface) {
            SurfaceType.SNOW, SurfaceType.SAND -> 0.13f
            SurfaceType.GRAVEL -> 0.11f
            SurfaceType.METAL -> 0.10f
            SurfaceType.CONCRETE -> 0.09f
        }
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var lp = 0f
        val rng = Random(300 + surface.ordinal * 41 + seed * 17)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.80f + noise * 0.20f
            val s = when (surface) {
                SurfaceType.METAL -> exp(-t * 36f) * (sin(2.0 * PI * 320.0 * t).toFloat() * 0.42f + sin(2.0 * PI * 760.0 * t).toFloat() * 0.24f + noise * 0.28f)
                SurfaceType.CONCRETE -> exp(-t * 44f) * (sin(2.0 * PI * 115.0 * t).toFloat() * 0.52f + lp * 0.68f)
                SurfaceType.GRAVEL -> exp(-t * 34f) * (noise * 0.55f + lp * 0.48f) * (0.65f + 0.35f * sin(t * 210f))
                SurfaceType.SNOW -> sin((t / dur) * PI).toFloat() * (lp * 0.85f + noise * 0.25f) * 0.72f
                SurfaceType.SAND -> sin((t / dur) * PI).toFloat() * (lp * 0.72f + noise * 0.38f) * 0.62f
            }
            out[i] = (s.coerceIn(-1f, 1f) * 18500f).toInt().toShort()
        }
        return out
    }

    private fun synthLandThud(): ShortArray {
        val dur = 0.20f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        val rng = Random(390)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            p += 2.0 * PI * (120f * exp(-t * 14f) + 38f) / sampleRate
            val env = exp(-t * 16f)
            val s = (sin(p).toFloat() * 0.78f + (rng.nextFloat() * 2f - 1f) * 0.35f) * env
            out[i] = (s.coerceIn(-1f, 1f) * 26000f).toInt().toShort()
        }
        return out
    }

    private fun synthEnemyStep(): ShortArray {
        val dur = 0.11f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 34f)
            val s = (sin(2.0 * PI * 145.0 * t).toFloat() * 0.60f + sin(2.0 * PI * 420.0 * t).toFloat() * 0.32f) * env
            out[i] = (s * 17500f).toInt().toShort()
        }
        return out
    }

    private fun synthInspectServo(): ShortArray {
        val dur = 0.42f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        val rng = Random(601)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 420f + sin(t * 24f) * 90f + t * 280f
            phase += 2.0 * PI * f / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val click = if (t in 0.18f..0.22f) exp(-(t - 0.18f) * 80f) * (rng.nextFloat() * 2f - 1f) * 0.6f else 0f
            out[i] = (((sin(phase).toFloat() * 0.32f * env) + click) * 20000f).toInt().toShort()
        }
        return out
    }

    private fun synthCasingClink(): ShortArray {
        val dur = 0.08f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 58f)
            val s = (sin(2.0 * PI * 4200.0 * t).toFloat() * 0.6f + sin(2.0 * PI * 6450.0 * t).toFloat() * 0.4f) * env
            out[i] = (s * 14000f).toInt().toShort()
        }
        return out
    }

    private fun synthTitanStomp(): ShortArray {
        val dur = 0.38f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        val rng = Random(602)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 85f * exp(-t * 7f) + 32f
            p += 2.0 * PI * f / sampleRate
            val env = exp(-t * 6.2f)
            val grit = (rng.nextFloat() * 2f - 1f) * exp(-t * 18f) * 0.35f
            out[i] = ((sin(p).toFloat() * 0.85f + grit) * env * 30000f).toInt().toShort()
        }
        return out
    }

    private fun synthShockwave(): ShortArray {
        val dur = 0.78f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        var lp = 0f
        val rng = Random(603)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 140f * exp(-t * 3.8f) + 28f
            p += 2.0 * PI * f / sampleRate
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.92f + noise * 0.08f
            val env = exp(-t * 3.4f)
            out[i] = (((sin(p).toFloat() * 0.75f) + lp * 1.4f) * env * 28000f).toInt().toShort()
        }
        return out
    }

    private fun synthDoorHydraulic(): ShortArray {
        val dur = 0.55f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        val rng = Random(604)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 120f + t * 180f
            p += 2.0 * PI * f / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            val hiss = (rng.nextFloat() * 2f - 1f) * 0.28f * exp(-t * 4f)
            out[i] = (((sin(p).toFloat() * 0.32f * env) + hiss) * 21000f).toInt().toShort()
        }
        return out
    }

    private fun synthSniperCharge(): ShortArray {
        val dur = 0.45f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 320f + (t / dur) * 1450f
            p += 2.0 * PI * f / sampleRate
            val env = (t / dur).coerceIn(0f, 1f) * 0.7f
            out[i] = (sin(p).toFloat() * env * 19000f).toInt().toShort()
        }
        return out
    }

    private fun synthStaggerSpark(): ShortArray {
        val dur = 0.22f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(605)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 14f)
            val s = (rng.nextFloat() * 2f - 1f) * 0.5f + sin(2.0 * PI * 980.0 * t).toFloat() * 0.45f
            out[i] = (s * env * 20000f).toInt().toShort()
        }
        return out
    }

    private fun synthFacilityAlarm(): ShortArray {
        val dur = 0.58f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 480f + if (t < 0.29f) 240f * (t / 0.29f) else 240f * (1f - (t - 0.29f) / 0.29f)
            p += 2.0 * PI * f / sampleRate
            val env = sin((t / dur) * PI).toFloat()
            out[i] = (sin(p).toFloat() * env * 16000f).toInt().toShort()
        }
        return out
    }

    private fun synthHitMarker(crit: Boolean): ShortArray {
        val dur = if (crit) 0.13f else 0.07f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val freq = if (crit) 2020f else 1380f
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 38f)
            val s = (sin(2.0 * PI * freq * t).toFloat() + if (crit) 0.55f * sin(2.0 * PI * 2700.0 * t).toFloat() else 0f) * env * 0.55f
            out[i] = (s.coerceIn(-1f, 1f) * 23000f).toInt().toShort()
        }
        return out
    }

    private fun synthAlert(): ShortArray {
        val dur = 0.24f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = if (t < 0.12f) 680.0 else 960.0
            val env = exp(-(t % 0.12f) * 18f)
            out[i] = (sin(2.0 * PI * f * t).toFloat() * env * 14500f).toInt().toShort()
        }
        return out
    }

    private fun synthPickup(): ShortArray {
        val dur = 0.28f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = when {
                t < 0.09f -> 523.0
                t < 0.18f -> 659.0
                else -> 784.0
            }
            val env = exp(-(t % 0.09f) * 14f)
            out[i] = (sin(2.0 * PI * f * t).toFloat() * env * 18500f).toInt().toShort()
        }
        return out
    }

    private fun synthVictory(): ShortArray {
        val dur = 0.85f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val notes = floatArrayOf(440f, 554.37f, 659.25f, 880f)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val idx = (t / 0.18f).toInt().coerceAtMost(notes.lastIndex)
            val env = exp(-((t - idx * 0.18f).coerceAtLeast(0f)) * 4.2f)
            val s = sin(2.0 * PI * notes[idx] * t).toFloat() * 0.5f +
                sin(2.0 * PI * notes[idx] * 0.5f * t).toFloat() * 0.25f
            out[i] = (s * env * 22500f).toInt().toShort()
        }
        return out
    }

    private fun synthDefeat(): ShortArray {
        val dur = 0.72f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        var p = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val f = 220f * exp(-t * 1.4f) + 65f
            p += 2.0 * PI * f / sampleRate
            val env = exp(-t * 2.5f)
            out[i] = (sin(p).toFloat() * env * 18000f).toInt().toShort()
        }
        return out
    }

    private fun synthUiClick(): ShortArray {
        val dur = 0.045f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            out[i] = (sin(2.0 * PI * 1120.0 * t).toFloat() * exp(-t * 85f) * 16000f).toInt().toShort()
        }
        return out
    }

    private fun synthPlayerHurt(): ShortArray {
        val dur = 0.22f
        val n = (sampleRate * dur).toInt()
        val out = ShortArray(n)
        val rng = Random(606)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 14f)
            val s = (sin(2.0 * PI * 115.0 * t).toFloat() * 0.7f + (rng.nextFloat() * 2f - 1f) * 0.3f) * env
            out[i] = (s * 21500f).toInt().toShort()
        }
        return out
    }

    private fun startMusicLoop() {
        musicThread = Thread({
            val sr = 16000
            val chunk = 1024
            val buf = ShortArray(chunk)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(chunk * 4)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull() ?: return@Thread

            runCatching { track.play() }
            var sampleIdx = 0L
            val bassNotes = floatArrayOf(55f, 55f, 65.4f, 49f, 55f, 55f, 73.4f, 65.4f)
            var phase1 = 0.0
            var phase2 = 0.0
            while (!released) {
                val mv = musicVolume
                val av = ambienceVolume
                val bpm = if (inGameplay) 118.0 else 72.0
                val samplesPerBeat = (sr * 60.0 / bpm).toLong()
                for (i in 0 until chunk) {
                    val t = (sampleIdx + i).toDouble() / sr
                    val beatIndex = ((sampleIdx + i) / samplesPerBeat).toInt()
                    val beatFrac = ((sampleIdx + i) % samplesPerBeat).toDouble() / samplesPerBeat
                    val root = bassNotes[beatIndex % bassNotes.size]
                    phase1 += 2.0 * PI * root / sr
                    phase2 += 2.0 * PI * (root * 1.5) / sr

                    val drone = (sin(phase1 * 0.5) * 0.45 + sin(t * 2.0 * PI * 38.0) * 0.25) * av * 0.22
                    val pulseEnv = if (inGameplay) exp(-beatFrac * 5.0) else 0.35 + 0.15 * sin(t * 1.2)
                    val synth = (sin(phase1) * 0.55 + sin(phase2) * 0.25) * pulseEnv * mv * 0.28
                    val s = (drone + synth).coerceIn(-0.9, 0.9)
                    buf[i] = (s * 32000.0).toInt().toShort()
                }
                sampleIdx += chunk
                runCatching { track.write(buf, 0, chunk) }
            }
            runCatching {
                track.stop()
                track.release()
            }
        }, "ProjectZeroAudio").apply {
            isDaemon = true
            start()
        }
    }

    fun release() {
        released = true
        runCatching { soundPool?.release() }
        soundPool = null
    }
}
