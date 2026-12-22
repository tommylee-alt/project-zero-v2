package com.example.game.data

enum class AppScreen {
    MAIN_MENU,
    CAMPAIGN,
    SURVIVAL_SETUP,
    MAP_SELECT,
    LOADOUT,
    SETTINGS,
    ACHIEVEMENTS,
    LEADERBOARDS,
    MULTIPLAYER,
    LOADING,
    PLAYING,
}

enum class GameMode {
    CAMPAIGN,
    SURVIVAL,
    TRAINING,
}

enum class UiThemeId(val displayName: String, val accentHex: Long, val secondaryHex: Long) {
    SCI_FI_DEFAULT("Sci-Fi Default", 0xFFFF6A00, 0xFF38BDF8),
    NEON_CYBER("Neon Cyber", 0xFFFF2A85, 0xFF00E5FF),
    MILITARY_ELITE("Military Elite", 0xFFE59A23, 0xFF8AB169),
    DARK_TECH("Dark Tech", 0xFFEF233C, 0xFF94A3B8),
    FROZEN_STRIKE("Frozen Strike", 0xFF0EA5E9, 0xFFE0F2FE),
}

enum class GraphicsPreset(
    val displayName: String,
    val resolutionScale: Float,
    val shadowsEnabled: Boolean,
    val particleMultiplier: Float,
    val fogDistanceScale: Float,
    val antiAliasing: Boolean,
    val motionBlur: Boolean,
) {
    LOW("Low", 0.65f, false, 0.45f, 0.75f, false, false),
    MEDIUM("Medium", 0.80f, true, 0.75f, 0.90f, false, false),
    HIGH("High", 0.92f, true, 1.0f, 1.05f, true, false),
    ULTRA("Ultra", 1.0f, true, 1.35f, 1.25f, true, true),
}

enum class FpsCap(val label: String, val targetFps: Int) {
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60),
    UNLIMITED("Unlimited", 0),
}

enum class SurfaceType(val displayName: String) {
    CONCRETE("Concrete"),
    METAL("Metal"),
    GRAVEL("Gravel"),
    SNOW("Snow"),
    SAND("Sand"),
}

enum class WeaponCategory(val label: String) {
    ASSAULT("Assault"),
    SMG("SMG"),
    SHOTGUN("Shotgun"),
    SNIPER("Sniper"),
    MG("Machine Gun"),
    PISTOL("Pistol"),
    SPECIAL("Special"),
}

enum class FireMode(val label: String) {
    AUTO("AUTO"),
    SEMI("SEMI"),
    PUMP("PUMP"),
    BOLT("BOLT"),
    LAUNCHER("TUBE"),
}

enum class ReloadStyle {
    AR_MAG,
    SMG_MAG,
    SHOTGUN_SHELLS,
    SHOTGUN_MAG,
    SNIPER_BOLT,
    SNIPER_SEMI,
    PISTOL_SLIDE,
    MG_BOX,
    ENERGY_CELL,
    ROCKET_TUBE,
}

enum class OpticAttachment(
    val displayName: String,
    val shortLabel: String,
    val fovFactor: Float,
    val spreadFactor: Float,
    val adsSpeedMul: Float,
    val reticleHex: Long,
    val magnificationLabel: String,
    val cost: Int,
) {
    IRON_SIGHTS("Iron Sights", "IRON", 0.84f, 0.95f, 1.08f, 0xFFE2E8F0, "1x", 0),
    RED_DOT("Red Dot", "RDS", 0.78f, 0.82f, 1.02f, 0xFFFF3B30, "1x", 120),
    HOLO("Holographic", "HOLO", 0.74f, 0.78f, 0.98f, 0xFF38BDF8, "1.2x", 160),
    SCOPE_2X("2x Reflex", "2X", 0.60f, 0.70f, 0.92f, 0xFF22C55E, "2x", 220),
    SCOPE_3X("3x Tactical", "3X", 0.48f, 0.62f, 0.86f, 0xFFFF6A00, "3x", 280),
    SCOPE_4X("4x Marksman", "4X", 0.36f, 0.45f, 0.78f, 0xFFF59E0B, "4x", 360),
    SCOPE_6X("6x Sniper", "6X", 0.25f, 0.30f, 0.70f, 0xFFFF2A2A, "6x", 450),
}

enum class MuzzleAttachment(
    val displayName: String,
    val summary: String,
    val recoilPitchMul: Float,
    val recoilYawMul: Float,
    val flashScale: Float,
    val isSuppressed: Boolean,
    val damageMul: Float,
    val cost: Int,
) {
    NONE("Standard", "Factory crown", 1.0f, 1.0f, 1.0f, false, 1.0f, 0),
    SUPPRESSOR("Suppressor", "Quiet + low flash", 0.92f, 0.90f, 0.25f, true, 0.96f, 200),
    FLASH_HIDER("Flash Hider", "-60% muzzle flash", 0.94f, 0.95f, 0.40f, false, 1.0f, 140),
    COMPENSATOR("Compensator", "-26% vertical kick", 0.74f, 0.92f, 1.08f, false, 1.02f, 220),
    MUZZLE_BRAKE("Muzzle Brake", "-18% V / -24% H kick", 0.82f, 0.76f, 1.15f, false, 1.05f, 260),
}

enum class UnderbarrelAttachment(
    val displayName: String,
    val summary: String,
    val recoilMul: Float,
    val adsSpeedMul: Float,
    val hipSpreadMul: Float,
    val cost: Int,
) {
    NONE("None", "Bare rail", 1.0f, 1.0f, 1.0f, 0),
    VERTICAL_GRIP("Vertical Grip", "-20% recoil", 0.80f, 0.95f, 0.92f, 170),
    ANGLED_GRIP("Angled Grip", "+18% ADS speed", 0.92f, 1.18f, 0.95f, 190),
    TACTICAL_GRIP("Tactical Grip", "-14% recoil + ADS", 0.86f, 1.10f, 0.88f, 240),
}

enum class MagazineAttachment(
    val displayName: String,
    val summary: String,
    val magBonusPct: Float,
    val reloadFactor: Float,
    val cost: Int,
) {
    STANDARD("Standard Mag", "Factory capacity", 0f, 1.0f, 0),
    EXTENDED("Extended Mag", "+35% magazine", 0.35f, 1.08f, 210),
    FAST_RELOAD("Fast Mag", "-24% reload time", 0.08f, 0.76f, 250),
}

