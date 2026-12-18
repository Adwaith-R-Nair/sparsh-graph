package app.sparsh.graph.trace

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Process
import app.sparsh.graph.core.trace.ToneShape
import app.sparsh.graph.core.trace.TraceConfig
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin

/**
 * One continuous tone on a low-latency float AudioTrack: a sine, with quiet harmonics added to low
 * notes so a phone speaker can play them (see ToneShape; that part is not verified by ear yet).
 * The track keeps running between touches with gain 0. freq, gain, pan, duck and muted are plain
 * volatile fields read once per burst.
 *
 * Pass the app's one TraceConfig (AppGraph.cfg).
 */
class ToneEngine(context: Context, cfg: TraceConfig = TraceConfig()) : ToneOut {

    @Volatile override var freq: Float = 440f
    @Volatile override var gain: Float = 0f
    @Volatile override var pan: Float = 0f
    @Volatile override var duck: Float = 1f
    @Volatile override var muted: Boolean = false

    /** Device output rate and burst size, as probed. Shown on the diagnostics screen. */
    val sampleRate: Int
    val framesPerBurst: Int

    private val gen = AtomicInteger(0)
    private var worker: Thread? = null
    private val blipRequest = AtomicInteger(0)   // 0 none, 1 low, 2 high
    private val harmonics = cfg.lowNoteHarmonics.coerceIn(0f, ToneShape.MAX_LEVEL)

    init {
        val am = context.applicationContext.getSystemService(AudioManager::class.java)
        sampleRate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
            ?.takeIf { it in 8000..192000 } ?: 48000
        framesPerBurst = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull()
            ?.takeIf { it in 32..8192 } ?: 256
    }

    override fun start() {
        val mine = gen.incrementAndGet()
        // The old loop sees a new generation and exits within one burst. The new thread waits for it,
        // so the main thread never blocks and two tracks never play together.
        val old = worker
        worker = thread(name = "tone") {
            try { old?.join(500) } catch (e: InterruptedException) { return@thread }
            run(mine)
        }
    }

    override fun stop() {
        gain = 0f
        gen.incrementAndGet()
    }

    override fun blip(high: Boolean) {
        blipRequest.set(if (high) 2 else 1)
    }

    private fun buildTrack(): AudioTrack? {
        val minBytes = AudioTrack.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT)
        val wantBytes = framesPerBurst * 8 * 2 * 4   // room to grow to 8 bursts; stereo float
        val track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build())
            .setAudioFormat(AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build())
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(max(minBytes, wantBytes))
            .build()
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }
        track.setBufferSizeInFrames(framesPerBurst * 2)   // start at two bursts
        return track
    }

    private fun run(mine: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        // If the track dies under us (audio server restart, route change) rebuild it, a few times at most,
        // so the student does not lose the tone until the next time the screen starts.
        var attempts = 0
        while (gen.get() == mine && attempts < 3) {
            attempts++
            val track = try { buildTrack() } catch (e: RuntimeException) { null } ?: return
            try {
                track.play()
                loop(track, mine)
            } catch (e: IllegalStateException) {
            } finally {
                try { track.pause(); track.flush() } catch (e: IllegalStateException) { }
                track.release()
            }
            if (gen.get() == mine) {
                try { Thread.sleep(150) } catch (e: InterruptedException) { return }
            }
        }
    }

    private fun loop(track: AudioTrack, mine: Int) {
        val sr = sampleRate.toFloat()
        val burst = framesPerBurst
        val buf = FloatArray(burst * 2)
        val aPitch = 1f - exp(-1f / (0.015f * sr))   // 15 ms one-pole
        val aGain = 1f - exp(-1f / (0.008f * sr))    // 8 ms one-pole
        val twoPi = 2.0 * PI

        var f = freq
        var g = 0f
        var dk = duck
        var mute = if (muted) 0f else 1f
        var gl = 0.7071f
        var gr = 0.7071f
        var phase = 0.0

        val blipLen = (0.030f * sr).toInt()
        var blipLeft = 0
        var blipPhase = 0.0
        var blipInc = 0.0
        var lastUnderruns = 0

        while (gen.get() == mine) {
            // Targets are read once per burst.
            val tf = freq
            val tg = gain
            val td = duck
            val tm = if (muted) 0f else 1f
            val ang = (pan.coerceIn(-1f, 1f) + 1f) * (PI.toFloat() / 4f)   // equal power
            val tl = cos(ang)
            val tr = sin(ang)
            val req = blipRequest.getAndSet(0)
            if (req != 0) {
                blipLeft = blipLen
                blipPhase = 0.0
                blipInc = twoPi * (if (req == 2) 1760.0 else 330.0) / sr
            }

            var i = 0
            while (i < burst) {
                f += (tf - f) * aPitch
                g += (tg - g) * aGain
                dk += (td - dk) * aGain
                mute += (tm - mute) * aGain
                gl += (tl - gl) * aGain
                gr += (tr - gr) * aGain
                phase += twoPi * f / sr
                if (phase >= twoPi) phase -= twoPi
                var s = ToneShape.sample(phase, harmonics * ToneShape.harmonicWeight(f)) * g * dk * 0.6f
                if (blipLeft > 0) {
                    val e = sin(PI * (blipLen - blipLeft) / blipLen).toFloat()
                    s += sin(blipPhase).toFloat() * e * e * 0.4f * dk
                    blipPhase += blipInc
                    blipLeft--
                }
                s *= mute
                buf[2 * i] = s * gl
                buf[2 * i + 1] = s * gr
                i++
            }

            val written = track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
            if (written < 0) return

            // Grow the buffer by one burst on each new underrun, up to what was reserved.
            val u = track.underrunCount
            if (u > lastUnderruns) {
                lastUnderruns = u
                val cur = track.bufferSizeInFrames
                if (cur + burst <= track.bufferCapacityInFrames) track.setBufferSizeInFrames(cur + burst)
            }
        }
    }
}
