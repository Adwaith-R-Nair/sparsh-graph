# ADR 0007: Load models on demand

## Status

Proposed. Not exercised by the 0.1.0 prototype. The prototype loads no vision-language model, no speech recognition model and no language model. Its only models are the two small ML Kit text recognisers (Latin and Devanagari), which are created when the teacher opens the numbers screen and closed after each read (`vision/TickReader.kt`). This decision matters again when a larger model is added.

## Context

The app uses several models: a vision-language model for tick reading, a speech recognition model for questions, and possibly a small language model for intent classification and phrasing. Each takes a large share of a phone's memory when loaded.

The two phases of use are very different. Conversion is a short burst of heavy work, once per photo. Tracing can last many minutes and needs only touch handling, simple arithmetic, a tone generator and the vibration motor. It also needs a steady response, with a target of under 50 ms from touch to output.

Holding models in memory during tracing would add memory pressure and heat for no benefit, and could cause the system to slow the phone or stop the app.

The finale runs on a phone the team will first handle at the event. Its neural processing unit may need a toolchain or model format that is not ready in time.

## Decision

Models will be loaded when needed and released straight after.

- The vision-language model is loaded when a conversion starts and closed when tick reading ends.
- The speech model is loaded when the student first asks a question, and released when the app leaves the asking state or under memory pressure.
- All model inference runs on one dedicated single-thread executor, so two models are never run at the same moment.
- Nothing in the trace path depends on a model being loaded.

Acceleration will be chosen at run time.

- Use the NPU or GPU path when it is available and passes a short self-check.
- A CPU path, and a GPU path where the device supports it, will exist from the first day of the prototype and stay working throughout.
- If a model fails to load or runs out of memory, tick reading is skipped and tracing continues on a relative scale.

## Alternatives considered

- **Keep all models loaded for the whole session.** Fastest for repeated captures and questions. Set aside because of memory and heat during long tracing sessions.
- **Target the NPU only.** May give the best speed on the finale phone, but the demo would depend on a toolchain the team has not yet used.
- **CPU only.** The most portable choice, but likely to miss the tick reading time target on larger models.
- **Use much smaller models so they can stay loaded.** Would simplify the lifecycle, at a likely cost in reading accuracy. Worth revisiting once real measurements exist.
- **Preload models in the background at app start.** Hides the load time but brings back the memory cost.

## Consequences

- Tracing is a light workload, which should keep the phone cool and responsive. Energy per conversion and temperature during a 10 minute session are planned measurements.
- Load time is paid on every conversion and counts against the 20 second target. If it is too long, the mitigation is that tracing already starts before tick reading finishes.
- The first spoken question in a session will be slower than later ones. A spoken cue such as "listening" should not play until the model is ready.
- Three execution paths (NPU, GPU, CPU) mean three sets of timings and possibly small differences in output. Each path needs at least a smoke test.
- The fallback order and the self-check must be simple enough to trust during a live demo.
- If the same language model serves tick reading and phrasing, it may need to load twice in one session. Whether a small text model is enough for phrasing is an open item in the low-level design.
- Releasing memory promptly depends on the runtime closing native resources correctly. This needs checking on a real device early in the prototype round.
