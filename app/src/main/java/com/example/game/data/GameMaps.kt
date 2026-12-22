package com.example.game.data

data class AabbObstacle(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float,
    val colorRgb: Triple<Float, Float, Float>,
    val accentRgb: Triple<Float, Float, Float>? = null,
    val isHazard: Boolean = false,
    val isWalkable: Boolean = false,
    val textureKind: TextureKind = TextureKind.METAL_PANEL,
    val blocksBullets: Boolean = true,
    val roughness: Float = 0.58f,
    val metallic: Float = 0.45f,
) {
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f
    val sizeX: Float get() = maxX - minX
    val sizeY: Float get() = maxY - minY
    val sizeZ: Float get() = maxZ - minZ
}

enum class TextureKind {
    FLOOR,
    FLOOR_URBAN,
    FLOOR_FROST,
    FLOOR_DESERT,
    METAL_PANEL,
    HAZARD_CRATE,
    WALL_CONCRETE,
}

data class GlowProp(
    val x: Float,
    val y: Float,
    val z: Float,
    val scaleX: Float,
    val scaleY: Float,
    val scaleZ: Float,
    val colorRgb: Triple<Float, Float, Float>,
    val kind: PropKind,
)

enum class PropKind {
    REACTOR_RING,
    BEACON_PILLAR,
    HOLO_CONSOLE,
    FIRE_PLUME,
    CRYSTAL_SPIRE,
    ROTATING_RADAR,
    VENT_FAN,
    STEAM_VENT,
    WARNING_LIGHT,
    PIPE_RUN,
    WRECKED_VEHICLE,
    DESTROYED_ROBOT,
    TERMINAL_DESK,
}

data class InteractiveDoor(
    val id: Int,
    val x: Float,
    val z: Float,
    val width: Float,
    val height: Float,
    val isHorizontal: Boolean,
    val label: String,
    var openAmount: Float = 0f,
    var isOpen: Boolean = false,
)

data class SupplyCache(
    val id: Int,
    val x: Float,
    val z: Float,
    val label: String,
    var cooldown: Float = 0f,
)

data class CoverAnchor(
    val x: Float,
    val z: Float,
    val normalX: Float,
    val normalZ: Float,
)

data class MapLayout(
    val mapId: MapId,
    val halfSize: Float,
    val playerSpawnX: Float,
    val playerSpawnZ: Float,
    val playerSpawnYaw: Float,
    val floorTexture: TextureKind,
    val obstacles: List<AabbObstacle>,
    val glowProps: List<GlowProp>,
    val doors: List<InteractiveDoor>,
    val supplyCaches: List<SupplyCache>,
    val coverAnchors: List<CoverAnchor>,
    val enemySpawns: List<Pair<Float, Float>>,
    val pickupSpawns: List<Pair<Float, Float>>,
    val floorTint: Triple<Float, Float, Float>,
    val wallTint: Triple<Float, Float, Float>,
)

object GameMaps {
    fun buildLayout(mapId: MapId): MapLayout = when (mapId) {
        MapId.SECTOR_07 -> buildSector07()
        MapId.LOST_CITY -> buildLostCity()
        MapId.FROST_STATION -> buildFrostStation()
        MapId.DUST_COLONY -> buildDustColony()
    }

    private fun perimeterWalls(half: Float, height: Float, rgb: Triple<Float, Float, Float>, accent: Triple<Float, Float, Float>): List<AabbObstacle> {
        val t = 2.0f
        return listOf(
            AabbObstacle(-half - t, 0f, -half - t, half + t, height, -half, rgb, accent, textureKind = TextureKind.WALL_CONCRETE, roughness = 0.72f, metallic = 0.25f),
            AabbObstacle(-half - t, 0f, half, half + t, height, half + t, rgb, accent, textureKind = TextureKind.WALL_CONCRETE, roughness = 0.72f, metallic = 0.25f),
            AabbObstacle(-half - t, 0f, -half, -half, height, half, rgb, accent, textureKind = TextureKind.WALL_CONCRETE, roughness = 0.72f, metallic = 0.25f),
            AabbObstacle(half, 0f, -half, half + t, height, half, rgb, accent, textureKind = TextureKind.WALL_CONCRETE, roughness = 0.72f, metallic = 0.25f),
        )
    }

