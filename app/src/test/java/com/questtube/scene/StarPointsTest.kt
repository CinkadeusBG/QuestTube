package com.questtube.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tan

/** The stars drawn as points of light: reading the star file and turning it into squares that face the viewer. */
class StarPointsTest {
    private fun file(vararg stars: FloatArray, count: Int = stars.size, magic: String = "QTS1"): ByteArray {
        val b = ByteBuffer.allocate(8 + stars.size * 28).order(ByteOrder.LITTLE_ENDIAN)
        b.put(magic.toByteArray(Charsets.US_ASCII)).putInt(count)
        stars.forEach { s -> s.forEach { b.putFloat(it) } }
        return b.array()
    }

    private fun star(x: Float, y: Float, z: Float, r: Float = 1f, g: Float = 1f, b: Float = 1f, size: Float = 0f) = floatArrayOf(x, y, z, r, g, b, size)

    private fun shipped(dir: String, asset: String): ByteArray {
        val f = listOf(File("src/$dir/assets/$asset"), File("app/src/$dir/assets/$asset")).firstOrNull { it.exists() }
        assertNotNull("$asset is missing from src/$dir/assets", f)
        return f!!.readBytes()
    }

    // ---- The file ----

    @Test fun aStarFileIsReadBack() {
        val stars = StarPoints.parse(file(star(0f, 1f, 0f), star(0f, 0.6f, 0.8f, 0.5f, 0.25f, 0.125f, 0.75f)))
        assertNotNull(stars)
        assertEquals(14, stars!!.size)
        assertEquals(listOf(0f, 0.6f, 0.8f, 0.5f, 0.25f, 0.125f, 0.75f), stars.drop(7))
    }

    @Test fun anythingElseIsNotAStarFile() {
        assertNull("too short", StarPoints.parse(ByteArray(3)))
        assertNull("another kind of file", StarPoints.parse(file(star(0f, 1f, 0f), magic = "JFIF")))
        assertNull("a count that does not match its length", StarPoints.parse(file(star(0f, 1f, 0f), count = 2)))
        assertNull("a negative count", StarPoints.parse(file(count = -1)))
        assertNull("a number that is not one", StarPoints.parse(file(star(Float.NaN, 1f, 0f))))
        assertEquals("no stars is still a file", 0, StarPoints.parse(file())!!.size)
    }

    // ---- The squares ----

