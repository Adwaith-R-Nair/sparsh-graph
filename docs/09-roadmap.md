# Roadmap

*Status: draft v0.2. The day by day plans below are as written before the build. Section 1a, added on 19 December 2026, records where the build actually stands.*

## 1. Overview

This document sets out the plan for Sparsh Graph across four stages. The first stage is complete. The second is under way: a first prototype (version 0.1.0) exists as code and passes its tests on a laptop, but it has not run on a phone. The later stages are plans. The finale happens only if the team is shortlisted.

| Stage | When | What it is | State |
|---|---|---|---|
| 1. Round 1 idea | Before 16 December 2026 | Idea, deck and design documents | Done |
| 2. Prototype round | 16 to 20 December 2026, 5 days | First working build on one Android phone, with evidence | Under way. A build exists. It has not run on a phone, and no evidence has been collected (section 1a) |
| 3. Finale | 26 to 27 December 2026, 30 hours | Port to the iQOO 16, tune and harden for a live demo | Planned, if shortlisted |
| 4. After the Cup | From January 2027 | User evidence, wider scope, testing the business hypothesis | Outline only |

Requirement numbers such as F4 refer to the [PRD](02-prd.md). Module names refer to the [low-level design](04-low-level-design.md). Risk numbers such as R16 refer to the [risk register](08-risk-register.md).

## 1a. In the prototype: where the build stands on 19 December 2026

Taken from the code and from [`BUILD_LOG.md`](../BUILD_LOG.md), whose first entry is dated 18 December 2026, 23:50. The build did not follow the day by day plan in section 4.1. It was made in one stretch, as a whole core flow, and tested on a laptop only.

