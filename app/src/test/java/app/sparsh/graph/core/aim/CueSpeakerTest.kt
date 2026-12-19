package app.sparsh.graph.core.aim

import app.sparsh.graph.core.aim.AimRules.Cue
import org.junit.Assert.assertEquals
import org.junit.Test

class CueSpeakerTest {
    /** Feeds a cue every 250 ms for [ms] and returns what was said. */
    private fun run(sp: CueSpeaker, cues: List<Pair<Cue, Long>>): List<Cue> {
        val said = ArrayList<Cue>(); var t = 0L
        for ((c, ms) in cues) { val end = t + ms; while (t < end) { sp.next(c, t)?.let { said += it }; t += 250 } }
        return said
    }

    @Test fun aSteadyCueIsSaidOnceThenRepeatedOnceAtMost() =
        assertEquals(listOf(Cue.MOVE_LEFT, Cue.MOVE_LEFT), run(CueSpeaker(), listOf(Cue.MOVE_LEFT to 30_000)))

    @Test fun aFlickerIsNeverSpoken() {
        val flicker = (1..20).flatMap { listOf(Cue.CLOSER to 250L, Cue.HOLD_STILL to 250L) }
        assertEquals(emptyList<Cue>(), run(CueSpeaker(), flicker))
    }

    @Test fun readyAndHoldStillAreOneWord() =
        assertEquals(listOf(Cue.HOLD_STILL), run(CueSpeaker(), listOf(Cue.HOLD_STILL to 2000, Cue.READY to 2000, Cue.HOLD_STILL to 2000)))

    @Test fun aRealChangeIsSaid() =
        assertEquals(listOf(Cue.MOVE_LEFT, Cue.CLOSER), run(CueSpeaker(), listOf(Cue.MOVE_LEFT to 3000, Cue.CLOSER to 3000)))
}
