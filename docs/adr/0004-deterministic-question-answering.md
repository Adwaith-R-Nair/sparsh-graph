# ADR 0004: Deterministic question answering

## Status

Proposed. The 0.1.0 prototype follows the core of this decision: fixed rules in `core/qa/Resolvers.kt` compute every answer, and fixed sentence templates phrase it. The prototype goes further than the plan in one way and less far in another. There is no language model anywhere in the app, so the model fallback for intent and the model phrasing step below do not exist. And questions are asked with buttons, not by voice. See [ADR 0011](0011-buttons-instead-of-voice-input.md).

## Context

The student can ask spoken questions in Hindi or English, such as "where is the peak?" or "where does it cross zero?". The answers are about positions and values on a curve that the student is also feeling with a finger.

If the spoken answer and the traced curve disagree, the student has no means to tell which one is right, and trust in both is lost. Language models are unreliable at arithmetic and at reasoning over long lists of coordinates, and they can produce a fluent answer that does not follow from the data.

The set of useful questions about a single curve is small and well defined: peaks, troughs, crossings, the value at a position, whether the curve is rising, how many peaks there are, and an overall description.

## Decision

Every answer will be computed by deterministic resolvers: pure functions over the `GraphModel` and its features. The same feature list drives the trace cues, the guide mode and the answers, so they cannot disagree.

The language model will have two narrow jobs and no others.

1. **Intent classification, only when rules fail.** Keyword and pattern rules in Hindi and English run first. If no rule matches, the on-device language model is asked to choose exactly one intent from the fixed list. If it cannot, the app says "I cannot answer that from this graph".
2. **Phrasing.** Each intent has a template per language. The model may rephrase a template to sound natural, but the output is checked to contain the same numerals as the template. If the check fails, the template is spoken as it is.

The model never sees the question as an open task and never computes a value. With a verified scale the resolvers return numbers. Otherwise they return relative positions.

The initial intents are `WHERE_PEAK`, `WHERE_TROUGH`, `WHERE_CROSS_X`, `WHERE_CROSS_Y`, `VALUE_AT_X`, `IS_RISING_AT`, `DESCRIBE_OVERALL` and `HOW_MANY_PEAKS`.

## Alternatives considered

- **Give the photo and the question to the vision-language model.** The most flexible option. Set aside because the answer would be the model's reading of the image, not a result consistent with the traced curve.
- **Give the extracted points to a language model and let it answer.** Grounded in the right data, but the arithmetic is still done by a model.
- **Let the model call the resolvers as tools.** Workable later. For the prototype it adds latency and failure modes with little gain over a fixed intent list.
- **Rules and templates only, no language model.** The safe fallback, and the path the app takes if the model is unavailable. The model is kept only to catch phrasings the rules miss and to make answers sound less stiff.

## Consequences

- Answers are reproducible and can be unit tested against synthetic curves.
- The app can only answer questions on the intent list. Anything else gets a plain refusal, which requirement F16 asks for.
- Rule coverage in Hindi, including mixed Hindi and English speech and speech recognition errors, needs work and real examples that do not exist yet.
- The numeral check must handle numbers written as digits and as words in both languages, or it will reject good phrasings. Relative answers have no numerals, so they need a different check or must use the template unchanged.
- If templates alone prove good enough, the phrasing model can be dropped. This is listed as an open item in the low-level design.
- New chart types later will need new resolvers and intents, not a new prompt.
