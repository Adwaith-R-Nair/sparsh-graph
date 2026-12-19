package app.sparsh.graph.core.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EquationTest {
    private fun at(eq: String, x: Double) = Equation.compile(eq)(x)

    @Test fun evaluatesWithPrecedenceAndImplicitMultiplication() {
        assertEquals(5.0, at("y = x^2 - 4", 3.0), 1e-9)
        assertEquals(7.0, at("y = 2x + 1", 3.0), 1e-9)
        assertEquals(-9.0, at("y = -x^2", 3.0), 1e-9)          // power before minus
        assertEquals(18.0, at("y = x(x+3)", 3.0), 1e-9)
        assertEquals(5.0, at("y = x² − 4", 3.0), 1e-9)          // unicode square and minus
        assertEquals(1.0, at("y = sin(pi/2)", 0.0), 1e-9)
        assertEquals(2.0, at("y = 2sin x", Math.PI / 2), 1e-9)
    }

    @Test fun understandsSpokenEquations() {
        assertEquals("y = x ^2 - 4", Equation.fromSpeech("y equals x squared minus four"))
        assertEquals(5.0, at(Equation.fromSpeech("why equals ex squared minus four"), 3.0), 1e-9)
        assertEquals(1.0, at(Equation.fromSpeech("y equals sine x"), Math.PI / 2), 1e-9)
    }

    @Test fun aParabolaHasOneTroughAndCrossesTheAxisTwice() {
        val s = Equation.scene("y = x^2 - 4")
        assertEquals(1, s.elements.count { it is PointEl && it.role == PointRole.TROUGH })
        assertEquals(2, s.elements.count { it is PointEl && it.role == PointRole.X_CROSSING })
        assertTrue(s.title?.text?.contains("x^2") == true)
    }

    @Test fun tanBreaksIntoPiecesInsteadOfDrawingVerticalLines() {
        val s = Equation.scene("y = tan x")
        assertTrue(s.curves.size >= 3)
    }

    @Test fun badInputSaysWhy() {
        try { Equation.compile("y = x +* 2"); fail() } catch (e: Equation.Problem) { assertTrue(e.message!!.isNotBlank()) }
        try { Equation.compile("y = foo(x)"); fail() } catch (e: Equation.Problem) { assertTrue(e.message!!.contains("foo")) }
    }
}