enum class AccessoryAttachment(
    val displayName: String,
    val summary: String,
    val hipSpreadMul: Float,
    val recoilMul: Float,
    val cost: Int,
) {
    NONE("None", "No side mount", 1.0f, 1.0f, 0),
    LASER_SIGHT("Laser Sight", "-28% hip spread", 0.72f, 0.96f, 150),
    FLASHLIGHT("Tac Light", "Bright CQB beam", 0.88f, 0.98f, 130),
    TACTICAL_STOCK("Tac Stock", "-16% recoil sway", 0.94f, 0.84f, 210),
}

data class WeaponAttachmentLoadout(
    val optic: OpticAttachment = OpticAttachment.IRON_SIGHTS,
    val muzzle: MuzzleAttachment = MuzzleAttachment.NONE,
    val underbarrel: UnderbarrelAttachment = UnderbarrelAttachment.NONE,
    val magazine: MagazineAttachment = MagazineAttachment.STANDARD,
    val accessory: AccessoryAttachment = AccessoryAttachment.NONE,
)

enum class WeaponId(
    val displayName: String,
    val shortName: String,
    val category: String,
    val categoryEnum: WeaponCategory,
    val fireMode: FireMode,
    val reloadStyle: ReloadStyle,
    val damage: Float,
    val headshotMultiplier: Float,
    val fireRatePerSec: Float,
    val magSize: Int,
    val reserveAmmo: Int,
    val reloadSeconds: Float,
    val hipSpread: Float,
    val adsSpread: Float,
    val recoilPitch: Float,
    val recoilYaw: Float,
    val pellets: Int,
    val range: Float,
    val isProjectile: Boolean,
    val isExplosive: Boolean,
    val splashRadius: Float,
    val adsFovFactor: Float,
    val adsSpeed: Float,
    val isBuiltInSuppressed: Boolean,
    val defaultOptic: OpticAttachment,
    val unlockLevel: Int,
    val unlockCost: Int,
    val muzzleColorRgb: Triple<Float, Float, Float>,
    val soundKey: String,
    val description: String,
) {
    // ── ASSAULT RIFLES ──
    ASSAULT_RIFLE(
        displayName = "VX-47 Assault Rifle", shortName = "VX-47", category = "Assault Rifle",
        categoryEnum = WeaponCategory.ASSAULT, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.AR_MAG,
        damage = 28f, headshotMultiplier = 1.85f, fireRatePerSec = 9.4f, magSize = 30, reserveAmmo = 180,
        reloadSeconds = 1.65f, hipSpread = 0.025f, adsSpread = 0.0045f, recoilPitch = 1.15f, recoilYaw = 0.45f,
        pellets = 1, range = 115f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.72f, adsSpeed = 8.5f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.RED_DOT,
        unlockLevel = 1, unlockCost = 0, muzzleColorRgb = Triple(0.28f, 0.80f, 1.0f), soundKey = "ar",
        description = "Balanced automatic rifle with crisp precision and magnetic rail barrel.",
    ),
    BULLPUP_RIFLE(
        displayName = "BP-95 Bullpup Rifle", shortName = "BP-95", category = "Assault Rifle",
        categoryEnum = WeaponCategory.ASSAULT, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.AR_MAG,
        damage = 25f, headshotMultiplier = 1.8f, fireRatePerSec = 11.2f, magSize = 32, reserveAmmo = 192,
        reloadSeconds = 1.50f, hipSpread = 0.021f, adsSpread = 0.004f, recoilPitch = 0.92f, recoilYaw = 0.42f,
        pellets = 1, range = 100f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.74f, adsSpeed = 9.8f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.HOLO,
        unlockLevel = 1, unlockCost = 320, muzzleColorRgb = Triple(1.0f, 0.74f, 0.25f), soundKey = "bullpup",
        description = "Compact rear-loaded bullpup boasting tight hip-fire and brisk handling.",
    ),
    HEAVY_RIFLE(
        displayName = "MK-18H Heavy Rifle", shortName = "MK-18H", category = "Assault Rifle",
        categoryEnum = WeaponCategory.ASSAULT, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.AR_MAG,
        damage = 38f, headshotMultiplier = 1.95f, fireRatePerSec = 6.8f, magSize = 24, reserveAmmo = 144,
        reloadSeconds = 1.85f, hipSpread = 0.032f, adsSpread = 0.0038f, recoilPitch = 1.65f, recoilYaw = 0.58f,
        pellets = 1, range = 130f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.68f, adsSpeed = 7.4f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_2X,
        unlockLevel = 2, unlockCost = 480, muzzleColorRgb = Triple(1.0f, 0.55f, 0.14f), soundKey = "heavy_ar",
        description = "High-caliber armored battle rifle built to punch straight through Heavy Mechs.",
    ),

    // ── SUBMACHINE GUNS ──
    SMG(
        displayName = "K9 Vector SMG", shortName = "SMG-9", category = "SMG",
        categoryEnum = WeaponCategory.SMG, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.SMG_MAG,
        damage = 19f, headshotMultiplier = 1.6f, fireRatePerSec = 14.5f, magSize = 40, reserveAmmo = 240,
        reloadSeconds = 1.25f, hipSpread = 0.034f, adsSpread = 0.012f, recoilPitch = 0.80f, recoilYaw = 0.68f,
        pellets = 1, range = 65f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.82f, adsSpeed = 11.2f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.IRON_SIGHTS,
        unlockLevel = 1, unlockCost = 0, muzzleColorRgb = Triple(1.0f, 0.72f, 0.22f), soundKey = "smg",
        description = "Rapid-fire close-quarters shredder ideal for flanking drones.",
    ),
    RAPID_SMG(
        displayName = "MP-120 Buzzsaw", shortName = "MP-120", category = "SMG",
        categoryEnum = WeaponCategory.SMG, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.SMG_MAG,
        damage = 15f, headshotMultiplier = 1.55f, fireRatePerSec = 18.2f, magSize = 48, reserveAmmo = 288,
        reloadSeconds = 1.38f, hipSpread = 0.044f, adsSpread = 0.016f, recoilPitch = 0.72f, recoilYaw = 0.92f,
        pellets = 1, range = 54f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.84f, adsSpeed = 11.8f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.RED_DOT,
        unlockLevel = 1, unlockCost = 360, muzzleColorRgb = Triple(1.0f, 0.85f, 0.30f), soundKey = "rapid_smg",
        description = "Blistering fire rate built to overwhelm agile Assassin Units.",
    ),
    SUPPRESSED_SMG(
        displayName = "S-7 Whisper SMG", shortName = "S-7", category = "SMG",
        categoryEnum = WeaponCategory.SMG, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.SMG_MAG,
        damage = 22f, headshotMultiplier = 1.72f, fireRatePerSec = 11.5f, magSize = 30, reserveAmmo = 210,
        reloadSeconds = 1.22f, hipSpread = 0.026f, adsSpread = 0.008f, recoilPitch = 0.65f, recoilYaw = 0.45f,
        pellets = 1, range = 72f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.80f, adsSpeed = 11.5f, isBuiltInSuppressed = true, defaultOptic = OpticAttachment.RED_DOT,
        unlockLevel = 2, unlockCost = 420, muzzleColorRgb = Triple(0.65f, 0.86f, 1.0f), soundKey = "smg",
        description = "Integrally suppressed stealth SMG with muffled report and low signature.",
    ),

    // ── SHOTGUNS ──
    SHOTGUN(
        displayName = "M8 Breacher Pump", shortName = "M8-SG", category = "Shotgun",
        categoryEnum = WeaponCategory.SHOTGUN, fireMode = FireMode.PUMP, reloadStyle = ReloadStyle.SHOTGUN_SHELLS,
        damage = 21f, headshotMultiplier = 1.45f, fireRatePerSec = 1.35f, magSize = 8, reserveAmmo = 48,
        reloadSeconds = 2.40f, hipSpread = 0.092f, adsSpread = 0.056f, recoilPitch = 4.4f, recoilYaw = 1.6f,
        pellets = 8, range = 36f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.84f, adsSpeed = 8.4f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.IRON_SIGHTS,
        unlockLevel = 1, unlockCost = 350, muzzleColorRgb = Triple(1.0f, 0.52f, 0.10f), soundKey = "shotgun",
        description = "Pump-action 8-pellet tungsten breacher. Shell-by-shell interruptible reload.",
    ),
    AUTO_SHOTGUN(
        displayName = "AA-12X Semi Shotgun", shortName = "AA-12X", category = "Shotgun",
        categoryEnum = WeaponCategory.SHOTGUN, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.SHOTGUN_MAG,
        damage = 16f, headshotMultiplier = 1.35f, fireRatePerSec = 3.2f, magSize = 10, reserveAmmo = 60,
        reloadSeconds = 1.95f, hipSpread = 0.105f, adsSpread = 0.068f, recoilPitch = 3.3f, recoilYaw = 1.3f,
        pellets = 6, range = 32f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.84f, adsSpeed = 8.0f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.RED_DOT,
        unlockLevel = 2, unlockCost = 540, muzzleColorRgb = Triple(1.0f, 0.45f, 0.08f), soundKey = "auto_shotgun",
        description = "Detachable drum semi-auto shotgun built for clearing corridors rapidly.",
    ),

    // ── SNIPER RIFLES ──
    SNIPER_RIFLE(
        displayName = "LSR-20 Rail Sniper", shortName = "SR-20", category = "Sniper Rifle",
        categoryEnum = WeaponCategory.SNIPER, fireMode = FireMode.BOLT, reloadStyle = ReloadStyle.SNIPER_BOLT,
        damage = 135f, headshotMultiplier = 2.5f, fireRatePerSec = 0.82f, magSize = 5, reserveAmmo = 35,
        reloadSeconds = 2.25f, hipSpread = 0.072f, adsSpread = 0.0008f, recoilPitch = 5.4f, recoilYaw = 0.8f,
        pellets = 1, range = 220f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.28f, adsSpeed = 5.8f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_6X,
        unlockLevel = 2, unlockCost = 600, muzzleColorRgb = Triple(1.0f, 0.88f, 0.35f), soundKey = "sniper",
        description = "Bolt-action rail sniper. Hold breath while scoped to lock down headshots.",
    ),
    SEMI_SNIPER(
        displayName = "DMR-88 Semi Sniper", shortName = "DMR-88", category = "Sniper Rifle",
        categoryEnum = WeaponCategory.SNIPER, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.SNIPER_SEMI,
        damage = 74f, headshotMultiplier = 2.2f, fireRatePerSec = 2.8f, magSize = 10, reserveAmmo = 60,
        reloadSeconds = 1.90f, hipSpread = 0.052f, adsSpread = 0.002f, recoilPitch = 2.8f, recoilYaw = 0.55f,
        pellets = 1, range = 175f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.38f, adsSpeed = 6.9f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_4X,
        unlockLevel = 2, unlockCost = 560, muzzleColorRgb = Triple(0.95f, 0.78f, 0.32f), soundKey = "semi_sniper",
        description = "Fast follow-up semi-automatic marksman rifle with crisp 4x optic.",
    ),

    // ── MACHINE GUNS ──
    LMG(
        displayName = "M249-Z Light MG", shortName = "M249-Z", category = "Machine Gun",
        categoryEnum = WeaponCategory.MG, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.MG_BOX,
        damage = 26f, headshotMultiplier = 1.65f, fireRatePerSec = 10.6f, magSize = 75, reserveAmmo = 225,
        reloadSeconds = 2.85f, hipSpread = 0.048f, adsSpread = 0.011f, recoilPitch = 1.12f, recoilYaw = 0.65f,
        pellets = 1, range = 110f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.74f, adsSpeed = 5.6f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.HOLO,
        unlockLevel = 2, unlockCost = 620, muzzleColorRgb = Triple(1.0f, 0.65f, 0.16f), soundKey = "lmg",
        description = "Belt-fed light machine gun with massive suppressive box magazine.",
    ),
    HMG(
        displayName = "VULCAN-6 Heavy MG", shortName = "VLC-6", category = "Machine Gun",
        categoryEnum = WeaponCategory.MG, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.MG_BOX,
        damage = 42f, headshotMultiplier = 1.75f, fireRatePerSec = 7.4f, magSize = 60, reserveAmmo = 180,
        reloadSeconds = 3.25f, hipSpread = 0.056f, adsSpread = 0.014f, recoilPitch = 1.72f, recoilYaw = 0.85f,
        pellets = 1, range = 125f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.72f, adsSpeed = 4.9f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_2X,
        unlockLevel = 3, unlockCost = 820, muzzleColorRgb = Triple(1.0f, 0.42f, 0.08f), soundKey = "hmg",
        description = "Thundering heavy machine gun engineered to shred Titan armor plating.",
    ),

    // ── PISTOLS ──
    PISTOL(
        displayName = "P-9 Tactical Pistol", shortName = "P-9", category = "Pistol",
        categoryEnum = WeaponCategory.PISTOL, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.PISTOL_SLIDE,
        damage = 24f, headshotMultiplier = 1.95f, fireRatePerSec = 5.8f, magSize = 15, reserveAmmo = 90,
        reloadSeconds = 1.15f, hipSpread = 0.022f, adsSpread = 0.006f, recoilPitch = 1.15f, recoilYaw = 0.35f,
        pellets = 1, range = 62f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.86f, adsSpeed = 12.8f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.IRON_SIGHTS,
        unlockLevel = 1, unlockCost = 0, muzzleColorRgb = Triple(1.0f, 0.78f, 0.28f), soundKey = "pistol",
        description = "Snappy semi-auto sidearm with lightning draw and crisp iron sights.",
    ),
    HEAVY_PISTOL(
        displayName = "DE-50 Heavy Pistol", shortName = "DE-50", category = "Pistol",
        categoryEnum = WeaponCategory.PISTOL, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.PISTOL_SLIDE,
        damage = 58f, headshotMultiplier = 2.25f, fireRatePerSec = 2.9f, magSize = 8, reserveAmmo = 48,
        reloadSeconds = 1.40f, hipSpread = 0.032f, adsSpread = 0.007f, recoilPitch = 3.2f, recoilYaw = 0.72f,
        pellets = 1, range = 78f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.84f, adsSpeed = 11.4f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.RED_DOT,
        unlockLevel = 1, unlockCost = 290, muzzleColorRgb = Triple(1.0f, 0.58f, 0.14f), soundKey = "heavy_pistol",
        description = "Hard-hitting magnum pistol capable of dropping drones in one shot.",
    ),
    SUPPRESSED_PISTOL(
        displayName = "OSP-9 Stealth Pistol", shortName = "OSP-9", category = "Pistol",
        categoryEnum = WeaponCategory.PISTOL, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.PISTOL_SLIDE,
        damage = 28f, headshotMultiplier = 2.15f, fireRatePerSec = 5.0f, magSize = 14, reserveAmmo = 84,
        reloadSeconds = 1.18f, hipSpread = 0.018f, adsSpread = 0.0045f, recoilPitch = 0.88f, recoilYaw = 0.28f,
        pellets = 1, range = 68f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.85f, adsSpeed = 12.6f, isBuiltInSuppressed = true, defaultOptic = OpticAttachment.IRON_SIGHTS,
        unlockLevel = 1, unlockCost = 260, muzzleColorRgb = Triple(0.55f, 0.88f, 1.0f), soundKey = "pistol",
        description = "Silenced tactical sidearm engineered for pinpoint headshots.",
    ),

    // ── SPECIAL WEAPONS ──
    PLASMA_RIFLE(
        displayName = "ION-9 Plasma Rifle", shortName = "PL-9", category = "Plasma Rifle",
        categoryEnum = WeaponCategory.SPECIAL, fireMode = FireMode.AUTO, reloadStyle = ReloadStyle.ENERGY_CELL,
        damage = 46f, headshotMultiplier = 1.55f, fireRatePerSec = 5.4f, magSize = 24, reserveAmmo = 144,
        reloadSeconds = 1.75f, hipSpread = 0.018f, adsSpread = 0.004f, recoilPitch = 1.3f, recoilYaw = 0.35f,
        pellets = 1, range = 120f, isProjectile = true, isExplosive = false, splashRadius = 1.6f,
        adsFovFactor = 0.70f, adsSpeed = 8.8f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.HOLO,
        unlockLevel = 2, unlockCost = 750, muzzleColorRgb = Triple(0.32f, 0.62f, 1.0f), soundKey = "plasma",
        description = "Superheated energy bolts that arc armor shields and stun heavy mechs.",
    ),
    ENERGY_BEAM(
        displayName = "ARC-7 Pulse Lance", shortName = "ARC-7", category = "Energy Weapon",
        categoryEnum = WeaponCategory.SPECIAL, fireMode = FireMode.SEMI, reloadStyle = ReloadStyle.ENERGY_CELL,
        damage = 84f, headshotMultiplier = 2.0f, fireRatePerSec = 2.4f, magSize = 12, reserveAmmo = 72,
        reloadSeconds = 1.90f, hipSpread = 0.012f, adsSpread = 0.0012f, recoilPitch = 1.5f, recoilYaw = 0.2f,
        pellets = 1, range = 150f, isProjectile = false, isExplosive = false, splashRadius = 0f,
        adsFovFactor = 0.56f, adsSpeed = 8.2f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_2X,
        unlockLevel = 3, unlockCost = 880, muzzleColorRgb = Triple(0.18f, 1.0f, 0.88f), soundKey = "energy",
        description = "Instant hitscan electromagnetic lance piercing shields with zero drop.",
    ),
    ROCKET_LAUNCHER(
        displayName = "HYDRA-X Launcher", shortName = "RL-X", category = "Rocket Launcher",
        categoryEnum = WeaponCategory.SPECIAL, fireMode = FireMode.LAUNCHER, reloadStyle = ReloadStyle.ROCKET_TUBE,
        damage = 195f, headshotMultiplier = 1.2f, fireRatePerSec = 0.72f, magSize = 3, reserveAmmo = 15,
        reloadSeconds = 2.45f, hipSpread = 0.02f, adsSpread = 0.005f, recoilPitch = 6.2f, recoilYaw = 1.0f,
        pellets = 1, range = 150f, isProjectile = true, isExplosive = true, splashRadius = 6.8f,
        adsFovFactor = 0.74f, adsSpeed = 5.4f, isBuiltInSuppressed = false, defaultOptic = OpticAttachment.SCOPE_2X,
        unlockLevel = 3, unlockCost = 950, muzzleColorRgb = Triple(1.0f, 0.42f, 0.05f), soundKey = "rocket",
        description = "High-explosive anti-Titan warhead tube with massive blast radius.",
    ),
}

