# Interaction design: the non-visual language

*Status: draft v0.3. Sections 1 to 9 are the design as planned before the build. Section 1a, first written for 0.1.0, was amended on 20 December 2026 for the round two app. The cues have been tried by the team on a phone, not with a blind tester.*

This document describes how a student is meant to use Sparsh Graph without sight: what each vibration and sound means, which gestures do what, which modes exist, and what the app says. Nothing here is tested, and only part of it is built (section 1a). Every duration, frequency and threshold is a starting value to be tuned with blind testers. Items marked "LLD" come from the [low-level design](04-low-level-design.md). Items marked "proposed" are new in this document and are open to change.

## 1. Rules the design follows

1. **One meaning per channel.** Vibration means "how close is my finger to the line". Pitch means "how high is the line here". Left to right sound position means "how far across am I". Speech carries words and numbers. The channels do not swap jobs.
2. **Continuous cues for shape, short cues for events.** Anything that changes smoothly (distance, height, position) is a continuous signal. Anything that happens at one place (a peak, an axis) is a short, separate pattern.
3. **Speech stays out of the way.** While the finger is tracing, the app does not talk unless asked. Speech interrupts itself when the student starts a new action.
4. **Nothing is spoken as fact unless it is verified.** Numbers are spoken only when the scale status is `VERIFIED` or `TEACHER_CONFIRMED`. Otherwise positions are relative (section 7).
5. **Every gesture has a second route.** Each action is also a labelled button outside the tracing surface, and the main ones are also voice commands, so no student depends on one gesture.

## 1a. In the prototype

The 0.1.0 prototype had a smaller language than the one planned below, and the paragraphs after this one describe it as written then. Round two added, from the code: two pulses and a spoken point where two lines meet ("The lines meet here: 3, 2") and "Line 1" / "Line 2" when the finger moves to another line; the camera's aiming words ("Left", "Right", "Up", "Down", "Closer", "Back a little", "Hold still", "Too dark") with a pulse that quickens as the aim improves, spoken only when the advice changes and holds for 0.7 s; the finder's words ("Found the charger, on your left", "Left", "Right", "Straight ahead", "It's right in front of you. Reach out.", "Lost it. Turn back slowly.") with quickening pulses; the voice guide (first tap names a button, second uses it, each screen announces itself); volume-up twice to repeat and hold volume-down to stop; and short earcons while the AI is thinking. The files are `app/src/main/java/app/sparsh/graph/ui/TraceScreen.kt`, `trace/TraceView.kt`, `trace/TraceEngine.kt`, `core/trace/TraceMapper.kt`, `core/guide/GuideEngine.kt`, `core/qa/Phrases.kt`, `core/aim/` and `ui/VoiceGuide.kt`. The numbers are starting values, not tuned with blind users.

### The rules of section 1

| Rule | In the prototype |
|---|---|
| 1 One meaning per channel | Kept, with one exception by design: finger guidance is spoken, so speech also carries a direction |
| 2 Continuous cues for shape, short cues for events | Kept |
| 3 Speech stays out of the way | Mostly kept. While the finger is on the line the app says nothing. A finger that has been out of range of the line for about a second hears one word. "Stop" silences the guidance for the finger that is down; the rescue word can come again at the next touch |
| 4 Nothing spoken as fact unless verified | Kept, and stricter: only a teacher's confirmation unlocks numbers. The states are `VERIFIED` and `SHAPE_ONLY`. There is no per-axis status |
| 5 Every gesture has a second route | Changed. There are no gestures to need a second route. Every action is a button, and there are no voice commands |

### Cues that exist

