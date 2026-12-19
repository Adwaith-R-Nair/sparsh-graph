package app.sparsh.graph.core.aim

import app.sparsh.graph.core.aim.TrackLock.Box
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackLockTest {
    private val charger = Box(7, 0.10f, 0.50f, 0.25f, 0.70f)
    private val cup = Box(9, 0.70f, 0.40f, 0.85f, 0.60f)

    @Test fun locksTheBoxWhereTheAiSawIt() {
        val t = TrackLock()
        t.frame(listOf(charger, cup), 0)
        assertTrue(t.aiSaw(0.18f, 0.6f, 0))
        // The phone turns: the charger's box moves to the middle; guidance follows it without asking the AI.
        val s = t.frame(listOf(charger.copy(left = 0.42f, right = 0.57f), cup.copy(left = 0.95f, right = 1f)), 100)!!
        assertEquals(0.495f, s.x, 0.01f)
    }

    @Test fun noBoxNearTheAiPointMeansNoLock() {
        val t = TrackLock()
        t.frame(listOf(cup), 0)
        assertFalse(t.aiSaw(0.1f, 0.1f, 0))
        assertNull(t.frame(listOf(cup), 50))
    }

    @Test fun aBoxGoneTooLongDropsTheLock() {
        val t = TrackLock(loseMs = 900)
        t.frame(listOf(charger), 0); t.aiSaw(0.18f, 0.6f, 0)
        assertNull(t.frame(emptyList(), 500)); assertTrue(t.isLocked)
        assertNull(t.frame(emptyList(), 1500)); assertFalse(t.isLocked)
    }
}
