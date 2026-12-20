# Frequently asked questions

*Status: v0.3, updated on 20 December 2026 for the round two app and checked against its code. Where something has not been tested or measured, the answer says so. For the code, see the [prototype architecture](15-prototype-architecture.md); for what has been tried on a phone, [testing on a phone](16-testing-on-a-phone.md) and the [build log](../BUILD_LOG.md).*

## For evaluators and judges

### 1. What is Sparsh, in one sentence?

An Android app, at prototype stage, that lets blind and low-vision students feel graphs and diagrams through vibration and sound (from a photo, an equation or a built-in set), and that also reads pages, describes surroundings and finds objects, usable without sight from the first launch.

### 2. What problem does it address?

Graphs are drawn live on the board in maths and science lessons. A blind student cannot explore one at the moment it is taught, because tactile graphics need special equipment and preparation ahead of the lesson. In practice the graph is often skipped for that student.

### 3. Why not have an AI describe the graph aloud?

A description hands over the answer. Finding the peak, the crossing or where two lines meet is the skill the lesson teaches and the exam tests. Tracing lets the student find those things with their own finger. The app also answers spoken questions, so it offers both. Whether tracing does better than description for real users is planned to be measured; it has not been shown yet.

### 4. Is this a new idea?

Not entirely. Exploring graphs by touch and sound is an existing area of accessibility research, and the project builds on it. The intended contribution is the combination: a photo or an equation becomes a touchable graph on an ordinary phone within seconds, with no sighted authoring step, questions in an Indian language whose AI answers are checked by the app, and everyday reading and finding in the same app.

### 5. What exists today?

A working Android app. It has 321 unit tests that pass on a laptop and 42 instrumented tests that pass on a OnePlus CPH2447 (Android 16). On that phone, a photo of the first test drawing became a touchable graph in 493 ms, and Describe around me spoke its first words 0.8 to 1.2 s after taking a frame. Voice questions, equations and two lines, diagrams, Read a page, live description, the first launch and the voice guide have been tried by hand on that phone. Not yet tried: the phone assistant, the finger guide and Shield on a phone; TalkBack across the app; Gemini Nano (that phone has no AICore); a real photo of a hand-drawn graph scored for accuracy; any blind user.

### 6. What is the 20 second figure from round one?

A design target for the time from taking the photo to being able to trace. On the test phone the app's own Phone check measured 493 ms for the first bundled test drawing. Real photos have not been timed.

### 7. How will you know whether it works?

By measuring: photo-to-touch time on real photos, curve extraction success on at least 30 messy hand-drawn graphs, how often the axis-number proposal is right before a teacher corrects it, and how blind testers do on find-the-peak and find-the-crossing tasks with tracing compared with a spoken description. Only the first has a number so far, and only for a computer-made drawing.

### 8. Who would pay for it?

Not the student. The app stays free for students. The hypothesis is a yearly fee per school (Rs 15,000 per school per year to test first), paid by state inclusive-education cells, CSR programmes and NGOs. This is a hypothesis: outreach emails to six organisations are drafted and logged in [the enquiry log](business/outreach/enquiry-log.csv) as "to send", and no customer, funder, NGO or school has agreed to anything. Details are in [docs/business](business/README.md).

### 9. Does it need the internet?

The core does not. Tracing photographed graphs, equations, the six built-in diagrams, button questions, quizzes, the aiming camera, offline reading of pages (text, expiry check, scam signs) and the phone's own voice all work with no network. Spoken questions answered by the AI, placing the parts of a photographed diagram, Describe around me in full sentences, Find something and the natural voice use an online AI, or Gemini Nano on phones that have it. Without either, the app says plainly why ("Your phone is not connected to the internet…") and falls back where it can.

### 10. What goes to the AI service?

Only while the online AI is switched on in Settings and the phone is online: Lens and diagram photos, camera frames for Describe around me and Find something, the app's own facts and the question for a spoken graph question, and sentences for the natural voice. For the phone assistant, the text on screen goes only after a separate consent switch is turned on; it is off by default. A photo that is read as a graph never leaves the phone, and the app does not save photos.

## For teachers

### 11. What do I have to do in class?

Photograph the graph with the phone the student will use: tap "Photograph a graph or diagram" and the camera tells you how to aim ("Left", "Closer", "Hold still") and takes the photo itself. You can also share a photo to Sparsh from WhatsApp or the gallery, or type the equation in Practice. If you want the student to hear axis numbers from a photo, tap "Teacher", pass the short sight check and confirm the values. There is no sharing between two phones yet.

### 12. Do I need an account or any extra equipment?

No account and no sign-in. No embosser or special paper. Earbuds help, because the left to right sound cue is clearer in them. The phone needs Android 12 or later. For Hindi speech without internet, the phone needs a Hindi voice in its text to speech settings; for Hindi speech recognition, the Hindi language pack.

### 13. What kinds of graph will it handle?

From a photo: one curve on two axes, drawn with a marker or pen, or printed; one height for each horizontal position. Typed or spoken equations: up to three at once, any equation that is straight in y (`y = x^2 - 4`, `x + y = 5`, `2y - x = 4`, `x = 3`), including sin, cos, tan, sqrt, log and powers.

### 14. What will it not handle?

From a photo: two or more curves (the photo opens as a diagram instead, where lines vibrate and labels are read), bar and pie charts, scatter plots and closed shapes. A photo taken at an angle is not straightened, only a turned page is. If the app cannot read the photo it says why and asks for another; it does not guess.

