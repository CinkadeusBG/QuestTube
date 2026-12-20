package com.questtube.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Phase 9 (`planning/07-environments.md`): which environments there are, and how the sky changes between them. */
class EnvironmentCatalogTest {
    private val eps = 1e-4f

    // ---- The catalogue ----

    @Test fun theVoidIsFirstAndHasNoPicture() {
        assertEquals(EnvironmentCatalog.VOID, EnvironmentCatalog.all.first().id)
        assertNull(EnvironmentCatalog.void.asset)
    }

    @Test fun idsAreUnique() {
        val ids = EnvironmentCatalog.all.map { it.id }
        assertEquals(ids, ids.distinct())
    }

    @Test fun everyBackdropHasAPictureAndASaneLook() {
        for (e in EnvironmentCatalog.all.filter { it.id != EnvironmentCatalog.VOID }) {
            assertNotNull("${e.id} has a picture", e.asset)
            assertTrue("${e.id} brightness", e.brightness > 0f && e.brightness <= 1.5f)
            assertTrue("${e.id} horizon runs upward", e.horizonFrom < e.horizonTo)
            assertTrue("${e.id} has a name", e.name.isNotBlank())
        }
    }

    /** A picture named in the catalogue is in the build: release pictures in main, test pictures in debug. */
    @Test fun everyPictureIsInTheApp() {
        for (e in EnvironmentCatalog.all) {
            val asset = e.asset ?: continue
            val dir = if (e.debugOnly) "debug" else "main"
            val file = listOf(File("src/$dir/assets/$asset"), File("app/src/$dir/assets/$asset")).firstOrNull { it.exists() }
            assertNotNull("${e.id}: $asset is missing from src/$dir/assets", file)
        }
    }

    @Test fun anUnknownOrMissingIdIsTheVoid() {
        assertEquals(EnvironmentCatalog.VOID, EnvironmentCatalog.byId(null).id)
        assertEquals(EnvironmentCatalog.VOID, EnvironmentCatalog.byId("a-sky-we-removed").id)
        assertEquals("stars", EnvironmentCatalog.byId("stars").id)
    }

    @Test fun aReleaseBuildDoesNotOfferTestPictures() {
        assertTrue(EnvironmentCatalog.offered(debug = false).none { it.debugOnly })
        assertEquals(EnvironmentCatalog.VOID, EnvironmentCatalog.byId("test", debug = false).id)
        assertEquals("test", EnvironmentCatalog.byId("test", debug = true).id)
    }

    @Test fun nextGoesRoundEveryRealEnvironmentAndBackToTheVoid() {
        val real = EnvironmentCatalog.all.filter { !it.debugOnly }.map { it.id }
        var id = EnvironmentCatalog.VOID
        val seen = mutableListOf(id)
        repeat(real.size - 1) { id = EnvironmentCatalog.next(id).id; seen += id }
        assertEquals(real, seen)
        assertEquals(EnvironmentCatalog.VOID, EnvironmentCatalog.next(id).id)
    }

    @Test fun nextFromATestPictureOrAnUnknownIdStartsTheRoundAgain() {
        // An unknown id reads as the void, so the next one is the first backdrop.
        assertEquals(EnvironmentCatalog.next(EnvironmentCatalog.VOID).id, EnvironmentCatalog.next("gone").id)
        assertFalse(EnvironmentCatalog.next("test").debugOnly)
    }

    // ---- The fade ----

    private val stars = EnvironmentCatalog.byId("stars")

    /** Steps [f] in 10 ms frames until it asks for a picture or [ms] have gone by. */
    private fun run(f: EnvironmentFader, ms: Int, playing: Boolean = false): String? {
        repeat(ms / 10) { f.step(10f, playing)?.let { return it } }
        return null
    }

    @Test fun theVoidShowsNothingAndAsksForNothing() {
        val f = EnvironmentFader()
        assertNull(run(f, 1000))
        assertFalse(f.visible)
        assertEquals(0f, f.brightness(EnvironmentCatalog.void, 0.5f), eps)
    }

    @Test fun fromTheVoidTheNewSkyIsAskedForAtOnceAndRisesFromBlack() {
        val f = EnvironmentFader()
        f.want("stars")
        assertEquals("stars", f.step(10f, false))
        assertFalse("nothing shows until the picture is in", f.visible)
        f.swapped("stars")
        assertTrue(f.visible)
        assertEquals(0f, f.brightness(stars, 0f), eps)
        assertNull(run(f, 120))
        val half = f.brightness(stars, 0f)
        assertTrue("part way up: $half", half > 0.05f && half < 0.95f)
        assertNull(run(f, 200))
        assertEquals(stars.brightness, f.brightness(stars, 0f), eps)
    }

    @Test fun aSwitchFadesTheOldSkyOutBeforeAskingForTheNew() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        f.want("test")
        assertNull("still fading out", f.step(10f, false))
        assertEquals("stars", f.shown)
        assertTrue(f.brightness(stars, 0f) < stars.brightness)
        assertEquals("test", run(f, 400))
        assertEquals(0f, f.level, eps)
    }

    @Test fun whileThePictureLoadsTheSkyStaysBlackAndKeepsAsking() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        f.want("test")
        assertEquals("test", run(f, 400))
        repeat(50) { assertEquals("test", f.step(10f, false)) }
        assertEquals(0f, f.brightness(stars, 0f), eps)
    }

    @Test fun changingYourMindMidFadeAsksForTheLastChoiceOnly() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        f.want("test")
        f.step(10f, false)
        f.want(EnvironmentCatalog.VOID)
        assertEquals(EnvironmentCatalog.VOID, run(f, 400))
        f.swapped(EnvironmentCatalog.VOID)
        assertFalse(f.visible)
        assertNull(run(f, 400))
    }

    @Test fun goingBackToTheSkyStillShowingFadesItUpAgainWithoutALoad() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        f.want("test")
        f.step(10f, false)
        f.want("stars")
        assertNull(run(f, 400))
        assertEquals(stars.brightness, f.brightness(stars, 0f), eps)
    }

    @Test fun aPlayingVideoDimsTheSkyByTheSettingAndItComesBackAfter() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        run(f, 1000, playing = true)
        assertEquals(stars.brightness * 0.4f, f.brightness(stars, 0.6f), eps)
        assertEquals("dim 0 leaves it alone", stars.brightness, f.brightness(stars, 0f), eps)
        assertEquals("dim 1 turns it off", 0f, f.brightness(stars, 1f), eps)
        run(f, 1000, playing = false)
        assertEquals(stars.brightness, f.brightness(stars, 0.6f), eps)
    }

    @Test fun theDimmingEasesInAndDoesNotJump() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars"); run(f, 400)
        f.step(10f, true)
        assertTrue(f.brightness(stars, 0.6f) > stars.brightness * 0.95f)
    }

    @Test fun aLongFrameDoesNotFinishAFadeInOneStep() {
        val f = EnvironmentFader()
        f.want("stars"); f.step(10f, false); f.swapped("stars")
        f.step(5000f, false)
        assertTrue("one long frame is one short step: ${f.level}", f.level < 0.5f)
    }
}
