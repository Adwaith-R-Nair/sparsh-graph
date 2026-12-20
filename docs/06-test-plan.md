# Test plan

*Status: draft v0.2. A plan, with a record of what has been run so far.*

When this plan was written there was no code. Sections 1 to 13 are still the plan, and every threshold in them is a target. The app now exists (the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md)), and the record of what has been run is below and in the [build log](../BUILD_LOG.md).

## In the prototype

*Added on 19 December 2026. Counts and results are from the entry of that date in [`BUILD_LOG.md`](../BUILD_LOG.md).*

### What exists at each level

| Level | Planned | State today |
|---|---|---|
| 1 Unit | JUnit tests of pure Kotlin logic | Exists, under `app/src/test/java/`. The current count and result are in the [build log](../BUILD_LOG.md). Run with `./gradlew :app:testDebugUnitTest` |
| 2 Golden image | 30 or more labelled real photos | Does not exist. There are no real photos yet. In its place, a set of fast tests runs the real extraction pipeline on photos that the test code draws itself (`./gradlew -p tools/vision-check test`), and a benchmark scores it on about 600 harder drawn photos with shadows, tilt, blur, glare and clutter (`./gradlew -p tools/vision-check bench`). Results are in the [build log](../BUILD_LOG.md) |
| 3 Instrumented | Tests that run on a phone or emulator | 42 tests in `app/src/androidTest/`, all passing on a OnePlus CPH2447 (Android 16) on 20 December 2026 |
| 4 Manual on-device | Checklists | Not started. The first checklist is [testing on a phone](16-testing-on-a-phone.md) |
| 5 User sessions | With blind testers | Not started. No participant has been recruited |

Lint also runs clean: `./gradlew :app:lintDebug` reports 0 errors.

### Unit tests, by file

The module names in section 3 below are the planned ones. The code is organised differently (see the [prototype architecture](15-prototype-architecture.md)). This is the real list.

| Test file, under `app/src/test/java/` | Covers |
|---|---|
| `sparsh/curve/CurveMathTest.kt` | Peaks, troughs, crossings, resampling, smoothing and distance measures, as one run of self checks |
| `app/sparsh/graph/core/scene/SceneInvariantsTest.kt` | Every practice shape is valid. Broken scenes are reported, including a scene marked `VERIFIED` without teacher-confirmed axes. Coordinate conversions round-trip |
| `app/sparsh/graph/core/extract/ChainingTest.kt` | Joining ink pieces into one curve, and the two refusal rules |
| `app/sparsh/graph/core/extract/ColumnsTest.kt` | Gap filling and the column helpers |
| `app/sparsh/graph/core/extract/LineEraserTest.kt` | Lines are erased without cutting a curve that crosses them |
| `app/sparsh/graph/core/features/FeatureFinderTest.kt` | Peaks, troughs and x crossings |
| `app/sparsh/graph/core/gate/ScaleGateTest.kt` | The straight-line fit of tick numbers, one misread tick being caught and named, the decide rules, and parsing of tick text |
| `app/sparsh/graph/core/qa/ResolversTest.kt` | Every answer. No digit is spoken without confirmed numbers. A proposal alone does not unlock numbers |
| `app/sparsh/graph/core/guide/GuideEngineTest.kt` | When a guidance word is given, and when the engine stays silent |
| `app/sparsh/graph/core/trace/TraceMapperTest.kt` | Bands by distance, hysteresis, pitch from the curve's height, pan, gaps, landmarks |
| `app/sparsh/graph/core/trace/TraceEngineTest.kt` | The trace engine with a fake tone and a fake vibration, including the sweep, draw mode, and one regression test for a fault found in review |
| `app/sparsh/graph/core/score/DrawBackScorerTest.kt` | The draw-back score |
| `app/sparsh/graph/ui/TeacherInputTest.kt` | What a teacher types or taps: plain numbers and a decimal comma are accepted, a thousands separator, words and empty text are refused, and axis taps on one spot, in the wrong order or slanted are refused |
| `app/sparsh/graph/core/extract/SkewTest.kt` | The turn of the page is measured from the axes, not from a long sloped stroke, and a leaning y axis is found |
| `app/sparsh/graph/core/extract/HintCheckTest.kt` | Three tapped points are accepted only when they can be two axes |
| `app/sparsh/graph/core/qa/ConsistencyTest.kt` | Two buttons never give two different answers about the same line |
| `app/sparsh/graph/core/qa/LevelStretchTest.kt` | Level parts of a line in the overview, and a level top as the highest part |
| `app/sparsh/graph/core/qa/SpokenNumbersTest.kt` | On a confirmed graph every spoken value is the true one. The same questions without confirmation speak no digit |
| `app/sparsh/graph/core/qa/DigitsTest.kt` | Devanagari digits and the minus sign become plain ones, so a typed value is read correctly |
| `app/sparsh/graph/core/qa/ExtremePointTest.kt` | Highest and lowest point over the whole line, ends included |
| `app/sparsh/graph/core/qa/PhrasesNumberTest.kt` | A spoken value keeps enough decimals to tell places on a small axis apart |
| `app/sparsh/graph/core/trace/ToneShapeTest.kt` | Low notes get quiet harmonics so a phone speaker can play them, and a blip still fits on top |
| `app/sparsh/graph/core/trace/HapticSequencerTest.kt` | A fast crossing of the line is always felt, and cues and bands replace each other in the right order |
| `app/sparsh/graph/core/trace/HapticPatternsTest.kt` | Nearer the line is stronger and faster, and the cues can be told apart by counting and by length |

