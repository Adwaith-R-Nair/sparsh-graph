# Low-level design (LLD)

*Status: draft v0.3. Sections 1 to 10 are the planned design from round one and are kept as the wider design. The section "In the prototype" lists where the code differs; it was written for version 0.1.0 and amended on 20 December 2026 for the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md). Names, thresholds and formulas are starting values.*

## In the prototype

**Round two additions (20 December 2026).** Beyond the 0.1.0 differences listed below, the code now has: Sparsh's own CameraX camera with spoken aiming (`ui/CameraScreen.kt`, `core/aim/AimRules.kt`, `CueSpeaker.kt`); graphs from equations (`core/scene/Equation.kt`: a recursive-descent parser over x and y, any equation straight in y solved for y, up to three curves, meeting points found by sign changes and bisection, the view fitted around crossings, turning points and meeting points); per-line landmarks and `INTERSECTION` points (`core/scene/FakeScenes.kt`); voice questions through `ai/Brains.kt` with the checks in `core/ai/Agent.kt`; diagrams (`diagram/`); live description and finding (`core/aim/LiveNarrator.kt`, `Finder.kt`, `TrackLock.kt`); the voice guide (`ui/VoiceGuide.kt`); and a natural voice (`speech/CloudVoice.kt`, `core/speech/ScriptGuard.kt`). The [prototype architecture](15-prototype-architecture.md) maps every file.


The code map with real file paths is the [prototype architecture](15-prototype-architecture.md). Read that first if you are about to change code. This section follows the section numbers below and says, for each, what the code does today.

### Section 1: module layout as built

All paths are under `app/src/main/java/app/sparsh/graph/`.

```
core/             Pure Kotlin, no android.* imports
  scene/          Scene, Frame, FrameMath, SceneInvariants, FakeScenes
  curve/          CurveMath (interpolation, smoothing, peaks, thinning)
  extract/        ExtractParams, Chaining, Columns, LineEraser
  features/       FeatureFinder
  gate/           ScaleGate, GateReason, TickText
  qa/             Intent, Resolvers, Phrases, Describe
  guide/          GuideEngine
  trace/          TraceMapper, PreparedScene, TraceConfig, TraceFrame
  score/          DrawBackScorer
  log/            StepLog
vision/           HandCurveReader, TickReader, Contracts
  pipeline/       CurvePipeline (OpenCV only, also runs on a laptop)
capture/          PhotoLoader (Sparsh camera photo, gallery, shared photo, bundled drawings)
trace/            TraceView, TraceEngine, ToneEngine, HapticRenderer, SweepPlayer
speech/           TtsSpeechOut
ui/               Home, trace, teacher, retake and diagnostics screens
```

There is no `scale/`, `model/`, `ask/` or `library/` package. Their jobs are done by `core/gate/`, `core/scene/` and `core/qa/`. There is no library.

### Section 2: data model as built

The model is `Scene` in `core/scene/Scene.kt`, not `GraphModel`.

| Planned | As built |
|---|---|
| `GraphModel.points`, one list | `Scene.elements` holds one or more `PathEl` with role `CURVE`. A line with a gap is two or more paths, in x order |
| `PointN` | `Pt` |
| `AxisScale` with a status on each axis, a label and a unit | `AxisCal(valueAt0, valueAt1, confirmedBy)` on each axis, inside `Frame`. No label and no unit |
| `ScaleStatus`: `VERIFIED`, `TEACHER_CONFIRMED`, `RELATIVE_ONLY`, per axis | `SceneState`: `VERIFIED`, `SHAPE_ONLY`, `RETAKE`, once for the whole graph. `VERIFIED` means a teacher confirmed both axes |
| `Feature` types `PEAK`, `TROUGH`, `X_CROSSING`, `Y_CROSSING`, `START`, `END` | `PointEl` roles `PEAK`, `TROUGH`, `X_CROSSING`. The others are not produced |
| One JSON file per graph plus the image | Nothing is saved. The scene lives in memory for one session |

