# ADR 0015: Sparsh's own camera, with spoken aiming

## Status

Accepted on 19 December 2026. Supersedes [ADR 0010](0010-system-camera-app-for-capture.md). In the code (`ui/CameraScreen.kt`, `ui/LiveDescribeScreen.kt`, `core/aim/`). Used on a OnePlus CPH2447.

## Context

ADR 0010 handed the photo to the phone's camera app to keep the prototype small. A blind student cannot aim a camera app: it gives no feedback, and its shutter has to be found. Round two also added Describe around me and Find something, which need a continuous camera view.

## Decision

- The app declares the `CAMERA` permission and uses CameraX 1.7. The permission is asked the first time a camera screen opens.
- **Photograph a graph or diagram:** each frame is reduced to a small grey copy on the phone; the rules in `core/aim/AimRules.kt` find the ink and say one short word ("Left", "Closer", "Hold still"). A word is spoken only when the advice changes and holds steady for 0.7 s, and repeated at most once (`CueSpeaker`). The photo is taken by itself after about a second of good framing. "Take it now" takes it at once.
- **Describe around me and Find something** use the same camera with their own rules (`LiveNarrator`, `Finder`, `TrackLock`).
- A phone with no camera still uses the phone's camera app.

## Alternatives considered

- **Keep the camera app.** Smaller, but unusable without sight.
- **An AI model judging the framing.** Slower, and needs a network; the ink-box rule runs offline every quarter second.

## Consequences

- The APK holds the CAMERA permission.
- Aiming works offline. The aiming rules are unit tested; how well they suit real paper and light has only been tried informally.
