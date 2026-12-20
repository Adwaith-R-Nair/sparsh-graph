# Demo and pitch script

*Status: v0.3, rewritten on 20 December 2026 for the round two app and checked against its code. Timings marked "target" are rehearsal targets; measured figures are from a OnePlus CPH2447 (Android 16) and say so. The script must be rehearsed on the finale phone and corrected after the first full run.*

This is the plan for showing Sparsh to judges at the finale.

## 1. What the demo must prove

1. A curve drawn in front of the judges becomes touchable on the phone within seconds, with no sighted authoring step.
2. A person who cannot see the screen can find the peak with one finger, and where two lines meet.
3. The phone answers a spoken question about the same graph, and every AI answer is checked by the app.
4. The core runs in airplane mode; with a network, the same phone also describes surroundings and finds objects.

## 1a. What the app can and cannot show today

| Step | In the app today |
|---|---|
| Photograph the drawing | Sparsh's own camera speaks aiming words ("Left", "Closer", "Hold still") and takes the photo itself. "Take it now" takes it at once |
| Photo to touch | Classical vision on the phone. Measured 493 ms for the first bundled test drawing on the test phone; real photos not timed |
| Ready cue | The app speaks "The graph is ready. Slide one finger slowly." |
| Overview sweep | "Play sound" in "More questions" plays the whole graph as a three second sweep |
| Trace and find the peak | Tone for height, stereo pan, four vibration bands, two pulses and a high blip at a peak; one spoken word when the finger loses the line |
| Spoken question | "Ask a question", in Hindi or English. Online: the AI picks one of the app's own answers and the app checks it. Offline: phrase rules answer the common questions (highest, lowest, crossings, how many peaks). Speech recognition itself needs the phone's offline language pack, or internet |
| Numbers | From a photo: spoken only after the teacher confirms both axes on the numbers screen. From an equation: exact, spoken at once |
| Two lines | Typed as equations (`x + y = 5 and x - y = 1`): second line dashed, "Line 1" / "Line 2" spoken, meeting point buzzed and spoken |
| Big screen | The phone screen mirrored: the curve, the finger dot, the status line, the last sentence spoken |
| Describe around me, Find something | Need internet (or Gemini Nano). Describe: first words 0.8 to 1.2 s after the frame, measured. Find: guided by the phone's object tracker between AI looks |
| Not built | A stopwatch on screen, a saved library of graphs, a vibration strength setting, two automatic number readers, a vision-language model for axis numbers |

Statements the speaker must not make:

- That a vision-language model reads axis numbers, that two readers check them, or that speech recognition is fully offline.
- That curve extraction has an accuracy figure for real photos. It has been scored on computer-made drawings only.
- That blind users have tested it. None has yet.
- That everything runs offline. The core does; the AI features do not.

Statements the speaker can make, because the code or a measurement supports them:

- No generative model draws or changes a curve.
- No axis number read from a photo is spoken until a teacher confirms both axes; tests enforce this.
- Every AI answer is checked before it is spoken: allowed actions only, numbers only from the app's facts, payments and PINs refused, the natural voice checked against its script.
- 321 unit tests and 42 instrumented tests on a phone pass (20 December 2026; take the counts from the [build log](../BUILD_LOG.md) on the day).

## 2. The 60-second demo

| Time (target) | On stage | Said aloud | On the big screen |
|---|---|---|---|
| 0:00 to 0:08 | Judge one draws a curve on paper with the supplied marker. Judge two puts on a blindfold. | "Please draw any single curve on these axes. We have not seen it before." | Home screen, airplane mode on |
| 0:08 to 0:16 | Presenter taps "Photograph a graph or diagram" and points the phone | "The camera tells us how to aim, and takes the photo by itself." | Camera view; the aiming word on screen |
| 0:16 to 0:20 | The graph opens | "The curve is found by classical vision on the phone. No generative model draws it." | The extracted curve |
| 0:20 to 0:42 | Judge two traces with one finger and looks for the peak | "Follow the vibration. Tell us when you think you are at the highest point." | Finger dot on the curve |
| 0:42 to 0:45 | Peak cue. Judge two says "here". | "That double pulse is the peak." | Finger dot at the peak |
| 0:45 to 0:55 | Judge three taps "Ask a question" and asks "where is the highest point?" | The phone answers; the presenter repeats it if the hall is loud | The answer in the sentence bar |
| 0:55 to 1:00 | Presenter lifts the phone | "Board to fingertip, on one phone, with no internet." | The graph |

Notes:

- The supplied sheet has two axes already drawn. Dark marker on matte paper keeps the demo inside what the app reads well.
- Without a teacher's confirmation, answers about a photo are relative ("about a third of the way across"). That is the designed behaviour. To show exact numbers, use the equation step below.
- If airplane mode is on and the phone has no offline speech pack, use the "Highest point" button instead of speaking, and say why.
- A blindfolded sighted judge is a stage device, not evidence about blind users.

## 2a. Optional extensions, two minutes