| Cue in section 2 | In the prototype |
|---|---|
| Line vibration | Four steps, not a smooth fade: within 2.5, 5, 8 and 12 mm of the line, measured on the glass. Strongest on the line. A step is held until the finger is 1.2 times its distance away, so it does not flicker |
| Line vibration, fallback | Built: four pulse rates on a phone with no amplitude control. On a phone with no vibration motor, a short high blip plays when the finger reaches the line |
| Height tone | Built: 220 to 880 Hz from the curve's height at the finger's horizontal position |
| Tone loudness | Built, and larger than planned: quietest far from the line, loudest on it |
| Position pan | Built |
| Silence | Built: no tone over a gap in the line or outside the plot |
| Axis click, axis tick | Not built |
| Peak pattern | Changed: one short vibration cue (two ticks) and a high blip, once per entry within 4 mm of the peak |
| Trough pattern | Changed: three short pulses and a low blip. A peak has two pulses and a high blip |
| x axis crossing | Not in the plan as a pattern. The prototype gives one long buzz with no blip |
| Edge bump | Changed: one short vibration click when the finger leaves the plot, and the tone stops |
| Ready chime | Not built. The app speaks "The graph is ready. Slide one finger slowly." |
| Listening on, listening off | Do not apply. There is no microphone use |
| Working ticks | Not built. The home screen shows "Reading the photo..." as text, marked so that a screen reader announces it |
| Problem tone | Not built. The retake screen speaks the reason |
| Guide pulses, guide side, up chirp, down chirp, arrival pattern | Not built. Guidance is spoken words, described below |

While the app speaks, the tone drops to 0.15 of its level, so the words are easier to hear. There are no settings, so the speech rate is the phone's own.

### Finger guidance, as built

- **Rescue word.** While tracing, if the finger has been out of range of the line (more than 12 mm away, where there is no vibration) for 0.8 seconds, the app says one word: "up", "down", "left" or "right" (in Hindi when a Hindi voice is installed). It says at most one word every 2 seconds, and nothing while the app is already speaking. When the finger is back on the line, a short high blip confirms it.
- **End of the line.** When the finger, on the line, reaches the right end, the app says "End of the line." once.
- **Guide me.** The button says "Move your finger to the left end of the line.", then gives direction words until the finger has rested within 6 mm of the left end for 0.3 seconds. Then it says "Start. Go right."
- **Way to the peak.** A separate button. It speaks one sentence, for example "The highest point is up and to the right of your finger." It does not lead the finger there.
- An arrow is also shown in the status bar for a sighted helper.

### Gestures, as built

| Planned in section 3 | In the prototype |
|---|---|
| One finger down and move: trace | Built. One finger traces at a time. If it lifts, the trace ends, even if another finger is still down. The next finger that lands traces |
| Double tap: where am I | Not built. "Where am I" is a button |
| Long press: start Guide me | Not built. "Guide me" is a button |
| Two finger tap: play the sweep | Not built. "Play sound" is a button |
| Other gestures in section 3 | Not built |
| Control strip with Play, Guide, Talk, Close | Changed: a panel of buttons on the right of the screen, on two pages |
| Leaving the surface | The system back gesture, made twice within 4 seconds. The first one gives a vibration cue and says "Go back once more to leave." The edges of the trace surface are excluded from the system back gesture, as far as Android allows. A teacher can also press and hold "Teacher" and choose "Close this graph" |

How a button is used without sight. With TalkBack off, the first tap on a button only speaks its name. A second tap on the same button within 4 seconds uses it. "Stop" always acts on the first tap. With TalkBack's touch exploration on, the app adds nothing: TalkBack speaks the button on touch and uses it on a double tap. A sighted presenter can switch the first tap off on the home screen. The "Teacher" button only speaks "This button is for the teacher." on a tap, so a student cannot open the teacher's screens by accident.

With TalkBack on, one finger on the trace surface arrives as hover events, and the surface treats them as tracing. Its description, "Graph surface. Slide one finger slowly to feel the line.", is meant to be spoken once, on the first landing. The opening hint then adds "Move slowly. A fast swipe leaves the graph." None of this has been tried on a phone.

### Modes, as built

