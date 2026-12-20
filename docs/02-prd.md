# Product requirements document (PRD)

*Status: draft v0.3. Sections 2 to 10 are the product plan from round one and are unchanged. Section 1a, updated on 20 December 2026 and checked against the code, says where the round two app stands against each requirement.*

## 1. Summary

Sparsh (named Sparsh Graph in round one) is an Android app that turns a photo of a single-curve graph into something a blind student can explore by touch and sound on the phone screen. The round one plan below asked for it to be fully offline; the round two app keeps the core offline and adds an optional online AI (section 1a).

## 1a. In the prototype

The round two app builds, passes 321 unit tests on a laptop and 42 instrumented tests on a OnePlus CPH2447 (Android 16), and has been tried by hand on that phone. No real photo of a hand-drawn graph has been scored for accuracy, and no blind user has tried it. The record is [`BUILD_LOG.md`](../BUILD_LOG.md); the code map is the [prototype architecture](15-prototype-architecture.md).

| Requirement | Today | Notes |
|---|---|---|
| F1 Capture with spoken framing guidance | Built | Sparsh's own camera speaks one aiming word at a time and takes the photo itself ([ADR 0015](adr/0015-sparsh-camera-with-spoken-aiming.md)) |
| F2 Import from the gallery | Built | The system photo picker, "Share to Sparsh" from other apps, and four bundled computer-made test drawings |
| F3 Detect the plot area and correct perspective | Partly | The plot area is found from the axes, or from the curve. A page turned 0.5 to 15 degrees is rotated upright. Perspective is not corrected |
| F4 Extract one curve with deterministic computer vision | Built | Scored on computer-made drawings only |
| F5 Detect axes, read tick labels and axis titles | Partly | Axes detected; tick numbers proposed by ML Kit text recognition when a teacher opens the numbers screen. Axis titles and units are not read |
| F6 Speak numbers only when verified | Built, with a stricter rule | Numbers from a photo only after a teacher confirms both axes ([ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md)). Numbers from a typed equation are exact and spoken |
| F7 Say so when no single curve is found | Built | A retake screen gives the reason; from the camera, a photo with no single curve opens as a diagram |
| F8 Vibration stronger near the curve | Built | Four bands: within 2.5, 5, 8 and 12 mm of the line |
| F9 Pitch follows the curve's height | Built | Two octaves from 220 Hz |
| F10 Stereo pan follows left and right | Built | |
| F11 Cues for axis crossings and for peaks and troughs | Partly | Cues at peaks (two pulses, high blip), troughs (three pulses, low blip), x axis crossings (long buzz) and where two lines meet. No cue when the finger crosses an axis line |
| F12 "Guide me" with pulses to the next feature | Changed | Spoken directions, one word at a time; "Way to the peak" says which way the highest point is |
| F13 "Play" overview sweep | Built | "Play sound": a 3 second sweep |
| F14 Push-to-talk voice questions | Built, differently | "Ask a question" uses the phone's speech recogniser in Hindi or English; an online AI picks one of the app's own answers, checked by the app; phrase rules answer offline ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)) |
| F15 Answers computed from the points | Built | Rules compute every answer; the AI may only choose among them or explain from the app's facts |
| F16 Say so when a question cannot be answered | Built | Including a spoken reason when no AI can answer ("Your phone is not connected to the internet…") |
| F17 Save, reopen and delete graphs | Not built | One graph at a time; "Back to the last graph" reopens it during a session |
| F18 Settings | Built | Language, speech speed, voice and natural voice, voice guide, online AI, assistant, progress report, diagnostics |

Built beyond this document: typed and spoken equations (up to three, with meeting points); six built-in diagrams and photographed diagrams; quizzes, draw it back and a progress report; Read a page, Describe around me and Find something; the phone assistant and Shield; Sparsh's voice guide on every screen; a natural AI voice ([ADR 0014](adr/0014-natural-voice-checked-against-its-script.md)); a first launch that asks who will use the phone ([ADR 0016](adr/0016-voice-guide-on-every-screen.md)).

Where the goals in section 2 stand:

