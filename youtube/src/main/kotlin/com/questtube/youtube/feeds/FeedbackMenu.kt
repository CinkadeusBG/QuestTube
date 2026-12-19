package com.questtube.youtube.feeds

import com.questtube.youtube.innertube.JsonTree
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads a tile's [TileFeedback] (issues #20, #21), and the tokens out of a long-press menu, inline or as
 * `get_panel` answers it.
 *
 * Inline (captures of 17 Dec 2026): `onLongPressCommand > showMenuCommand > menu > menuRenderer > items`,
 * each a `menuServiceItemRenderer` titled by `text`. "Not interested" holds its `feedbackEndpoint` directly;
 * "Don't recommend channel" holds a confirmation popup whose "Confirm" is the one `feedbackEndpoint` inside.
 * The `get_panel` menu titles its items as `listItemViewModel.title.content` (the shape the metube TV client
 * reads, "verified 2026-10-31"); both are read. Items are matched by title, which is safe because every
 * request pins `hl` to English. The token is the first `feedbackToken` under the item.
 */
object FeedbackMenu {
    /** The engagement panel the TV client opens on a long press: the one that holds the menu. */
    const val PANEL_ID = "PAcontext_menu"
    const val NOT_INTERESTED = "Not interested"
    const val DONT_RECOMMEND_CHANNEL = "Don't recommend channel"

    fun fromTile(tile: JsonObject): TileFeedback? {
        val command = tile["onLongPressCommand"] as? JsonObject ?: return null
        val panel = command["showEngagementPanelEndpoint"] as? JsonObject
        if (panel != null && str(panel["identifier"], "tag") == PANEL_ID) {
            str(panel["globalConfiguration"], "params")?.let { return TileFeedback.Panel(it) }
        }
        return tokens(command).takeUnless { it.isEmpty }
    }

    /** The two tokens anywhere under [root], the first of each. */
    fun tokens(root: JsonElement): TileFeedback.Tokens {
        var notInterested: String? = null
        var dontRecommend: String? = null
        for (o in JsonTree.objects(root)) {
            for ((key, value) in o) {
                val item = value as? JsonObject ?: continue
                when (title(key, item)) {
                    NOT_INTERESTED -> if (notInterested == null) notInterested = firstToken(item)
                    DONT_RECOMMEND_CHANNEL -> if (dontRecommend == null) dontRecommend = firstToken(item)
                }
            }
        }
        return TileFeedback.Tokens(notInterested, dontRecommend)
    }

    private fun title(key: String, item: JsonObject): String? = when (key) {
        "menuServiceItemRenderer", "menuNavigationItemRenderer" -> JsonTree.text(item["text"])
        "listItemViewModel" -> str(item["title"], "content")
        else -> null
    }?.replace('\u2019', '\'')?.trim()

    private fun firstToken(item: JsonObject): String? =
        JsonTree.objects(item).firstNotNullOfOrNull { str(it["feedbackEndpoint"], "feedbackToken") }

    private fun str(o: JsonElement?, key: String): String? = ((o as? JsonObject)?.get(key) as? JsonPrimitive)?.content

    /** True when every token in a `feedback` answer was acted on; false when any says `isProcessed: false`. */
    fun processed(response: JsonElement): Boolean {
        val answers = JsonTree.objects(response).mapNotNull { it["feedbackResponses"] as? JsonArray }.firstOrNull() ?: return true
        return answers.none { ((it as? JsonObject)?.get("isProcessed") as? JsonPrimitive)?.content == "false" }
    }
}
