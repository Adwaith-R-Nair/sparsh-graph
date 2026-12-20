# Accessibility design guidelines

*Status: draft v0.3. The rules are unchanged. The note on the app was updated on 20 December 2026 and checked against the code.*

These are the rules the team intends to follow when building Sparsh. Nothing here has been tested with blind users yet; the note below says which rules the app follows today.

**In the prototype.** The app runs on a phone (the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md)). The acceptance checklist of section 11 has been tried only by the team, with TalkBack off, and not with blind users. What the code does about the main rules:

- **Tracing with TalkBack on (section 3).** Built: the trace surface is its own view, takes one finger as hover events when touch exploration is on, and has one description. Not tried on a phone.
- **Controls outside the surface (sections 3 and 5).** Built: the buttons are below the trace surface in portrait and beside it in landscape, never over it, and never move. "Stop" keeps one place.
- **Buttons without a screen reader.** Added in the build: Sparsh's voice guide on every screen (first tap says the name and rings the button, second tap within 5 seconds uses it; each screen says where you are), chosen at first launch, stepping aside for TalkBack, switched from the top of the home screen ([ADR 0016](adr/0016-voice-guide-on-every-screen.md)).
- **Every label in text, never colour alone (section 7).** Built. Buttons show one language at a time, with an icon; a selected or named button gets a thick yellow ring as well as its name.
- **Teacher-facing screens (section 8).** The screens for marking axes and confirming numbers are built for a sighted teacher. They have not been checked with TalkBack.
- **Language (section 9).** Every spoken sentence exists in Hindi and English, and one language is shown and spoken at a time. Hindi speech offline needs a Hindi voice on the phone. The Hindi has not been checked by a native speaker.
- **Built since 0.1.0:** settings (speech speed, voice, natural voice, voice guide), a first-launch lesson and "Learn to trace", a calm black and white high-contrast theme with the Atkinson Hyperlegible font, a camera with spoken aiming, voice input, volume-key shortcuts (volume-up twice repeats, hold volume-down stops). **Not built:** a vibration strength setting, a left-handed layout, large-text options beyond the system font size, saving and a library.

The first on-device checks, including the TalkBack ones, are in [testing on a phone](16-testing-on-a-phone.md).

## 1. Who these rules serve

| Person | How they use the app |
|---|---|
| Blind student | Screen off or ignored. TalkBack on. One finger tracing, the other hand holding the phone. Often with earbuds |
| Low-vision student | Looks at the screen up close or with magnification, and also uses sound and vibration |
| Teacher or helper | Sighted, in a hurry, usually not a TalkBack user. Takes the photo and may confirm axis numbers |

The same app must work for all three without a separate "accessible mode". Sight is optional at every step, as the high-level design states.

## 2. Principles

1. **The non-visual path is the main path.** Every feature is designed first for use without the screen. The visual layer is added on top, not the other way round.
2. **Standard where possible, custom only where necessary.** Every screen uses standard Android controls that TalkBack already understands. The one exception is the tracing surface, and it is as small an exception as the team can make it.
3. **Never one channel alone.** Anything the student needs to know is carried by at least two of: vibration, sound, speech.
4. **State uncertainty. Never guess.** If the app is not sure, it says so in plain words. A confident wrong answer is the worst outcome.
5. **The student stays in control.** Nothing speaks, vibrates or sounds without a way to stop it, quieten it or repeat it.
6. **Short and predictable.** The same event always produces the same words and the same cue. Speech is brief so that it does not cover the tone.
7. **Finding by oneself is the goal.** Help (guide mode, spoken answers) is offered, not imposed. The student explores first.
8. **Safe for ears and hands.** Conservative defaults, hard caps, and no sudden loud or strong output.
9. **Works offline and privately.** No feature that a blind student depends on may need a network or an account.
10. **Tested by the people it is for.** A rule in this document is a hypothesis until blind and low-vision users have tried it.

## 3. TalkBack behaviour

### 3.1 Everything except the tracing surface is standard