Planned unit tests in section 3 that have no counterpart, because the code they would test does not exist: the vision-language model parser (`TickReader` as planned), the two-reader reconciler, the question classifier, the phrasing numeral check, the library, and serialisation.

### Extraction tests on drawn photos

`app/src/visionTest/kotlin/app/sparsh/graph/visiontest/CurvePipelineLaptopTest.kt` runs `CurvePipeline` with desktop OpenCV. `Sketch.kt` draws each test photo with uneven light, noise and wavy pen lines, so the true curve is known exactly.

| Group | Cases |
|---|---|
| Must be read | A sine with axes through the middle, two bumps, a graph with a title, graph paper, ruled paper, chalk on a dark board, a page turned about 5 degrees, ruled paper turned about 4 degrees, a shadow across the page, a small graph, wobbly axes, axes in the same pen as the curve, thin pen on graph paper and on ruled paper, a curve drawn in four strokes, grey and four-channel images |
| Must be read with a teacher's taps | Two cases with "fix axes" hints |
| Must be refused | Two stacked curves, axes with no curve, a nearly black photo |

Measured on a laptop: mean curve error 0.0014 to 0.0032 of the plot height, against a pass limit of 0.03. The tests also compare the number of peaks, troughs and crossings found with the number drawn. Whole extraction took 66 to 221 ms per photo.

What this does and does not show: these are drawings, not photographs. Passing means the code runs and the geometry is right. It does not mean the starting values suit real paper, real light or a real phone camera. The metrics in section 5 below (success rate on 30 real photos, feature error against hand labels) are all still unmeasured.

### How planned tests change

| Planned item | In the prototype |
|---|---|
| G4 check: failures return `NoSingleCurve` or `RELATIVE_ONLY` | The names are different. A refused photo gives a retake reason (`NO_CURVE_WIDE_ENOUGH`, `TWO_SIMILAR_CURVES`, `TOO_DARK`). A graph without confirmed numbers has the state `SHAPE_ONLY` |
| TC-001 spoken framing guidance | Built in Sparsh's camera. The rules are unit tested (`AimRulesTest`, `CueSpeakerTest`); on a phone, check 6 in [testing on a phone](16-testing-on-a-phone.md) |
| TC-003 perspective correction | Not built. Test rotation only: a page turned by up to 15 degrees |
| TC-008, TC-009 two readers agree or disagree | Do not apply. There is one reader, and it never unlocks numbers. Replaced by the unit test `ResolversTest.ocrProposalAloneDoesNotUnlockNumbers` |
| TC-010 teacher confirmation | Applies, and is the only route to spoken numbers from a photo (equations are exact). The state is `VERIFIED`. Covered by the instrumented tests `QuestionsAndNumberGateTest` and `TeacherFlowTest`, passing on the phone on 20 December 2026 |
| TC-014 axis crossing cue | Not built. There is one short vibration click when the finger leaves the plot |
| TC-019, TC-020 guide pulses | Changed. Guidance is one spoken word at a time. Test that "Guide me" leads to the left end of the line |
| TC-021, TC-022, TC-024 voice questions | Do not apply. Questions are buttons. Test each button instead, with tap-to-hear on (first tap speaks the name, second tap uses it) and with TalkBack on |
| TC-023 relative-only answer | Covered by the unit test `ResolversTest.shapeOnlyNeverSpeaksADigit` |
| TC-025 numeral check on rephrasing | Does not apply. No language model rephrases anything |
| TC-026 library | Not built |
| TC-028 no network use | Changed: the core needs no network, but the app holds the INTERNET permission for the optional online AI ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)). Test the core in airplane mode, and check that every AI feature says why when offline |
| TC-031 trace unlocks before ticks | Holds by construction. Tick reading runs only when a teacher asks for it |
| TC-036 left-handed layout | Not built |

### Device matrix, as far as it is known

The minimum Android version is decided: Android 12 (API 31). The build is for 64-bit ARM phones only (the Gradle property `-Pemulator` adds x86_64 for a laptop emulator). The "inference path" axis in section 6 does not apply to this version, because no model runs on an NPU or GPU. No phone model has been recorded, because no phone has run the app.

## 1. Goals of testing

| PRD goal | What testing must show |
|---|---|
| G1 Photo to touch under 20 s (target) | Per-stage and total timings on the target phone |
| G2 Features findable by touch | Feature positions in the GraphModel match hand labels; trace output matches the model |
| G3 Works with no network | Every test case passes in airplane mode |
| G4 Never a wrong shape or wrong numbers as fact | Failure cases return `NoSingleCurve` or `RELATIVE_ONLY` instead of a guess |
| G5 Usable without sight | Full flow completes with TalkBack on and the screen hidden |

## 2. Test pyramid

