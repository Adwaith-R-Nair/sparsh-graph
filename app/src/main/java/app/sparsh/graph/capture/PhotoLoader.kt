package app.sparsh.graph.capture

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** One decoder for camera, gallery and bundled samples, so orientation and memory are handled once. */
object PhotoLoader {
    private const val MAX_LONG_SIDE = 2400

    fun load(context: Context, uri: Uri): Bitmap =
        decode(ImageDecoder.createSource(context.contentResolver, uri))

    fun loadAsset(context: Context, path: String): Bitmap =
        decode(ImageDecoder.createSource(context.assets, path))

    private fun decode(source: ImageDecoder.Source): Bitmap =
        ImageDecoder.decodeBitmap(source) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE          // a hardware bitmap crashes bitmapToMat
            // Never decode a camera photo at full size: cap the long side.
            val w = info.size.width
            val h = info.size.height
            val longSide = maxOf(w, h)
            if (longSide > MAX_LONG_SIDE) {
                val k = MAX_LONG_SIDE.toFloat() / longSide
                d.setTargetSize(maxOf(1, (w * k).toInt()), maxOf(1, (h * k).toInt()))
            }
        }

    /** A fresh file in the cache for the system camera to write into. */
    fun newCameraUri(context: Context): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }   // keep the last few only
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    /** Names of the bundled sample photos (files under assets/samples). */
    fun samples(context: Context): List<String> =
        (context.assets.list("samples") ?: emptyArray())
            .filter { it.endsWith(".jpg", true) || it.endsWith(".jpeg", true) || it.endsWith(".png", true) }
            .sorted()
}
