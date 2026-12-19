package app.sparsh.graph.core.features

import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.scene.FakeScenes
import app.sparsh.graph.core.scene.PathEl
import app.sparsh.graph.core.scene.PathRole
import app.sparsh.graph.core.scene.PointRole
import kotlin.math.PI
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.Pt

class FeatureFinderTest {
    private fun count(els: List<app.sparsh.graph.core.scene.PointEl>, role: PointRole) = els.count { it.role == role }

    @Test
    fun matchesTheLandmarksOfEveryFakeScene() {
        for (s in FakeScenes.all()) {
            val found = FeatureFinder.find(s.curves, s.frame.xAxisYN)
            assertEquals("${s.title?.text}", s.landmarks.map { it.role to it.at }, found.map { it.role to it.at })
            assertEquals("${s.title?.text}", s.landmarks.map { it.id }, found.map { it.id })
        }
    }

    @Test
    fun sineHasPeaksTroughsAndCrossingsInOrderWithUniqueIds() {
        // two and a half waves about y = 0.5
        val pts = List(400) { i -> val x = 0.05f + 0.9f * i / 399; Pt(x, 0.5f + 0.4f * sin(5 * PI * i / 399.0 + 0.5).toFloat()) }
        val found = FeatureFinder.find(listOf(PathEl("c1", PathRole.CURVE, pts)), xAxisYN = 0.5f)
        assertEquals(3, count(found, PointRole.PEAK))
        assertEquals(2, count(found, PointRole.TROUGH))
        assertEquals(5, count(found, PointRole.X_CROSSING))
        assertEquals(List(found.size) { "k${it + 1}" }, found.map { it.id })
        assertTrue(found.all { it.at.x in 0f..1f && it.at.y in 0f..1f })
        for (c in found.filter { it.role == PointRole.X_CROSSING }) assertEquals(0.5f, c.at.y, 1e-6f)
    }

    @Test
    fun noAxisMeansNoCrossingsAndSmallRipplesAreNotPeaks() {
        val pts = List(300) { i -> val x = i / 299f; Pt(x, 0.5f + 0.3f * sin(2 * PI * x).toFloat() + 0.01f * sin(80 * PI * x).toFloat()) }
        val curve = listOf(PathEl("c1", PathRole.CURVE, pts))
        val found = FeatureFinder.find(curve, xAxisYN = null)
        assertEquals(0, count(found, PointRole.X_CROSSING))
        assertEquals(1, count(found, PointRole.PEAK))
        assertEquals(1, count(found, PointRole.TROUGH))
        // a looser threshold lets the ripples through
        assertTrue(count(FeatureFinder.find(curve, null, ExtractParams(peakProminence = 0.005f)), PointRole.PEAK) > 5)
    }

    @Test
    fun aCurveInTwoPathsIsReadAsOne() {
        val f = { x: Float -> 0.2f + 0.6f * sin(PI.toFloat() * x) }
        val left = PathEl("c1", PathRole.CURVE, List(100) { i -> val x = 0.05f + 0.35f * i / 99; Pt(x, f(x)) })
        val right = PathEl("c2", PathRole.CURVE, List(100) { i -> val x = 0.60f + 0.35f * i / 99; Pt(x, f(x)) })
        val axis = PathEl("a1", PathRole.AXIS, listOf(Pt(0f, 0f), Pt(1f, 0f)))
        val found = FeatureFinder.find(listOf(left, right, axis), xAxisYN = 0.1f)
        assertEquals(1, count(found, PointRole.PEAK))
        assertEquals(0, count(found, PointRole.X_CROSSING))
        assertTrue(FeatureFinder.find(emptyList(), 0.5f).isEmpty())
    }

    @Test
    fun aTopWithASmallDentIsOnePeakAndARealDipMakesTwo() {
        // one hump whose top is flat with a dent of 0.01 in the middle: two samples of the same height
        fun hump(dent: Float) = List(201) { i ->
            val x = 0.1f + 0.8f * i / 200
            val y = minOf(0.8f, 0.2f + 1.2f * sin(PI.toFloat() * i / 200))
            Pt(x, if (i in 95..105) y - dent else y)
        }
        val dented = FeatureFinder.find(listOf(PathEl("c1", PathRole.CURVE, hump(0.01f))), null)
        assertEquals(1, count(dented, PointRole.PEAK))
        assertEquals(0, count(dented, PointRole.TROUGH))
        val twoHumps = FeatureFinder.find(listOf(PathEl("c1", PathRole.CURVE, hump(0.2f))), null)
        assertEquals(2, count(twoHumps, PointRole.PEAK))
        assertEquals(1, count(twoHumps, PointRole.TROUGH))
    }
}