| Planned in section 4 | In the prototype |
|---|---|
| Free trace | Built. It is the trace screen |
| Overview ("play" sweep) | Built, but it does not play by itself when the graph is ready. The "Play sound" button starts it: the app says "Listen." and plays the curve left to right in 3 seconds. A touch on the surface stops it |
| Guide me | Changed: spoken guidance to the left end of the line, inside the trace screen |
| Ask | Changed: a button press, with no listening state |
| Draw it back | New, not in section 4. "My turn to draw" hides the curve. The student draws it in one stroke, left to right. The pitch follows the finger's own height, and there is no vibration. On lifting, the app speaks a similarity score out of 100 and one sentence of feedback |

### Tutorial and phrases

The first-run tutorial of section 5 is not built. The four built-in practice shapes on the home screen (two bumps, a sine wave, a straight line, an arch with a gap) are what a new student can practise on.

The phrase catalogue of section 6 is not used word for word. The sentences the app speaks are in `core/qa/Phrases.kt` and `core/qa/Resolvers.kt`, each in Hindi and English. The Hindi has not been checked by a native speaker. Phrases about framing the camera, listening, saving and the library have no counterpart, because those features are not built.

### Relative positions

Section 7 is built as written. The nine bands and their thresholds in `Phrases.bandIndex` match the table in section 7 exactly. Two things differ. The status is one value for the whole graph, so the mixed status case in section 7 (one axis verified, the other not) cannot happen. The state after a teacher confirms is `VERIFIED`, not `TEACHER_CONFIRMED`, and the sentence spoken then is "A teacher has checked the numbers." And the sentence the app says when numbers are not available is always "A teacher has not checked the numbers on this graph yet. Positions will be given approximately." The detailed reason is shown on screen as text.

## 2. Cue vocabulary

### 2.1 Continuous cues

| Cue | Channel | Meaning | When it fires | How it is told apart | Source |
|---|---|---|---|---|---|
| Line vibration | Haptic, amplitude | Finger is near the line. Stronger means closer, strongest on the line. | Finger is within the capture radius (about 0.06 of the plot size) of the curve | The only steady vibration in the app. It fades smoothly; it never pulses when amplitude control is available. | LLD 4.2, 4.3 |
| Line vibration, fallback | Haptic, pulse rate | Same meaning on phones without amplitude control. Faster pulses mean closer. | Same as above | Regular, even pulses whose rate changes smoothly with distance | LLD 4.3 |
| Height tone | Audio, pitch | Height of the curve at the finger's horizontal position. Higher pitch means a higher line. | Finger is down anywhere over a part of the plot that has a curve | A steady sine tone, about 220 to 880 Hz on a logarithmic map. It is the only sustained tone. | LLD 4.2, 4.4 |
| Tone loudness | Audio, gain | Slightly louder when the finger is on the line | With the height tone | A small change only, so it supports the vibration and does not replace it | LLD 4.2 |
| Position pan | Audio, stereo | Finger's left to right position | With the height tone | The tone moves between the ears: fully left at the left edge, centre in the middle, fully right at the right edge | LLD 4.2, 4.4 |
| Silence | Audio | The curve has a gap here, or there is no curve at this horizontal position | Finger is over a gap | The tone stops, with a short fade so it does not click | LLD 4.2 |

### 2.2 Event cues

