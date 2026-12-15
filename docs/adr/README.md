# Architecture decision records

This folder records the design decisions that shape Sparsh Graph, one decision per file. Each record explains the situation, the choice, the options that were set aside and what follows from the choice. All records describe a planned design. No code exists yet, so every record has the status Proposed.

## Index

| ADR | Title | Status | Short form |
|---|---|---|---|
| [0001](0001-deterministic-curve-extraction.md) | Deterministic curve extraction | Proposed | Classical computer vision extracts the curve. No generative model touches the shape. |
| [0002](0002-normalised-coordinates-with-separate-scale.md) | Normalised coordinates with a separate scale | Proposed | The curve is stored in 0 to 1 plot coordinates. The numeric scale is attached separately, with a status. |
| [0003](0003-two-reader-agreement-for-numbers.md) | Two-reader agreement for numbers | Proposed | Numbers are spoken only when the vision-language model and OCR agree, or a sighted person confirms. |
| [0004](0004-deterministic-question-answering.md) | Deterministic question answering | Proposed | Resolvers compute every answer. The language model only classifies intent when rules fail, and phrases answers. |
| [0005](0005-offline-only-no-cloud.md) | Offline only, no cloud | Proposed | Every component runs on the phone. Nothing leaves the device. |
| [0006](0006-pitch-follows-curve-not-finger.md) | Pitch follows the curve, not the finger | Proposed | Pitch gives the curve's height at the finger's x position. Vibration gives distance to the line. |
| [0007](0007-load-models-on-demand.md) | Load models on demand | Proposed | Models are loaded for conversion and then released. A CPU and GPU fallback is always available. |

## How these relate to the other documents

The [high-level design](../03-high-level-design.md) lists the key decisions in one table. The records here give the reasoning behind each row. Where a record and the design documents disagree, treat it as a defect and fix both in the same change.

## How to add a record

1. Copy the section layout of an existing record: Title, Status, Context, Decision, Alternatives considered, Consequences.
2. Name the file with the next four-digit number and a short lower-case title joined by hyphens, for example `0008-short-title.md`.
3. Set the status to Proposed. Change it to Accepted once the team has agreed and the decision is reflected in the build.
4. Do not rewrite an accepted record to reverse it. Write a new record, and mark the old one as Superseded with a link to the new one.
5. Add a row to the index table above.
6. Keep each record short, about one screen. State targets as targets and open questions as open questions.

## Status values

| Status | Meaning |
|---|---|
| Proposed | Written down as the plan. Not yet confirmed by building and testing. |
| Accepted | Agreed by the team and reflected in the build. |
| Superseded | Replaced by a later record, which is linked from the old one. |
| Rejected | Considered and not adopted. Kept for the reasoning. |
