# Diagram gallery

*Status: draft v0.3. Diagrams 1 to 11 describe the planned design and are unchanged. The table under "In the prototype" and diagram 12 describe the code; they were updated on 20 December 2026 for the round two app and checked against it.*

All diagrams are written in Mermaid so they can be edited as text and reviewed in pull requests. The two illustrations in [`assets/`](assets/) are hand-written SVG.

| # | Diagram | Shows |
|---|---|---|
| 1 | [User journey](#1-user-journey) | The lesson from the student's point of view, before and after |
| 2 | [System context](#2-system-context) | Who uses the phone and what leaves it (nothing) |
| 3 | [Component architecture](#3-component-architecture) | The modules and how data moves between them |
| 4 | [Conversion pipeline](#4-conversion-pipeline) | Photo to graph model, with every failure branch |
| 5 | [Capture to trace sequence](#5-capture-to-trace-sequence) | Timing and parallelism from photo to first touch |
| 6 | [Scale verification](#6-scale-verification) | When numbers may be spoken |
| 7 | [Trace loop](#7-trace-loop) | What happens on every finger movement |
| 8 | [Question answering sequence](#8-question-answering-sequence) | Voice question to spoken answer |
| 9 | [App states](#9-app-states) | Screens and transitions |
| 10 | [Data model](#10-data-model) | The graph model classes |
| 11 | [Threads and model lifecycle](#11-threads-and-model-lifecycle) | What runs where, and when models are in memory |
| 12 | [Extraction pipeline as built](#12-extraction-pipeline-as-built) | Photo to scene as built, with every refusal |

## In the prototype

Diagrams 1 to 11 show the wider design. The prototype is a first step towards it and differs in the ways listed here. Four diagrams of the prototype as built are in the [prototype architecture](15-prototype-architecture.md), next to the text that explains them, and one more is diagram 12 below.

| Diagram of the prototype | Where |
|---|---|
| Packages and their dependencies | [Prototype architecture, section 2](15-prototype-architecture.md#2-packages-and-what-each-owns) |
| Photo to scene to trace to speech, as a sequence | [Prototype architecture, section 3](15-prototype-architecture.md#3-data-flow-photo-to-scene-to-trace-to-speech) |
| Screens and transitions | [Prototype architecture, section 6](15-prototype-architecture.md#6-screens) |
| The number gate | [Prototype architecture, section 7](15-prototype-architecture.md#7-the-number-gate) |
| Extraction pipeline with every refusal | Diagram 12 in this file |

| Planned diagram | What is different in the app today |
|---|---|
| 1 User journey | The photo is taken with Sparsh's camera, which speaks aiming words. A question can be asked aloud or with a button. A sighted teacher may confirm the axis numbers |
| 2 System context | An optional online AI service is added (question understanding, photo reading, live description, finding, natural voice), used only while the online AI is on. There is no local library |
| 3 Component architecture | Framing guidance is built (aiming words). No "scale readers and reconciler": one text recogniser proposes, a teacher confirms. Speech recognition is the phone's own. Questions go through `ai/Brains.kt` and the app's checks. No library. Guidance is spoken words |
| 4 Conversion pipeline | No warp to a rectangle: only rotation is corrected. Lines are erased, not masked. Ticks are read on request, by one reader. See diagram 12 |
| 5 Capture to trace sequence | Tick reading does not run in parallel. Photo to trace measured at 493 ms for a bundled test drawing on the test phone |
| 6 Scale verification | Replaced by the number gate: there is no automatic route to spoken numbers |
| 7 Trace loop | Vibration is one of four bands by distance in millimetres. Otherwise as drawn |
| 8 Question answering sequence | Starts at a button or at the phone's speech recogniser. A language model (Gemini Nano or a cloud model) may pick one of the app's answers or explain from the app's facts; the app checks it before speaking |
| 9 App states | Sixteen screens; see [prototype architecture, section 6](15-prototype-architecture.md#6-screens) |
| 10 Data model | The class is `Scene`, with one or more curves (equations are labelled per line) and `INTERSECTION` landmarks. The state is `VERIFIED` (teacher-confirmed or from an equation), `SHAPE_ONLY` or `RETAKE` |
| 11 Threads and model lifecycle | No model is loaded for tracing. Extraction runs on a background dispatcher, the tone on its own audio thread, camera analysis on one executor per camera screen, the natural voice on its own thread |

## 1. User journey

```mermaid
journey
    title A graph lesson for a blind student
    section Today
      Teacher draws a graph on the board: 3: Teacher
      Class discusses the shape: 1: Student
      Student waits for a description or is skipped: 1: Student
    section With Sparsh Graph
      Teacher photographs the board: 4: Teacher
      Phone converts the graph offline: 4: Phone
      Student hears an overview sweep: 4: Student
      Student traces and finds the peak: 5: Student
      Student asks a question aloud: 5: Student
      Student answers the teacher's question: 5: Student, Teacher
```

## 2. System context

```mermaid
flowchart LR
    T["Teacher"] -- "photographs the graph" --> P["Phone running Sparsh Graph"]
    S["Blind student"] -- "finger on screen, spoken questions" --> P
    P -- "vibration, pitch, stereo pan, speech" --> S
    P -. "no data leaves the device" .-> C(("No cloud"))
    L[("Local library")] <--> P
```

## 3. Component architecture

```mermaid
flowchart TD
    subgraph CAP["Capture"]
        CAM["Camera capture and framing guidance"]
        IMP["Gallery import"]
    end
    subgraph CONV["Conversion pipeline, runs once per photo"]
        PRE["Preprocessor"]
        AXD["Axis detector"]
        CUR["Curve extractor"]
        SCL["Scale readers and reconciler"]
        FEA["Feature finder"]
    end
    GM[("Graph model")]
    subgraph EXP["Exploration, real time"]
        TRE["Trace engine"]
        HAP["Haptic renderer"]
        TON["Tone renderer"]
        GUI["Guide controller"]
    end
    subgraph ASK["Ask"]
        ASR["Offline speech recognition"]
        QCL["Question classifier"]
        RES["Deterministic resolvers"]
        PHR["Answer phraser"]
        TTS["Text to speech"]
    end
    LIB[("Local library")]

    CAM --> PRE
    IMP --> PRE
    PRE --> AXD --> CUR --> FEA --> GM
    AXD --> SCL --> GM
    GM --> TRE
    TRE --> HAP
    TRE --> TON
    GM --> GUI --> TRE
    ASR --> QCL --> RES --> PHR --> TTS
    GM --> RES
    GM <--> LIB
```

## 4. Conversion pipeline

```mermaid
flowchart TD
    A["Photo"] --> B["Flatten lighting, detect polarity, binarise"]
    B --> C{"Board or page outline found?"}
    C -- "yes" --> D["Warp to a rectangle"]
    C -- "no" --> E["Continue without warping"]
    D --> F{"Two axes found?"}
    E --> F
    F -- "yes" --> G["Plot area from the axes"]
    F -- "no" --> H["Plot area from the ink bounding box, relative scale only"]
    G --> I["Mask axes, text and tick marks"]
    H --> I
    I --> J{"Exactly one wide curve?"}
    J -- "no" --> K["Say so and offer a retake. Nothing is guessed."]
    J -- "yes" --> L["Skeletonise, order left to right, smooth, resample"]
    L --> M["Normalise to 0..1 plot coordinates"]
    M --> N["Find peaks, troughs and crossings"]
    N --> O[("Graph model: tracing can start")]
    G --> P["Read ticks with two independent readers"]
    P --> Q["Attach scale with a status"]
    Q --> O
```

## 5. Capture to trace sequence

```mermaid
sequenceDiagram
    actor Teacher
    actor Student
    participant UI as App UI
    participant CV as Vision pipeline
    participant SC as Scale readers
    participant TR as Trace engine

    Teacher->>UI: Take photo
    UI->>CV: Extract curve
    UI->>SC: Read axes and ticks
    Note over CV,SC: Both run in parallel
    CV-->>UI: Ordered points (target under 2 s)
    UI->>Student: "Graph ready. Sweep or trace."
    Student->>TR: Finger moves on screen
    TR-->>Student: Vibration, pitch, stereo pan
    SC-->>UI: Scale verified or relative only (target under 12 s)
    UI->>Student: "Numbers are available" or "I could not read the numbers"
```

## 6. Scale verification

```mermaid
flowchart TD
    A["OCR reader: numeric text boxes near each axis"] --> C{"At least two ticks and a good linear fit?"}
    B["Vision-language model: ordered tick values as JSON"] --> D{"Same count and same values as OCR?"}
    C -- "no" --> R["RELATIVE_ONLY"]
    C -- "yes" --> D
    D -- "yes" --> V["VERIFIED: numbers may be spoken"]
    D -- "no" --> S{"Sighted person available to confirm?"}
    S -- "yes, confirms on screen" --> T["TEACHER_CONFIRMED: numbers may be spoken"]
    S -- "no" --> R
    R --> X["Speak relative positions only"]
```

## 7. Trace loop

```mermaid
flowchart LR
    A["Touch move event"] --> B["Convert to normalised x and y"]
    B --> C["Curve height at this x"]
    B --> D["Distance to the nearest point on the curve"]
    C --> E["Pitch from curve height"]
    B --> F["Stereo pan from x"]
    D --> G["Vibration strength from distance"]
    C --> H{"Near a peak, trough or crossing?"}
    H -- "yes" --> I["Play the feature cue"]
    E --> J["Tone renderer"]
    F --> J
    G --> K["Haptic renderer"]
    I --> K
    I --> J
```

## 8. Question answering sequence

```mermaid
sequenceDiagram
    actor Student
    participant ASR as Offline speech recognition
    participant CL as Question classifier
    participant RS as Resolver
    participant GM as Graph model
    participant PH as Answer phraser
    participant SP as Speech output

    Student->>ASR: "Where is the peak?"
    ASR->>CL: Text
    CL->>RS: Intent WHERE_PEAK
    RS->>GM: Read features and scale status
    GM-->>RS: Peak position, scale status
    RS->>PH: Result (numbers if verified, else relative)
    PH->>SP: Sentence in the student's language
    SP-->>Student: Spoken answer
    Note over RS,PH: The language model never computes the answer
```

## 9. App states

```mermaid
stateDiagram-v2
    [*] --> Home
    Home --> Capturing: New graph
    Home --> Tracing: Open saved graph
    Capturing --> Converting: Photo taken
    Converting --> Tracing: Curve ready
    Converting --> RetakePrompt: No single curve found
    RetakePrompt --> Capturing: Retake
    RetakePrompt --> Home: Cancel
    Tracing --> Asking: Push to talk
    Asking --> Tracing: Answer spoken
    Tracing --> Guiding: Guide me
    Guiding --> Tracing: Arrived or cancelled
    Tracing --> Home: Save or close
```

## 10. Data model

```mermaid
classDiagram
    class GraphModel {
        +String id
        +String name
        +List~PointN~ points
        +AxisScale xAxis
        +AxisScale yAxis
        +List~Feature~ features
        +Float xAxisYN
        +Float yAxisXN
    }
    class PointN {
        +Float x
        +Float y
    }
    class AxisScale {
        +ScaleStatus status
        +Double min
        +Double max
        +String label
        +String unit
    }
    class Feature {
        +FeatureType type
        +PointN at
    }
    class ScaleStatus {
        <<enumeration>>
        VERIFIED
        TEACHER_CONFIRMED
        RELATIVE_ONLY
    }
    class FeatureType {
        <<enumeration>>
        PEAK
        TROUGH
        X_CROSSING
        Y_CROSSING
        START
        END
    }
    GraphModel "1" *-- "many" PointN
    GraphModel "1" *-- "2" AxisScale
    GraphModel "1" *-- "many" Feature
    AxisScale --> ScaleStatus
    Feature --> FeatureType
    Feature --> PointN
```

## 11. Threads and model lifecycle

```mermaid
sequenceDiagram
    participant Main as Main thread
    participant BG as Background workers
    participant INF as Inference thread
    participant AU as Audio thread

    Main->>BG: Start vision pipeline
    Main->>INF: Load models, read ticks
    BG-->>Main: Curve ready
    Main->>AU: Start tone stream
    loop Every touch event
        Main->>AU: Update pitch, pan, gain
        Main->>Main: Update vibration
    end
    INF-->>Main: Scale result
    INF->>INF: Release models
    Note over Main,AU: Tracing is a light workload once models are released
```

## 12. Extraction pipeline as built

This is `CurvePipeline.run` in `app/src/main/java/app/sparsh/graph/vision/pipeline/CurvePipeline.kt`. It has been scored on computer-made drawings on a laptop and run on the bundled test drawings on a phone; no real photo has been scored.

```mermaid
flowchart TD
    A["Photo from Sparsh's camera, the gallery, a share or a bundled test drawing"] --> B["Shrink to a long side of 1200 px and make it grey"]
    B --> C{"Brightest part still dark?"}
    C -- "yes" --> R1["Retake: the photo is too dark"]
    C -- "no" --> D["Flatten the light, invert chalk on a dark board, threshold to black and white"]
    D --> E{"Teacher tapped the axes (fix axes)?"}
    E -- "yes" --> G["Use the tapped lines as the axes"]
    E -- "no" --> F{"Page turned by 0.5 to 15 degrees?"}
    F -- "yes" --> F1["Rotate upright. Perspective is not corrected"]
    F -- "no" --> F2["Leave as it is"]
    F1 --> H["Find the axes as long straight lines"]
    F2 --> H
    G --> I["Erase axes, rulings and grid lines: rows first, then columns"]
    H --> I
    I --> J["Find the pieces of ink that are left and join them into chains"]
    J --> K{"Widest chain spans 40 percent of the width?"}
    K -- "no" --> R2["Retake: no curve wide enough"]
    K -- "yes" --> L{"Another chain nearly as wide over the same stretch?"}
    L -- "yes" --> R3["Retake: two curves"]
    L -- "no" --> M["Thin to one pixel, take one height per column, fill small gaps"]
    M --> N["Plot rectangle = box of the axes joined with the box of the curve"]
    N --> O["Resample to 512 points, smooth, find peaks, troughs and x crossings"]
    O --> P{"Scene passes the structural checks?"}
    P -- "no" --> R4["Retake: internal error"]
    P -- "yes" --> Q[("Scene, state SHAPE_ONLY: tracing can start")]
    Q -.-> T["Later, on request: a teacher confirms the axis numbers (the number gate)"]
```