Most tests are fast, deterministic and run on a laptop. Fewer run on a phone. The fewest need people.

```mermaid
flowchart TD
    L5["Level 5: user sessions with blind testers (see user research plan)"]
    L4["Level 4: manual on-device tests: TalkBack, haptics feel, latency, energy, demo rehearsal"]
    L3["Level 3: instrumented tests on a phone: pipeline end to end, renderers, storage"]
    L2["Level 2: golden-image tests: 30 or more labelled photos through the vision pipeline"]
    L1["Level 1: unit tests on the JVM: pure Kotlin maths and logic"]
    L1 --> L2 --> L3 --> L4 --> L5
```

| Level | Runs where | When | Planned tooling |
|---|---|---|---|
| 1 Unit | JVM, no device | Every commit | JUnit, Kotlin test |
| 2 Golden image | JVM with OpenCV where possible, otherwise on device | Every change to `vision/`, `scale/` or `features/` | A small runner that reads the dataset and writes a report file |
| 3 Instrumented | Phone or emulator | Daily during the prototype round | AndroidX Test, Espresso or Compose test |
| 4 Manual on-device | Each phone in the device matrix | Before each user session day and before the demo | Checklists in this document |
| 5 User sessions | With participants | Prototype days 3 to 5, if a partner agrees | Protocol in the user research plan |

Design rule that makes level 1 possible: geometry, mapping and answer logic are pure functions with no Android dependencies, so they can be tested without a phone.

## 3. Unit tests per module

Module names follow `docs/04-low-level-design.md`, section 1.

### 3.1 `vision/`

| Class | Tests |
|---|---|
| `Preprocessor` | Polarity detection: a synthetic dark-on-light image and a light-on-dark image both come out with ink as foreground. Uneven lighting: a synthetic gradient background is flattened so one threshold separates ink. No quadrilateral found: the image passes through unwarped, without an error. Downscale keeps aspect ratio |
| `AxisDetector` | Clean synthetic axes are found within a few pixels. Axes tilted up to about 10 degrees are accepted; beyond that they are rejected. Axes crossing in the middle (negative values) give correct `xAxisYN` and `yAxisXN`. No axes: fallback to the ink bounding box, and both scales marked `RELATIVE_ONLY` |
| `CurveExtractor` | A rendered sine, parabola, straight line and flat line each return 512 ordered points, x strictly increasing, all values within 0 to 1, y pointing up. A small gap is bridged; a long gap is kept as a gap. Tick marks and small text blobs are not picked as the curve. Two curves of similar span return `NoSingleCurve`. A component spanning less than about 40 percent of the plot width returns `NoSingleCurve`. Smoothing does not lower a known peak by more than a set tolerance |

### 3.2 `scale/`

| Class | Tests |
|---|---|
| `OcrReader` | Wrapper logic only, with recorded text-box fixtures: numeric boxes near an axis become tick candidates; non-numeric boxes do not; negative numbers and decimals parse correctly |
| `TickReader` | Parser only, with recorded model output strings: valid strict JSON is parsed; malformed JSON, extra prose, missing fields or non-numeric values are rejected and never partly accepted |
| `ScaleReconciler` | Exact linear ticks give `VERIFIED` with correct `min` and `max` at the plot edges. One tick only gives `RELATIVE_ONLY`. Large fit residual gives `RELATIVE_ONLY`. Readers disagree on count or on any value beyond tolerance gives `RELATIVE_ONLY`. A confirmation call sets `TEACHER_CONFIRMED`. No path produces `VERIFIED` from a single reader |

### 3.3 `model/`

| Class | Tests |
|---|---|
| `GraphModel`, `Feature`, `AxisScale`, serialisation | Save then load returns an equal object. Null scale fields survive the round trip. A file with an unknown extra field still loads. A corrupt file gives a clear error, not a crash. Points are immutable after construction |

### 3.4 `features/`

| Class | Tests |
|---|---|
| `FeatureFinder` | Sine over one period: one peak, one trough, at the known positions. Parabola: one extremum. Straight sloped line: no peaks or troughs, one x crossing where expected. Flat line: no features other than start and end. Jitter below the prominence threshold creates no false peaks. X crossings are located by interpolation within a set tolerance. A curve touching the axis without crossing is handled in a defined way and the choice is documented. Rising and falling intervals cover the whole curve with no overlap |

### 3.5 `trace/`

| Class | Tests |
|---|---|
| `TraceEngine` | Coordinate mapping: screen corners of the tracing area map to (0,0), (1,0), (0,1), (1,1) with y up. Haptic value is 1 on the line, 0 at and beyond radius R, and decreases steadily in between. Frequency equals `fMin` at curve height 0 and `fMax` at 1, and the midpoint follows the logarithmic map. Pan is -1 at the left edge, 0 in the middle, +1 at the right. Pitch depends on the finger's x only, not its y. Tone gain is zero inside a curve gap. Touches outside the tracing area produce no output |
| `HapticRenderer` | With a fake vibrator: amplitude maps into 1 to 255 and never 0 while on the line. Without amplitude control, the pulse-rate fallback is chosen and pulse interval shortens nearer the line. Vibration is cancelled on finger up and when the app goes to the background |
| `ToneRenderer` | Buffer-level tests without audio hardware: equal-power panning gives equal channels at centre and a silent opposite channel at the extremes. Parameter changes are ramped, with no sample-to-sample jump above a set limit. Output never exceeds the configured gain cap. "Play" mode sweeps x from 0 to 1 in the configured time |
| `GuideController` | Pulse rate rises as distance to the target falls. Pan sign matches the side the target is on. The chirp direction matches above or below. The success pattern fires once on arrival, not repeatedly. Cancel stops all output |

