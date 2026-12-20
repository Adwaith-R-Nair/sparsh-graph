# Glossary

*Status: draft v0.3, updated on 20 December 2026 for the round two app and checked against its code.*

Plain explanations of the technical and accessibility terms used across the Sparsh documents. Most entries describe the planned design; where the app differs, the entry says so. Terms from the round two code are at the end.

## A to D

| Term | Meaning |
|---|---|
| Accessibility service | An Android component, such as a screen reader, that changes how the phone is operated for people with disabilities. TalkBack is one. |
| Adaptive threshold | A way of turning a grey image into black and white that picks a different cut-off for each small region, so uneven lighting does less harm. |
| AI4Bharat | A research group that publishes open speech and language models for Indian languages. The plan uses its IndicConformer models. |
| Airplane mode | The phone setting that switches off mobile, Wi-Fi and Bluetooth radios. The demo runs in it to show that nothing depends on a network. |
| Amplitude (of vibration) | How strong a vibration is. The app plans to raise it as the finger nears the line. |
| Amplitude control | The ability of a phone's vibration motor to vibrate at different strengths, not only on or off. |
| Answer phraser | The planned component that turns a computed result into a spoken sentence, using fixed templates. In the prototype, fixed sentences do this job and no model is involved. |
| ASR (automatic speech recognition) | Software that turns spoken words into text. Here it runs on the phone, offline. |
| AudioTrack | An Android API for playing sound that the app generates itself, sample by sample. |
| Axis | One of the two reference lines of a graph: the horizontal x axis and the vertical y axis. |
| Axis crossing | A point where the curve meets an axis. An x crossing is where the curve's value is zero. |
| Binarisation | Converting an image to two values only, ink and background, so shapes can be found. |
| Bone conduction | Headphones that send sound through the cheekbones and leave the ears open, so the wearer can still hear the room. |
| CameraX | An Android library for taking photos and analysing camera frames inside an app. Used for Sparsh's camera with spoken aiming and for Describe around me and Find something ([ADR 0015](adr/0015-sparsh-camera-with-spoken-aiming.md)). |
| Capture radius | The distance from the line within which the phone starts to vibrate. The starting value is about 0.06 of the plot size. In the prototype the distance is measured in millimetres: vibration starts within 12 mm of the line. See vibration band. |
| Chirp | A very short tone that slides up or down in pitch. Guide me plans to use rising and falling chirps for "move up" and "move down". |
| Classical computer vision | Image processing built from fixed, explainable steps such as thresholds and line detection, with no trained generative model. |
| Connected component | A group of ink pixels that touch each other. The widest one is taken to be the curve. |
| CSR (corporate social responsibility) | Company funding for social causes, which is one planned route for reaching blind schools. The team's current business hypothesis is that CSR programmes and foundations pay a yearly fee per school, so the app stays free for students. No funder has been approached. |
| Cue | Any signal the app gives the student: a vibration, a tone, a click or a spoken phrase. |
| Deterministic | Always giving the same output for the same input, with no randomness and no invention. |
| Dual-axis linear haptic motor | A vibration motor that can move in two directions, which may allow finer vibration effects. Its use on the finale phone is still to be explored. |

## E to L

