# Testing on a phone

*Status: first written on 19 December 2026 for version 0.1.0, updated on 20 December 2026 for the round two app and checked against its code. Checks 1 to 22 are the original first-run checks, with the screens renamed to match the app. Checks 23 to 34 cover what was added in round two. Results seen on a OnePlus CPH2447 (Android 16) are noted where they exist; everything else is still to be tried. If a step is wrong for your phone, correct this file.*

This is the guide for the tests of Sparsh on a real phone. It assumes you have never installed an app from a laptop before. The checks are in the same order as the list "Not yet checked on a phone" at the end of [`BUILD_LOG.md`](../BUILD_LOG.md). Every item there is an assumption until someone has tried it.

A check that fails is a useful result. Write down what happened and move on.

## 1. What you need

- An Android phone with Android 12 or later, and a 64-bit ARM processor. Nearly every phone sold with Android 12 or later has one.
- A USB cable that carries data. Some cables only charge.
- A laptop with the repository, and with `adb`. `adb` is a small program in the `platform-tools` folder of the Android SDK.
- The APK file. Build it from the repository root with `./gradlew :app:assembleDebug`. It appears at `app/build/outputs/apk/debug/app-debug.apk`.
- Wired earbuds, for the check on left and right sound.
- For section 8: paper, a dark marker, and a person who reads Hindi as a first language.
- A place to write results. Section 4 says what to write.

## 2. Turn on USB debugging

USB debugging lets the laptop install an app on the phone. The names of the menus differ a little from one phone maker to another.

1. On the phone, open **Settings**, then **About phone**.
2. Find **Build number**. On some phones it is one level down, under **Software information**. Tap it seven times. The phone says that you are now a developer.
3. Go back to **Settings**. Open **System**, then **Developer options**. On some phones **Developer options** is directly in Settings, or under **Additional settings**.
4. Turn on **USB debugging**.
5. Connect the phone to the laptop with the cable.
6. The phone asks "Allow USB debugging?". Tap **Allow**.
7. On the laptop, open a terminal and run:

   ```
   adb devices
   ```

   You should see one line with a code and the word `device`. If the word is `unauthorized`, look at the phone and tap **Allow**. If the list is empty, try another cable, or set the phone's USB mode to **File transfer**.

When testing is over, turn USB debugging off again.

## 3. Install the app

From the repository root on the laptop:

