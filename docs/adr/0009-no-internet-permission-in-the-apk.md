# ADR 0009: The APK holds no INTERNET permission

## Status

Superseded on 19 December 2026 by [ADR 0013](0013-voice-questions-with-a-checked-cloud-ai.md). Kept for the record.

Accepted. The decision is in the 0.1.0 prototype build. It has not been checked on a phone.

This record makes one line of [ADR 0005](0005-offline-only-no-cloud.md) firm. ADR 0005 said release builds would not request the network permission "if that proves feasible".

## Context

The app promises that nothing leaves the phone. A promise in a document is weak. A promise that Android enforces is strong: an app without the `INTERNET` permission cannot open a network connection at all.

The app's own code never uses the network. One library does ask for the permission. ML Kit text recognition, which reads axis numbers, brings in a usage-statistics library, and that library's manifest declares `INTERNET`. Android merges library manifests into the app's manifest, so the permission would appear in the APK without anyone adding it.

## Decision

The app's manifest removes the permission after the merge:

```xml
<uses-permission android:name="android.permission.INTERNET" tools:node="remove" />
```

The line is in `app/src/main/AndroidManifest.xml`, with a comment that explains it. The text recognition models are bundled in the APK (Latin and Devanagari), so reading needs no download.

The same rule applies to debug and release builds.

## Alternatives considered

- **Leave the permission in and promise not to use it.** Simplest, and no risk to ML Kit. Set aside because the offline claim would then rest on trust in every library, not on the operating system.
- **Use the unbundled ML Kit models from Google Play services.** Smaller APK. Set aside because the models download on first use, which needs a network.
- **Replace ML Kit with another text recogniser.** Possible later. Set aside for now because ML Kit was the fastest route to a working number proposal.

## Consequences

- Anyone can check the claim by listing the permissions of the installed app (see [testing on a phone](../16-testing-on-a-phone.md)).
- The usage-statistics upload inside ML Kit will fail on every attempt. The build log records that the library's code runs the upload inside a task that catches the exception. This was read in the library's code. It has not been seen on a phone. The first on-device check of "Teacher: numbers" is the test.
- If text reading misbehaves on a phone, deleting the one `tools:node="remove"` line is the first thing to try. The comment in the manifest says so. Doing that would end the enforced offline claim and would need a new record.
- `ACCESS_NETWORK_STATE`, which the same library family declares, was still in the manifest of 0.1.0. It is now removed too. On the emulator the library logs one caught warning and number reading still works. This has not been seen on a real phone.
- No crash reports or usage data reach the team. Problems are only known if someone reports them, with a log copied from the phone.