- Use standard buttons, lists, switches, sliders and dialogs, so that roles and states are announced without extra work.
- Every control has a short label that says what it does ("New graph", "Ask a question"), not what it looks like ("camera icon").
- State is part of the announcement: "Guide me, off", "Numbers: not verified".
- Focus order follows the logical order of the task, top to bottom, and is the same on every visit.
- Headings are marked as headings so that users can jump between sections.
- Changes that happen without user action (conversion finished, numbers verified, an error) are announced once, automatically.
- No information is given by colour, position or icon alone.
- No timeouts on reading or choosing. Nothing disappears by itself except short confirmations that are also spoken.
- Standard TalkBack gestures are never overridden outside the tracing surface.

### 3.2 Why the tracing surface must be a custom touch view

When TalkBack is on, Android's explore-by-touch takes over single-finger touches. A finger moving on the screen is treated as "tell me what is under my finger": TalkBack moves accessibility focus, speaks labels and plays focus sounds, and a tap needs a double tap to activate. The app does not receive the ordinary stream of touch-move events.

Tracing needs the opposite:

- continuous finger positions, many times per second;
- with as little delay as possible (the target is under 50 ms from touch to output);
- with no speech or focus sounds on top of the tone;
- from a single finger, because the other hand is holding the phone.

If the tracing area were built from standard accessible elements, the student would hear TalkBack read out a grid of labels instead of feeling a curve. So the tracing surface is planned as **one custom view that handles finger movement directly**, as the low-level design notes in its screen flow section.

Candidate techniques, to be evaluated on real devices during the prototype round (none is confirmed yet):

| Candidate | Idea | To check |
|---|---|---|
| Handle hover events in the custom view | With explore-by-touch on, single-finger movement reaches a view as hover events. The view treats hover enter, move and exit as touch down, move and up | Event rate and delay compared with normal touch; behaviour across TalkBack versions and phone makers |
| TalkBack pass-through gesture | The user performs TalkBack's own gesture for sending touches straight to the app | Too awkward for a first-time student if it is the only way; possibly a fallback |
| Two-finger tracing | Multi-finger touches are passed to the app | Changes the interaction and occupies more of the hand; last resort |

Whichever technique is used, these rules apply:

- The surface is **one** accessibility element with a clear label and a usage hint, for example: "Graph tracing area. Move one finger slowly to feel the curve."
- TalkBack announces it once on entry. It does not speak again while the finger is moving.
- The surface never traps the user. Sliding off it onto a control, or using the standard TalkBack navigation gestures, always leaves it. A physical action also exits, and the planned choice is the back gesture or a volume key press, to be confirmed in testing.
- All controls (Play, Guide me, Ask, Save, Close) sit outside the surface and are ordinary TalkBack controls.
- The same information is available without tracing: Play mode and spoken questions give a full non-tracing route for anyone who cannot use the surface.
- With TalkBack off, the surface behaves the same way, so a teacher or a low-vision student gets an identical experience.

```mermaid
flowchart TD
    F["Finger touches the screen with TalkBack on"] --> Q{"Where is the finger?"}
    Q -->|"On a standard control"| ST["Standard TalkBack: label spoken, double tap to activate"]
    Q -->|"On the tracing surface"| CU["Custom view receives finger position directly"]
    CU --> AN["First entry only: TalkBack announces the area and its hint"]
    CU --> TE["Trace engine computes distance, height and position"]
    TE --> HV["Vibration: stronger near the line"]
    TE --> TN["Tone: pitch for height, pan for left to right"]
    CU --> EX{"Finger slides off, or exit action?"}
    EX -->|"Yes"| ST
    EX -->|"No"| TE
```

### 3.3 Speech from the app and speech from TalkBack

- Two voices must not talk at once. The plan is to route short status messages through TalkBack announcements when TalkBack is on, and to use the app's own text to speech for answers to spoken questions and when TalkBack is off. The exact split will be settled in testing.
- While any speech is playing, the tone is lowered, not cut, so the student does not lose their place.
- New speech interrupts old speech of the same kind. Messages are never queued up behind each other.
- The app respects the user's TalkBack speech rate and language where the platform makes them available, and offers its own speech-rate setting (PRD F18) for its own voice.

