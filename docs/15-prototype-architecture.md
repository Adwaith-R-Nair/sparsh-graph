# Prototype architecture

*Status: describes the code at version 0.1.0 (19 December 2026). Everything here was read from the code or from [`BUILD_LOG.md`](../BUILD_LOG.md). The app builds and its tests pass on a laptop. Nothing has been run on a phone yet.*

This is a map of the code for a teammate who has not seen it. It says what exists today. The wider design that the prototype is a first step towards is in the [high-level design](03-high-level-design.md) and the [low-level design](04-low-level-design.md). Where those documents and this one disagree about the prototype, this one is right, because it was written from the code.

## 1. What the prototype is

One Android app, written in Kotlin, with one activity and a Jetpack Compose user interface. It is locked to landscape. It needs Android 12 or later (`minSdk` 31). The debug APK is 78.7 MB and is built for 64-bit ARM phones only. To run it on a laptop emulator, the Gradle property `-Pemulator` adds the x86_64 libraries.

What it does, end to end:

1. A photo of a hand-drawn graph comes in: from the phone's own camera app, from the gallery, or from one of four bundled test drawings. Four built-in practice shapes need no photo at all.
2. OpenCV finds the one curve in the photo and turns it into a `Scene`.
3. The student traces the curve with one finger. A tone gives the curve's height, stereo pan gives left and right, and vibration gets stronger in four bands as the finger nears the line.
4. Spoken one-word guidance helps a finger that has lost the line. Buttons ask fixed questions. A button speaks its name on the first tap and acts on the second, so it can be used without sight. Answers are spoken in Hindi or English.
5. A teacher can confirm the axis numbers. Until then no axis value is ever spoken.
6. The student can draw the curve back from memory and hear a similarity score.

What it does not have: voice input, an in-app camera, a vision-language model, a saved library of graphs, perspective correction, or support for more than one curve. Section 9 lists these.

## 2. Packages and what each owns

All app code is under `app/src/main/java/app/sparsh/graph/`. Paths below are relative to that folder unless they start with `app/` or `tools/`.

| Package or file | Owns | Android types allowed |
|---|---|---|
| `core/scene/` | The shared data model (`Scene.kt`), the one place that converts coordinates (`FrameMath.kt`), the structural checks (`SceneInvariants.kt`) and the built-in practice shapes (`FakeScenes.kt`) | No |
| `core/curve/` | Curve maths in one file, `CurveMath.kt`: interpolation, resampling, smoothing, peaks, crossings, distance measures, line fit, thinning | No |
| `core/extract/` | The parts of extraction that need no OpenCV: tunable values (`ExtractParams.kt`), joining ink pieces into one curve (`Chaining.kt`), column helpers (`Columns.kt`), line removal (`LineEraser.kt`) | No |
| `core/features/` | `FeatureFinder.kt`: peaks, troughs and x axis crossings of a curve | No |
| `core/gate/` | The number gate: fitting a scale to read ticks and deciding the scene state (`ScaleGate.kt`), the reasons shown on screen (`GateReason.kt`), parsing tick text (`TickText.kt`) | No |
| `core/qa/` | Questions and answers: the list of intents (`Intent.kt`), the rules that compute each answer (`Resolvers.kt`), every fixed sentence in Hindi and English (`Phrases.kt`), the movement description (`Describe.kt`) | No |
| `core/guide/` | `GuideEngine.kt`: the rules for spoken finger guidance | No |
| `core/trace/` | Mapping a finger position to a band, pitch, pan and landmark (`TraceMapper.kt`), the scene laid out for one screen size (`PreparedScene.kt`), every tunable trace value (`TraceConfig.kt`) | No |
| `core/score/` | `DrawBackScorer.kt`: the draw-back similarity score | No |
| `core/log/` | `StepLog.kt`: a short in-memory list of what the app did | No |
| `vision/` | The Android side of extraction: `HandCurveReader.kt` runs the pipeline off the main thread, `TickReader.kt` reads axis numbers with ML Kit, `Contracts.kt` holds the interfaces the app calls | Yes |
| `vision/pipeline/` | `CurvePipeline.kt`: the whole photo to `Scene` pipeline, written against OpenCV types only, so it also runs on a laptop | No (OpenCV only) |
| `capture/` | `PhotoLoader.kt`: decoding a photo from the camera, the gallery or the bundled assets | Yes |
| `trace/` | The real-time surface: `TraceView.kt` (touch), `TraceEngine.kt` (state), `ToneEngine.kt` (audio), `HapticRenderer.kt` (vibration), `SweepPlayer.kt` (the overview sound), `DiagnosticsReport.kt` | Yes |
| `speech/` | `Speech.kt`: text to speech output | Yes |
| `ui/` | The Compose screens: `HomeScreen.kt`, `TraceScreen.kt`, `TeacherScreens.kt` (fix axes and numbers, with the checks on what a teacher taps and types), `OtherScreens.kt` (retake and diagnostics), `PhotoCanvas.kt`, `Theme.kt` | Yes |
| `SessionViewModel.kt` | The state of one session: which screen, the current scene and photo, the number proposal, the last spoken sentence, and the tap-to-hear setting | Yes |
| `AppGraph.kt` | The few long-lived objects, built once at start. There is no dependency injection framework | Yes |
| `Flags.kt` | Three feature switches (section 8) | No |

