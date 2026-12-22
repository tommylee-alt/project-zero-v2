package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.*
import com.example.ui.components.*
import com.example.ui.theme.LocalTacticalPalette
import kotlin.math.roundToInt

@Composable
fun LoadoutScreen(
    state: UiState,
    onRotatePreview: (Float, Float) -> Unit,
    onZoomPreview: (Float) -> Unit,
    onSelectTab: (Int) -> Unit,
    onSelectHero: (HeroId) -> Unit,
    onSetHeroColor: (HeroId, Long) -> Unit,
    onInspectWeapon: (WeaponId) -> Unit,
    onUnlockOrEquipWeapon: (WeaponId) -> Unit,
    onUpgradeWeapon: (WeaponId) -> Unit,
    onUnlockOrEquipSkin: (WeaponId, WeaponSkin) -> Unit,
    onUnlockOrEquipOptic: (WeaponId, OpticAttachment) -> Unit,
    onUnlockOrEquipMuzzle: (WeaponId, MuzzleAttachment) -> Unit,
    onUnlockOrEquipUnderbarrel: (WeaponId, UnderbarrelAttachment) -> Unit,
    onUnlockOrEquipMagazine: (WeaponId, MagazineAttachment) -> Unit,
    onUnlockOrEquipAccessory: (WeaponId, AccessoryAttachment) -> Unit,
    onTestInRange: (WeaponId) -> Unit,
    onSelectMap: (MapId) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val pal = LocalTacticalPalette.current
    val p = state.progress
    val isWeaponTab = state.loadoutTab == 1

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        // Left-side transparent drag zone rotates & pitches the live 3D Hero or 3D Weapon
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.43f)
                .align(Alignment.CenterStart)
                .pointerInput(isWeaponTab) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onRotatePreview(dragAmount.x, if (isWeaponTab) dragAmount.y else 0f)
                    }
                },
        ) {
            if (isWeaponTab) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = { onZoomPreview(-0.18f) },
                        modifier = Modifier
                            .testTag("preview_zoom_out")
                            .clip(CircleShape)
                            .background(Color(0xAA0C1524))
                            .border(1.dp, pal.panelBorder, CircleShape),
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Zoom Out", tint = pal.textPrimary)
                    }
                    Text(
                        text = "DRAG TO INSPECT 3D WEAPON",
                        style = MaterialTheme.typography.labelSmall,
                        color = pal.textPrimary.copy(alpha = 0.78f),
                    )
                    IconButton(
                        onClick = { onZoomPreview(0.18f) },
                        modifier = Modifier
                            .testTag("preview_zoom_in")
                            .clip(CircleShape)
                            .background(Color(0xAA0C1524))
                            .border(1.dp, pal.panelBorder, CircleShape),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Zoom In", tint = pal.textPrimary)
                    }
                }
            } else {
                Text(
                    text = "DRAG TO ROTATE 3D HERO",
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.textPrimary.copy(alpha = 0.75f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp),
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(
                title = "Loadout & Armory",
                subtitle = "${p.selectedHero.displayName} • ${p.selectedLoadout.firstOrNull()?.shortName ?: "VX-47"}",
                credits = p.credits,
                cores = p.cores,
                onBack = onBack,
            )

            Row(modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp)) {
                Spacer(modifier = Modifier.weight(0.39f))
                Column(
                    modifier = Modifier.weight(0.61f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("HEROES", "WEAPONS", "MAPS").forEachIndexed { idx, label ->
                            val active = state.loadoutTab == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("loadout_tab_$idx")
                                    .clip(ChamferSmall)
                                    .background(if (active) pal.primary else pal.panelBgElevated)
                                    .border(1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
                                    .clickable { onSelectTab(idx) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) Color(0xFF0A0E16) else pal.textPrimary)
                            }
                        }
                    }

                    when (state.loadoutTab) {
                        0 -> HeroesTab(state, onSelectHero, onSetHeroColor)
                        1 -> WeaponsTab(
                            state = state,
                            onInspectWeapon = onInspectWeapon,
                            onUnlockOrEquipWeapon = onUnlockOrEquipWeapon,
                            onUpgradeWeapon = onUpgradeWeapon,
                            onUnlockOrEquipSkin = onUnlockOrEquipSkin,
                            onUnlockOrEquipOptic = onUnlockOrEquipOptic,
                            onUnlockOrEquipMuzzle = onUnlockOrEquipMuzzle,
                            onUnlockOrEquipUnderbarrel = onUnlockOrEquipUnderbarrel,
                            onUnlockOrEquipMagazine = onUnlockOrEquipMagazine,
                            onUnlockOrEquipAccessory = onUnlockOrEquipAccessory,
                            onTestInRange = onTestInRange,
                        )
                        else -> MapsTab(state, onSelectMap)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroesTab(
    state: UiState,
    onSelectHero: (HeroId) -> Unit,
    onSetHeroColor: (HeroId, Long) -> Unit,
) {
    val pal = LocalTacticalPalette.current
    val p = state.progress
    val activeHero = p.selectedHero
    val swatches = listOf(0xFFFF6A00L, 0xFF38BDF8L, 0xFFA855F7L, 0xFF22C55EL, 0xFFEF233CL, 0xFFF59E0BL)

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HeroId.entries.forEach { hero ->
                    val selected = hero == activeHero
                    val accent = Color(p.heroArmorColors[hero] ?: hero.armorAccentHex)
                    TacticalPanel(
                        highlighted = selected,
                        accentColor = accent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectHero(hero) }
                            .testTag("hero_${hero.name.lowercase()}"),
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            HeroEmblemBadge(hero = hero, accent = accent, size = 34.dp)
                            Text(hero.displayName.uppercase(), style = MaterialTheme.typography.labelLarge, color = pal.textPrimary, fontSize = 12.sp, maxLines = 1)
                            Text(hero.role.uppercase(), style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
                        }
                    }
                }
            }
        }
        item {
            TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth()) {
                Text("${activeHero.displayName.uppercase()} // ${activeHero.role.uppercase()}", style = MaterialTheme.typography.titleLarge, color = pal.textPrimary)
                Text(activeHero.bio, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                Spacer(Modifier.height(8.dp))
                StatBar("Health", activeHero.maxHealth / 140f, "${activeHero.maxHealth.toInt()}", pal.health)
                Spacer(Modifier.height(6.dp))
                StatBar("Armor", activeHero.maxArmor / 145f, "${activeHero.maxArmor.toInt()}", pal.shield)
                Spacer(Modifier.height(6.dp))
                StatBar("Mobility", activeHero.moveSpeed / 10.5f, "${(activeHero.moveSpeed * 10).toInt()}%", pal.primary)
                Spacer(Modifier.height(8.dp))
                Text("PASSIVE: ${activeHero.passive.uppercase()}", style = MaterialTheme.typography.labelSmall, color = pal.secondary)
            }
        }
        item {
            TacticalPanel(modifier = Modifier.fillMaxWidth()) {
                Text("ARMOR TRIM COLOR", style = MaterialTheme.typography.labelLarge, color = pal.textPrimary)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val curHex = p.heroArmorColors[activeHero] ?: activeHero.armorAccentHex
                    swatches.forEach { hex ->
                        val picked = hex == curHex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CutCornerShape(6.dp))
                                .background(Color(hex))
                                .border(if (picked) 2.5.dp else 1.dp, if (picked) Color.White else Color.Black.copy(alpha = 0.5f), CutCornerShape(6.dp))
                                .clickable { onSetHeroColor(activeHero, hex) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (picked) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeaponsTab(
    state: UiState,
    onInspectWeapon: (WeaponId) -> Unit,
    onUnlockOrEquipWeapon: (WeaponId) -> Unit,
    onUpgradeWeapon: (WeaponId) -> Unit,
    onUnlockOrEquipSkin: (WeaponId, WeaponSkin) -> Unit,
    onUnlockOrEquipOptic: (WeaponId, OpticAttachment) -> Unit,
    onUnlockOrEquipMuzzle: (WeaponId, MuzzleAttachment) -> Unit,
    onUnlockOrEquipUnderbarrel: (WeaponId, UnderbarrelAttachment) -> Unit,
    onUnlockOrEquipMagazine: (WeaponId, MagazineAttachment) -> Unit,
    onUnlockOrEquipAccessory: (WeaponId, AccessoryAttachment) -> Unit,
    onTestInRange: (WeaponId) -> Unit,
) {
    val pal = LocalTacticalPalette.current
    val p = state.progress
    val w = state.inspectingWeapon
    val unlocked = w in p.unlockedWeapons
    val equipped = w in p.selectedLoadout
    val wLvl = p.weaponLevels[w] ?: 1
    val cfg = p.getWeaponConfig(w)
    val curSkin = p.weaponSkins[w] ?: WeaponSkin.FACTORY

    var selectedCategory by remember { mutableStateOf<WeaponCategory?>(null) }
    var attTab by remember { mutableIntStateOf(0) }
    val filteredWeapons = remember(selectedCategory) {
        if (selectedCategory == null) WeaponId.entries else WeaponId.entries.filter { it.categoryEnum == selectedCategory }
    }

    val effDmg = (w.damage * w.pellets * cfg.muzzle.damageMul * (1f + (wLvl - 1) * 0.08f)).roundToInt()
    val effMag = (w.magSize * (1f + cfg.magazine.magBonusPct)).roundToInt().coerceAtLeast(w.magSize)
    val effReload = (w.reloadSeconds * cfg.magazine.reloadFactor)
    val effRecoilCtrl = (1f / (cfg.muzzle.recoilPitchMul * cfg.underbarrel.recoilMul * cfg.accessory.recoilMul)).coerceIn(0.6f, 1.8f)

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Category filter chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChipBox("ALL (${WeaponId.entries.size})", selectedCategory == null, pal.primary) { selectedCategory = null }
                }
                items(WeaponCategory.entries) { cat ->
                    FilterChipBox(cat.label.uppercase(), selectedCategory == cat, pal.secondary) { selectedCategory = cat }
                }
            }
        }
        // Horizontal weapon strip
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filteredWeapons) { item ->
                    val isSel = item == w
                    val isUnl = item in p.unlockedWeapons
                    val isEq = item in p.selectedLoadout
                    TacticalPanel(
                        highlighted = isSel,
                        accentColor = if (isEq) pal.primary else pal.secondary,
                        modifier = Modifier
                            .width(138.dp)
                            .clickable { onInspectWeapon(item) }
                            .testTag("weapon_${item.name.lowercase()}"),
                        contentPadding = PaddingValues(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.shortName, style = MaterialTheme.typography.labelLarge, color = pal.textPrimary, fontSize = 12.sp)
                            if (!isUnl) Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = pal.textSecondary, modifier = Modifier.size(14.dp))
                            else if (isEq) Text("EQ", style = MaterialTheme.typography.labelSmall, color = pal.primary, fontWeight = FontWeight.Bold)
                        }
                        WeaponSilhouetteArt(
                            weapon = item,
                            accent = if (isUnl) Color((p.weaponSkins[item] ?: WeaponSkin.FACTORY).accentHex) else Color(0xFF475569),
                            modifier = Modifier.fillMaxWidth().height(34.dp),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.categoryEnum.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.fireMode.label, style = MaterialTheme.typography.labelSmall, color = pal.secondary, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        // Weapon detail + live stats + actions
        item {
            TacticalPanel(highlighted = true, accentColor = pal.primary, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(w.displayName.uppercase(), style = MaterialTheme.typography.titleLarge, color = pal.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "LV $wLvl • ${w.fireMode.label} • MAG $effMag • ${"%.2f".format(effReload)}s RLD" + if (w.isBuiltInSuppressed || cfg.muzzle.isSuppressed) " • SUPP" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = pal.secondary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TacticalButton(
                            label = "RANGE",
                            icon = Icons.Filled.GpsFixed,
                            onClick = { onTestInRange(w) },
                            testTag = "test_in_range_button",
                        )
                        if (unlocked && wLvl < 5) {
                            TacticalButton(
                                label = "UP ${200 * wLvl}",
                                icon = Icons.Filled.Upgrade,
                                onClick = { onUpgradeWeapon(w) },
                                testTag = "upgrade_weapon_button",
                            )
                        }
                        TacticalButton(
                            label = if (!unlocked) "BUY ${w.unlockCost}" else if (equipped && p.selectedLoadout.firstOrNull() == w) "ACTIVE" else "EQUIP",
                            isPrimary = !unlocked || !equipped,
                            onClick = { onUnlockOrEquipWeapon(w) },
                            testTag = "equip_weapon_button",
                        )
                    }
                }
                Spacer(Modifier.height(5.dp))
                Text(w.description, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatBar("Damage", effDmg / 210f, "$effDmg", pal.primary, Modifier.weight(1f))
                    StatBar("Fire Rate", w.fireRatePerSec / 18.5f, "${w.fireRatePerSec}/s", pal.secondary, Modifier.weight(1f))
                    StatBar("Control", ((effRecoilCtrl - 0.5f) / 1.3f).coerceIn(0.1f, 1f), "${(effRecoilCtrl * 100).roundToInt()}%", pal.health, Modifier.weight(1f))
                    StatBar("Range", w.range / 220f, "${w.range.toInt()}m", pal.gold, Modifier.weight(1f))
                }
            }
        }
        // Multi-slot Attachment & Skin Selector
        item {
            TacticalPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val slotNames = listOf("OPTIC", "MUZZLE", "GRIP", "MAG", "EXTRA", "SKIN")
                    items(slotNames.indices.toList()) { idx ->
                        FilterChipBox(slotNames[idx], attTab == idx, pal.primary) { attTab = idx }
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (attTab) {
                    0 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OpticAttachment.entries) { opt ->
                            val owned = opt in p.unlockedOptics
                            val active = cfg.optic == opt
                            AttachmentTile(opt.displayName, if (owned) "${opt.magnificationLabel} • ADS ${(opt.adsSpeedMul * 100).roundToInt()}%" else "${opt.cost} CR", active, owned, pal) {
                                onUnlockOrEquipOptic(w, opt)
                            }
                        }
                    }
                    1 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MuzzleAttachment.entries) { mz ->
                            val owned = mz in p.unlockedMuzzles
                            val active = cfg.muzzle == mz
                            AttachmentTile(mz.displayName, if (owned) mz.summary else "${mz.cost} CR", active, owned, pal) {
                                onUnlockOrEquipMuzzle(w, mz)
                            }
                        }
                    }
                    2 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(UnderbarrelAttachment.entries) { grip ->
                            val owned = grip in p.unlockedUnderbarrels
                            val active = cfg.underbarrel == grip
                            AttachmentTile(grip.displayName, if (owned) grip.summary else "${grip.cost} CR", active, owned, pal) {
                                onUnlockOrEquipUnderbarrel(w, grip)
                            }
                        }
                    }
                    3 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(MagazineAttachment.entries) { mg ->
                            val owned = mg in p.unlockedMagazines
                            val active = cfg.magazine == mg
                            AttachmentTile(mg.displayName, if (owned) mg.summary else "${mg.cost} CR", active, owned, pal) {
                                onUnlockOrEquipMagazine(w, mg)
                            }
                        }
                    }
                    4 -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccessoryAttachment.entries) { acc ->
                            val owned = acc in p.unlockedAccessories
                            val active = cfg.accessory == acc
                            AttachmentTile(acc.displayName, if (owned) acc.summary else "${acc.cost} CR", active, owned, pal) {
                                onUnlockOrEquipAccessory(w, acc)
                            }
                        }
                    }
                    else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WeaponSkin.entries) { skin ->
                            val owned = skin in p.unlockedSkins
                            val active = curSkin == skin
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(ChamferSmall)
                                    .background(Color(skin.primaryHex))
                                    .border(if (active) 2.dp else 1.dp, if (active) Color(skin.accentHex) else pal.panelBorder, ChamferSmall)
                                    .clickable { onUnlockOrEquipSkin(w, skin) }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(skin.displayName, style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                                    Text(if (owned) (if (active) "APPLIED" else "OWNED") else "${skin.cost} CR", style = MaterialTheme.typography.labelSmall, color = Color(skin.accentHex))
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
private fun FilterChipBox(label: String, active: Boolean, activeColor: Color, onClick: () -> Unit) {
    val pal = LocalTacticalPalette.current
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(ChamferSmall)
            .background(if (active) activeColor else pal.panelBgElevated)
            .border(1.dp, if (active) Color.White.copy(alpha = 0.7f) else pal.panelBorder, ChamferSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) Color(0xFF0A0E16) else pal.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun AttachmentTile(
    title: String,
    subtitle: String,
    active: Boolean,
    owned: Boolean,
    pal: com.example.ui.theme.TacticalPalette,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(50.dp)
            .clip(ChamferSmall)
            .background(if (active) pal.primary.copy(alpha = 0.24f) else pal.panelBg)
            .border(if (active) 1.8.dp else 1.dp, if (active) pal.primaryBright else pal.panelBorder, ChamferSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = pal.textPrimary, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (active) pal.primaryBright else if (owned) pal.secondary else pal.gold, maxLines = 1)
        }
    }
}

@Composable
private fun MapsTab(
    state: UiState,
    onSelectMap: (MapId) -> Unit,
) {
    val pal = LocalTacticalPalette.current
    val p = state.progress

    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(MapId.entries) { m ->
            val sel = p.selectedMap == m
            TacticalPanel(
                highlighted = sel,
                accentColor = Color(m.accentHex),
                modifier = Modifier.fillMaxWidth().clickable { onSelectMap(m) },
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MapThumbnailArt(mapId = m, modifier = Modifier.size(110.dp, 64.dp).clip(ChamferSmall))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${m.displayName.uppercase()} (${m.subtitle.uppercase()})", style = MaterialTheme.typography.titleMedium, color = pal.textPrimary)
                        Text("${m.environmentTag} • ${m.surfaceType.displayName}", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                    }
                    Text(if (sel) "SELECTED" else "SELECT", style = MaterialTheme.typography.labelLarge, color = if (sel) Color(m.accentHex) else pal.textSecondary)
                }
            }
        }
    }
}
