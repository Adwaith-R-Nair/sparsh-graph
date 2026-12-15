# Frequently asked questions

*Status: draft v0.1. A plan that will be updated during the build.*

Sparsh Graph is at the idea stage. There is no code yet, so every answer below describes what is planned. Where something has not been built, tested or measured, the answer says so. For detail, see the [problem statement](01-problem-statement.md), the [PRD](02-prd.md), the [high-level design](03-high-level-design.md), the [low-level design](04-low-level-design.md), the [interaction design](10-interaction-design.md), the [demo and pitch script](11-demo-and-pitch-script.md) and the [glossary](13-glossary.md).

## For evaluators and judges

### 1. What is Sparsh Graph, in one sentence?

A planned Android app that turns a photo of a hand-drawn, single-curve graph into something a blind student can trace on the phone screen by vibration, pitch and stereo sound, fully offline.

### 2. What problem does it address?

Graphs are drawn live on the board in maths and science lessons. A blind student cannot explore one at the moment it is taught, because tactile graphics need special equipment and preparation ahead of the lesson. In practice the graph is often skipped for that student.

### 3. Why not have an AI describe the graph aloud?

A description hands over the answer. Finding the peak, the crossing or the steepest part is the skill the lesson teaches and the exam tests. Tracing lets the student find those things with their own finger. The app also keeps spoken questions, so it offers both. Whether tracing does better than description for real users is planned to be measured; it has not been shown yet.

### 4. Is this a new idea?

Not entirely. Exploring graphs by touch and sound is an existing area of accessibility research, and the project builds on it. The intended contribution is the capture step: a live classroom drawing becomes explorable on an ordinary phone within seconds, offline, with spoken questions in an Indian language.

### 5. What exists today?

Design documents and an idea deck. No app has been built, nothing has been measured and no blind user has tried it. The build is planned to start in the prototype round.

### 6. What is the 20 second figure?

A design target for the time from taking the photo to being able to trace. It is not a measurement. Tracing is planned to unlock as soon as the curve is ready, while the reading of axis numbers continues in the background.

### 7. How will you know whether it works?

By measuring five things: photo-to-touch time, curve extraction success on at least 30 messy hand-drawn graphs, how often the two number readers agree and how often they are wrong when they agree, how blind testers do on find-the-peak and find-the-crossing tasks with tracing compared with a spoken description, and energy and temperature on the device.

### 8. Who would pay for it?

The plan is that the student app stays free. Textbook publishers and ed-tech companies that need accessible graphs would pay for a per-title conversion service, and blind schools would be reached through CSR and inclusive-education programmes. This model has not been tested with any customer.

## For teachers

### 9. What do I have to do in class?

Draw the graph as usual, photograph it with the phone, and hand the phone to the student or share the graph to the student's phone. The app speaks framing guidance while you aim the camera. How the hand-off between two phones will work without a network is still an open design item.

### 10. Do I need internet, an account or any extra equipment?

No. The plan needs only the phone. Nothing is uploaded, there is no sign-in, and no embosser or special paper is involved. Earbuds for the student are helpful, because the left to right sound cue is clearer in them.

### 11. What kinds of graph will it handle?

Single-curve line graphs on two axes: marker on a whiteboard, chalk on a blackboard, pen on paper, or print. The curve must be a function of x, so one height for each horizontal position.

### 12. What will it not handle?

Graphs with two or more curves, bar charts, pie charts, scatter plots, geometry diagrams, maps, closed shapes and vertical line segments. If the app cannot find one clear curve it says so and asks for another photo. It does not guess.

### 13. Will it read out the numbers on my axes?

Only when it is sure. Two separate readers on the phone must agree on the tick values, or you can confirm the values it shows you with one tap. Otherwise the student hears relative positions, such as "about a third of the way across", and can still trace the full shape.

### 14. How can I help it get a good result?