The rule that `core/` has no `android.*` imports is what lets the unit tests run on a laptop with no phone and no emulator. The script `scripts/pre-commit` checks it.

```mermaid
flowchart TD
    UI["ui: Compose screens"]
    VM["SessionViewModel"]
    CAP["capture: PhotoLoader"]
    VIS["vision: HandCurveReader, TickReader"]
    PIPE["vision/pipeline: CurvePipeline (OpenCV)"]
    TR["trace: TraceView, TraceEngine, ToneEngine, HapticRenderer"]
    SP["speech: TtsSpeechOut"]
    CORE["core: scene, curve, extract, features, gate, qa, guide, trace, score, log (pure Kotlin)"]

    UI --> VM
    UI --> TR
    UI --> SP
    VM --> CAP
    VM --> VIS
    VM --> SP
    VIS --> PIPE
    PIPE --> CORE
    VIS --> CORE
    TR --> CORE
    UI --> CORE
    VM --> CORE
```

Every arrow into `core` goes one way. Nothing in `core` knows about the screens, the camera, OpenCV or ML Kit.

## 3. Data flow: photo to Scene to trace to speech

```mermaid
sequenceDiagram
    actor Teacher
    actor Student
    participant UI as Compose screens
    participant VM as SessionViewModel
    participant EX as HandCurveReader and CurvePipeline
    participant TE as TraceEngine
    participant OUT as Tone and vibration
    participant QA as Resolvers
    participant TTS as Text to speech

    Teacher->>UI: Take a photo, or pick one
    UI->>VM: loadUri or loadSample
    VM->>VM: Decode the photo on the IO dispatcher
    VM->>EX: extract on the Default dispatcher
    EX-->>VM: Scene in state SHAPE_ONLY, or a retake reason
    VM-->>UI: Show the trace screen, or the retake screen
    UI->>TTS: Opening hint, spoken once
    Student->>UI: One finger on the trace surface
    UI->>TE: onFinger for every touch event
    TE->>OUT: Pitch, pan, gain and vibration band
    OUT-->>Student: Tone and vibration
    Student->>UI: Press a question button
    UI->>QA: answer for this intent and scene
    QA-->>UI: A sentence in Hindi and in English
    UI->>TTS: Speak it
    TTS-->>Student: Spoken answer
```

Step by step, with the code that does each part:

1. **Photo in.** `ui/HomeScreen.kt` starts the camera app or the photo picker. `capture/PhotoLoader.kt` decodes the result into a bitmap, with the long side capped at 2400 pixels.
2. **Extraction.** `SessionViewModel.extract` calls `AppGraph.extractor`, which is a `HandCurveReader`. It turns the bitmap into an OpenCV matrix and calls `CurvePipeline.run`. The steps inside the pipeline:
   - shrink to a working image with a long side of 1200 pixels and make it grey;
   - stop with "too dark" if even the brightest part of the photo is dark;
   - turn it into black and white (chalk on a dark board is inverted first, and uneven light is flattened);
   - if the page is turned by between 0.5 and 15 degrees, rotate it upright. Only rotation is corrected, not perspective;
   - find the two axes as long straight lines;
   - erase axes, rulings and grid lines with `LineEraser`, along rows and then along columns;
   - find the connected pieces of ink that are left and let `Chaining.pick` join them into one curve. It refuses when no curve spans at least 40 percent of the x axis length (or of the image width when no x axis was found), and when a second curve more than 80 percent as wide lies over the same stretch. A clearly shorter second curve is dropped without a message;
   - thin the chosen curve to one pixel, take one height per column, and fill small gaps;
   - build the `Frame`, resample and smooth the curve, and find peaks, troughs and crossings with `FeatureFinder`;
   - build the `Scene` with state `SHAPE_ONLY` and run `SceneInvariants.validate` on it.