**What exists.** Photo in (the phone's own camera app, the gallery, bundled test drawings), curve extraction, trace with tone and vibration, one-word spoken finger guidance, answers in Hindi and English from buttons, the teacher's number gate, draw-back with a score, a diagnostics screen and a step log. Details are in the [prototype architecture](15-prototype-architecture.md).

**What has been measured, on a laptop only.** 78 unit tests and 21 extraction tests on computer-made drawings, all passing, as recorded in the build log. Eight more unit tests have been added since, and their result is not in the build log yet. Lint with 0 errors.

**What has not happened.** The app has not been installed on a phone. No real photo has been read. No timing, delay, energy or temperature has been measured on a device. No one has tried it with eyes closed, with TalkBack, or as a blind user.

**Milestones in section 4.3, judged strictly by their acceptance criteria.**

| Milestone | State | Why |
|---|---|---|
| M1 Trace on a synthetic curve | Code done, not accepted | Built-in practice shapes, bands, pitch and pan exist and are unit tested. Every acceptance line needs a phone: tracing by a person with eyes closed, and one check of the delay |
| M2 Photo to trace end to end | Code done, not accepted | The flow exists. No real photo, no run in airplane mode, no run with TalkBack, no photo to touch time |
| M3 Scale rules and cues | Changed, not accepted | The rule is stricter than planned: a number is spoken only in state `VERIFIED`, which needs a teacher, and unit tests enforce it. "Both readers run on device" will not be met, because there is one reader. Two curves or no curve give the retake screen in laptop tests. Peak and trough cues exist. The axis crossing cue does not |
| M4 Guide and ask | Changed, not accepted | Guidance is spoken words that lead to the start of the line, not pulses to a chosen feature. Questions are buttons, not speech. The run on 30 real photos has not been done, because there are no real photos |
| M5 Evidence pack and review | Not started | There is no metrics log from a device. The go or no-go review has not been held |

**Features planned for the prototype round that are not in the build:** in-app camera with framing guidance (F1), perspective correction (part of F3), the second reader of tick labels (part of F6), the axis crossing cue (part of F11), guide pulses (F12 as planned), voice questions (F14). The reasons are in decision records [0008](adr/0008-numbers-only-after-teacher-confirmation.md), [0010](adr/0010-system-camera-app-for-capture.md) and [0011](adr/0011-buttons-instead-of-voice-input.md).

**The next step** is the first run on a phone, in the order given in [testing on a phone](16-testing-on-a-phone.md).

## 2. Team roles

The plan assumes three people, each owning one area and backing up another. Roles are used here in place of names.

| Role | Owns | Modules | Backs up |
|---|---|---|---|
| Vision lead | Vision and models | `vision/`, `scale/`, `features/`, model runtime and acceleration paths | Trace lead |
| Trace lead | Trace engine, haptics and audio | `trace/`, the on-screen mirror view for the demo | App lead |
| App lead | App, accessibility, user sessions and pitch | `capture/`, `ui/`, `ask/`, `library/`, `model/` format, TalkBack flow, session planning, metrics log, pitch | Vision lead |

Working rules:

- The `GraphModel` format is agreed by all three on day 1 and changed only by agreement, since every module reads it.
- One integrated build runs on a phone at the end of every prototype day.
- Each person can run and explain the module they back up.

## 3. Stage 1: Round 1 idea (done)

The idea stage produced the README, the idea deck, the problem statement, the PRD and the two design documents. No software was written and nothing was tested.

**Definition of done (met):**

- The problem, the users and the scope are written down.
- The design is described at high and low level, with targets labelled as targets.
- Known limits and open questions are stated.

## 4. Stage 2: Prototype round, 16 to 20 December 2026

### 4.1 Day by day

| Day | Vision lead | Trace lead | App lead | End of day check |
|---|---|---|---|---|
| Day 1, 16 Dec | Preprocessor and axis detector on first real photos. Start the messy photo set, with all three people adding photos | Trace engine on synthetic curves (line, parabola, sine). Haptic renderer with amplitude check. Tone renderer with pitch and pan. First latency check | Project skeleton. Agree the `GraphModel` format. Capture screen. Custom tracing view. Start outreach for user sessions. Write any missing pass thresholds into the risk register | M1 |
| Day 2, 17 Dec | Curve extractor with the `NoSingleCurve` result. Feature finder. Debug overlay of curve on photo | Trace a curve from a real photo. Tune capture radius and pitch range. Pulse-rate fallback | Wire capture to conversion to trace. Spoken framing guidance. Full flow with TalkBack and screen curtain. Decision point on user sessions | M2 |
| Day 3, 18 Dec | OCR reader, tick reader on LiteRT, scale reconciler (F5, F6). CPU and GPU paths timed | Feature cues for axis crossing, peak and trough (F11). "Play" overview (F13) | Retake prompt (F7). Speech recognition wired to push to talk (F14). One-tap confirmation screen | M3 |
| Day 4, 19 Dec | Golden-image run on the photo set. Timing per stage. Memory check after model release | Guide mode (F12). Tuning from eyes-closed trials within the team | Question classifier, resolvers and phraser (F15, F16). First user session, if arranged | M4 |
| Day 5, 20 Dec | Fixes from the golden-image run. Energy and temperature check. Licence list | Fixes from user feedback. Latency re-check | Remaining user sessions. Metrics log. Evidence pack. Update the documents | M5 and the go or no-go review |

Days 1 to 2 cover F1, F3, F4, F8, F9 and F10 end to end. Days 3 to 5 cover F5, F6, F7, F11, F12, F13, F14 and F15, plus user sessions and metrics. This matches the release plan in the PRD.

### 4.2 Gantt chart

```mermaid
gantt
    title Prototype round plan, 16 to 20 December 2026
    dateFormat YYYY-MM-DD
    axisFormat %d %b
    section Vision and models
    Preprocess and axis detection        :v1, 2026-12-16, 1d
    Curve extraction and feature finder  :v2, after v1, 1d
    Tick reading with two readers        :v3, after v2, 1d
    Golden image run and timings         :v4, after v3, 1d
    Fixes and device checks              :v5, after v4, 1d
    section Trace engine haptics and audio
    Trace engine on synthetic curves     :t1, 2026-12-16, 1d
    Trace from real photos and tuning    :t2, after t1, 1d
    Feature cues and play overview       :t3, after t2, 1d
    Guide mode                           :t4, after t3, 1d
    Fixes from user feedback             :t5, after t4, 1d
    section App accessibility and sessions
    Skeleton capture and tracing view    :a1, 2026-12-16, 1d
    End to end wiring with TalkBack      :a2, after a1, 1d
    Retake prompt and voice input        :a3, after a2, 1d
    Question answering                   :a4, after a3, 1d
    Metrics log and evidence pack        :a5, after a4, 1d
    Outreach for user sessions           :a6, 2026-12-16, 3d
    User sessions if arranged            :a7, 2026-12-19, 2d
    section Milestones
    M1 Trace on a synthetic curve        :milestone, m1, 2026-12-17, 0d
    M2 Photo to trace end to end         :milestone, m2, 2026-12-18, 0d
    M3 Scale rules and cues              :milestone, m3, 2026-12-19, 0d
    M4 Guide and ask                     :milestone, m4, 2026-12-20, 0d
    M5 Evidence pack and review          :milestone, m5, 2026-12-21, 0d
```

Milestones are drawn at the end of the day they belong to, so M1 sits on the boundary between 16 and 17 December.

### 4.3 Milestones and acceptance criteria

| Milestone | Due | Acceptance criteria |
|---|---|---|
| M1 Trace on a synthetic curve | End of day 1 | A built-in sine curve can be traced on a phone. Vibration is strongest on the line. Pitch follows the curve's height at the finger's x position. Pan follows left to right position. A team member with eyes closed can follow the line. Touch to output delay has been checked once against the 50 ms target and the result written down |
| M2 Photo to trace end to end | End of day 2 | A photo of a hand-drawn single curve on a whiteboard becomes a traceable curve on one phone, in airplane mode. The flow from launch to trace completes with TalkBack on and the screen curtain enabled. Photo to touch time has been recorded for at least a few runs |
| M3 Scale rules and cues | End of day 3 | Both readers run on device. A number is spoken only with status `VERIFIED` or `TEACHER_CONFIRMED`, and a unit test enforces this. A photo with two curves or no curve gives the retake prompt. Axis crossing, peak and trough cues can be told apart from the continuous cue |
| M4 Guide and ask | End of day 4 | Guide mode leads the finger to a chosen peak or crossing. A spoken question in Hindi and one in English each get an answer computed by a resolver. An out-of-scope question gets a plain refusal. The golden-image run on at least 30 photos has been done and its results recorded, whatever they are |
| M5 Evidence pack and review | End of day 5 | The metrics log holds photo to touch times, extraction results on the photo set, tick agreement results and any user session results, each with its sample size. Limits and failures are listed. The go or no-go review in the risk register has been held and its outcome written down |

### 4.4 Definition of done for the prototype round

- All five milestones are met, or each miss is recorded with its reason.
- The full flow runs in airplane mode on one Android phone.
- No known case remains where the app presents a wrong shape or a wrong number as fact.
- User sessions have been held, or their absence is stated plainly in the evidence pack (R16).
- Every number in the evidence pack is a measurement with a sample size, or is labelled as a target.
- The design documents and the risk register reflect what was learned.

## 5. Stage 3: Finale, 26 to 27 December 2026

### 5.1 Hour blocks

Hours are counted from the start of the 30 hour window (H0). The clock times in the chart assume a 10:00 start, which is a placeholder until the organisers publish the schedule.

| Block | Vision lead | Trace lead | App lead | Checkpoint |
|---|---|---|---|---|
| H0 to H3: device check | Install the build. Run a conversion on the CPU path. Record timings | Check amplitude control, motor behaviour, speakers and audio delay on the iQOO 16 | Run the TalkBack flow on the device. Look at the hall, the board and the lighting | MF1 at H3 |
| H3 to H8: port and tune | Try the NPU path, then GPU. Time each path. Keep the CPU path working | Tune vibration for the dual-axis motor. Try richer haptic primitives | Local library: save with a spoken name, reopen, delete (F17) | |
| H8 to H12: hall hardening | Capture on the hall board under hall lighting. Adjust thresholds. Test framing guidance at demo distance | Tone and pan on the stereo speakers and on earbuds. Mirror view of finger, vibration strength and pitch for the big screen | Settings for vibration strength, pitch range, speech rate and left-handed layout (F18) | |
| H12 to H14: integrate | Whole team: integrated build, first full run of the demo script, list of fixes | | | MF2 and feature freeze at H14 |
| H14 to H23: fixes and rest | Fix list. Rest H17 to H20 | Fix list. Rest H20 to H23 | Rest H14 to H17. Then fix list and on-device metrics | |
| H23 to H26: demo hardening | Fallback paths checked. Backup photo set ready | Rehearsal with a first-time volunteer wearing a blindfold. Timing of the find-peak step | Demo script with a second-attempt path. Fixed question menu as a voice fallback | MF3 at H26 |
| H26 to H28: pitch | Whole team: two more full rehearsals with a stopwatch, pitch practice | | | Code freeze at H28 |
| H28 to H30: buffer | Whole team: submission, charging, no code changes except blockers | | | MF4 at H30 |

Two people are awake at all times during the rest block.

### 5.2 Gantt chart

```mermaid
gantt
    title Finale plan, 30 hours, assumed 10.00 start
    dateFormat YYYY-MM-DD HH:mm
    axisFormat %d %b %H:%M
    section Whole team
    Device check and baseline             :w1, 2026-12-26 10:00, 3h
    Integrate and first full run          :w2, 2026-12-26 22:00, 2h
    Rehearsals and pitch                  :w3, 2026-12-27 12:00, 2h
    Buffer and submission                 :w4, after w3, 2h
    section Vision and models
    NPU and GPU paths with timings        :v1, after w1, 5h
    Capture under hall lighting           :v2, after v1, 4h
    Fix list                              :v3, after w2, 3h
    Rest                                  :v4, after v3, 3h
    Fix list continued                    :v5, after v4, 3h
    Fallback checks and backup photos     :v6, after v5, 3h
    section Trace engine haptics and audio
    Haptic tuning for the dual-axis motor :t1, after w1, 5h
    Speakers earbuds and mirror view      :t2, after t1, 4h
    Fix list                              :t3, after w2, 6h
    Rest                                  :t4, after t3, 3h
    Blindfold rehearsal and timing        :t5, after t4, 3h
    section App accessibility and pitch
    Local library                         :a1, after w1, 5h
    Settings                              :a2, after a1, 4h
    Rest                                  :a3, after w2, 3h
    Fix list and device metrics           :a4, after a3, 6h
    Demo script and voice fallback        :a5, after a4, 3h
    section Milestones
    MF1 Baseline on the iQOO 16           :milestone, m1, 2026-12-26 13:00, 0h
    MF2 Feature freeze                    :milestone, m2, 2026-12-27 00:00, 0h
    MF3 Demo ready                        :milestone, m3, 2026-12-27 12:00, 0h
    MF4 Submitted                         :milestone, m4, 2026-12-27 16:00, 0h
```

### 5.3 Milestones and acceptance criteria

| Milestone | Due | Acceptance criteria |
|---|---|---|
| MF1 Baseline on the iQOO 16 | H3 | The prototype build installs and runs the full flow on the finale phone using the CPU path, in airplane mode. Amplitude control, speaker output and TalkBack behaviour have been checked and noted. Any difference from the publicly reported hardware is written down |
| MF2 Feature freeze | H14 | The full demo script has been run once from start to finish on the finale phone. The acceleration path for the demo has been chosen from measured timings, with the CPU path still working. F17 and F18 are in, or dropped by decision. No new features after this point |
| MF3 Demo ready | H26 | Capture works on the hall board under hall lighting within the retakes the script allows. A first-time volunteer wearing a blindfold has attempted the find-peak step and the time is known. The mirror view works on the big screen. Every fallback (CPU path, relative scale, fixed question menu, second capture attempt) has been exercised once |
| MF4 Submitted | H30 | The demo has been rehearsed in full at least three times (target). The submission is in. The phone is charged. The pitch contains no number without a source in the metrics log |

### 5.4 Definition of done for the finale

- The four demo steps in the README run on the iQOO 16 in airplane mode: a drawn curve, a timed capture, a peak found by touch, a spoken question answered.
- Each demo step has a rehearsed fallback.
- The pitch states the scope, the limits and which figures are targets.
- No code changed after H28 except to fix a blocker.

## 6. Stage 4: After the Cup

This stage is an outline. It has no dates, and its order may change with what the earlier stages show.

| Item | Why | Depends on |
|---|---|---|
| Proper user sessions with blind students, through an organisation that supports them | The prototype round is too short to show benefit with confidence | Consent process, a partner organisation |
| Tracing versus description study on find-peak and find-crossing tasks | The main product hypothesis (R17) | User sessions |
| Teacher to student transfer between two phones without a network | The hand-off model in class is an open question | A decision on shared phone or transfer |
| Multi-curve graphs | Listed as the first extension in the PRD and the high-level design | A new extractor and a way to switch curves |
| Other chart types behind the same `GraphModel` interface | Wider curriculum coverage | Multi-curve work |
| Test the business hypothesis: free for students, a yearly fee per school paid by CSR programmes and foundations, with Rs 15,000 per school per year as a price to test | The app has to be paid for by someone other than the student. This is a hypothesis. No funder, NGO or school has been approached | Conversations with NGOs that serve schools for the blind, and with funders, before anything is built for payment (R31) |
| Batch conversion of textbook pages into a lesson library | A school could have its textbook graphs ready before the lesson | The business hypothesis above, and multi-page extraction |
| Wider device testing, including phones without amplitude control | The app should not depend on a flagship phone | Access to devices |

**Definition of done for this stage** is set per item when it is started. The first two items come first, since the rest depend on knowing whether tracing helps.

## 7. Cross-stage rules

- **Scope:** single-curve graphs only until after the Cup. New ideas go into section 6, not into the build.
- **Evidence:** a number is either a measurement with a sample size or a target, and is labelled as such everywhere it appears.
- **Safety rules before features:** the "never guess a shape" and "numbers verified or not spoken" rules are finished and tested before guide mode and voice questions.
- **Fallbacks stay working:** the CPU path, the relative scale and the fixed question menu are kept working at every stage.
- **Documents:** this roadmap, the risk register and the design documents are updated at the end of each stage.
