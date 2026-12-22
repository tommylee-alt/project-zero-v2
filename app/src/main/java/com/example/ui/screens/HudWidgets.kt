package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.game.data.HudSnapshot
import com.example.game.data.OpticAttachment
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun OpticOverlay(
    optic: OpticAttachment,
    adsTransition: Float,
    isBreathHeld: Boolean,
    breathStamina: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    if (adsTransition < 0.25f) return
    val visAlpha = ((adsTransition - 0.25f) / 0.55f).coerceIn(0f, 1f)
    val retColor = Color(optic.reticleHex).copy(alpha = visAlpha)

    when (optic) {
        OpticAttachment.IRON_SIGHTS -> Unit
        OpticAttachment.RED_DOT -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val ringR = size.minDimension * 0.055f
                drawCircle(retColor.copy(alpha = visAlpha * 0.35f), radius = ringR, center = c, style = Stroke(2.2f))
                drawCircle(retColor.copy(alpha = visAlpha * 0.32f), radius = 10f, center = c)
                drawCircle(retColor, radius = 4.2f, center = c)
            }
        }
        OpticAttachment.HOLO -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * 0.068f
                drawCircle(retColor.copy(alpha = visAlpha * 0.9f), radius = r, center = c, style = Stroke(2.6f))
                drawCircle(retColor, radius = 3.6f, center = c)
                val tick = r * 0.34f
                drawLine(retColor, Offset(c.x - r - tick, c.y), Offset(c.x - r + tick * 0.45f, c.y), 2.5f)
                drawLine(retColor, Offset(c.x + r - tick * 0.45f, c.y), Offset(c.x + r + tick, c.y), 2.5f)
                drawLine(retColor, Offset(c.x, c.y - r - tick), Offset(c.x, c.y - r + tick * 0.45f), 2.5f)
                drawLine(retColor, Offset(c.x, c.y + r - tick * 0.45f), Offset(c.x, c.y + r + tick), 2.5f)
            }
        }
        OpticAttachment.SCOPE_2X, OpticAttachment.SCOPE_3X -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.minDimension * (if (optic == OpticAttachment.SCOPE_2X) 0.28f else 0.33f)
                drawCircle(Color.Black.copy(alpha = 0.26f * visAlpha), radius = r, center = c, style = Stroke(size.minDimension * 0.06f))
                drawCircle(Color(0xFF0A101A).copy(alpha = 0.85f * visAlpha), radius = r, center = c, style = Stroke(6.5f))
                drawCircle(accent.copy(alpha = 0.45f * visAlpha), radius = r - 5f, center = c, style = Stroke(1.8f))
                // Illuminated chevron + stadia ticks
                val chev = Path().apply {
                    moveTo(c.x - 10f, c.y + 9f)
                    lineTo(c.x, c.y)
                    lineTo(c.x + 10f, c.y + 9f)
                }
                drawPath(chev, retColor, style = Stroke(3.0f, cap = StrokeCap.Round))
                drawLine(Color.Black.copy(alpha = 0.72f * visAlpha), Offset(c.x - r, c.y), Offset(c.x - 24f, c.y), 2.0f)
                drawLine(Color.Black.copy(alpha = 0.72f * visAlpha), Offset(c.x + 24f, c.y), Offset(c.x + r, c.y), 2.0f)
                drawLine(Color.Black.copy(alpha = 0.72f * visAlpha), Offset(c.x, c.y + 18f), Offset(c.x, c.y + r), 2.0f)
                for (i in 1..3) {
                    val ty = c.y + 26f + i * 24f
                    val hw = (14f - i * 2.5f).coerceAtLeast(5f)
                    drawLine(retColor.copy(alpha = visAlpha * 0.8f), Offset(c.x - hw, ty), Offset(c.x + hw, ty), 2.0f)
                }
            }
        }
        OpticAttachment.SCOPE_4X, OpticAttachment.SCOPE_6X -> {
            Box(modifier = modifier.fillMaxSize()) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension * 0.42f
                    // Heavy matte scope mask outside lens aperture
                    drawCircle(
                        Color.Black.copy(alpha = (0.94f * visAlpha).coerceIn(0f, 0.96f)),
                        radius = size.maxDimension,
                        center = c,
                        style = Stroke(width = size.maxDimension * 1.48f),
                    )
                    // Subtle glass edge tint
                    drawCircle(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0xFF0A1D2C).copy(alpha = 0.25f * visAlpha), Color.Black.copy(alpha = 0.72f * visAlpha)),
                            center = c,
                            radius = r,
                        ),
                        radius = r,
                        center = c,
                    )
                    drawCircle(accent.copy(alpha = 0.72f * visAlpha), radius = r, center = c, style = Stroke(3.2f))
                    // Full crosshairs
                    val hair = Color.Black.copy(alpha = 0.85f * visAlpha)
                    drawLine(hair, Offset(c.x - r, c.y), Offset(c.x + r, c.y), 2.2f)
                    drawLine(hair, Offset(c.x, c.y - r), Offset(c.x, c.y + r), 2.2f)
                    // Heavy outer duplex bars
                    drawLine(hair, Offset(c.x - r, c.y), Offset(c.x - r * 0.52f, c.y), 7f)
                    drawLine(hair, Offset(c.x + r * 0.52f, c.y), Offset(c.x + r, c.y), 7f)
                    drawLine(hair, Offset(c.x, c.y + r * 0.52f), Offset(c.x, c.y + r), 7f)
                    // Mil-dot rangefinder ticks
                    val step = r * 0.105f
                    for (i in 1..4) {
                        val dx = i * step
                        drawLine(retColor, Offset(c.x - dx, c.y - 6f), Offset(c.x - dx, c.y + 6f), 2.0f)
                        drawLine(retColor, Offset(c.x + dx, c.y - 6f), Offset(c.x + dx, c.y + 6f), 2.0f)
                        drawLine(retColor, Offset(c.x - 8f, c.y + dx), Offset(c.x + 8f, c.y + dx), 2.0f)
                    }
                    // Center illuminated dot
                    drawCircle(if (isBreathHeld) Color(0xFF38BDF8).copy(alpha = visAlpha) else retColor, radius = 3.8f, center = c)
                }

                // Scope readout & breath stabilization meter
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 86.dp)
                        .alpha(visAlpha),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = if (isBreathHeld) "${optic.magnificationLabel} • STEADY" else "${optic.magnificationLabel} OPTIC",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBreathHeld) Color(0xFF38BDF8) else Color(optic.reticleHex),
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .height(5.dp)
                            .clip(CutCornerShape(2.dp))
                            .background(Color(0xAA0C1320)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(breathStamina.coerceIn(0f, 1f))
                                .background(if (isBreathHeld) Color(0xFF38BDF8) else Color(0xFFE2E8F0)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RewardChip(amount: String, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(9.dp).background(color, CircleShape))
        Text(amount, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun RoundHudButton(
    icon: ImageVector,
    desc: String,
    size: Dp,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier,
    alpha: Float = 1f,
    label: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String,
) {
    Box(
        modifier = modifier
            .size(size)
            .alpha(alpha)
            .testTag(testTag)
            .clip(CircleShape)
            .background(bg)
            .border(1.4.dp, border, CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(size * (if (label != null) 0.40f else 0.48f)))
            if (label != null) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.88f), fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
fun CrosshairOverlay(
    spread: Float,
    hitAlpha: Float,
    hitCrit: Boolean,
    isAds: Boolean,
    optic: OpticAttachment,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val hideHipCrosshair = isAds && optic != OpticAttachment.IRON_SIGHTS
    Canvas(modifier = modifier.size(72.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f)
        if (!hideHipCrosshair) {
            val gap = (if (isAds) 3.5f else 10.5f) * spread.coerceIn(0.6f, 2.4f)
            val len = if (isAds) 7f else 12f
            val col = if (isAds) accent else Color.White.copy(alpha = 0.9f)
            drawLine(col, Offset(c.x - gap - len, c.y), Offset(c.x - gap, c.y), 2.5f)
            drawLine(col, Offset(c.x + gap, c.y), Offset(c.x + gap + len, c.y), 2.5f)
            drawLine(col, Offset(c.x, c.y - gap - len), Offset(c.x, c.y - gap), 2.5f)
            drawLine(col, Offset(c.x, c.y + gap), Offset(c.x, c.y + gap + len), 2.5f)
            drawCircle(accent, radius = 2.6f, center = c)
        }

        if (hitAlpha > 0.05f) {
            val hCol = (if (hitCrit) Color(0xFFFF2A2A) else Color(0xFFFFA733)).copy(alpha = hitAlpha)
            val d1 = 6f; val d2 = 17f
            val thick = if (hitCrit) 3.6f else 3.0f
            drawLine(hCol, Offset(c.x - d2, c.y - d2), Offset(c.x - d1, c.y - d1), thick)
            drawLine(hCol, Offset(c.x + d1, c.y - d1), Offset(c.x + d2, c.y - d2), thick)
            drawLine(hCol, Offset(c.x - d2, c.y + d2), Offset(c.x - d1, c.y + d1), thick)
            drawLine(hCol, Offset(c.x + d1, c.y + d1), Offset(c.x + d2, c.y + d2), thick)
        }
    }
}

@Composable
fun RadarMiniMap(hud: HudSnapshot, accent: Color, modifier: Modifier = Modifier) {
    Canvas(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0xB808101C))
            .border(1.5.dp, accent.copy(alpha = 0.7f), CircleShape),
    ) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension * 0.46f
        val range = 44f
        val scale = r / range
        val cy = cos(hud.playerYaw)
        val sy = sin(hud.playerYaw)

        drawCircle(accent.copy(alpha = 0.25f), radius = r * 0.5f, center = c, style = Stroke(1.2f))
        drawLine(accent.copy(alpha = 0.18f), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1f)
        drawLine(accent.copy(alpha = 0.18f), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1f)

        hud.radarPickups.forEach { pk ->
            val dx = pk.x - hud.playerX
            val dz = pk.z - hud.playerZ
            val rx = (dx * cy + dz * sy) * scale
            val rz = (-dx * sy + dz * cy) * scale
            val d = hypot(rx, rz)
            if (d < r - 4f) {
                drawCircle(if (pk.isHealth) Color(0xFF22C55E) else Color(0xFFF59E0B), radius = 3.2f, center = Offset(c.x + rx, c.y + rz))
            }
        }

        hud.radarBlips.forEach { b ->
            val dx = b.x - hud.playerX
            val dz = b.z - hud.playerZ
            val rx = (dx * cy + dz * sy) * scale
            val rz = (-dx * sy + dz * cy) * scale
            val d = hypot(rx, rz).coerceAtLeast(0.001f)
            val clampD = d.coerceAtMost(r - 4f)
            val bx = c.x + (rx / d) * clampD
            val by = c.y + (rz / d) * clampD
            drawCircle(if (b.isBoss) Color(0xFFFF6A00) else Color(0xFFEF4444), radius = if (b.isBoss) 5.5f else 3.8f, center = Offset(bx, by))
        }

        val arrow = Path().apply {
            moveTo(c.x, c.y - 7f)
            lineTo(c.x + 5f, c.y + 5f)
            lineTo(c.x, c.y + 2f)
            lineTo(c.x - 5f, c.y + 5f)
            close()
        }
        drawPath(arrow, accent)
    }
}

@Composable
fun VirtualJoystick(
    accent: Color,
    sensitivity: Float,
    enabled: Boolean,
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxPx = 92f

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(Color(0x550C1422))
            .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .pointerInput(enabled, sensitivity) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun update(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxPx) Offset(delta.x / dist * maxPx, delta.y / dist * maxPx) else delta
                        knob = clamped
                        val s = sensitivity.coerceIn(0.6f, 1.8f)
                        onMove(((clamped.x / maxPx) * s).coerceIn(-1f, 1f), ((-clamped.y / maxPx) * s).coerceIn(-1f, 1f))
                    }
                    update(down.position)
                    do {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch != null) update(ch.position)
                    } while (ev.changes.any { it.pressed })
                    knob = Offset.Zero
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(accent.copy(alpha = 0.16f), radius = size.minDimension * 0.34f, center = c)
            drawCircle(Color.White.copy(alpha = 0.85f), radius = 19.dp.toPx(), center = c + knob)
            drawCircle(accent, radius = 10.dp.toPx(), center = c + knob)
        }
    }
}