| Cue | Channel | Meaning | When it fires | How it is told apart | Source |
|---|---|---|---|---|---|
| Axis click | Audio, one soft click | The finger has crossed an axis | Finger position passes over the x axis or the y axis | Very short and unpitched, unlike the tone | LLD 4.2 |
| Axis tick | Haptic, one sharp tick | Same event, felt as well as heard | With the axis click | A single sharp tick, clearly shorter than any line vibration | Proposed |
| Peak pattern | Haptic, two quick pulses, with a short high double beep | Finger is at a local maximum | Finger enters a small radius around a peak. Fires once per entry, not repeatedly. | Two pulses, and the beeps are high | LLD 4.2 (pattern), details proposed |
| Trough pattern | Haptic, one longer pulse, with a short low beep | Finger is at a local minimum | Finger enters a small radius around a trough. Fires once per entry. | One pulse, not two, and the beep is low | LLD 4.2 (pattern), details proposed |
| Edge bump | Haptic, dull double thud | Finger has reached the edge of the tracing area | Finger leaves the plot rectangle | Low and soft, and the tone stops at the same moment | Proposed |
| Ready chime | Audio, two rising notes | The curve is ready to trace | Conversion produces a curve | Only heard once per graph, followed by speech | Proposed |
| Listening on | Audio, one rising blip, with a tick | The microphone is open | Push to talk begins | Rising | Proposed |
| Listening off | Audio, one falling blip | The microphone is closed | Push to talk ends | Falling | Proposed |
| Working ticks | Audio, slow soft ticks | The phone is busy (converting, or reading numbers) | During conversion, and quietly while tick reading continues | Slow, even and quiet. Stops when the work ends. | Proposed |
| Problem tone | Audio, two low notes | Something did not work. Speech follows with the reason. | No single curve found, speech not recognised, and similar | Low and falling, always followed by a spoken explanation | Proposed |

### 2.3 Guide me cues

| Cue | Channel | Meaning | When it fires | How it is told apart | Source |
|---|---|---|---|---|---|
| Guide pulses | Haptic pulses with a matching soft tick sound | Distance to the target. Faster means closer. | Throughout Guide me | Separate pulses with clear gaps, unlike the steady line vibration | LLD 4.5 |
| Guide side | Audio, pan of the tick sound | Which way to move sideways. The tick is heard on the side the finger should move toward. | Throughout Guide me | Uses the same left and right sense as tracing | LLD 4.5, direction proposed |
| Up chirp | Audio, short rising chirp | The target is above the finger: move up | When the finger is level with the target sideways but below it, and at intervals otherwise | Rising | LLD 4.5 |
| Down chirp | Audio, short falling chirp | The target is below the finger: move down | As above, when the finger is above the target | Falling | LLD 4.5 |
| Arrival pattern | Haptic, three quick pulses, with a three note rising sound | The finger is on the target | On arrival | The only triple pattern in the app | LLD 4.5 (pattern), details proposed |

During Guide me the height tone is planned to play more quietly, so the guide cues stand out. This is a proposal to test.

### 2.4 Speech

Speech uses the phone's text to speech voice at the rate set in settings (F18). It is used for framing guidance, status, answers, the tutorial and "where am I". It is never the only signal for a spatial event: a peak always has its pattern, whether or not it is also named aloud.

## 3. Gesture map

### 3.1 On the tracing surface

| Gesture | Action | Why this gesture |
|---|---|---|
| One finger, move | Free trace: vibration, tone and pan follow the finger | The core action must be the simplest one |
| One finger, lift | Sound and vibration stop | Silence on demand, with no command to remember |
| One finger, double tap | "Where am I": speaks the last traced position and the nearest feature | Familiar to screen reader users as "act on this" |
| One finger, long press (held still from the moment of touch for about 1 second) | Start Guide me to the nearest feature not yet visited. A tick confirms. | Does not fire when the finger pauses in the middle of a trace, only when it lands and stays still |
| Two finger tap | Play the overview sweep. Tap again to stop it. | Cannot be made by accident while tracing with one finger |
| Two finger press and hold | Push to talk: hold, ask, lift | Holding keeps the microphone open only while the student means it |
| Two finger swipe left or right | In Guide me, change the target to the previous or next feature | Stays inside the surface, away from the screen edges |

### 3.2 Outside the tracing surface