    private fun autoCoverAnchors(obstacles: List<AabbObstacle>): List<CoverAnchor> {
        val anchors = mutableListOf<CoverAnchor>()
        for (o in obstacles) {
            if (!o.blocksBullets || o.isWalkable || o.sizeY < 1.3f || o.sizeY > 4.2f) continue
            if (o.sizeX > 20f || o.sizeZ > 20f) continue
            anchors += CoverAnchor(o.centerX, o.maxZ + 1.4f, 0f, 1f)
            anchors += CoverAnchor(o.centerX, o.minZ - 1.4f, 0f, -1f)
            anchors += CoverAnchor(o.maxX + 1.4f, o.centerZ, 1f, 0f)
            anchors += CoverAnchor(o.minX - 1.4f, o.centerZ, -1f, 0f)
        }
        return anchors
    }

    private fun buildSector07(): MapLayout {
        val half = 42f
        val steel = Triple(0.24f, 0.29f, 0.36f)
        val darkSteel = Triple(0.16f, 0.20f, 0.27f)
        val hazard = Triple(0.88f, 0.58f, 0.14f)
        val blue = Triple(0.18f, 0.72f, 1.0f)
        val orange = Triple(1.0f, 0.42f, 0.05f)
        val red = Triple(1.0f, 0.18f, 0.14f)

        val obstacles = mutableListOf<AabbObstacle>()
        obstacles += perimeterWalls(half, 12f, darkSteel, blue)

        // Central Reactor Gatehouse silhouette
        obstacles += AabbObstacle(-14f, 0f, -38f, -6.5f, 18f, -30f, steel, blue, roughness = 0.38f, metallic = 0.72f)
        obstacles += AabbObstacle(6.5f, 0f, -38f, 14f, 18f, -30f, steel, blue, roughness = 0.38f, metallic = 0.72f)
        obstacles += AabbObstacle(-10f, 14f, -38f, 10f, 22f, -32f, darkSteel, blue, roughness = 0.35f, metallic = 0.78f)

        // Left & right industrial bunker wings with side corridor gaps
        obstacles += AabbObstacle(-34f, 0f, -18f, -20f, 9f, 10f, steel, orange, roughness = 0.44f, metallic = 0.65f)
        obstacles += AabbObstacle(20f, 0f, -18f, 34f, 9f, 10f, steel, blue, roughness = 0.44f, metallic = 0.65f)

        // Elevated sniper balconies
        obstacles += AabbObstacle(-20f, 0f, -24f, -14f, 3.6f, -16f, darkSteel, blue, isWalkable = true, roughness = 0.5f, metallic = 0.6f)
        obstacles += AabbObstacle(14f, 0f, -24f, 20f, 3.6f, -16f, darkSteel, orange, isWalkable = true, roughness = 0.5f, metallic = 0.6f)

        // Tactical hazard cover crates & barricades across courtyard
        obstacles += AabbObstacle(-12f, 0f, 8f, -7f, 2.2f, 11f, hazard, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.62f, metallic = 0.3f)
        obstacles += AabbObstacle(7f, 0f, 8f, 12f, 2.2f, 11f, hazard, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.62f, metallic = 0.3f)
        obstacles += AabbObstacle(-3.5f, 0f, 2f, 3.5f, 1.55f, 4.5f, darkSteel, blue, textureKind = TextureKind.METAL_PANEL, roughness = 0.42f, metallic = 0.68f)
        obstacles += AabbObstacle(-15f, 0f, -4f, -10.5f, 2.5f, 0f, hazard, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.62f, metallic = 0.3f)
        obstacles += AabbObstacle(10.5f, 0f, -4f, 15f, 2.5f, 0f, hazard, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.62f, metallic = 0.3f)
        obstacles += AabbObstacle(-4f, 0f, -14f, 4f, 1.6f, -11.5f, steel, blue, textureKind = TextureKind.METAL_PANEL, roughness = 0.42f, metallic = 0.68f)
        obstacles += AabbObstacle(-16f, 0f, 19f, -11f, 2.0f, 22f, darkSteel, orange, roughness = 0.48f, metallic = 0.58f)
        obstacles += AabbObstacle(11f, 0f, 19f, 16f, 2.0f, 22f, darkSteel, blue, roughness = 0.48f, metallic = 0.58f)

        // Distant towering facility silhouettes (visual depth)
        obstacles += AabbObstacle(-32f, 0f, -58f, -18f, 30f, -46f, darkSteel, blue, blocksBullets = false)
        obstacles += AabbObstacle(18f, 0f, -62f, 35f, 28f, -48f, darkSteel, orange, blocksBullets = false)
        obstacles += AabbObstacle(-8f, 0f, -68f, 8f, 38f, -54f, steel, blue, blocksBullets = false)

        val glowProps = listOf(
            GlowProp(0f, 11f, -34f, 11f, 11f, 1.2f, blue, PropKind.REACTOR_RING),
            GlowProp(-18f, 5f, -12f, 0.9f, 10f, 0.9f, blue, PropKind.BEACON_PILLAR),
            GlowProp(18f, 5f, -12f, 0.9f, 10f, 0.9f, blue, PropKind.BEACON_PILLAR),
            GlowProp(-13f, 2.2f, -3f, 1.3f, 1.3f, 1.3f, orange, PropKind.FIRE_PLUME),
            GlowProp(14f, 2.0f, 10f, 1.2f, 1.2f, 1.2f, orange, PropKind.FIRE_PLUME),
            GlowProp(0f, 2.2f, 3.2f, 2.2f, 0.9f, 0.4f, blue, PropKind.HOLO_CONSOLE),
            GlowProp(-27f, 12f, -4f, 3.5f, 2.2f, 3.5f, blue, PropKind.ROTATING_RADAR),
            // New industrial environmental storytelling props!
            GlowProp(-20f, 5.2f, -4f, 3.4f, 3.4f, 0.8f, blue, PropKind.VENT_FAN),
            GlowProp(20f, 5.2f, 2f, 3.4f, 3.4f, 0.8f, orange, PropKind.VENT_FAN),
            GlowProp(-8f, 0.4f, 15f, 1.0f, 2.8f, 1.0f, blue, PropKind.STEAM_VENT),
            GlowProp(9f, 0.4f, -14f, 1.0f, 2.8f, 1.0f, blue, PropKind.STEAM_VENT),
            GlowProp(-16f, 2.8f, 20f, 0.6f, 0.6f, 0.6f, red, PropKind.WARNING_LIGHT),
            GlowProp(16f, 2.8f, 20f, 0.6f, 0.6f, 0.6f, orange, PropKind.WARNING_LIGHT),
            GlowProp(-12f, 9.2f, -18f, 14f, 0.7f, 0.7f, blue, PropKind.PIPE_RUN),
            GlowProp(12f, 9.2f, -18f, 14f, 0.7f, 0.7f, orange, PropKind.PIPE_RUN),
            GlowProp(-6f, 0.4f, 18f, 1.6f, 0.9f, 2.8f, orange, PropKind.DESTROYED_ROBOT),
            GlowProp(8f, 0.6f, -8f, 1.8f, 1.1f, 0.9f, blue, PropKind.TERMINAL_DESK),
            GlowProp(-19f, 0.6f, 14f, 2.2f, 1.2f, 4.4f, orange, PropKind.WRECKED_VEHICLE),
        )

        val doors = listOf(
            InteractiveDoor(1, -6.5f, -31.5f, 13f, 5.5f, true, "Blast Door"),
        )
        val caches = listOf(
            SupplyCache(1, -13.5f, 21f, "Ammo & Armor Cache"),
            SupplyCache(2, 13.5f, -12f, "Field Supply Drop"),
        )

        return MapLayout(
            mapId = MapId.SECTOR_07,
            halfSize = half,
            playerSpawnX = 0f,
            playerSpawnZ = 26f,
            playerSpawnYaw = 0f,
            floorTexture = TextureKind.FLOOR,
            obstacles = obstacles,
            glowProps = glowProps,
            doors = doors,
            supplyCaches = caches,
            coverAnchors = autoCoverAnchors(obstacles),
            enemySpawns = listOf(
                -9f to -8f, 9f to -8f, 0f to -8f,
                -6f to -19f, 6f to -19f, 0f to -24f,
                -11f to 1f, 11f to 1f, -6f to -2f, 6f to -2f,
            ),
            pickupSpawns = listOf(-12f to 14f, 12f to 14f, 0f to -6f, -16f to 18f, 16f to 18f),
            floorTint = Triple(0.36f, 0.40f, 0.46f),
            wallTint = Triple(0.24f, 0.29f, 0.37f),
        )
    }