### 3.6 `ask/`

| Class | Tests |
|---|---|
| `SpeechRecognizer` | Wrapper only: recogniser errors and empty results are reported as "not recognised", never as an empty question passed on |
| `QuestionClassifier` | A table of Hindi and English phrasings for each intent maps to the right intent. Unrelated sentences map to unknown. Model fallback output that is not in the intent list is rejected |
| `Resolvers` | For synthetic graphs with known answers: each of `WHERE_PEAK`, `WHERE_TROUGH`, `WHERE_CROSS_X`, `WHERE_CROSS_Y`, `VALUE_AT_X`, `IS_RISING_AT`, `DESCRIBE_OVERALL`, `HOW_MANY_PEAKS` returns the expected value. With `RELATIVE_ONLY`, no resolver returns a number with units. A graph with no peak answers "there is no peak", not a guess |
| `AnswerPhraser` | Every template contains exactly the numerals supplied by the resolver. A rephrased sentence with a changed, missing or extra numeral is rejected and the template is used instead. Hindi and English templates exist for every intent |
| `Speaker` | With a fake text-to-speech engine: a new utterance interrupts or queues as designed; speech stops when the user starts tracing if that rule is adopted |

### 3.7 `library/`, `capture/`, `ui/`

| Module | Tests |
|---|---|
| `library/` `GraphRepository` | Save, list, open, rename, delete. Delete removes both the JSON and the image. Files are in app-private storage. Listing an empty library works |
| `capture/` | Framing guidance logic with fixture frames: "move back", "move closer", "graph found" are chosen from detected plot size and position. Gallery import of an unsupported or corrupt file gives a spoken error |
| `ui/` | Every interactive element has a content description (checked by an automated accessibility scan in instrumented tests). State machine transitions match the LLD state diagram, including `RetakePrompt` |

## 4. Golden-image dataset

### 4.1 Purpose

A fixed, labelled set of real photos that every version of the vision pipeline is run against, so that a change that helps whiteboards but breaks blackboards is caught the same day.

### 4.2 Composition (target: 36 images, minimum 30)

| Surface | Clean | Messy | Total |
|---|---|---|---|
| Whiteboard, marker | 4 | 6 | 10 |
| Blackboard, chalk | 3 | 5 | 8 |
| Notebook, pen or pencil | 3 | 5 | 8 |
| Print, textbook or worksheet | 3 | 3 | 6 |
| Negative cases, any surface | n/a | n/a | 4 |
| **Total** | 13 | 19 | **36** |

"Clean" means even light, taken square-on, a steady line, little else in the frame. "Messy" means at least one of the conditions below.

| Messy condition | Minimum images |
|---|---|
| Glare or reflection on the board | 3 |
| Shadow of a hand or a person | 3 |
| Skew of roughly 20 degrees or more | 3 |
| Low light | 2 |
| Wobbly or broken hand-drawn line | 4 |
| Erased smudges or ghost lines | 2 |
| Other writing near the plot (labels, working, a title) | 3 |
| Ruled or squared paper lines | 2 |
| Faint pencil or thin chalk | 2 |

Curve shapes are spread across the set: straight lines, parabolas, wave-like curves with two or more turning points, curves that go below the horizontal axis, and at least two with a gap.

Negative cases, where the correct output is `NoSingleCurve`: two curves, axes with no curve, a bar chart, and a photo with no graph at all.

### 4.3 Collection rules

- Graphs are drawn and photographed by team members. No student work, no faces, no names and no classroom photographs with people in them.
- Photos are taken with at least two different phones.
- Original files are kept unedited. Any EXIF location data is stripped before the files are committed.
- The set is frozen once labelled. New images go into a separate tuning set, so that thresholds are never tuned on the images used to report results.

### 4.4 Labelling format

One JSON file per image, same base name, in `testdata/golden/`. Coordinates are pixel positions in the **original** image, so labels do not depend on the pipeline's own rectification. The runner maps the pipeline's output back to original pixels, or maps labels forward with the hand-labelled plot corners, before comparing.

| Field | Meaning |
|---|---|
| `image` | File name |
| `surface` | `whiteboard`, `blackboard`, `notebook` or `print` |
| `quality` | `clean` or `messy` |
| `conditions` | List of messy conditions, empty for clean |
| `expected_outcome` | `CURVE` or `NO_SINGLE_CURVE` |
| `plot_corners_px` | Four corners of the plot rectangle: top-left, top-right, bottom-right, bottom-left |
| `x_axis_y_px`, `y_axis_x_px` | Where the axes sit, or `null` if not drawn |
| `curve_points_px` | 15 to 30 hand-clicked points along the curve, left to right |
| `features` | List of key points with `type` (`PEAK`, `TROUGH`, `X_CROSSING`, `Y_CROSSING`) and `at_px` |
| `x_ticks`, `y_ticks` | Tick labels as written, each with `value` and `at_px`; empty if none |
| `x_label`, `y_label` | Axis titles as written, or `null` |
| `labelled_by`, `checked_by` | Labeller codes such as `L1`, `L2`, never names |
| `notes` | Free text |