## 4. Spoken guidance: wording rules

### 4.1 Rules

1. **Short.** One idea per message. Target: at most about 8 words for guidance during capture and tracing, and at most two short sentences for an answer.
2. **Most important word first.** "Peak found" is better than "You have now reached the peak".
3. **State uncertainty.** If numbers were not verified, say so, and use relative positions.
4. **Never guess.** If there is no single curve, no answer or no recognised question, say that plainly and offer the next step.
5. **Say what to do next.** An error message ends with an action: retake, repeat, or choose from the menu.
6. **Relative to the student.** Use "left", "right", "up", "down", "top", "bottom" from the tracing area's point of view. Never "here", "this" or "as shown".
7. **Consistent.** One term per thing, always: "peak", "lowest point", "crossing", "the line". The Hindi terms are fixed the same way.
8. **Numbers with their status.** A verified number is spoken as a number with its unit. An unverified scale is never turned into a number.
9. **No blame, no praise inflation.** "I did not catch that" and not "You spoke unclearly". A simple confirmation tone or "found" is enough on success.
10. **No jargon.** Not "extraction failed", "OCR", "model" or "normalised".
11. **Repeatable and stoppable.** Every message can be repeated on request and cut off at once.
12. **Do not narrate the tracing.** While the finger is moving, the cues do the talking. Speech is used only when asked for or when something changes.

### 4.2 Examples

| Situation | Say | Do not say |
|---|---|---|
| Framing, too close | "Move back." | "The graph does not appear to be fully in frame, please adjust." |
| Framing, good | "Graph found. Hold still." | "Great job!" |
| Curve ready, numbers pending | "Curve ready. You can trace now. Still reading the numbers." | Silence until everything is finished |
| Numbers verified | "Numbers verified." | "Scale status: VERIFIED." |
| Numbers not readable | "I could not read the numbers on this graph. Positions will be approximate." | A guessed scale |
| No single curve | "I cannot find one clear curve. Take the photo again?" | Tracing the nearest shape anyway |
| Answer, verified scale | "The peak is at x equals 3, y equals 12." | "It's somewhere around 3, I think." |
| Answer, relative scale | "The peak is about two thirds of the way across, near the top. Numbers are not verified." | "The peak is at 3." |
| No such feature | "This graph has no peak." | Naming the end point as a peak |
| Question not understood | "I did not catch that. Please say it again." Then, on a second miss: "Choose a question from the menu." | Answering a different question |
| Question cannot be answered | "I cannot answer that from this graph." | A general-knowledge answer |
| Offer after a "where" answer | "Guide you there?" | Starting guide mode unasked |

### 4.3 Things the app must be able to say about itself

- What it is sure of and what it is not, for the current graph.
- That it handles one curve only.
- That vibration or sound appears to be turned off in the system, where this can be detected.

## 5. Touch targets and layout

### 5.1 Sizes (targets)

| Element | Target |
|---|---|
| Any touch target | At least 48 dp by 48 dp, the usual Android minimum guidance |
| Primary controls (Capture, Ask, Guide me, Play) | At least 64 dp tall, and full width where the layout allows |
| Gap between neighbouring targets | At least 8 dp, more for controls with opposite effects such as Save and Delete |
| Tracing surface | As large as the screen allows after margins. Landscape is the planned default, since most graphs are wider than they are tall, to be confirmed with users |

### 5.2 Layout rules

- **Fixed positions.** A control never moves between screens or states. The student learns the layout once by touch.
- **Few controls.** No more than five actions on the tracing screen. Everything else goes in a menu.
- **Controls on one side.** All controls sit in one strip beside the tracing surface, never scattered around it and never floating over it.
- **A clear boundary.** A dead band of about 16 dp separates the surface from the controls, so that a finger leaving the curve does not press a button by accident. A distinct short haptic tick marks the surface edge.
- **Destructive actions need a second step.** Delete asks for confirmation and is never next to the most-used control.
- **No precision gestures.** No long-press-and-drag, no pinch, no small swipe targets. Tracing needs one finger and no pressure control.
- **No hover or time-limited controls.**
- **Orientation is locked** on the tracing screen so that the layout cannot flip mid-trace.