3. **Result.** A good result is `ExtractResult.Ok` with the scene, the photo to show (turned upright if the pipeline turned it) and the time each stage took. A failure is `ExtractResult.Retake` with one of four reasons: `TOO_DARK`, `NO_CURVE_WIDE_ENOUGH`, `TWO_SIMILAR_CURVES` or `INTERNAL_ERROR`. The retake screen offers "Try another photo" and "Fix axes by tapping". When a photo cannot be read, the previous graph is cleared, so it cannot be traced by mistake.
4. **Trace.** `ui/TraceScreen.kt` hosts a `TraceView`. For every touch event the view calls `TraceEngine.onFinger`. The engine asks `TraceMapper.map` for the band, pitch, pan and nearest landmark, then sets three numbers on the tone engine and one band on the haptic renderer.
5. **Guidance.** The same finger event goes to `GuideEngine.onFinger`. It tells the screen when to say one word.
6. **Questions.** Each question button maps to one `Intent`. With tap-to-hear on and TalkBack off, the first tap only speaks the button's name, and a second tap on the same button within 4 seconds uses it (`press` in `ui/TraceScreen.kt`). "Stop" always acts on the first tap. `Resolvers.answer` computes the answer from the scene and the last finger position. `SessionViewModel.say` speaks it, keeps it for the on-screen line, and adds it to the step log.
7. **Numbers.** A press and hold on the "Teacher" button opens the teacher menu. "Check the numbers" there opens `NumbersScreen` in `ui/TeacherScreens.kt`. Section 7 describes the gate.
8. **Fix axes.** "Fix axes" in the teacher menu lets the teacher tap three points on the photo: where the axes cross, the right end of the x axis, the top end of the y axis. `axisTapsProblem` refuses taps that cannot be a pair of axes (for example three taps on one spot). After "Use these points", extraction runs again with the taps as a hint.

### What the trace output means in numbers

These are the starting values in `core/trace/TraceConfig.kt`. None has been tuned on a phone.

| Output | Rule |
|---|---|
| Pitch | 220 Hz at the bottom of the plot to 880 Hz at the top (two octaves), taken from the curve's height at the finger's x position, not from the finger's own height |
| Stereo pan | Full left at the left edge of the plot, full right at the right edge |
| Vibration band | Band 4 within 2.5 mm of the line, band 3 within 5 mm, band 2 within 8 mm, band 1 within 12 mm, band 0 beyond that. A band is held until the finger is 1.2 times its radius away, and a new band must last 40 ms before it is sent to the motor |
| Loudness | Quietest in band 0, loudest in band 4. Silent in a gap in the line and outside the plot |
| Landmark | Within 4 mm of a peak, trough or crossing: a short vibration cue. A peak also gives a high blip and a trough a low blip |
| Edge | One short vibration click when the finger leaves the plot |

On a phone whose motor has amplitude control, the four bands are four strengths. On a phone without it, they are four pulse rates. The Diagnostics screen says which one the phone uses.

## 4. The Scene model and its two coordinate systems

`core/scene/Scene.kt` is the one data model every part shares. A `Scene` holds:

- `frame`: where the plot is in the photo, and the axis values if known;
- `elements`: the curve as one or more `PathEl` with role `CURVE` (more than one when the line has a gap), and the landmarks as `PointEl` with role `PEAK`, `TROUGH` or `X_CROSSING`;
- `state`: `VERIFIED`, `SHAPE_ONLY` or `RETAKE`.

The model also has types for bar charts and node-link diagrams (`BARS`, `NODELINK`, `RegionEl`, `EDGE`). Nothing produces them. Only graphs with one curve are read.

There are two coordinate systems, and mixing them up is the easiest mistake to make in this code.