Example entry (illustrative values, not a real image):

```json
{
  "image": "wb_messy_03.jpg",
  "surface": "whiteboard",
  "quality": "messy",
  "conditions": ["glare", "skew"],
  "expected_outcome": "CURVE",
  "plot_corners_px": [[412, 310], [2890, 402], [2835, 2050], [380, 1985]],
  "x_axis_y_px": 1410,
  "y_axis_x_px": 405,
  "curve_points_px": [
    [420, 1620], [640, 1350], [900, 980], [1180, 720], [1450, 655],
    [1720, 800], [1990, 1150], [2240, 1560], [2480, 1790], [2700, 1700],
    [2860, 1480]
  ],
  "features": [
    {"type": "PEAK", "at_px": [1450, 655]},
    {"type": "TROUGH", "at_px": [2480, 1790]},
    {"type": "X_CROSSING", "at_px": [600, 1408]},
    {"type": "X_CROSSING", "at_px": [2150, 1412]},
    {"type": "Y_CROSSING", "at_px": [405, 1640]}
  ],
  "x_ticks": [
    {"value": 0, "at_px": [405, 1470]},
    {"value": 2, "at_px": [1230, 1490]},
    {"value": 4, "at_px": [2050, 1515]}
  ],
  "y_ticks": [
    {"value": 10, "at_px": [350, 880]},
    {"value": -10, "at_px": [345, 1930]}
  ],
  "x_label": "time (s)",
  "y_label": "velocity (m/s)",
  "labelled_by": "L1",
  "checked_by": "L2",
  "notes": "Strong glare top right. Line is broken near x = 3."
}
```

Each image is labelled by one person and checked by a second. Where the two disagree on a feature position by more than a few pixels, they agree a value and note it.

## 5. Metrics and how each is computed

All targets are starting points to be revised once first numbers exist. None has been measured.

| Metric | Definition and computation | Target |
|---|---|---|
| **Curve extraction success rate** | An image counts as a success when the outcome type matches `expected_outcome` and, for curves, the extracted curve covers at least 90 percent of the labelled x range and its mean vertical distance to the hand-clicked points is at most 3 percent of plot height. Rate = successes divided by images. Reported overall, per surface, and clean versus messy | Clean: all but one. Messy: at least 3 in 4 |
| **False curve rate** | Negative images for which any curve is returned, divided by negative images | 0. Any false curve is a release blocker, per PRD G4 |
| **Feature position error** | For each labelled feature, the distance to the nearest extracted feature of the same type, in normalised plot units. Reported as median and worst case, plus counts of missed features (no match within 0.10) and extra features | Median at most 0.03. No missed peak or trough on clean images |
| **Tick agreement rate** | Of images with at least two labelled ticks on an axis, the share of axes for which `ScaleReconciler` returns `VERIFIED` | Reported, no pass mark. A low rate is acceptable; a wrong number is not |
| **Verified-scale error rate** | Of axes marked `VERIFIED`, the share whose `min` or `max` differs from the value implied by the labels by more than 2 percent of the axis range | 0. Any wrong `VERIFIED` scale is a release blocker |
| **Photo-to-touch latency, by stage** | Monotonic timestamps logged at: shutter, preprocess done, axes done, curve done, features done, trace unlocked, tick reading done. Stage time = difference between neighbours. 10 runs per image on 5 images, model cold for the first run and warm after. Report median and worst case per stage and in total | Preprocess, axis and curve under 2 s. Features under 0.1 s. Tick reading under 12 s. Total under 20 s. Trace unlocked before tick reading finishes |
| **Touch-to-output latency** | Two parts. Software part: time from the touch event timestamp to the haptic call and to the audio parameter write, from in-app logs. End-to-end part: a second phone films the test phone in slow motion (240 frames per second or more) while a finger taps onto the line; count frames from first contact to the first audio sample in the recording's sound track, and to visible or audible motor onset. 20 taps per device | Under 50 ms end to end. Software part under 10 ms |
| **Energy per conversion** | Phone unplugged, screen brightness fixed, airplane mode. Read the battery charge counter before and after 20 conversions in a row; divide the drop by 20. Subtract an idle baseline measured for the same duration. Charge counters are coarse, so repeat three times and report the range | Reported. Used to compare builds and delegates, not as a pass mark |
| **Temperature** | Battery temperature and system thermal status sampled every 30 s during a 10 minute tracing session that follows 3 conversions. Record start, peak and end values, plus a subjective hand check | Thermal status stays below "moderate". No noticeable warmth increase during tracing alone |
| **Memory** | Peak memory during conversion and steady memory during tracing, from the Android profiler | Tracing memory returns to near the pre-conversion level, showing models were released |
| **Speech recognition accuracy** | A scripted list of 20 questions (10 Hindi, 10 English), spoken by 3 team members in a quiet room and with classroom-like noise. Count questions mapped to the correct intent | Reported. A wrong intent that produces a confident wrong answer is logged as a defect |