enum class WeaponSkin(
    val displayName: String,
    val primaryHex: Long,
    val accentHex: Long,
    val cost: Int,
) {
    FACTORY("Factory Steel", 0xFF3A4656, 0xFF38BDF8, 0),
    ORANGE_STRIKE("Zero Orange", 0xFF282E38, 0xFFFF6A00, 150),
    ARCTIC_OPS("Arctic Ops", 0xFFCBD5E1, 0xFF0EA5E9, 250),
    DESERT_VIPER("Desert Viper", 0xFF8C7355, 0xFFF59E0B, 250),
    CRIMSON_CORE("Crimson Core", 0xFF1F232A, 0xFFEF233C, 400),
}

// Preserved legacy enum for backward-compatible save migration
enum class WeaponAttachment(
    val displayName: String,
    val summary: String,
    val damageBonus: Float,
    val reloadFactor: Float,
    val spreadFactor: Float,
    val magBonus: Int,
    val cost: Int,
) {
    STANDARD("Standard", "Factory issue hardware", 1.0f, 1.0f, 1.0f, 0, 0),
    HOLO_OPTIC("Holo Optic", "-25% ADS spread", 1.0f, 1.0f, 0.75f, 0, 180),
    EXTENDED_MAG("Extended Mag", "+25% mag size", 1.0f, 1.08f, 1.0f, 6, 220),
    OVERCLOCK_BARREL("Rail Barrel", "+15% damage", 1.15f, 1.0f, 0.92f, 0, 320),
    QUICK_LOADER("Quick Loader", "-22% reload time", 1.0f, 0.78f, 1.0f, 0, 260),
}

