package com.example.game.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.data.QualityLevel
import com.example.game.data.TextureKind
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Generates paired procedural Albedo(+Roughness in alpha) and tangent-space Sobel
 * Normal Maps directly from texture height luminance so every panel seam, louver,
 * bolt, concrete joint, asphalt crack, ice fracture, and sand ripple catches real
 * directional sunlight, dynamic muzzle flashes, and IBL reflections.
 */
class ProceduralTextures {
    private val texIds = mutableMapOf<TextureKind, Int>()
    private val normalIds = mutableMapOf<TextureKind, Int>()
    private var currentQuality: QualityLevel? = null

    fun ensureQuality(quality: QualityLevel) {
        if (currentQuality == quality && texIds.isNotEmpty()) return
        release()
        currentQuality = quality
        val size = when (quality) {
            QualityLevel.OFF, QualityLevel.LOW -> 128
            QualityLevel.MEDIUM -> 256
            QualityLevel.HIGH -> 512
        }
        val mip = quality != QualityLevel.LOW
        val genNormals = quality != QualityLevel.OFF && quality != QualityLevel.LOW

        registerPair(TextureKind.FLOOR, createFloorSector07(size), mip, genNormals, strength = 2.6f)
        registerPair(TextureKind.FLOOR_URBAN, createFloorUrban(size), mip, genNormals, strength = 2.9f)
        registerPair(TextureKind.FLOOR_FROST, createFloorFrost(size), mip, genNormals, strength = 2.2f)
        registerPair(TextureKind.FLOOR_DESERT, createFloorDesert(size), mip, genNormals, strength = 2.4f)
        registerPair(TextureKind.METAL_PANEL, createMetalPanelBitmap(size), mip, genNormals, strength = 3.2f)
        registerPair(TextureKind.HAZARD_CRATE, createHazardCrateBitmap(size), mip, genNormals, strength = 3.0f)
        registerPair(TextureKind.WALL_CONCRETE, createWallConcreteBitmap(size), mip, genNormals, strength = 3.4f)
    }

    private fun registerPair(kind: TextureKind, albedo: Bitmap, mip: Boolean, genNormal: Boolean, strength: Float) {
        if (genNormal) {
            val normalBmp = buildSobelNormalMap(albedo, strength)
            normalIds[kind] = uploadBitmap(normalBmp, mip, isLinear = true)
        }
        texIds[kind] = uploadBitmap(albedo, mip, isLinear = false)
    }

    fun get(kind: TextureKind): Int = texIds[kind] ?: 0
    fun getNormal(kind: TextureKind): Int = normalIds[kind] ?: 0

    fun release() {
        if (texIds.isNotEmpty()) {
            val arr = texIds.values.toIntArray()
            GLES20.glDeleteTextures(arr.size, arr, 0)
            texIds.clear()
        }
        if (normalIds.isNotEmpty()) {
            val arr = normalIds.values.toIntArray()
            GLES20.glDeleteTextures(arr.size, arr, 0)
            normalIds.clear()
        }
        currentQuality = null
    }

    private fun uploadBitmap(bmp: Bitmap, useMipmaps: Boolean, isLinear: Boolean): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(
            GLES20.GL_TEXTURE_2D,
            GLES20.GL_TEXTURE_MIN_FILTER,
            if (useMipmaps) GLES20.GL_LINEAR_MIPMAP_LINEAR else GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        if (useMipmaps) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        bmp.recycle()
        return ids[0]
    }