    private fun buildLostCity(): MapLayout {
        val half = 44f
        val concrete = Triple(0.34f, 0.36f, 0.33f)
        val mossWall = Triple(0.24f, 0.31f, 0.23f)
        val rust = Triple(0.55f, 0.34f, 0.20f)
        val amber = Triple(1.0f, 0.62f, 0.14f)
        val green = Triple(0.45f, 0.78f, 0.30f)

        val obstacles = mutableListOf<AabbObstacle>()
        obstacles += perimeterWalls(half, 14f, mossWall, amber)

        obstacles += AabbObstacle(-26f, 0f, -26f, -16f, 22f, -16f, concrete, green, roughness = 0.8f, metallic = 0.2f)
        obstacles += AabbObstacle(16f, 0f, -26f, 26f, 18f, -16f, concrete, amber, roughness = 0.8f, metallic = 0.2f)
        obstacles += AabbObstacle(-28f, 0f, 10f, -18f, 14f, 22f, mossWall, green, roughness = 0.82f, metallic = 0.18f)
        obstacles += AabbObstacle(18f, 0f, 10f, 28f, 16f, 22f, concrete, amber, roughness = 0.78f, metallic = 0.22f)

        obstacles += AabbObstacle(-10f, 0f, 4f, -3.5f, 1.8f, 7f, rust, amber, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.74f, metallic = 0.45f)
        obstacles += AabbObstacle(4f, 0f, -6f, 11f, 2.0f, -2.5f, rust, amber, isHazard = true, textureKind = TextureKind.HAZARD_CRATE, roughness = 0.74f, metallic = 0.45f)
        obstacles += AabbObstacle(-14f, 0f, -12f, -8f, 2.3f, -9f, concrete, green)
        obstacles += AabbObstacle(1f, 0f, 12f, 7f, 1.5f, 14.5f, concrete, amber)
        obstacles += AabbObstacle(-4f, 0f, -22f, 4f, 2.6f, -18f, mossWall, green)

        obstacles += AabbObstacle(-38f, 0f, -68f, -20f, 42f, -50f, mossWall, green, blocksBullets = false)
        obstacles += AabbObstacle(-12f, 0f, -72f, 10f, 48f, -52f, concrete, amber, blocksBullets = false)
        obstacles += AabbObstacle(18f, 0f, -66f, 36f, 36f, -50f, mossWall, green, blocksBullets = false)

        val glowProps = listOf(
            GlowProp(-6f, 2.2f, 5.5f, 1.5f, 1.6f, 1.5f, amber, PropKind.FIRE_PLUME),
            GlowProp(8f, 2.3f, -4f, 1.6f, 1.6f, 1.6f, amber, PropKind.FIRE_PLUME),
            GlowProp(0f, 7f, -20f, 0.9f, 12f, 0.9f, green, PropKind.BEACON_PILLAR),
            GlowProp(-20f, 11f, -20f, 6f, 6f, 1.0f, amber, PropKind.REACTOR_RING),
            GlowProp(-15f, 0.6f, 16f, 2.3f, 1.25f, 4.6f, amber, PropKind.WRECKED_VEHICLE),
            GlowProp(14f, 0.6f, 2f, 2.2f, 1.2f, 4.2f, green, PropKind.WRECKED_VEHICLE),
            GlowProp(-2f, 0.4f, -10f, 1.6f, 0.9f, 2.5f, amber, PropKind.DESTROYED_ROBOT),
            GlowProp(12f, 2.6f, 12f, 0.6f, 0.6f, 0.6f, amber, PropKind.WARNING_LIGHT),
            GlowProp(-8f, 0.4f, 12f, 1.1f, 2.6f, 1.1f, green, PropKind.STEAM_VENT),
        )

        return MapLayout(
            mapId = MapId.LOST_CITY,
            halfSize = half,
            playerSpawnX = 0f,
            playerSpawnZ = 28f,
            playerSpawnYaw = 0f,
            floorTexture = TextureKind.FLOOR_URBAN,
            obstacles = obstacles,
            glowProps = glowProps,
            doors = listOf(InteractiveDoor(1, -4f, -25f, 8f, 4.5f, true, "Checkpoint Gate")),
            supplyCaches = listOf(SupplyCache(1, -12f, 19f, "Squad Ammo Crate"), SupplyCache(2, 12f, -15f, "Medical Supply")),
            coverAnchors = autoCoverAnchors(obstacles),
            enemySpawns = listOf(-6f to -14f, 8f to -12f, 0f to -10f, -10f to 0f, 10f to 0f, -6f to 8f, 6f to 8f),
            pickupSpawns = listOf(-12f to 16f, 12f to 16f, 0f to -10f, -8f to 0f),
            floorTint = Triple(0.36f, 0.40f, 0.34f),
            wallTint = Triple(0.28f, 0.32f, 0.27f),
        )
    }