| Goal | Status |
|---|---|
| G1 Photo to touch under 20 s | 493 ms for the first bundled test drawing on the test phone (the app's Phone check). Real photos not timed |
| G2 Students find features by touch | Not tested with blind users |
| G3 Works with no network | The core does: tracing, equations, built-in diagrams, button questions, quizzes, aiming, offline reading. The AI features and the natural voice need a network (or Gemini Nano) and say so when it is missing ([ADR 0005](adr/0005-offline-only-no-cloud.md), relaxed) |
| G4 Never a wrong shape or number as fact | By design, and unit tested: no model touches the curve, and no axis value is spoken without a teacher's confirmation. Shape accuracy on real photos is not measured |
| G5 Usable without sight from launch to trace | Built: first launch asks who will use the phone; the voice guide works on every screen; the camera speaks aiming words. Tried by the team with eyes open; TalkBack not yet tried on a phone; no blind user yet |

## 2. Goals

| # | Goal | How we will know |
|---|---|---|
| G1 | Photo to touchable graph fast enough to use mid-lesson | Median photo-to-touch time under 20 s on the target phone |
| G2 | Students can find key features by touch | Find-peak and find-crossing task success with blind testers |
| G3 | Works with no network | All features pass in airplane mode |
| G4 | Never present a wrong shape or wrong numbers as fact | Curve path has no generative model; numbers spoken only when verified |
| G5 | Usable without sight from launch to trace | Full flow completes with TalkBack on and screen curtain enabled |

## 3. Non-goals

- Multi-curve graphs, bar charts, pie charts, scatter plots, geometry diagrams.
- Replacing tactile graphics for exams or formal assessment.
- Cloud accounts, sync, or analytics that send student data off the device.
- iOS (not in this hackathon's scope).

## 4. Users and core scenarios

**Persona A: the student.** Blind or low-vision, classes 8 to 10, uses a screen reader, comfortable with earbuds.

**Persona B: the teacher.** Sighted, time-poor, not a specialist in accessibility.

| Scenario | Flow |
|---|---|
| S1 Live board graph | Teacher draws, photographs with the phone, hands it to the student (or shares to the student's phone). Student traces while the teacher explains. |
| S2 Textbook graph | Student or helper photographs a printed graph. Student traces and asks questions during self-study. |
| S3 Revisit | Student reopens a saved graph from the on-device library before a test. |

## 5. Functional requirements

### Capture
- **F1** Capture a photo with the rear camera, with spoken framing guidance ("move back", "graph found").
- **F2** Import an existing image from the gallery.
- **F3** Detect the plot area and correct perspective automatically.

### Conversion
- **F4** Extract one curve as an ordered list of points using deterministic computer vision.
- **F5** Detect axes and attempt to read tick labels and axis titles.
- **F6** Speak numeric values only when two independent readers agree, or after a sighted person confirms them on screen. Otherwise use a relative scale ("about three quarters of the way up").
- **F7** If no single curve is found, say so plainly and offer to retake. Never guess a shape.

### Trace
- **F8** Vibration strength increases as the finger nears the curve and is strongest on it.
- **F9** Continuous tone whose pitch follows the height of the curve at the finger's horizontal position.
- **F10** Stereo pan follows the finger's left-right position.
- **F11** Distinct cues for crossing an axis and for reaching a local maximum or minimum.
- **F12** "Guide me" mode: pulses lead the finger to the next feature (peak, trough, crossing).
- **F13** "Play" mode: the tone sweeps the whole curve left to right as an overview before tracing.

### Ask
- **F14** Push-to-talk voice questions in Hindi and English.
- **F15** Answers are computed from the extracted points (peak, trough, crossings, rising and falling intervals, value at a position) and spoken back. The language model phrases the answer; it does not compute it.
- **F16** If a question cannot be answered from the data, say so.

### Library and settings
- **F17** Save graphs locally with a spoken name; reopen and delete them.
- **F18** Settings for vibration strength, pitch range, speech rate and left-handed layout.

## 6. Non-functional requirements

| Area | Requirement |
|---|---|
| Offline | No feature requires a network. No network permission in release builds if feasible. |
| Privacy | Images and audio stay on the device. No student identity is collected. |
| Latency | Touch to haptic and audio response under 50 ms (target). Photo to touch under 20 s (target). |
| Accessibility | Works with TalkBack; all controls reachable by gesture and labelled; high-contrast, large-target UI for low vision and for teachers. |
| Efficiency | Models loaded on demand and released after conversion, so tracing itself is a light workload. |
| Robustness | Handles marker on whiteboard, chalk on blackboard, pen on paper and print; tolerates skew, glare and shadows within reason. |

## 7. Success metrics

- Photo-to-touch time (median and worst case).
- Curve extraction success rate on a set of at least 30 messy hand-drawn graphs.
- Tick-reading agreement rate, and error rate when both readers agree.
- Task success and time for find-peak and find-crossing, tracing versus spoken description, with blind testers.
- Energy per conversion and device temperature during a session.

## 8. Release plan

| Stage | Scope |
|---|---|
| Prototype, days 1 to 2 | F1, F3, F4, F8, F9, F10 end to end on one phone (as built so far: see section 1a) |
| Prototype, days 3 to 5 | F5, F6, F7, F11, F12, F13, F14, F15; user sessions; metrics |
| Finale, 30 hours | Port and tune on the iQOO 16; F17, F18; demo hardening |
| After the Cup | Multi-curve support with a refreshable approach. Testing the business hypothesis: free for students, with a yearly fee per school paid by CSR programmes and foundations (see the [FAQ](12-faq.md)) |

## 9. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Free-hand curves vectorise badly under poor lighting | Test on a large messy set early; spoken retake guidance; constrain the stage demo to a supplied whiteboard and marker |
| Tick labels misread | Two-reader agreement rule; relative scale by default |
| One vibration motor gives coarse localisation | Combine haptics with pitch and pan; guide pulses; measure with users |
| NPU path unavailable on the finale phone | GPU and CPU fallback from day one |
| Tracing does not beat description for users | Measure it honestly; if it does not, reposition touch as a complement and lead with guided exploration |

## 10. Open questions

- Hand-off model in class: one shared phone, or teacher-to-student transfer over a local QR or Nearby Share.
- Best pitch mapping (linear or logarithmic) and comfortable frequency range.
- Whether earbuds are acceptable in class or bone-conduction is preferable.
