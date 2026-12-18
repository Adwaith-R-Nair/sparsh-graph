# ADR 0008: Numbers are spoken only after a teacher confirms them

## Status

Accepted. The decision is in the 0.1.0 prototype build. It has not been checked on a phone.

This record amends [ADR 0003](0003-two-reader-agreement-for-numbers.md). The aim of 0003 stays: a wrong axis number must never be spoken as fact. The way it is met in the prototype is different, and stricter.

## Context

ADR 0003 planned two automatic readers of the axis numbers: ML Kit text recognition and an on-device vision-language model. If both agreed, the app would speak numbers with no person involved. A teacher's confirmation was the second route.

During the prototype build only one reader exists. ML Kit text recognition is in the app. No vision-language model is in the app. With one reader there is nothing to agree with, so the first route of 0003 cannot be built as written.

A comment in the code that reads the numbers (`app/src/main/java/app/sparsh/graph/vision/TickReader.kt`) states the position plainly: the accuracy of ML Kit on handwritten digits is not documented, so every result is to be treated as a guess. The team has not measured it either. No real photo has been run through the app yet.

A blind student cannot check a spoken number against the picture. That has not changed.

## Decision

The app speaks an axis value only when a sighted teacher has confirmed both axes on the "Check the numbers (teacher)" screen.

- Text recognition only proposes. It reads the numbers near each axis and fits a straight line through them (`ScaleGate.fitAxis` in `app/src/main/java/app/sparsh/graph/core/gate/ScaleGate.kt`). A fit is shown as a candidate when it has at least 3 ticks with at least 3 different values, the slope has the right sign, and the error of the fit is under 0.15 of one tick step.
- A candidate fills the four fields on the teacher's screen: x at the left edge, x at the right edge, y at the bottom, y at the top. The teacher can accept them, change them, or type them from nothing.
- A proposal carries `confirmedBy = null`. Nothing reads a proposal aloud.
- When the teacher presses "Confirm these numbers", both axes are stored with `confirmedBy = Source.TEACHER`, and `ScaleGate.decide` sets the scene state to `VERIFIED`.
- Every answer goes through `Resolvers.numbersAllowed(scene)` in `app/src/main/java/app/sparsh/graph/core/qa/Resolvers.kt`, which is true only for `VERIFIED`.
- In every other case the state is `SHAPE_ONLY`. The app gives positions in everyday fractions ("about a third of the way across") and shows the reason on screen. The reasons are in `app/src/main/java/app/sparsh/graph/core/gate/GateReason.kt`.

The gate is for the whole graph, not per axis. Both axes are confirmed, or no axis value is spoken.

## Alternatives considered

- **Build the second reader now.** This is the plan in ADR 0003. Set aside for the prototype because a vision-language model on the phone is the largest unknown in the project (size, speed, memory), and the core flow had to work first.
- **Speak numbers when the single reader's fit is good.** A straight-line fit catches many misreads, but two or three wrong digits can still fit a line. With no second check and no measured error rate, this would break goal G4 in the PRD.
- **Never speak numbers in the prototype.** Safe, but it removes the answer "the highest point is at x equals 3, y equals 7", which is part of what the lesson asks for.

## Consequences

- No number is spoken in self-study, because no teacher is present. The student gets the shape and relative positions. This is a real loss compared with the plan in 0003, and it is accepted for the prototype.
- The teacher has one more step per graph when numbers are wanted. The step is optional. Tracing works without it.
- The teacher's screen is for a sighted person. It has not been checked with TalkBack.
- If the teacher types a wrong value, the app will speak wrong numbers. The app shows the plot rectangle and the ticks it read on the photo to help the teacher check, and one line that says what scale the student will hear. It refuses input that is not a number, input with a thousands separator such as "1,000", and two equal values on one axis (`parseAxisValue` in `app/src/main/java/app/sparsh/graph/ui/TeacherScreens.kt`, covered by `TeacherInputTest`). It cannot catch a plausible wrong number.
- The rule is covered by unit tests. `ResolversTest.shapeOnlyNeverSpeaksADigit` checks that no answer contains a digit when the state is `SHAPE_ONLY`. `ResolversTest.ocrProposalAloneDoesNotUnlockNumbers` checks that a proposal from text recognition does not unlock numbers. `ScaleGateTest.decideRules` checks that only two teacher-confirmed axes give `VERIFIED`. `SceneInvariantsTest.brokenScenesAreReported` checks that a `VERIFIED` scene without two teacher-confirmed axes is reported as broken.
- The two-reader route in ADR 0003 is not rejected. It can be added later as a second way to reach `VERIFIED`, once the error rate when two readers agree has been measured on real photos.
- Counts and scores are not axis values and are not gated. The app says "There are two peaks" and "Match 80 percent" in any state.