`Frame` also records where the plot is in the photo (`plotPx`, in working-image pixels) and the scale between the working image and the photo shown on screen (`workScale`). `FrameMath` is the only code that converts between pixels and normalised coordinates.

### Section 3: conversion pipeline as built

| Step | Planned | As built |
|---|---|---|
| 3.1 Working size | Long side about 1600 px | Long side 1200 px |
| 3.1 Lighting, polarity, threshold | As described | As described. A photo that is nearly black is refused as too dark |
| 3.1 Perspective | Warp the largest quadrilateral to a rectangle | Not built. The page is rotated upright when it is turned by 0.5 to 15 degrees. Nothing else is corrected |
| 3.2 Axes | Hough segments, longest pair | Long straight lines found with morphology. The Hough transform is used only to measure the rotation angle |
| 3.2 Plot rectangle | Extent of the two axes | The box of the axes joined with the box of the curve, so no curve point can leave 0 to 1 |
| 3.2 No axes | Bounding box of all ink | Bounding box of the curve. The reason shown is "no axes were found in the photo" |
| 3.3 Removing axes and text | Mask out the dilated axes and small components | A row and column eraser removes axes, rulings and grid lines without cutting the curve. See [ADR 0012](adr/0012-row-and-column-line-eraser.md) |
| 3.3 Choosing the curve | The one component with the greatest span | Pieces of ink are joined into chains first, because a curve drawn in several strokes is several pieces. The widest chain is the curve |
| 3.3 Skeleton, one y per x, smoothing, resampling | As described | As described: Zhang-Suen thinning, the median row per column, Savitzky-Golay smoothing, 512 points |
| 3.3 Failure rule | Under 40 percent span, or two similar components | The same two rules, measured against the x axis length when an x axis was found. "Similar" means the second chain is more than 80 percent as wide as the first and overlaps it. A clearly shorter second curve is dropped without a message. Lines that cross are one piece of ink, so they are found after thinning: two strokes in more than 12 percent of the columns is also refused |
| 3.4 Scale reading | Two readers and a reconciler | One reader (ML Kit, Latin then Devanagari). It runs only when a teacher opens the numbers screen. A straight-line fit needs at least 3 ticks, the right slope sign and a small error. A good fit fills in the teacher's fields and nothing more. See [ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md) |
| 3.5 Features | Peaks, troughs, x crossings, y crossing, intervals | Peaks and troughs with a prominence of 0.05 of the plot height, and x crossings. No y crossing. Intervals are not stored |

A teacher can also mark the axes by hand with three taps ("fix axes"). The pipeline then uses those lines as the axes and skips the rotation step.

### Section 4: trace engine as built

The formulas in 4.2 changed in one important way: distance is measured in millimetres on the glass and turned into one of five bands, not into a smooth strength.

```
curveY = interpolate(points, xn)                    // curve height at the finger's x
dMm    = distance from the finger to the nearest segment of the line, in mm
band   = 4 if dMm <= 2.5, 3 if <= 5, 2 if <= 8, 1 if <= 12, else 0
         (a held band is left only beyond 1.2 times its radius)
freq   = 220 Hz * 2 ^ (2 * curveY)                  // 220 to 880 Hz
pan    = 2 * xn - 1
gain   = 0.25 + 0.5 * band / 4                      // 0 in a gap and outside the plot
```

| Part | Planned | As built |
|---|---|---|
| 4.2 Axis crossing | A soft click when the finger crosses an axis | Not built. One short vibration click is given when the finger leaves the plot |
| 4.2 Peak or trough | A distinct short pattern | Built: a vibration cue within 4 mm of a peak, a trough or an x crossing, with a high blip for a peak and a low blip for a trough |
| 4.3 Haptics with amplitude control | One-shot effects of amplitude 1 to 255, refreshed on each event | A repeating pattern for each band (amplitudes 60, 110, 170 and 255), changed only when the band changes and has been held for 40 ms |
| 4.3 Without amplitude control | Pulse-rate coding | Built: faster pulses in higher bands |
| 4.4 Tone | As described | As described, on a thread of its own, with AudioTrack in low-latency mode |
| 4.5 Guide controller | Pulses that quicken, pan and chirps | Not built in that form. `GuideEngine` gives spoken words: one direction word at a time towards the left end of the line, "Start. Go right." on arrival, one rescue word after the finger has been off the line for about a second, and "End of the line." |

