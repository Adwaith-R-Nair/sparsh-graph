package app.sparsh.graph.core.aim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveNarratorTest {
    private val table = IntArray(192) { 120 }
    private val cup = IntArray(192) { if (it in 60..120) 30 else 120 }

    /** Feeds [frame] every 250 ms for [ms]; returns the times a description was asked for (each one is "done"). */
    private fun feed(n: LiveNarrator, frames: List<Pair<IntArray, Long>>): List<Long> {
        val out = ArrayList<Long>(); var t = 0L
        for ((f, ms) in frames) { val end = t + ms; while (t < end) { if (n.onFrame(f, t, busy = false)) { out += t; n.done(f, t) }; t += 250 } }
        return out
    }

    @Test fun aSteadySceneIsDescribedOnce() = assertEquals(1, feed(LiveNarrator(), listOf(table to 20_000)).size)

    @Test fun aNewSceneIsDescribedAgain() = assertEquals(2, feed(LiveNarrator(), listOf(table to 6000, cup to 6000)).size)

    @Test fun aMovingCameraIsNotDescribed() {
        val shaking = (1..40).map { (if (it % 2 == 0) table else cup) to 250L }
        assertEquals(0, feed(LiveNarrator(), shaking).size)
    }

    @Test fun nearlyTheSameWordsCountAsTheSame() {
        assertTrue(LiveNarrator.similar("A white tablet strip of Paracetamol 500 mg on a table.", "Paracetamol 500 mg tablet strip, white, on a table."))
        assertFalse(LiveNarrator.similar("A door with a sign: Exit.", "A cup of tea on a table."))
    }

    @Test fun offlineSaysWhatThePhoneKnows() =
        assertEquals("Looks like: Medicine, Paper. It says: Paracetamol 500 mg", LiveNarrator.offline(listOf("Medicine", "Paper"), "Paracetamol 500 mg", false))
}

class LiveNarratorMoveTest {
    @Test fun turningToANewViewCountsAsMovedAway() {
        val n = LiveNarrator()
        val table = IntArray(192) { 120 }; val cup = IntArray(192) { if (it in 60..120) 30 else 120 }
        n.asking(table)
        org.junit.Assert.assertFalse(n.movedAway(IntArray(192) { 122 }))
        org.junit.Assert.assertTrue(n.movedAway(cup))
    }
}