    private fun buildFrostStation(): MapLayout {
        val half = 42f
        val ice = Triple(0.62f, 0.78f, 0.92f)
        val steel = Triple(0.28f, 0.38f, 0.50f)
        val cyan = Triple(0.35f, 0.85f, 1.0f)
        val orange = Triple(1.0f, 0.48f, 0.12f)

        val obstacles = mutableListOf<AabbObstacle>()
        obstacles += perimeterWalls(half, 11f, ice, cyan)

        obstacles += AabbObstacle(-24f, 0f, -28f, -10f, 11f, -16f, steel, cyan, roughness = 0.28f, metallic = 0.72f)
        obstacles += AabbObstacle(10f, 0f, -28f, 24f, 11f, -16f, steel, orange, roughness = 0.28f, metallic = 0.72f)
        obstacles += AabbObstacle(-6f, 0f, -8f, 6f, 2.2f, -4f, ice, cyan, roughness = 0.22f, metallic = 0.2f)
        obstacles += AabbObstacle(-18f, 0f, 2f, -11f, 2.6f, 6f, ice, cyan, roughness = 0.22f, metallic = 0.2f)
        obstacles += AabbObstacle(11f, 0f, 2f, 18f, 2.6f, 6f, steel, orange, roughness = 0.42f, metallic = 0.68f)
        obstacles += AabbObstacle(-10f, 0f, 14f, -5f, 1.9f, 17f, orange, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE)
        obstacles += AabbObstacle(5f, 0f, 14f, 10f, 1.9f, 17f, orange, orange, isHazard = true, textureKind = TextureKind.HAZARD_CRATE)
        obstacles += AabbObstacle(-30f, 0f, -2f, -22f, 8f, 16f, ice, cyan, roughness = 0.22f, metallic = 0.18f)
        obstacles += AabbObstacle(22f, 0f, -2f, 30f, 8f, 16f, steel, cyan, roughness = 0.4f, metallic = 0.65f)

        obstacles += AabbObstacle(-34f, 0f, -60f, -18f, 32f, -48f, ice, cyan, blocksBullets = false)
        obstacles += AabbObstacle(-8f, 0f, -66f, 8f, 40f, -52f, steel, cyan, blocksBullets = false)
        obstacles += AabbObstacle(18f, 0f, -60f, 34f, 28f, -48f, ice, cyan, blocksBullets = false)

        val glowProps = listOf(
            GlowProp(0f, 10f, -34f, 9f, 9f, 1.2f, cyan, PropKind.REACTOR_RING),
            GlowProp(-16f, 6f, -14f, 1.2f, 11f, 1.2f, cyan, PropKind.CRYSTAL_SPIRE),
            GlowProp(16f, 6f, -14f, 1.2f, 11f, 1.2f, cyan, PropKind.CRYSTAL_SPIRE),
            GlowProp(0f, 3f, -6f, 2.2f, 1.0f, 0.4f, orange, PropKind.HOLO_CONSOLE),
            GlowProp(-17f, 14f, -22f, 3.5f, 2.0f, 3.5f, cyan, PropKind.ROTATING_RADAR),
            GlowProp(17f, 7f, -16f, 3.0f, 3.0f, 0.8f, cyan, PropKind.VENT_FAN),
            GlowProp(-10f, 0.4f, -1f, 1.0f, 2.8f, 1.0f, cyan, PropKind.STEAM_VENT),
            GlowProp(0f, 0.6f, 10f, 1.8f, 1.1f, 0.9f, cyan, PropKind.TERMINAL_DESK),
            GlowProp(-12f, 2.4f, 15f, 0.6f, 0.6f, 0.6f, orange, PropKind.WARNING_LIGHT),
        )

        return MapLayout(
            mapId = MapId.FROST_STATION,
            halfSize = half,
            playerSpawnX = 0f,
            playerSpawnZ = 27f,
            playerSpawnYaw = 0f,
            floorTexture = TextureKind.FLOOR_FROST,
            obstacles = obstacles,
            glowProps = glowProps,
            doors = listOf(InteractiveDoor(1, -5f, -24f, 10f, 5f, true, "Cryo Airlock")),
            supplyCaches = listOf(SupplyCache(1, -13f, 19f, "Thermal Supply Cache"), SupplyCache(2, 13f, -10f, "Field Med Pack")),
            coverAnchors = autoCoverAnchors(obstacles),
            enemySpawns = listOf(-8f to -14f, 8f to -14f, 0f to -14f, -9f to 0f, 9f to 0f, -14f to 10f, 14f to 10f),
            pickupSpawns = listOf(-14f to 18f, 14f to 18f, 0f to -14f, 0f to 4f),
            floorTint = Triple(0.68f, 0.78f, 0.88f),
            wallTint = Triple(0.45f, 0.58f, 0.72f),
        )
    }

