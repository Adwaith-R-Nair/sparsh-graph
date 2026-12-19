# Sparsh Graph

**From the teacher's marker drawing to a blind student's fingertip in 20 seconds.**

![Status: prototype in progress](https://img.shields.io/badge/status-prototype%20in%20progress-0b6e6e)
![Platform: Android](https://img.shields.io/badge/platform-Android-3b3fa8)
![Runs offline](https://img.shields.io/badge/AI-on%20device%2C%20offline-0b6e6e)
![Track: Smart Education](https://img.shields.io/badge/iQOO%20Builders%20Cup-Smart%20Education-c77a0a)

The teacher photographs a hand-drawn graph. Seconds later, a blind student traces its shape on the phone screen with one finger: vibration marks the line, pitch gives height, stereo sound gives position. Fully offline, on one phone.

![How Sparsh Graph works: photograph, convert on the phone, trace by touch](docs/assets/how-it-works.svg)

> **Status:** prototype in progress for the iQOO Builders Cup, India Edition (track: Smart Education). The Android app is in `app/` and builds into an APK; see [Prototype status](#prototype-status) for exactly what is built, what is tested and what is not. The design documents describe the full idea, which is wider than the prototype. Timings such as "20 seconds" are design targets, not measurements.

## Contents

- [Prototype status](#prototype-status)
- [Build and run](#build-and-run)
- [The problem](#the-problem)
- [What the app does](#what-the-app-does)
- [What the student feels and hears](#what-the-student-feels-and-hears)
- [What the phone does](#what-the-phone-does)
- [Architecture](#architecture)
- [What is new](#what-is-new)
- [Build plan](#build-plan)
- [The live demo](#the-live-demo)
- [Impact and sustainability](#impact-and-sustainability)
- [Known limits](#known-limits)
- [Documentation](#documentation)
- [Repository layout](#repository-layout)

## Prototype status

What the prototype is built to do, in the order a user meets it. Which of these steps have been run on a real phone is tracked in the [build log](BUILD_LOG.md), not claimed here.

1. **Photo in.** Take a photo with the phone's own camera app, pick one from the gallery, or open a bundled test drawing (computer made, labelled as such). Built-in practice shapes let the trace be tried with no photo at all.
2. **Curve out.** Classical computer vision (OpenCV) finds the plot area and one hand-drawn curve. No generative model touches the shape.
3. **Trace.** One finger on the screen: vibration gets stronger in bands as the finger nears the line, pitch follows the height of the line, stereo pan follows left and right.
4. **Guidance.** If the finger is lost for a moment, the phone says one word: up, down, left or right. "Guide me" leads the finger to the start of the line.
5. **Questions.** Large buttons that never move ask fixed questions (highest point, lowest point, crossings, how many peaks, rising or falling here, where am I). Answers are spoken in Hindi when the phone has an offline Hindi voice, otherwise in English.
6. **Numbers only after a teacher confirms.** Axis numbers read from the photo are only a suggestion shown to the teacher, as marks on the labels the app found. The teacher types the number written at each mark. Until both axes are confirmed, the app refuses to speak any number and says why.
7. **Draw it back.** The student draws the curve from memory and gets a similarity score.

Different from the design documents, on purpose, to keep the prototype honest and small:

- Questions are asked with buttons, not by voice. Speech recognition is not in the prototype.
- Axis numbers are read by one text reader (ML Kit) and confirmed by a person. There is no vision-language model in the prototype.
- Single-curve graphs only.

What has and has not been checked is recorded in the [build log](BUILD_LOG.md). The logic that needs no phone (curve maths, trace mapping, guidance rules, question answers, the number gate, draw-back scoring) is covered by unit tests that run on a laptop. Behaviour that needs a real phone (vibration strength, audio delay, the camera hand-off, the Hindi voice) is listed there as checked only once someone has run it on a device.

## Build and run

Built with JDK 25 and the Android SDK (platform 37.1, build tools 36); other JDK versions have not been tried. Put the SDK path in `local.properties` as `sdk.dir=...` or set `ANDROID_HOME`.

```
./gradlew :app:testDebugUnitTest     # unit tests, no phone needed
./gradlew :app:assembleDebug         # APK at app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The phone needs Android 12 or newer. The installed app holds one Android permission, vibration. Network access is removed from the build, and the photo step is handed to the phone's own camera app. Images in `app/src/main/assets/samples/` appear on the home screen. The ones shipped today are computer-made test drawings, not real photos.

The curve extraction can also be run on a laptop with no phone:

```
./gradlew -p tools/vision-check test    # result pictures in tools/vision-check/build/vision-debug
./gradlew -p tools/vision-check bench   # about 600 harder computer-made photos, a few minutes
```

## The problem

Graphs are how maths and science are taught, and they are drawn live on the board. For a blind student that moment is lost. Tactile graphics need special equipment and preparation in advance, so the graph the class is discussing right now is usually skipped for the one student who cannot see it.

**Who has it:** blind and low-vision students in secondary maths and science classes, and the teachers who have no quick way to include them.

Read more in the [problem statement](docs/01-problem-statement.md).

## What the app does

This section and the ones after it describe the full design. Steps that are not in the prototype yet are marked *(planned)*. What exists today is listed in [Prototype status](#prototype-status).

1. **Capture.** The teacher or the student photographs a single-curve graph from the board, a notebook or a textbook.
2. **Convert.** The phone extracts the curve and reads the axes, on the device. Target: under 20 seconds from photo to touch.
3. **Trace.** The student moves one finger over the screen. Vibration grows stronger near the line, pitch rises with height, and stereo sound shifts left to right. In the prototype, "Guide me" speaks directions that lead the finger to the start of the line. Guide pulses that lead to a peak or a crossing are *(planned)*.
4. **Ask.** The student presses a question button, for example "Highest point", and hears the answer in Hindi or English. Asking aloud is *(planned)*.

```mermaid
journey
    title A graph lesson for a blind student
    section Today
      Teacher draws a graph on the board: 3: Teacher
      Class discusses the shape: 1: Student
      Student waits for a description or is skipped: 1: Student
    section With Sparsh Graph
      Teacher photographs the board: 4: Teacher
      Phone converts the graph offline: 4: Phone
      Student traces and finds the peak: 5: Student
      Student asks a question aloud: 5: Student
```

### Why tracing, and not just a spoken description

An AI description tells the student what the graph says. Tracing lets the student find the peak, feel the slope and locate the crossing with their own finger, which is the skill the lesson is teaching. Sparsh Graph offers both: touch first, questions when needed.

## What the student feels and hears

![Tracing cues: vibration on the line, pitch for height, stereo for left to right, distinct cues for peaks and axis crossings](docs/assets/trace-cues.svg)

| Cue | Meaning |
|---|---|
| Vibration, stronger or weaker | How close the finger is to the line |
| Pitch of a continuous tone | Height of the curve at the finger's horizontal position |
| Stereo position of the tone | Where the finger is from left to right |
| A distinct short pattern | The finger has reached a peak or a trough |
| One long buzz | The line crosses the x axis here |
| One short vibration | The finger has left the graph |
| A soft click *(planned)* | The finger has crossed an axis |
| Quickening pulses *(planned)* | The finger is getting closer to the feature it asked for. The prototype speaks directions instead |

The full cue vocabulary, gestures and spoken phrases are in the [interaction design](docs/10-interaction-design.md).

## What the phone does

| Phone feature | Role |
|---|---|
| Rear camera | Captures the drawing from the board or the page |
| Touchscreen | The canvas the finger traces on |
| Linear haptic motor | Amplitude-driven vibration that marks the line |
| Stereo speakers or earbuds | Pitch for height, pan for left-right position |
| Microphone *(planned)* | Spoken questions in Hindi |
| NPU / GPU *(planned)* | Runs the vision-language and speech models offline |

Camera, touch surface and actuator in one device do the job of an embossing machine, in the classroom, during the lesson.

### On-device AI

| Job | How |
|---|---|
| Curve extraction | Classical computer vision (OpenCV). Deterministic: no generative model touches the shape, so it cannot be invented. |
| Axis and tick reading | In the prototype: an on-device text reader (ML Kit) proposes the numbers, and a teacher confirms them before any number is spoken; otherwise the trace runs on a relative scale. Planned: an on-device vision-language model (Gemma on LiteRT) as a second reader. |
| Questions and answers | In the prototype: fixed questions on buttons, answers computed by rules from the extracted curve, spoken by the phone's text to speech. Planned: offline Indic speech recognition (sherpa-onnx with AI4Bharat models) so questions can be asked by voice. |

No network is needed and no image leaves the phone.

## Architecture

```mermaid
flowchart TD
    subgraph CAP["Capture"]
        CAM["Camera capture and framing guidance"]
    end
    subgraph CONV["Conversion pipeline, runs once per photo"]
        PRE["Preprocessor"]
        AXD["Axis detector"]
        CUR["Curve extractor: OpenCV, deterministic"]
        SCL["Scale readers: VLM and OCR must agree"]
        FEA["Feature finder: peaks, troughs, crossings"]
    end
    GM[("Graph model")]
    subgraph EXP["Exploration, real time"]
        TRE["Trace engine"]
        HAP["Haptic renderer"]
        TON["Tone renderer: pitch and stereo pan"]
    end
    subgraph ASK["Ask"]
        ASR["Offline speech recognition"]
        RES["Deterministic resolvers"]
        TTS["Text to speech"]
    end

    CAM --> PRE --> AXD --> CUR --> FEA --> GM
    AXD --> SCL --> GM
    GM --> TRE
    TRE --> HAP
    TRE --> TON
    ASR --> RES --> TTS
    GM --> RES
```

From photo to first touch, the curve and the axis numbers are worked out in parallel, so the student can start tracing the shape before the numbers are verified:

```mermaid
sequenceDiagram
    actor Teacher
    actor Student
    participant UI as App UI
    participant CV as Vision pipeline
    participant SC as Scale readers
    participant TR as Trace engine

    Teacher->>UI: Take photo
    UI->>CV: Extract curve
    UI->>SC: Read axes and ticks
    Note over CV,SC: Both run in parallel
    CV-->>UI: Ordered points
    UI->>Student: "Graph ready"
    Student->>TR: Finger moves on screen
    TR-->>Student: Vibration, pitch, stereo pan
    SC-->>UI: Scale verified, or relative only
```

Four design rules shape everything else:

1. **The shape is never generated.** A generative model never draws or alters the curve.
2. **Numbers are verified or not spoken.** In the prototype a sighted person must confirm both axes. A second independent reader is *(planned)*.
3. **Offline by construction.** Every component runs on the phone.
4. **Heavy work is brief.** Models run once per capture and are released; tracing itself is a light workload.

More diagrams (conversion pipeline with failure branches, scale verification, trace loop, question answering, app states, data model, threads) are in the [diagram gallery](docs/diagrams.md). The reasoning behind each rule is recorded in the [architecture decision records](docs/adr/README.md).

## What is new

Exploring graphs by touch and sound is established accessibility research, and tools exist in which a teacher photographs the board and then authors the touch and sound layer by hand. We build on that work. What we did not find is the combination below:

- **Automatic conversion.** A photo of a hand-drawn curve becomes a touch and sound trace with no manual tracing or sighted authoring step.
- **Fully offline** on an ordinary phone.
- **Questions answered in an Indian language** from the extracted curve. The prototype takes questions from buttons; spoken questions are *(planned)*.

Whether tracing helps more than a spoken description is something we will measure, not something we claim.

A survey of related work, with sources, is in [prior art and positioning](docs/14-prior-art-and-positioning.md).

## Build plan

| When | What we build |
|---|---|
| Prototype days 1 to 2 | Trace engine (vibration, pitch, pan). Photo to curve, end to end, on one Android phone. |
| Prototype days 3 to 5 | Axis reading with two-reader agreement. Guide pulses and spoken questions. Testing on many messy hand-drawn graphs, and sessions with blind users through an NGO. |
| Finale, 30 hours on the iQOO 16 | Tune haptics for its dual-axis motor, run the models on its NPU with a fallback path, harden capture under hall lighting, and rehearse the live demo. |

Scope is deliberately narrow: single-curve graphs. Every component is an existing, open tool that runs on Android today. The day-by-day plan is in the [roadmap](docs/09-roadmap.md).

## The live demo

1. A judge draws any curve on a whiteboard.
2. We photograph it in airplane mode, with a stopwatch on screen.
3. A blindfolded judge finds the peak by touch, while the big screen shows the finger, the vibration strength and the pitch.
4. Another judge asks "where does it cross zero?" and the phone answers.

The full script, fallbacks and likely questions are in the [demo and pitch script](docs/11-demo-and-pitch-script.md).

## Impact and sustainability

- A blind student takes part in the same lesson, at the same moment, as the rest of the class.
- It needs nothing beyond a phone the school or family may already have: no embosser, no special paper, no internet.
- It works on any textbook or exam-practice graph as well as live drawings.

The student app stays free. Our hypothesis is a yearly fee per school, paid by CSR programmes and foundations, not by students or their families. The price we would test first is Rs 15,000 per school per year. This is a hypothesis only: no funder, NGO or school has been approached.

### What we will measure

- Photo-to-touch time.
- How often the curve is extracted correctly from messy drawings.
- Whether blind users can find peaks and crossings faster and more accurately by tracing than from a spoken description alone.

The study design is in the [user research and validation plan](docs/05-user-research-and-validation-plan.md).

## Known limits

- Single-curve graphs only. One vibration motor cannot separate two overlapping lines.
- Every accuracy figure so far comes from computer-made drawings. No real photo has been scored, and the axis number reader has no accuracy figure at all.
- Photos of glossy whiteboards are mostly refused, and a strongly tilted camera can shift the axes.
- The 20 second figure is a design target, not yet a measurement on a phone.
- Nothing here has been tested with blind users yet. That testing is part of the prototype plan.
- The business model is a hypothesis; no funder or school has been approached.

## Documentation

| # | Document | What it covers |
|---|---|---|
| 01 | [Problem statement](docs/01-problem-statement.md) | The situation, who has the problem, why a description is not enough, scope |
| 02 | [Product requirements (PRD)](docs/02-prd.md) | Goals, users, scenarios, functional and non-functional requirements, metrics |
| 03 | [High-level design (HLD)](docs/03-high-level-design.md) | Principles, components, data flow, key decisions, performance budget |
| 04 | [Low-level design (LLD)](docs/04-low-level-design.md) | Modules, data model, vision pipeline steps, trace formulas, Q&A, states |
| 05 | [User research and validation plan](docs/05-user-research-and-validation-plan.md) | Sessions with blind users, the tracing versus description study, ethics |
| 06 | [Test plan](docs/06-test-plan.md) | Unit, golden-image, latency, device and accessibility testing |
| 07 | [Accessibility design guidelines](docs/07-accessibility-design-guidelines.md) | Rules for an app that is usable without sight |
| 08 | [Risk register](docs/08-risk-register.md) | Risks, mitigations, early warning signs, go or no-go |
| 09 | [Roadmap](docs/09-roadmap.md) | Prototype round day by day, finale hour blocks, after the Cup |
| 10 | [Interaction design](docs/10-interaction-design.md) | Cue vocabulary, gestures, modes, spoken phrases in English and Hindi |
| 11 | [Demo and pitch script](docs/11-demo-and-pitch-script.md) | Live demo, fallbacks, judge questions |
| 12 | [FAQ](docs/12-faq.md) | Questions from evaluators, teachers, students and developers |
| 13 | [Glossary](docs/13-glossary.md) | Technical and accessibility terms |
| 14 | [Prior art and positioning](docs/14-prior-art-and-positioning.md) | Related work with sources, what is and is not new |
| 15 | [Prototype architecture](docs/15-prototype-architecture.md) | What the prototype's code does, module by module |
| 16 | [Testing on a phone](docs/16-testing-on-a-phone.md) | Step by step checks for the first runs on a real phone |
| | [Changelog](CHANGELOG.md) | What changed, by version |
| | [Diagram gallery](docs/diagrams.md) | All architecture and flow diagrams in one place |
| | [Architecture decision records](docs/adr/README.md) | Why each key design choice was made |
| | [Idea deck (PDF)](docs/Sparsh-Graph-Idea-Deck.pdf) | Three-page summary |

These are living documents and will be updated during the build.

## Repository layout

```
.
├── README.md
├── BUILD_LOG.md              what was built and measured, with dates
├── CHANGELOG.md
├── CONTRIBUTING.md
├── app/                      the Android app (Kotlin, Jetpack Compose)
│   └── src/main/java/app/sparsh/graph/
│       ├── core/             pure Kotlin, no Android imports, unit tested
│       ├── vision/           photo to curve (OpenCV), axis numbers (ML Kit)
│       ├── trace/            touch surface, tone, vibration
│       ├── speech/           text to speech
│       ├── capture/          photo loading
│       └── ui/               screens
├── tools/vision-check/       runs the curve extraction on a laptop against drawn test photos
└── docs/
    ├── 01-problem-statement.md ... 16-testing-on-a-phone.md
    ├── diagrams.md
    ├── adr/                  architecture decision records
    ├── assets/               illustrations (SVG)
    └── Sparsh-Graph-Idea-Deck.pdf
```

## Stack

In the prototype: Android (Kotlin, Jetpack Compose), OpenCV for curve extraction, ML Kit text recognition for axis numbers, Android text to speech, Android vibration and low-latency audio APIs. Everything runs on the phone with no network.

Planned beyond the prototype: CameraX for in-app capture, a Gemma vision-language model on LiteRT as a second axis reader, and offline Indic speech recognition (sherpa-onnx with AI4Bharat IndicConformer).

## Licence

No licence has been chosen yet. Until one is added, all rights are reserved by the team.
