package com.example.game.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

class ProgressionRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("project_zero_save", Context.MODE_PRIVATE)

    fun loadProgress(): PlayerProgress {
        val raw = prefs.getString("progress_json", null) ?: return PlayerProgress()
        return runCatching {
            val j = JSONObject(raw)
            val missions = mutableMapOf<Int, Int>()
            j.optJSONObject("missions")?.let { mObj ->
                mObj.keys().forEach { k -> missions[k.toInt()] = mObj.optInt(k, 1) }
            }
            val unlockedWeapons = mutableSetOf<WeaponId>()
            j.optJSONArray("unlockedWeapons")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { WeaponId.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedWeapons += it }
                }
            }
            if (unlockedWeapons.isEmpty()) {
                unlockedWeapons += listOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL)
            }
            val weaponLevels = mutableMapOf<WeaponId, Int>()
            j.optJSONObject("weaponLevels")?.let { o ->
                o.keys().forEach { k ->
                    runCatching { WeaponId.valueOf(k) }.getOrNull()?.let { weaponLevels[it] = o.optInt(k, 1) }
                }
            }
            val weaponSkins = mutableMapOf<WeaponId, WeaponSkin>()
            j.optJSONObject("weaponSkins")?.let { o ->
                o.keys().forEach { k ->
                    val w = runCatching { WeaponId.valueOf(k) }.getOrNull()
                    val s = runCatching { WeaponSkin.valueOf(o.getString(k)) }.getOrNull()
                    if (w != null && s != null) weaponSkins[w] = s
                }
            }
            val unlockedSkins = mutableSetOf(WeaponSkin.FACTORY)
            j.optJSONArray("unlockedSkins")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { WeaponSkin.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedSkins += it }
                }
            }
            val weaponAttachments = mutableMapOf<WeaponId, WeaponAttachment>()
            j.optJSONObject("weaponAttachments")?.let { o ->
                o.keys().forEach { k ->
                    val w = runCatching { WeaponId.valueOf(k) }.getOrNull()
                    val a = runCatching { WeaponAttachment.valueOf(o.getString(k)) }.getOrNull()
                    if (w != null && a != null) weaponAttachments[w] = a
                }
            }
            val unlockedAttachments = mutableSetOf(WeaponAttachment.STANDARD)
            j.optJSONArray("unlockedAttachments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { WeaponAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedAttachments += it }
                }
            }

            // Multi-slot weapon attachment configs
            val weaponConfigs = mutableMapOf<WeaponId, WeaponAttachmentLoadout>()
            j.optJSONObject("weaponConfigs")?.let { o ->
                o.keys().forEach { k ->
                    val w = runCatching { WeaponId.valueOf(k) }.getOrNull()
                    val c = o.optJSONObject(k)
                    if (w != null && c != null) {
                        weaponConfigs[w] = WeaponAttachmentLoadout(
                            optic = runCatching { OpticAttachment.valueOf(c.optString("optic", "IRON_SIGHTS")) }.getOrDefault(OpticAttachment.IRON_SIGHTS),
                            muzzle = runCatching { MuzzleAttachment.valueOf(c.optString("muzzle", "NONE")) }.getOrDefault(MuzzleAttachment.NONE),
                            underbarrel = runCatching { UnderbarrelAttachment.valueOf(c.optString("underbarrel", "NONE")) }.getOrDefault(UnderbarrelAttachment.NONE),
                            magazine = runCatching { MagazineAttachment.valueOf(c.optString("magazine", "STANDARD")) }.getOrDefault(MagazineAttachment.STANDARD),
                            accessory = runCatching { AccessoryAttachment.valueOf(c.optString("accessory", "NONE")) }.getOrDefault(AccessoryAttachment.NONE),
                        )
                    }
                }
            }
            val unlockedOptics = mutableSetOf(OpticAttachment.IRON_SIGHTS, OpticAttachment.RED_DOT)
            j.optJSONArray("unlockedOptics")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { OpticAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedOptics += it }
            }
            val unlockedMuzzles = mutableSetOf(MuzzleAttachment.NONE)
            j.optJSONArray("unlockedMuzzles")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { MuzzleAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedMuzzles += it }
            }
            val unlockedUnderbarrels = mutableSetOf(UnderbarrelAttachment.NONE)
            j.optJSONArray("unlockedUnderbarrels")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { UnderbarrelAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedUnderbarrels += it }
            }
            val unlockedMagazines = mutableSetOf(MagazineAttachment.STANDARD)
            j.optJSONArray("unlockedMagazines")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { MagazineAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedMagazines += it }
            }
            val unlockedAccessories = mutableSetOf(AccessoryAttachment.NONE)
            j.optJSONArray("unlockedAccessories")?.let { arr ->
                for (i in 0 until arr.length()) runCatching { AccessoryAttachment.valueOf(arr.getString(i)) }.getOrNull()?.let { unlockedAccessories += it }
            }

            val heroColors = mutableMapOf<HeroId, Long>()
            j.optJSONObject("heroArmorColors")?.let { o ->
                o.keys().forEach { k ->
                    runCatching { HeroId.valueOf(k) }.getOrNull()?.let { heroColors[it] = o.optLong(k, it.armorAccentHex) }
                }
            }
            val loadout = mutableListOf<WeaponId>()
            j.optJSONArray("selectedLoadout")?.let { arr ->
                for (i in 0 until arr.length()) {
                    runCatching { WeaponId.valueOf(arr.getString(i)) }.getOrNull()?.let {
                        if (it in unlockedWeapons && it !in loadout) loadout += it
                    }
                }
            }
            if (loadout.isEmpty()) loadout += WeaponId.ASSAULT_RIFLE
            val claimed = mutableSetOf<String>()
            j.optJSONArray("claimedAchievements")?.let { arr ->
                for (i in 0 until arr.length()) claimed += arr.getString(i)
            }

            PlayerProgress(
                level = j.optInt("level", 1).coerceAtLeast(1),
                xp = j.optInt("xp", 0),
                credits = j.optInt("credits", 1200),
                cores = j.optInt("cores", 60),
                totalKills = j.optInt("totalKills", 0),
                totalHeadshots = j.optInt("totalHeadshots", 0),
                totalBossKills = j.optInt("totalBossKills", 0),
                missionsCompleted = missions,
                survivalBestWave = j.optInt("survivalBestWave", 0),
                survivalBestScore = j.optInt("survivalBestScore", 0),
                unlockedWeapons = unlockedWeapons,
                weaponLevels = weaponLevels,
                weaponSkins = weaponSkins,
                unlockedSkins = unlockedSkins,
                weaponAttachments = weaponAttachments,
                unlockedAttachments = unlockedAttachments,
                weaponConfigs = weaponConfigs,
                unlockedOptics = unlockedOptics,
                unlockedMuzzles = unlockedMuzzles,
                unlockedUnderbarrels = unlockedUnderbarrels,
                unlockedMagazines = unlockedMagazines,
                unlockedAccessories = unlockedAccessories,
                selectedHero = runCatching { HeroId.valueOf(j.optString("selectedHero", "RANGER")) }.getOrDefault(HeroId.RANGER),
                heroArmorColors = heroColors,
                selectedLoadout = loadout.take(4),
                selectedMap = runCatching { MapId.valueOf(j.optString("selectedMap", "SECTOR_07")) }.getOrDefault(MapId.SECTOR_07),
                lastCampaignMissionId = j.optInt("lastCampaignMissionId", 1).coerceIn(1, 6),
                claimedAchievements = claimed,
                damageTakenTotal = j.optInt("damageTakenTotal", 0),
                matchesPlayed = j.optInt("matchesPlayed", 0),
            )
        }.getOrDefault(PlayerProgress())
    }

    fun saveProgress(p: PlayerProgress) {
        val j = JSONObject().apply {
            put("level", p.level)
            put("xp", p.xp)
            put("credits", p.credits)
            put("cores", p.cores)
            put("totalKills", p.totalKills)
            put("totalHeadshots", p.totalHeadshots)
            put("totalBossKills", p.totalBossKills)
            put("missions", JSONObject().apply { p.missionsCompleted.forEach { (k, v) -> put(k.toString(), v) } })
            put("survivalBestWave", p.survivalBestWave)
            put("survivalBestScore", p.survivalBestScore)
            put("unlockedWeapons", JSONArray(p.unlockedWeapons.map { it.name }))
            put("weaponLevels", JSONObject().apply { p.weaponLevels.forEach { (k, v) -> put(k.name, v) } })
            put("weaponSkins", JSONObject().apply { p.weaponSkins.forEach { (k, v) -> put(k.name, v.name) } })
            put("unlockedSkins", JSONArray(p.unlockedSkins.map { it.name }))
            put("weaponAttachments", JSONObject().apply { p.weaponAttachments.forEach { (k, v) -> put(k.name, v.name) } })
            put("unlockedAttachments", JSONArray(p.unlockedAttachments.map { it.name }))
            put("weaponConfigs", JSONObject().apply {
                p.weaponConfigs.forEach { (k, cfg) ->
                    put(k.name, JSONObject().apply {
                        put("optic", cfg.optic.name)
                        put("muzzle", cfg.muzzle.name)
                        put("underbarrel", cfg.underbarrel.name)
                        put("magazine", cfg.magazine.name)
                        put("accessory", cfg.accessory.name)
                    })
                }
            })
            put("unlockedOptics", JSONArray(p.unlockedOptics.map { it.name }))
            put("unlockedMuzzles", JSONArray(p.unlockedMuzzles.map { it.name }))
            put("unlockedUnderbarrels", JSONArray(p.unlockedUnderbarrels.map { it.name }))
            put("unlockedMagazines", JSONArray(p.unlockedMagazines.map { it.name }))
            put("unlockedAccessories", JSONArray(p.unlockedAccessories.map { it.name }))
            put("selectedHero", p.selectedHero.name)
            put("heroArmorColors", JSONObject().apply { p.heroArmorColors.forEach { (k, v) -> put(k.name, v) } })
            put("selectedLoadout", JSONArray(p.selectedLoadout.map { it.name }))
            put("selectedMap", p.selectedMap.name)
            put("lastCampaignMissionId", p.lastCampaignMissionId)
            put("claimedAchievements", JSONArray(p.claimedAchievements.toList()))
            put("damageTakenTotal", p.damageTakenTotal)
            put("matchesPlayed", p.matchesPlayed)
        }
        prefs.edit().putString("progress_json", j.toString()).apply()
    }

    fun loadSettings(): GameSettings {
        val raw = prefs.getString("settings_json", null) ?: return GameSettings()
        return runCatching {
            val j = JSONObject(raw)
            val leftHanded = j.optBoolean("leftHandedHud", false)
            val offsets = mutableMapOf<String, HudOffset>()
            j.optJSONObject("customHudOffsets")?.let { o ->
                o.keys().forEach { k ->
                    o.optJSONObject(k)?.let { v ->
                        offsets[k] = HudOffset(
                            xDp = v.optDouble("x", 0.0).toFloat().coerceIn(-260f, 260f),
                            yDp = v.optDouble("y", 0.0).toFloat().coerceIn(-180f, 180f),
                        )
                    }
                }
            }
            GameSettings(
                graphicsPreset = runCatching { GraphicsPreset.valueOf(j.optString("graphicsPreset", "HIGH")) }.getOrDefault(GraphicsPreset.HIGH),
                fpsCap = runCatching { FpsCap.valueOf(j.optString("fpsCap", "FPS_60")) }.getOrDefault(FpsCap.FPS_60),
                resolutionScale = j.optDouble("resolutionScale", 0.92).toFloat().coerceIn(0.55f, 1.0f),
                shadowsEnabled = j.optBoolean("shadowsEnabled", true),
                shadowQuality = runCatching { QualityLevel.valueOf(j.optString("shadowQuality", "HIGH")) }.getOrDefault(QualityLevel.HIGH),
                textureQuality = runCatching { QualityLevel.valueOf(j.optString("textureQuality", "HIGH")) }.getOrDefault(QualityLevel.HIGH),
                effectsQuality = runCatching { QualityLevel.valueOf(j.optString("effectsQuality", "HIGH")) }.getOrDefault(QualityLevel.HIGH),
                antiAliasing = j.optBoolean("antiAliasing", true),
                vsync = j.optBoolean("vsync", true),
                motionBlur = j.optBoolean("motionBlur", false),
                adaptiveResolution = j.optBoolean("adaptiveResolution", true),
                fov = j.optDouble("fov", 74.0).toFloat().coerceIn(60f, 100f),
                lookSensitivity = j.optDouble("lookSensitivity", 1.0).toFloat().coerceIn(0.35f, 2.5f),
                adsSensitivity = j.optDouble("adsSensitivity", 0.62).toFloat().coerceIn(0.25f, 1.5f),
                joystickSensitivity = j.optDouble("joystickSensitivity", 1.0).toFloat().coerceIn(0.5f, 1.8f),
                aimAcceleration = j.optDouble("aimAcceleration", 0.25).toFloat().coerceIn(0f, 1.0f),
                gyroEnabled = j.optBoolean("gyroEnabled", false),
                gyroSensitivity = j.optDouble("gyroSensitivity", 1.0).toFloat().coerceIn(0.25f, 2.5f),
                invertY = j.optBoolean("invertY", false),
                autoSprint = j.optBoolean("autoSprint", false),
                screenShake = j.optDouble("screenShake", 1.0).toFloat().coerceIn(0f, 1.5f),
                showPerfStats = j.optBoolean("showPerfStats", false),
                musicVolume = j.optDouble("musicVolume", 0.45).toFloat().coerceIn(0f, 1f),
                sfxVolume = j.optDouble("sfxVolume", 0.85).toFloat().coerceIn(0f, 1f),
                ambienceVolume = j.optDouble("ambienceVolume", 0.50).toFloat().coerceIn(0f, 1f),
                hudScale = j.optDouble("hudScale", 1.0).toFloat().coerceIn(0.75f, 1.30f),
                joystickScale = j.optDouble("joystickScale", 1.0).toFloat().coerceIn(0.75f, 1.35f),
                fireButtonScale = j.optDouble("fireButtonScale", 1.0).toFloat().coerceIn(0.8f, 1.35f),
                hudLayoutPreset = runCatching {
                    HudLayoutPreset.valueOf(j.optString("hudLayoutPreset", if (leftHanded) "LEFT_HANDED" else "DEFAULT"))
                }.getOrDefault(HudLayoutPreset.DEFAULT),
                buttonOpacity = j.optDouble("buttonOpacity", 0.88).toFloat().coerceIn(0.4f, 1.0f),
                leftHandedHud = leftHanded,
                customHudOffsets = offsets,
                themeId = runCatching { UiThemeId.valueOf(j.optString("themeId", "SCI_FI_DEFAULT")) }.getOrDefault(UiThemeId.SCI_FI_DEFAULT),
                autoFire = j.optBoolean("autoFire", false),
                skipIntros = j.optBoolean("skipIntros", false),
            )
        }.getOrDefault(GameSettings())
    }

    fun saveSettings(s: GameSettings) {
        val j = JSONObject().apply {
            put("graphicsPreset", s.graphicsPreset.name)
            put("fpsCap", s.fpsCap.name)
            put("resolutionScale", s.resolutionScale.toDouble())
            put("shadowsEnabled", s.shadowsEnabled)
            put("shadowQuality", s.shadowQuality.name)
            put("textureQuality", s.textureQuality.name)
            put("effectsQuality", s.effectsQuality.name)
            put("antiAliasing", s.antiAliasing)
            put("vsync", s.vsync)
            put("motionBlur", s.motionBlur)
            put("adaptiveResolution", s.adaptiveResolution)
            put("fov", s.fov.toDouble())
            put("lookSensitivity", s.lookSensitivity.toDouble())
            put("adsSensitivity", s.adsSensitivity.toDouble())
            put("joystickSensitivity", s.joystickSensitivity.toDouble())
            put("aimAcceleration", s.aimAcceleration.toDouble())
            put("gyroEnabled", s.gyroEnabled)
            put("gyroSensitivity", s.gyroSensitivity.toDouble())
            put("invertY", s.invertY)
            put("autoSprint", s.autoSprint)
            put("screenShake", s.screenShake.toDouble())
            put("showPerfStats", s.showPerfStats)
            put("musicVolume", s.musicVolume.toDouble())
            put("sfxVolume", s.sfxVolume.toDouble())
            put("ambienceVolume", s.ambienceVolume.toDouble())
            put("hudScale", s.hudScale.toDouble())
            put("joystickScale", s.joystickScale.toDouble())
            put("fireButtonScale", s.fireButtonScale.toDouble())
            put("hudLayoutPreset", s.hudLayoutPreset.name)
            put("buttonOpacity", s.buttonOpacity.toDouble())
            put("leftHandedHud", s.leftHandedHud)
            put("customHudOffsets", JSONObject().apply {
                s.customHudOffsets.forEach { (k, v) ->
                    put(k, JSONObject().apply {
                        put("x", v.xDp.toDouble())
                        put("y", v.yDp.toDouble())
                    })
                }
            })
            put("themeId", s.themeId.name)
            put("autoFire", s.autoFire)
            put("skipIntros", s.skipIntros)
        }
        prefs.edit().putString("settings_json", j.toString()).apply()
    }
}
