# Architecture decision records

This folder records the design decisions that shape Sparsh Graph, one decision per file. Each record explains the situation, the choice, the options that were set aside and what follows from the choice. Records 0001 to 0007 were written before any code existed. They describe the planned design and keep the status Proposed, because none of them has been confirmed by building and testing on a phone. Records 0008 to 0012 were written during the prototype build in December 2026. Each one records a decision that is in the 0.1.0 code, so its status is Accepted. Nothing has been run on a phone yet, and each of those records says so.

For what the prototype contains, see the [prototype architecture](../15-prototype-architecture.md).

## Index

| ADR | Title | Status | Short form |
|---|---|---|---|
| [0001](0001-deterministic-curve-extraction.md) | Deterministic curve extraction | Proposed | Classical computer vision extracts the curve. No generative model touches the shape. |
| [0002](0002-normalised-coordinates-with-separate-scale.md) | Normalised coordinates with a separate scale | Proposed | The curve is stored in 0 to 1 plot coordinates. The numeric scale is attached separately, with a status. |
| [0003](0003-two-reader-agreement-for-numbers.md) | Two-reader agreement for numbers | Proposed, not built. Amended by 0008 | Numbers are spoken only when the vision-language model and OCR agree, or a sighted person confirms. |
| [0004](0004-deterministic-question-answering.md) | Deterministic question answering | Proposed | Resolvers compute every answer. The language model only classifies intent when rules fail, and phrases answers. |
| [0005](0005-offline-only-no-cloud.md) | Offline only, no cloud | Proposed | Every component runs on the phone. Nothing leaves the device. |
| [0006](0006-pitch-follows-curve-not-finger.md) | Pitch follows the curve, not the finger | Proposed | Pitch gives the curve's height at the finger's x position. Vibration gives distance to the line. |
| [0007](0007-load-models-on-demand.md) | Load models on demand | Proposed | Models are loaded for conversion and then released. A CPU and GPU fallback is always available. |
| [0008](0008-numbers-only-after-teacher-confirmation.md) | Numbers are spoken only after a teacher confirms them | Accepted | Text recognition only proposes axis values. A teacher confirms both axes before any axis value is spoken. Amends 0003. |
| [0009](0009-no-internet-permission-in-the-apk.md) | The APK holds no INTERNET permission | Accepted | Superseded by 0013. The manifest removed the permission that a library asks for. |
| [0010](0010-system-camera-app-for-capture.md) | The phone's own camera app takes the photo | Accepted | No in-app camera and no CAMERA permission. Photos come from the camera app, the gallery or bundled test drawings. |
| [0011](0011-buttons-instead-of-voice-input.md) | Buttons instead of voice input in the prototype | Accepted | Questions are asked with on-screen buttons that speak their name on the first tap. There is no speech recognition and no microphone use. |
| [0013](0013-voice-questions-with-a-checked-cloud-ai.md) | Voice questions, answered by a cloud AI that the app checks | Accepted | "Ask a question" listens; a cloud AI picks one of the app's actions or explains from the app's own facts; the app refuses unknown actions and invented numbers; offline phrases are the fallback. Supersedes 0009 and 0011. |
| [0012](0012-row-and-column-line-eraser.md) | A row and column eraser removes axes and ruled lines | Accepted | Lines are erased only where the ink is as thin as the line, so the curve is not cut where it crosses them. Replaces the planned mask subtraction. |

## How these relate to the other documents

The [high-level design](../03-high-level-design.md) lists the key decisions in one table. The records here give the reasoning behind each row. Where a record and the design documents disagree, treat it as a defect and fix both in the same change.

## How to add a record

1. Copy the section layout of an existing record: Title, Status, Context, Decision, Alternatives considered, Consequences.
2. Name the file with the next four-digit number and a short lower-case title joined by hyphens, for example `0008-short-title.md`.
3. Set the status to Proposed. Change it to Accepted once the team has agreed and the decision is reflected in the build. A record written for a decision that is already in the build starts as Accepted, and says what has and has not been tested.
4. Do not rewrite an accepted record to reverse it. Write a new record, and mark the old one as Superseded with a link to the new one. When a new record changes only part of an old one, say "amended by" in the old record's status and link both ways.
5. Add a row to the index table above.
6. Keep each record short, about one screen. State targets as targets and open questions as open questions.

## Status values

| Status | Meaning |
|---|---|
| Proposed | Written down as the plan. Not yet confirmed by building and testing. |
| Accepted | Agreed by the team and reflected in the build. |
| Superseded | Replaced by a later record, which is linked from the old one. |
| Rejected | Considered and not adopted. Kept for the reasoning. |
