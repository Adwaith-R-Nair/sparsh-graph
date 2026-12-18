# ADR 0001: Deterministic curve extraction

## Status

Proposed. The 0.1.0 prototype follows this decision: classical computer vision with OpenCV extracts the curve, and no model touches the shape. It has been tested on computer-made drawings on a laptop only, not on real photos and not on a phone. One step of the method changed during the build: lines are removed with a row and column eraser, not by mask subtraction. See [ADR 0012](0012-row-and-column-line-eraser.md). Perspective correction is not built: only rotation is corrected.

## Context

The app turns a photo of a single-curve graph into a path that a blind student traces by touch and sound. The student cannot look at the photo to check the result. Whatever shape the app presents is, for that student, the graph.

That makes the shape the most sensitive output in the system. A curve with an extra bump, a missing dip or a smoothed-away peak would teach the wrong thing, and nobody at the phone might notice. Goal G4 in the PRD says the app must never present a wrong shape as fact, and requirement F7 says it must never guess a shape.

Generative models, including vision-language models, can produce plausible output that is not in the input. They also vary between runs and are slow and heavy on a phone. The curve path sits inside a 20 second photo-to-touch target, with a target of under 2 seconds for preprocessing, axis detection and curve extraction together.

## Decision

The curve will be extracted by classical, deterministic computer vision (OpenCV plus custom Kotlin). No generative model will draw, complete, smooth or alter the curve.

The planned steps, detailed in the low-level design, are:

1. Flatten lighting, detect polarity and binarise.
2. Detect the axes and the plot rectangle, then mask the axes and small text-like components.
3. Keep the connected component with the greatest horizontal span.
4. Skeletonise, take one y per column, interpolate short gaps and keep long gaps as gaps.
5. Smooth lightly, resample to a fixed point count and normalise.

When the input does not contain one clear curve, the extractor will return `NoSingleCurve` and the app will ask for a retake. The planned failure rules are a span below about 40 percent of the plot width, or two components of similar span.

## Alternatives considered

- **Ask a vision-language model for the curve's points.** Set aside because the output could contain points that are not in the drawing, and it would be hard to detect when that happens.
- **Train a segmentation or keypoint network for curves.** Could cope better with messy input, but needs labelled data and training time that the prototype round does not have, and its errors are harder to explain than a rule that failed.
- **Have a sighted person trace the curve on screen.** Accurate, but it costs the teacher time in the middle of a lesson and removes the student's independence in the self-study scenario. It may return later as a manual correction step.
- **Use a model to repair gaps or tidy the curve after classical extraction.** Set aside for the same reason as the first option: it lets a model change the shape.

## Consequences

- The same photo will always give the same curve, so failures can be reproduced and fixed with golden-image tests.
- The curve path is cheap enough to finish well before tick reading, which lets tracing start early on a relative scale.
- Every failure can be traced to a specific step and threshold.
- Classical vision is brittle with glare, shadows, faint chalk and broken strokes. The plan accepts a higher retake rate in return for not inventing shapes. The extraction success rate on at least 30 messy photos is a planned measurement, not a known figure.
- Thresholds such as the 40 percent span rule are starting points and will need tuning on real photos.
- Taking one y per x assumes the graph is a function of x. Closed shapes and vertical segments stay out of scope.
- Multi-curve graphs cannot be handled by this extractor as planned. They are an extension, not part of this decision.
