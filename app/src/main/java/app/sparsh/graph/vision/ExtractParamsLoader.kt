package app.sparsh.graph.vision

import android.content.Context
import android.util.Log
import app.sparsh.graph.core.extract.ExtractParams
import org.json.JSONObject

/**
 * Reads assets/extract_params.json when it exists, so a phone can be retuned without a code edit.
 * Keys are the field names of ExtractParams. Missing keys, a missing file or a broken file keep the defaults.
 */
object ExtractParamsLoader {
    private const val FILE = "extract_params.json"
    private const val TAG = "ExtractParamsLoader"

    fun load(context: Context): ExtractParams {
        val text = try {
            context.assets.open(FILE).bufferedReader().use { it.readText() }
        } catch (e: java.io.IOException) {
            return ExtractParams()                      // no file: the usual case
        }
        return try {
            fromJson(JSONObject(text))
        } catch (e: org.json.JSONException) {
            Log.w(TAG, "$FILE is not valid JSON, using defaults", e)
            ExtractParams()
        }
    }

    fun fromJson(o: JSONObject, d: ExtractParams = ExtractParams()): ExtractParams = ExtractParams(
        workLongSide = o.optInt("workLongSide", d.workLongSide),
        polarityMedianBelow = o.optInt("polarityMedianBelow", d.polarityMedianBelow),
        tooDarkBelow = o.optInt("tooDarkBelow", d.tooDarkBelow),
        bgKernel = o.optInt("bgKernel", d.bgKernel),
        blur = o.optInt("blur", d.blur),
        threshBlock = o.optInt("threshBlock", d.threshBlock),
        threshC = o.optDouble("threshC", d.threshC),
        openSize = o.optInt("openSize", d.openSize),
        useMinRgb = o.optBoolean("useMinRgb", d.useMinRgb),
        deskewMinDeg = o.optDouble("deskewMinDeg", d.deskewMinDeg),
        deskewMaxDeg = o.optDouble("deskewMaxDeg", d.deskewMaxDeg),
        houghThetaDeg = o.optDouble("houghThetaDeg", d.houghThetaDeg),
        houghThreshold = o.optInt("houghThreshold", d.houghThreshold),
        houghMinLenFrac = o.optDouble("houghMinLenFrac", d.houghMinLenFrac),
        houghMaxGap = o.optDouble("houghMaxGap", d.houghMaxGap),
        deskewNearDeg = o.optDouble("deskewNearDeg", d.deskewNearDeg),
        axisKernelFrac = o.optDouble("axisKernelFrac", d.axisKernelFrac),
        axisKernelFracFallback = o.optDouble("axisKernelFracFallback", d.axisKernelFracFallback),
        axisWobble = o.optInt("axisWobble", d.axisWobble),
        axisMinLenFrac = o.optDouble("axisMinLenFrac", d.axisMinLenFrac),
        lineSlack = o.optInt("lineSlack", d.lineSlack),
        axisDilate = o.optInt("axisDilate", d.axisDilate),
        bridgeClose = o.optInt("bridgeClose", d.bridgeClose),
        hintLineThickness = o.optInt("hintLineThickness", d.hintLineThickness),
        minPieceAreaFrac = o.optDouble("minPieceAreaFrac", d.minPieceAreaFrac),
        axesBoxMarginFrac = o.optDouble("axesBoxMarginFrac", d.axesBoxMarginFrac),
        chainGapFrac = o.optDouble("chainGapFrac", d.chainGapFrac),
        chainDyFrac = o.optDouble("chainDyFrac", d.chainDyFrac),
        minChainWidthFrac = o.optDouble("minChainWidthFrac", d.minChainWidthFrac),
        twoCurveRatio = o.optDouble("twoCurveRatio", d.twoCurveRatio),
        twoCurveOverlap = o.optDouble("twoCurveOverlap", d.twoCurveOverlap),
        gapFillFrac = o.optDouble("gapFillFrac", d.gapFillFrac),
        resampleN = o.optInt("resampleN", d.resampleN),
        sgWindow = o.optInt("sgWindow", d.sgWindow),
        peakProminence = o.optDouble("peakProminence", d.peakProminence.toDouble()).toFloat(),
        crossDeadband = o.optDouble("crossDeadband", d.crossDeadband.toDouble()).toFloat())
}