    private fun buildDustColony(): MapLayout {
        val half = 44f
        val sand = Triple(0.68f, 0.48f, 0.28f)
        val iron = Triple(0.32f, 0.25f, 0.20f)
        val solar = Triple(1.0f, 0.55f, 0.08f)

        val obstacles = mutableListOf<AabbObstacle>()
        obstacles += perimeterWalls(half, 12f, sand, solar)

        obstacles += AabbObstacle(-24f, 0f, -28f, -10f, 14f, -14f, iron, solar, roughness = 0.52f, metallic = 0.65f)
        obstacles += AabbObstacle(10f, 0f, -28f, 24f, 14f, -14f, iron, solar, roughness = 0.52f, metallic = 0.65f)
        obstacles += AabbObstacle(-14f, 0f, 6f, -8f, 2.3f, 9f, solar, solar, isHazard = true, textureKind = TextureKind.HAZARD_CRATE)
        obstacles += AabbObstacle(8f, 0f, 6f, 14f, 2.3f, 9f, solar, solar, isHazard = true, textureKind = TextureKind.HAZARD_CRATE)
        obstacles += AabbObstacle(-3f, 0f, -2f, 3f, 2.8f, 2f, iron, solar, roughness = 0.48f, metallic = 0.72f)
        obstacles += AabbObstacle(-22f, 0f, 12f, -15f, 5.5f, 20f, sand, iron, roughness = 0.86f, metallic = 0.12f)
        obstacles += AabbObstacle(15f, 0f, 12f, 22f, 5.5f, 20f, sand, iron, roughness = 0.86f, metallic = 0.12f)
        obstacles += AabbObstacle(-5f, 0f, -22f, 5f, 1.8f, -18f, iron, solar)

        obstacles += AabbObstacle(-36f, 0f, -64f, -16f, 34f, -48f, iron, solar, blocksBullets = false)
        obstacles += AabbObstacle(-6f, 0f, -70f, 10f, 44f, -52f, iron, solar, blocksBullets = false)
        obstacles += AabbObstacle(20f, 0f, -62f, 38f, 30f, -48f, sand, solar, blocksBullets = false)

        val glowProps = listOf(
            GlowProp(0f, 12f, -34f, 12f, 12f, 1.4f, solar, PropKind.REACTOR_RING),
            GlowProp(-11f, 2.6f, 7.5f, 1.5f, 1.8f, 1.5f, solar, PropKind.FIRE_PLUME),
            GlowProp(11f, 2.6f, 7.5f, 1.5f, 1.8f, 1.5f, solar, PropKind.FIRE_PLUME),
            GlowProp(-18f, 7f, -12f, 1.0f, 12f, 1.0f, solar, PropKind.BEACON_PILLAR),
            GlowProp(18f, 7f, -12f, 1.0f, 12f, 1.0f, solar, PropKind.BEACON_PILLAR),
            GlowProp(0f, 6f, -20f, 16f, 0.8f, 0.8f, solar, PropKind.PIPE_RUN),
            GlowProp(-14f, 0.6f, -2f, 2.2f, 1.2f, 4.4f, solar, PropKind.WRECKED_VEHICLE),
            GlowProp(12f, 0.4f, 14f, 1.6f, 0.9f, 2.6f, solar, PropKind.DESTROYED_ROBOT),
            GlowProp(-8f, 0.4f, 2f, 1.1f, 2.5f, 1.1f, solar, PropKind.STEAM_VENT),
            GlowProp(9f, 2.6f, 7f, 0.6f, 0.6f, 0.6f, solar, PropKind.WARNING_LIGHT),
        )

        return MapLayout(
            mapId = MapId.DUST_COLONY,
            halfSize = half,
            playerSpawnX = 0f,
            playerSpawnZ = 28f,
            playerSpawnYaw = 0f,
            floorTexture = TextureKind.FLOOR_DESERT,
            obstacles = obstacles,
            glowProps = glowProps,
            doors = listOf(InteractiveDoor(1, -5f, -24f, 10f, 5f, true, "Foundry Gate")),
            supplyCaches = listOf(SupplyCache(1, -13f, 20f, "Scrapyard Ammo Box"), SupplyCache(2, 13f, -10f, "Repair Kit")),
            coverAnchors = autoCoverAnchors(obstacles),
            enemySpawns = listOf(-8f to -12f, 8f to -12f, 0f to -14f, -10f to -4f, 10f to -4f, -12f to 2f, 12f to 2f),
            pickupSpawns = listOf(-12f to 16f, 12f to 16f, 0f to -12f, -8f to 0f, 8f to 0f),
            floorTint = Triple(0.68f, 0.50f, 0.30f),
            wallTint = Triple(0.46f, 0.34f, 0.22f),
        )
    }
}
