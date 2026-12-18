# Product requirements document (PRD)

*Status: draft v0.2. Sections 2 to 10 are the product plan and are unchanged from Round 1. Section 1a, added on 19 December 2026, says what the 0.1.0 prototype does against each requirement. Nothing has been run on a phone yet.*

## 1. Summary

Sparsh Graph is an Android app that turns a photo of a single-curve graph into something a blind student can explore by touch and sound on the phone screen, fully offline.

## 1a. In the prototype

A first prototype, version 0.1.0, exists as code. It builds, and its tests pass on a laptop: the build log records 78 unit tests and 21 extraction tests on computer-made drawings, all passing (8 more unit tests have been added since). It has not been installed on a phone, no real photo has been run through it, and no blind user has tried it. The record of what was built and measured is [`BUILD_LOG.md`](../BUILD_LOG.md). The code map is the [prototype architecture](15-prototype-architecture.md).

The requirements in section 5 are the plan. This table says where the prototype stands on each one.

| Requirement | In the prototype | Notes |
|---|---|---|
| F1 Capture with spoken framing guidance | Partly | The phone's own camera app takes the photo. There is no in-app camera and no framing guidance. See [ADR 0010](adr/0010-system-camera-app-for-capture.md) |
| F2 Import from the gallery | Built | Uses the system photo picker. Four computer-made test drawings are also bundled |
| F3 Detect the plot area and correct perspective | Partly | The plot area is found from the axes, or from the curve when no axes are found. A page turned by 0.5 to 15 degrees is rotated upright. Perspective is not corrected |
| F4 Extract one curve with deterministic computer vision | Built | Tested on computer-made drawings only |
| F5 Detect axes, read tick labels and axis titles | Partly | Axes are detected. Tick numbers are read with ML Kit text recognition when a teacher opens the numbers screen. Axis titles and units are not read |
| F6 Speak numbers only when verified | Built, with a stricter rule | Axis values are spoken only after a teacher confirms both axes. Text recognition only proposes. There is no second reader. See [ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md) |
| F7 Say so when no single curve is found | Built | A retake screen gives one of four reasons: too dark, no curve wide enough, two curves, or an internal error. A teacher can also mark the axes by tapping |
| F8 Vibration stronger near the curve | Built | Four bands by distance: within 2.5, 5, 8 and 12 mm of the line. Starting values, not tuned on a phone |
| F9 Pitch follows the curve's height | Built | 220 to 880 Hz |
| F10 Stereo pan follows left and right | Built | |
| F11 Cues for axis crossings and for peaks and troughs | Partly | A vibration cue plays at a peak, a trough and a point where the curve crosses the x axis. A peak also gives a high blip and a trough a low blip. There is no cue when the finger itself crosses an axis line |
| F12 "Guide me" with pulses to the next feature | Changed | Guidance is spoken, one word at a time ("up", "down", "left", "right"). "Guide me" leads the finger to the left end of the line. A lost finger gets one rescue word. A separate button says which way the highest point is from the finger. There are no guide pulses |
| F13 "Play" overview sweep | Built | The tone sweeps the curve in 3 seconds |
| F14 Push-to-talk voice questions | Not built | Questions are asked with on-screen buttons. A button speaks its name on the first tap and acts on the second, so it can be used without sight. There is no speech recognition and no microphone use. See [ADR 0011](adr/0011-buttons-instead-of-voice-input.md) |
| F15 Answers computed from the points | Built, without a language model | Fixed rules compute each answer and fixed sentences phrase it, in Hindi and English. The questions are: describe the graph, highest point, lowest point, where it crosses the x axis, how many peaks, up or down at the finger, value at the finger, where am I |
| F16 Say so when a question cannot be answered | Built for the fixed questions | For example "No x axis was found on this graph." Free-form questions do not exist |
| F17 Save, reopen and delete graphs | Not built | One graph at a time, in memory |
| F18 Settings | Not built | Values are fixed in code |

Three things are in the prototype that this document did not ask for: a draw-back step, where the student draws the curve from memory and hears a similarity score; a diagnostics screen that reports what the phone's vibration motor, audio output and voices can do; and a "fix axes" screen, where a teacher taps three points on the photo when the axes were not found.

Where the goals in section 2 stand:

| Goal | Status |
|---|---|
| G1 Photo to touch under 20 s | Not measured. Extraction took 66 to 221 ms per drawn photo on a laptop, which says nothing certain about a phone |
| G2 Students find features by touch | Not tested. No user has tried the app |
| G3 Works with no network | The APK holds no INTERNET permission, so Android blocks all network use ([ADR 0009](adr/0009-no-internet-permission-in-the-apk.md)). A run in airplane mode on a phone has not been done |
| G4 Never a wrong shape or number as fact | By design, and unit tested: no model touches the curve, and no axis value is spoken without a teacher's confirmation. Shape accuracy on real photos is not measured |
| G5 Usable without sight from launch to trace | Not checked. The photo is taken by a sighted person in this version, because there is no framing guidance. TalkBack has not been tried on a phone |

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
