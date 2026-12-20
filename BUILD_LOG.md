# Build log

Short, dated notes on what was built, what was measured and what changed. Newest at the bottom.
Times are IST. "Measured" means it was run; anything else is marked as not yet checked.

## Fri 18 Dec 2026, 23:50: toolchain builds

- Machine: Ubuntu 26.04, 16 GB RAM, OpenJDK 25.0.5.
- Android SDK installed with the command-line tools: `platform-tools`, `platforms;android-37.0`,
  `platforms;android-37.1`, `build-tools;36.0.0`.
- Gradle 9.9.4, Android Gradle plugin 9.5.3 (built-in Kotlin 2.2.10), Compose BOM 2026.12.00.
- First `:app:assembleDebug` succeeded on JDK 25.
- Trap found: Compose 1.13 needs compileSdk 37.1 or later. `release(37)` alone fails the AAR metadata
  check, so the build file uses `release(37) { minorApiLevel = 1 }`.
- Trap found: Android 11 and later need a `<queries>` entry for `android.intent.action.TTS_SERVICE`,
  or text to speech cannot start.

## Sat 19 Dec 2026, 00:20: whole core flow builds, tested on the laptop only

What exists:

- Photo in (system camera, gallery, bundled test drawings), curve extraction, trace with tone and
  vibration, one-word finger guidance, Hindi and English answers, the teacher's number gate, draw-back
  with a score, a diagnostics screen and a step log.
- Debug APK: 78.7 MB, arm64 only, minSdk 31. Most of the size is OpenCV (24.7 MB) and ML Kit.

Measured on the laptop:

- `./gradlew :app:testDebugUnitTest`: 78 tests, 0 failures. They cover curve maths, scene rules, trace
  mapping and the trace engine (with fake tone and vibration), guidance rules, question answers, the
  number gate, feature finding, chaining, line erasing and draw-back scoring.
- `./gradlew -p tools/vision-check test`: 21 tests over 22 drawn test photos, 0 failures. This runs the
  app's real OpenCV extraction with desktop OpenCV 4.9. Mean curve error 0.0014 to 0.0032 of the plot
  height (limit 0.03); 66 to 221 ms per photo on the laptop. Cases include ruled paper, graph paper,
  chalk on a dark board, a page turned 5 degrees, a curve drawn in four strokes, two curves (refused),
  axes only (refused) and a nearly black photo (refused).
- `./gradlew :app:lintDebug`: 0 errors.
- Draw-back scorer at tolerance 0.08: identical curve 100, small jitter 84 to 87, flat line 14,
  inverted copy 3, parabola against a sine 5.
- An independent code review found nine runtime faults; all nine are fixed. The worst (leaving the
  screen while drawing switched off vibration on the next graph) has a regression test.

Decisions taken while building:

- The APK holds no INTERNET permission. ML Kit's usage-statistics library asks for one; the manifest
  removes it. Checked in the library's code that its upload runs inside a task that catches the
  resulting exception. Not yet checked on a phone.
- No CAMERA permission: the phone's own camera app takes the photo.
- The test drawings bundled in the app are computer made and labelled as such on the home screen.
- Line removal uses a row and column eraser instead of the planned mask subtraction, because ruled
  paper failed with the planned step.

## Sat 19 Dec 2026, 02:30: first runs on Android (an emulator), and review round 1

Still no real phone. Everything in this entry ran on an Android 17 emulator on the laptop (x86_64,
16 KB memory pages, software graphics, 2 GB of memory, no camera, no real motor, sound switched off).
An emulator shows that the code runs on Android and what the app asks the system to do. It does not
show how anything feels or sounds.

What ran, and what was seen:

- The app starts in about 4 seconds from cold and uses about 113 MB of memory.
- All four bundled test drawings are read by the app's real OpenCV code on Android, with landmarks.
- The axis number reader (ML Kit, both the Latin and the Devanagari model) loads from the APK and runs
  with no network permission. First read about 20 seconds on this slow emulator. On the wave drawing
  it read 5 of 9 x labels and 2 of the y labels, so it proposed x and refused y, which is the gate
  working as designed.
- Teacher flow: marks land on numbers the reader found; after typing the two y values and Confirm the
  app says "The highest point is at x equals 10.3, y equals 19." Before Confirm the same question is
  answered without any number.
- The installed app requests one permission: VIBRATE. (The text reading library also asked for
  ACCESS_NETWORK_STATE; it is now removed as well. The library logs one caught warning and carries on.)
- A 5 second finger drag starts a low latency audio track and sends band vibrations at three strengths.
- With the TalkBack screen reader on: the buttons are single, cleanly named items; a double tap acts at
  once; a one finger drag on the graph arrives as hover events and gives tone, bands and landmark cues.
  The app's vibrations are ranked above TalkBack's own by Android.