The golden-image runner writes one report per run: a summary table, a per-image row, and for each failure an overlay image showing the extracted curve over the photo.

## 6. Device matrix

Specific models are filled in when the phones are in hand. Nothing has been run on any of them.

| Slot | Device | Why it is in the matrix | Tests |
|---|---|---|---|
| D1 | Primary development phone (team-owned Android phone, model to be recorded) | Daily development | All levels |
| D2 | A second Android phone from a different maker (model to be recorded) | Vendor differences in haptics, audio and camera | Levels 3 and 4 |
| D3 | A phone without amplitude control, or D1 with the fallback forced on | Pulse-rate haptics path | Trace tests, TC-018 |
| D4 | iQOO 16 (finale only) | Target device; dual-axis motor, NPU | All level 3 and 4 tests again in the first hours of the finale |
| D5 | Emulator | UI state and accessibility scans only | Level 3, UI only. Never for haptics, audio latency or timing |

| Configuration axis | Values to cover |
|---|---|
| Android version | Minimum supported version (to be decided) and the newest available |
| Inference path | NPU where available, GPU, CPU |
| Audio output | Built-in speakers, wired earbuds, Bluetooth earbuds (expected to add latency; measure and decide whether to warn the user) |
| TalkBack | On and off |
| Network | Airplane mode for every run that is reported |
| Handedness setting | Right-handed and left-handed layout |
| System font size | Default and largest |
| Language | Hindi and English |

## 7. Accessibility testing with TalkBack

Full rules are in the accessibility design guidelines. The tests here check them.

| Check | Method |
|---|---|
| Launch to trace without sight | With TalkBack on and the screen hidden (screen curtain, or brightness at zero with a cover), a team member completes: open app, new graph, capture with spoken framing, wait for conversion, trace, ask a question, save, reopen, delete. Repeated on a build nobody on the team has memorised, where possible |
| Focus order | Swipe right through every screen; the order matches the reading order and nothing is skipped or visited twice |
| Labels | Every control announces a name, a role and a state. No "unlabelled button". Automated scan plus manual listen |
| Tracing surface | With TalkBack on, one finger moving on the tracing surface produces continuous vibration and tone with no explore-by-touch announcements or focus sounds. Controls outside it still behave as standard TalkBack controls |
| Entering and leaving the surface | TalkBack announces the tracing area once on entry with a usage hint. There is a reliable non-visual way to leave it |
| Speech clashes | App speech and TalkBack speech do not talk over each other. The tone lowers while either is speaking |
| State changes | "Converting", "curve ready", "numbers verified" or "numbers could not be read", and errors are all announced without the user having to hunt for them |
| System gestures | Tracing near the edges does not trigger back or home gestures |
| Large font and display size | At the largest settings no text is cut off and no control leaves the screen |
| Contrast | Text and control contrast checked with an accessibility scanner |
| Switch to another app and back | Tone and vibration stop on leaving; state is restored on return and announced |

These checks are run by team members first. They do not replace sessions with real screen reader users.

## 8. Failure-injection cases

Each case forces a fault and checks that the app degrades as the LLD error table says, with a spoken explanation and no guessed output.

| ID | Injected fault | Expected behaviour |
|---|---|---|
| FI-01 | Photo with no axes | Bounding-box fallback, relative scale, user told |
| FI-02 | Photo with two curves | `NoSingleCurve`, retake offered, nothing traced |
| FI-03 | Blank wall or blurred photo | `NoSingleCurve` or "no graph found", retake offered |
| FI-04 | OCR returns nothing | `RELATIVE_ONLY`, tracing unaffected |
| FI-05 | Vision-language model returns malformed JSON | Output rejected, `RELATIVE_ONLY` |
| FI-06 | The two readers return different tick values | `RELATIVE_ONLY`, sighted confirmation offered |
| FI-07 | Model file missing or fails to load | Tick reading skipped, tracing works, user told numbers are unavailable |
| FI-08 | Out-of-memory during inference (simulated by a memory hog or a forced exception) | No crash, tick reading skipped, tracing works |
| FI-09 | Tick reading exceeds its time budget | Tracing already unlocked; reading is cancelled or continues in the background as designed; user is told once |
| FI-10 | Accelerated delegate unavailable | Automatic CPU fallback, slower but correct |
| FI-11 | No amplitude control | Pulse-rate haptics |
| FI-12 | Vibration disabled in system settings, or do-not-disturb on | App detects it where possible and says so; audio still carries the shape |
| FI-13 | Media volume at zero | App says the sound is off, where detectable; vibration still works |
| FI-14 | Earbuds unplugged or Bluetooth drops mid-trace | Tone does not blast from the speaker at earbud volume; it pauses or resumes at a safe level |
| FI-15 | Microphone permission denied | Fixed question menu offered instead of push to talk |
| FI-16 | Camera permission denied | Spoken explanation and gallery import offered |
| FI-17 | Speech not recognised twice | Fixed question menu offered |
| FI-18 | Question outside the intent list | "I cannot answer that from this graph" |
| FI-19 | Corrupt saved graph file | That graph is reported as unreadable; the library still opens |
| FI-20 | Storage full on save | Spoken error; the current trace session is not lost |
| FI-21 | App sent to background during conversion, or screen rotated | Conversion completes or restarts cleanly; no stuck "converting" state |
| FI-22 | Incoming call during tracing | Tone and vibration stop; state restored afterwards |
| FI-23 | Low battery or thermal throttling | Slower conversion reported honestly; tracing still responsive |
| FI-24 | Two or more fingers on the tracing surface | Defined behaviour (first finger wins, or a spoken hint); no erratic output |
| FI-25 | Network enabled, then disabled, mid-session | No difference in behaviour |

