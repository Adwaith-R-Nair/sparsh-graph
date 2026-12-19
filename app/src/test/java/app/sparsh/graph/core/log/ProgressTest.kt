package app.sparsh.graph.core.log

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressTest {
    private val a = listOf(
        Progress.Attempt(1, "Student 1", "Two bumps", "highest point", true, 10, 1),
        Progress.Attempt(2, "Student 1", "Two bumps", "lowest point", true, 20, 2),
        Progress.Attempt(3, "Student 1", "Animal cell", "Nucleus", false, 30, 3),
    )

    @Test fun roundTrips() { a.forEach { assertEquals(it, Progress.decode(Progress.encode(it))) } }

    @Test fun summarisesPerActivity() {
        val s = Progress.summarise(a)
        val bumps = s.first { it.activity == "Two bumps" }
        assertEquals(2, bumps.tasks); assertEquals(2, bumps.correct); assertEquals(1, bumps.correctFirstTry); assertEquals(15, bumps.avgSeconds)
        assertTrue(Progress.sentence(bumps).contains("2 of 2 found"))
    }

    @Test fun csvHasAHeaderAndARowPerTask() {
        val lines = Progress.csv(a).trim().lines()
        assertEquals(4, lines.size)
        assertTrue(lines[0].startsWith("date,student"))
    }
}
