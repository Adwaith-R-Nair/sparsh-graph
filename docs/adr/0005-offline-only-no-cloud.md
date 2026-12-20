# ADR 0005: Offline only, no cloud

## Status

Relaxed, not withdrawn. The core still follows it: tracing, equations, built-in diagrams, button questions, quizzes, aiming and offline page reading need no network. [ADR 0013](0013-voice-questions-with-a-checked-cloud-ai.md) and [ADR 0014](0014-natural-voice-checked-against-its-script.md) add an online AI and a natural voice, used only while the user leaves the online AI on, and the app says plainly when they are not available. The text below is the original record. The 0.1.0 prototype followed this decision for everything it contained: nothing in the app used a network. The line "release builds will not request the network permission, if that proves feasible" is now firm for all builds. See [ADR 0009](0009-no-internet-permission-in-the-apk.md). Running the whole flow in airplane mode on a phone has not been done yet. The prototype has no speech recognition, no saved library and no model files, so the points below about those are still plans.

## Context

The app is meant to be used in the middle of a lesson. Many classrooms have weak or no connectivity, and a tool that works only sometimes will not be relied on by a teacher or a student.

The inputs are photos of school work and recordings of a student's voice. The users include children. Sending either off the device raises consent and data protection questions that a small team cannot answer well during a hackathon.

Cloud services also bring running costs, accounts and outages. The student app is planned to stay free, so a per-request cost works against the plan.

On-device vision-language and speech models are now reported to run on mid-range and flagship phones. Whether they run fast enough for this use is a target to be checked, not an established fact.

## Decision

Every component will run on the phone: capture, curve extraction, tick reading, speech recognition, question answering, text to speech and storage.

- No feature will require a network. The whole flow must pass in airplane mode (goal G3).
- Release builds will not request the network permission, if that proves feasible.
- There will be no accounts, no sync and no analytics that leave the device.
- Images are kept only when the user saves a graph, in app-private storage.
- Metrics during development will be collected on the device and exported by hand.

## Alternatives considered

- **Cloud vision-language model for axis reading.** Probably more accurate on hand-written labels and needs no model on the phone. Set aside because of connectivity, privacy and cost.
- **Hybrid: on-device by default, cloud when a network is present.** Gives better results for some users. Set aside because it creates two behaviours to test and explain, and still sends student images off the device in one of them.
- **Cloud speech recognition only.** Hindi recognition may be stronger in the cloud. Set aside because a student's voice is personal data and the feature would fail when the network does.
- **A school-local server.** Keeps data inside the school, but needs hardware and someone to maintain it, which removes the "nothing beyond a phone" property.

## Consequences

- The app works the same way everywhere, and the privacy statement is short: nothing leaves the phone.
- The live demo can run in airplane mode, which makes the offline claim checkable by anyone watching.
- Model quality is limited to what fits on a phone. Tick reading and Hindi recognition may be weaker than cloud options. The two-reader rule and the relative scale are the planned safeguards.
- Model files are large. How they reach the phone without the app using a network at first run (bundled in the install, or copied in during setup) is an open item.
- Memory and heat become design constraints. [ADR 0007](0007-load-models-on-demand.md) addresses them.
- No remote crash reports or usage data. Problems in the field will only be known if someone reports them.
- Sharing a graph from a teacher's phone to a student's phone needs a local transfer method. This is an open item in the low-level design.
- Any paid service around the app may need parts that run elsewhere. The team's current business hypothesis is a yearly fee per school, paid by CSR programmes and foundations (see the [FAQ](../12-faq.md)). If that ever needs a server, it would be a separate product decision with its own record. The student app itself stays offline.
