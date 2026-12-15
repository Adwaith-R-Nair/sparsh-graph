# Demo and pitch script

*Status: draft v0.1. A plan that will be updated during the build.*

This is the plan for showing Sparsh Graph to judges at the finale. No demo has been run yet. All timings are rehearsal targets, and the app features they rely on are planned, not built. The script will be rewritten after the first full rehearsal on the finale phone.

## 1. What the demo must prove

1. A curve drawn in front of the judges becomes touchable on the phone within seconds.
2. A person who cannot see the screen can find the peak with one finger.
3. The phone answers a spoken question about the same curve.
4. All of it runs offline, in airplane mode, on the one phone.

## 2. The 60-second demo

The clock for the pitch starts at 0:00. The on-screen stopwatch is separate: it starts when the photo is taken and stops when tracing unlocks.

| Time | On stage | Said aloud | On the big screen |
|---|---|---|---|
| 0:00 to 0:08 | Presenter hands a marker to judge one. Judge two puts on the blindfold. | "Please draw any single curve on these axes. We have not seen it before." | Phone home screen, airplane mode icon visible |
| 0:08 to 0:12 | Presenter photographs the board | "Airplane mode is on. The stopwatch starts now." | Camera view, then the stopwatch running |
| 0:12 to 0:16 | Phone converts. Ready chime plays. | "The curve is extracted by classical vision on the phone. No generative model draws it." | Extracted curve appears; stopwatch stops and stays visible |
| 0:16 to 0:20 | Overview sweep plays once. Phone is placed in front of judge two. | "That sweep is the whole shape in three seconds. Now it is your turn. Follow the vibration." | Pitch line draws left to right |
| 0:20 to 0:42 | Judge two traces with one finger and looks for the peak | Presenter stays quiet, then: "Tell us when you think you are at the highest point." | Finger dot on the curve, vibration bar rising and falling, pitch line |
| 0:42 to 0:45 | Peak pattern fires. Judge two says "here". | "That double pulse is the peak." | Finger dot at the peak, peak marker lights |
| 0:45 to 0:55 | Judge three holds the Talk button and asks a question | "Ask it: where does it cross zero?" Phone answers aloud in Hindi; the presenter repeats it in English. | Recognised question and the spoken answer as text |
| 0:55 to 1:00 | Presenter lifts the phone | "Board to fingertip, offline, on one phone." | Stopwatch result, plus the line "design target: under 20 seconds" |

Notes:

- The supplied whiteboard has two axes already drawn, with a few tick numbers. This keeps the demo inside the app's scope and follows the PRD mitigation of constraining the stage demo to a supplied board and marker.
- Tracing unlocks as soon as the curve is ready. Tick reading may still be running. If the numbers are not verified in time, the answer at 0:45 is relative ("about a third of the way across"), and the presenter says why. That is the designed behaviour, not a failure.
- If the judge's curve never crosses the x axis, the question changes to "where is the peak?".
- A blindfolded sighted judge is a stage device. It is not evidence about blind users, and the presenter must not present it as such.

## 3. Demo flow

```mermaid
sequenceDiagram
    participant J1 as Judge one
    participant PR as Presenter
    participant PH as Phone
    participant J2 as Judge two, blindfolded
    participant J3 as Judge three
    participant BS as Big screen

    J1->>PR: Draws one curve on the supplied board
    PR->>PH: Takes photo in airplane mode
    PH->>BS: Stopwatch starts
    PH->>PH: Extracts curve on device
    PH->>BS: Curve shown, stopwatch stops
    PH->>J2: Overview sweep
    J2->>PH: Traces with one finger
    PH->>J2: Vibration, pitch and pan
    PH->>BS: Finger dot, vibration bar, pitch line
    PH->>J2: Peak pattern
    J2->>PR: Says here
    J3->>PH: Asks where it crosses zero
    PH->>J3: Spoken answer from the extracted points
    PH->>BS: Question and answer as text
```

## 4. The 3-minute pitch