| System | Range | y direction | Used for | Types |
|---|---|---|---|---|
| Normalised plot coordinates | 0 to 1 in x and in y | Up | Every curve point and landmark, all trace maths, all answers | `Pt`, `RectN` |
| Working-image pixels | 0 to the working image size (long side 1200) | Down | The plot rectangle, the ticks read by text recognition, everything inside the pipeline | `RectPx`, `Frame.plotPx`, `Tick` |

A third size appears at the edges: display-photo pixels, which are the pixels of the photo shown on screen. `Frame.workScale` is the number of working pixels per display-photo pixel, and is at most 1.

`core/scene/FrameMath.kt` is the only place that converts:

- `xN` and `yN`: working pixel column or row to normalised;
- `col` and `row`: normalised to working pixel;
- `photoX` and `photoY`: working pixel to display-photo pixel;
- `valueX` and `valueY`: normalised position to an axis value, or null when that axis has no values.

The plot rectangle is the box of the axes joined with the box of the curve, so no curve point can fall outside 0 to 1. When no axes are found, it is the box of the curve alone. `Frame.xAxisYN` and `Frame.yAxisXN` say where the axes sit inside the plot, or are null when an axis was not found.

`SceneInvariants.validate` returns a list of problems, empty when the scene is sound. It checks that ids are unique, that every point is inside 0 to 1, that each curve's x values strictly increase, and that a `VERIFIED` scene has two teacher-confirmed axes. The pipeline runs it on every scene it builds and reports `INTERNAL_ERROR` if anything is wrong.

The trace screen adds one more mapping, from normalised coordinates to screen pixels and millimetres, in `core/trace/PreparedScene.kt`. It is built once when a scene is attached to a view. Distances to the line are measured in millimetres, so the bands feel the same size on different screens.

## 5. Threading

| Thread | What runs on it | Code |
|---|---|---|
| Main thread | Compose, touch events, `TraceEngine`, `TraceMapper`, `GuideEngine`, the haptic renderer (through a main-thread `Handler`), all view model state | `trace/TraceView.kt`, `trace/TraceEngine.kt`, `trace/HapticRenderer.kt` |
| Audio thread | One dedicated thread named `tone`, at urgent audio priority. It writes float stereo samples to a low-latency `AudioTrack` | `trace/ToneEngine.kt` |
| Extraction dispatcher | `Dispatchers.Default`. The whole OpenCV pipeline runs here, once per photo. The reading of axis numbers for the teacher also starts here | `vision/HandCurveReader.kt`, `SessionViewModel.proposeTicks` |
| IO dispatcher | Decoding the photo file | `SessionViewModel.loadWith` |
| Library threads | Text to speech and the ML Kit recognisers do their own work inside their own engines | `speech/Speech.kt`, `vision/TickReader.kt` |

How the main thread and the audio thread talk: the tone engine exposes a few volatile fields (`freq`, `gain`, `pan`, `duck`). The main thread writes them. The audio loop reads each one once per burst and smooths pitch and gain over a few milliseconds, so a jump in the value does not click. There is no lock and no queue between the two threads.

The trace path must not allocate memory per finger event, because a pause for garbage collection would be felt as a stutter. `TraceMapper.map` writes into one reused `TraceFrame`. `GuideEngine.onFinger` keeps its state in plain fields. The finger listener on the view is a `fun interface`, so its arguments are not boxed. The one allocation on the path is the small `PresenterState` object for the finger dot and the status text, and it is published at most about 30 times a second.

While the app speaks, the tone is turned down ("ducked") to 0.15 of its level instead of being stopped.

## 6. Screens

`SessionViewModel.screen` holds one of six values, and `MainActivity.kt` shows the matching composable.

```mermaid
stateDiagram-v2
    [*] --> HOME
    HOME --> TRACE: Practice shape opened
    HOME --> TRACE: Photo read
    HOME --> RETAKE: Photo not read
    HOME --> DIAGNOSTICS: Diagnostics
    DIAGNOSTICS --> HOME: Back
    RETAKE --> HOME: Try another photo
    RETAKE --> FIX_AXES: Fix axes by tapping
    TRACE --> NUMBERS: Teacher menu, check the numbers
    TRACE --> FIX_AXES: Teacher menu, fix axes
    NUMBERS --> TRACE: Confirm or shape only
    NUMBERS --> FIX_AXES: Fix axes
    FIX_AXES --> TRACE: Curve read again
    FIX_AXES --> RETAKE: Still not read
    TRACE --> HOME: Teacher menu, close this graph
    TRACE --> HOME: Back twice
```

