package app.sparsh.graph.core.scene

import app.sparsh.graph.core.qa.Describe
import app.sparsh.graph.core.qa.Resolvers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TwoLinesTest {
    private fun meets(s: Scene) = s.landmarks.filter { it.role == PointRole.INTERSECTION }.map { it.label!!.text }

    @Test fun aPairOfLinearEquationsMeetsAtTheSolution() {
        val s = Equation.scene("x + y = 5 and x - y = 1")
        assertEquals(listOf("3, 2"), meets(s))
        assertTrue(Describe.say(s).en, Describe.say(s).en.contains("They meet at one point: 3, 2. That is the solution."))
        assertTrue(Describe.say(s).en.startsWith("Two lines."))
    }

    @Test fun parallelLinesHaveNoSolution() {
        val s = Equation.scene("y = 2x + 1; y = 2x - 3")
        assertTrue(meets(s).isEmpty())
        assertTrue(Describe.say(s).en.contains("parallel"))
    }

    @Test fun theSameLineTwiceHasInfinitelyManySolutions() {
        val s = Equation.scene("x + y = 4 and 2x + 2y = 8")
        assertTrue(Describe.say(s).en.contains("infinitely many"))
    }

    @Test fun aCurveAndALineMeetTwice() {
        val s = Equation.scene("y = x^2 and y = x + 2")
        assertEquals(listOf("-1, 1", "2, 4"), meets(s).sorted())
    }

    @Test fun verticalAndOtherFormsAreSolvedForY() {
        assertEquals(listOf("3, 2"), meets(Equation.scene("x = 3 and y = 2")))
        assertEquals(listOf("2, 3"), meets(Equation.scene("2y - x = 4, y = 3")))
        assertEquals(listOf("4, 1"), meets(Equation.scene("3x - 2y = 10 aur x + y = 5")))
    }

    @Test fun aMeetingFarAwayWidensTheView() {
        val s = Equation.scene("y = x - 30 and y = -x + 10")
        assertEquals(listOf("20, -10"), meets(s))
    }

    @Test fun equationGraphsCarryExactNumbers() {
        val s = Equation.scene("y = x^2 - 4")
        assertTrue(Resolvers.numbersAllowed(s))
        val x = FrameMath.valueX(s.frame, s.landmarks.first { it.role == PointRole.TROUGH }.at.x)!!
        assertEquals(0.0, x, 0.1)
    }

    @Test fun peaksAreCountedPerLine() {
        // Two parabolas opening down: one peak each, never merged into one line's turns.
        val s = Equation.scene("y = -x^2 + 4 and y = -(x - 5)^2 + 2")
        assertEquals(2, s.landmarks.count { it.role == PointRole.PEAK })
    }

    @Test fun aLineThatIsNotStraightInYIsRefused() {
        try { Equation.scene("y^2 = x"); throw AssertionError("should refuse") } catch (e: Equation.Problem) { assertTrue(e.message!!.contains("y =")) }
    }

    @Test fun aParabolaIsFramedAroundItsRootsAndLowestPoint() {
        val s = Equation.scene("y = x^2 - 4")
        val left = FrameMath.valueX(s.frame, 0f)!!; val right = FrameMath.valueX(s.frame, 1f)!!
        assertTrue("x view $left..$right should be about -4..4", left > -6 && right < 6 && left < -2 && right > 2)
        val trough = s.landmarks.first { it.role == PointRole.TROUGH }
        assertTrue("the lowest point should not sit on the bottom edge", trough.at.y > 0.03f)
    }
}
