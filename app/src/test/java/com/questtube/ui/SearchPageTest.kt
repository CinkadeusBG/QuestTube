package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.questtube.youtube.feeds.SearchFilters
import com.questtube.youtube.feeds.SearchFormat
import com.questtube.youtube.feeds.SearchSort
import com.questtube.youtube.feeds.SearchUploaded
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The search page as the app builds it, with the UI Set's real search bar.
 *
 * Issue #35, "Enter key does nothing": Enter must start the search whichever of the three ways a keyboard
 * can send it: a line break typed into the text, the Enter key itself, or the keyboard's action.
 * Issue #36: the filters under the bar.
 */
@RunWith(RobolectricTestRunner::class)
// Real text measuring, so "does every choice fit on the row" means what it would on the headset.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
// The screen page: 3.2 m by 1.8 m at the SDK's default 500 dp per metre.
@Config(sdk = [34], application = Application::class, qualifiers = "w1600dp-h900dp-land-mdpi")
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SearchPageTest {
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val text = mutableStateOf("")
    private var query by mutableStateOf("")
    private var filters by mutableStateOf(SearchFilters.NONE)
    private val submitted = mutableListOf<String>()
    private val suggestedFor = mutableListOf<String>()
    private lateinit var view: View

    private fun show() = compose.setContent {
        view = LocalView.current
        Box(Modifier.size(1600.dp, 900.dp)) {
            SearchPage(
                query = query,
                text = text,
                suggest = { suggestedFor += it; emptyList() },
                onSubmit = { submitted += it; query = it },
                filters = filters,
                onFilters = { filters = it },
            ) { filterBar ->
                // The grid puts the filters at its head, inside its own 40 dp margin.
                Column(Modifier.padding(40.dp)) { filterBar(); Text("RESULTS") }
            }
        }
    }

    private fun bar() = compose.onNode(hasSetTextAction())

    // ---- Issue #35 ----

    @Test fun enterTypedAsALineBreakStartsTheSearch() {
        show()
        bar().performClick()
        bar().performTextInput("vr waterfalls")
        assertEquals("typing alone searches nothing", emptyList<String>(), submitted)
        bar().performTextInput("\n")
        compose.waitForIdle()
        assertEquals(listOf("vr waterfalls"), submitted)
        assertEquals("the line break is not left in the bar", "vr waterfalls", text.value)
        compose.onNodeWithText("RESULTS").assertIsDisplayed()
    }

    @Test fun theEnterKeyStartsTheSearch() {
        show()
        bar().performClick()
        bar().performTextInput("vr waterfalls")
        bar().performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals(listOf("vr waterfalls"), submitted)
        assertEquals("vr waterfalls", text.value)
    }

    /**
     * Seen on the headset, 21 Dec 2026: Enter on a search already showing started nothing new, as it should,
     * but the key's release went to the first filter after the bar let go of the keyboard, and picked it.
     * The PC does not hand the focus on the way the headset does, so this passed before the fix too: it
     * guards the rule, and the headset check (STATUS, 21 Dec 2026) is what showed the fault and its end.
     */
    @Test fun theEnterKeyPressesNothingElse() {
        query = "vr waterfalls"
        text.value = "vr waterfalls"
        filters = SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180, SearchUploaded.YEAR)
        show()
        bar().performClick()
        bar().performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals("no filter was touched", SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180, SearchUploaded.YEAR), filters)
        assertEquals("vr waterfalls", text.value)
        // And once more, with whatever now has the focus.
        bar().performClick()
        bar().performKeyInput { pressKey(Key.Enter) }
        compose.waitForIdle()
        assertEquals(SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180, SearchUploaded.YEAR), filters)
    }

    @Test fun theKeyboardIsToldThisIsASearchFieldAndItsActionStartsTheSearch() {
        show()
        bar().performClick()
        bar().performTextInput("vr waterfalls")
        compose.waitForIdle()
        val info = EditorInfo()
        val connection = compose.runOnUiThread { view.onCreateInputConnection(info) }
        assertNotNull("the bar has the keyboard's attention", connection)
        assertEquals("Enter is a search action", EditorInfo.IME_ACTION_SEARCH, info.imeOptions and EditorInfo.IME_MASK_ACTION)
        assertEquals("and is not held back as a new line", 0, info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        assertEquals("one line", 0, info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        // Whatever action the keyboard sends for Enter, named or not.
        compose.runOnUiThread { connection!!.performEditorAction(EditorInfo.IME_ACTION_UNSPECIFIED) }
        compose.waitForIdle()
        assertEquals(listOf("vr waterfalls"), submitted)
    }

    @Test fun enterOnAnEmptyBarSearchesNothing() {
        show()
        bar().performClick()
        bar().performTextInput("\n")
        compose.waitForIdle()
        assertEquals(emptyList<String>(), submitted)
        assertEquals("", text.value)
    }

    @Test fun lineBreaksNeverReachTheQuery() {
        assertEquals("cats", SearchEntry.withoutLineBreaks("cats\n"))
        assertEquals("cats", SearchEntry.withoutLineBreaks("cats\r\n"))
        assertEquals("big cats", SearchEntry.withoutLineBreaks("big\ncats"))
        assertEquals("spaces kept ", SearchEntry.withoutLineBreaks("spaces kept "))
        assertTrue(SearchEntry.hasLineBreak("a\rb"))
    }

    // ---- Issue #36 ----

    private val choices: List<Enum<*>> = SearchSort.entries + SearchUploaded.entries + SearchFormat.entries

    @Test fun everyFilterChoiceIsOnThePageBeforeAndAfterASearch() {
        show()
        fun allFit(where: String) {
            for (c in choices) {
                val node = compose.onNodeWithTag(SearchFilterTags.of(c))
                node.assertIsDisplayed()
                val b = node.getUnclippedBoundsInRoot()
                assertTrue("$where: $c inside the page's margins (${b.left} to ${b.right})", b.left >= 40.dp && b.right <= 1560.dp)
                assertTrue("$where: $c is a full-size target", b.bottom - b.top >= Qt.MinTarget)
            }
        }
        allFit("before a search")
        query = "waterfall"
        compose.waitForIdle()
        allFit("over the results")
    }

    @Test fun noChoicesLabelIsCutShort() {
        show()
        // A label that did not fit would end in an ellipsis and no longer match its text.
        for (label in SearchSort.entries.map { it.label } + SearchUploaded.entries.map { it.label } + SearchFormat.entries.map { it.label }) {
            compose.onNodeWithText(label).assertIsDisplayed()
        }
        val widths = choices.associateWith { c -> compose.onNodeWithTag(SearchFilterTags.of(c)).getUnclippedBoundsInRoot().let { it.right - it.left } }
        // No row squeezes its buttons: each keeps at least the width every button starts from.
        for ((c, w) in widths) assertTrue("$c is $w wide", w >= Qt.MinTarget * 2)
    }

    @Test fun aPressPicksOneChoiceAndKeepsTheOthers() {
        show()
        compose.onNodeWithTag(SearchFilterTags.of(SearchFormat.VR180)).performClick()
        assertEquals(SearchFilters(format = SearchFormat.VR180), filters)
        compose.onNodeWithTag(SearchFilterTags.of(SearchSort.POPULARITY)).performClick()
        compose.onNodeWithTag(SearchFilterTags.of(SearchUploaded.MONTH)).performClick()
        assertEquals(SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180, SearchUploaded.MONTH), filters)
        compose.onNodeWithTag(SearchFilterTags.of(SearchFormat.FLAT)).performClick()
        assertEquals("one format at a time", SearchFilters(SearchSort.POPULARITY, SearchFormat.FLAT, SearchUploaded.MONTH), filters)
        compose.onNodeWithTag(SearchFilterTags.of(SearchFormat.ANY)).performClick()
        compose.onNodeWithTag(SearchFilterTags.of(SearchSort.RELEVANCE)).performClick()
        compose.onNodeWithTag(SearchFilterTags.of(SearchUploaded.ANY)).performClick()
        assertEquals(SearchFilters.NONE, filters)
        assertEquals("a filter is not a search", emptyList<String>(), submitted)
    }

    @Test fun theDebugCommandsWordsNameTheSameChoices() {
        val base = SearchFilters(SearchSort.POPULARITY, SearchFormat.LIVE, SearchUploaded.YEAR)
        assertEquals(SearchFilters(SearchSort.POPULARITY, SearchFormat.VR180, SearchUploaded.WEEK), SearchFilterWords.apply(SearchFilters.NONE, "popularity vr180 week"))
        assertEquals(base.copy(format = SearchFormat.FLAT), SearchFilterWords.apply(base, "2d"))
        assertEquals(base.copy(format = SearchFormat.SPHERE_360), SearchFilterWords.apply(base, "sphere-360"))
        assertEquals(base.copy(format = SearchFormat.ANY), SearchFilterWords.apply(base, "any"))
        assertEquals(base.copy(uploaded = SearchUploaded.ANY), SearchFilterWords.apply(base, "anytime"))
        assertEquals(SearchFilters.NONE, SearchFilterWords.apply(base, "none"))
        assertEquals(null, SearchFilterWords.apply(base, "vr180 nonsense"))
    }
}
