# Changelog

All notable changes to the Sparsh app (Sparsh Graph in round one) are listed in this file.

The layout follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Version numbers are the `versionName` in `app/build.gradle.kts`. The dated diary of what was built and measured is [`BUILD_LOG.md`](BUILD_LOG.md). The code map is the [prototype architecture](docs/15-prototype-architecture.md).

Since 19 December 2026 the app runs on a phone (OnePlus CPH2447, Android 16); what was measured there is in the build log.

## [Unreleased]

Changes made after the 0.1.0 entry in the build log that are not part of a version yet.

### Added in round two (19 and 20 December 2026)

- Screens: a first launch that asks the language and who will use the phone; Practice; Settings; a progress report; How the AI decided; Phone check.
- Camera: Sparsh's own camera with spoken aiming and automatic capture ([ADR 0015](docs/adr/0015-sparsh-camera-with-spoken-aiming.md)); Share to Sparsh from other apps.
- Graphs: typed or spoken equations, up to three at once, with meeting points, parallel and same-line cases, exact numbers and a view fitted around what matters; the second line dashed.
- Questions: "Ask a question" by voice, answered by an AI that the app checks, with offline phrase rules ([ADR 0013](docs/adr/0013-voice-questions-with-a-checked-cloud-ai.md)); quizzes (count the peaks by tapping or speaking, find the highest and lowest point).
- Diagrams: six built-in biology diagrams and photographed diagrams.
- Everyday: Read a page (with the expiry rule and scam warnings), Describe around me, Find something (AI plus on-device object tracking), the phone assistant and Shield (off until the user switches them on; the assistant's online AI needs separate consent).
- Use without sight: the voice guide on every screen with a one-tap switch on home ([ADR 0016](docs/adr/0016-voice-guide-on-every-screen.md)); a natural AI voice checked against its script ([ADR 0014](docs/adr/0014-natural-voice-checked-against-its-script.md)); volume-key shortcuts; one language at a time.
- AI routing: Gemini Nano on the phone where available, then the cloud model, then the app's rules; a spoken reason when no AI can answer.
- Docs: decision records 0013 to 0016; README, FAQ and demo script rewritten; every design document's status updated against the code.

### Changed in round two

- Design: a calm black and white high-contrast theme with the Atkinson Hyperlegible font, portrait and landscape.
- Permissions: CAMERA, RECORD_AUDIO, INTERNET and ACCESS_NETWORK_STATE are declared again, each used only as the manifest comments say.
- Trace: one-tap Back for a sighted user, returning to the screen the graph was opened from; the band and pitch readout is off by default.

### Added

- Build: the Gradle property `-Pemulator` adds the x86_64 libraries, so the app can run on a laptop emulator. Without it the APK is still 64-bit ARM only.
- Tests: screen tests that drive the real app on an emulator or a phone, and a benchmark of about 600 harder computer-made photos (`./gradlew -p tools/vision-check bench`).
- Teacher: the teacher menu is behind a sight check, a number to find among three, twice in a row, so a student cannot confirm axis numbers alone by accident. After two failed checks the next one has to wait. The menu says when it opens and closes by itself when nobody uses it.
- Teacher: a typed scale is questioned before it is accepted when it disagrees with two or more numbers read from the paper, or with the one number at a mark.
- Trace: a peak, a dip and a crossing of the x axis each have their own vibration cue.
- Trace: the app falls back to sound when battery saver is likely to be dropping vibration.
- Home: a switch for the spoken language, which is remembered.
- Home: "Back to the last graph", so a graph left by mistake does not need a new photo.
- Photo: a sheet of paper on a table is separated from the table, and a leaning y axis is found in a photo taken at an angle.
- Docs: the [prototype architecture](docs/15-prototype-architecture.md), a guide to [testing on a phone](docs/16-testing-on-a-phone.md), decision records 0008 to 0012, and this changelog.

### Changed

- Photo: the app now refuses, instead of guessing, when no axis is found, when the two long lines do not meet like axes, when part of the curve seems to be missing, when two lines cross or a shape is closed, and when the three tapped points cannot be two axes.
- Privacy: a photo taken for the app is deleted from its cache once it has been read. The `ACCESS_NETWORK_STATE` permission is removed, so vibration is the only Android permission left.
- Docs: each design document now has an "In the prototype" section that says what is built, what is different and what is deferred.
- Docs: the business model is stated as a hypothesis (free for students, a yearly fee per school paid by CSR programmes and foundations). No customer has been approached.
- Docs: `CONTRIBUTING.md` now holds the build commands, the commit convention and the code rules.

### Removed

- Unused code left from the plan: the Hindi keyword matcher, the empty voice input interface and the fake photo reader.

### Fixed

- Highest and lowest point now look at the whole line, ends included.
- Questions about the finger use the place where it rested, not where it left the graph.
- The number gate no longer accepts three or four axis labels when one of them was misread.
- Landmark cues were never played, because Android drops a short vibration while a repeating one runs.
- "Value at finger" on an unconfirmed graph says at once that no value can be given.
- A failed second read of a photo no longer throws away a graph that was already working.
- A sentence is tried again when the speech engine is briefly unavailable.
- "Up or down" near the top of a narrow wave could name the direction on the far side of the peak.
- Guidance just past the right end of the line said "right" instead of "left", and said nothing to a finger held perfectly still.
- "Fix axes" on a graph with its origin in the middle dropped the left half of the curve, and could erase a flat stretch of the curve as if it were the axis.
- An arrowhead on the x axis could be joined to the curve.
- A drawing of the right shape in the wrong place is now told so, instead of "a little low".
- Marks on numbers written just outside the plot are used where they are, not moved to its edge.
- Speech stops when the app goes to the background, and "Play sound" can no longer start late under another answer.
- "Describe graph" names level stretches that are at least a quarter of the graph wide: "goes up, then stays about level" for a distance-time graph. "Highest point" on a level top says where the level part starts and ends.
- A line dropped to the x axis from a peak no longer splits the peak in two, one dropped from the end of the curve no longer bends the curve down, and a tangent no longer replaces the curve.
- Words and numbers written close to the curve are no longer joined to it, and the last small waves of a dying wave are no longer cut off.
- A single 0 in the corner, written for both axes, stands for the point where the axes cross.
- "Where am I" measures the true distance to the line, so a finger touching a steep part is told it is on the line.
- A finger that lifts and lands again is followed while another one, such as a thumb, rests on the glass.
- "Check the numbers" on a confirmed graph shows the values the teacher confirmed, not the app's own reading.
- "Stop" also silences the guidance for the finger that is down. It comes back at the next touch.
- The wait after two failed teacher checks holds when the graph is closed and opened again.
- Hindi: the sentence for a drawing far from its place no longer says that the shape matches, and "near the top", "near the bottom" and "dips" are corrected.
- The graph surface has its TalkBack description in Hindi on a Hindi phone, and large system text no longer pushes the button names out of the panel.

## [0.1.0] - 2026-12-19

The first prototype. An Android app in Kotlin and Jetpack Compose, for Android 12 or later, landscape only, 64-bit ARM only. The debug APK is 78.7 MB.

State of testing: the build log records 78 unit tests and 21 extraction tests on computer-made drawings, all passing on a laptop, and lint with 0 errors. Eight unit tests for teacher input were added later the same day. Nothing has run on a phone. No real photo has been read. No blind user has tried the app.

### Added

**Photo in**

- A photo can come from the phone's own camera app, from the gallery, or from four bundled test drawings. The test drawings are computer made and are labelled as such on the home screen.
- Four built-in practice shapes (two bumps, a sine wave, a straight line, an arch with a gap) that need no photo.
- The APK holds no CAMERA permission. The camera app takes the photo and hands it back.

**Curve extraction**

- OpenCV 4.14.0 reads one curve from the photo, on the phone, with no machine learning model in the path.
- Works on a light page and on a dark board. Uneven light is flattened first.
- A page turned by 0.5 to 15 degrees is rotated upright. Perspective is not corrected.
- Axes, rulings and grid lines are removed with a row and column eraser that does not cut the curve where it crosses them.
- A curve drawn in several strokes is joined into one.
- Peaks, troughs and x axis crossings are found.
- Refusals, each with a spoken and written reason in Hindi and English: the photo is too dark, no curve is wide enough, two curves of similar width were found.
- A teacher can mark the axes with three taps on the photo when the app did not find them.
- The same pipeline runs on a laptop for tests (`tools/vision-check`), and writes a picture of every stage.

**Tracing**

- One finger on the graph gives a tone whose pitch follows the curve's height (220 to 880 Hz), stereo pan for left and right, and vibration in four steps by distance from the line (2.5, 5, 8 and 12 mm).
- Phones without amplitude control get four pulse rates. Phones without a vibration motor get a blip when the finger reaches the line.
- A vibration cue at each peak, trough and x axis crossing, with a high blip for a peak and a low blip for a trough. A vibration click when the finger leaves the plot.
- "Play sound" plays the whole curve left to right in 3 seconds.
- The trace surface takes one finger with TalkBack on, as hover events. The trace ends cleanly if the window loses focus.
- The edges of the trace surface are kept out of the system back gesture, as far as Android allows. Leaving the screen needs the back gesture twice.
- The tone is made on its own audio thread, on Android's low-latency audio path. The trace path is written so that it does not allocate memory per finger event.

**Guidance**

- One spoken word (up, down, left or right) when the finger has been out of range of the line for about a second. Nothing is spoken while the finger is on the line.
- "Guide me" leads the finger to the left end of the line with spoken words.
- "Way to the peak" says which way the highest point is from the finger.

**Questions and answers**

- Questions are asked with buttons: describe the graph, highest point, lowest point, where it crosses the x axis, how many peaks, up or down at the finger, value at the finger, where am I.
- Fixed rules compute every answer from the extracted points. No language model is involved.
- Answers are spoken in Hindi when the phone has an offline Hindi voice, and in English when it does not. Every sentence exists in both languages. The Hindi has not yet been checked by a native speaker.
- An answer about the finger says "at your finger", never "here".
- The tone is turned down while the app speaks.

**Use without sight**

- A student button speaks its name on the first tap and acts on a second tap within 4 seconds. "Stop" acts at once. With TalkBack on, TalkBack's own double tap is used instead. A sighted presenter can switch the first tap off on the home screen.
- The button panel does not scroll. "Stop" is always in the same corner. The questions are on two pages.
- The teacher's screens open only from a press and hold on the "Teacher" button.

**The number gate**

- No axis value is spoken until a teacher has confirmed both axes. Before that, positions are given as everyday fractions ("about a third of the way across"), and the screen shows the reason.
- ML Kit text recognition (bundled Latin and Devanagari models) reads the numbers near the axes as a proposal for the teacher. A proposal is never spoken.
- The teacher's screen shows the plot rectangle and the numbers that were read, over the photo. It refuses input that is not a number, a thousands separator such as "1,000", and two equal values on one axis.
- When a new photo cannot be read, the previous graph is cleared.

**Draw it back**

- The student draws the curve from memory in one stroke and hears a similarity score out of 100 with one sentence of feedback. The score is a prototype measure, not an assessment.

**Privacy and offline use**

- The APK holds no INTERNET permission. The manifest removes the one that a library asks for. The app also holds no RECORD_AUDIO permission.
- Nothing is saved. One graph at a time is held in memory. Photos taken through the app go to the app's cache, and old ones are deleted.

**For the team**

- A Diagnostics screen: phone model, vibration and audio capabilities, speech voices, the time each extraction stage took, and the last 40 steps of the session. Its text can be copied.
- Three compile-time switches in `Flags.kt`: spoken guidance, the on-screen line of the last spoken sentence, and the presenter text.
- `scripts/pre-commit` checks that `core/` has no Android imports. It has to be installed by hand.

### Not in this version

These were planned in the design documents and are not built: voice questions, an in-app camera with framing guidance, a second automatic reader of axis numbers, a vision-language model, perspective correction, guide pulses, a cue at the axes, a tutorial, settings, a saved library, sharing between phones, and graphs with more than one curve. The reasons are in the [decision records](docs/adr/README.md).