| Time | Section | Content |
|---|---|---|
| 0:00 to 0:25 | The problem | A teacher draws a graph on the board. For a blind student that moment is lost. Tactile graphics need special equipment and preparation ahead of the lesson, and a spoken description gives the answer away without teaching the skill. |
| 0:25 to 0:40 | The idea in one line | Photograph the drawing; seconds later the student traces it with one finger. Vibration marks the line, pitch gives height, stereo gives position. |
| 0:40 to 1:40 | Live demo | The 60-second demo above. |
| 1:40 to 2:10 | How it works and why it can be trusted | Curve extraction is deterministic computer vision, so the shape cannot be invented. An on-device vision-language model reads the axis numbers, and they are spoken only when a second reader agrees or a teacher confirms. Speech in and out is offline. Models load once per photo and are released, so tracing is a light workload. |
| 2:10 to 2:30 | Why this phone | Camera, large touch surface, linear haptic motor, stereo audio, microphone and NPU are all used, each for a job that matters. |
| 2:30 to 2:50 | Who it is for and who pays | Free for students. The planned revenue is a per-title conversion service for textbook publishers and ed-tech companies, with CSR and inclusive-education programmes as a route to blind schools. This is a hypothesis, not yet tested with customers. |
| 2:50 to 3:00 | Honest status and ask | What has been measured so far (filled in from real results before the pitch, or stated as not yet measured), the single-curve limit, and the next step: testing with blind students. |

Rules for the speaker: say "target" for any number that has not been measured, never claim user results that do not exist, and do not describe the approach as the first of its kind. Touch and sound graph exploration is an existing research area; the contribution is instant capture of a live classroom drawing, offline, with spoken questions in an Indian language.

## 5. Stage setup and equipment

| Item | Purpose | Notes |
|---|---|---|
| Finale phone (iQOO 16) | Runs everything | Charged, airplane mode on, do not disturb on, brightness fixed, app open on the home screen |
| Small whiteboard or flip chart with axes pre-drawn | Surface for the judge's curve | Matte if possible, to limit glare. A spare sheet is ready. |
| Two thick dark markers | Drawing | Thick strokes survive poor lighting better. One spare. |
| Blindfold or sleep mask | For the tracing judge | Clean, adjustable |
| Laptop | Mirrors the phone to the big screen | Connected to the phone by USB cable, so no wireless link is needed and airplane mode stays on |
| HDMI cable and adapters | Laptop to the hall projector | Test in the hall beforehand |
| Small external speaker or a line to the hall sound system | Makes tone and speech audible | Fed from the laptop if it can carry the phone's audio, otherwise from the phone |
| Wired earbuds | For the tracing judge, if the hall is loud | Stereo pan is clearer in earbuds than from phone speakers |
| Table or stand at standing height | The phone lies flat for tracing | A non-slip mat under the phone |
| Portable light | Even light on the board | Only if the hall lighting is poor |
| Power bank and cable | Keeps the phone charged between runs | Unplugged during the demo if the device log is being judged on battery |
| Printed backup graphs | Used if the board cannot be photographed | Two or three single-curve graphs on paper |

Roles: one presenter speaks, one operator handles the phone and the laptop. Neither touches the tracing surface while the judge is tracing.

Whether USB mirroring with audio works on the finale phone, and whether the hall allows a laptop on the projector, are both unknown and must be checked in the first hours of the finale.

## 6. What goes on the big screen

The app is planned to have a presenter view, used only for demos. It draws on the phone screen and is mirrored as it is, so the audience sees exactly what the phone is doing.

| Element | What it shows | Why |
|---|---|---|
| Mirrored finger | A dot where the finger is, over the extracted curve and the rectified photo | The audience cannot feel the phone; this shows the search for the line |
| Vibration bar | Current haptic strength, 0 to 100 percent | Makes the vibration visible: it rises as the finger nears the line |
| Pitch line | A scrolling trace of the tone's frequency | Shows that pitch follows the curve's height |
| Pan indicator | A marker sliding between L and R | Shows the stereo position |
| Stopwatch | Time from photo taken to tracing unlocked | The speed claim, shown as measured live, next to the stated target |
| Status chips | Airplane mode, scale status (verified, teacher confirmed or relative), which processor ran the model | Shows offline operation and the honesty rule for numbers |
| Question and answer text | The recognised question and the answer | Lets the hall follow the Hindi exchange |