    // Tile-wrapping Sobel normal map derived from luminance height field
    private fun buildSobelNormalMap(src: Bitmap, strength: Float): Bitmap {
        val w = src.width
        val h = src.height
        val srcPx = IntArray(w * h)
        src.getPixels(srcPx, 0, w, 0, 0, w, h)
        val height = FloatArray(w * h)
        for (i in srcPx.indices) {
            val c = srcPx[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            height[i] = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
        }
        val outPx = IntArray(w * h)
        fun sample(x: Int, y: Int): Float {
            val wx = ((x % w) + w) % w
            val wy = ((y % h) + h) % h
            return height[wy * w + wx]
        }
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val tl = sample(x - 1, y - 1); val t = sample(x, y - 1); val tr = sample(x + 1, y - 1)
                val l = sample(x - 1, y);                               val r = sample(x + 1, y)
                val bl = sample(x - 1, y + 1); val b = sample(x, y + 1); val br = sample(x + 1, y + 1)

                val dX = (tr + 2f * r + br) - (tl + 2f * l + bl)
                val dY = (bl + 2f * b + br) - (tl + 2f * t + tr)
                var nx = -dX * strength
                var ny = -dY * strength
                var nz = 1.0f
                val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
                nx *= invLen; ny *= invLen; nz *= invLen
                val cr = ((nx * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val cg = ((ny * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                val cb = ((nz * 0.5f + 0.5f) * 255f).toInt().coerceIn(0, 255)
                outPx[row + x] = (0xFF shl 24) or (cr shl 16) or (cg shl 8) or cb
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    // Alpha encodes roughness (lower alpha = glossier metal/wet spot, higher = rougher concrete)
    private fun createFloorSector07(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(185, 192, 200, 212))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = Random(42)
        for (i in 0 until (1250 * sc).toInt()) {
            val v = 152 + r.nextInt(78)
            p.color = Color.argb(95, v, v + 2, v + 7)
            val rx = r.nextFloat() * size; val ry = r.nextFloat() * size
            c.drawRect(rx, ry, rx + (4f + r.nextFloat() * 9f) * sc, ry + (3f + r.nextFloat() * 6f) * sc, p)
        }
        // Glossy coolant/rain puddles (very low alpha triggers Unreal wet-floor clearcoat!)
        p.color = Color.argb(46, 118, 146, 174)
        c.drawOval(34f * sc, 52f * sc, 124f * sc, 116f * sc, p)
        c.drawOval(162f * sc, 24f * sc, 232f * sc, 82f * sc, p)
        p.color = Color.argb(66, 142, 168, 194)
        c.drawOval(48f * sc, 62f * sc, 108f * sc, 104f * sc, p)
        // Recessed expansion joints with dark shadow trough + crisp highlight lip
        p.color = Color.argb(235, 76, 86, 98)
        p.strokeWidth = 6f * sc
        p.style = Paint.Style.STROKE
        c.drawRect(2f * sc, 2f * sc, size - 2f * sc, size - 2f * sc, p)
        c.drawLine(size / 2f, 0f, size / 2f, size.toFloat(), p)
        c.drawLine(0f, size / 2f, size.toFloat(), size / 2f, p)
        p.color = Color.argb(120, 238, 244, 252)
        p.strokeWidth = 2.2f * sc
        c.drawLine(size / 2f + 4.5f * sc, 0f, size / 2f + 4.5f * sc, size.toFloat(), p)
        c.drawLine(0f, size / 2f + 4.5f * sc, size.toFloat(), size / 2f + 4.5f * sc, p)
        // Corner rivets & heavy drainage grating
        p.style = Paint.Style.FILL
        p.color = Color.argb(135, 118, 128, 142)
        val offs = floatArrayOf(12f * sc, size / 2f - 12f * sc, size / 2f + 12f * sc, size - 12f * sc)
        for (x in offs) for (y in offs) {
            c.drawCircle(x, y, 3.4f * sc, p)
            p.color = Color.argb(150, 224, 232, 244)
            c.drawCircle(x - 0.8f * sc, y - 0.8f * sc, 1.4f * sc, p)
            p.color = Color.argb(135, 118, 128, 142)
        }
        p.color = Color.argb(225, 62, 68, 78)
        for (i in 0 until 5) {
            c.drawRect((146f + i * 16f) * sc, 150f * sc, (155f + i * 16f) * sc, 226f * sc, p)
            p.color = Color.argb(155, 194, 204, 218)
            c.drawRect((155f + i * 16f) * sc, 150f * sc, (158f + i * 16f) * sc, 226f * sc, p)
            p.color = Color.argb(225, 62, 68, 78)
        }
        // Tactical orange deck marking
        p.color = Color.argb(175, 255, 134, 30)
        c.drawRect(18f * sc, size - 14f * sc, 82f * sc, size - 6f * sc, p)
        return bmp
    }

    private fun createFloorUrban(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(222, 174, 178, 170))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = Random(13)
        for (i in 0 until (1500 * sc).toInt()) {
            val v = 128 + r.nextInt(86)
            p.color = Color.argb(115, v, v + 3, v - 5)
            val rx = r.nextFloat() * size; val ry = r.nextFloat() * size
            c.drawRect(rx, ry, rx + 5f * sc, ry + 5f * sc, p)
        }
        // Rain puddle on cracked asphalt for realistic wet street reflections
        p.color = Color.argb(52, 128, 138, 144)
        c.drawOval(132f * sc, 40f * sc, 222f * sc, 108f * sc, p)
        // Overgrown moss veins in deep cracks
        p.color = Color.argb(185, 102, 140, 76)
        p.strokeWidth = 6f * sc
        p.style = Paint.Style.STROKE
        c.drawLine(0f, 92f * sc, size.toFloat(), 118f * sc, p)
        c.drawLine(82f * sc, 0f, 108f * sc, size.toFloat(), p)
        p.color = Color.argb(230, 62, 66, 58)
        p.strokeWidth = 3f * sc
        c.drawRect(3f * sc, 3f * sc, size - 3f * sc, size - 3f * sc, p)
        // Faded road lane stripes
        p.style = Paint.Style.FILL
        p.color = Color.argb(190, 218, 200, 126)
        c.drawRect(114f * sc, 24f * sc, 134f * sc, 94f * sc, p)
        c.drawRect(114f * sc, 152f * sc, 134f * sc, 224f * sc, p)
        return bmp
    }

    private fun createFloorFrost(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(115, 204, 224, 244))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = Random(88)
        // Mirror-glossy ice patches (very low alpha)
        for (i in 0 until (32 * sc).toInt()) {
            p.color = Color.argb(48, 232, 246, 255)
            val rx = r.nextFloat() * size; val ry = r.nextFloat() * size
            c.drawOval(rx, ry, rx + 58f * sc, ry + 36f * sc, p)
        }
        p.color = Color.argb(200, 114, 146, 178)
        p.strokeWidth = 5f * sc
        p.style = Paint.Style.STROKE
        c.drawRect(2f * sc, 2f * sc, size - 2f * sc, size - 2f * sc, p)
        c.drawLine(0f, size / 2f, size.toFloat(), size / 2f, p)
        c.drawLine(size / 2f, 0f, size / 2f, size.toFloat(), p)
        // Deep crystalline fractures
        p.color = Color.argb(200, 255, 255, 255)
        p.strokeWidth = 2.4f * sc
        c.drawLine(24f * sc, 18f * sc, 96f * sc, 114f * sc, p)
        c.drawLine(96f * sc, 114f * sc, 168f * sc, 88f * sc, p)
        c.drawLine(168f * sc, 88f * sc, 228f * sc, 146f * sc, p)
        return bmp
    }

    private fun createFloorDesert(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(232, 212, 176, 130))
        val p = Paint()
        val r = Random(51)
        // Pronounced wind-blown sand dunes/ripples for crisp normal relief
        for (y in 0 until size step (8 * sc).toInt().coerceAtLeast(3)) {
            val shade = 180 + (sin(y * 0.16f) * 34f).toInt()
            p.color = Color.argb(140, shade, (shade * 0.83f).toInt(), (shade * 0.60f).toInt())
            c.drawRect(0f, y.toFloat(), size.toFloat(), y + 5f * sc, p)
        }
        for (i in 0 until (1200 * sc).toInt()) {
            p.color = Color.argb(105, 160, 120, 78)
            val rx = r.nextFloat() * size; val ry = r.nextFloat() * size
            c.drawRect(rx, ry, rx + 3f * sc, ry + 3f * sc, p)
        }
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f * sc
        p.color = Color.argb(200, 112, 82, 54)
        c.drawRect(4f * sc, 4f * sc, size - 4f * sc, size - 4f * sc, p)
        return bmp
    }

    private fun createMetalPanelBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(98, 206, 214, 226))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = Random(7)
        // Fine brushed steel grain
        for (y in 0 until size step 2) {
            val v = 176 + r.nextInt(58)
            p.color = Color.argb(82, v, v + 3, v + 6)
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
        }
        // Subtle vertical oil/rust wear streak
        p.color = Color.argb(165, 124, 98, 76)
        c.drawRect(size * 0.22f, size * 0.58f, size * 0.27f, size.toFloat(), p)
        c.drawRect(size * 0.72f, size * 0.64f, size * 0.76f, size.toFloat(), p)
        // Deep recessed seam & sharp chamfer highlight
        p.style = Paint.Style.STROKE
        p.strokeWidth = 9f * sc
        p.color = Color.argb(225, 76, 86, 102)
        c.drawRect(4f * sc, 4f * sc, size - 4f * sc, size - 4f * sc, p)
        p.strokeWidth = 3.5f * sc
        p.color = Color.argb(135, 246, 250, 255)
        c.drawRect(16f * sc, 16f * sc, size - 16f * sc, size - 16f * sc, p)
        // Cross armor seam
        p.strokeWidth = 4f * sc
        p.color = Color.argb(200, 82, 92, 108)
        c.drawLine(size * 0.5f, 16f * sc, size * 0.5f, 62f * sc, p)
        // Ventilation louvers with bright bottom bevel
        p.style = Paint.Style.FILL
        for (i in 0 until 5) {
            val y = (72f + i * 22f) * sc
            p.color = Color.argb(225, 58, 66, 78)
            c.drawRect(44f * sc, y, size - 44f * sc, y + 9f * sc, p)
            p.color = Color.argb(115, 206, 218, 232)
            c.drawRect(44f * sc, y + 9f * sc, size - 44f * sc, y + 13f * sc, p)
        }
        // Corner hex bolts
        val bOff = 24f * sc
        for (bx in floatArrayOf(bOff, size - bOff)) for (by in floatArrayOf(bOff, size - bOff)) {
            p.color = Color.argb(170, 96, 104, 118)
            c.drawCircle(bx, by, 5.5f * sc, p)
            p.color = Color.argb(145, 224, 232, 244)
            c.drawCircle(bx - 1.1f * sc, by - 1.1f * sc, 2.2f * sc, p)
        }
        // Bottom weathered grime band
        p.color = Color.argb(210, 74, 68, 62)
        c.drawRect(0f, size - 18f * sc, size.toFloat(), size.toFloat(), p)
        return bmp
    }

