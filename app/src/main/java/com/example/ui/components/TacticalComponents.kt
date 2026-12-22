package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.HeroId
import com.example.game.data.MapId
import com.example.game.data.OpticAttachment
import com.example.game.data.WeaponCategory
import com.example.game.data.WeaponId
import com.example.ui.theme.LocalTacticalPalette

val ChamferSmall = CutCornerShape(6.dp)
val ChamferMed = CutCornerShape(10.dp)

@Composable
fun TacticalPanel(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color = LocalTacticalPalette.current.primary,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val pal = LocalTacticalPalette.current
    val shape = ChamferSmall
    val borderColor = if (highlighted) accentColor else pal.panelBorder
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(pal.panelBgElevated, pal.panelBg)
                )
            )
            .border(if (highlighted) 1.6.dp else 1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun TacticalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = false,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val pal = LocalTacticalPalette.current
    val shape = ChamferSmall
    val bgBrush = if (isPrimary) {
        Brush.horizontalGradient(listOf(pal.primaryDark, pal.primary, pal.primaryBright))
    } else {
        Brush.horizontalGradient(listOf(Color(0xD9101928), Color(0xD91A273D)))
    }
    val borderCol = if (isPrimary) pal.primaryBright else pal.panelBorder
    val fgCol = if (isPrimary) Color(0xFF0A0E16) else pal.textPrimary

    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(if (enabled) bgBrush else Brush.horizontalGradient(listOf(Color(0xAA18202B), Color(0xAA18202B))))
            .border(1.2.dp, if (enabled) borderCol else Color(0xFF2B3544), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) (if (isPrimary) Color(0xFF0A0E16) else pal.secondary) else Color(0xFF64748B),
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) fgCol else Color(0xFF64748B),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            letterSpacing = 1.4.sp,
        )
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    credits: Int? = null,
    cores: Int? = null,
    onBack: () -> Unit,
) {
    val pal = LocalTacticalPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xE8060B12), Color(0x88060B12), Color.Transparent))
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                tint = pal.textPrimary,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = pal.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.secondary,
                    maxLines = 1,
                )
            }
        }
        if (credits != null) {
            CurrencyChip(label = "CR", value = credits.toString(), color = pal.gold)
            Spacer(Modifier.width(8.dp))
        }
        if (cores != null) {
            CurrencyChip(label = "CORE", value = cores.toString(), color = pal.secondary)
            Spacer(Modifier.width(6.dp))
        }
    }
}