### 15. Will it read out the numbers on my axes?

From a photo, only when you have confirmed them. The phone reads the numbers near the axes and shows its proposal on the photo; you check four values (two along x, two along y), correct them if needed, and confirm. Until then the student hears relative positions and can still trace the full shape. From an equation, numbers are exact and spoken at once.

### 16. How can I help it get a good result?

A dark marker on plain white paper, both axes drawn as long straight lines, one continuous curve, a few clear tick numbers, the whole graph in the frame and photographed square-on. Glossy whiteboards are often refused. This advice comes from computer-made test photos; real photos have not been scored yet.

### 17. Can it be used in exams?

The project makes no claim about exam accommodation or curriculum compliance. It is meant for learning during lessons and self-study.

## For students

### 18. How do I feel the graph?

Put one finger on the screen and move it slowly. When your finger is near the line the phone vibrates, strongest when you are right on it.

### 19. What do the sounds mean?

A tone plays while your finger is down. Higher pitch means the line is higher at that spot. The tone moves from your left ear to your right ear as your finger moves left to right. A peak gives two pulses and a high blip, a dip three pulses and a low blip, an x axis crossing one long buzz, and leaving the graph one short vibration. Where two lines meet you feel two pulses and hear the point, for example "The lines meet here: 3, 2".

### 20. Do I need to see the screen at all?

No. At first launch choose "I am blind or have low vision": every button then says its name on the first tap and works on the second, each screen says where you are, and you are asked whether you use TalkBack. If you do, Sparsh steps aside and TalkBack reads everything. Press volume-up twice to hear the last sentence again; hold volume-down to stop speaking. TalkBack across the whole app has not been tried on a phone yet.

### 21. What if I cannot find the line or the peak?

Press "Guide me": one word at a time (up, down, left, right) leads your finger to the start of the line. If you lose the line while tracing, you hear which way to move. "Way to the peak" says which way the highest point is from your finger. "Play sound" plays the whole graph as a three second sweep.

### 22. Can I ask questions, and in which language?

Yes, by voice ("Ask a question") or with buttons, in Hindi or English. Buttons: describe the graph, highest point, lowest point, crosses the x axis, how many peaks, where am I, up or down here, value at your finger, way to the peak. By voice, an online AI understands the question and answers only from facts the app worked out; without it, phrase rules answer the common questions. The Hindi sentences have not been checked by a native speaker yet.

### 23. Can I practise?

Yes. "Quiz me" (in "More questions") asks how many peaks there are (tap the number or say it), then asks you to find the highest and the lowest point. "My turn to draw" lets you draw the curve from memory and hear a score. Results go to the progress report in Settings.

## For developers

### 24. What is the stack?

Kotlin 2.2 with Jetpack Compose, `minSdk` 31, `targetSdk` 37. CameraX 1.7, OpenCV 4.14.0, ML Kit text recognition 16.0.1 (Latin and Devanagari), image labelling 17.0.9, object detection 17.0.2 and GenAI Prompt 1.0.0 (Gemini Nano), Android speech recognition and text to speech, `AudioTrack` in low-latency mode and `VibrationEffect`. Online: any OpenAI-compatible service set in `local.properties`. The code map is the [prototype architecture](15-prototype-architecture.md).

### 25. Why classical computer vision for the curve, and not a model?

Trust and speed. The curve path is deterministic: threshold, find the axes, erase axis and ruled lines, chain ink pieces, take one height per column, smooth and resample. No generative model touches the shape, so it cannot be invented ([ADR 0001](adr/0001-deterministic-curve-extraction.md), [ADR 0012](adr/0012-row-and-column-line-eraser.md)).

### 26. What does the AI do, and what is it kept away from?

It understands spoken questions and picks one of the app's own answers or explains in simple words from the app's facts; it reads Lens and diagram photos; it describes the camera view and finds objects; it speaks sentences in the natural voice. It never draws or changes a curve and never reads axis numbers. Before anything it says is used: graph answers may use only allowed actions and numbers that are in the app's facts ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)); the phone assistant may not press pay, send money, PIN or delete; the expiry rule on the phone overrules any AI reading of a date; and the natural voice is played only while its transcript matches the sentence ([ADR 0014](adr/0014-natural-voice-checked-against-its-script.md)).

### 27. How does a touch become vibration and sound?

On each touch event the trace engine converts the finger position to plot coordinates, finds the distance to the nearest point on the curve in millimetres on the glass, and looks up the curve height at the finger's horizontal position. Distance sets one of four vibration bands (within 2.5, 5, 8 and 12 mm), curve height sets the tone frequency over two octaves from 220 Hz, and horizontal position sets the stereo pan. Touch-to-sound delay has not been measured; the audio burst is 4 ms on the test phone.

### 28. How does tracing work when TalkBack is on?

With TalkBack's touch exploration on, a finger on the trace surface arrives as hover events, and the view treats them as tracing. Sparsh's own voice guide turns itself off while TalkBack runs. This has not been tried on a phone yet.

### 29. What happens on phones with weaker hardware?

If the vibration motor has no amplitude control, the app falls back to pulse-rate coding. A phone without Gemini Nano uses the cloud model or the app's rules. A phone without a camera uses the phone's camera app. Without internet, every feature either works offline or says why it cannot. None of these paths has been measured on a weak phone.

### 30. What is still undecided?

How a graph moves between two phones without a network, the final gesture map under TalkBack, whether the extraction starting values suit real photos, and whether a second automatic axis reader is worth adding.