enum class HeroId(
    val displayName: String,
    val role: String,
    val maxHealth: Float,
    val maxArmor: Float,
    val moveSpeed: Float,
    val armorPrimaryHex: Long,
    val armorAccentHex: Long,
    val visorHex: Long,
    val passive: String,
    val bio: String,
) {
    RANGER(
        displayName = "Ranger", role = "Balanced", maxHealth = 100f, maxArmor = 100f, moveSpeed = 8.4f,
        armorPrimaryHex = 0xFF2B3544, armorAccentHex = 0xFFFF6A00, visorHex = 0xFFFF8826,
        passive = "+10% reload & weapon stability",
        bio = "Vanguard squad leader equipped with versatile exo-plate armor.",
    ),
    SHADOW(
        displayName = "Shadow", role = "Stealth", maxHealth = 85f, maxArmor = 80f, moveSpeed = 10.0f,
        armorPrimaryHex = 0xFF221E33, armorAccentHex = 0xFFA855F7, visorHex = 0xFF38BDF8,
        passive = "+18% sprint speed & slide burst",
        bio = "Recon infiltrator built for rapid flanking and high-value eliminations.",
    ),
    TITAN(
        displayName = "Titan", role = "Heavy", maxHealth = 135f, maxArmor = 140f, moveSpeed = 7.3f,
        armorPrimaryHex = 0xFF3C332C, armorAccentHex = 0xFFF59E0B, visorHex = 0xFFFF6A00,
        passive = "+35% armor & blast resistance",
        bio = "Juggernaut breacher carrying reinforced reactive plating.",
    ),
    VALKYRIE(
        displayName = "Valkyrie", role = "Support", maxHealth = 105f, maxArmor = 115f, moveSpeed = 8.8f,
        armorPrimaryHex = 0xFFCFD8E3, armorAccentHex = 0xFF0EA5E9, visorHex = 0xFF38BDF8,
        passive = "Regenerates armor faster & +1 grenade",
        bio = "Tactical field specialist keeping squad systems online under fire.",
    ),
}

