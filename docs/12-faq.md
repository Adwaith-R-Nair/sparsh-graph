# Frequently asked questions

*Status: draft v0.2, updated on 19 December 2026 for the 0.1.0 prototype.*

Sparsh Graph has a first prototype, version 0.1.0. It builds and passes its tests on a laptop. It has not run on a phone, and no blind user has tried it. Most answers below describe the plan. Where the prototype does something different, or does not do it yet, the answer has a sentence that starts with "In the prototype". Where something has not been tested or measured, the answer says so. For the code, see the [prototype architecture](15-prototype-architecture.md). For detail, see the [problem statement](01-problem-statement.md), the [PRD](02-prd.md), the [high-level design](03-high-level-design.md), the [low-level design](04-low-level-design.md), the [interaction design](10-interaction-design.md), the [demo and pitch script](11-demo-and-pitch-script.md) and the [glossary](13-glossary.md).

## For evaluators and judges

### 1. What is Sparsh Graph, in one sentence?

An Android app, at prototype stage, that turns a photo of a hand-drawn, single-curve graph into something a blind student can trace on the phone screen by vibration, pitch and stereo sound, fully offline.

### 2. What problem does it address?

Graphs are drawn live on the board in maths and science lessons. A blind student cannot explore one at the moment it is taught, because tactile graphics need special equipment and preparation ahead of the lesson. In practice the graph is often skipped for that student.

### 3. Why not have an AI describe the graph aloud?

A description hands over the answer. Finding the peak, the crossing or the steepest part is the skill the lesson teaches and the exam tests. Tracing lets the student find those things with their own finger. The app also keeps spoken questions, so it offers both. Whether tracing does better than description for real users is planned to be measured; it has not been shown yet.

### 4. Is this a new idea?

Not entirely. Exploring graphs by touch and sound is an existing area of accessibility research, and the project builds on it. The intended contribution is the capture step: a live classroom drawing becomes explorable on an ordinary phone within seconds, offline, with spoken questions in an Indian language.

### 5. What exists today?

Design documents, an idea deck and a first prototype of the app (version 0.1.0). The prototype takes a photo from the phone's camera app or gallery, extracts one curve, lets a finger trace it with tone, stereo and vibration, gives one-word spoken guidance, answers a fixed set of questions in Hindi or English from buttons, speaks axis numbers only after a teacher confirms them, and scores a curve drawn back from memory. It has been tested on a laptop and an Android emulator only: unit tests, extraction tests on computer-made drawings, and screen tests. It has not been installed on a phone, no real photo has been read, nothing has been measured on a device and no blind user has tried it. The record is in [`BUILD_LOG.md`](../BUILD_LOG.md).

### 6. What is the 20 second figure?

A design target for the time from taking the photo to being able to trace. It is not a measurement. Tracing is planned to unlock as soon as the curve is ready, while the reading of axis numbers continues in the background. In the prototype: the time has not been measured on a phone. Extraction took 66 to 221 ms per test drawing on a laptop, which does not tell us the time on a phone. Axis numbers are not read in the background. They are read only when a teacher opens the numbers screen.

### 7. How will you know whether it works?

By measuring five things: photo-to-touch time, curve extraction success on at least 30 messy hand-drawn graphs, how often the two number readers agree and how often they are wrong when they agree, how blind testers do on find-the-peak and find-the-crossing tasks with tracing compared with a spoken description, and energy and temperature on the device. In the prototype: none of the five has been measured. There is one number reader, not two, so the third measure changes to how often its proposal is right before a teacher corrects it.

### 8. Who would pay for it?

Not the student. The plan is that the app stays free for students. The team's current hypothesis is a yearly fee per school, paid by CSR programmes and foundations. The price we would test first is Rs 15,000 per school per year. All of this is a hypothesis. No customer, funder, NGO or school has been approached, and the price has not been tested with anyone. An earlier version of this answer named textbook publishers as the paying customer. That was also an untested hypothesis, and it is no longer the team's line.

## For teachers

### 9. What do I have to do in class?

