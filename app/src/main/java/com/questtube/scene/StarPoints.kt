package com.questtube.scene

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Stars drawn as points of light, not as part of the sky's picture (`planning/07-environments.md`, section 0).
 * A 4096-wide picture has about 11 pixels to a degree and the headset shows about twice that, so a star in
 * the picture is a soft blob. Here each star is a small square facing the viewer, and the shader
 * `questtube_stars` draws a round point in it at whatever sharpness the display has.
 *
 * No SDK or Android types: the star file and the geometry are checked by tests on the PC.
 *
 * The file (`tools/environments/make_stars.py` writes it), little-endian:
 * `QTS1`, a count, then for each star seven 32-bit floats: its direction (x right, y up, z front, length 1),
 * its colour at its brightest (red, green, blue, 0..1, not gamma-coded), and its size (0 = an ordinary star,
 * 1 = the largest, with a glow round it).
 */
object StarPoints {
    private const val MAGIC = 0x31535451 // "QTS1"
    const val FLOATS_PER_STAR = 7
    /** More than any sky needs; a file claiming more is not one of ours. */
    const val MOST_STARS = 200_000

    /**
     * Half the width of an ordinary star's square, in degrees, and how much the largest grows:
     * half-width = [BASE_HALF_DEGREES] × (1 + [GROWTH] × size). `questtube_stars.frag` has the same two
     * numbers: it works out how sharp the point is inside the square from the size alone.
     */
    const val BASE_HALF_DEGREES = 0.126f
    const val GROWTH = 5f

    /** Stars to one mesh: four corners each, kept under 65,536 in case a mesh's corners are counted in 16 bits. */
    const val PER_MESH = 16_000

    /** The stars in [bytes] as [FLOATS_PER_STAR] numbers each, or null if it is not a star file. */
    fun parse(bytes: ByteArray): FloatArray? {
        if (bytes.size < 8) return null
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buffer.int != MAGIC) return null
        val count = buffer.int
        if (count < 0 || count > MOST_STARS || bytes.size != 8 + count * FLOATS_PER_STAR * 4) return null
        val stars = FloatArray(count * FLOATS_PER_STAR)
        buffer.asFloatBuffer().get(stars)
        return if (stars.all { it.isFinite() }) stars else null
    }

    /** One mesh's worth: what `TriangleMesh.updateGeometry` and `updatePrimitives` take. */
    class Quads(val vertices: FloatArray, val normals: FloatArray, val uvs: FloatArray, val colours: IntArray, val indices: IntArray) {
        val stars: Int get() = colours.size / 4
    }

    /** All of [stars] as meshes of at most [perMesh] stars, on a sphere of [radius] about the origin. */
    fun meshes(stars: FloatArray, radius: Float, perMesh: Int = PER_MESH): List<Quads> {
        val count = stars.size / FLOATS_PER_STAR
        return (0 until count step perMesh).map { quads(stars, it, minOf(count, it + perMesh), radius) }
    }

    /**
     * Stars [from] until [to] as squares that face the origin. Each corner carries:
     * - its place in the square, -1..1 each way, as the texture coordinate;
     * - the star's colour, gamma-coded (square root) so faint stars keep their steps in 8 bits, with the
     *   star's size where the opacity would be. Packed as Android packs a colour: alpha, red, green, blue.
     */
    fun quads(stars: FloatArray, from: Int, to: Int, radius: Float): Quads {
        val n = to - from
        val vertices = FloatArray(n * 12)
        val normals = FloatArray(n * 12)
        val uvs = FloatArray(n * 8)
        val colours = IntArray(n * 4)
        val indices = IntArray(n * 6)
        for (k in 0 until n) {
            val s = (from + k) * FLOATS_PER_STAR
            var dx = stars[s]; var dy = stars[s + 1]; var dz = stars[s + 2]
            val length = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-6f)
            dx /= length; dy /= length; dz /= length
            val size = stars[s + 6].coerceIn(0f, 1f)
            val half = tan(halfDegrees(size) * PI / 180.0).toFloat()

            // Two directions across the sky at this star, at right angles to it and to each other:
            // sideways (level), and up the sky. Straight overhead any level direction will do.
            var ax: Float; var ay: Float; var az: Float
            if (abs(dy) > 0.999f) { ax = 1f; ay = 0f; az = 0f } else {
                // up × d
                ax = dz; ay = 0f; az = -dx
                val l = sqrt(ax * ax + az * az)
                ax /= l; az /= l
            }
            // d × a
            val bx = dy * az - dz * ay
            val by = dz * ax - dx * az
            val bz = dx * ay - dy * ax

            val colour = colour(stars[s + 3], stars[s + 4], stars[s + 5], size)
            for (c in 0 until 4) {
                val u = if (c == 0 || c == 3) -1f else 1f
                val v = if (c < 2) -1f else 1f
                val i = k * 4 + c
                vertices[i * 3] = (dx + half * (u * ax + v * bx)) * radius
                vertices[i * 3 + 1] = (dy + half * (u * ay + v * by)) * radius
                vertices[i * 3 + 2] = (dz + half * (u * az + v * bz)) * radius
                normals[i * 3] = -dx; normals[i * 3 + 1] = -dy; normals[i * 3 + 2] = -dz
                uvs[i * 2] = u; uvs[i * 2 + 1] = v
                colours[i] = colour
            }
            val v0 = k * 4
            indices[k * 6] = v0; indices[k * 6 + 1] = v0 + 1; indices[k * 6 + 2] = v0 + 2
            indices[k * 6 + 3] = v0; indices[k * 6 + 4] = v0 + 2; indices[k * 6 + 5] = v0 + 3
        }
        return Quads(vertices, normals, uvs, colours, indices)
    }

    /** Half the width of a star's square, in degrees. */
    fun halfDegrees(size: Float): Float = BASE_HALF_DEGREES * (1f + GROWTH * size.coerceIn(0f, 1f))

    /** Alpha = size, then red, green, blue as the square root of the light. */
    fun colour(red: Float, green: Float, blue: Float, size: Float): Int {
        fun code(light: Float) = (sqrt(light.coerceIn(0f, 1f)) * 255f).roundToInt()
        return ((size.coerceIn(0f, 1f) * 255f).roundToInt() shl 24) or (code(red) shl 16) or (code(green) shl 8) or code(blue)
    }
}