    @Test fun aStarIsASquareFacingTheViewerOfTheSizeTheShaderExpects() {
        val radius = 480f
        for (size in listOf(0f, 0.4f, 1f)) {
            val d = floatArrayOf(0.36f, 0.48f, 0.8f)
            val q = StarPoints.quads(StarPoints.parse(file(star(d[0], d[1], d[2], size = size)))!!, 0, 1, radius)
            assertEquals(1, q.stars)
            val c = (0 until 4).map { i -> FloatArray(3) { q.vertices[i * 3 + it] } }
            fun sub(a: FloatArray, b: FloatArray) = FloatArray(3) { a[it] - b[it] }
            fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]
            fun len(a: FloatArray) = sqrt(dot(a, a))

            // Centred on the star's direction.
            val centre = FloatArray(3) { k -> c.map { it[k] }.average().toFloat() }
            for (k in 0 until 3) assertEquals(d[k] * radius, centre[k], 1e-2f)

            // Square, its sides the width the shader assumes, and flat against the line of sight.
            val side = 2f * tan(StarPoints.BASE_HALF_DEGREES * (1f + StarPoints.GROWTH * size) * PI / 180.0).toFloat() * radius
            val a = sub(c[1], c[0])
            val b = sub(c[3], c[0])
            assertEquals(side, len(a), side * 1e-3f)
            assertEquals(side, len(b), side * 1e-3f)
            assertEquals(0f, dot(a, b) / (side * side), 1e-3f)
            assertEquals(0f, dot(a, d) / side, 1e-3f)
            assertEquals(0f, dot(b, d) / side, 1e-3f)
            // The first side runs level: no height in it.
            assertEquals(0f, a[1] / side, 1e-3f)

            // Corners say where they are in the square, and two triangles cover it.
            assertEquals(listOf(-1f, -1f, 1f, -1f, 1f, 1f, -1f, 1f), q.uvs.toList())
            assertEquals(listOf(0, 1, 2, 0, 2, 3), q.indices.toList())
        }
    }

    @Test fun aStarStraightOverheadIsStillASquare() {
        for (y in listOf(1f, -1f)) {
            val q = StarPoints.quads(StarPoints.parse(file(star(0f, y, 0f)))!!, 0, 1, 100f)
            assertTrue(q.vertices.all { it.isFinite() })
            val spread = (0 until 4).map { abs(q.vertices[it * 3]) + abs(q.vertices[it * 3 + 2]) }
            assertTrue("the corners are apart", spread.all { it > 0.1f })
        }
    }

    @Test fun colourAndSizeAreCarriedByEveryCorner() {
        // Light of 1, a quarter and none: the square root is kept, so 255, 128 and 0. Size a half: 128.
        val q = StarPoints.quads(StarPoints.parse(file(star(0f, 0f, 1f, 1f, 0.25f, 0f, 0.5f)))!!, 0, 1, 10f)
        val expected = (128 shl 24) or (255 shl 16) or (128 shl 8) or 0
        assertEquals(List(4) { expected }, q.colours.toList())
        // Out of range is held in range, not wrapped round.
        assertEquals((255 shl 24) or (255 shl 16), StarPoints.colour(2f, -1f, 0f, 3f))
    }

    @Test fun manyStarsAreSplitIntoMeshes() {
        val stars = StarPoints.parse(file(*Array(5) { star(0f, 0.6f, 0.8f) }))!!
        val meshes = StarPoints.meshes(stars, 10f, perMesh = 2)
        assertEquals(listOf(2, 2, 1), meshes.map { it.stars })
        for (m in meshes) {
            assertEquals(m.stars * 12, m.vertices.size)
            assertEquals(m.stars * 6, m.indices.size)
            assertTrue("a mesh's triangles use its own corners", m.indices.all { it in 0 until m.stars * 4 })
        }
        assertTrue("four corners a star stay under 65,536", StarPoints.PER_MESH * 4 < 65536)
    }

    // ---- The files the app ships ----

    @Test fun theStarsSkyHasStarsToDraw() {
        val stars = StarPoints.parse(shipped("main", "environments/stars.bin"))
        assertNotNull("stars.bin is not a star file", stars)
        val count = stars!!.size / StarPoints.FLOATS_PER_STAR
        assertTrue("a sky full, not a handful or a flood: $count", count in 10_000..60_000)
        var large = 0
        for (i in 0 until count) {
            val s = i * StarPoints.FLOATS_PER_STAR
            val length = sqrt(stars[s] * stars[s] + stars[s + 1] * stars[s + 1] + stars[s + 2] * stars[s + 2])
            assertEquals("star $i is a direction", 1f, length, 1e-3f)
            assertTrue("star $i is above the horizon", stars[s + 1] > 0f)
            for (k in 3..6) assertTrue("star $i, number $k is 0..1", stars[s + k] in 0f..1f)
            assertTrue("star $i can be seen", maxOf(stars[s + 3], stars[s + 4], stars[s + 5]) >= 0.05f)
            if (stars[s + 6] > 0.5f) large++
        }
        // Large stars are the few bright ones. A sky of them would be blobs again, and slow to fill.
        assertTrue("$large large stars of $count", large in 10..count / 20)
    }

    @Test fun theTestGridHasItsTestStars() {
        val stars = StarPoints.parse(shipped("debug", "environments/test_stars.bin"))
        assertNotNull(stars)
        assertTrue(stars!!.size / StarPoints.FLOATS_PER_STAR in 10..100)
    }

    @Test fun everyStarFileInTheCatalogueIsThere() {
        for (e in EnvironmentCatalog.all) {
            val asset = e.stars ?: continue
            assertNotNull("${e.id} has stars and so a picture", e.asset)
            assertNotNull("${e.id}: $asset", StarPoints.parse(shipped(if (e.debugOnly) "debug" else "main", asset)))
        }
    }
}