- 35 on-device screen tests (`app/src/androidTest`) pass on the emulator in 158 seconds.
- No crash in any run.

Bugs found by running on Android, all fixed:

- Landmark cues were never played. Android refuses a one-shot vibration while a repeating one from the
  same app is running, and the band patterns were repeating. The vibration log showed every cue as
  "ignored_for_ongoing". Band patterns are now finite and renewed; the log shows the cues as finished.
- The status line was painted over by the graph view; the teacher menu was taller than the screen.
- With a screen reader starting up, Android restarted the speech engine and one sentence was lost.
  A sentence is now tried again up to three times.

Review round 1: six independent reviewers read the code from different angles (safety of spoken
numbers, lifecycle, privacy, every button path, vibration and audio, a judge's view) and a second
reviewer tried to refute each finding. 57 findings, 50 survived. The ones that mattered most:

- A blind student could open the teacher menu alone and confirm numbers nobody had checked. The menu
  is now behind a sight check: one number to find among three, hidden from screen readers.
- "Highest point" ignored the ends of the line, so it could name the wrong place and wrong numbers.
- Questions about the finger used the place the finger left the graph, not where it had been tracing.
- A failed second read (Fix axes) threw away a graph that was already working.
- Camera photos of notebook pages stayed in the app's cache. They are now deleted once read.
- An extra tap cut off an answer; changing page and stopping drawing were silent; Play sound with a
  finger on the graph said "Listen" and played nothing.

## Sat 19 Dec 2026, 08:30: harder photos, and fixes from review round 1 merged

Still no real phone and no real photo.

Photo reading, scored on 635 computer-made photos (17 drawings, 46 kinds of trouble: shadow, tilt, blur,
glare, clutter, pencil, ruled and graph paper, a dark or patterned table, a thumb in the picture and
combinations). Command: `./gradlew -p tools/vision-check bench -Dbench.threads=1`.

| Result | Before (623 photos) | Now (635 photos) |
|---|---|---|
| Correct curve | 378 | 580 |
| Asked for a retake | 160 | 54 (26 of them have no axes at all, so a retake is the right answer) |
| Wrong curve accepted | 85 | 1 |

In 27 of the 580 correct curves an axis was missing or more than 3 percent of the plot height away (39 in
the earlier run). These are mostly photos taken at a steep angle. The two runs do not hold exactly the
same photos, and the photos were also used to tune the code, so expect real photos to do worse.

- Weak spots: glossy whiteboards (19 of 26 refused) and a camera tilted enough for 8 to 12 percent
  perspective. The one wrong curve is an S shape on hand-drawn grid lines that lost its flat ends.
- The benchmark program sometimes died inside desktop OpenCV 4.9 when it read four photos at once. The
  cause is not known. It has not happened with one photo at a time, which is how the app works. On the
  emulator, with the app's own OpenCV 4.14, 160 photos in a row were read without a fault (159 curves, 1
  retake). That run is now a screen test.
- On the emulator a bundled drawing takes 640 to 750 ms from photo to curve.
- 36 on-device tests pass on the emulator in 222 seconds.

## Sat 19 Dec 2026, 09:00: review round 2, and the first camera round trip on the emulator

Still no real phone and no real photo.

A second review of the whole app found 23 faults that stood up to a second look. The ones that mattered most:

- "Up or down" near the ends of a narrow wave could name the direction on the far side of the peak. It
  happened on the first bundled drawing.
- Two lines that cross, or a closed shape, were accepted as one curve with a false peak. They are now refused.
- "Fix axes" on a graph with its origin in the middle of the page lost the left half of the curve.
- A finger held perfectly still off the line got no guidance, because a still finger may send no events.
- The teacher check could be passed by guessing one time in three. It now has two rounds and a wait.

Measured after the fixes:

- 30 cases of drawn test photos pass on the laptop, eight of them new. Five of the eight gave a wrong or
  partial curve with the old code.
- The benchmark of 635 photos gives the same result as before: 580 correct, 54 retakes, 1 wrong curve. The
  new refusals cost no photo in it.
- 37 on-device tests pass on the emulator in 234 seconds.

Tried by hand on the emulator:

- Take a photo, accept it, come back: the photo is read, the empty scene is refused with a reason in both
  languages, and the photo is gone from the app's cache.
- Leave a graph with Back twice, then open it again from the home screen.
- System text at 200 percent. One button name still wrapped and lost its Hindi line, so the cap on text size
  in the button panel went from 1.15 to 1.05.
- Draw it back with a fast stroke. The app said "Draw across the whole graph" although the stroke did cross
  it: the scorer wanted at least 20 touch points. It now takes a stroke of 4 points or more.