A control strip sits above the system navigation area, with four large buttons in fixed positions: Play, Guide, Talk and Close. Each is labelled for TalkBack and works with the normal TalkBack double tap. Talk can be held (push to talk) or, as a planned option, tapped once to start and once to stop for students who find holding difficult. A left-handed layout (F18) mirrors the strip.

### 3.3 Gestures the app does not use, and why

| Not used | Reason |
|---|---|
| Swipes that start at the left or right screen edge | Android uses them for Back |
| Swipes up from the bottom edge or down from the top edge | Android uses them for Home, recent apps and notifications |
| One finger swipes as commands | TalkBack uses them to move between items, and inside the tracing surface a swipe is simply a trace |
| Triple tap | Android can use it for magnification |
| Three and four finger gestures | TalkBack and some phone makers reserve them (for menus or screenshots) |
| Pinch and rotate | Hard to do reliably without sight, and not needed |
| Shaking or tilting the phone | The phone is often flat on a desk |

The tracing area is inset from all screen edges (LLD 4.1) so a trace that runs to the edge of the graph does not start a system gesture.

**Caution about TalkBack.** The plan (LLD 6) is that the tracing surface is a custom view that receives finger movement directly while TalkBack is on. How single touches and two finger gestures reach the app with TalkBack running differs between Android and TalkBack versions, and TalkBack keeps some multi-finger taps for itself. This must be checked on the test phones before any gesture in section 3.1 is treated as final. If a gesture clashes, the button in the control strip is the fallback.

## 4. Modes

| Mode | What it is for | How to enter | How to leave |
|---|---|---|---|
| Overview ("play" sweep) | Hear the whole shape in about 3 seconds before touching it | Plays once when the graph is ready; two finger tap; Play button | Ends by itself; any touch stops it |
| Free trace | Explore the line with one finger | Put one finger on the surface | Lift the finger (the mode stays ready) |
| Guide me | Be led to a peak, trough or crossing | Long press; Guide button; saying yes after a "where" answer | Arrival; pressing Guide again cancels |
| Ask | Ask a spoken question in Hindi or English | Two finger hold; Talk button | Ends when the answer has been spoken |

These modes sit inside the `Tracing`, `Guiding` and `Asking` states of the screen flow in the LLD.

```mermaid
stateDiagram-v2
    state "Overview sweep" as Overview
    state "Free trace" as FreeTrace
    state "Guide me" as GuideMe
    state "Ask" as Ask

    [*] --> Overview: Curve ready
    Overview --> FreeTrace: Sweep finished or finger down
    FreeTrace --> Overview: Two finger tap or Play
    FreeTrace --> GuideMe: Long press or Guide
    GuideMe --> FreeTrace: Arrived or cancelled
    FreeTrace --> Ask: Talk held
    Overview --> Ask: Talk held
    Ask --> FreeTrace: Answer spoken
    Ask --> GuideMe: Student accepts guidance offer
    FreeTrace --> [*]: Save or close
```

## 5. First-run tutorial script

The tutorial runs on a built-in practice graph (one smooth hill), so it needs no camera. It can be skipped and replayed from settings. Each step waits for the student to do the action before moving on. Lines in quotes are spoken by the app.

1. "Welcome to Sparsh Graph. This app lets you feel the shape of a graph with one finger. This short practice takes about two minutes. Double tap anywhere to begin."
2. "Lay the phone flat on the desk, or hold it steady in one hand. The graph fills most of the screen."
3. "First, listen to the whole graph. A tone will move from your left to your right. When the tone goes up, the line goes up." The overview sweep plays. "That was a hill: it went up, then came down."
4. "Now put one finger near the bottom left of the screen and slide slowly to the right." The tone follows. "The tone tells you how high the line is at that spot, wherever your finger is on the screen."
5. "Now find the line itself. Move your finger up or down until you feel a vibration. The stronger the vibration, the closer you are." When the finger is on the line: "You are on the line."
6. "Follow the line to the right. Try to keep the vibration strong." At the peak the peak pattern fires. "That double pulse means a peak, the highest point nearby."
7. "Lift your finger. The sound stops. You can rest at any time."
8. "Let the app lead you. Press one finger on the screen and hold it still." Guide me starts. "Follow the pulses. Faster pulses mean you are closer. The tick moves toward the side you should go." On arrival: "You have arrived at the peak."
9. "You can ask questions. Hold two fingers on the screen, ask: where is the peak? Then lift." The answer is spoken.
10. "Double tap with one finger at any time to hear where you are."
11. "That is everything. Ask your teacher to photograph a graph, or open a saved one. You can replay this practice from settings."