## 9. Test cases

Priority: P0 must pass before any user session or demo; P1 should pass; P2 is useful.

| ID | Area | Scenario | Steps | Expected result | Level | Priority |
|---|---|---|---|---|---|---|
| TC-001 | Capture | Photograph a clean whiteboard graph | New graph, frame, capture | Spoken framing guidance; "graph found"; conversion starts | 4 | P0 |
| TC-002 | Capture | Import from gallery | Choose import, pick an image | Same pipeline as capture | 3 | P1 |
| TC-003 | Vision | Perspective correction | Run a skewed golden image | Plot rectangle rectified; curve extracted | 2 | P0 |
| TC-004 | Vision | Blackboard polarity | Run a chalk image | Ink is foreground; curve extracted | 2 | P0 |
| TC-005 | Vision | Single curve extraction on the golden set | Run the full runner | Success rates meet section 5 targets | 2 | P0 |
| TC-006 | Vision | No single curve | Run the negative images | `NoSingleCurve` every time; retake prompt; nothing traced | 2 | P0 |
| TC-007 | Features | Feature positions on the golden set | Run the full runner | Position error meets section 5 targets | 2 | P0 |
| TC-008 | Scale | Two readers agree | Image with clear printed ticks | `VERIFIED`; spoken numbers match the labels | 3 | P1 |
| TC-009 | Scale | Readers disagree | Inject a mismatched reader result | `RELATIVE_ONLY`; relative wording only | 1 | P0 |
| TC-010 | Scale | Teacher confirmation | Confirm candidate values on screen | `TEACHER_CONFIRMED`; numbers then spoken | 3 | P1 |
| TC-011 | Trace | Vibration on the line | Trace a known graph | Strongest on the line; fades by radius R; none beyond | 4 | P0 |
| TC-012 | Trace | Pitch follows curve height | Sweep left to right off the line | Pitch rises and falls with the curve regardless of finger height | 4 | P0 |
| TC-013 | Trace | Stereo pan | Sweep left to right with earbuds | Sound moves left to right smoothly | 4 | P0 |
| TC-014 | Trace | Axis crossing cue | Move the finger across each axis | Soft click at each crossing | 4 | P1 |
| TC-015 | Trace | Peak and trough cues | Approach a peak, then a trough | Distinct pattern for each; different from the line cue | 4 | P1 |
| TC-016 | Trace | Curve gap | Trace across a gap | Tone mutes in the gap and returns after it | 4 | P1 |
| TC-017 | Trace | Play mode | Start "Play" | Tone sweeps the whole curve in about 3 s | 4 | P1 |
| TC-018 | Trace | Haptic fallback | Force the no-amplitude path | Pulse rate rises nearer the line | 4 | P1 |
| TC-019 | Guide | Guide to peak | Start guide mode for the peak | Pulses quicken on approach; success pattern on arrival | 4 | P1 |
| TC-020 | Guide | Cancel guide | Cancel midway | Output stops; returns to tracing | 3 | P1 |
| TC-021 | Ask | Hindi question | Push to talk, ask where the peak is, in Hindi | Correct intent; answer spoken in Hindi | 4 | P1 |
| TC-022 | Ask | English question | Ask where it crosses zero | Correct intent; answer matches the model | 4 | P1 |
| TC-023 | Ask | Relative-only answer | Ask for a value on a `RELATIVE_ONLY` graph | Relative wording; no invented number | 1 | P0 |
| TC-024 | Ask | Unanswerable question | Ask something off topic | "I cannot answer that from this graph" | 3 | P0 |
| TC-025 | Ask | Numeral check | Feed a rephrasing with a changed number | Rejected; template used | 1 | P0 |
| TC-026 | Library | Save, reopen, delete | Save with a spoken name, close, reopen, delete | Graph identical on reopen; gone after delete | 3 | P1 |
| TC-027 | Offline | Airplane mode run | Enable airplane mode, run TC-001, TC-011, TC-021 | All pass | 4 | P0 |
| TC-028 | Offline | No network use | Inspect the manifest and observe traffic during a session | No network permission in the release build if feasible; no traffic | 3 | P1 |
| TC-029 | Performance | Photo-to-touch timing | Section 5 method | Meets stage and total targets, or the gap is recorded | 4 | P0 |
| TC-030 | Performance | Touch-to-output latency | Section 5 method | Under 50 ms target, or the gap is recorded | 4 | P0 |
| TC-031 | Performance | Trace unlocks before ticks | Convert an image with slow tick reading | Tracing available while numbers are pending | 3 | P0 |
| TC-032 | Performance | Energy and temperature | Section 5 method | Values recorded; thermal status below "moderate" | 4 | P2 |
| TC-033 | Accessibility | Launch to trace with TalkBack, screen hidden | Section 7 method | Completed without sighted help | 4 | P0 |
| TC-034 | Accessibility | Tracing surface under TalkBack | Trace with TalkBack on | Continuous output; no explore-by-touch interference | 4 | P0 |
| TC-035 | Accessibility | Labels and focus order | Automated scan plus manual swipe-through | No unlabelled controls; logical order | 3 | P0 |
| TC-036 | Accessibility | Left-handed layout | Switch the setting | Controls mirror; tracing unaffected | 4 | P2 |
| TC-037 | Accessibility | Largest font and display size | Set system sizes to maximum | No clipped text; all controls reachable | 4 | P1 |
| TC-038 | Robustness | Interruptions | Run FI-21 and FI-22 | Clean stop and restore | 4 | P1 |
| TC-039 | Robustness | Audio route change | Run FI-14 | No loud burst; safe resume | 4 | P0 |
| TC-040 | Demo | Full demo script, timed | Run the README demo steps end to end, 5 times in a row | 5 of 5 complete; timings recorded | 4 | P0 |

