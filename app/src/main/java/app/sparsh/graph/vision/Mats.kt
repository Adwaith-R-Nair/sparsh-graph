package app.sparsh.graph.vision

import org.opencv.core.Mat

/** Owns every Mat made inside one extraction so none leaks native memory. Use with use { }. */
class Mats : AutoCloseable {
    private val all = ArrayList<Mat>()
    fun mat(): Mat = Mat().also { all += it }
    fun <T : Mat> own(m: T): T = m.also { all += it }
    override fun close() { all.forEach { it.release() } }
}
