# Low-level design (LLD)

*Status: draft v0.1, Round 1. Planned design; names, thresholds and formulas are starting points to be tuned during the build.*

## 1. Module layout (planned)

```
app/
  capture/        CameraX screen, framing guidance, gallery import
  vision/         Preprocessor, AxisDetector, CurveExtractor
  scale/          TickReader (VLM), OcrReader (ML Kit), ScaleReconciler
  model/          GraphModel, Feature, AxisScale, serialisation
  features/       FeatureFinder
  trace/          TraceEngine, HapticRenderer, ToneRenderer, GuideController
  ask/            SpeechRecognizer, QuestionClassifier, Resolvers, AnswerPhraser, Speaker
  library/        GraphRepository (app-private files)
  ui/             Screens, accessibility labels, settings
```

## 2. Data model

```kotlin
data class GraphModel(
    val id: String,
    val name: String?,
    val points: List<PointN>,        // ordered left to right, normalised 0..1, y up
    val xAxis: AxisScale,
    val yAxis: AxisScale,
    val features: List<Feature>,
    val xAxisYN: Float?,             // normalised y of the x axis inside the plot, if detected
    val yAxisXN: Float?,
    val createdAtMillis: Long
)

data class PointN(val x: Float, val y: Float)

data class AxisScale(
    val status: ScaleStatus,         // VERIFIED, TEACHER_CONFIRMED, RELATIVE_ONLY
    val min: Double?,                // value at normalised 0
    val max: Double?,                // value at normalised 1
    val label: String?,
    val unit: String?
)

enum class ScaleStatus { VERIFIED, TEACHER_CONFIRMED, RELATIVE_ONLY }

data class Feature(
    val type: FeatureType,           // PEAK, TROUGH, X_CROSSING, Y_CROSSING, START, END
    val at: PointN
)
```

Storage: one JSON file per graph plus the rectified image, in app-private storage.

## 3. Conversion pipeline

### 3.1 Preprocessor

1. Downscale so the long side is about 1600 px.
2. Convert to greyscale; estimate background with a large median blur and divide to flatten lighting.
3. Detect polarity (dark-on-light or light-on-dark for blackboards) from the histogram; invert so ink is foreground.
4. Adaptive threshold to a binary image.
5. Find the largest quadrilateral contour (board or page edge) if present and warp to a rectangle. If none is found, continue without warping.

### 3.2 AxisDetector

1. Probabilistic Hough transform for long line segments.
2. Keep near-horizontal and near-vertical segments (within about 10 degrees); merge collinear ones.
3. Choose the longest horizontal and longest vertical that intersect or nearly meet as the axes.
4. Plot rectangle = extent of the two axes. Record where the axes sit inside it (`xAxisYN`, `yAxisXN`), which matters for graphs with negative values.
5. If axes are not found, fall back to the bounding box of all ink and mark both scales `RELATIVE_ONLY`.

### 3.3 CurveExtractor

1. Mask out the axes (dilated) and small components likely to be text or tick marks (by area and aspect ratio).
2. Keep the connected component with the greatest horizontal span as the curve. Bridge small gaps with a morphological close.
3. Skeletonise (thinning) to a one-pixel-wide path.
4. For each column x in the plot rectangle, take the median y of skeleton pixels. Columns with none are filled by linear interpolation; long empty runs are kept as gaps.
5. Smooth lightly (Savitzky-Golay or a small moving average) to remove hand jitter without flattening peaks.
6. Resample to a fixed count (for example 512 points) and normalise to 0..1 with y pointing up.

Failure rule: if the chosen component spans less than about 40 percent of the plot width, or two components of similar span exist (likely two curves), return `NoSingleCurve` and ask for a retake. The app never invents a curve.

Note: taking one y per x assumes the graph is a function of x. Closed shapes and vertical segments are out of scope.

### 3.4 Scale reading and reconciliation

Two readers run on the rectified image:

- **OcrReader (ML Kit):** returns text boxes. Numeric boxes near an axis are candidate ticks, each with a pixel position.
- **TickReader (vision-language model):** prompted to return strict JSON listing tick values in order for each axis, plus axis titles and units.

**ScaleReconciler:**

1. For each axis, fit `value = a * position + b` to the OCR ticks by least squares. Require at least two ticks and a small residual.
2. Compare the model's tick list with the OCR list: same count and same values within tolerance.
3. If both agree and the fit is good: `VERIFIED`; compute `min` and `max` at the plot edges.
4. If they disagree or there are too few ticks: `RELATIVE_ONLY`. If a sighted person is present, show the candidate values for one-tap confirmation, which sets `TEACHER_CONFIRMED`.

### 3.5 FeatureFinder

- **Peaks and troughs:** local extrema of the smoothed curve with a minimum prominence (for example 5 percent of the y range) so jitter does not create false features.
- **X crossings:** sign changes of `y - xAxisYN`, located by linear interpolation.
- **Y crossing:** the curve value at `x = yAxisXN`.
- **Intervals:** rising and falling runs between extrema, used by Q&A.

## 4. Trace engine

### 4.1 Coordinate mapping

The plot rectangle maps to a fixed tracing area on screen with a margin so the finger does not hit system gesture zones. Touch `(px, py)` converts to normalised `(xn, yn)`.

### 4.2 Per-event computation

On each touch move event:

