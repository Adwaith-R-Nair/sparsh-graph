# Sparsh Graph

**From the teacher's marker drawing to a blind student's fingertip in 20 seconds.**

The teacher photographs a hand-drawn graph. Seconds later, a blind student traces its shape on the phone screen with one finger: vibration marks the line, pitch gives height, stereo sound gives position. Fully offline, on one phone.

> **Status:** idea stage. This repository holds our Round 1 idea for the iQOO Builders Cup, India Edition (track: Smart Education). There is no code yet; the build starts in the prototype round.

## Documents

| Document | What it covers |
|---|---|
| [Problem statement](docs/01-problem-statement.md) | The situation, who has the problem, why a description is not enough, scope and open questions |
| [Product requirements (PRD)](docs/02-prd.md) | Goals, users, scenarios, functional and non-functional requirements, metrics, release plan, risks |
| [High-level design (HLD)](docs/03-high-level-design.md) | Design principles, components, data flow, key decisions, performance budget, privacy |
| [Low-level design (LLD)](docs/04-low-level-design.md) | Module layout, data model, the vision pipeline step by step, trace engine formulas, Q&A, states, tests |
| [Idea deck (PDF)](docs/Sparsh-Graph-Idea-Deck.pdf) | Three-page summary |

These are living documents and will be updated during the build.

## The problem

Graphs are how maths and science are taught, and they are drawn live on the board. For a blind student that moment is lost. Embossed tactile graphics are scarce and take days to produce, so the graph the class is discussing right now is usually skipped for the one student who cannot see it.

**Who has it:** blind and low-vision students in secondary maths and science classes, and the teachers who have no quick way to include them.

## What the app does

1. **Capture.** The teacher or the student photographs a single-curve graph from the board, a notebook or a textbook.
2. **Convert.** The phone extracts the curve and reads the axes, on the device. Target: under 20 seconds from photo to touch.
3. **Trace.** The student moves one finger over the screen. Vibration grows stronger near the line, pitch rises with height, and stereo sound shifts left to right. Guide pulses lead the finger to a peak or a crossing.
4. **Ask.** The student asks aloud, for example "where is the peak?", and hears the answer in Hindi.

### Why tracing, and not just a spoken description

An AI description tells the student what the graph says. Tracing lets the student find the peak, feel the slope and locate the crossing with their own finger, which is the skill the lesson is teaching. Sparsh Graph offers both: touch first, questions when needed.

## What the phone does

| Phone feature | Role |
|---|---|
| Rear camera | Captures the drawing from the board or the page |
| Touchscreen | The canvas the finger traces on |
| Linear haptic motor | Amplitude-driven vibration that marks the line |
| Stereo speakers or earbuds | Pitch for height, pan for left-right position |
| Microphone | Spoken questions in Hindi |
| NPU / GPU | Runs the vision-language and speech models offline |

Camera, touch surface and actuator in one device do the job of an embossing machine, in the classroom, during the lesson.

## On-device AI

| Job | How |
|---|---|
| Curve extraction | Classical computer vision (OpenCV). Deterministic: no generative model touches the shape, so it cannot be invented. |
| Axis and tick reading | On-device vision-language model (Gemma on LiteRT), cross-checked by a second text reader (ML Kit). Numbers are spoken only when both agree or the teacher confirms; otherwise the trace runs on a relative scale. |
| Spoken questions and answers | Offline Indic speech recognition (sherpa-onnx with AI4Bharat models); answers grounded in the extracted curve; system text-to-speech. |

No network is needed and no image leaves the phone.

```mermaid
flowchart LR
    PH[Photo] --> CV[Curve extraction: OpenCV, deterministic]
    PH --> AX[Axis reading: on-device VLM + OCR must agree]
    CV --> GM[(Graph model)]
    AX --> GM
    GM --> TR[Trace engine]
    TR --> OUT[Vibration + pitch + stereo pan]
    GM --> QA[Spoken Q&A: offline speech in, speech out]
```

## What is new

Exploring graphs by touch and sound has been studied in accessibility research, and we build on that work. Our contribution is the step that makes it usable in a real lesson: instant capture of a live, hand-drawn classroom graph on an ordinary phone, fully offline, with spoken questions in an Indian language.

## Build plan

| When | What we build |
|---|---|
| Prototype days 1 to 2 | Trace engine (vibration, pitch, pan). Photo to curve, end to end, on one Android phone. |
| Prototype days 3 to 5 | Axis reading with two-reader agreement. Guide pulses and spoken questions. Testing on many messy hand-drawn graphs, and sessions with blind users through an NGO. |
| Finale, 30 hours on the iQOO 16 | Tune haptics for its dual-axis motor, run the models on its NPU with a fallback path, harden capture under hall lighting, and rehearse the live demo. |

Scope is deliberately narrow: single-curve graphs. Every component is an existing, open tool that runs on Android today.

## The live demo

1. A judge draws any curve on a whiteboard.
2. We photograph it in airplane mode, with a stopwatch on screen.
3. A blindfolded judge finds the peak by touch, while the big screen shows the finger, the vibration strength and the pitch.
4. Another judge asks "where does it cross zero?" and the phone answers.

## Real-world impact

- A blind student takes part in the same lesson, at the same moment, as the rest of the class.
- It needs nothing beyond a phone the school or family may already have: no embosser, no special paper, no internet.
- It works on any textbook or exam-practice graph as well as live drawings.

## Sustainability

The student app stays free. Textbook publishers and ed-tech companies that need accessible graphs are the paying customers, with a per-title conversion service. Blind schools can be reached through CSR and inclusive-education programmes.

## What we will measure

- Photo-to-touch time.
- How often the curve is extracted correctly from messy drawings.
- Whether blind users can find peaks and crossings faster and more accurately by tracing than from a spoken description alone.

## Known limits

- Single-curve graphs only. One vibration motor cannot separate two overlapping lines.
- The 20 second figure is a design target, not yet a measurement.
- Nothing here has been tested with blind users yet. That testing is part of the prototype plan above.

## Planned stack

Android (Kotlin), OpenCV, LiteRT with a Gemma vision-language model, ML Kit text recognition, sherpa-onnx with AI4Bharat IndicConformer, Android haptics and audio APIs.
