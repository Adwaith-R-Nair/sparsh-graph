package app.sparsh.graph

/** Switches for features that are added only after the core flow works on a phone. */
object Flags {
    /** Spoken finger guidance: overview on entry, start finder, one-word rescue when the finger is lost. */
    const val GUIDED_TRACE = true
    /** The on-screen line that shows what was spoken and why a number was refused. */
    const val SAY_AND_SHOW = true
    /** Small text overlay with band, pitch and mode, for demo recordings. Off: to a first-time user it looks like a
     *  debug readout. */
    const val PRESENTER_CHIPS = false
}