Draw the graph as usual, photograph it with the phone, and hand the phone to the student or share the graph to the student's phone. The app speaks framing guidance while you aim the camera. How the hand-off between two phones will work without a network is still an open design item. In the prototype: the app opens the phone's own camera app, so there is no spoken framing guidance, and there is no sharing between phones. You take the photo on the phone the student will use. If you want the student to hear axis numbers, you also open the teacher's numbers screen and confirm the values.

### 10. Do I need internet, an account or any extra equipment?

No. The plan needs only the phone. Nothing is uploaded, there is no sign-in, and no embosser or special paper is involved. Earbuds for the student are helpful, because the left to right sound cue is clearer in them. In the prototype: the app has no internet permission at all, so it cannot go online even by mistake. The phone needs Android 12 or later. For Hindi speech the phone needs an offline Hindi voice installed in its text to speech settings. Without one the app speaks English.

### 11. What kinds of graph will it handle?

Single-curve line graphs on two axes: marker on a whiteboard, chalk on a blackboard, pen on paper, or print. The curve must be a function of x, so one height for each horizontal position.

### 12. What will it not handle?

Graphs with two or more curves, bar charts, pie charts, scatter plots, geometry diagrams, maps, closed shapes and vertical line segments. If the app cannot find one clear curve it says so and asks for another photo. It does not guess. In the prototype: one more limit applies. A photo taken at an angle is not straightened, only a turned page is. Take the photo square-on. Also, if a second curve is clearly shorter than the main one, the app reads the main one and says nothing about the other.

### 13. Will it read out the numbers on my axes?

Only when you have confirmed them. In the prototype, the phone reads the numbers near the axes and shows you its proposal on the photo. You check four values, each at a yellow mark that sits on a number on the paper (two along x, two along y), correct them or move the marks if needed, and confirm. From then on the student hears numbers. Without your confirmation the student hears relative positions, such as "about a third of the way across", and can still trace the full shape. The wider plan is a second automatic reader, so that numbers could be spoken when two readers agree. That is not built.

### 14. How can I help it get a good result?

Draw both axes as long straight lines, use a thick marker with good contrast, draw one continuous curve, write a few tick numbers clearly, and avoid glare on the board when photographing. These are sensible guesses from the design. Real guidance will come from testing on messy drawings. In the prototype: the advice the app itself gives is a dark marker on plain paper, photographed square-on. This too is untested on real photos.

### 15. Can it be used in exams?

The project makes no claim about exam accommodation or curriculum compliance. It is meant for learning during lessons and self-study, and it does not replace tactile graphics for formal assessment.

## For students

### 16. How do I feel the graph?

Put one finger on the screen and move it slowly. When your finger is near the line the phone vibrates, and the vibration is strongest when you are right on the line. Follow the strong vibration to follow the line.

### 17. What do the sounds mean?

A tone plays while your finger is down. Higher pitch means the line is higher at that spot. The tone moves from your left ear to your right ear as your finger moves from left to right across the graph. A short separate pattern means you reached a peak or a lowest point. In the prototype: the vibration has four steps of strength, a peak gives a high blip and a lowest point gives a low blip, and one short vibration click means your finger left the graph area. The planned click for crossing an axis is not built.

### 18. Do I need to see the screen at all?

No. The goal is that everything from opening the app to tracing works with TalkBack on and the screen hidden. This has not been tested yet. In the prototype: a sighted person takes the photo, and the screens for confirming numbers and marking axes are for a sighted teacher. The trace surface is built to work with TalkBack on, but that has not been tried on a phone.

### 19. What if I cannot find the line or the peak?

Use Guide me. You can also play the whole graph as a three second sweep to hear its shape before you touch it. In the prototype: Guide me speaks one word at a time (up, down, left or right) until your finger is at the left end of the line, then tells you to go right. If you lose the line for about a second while tracing, you hear one word that tells you which way to move. Another button tells you which way the highest point is from your finger. The planned pulses that get faster as you get closer are not built.

### 20. Can I ask questions, and in which language?

