package app.sparsh.graph.uitest

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.espresso.Espresso
import app.sparsh.graph.Screen
import app.sparsh.graph.SparshApp
import app.sparsh.graph.core.scene.FakeScenes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The home screen and the diagnostics screen. Nothing here needs OpenCV to run, only to have loaded. */
class HomeAndDiagnosticsTest : SparshUiTest() {

    @Test
    fun home_showsTitlePhotoButtonsTestDrawingsAndPracticeShapes() {
        composeRule.onNodeWithText("Sparsh").assertIsDisplayed()

        show("home_camera").assertHasClickAction().assertIsEnabled()
        show("home_gallery").assertHasClickAction().assertIsEnabled()
        show("home_settings").assertHasClickAction()
        show("home_lens").assertHasClickAction()
        show("home_learn").assertHasClickAction()
        show("home_practice").assertHasClickAction()
        openPracticeList()

        val samples = bundledSampleNames()
        assertTrue("There are no bundled test drawings under assets/samples.", samples.isNotEmpty())
        for (name in samples) show("sample_$name").assertHasClickAction().assertIsEnabled()

        val shapes = FakeScenes.all()
        assertTrue("FakeScenes.all() is empty.", shapes.isNotEmpty())
        shapes.forEachIndexed { i, scene ->
            val title = scene.title?.text ?: "Shape"
            val text = textOf("fake_$i") ?: ""
            show("fake_$i").assertHasClickAction().assertIsEnabled()
            assertTrue(
                "Practice shape button fake_$i should be labelled \"$title\" but shows \"$text\".",
                text.contains(title))
        }
        assertEquals("Looking at the practice list must not open anything.", Screen.PRACTICE, vm.screen.value)
    }

    @Test
    fun home_tapToHearToggle_flipsTheSetting() {
        assertFalse("The test setup switches tap to hear off.", vm.tapToHear.value)
        clickTag("home_settings")
        waitForScreen(Screen.SETTINGS)
        val off = textOf("toggle_tap_to_hear") ?: ""
        clickTag("toggle_tap_to_hear")
        assertTrue("One tap on toggle_tap_to_hear should switch tap to hear on.", vm.tapToHear.value)
        val on = textOf("toggle_tap_to_hear") ?: ""
        assertNotEquals("The toggle should say which way it is set, but reads \"$on\" both ways.", off, on)
        clickTag("toggle_tap_to_hear")
        assertFalse("A second tap on toggle_tap_to_hear should switch tap to hear off again.", vm.tapToHear.value)
        assertEquals(Screen.SETTINGS, vm.screen.value)
    }

    @Test
    fun diagnostics_listsOpenCvLoaded_andItsBackButtonReturnsHome() {
        openDiagnostics()
        clickTag("diag_back")
        waitForScreen(Screen.HOME)
        composeRule.onNodeWithText("Sparsh").assertIsDisplayed()
    }

    @Test
    fun diagnostics_systemBackReturnsHome() {
        openDiagnostics()
        Espresso.pressBackUnconditionally()
        waitForScreen(Screen.HOME)
        composeRule.onNodeWithText("Sparsh").assertIsDisplayed()
    }

    private fun openDiagnostics() {
        clickTag("home_settings")
        waitForScreen(Screen.SETTINGS)
        clickTag("home_diagnostics")
        waitForScreen(Screen.DIAGNOSTICS)
        assertTrue(
            "OpenCV did not load in this build. On an x86_64 emulator the app must be built with -Pemulator " +
                "so that the x86_64 OpenCV library is packaged.",
            SparshApp.openCvLoaded)
        val line = composeRule.onNode(hasText("OpenCV loaded: true"))
        line.assertExists("The diagnostics screen does not list the line \"OpenCV loaded: true\".")
        scrollIntoView(hasText("OpenCV loaded: true"), line)
        line.assertIsDisplayed()
    }
}