### 5.3 Left-handed mode

PRD requirement F18 includes a left-handed layout.

- In the default layout the controls sit on the side of the holding hand, which is the left for a right-handed tracer, so the tracing hand does not have to cross them. In left-handed mode the control strip mirrors to the other side.
- The graph itself is **never** mirrored. Left is always left, and stereo pan always matches.
- The setting is offered once in first-run setup, by voice, and is easy to change later.
- Both layouts are covered in the test plan.

### 5.4 Avoiding system gesture edges

- The tracing surface keeps a margin from every screen edge so that a finger following a curve to its end does not trigger the system back or home gesture. Starting target: 24 dp on the sides and more at the bottom, adjusted using the system's reported gesture insets on each device.
- The app also asks the system to exclude the surface's edges from the back gesture where the platform permits. Platforms limit how much edge can be excluded, so the margin remains the main protection.
- The curve's first and last points map to positions inside the margin, never to the physical screen edge.
- Curved display edges and the camera cut-out are kept out of the surface.
- Tactile help: the session kit and any later classroom kit can include raised stickers on a phone case to mark the surface corners. The app must not depend on them.

## 6. Haptic and audio design rules

### 6.1 Do not rely on one channel alone

| Information | Primary cue | Second cue | Third route |
|---|---|---|---|
| Finger is on the line | Vibration strength | Tone slightly louder on the line | n/a |
| Height of the curve | Pitch | n/a while tracing | Spoken answer on request |
| Left to right position | Stereo pan | The finger's own position on the screen | Spoken answer on request |
| Peak or trough reached | Distinct haptic pattern | Distinct short sound | "Peak" or "lowest point" spoken if the setting is on |
| Axis crossed | Soft click sound | Short haptic tick | Spoken on request |
| Gap in the curve | Tone mutes | Vibration stops | Spoken once: "gap" |
| Guide direction | Pulse rate and pan | Rising or falling chirp | Spoken "left", "right", "up", "down" on request |

Consequences that follow from this table:

- A student using one earbud, or with hearing in one ear, loses stereo pan. Left to right position must still be clear from the finger itself and from speech. A **mono mode** setting removes pan and is treated as a first-class mode, not a degraded one.
- A phone with a weak motor, or a student who finds vibration unpleasant, must still be able to follow the line by sound. The "louder on the line" audio cue exists for this.
- A student in a noisy room must still be able to follow the line by vibration.
- Height is currently carried by pitch alone during tracing. This is a known weak point for users who find pitch hard to judge, and it is one of the things the user sessions are meant to examine.

### 6.2 Haptic rules

- Continuous vibration is used only while a finger is on or near the line. It stops the moment the finger lifts, the app leaves the foreground, or the screen turns off.
- Strength is adjustable (PRD F18) and can be turned off entirely.
- The default strength is moderate, not maximum. The strongest setting is reserved for the user to choose.
- Feature cues are short, patterned and clearly different from the continuous line cue and from each other: for example one long pulse for a peak and two short pulses for a trough, to be tuned.
- No more than a handful of distinct patterns. Starting target: at most five, so they can be learned in a few minutes.
- No long, unbroken full-strength vibration. Sustained strong vibration is tiring for the hand and heats the phone.
- Where a phone has no amplitude control, pulse-rate coding is used and the app says nothing different: the meaning ("more means closer") stays the same.
- Haptics are never the only signal for an error or a warning.
- Some people find vibration uncomfortable or have conditions that make it unsuitable. The first-run setup says that the phone will vibrate and offers to reduce it or turn it off.

### 6.3 Audio rules

**Frequency**

- Planned starting range for the pitch map: about 220 to 880 Hz, two octaves, as in the low-level design. This sits in a range where small phone speakers and ordinary earbuds reproduce sound reasonably and where pitch differences are easy to hear, and it avoids very high tones that many people find piercing. The range is a starting point to be tuned with users.
- The pitch range is adjustable (PRD F18), including a lower range for users who find the default sharp.
- The map is logarithmic, so equal steps in height sound like equal steps in pitch.
- A plain sine wave can be tiring and is easily lost on small speakers. A soft added harmonic is planned as an option.
- Cue sounds (click, peak, trough, success) differ from the tone in character, not only in pitch, so that they are not mistaken for a change in height.