1. **Two lines.** In Practice, tap "Two lines: x + y = 5 and x − y = 1". The blindfolded judge slides along a line, hears "Line 1", reaches the meeting point and hears "The lines meet here: 3, 2".
2. **Find something** (network on). Tap "Find something", then "Charger", and sweep across a table with a charger on it. "Found the charger, on your left", then "Right… Straight ahead".
3. **Describe around me** (network on). Point at the judges' table; one short sentence. Turn away mid-sentence: it stops and describes the new view.

## 3. Demo flow

```mermaid
sequenceDiagram
    participant J1 as Judge one
    participant PR as Presenter
    participant PH as Phone
    participant J2 as Judge two, blindfolded
    participant J3 as Judge three

    J1->>PR: Draws one curve on the supplied sheet
    PR->>PH: Photograph a graph or diagram
    PH->>PR: "Left", "Closer", "Hold still", then takes the photo
    PH->>PH: Extracts the curve on the phone
    PH->>J2: "The graph is ready"
    J2->>PH: Traces with one finger
    PH->>J2: Vibration, pitch and pan; peak cue
    J2->>PR: Says here
    J3->>PH: Asks where the highest point is
    PH->>J3: Spoken answer from the extracted curve
```

## 4. The 3-minute pitch

| Time | Section | Content |
|---|---|---|
| 0:00 to 0:25 | The problem | A teacher draws a graph on the board. For a blind student that moment is lost. Tactile graphics need special equipment and preparation ahead of the lesson, and a spoken description gives the answer away without teaching the skill. |
| 0:25 to 0:40 | The idea in one line | Photograph the drawing; seconds later the student traces it with one finger. Vibration marks the line, pitch gives height, stereo gives position. |
| 0:40 to 1:40 | Live demo | The 60-second demo above. |
| 1:40 to 2:10 | How it works and why it can be trusted | The curve is found by deterministic computer vision on the phone, so the shape cannot be invented. Numbers from a photo are spoken only after a teacher confirms them; numbers from an equation are exact. The AI understands questions, reads pages and describes surroundings, and every answer is checked by the app before it is spoken. The core works offline. |
| 2:10 to 2:30 | Why this phone | Camera, touchscreen, haptic motor, stereo audio and microphone each do a job. Where the phone has Gemini Nano, the AI runs on the phone itself; otherwise in the cloud. |
| 2:30 to 2:50 | Who it is for and who pays | Free for students. The hypothesis is a yearly fee per school (Rs 15,000 to test first), paid by state inclusive-education cells, CSR programmes and NGOs. Outreach is drafted; no funder or school has agreed to anything. |
| 2:50 to 3:00 | Honest status and ask | What has been measured (photo to touch on a test drawing, live description timing), what has not (real photos, blind users), and the next step: testing with blind students. |

Rules for the speaker: say "target" for any number that has not been measured, never claim user results that do not exist, and do not describe the approach as the first of its kind.

## 5. Stage setup and equipment

| Item | Purpose | Notes |
|---|---|---|
| Finale phone (iQOO 16) | Runs everything | Charged, do not disturb on, app open on the home screen. Airplane mode for the core demo; Wi-Fi for the extensions |
| Matte sheets with axes pre-drawn | Surface for the judge's curve | A spare sheet is ready |
| Two thick dark markers | Drawing | One spare |
| Blindfold or sleep mask | For the tracing judge | Clean, adjustable |
| Laptop | Mirrors the phone to the big screen | USB cable, so no wireless link is needed |
| HDMI cable and adapters | Laptop to the hall projector | Test in the hall beforehand |
| Small external speaker | Makes tone and speech audible | |
| Wired earbuds | For the tracing judge, if the hall is loud | Stereo pan is clearer in earbuds |
| Table at standing height, non-slip mat | The phone lies flat for tracing | |
| Charger, keys, a bottle on the table | Find something and Describe around me | |
| Printed backup graphs | If the drawing cannot be read | Two or three single-curve graphs |

Roles: one presenter speaks, one operator handles the phone and the laptop. Neither touches the tracing surface while the judge is tracing. Whether USB mirroring with audio works on the finale phone must be checked in the first hours of the finale.

## 6. What goes on the big screen

The phone screen, mirrored as it is: the graph with a dot at the finger, the status line (whether numbers are confirmed or exact), the bar with the last sentence the app spoke, and the camera view with the aiming word or the description. There is no separate presenter view; the band and pitch readout exists behind a code switch (`Flags.PRESENTER_CHIPS`) and is off.

## 7. Fallback plans