If the student does nothing for about 10 seconds, the app repeats the instruction once in shorter words, then offers to skip the step.

## 6. Spoken phrase catalogue

English and Hindi for the main prompts. The Hindi is written to be simple and neutral in gender. **It has not been reviewed. A native Hindi speaker, ideally a teacher of blind students, must check every line before use,** including the choice of school terms for words such as peak, axis and graph.

| # | When | English | Hindi |
|---|---|---|---|
| 1 | Capture starts | Hold the phone over the graph. | फ़ोन को ग्राफ़ के ऊपर रखें। |
| 2 | Graph too close | Move back a little. | थोड़ा पीछे जाएँ। |
| 3 | Graph in frame | Graph found. Hold still. | ग्राफ़ मिल गया। फ़ोन स्थिर रखें। |
| 4 | Photo taken | Photo taken. Preparing the graph. | फ़ोटो ले ली गई। ग्राफ़ तैयार हो रहा है। |
| 5 | Curve ready | The graph is ready. Put one finger on the screen and move it slowly. | ग्राफ़ तैयार है। एक उँगली स्क्रीन पर रखें और धीरे धीरे चलाएँ। |
| 6 | No single curve | A single clear line was not found. Please take the photo again. | एक साफ़ रेखा नहीं मिली। कृपया फ़ोटो दोबारा लें। |
| 7 | Scale not verified | The numbers on this graph could not be read. Positions will be approximate. | इस ग्राफ़ की संख्याएँ पढ़ी नहीं जा सकीं। स्थान अंदाज़े से बताए जाएँगे। |
| 8 | Scale verified | The numbers have been checked. | संख्याएँ जाँच ली गई हैं। |
| 9 | Overview starts | Listen to the whole graph, from left to right. | पूरा ग्राफ़ बाएँ से दाएँ सुनिए। |
| 10 | Finger on the line (tutorial) | You are on the line. | आप रेखा पर हैं। |
| 11 | Peak named | Highest point. | सबसे ऊँचा बिंदु। |
| 12 | Trough named | Lowest point. | सबसे निचला बिंदु। |
| 13 | Crossing named | The line crosses the x axis here. | रेखा यहाँ x अक्ष को काटती है। |
| 14 | Gap | The line is broken here. | यहाँ रेखा टूटी हुई है। |
| 15 | Guide me starts | Taking you to the highest point. Move your finger with the pulses. | आपको सबसे ऊँचे बिंदु तक ले जा रहे हैं। कंपन के अनुसार उँगली चलाएँ। |
| 16 | Guide hint | Move right. / Move left. | दाईं ओर जाएँ। / बाईं ओर जाएँ। |
| 17 | Guide hint | Move up. / Move down. | ऊपर जाएँ। / नीचे जाएँ। |
| 18 | Arrival | You have arrived. | आप पहुँच गए हैं। |
| 19 | Push to talk opens | Listening. Ask your question. | सुन रहे हैं। अपना सवाल पूछें। |
| 20 | Speech not recognised | That was not clear. Please say it again. | बात साफ़ नहीं सुनाई दी। कृपया दोबारा बोलें। |
| 21 | Question cannot be answered | That cannot be answered from this graph. | इस ग्राफ़ से इस सवाल का जवाब नहीं दिया जा सकता। |
| 22 | Relative answer | The highest point is about two thirds of the way across, near the top. | सबसे ऊँचा बिंदु बाएँ से लगभग दो तिहाई दूरी पर है, ऊपर के पास। |
| 23 | Where am I | You are about halfway across. The line here is near the top. | आप बाएँ से लगभग आधी दूरी पर हैं। यहाँ रेखा ऊपर के पास है। |
| 24 | Slope | The line is going up here. / The line is going down here. | यहाँ रेखा ऊपर जा रही है। / यहाँ रेखा नीचे जा रही है। |
| 25 | Offer after a "where" answer | Shall the app take you there? | क्या आपको वहाँ तक ले चलें? |
| 26 | Saved | Graph saved. | ग्राफ़ सहेज लिया गया। |

