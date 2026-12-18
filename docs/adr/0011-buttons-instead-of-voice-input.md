# ADR 0011: Buttons instead of voice input in the prototype

## Status

Accepted. The decision is in the 0.1.0 prototype build. It has not been checked on a phone.

This record narrows [ADR 0004](0004-deterministic-question-answering.md) for the prototype. The core of 0004 stays: fixed rules compute every answer.

## Context

The design planned spoken questions: the student holds a control, asks "where is the peak?" in Hindi or English, and offline speech recognition turns the words into one of a fixed list of intents.

Offline Hindi speech recognition is a large unknown: model size, accuracy in a noisy classroom, accuracy on mixed Hindi and English, and delay. A question that is misheard gives a wrong answer to a student who cannot see the screen. The prototype needed a way to ask that cannot be misheard.

## Decision

In the prototype the student asks by pressing a button. There is no microphone use and no speech recognition in the app.

- The trace screen has a panel of buttons on the right (`app/src/main/java/app/sparsh/graph/ui/TraceScreen.kt`). Each button has an English label and a Hindi label. The panel does not scroll, and "Stop" is always in the same corner. The questions are on two pages, reached with a "More questions" button.
- A student who cannot see the buttons, and has no screen reader running, needs to know what a button is before using it. So the first tap on a button only speaks its name, and a second tap on the same button within 4 seconds uses it. "Stop" acts on the first tap. When TalkBack's touch exploration is on, the app leaves this to TalkBack, which already speaks on touch and acts on a double tap. A sighted presenter can switch the first tap off on the home screen.
- Each question button maps to one value of the `Intent` enum (`app/src/main/java/app/sparsh/graph/core/qa/Intent.kt`). `Resolvers.answer` computes the answer from the scene. Answers are spoken with the phone's text to speech, in Hindi when an offline Hindi voice is installed and in English otherwise.
- The manifest does not declare the `RECORD_AUDIO` permission.

Two pieces of the voice path exist in the code and are not connected to anything the user can reach: a keyword matcher from Hindi words to intents (`core/qa/IntentMatcher.kt`, used only by unit tests) and an empty voice input interface (`SpeechIn` and `NoSpeechIn` in `speech/Speech.kt`).

## Alternatives considered

- **Offline speech recognition now.** The original plan. Set aside for the prototype for the reasons above.
- **Gestures (double tap, two-finger tap) for questions.** No button hunting. Set aside because gestures collide with TalkBack and with tracing, and they are hard to discover.
- **Android's built-in speech recogniser.** On many phones it needs a network, which would break [ADR 0005](0005-offline-only-no-cloud.md).

## Consequences

- A button press cannot be misheard, and the question list is visible to a teacher.
- A blind student has to find the right button without sight. Tap once to hear, tap again to use, is the prototype's answer. It has not been tried by a blind person, and it has not been tried with TalkBack on a phone. It is not known how a student moves between the trace surface and the button panel in practice, or whether two pages of buttons can be learned by position. This is the main open usability question of the prototype.
- Every question costs two taps for a student who does not use a screen reader.
- The trace surface is smaller, because the button panel takes 284 dp of the screen width, plus a 12 dp gap that keeps a finger leaving the graph from landing on a button.
- Free-form questions cannot be asked. Only the listed questions exist.
- Voice input stays a planned feature. If it is added, the buttons stay as the path that always works.
