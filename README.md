# Sparsh

**Feel what the class is looking at.** Sparsh lets blind and low-vision students feel graphs and diagrams through vibration and sound, and hear the world around them, on the Android phone they already have.

![Status: prototype](https://img.shields.io/badge/status-prototype-0b6e6e)
![Platform: Android 12+](https://img.shields.io/badge/platform-Android%2012%2B-3b3fa8)
![Core works offline](https://img.shields.io/badge/core-works%20offline-0b6e6e)
![Track: Smart Education](https://img.shields.io/badge/iQOO%20Builders%20Cup-Smart%20Education-c77a0a)

A teacher photographs a graph. Seconds later a blind student traces it with one finger: the phone vibrates on the line, the tone rises as the line rises and moves left and right in stereo, and peaks, dips and crossings each have their own buzz. Tracing and the built-in graphs and diagrams work with no internet; voice answers, live description and the natural voice use an online AI when it is available.

![How Sparsh works: photograph, convert on the phone, trace by touch](docs/assets/how-it-works.svg)

> **Status:** prototype for the iQOO Builders Cup, India Edition (Smart Education track). Everything below describes the app as it is in `app/` today and was checked against the code. Design targets that are not measured are said to be targets. What has been run on a real phone is in [What has been checked](#what-has-been-checked) and the [build log](BUILD_LOG.md).

## Contents

- [Try it in two minutes](#try-it-in-two-minutes)
- [What it does](#what-it-does)
- [What works offline](#what-works-offline)
- [What leaves the phone](#what-leaves-the-phone)
- [What has been checked](#what-has-been-checked)
- [Build and run](#build-and-run)
- [The problem](#the-problem)
- [What the student feels and hears](#what-the-student-feels-and-hears)
- [Architecture](#architecture)
- [What is new](#what-is-new)
- [The live demo](#the-live-demo)
- [Impact and sustainability](#impact-and-sustainability)
- [Known limits](#known-limits)
- [Documentation](#documentation)
- [Repository layout](#repository-layout)
- [Stack](#stack)

## Try it in two minutes

1. Install the APK and open Sparsh. Choose **English** or **हिन्दी**.
2. It asks **who will use this phone**. If you can see the screen, tap **I can see the screen**: buttons then work with one tap, and a short page explains the app.
3. Tap **Try it now: feel a graph**. Close your eyes and slide one finger slowly across the graph. It vibrates on the line, and the tone rises as the line rises.
4. Back on the home screen, try **Practice**: type `x + y = 5 and x - y = 1` (or tap the **Two lines** example), slide along each line and find where they meet. **Describe graph** says the answer.
5. With internet, try **Describe around me** (point the camera at a desk) and **Find something** (tap **Charger** and sweep the phone slowly).

To try it as a blind student would, tap **How Sparsh works** on the home screen, or reinstall and choose **I am blind or have low vision**: every button then says its name on the first tap and acts on the second.

## What it does

### For school

1. **Photograph a graph or diagram.** Sparsh's own camera tells the student how to aim in one short word at a time ("Left", "Closer", "Hold still"), with a pulse that quickens as the aim improves, and takes the photo by itself. A photo from the gallery works too, and a homework photo can be shared to Sparsh from WhatsApp or any app ("Feel with Sparsh").
2. **The photo becomes a touchable graph.** Classical computer vision (OpenCV) on the phone finds the axes and one curve. No generative model draws or changes the curve. If no single curve is found, the photo opens as a diagram instead.
3. **Trace it.** Vibration marks the line, pitch follows its height, stereo pan follows left and right, and peaks, dips and x axis crossings each have their own buzz. If the finger is lost, one word is spoken ("up", "down", "left", "right"). **Guide me** leads the finger to the start of the line.
4. **Ask questions.** Buttons that never move ask the common questions (highest point, lowest point, crossings, how many peaks, where am I, rising or falling here). **Ask a question** takes a spoken question in Hindi or English. An online AI picks which of the app's own answers fits, or explains using only facts the app worked out; a check in the app refuses any action the app does not have and any number that is not in those facts. Without the online AI, fixed Hindi and English phrase rules answer on the phone.
5. **Numbers only after a teacher confirms.** Axis numbers read from a photo are suggestions shown to the teacher (the **Teacher** button, top right). Until both axes are confirmed, the app does not speak any number read from a photo and says why.
6. **Type or say an equation.** `y = x^2 - 4`, `y = sin x`, or up to three equations at once (`x + y = 5 and x - y = 1`, `y = x^2 and y = x + 2`). Any equation that is straight in y is solved for y, including `x = 3`. The graph is exact, so its numbers are spoken. Where lines meet is marked, buzzed and spoken ("They meet at one point: 3, 2. That is the solution."); parallel lines and the same line twice are named as such. The second line is drawn dashed, and the voice says "Line 1" or "Line 2" when the finger moves to the other line.
7. **Diagrams.** Six built-in biology diagrams work offline: animal cell, plant cell, parts of a flower, human heart, human eye, human digestive system (drawn and simplified by the team with `tools/diagram-samples/make_diagrams.py`). Every drawn line vibrates under the finger, each labelled part is spoken as the finger reaches it, and a double-tap says what the part does. A photographed diagram works too: labels are read on the phone, and with the online AI each part is placed and explained.
8. **Practise and track progress.** A quiz on any graph: how many peaks (tap the number or say it), then find the highest and the lowest point. **Draw it back** lets the student draw the curve from memory and hear a similarity score. Results go to a progress report that a teacher can share as text.

### For everyday life

9. **Read a page.** Photograph a worksheet, notice, bill, label or medicine strip and hear what matters (name, dose and expiry; amount and due date; what to do). Expiry dates are checked on the phone against today's date, and that rule overrules any AI reading. A photo that looks like a scam message is warned about first. A question about the same photo can be asked by voice.
10. **Describe around me.** Point the camera and hear what is in front in one short sentence, most useful thing first, reading important text exactly. It speaks again only when the view has really changed and the phone is steady, never repeats itself, and stops at once when the camera turns to something else. **Ask about this** takes a spoken question about what is in view. For a medicine it names it and says a doctor or pharmacist should confirm; it never says to take or not take it.
11. **Find something.** Say "where's my charger" (or tap **Charger**, **Keys**, **Glasses** and others) and sweep the phone. The AI finds the object and says "Found the charger, on your left". The phone's own object tracker then follows it frame by frame, so "Left", "Right", "Straight ahead" come without waiting for the AI, and a pulse quickens as the aim centres.
12. **Sparsh Assistant and Shield, in every app** (switched on by the user in the phone's accessibility settings). The accessibility button opens a listening card over any app: "what's on my screen?", "is this a scam?", "open YouTube", "go back". The app refuses any press that would pay, send money, enter a PIN or delete. Screen text goes to the online AI only after the user (or a parent, for a student under 18) turns that on in Settings; it is off by default. Shield warns aloud about notifications that look like fraud, and reads the amount on UPI payment screens before the PIN.

### Built for use without sight

- **First launch** asks the language, then who will use the phone. A blind user feels each vibration once with its meaning, learns the two touch rules, and is asked whether they use TalkBack (yes opens its setting).
- **Voice guide on every screen**: the first tap on a button says its name and rings it in yellow, a second tap within 5 seconds uses it, and each screen says where you are as it opens. It steps aside while TalkBack runs. A **Voice guide on/off** switch is at the top of the home screen, so a sighted helper can turn it off with one tap.
- **A natural AI voice** reads whole sentences when online. It is checked as it speaks: nothing is played until its own transcript matches the sentence, and if it drifts or no sound comes within 3.5 seconds the phone's own voice speaks instead. Sentences heard once, and the most common cues, are kept on the phone and play at once. Offline, and with TalkBack, the phone's voice is used. Four voices to choose from in Settings.
- **Volume keys**: press volume-up twice to hear the last sentence again; hold volume-down to stop speaking.
- **One language at a time** on screen and in speech, Hindi or English. Portrait and landscape; a graph keeps the way it was opened so the line never moves under the finger.

## What works offline

| Works with no internet | Needs the online AI (or an on-device Gemini Nano, where the phone has one) |
|---|---|
| Tracing photographed graphs, practice graphs and equations | Spoken questions answered by the AI (offline, phrase rules answer the common ones) |
| The six built-in diagrams | Placing and explaining the parts of a photographed diagram |
| Button questions, quizzes, draw it back, progress | Describe around me in full sentences (offline: object labels and the text the phone reads) |
| Read a page offline reading: text, expiry check, scam signs | Find something |
| The aiming camera, the voice guide, the phone's voice | The natural voice (offline: the phone's own voice) |
| Shield scam warnings | The assistant's steps in other apps (offline: reads the screen, goes back or home, checks for scams) |

On every AI call the order is: Gemini Nano on the phone when the phone has it (through ML Kit GenAI and Android AICore), then the cloud model if the online AI is switched on and the phone is online, then the app's own rules. When no AI can answer, the app says why in words the user can act on ("Your phone is not connected to the internet…").

## What leaves the phone

Only while the online AI is switched on (Settings) and the phone is online:

- Lens and diagram photos, to be read; camera frames for Describe around me and Find something;
- the facts the app worked out and the question, for a spoken question about a graph;
- sentences to be spoken by the natural voice;
- for the assistant, the text on screen, and only after the separate consent switch is turned on.

A photo that is read as a graph never leaves the phone. The app keeps no photo after reading it. The AI service is set in `local.properties`; the team used OpenRouter.

## What has been checked

On a OnePlus CPH2447 (Snapdragon 8 Gen 2 class, Android 16), December 2026:

- **Automated:** 321 unit tests on a laptop (curve maths, trace mapping, guidance, question answers, the number gate, equations and two lines, aiming and live-description rules, the voice checker, finder and tracker lock) and 42 instrumented tests on the phone. All pass.
- **Measured** (the app's own Phone check screen and logs): photo to touchable graph 493 ms for the first test photo; image labelling 235 ms; text reading 165 ms; audio burst 4 ms at 48 kHz; 120 Hz screen. Describe around me: first words 0.8 to 1.2 s after the frame is taken. Natural voice: first sound 1.3 to 1.7 s for a new sentence, at once for a kept one.
- **Tried by hand:** voice questions on graphs (English and Hindi, follow-up questions, an off-topic question declined), quizzes, equations and two lines, diagrams, Read a page on a computer-made medicine strip (expired warning) and a scam message, live description, the voice guide and the first launch in both paths.
- **Reviewed:** an independent first-use review from a juror's point of view, whose top problems were fixed.

Not checked yet: the phone assistant, finger guide and Shield on a phone (they need the accessibility service switched on); TalkBack across all screens; Gemini Nano (this phone has no AICore); any real photo of a hand-drawn graph scored for accuracy; any session with blind users.

## Build and run

Built with JDK 21 and the Android SDK (platform 37.1, build tools 36.0.0). Put the SDK path in `local.properties` as `sdk.dir=...` or set `ANDROID_HOME`.

```
./gradlew :app:testDebugUnitTest          # unit tests, no phone needed
./gradlew :app:assembleDebug              # APK at app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest  # instrumented tests on a connected phone
```

The phone needs Android 12 or newer. Permissions: vibration; the camera (asked the first time a camera screen opens); the microphone (asked the first time the user asks by voice); network access and network state (used only by the online AI, which can be switched off in Settings).

To switch the online AI on, add to `local.properties` (git ignores this file) and rebuild:

```
ai.baseUrl=https://openrouter.ai/api/v1
ai.model=openai/gpt-6-luna
ai.fastModel=deepseek/deepseek-v4.1-flash-1214
ai.apiKey=<your key>
```

`ai.model` answers questions and reads photos; `ai.fastModel` (optional) is used for live description, finding and understanding spoken requests, where speed matters most; the natural voice uses `openai/gpt-audio-mini` through the same service. Any OpenAI-compatible service works. The key is built into the APK, so use one with a spending limit. Without these lines the app builds and runs with the phone's voice and offline rules only.

The curve extraction can also be run on a laptop with no phone:

```
./gradlew -p tools/vision-check test    # result pictures in tools/vision-check/build/vision-debug
./gradlew -p tools/vision-check bench   # about 600 harder computer-made photos, a few minutes
```

## The problem

Graphs are how maths and science are taught, and they are drawn live on the board. For a blind student that moment is lost. Tactile graphics need special equipment and preparation in advance, so the graph the class is discussing right now is usually skipped for the one student who cannot see it.

**Who has it:** blind and low-vision students in secondary maths and science classes, and the teachers who have no quick way to include them.

Read more in the [problem statement](docs/01-problem-statement.md).

### Why tracing, and not just a spoken description

An AI description tells the student what the graph says. Tracing lets the student find the peak, feel the slope and locate the crossing with their own finger, which is the skill the lesson is teaching. Sparsh offers both: touch first, questions when needed.

## What the student feels and hears

![Tracing cues: vibration on the line, pitch for height, stereo for left to right, distinct cues for peaks and axis crossings](docs/assets/trace-cues.svg)

| Cue | Meaning |
|---|---|
| Vibration, stronger or weaker in bands | How close the finger is to the line |
| Pitch of a continuous tone | Height of the curve at the finger |
| Stereo position of the tone | Where the finger is from left to right |
| Two pulses, with a high blip | A peak |
| Three pulses, with a low blip | A dip |
| One long buzz | The line crosses the x axis here |
| Two pulses and a spoken point | Two lines meet here ("The lines meet here: 3, 2") |
| One short vibration | The finger has left the graph |
| One spoken word | Which way the line is, when the finger has lost it |

The full cue vocabulary, gestures and spoken phrases are in the [interaction design](docs/10-interaction-design.md).

## Architecture

```mermaid
flowchart TD
    subgraph IN["Input"]
        CAM["Sparsh camera: spoken aiming, takes the photo itself"]
        GAL["Gallery, Share to Sparsh"]
        EQ["Typed or spoken equation"]
    end
    subgraph CONV["On the phone, once per photo"]
        CUR["Curve extractor: OpenCV, deterministic"]
        OCR["Axis numbers: ML Kit text, confirmed by a teacher"]
        FEA["Feature finder: peaks, dips, crossings, meeting points"]
    end
    GM[("Scene: curves, landmarks, scale")]
    subgraph EXP["Exploration, real time"]
        TRE["Trace engine"]
        HAP["Vibration"]
        TON["Tone: pitch and stereo pan"]
    end
    subgraph ASK["Ask and hear"]
        ASR["Speech recognition"]
        BR["AI routing: Gemini Nano, then cloud, then rules"]
        CHK["Checks: allowed actions, numbers from facts only"]
        VO["Voice: natural AI voice with a script check, or the phone's voice"]
    end

    CAM --> CUR
    GAL --> CUR
    EQ --> GM
    CUR --> FEA --> GM
    OCR --> GM
    GM --> TRE --> HAP
    TRE --> TON
    ASR --> BR --> CHK --> VO
    GM --> CHK
```

Five design rules shape everything else:

1. **The shape is never generated.** A generative model never draws or alters a curve. Equations are drawn exactly from the equation.
2. **Numbers are verified or not spoken.** Numbers from a photo need a teacher's confirmation; numbers from an equation are exact.
3. **The core works offline.** Tracing, built-in content, quizzes and offline reading run on the phone. The online AI adds understanding and a better voice, and the app says plainly when it is not available.
4. **AI output is checked before it is spoken.** Allowed actions only, numbers only from the app's own facts, money and PIN presses refused, and the natural voice checked against its script.
5. **Heavy work is brief.** Vision runs once per photo; tracing itself is a light workload.

More diagrams are in the [diagram gallery](docs/diagrams.md). The reasoning behind each decision is recorded in the [architecture decision records](docs/adr/README.md).

## What is new

Exploring graphs by touch and sound is established accessibility research, and tools exist in which a teacher photographs the board and then authors the touch and sound layer by hand. We build on that work. What we did not find is the combination below:

- **Automatic conversion** of a photo of a hand-drawn curve into a touch and sound trace, with no manual tracing or sighted authoring step.
- **Exact equations and two-line solutions by touch**, with the meeting point felt and spoken.
- **Questions in an Indian language**, answered from the app's own facts, with every AI answer checked before it is spoken.
- **One phone app** that also reads pages and medicines, describes surroundings and finds objects, usable without sight from the first launch.

Whether tracing helps more than a spoken description is something we will measure, not something we claim. A survey of related work, with sources, is in [prior art and positioning](docs/14-prior-art-and-positioning.md).

## The live demo

1. A judge draws a curve on paper in dark marker. Sparsh's camera tells us how to aim and takes the photo.
2. A blindfolded judge finds the peak by touch, while the screen shows the finger.
3. The judge asks "where is the highest point?" by voice and hears the answer.
4. Typed `x + y = 5 and x - y = 1`: the judge finds where the lines meet by touch.
5. Describe around me and Find something, on objects on the table.

The full script, fallbacks and likely questions are in the [demo and pitch script](docs/11-demo-and-pitch-script.md).

## Impact and sustainability

- A blind student takes part in the same lesson, at the same moment, as the rest of the class.
- It needs nothing beyond a phone the school or family may already have: no embosser, no special paper, and no internet for the core.
- It works on textbook and exam-practice graphs and equations as well as live drawings.

The student app stays free. A school licence (hypothesis: Rs 15,000 per school per year) is paid by state inclusive-education cells, CSR programmes and NGOs. Payers, sources, unit costs, outreach drafts and the 90-day pilot plan are in [docs/business](docs/business/README.md).

### What we will measure

- Photo-to-touch time on real photos.
- How often the curve is extracted correctly from messy drawings.
- Whether blind users find peaks and crossings faster and more accurately by tracing than from a spoken description alone.

The study design is in the [user research and validation plan](docs/05-user-research-and-validation-plan.md).

## Known limits

- A photo is read as one curve. Several lines on one graph work only when typed as equations.
- Every accuracy figure for photos so far comes from computer-made drawings. No real photo has been scored, and the axis number reader has no accuracy figure.
- Photos of glossy whiteboards are often refused, and a strongly tilted camera can shift the axes (only rotation is corrected, not perspective).
- Find something and the AI features need internet on phones without Gemini Nano; the natural voice adds about 1.5 s before a new sentence.
- The Hindi phrases have not been checked by a native speaker.
- Nothing has been tested with blind users yet.
- The business model is a hypothesis. Enquiries are logged in [docs/business/outreach/enquiry-log.csv](docs/business/outreach/enquiry-log.csv); no funder or school has agreed to anything yet.

## Documentation

| # | Document | What it covers |
|---|---|---|
| 01 | [Problem statement](docs/01-problem-statement.md) | The situation, who has the problem, why a description is not enough, scope |
| 02 | [Product requirements (PRD)](docs/02-prd.md) | Goals, users, scenarios, requirements, metrics |
| 03 | [High-level design (HLD)](docs/03-high-level-design.md) | Principles, components, data flow, key decisions, performance budget |
| 04 | [Low-level design (LLD)](docs/04-low-level-design.md) | Modules, data model, vision pipeline, trace formulas, Q&A, states |
| 05 | [User research and validation plan](docs/05-user-research-and-validation-plan.md) | Sessions with blind users, the tracing versus description study, ethics |
| 06 | [Test plan](docs/06-test-plan.md) | Unit, golden-image, latency, device and accessibility testing |
| 07 | [Accessibility design guidelines](docs/07-accessibility-design-guidelines.md) | Rules for an app that is usable without sight |
| 08 | [Risk register](docs/08-risk-register.md) | Risks, mitigations, early warning signs |
| 09 | [Roadmap](docs/09-roadmap.md) | What is done, the finale, after the Cup |
| 10 | [Interaction design](docs/10-interaction-design.md) | Cue vocabulary, gestures, modes, spoken phrases |
| 11 | [Demo and pitch script](docs/11-demo-and-pitch-script.md) | Live demo, fallbacks, judge questions |
| 12 | [FAQ](docs/12-faq.md) | Questions from evaluators, teachers, students and developers |
| 13 | [Glossary](docs/13-glossary.md) | Technical and accessibility terms |
| 14 | [Prior art and positioning](docs/14-prior-art-and-positioning.md) | Related work with sources, what is and is not new |
| 15 | [Prototype architecture](docs/15-prototype-architecture.md) | What the code does, module by module |
| 16 | [Testing on a phone](docs/16-testing-on-a-phone.md) | Step by step checks on a real phone |
| | [Build log](BUILD_LOG.md) | What was built and measured, with dates |
| | [Changelog](CHANGELOG.md) | What changed, by version |
| | [Diagram gallery](docs/diagrams.md) | Architecture and flow diagrams |
| | [Architecture decision records](docs/adr/README.md) | Why each key design choice was made |
| | [Business](docs/business/README.md) | Payers, unit economics, outreach |
| | [Idea deck (PDF)](docs/Sparsh-Graph-Idea-Deck.pdf) | The original three-page summary, from round one |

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
│       ├── diagram/          built-in and photographed diagrams
│       ├── ai/               AI routing, cloud model, on-device models, voice input
│       ├── speech/           phone voice, natural AI voice, volume-key shortcuts
│       ├── assistant/        phone assistant and Shield (accessibility service)
│       ├── capture/          photo loading
│       └── ui/               screens
├── tools/
│   ├── vision-check/         runs the curve extraction on a laptop against drawn test photos
│   └── diagram-samples/      draws the built-in diagrams
└── docs/
    ├── 01-problem-statement.md ... 16-testing-on-a-phone.md
    ├── diagrams.md
    ├── adr/                  architecture decision records
    ├── business/             payers, unit economics, outreach
    ├── assets/               illustrations (SVG)
    └── Sparsh-Graph-Idea-Deck.pdf
```

## Stack

Android 12+ (Kotlin 2.2, Jetpack Compose), CameraX 1.7 for the camera screens, OpenCV 4.14 for curve extraction and diagram lines, ML Kit for text recognition (Latin and Devanagari), image labelling and object tracking, ML Kit GenAI for Gemini Nano where the phone has it, Android speech recognition and text to speech, Android vibration and low-latency audio. Online: any OpenAI-compatible service (the team used OpenRouter with `openai/gpt-6-luna`, `deepseek/deepseek-v4.1-flash-1214` and `openai/gpt-audio-mini`).

## Licence

No licence has been chosen yet. Until one is added, all rights are reserved by the team.