Draw both axes as long straight lines, use a thick marker with good contrast, draw one continuous curve, write a few tick numbers clearly, and avoid glare on the board when photographing. These are sensible guesses from the design. Real guidance will come from testing on messy drawings.

### 15. Can it be used in exams?

The project makes no claim about exam accommodation or curriculum compliance. It is meant for learning during lessons and self-study, and it does not replace tactile graphics for formal assessment.

## For students

### 16. How do I feel the graph?

Put one finger on the screen and move it slowly. When your finger is near the line the phone vibrates, and the vibration is strongest when you are right on the line. Follow the strong vibration to follow the line.

### 17. What do the sounds mean?

A tone plays while your finger is down. Higher pitch means the line is higher at that spot. The tone moves from your left ear to your right ear as your finger moves from left to right across the graph. A soft click means you crossed an axis, and a short separate pattern means you reached a peak or a lowest point.

### 18. Do I need to see the screen at all?

No. The goal is that everything from opening the app to tracing works with TalkBack on and the screen hidden. This has not been tested yet.

### 19. What if I cannot find the line or the peak?

Use Guide me. The phone gives pulses that get faster as you get closer and tells you which way to move, then plays a clear pattern when you arrive. You can also play the whole graph as a three second sweep to hear its shape before you touch it.

### 20. Can I ask questions, and in which language?

Yes, by holding the Talk control and speaking, in Hindi or English. The planned questions include where the peak is, where the lowest point is, where the line crosses an axis, whether the line is rising at a place, how many peaks there are, and what the graph looks like overall. If the app cannot answer from the graph, it says so.

### 21. Do I need my own phone?

That is not decided. One open question is whether students may use a phone in lessons, or whether the teacher's phone is passed to the student.

## For developers

### 22. What is the planned stack?

Android in Kotlin, OpenCV for the vision pipeline, a Gemma vision-language model on LiteRT and ML Kit text recognition for axis numbers, sherpa-onnx with AI4Bharat IndicConformer models for offline speech recognition, Android text to speech, and the Android haptics and low-latency audio APIs.

### 23. Why classical computer vision for the curve, and not a model?

Trust and speed. The curve path is deterministic: threshold, find the axes, keep the widest connected component, thin it to one pixel, take one height per column, smooth and resample. No generative model touches the shape, so it cannot be invented, and the step is cheap enough to target under 2 seconds.

### 24. What does the language model do, and what is it kept away from?

It reads tick labels and axis titles, and it may rephrase a templated answer. It does not extract the curve and it does not do arithmetic. Answers are computed by deterministic resolvers over the graph model, and a rephrased answer is checked to contain the same numerals as the template.

### 25. How does a touch become vibration and sound?

On each touch event the trace engine converts the finger position to normalised plot coordinates, finds the distance to the nearest point on the curve, and looks up the curve height at the finger's horizontal position. Distance sets the vibration amplitude, curve height sets the tone frequency on a logarithmic map of about 220 to 880 Hz, and horizontal position sets an equal-power stereo pan. The target for touch to output is under 50 ms.

### 26. How does tracing work when TalkBack is on?

TalkBack's touch exploration would normally intercept finger movement. The plan is a custom tracing view that handles finger input directly, with all buttons outside it and fully labelled. The exact mechanism, and which multi-finger gestures remain available, must be verified on real devices. It is listed as an open question in the interaction design.

### 27. What happens on phones with weaker hardware?

If the vibration motor has no amplitude control, the app falls back to pulse-rate coding: faster pulses nearer the line. If the NPU path is unavailable, inference falls back to GPU or CPU. If a model fails to load or memory runs out, tick reading is skipped and tracing still works on a relative scale. None of these paths has been measured.

### 28. What is still undecided?

Among other things: the best continuous-haptic technique per device, linear or logarithmic pitch mapping and the comfortable range, whether a small text model is enough for phrasing answers, how a graph moves between two phones without a network, and the final gesture map under TalkBack.
