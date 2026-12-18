package com.clashvoid.app.lab

import com.clashvoid.engine.Rules
import com.clashvoid.engine.demo.DemoMatch
import com.clashvoid.engine.demo.DemoOutcome
import com.clashvoid.engine.sim.EndReason
import com.clashvoid.engine.sim.Team
import kotlin.math.roundToLong
import kotlin.time.measureTimedValue

/**
 * Plays the same seeded AI-vs-AI demo match twice, on this device, and times it.
 *
 *  - Same final fingerprint both times → the engine is deterministic on this phone.
 *  - The second run is "warm": the runtime has already compiled the hot code paths,
 *    so its timing is the fair one. The first ("cold") run is shown for comparison.
 *
 * Plain Kotlin (no Android imports), so it's unit-tested on the JVM too.
 */
object EngineBenchmark {

    fun run(seed: Long): BenchmarkReport {
        // Kotlin note: measureTimedValue returns a pair-like TimedValue(value, duration), and
        // `val (a, b) = ...` unpacks it into two variables ("destructuring").
        val (first, coldTime) = measureTimedValue { DemoMatch.play(seed) }
        val (second, warmTime) = measureTimedValue { DemoMatch.play(seed) }
        return BenchmarkReport(
            seed = seed,
            outcome = first,
            isDeterministic = first == second,
            coldNanos = coldTime.inWholeNanoseconds,
            warmNanos = warmTime.inWholeNanoseconds,
        )
    }
}

/** The numbers from one [EngineBenchmark] run, plus ready-to-display text. */
data class BenchmarkReport(
    val seed: Long,
    val outcome: DemoOutcome,
    val isDeterministic: Boolean,
    val coldNanos: Long,
    val warmNanos: Long,
) {
    /** Average cost of one simulation tick in the warm run, in microseconds. */
    val warmMicrosPerTick: Double
        get() = warmNanos / 1_000.0 / outcome.ticks

    /** The lines shown under the "Run" button. */
    fun summaryLines(): List<String> = listOf(
        resultLine(),
        "Simulated ${clock(outcome.ticks)} of play (${outcome.ticks} ticks, ${outcome.cardsPlayed} cards played)",
        "Warm run: ${oneDecimal(warmNanos / 1e6)} ms · ${oneDecimal(warmMicrosPerTick)} µs per tick",
        "Cold run: ${oneDecimal(coldNanos / 1e6)} ms (before the runtime warmed up)",
        if (isDeterministic) {
            "Deterministic: yes. Both runs ended on fingerprint ${fingerprint()}"
        } else {
            "Deterministic: NO. The two runs diverged. This is a bug."
        },
    )

    private fun resultLine(): String {
        val result = outcome.result
        val score = "${result.blueCrowns}–${result.redCrowns}"
        val how = if (result.reason == EndReason.VOID_CORE_DESTROYED) "knockout" else "time up"
        return when (result.winner) {
            Team.BLUE -> "Result: Blue wins $score ($how)"
            Team.RED -> "Result: Red wins $score ($how)"
            null -> "Result: draw $score ($how)"
        }
    }

    /** The fingerprint as 16 hex digits. */
    private fun fingerprint(): String = "0x" + outcome.finalHash.toULong().toString(16).padStart(16, '0')

    private companion object {
        /** 3_600 ticks → "3:00". */
        fun clock(ticks: Int): String {
            val totalSeconds = ticks / Rules.TICKS_PER_SECOND
            return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
        }

        /** 12.345 → "12.3", without depending on the phone's language (some use "12,3"). */
        fun oneDecimal(value: Double): String {
            val tenths = (value * 10).roundToLong()
            return "${tenths / 10}.${tenths % 10}"
        }
    }
}
