package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

/** One resolver as the page shows it: its name and a plain-English line on its state. */
data class ResolverLine(val name: String, val state: String, val healthy: Boolean)

/** One check's result: [pass], the check's [name] and what it found. */
data class CheckLine(val name: String, val pass: Boolean, val detail: String)

/**
 * The diagnostics page (P7-2): which stream resolver is in use and how each is doing, and the same
 * read-only checks as the `doctor` debug command, run only when you press the button (about 25 requests,
 * one at a time). For when YouTube breaks playback: README "When YouTube breaks playback".
 */
@Composable
fun DiagnosticsScreen(
    inUse: String?,
    resolvers: List<ResolverLine>,
    checks: List<CheckLine>,
    running: Boolean,
    summary: String?,
    onRun: () -> Unit,
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = LocalPageBackground.current) {
            Column(Modifier.padding(56.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Diagnostics", style = MaterialTheme.typography.headlineLarge, color = Qt.Text)

                Text("Stream resolvers", style = MaterialTheme.typography.titleLarge, color = Qt.Text, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Last video's streams came from: ${inUse ?: "no video played yet"}",
                    style = MaterialTheme.typography.bodyLarge, color = Qt.Dim,
                )
                for (r in resolvers) {
                    Text("${r.name}: ${r.state}", style = MaterialTheme.typography.bodyLarge, color = if (r.healthy) Qt.Text else Qt.Error)
                }

                Text("Checks", style = MaterialTheme.typography.titleLarge, color = Qt.Text, modifier = Modifier.padding(top = 16.dp))
                Text(
                    "Runs every read-only check once: sign-in, feeds, search, a video page, and each resolver. About 25 requests, one at a time.",
                    style = MaterialTheme.typography.bodyLarge, color = Qt.Dim,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    QtButton("Run checks", enabled = !running, onClick = onRun)
                    if (running) QtSpinner(diameter = 48.dp)
                }
                summary?.let { Text(it, style = MaterialTheme.typography.titleMedium, color = Qt.Text) }
                for (c in checks) {
                    Text(
                        "${if (c.pass) "PASS" else "FAIL"}  ${c.name}  ${c.detail}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = if (c.pass) Qt.Dim else Qt.Error,
                    )
                }
            }
        }
    }
}
