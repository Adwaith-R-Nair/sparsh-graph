package app.sparsh.graph.core.aim

import app.sparsh.graph.core.aim.Finder.Cue
import app.sparsh.graph.core.aim.Finder.Spot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FinderTest {
    @Test fun readsTheModelsReply() {
        assertEquals(Spot(true, 0.19f, 0.63f, 0.1f, "phone charger"), Finder.parse("""{"found":true,"x":0.19,"y":0.63,"size":0.1,"what":"phone charger"}"""))
        assertEquals(Spot(true, 0.8f, 0.6f, 0.15f, "wall charger"), Finder.parse("```json {\"found\":true,\"x\":0.8,\"y\":0.6,\"size\":0.15,\"what\":\"wall charger\"} ```"))
        assertFalse(Finder.parse("""{"found":false}""")!!.found)
    }

    @Test fun firstSightSaysFoundThenGuides() {
        assertEquals(Cue.FOUND, Finder.cue(Spot(true, 0.2f, 0.5f), wasFound = false))
        assertEquals(Cue.LEFT, Finder.cue(Spot(true, 0.2f, 0.5f), wasFound = true))
        assertEquals(Cue.RIGHT, Finder.cue(Spot(true, 0.8f, 0.5f), wasFound = true))
        assertEquals(Cue.DOWN, Finder.cue(Spot(true, 0.5f, 0.9f), wasFound = true))
        assertEquals(Cue.AHEAD, Finder.cue(Spot(true, 0.5f, 0.5f, 0.1f), wasFound = true))
        assertEquals(Cue.CLOSE, Finder.cue(Spot(true, 0.5f, 0.5f, 0.5f), wasFound = true))
        assertEquals(Cue.NOT_YET, Finder.cue(Spot(false), wasFound = true))
    }

    @Test fun foundSaysWhichSide() = assertEquals("Found the charger, on your left.", Finder.words(Cue.FOUND, "charger", Spot(true, 0.2f, 0.5f)).second)

    @Test fun pullsTheThingOutOfASentence() {
        assertEquals("charger", Finder.thing("Can you find me my charger?"))
        assertEquals("phone charger", Finder.thing("where is the phone charger"))
        assertEquals("keys", Finder.thing("find my keys please"))
        assertEquals("चार्जर", Finder.thing("मेरा चार्जर ढूँढो"))
        assertEquals(null, Finder.thing("can you find me a"))
    }

    @Test fun readsWhatTheAiUnderstood() {
        assertEquals(Finder.Want("find", "charger"), Finder.want("""{"action":"find","thing":"charger"}"""))
        assertEquals(Finder.Want("find", null), Finder.want("""{"action":"find","thing":null}"""))
        assertEquals(Finder.Want("ask", null), Finder.want("""{"action":"ask","thing":"null"}"""))
        assertEquals(null, Finder.want("""{"action":"dance"}"""))
    }
}