**Volume and hearing safety**

- The tone follows the system media volume. The app does not raise system volume by itself, ever.
- The app applies its own gain cap below full scale, and the tone's default level is set well below that cap. The student raises it if needed.
- Every start, stop and change of the tone is ramped over a few milliseconds. No clicks, no sudden onsets.
- When the audio route changes (earbuds plugged in, unplugged, or a wireless connection dropping), the tone pauses and restarts quietly. Sound set for a speaker must never arrive at full level in an earbud.
- The tone is not continuous for long periods. It plays only while a finger is down or Play mode is running, and stops otherwise. This limits listening time and fatigue.
- Sessions are short by design. The app does not encourage long continuous use, and the test plan includes a 10 minute session as its comfort check.
- The app does not disable or work around the phone's own headphone volume warnings.
- Speech and tone are balanced so that speech is always clearly louder than the lowered tone.
- These rules are a design intention, not a medical safety claim. Safe listening levels will be checked against current public health guidance before any classroom use.

**Earbuds versus speaker**

| | Earbuds | Phone speaker |
|---|---|---|
| Stereo pan | Clear | Weak. Phone speakers are close together and often unequal, so pan may be barely audible |
| Classroom use | Private, does not disturb the class, but blocks the teacher's voice in that ear | Audible to neighbours; may not be acceptable in a lesson |
| Hearing safety | Needs the caps above | Lower risk |
| Recommended use | Default for study and lessons. One earbud with mono mode is a supported option so the student can still hear the teacher | Demos, shared exploration with a teacher or classmate, and students who cannot or prefer not to use earbuds |
| Wireless earbuds | Add delay between touch and sound. To be measured; the app may recommend wired earbuds or the speaker for tracing | n/a |

- The app detects the output route and applies a matching profile: pan width, gain and cue levels.
- In speaker mode, where pan is weak, the app leans on the other cues and does not pretend pan is doing the job.
- Whether earbuds are acceptable in class, and whether bone-conduction headphones are a better fit, is an open question in the PRD and a debrief question in the user research plan.

## 7. Low-vision support

Many users of the app will have some usable vision. The screen should help them, not be blank.

- **Contrast.** Text and essential icons target a contrast ratio of at least 7 to 1 against their background, with 4.5 to 1 as the floor for any text. Controls are distinguishable by shape and label, not by colour alone.
- **Large text.** The app follows the system font size and display size settings up to their largest values. Layouts reflow instead of clipping. Body text starts large by default.
- **Optional visible high-contrast curve.** The tracing surface can show the extracted curve as a thick line (target: at least 6 dp wide) on a plain background, with a setting for light on dark or dark on light and a choice of line colour. Axes are drawn thinner than the curve. A large marker shows the finger's position and the nearest point on the line.
- **The visible curve is optional.** It can be turned off for privacy or to save battery, and blind students never need it. It is on by default for teacher use and for the demo.
- **Feature markers.** Peaks, troughs and crossings can be shown as large, labelled shapes, each a different shape, not only a different colour.
- **System settings respected.** Dark theme, colour inversion, colour correction, magnification and reduced motion all work without breaking the layout.
- **No essential animation.** Nothing flashes. Progress is shown by a steady indicator and by speech.
- **No text inside images.** All text is real text that can be enlarged and read aloud.
- **Close viewing.** Important information is not placed at the extreme corners, where it is hard to see with a phone held close to the eye.

## 8. Teacher-facing UI

The teacher is sighted, busy and not an accessibility specialist. Their part should take seconds and need no training.