## Sat 19 Dec 2026, 09:35: review round 3

Still no real phone and no real photo.

A third review found 20 faults. Four of them came from the fixes of round 2. The ones that mattered most:

- "Describe graph" never mentioned a level stretch. A distance-time graph that rises and then stands still was
  described as only going up.
- A line dropped from the peak to the x axis, as teachers draw to show a maximum, turned one peak into two.
- A word or a number written close to the end of the curve was read as part of the curve, or made the app refuse it.
- A short tangent could take the place of the curve where the two run together.
- A single 0 written in the corner, for both axes, shifted the whole scale a little.
- "Where am I" said "above" or "below" for a finger that was touching a steep part of the line.
- The Hindi sentence for a drawing far from its place said that the shape matches, even with a low score.
- "Stop" did not silence the guidance for a finger that was still down.

Measured after the fixes:

- 39 cases of drawn test photos pass on the laptop, nine of them new. Seven of the nine failed with the old
  code. One of those, a very narrow spike, is still refused; the test now accepts a refusal there, but not a
  wrong curve.
- The benchmark of 635 photos gives the same totals as before: 580 correct, 54 retakes, 1 wrong curve.
- 220 unit tests pass. 40 on-device tests pass on the emulator in 226 seconds.

## Sat 19 Dec 2026, 10:15: review round 4, and a numbered graph read from the gallery

Still no real phone and no real photo.

Tried by hand on the emulator with a computer-made picture of a distance-time graph, numbered along both axes
with a single 0 in the corner:

- "Choose from gallery" opens the picker, and the picture is read as a line that rises and then runs level.
- All numbers on both axes were read. The corner 0 was placed where the axes cross, and the four fields were
  filled in with 0, 10, 0 and 50.
- After Confirm, "Highest point" said "x equals 6.4, y equals 40", although the line is at 40 from x = 6 to
  x = 10. It now says that the highest part is level, and where it starts and ends.

A fourth review found 14 faults, most of them small. The ones that mattered most:

- A line dropped to the x axis from the last or first point of the curve bent the curve down and made a false peak.
- With a thumb resting on the glass, the tracing finger was ignored after it lifted and landed again.
- Opening "Check the numbers" on a confirmed graph showed the app's own reading, and one press of Confirm
  could replace the teacher's values with it.
- "Describe graph" said "goes up and down several times" for a line with three level parts that turns only once.
- This repository's documents described two cues and the number gate as they were in an earlier version.

One finding could not be reproduced with the real photo reader in eight drawings: the arrowed end of a line
that crosses the x axis being taken for writing. A rule and a unit test guard against it all the same.

Measured after the fixes:

- 51 drawn test photos pass on the laptop. The drawings of a line dropped from the first and the last point
  failed with the old code.
- The benchmark of 635 photos gives the same result as before, photo for photo: 580 correct, 54 retakes, 1 wrong.
- 226 unit tests pass. 41 on-device tests pass on the emulator in 241 seconds.

## Sat 19 to Sun 20 Dec 2026: first runs on a real phone, redesign and new features

Phone: OnePlus CPH2447 (Snapdragon 8 Gen 2, 8 GB), Android 16. Built on Windows with JDK 21.

Measured on the phone:

- The app installs and opens; it holds vibration, microphone and network, nothing else. No crash in any run.
- All on-device screen tests pass on the phone (41 of 41 before the last redesign; the suite is re-run after each change).
- Graph voice questions through the AI: "where is the highest point" chose the app's own answer; "why does the line go down" was explained; "and the lowest?" was understood as a follow-up; a Hindi question worked; an off-topic question was declined.
- Lens: a medicine strip (computer-made) was read, and after a fix the expiry was judged against the phone's date (before the fix the AI said "not expired" for March 2026). A scam SMS picture was warned about.
- Diagram mode: the built-in animal cell spoke each part under the finger, guided the finger to the mitochondria, and the AI explained the Golgi body. A leaf diagram from a photo had its labels read on the phone and was named and explained by the AI.
- Speech recognition: the phone's default recogniser had no Hindi pack (error 13); the app now falls back to Google's voice window and asks for the pack.
- AI replies were being cut off by hidden reasoning tokens; limits raised and reasoning set to low (replies about 2 to 4 seconds).
- This phone has no AICore, so Gemini Nano is not available here; the app falls back to the cloud and to rules. Not yet tried on a phone that has Gemini Nano.

Not yet checked: TalkBack on (the speech now goes through TalkBack when it is on, untested), the phone assistant and finger guide in other apps, Scam Shield notifications, Share to Sparsh from WhatsApp, the first-launch tour, quizzes on the phone. No blind user has tried the app.

