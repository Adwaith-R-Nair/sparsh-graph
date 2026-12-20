# ADR 0014: A natural AI voice, checked against its script

## Status

Accepted on 20 December 2026. In the code (`speech/CloudVoice.kt`, `core/speech/ScriptGuard.kt`, `speech/Speech.kt`). Unit tested on a laptop and heard on a OnePlus CPH2447. Relaxes [ADR 0005](0005-offline-only-no-cloud.md) for speech output when the online AI is on.

## Context

Users said the phone's text to speech, even Google's offline Indian voices, sounds like a computer. A voice that sounds human makes long answers easier to follow. The team's AI service offers a voice model (`openai/gpt-audio-mini`) that reads text aloud, streamed. In testing it read English and Hindi word for word, but it sometimes treated a sentence as a request: asked to read "Can I take this tablet now?" it answered "Sure, if you're ready to take the tablet…". For a medicine that is dangerous.

## Decision

- **Whole sentences** (14 characters or more) are spoken by the natural voice when the online AI is on, the phone is online and TalkBack is off. Short cues use the phone's voice, unless the natural version is already kept on the phone.
- **The voice is checked as it speaks.** The model streams its transcript with the sound. Nothing is played until the first words of the transcript match our sentence, and playback stops if they stop matching (`ScriptGuard`).
- **Fallbacks.** If the voice drifts, fails, or no sound comes within 3.5 seconds, the phone's own voice says the sentence.
- **Kept on the phone.** A sentence heard once is stored in the app's cache and plays at once next time. The most common cues (aiming words, finder directions, home button names) are prepared in the background when the app starts.
- A switch in Settings turns the natural voice off. Four voices can be chosen.

## Alternatives considered

- **The phone's voice only.** Instant and offline, but the main complaint was that it sounds mechanical.
- **Google's network voices.** Better than the offline ones, still clearly synthetic.
- **The natural voice for everything, short cues included.** About 1.5 s before every new cue would make aiming and finding feel slow.

## Consequences

- A new sentence starts about 1.3 to 1.7 seconds later than with the phone's voice (measured). Kept sentences start at once.
- Sentences to be spoken go to the AI service while the online AI is on.
- Two voices can be heard in one session when a cue is not yet kept on the phone; preparing the common cues reduces this.