On the trace screen the back gesture must be made twice within 4 seconds to leave. The first one gives a vibration cue and speaks "Go back once more to leave." This is so a stray swipe while tracing does not throw the student out.

How the trace screen is laid out (`ui/TraceScreen.kt`):

- The trace surface fills the left of the screen. Nothing is drawn over it. A thin status bar sits above it, and the last sentence the app spoke sits in a bar below it.
- A panel of buttons, 284 dp wide, is on the right, after a 12 dp gap with nothing in it. The panel never scrolls. "Stop" is always in its top left corner and "Teacher" in its top right.
- The other buttons are on two pages. The first page: "Play sound", "Describe graph", "Highest point", "Lowest point", "Where am I", "Guide me", "My turn to draw" and "More questions". The second page: "Crosses x axis", "How many peaks", "Up or down", "Value at finger", "Way to the peak" and "First questions".
- A tap on "Teacher" only speaks "This button is for the teacher." The words "hold to open" are printed on the button, not spoken. A press and hold opens a sight check: find the number shown, among three, twice in a row. It does not say which round was wrong, its numbers are hidden from a screen reader, and after two failed checks the next one has to wait. Then a menu opens with "Check the numbers" and "Fix axes" (both only for a photo), "Close this graph" and "Cancel". It closes by itself after 45 seconds. This keeps a student from opening the teacher's screens by accident. It is a hurdle, not a lock: somebody who wants to get past it by luck can.

Tap-to-hear is a setting on the home screen, on by default (`SessionViewModel.tapToHear`). It is for a student who cannot see the buttons and has no screen reader running. When TalkBack's touch exploration is on, the app does not add its own first tap, because TalkBack already speaks a button on touch and uses it on a double tap.

## 7. The number gate

The rule: **the app never speaks an axis value unless a teacher has confirmed both axes.** The reasoning is in [ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md).

```mermaid
flowchart TD
    A["Photo read: Scene.state = SHAPE_ONLY"] --> B["Teacher opens the numbers screen"]
    B --> C["TickReader reads numbers near each axis (ML Kit, Latin then Devanagari)"]
    C --> D["ScaleGate.fitAxis: straight-line fit per axis"]
    D --> E{"Both fits good enough to show?"}
    E -- "yes" --> F["Fields are filled with the proposal (confirmedBy = null)"]
    E -- "no" --> G["Screen says the numbers were not read reliably. Only an axis with a good fit is filled in"]
    F --> H{"Teacher presses"}
    G --> H
    H -- "Confirm these numbers" --> I["Both AxisCal get confirmedBy = TEACHER"]
    I --> J["ScaleGate.decide returns VERIFIED"]
    H -- "Shape only, no numbers" --> K["Axis values cleared. State stays SHAPE_ONLY"]
    J --> L["Resolvers.numbersAllowed is true: answers may include axis values"]
    K --> M["Answers use everyday fractions only"]
```

Where the rule is enforced:

| Place | What it does |
|---|---|
| `CurvePipeline.run` | Every scene read from a photo starts as `SHAPE_ONLY` with no axis values |
| `ScaleGate.propose` in `core/gate/ScaleGate.kt` | A proposal from text recognition has `confirmedBy = null` |
| `SessionViewModel.confirmNumbers` | The only place in the app that writes `Source.TEACHER`. It is called only by the "Confirm these numbers" button |
| `parseAxisValue` and the checks in `NumbersScreen`, in `ui/TeacherScreens.kt` | The button is enabled only when all four fields hold a number and the two values of each axis differ. "1,000" is refused, so it cannot be read as 1 |
| `ScaleGate.mismatchedTicks` and `needsSecondLook` | A typed scale that disagrees with the numbers read from the paper needs a second, separate press |
| `ScaleGate.decide` | Returns `VERIFIED` only when both axes have `confirmedBy == Source.TEACHER` |
| `Resolvers.numbersAllowed` in `core/qa/Resolvers.kt` | True only when `scene.state == VERIFIED`. Every answer that could contain an axis value asks it first |
| `SceneInvariants.validate` | Reports a `VERIFIED` scene that does not have two teacher-confirmed axes |

