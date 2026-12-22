package com.questtube.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Shown on the screen while a video is starting, until its first frame is drawn (then the video panel takes
 * over): a spinner (issue #12), with [waiting] under it when there is something to say (a resume counting
 * down). The page stays composed behind the playing video, so the spinner turns only while [spinning].
 */
@Composable
fun PlaceholderScreen(
    problem: String? = null,
    waiting: String? = null,
    spinning: Boolean = true,
    onRetry: () -> Unit = {},
    onNext: (() -> Unit)? = null,
    /** What the first button says: "Try again", or what else can be done about [problem]. Null: nothing can, and there is no such button. */
    retryLabel: String? = "Try again",
    /** With [waiting]: a button that ends the wait now (the owner's word, 22 Dec 2026). Null: no button. */
    onWaitNow: (() -> Unit)? = null,
) {
    QtTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Qt.Background) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                if (problem == null) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(28.dp),
                    ) {
                        QtSpinner(diameter = 96.dp, spinning = spinning)
                        if (waiting != null) Text(waiting, style = MaterialTheme.typography.bodyLarge, color = Qt.Dim)
                        if (waiting != null && onWaitNow != null) QtButton("Try now", icon = QtIcons.Refresh, onClick = onWaitNow)
                    }
                } else {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp),
                    ) {
                        Text(problem, style = MaterialTheme.typography.titleLarge, color = Qt.Text,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 80.dp))
                        androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
                            if (retryLabel != null) QtButton(retryLabel, icon = if (retryLabel == "Try again") QtIcons.Refresh else QtIcons.Play, onClick = onRetry)
                            if (onNext != null) QtButton("Play next", icon = QtIcons.Play, onClick = onNext)
                        }
                    }
                }
            }
        }
    }
}