The presenter view adds drawing work during tracing. Its effect on frame rate and battery is not known yet and will be checked, since both may be logged on the device.

## 7. Fallback plans

Each fallback is a step down, tried in order. The presenter says plainly what happened; a visible recovery is better than a hidden one.

| What can fail | Signs | Fallback, in order |
|---|---|---|
| Bad lighting, glare or shadow on the board | App keeps giving framing guidance, or extraction fails | 1. Change the angle and move closer. 2. Switch on the portable light. 3. Ask the judge to redraw on the matte spare sheet on the table. |
| Curve not extracted | App says no single curve was found | 1. Retake once, as the app suggests. 2. If the drawing has two lines or a closed shape, say that this is the app refusing to guess, and ask for a single curve. 3. Photograph a printed backup graph. 4. Open a saved graph from the on-device library and state that it was captured earlier. |
| Audio not audible in the hall | Judges lean in, the back rows cannot hear | 1. External speaker or hall sound system. 2. Earbuds for the tracing judge, with the pitch line on the big screen carrying the sound for the audience. 3. Presenter narrates what the pitch line shows. |
| Vibration not felt | Judge reports nothing | 1. Raise vibration strength in settings. 2. Check the phone is not in a mode that mutes haptics. 3. Use Guide me, whose pulses are stronger and discrete. |
| Model slow or fails to load | Stopwatch passes the target, or numbers never verify | 1. Carry on: tracing does not wait for tick reading. 2. Answer on the relative scale and explain the rule. 3. Use sighted confirmation of the candidate values on screen. 4. If the NPU path fails, the GPU or CPU path runs, slower. |
| Speech not recognised in a noisy hall | App asks for a repeat | 1. Repeat once, closer to the microphone. 2. Use the fixed question menu, which is the app's own fallback. |
| Phone hot or throttled | Slow conversion, warm case | 1. Rest the phone out of its case between runs; models are released after each conversion. 2. Skip a fresh conversion and trace a saved graph. 3. Lower screen brightness and close the presenter view. |
| Screen mirroring fails | Big screen blank | 1. Swap the cable. 2. Point the laptop camera at the phone. 3. Run without the big screen and describe what the judge is feeling. |
| Judge cannot find the peak in time | 20 seconds pass | 1. Switch to Guide me and let the pulses lead the judge there. 2. Say honestly that tracing takes practice, and that the tutorial exists for that reason. |

A full video recording of a successful run will be kept on the laptop as a last resort, clearly labelled as a recording. It is not a substitute for the live demo and will not be presented as live.

## 8. Likely judge questions, with honest answers

**Why not just have an AI describe the graph?**
A description gives the student the answer: "it rises to a peak and then falls". The lesson and the exam ask the student to find the peak, the crossing and the steep part themselves, which is a spatial skill. Tracing lets them do that. A generated description can also be wrong with no way for a blind student to check it. Sparsh Graph keeps spoken questions as well, with answers computed from the extracted points. Whether tracing actually beats description on these tasks is something we plan to measure, not something we have shown.

**Has this been done before?**
Partly, yes. Exploring graphs by touch and sound has been studied in accessibility research, and we build on that work. We do not claim to have invented it. A tablet app has also let teachers photograph the board and add vibration and audio by hand. What we add is automatic conversion: a photo of a hand-drawn curve becomes explorable on an ordinary phone with no manual tracing or sighted authoring step, fully offline, with spoken questions in Hindi. Our survey of related work, with sources, is in [prior art and positioning](14-prior-art-and-positioning.md); we did not find that combination, which is not the same as saying it does not exist.

**Who pays?**
The student app is planned to stay free. The intended paying customers are textbook publishers and ed-tech companies that need accessible versions of their graphs, through a per-title conversion service. Blind schools would be reached through CSR and inclusive-education programmes. This is a hypothesis. We have no customers, no agreed price and no signed partners yet.

**Have blind users tested it?**
No. Sessions with blind users through an NGO are planned for days 3 to 5 of the prototype round. Until then the design rests on our reading of the problem and on existing research, and it may change once real users try it. The demo's blindfolded judge is not a substitute for that testing.