enum class MapId(
    val displayName: String,
    val subtitle: String,
    val environmentTag: String,
    val skyTopRgb: Triple<Float, Float, Float>,
    val skyHorizonRgb: Triple<Float, Float, Float>,
    val fogColorRgb: Triple<Float, Float, Float>,
    val fogDensity: Float,
    val sunDir: Triple<Float, Float, Float>,
    val sunColorRgb: Triple<Float, Float, Float>,
    val ambientRgb: Triple<Float, Float, Float>,
    val accentHex: Long,
    val cardPrimaryHex: Long,
    val cardSecondaryHex: Long,
    val weatherType: WeatherType,
    val surfaceType: SurfaceType,
    val isIndoorAcoustic: Boolean,
) {
    SECTOR_07(
        displayName = "Sector 07", subtitle = "Lab", environmentTag = "Abandoned Research Facility",
        skyTopRgb = Triple(0.08f, 0.14f, 0.28f), skyHorizonRgb = Triple(0.28f, 0.42f, 0.62f),
        fogColorRgb = Triple(0.18f, 0.27f, 0.40f), fogDensity = 0.0095f,
        sunDir = Triple(0.55f, 0.72f, -0.42f), sunColorRgb = Triple(0.92f, 0.96f, 1.0f),
        ambientRgb = Triple(0.32f, 0.38f, 0.48f), accentHex = 0xFF38BDF8,
        cardPrimaryHex = 0xFF102446, cardSecondaryHex = 0xFF38BDF8,
        weatherType = WeatherType.SPARKS, surfaceType = SurfaceType.METAL, isIndoorAcoustic = true,
    ),
    LOST_CITY(
        displayName = "The Lost City", subtitle = "Urban", environmentTag = "Overgrown Urban Battlefield",
        skyTopRgb = Triple(0.16f, 0.25f, 0.34f), skyHorizonRgb = Triple(0.45f, 0.52f, 0.50f),
        fogColorRgb = Triple(0.32f, 0.38f, 0.36f), fogDensity = 0.010f,
        sunDir = Triple(-0.45f, 0.78f, 0.42f), sunColorRgb = Triple(1.0f, 0.94f, 0.80f),
        ambientRgb = Triple(0.34f, 0.37f, 0.34f), accentHex = 0xFF84CC16,
        cardPrimaryHex = 0xFF1D3024, cardSecondaryHex = 0xFF9AC959,
        weatherType = WeatherType.ASH, surfaceType = SurfaceType.CONCRETE, isIndoorAcoustic = false,
    ),
    FROST_STATION(
        displayName = "Frost Station", subtitle = "Snow", environmentTag = "Arctic Research Outpost",
        skyTopRgb = Triple(0.14f, 0.26f, 0.46f), skyHorizonRgb = Triple(0.62f, 0.76f, 0.90f),
        fogColorRgb = Triple(0.54f, 0.68f, 0.82f), fogDensity = 0.011f,
        sunDir = Triple(0.62f, 0.58f, 0.52f), sunColorRgb = Triple(0.95f, 0.98f, 1.0f),
        ambientRgb = Triple(0.40f, 0.48f, 0.58f), accentHex = 0xFF7DD3FC,
        cardPrimaryHex = 0xFF163556, cardSecondaryHex = 0xFFBAE6FD,
        weatherType = WeatherType.SNOW, surfaceType = SurfaceType.SNOW, isIndoorAcoustic = false,
    ),
    DUST_COLONY(
        displayName = "Dust Colony", subtitle = "Desert", environmentTag = "Solar Foundry & Scrap Yards",
        skyTopRgb = Triple(0.36f, 0.22f, 0.14f), skyHorizonRgb = Triple(0.84f, 0.56f, 0.30f),
        fogColorRgb = Triple(0.68f, 0.44f, 0.24f), fogDensity = 0.012f,
        sunDir = Triple(0.70f, 0.52f, -0.48f), sunColorRgb = Triple(1.0f, 0.85f, 0.62f),
        ambientRgb = Triple(0.42f, 0.31f, 0.22f), accentHex = 0xFFF59E0B,
        cardPrimaryHex = 0xFF472512, cardSecondaryHex = 0xFFF59E0B,
        weatherType = WeatherType.SAND, surfaceType = SurfaceType.SAND, isIndoorAcoustic = false,
    ),
}

