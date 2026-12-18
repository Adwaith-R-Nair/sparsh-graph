package app.sparsh.graph.core.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import sparsh.curve.Pt

class SceneInvariantsTest {
    @Test
    fun everyFakeSceneIsValid() {
        for (s in FakeScenes.all()) {
            assertEquals("${s.title?.text}", emptyList<String>(), SceneInvariants.validate(s))
        }
    }

    @Test
    fun twoBumpsHasTwoPeaksAndOneTrough() {
        val lm = FakeScenes.twoBumps().landmarks
        assertEquals(2, lm.count { it.role == PointRole.PEAK })
        assertEquals(1, lm.count { it.role == PointRole.TROUGH })
    }

    @Test
    fun sineCrossesTheAxisAndGapSceneHasTwoPaths() {
        assertTrue(FakeScenes.sine().landmarks.count { it.role == PointRole.X_CROSSING } >= 3)
        assertEquals(2, FakeScenes.withGap().curves.size)
    }

    @Test
    fun brokenScenesAreReported() {
        val base = FakeScenes.sine()
        val backwards = base.copy(elements = listOf(PathEl("c1", PathRole.CURVE, listOf(Pt(0.5f, 0.5f), Pt(0.2f, 0.5f)))))
        assertTrue(SceneInvariants.validate(backwards).any { "strictly increasing" in it })
        val outside = base.copy(elements = listOf(PathEl("c1", PathRole.CURVE, listOf(Pt(0.1f, 0.5f), Pt(0.2f, 1.5f)))))
        assertTrue(SceneInvariants.validate(outside).any { "outside" in it })
        val falselyVerified = base.copy(state = SceneState.VERIFIED)
        assertTrue(SceneInvariants.validate(falselyVerified).any { "VERIFIED" in it })
        val dup = base.copy(elements = base.elements + base.elements.first())
        assertTrue(SceneInvariants.validate(dup).any { "unique" in it })
    }

    @Test
    fun frameMathRoundTrips() {
        val f = FakeScenes.sine().frame
        assertEquals(0.25f, FrameMath.xN(f, FrameMath.col(f, 0.25f)), 1e-5f)
        assertEquals(0.75f, FrameMath.yN(f, FrameMath.row(f, 0.75f)), 1e-5f)
        assertEquals(f.plotPx.bottom, FrameMath.row(f, 0f), 1e-3f)
    }
}