## 7. Speaking positions when the scale is not verified

When either axis is `RELATIVE_ONLY`, the app never speaks a number for that axis. It describes position inside the plot rectangle instead, always with the word "about".

**Across (x).** Measured from the left edge of the plot.

| Normalised x | Phrase |
|---|---|
| 0.00 to 0.06 | at the left edge |
| 0.06 to 0.15 | near the left edge |
| 0.15 to 0.29 | about a quarter of the way across |
| 0.29 to 0.42 | about a third of the way across |
| 0.42 to 0.58 | about halfway across |
| 0.58 to 0.71 | about two thirds of the way across |
| 0.71 to 0.85 | about three quarters of the way across |
| 0.85 to 0.94 | near the right edge |
| 0.94 to 1.00 | at the right edge |

**Up (y).** The same bands, measured from the bottom, spoken as "at the bottom", "near the bottom", "about a quarter of the way up", and so on to "near the top" and "at the top".

Further rules:

- **Quantisation is deliberate.** Positions snap to a small set of everyday fractions. Finer wording such as "62 percent" would suggest a precision the app does not have.
- **Axes are used when they were detected.** If the x axis position is known, the app can say "above the x axis", "below the x axis" or "on the x axis" without any number. If axes were not found, it says so once and uses only the plot edges.
- **Relative to the finger.** In "where am I" and Guide me, directions are given from the finger: "the highest point is to your right and a little above".
- **Mixed status.** If one axis is verified and the other is not, numbers are spoken for the verified axis only: "at x equals 2, about halfway up".
- **Said once.** The sentence that the numbers could not be read (phrase 7) is spoken when tracing begins, and again only if the student asks for a value.
- **After teacher confirmation.** When a sighted person confirms the candidate values, the status becomes `TEACHER_CONFIRMED` and numbers are spoken from then on, with phrase 8.

## 8. Worked examples

Both examples are illustrations of the intended behaviour, computed from the LLD formulas. They are not recordings or test results.

### 8.1 A parabola (one hill)

The curve starts low at the left edge, rises to a peak in the middle near the top, and falls back to the same low height at the right edge. In normalised terms it runs from (0, 0.1) through a peak at (0.5, 0.9) to (1, 0.1). The scale could not be read, so it is `RELATIVE_ONLY`.

1. **Ready.** The ready chime plays. The app says the graph is ready and that numbers could not be read.
2. **Overview.** For about 3 seconds a tone travels from the left ear to the right ear. It starts low (about 250 Hz), climbs to its highest (about 770 Hz) when it is in the centre, and falls back. The student already knows: one hill, peak in the middle.
3. **Finger down, low on the left.** The student touches about a fifth of the way across, well below the line. The tone is heard toward the left, at a middle pitch (about 510 Hz), because pitch follows the line's height above that spot and not the finger's own height. There is no vibration: the finger is not near the line.
4. **Searching upward.** The student slides straight up. The pitch does not change, since the finger has not moved sideways. A faint vibration begins as the finger comes within the capture radius, and grows. At full strength the finger is on the line and the tone is slightly louder.
5. **Following the rise.** The student moves right and up, steering to keep the vibration strong. If the finger drifts off, the vibration weakens at once and the student corrects. The pitch climbs and the tone moves toward the centre.
6. **The peak.** Near the middle the climb in pitch slows, then the peak pattern fires: two quick pulses and a high double beep. The tone is centred and at its highest.
7. **Down the far side.** Continuing right, the pitch falls and the tone moves toward the right ear. At the right edge the edge bump fires and the tone stops.
8. **Checking.** A double tap gives: "You are at the right edge. The line here is near the bottom."
9. **Asking.** The student holds two fingers and asks where the peak is. The answer: "The highest point is about halfway across, near the top. Shall the app take you there?"

