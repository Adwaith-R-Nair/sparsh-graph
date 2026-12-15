# Product requirements document (PRD)

*Status: draft v0.1, Round 1. This document will be updated during the build.*

## 1. Summary

Sparsh Graph is an Android app that turns a photo of a single-curve graph into something a blind student can explore by touch and sound on the phone screen, fully offline.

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
| Prototype, days 1 to 2 | F1, F3, F4, F8, F9, F10 end to end on one phone |
| Prototype, days 3 to 5 | F5, F6, F7, F11, F12, F13, F14, F15; user sessions; metrics |
| Finale, 30 hours | Port and tune on the iQOO 16; F17, F18; demo hardening |
| After the Cup | Multi-curve support with a refreshable approach, publisher conversion tool |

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