In draw-back mode the bands and landmarks are switched off and pitch follows the finger's own height, so the tone does not give the answer away.

### Section 5: question answering as built

There is no microphone, no speech recognition, no classifier and no language model. Each on-screen button is one intent, and `Resolvers.answer` computes the answer.

| Planned intent | As built |
|---|---|
| `WHERE_PEAK`, `WHERE_TROUGH`, `WHERE_CROSS_X`, `HOW_MANY_PEAKS` | Built |
| `DESCRIBE_OVERALL` | Built as `DESCRIBE`. It uses movement words ("goes up, then comes down") and never shape names |
| `VALUE_AT_X` | Built as `VALUE_HERE`: the value at the finger, not at a spoken x |
| `IS_RISING_AT` | Built as `SLOPE_HERE`: up, down or about level at the finger |
| `WHERE_CROSS_Y` | Not built |
| Not planned | `WHERE_AM_I`, `GUIDE_PEAK` (says which way the highest point is from the finger), `PLAY_SWEEP`, `STOP`, `DRAW_BACK` |

Without confirmed numbers, positions are given in nine everyday bands, from "at the left edge" through "about halfway across" to "at the right edge". With confirmed numbers, values are rounded to suit the axis range, never to more than two decimals.

### Section 6: screens as built

The states are `HOME`, `TRACE`, `FIX_AXES`, `NUMBERS`, `RETAKE` and `DIAGNOSTICS`. There are no `Capturing`, `Asking` or `Guiding` states: the camera is another app, a question is a button press, and guidance runs inside the trace screen. The state diagram is in the [prototype architecture](15-prototype-architecture.md).

The note under the diagram below still holds and is built: the trace surface is a custom view that handles touch itself. With TalkBack's touch exploration on, a finger arrives as hover events, and the view treats those as tracing. This has not been tried on a phone.

### Section 7: threading as built

| Work | Where |
|---|---|
| Vision pipeline | `Dispatchers.Default`, as planned |
| Decoding the photo | `Dispatchers.IO` |
| Model inference | None. The only models are the two ML Kit text recognisers, created on request and closed after each read |
| Touch handling and trace maths | Main thread, as planned, writing volatile fields |
| Tone synthesis | One thread named `tone`, at urgent audio priority, as planned |
| Haptics | Main thread, as planned. There is no timer for a resting finger, because each band is a repeating pattern |

Tick reading does not start in parallel with curve extraction. It starts when a teacher opens the numbers screen.

### Section 8: error handling as built

| Condition | Planned | As built |
|---|---|---|
| No axes found | Continue on the bounding box, tell the user | Continues on the box of the curve. The spoken opening line says only that a teacher has not checked the numbers yet. The exact reason ("no axes were found in the photo") is shown on screen as text |
| No single curve | Explain, offer a retake | Built. The reason is spoken and shown |
| Readers disagree | Relative scale, offer confirmation | There is one reader. A poor fit is reported to the teacher, who can type the values |
| Model fails to load | Skip tick reading | Does not apply. If text recognition fails, the teacher's fields stay empty |
| Speech not recognised | Ask to repeat | Does not apply |
| No amplitude control | Pulse-rate haptics | Built |
| No vibration motor | Not planned | A short blip plays when the finger reaches the line |
| OpenCV fails to load | Not planned | Every photo goes to the retake screen with a message. Practice shapes still work |

### Section 9: tests as built

Unit tests, and screen tests that run on an emulator, exist. Golden-image tests do not exist: there are no real photos yet. In their place, a set of fast tests and a benchmark of about 600 photos run the real pipeline on drawings the test code makes itself. Counts and results are in the [build log](../BUILD_LOG.md). Latency, device and user tests have not been done. The current state is in the [test plan](06-test-plan.md).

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