### 8.2 A straight line that crosses zero

The line rises from the lower left to the upper right, from (0, 0.2) to (1, 0.8). The x axis sits at 0.4 of the plot height, so part of the line is below it. The y axis is at the left edge. The line crosses the x axis at about a third of the way across.

1. **Overview.** The tone glides steadily upward (from about 290 Hz to about 670 Hz) while moving left to right. A steady glide with no turn tells the student it is a straight rising line with no peak.
2. **Finger down at the far left, on the line.** Strong vibration, low tone in the left ear. This point is below the x axis.
3. **Following the line.** The student moves right and slightly up. The vibration stays strong while the finger keeps to the line. The pitch rises at an even rate, which is how a constant slope sounds.
4. **The crossing.** About a third of the way across, the finger passes over the x axis: one soft click and one sharp tick, with the tone at about 380 Hz. No peak or trough pattern fires anywhere on this graph, because the line has none.
5. **Above the axis.** The rest of the line is above the x axis. The pitch keeps rising to the right edge, where the edge bump fires.
6. **Guide me to the crossing.** From the right edge, the student asks to be guided to the crossing. Slow pulses begin, with the tick heard on the left: move left. A falling chirp says the target is lower. As the finger travels back down the line the pulses quicken, then the arrival pattern fires.
7. **Asking, relative scale.** "Where does it cross zero?" Answer: "The line crosses the x axis about a third of the way across."
8. **Asking, verified scale.** Suppose instead both readers agreed that x runs from 0 to 6 and y from -2 to 3. The same question is then answered with a number: "The line crosses the x axis at x equals 2." What the finger feels is identical in both cases; only the spoken answer changes.

## 9. Open design questions

- **Gestures under TalkBack.** Which of the gestures in section 3.1 reach the app with TalkBack on, on the prototype phone and on the iQOO 16. This decides the final gesture map.
- **Long press and resting fingers.** Whether students trigger Guide me by accident when they put a finger down and pause. Alternatives: a longer hold, or the Guide button only.
- **Peak versus trough.** Whether two pulses against one pulse is easy to tell apart, and whether the paired beeps help or distract.
- **Guide side convention.** Whether "the tick is on the side to move toward" feels natural, or whether students expect the tick to mark where the target is in the full stereo field.
- **Tone during Guide me.** Quieter, unchanged or off.
- **Pitch map and range.** Logarithmic 220 to 880 Hz is the starting point (PRD open question). Comfort over a 10-minute session is unknown.
- **Earbuds, speakers or bone conduction.** Stereo pan needs two channels at the ears. Phone speakers in a classroom may not give a usable left and right sense.
- **Automatic overview.** Whether the sweep should play by itself when a graph is ready, or only on request.
- **How much speech.** Whether naming peaks aloud during free trace is wanted, or whether patterns alone are better once learned.
- **Steep and flat sections.** Whether a near-vertical stretch is harder to follow by vibration, and whether the capture radius should adapt.
- **Hindi terms.** Which words students actually use in class for peak, trough, axis and crossing, and how much English is mixed in.
- **Screen orientation.** Whether the tracing surface should be fixed in landscape, which suits most graphs, and how the student is told which way the phone is turned.
- **Low vision.** What the screen should show for students with some sight, without making sight necessary.