    private fun createHazardCrateBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(165, 236, 194, 98))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.argb(225, 34, 38, 46)
        p.strokeWidth = 18f * sc
        for (i in -size until size * 2 step (44 * sc).toInt().coerceAtLeast(10)) {
            c.drawLine(i.toFloat(), 0f, i + 40f * sc, 48f * sc, p)
            c.drawLine(i.toFloat(), size - 48f * sc, i + 40f * sc, size.toFloat(), p)
        }
        p.style = Paint.Style.FILL
        p.color = Color.argb(172, 186, 148, 68)
        c.drawRect(0f, 48f * sc, size.toFloat(), size - 48f * sc, p)
        // Metallic chipped scratches catching crisp specular glint
        p.color = Color.argb(86, 246, 246, 242)
        p.strokeWidth = 2.6f * sc
        c.drawLine(34f * sc, 94f * sc, 122f * sc, 108f * sc, p)
        c.drawLine(146f * sc, 152f * sc, 214f * sc, 134f * sc, p)
        // Armored frame
        p.color = Color.argb(215, 42, 46, 54)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 11f * sc
        c.drawRect(6f * sc, 6f * sc, size - 6f * sc, size - 6f * sc, p)
        c.drawRect(26f * sc, 64f * sc, size - 26f * sc, size - 64f * sc, p)
        // Raised ribs inside crate panel
        p.color = Color.argb(165, 224, 188, 104)
        p.strokeWidth = 4f * sc
        c.drawLine(40f * sc, 88f * sc, size - 40f * sc, 88f * sc, p)
        c.drawLine(40f * sc, size - 88f * sc, size - 40f * sc, size - 88f * sc, p)
        return bmp
    }

    private fun createWallConcreteBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val sc = size / 256f
        c.drawColor(Color.argb(228, 188, 194, 204))
        val p = Paint()
        val r = Random(99)
        for (i in 0 until (1200 * sc).toInt()) {
            val v = 132 + r.nextInt(88)
            p.color = Color.argb(110, v, v + 2, v + 4)
            val rx = r.nextFloat() * size; val ry = r.nextFloat() * size
            c.drawRect(rx, ry, rx + 7f * sc, ry + 4f * sc, p)
        }
        p.style = Paint.Style.FILL
        val step = (64 * sc).toInt().coerceAtLeast(16)
        for (x in 0 until size step step) {
            p.color = Color.argb(225, 86, 94, 108)
            c.drawRect(x.toFloat(), 0f, x + 9f * sc, size.toFloat(), p)
            p.color = Color.argb(150, 232, 238, 246)
            c.drawRect(x + 9f * sc, 0f, x + 13f * sc, size.toFloat(), p)
        }
        p.color = Color.argb(235, 76, 84, 98)
        c.drawRect(0f, size / 2f - 6f * sc, size.toFloat(), size / 2f + 6f * sc, p)
        p.color = Color.argb(150, 220, 228, 240)
        c.drawRect(0f, size / 2f + 6f * sc, size.toFloat(), size / 2f + 10f * sc, p)
        // Lower damp concrete grime gradient
        p.color = Color.argb(242, 72, 74, 80)
        c.drawRect(0f, size - 28f * sc, size.toFloat(), size.toFloat(), p)
        return bmp
    }
}
