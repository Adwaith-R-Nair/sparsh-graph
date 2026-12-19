package app.sparsh.graph.core.aim

/**
 * Instant guidance while finding a thing. The AI is accurate but takes a second or more per look; the phone's own
 * object tracker sees boxes around objects many times a second but does not know what they are. So the AI says
 * where the thing is, the tracked box nearest that point is locked, and from then on the guidance follows that
 * box frame by frame. The lock is dropped when the box has not been seen for [loseMs] or the AI later sees the
 * thing somewhere else. Pure Kotlin, unit tested.
 */
class TrackLock(private val loseMs: Long = 900, private val nearEnough: Float = 0.22f) {

    /** One tracked box in the frame, 0-1 from left and top. */
    data class Box(val id: Int, val left: Float, val top: Float, val right: Float, val bottom: Float) {
        val cx get() = (left + right) / 2
        val cy get() = (top + bottom) / 2
        fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
    }

    private var locked: Int? = null
    private var lastSeen = 0L
    private var boxes: List<Box> = emptyList()

    val isLocked: Boolean get() = locked != null

    /** The AI saw the thing at (x, y): lock the box there, if there is one. True when locked. */
    fun aiSaw(x: Float, y: Float, nowMs: Long): Boolean {
        val pick = boxes.filter { it.contains(x, y) }.minByOrNull { (it.right - it.left) * (it.bottom - it.top) }
            ?: boxes.minByOrNull { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) }
                ?.takeIf { (it.cx - x) * (it.cx - x) + (it.cy - y) * (it.cy - y) < nearEnough * nearEnough }
        locked = pick?.id
        if (pick != null) lastSeen = nowMs
        return pick != null
    }

    /** The AI looked and did not see it: the lock may be on the wrong thing. */
    fun aiMissed() { locked = null }

    /** New boxes from the tracker. Returns where the locked thing is now, or null when there is no live lock. */
    fun frame(found: List<Box>, nowMs: Long): Finder.Spot? {
        boxes = found
        val id = locked ?: return null
        val b = found.firstOrNull { it.id == id }
        if (b == null) { if (nowMs - lastSeen > loseMs) locked = null; return null }
        lastSeen = nowMs
        return Finder.Spot(true, b.cx, b.cy, b.right - b.left)
    }
}