## Sun 20 Dec 2026: round two features, a first-use review, voice and first launch

Same phone (OnePlus CPH2447, Android 16), JDK 21. Read from the app's logs and its Phone check screen.

Measured on the phone:

- Phone check: audio burst 4.0 ms at 48 kHz with low-latency audio; 120 Hz screen at 392 dpi; vibration strength control present; photo to touchable graph 493 ms for the first bundled test drawing; image labelling 235 ms; text reading 165 ms.
- Describe around me (fast model `deepseek/deepseek-v4.1-flash-1214`, streamed): first words 828 ms and 1224 ms after the frame was taken; whole answer 801 to 1372 ms.
- Natural voice (`openai/gpt-audio-mini`): first sound 1305 ms and 1746 ms for new sentences; a kept sentence played from the phone's cache at once.
- Find something, before the object tracker was added: one AI look took 2883 ms. The tracker's frame rate has not been measured.
- Tests: 321 unit tests on the laptop and 42 instrumented tests on the phone, all passing (after the last change of the day).

Tried by hand on the phone: equations and two lines ("They meet at one point: 3, 2. That is the solution.", "Line 1", "The lines meet here: 3, 2"); a counting quiz answered by voice ("three" was told to count again, "दो" was scored right); volume-up twice repeated the last sentence and holding volume-down stopped speech; the first launch in both paths, including the TalkBack question; the voice guide on home and Practice; the six built-in diagrams listed and the human eye opened.

Found and fixed: lint caught that the online check needed the network state permission (it would have crashed), so it was declared again; a hint bar that grew with its text resized the graph under the finger, caught by the instrumented tests; Back needed two quick taps for sighted users and is now one tap for them; the counting quiz and Find something needed speech and now have buttons.

A first-use review was run by an agent acting as a juror on the phone (no crashes or freezes; scores out of 10: first-run clarity 6, visual design 6, ease of use 4, feature wow 7, accessibility credibility 7, reliability 6). Its top ten problems were fixed the same day.

Not yet checked: TalkBack across the app, the phone assistant, finger guide and Shield, Share to Sparsh from WhatsApp, Find something with a real object, any real photo of a hand-drawn graph scored for accuracy, Gemini Nano on a phone that has it. No blind user has tried the app. The current list of checks is in [testing on a phone](docs/16-testing-on-a-phone.md).

## Not yet checked on a phone

The list below dates from before the first phone run (see the entry above for what has since been run on a phone). The emulator runs above cover "does it start, does it crash, what
does it ask Android to do". Each line below is still an assumption until someone ticks it off here
with the phone model and Android version.

First run:

- [ ] The app opens to the home screen. Diagnostics shows "OpenCV loaded: true".
- [ ] A practice shape opens; one finger gives a tone and vibration that get stronger near the line.
- [ ] Tone delay feels immediate. Note the sample rate and burst size from Diagnostics.
- [ ] Vibration bands can be told apart with eyes closed. Note whether the phone has amplitude control.
- [ ] A test drawing opens and its curve can be traced.
- [ ] Take a photo of a real drawing in dark marker on plain paper: the camera app opens, the photo
      comes back, the curve is found. Note the stage times from Diagnostics.
- [ ] "Check the numbers" in the teacher menu opens, the axis numbers are proposed or the screen says they were not read,
      and the app does not crash (this is the check for the removed INTERNET permission).
- [ ] After Confirm, "Value at finger" speaks a number. Before Confirm it refuses.
- [ ] Airplane mode on: all of the above still work.

Speech:

- [ ] Diagnostics shows whether an offline Hindi voice was found. If not, install one in the phone's
      text to speech settings and check again.
- [ ] A native Hindi speaker has read every sentence in `core/qa/Phrases.kt` and the draw-back
      feedback in `core/score/DrawBackScorer.kt`.

Touch and accessibility:

- [ ] Guidance: move the finger off the line and hold; one word is spoken after about a second, and
      nothing is spoken while on the line.
- [ ] Guide me leads the finger to the left end of the line and says the start sentence.
- [ ] With TalkBack on, one finger on the surface still traces, the surface description is spoken
      once and not on every landing, and nothing is spoken twice.
- [ ] The back gesture at the screen edges does not fire while tracing.
- [ ] Draw it back: draw the curve, lift, hear a score.

Real photos (none exist yet):

- [ ] At least ten photos of hand-drawn graphs on the paper and boards the team will demo with.
      Record how many are read correctly, and add the good ones to `app/src/main/assets/samples/`.
- [ ] Known limits to try: a flat stretch of curve longer than a quarter of the width, a straight
      paper edge in the frame, a photo taken at an angle (only rotation is corrected, not perspective).
