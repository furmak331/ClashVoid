package com.clashvoid.app.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.clashvoid.app.ui.theme.ClashVoidTheme
import com.clashvoid.app.ui.theme.VoidColors
import com.clashvoid.engine.content.CardDefinition
import com.clashvoid.engine.content.Roster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Milestone 1's only screen: a lab bench for the engine.
 *  - Runs the determinism benchmark on the phone itself.
 *  - Lists the 8-card roster, with a one-sentence TalkBack description per card.
 *
 * The screen keeps its own small state for now. Milestone 2 moves screen state into a
 * ViewModel exposed as a StateFlow, which is the pattern the game screen needs.
 */
@Composable
fun EngineLabScreen(modifier: Modifier = Modifier) {
    // Compose note: `remember { mutableStateOf(...) }` keeps a value across recompositions,
    // and writing to it makes Compose redraw whatever reads it. `by` lets us use it like a
    // normal variable (that's what the getValue/setValue imports are for).
    var report by remember { mutableStateOf<BenchmarkReport?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { LabHeader() }
            item {
                DeterminismPanel(
                    report = report,
                    isRunning = isRunning,
                    onRun = {
                        scope.launch {
                            isRunning = true
                            // Pure CPU work: run it on a background thread so the UI never freezes.
                            report = withContext(Dispatchers.Default) { EngineBenchmark.run(seed = 42L) }
                            isRunning = false
                        }
                    },
                )
            }
            item { SectionTitle("Roster · ${Roster.cards.size} cards") }
            items(Roster.cards, key = { it.id.value }) { card -> CardRow(card) }
        }
    }
}

@Composable
private fun LabHeader() {
    Column {
        Text(
            text = "ClashVoid",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }, // TalkBack users can jump between headings
        )
        Text(
            text = "Engine Lab · Milestone 1",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.secondary,
        )
        Text(
            text = "The battle engine runs headless here. The arena renderer arrives in Milestone 2.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun DeterminismPanel(report: BenchmarkReport?, isRunning: Boolean, onRun: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Determinism check",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Plays the same seeded AI-vs-AI match twice on this phone and compares " +
                    "the final state fingerprints.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRun, enabled = !isRunning) {
                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Simulating…")
                } else {
                    Text("Run 2 matches · seed 42")
                }
            }
            if (report != null) {
                // A "live region": TalkBack reads these lines out as soon as they appear.
                Column(
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (line in report.summaryLines()) {
                        Text(text = line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .padding(top = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun CardRow(card: CardDefinition) {
    Card(
        // TalkBack reads the whole card as ONE clear sentence instead of five fragments.
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = CardText.spokenSummary(card) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = card.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${card.role.label} · ${CardText.typeLabel(card)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                }
                CostBadge(cost = card.cost)
            }
            Text(text = card.description, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = CardText.statsLine(card),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CostBadge(cost: Int) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(color = VoidColors.Charge, shape = CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$cost",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = VoidColors.Background,
        )
    }
}

// Shows the screen in Android Studio's design pane without running the app.
@Preview(showBackground = true, backgroundColor = 0xFF0B0F14)
@Composable
private fun EngineLabPreview() {
    ClashVoidTheme {
        EngineLabScreen()
    }
}
