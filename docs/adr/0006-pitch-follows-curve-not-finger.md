# ADR 0006: Pitch follows the curve, not the finger

## Status

Proposed. The 0.1.0 prototype follows this decision: pitch is taken from the curve's height at the finger's x position (`core/trace/TraceMapper.kt`), and the unit test `TraceMapperTest.pitchFollowsTheCurveHeightNotTheFinger` checks it. Two details differ from the text below. Vibration comes in four bands by distance in millimetres, not as a smooth strength. And there are no guide pulses: a finger that has lost the line gets one spoken word ("up", "down", "left" or "right"). In draw-back mode the rule is reversed on purpose: pitch follows the finger's own height, so the tone does not give the answer away. None of this has been felt on a phone yet.

## Context

The trace engine has three output channels: vibration strength, tone pitch and stereo pan. The student has one finger on a flat glass screen with no raised line to follow. The design has to decide what each channel means.

Finding a thin line on glass by vibration alone is slow, because a single vibration motor shakes the whole phone and gives no direction. If pitch only carried information while the finger was on the line, a student who had lost the line would have vibration silence and no other clue.

There is also a teaching aim. The student should be able to grasp the overall shape quickly, then locate features precisely with the finger.

## Decision

The channels will be assigned as follows.

| Channel | Encodes | Planned mapping |
|---|---|---|
| Pitch | The curve's height at the finger's x position | Logarithmic, about 220 to 880 Hz, from the normalised curve height |
| Vibration | Distance from the finger to the line | Strongest on the line, falling to zero at a capture radius of about 0.06 in normalised units |
| Stereo pan | The finger's left to right position | Equal-power pan from full left to full right |
| Tone gain | A small boost when on the line | Base level plus a boost tied to the vibration value |

Pitch does not depend on the finger's own height. Sliding left to right anywhere on the screen plays the shape of the curve. Vibration then tells the student when the finger is on the line.

Where the curve has a gap, the tone mutes. The "Play" overview reuses the same mapping by sweeping x from 0 to 1 without a finger.

## Alternatives considered

- **Pitch follows the finger's own height.** The student would hear where the finger is, not where the curve is, and would have to hunt for the line by vibration alone.
- **Pitch encodes distance to the line.** A homing signal, but it duplicates what vibration already says and removes the audible shape.
- **Sound only when the finger is on the line.** Close to a physical tactile graphic, but unforgiving on glass.
- **Vibration only, no tone.** Works without earbuds or speaker noise, but one motor gives coarse information.
- **Speech readout of coordinates while tracing.** Precise but slow, and it interrupts the continuous feel of the curve.

## Consequences

- The shape is audible from the first swipe, even before the student finds the line.
- Two channels carry two different facts, so each stays simple to explain: pitch is height, vibration is closeness.
- Moving the finger straight up or down does not change the pitch. Some students may expect it to. The first-use instructions must say this plainly, and user sessions should check whether it confuses people.
- A student could follow the pitch without ever touching the line, which gives the shape but not the spatial skill. The gain boost and the guide pulses are meant to reward being on the line. Whether they do is something to observe.
- The mapping assumes one y for each x. It cannot represent closed shapes, vertical segments or two curves.
- The pitch range, the choice of a logarithmic map, the capture radius and the vibration curve are starting values. The PRD lists the best pitch mapping as an open question.
- Stereo pan needs stereo output. On a single speaker, or with one earbud, the pan cue is lost and the design must still be usable.
- Tone in a quiet classroom may need earbuds. Whether that is acceptable in class is an open question in the PRD.
