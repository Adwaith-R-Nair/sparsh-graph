# ADR 0016: Sparsh's voice guide on every screen

## Status

Accepted on 20 December 2026. In the code (`ui/VoiceGuide.kt`, `ui/WelcomeScreen.kt`, `ui/HomeScreen.kt`). Tried on a OnePlus CPH2447 with TalkBack off; not yet tried with TalkBack on.

## Context

Tap to hear (first tap names a button, second uses it) existed only on the trace screen. A blind user who chose "I cannot see" at first launch met a home screen where a tap acted at once with no voice. An app cannot switch TalkBack on or off; only the user can. A sighted helper who picks up the phone in two-tap mode was also found to be confused.

## Decision

- First launch asks who will use the phone. "I am blind or have low vision" turns the voice guide on and asks whether the user uses TalkBack ("Yes" opens the accessibility settings). "I can see the screen" turns it off.
- With the guide on, every button in the app names itself on the first tap, shows a yellow ring, and acts on a second tap within 5 seconds. Each screen says where you are as it opens.
- The guide steps aside whenever TalkBack's touch exploration is on.
- A "Voice guide" switch at the top of the home screen acts on one tap in both modes; when TalkBack is on, that place says how to turn TalkBack off.

## Alternatives considered

- **Require TalkBack.** Many first-time users do not have it set up, and an app cannot turn it on.
- **Tap to hear only on the trace screen.** Leaves every other screen unusable without sight.

## Consequences

- Sighted users get one-tap buttons; blind users get the same rule everywhere.
- The guide's own switch is one tap, so a blind user could turn it off by accident; it says so aloud, and the home screen announces itself again.