| Term | Meaning |
|---|---|
| Earcon | A short, non-speech sound with a fixed meaning, such as a chime for "ready". |
| Embosser | A printer that raises dots or lines on paper so they can be felt. It is the usual way to produce tactile graphics. |
| Equal-power panning | A way of moving a sound between left and right while keeping its overall loudness steady, using cosine and sine gains for the two channels. |
| Feature (of a graph) | A point of interest on the curve: a peak, a trough, an axis crossing, the start or the end. |
| Feature finder | The planned component that locates features on the extracted curve with fixed rules. |
| Free trace | The mode in which the student moves one finger freely over the graph and the cues follow. |
| Frequency | The number of vibrations per second of a sound, in hertz (Hz). Higher frequency is heard as higher pitch. |
| Gain | The loudness setting applied to a sound. |
| Gemma | A family of openly available models from Google. The plan uses a version that can read images, running on the phone. |
| Generative model | A model that produces new text or images. It can produce things that are not in its input, which is why it is kept away from the curve. |
| Golden-image test | A test that runs the pipeline on a fixed set of photos with known correct answers and compares the results. No such set of real photos exists yet. The prototype is tested on drawings made by the test code. |
| GPU (graphics processing unit) | The chip that draws graphics. It can also speed up model inference. |
| Graph model | The app's plain-data description of one graph: ordered points, axis scales and features. Called `GraphModel` in the design. In the prototype it is called `Scene`. |
| Guide me | The mode in which pulses and sounds lead the finger to a chosen feature. In the prototype it speaks one direction word at a time and leads the finger to the left end of the line. |
| Guide pulses | Separate vibration pulses whose rate rises as the finger gets closer to the target. Planned, not in the prototype. |
| Hallucination | A model stating something that is not supported by its input, such as a tick value that is not on the page. |
| Haptics | Communication through the sense of touch. On a phone this means controlled vibration. |
| Hough transform | A classical method for finding straight lines in an image. The plan uses its probabilistic variant to find the two axes. |
| Illumination normalisation | Evening out bright and dark areas of a photo, for example a shadow across a board, before further processing. |
| Inclusive school | A mainstream school where students with and without disabilities learn in the same classes. |
| IndicConformer | A family of speech recognition models for Indian languages from AI4Bharat. |
| Inference | Running a trained model to get an output. |
| Intent | The kind of question that was asked, such as "where is the peak", chosen from a fixed list. |
| Interpolation | Estimating a value between two known points, for example the curve's height between two samples. |
| Latency | The delay between an action and the response. The target from touch to vibration and sound is under 50 ms. |
| Least squares | A standard way of fitting a straight line to data points. It is used to map tick positions to tick values. |
| Linear haptic motor | A vibration motor that moves a mass back and forth in a straight line, giving quick and precise vibrations. |
| LiteRT | Google's runtime for running machine learning models on phones and small devices, formerly called TensorFlow Lite. |
| Local maximum, local minimum | A point higher, or lower, than the curve just beside it. The documents call these peaks and troughs. |
| Logarithmic pitch map | A mapping from height to frequency in which equal steps in height give equal musical steps in pitch. |
| Low vision | Sight loss that glasses cannot fully correct, where some usable vision remains. |

## M to R

| Term | Meaning |
|---|---|
| Median | The middle value of a set, used because it is less affected by a few extreme values than the average. |
| ML Kit | Google's software kit for on-device machine learning on phones. The plan uses its text recognition as the second reader of tick labels. In the prototype it is the only reader, and it only proposes values to a teacher. |
| Morphological close | An image operation that fills small gaps in shapes. It is used to bridge small breaks in a drawn line. |
| Nearby Share | An Android feature for sending files between phones that are close to each other. It is one option being considered for passing a graph from teacher to student. |
| Normalised coordinates | Positions written as fractions from 0 to 1 across and up the plot area, independent of image size or axis numbers. |
| NPU (neural processing unit) | A chip built to run machine learning models quickly while using little power. |
| Oboe | A library from Google for low-delay audio on Android. |
| OCR (optical character recognition) | Software that reads printed or written text from an image. |
| Offline | Working with no network connection. All planned features are offline. |
| On-device | Running on the phone itself, not on a remote server. |
| OpenCV | A widely used open-source library of computer vision routines. |
| Overview sweep ("play" mode) | A tone that plays the whole curve from left to right in about 3 seconds, so the student hears the overall shape first. |
| Pan | See stereo pan. |
| Peak | A local maximum: a point where the curve stops rising and starts falling. |
| Perspective correction | Straightening a photo taken at an angle so that the board or page becomes a rectangle. |
| Pitch | How high or low a tone sounds. The app plans to use it for the height of the curve. |
| Plot area (plot rectangle) | The rectangle bounded by the two axes, inside which the curve is drawn. |
| Polarity | Whether the drawing is dark on light, as on a whiteboard, or light on dark, as on a blackboard. |
| Prominence | How much a peak stands out above its surroundings. A minimum prominence stops small wobbles in a hand-drawn line from counting as peaks. |
| Pulse-rate coding | Showing closeness by how fast vibration pulses repeat. It is the fallback for motors without amplitude control. |
| Push to talk | Holding a control while speaking, so the microphone listens only during the hold. Planned, not in the prototype: questions are asked with buttons. |
| Quantisation | Reducing a value to a small set of steps. In these documents: rounding a position to an everyday fraction such as "about a third" for speech. The same word is also used for storing a model's numbers at lower precision so it runs on a phone. |
| Question classifier | The planned component that decides which intent a spoken question matches. Not in the prototype, where each button is one intent. |
| Relative scale | Describing positions as fractions of the plot ("about three quarters of the way up") when the axis numbers are not verified. |
| Resampling | Re-spacing the curve's points evenly and to a fixed count, for example 512. |
| Resolver | A plain function that computes an answer, such as the peak position, directly from the graph model. |