**Why does this need a flagship phone?**
Tracing itself does not: it is a light workload that needs a touchscreen, a vibration motor and stereo audio. The heavy part is reading axis numbers with a vision-language model and recognising speech offline. A fast NPU is what should make the 20 second target reachable, and that is still a target, not a measurement. The dual-axis haptic motor and large display should also give finer rendering and a bigger canvas. On a slower phone the plan is that tracing still works on a relative scale while number reading takes longer. We have not measured that either.

**What about graphs with two lines?**
Out of scope for now, on purpose. One vibration motor cannot separate two overlapping lines. If the app sees two curves of similar span it says so and asks for a retake; it does not pick one or merge them. The planned extension after the Cup is switching between curves with a gesture, with a different timbre for each.

**What if it reads the numbers wrong?**
Two independent readers must agree before a number is spoken: a vision-language model and a separate text recogniser, checked against a straight-line fit of tick positions. If they disagree, the app uses relative positions or asks a sighted person to confirm. Two readers can still agree on a wrong value; we plan to measure how often.

**How accurate is the curve extraction?**
Not yet measured. The plan is a test set of at least 30 photos of messy graphs on whiteboard, blackboard, notebook and print, with hand-labelled key points, reporting the success rate and the position error. Results will be shown as measured, including failures.

**Why offline? A cloud model would read the graph better.**
Many classrooms have weak or no connectivity, and photos of school work should not need to leave the phone. Offline also makes the delay predictable. The curve itself does not use a large model at all.

**What does it do to battery and heat?**
The design keeps heavy work brief: models run once per photo and are released, and tracing uses little processing. We have not measured energy or temperature yet. The test plan includes energy per conversion and temperature over a 10-minute session.

**What happens with a bad photo?**
The app says it could not find a single curve and offers a retake. It never guesses a shape.

## 9. Mapping to the finale scoring

| Criterion | Points | What in the demo addresses it | Evidence we plan to bring | Honest gap today |
|---|---|---|---|---|
| Working solution on the phone | 30 | The full path live: judge's drawing, photo, trace, peak found, spoken answer | The live run, plus saved runs on the device | Nothing is built yet |
| Use of AI and the phone | 20 | On-device vision-language model and text recogniser for axis numbers, offline speech recognition, deterministic vision for the curve; camera, touchscreen, haptic motor, stereo audio, microphone and NPU each in use | Status chips showing the model path; a one-line account of what each phone feature does | NPU path on the finale phone is unproven; GPU and CPU fallback planned from day one |
| Performance and integrity as logged on the device | 10 | Models loaded on demand and released; tracing is light; airplane mode throughout | The device's own logs for battery, heat, memory, CPU and GPU load and frame rate; our stage timings for photo to touch | No measurements yet; the presenter view's cost is unknown |
| Innovation and track fit | 15 | Live capture of a classroom drawing turned into touch within the lesson; Smart Education track, inclusive classroom | The blindfolded trace, and a clear statement of what is prior work and what is ours | Related-work comparison not yet written |
| Business viability | 15 | Free student app; per-title conversion for publishers and ed-tech; CSR route to blind schools | Any real conversations or figures collected before the finale, labelled as such | No customers, prices or partners yet |
| Pitch | 10 | The 3-minute outline above, one speaker, one operator, rehearsed fallbacks | Rehearsal timings | Not yet rehearsed |

"Integrity" is read here as: the device log should show the work really happening on the phone, with no network use. Running the whole demo in airplane mode is the plan for showing that. If the organisers define the term differently, this row will be updated.

## 10. Rehearsal checklist

- Run the full 60 seconds at least ten times on the finale phone and record every stopwatch time, including the failures.
- Rehearse each fallback in section 7 once, deliberately.
- Test in the hall, or under similar lighting and noise, before the slot.
- Have someone outside the team do the blindfolded trace with no coaching, to see how long a first-time user needs.
- Check the Hindi answers with a native speaker.
- Replace every "target" in the pitch with a measured number where one exists, and leave it as "target" where it does not.