enum class WeatherType { SPARKS, ASH, SNOW, SAND }

enum class EnemyType(
    val displayName: String,
    val maxHealth: Float,
    val moveSpeed: Float,
    val attackDamage: Float,
    val fireCooldown: Float,
    val preferredRange: Float,
    val visionRange: Float,
    val radius: Float,
    val height: Float,
    val headHeightRatio: Float,
    val scoreValue: Int,
    val xpValue: Int,
    val isFlying: Boolean,
    val isBoss: Boolean,
) {
    SCOUT_DRONE("Scout Drone", 60f, 6.2f, 8f, 1.35f, 14f, 48f, 0.78f, 1.25f, 0.5f, 100, 25, true, false),
    COMBAT_ANDROID("Combat Android", 120f, 4.4f, 12f, 1.55f, 18f, 54f, 0.70f, 2.15f, 0.85f, 160, 40, false, false),
    HEAVY_MECH("Heavy Mech", 320f, 2.8f, 20f, 1.95f, 16f, 52f, 1.12f, 2.95f, 0.82f, 320, 80, false, false),
    ASSASSIN_UNIT("Assassin Unit", 95f, 7.1f, 16f, 1.15f, 8.5f, 56f, 0.62f, 2.02f, 0.86f, 220, 55, false, false),
    SNIPER_BOT("Sniper Bot", 95f, 3.2f, 32f, 3.2f, 32f, 78f, 0.72f, 2.42f, 0.88f, 250, 65, false, false),
    TITAN_BOSS("ZERO-TITAN", 1200f, 2.4f, 28f, 2.1f, 22f, 88f, 1.90f, 4.75f, 0.80f, 1200, 300, false, true),
}

data class WaveConfig(val enemies: Map<EnemyType, Int>)

data class CampaignMission(
    val id: Int,
    val title: String,
    val code: String,
    val mapId: MapId,
    val briefing: String,
    val objectives: List<String>,
    val waves: List<WaveConfig>,
    val creditReward: Int,
    val coreReward: Int,
    val xpReward: Int,
)

object CampaignData {
    val missions: List<CampaignMission> = listOf(
        CampaignMission(
            id = 1, title = "Awakening", code = "OP-01", mapId = MapId.SECTOR_07,
            briefing = "ZERO locked down Sector 07 containment. Breach the courtyard and neutralize the first patrol squads.",
            objectives = listOf("Secure Sector 07 Courtyard", "Eliminate Rogue Patrol Units", "Survive All 3 Waves"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.SCOUT_DRONE to 2, EnemyType.COMBAT_ANDROID to 2)),
                WaveConfig(mapOf(EnemyType.SCOUT_DRONE to 2, EnemyType.COMBAT_ANDROID to 3, EnemyType.ASSASSIN_UNIT to 1)),
                WaveConfig(mapOf(EnemyType.COMBAT_ANDROID to 3, EnemyType.HEAVY_MECH to 1, EnemyType.SCOUT_DRONE to 2)),
            ),
            creditReward = 500, coreReward = 50, xpReward = 260,
        ),
        CampaignMission(
            id = 2, title = "Sector 07", code = "OP-02", mapId = MapId.SECTOR_07,
            briefing = "Deep inside the reactor wing, sniper bots and heavy mechs guard the uprising uplink.",
            objectives = listOf("Reach the Reactor Core", "Counter Sniper Overwatches", "Destroy the Heavy Guard"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.COMBAT_ANDROID to 3, EnemyType.SNIPER_BOT to 1, EnemyType.SCOUT_DRONE to 2)),
                WaveConfig(mapOf(EnemyType.ASSASSIN_UNIT to 2, EnemyType.COMBAT_ANDROID to 2, EnemyType.HEAVY_MECH to 1)),
                WaveConfig(mapOf(EnemyType.SNIPER_BOT to 2, EnemyType.HEAVY_MECH to 2, EnemyType.SCOUT_DRONE to 2)),
            ),
            creditReward = 650, coreReward = 65, xpReward = 340,
        ),
        CampaignMission(
            id = 3, title = "The Lost City", code = "OP-03", mapId = MapId.LOST_CITY,
            briefing = "Urban checkpoints have fallen. Push through the overgrown plaza and flush out ambush units.",
            objectives = listOf("Clear the Checkpoint Plaza", "Defeat Assassin Flankers", "Hold the Urban Perimeter"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.ASSASSIN_UNIT to 2, EnemyType.SCOUT_DRONE to 3, EnemyType.COMBAT_ANDROID to 2)),
                WaveConfig(mapOf(EnemyType.COMBAT_ANDROID to 4, EnemyType.SNIPER_BOT to 2)),
                WaveConfig(mapOf(EnemyType.HEAVY_MECH to 2, EnemyType.ASSASSIN_UNIT to 2, EnemyType.SCOUT_DRONE to 2)),
            ),
            creditReward = 780, coreReward = 80, xpReward = 410,
        ),
        CampaignMission(
            id = 4, title = "Frost Station", code = "OP-04", mapId = MapId.FROST_STATION,
            briefing = "Thermal scans show automated factories running beneath the Arctic ice sheet. Silence the outpost.",
            objectives = listOf("Breach the Frost Perimeter", "Eliminate Elevated Snipers", "Shut Down Heavy Escort"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.SNIPER_BOT to 2, EnemyType.SCOUT_DRONE to 3, EnemyType.COMBAT_ANDROID to 2)),
                WaveConfig(mapOf(EnemyType.HEAVY_MECH to 2, EnemyType.ASSASSIN_UNIT to 2, EnemyType.COMBAT_ANDROID to 2)),
                WaveConfig(mapOf(EnemyType.HEAVY_MECH to 2, EnemyType.SNIPER_BOT to 2, EnemyType.SCOUT_DRONE to 3)),
            ),
            creditReward = 900, coreReward = 95, xpReward = 490,
        ),
        CampaignMission(
            id = 5, title = "Dust Colony", code = "OP-05", mapId = MapId.DUST_COLONY,
            briefing = "ZERO's desert foundry is churning out new legions. Fight through the sandstorm and shatter its defenses.",
            objectives = listOf("Assault the Foundry Yard", "Break the Armored Line", "Neutralize Proto-Titan"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.COMBAT_ANDROID to 4, EnemyType.ASSASSIN_UNIT to 2, EnemyType.SCOUT_DRONE to 2)),
                WaveConfig(mapOf(EnemyType.HEAVY_MECH to 2, EnemyType.SNIPER_BOT to 2, EnemyType.ASSASSIN_UNIT to 2)),
                WaveConfig(mapOf(EnemyType.TITAN_BOSS to 1, EnemyType.SCOUT_DRONE to 3)),
            ),
            creditReward = 1100, coreReward = 120, xpReward = 620,
        ),
        CampaignMission(
            id = 6, title = "Zero Protocol", code = "OP-06", mapId = MapId.SECTOR_07,
            briefing = "Final confrontation. Breach the central core and destroy ZERO's supreme Titan guardian.",
            objectives = listOf("Survive the Zero Guard", "Defeat ZERO-TITAN Prime", "End the Robot Uprising"),
            waves = listOf(
                WaveConfig(mapOf(EnemyType.HEAVY_MECH to 2, EnemyType.SNIPER_BOT to 2, EnemyType.ASSASSIN_UNIT to 2)),
                WaveConfig(mapOf(EnemyType.COMBAT_ANDROID to 4, EnemyType.HEAVY_MECH to 2, EnemyType.SCOUT_DRONE to 3)),
                WaveConfig(mapOf(EnemyType.TITAN_BOSS to 1, EnemyType.ASSASSIN_UNIT to 2, EnemyType.SNIPER_BOT to 1, EnemyType.SCOUT_DRONE to 2)),
            ),
            creditReward = 1600, coreReward = 200, xpReward = 900,
        ),
    )

    val tips = listOf(
        "Use cover to avoid heavy mech suppressive fire.",
        "Aim for glowing red optics for critical headshot damage.",
        "Sprint + Crouch performs a rapid tactical slide.",
        "Hold Breath while scoped with a Sniper Rifle to steady sway.",
        "Melee slashes stagger nearby androids and save ammo.",
        "Test custom attachments and recoil in the Training Range.",
    )
}

