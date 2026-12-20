# High-level design (HLD)

*Status: draft v0.3. Sections 1 to 10 are the design plan from round one. The section "In the prototype", updated on 20 December 2026 and checked against the code, says what exists in the round two app.*

## In the prototype

A first prototype exists. The code map, with real file paths, is the [prototype architecture](15-prototype-architecture.md). This section only lines the plan below up against what was built.

**Design principles (section 1).**

| Principle | In the prototype |
|---|---|
| 1. The shape is never generated | Holds. OpenCV and plain Kotlin extract the curve. No model is involved |
| 2. Numbers are verified or not spoken | Holds, in a stricter form. There is one reader, not two, so the only route is a teacher's confirmation of both axes. See [ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md) |
| 3. Offline by construction | Relaxed: the core runs offline; an online AI (or Gemini Nano on the phone) adds spoken-question understanding, photo reading, live description, finding and a natural voice, each checked by the app. See [ADR 0005](adr/0005-offline-only-no-cloud.md), [ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md), [ADR 0014](adr/0014-natural-voice-checked-against-its-script.md) |
| 4. Heavy work is brief | Holds. Extraction runs once per photo; the camera screens analyse a few small frames a second |
| 5. Sight is optional at every step | Mostly: the camera speaks aiming words, the voice guide works on every screen, first launch asks who uses the phone. The teacher screens for confirming numbers are for a sighted person. TalkBack not yet checked on a phone |

**Components (sections 3 and 4).**

| Component | Planned technology | In the prototype |
|---|---|---|
| Camera capture | CameraX with framing guidance | Built with CameraX 1.7: spoken aiming, automatic capture ([ADR 0015](adr/0015-sparsh-camera-with-spoken-aiming.md)) |
| Gallery import | | Built: the system photo picker, "Share to Sparsh", four bundled test drawings |
| Preprocess | OpenCV: perspective, lighting, binarise | Built, without perspective correction. Lighting is flattened, chalk on a dark board is inverted, and a page turned by 0.5 to 15 degrees is rotated upright |
| Axis and plot-area detection | OpenCV | Built. A teacher can also mark the axes with three taps |
| Curve extraction | OpenCV and Kotlin | Built. Lines are removed with a row and column eraser. See [ADR 0012](adr/0012-row-and-column-line-eraser.md) |
| Tick reading | Vision-language model and ML Kit, reconciled | ML Kit text recognition only (Latin and Devanagari). It proposes values to a teacher. No vision-language model |
| Feature finder | Kotlin | Built: peaks, troughs and crossings of the x axis. Rising and falling intervals are not stored as features. They are worked out when the graph is described |
| Graph model | Kotlin data classes, JSON on disk | Built as `Scene` in `core/scene/Scene.kt`, in memory only. Nothing is written to disk |
| Trace engine | Kotlin, touch events | Built |
| Haptic renderer | Vibrator, VibrationEffect | Built: four strength bands, or four pulse rates on a motor without amplitude control |
| Audio renderer | AudioTrack or Oboe | Built with AudioTrack in low-latency mode on its own thread |
| Guide mode | Pulses | Built as spoken one-word directions, with no pulses |
| Speech recognition | sherpa-onnx with IndicConformer | The phone's own speech recogniser, Hindi or English (offline only where the phone has the language pack) |
| Question answering | Resolvers, plus a language model for phrasing | Resolvers compute every answer. A language model (Gemini Nano on the phone, else a cloud model) picks among them or explains from the app's facts, and the app checks the result ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)) |
| Text to speech | Android TextToSpeech | Android TextToSpeech with Google's Indian voices; whole sentences in a natural AI voice when online, checked against its script ([ADR 0014](adr/0014-natural-voice-checked-against-its-script.md)) |
| Local library | App-private storage | Not built |

**Data flow (section 5).** Steps 1 to 4, 6 and 7 are as planned. Step 5 is different: tick reading does not run in parallel with extraction. It runs when a teacher opens the numbers screen, and the states are `VERIFIED` (a teacher confirmed both axes, or the graph was drawn from an equation), `SHAPE_ONLY` and `RETAKE`. Step 8 is by buttons or by voice.

**Performance budget (section 7).** Measured on a OnePlus CPH2447: photo to touchable graph 493 ms for the first bundled test drawing; image labelling 235 ms; text reading 165 ms; audio burst 4 ms. The 12 second budget for tick reading by two readers no longer applies, because there is one reader and it runs only on request.

**Device mapping (section 9).** Camera, touchscreen, vibration motor, stereo audio and microphone are all used. The NPU is used only where the phone runs Gemini Nano; the test phone does not.

**Not in this plan but built:** equations and two-line solutions, diagrams, quizzes and a progress report, draw it back, Read a page, Describe around me, Find something (with ML Kit object tracking), the phone assistant and Shield, the voice guide on every screen, a diagnostics screen, a phone check screen and a log of how the AI decided.

## 1. Design principles

1. **The shape is never generated.** Curve extraction is classical, deterministic computer vision. A generative model never draws or alters the curve.
2. **Numbers are verified or not spoken.** Axis values need two independent readers to agree, or a sighted confirmation.
3. **Offline by construction.** Every component runs on the phone.
4. **Heavy work is brief.** Models run once per capture and are released. Tracing is cheap, so the phone stays cool and responsive.
5. **Sight is optional at every step.** Every screen works with a screen reader.

## 2. System context

```mermaid
flowchart LR
    T[Teacher] -- photographs graph --> P[Phone running Sparsh Graph]
    S[Blind student] -- finger on screen, voice questions --> P
    P -- vibration, pitch, stereo pan, speech --> S
    P -. nothing leaves the device .-> X((No cloud))
```