| What can fail | Signs | Fallback, in order |
|---|---|---|
| Glare or shadow on the sheet | The aiming word keeps changing, or "too dark" | 1. Change the angle and move closer. 2. Better light. 3. The spare matte sheet. 4. "Take it now". |
| Curve not extracted | "Please take the photo again", or it opens as a diagram | 1. "Try another photo" reopens the camera. 2. Say that the app refuses to guess. 3. Photograph a printed backup graph. 4. Open a practice graph or type the equation. |
| Audio not audible | The back rows cannot hear | 1. External speaker. 2. Earbuds for the tracing judge. 3. The presenter reads the sentence bar aloud. |
| Vibration not felt | Judge reports nothing | 1. Check the phone is not in a mode that mutes vibration. 2. Use "Guide me", which speaks the way to the line. |
| Speech not recognised | "I did not hear a question" | 1. Repeat closer to the microphone. 2. Use the question buttons. |
| No network for the extensions | "Your phone is not connected to the internet" | 1. Turn Wi-Fi on. 2. Skip the extensions; the core demo does not need them. |
| Screen mirroring fails | Big screen blank | 1. Swap the cable. 2. Point the laptop camera at the phone. 3. Run without the big screen. |
| Judge cannot find the peak in time | 20 seconds pass | 1. "Way to the peak" says which way. 2. Say that tracing takes practice, which is why "Learn to trace" exists. |

A recording of a successful run is kept on the laptop as a last resort, clearly labelled as a recording.

## 8. Likely judge questions, with honest answers

**Why not just have an AI describe the graph?**
A description gives the student the answer. The lesson asks the student to find the peak, the crossing and the steep part themselves. Tracing lets them do that, and spoken questions are there as well, answered from the extracted curve. Whether tracing beats description is something we plan to measure.

**Has this been done before?**
Partly. Touch and sound graph exploration is established research, and tools exist where a teacher photographs the board and authors the touch layer by hand. What we add is automatic conversion on an ordinary phone, exact equations and two-line solutions by touch, checked AI answers in Hindi, and everyday reading and finding in the same app. The survey is in [prior art and positioning](14-prior-art-and-positioning.md).

**Who pays?**
Not the student. The hypothesis is a yearly fee per school paid by inclusive-education budgets, CSR and NGOs. Outreach emails are drafted and logged; nobody has agreed to anything yet.

**Have blind users tested it?**
No. The app has been tested on a phone by the team and in a first-use review, not by blind users. Sessions with blind users through an NGO are the next step, and the design may change after them.

**Is it all offline?**
The core is: tracing, equations, built-in diagrams, button questions, quizzes and offline page reading. Understanding spoken questions in full, describing surroundings, finding objects and the natural voice use an online AI, or Gemini Nano where the phone has it. Without either, the app says why and falls back.

**What about graphs with two lines?**
From a photo, the app reads one curve and refuses to guess between two. Typed as equations, two or three lines work today: the second is dashed, each is named as the finger reaches it, and the meeting point is felt and spoken.

**What if it reads the numbers wrong?**
The app never speaks an axis number it read from a photo by itself. Text recognition proposes values, a teacher checks them against the photo and confirms, and only then are numbers spoken. A wrong confirmation would be spoken, so that step needs care.

**How accurate is the curve extraction?**
Not yet measured on real photos. On computer-made test drawings the error is small (see the [build log](../BUILD_LOG.md)). A test set of at least 30 real photos of messy graphs is planned.

**Can the AI say something wrong or harmful?**
Every answer is checked before it is used: graph answers may only use the app's own facts and numbers; the assistant cannot press pay, send money, PIN or delete; the expiry date rule on the phone overrules the AI; for a medicine it never says to take or not take it; and the natural voice is stopped if it drifts from the sentence it was asked to read.

**What does it do to battery and heat?**
Not measured yet. Vision runs once per photo; tracing is light; the camera screens analyse a few frames a second.

## 9. Mapping to the finale scoring

| Criterion | Points | What in the demo addresses it | Honest gap today |
|---|---|---|---|
| Working solution on the phone | 30 | The full path live: drawing, aiming camera, trace, peak, spoken answer; two lines; find and describe | Real photos not scored; no blind users yet |
| Use of AI and the phone | 20 | Deterministic vision for the curve; ML Kit text, labelling and object tracking on the phone; Gemini Nano where available, cloud otherwise, all checked; camera, touchscreen, haptics, stereo audio, microphone | The finale phone's Gemini Nano path is not yet tried |
| Performance and integrity as logged on the device | 10 | Core in airplane mode; vision once per photo | Energy and heat not measured |
| Innovation and track fit | 15 | Live classroom graph to touch; equations and two-line solutions by touch; inclusive classroom | Tracing versus description not yet measured |
| Business viability | 15 | Free for students; school licence hypothesis; drafted outreach | No agreement with any payer |
| Pitch | 10 | The 3-minute outline, one speaker, one operator, rehearsed fallbacks | Not yet rehearsed on the finale phone |

## 10. Rehearsal checklist

- Run the full 60 seconds at least ten times on the finale phone, in hall-like light, and record every result, including failures.
- Rehearse each fallback in section 7 once.
- Have someone outside the team do the blindfolded trace with no coaching.
- Check the Hindi answers with a native speaker.
- Check whether the finale phone has Gemini Nano (Settings shows it) and whether its offline speech pack is installed.
- Replace every "target" with a measured number where one exists.
