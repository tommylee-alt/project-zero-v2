package com.example.game.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class Mesh(
    val vertices: FloatBuffer,
    val normals: FloatBuffer,
    val uvs: FloatBuffer,
    val vertexCount: Int,
)

object MeshBuilder {
    private fun toBuffer(arr: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(arr.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(arr)
            position(0)
        }

    fun createUnitBox(): Mesh {
        val v = floatArrayOf(
            -0.5f,-0.5f, 0.5f,  0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f,
            -0.5f,-0.5f, 0.5f,  0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
             0.5f,-0.5f,-0.5f, -0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
             0.5f,-0.5f,-0.5f, -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
            -0.5f,-0.5f,-0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f,-0.5f,
             0.5f,-0.5f, 0.5f,  0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
             0.5f,-0.5f, 0.5f,  0.5f, 0.5f,-0.5f,  0.5f, 0.5f, 0.5f,
            -0.5f, 0.5f, 0.5f,  0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f,
            -0.5f, 0.5f, 0.5f,  0.5f, 0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
            -0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
        )
        val n = floatArrayOf(
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
            0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
            -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f, -1f,0f,0f,
            1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f,
        )
        val uvFace = floatArrayOf(0f,1f, 1f,1f, 1f,0f, 0f,1f, 1f,0f, 0f,0f)
        val uv = FloatArray(uvFace.size * 6)
        for (i in 0 until 6) System.arraycopy(uvFace, 0, uv, i * uvFace.size, uvFace.size)
        return Mesh(toBuffer(v), toBuffer(n), toBuffer(uv), 36)
    }

    // Sloped wedge for angled armor plates, vehicle noses, sloped roofs, and gun shrouds
    fun createWedge(): Mesh {
        val inv = 1f / sqrt(2f)
        val v = floatArrayOf(
            // Back (-Z)
            -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
            -0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f, -0.5f, 0.5f,-0.5f,
            // Bottom (-Y)
            -0.5f,-0.5f,-0.5f,  0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
            -0.5f,-0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
            // Slope (+Y/+Z)
            -0.5f, 0.5f,-0.5f,  0.5f, 0.5f,-0.5f,  0.5f,-0.5f, 0.5f,
            -0.5f, 0.5f,-0.5f,  0.5f,-0.5f, 0.5f, -0.5f,-0.5f, 0.5f,
            // Left (-X)
            -0.5f,-0.5f,-0.5f, -0.5f,-0.5f, 0.5f, -0.5f, 0.5f,-0.5f,
            // Right (+X)
             0.5f,-0.5f, 0.5f,  0.5f,-0.5f,-0.5f,  0.5f, 0.5f,-0.5f,
        )
        val n = floatArrayOf(
            0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f, 0f,0f,-1f,
            0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f, 0f,-1f,0f,
            0f,inv,inv, 0f,inv,inv, 0f,inv,inv, 0f,inv,inv, 0f,inv,inv, 0f,inv,inv,
            -1f,0f,0f, -1f,0f,0f, -1f,0f,0f,
            1f,0f,0f, 1f,0f,0f, 1f,0f,0f,
        )
        val uv = FloatArray(24 * 2) { 0.5f }
        return Mesh(toBuffer(v), toBuffer(n), toBuffer(uv), 24)
    }

    fun createGroundPlane(size: Float): Mesh {
        val h = size * 0.5f
        val v = floatArrayOf(
            -h, 0f, -h,  -h, 0f, h,  h, 0f, h,
            -h, 0f, -h,   h, 0f, h,  h, 0f, -h,
        )
        val n = floatArrayOf(
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
        )
        val uv = floatArrayOf(
            0f,0f, 0f,1f, 1f,1f,
            0f,0f, 1f,1f, 1f,0f,
        )
        return Mesh(toBuffer(v), toBuffer(n), toBuffer(uv), 6)
    }

    fun createCylinder(segments: Int = 16): Mesh {
        val pos = mutableListOf<Float>()
        val norm = mutableListOf<Float>()
        val uv = mutableListOf<Float>()
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * 2f * PI.toFloat()
            val a1 = ((i + 1).toFloat() / segments) * 2f * PI.toFloat()
            val x0 = cos(a0) * 0.5f; val z0 = sin(a0) * 0.5f
            val x1 = cos(a1) * 0.5f; val z1 = sin(a1) * 0.5f
            val nx0 = cos(a0); val nz0 = sin(a0)
            val nx1 = cos(a1); val nz1 = sin(a1)
            pos += listOf(x0, -0.5f, z0, x1, -0.5f, z1, x1, 0.5f, z1)
            pos += listOf(x0, -0.5f, z0, x1, 0.5f, z1, x0, 0.5f, z0)
            norm += listOf(nx0, 0f, nz0, nx1, 0f, nz1, nx1, 0f, nz1)
            norm += listOf(nx0, 0f, nz0, nx1, 0f, nz1, nx0, 0f, nz0)
            val u0 = i.toFloat() / segments; val u1 = (i + 1).toFloat() / segments
            uv += listOf(u0, 1f, u1, 1f, u1, 0f, u0, 1f, u1, 0f, u0, 0f)
            pos += listOf(0f, 0.5f, 0f, x1, 0.5f, z1, x0, 0.5f, z0)
            norm += listOf(0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f)
            uv += listOf(0.5f, 0.5f, 0.5f + x1, 0.5f + z1, 0.5f + x0, 0.5f + z0)
            pos += listOf(0f, -0.5f, 0f, x0, -0.5f, z0, x1, -0.5f, z1)
            norm += listOf(0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f)
            uv += listOf(0.5f, 0.5f, 0.5f + x0, 0.5f + z0, 0.5f + x1, 0.5f + z1)
        }
        return Mesh(toBuffer(pos.toFloatArray()), toBuffer(norm.toFloatArray()), toBuffer(uv.toFloatArray()), pos.size / 3)
    }

