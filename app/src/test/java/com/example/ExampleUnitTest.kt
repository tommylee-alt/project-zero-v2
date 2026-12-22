package com.example

import com.example.game.data.*
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun allMapsHaveValidBoundsCoverDoorsAndClearSpawns() {
        val expectedFloors = mapOf(
            MapId.SECTOR_07 to TextureKind.FLOOR,
            MapId.LOST_CITY to TextureKind.FLOOR_URBAN,
            MapId.FROST_STATION to TextureKind.FLOOR_FROST,
            MapId.DUST_COLONY to TextureKind.FLOOR_DESERT,
        )
        for (mapId in MapId.entries) {
            val layout = GameMaps.buildLayout(mapId)
            assertEquals("Floor texture mismatch for $mapId", expectedFloors[mapId], layout.floorTexture)
            assertTrue("Map $mapId should have cover anchors", layout.coverAnchors.isNotEmpty())
            assertTrue("Map $mapId should have enemy spawns", layout.enemySpawns.isNotEmpty())
            assertTrue("Map $mapId should have interactive doors or caches", layout.doors.isNotEmpty() || layout.supplyCaches.isNotEmpty())
            for (obs in layout.obstacles) {
                assertTrue("Obstacle minX <= maxX on $mapId", obs.minX <= obs.maxX)
                assertTrue("Obstacle minY <= maxY on $mapId", obs.minY <= obs.maxY)
                assertTrue("Obstacle minZ <= maxZ on $mapId", obs.minZ <= obs.maxZ)
                assertTrue("Roughness in [0,1] on $mapId", obs.roughness in 0f..1f)
                assertTrue("Metallic in [0,1] on $mapId", obs.metallic in 0f..1f)
            }
            for ((sx, sz) in layout.enemySpawns) {
                val blocked = layout.obstacles.any { obs ->
                    obs.minY <= 1.2f && obs.maxY >= 0.4f &&
                        sx > obs.minX - 0.1f && sx < obs.maxX + 0.1f &&
                        sz > obs.minZ - 0.1f && sz < obs.maxZ + 0.1f
                }
                assertFalse("Enemy spawn ($sx, $sz) on $mapId should not be inside an obstacle", blocked)
            }
        }
    }

    @Test
    fun allWeaponsAndCategoriesHaveValidCombatStats() {
        assertEquals(18, WeaponId.entries.size)
        assertEquals(7, WeaponCategory.entries.size)
        val coveredCategories = WeaponId.entries.map { it.categoryEnum }.toSet()
        assertEquals(WeaponCategory.entries.toSet(), coveredCategories)

        for (weapon in WeaponId.entries) {
            assertTrue("${weapon.name} damage > 0", weapon.damage > 0f)
            assertTrue("${weapon.name} magSize > 0", weapon.magSize > 0)
            assertTrue("${weapon.name} fireRate > 0", weapon.fireRatePerSec > 0f)
            assertTrue("${weapon.name} reloadSeconds > 0", weapon.reloadSeconds > 0f)
            assertTrue("${weapon.name} range > 0", weapon.range > 0f)
            assertTrue("${weapon.name} adsSpread <= hipSpread", weapon.adsSpread <= weapon.hipSpread)
            assertTrue("${weapon.name} soundKey non-empty", weapon.soundKey.isNotBlank())
        }
    }

    @Test
    fun attachmentsAndLoadoutConfigWorkCorrectly() {
        assertEquals(7, OpticAttachment.entries.size)
        assertEquals(5, MuzzleAttachment.entries.size)
        assertEquals(4, UnderbarrelAttachment.entries.size)
        assertEquals(3, MagazineAttachment.entries.size)
        assertEquals(4, AccessoryAttachment.entries.size)

        val progress = PlayerProgress()
        val defaultCfg = progress.getWeaponConfig(WeaponId.ASSAULT_RIFLE)
        assertEquals(OpticAttachment.RED_DOT, defaultCfg.optic)
        val fallbackCfg = progress.getWeaponConfig(WeaponId.SNIPER_RIFLE)
        assertEquals(OpticAttachment.IRON_SIGHTS, fallbackCfg.optic)
    }

    @Test
    fun allCampaignMissionsHaveWavesAndRewards() {
        assertEquals(6, CampaignData.missions.size)
        for (mission in CampaignData.missions) {
            assertTrue("${mission.code} has waves", mission.waves.isNotEmpty())
            assertTrue("${mission.code} has objectives", mission.objectives.isNotEmpty())
            assertTrue("${mission.code} creditReward > 0", mission.creditReward > 0)
            for (wave in mission.waves) {
                assertTrue("${mission.code} wave has enemies", wave.enemies.values.sum() > 0)
            }
        }
    }

    @Test
    fun settingsDefaultsAndPresetsAreInSafeRanges() {
        val defaults = GameSettings()
        assertTrue(defaults.resolutionScale in 0.55f..1.0f)
        assertTrue(defaults.buttonOpacity in 0.45f..1.0f)
        assertTrue(defaults.hudScale in 0.75f..1.25f)
        assertTrue(defaults.joystickScale in 0.75f..1.35f)
        assertTrue(defaults.fireButtonScale in 0.75f..1.35f)
        assertTrue(defaults.adsSensitivity in 0.25f..1.5f)
        assertTrue(defaults.joystickSensitivity in 0.6f..1.8f)
        assertTrue(defaults.aimAcceleration in 0f..1.0f)
        assertTrue(defaults.gyroSensitivity in 0.3f..2.5f)
        assertEquals(4, GraphicsPreset.entries.size)
        assertEquals(4, HudLayoutPreset.entries.size)
        assertEquals(5, UiThemeId.entries.size)
    }
}
