package app.sparsh.graph.core.ai

import app.sparsh.graph.core.qa.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhraseRouterTest {
    private fun ask(i: Intent) = Command.Ask(i)

    @Test fun english() {
        assertEquals(ask(Intent.WHERE_PEAK), PhraseRouter.route("Where is the highest point?"))
        assertEquals(ask(Intent.WHERE_TROUGH), PhraseRouter.route("what's the lowest point"))
        assertEquals(ask(Intent.HOW_MANY_PEAKS), PhraseRouter.route("How many peaks are there"))
        assertEquals(ask(Intent.WHERE_CROSS_X), PhraseRouter.route("where does it cross the x axis"))
        assertEquals(ask(Intent.SLOPE_HERE), PhraseRouter.route("is it going up here"))
        assertEquals(ask(Intent.WHERE_AM_I), PhraseRouter.route("where am I"))
        assertEquals(ask(Intent.DESCRIBE), PhraseRouter.route("describe the graph"))
        assertEquals(ask(Intent.STOP), PhraseRouter.route("stop"))
        assertEquals(Command.GuideMe, PhraseRouter.route("guide me to the start"))
    }

    @Test fun hindiDevanagari() {
        assertEquals(ask(Intent.WHERE_PEAK), PhraseRouter.route("सबसे ऊँचा बिंदु कहाँ है"))
        assertEquals(ask(Intent.WHERE_TROUGH), PhraseRouter.route("सबसे नीचा बिंदु कहाँ है"))
        assertEquals(ask(Intent.HOW_MANY_PEAKS), PhraseRouter.route("कितने शिखर हैं"))
        assertEquals(ask(Intent.WHERE_AM_I), PhraseRouter.route("मैं कहाँ हूँ"))
        assertEquals(ask(Intent.DESCRIBE), PhraseRouter.route("ग्राफ़ के बारे में बताओ"))
        assertEquals(ask(Intent.STOP), PhraseRouter.route("रुको"))
        assertEquals(Command.GuideMe, PhraseRouter.route("मुझे शुरू से ले चलो"))
    }

    @Test fun hindiRoman() {
        assertEquals(ask(Intent.WHERE_PEAK), PhraseRouter.route("sabse uncha point kahan hai"))
        assertEquals(ask(Intent.HOW_MANY_PEAKS), PhraseRouter.route("kitne shikhar hain"))
    }

    @Test fun unrelatedIsNull() {
        assertNull(PhraseRouter.route("what is the weather today"))
        assertNull(PhraseRouter.route(""))
    }
}
