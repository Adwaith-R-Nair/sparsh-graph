# ADR 0002: Normalised coordinates with a separate scale

## Status

Proposed. The 0.1.0 prototype follows this decision. Curve points are stored in 0 to 1 plot coordinates with y up (`Pt` in `core/curve/CurveMath.kt`, used by `core/scene/Scene.kt`), and the scale is a separate `AxisCal` on each axis that can be attached later without touching the curve. Three details differ from the text below. The status is one value for the whole graph (`SceneState`: `VERIFIED`, `SHAPE_ONLY`, `RETAKE`), not one per axis. The scale stores the axis values at the two edges of the plot and who confirmed them, with no label and no unit. And when no axes are found, the plot rectangle is the bounding box of the curve, and the teacher's numbers screen can still be opened for that graph. Whether confirmation should be blocked in that case is an open item. See [ADR 0008](0008-numbers-only-after-teacher-confirmation.md) and the [prototype architecture](../15-prototype-architecture.md).

## Context

Two different things are recovered from a photo: the shape of the curve and the numbers on the axes. They come from different parts of the pipeline and fail in different ways.

The shape comes from deterministic vision and is planned to be ready in about 2 seconds (target). The numbers come from tick reading by two readers, which has a target of under 12 seconds and may fail altogether on hand-drawn labels. Many classroom sketches have no tick labels at all.

If the curve were stored in data units, such as metres against seconds, the app could not show anything until the scale was read, and a misread scale would corrupt the stored curve itself.

## Decision

The curve will be stored as ordered points in normalised plot coordinates: x and y each run from 0 to 1 across the plot rectangle, with y pointing up.

The numeric scale will be stored separately, one `AxisScale` per axis, holding:

- a status: `VERIFIED`, `TEACHER_CONFIRMED` or `RELATIVE_ONLY`;
- the values at normalised 0 and normalised 1 (`min` and `max`), which may be absent;
- an optional label and unit.

The positions of the axes inside the plot rectangle (`xAxisYN`, `yAxisXN`) will be stored alongside, so that crossings can be found without any numeric scale.

Conversion from normalised position to a data value will happen only at the point of speaking a number, and only when the status allows it.

## Alternatives considered

- **Store the curve in data units.** Simple for question answering, but tracing would have to wait for tick reading, and a graph with unreadable labels could not be used at all.
- **Store the curve in image pixels.** Avoids one conversion, but ties the model to one photo resolution and one screen size, and makes saved graphs harder to reuse on another device.
- **Store both data units and normalised points.** Two copies of the same curve can drift apart. One source of truth is easier to test.
- **Assume a default scale when none is read.** For example, treating the plot as 0 to 10. This would present invented numbers as fact, which goal G4 rules out.

## Consequences

- Tracing can begin as soon as the curve is ready, while numbers are still being verified. This is what makes the 20 second target plausible.
- A graph with no readable numbers is still fully traceable, and questions are answered in relative terms such as "about two thirds of the way across".
- The trace engine, the feature finder and the guide mode never need to know the scale. They work on 0 to 1 values only.
- A scale can be attached, corrected or confirmed later without touching the stored curve.
- A linear scale is assumed by the `min` and `max` form. Logarithmic or broken axes cannot be represented. That is accepted for the current scope and noted as a limit.
- The normalisation depends on the detected plot rectangle. If axis detection fails and the app falls back to the bounding box of all ink, the 0 to 1 range describes the drawing and not the axes, and both scales must be `RELATIVE_ONLY`.
- Every piece of code that speaks a number must check the status first. This rule needs a unit test so it cannot be skipped by accident.
