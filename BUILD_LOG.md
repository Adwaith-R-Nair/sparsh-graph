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

## Not yet checked on a phone

Nothing has run on a real phone. The emulator runs above cover "does it start, does it crash, what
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
