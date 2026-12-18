# ADR 0003: Two-reader agreement for numbers

## Status

Proposed. Not built. Amended by [ADR 0008](0008-numbers-only-after-teacher-confirmation.md).

The 0.1.0 prototype has one reader (ML Kit text recognition) and no vision-language model, so the two-reader route below does not exist in the code. In the prototype an axis value is spoken only after a teacher confirms both axes. The state names are also different: the code has `VERIFIED` (teacher confirmed), `SHAPE_ONLY` and `RETAKE`, and decides once for the whole graph, not per axis. The text below is kept as the plan for a second, automatic route. It would need its error rate measured on real photos before it is built.

## Context

Axis numbers on a board or in a notebook are small, hand-written and often partly hidden by glare. Any single reader will sometimes get them wrong. A vision-language model can return a tidy list of tick values that looks right and is not. An OCR engine can confuse similar digits or miss a minus sign.

A blind student has no way to check a spoken number against the picture. A confident wrong value, such as "the peak is at 40" when the board says 10, is worse than no value. Goal G4 in the PRD requires that wrong numbers are never presented as fact.

The shape does not depend on the numbers (see [ADR 0002](0002-normalised-coordinates-with-separate-scale.md)), so the app can afford to be strict here without blocking tracing.

## Decision

Numeric values will be spoken only when one of two conditions holds.

1. **Two independent readers agree.** ML Kit text recognition returns numeric text boxes with pixel positions. The on-device vision-language model (Gemma on LiteRT) returns tick values in order for each axis as strict JSON. The reconciler will:
   - fit `value = a * position + b` to the OCR ticks, requiring at least two ticks and a small residual;
   - compare the model's tick list with the OCR list for the same count and the same values within tolerance;
   - set the status to `VERIFIED` only when the fit is good and the lists agree.
2. **A sighted person confirms.** When the readers disagree or find too few ticks, the candidate values are shown on screen for one-tap confirmation, which sets `TEACHER_CONFIRMED`.

In every other case the scale is `RELATIVE_ONLY`. The app says aloud that it could not read the numbers, and answers in relative terms.

Each axis is decided separately, so a graph may have one verified axis and one relative axis.

## Alternatives considered

- **Trust the vision-language model alone.** Simplest, and it also reads titles and units. Set aside because its errors are fluent and carry no warning sign.
- **Trust OCR alone with the linear fit as the only check.** The fit catches many misreads, but two wrong ticks can still fit a line. A second reader of a different kind adds an independent check.
- **Speak numbers with a spoken confidence level.** Pushes the judgement onto a student who cannot inspect the evidence.
- **Always require teacher confirmation.** Safe, but adds a step to every capture in a busy lesson and does not work in the self-study scenario.
- **Never speak numbers.** Safe and simple, but removes value that is often available on printed textbook graphs.

## Consequences

- Fewer graphs will have spoken numbers than a single reader would give. The plan accepts this.
- Two readers that agree can still both be wrong. The error rate when both agree is a planned measurement and must be reported honestly.
- Running both readers costs time and memory. Tick reading has a target of under 12 seconds and runs in parallel with curve extraction.
- The tolerance, the minimum tick count and the residual limit are tuning values that do not exist yet.
- The confirmation screen is a sighted-only step. It must be clearly optional, and the app must work fully without it.
- If the model fails to load or runs out of memory, tick reading is skipped and the scale is `RELATIVE_ONLY`. The rule degrades safely.
- Titles and units come from the model alone. Whether they need the same agreement rule is an open question.