When numbers are not allowed, the answer gives a position in one of nine everyday bands ("near the left edge", "about a third of the way across", "about halfway up"). "Value at finger" also says first that a teacher has not checked the numbers on this graph yet. The trace screen shows a line of text with the reason, taken from `core/gate/GateReason.kt`: a practice shape, no axes found, too few numbers read, numbers that do not agree, or not yet confirmed.

Tests that prove it. All but the last are in `app/src/test/java/app/sparsh/graph/core/`:

| Test | What it proves |
|---|---|
| `qa/ResolversTest.shapeOnlyNeverSpeaksADigit` | For every practice shape and every intent, the Hindi and the English answer contain no digit |
| `qa/ResolversTest.ocrProposalAloneDoesNotUnlockNumbers` | Axis values from text recognition, without a teacher, do not unlock numbers, and the "Value at finger" answer starts with the refusal sentence |
| `qa/ResolversTest.verifiedSpeaksNumbers` | With two teacher-confirmed axes, the answer does contain the value |
| `gate/ScaleGateTest.decideRules` | Only teacher plus teacher gives `VERIFIED`. One axis, a proposal, or text recognition on both axes gives `SHAPE_ONLY` |
| `gate/ScaleGateTest.cleanTicksGiveACandidateAndTheRightRange` | A good fit is a candidate, and the proposal it makes has `confirmedBy` null |
| `scene/SceneInvariantsTest.brokenScenesAreReported` | A scene marked `VERIFIED` without teacher-confirmed axes is reported as broken |
| `TeacherInputTest` in `app/src/test/java/app/sparsh/graph/ui/` (not under `core/`) | What a teacher types or taps is refused when unsafe: a thousands separator, words, empty text, three taps on one spot, taps in the wrong order |

Two limits of the gate as built, for whoever changes it next:

- The gate is one check on `scene.state`. `Resolvers.numbersAllowed` does not look at `confirmedBy` again, and `SceneInvariants.validate` is not run after the teacher confirms. Any new code that builds a `Scene` with state `VERIFIED` by another route would pass. Keep `confirmNumbers` the only writer.
- The gate covers axis values. It does not cover counts ("There are two peaks") or the draw-back score ("Match 80 percent"), which are spoken in any state. The digit test covers the answers from `Resolvers`, not the draw-back sentence.

## 8. Feature flags

`Flags.kt` holds three compile-time switches. All three are on in 0.1.0. Changing one needs a rebuild.

| Flag | On means | Off means |
|---|---|---|
| `GUIDED_TRACE` | Spoken finger guidance: the "Guide me" start finder, and one rescue word when the finger has been off the line for about a second. "Stop" silences the guidance for the finger that is down; the rescue word can come again at the next touch | The "Guide me" button is disabled and no guidance word is spoken |
| `SAY_AND_SHOW` | A line of text below the trace surface shows the last sentence the app spoke, for a sighted helper | No such line |
| `PRESENTER_CHIPS` | A short text in the status bar shows the current band, pitch and mode, for demo recordings | No such text |

Extraction values can also be changed without touching code. `vision/ExtractParamsLoader.kt` reads an optional file `app/src/main/assets/extract_params.json` when the app starts. The file does not exist in 0.1.0, so the defaults in `core/extract/ExtractParams.kt` are used.

## 9. What is not in the prototype

| Planned in the design documents | In 0.1.0 | Record |
|---|---|---|
| Spoken questions with offline speech recognition | Buttons only | [ADR 0011](adr/0011-buttons-instead-of-voice-input.md) |
| Two automatic readers that must agree before numbers are spoken | One reader that only proposes, then a teacher confirms | [ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md) |
| In-app camera with framing guidance | The phone's own camera app, the gallery, or bundled test drawings | [ADR 0010](adr/0010-system-camera-app-for-capture.md) |
| Vision-language model, language model for phrasing | None. No model beyond ML Kit text recognition | [ADR 0004](adr/0004-deterministic-question-answering.md), [ADR 0007](adr/0007-load-models-on-demand.md) |
| Perspective correction of the page or board | Rotation only, between 0.5 and 15 degrees | [ADR 0001](adr/0001-deterministic-curve-extraction.md) |
| Guide pulses that quicken near the target | One spoken direction word at a time | [ADR 0006](adr/0006-pitch-follows-curve-not-finger.md) |
| A saved library of graphs | None. One graph at a time, in memory | |
| More than one curve | Refused with "Two curves were found" | |