- **Same app, same screens.** There is no separate teacher app or mode to find. The visual layer of the standard screens is the teacher UI.
- **Capture in two taps or fewer** from launch: open, take the photo.
- **A visible preview** of what was extracted: the detected plot area and the curve drawn over the photo, so the teacher can see at a glance whether it is right. A large "Retake" button sits beside it.
- **Number confirmation is one tap.** When the two readers disagree, the candidate axis values are shown large, next to the cropped part of the photo they came from, with "Correct" and "Not correct" buttons. Confirming sets the scale to teacher-confirmed. Declining keeps the relative scale. The teacher is never asked to type numbers during a lesson; an edit option can live in a menu.
- **Honest status.** A plain status line shows what the student will get: "Curve ready. Numbers verified", or "Curve ready. Numbers not verified: positions will be approximate".
- **The teacher's screen must not disturb the student.** Confirmation controls sit outside the tracing surface, so a teacher can confirm while the student keeps tracing.
- **Follow-along view.** The screen shows where the student's finger is and which feature they are near, so the teacher can talk about the same point. This is also the view planned for the demo's big screen.
- **Hand-over.** When the phone is handed to the student, one large control or a spoken prompt starts the student flow. If TalkBack is not already on, the app's own speech still works, and the tracing surface behaves the same.
- **Plain language** in both Hindi and English, with no accessibility jargon. A one-screen first-run guide explains what the student will feel and hear.
- **Privacy cue.** The capture screen reminds the teacher to frame the board, not the pupils.

## 9. Language support

Hindi and English first, as in PRD F14.

- **Every string in both languages** from the start: labels, hints, spoken guidance, answers and errors. No string is hard-coded in one language.
- **Language follows the system setting** by default, with an in-app switch that is reachable by TalkBack on the first screen.
- **Speech output matches the language.** Hindi text is spoken by a Hindi voice. If no suitable offline voice is installed, the app says so and explains how to install one, and does not read Hindi text with an English voice.
- **Speech input in both languages**, including the mixed Hindi and English that students actually use for maths terms. The question classifier's keyword rules cover both scripts and common mixed forms.
- **Maths terms are chosen with care.** The words for peak, lowest point, axis, crossing, rising and falling follow the terms used in the students' own textbooks, in each language. The list is to be reviewed by a teacher or special educator before it is fixed.
- **Numbers** are spoken in the active language. Decimals, negatives and units are checked in both.
- **Short in both.** The length targets in section 4 apply to each language separately. A phrase that is short in English may be long in Hindi, and the reverse.
- **Not a word-for-word translation.** Each language's wording is written to be natural and then checked by a fluent speaker. Hindi wording will be reviewed with testers during user sessions.
- **Layout tolerates longer text.** Labels may grow by half or more in translation without clipping.
- **Later languages.** Strings, speech and classifier rules are organised so that further Indian languages can be added without code changes to the screens. No other language is promised yet.

## 10. Do and do not

| Do | Do not |
|---|---|
| Design each screen for use with the display off, then add the visual layer | Design visually and "add accessibility" afterwards |
| Use standard Android controls everywhere outside the tracing surface | Build custom buttons or custom gestures where a standard control works |
| Keep the tracing surface as one labelled element with a clear way out | Fill the tracing area with many small accessible elements |
| Carry every piece of information on at least two channels | Rely on stereo pan, or vibration, or colour alone |
| Say "I could not read the numbers" and use relative positions | Speak a number that was not verified |
| Say "I cannot find one clear curve" and offer a retake | Trace a best-guess shape |
| Keep spoken messages to a few words | Narrate continuously over the tone |
| Use the same word and the same cue for the same thing every time | Vary wording for style |
| Start quiet and moderate, and let the user turn it up | Start at full volume or full vibration strength |
| Ramp every sound in and out | Start or stop a tone abruptly |
| Pause and restart quietly when the audio route changes | Carry speaker volume into earbuds |
| Keep controls in fixed places, on one side | Move controls between states or float them over the graph |
| Keep a margin from system gesture edges | Run the curve to the physical edge of the screen |
| Mirror the controls for left-handed use | Mirror the graph |
| Offer guide mode after the student has explored | Start guiding before the student has tried |
| Announce state changes once, automatically | Make the user search the screen to find out what happened |
| Respect system font size, contrast, theme and TalkBack settings | Fix sizes and colours in the app |
| Provide a mono mode as a full option | Treat one-ear listening as a broken setup |
| Write Hindi and English wording separately and have each checked | Machine-translate one into the other and ship it |
| Test with blind and low-vision users, and change the rules when they say so | Treat a blindfolded team member as proof that it works |
| Ask before touching a tester's hand or phone | Guide someone's finger without consent |

