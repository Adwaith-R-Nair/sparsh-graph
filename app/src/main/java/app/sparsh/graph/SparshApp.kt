package app.sparsh.graph

import android.app.Application
import android.util.Log
import org.opencv.android.OpenCVLoader

class SparshApp : Application() {
    override fun onCreate() {
        super.onCreate()
        openCvLoaded = try { OpenCVLoader.initLocal() } catch (t: Throwable) { Log.e("Sparsh", "OpenCV failed to load", t); false }
        AppGraph.init(this)
    }

    companion object {
        @Volatile var openCvLoaded: Boolean = false
            private set
    }
}
