# ADR 0012: A row and column eraser removes axes and ruled lines

## Status

Accepted. The decision is in the 0.1.0 prototype build. It has been tested on drawn test photos on a laptop only. It has not been run on a real photo or on a phone.

This record changes one step of the method in [ADR 0001](0001-deterministic-curve-extraction.md). The decision of 0001 stays: classical computer vision extracts the curve, and no generative model touches the shape.

## Context

Before the curve can be found, everything that is not the curve has to be removed from the ink: the two axes, the rulings of a notebook page, the grid of graph paper.

The planned step was mask subtraction. Find the long straight lines, draw them as a mask, and subtract the mask from the ink. The build log records that ruled paper failed with this step. The reason is that a curve crosses these lines. Subtracting a line also removes the piece of curve that lies on it, so one curve becomes many short pieces, one cut for every ruling it crosses.

## Decision

Lines are removed with a row and column eraser (`app/src/main/java/app/sparsh/graph/core/extract/LineEraser.kt`). The comment at the top of that file describes the idea:

- A long straight line marks the rows it runs along.
- In those rows, ink that is only about as thick as the line itself is the line, and is erased.
- Ink that is clearly thicker there is something crossing the line, and stays.

The limit for "about as thick as the line" comes from the photo itself. The eraser measures how thick the ink is at every place where it lies on the line, sorts those thicknesses, takes the value three quarters of the way up the list, and adds a small slack. The pipeline runs the eraser along rows first and then along columns (`app/src/main/java/app/sparsh/graph/vision/pipeline/CurvePipeline.kt`).

The eraser works on plain arrays, not on OpenCV types, so it has unit tests that run without OpenCV (`app/src/test/java/app/sparsh/graph/core/extract/LineEraserTest.kt`).

## Alternatives considered

- **Mask subtraction, then join the pieces.** The planned step, with the chaining step asked to bridge every cut. Set aside because on ruled paper the number of cuts was too large to join safely, and a wrong join invents shape.
- **Inpaint the removed line.** Fills the cut with a guess of what was under it. Set aside because a guess about the curve is what ADR 0001 forbids.
- **Ask the teacher to use plain paper only.** No code. Set aside because notebooks in Indian classrooms are mostly ruled, and graph paper is the normal paper for graphs.

## Consequences

- On the drawn test set, graphs on ruled paper, on graph paper and with thin pen on ruled paper are read. The 21 laptop tests pass, with a mean curve error of 0.0014 to 0.0032 of the plot height against a limit of 0.03 (build log, 19 December 2026). These are computer-made drawings. They show that the code runs and the geometry is right. They do not show that it works on real paper, real light or a real phone camera.
- A stretch of curve that runs flat along a row can look like a line to the eraser. The build log lists "a flat stretch of curve longer than a quarter of the width" as a known limit to try on a phone.
- A curve drawn with a pen as thin as the rulings is harder to tell from the rulings. The test set has thin-pen cases that pass. Real pens have not been tried.
- The eraser assumes lines run along rows and columns, so the photo is turned upright first. Only rotation between 0.5 and 15 degrees is corrected. A photo taken at an angle is not corrected for perspective, and lines that are not straight in the image will not be erased cleanly.
- The slack is a starting value (`lineSlack` in `app/src/main/java/app/sparsh/graph/core/extract/ExtractParams.kt`). The three-quarters point is fixed in the code. Neither has been tuned on real photos.