## 3. Component view

```mermaid
flowchart TD
    subgraph Capture
        CAM[Camera capture + framing guidance]
        IMP[Gallery import]
    end
    subgraph Conversion["Conversion pipeline (runs once per photo)"]
        PRE[Preprocess: perspective, lighting, binarise]
        AX[Axis and plot-area detection]
        CUR[Curve extraction to ordered points]
        TICK[Tick reading: VLM + OCR agreement]
        FEAT[Feature finder: peaks, troughs, crossings, slopes]
    end
    subgraph Model["Graph model (plain data)"]
        GM[(GraphModel)]
    end
    subgraph Explore["Exploration (real time)"]
        TR[Trace engine]
        HAP[Haptic renderer]
        AUD[Audio renderer: pitch + pan]
        GUIDE[Guide mode]
    end
    subgraph Ask
        ASR[Offline speech recognition]
        QA[Question answering over GraphModel]
        TTS[Text to speech]
    end
    STORE[(Local library)]

    CAM --> PRE
    IMP --> PRE
    PRE --> AX --> CUR --> FEAT --> GM
    AX --> TICK --> GM
    GM --> TR
    TR --> HAP
    TR --> AUD
    GM --> GUIDE --> TR
    ASR --> QA
    GM --> QA --> TTS
    GM <--> STORE
```

## 4. Component responsibilities

| Component | Responsibility | Technology (planned) |
|---|---|---|
| Camera capture | Photo capture with spoken framing guidance | CameraX |
| Preprocess | Perspective correction, illumination normalisation, binarisation | OpenCV for Android |
| Axis and plot-area detection | Find the two axes and the plotting rectangle | OpenCV (line detection, morphology) |
| Curve extraction | Isolate the curve, skeletonise, order into points, resample | OpenCV + custom Kotlin |
| Tick reading | Read tick labels and axis titles with two readers; reconcile | Gemma vision-language model on LiteRT; ML Kit text recognition |
| Feature finder | Peaks, troughs, crossings, rising and falling intervals | Kotlin, deterministic |
| Graph model | Immutable description of one graph | Kotlin data classes, JSON on disk |
| Trace engine | Map finger position to haptic and audio parameters each frame | Kotlin, touch events |
| Haptic renderer | Drive vibration amplitude | Android Vibrator / VibrationEffect |
| Audio renderer | Low-latency tone synthesis with pitch and stereo pan | AudioTrack or Oboe |
| Speech recognition | Offline Hindi and English | sherpa-onnx with AI4Bharat IndicConformer |
| Question answering | Classify the question, compute from GraphModel, phrase the answer | Deterministic resolvers + on-device language model for phrasing |
| Text to speech | Speak answers and guidance | Android TextToSpeech |
| Local library | Save and reopen graphs | App-private storage |

## 5. Data flow

1. A photo enters the conversion pipeline.
2. Preprocess produces a rectified, binarised image.
3. Axis detection defines the plot rectangle. Everything outside it is ignored for curve extraction.
4. Curve extraction produces ordered points in normalised plot coordinates (0 to 1 on both axes).
5. In parallel, tick reading tries to recover a numeric scale. Its result is attached to the model with a status: `VERIFIED`, `TEACHER_CONFIRMED` or `RELATIVE_ONLY`.
6. The feature finder annotates the model.
7. The trace engine reads the model on every touch event and drives the renderers.
8. Voice questions are resolved against the model and spoken.

## 6. Key design decisions

| Decision | Choice | Reason |
|---|---|---|
| How the curve is extracted | Classical vision, not a model | Determinism and trust; no hallucinated shape; fast and cheap |
| Coordinate system | Normalised plot coordinates, scale attached separately | Tracing works even when the scale cannot be read |
| Role of the language model | Read labels; phrase answers | Keeps the model away from geometry and arithmetic |
| Q&A arithmetic | Deterministic resolvers | Answers must be exactly consistent with what the finger feels |
| Model lifecycle | Load for conversion, then release | Keeps memory and heat low during tracing |
| Acceleration | NPU or GPU when available, CPU fallback always | The finale device's NPU toolchain may not be ready |
| Storage | Local files only | Privacy; offline |

## 7. Runtime and performance budget (targets)

| Stage | Target |
|---|---|
| Preprocess + axis + curve | under 2 s |
| Tick reading (both readers) | under 12 s |
| Feature finding | under 0.1 s |
| Total photo to touch | under 20 s, and tracing may begin on a relative scale as soon as the curve is ready |
| Touch to haptic and audio | under 50 ms |

Tracing does not have to wait for tick reading. The student can start exploring the shape while numbers are still being verified.

## 8. Privacy and safety

- No account, no network dependency, no analytics that leave the device.
- Images are stored only if the user saves a graph, in app-private storage.
- The app states uncertainty aloud ("I could not read the numbers on this graph") instead of guessing.

## 9. Device mapping (iQOO 16, as publicly reported)

| Capability | Use |
|---|---|
| Rear cameras | Capture from the board at a distance or the page up close |
| 6.85 inch display | Large tracing canvas |
| Dual-axis linear haptic motor | Finer vibration rendering |
| Stereo speakers | Pitch and pan without earbuds for demos |
| NPU / GPU | On-device model inference |

These will be checked against the actual device at the finale.

## 10. Extension points

- Multi-curve graphs: switch curves with a two-finger gesture, one timbre per curve.
- Other chart types behind the same GraphModel interface.
- A batch conversion tool that produces graph files from textbook pages, for a school's lesson library. An earlier version of this document named publishers as the paying customer for such a tool. The team's current business hypothesis is different: free for students, with a yearly fee per school paid by CSR programmes and foundations. See the [FAQ](12-faq.md).