```
curveY   = interpolate(points, xn)                 // curve height at the finger's x
d        = distance from (xn, yn) to nearest point on the polyline (local window search)
haptic   = d <= R ? (1 - d / R) ^ gamma : 0        // R is a capture radius, about 0.06
freq     = fMin * (fMax / fMin) ^ curveY           // logarithmic pitch map, about 220 to 880 Hz
pan      = 2 * xn - 1                              // -1 left, +1 right
gain     = base + boost * haptic                   // tone is slightly louder on the line
```

- Pitch follows the curve's height at the finger's horizontal position, not the finger's own height. Moving left to right anywhere on screen plays the shape; vibration tells the student when they are on the line.
- A soft click plays when the finger crosses an axis; a distinct short pattern plays within a small radius of a peak or trough.
- Where the curve has a gap, the tone mutes.

### 4.3 HapticRenderer

- Check `Vibrator.hasAmplitudeControl()`. With amplitude control, submit short one-shot effects (about 20 ms) with amplitude 1 to 255, refreshed on each touch event and by a timer while the finger rests.
- Without amplitude control, fall back to pulse-rate coding: faster pulses nearer the line.
- Feature cues use predefined waveform patterns so they are distinguishable from the continuous cue.
- Open item: evaluate richer primitives (`VibrationEffect.Composition`) on the finale device's dual-axis motor.

### 4.4 ToneRenderer

- One audio thread generating a sine wave (optionally with a soft harmonic) into a low-latency stereo stream.
- Frequency, gain and pan are atomics written by the trace engine and smoothed per buffer (short exponential ramp) to avoid clicks.
- Equal-power panning: `left = cos(theta)`, `right = sin(theta)` with `theta = (pan + 1) * pi / 4`.
- "Play" mode sweeps `xn` from 0 to 1 over about 3 seconds using the same renderer.

### 4.5 GuideController

Given a target feature, emits pulses whose rate increases as the finger approaches, and uses pan to indicate left or right of the target and a rising or falling chirp for above or below. A success pattern plays on arrival.

## 5. Question answering

```mermaid
flowchart LR
    MIC[Push to talk] --> ASR[Offline ASR] --> CLS[QuestionClassifier]
    CLS -->|intent + slots| RES[Deterministic resolver over GraphModel]
    RES --> PHR[AnswerPhraser]
    PHR --> TTS[Speech]
    CLS -->|unknown| FB[I cannot answer that from this graph]
```

**Intents (initial set):** `WHERE_PEAK`, `WHERE_TROUGH`, `WHERE_CROSS_X`, `WHERE_CROSS_Y`, `VALUE_AT_X`, `IS_RISING_AT`, `DESCRIBE_OVERALL`, `HOW_MANY_PEAKS`.

- **QuestionClassifier:** keyword and pattern rules first (Hindi and English); the on-device language model is used only when rules do not match, constrained to output one intent from the list.
- **Resolvers:** pure functions on `GraphModel`. With a verified scale they return numbers; otherwise relative positions ("about two thirds of the way across, near the top").
- **AnswerPhraser:** templates per intent and language. The language model may rephrase a template but never changes its numbers; the output is checked to contain the same numerals.
- After answering a "where" question, the app offers guide mode to that feature.

## 6. Screen flow and states

```mermaid
stateDiagram-v2
    [*] --> Home
    Home --> Capturing: New graph
    Home --> Tracing: Open saved graph
    Capturing --> Converting: Photo taken
    Converting --> Tracing: Curve ready (scale may still be pending)
    Converting --> RetakePrompt: No single curve found
    RetakePrompt --> Capturing
    Tracing --> Asking: Push to talk
    Asking --> Tracing: Answer spoken
    Tracing --> Guiding: Guide me
    Guiding --> Tracing: Arrived or cancelled
    Tracing --> Home: Save or close
```

In the tracing state TalkBack touch exploration would intercept finger movement, so the tracing surface is exposed as a custom view that handles touch directly, with controls placed outside it and fully labelled.

## 7. Threading and lifecycle

| Work | Where |
|---|---|
| Vision pipeline | Background coroutine (Default dispatcher) |
| Model inference (VLM, ASR) | Dedicated single-thread executor; models loaded on demand and closed after use |
| Touch handling and trace maths | Main thread (cheap), writing atomics |
| Tone synthesis | Audio thread |
| Haptics | Calls from the main thread; timer for resting finger |

Curve extraction and tick reading start in parallel; tracing unlocks as soon as the curve is ready.

## 8. Error handling

| Condition | Behaviour |
|---|---|
| No axes found | Continue with bounding box; relative scale; tell the user |
| No single curve | Explain and offer retake; nothing is guessed |
| Readers disagree on ticks | Relative scale; offer sighted confirmation |
| Model fails to load or runs out of memory | Skip tick reading; tracing still works |
| Speech not recognised | Ask to repeat once, then offer the fixed question menu |
| No amplitude control | Pulse-rate haptics |

## 9. Test plan

- **Unit tests:** curve ordering and resampling, feature finder (synthetic sine, parabola, line, flat), scale fit, resolvers, phraser numeral check, pan and pitch mapping.
- **Golden-image tests:** a set of at least 30 photos (whiteboard, blackboard, notebook, print; clean and messy) with hand-labelled key points; report extraction success and feature position error.
- **Latency:** photo-to-touch timing per stage; touch-to-output latency.
- **Device:** memory, energy per conversion and temperature during a 10-minute session.
- **User sessions:** find-peak and find-crossing tasks, tracing versus spoken description, with blind testers.

## 10. Open items

- Best continuous-haptic technique per device.
- Whether a small on-device text model is enough for phrasing, so the vision-language model is used only for tick reading.
- Teacher-to-student transfer of a GraphModel between two phones without a network.