A few pieces of unused code are left from the plan and can confuse a first reading: `core/qa/IntentMatcher.kt` (Hindi keywords to intents, used only by tests), `SpeechIn` and `NoSpeechIn` in `speech/Speech.kt`, `FakeExtractor` in `vision/Contracts.kt`, `ToneOut.muted` and `TraceEngine.suppressed`.

## 10. Tests: where they live and how to run them

Run all commands from the repository root. The build needs JDK 25 and Android SDK platform 37.1 with build tools 36, with the SDK path in `local.properties` as `sdk.dir=...` or in `ANDROID_HOME`.

| Kind | Where | Needs | Command |
|---|---|---|---|
| Unit tests (23 files) | `app/src/test/java/` | A laptop. No phone, no emulator, no OpenCV | `./gradlew :app:testDebugUnitTest` |
| Vision tests | `app/src/visionTest/kotlin/`, run by the small project in `tools/vision-check/` | A laptop. Desktop OpenCV is downloaded by Gradle | `./gradlew -p tools/vision-check test` |
| Photo benchmark (about 600 drawn photos) | Same folder, `RobustnessBenchmarkTest.kt` | A laptop, a few minutes | `./gradlew -p tools/vision-check bench` |
| Screen tests | `app/src/androidTest/` | A phone, or an emulator with `-Pemulator` | `./gradlew :app:connectedDebugAndroidTest` |
| Lint | Whole app | A laptop | `./gradlew :app:lintDebug` |
| Build the APK | | A laptop | `./gradlew :app:assembleDebug` |
| On a phone | By hand | A phone with Android 12 or later | [Testing on a phone](16-testing-on-a-phone.md) |

What each kind covers:

- **Unit tests** cover the checks on teacher input in `ui/TeacherScreens.kt` and everything in `core/`: curve maths, scene rules, trace mapping, the trace engine with a fake tone and a fake vibration, the guidance rules, question answers, the number gate, feature finding, chaining, line erasing and draw-back scoring. `TraceEngineTest` lives in `core/trace/` in the test tree although `TraceEngine` itself is in the `trace/` package.
- **Vision tests** run the real `CurvePipeline` on test photos that the test code draws itself (`Sketch.kt`): plain paper, ruled paper, graph paper, chalk on a dark board, a page turned 5 degrees, a curve drawn in four strokes, two curves (must be refused), axes only (must be refused), a nearly black photo (must be refused), a line dropped from a peak to the x axis, a word beside the end of the curve, a tangent, a dying wave. The build log has the current count. Each run writes pictures of every stage and a `results.txt` to `tools/vision-check/build/vision-debug/`. One extraction value can be tried over the whole set with `-Dparams=`, for example `./gradlew -p tools/vision-check test -Dparams=threshC=15`.
- These photos are computer-made drawings, not photographs. Passing means the code runs and the geometry is right. It does not mean the starting values suit real paper, real light or a real phone camera.
- **Screen tests** drive the real app on an emulator or a phone: opening drawings and practice shapes, every question before and after a teacher confirms, the sight check, the numbers screen, touch on the trace surface, and 160 photos read in a row. They were added after 0.1.0 and have run on an emulator only. They cannot judge how vibration feels or how the voice sounds.
- **The photo benchmark** scores the extraction on harder drawn photos: shadows, tilt, blur, glare, perspective, clutter and several pens. It counts correct curves, honest refusals and wrong curves that were accepted. The last number matters most.

Counts and results, with dates, are in the [build log](../BUILD_LOG.md).

## 11. Related documents

- [Testing on a phone](16-testing-on-a-phone.md): the first on-device checks.
- [Decision records](adr/README.md): why the prototype is built this way.
- [`BUILD_LOG.md`](../BUILD_LOG.md): what was built and measured, with dates.
- [`CONTRIBUTING.md`](../CONTRIBUTING.md): commit convention and code rules.
- [`CHANGELOG.md`](../CHANGELOG.md): what each version contains.