    fun createSphere(stacks: Int = 10, slices: Int = 14): Mesh {
        val pos = mutableListOf<Float>()
        val norm = mutableListOf<Float>()
        val uv = mutableListOf<Float>()
        for (i in 0 until stacks) {
            val v0 = i.toFloat() / stacks
            val v1 = (i + 1).toFloat() / stacks
            val phi0 = v0 * PI.toFloat()
            val phi1 = v1 * PI.toFloat()
            for (j in 0 until slices) {
                val u0 = j.toFloat() / slices
                val u1 = (j + 1).toFloat() / slices
                val th0 = u0 * 2f * PI.toFloat()
                val th1 = u1 * 2f * PI.toFloat()
                fun pt(phi: Float, th: Float): Triple<Float, Float, Float> =
                    Triple(sin(phi) * cos(th), cos(phi), sin(phi) * sin(th))
                val p00 = pt(phi0, th0); val p10 = pt(phi1, th0)
                val p11 = pt(phi1, th1); val p01 = pt(phi0, th1)
                val pts = listOf(p00, p10, p11, p00, p11, p01)
                val uvs = listOf(u0 to v0, u0 to v1, u1 to v1, u0 to v0, u1 to v1, u1 to v0)
                for (k in pts.indices) {
                    val p = pts[k]
                    pos += listOf(p.first * 0.5f, p.second * 0.5f, p.third * 0.5f)
                    norm += listOf(p.first, p.second, p.third)
                    uv += listOf(uvs[k].first, uvs[k].second)
                }
            }
        }
        return Mesh(toBuffer(pos.toFloatArray()), toBuffer(norm.toFloatArray()), toBuffer(uv.toFloatArray()), pos.size / 3)
    }

    fun createTorusRing(segments: Int = 28, tubeRadius: Float = 0.085f): Mesh {
        val pos = mutableListOf<Float>()
        val norm = mutableListOf<Float>()
        val uv = mutableListOf<Float>()
        val tubeSegs = 8
        for (i in 0 until segments) {
            val a0 = i * 2f * PI.toFloat() / segments
            val a1 = (i + 1) * 2f * PI.toFloat() / segments
            for (j in 0 until tubeSegs) {
                val b0 = j * 2f * PI.toFloat() / tubeSegs
                val b1 = (j + 1) * 2f * PI.toFloat() / tubeSegs
                fun vert(a: Float, b: Float): Pair<Triple<Float, Float, Float>, Triple<Float, Float, Float>> {
                    val r = 0.5f + tubeRadius * cos(b)
                    val px = r * cos(a)
                    val py = r * sin(a)
                    val pz = tubeRadius * sin(b)
                    val nx = cos(b) * cos(a)
                    val ny = cos(b) * sin(a)
                    val nz = sin(b)
                    return Triple(px, py, pz) to Triple(nx, ny, nz)
                }
                val v00 = vert(a0, b0); val v10 = vert(a1, b0)
                val v11 = vert(a1, b1); val v01 = vert(a0, b1)
                for (q in listOf(v00, v10, v11, v00, v11, v01)) {
                    pos += listOf(q.first.first, q.first.second, q.first.third)
                    norm += listOf(q.second.first, q.second.second, q.second.third)
                    uv += listOf(0.5f, 0.5f)
                }
            }
        }
        return Mesh(toBuffer(pos.toFloatArray()), toBuffer(norm.toFloatArray()), toBuffer(uv.toFloatArray()), pos.size / 3)
    }

    // Flat XZ quad (0..1 UVs) for soft radial shadows, scorch decals, and volumetric rings
    fun createFlatQuad(): Mesh {
        val v = floatArrayOf(
            -0.5f, 0f, -0.5f,  -0.5f, 0f, 0.5f,  0.5f, 0f, 0.5f,
            -0.5f, 0f, -0.5f,   0.5f, 0f, 0.5f,  0.5f, 0f, -0.5f,
        )
        val n = floatArrayOf(
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
            0f,1f,0f, 0f,1f,0f, 0f,1f,0f,
        )
        val uv = floatArrayOf(
            0f,0f, 0f,1f, 1f,1f,
            0f,0f, 1f,1f, 1f,0f,
        )
        return Mesh(toBuffer(v), toBuffer(n), toBuffer(uv), 6)
    }

    // Vertical XY quad (0..1 UVs) for additive camera-facing glow halos, muzzle flares, and light shafts
    fun createBillboardQuad(): Mesh {
        val v = floatArrayOf(
            -0.5f,-0.5f, 0f,  0.5f,-0.5f, 0f,  0.5f, 0.5f, 0f,
            -0.5f,-0.5f, 0f,  0.5f, 0.5f, 0f, -0.5f, 0.5f, 0f,
        )
        val n = floatArrayOf(
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
            0f,0f,1f, 0f,0f,1f, 0f,0f,1f,
        )
        val uv = floatArrayOf(
            0f,0f, 1f,0f, 1f,1f,
            0f,0f, 1f,1f, 0f,1f,
        )
        return Mesh(toBuffer(v), toBuffer(n), toBuffer(uv), 6)
    }

    // Fullscreen clip-space triangle strip quad (-1..1 XY) for FBO post-processing
    fun createFullscreenQuadBuffer(): FloatBuffer = toBuffer(
        floatArrayOf(
            -1f, -1f,  1f, -1f,  -1f,  1f,
            -1f,  1f,  1f, -1f,   1f,  1f,
        )
    )
}