Yes. The plan is to ask by holding the Talk control and speaking, in Hindi or English. In the prototype: you ask by pressing a button, not by speaking. There is no voice input. The questions are: describe the graph, where the highest point is, where the lowest point is, where the line crosses the x axis, how many peaks there are, whether the line goes up or down at your finger, the value at your finger, and where your finger is. Answers are spoken in Hindi if the phone has an offline Hindi voice, and in English if it does not. The Hindi sentences have not yet been checked by a native speaker.

### 21. Do I need my own phone?

That is not decided. One open question is whether students may use a phone in lessons, or whether the teacher's phone is passed to the student.

## For developers

### 22. What is the planned stack?

Android in Kotlin, OpenCV for the vision pipeline, a Gemma vision-language model on LiteRT and ML Kit text recognition for axis numbers, sherpa-onnx with AI4Bharat IndicConformer models for offline speech recognition, Android text to speech, and the Android haptics and low-latency audio APIs. In the prototype: Kotlin with Jetpack Compose, OpenCV 4.14.0, ML Kit text recognition 16.0.1 with bundled Latin and Devanagari models, Android text to speech, `AudioTrack` in low-latency mode and `VibrationEffect`. There is no Gemma model, no LiteRT and no sherpa-onnx in the app. The code map is the [prototype architecture](15-prototype-architecture.md).

### 23. Why classical computer vision for the curve, and not a model?

Trust and speed. The curve path is deterministic: threshold, find the axes, keep the widest connected component, thin it to one pixel, take one height per column, smooth and resample. No generative model touches the shape, so it cannot be invented, and the step is cheap enough to target under 2 seconds. In the prototype: this is built, with two changes. Ink pieces are joined into chains before the widest is chosen, because a curve drawn in several strokes is several pieces. And axes and ruled lines are removed with a row and column eraser, so the curve is not cut where it crosses them ([ADR 0012](adr/0012-row-and-column-line-eraser.md)).

### 24. What does the language model do, and what is it kept away from?

It reads tick labels and axis titles, and it may rephrase a templated answer. It does not extract the curve and it does not do arithmetic. Answers are computed by deterministic resolvers over the graph model, and a rephrased answer is checked to contain the same numerals as the template. In the prototype: there is no language model of any kind. Fixed rules compute each answer and fixed sentences phrase it.

### 25. How does a touch become vibration and sound?

On each touch event the trace engine converts the finger position to normalised plot coordinates, finds the distance to the nearest point on the curve, and looks up the curve height at the finger's horizontal position. Distance sets the vibration amplitude, curve height sets the tone frequency on a logarithmic map of about 220 to 880 Hz, and horizontal position sets an equal-power stereo pan. The target for touch to output is under 50 ms. In the prototype: distance is measured in millimetres on the glass and sets one of four vibration bands (within 2.5, 5, 8 and 12 mm), not a smooth amplitude. The delay has not been measured.

### 26. How does tracing work when TalkBack is on?

TalkBack's touch exploration would normally intercept finger movement. The plan is a custom tracing view that handles finger input directly, with all buttons outside it and fully labelled. The exact mechanism, and which multi-finger gestures remain available, must be verified on real devices. It is listed as an open question in the interaction design. In the prototype: the custom view is built. With TalkBack's touch exploration on, a finger arrives as hover events, and the view treats them as tracing. This has not been tried on a phone.

### 27. What happens on phones with weaker hardware?

If the vibration motor has no amplitude control, the app falls back to pulse-rate coding: faster pulses nearer the line. If the NPU path is unavailable, inference falls back to GPU or CPU. If a model fails to load or memory runs out, tick reading is skipped and tracing still works on a relative scale. None of these paths has been measured. In the prototype: the pulse-rate fallback is built, and a phone with no vibration motor gets a short blip when the finger reaches the line. The NPU, GPU and model fallbacks do not apply, because the app loads no such model.

### 28. What is still undecided?

Among other things: the best continuous-haptic technique per device, linear or logarithmic pitch mapping and the comfortable range, whether a small text model is enough for phrasing answers, how a graph moves between two phones without a network, and the final gesture map under TalkBack. After the prototype build, also: whether buttons are usable for asking without sight, whether the starting values for extraction suit real photos, and when voice input and a second number reader are worth adding.