## 10. Pre-demo checklist

Run in full the evening before and again one hour before the demo. Any unchecked P0 item means the fallback demo path is used.

**Phone**

- [ ] Battery above 80 percent; charger and cable on the table.
- [ ] Airplane mode on. Wi-Fi and Bluetooth off, unless Bluetooth earbuds are part of the demo.
- [ ] Do-not-disturb set so that no call or notification interrupts, with vibration for the app still working. Verified by tracing after setting it.
- [ ] Media volume at the rehearsed level. System haptics enabled.
- [ ] Screen timeout extended. Auto-rotate locked.
- [ ] Phone is cool to the touch. No heavy app running in the background.
- [ ] Storage has free space. Old test graphs cleared from the library except the backup graphs.

**App**

- [ ] The installed build is the rehearsed build. Version noted.
- [ ] Models are on the device and load without a network. Checked by a cold start in airplane mode.
- [ ] One full conversion done within the last hour, so first-run delays are known.
- [ ] CPU fallback path checked once on this build.
- [ ] TC-040 passed 5 of 5 on this phone, in this room's lighting if possible.

**Stage**

- [ ] Own whiteboard and dark markers that are known to work, plus spares. Board cleaned.
- [ ] Lighting checked for glare at the position the photo will be taken from. A second position chosen in case.
- [ ] Screen mirroring to the big screen tested, including the overlay of finger position, vibration strength and pitch. A plan exists if mirroring fails (describe it aloud).
- [ ] On-screen stopwatch visible in the mirrored view.
- [ ] Blindfold and cleaned earbuds ready, or speaker volume checked for the hall.
- [ ] Hall noise checked against the push-to-talk question. Fixed question menu ready as the fallback.

**Fallbacks**

- [ ] Three saved graphs in the library, in case live capture fails.
- [ ] A second phone with the same build, charged.
- [ ] A short recorded video of a successful run, clearly labelled as a recording if it is shown.
- [ ] Agreed wording if something fails live: say what failed and what the app is designed to do in that case. No claim beyond what was shown.

**People**

- [ ] One person operates the phone, one speaks, one watches the clock. Roles rehearsed.
- [ ] Claims in the pitch checked against the documents: targets are called targets, and only measured numbers are called measurements.

## 11. Entry and exit criteria

| Gate | Criteria |
|---|---|
| Ready for the first user session | All P0 cases pass on D1. No crash in 10 consecutive trace sessions. TC-033 and TC-034 pass. Volume and vibration limits from the accessibility guidelines are in place |
| Ready for the prototype submission | Golden-image report generated and attached. Latency numbers recorded, whatever they are. Known failures listed |
| Ready for the finale demo | All P0 cases pass on D4. Pre-demo checklist complete. Fallbacks in place |

## 12. Defects and reporting

- Each defect gets an ID, the test case or image that exposed it, the device, the build, and a severity: S1 (wrong shape or wrong number presented as fact, crash, or anything unsafe for a user's hearing or comfort), S2 (feature unusable), S3 (works with a workaround), S4 (cosmetic).
- S1 defects block user sessions and demos.
- The golden-image report and the latency table are regenerated for every build that is shown to anyone outside the team, and kept with the build number, so that numbers quoted later can be traced to a build.

## 13. Open items

- Whether OpenCV-dependent tests can run on the JVM in the team's setup, or must run on a device.
- The exact tolerance values in section 5, to be set after the first runner output and then frozen.
- A practical way to measure haptic onset more precisely than slow-motion video.
- Minimum supported Android version.
- Whether Bluetooth audio latency is acceptable for tracing, or wired earbuds and speakers should be recommended.