@Composable
fun CurrencyChip(label: String, value: String, color: Color) {
    val pal = LocalTacticalPalette.current
    Row(
        modifier = Modifier
            .clip(ChamferSmall)
            .background(pal.panelBgElevated)
            .border(1.dp, color.copy(alpha = 0.55f), ChamferSmall)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(modifier = Modifier.size(7.dp).background(color, CutCornerShape(2.dp)))
        Text(text = value, style = MaterialTheme.typography.labelMedium, color = pal.textPrimary, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun WeaponSilhouetteArt(
    weapon: WeaponId,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gunDark = Color(0xFF1E2633)
        val gunMid = Color(0xFF39465C)
        val gunLight = Color(0xFF70839E)

        // Subtle tactical grid line backdrop
        drawLine(accent.copy(alpha = 0.25f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.5f)
        val cat = weapon.categoryEnum
        val bodyH = when {
            weapon == WeaponId.ROCKET_LAUNCHER -> h * 0.34f
            weapon == WeaponId.PLASMA_RIFLE || weapon == WeaponId.ENERGY_BEAM -> h * 0.28f
            cat == WeaponCategory.SNIPER -> h * 0.16f
            cat == WeaponCategory.MG -> h * 0.27f
            cat == WeaponCategory.PISTOL -> h * 0.22f
            cat == WeaponCategory.SHOTGUN -> h * 0.25f
            else -> h * 0.22f
        }
        val bodyY = h * 0.48f - bodyH * 0.5f
        val bodyStart = if (cat == WeaponCategory.PISTOL) w * 0.26f else w * 0.12f
        val bodyLen = when {
            cat == WeaponCategory.PISTOL -> w * 0.46f
            cat == WeaponCategory.SMG -> w * 0.56f
            cat == WeaponCategory.SNIPER -> w * 0.80f
            cat == WeaponCategory.MG -> w * 0.74f
            weapon == WeaponId.BULLPUP_RIFLE -> w * 0.60f
            else -> w * 0.68f
        }

        // Stock (skip for pistols)
        if (cat != WeaponCategory.PISTOL && weapon != WeaponId.BULLPUP_RIFLE) {
            drawRect(gunDark, Offset(bodyStart - w * 0.08f, bodyY + bodyH * 0.1f), Size(w * 0.16f, bodyH * 0.8f))
        }
        // Receiver
        val recLen = if (cat == WeaponCategory.PISTOL) bodyLen * 0.85f else bodyLen * 0.72f
        drawRect(gunMid, Offset(bodyStart, bodyY), Size(recLen, bodyH))
        drawRect(gunLight, Offset(bodyStart, bodyY), Size(recLen, bodyH * 0.24f))
        // Barrel
        val barrelStart = bodyStart + recLen - 2f
        val barrelLen = when {
            cat == WeaponCategory.PISTOL && weapon.isBuiltInSuppressed -> w * 0.16f
            cat == WeaponCategory.PISTOL -> w * 0.07f
            else -> bodyLen * 0.32f
        }
        drawRect(gunDark, Offset(barrelStart, bodyY + bodyH * 0.20f), Size(barrelLen, bodyH * 0.44f))
        // Grip / Mag
        if (weapon == WeaponId.BULLPUP_RIFLE) {
            drawRect(gunMid, Offset(bodyStart + bodyLen * 0.06f, bodyY + bodyH), Size(w * 0.08f, h * 0.26f))
            drawRect(gunDark, Offset(bodyStart + bodyLen * 0.36f, bodyY + bodyH), Size(w * 0.07f, h * 0.22f))
        } else if (cat == WeaponCategory.PISTOL) {
            drawRect(gunDark, Offset(bodyStart + bodyLen * 0.08f, bodyY + bodyH), Size(w * 0.09f, h * 0.28f))
        } else if (cat == WeaponCategory.MG) {
            drawRect(gunDark, Offset(bodyStart + bodyLen * 0.20f, bodyY + bodyH), Size(w * 0.08f, h * 0.22f))
            drawRect(gunMid, Offset(bodyStart + bodyLen * 0.38f, bodyY + bodyH), Size(w * 0.15f, h * 0.26f))
        } else if (weapon == WeaponId.AUTO_SHOTGUN) {
            drawRect(gunDark, Offset(bodyStart + bodyLen * 0.22f, bodyY + bodyH), Size(w * 0.08f, h * 0.22f))
            drawCircle(gunMid, radius = h * 0.15f, center = Offset(bodyStart + bodyLen * 0.46f, bodyY + bodyH + h * 0.12f))
        } else {
            drawRect(gunDark, Offset(bodyStart + bodyLen * 0.22f, bodyY + bodyH), Size(w * 0.08f, h * 0.24f))
            if (weapon != WeaponId.SHOTGUN && weapon != WeaponId.ROCKET_LAUNCHER) {
                drawRect(gunMid, Offset(bodyStart + bodyLen * 0.44f, bodyY + bodyH), Size(w * 0.07f, h * 0.26f))
            }
        }
        // Optic silhouette on upper rail
        when {
            cat == WeaponCategory.SNIPER -> {
                drawRect(gunDark, Offset(bodyStart + bodyLen * 0.20f, bodyY - h * 0.17f), Size(bodyLen * 0.30f, h * 0.13f))
            }
            weapon.defaultOptic != OpticAttachment.IRON_SIGHTS -> {
                drawRect(gunDark, Offset(bodyStart + bodyLen * 0.24f, bodyY - h * 0.13f), Size(bodyLen * 0.18f, h * 0.10f))
            }
        }
        // Signature glowing rail / energy strip
        drawRect(accent, Offset(bodyStart + recLen * 0.14f, bodyY + bodyH * 0.38f), Size(recLen * 0.62f, (bodyH * 0.22f).coerceAtLeast(3f)))
        if (weapon == WeaponId.PLASMA_RIFLE || weapon == WeaponId.ENERGY_BEAM) {
            drawCircle(accent, radius = h * 0.11f, center = Offset(bodyStart + bodyLen * 0.55f, bodyY + bodyH * 0.5f))
        }
        if (weapon == WeaponId.ROCKET_LAUNCHER) {
            drawRect(accent.copy(alpha = 0.85f), Offset(bodyStart + bodyLen * 0.84f, bodyY - h * 0.02f), Size(w * 0.05f, bodyH * 1.04f))
        }
        if (weapon.isBuiltInSuppressed) {
            drawRect(accent.copy(alpha = 0.65f), Offset(barrelStart + barrelLen * 0.15f, bodyY + bodyH * 0.18f), Size(barrelLen * 0.72f, bodyH * 0.48f))
        }
    }
}

@Composable
fun MapThumbnailArt(mapId: MapId, modifier: Modifier = Modifier) {
    val c1 = Color(mapId.cardPrimaryHex)
    val c2 = Color(mapId.cardSecondaryHex)
    Canvas(modifier = modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(c1.copy(alpha = 0.9f), c2.copy(alpha = 0.55f), Color(0xFF0A0F18))))
        // Distant glowing structure / skyline silhouette
        when (mapId) {
            MapId.SECTOR_07 -> {
                drawCircle(c2.copy(alpha = 0.35f), radius = h * 0.32f, center = Offset(w * 0.5f, h * 0.44f))
                drawCircle(c2, radius = h * 0.18f, center = Offset(w * 0.5f, h * 0.44f), style = Stroke(4f))
                drawRect(Color(0xFF0D1522), Offset(w * 0.08f, h * 0.35f), Size(w * 0.22f, h * 0.65f))
                drawRect(Color(0xFF0D1522), Offset(w * 0.70f, h * 0.30f), Size(w * 0.24f, h * 0.70f))
            }
            MapId.LOST_CITY -> {
                drawRect(Color(0xFF141E18), Offset(w * 0.08f, h * 0.18f), Size(w * 0.18f, h * 0.82f))
                drawRect(Color(0xFF1D2920), Offset(w * 0.30f, h * 0.30f), Size(w * 0.20f, h * 0.70f))
                drawRect(Color(0xFF111915), Offset(w * 0.58f, h * 0.14f), Size(w * 0.22f, h * 0.86f))
                drawRect(c2.copy(alpha = 0.55f), Offset(0f, h * 0.76f), Size(w, h * 0.24f))
            }
            MapId.FROST_STATION -> {
                val p = Path().apply {
                    moveTo(0f, h * 0.72f); lineTo(w * 0.25f, h * 0.26f); lineTo(w * 0.5f, h * 0.55f)
                    lineTo(w * 0.76f, h * 0.20f); lineTo(w, h * 0.68f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(p, Color(0xFF1B3552))
                drawCircle(c2.copy(alpha = 0.45f), radius = h * 0.14f, center = Offset(w * 0.52f, h * 0.32f))
            }
            MapId.DUST_COLONY -> {
                drawCircle(Color(0xFFFFB74D).copy(alpha = 0.55f), radius = h * 0.24f, center = Offset(w * 0.72f, h * 0.30f))
                val p = Path().apply {
                    moveTo(0f, h * 0.68f); lineTo(w * 0.32f, h * 0.44f); lineTo(w * 0.68f, h * 0.56f)
                    lineTo(w, h * 0.38f); lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(p, Color(0xFF3E2212))
                drawRect(Color(0xFF21140E), Offset(w * 0.18f, h * 0.32f), Size(w * 0.16f, h * 0.68f))
            }
        }
        // Subtle scanline
        for (y in 0 until h.toInt() step 8) {
            drawLine(Color.White.copy(alpha = 0.04f), Offset(0f, y.toFloat()), Offset(w, y.toFloat()), 1f)
        }
    }
}

@Composable
fun HeroEmblemBadge(hero: HeroId, accent: Color, size: Dp = 36.dp) {
    val pri = Color(hero.armorPrimaryHex)
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        val shield = Path().apply {
            moveTo(w * 0.5f, h * 0.06f)
            lineTo(w * 0.90f, h * 0.22f)
            lineTo(w * 0.80f, h * 0.76f)
            lineTo(w * 0.5f, h * 0.94f)
            lineTo(w * 0.20f, h * 0.76f)
            lineTo(w * 0.10f, h * 0.22f)
            close()
        }
        drawPath(shield, pri)
        drawPath(shield, accent, style = Stroke(width = 3f))
        // Helmet visor bar
        drawRect(accent, Offset(w * 0.28f, h * 0.40f), Size(w * 0.44f, h * 0.14f))
    }
}

@Composable
fun StatBar(label: String, valueFraction: Float, valueText: String, color: Color, modifier: Modifier = Modifier) {
    val pal = LocalTacticalPalette.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = pal.textPrimary, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CutCornerShape(2.dp))
                .background(Color(0xFF1A2436))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(valueFraction.coerceIn(0.02f, 1f))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.7f), color)))
            )
        }
    }
}