data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val target: Int,
    val rewardCredits: Int,
)

object AchievementCatalog {
    val all = listOf(
        AchievementDef("first_blood", "First Contact", "Destroy your first rogue robot.", 1, 150),
        AchievementDef("hunter_25", "Machine Hunter", "Eliminate 25 robotic enemies.", 25, 300),
        AchievementDef("slayer_100", "Scrapyard Legend", "Eliminate 100 robotic enemies.", 100, 750),
        AchievementDef("mission_1", "Awakening Complete", "Complete Mission 1: Awakening.", 1, 250),
        AchievementDef("campaign_all", "Zero Protocol", "Complete all 6 campaign missions.", 6, 1500),
        AchievementDef("headshots_15", "Optic Breaker", "Land 15 critical headshots.", 15, 350),
        AchievementDef("survival_5", "Iron Will", "Reach Wave 5 in Survival Mode.", 5, 500),
        AchievementDef("boss_killer", "Titan Fall", "Defeat a ZERO-TITAN boss.", 1, 600),
        AchievementDef("arsenal", "Full Arsenal", "Unlock 6 or more weapons.", 6, 400),
    )
}

enum class QualityLevel(val label: String) {
    OFF("Off"),
    LOW("Low"),
    MEDIUM("Med"),
    HIGH("High"),
}

enum class HudLayoutPreset(val label: String, val summary: String) {
    DEFAULT("Standard", "Balanced two-thumb layout"),
    COMPACT("Compact", "Tighter edge controls"),
    CLAW("Claw", "Elevated right fire cluster"),
    LEFT_HANDED("Lefty", "Mirrored controls"),
}

data class HudOffset(val xDp: Float = 0f, val yDp: Float = 0f)

data class GameSettings(
    val graphicsPreset: GraphicsPreset = GraphicsPreset.HIGH,
    val fpsCap: FpsCap = FpsCap.FPS_60,
    val resolutionScale: Float = 0.92f,
    val shadowsEnabled: Boolean = true,
    val shadowQuality: QualityLevel = QualityLevel.HIGH,
    val textureQuality: QualityLevel = QualityLevel.HIGH,
    val effectsQuality: QualityLevel = QualityLevel.HIGH,
    val antiAliasing: Boolean = true,
    val vsync: Boolean = true,
    val motionBlur: Boolean = false,
    val adaptiveResolution: Boolean = true,
    val fov: Float = 74f,
    val lookSensitivity: Float = 1.0f,
    val adsSensitivity: Float = 0.62f,
    val joystickSensitivity: Float = 1.0f,
    val aimAcceleration: Float = 0.25f,
    val gyroEnabled: Boolean = false,
    val gyroSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val autoSprint: Boolean = false,
    val screenShake: Float = 1.0f,
    val showPerfStats: Boolean = false,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.85f,
    val ambienceVolume: Float = 0.50f,
    val hudScale: Float = 1.0f,
    val joystickScale: Float = 1.0f,
    val fireButtonScale: Float = 1.0f,
    val hudLayoutPreset: HudLayoutPreset = HudLayoutPreset.DEFAULT,
    val buttonOpacity: Float = 0.88f,
    val leftHandedHud: Boolean = false,
    val customHudOffsets: Map<String, HudOffset> = emptyMap(),
    val themeId: UiThemeId = UiThemeId.SCI_FI_DEFAULT,
    val autoFire: Boolean = false,
    val skipIntros: Boolean = false,
)

