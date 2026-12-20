# ADR 0013: Voice questions, answered by a cloud AI that the app checks

## Status

Accepted on 19 December 2026. This record supersedes [ADR 0009](0009-no-internet-permission-in-the-apk.md) and [ADR 0011](0011-buttons-instead-of-voice-input.md), and relaxes [ADR 0005](0005-offline-only-no-cloud.md) for this one feature. It is in the code and unit tested on a laptop. On 19 and 20 December 2026 it was tried on a OnePlus CPH2447: questions in English and Hindi, a follow-up ("and the lowest?") and an off-topic question that was declined. Since then the AI order is Gemini Nano on the phone where available, then the cloud, then the phrase rules (`ai/Brains.kt`), and a question with no network fails at once with a spoken reason.

## Context

Users, students and older people with low vision alike, expect to ask a question aloud and hear an answer. The buttons answer twelve fixed questions. They cannot answer "why does it go down here?" or a follow-up such as "and the lowest?". The competition also scores the use of AI and of the phone. An AI model running on the phone would make the APK about 0.5 to 1 GB larger and would take a large share of the memory on mid-range phones, which the team judged too heavy for its users.

## Decision

- **"Ask a question"** is a large button on the trace screen (in the middle of the top row of buttons). It listens through the phone's own speech recogniser, in Hindi or English. The microphone permission is asked for only on the first press.
- **The cloud AI chooses or explains, and never computes.** The app sends the question and a short list of facts that its own rules worked out: the description, the highest and lowest points, crossings, the place under the finger. These facts already obey the number gate of [ADR 0008](0008-numbers-only-after-teacher-confirmation.md). The AI answers with one of the app's action names, or with a short explanation. The app's rules then produce the words for an action, exactly as a button press would.
- **The app checks every reply** (`core/ai/Agent.kt`). It refuses an action the app does not have, an explanation that is empty or too long, and any number that is not written in the facts. A refused reply, no reply within 10 seconds, no network or the AI switched off all fall back to fixed Hindi and English phrases on the phone (`core/ai/PhraseRouter.kt`).
- **Any OpenAI-compatible service** can be used, set in `local.properties` and never committed. Only the question and the facts are sent: never the photo, never a name.
- **The user can switch it off** on the home screen. Off means nothing is sent.
- **Every step is logged** in the step log, with which part answered: `agent:cloud <model>` or `agent:rules`.

## Alternatives considered

- **A model on the phone (Gemma on LiteRT).** Works offline, but costs 0.5 to 1 GB of download and a large share of memory. It is kept as a later optional download pack.
- **Fixed phrases only.** Small and offline, but it cannot explain or answer follow-ups.
- **Letting the AI speak numbers it reads from the photo.** Refused: a blind user cannot catch an invented number.

## Consequences

- The APK now holds INTERNET and RECORD_AUDIO. The text reader's ACCESS_NETWORK_STATE stays removed.
- A key built into the APK can be extracted from it, so the key must have a spending limit.
- Without the network the voice still works, with fewer questions understood and no explanations.
- Speech recognition on some phones needs the network or a downloaded language pack. Every question keeps a button.