## S to Z

| Term | Meaning |
|---|---|
| Savitzky-Golay filter | A smoothing method that removes small jitter from a line while keeping the height of its peaks better than a simple average. |
| Scale status | A label on each axis: `VERIFIED` (two readers agree), `TEACHER_CONFIRMED` (a sighted person confirmed it) or `RELATIVE_ONLY` (no trusted numbers). This is the planned form. In the prototype there is one state for the whole graph. See scene state. |
| Screen curtain | A screen reader feature that blacks out the display while the phone keeps working. It is used here to check that sight is not needed. |
| Screen reader | Software that speaks what is on the screen and lets the user operate the phone by gesture. |
| sherpa-onnx | An open-source toolkit for running speech models offline on phones and other devices. |
| Sine wave | The simplest pure tone. The planned height tone is a sine wave, optionally with one soft harmonic. |
| Skeletonisation (thinning) | Reducing a thick drawn stroke to a line one pixel wide that runs along its centre. |
| Slot | A detail inside a question, such as the position in "what is the value at x equals 2". |
| Sonification | Turning data into non-speech sound, for example mapping a curve's height to pitch. |
| Special educator | A teacher trained to support students with disabilities. |
| Stereo pan | Placing a sound toward the left or right ear. The app plans to use it for the finger's left to right position. |
| Swell paper | Paper that rises where it is printed in black when heated, used to make tactile graphics. |
| System gesture zone | The screen edges where Android reserves swipes for Back, Home and recent apps. The tracing area is inset to avoid them. |
| Tactile graphic | A picture or graph made of raised lines and textures to be read by touch. |
| TalkBack | The screen reader built into Android. |
| Template | A fixed sentence with blanks for values, used so spoken answers stay predictable. |
| Text to speech (TTS) | Software that speaks written text aloud. |
| Tick, tick label | A small mark on an axis and the number written beside it. |
| Timbre | The character of a sound that distinguishes two notes of the same pitch, such as a flute and a violin. It is a planned way to tell two curves apart in a later version. |
| Touch exploration | The TalkBack behaviour of speaking whatever is under the finger as it moves, which would otherwise intercept tracing. |
| Trace | To follow the line with a finger, using vibration and sound as the guide. |
| Trace engine | The planned component that converts each finger position into vibration, pitch and pan values. |
| Trough | A local minimum: a point where the curve stops falling and starts rising. |
| Two-reader agreement | The rule that an axis number is spoken only if the vision-language model and the text recogniser both read the same value. Planned, not in the prototype, which has one reader and needs a teacher's confirmation. |
| VibrationEffect | The Android API for describing a vibration: its length, strength and pattern. |
| Vision-language model (VLM) | A model that takes an image and text together and answers in text. Here it only reads tick labels and axis titles. Planned, not in the prototype. |
| Waveform pattern | A predefined sequence of vibration strengths and pauses, used for event cues such as a peak. |