## 11. Accessibility acceptance checklist

A build is ready for a user session or a demo only when every item is checked on a real phone. The items map to test cases in the test plan.

**Non-visual flow**

- [ ] With TalkBack on and the screen hidden, a team member completes: launch, capture, wait, trace, ask, save, reopen, delete, with no sighted help.
- [ ] Every control announces a name, a role and its state. No unlabelled elements.
- [ ] Focus order is logical and the same on every visit.
- [ ] Conversion progress, completion, scale status and every error are announced automatically, once.
- [ ] No step depends on seeing a colour, an icon, an animation or a position.

**Tracing surface**

- [ ] With TalkBack on, one finger on the surface gives continuous vibration and tone, with no TalkBack speech or focus sounds during movement.
- [ ] The surface is announced once on entry, with a usage hint.
- [ ] There is a reliable non-visual way to leave the surface, and it has been tried by someone who did not build it.
- [ ] Tracing to all four edges of the surface does not trigger a system gesture.
- [ ] Lifting the finger stops vibration and tone at once.
- [ ] Play mode and spoken questions give access to the graph without tracing.

**Speech**

- [ ] App speech and TalkBack speech never overlap.
- [ ] The tone lowers during speech.
- [ ] Every message follows the wording rules in section 4. Each has been read aloud and timed.
- [ ] Unverified scales produce relative wording only. No unverified number is spoken anywhere.
- [ ] "No single curve", "not recognised" and "cannot answer" each give a plain message and a next step.
- [ ] Speech can be stopped and repeated.

**Haptics and audio**

- [ ] Every item in the channel table in section 6.1 has its second cue working.
- [ ] Mono mode works, and tracing is usable with one earbud.
- [ ] Tracing is usable with vibration off, and usable with sound off.
- [ ] Default volume and vibration are moderate. Caps are in place. No clicks or bursts on start, stop or route change.
- [ ] Vibration strength, pitch range and speech rate settings work and are reachable with TalkBack.
- [ ] Peak, trough, crossing and line cues are told apart by a team member who has not heard them before, after a short introduction.

**Layout**

- [ ] All targets are at least 48 dp. Primary controls meet the larger target.
- [ ] Controls stay in fixed positions. The dead band between surface and controls works.
- [ ] Left-handed mode mirrors the controls and leaves the graph and the pan unchanged.
- [ ] Orientation is locked while tracing.

**Low vision and teacher view**

- [ ] Contrast targets are met for text and controls.
- [ ] Largest system font and display size: nothing clipped, nothing unreachable.
- [ ] The visible high-contrast curve can be turned on and off, with both polarities.
- [ ] Dark theme and colour inversion do not break any screen.
- [ ] A sighted person who has never seen the app can capture a graph and confirm or decline axis numbers without instructions.

**Language**

- [ ] Every screen and every spoken message exists in Hindi and English.
- [ ] Hindi is spoken by a Hindi voice, or the app explains that one is needed.
- [ ] A question asked in Hindi and one asked in English are each answered in the same language.
- [ ] Maths terms have been reviewed by a teacher or special educator, or are flagged as not yet reviewed.

**With users**

- [ ] The points above have been tried by at least one blind screen reader user outside the team, or the build is clearly described as not yet tried by blind users.

## 12. Open items

- Which technique for the tracing surface under TalkBack works reliably across phones (section 3.2).
- The exit action from the tracing surface.
- Final split between TalkBack announcements and the app's own speech.
- Landscape or portrait as the default for tracing.
- Pitch range, mapping and timbre that users find clearest and most comfortable.
- Whether height needs a second cue during tracing, and what it could be.
- Earbuds, one earbud, bone conduction or speaker for classroom use.
- Agreed Hindi and English maths vocabulary.
- Margins and gesture exclusion on the finale device's display.
