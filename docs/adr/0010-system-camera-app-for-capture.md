# ADR 0010: The phone's own camera app takes the photo

## Status

Superseded by [ADR 0015](0015-sparsh-camera-with-spoken-aiming.md) on 19 December 2026. Was accepted for the 0.1.0 build. The phone's camera app is still used on a phone with no camera.

## Context

The design documents planned an in-app camera built with CameraX, with a still capture and spoken framing guidance ("move back", "hold steady"). That needs the `CAMERA` permission, a preview screen, and handling for the differences between phone cameras.

The person who takes the photo is a sighted teacher. Every phone already has a camera app the teacher knows. The prototype had to prove the path from photo to touch first.

## Decision

The app does not include a camera. A photo reaches the app in one of three ways, all on the home screen (`app/src/main/java/app/sparsh/graph/ui/HomeScreen.kt`):

1. **Take a photo.** The app asks the phone's own camera app for a picture with the standard `TakePicture` contract. The picture is written to a file in the app's cache folder through a `FileProvider` (`app/src/main/java/app/sparsh/graph/capture/PhotoLoader.kt`).
2. **Choose from gallery.** The system photo picker returns one image.
3. **Test drawings.** Four computer-made drawings are bundled in `app/src/main/assets/samples/`. The home screen labels them "computer made, not real photos".

The manifest does not declare the `CAMERA` permission. A comment in `app/src/main/AndroidManifest.xml` says this is deliberate.

## Alternatives considered

- **CameraX with framing guidance.** This is the original plan. It gives control over focus and exposure, and it is the only way to guide a blind person who takes the photo alone. Set aside for the prototype because of the build time and the extra permission.
- **Gallery only.** Even less code. Set aside because a two-app round trip (camera, then gallery) is too slow for a lesson.

## Consequences

- The app asks for no camera permission, so there is no permission prompt on first use.
- The app has no control over how the photo is taken. There is no framing guidance, no blur check before capture and no check that the whole graph is in the frame. A poor photo is caught only afterwards, by the retake screen.
- A blind student cannot be guided to take the photo alone. In the prototype, a sighted person takes the photo. Self-capture by a blind user stays a planned feature and would bring back the in-app camera.
- The app depends on the phone having a camera app that answers the standard request. If none is found, the home screen says so and points to the gallery and the test drawings.
- Photos are decoded with the long side capped at 2400 pixels. Camera photos are kept in the app's cache folder. When a new photo is taken, the app keeps the newest few files there and deletes the older ones. There is no saved library of graphs in 0.1.0.
- Whether the round trip to the camera app works on the team's phones has not been checked. It is check 6 in [testing on a phone](../16-testing-on-a-phone.md).