```
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The answer should be `Success`. The app is named **Sparsh** on the phone.

If the install fails, the message says why:

| Message contains | Meaning | What to do |
|---|---|---|
| `INSTALL_FAILED_OLDER_SDK` | The phone has an Android version older than 12 | Use another phone |
| `INSTALL_FAILED_NO_MATCHING_ABIS` | The phone's processor is not 64-bit ARM | Use another phone |
| `INSTALL_FAILED_USER_RESTRICTED` | The phone blocked the install | In Developer options, turn on **Install via USB** if the phone has that switch, and watch the phone for a question to accept |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | A copy signed on another laptop is already installed | Run `adb uninstall app.sparsh.graph`, then install again |

Now check the permissions, before opening the app:

```
adb shell "dumpsys package app.sparsh.graph | grep permission"
```

Write down every permission name in the output. `android.permission.VIBRATE` should be there. `android.permission.INTERNET`, `android.permission.ACCESS_NETWORK_STATE`, `android.permission.CAMERA` and `android.permission.RECORD_AUDIO` should not be there. A name that starts with `app.sparsh.graph` is the app's own internal one and is fine. If `INTERNET` is in the list, stop and tell the team. It means the build is not the one described in [ADR 0009](adr/0009-no-internet-permission-in-the-apk.md).

## 4. What to write down

Start one record for each phone. A text file or a paper sheet will do.

At the top:

- The date and who is testing.
- The phone's maker and model, and its Android version. Both are on the first line of the app's Diagnostics screen.
- Whether a screen protector or a thick case is on the phone. Both can weaken the vibration.
- The output of the permissions command in section 3.

Then, for every check below: the check number, **pass**, **fail** or **not sure**, and one line on what you saw, heard or felt. For a fail, write what you did just before.

**The Diagnostics screen.** On the home screen, tap **Diagnostics**. Tap **Copy** to copy the whole text, then paste it into a notes app or a message to yourself and keep it with the record. The screen collects its text at the moment it opens, so open it again after tracing or after reading a photo to get fresh values. The lines that matter:

| Line starts with | What it tells you |
|---|---|
| `Phone:` | Maker, model, Android version |
| `Vibrator:` | Whether there is a motor, and whether it has amplitude control: "yes (bands differ in strength and pulse rate)" or "no (bands differ in pulse rate only)" |
| `Haptic primitives:` | Which short vibration effects the phone has |
| `Cues:` | How the edge, peak, dip and axis cues are made: timed pulses on every phone |
| `Audio out:` | The sample rate in Hz, the frames per burst, and whether the phone says it has low-latency audio |
| `Display:` and `Display refresh:` | The screen density the app uses to turn millimetres into pixels, and the refresh rate |
| `Event rate, last trace:` | How many finger positions per second arrived in the last trace: `touch` normally, `hover` with TalkBack on |
| `Accessibility:` | Whether TalkBack's touch exploration is on |
| `OpenCV loaded:` | Must be `true`. If it is `false`, no photo can be read |
| `TTS engine:`, `Offline Hindi voice:` or `No offline Hindi voice:` | Which speech engine is in use, and whether Hindi will be spoken |
| `Last extraction (ms):` | The time each stage took for the last photo, in milliseconds |
| `Steps this session:` | The last 40 things the app and the user did |

## 5. How the screens work

Read this once before you start. It saves confusion.

- Screens turn with the phone. A graph keeps the way it was opened. The teacher's photo screens are landscape.
- **First launch.** Choose the language, then who will use the phone. "I can see the screen" makes every button act on one tap; "I am blind or have low vision" turns on the voice guide (first tap says the name, second tap within 5 seconds uses it). For most checks, choose "I can see the screen". The **Voice guide** switch at the top of the home screen changes this at any time.
- **Home screen.** "Photograph a graph or diagram" (Sparsh's own camera), "Open a picture", "Read a page", "Practice" (equations, practice graphs, built-in diagrams, test drawings), "Learn to trace", "Describe around me", "Find something", "How Sparsh works". Settings is the gear, top right. Diagnostics, Phone check and How the AI decided are in Settings.
- **Trace screen.** Back top left, Teacher top right, the graph, a bar with the last sentence spoken, and the buttons below (or beside, in landscape): "Stop", "Ask a question", "Guide me", "Describe graph", "More questions". The other questions and "Quiz me" are in "More questions".
- **Teacher menu.** With the voice guide on, a tap on "Teacher" only speaks; with it off, one tap opens the check. A press and hold always opens it. Press the number the screen asks for, two times, to open the menu: "Check the numbers", "Fix axes", "Close this graph", "Cancel". The first two appear only for a photo.
- **Leaving the trace screen.** With the voice guide off, one Back. With it on, Back twice within 5 seconds. The graph goes back to the screen it was opened from. "Back to the last graph" on the home screen opens it again.

## 6. First run: checks 1 to 9

Turn the media volume up to about half. Turn off any mode that silences vibration or sound.

**Check 1. The app opens.**
Open Sparsh. The first launch asks the language, then who will use the phone; choose "I can see the screen", then "Go to the home screen". Open Settings, then "Diagnostics". The line `OpenCV loaded: true` is there.
Write down: the `Phone:` line. Save the whole Diagnostics text with "Copy".

**Check 2. A practice shape can be traced.**
Go to the home screen, tap "Practice", then the practice graph "Two bumps". The app speaks "The graph is ready. Slide one finger slowly." Put one finger on the graph and move it slowly. You should hear a tone. The tone should get louder and the vibration stronger as the finger nears the line. The pitch should rise where the line is higher.
Write down: is there a tone, is there vibration, do both change near the line.

**Check 3. The tone has no delay.**
Tap the graph quickly several times. The tone should start with the touch, with no gap you can notice. Move fast across a bump: the pitch should follow at once.
Write down: "immediate", "slight delay" or "clear delay". Leave the trace screen, open Diagnostics, and copy the `Audio out:` line (sample rate and frames per burst) and the `Event rate, last trace:` line.

**Check 4. The vibration steps can be told apart.**
Open "Two bumps" again. Close your eyes. Move the finger slowly from far below the line up to the line, several times. There are four steps of vibration before the strongest one on the line.
Write down: how many steps you can tell apart (0 to 4), and the `Vibrator:` line from Diagnostics, which says whether the phone has amplitude control.

**Check 5. A test drawing opens.**
In "Practice", scroll to the test photos and tap "Wave on plain paper". After a moment the trace screen opens and speaks. Trace the curve. Then try the other three test drawings.
Write down: for each of the four, opened or not. If the "Please take the photo again" screen appears, write down the reason it gives.

**Check 6. A real photo.**
Draw two axes and one curve on plain white paper with a dark marker. On the home screen tap "Photograph a graph or diagram". Allow the camera the first time. Point the phone at the paper and follow the voice ("Left", "Closer", "Hold still"); the photo is taken by itself after about a second of good framing, or tap "Take it now". The app then opens the trace screen, or a diagram if no single curve was found.
Write down: did the aiming words make sense, was the photo taken, was a curve found, does the traced shape match what you drew. Then open Diagnostics and copy the `Last extraction (ms):` line.
Also try "Open a picture" with a photo taken beforehand. On some Android versions the picker needs a press on "Done" after the photo is chosen.

**Check 7. The teacher's numbers screen opens without a crash.**
This is the check for the removed INTERNET permission. Write a few numbers along both axes of your drawing, take the photo again, and wait for the trace screen. Press and hold "Teacher", then tap "Check the numbers". The screen shows the photo with a yellow box around the plot. The screen first says "Reading the numbers on the paper...", then "Type the number written on the paper at each yellow mark". Blue rings show the numbers the app found. The four fields may all be filled in, or only those of one axis, or none. All three count as a pass. A crash, or a screen that stays on "Reading the numbers on the paper..." for more than a minute, is a fail.
Write down: which fields were filled in (all four, one axis, or none), whether the values were right, and how long the reading took, roughly. If it crashed, follow section 11.

**Check 8. Numbers are spoken only after Confirm.**
Before confirming: tap "Back" on the numbers screen. Put a finger on the line, lift it, tap "More questions", then "Value at finger". The app must not speak any number. It should say "A teacher has not checked the numbers on this graph yet.", and then give a rough position such as "about halfway up".
Then press and hold "Teacher", tap "Check the numbers", type the four values (the number written on the paper at each of the four yellow marks; if a mark does not sit on a number, choose it in the "Move:" row and tap its place on the photo) and tap "Confirm these numbers". The app says "A teacher has checked the numbers." Ask "Value at finger" again. Now it should speak an x value and a y value.
Write down: what was said before, what was said after, and whether the spoken values match the paper.

**Check 9. Airplane mode.**
Turn on airplane mode. Make sure Wi-Fi is off too. Close the app fully (swipe it away from the recent apps list) and open it again. Repeat checks 2, 5, 6, 7 and 8.
Write down: anything that behaved differently.

## 7. Speech: checks 10 and 11

**Check 10. Is there an offline Hindi voice?**
Open Diagnostics. One line says either `Offline Hindi voice:` with a name, or `No offline Hindi voice: speaking English`.
If there is none: open the phone's **Settings**, search for **Text-to-speech**, open the settings of the speech engine, choose **Install voice data** and install Hindi. This needs a network once. Then close the app fully and open it again, because the app looks for voices only when it starts. Check Diagnostics again.
Write down: the `TTS engine:` line and the voice line, before and after.

**Check 11. A native Hindi speaker reads every sentence.**
This check is done with the code, not the phone. Give a person who reads Hindi as a first language the Hindi sentences in these files, each next to its English pair. The build log names the first two. The other files also hold Hindi that the app speaks or shows:

- `app/src/main/java/app/sparsh/graph/core/qa/Phrases.kt`
- `app/src/main/java/app/sparsh/graph/core/score/DrawBackScorer.kt`
- `app/src/main/java/app/sparsh/graph/core/qa/Resolvers.kt`
- `app/src/main/java/app/sparsh/graph/core/qa/Describe.kt`
- `app/src/main/java/app/sparsh/graph/core/gate/GateReason.kt`
- `app/src/main/java/app/sparsh/graph/ui/TraceScreen.kt` (direction words and the teacher menu)
- `app/src/main/java/app/sparsh/graph/ui/OtherScreens.kt` (the reasons on the retake screen)

Write down: for each sentence that is wrong or unnatural, the file, the sentence, and the better wording. Then ask the same person to listen to a few answers on the phone, because a correct sentence can still be spoken badly by the voice.

## 8. Touch and accessibility: checks 12 to 16

**Check 12. The rescue word.**
Open a practice shape. Trace along the line for a few seconds: the app should say nothing. Then move the finger well off the line, to where the vibration stops, and hold it still. After about a second the app should say one word: up, down, left or right (or its Hindi word). The word should point toward the line. Move back onto the line: a short high blip, and no more words. Now leave the line again, keep the finger down and press "Stop" with another finger: the words must stop. Lift, touch again away from the line, and the word comes back.
Write down: was a word spoken, was it the right direction, was anything spoken while on the line.

**Check 13. Guide me.**
Tap "Guide me" (twice, if the buttons speak first). The app says "Move your finger to the left end of the line." Put a finger anywhere on the graph and follow the words. When the finger rests at the left end of the line, the app says "Start. Go right."
Write down: did the words lead you there, how many words it took, roughly, and whether any word was wrong.

**Check 14. TalkBack.**
TalkBack changes how the whole phone is used. Read this first: with TalkBack on, one tap selects a thing and speaks it, and a double tap anywhere uses the selected thing. To scroll, use two fingers.
Turn it on in **Settings**, **Accessibility**, **TalkBack**. To turn it off later, go to the same place: tap the switch once to select it, then double tap.
Open Sparsh and a practice graph. Put one finger on the graph and move it slowly.
Write down:
- Does the tone and vibration follow the finger, as in check 2?
- Is the description "Graph surface. Slide one finger slowly to feel the line." spoken once, and not again each time the finger lands?
- Is anything spoken twice, by TalkBack and by the app?
- Can each button be found by touch and used with a double tap?
- The `Event rate, last trace:` line from Diagnostics, which should now show a `hover` rate.
Turn TalkBack off when you have finished.

**Check 15. The back gesture does not fire while tracing.**
This applies if the phone uses gesture navigation (a swipe in from the left or right edge goes back). Open a practice shape and trace right up to the left and right edges of the graph, at several heights. The app should stay on the trace screen. Android lets an app protect only part of each edge, so a back swipe may still get through at some heights. If it does, the app should give a short vibration, say "Go back once more to leave." and stay.
Write down: did the app ever leave the trace screen while you were tracing, and at which edge and height.

**Check 16. Draw it back.**
Open a practice shape and trace it a few times. Tap "My turn to draw". The app says "Now you draw the line. One stroke, left to right." and the curve disappears. Draw the curve from memory in one stroke, from the left edge to the right edge, and lift the finger. The app speaks a result with a score, and the status bar shows "Draw-back score: N of 100".
Write down: the score for an honest attempt, the score for a flat line drawn on purpose, and whether the spoken feedback made sense.

## 9. Real photos: checks 17 and 18

No real photo has been through the app. This section is where the first accuracy numbers come from, so record every photo, including the ones that fail.

**Check 17. At least ten real photos.**
Use the paper and the boards the team will demo with. For each photo write one row:

| Field | Example |
|---|---|
| Number | 3 |
| Surface and pen | Plain paper, black marker |
| Light | Indoor, window on the left |
| Shape drawn | One hill, then a dip |
| Result | "Read correctly", "read, but the shape is wrong", or "refused" with the reason the app gave |
| Peaks and troughs | Drawn 1 and 1, app found 1 and 1 ("How many peaks", "Describe graph") |
| Stage times | The `Last extraction (ms):` line from Diagnostics |

"Read correctly" means that a sighted person comparing the paper with the curve shown on the trace screen sees the same shape, and the counts match. Keep the photo files. At the end, count how many of the ten were read correctly.
Good photos can be added to `app/src/main/assets/samples/` by a developer, so they become test drawings in the app. The repository is public: use only photos that show the drawing and nothing else. No faces, no names, no school work with a child's name on it.

**Check 18. Known limits.**
These three are expected to give trouble. Try each one and write down what the app did.

- A curve with a flat stretch longer than a quarter of the graph's width. The line eraser may take the flat part for a ruled line.
- A photo with a straight paper edge, or the edge of the table, inside the frame. It may be taken for an axis.
- A photo taken at an angle, not from straight above. Only a turned page is corrected. A slanted view is not, and the app gives no warning.

## 10. Checks added after the build log list

These cover things that were built after the list in the build log was written.

**Check 19. Buttons speak first.** On the home screen, turn the "Voice guide" switch on. Tap "Practice" once: the app should speak its name and ring it in yellow. Tap it again within 5 seconds: Practice opens and says what is on it. Open a practice graph. Tap "Describe graph" once: only the name. Again within 5 seconds: the answer. Tap a button once and wait 6 seconds, then tap again: it should speak the name again, not act. "Stop" should silence speech on the first tap. Try it with eyes closed: can you find "Stop" and "Guide me" by position alone?

**Check 20. The teacher menu.** With the voice guide on, tap "Teacher" once: the app says "This button is for the teacher." and nothing opens. (With it off, one tap opens the check.) Press and hold: a check asks you to press a number, two times. Press the right ones: the app says the teacher menu is open. Tap "Cancel". Now press and hold "Teacher" again and press a wrong number both times: the app says "Teacher menu closed." Do the whole check wrong once more, then press and hold again straight away: the app asks you to wait. After about 15 seconds the check opens again.

**Check 21. Unsafe teacher input is refused.** On the numbers screen, type `1,000` in one field: the field turns red and "Confirm these numbers" is switched off. Type the same value in both x fields: the screen says the two x values must be different. On the fix axes screen, tap the same spot three times: the screen says what is wrong and "Use these points" is switched off.

**Check 22. A photo that cannot be read does not leave the old graph behind.** Open a test drawing and trace it. Go home, then choose a photo with no graph in it from the gallery. The "Please take the photo again" screen appears and speaks a reason. Tap "Fix axes by tapping", then "Cancel". The app should go back to the "Please take the photo again" screen. It should not show the earlier graph.

## 10b. Round two checks: 23 to 34

**Check 23. First launch, both ways.** Tap "How Sparsh works" on home (it opens the explanation for the current mode), or clear the app's data to see the whole first launch. Sighted: one page about the app, "Try it now: feel a graph" opens a graph. Blind: the four vibrations with their meanings, the two rules, then "Do you use TalkBack?" ("Yes" opens the accessibility settings). *20 December: both paths seen on the OnePlus.*

**Check 24. Voice questions.** With internet and the online AI on, open a graph, tap "Ask a question" and ask "where is the highest point?", then "and the lowest?", then something off-topic. Then turn on airplane mode and ask again: the phrase rules should answer the common questions, and the app should never wait silently. *Seen with internet in round two; Hindi too.*

**Check 25. Equations and two lines.** In "Practice", type `y = x^2 - 4`: the graph shows the dip and both crossings clearly, and "Value at finger" speaks real numbers. Tap the "Two lines" example: the second line is dashed, sliding along a line says "Line 1" or "Line 2", the meeting point buzzes and says "The lines meet here: 3, 2", and "Describe graph" says "They meet at one point: 3, 2." Try `y = 2x + 1; y = 2x - 3` (parallel). *20 December: seen on the OnePlus.*

**Check 26. Diagrams.** Open each of the six built-in diagrams. Slide: lines vibrate and each part is spoken. Double-tap a part: what it does. Back returns to Practice. *Animal cell, flower and eye seen.*

**Check 27. Quiz without speaking.** On "Two bumps", "More questions", "Quiz me": tap the number of peaks (2). Then find the highest and the lowest point and press "This is it". The result appears in Settings, "Progress report".

**Check 28. Read a page.** Photograph a medicine strip with a printed expiry date: name, strength and an "expired" warning if the date has passed. Ask "Can I take this?" by voice. Turn on airplane mode and read it again: the phone reads it alone. *Seen on a computer-made strip.*

**Check 29. Describe around me.** Point the phone at a desk and hold still: one short sentence. Turn to something else while it speaks: it should stop at once and describe the new view. Hold still on the same view: it should not repeat itself. *20 December: first words 0.8 to 1.2 s after the frame was taken.*

**Check 30. Find something.** Tap "Find something" on home, then "Charger" (or say "where's my charger"). Sweep the phone slowly. It should say "Found the charger, on your left" (or right, or ahead), then guide with single words as you turn, with a pulse that quickens. "Stop finding" ends it. Without internet it should say why at once. *Not yet tried with a real object.*

**Check 31. The natural voice.** With internet, sentences should sound like a person; the first time a sentence is heard there is a pause of about 1.5 s, then the same sentence plays at once. Turn the "Natural AI voice" switch off in Settings: the phone's voice speaks everything at once. Choose Voice 1 to 4 and listen. *20 December: first sound 1.3 to 1.7 s.*

**Check 32. Volume keys.** Press volume-up twice quickly: the last sentence is spoken again. Hold volume-down: speech stops and "Stopped" is said. *Seen in round two.*

**Check 33. TalkBack.** Turn TalkBack on. Sparsh's own voice guide should step aside, every button should be read and activated by TalkBack, nothing should be spoken twice, and the home screen should say how to turn TalkBack off. *Not yet tried.*

**Check 34. The assistant and Shield.** Switch on "Sparsh Assistant" in the phone's accessibility settings. Use the accessibility button in another app: "what's on my screen?". Send yourself a message that looks like a fraud: Shield should warn aloud. Check that the assistant uses the online AI only after "Let the assistant use the online AI" is on in Settings. *Not yet tried.*

## 11. If the app crashes: capturing a log

`adb logcat` prints the phone's log on the laptop. The crash report is in it.

1. Connect the phone and check `adb devices`.
2. Clear the old log:

   ```
   adb logcat -c
   ```

3. Do the thing that crashed the app, again, until it crashes.
4. Save the log to a file. Run this within a minute or two of the crash:

   ```
   adb logcat -d > crash-log.txt
   ```

5. Open `crash-log.txt` and search for `FATAL EXCEPTION`. The lines after it, down to the last line that starts with `at `, are the crash report. A shorter way to see only those lines:

   ```
   adb logcat -d AndroidRuntime:E "*:S"
   ```

Send the team: the crash report lines, the Diagnostics text if you can still open the app, the phone model and Android version, and the steps that led to the crash. Do not put the whole log file in the public repository. A phone's log holds lines from other apps too.

If the app does not crash but hangs or goes silent, save the log in the same way, and write down the last thing the app said.

## 12. When you have finished

1. For each item you checked, ask a developer to tick it in the list at the end of [`BUILD_LOG.md`](../BUILD_LOG.md), with the phone model and the Android version next to it. Failed items stay open, with a note.
2. Give the team the record from section 4 and the saved Diagnostics text.
3. Turn off USB debugging and TalkBack, and turn airplane mode off.

What a pass does and does not mean. A pass on one phone says the feature works on that phone. It says nothing about other phones, and nothing about whether a blind student can use it. That is a separate test, described in the [user research and validation plan](05-user-research-and-validation-plan.md).

## Related documents

- [Prototype architecture](15-prototype-architecture.md): what the app is made of.
- [Test plan](06-test-plan.md): the full plan, of which this is the first manual step.
- [Risk register](08-risk-register.md): the risks these checks are meant to settle.