## Terms added with the prototype

These terms come from the code of version 0.1.0. See the [prototype architecture](15-prototype-architecture.md).

| Term | Meaning |
|---|---|
| Chaining | Joining several pieces of ink into one curve, left to right. A curve drawn in several strokes, or cut by a grid line, is several pieces. |
| Conventional Commits | A fixed way of writing commit messages, `type(scope): subject`, described in the contributing guide. |
| Deskew | Turning a photo of a slightly rotated page so the axes are level. The prototype does this for turns of 0.5 to 15 degrees. It is not perspective correction. |
| Diagnostics screen | A screen in the app that lists what the phone can do (vibration, audio, voices), how long the last extraction took and what the app did this session. Its text can be copied. |
| Draw-back | A step where the student draws the curve from memory with one finger and hears a similarity score. A prototype measure, not an assessment. |
| Fix axes | A teacher's screen for tapping three points on the photo (where the axes meet, the right end of the x axis, the top end of the y axis) when the app did not find the axes. |
| Frame | The part of a scene that says where the plot is in the photo and what the axis values are, if known. |
| Line eraser | The step that removes axes, rulings and grid lines from the ink without cutting the curve where it crosses them. |
| Number gate | The rule, and the code that enforces it, that no axis value is spoken until a teacher has confirmed both axes. |
| Practice shape | One of four curves built into the app, used to try tracing without any photo. |
| Proposal | Axis values read by text recognition and shown to a teacher. A proposal is never spoken. |
| Retake | The result when a photo cannot be read. The app says why and offers another photo. |
| Scene | The app's description of one graph: the curve, its peaks, troughs and crossings, where the plot is in the photo, and the scene state. |
| Scene state | One of `VERIFIED` (a teacher confirmed both axes, so numbers may be spoken), `SHAPE_ONLY` (the shape can be traced, positions are relative) and `RETAKE` (no curve). |
| Test drawing | A computer-made picture of a hand-drawn graph, bundled with the app or drawn by the test code. Not a real photo. |
| Vibration band | One of five steps of closeness to the line, from 0 (far) to 4 (on the line). The prototype uses bands in place of a smoothly changing strength. |
| Working image | The shrunken copy of the photo, with a long side of 1200 pixels, that the extraction runs on. |

## Terms from the round two code

| Term | Meaning |
|---|---|
| Voice guide | Sparsh's own tap to hear: the first tap on a button says its name, a second tap within 5 seconds uses it, and each screen says where you are. On for a blind user, off while TalkBack runs ([ADR 0016](adr/0016-voice-guide-on-every-screen.md)). |
| Natural voice | Whole sentences read aloud by an AI voice model (`openai/gpt-audio-mini`) when online, instead of the phone's text to speech ([ADR 0014](adr/0014-natural-voice-checked-against-its-script.md)). |
| Script check | `ScriptGuard`: the natural voice's own transcript must match the sentence before any sound plays, and while it plays. |
| Aiming words | The camera's one-word advice ("Left", "Closer", "Hold still"), from the box around the ink in a small grey copy of each frame (`AimRules`), spoken only when it changes and holds (`CueSpeaker`). |
| Live narrator | `LiveNarrator`: decides when Describe around me speaks again: the view has changed and the phone has been steady for 0.45 s, at most every 2.5 s. |
| Track lock | `TrackLock`: when finding a thing, the AI says where it is once; the phone's object tracker box at that spot is locked and followed frame by frame. |
| Fast model | The quicker, cheaper cloud model (`ai.fastModel`) used for live description, finding and understanding spoken requests. |
| Gemini Nano | Google's on-device language model, used through ML Kit GenAI and Android AICore on phones that have it. The test phone does not. |
| Meeting point | Where two typed equations cross; an `INTERSECTION` landmark with its value spoken. |
| Brains | `ai/Brains.kt`: the one place that asks an AI, in the order Gemini Nano, cloud model, then nothing (the caller uses the app's own rules). |