data class PlayerProgress(
    val level: Int = 1,
    val xp: Int = 0,
    val credits: Int = 1200,
    val cores: Int = 60,
    val totalKills: Int = 0,
    val totalHeadshots: Int = 0,
    val totalBossKills: Int = 0,
    val missionsCompleted: Map<Int, Int> = emptyMap(),
    val survivalBestWave: Int = 0,
    val survivalBestScore: Int = 0,
    val unlockedWeapons: Set<WeaponId> = setOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL),
    val weaponLevels: Map<WeaponId, Int> = emptyMap(),
    val weaponSkins: Map<WeaponId, WeaponSkin> = emptyMap(),
    val unlockedSkins: Set<WeaponSkin> = setOf(WeaponSkin.FACTORY),
    val weaponAttachments: Map<WeaponId, WeaponAttachment> = emptyMap(),
    val unlockedAttachments: Set<WeaponAttachment> = setOf(WeaponAttachment.STANDARD),
    val weaponConfigs: Map<WeaponId, WeaponAttachmentLoadout> = emptyMap(),
    val unlockedOptics: Set<OpticAttachment> = setOf(OpticAttachment.IRON_SIGHTS, OpticAttachment.RED_DOT),
    val unlockedMuzzles: Set<MuzzleAttachment> = setOf(MuzzleAttachment.NONE),
    val unlockedUnderbarrels: Set<UnderbarrelAttachment> = setOf(UnderbarrelAttachment.NONE),
    val unlockedMagazines: Set<MagazineAttachment> = setOf(MagazineAttachment.STANDARD),
    val unlockedAccessories: Set<AccessoryAttachment> = setOf(AccessoryAttachment.NONE),
    val selectedHero: HeroId = HeroId.RANGER,
    val heroArmorColors: Map<HeroId, Long> = emptyMap(),
    val selectedLoadout: List<WeaponId> = listOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL),
    val selectedMap: MapId = MapId.SECTOR_07,
    val lastCampaignMissionId: Int = 1,
    val claimedAchievements: Set<String> = emptySet(),
    val damageTakenTotal: Int = 0,
    val matchesPlayed: Int = 0,
) {
    val xpForNextLevel: Int get() = 250 + (level - 1) * 180

    fun getWeaponConfig(w: WeaponId): WeaponAttachmentLoadout {
        return weaponConfigs[w] ?: WeaponAttachmentLoadout(optic = w.defaultOptic.takeIf { it in unlockedOptics } ?: OpticAttachment.IRON_SIGHTS)
    }
}

data class HudSnapshot(
    val health: Float = 100f,
    val maxHealth: Float = 100f,
    val armor: Float = 100f,
    val maxArmor: Float = 100f,
    val ammoInMag: Int = 30,
    val magSize: Int = 30,
    val reserveAmmo: Int = 180,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val reloadStage: String = "",
    val isInspecting: Boolean = false,
    val isMeleeing: Boolean = false,
    val meleeCooldownProgress: Float = 1f,
    val isAds: Boolean = false,
    val adsTransition: Float = 0f,
    val activeOptic: OpticAttachment = OpticAttachment.IRON_SIGHTS,
    val isSuppressed: Boolean = false,
    val isBreathHeld: Boolean = false,
    val breathStamina: Float = 1f,
    val isSprinting: Boolean = false,
    val isCrouching: Boolean = false,
    val isSliding: Boolean = false,
    val grenades: Int = 3,
    val maxGrenades: Int = 3,
    val dashCooldownProgress: Float = 1f,
    val activeWeapon: WeaponId = WeaponId.ASSAULT_RIFLE,
    val loadout: List<WeaponId> = listOf(WeaponId.ASSAULT_RIFLE, WeaponId.SMG, WeaponId.PISTOL),
    val crosshairSpread: Float = 1f,
    val hitMarkerAlpha: Float = 0f,
    val hitMarkerCrit: Boolean = false,
    val hitDamageValue: Int = 0,
    val hitDamageAlpha: Float = 0f,
    val targetedEnemyName: String? = null,
    val targetedEnemyHealthFraction: Float = 0f,
    val targetedEnemyIsBoss: Boolean = false,
    val damageFlashAlpha: Float = 0f,
    val damageAngleRad: Float = 0f,
    val killFeedText: String = "",
    val objectiveBanner: String = "",
    val waveIndex: Int = 1,
    val totalWaves: Int = 3,
    val enemiesAlive: Int = 0,
    val score: Int = 0,
    val combo: Int = 1,
    val kills: Int = 0,
    val headshots: Int = 0,
    val bossName: String? = null,
    val bossHealthFraction: Float = 0f,
    val bossOverheated: Boolean = false,
    val bossPhase: Int = 1,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYaw: Float = 0f,
    val radarBlips: List<RadarBlip> = emptyList(),
    val radarPickups: List<RadarPickup> = emptyList(),
    val fps: Int = 60,
    val activeParticles: Int = 0,
    val activeCasings: Int = 0,
    val culledObjects: Int = 0,
    val isPaused: Boolean = false,
    val isTrainingMode: Boolean = false,
    val trainingShots: Int = 0,
    val trainingHits: Int = 0,
    val trainingHeadshots: Int = 0,
    val outcome: MatchOutcome? = null,
    val interactPrompt: String? = null,
    val missionTitle: String = "",
    val objectives: List<String> = emptyList(),
    val waveBannerText: String? = null,
    val introActive: Boolean = false,
    val introTitle: String = "",
    val introSubtitle: String = "",
    val tutorialHint: String? = null,
    val canRespawnCheckpoint: Boolean = false,
    val checkpointWave: Int = 1,
    val motionBlurStrength: Float = 0f,
    val gyroActive: Boolean = false,
    val surfaceName: String = "Metal",
)

data class RadarBlip(
    val x: Float,
    val z: Float,
    val isBoss: Boolean,
    val isAlerted: Boolean,
)

data class RadarPickup(
    val x: Float,
    val z: Float,
    val isHealth: Boolean,
)

data class MatchOutcome(
    val victory: Boolean,
    val title: String,
    val subtitle: String,
    val score: Int,
    val kills: Int,
    val headshots: Int,
    val waveReached: Int,
    val starsEarned: Int,
    val creditsEarned: Int,
    val coresEarned: Int,
    val xpEarned: Int,
    val hasNextMission: Boolean,
    val nextMissionId: Int?,
    val healthPercentLeft: Int,
    val canCheckpointRetry: Boolean = false,
)

data class UiState(
    val screen: AppScreen = AppScreen.MAIN_MENU,
    val progress: PlayerProgress = PlayerProgress(),
    val settings: GameSettings = GameSettings(),
    val selectedMissionId: Int = 1,
    val selectedMode: GameMode = GameMode.CAMPAIGN,
    val hud: HudSnapshot = HudSnapshot(),
    val loadingProgress: Float = 0f,
    val loadingTip: String = CampaignData.tips.first(),
    val loadingTitle: String = "SECTOR 07",
    val loadingObjectives: List<String> = emptyList(),
    val exitConfirmOpen: Boolean = false,
    val toastMessage: String? = null,
    val settingsTab: Int = 0,
    val loadoutTab: Int = 0,
    val inspectingWeapon: WeaponId = WeaponId.ASSAULT_RIFLE,
    val editingHud: Boolean = false,
)
