# Contributing

This repository holds an Android prototype (version 0.1.0, under `app/`) and the design documents it was built from (under `docs/`). The prototype builds and passes its tests on a laptop. It has not been run on a phone yet. The record of what was built and measured is [`BUILD_LOG.md`](BUILD_LOG.md).

These notes keep the code and the documents consistent as the team builds. If you are new to the code, read the [prototype architecture](docs/15-prototype-architecture.md) first.

## Build and test

You need JDK 25 and the Android SDK with platform 37.1 and build tools 36. Put the SDK path in a file named `local.properties` at the repository root, as `sdk.dir=/path/to/Android/Sdk`, or set the `ANDROID_HOME` environment variable. Run every command from the repository root.

```
./gradlew :app:testDebugUnitTest     # unit tests, no phone needed
./gradlew :app:assembleDebug         # APK at app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The phone needs Android 12 or later.

The curve extraction can be checked on a laptop, with no phone, against computer-made drawings:

```
./gradlew -p tools/vision-check test   # result pictures in tools/vision-check/build/vision-debug
```

Before you commit a code change, run the unit tests. If you changed anything under `core/extract/`, `core/curve/`, `core/features/` or `vision/pipeline/`, run the vision check as well. For the first tests on a real phone, follow [testing on a phone](docs/16-testing-on-a-phone.md).

Install the pre-commit check once per clone. It is not installed by itself:

```
cp scripts/pre-commit .git/hooks/pre-commit && chmod +x .git/hooks/pre-commit
```

## Commits

Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/).

```
type(scope): subject
```

- **Subject:** in the imperative ("add", not "added" or "adds"), lower case, no full stop at the end, and the whole first line 72 characters or fewer.
- **Types:** `feat` (a new capability), `fix` (a bug fix), `test` (tests only), `docs` (documents only), `build` (Gradle, dependencies, the manifest's build side), `refactor` (no change in behaviour), `perf` (faster or lighter, same behaviour), `chore` (anything else that does not change the app).
- **Scopes:** `vision`, `trace`, `speech`, `ui`, `core`, `capture`, `app`, `docs`, `build`. Use the one that matches the folder you changed most. When the type and the scope would be the same word, write it once: `docs: ...` or `build: ...`.
- **Body:** add one when the reason is not obvious from the subject. Say why the change was needed, not what the diff already shows. Leave one blank line between the subject and the body.
- **One logical change per commit.** A fix and the test that proves it belong together. A fix and an unrelated tidy-up do not.

Examples:

```
feat(trace): add a spoken rescue word when the finger leaves the line
fix(vision): keep the curve whole where it crosses a ruled line
test(core): cover the number gate for a proposal without a teacher
docs: record why the apk holds no internet permission
build: add an emulator abi behind a gradle property
```

A commit that changes what the app does should also update the "Unreleased" section of [`CHANGELOG.md`](CHANGELOG.md).

## Code rules

These rules are true of the code today. Keep them true.

1. **`core/` has no `android.*` imports.** Everything under `app/src/main/java/app/sparsh/graph/core/` is plain Kotlin, so its tests run on a laptop with no phone. `scripts/pre-commit` fails a commit that breaks this. Code that needs Android goes in `vision/`, `capture/`, `trace/`, `speech/` or `ui/`.
2. **Nothing may speak an axis value unless `Scene.state` is `VERIFIED`.** Ask `Resolvers.numbersAllowed(scene)` before putting an axis value into any sentence. Only `SessionViewModel.confirmNumbers` may set a scene to `VERIFIED`, and only after a teacher has pressed "Confirm these numbers". Text recognition proposes. It never confirms. The unit test `ResolversTest.shapeOnlyNeverSpeaksADigit` runs every intent on every practice shape and fails if an answer holds a digit, so a new answer is covered as long as it goes through `Resolvers.answer`. Counts ("two peaks") and the draw-back score are not axis values and are not covered by this rule. See [ADR 0008](docs/adr/0008-numbers-only-after-teacher-confirmation.md).
3. **No allocation per finger event on the trace path.** `TraceView`, `TraceEngine.onFinger`, `TraceMapper.map` and `GuideEngine.onFinger` run on every touch event. Do not create objects, lists, strings or lambdas there. Reuse a field, as `TraceFrame` does. A pause for garbage collection is felt as a stutter in the tone and the vibration.
4. **Every Hindi sentence has an English pair.** Spoken and shown text is written as a pair, Hindi and English, in `core/qa/Phrases.kt` or next to the rule that uses it. The app speaks English when the phone has no offline Hindi voice, so a sentence without an English half would be silent or wrong there. The Hindi has not yet been checked by a native speaker. Do not mark it as checked until it has been.
5. **One place converts coordinates.** Use `FrameMath` to go between pixels and normalised plot coordinates. Do not redo the arithmetic elsewhere.
6. **Tunable numbers live in one place each.** Extraction values go in `core/extract/ExtractParams.kt`. Trace values go in `core/trace/TraceConfig.kt`. Change one value at a time and rerun the whole vision check. Never tune on one photo.
7. **The app must not gain a permission by accident.** The manifest holds `VIBRATE` and removes `INTERNET`. Adding a library can add permissions through the manifest merge. After adding a dependency, check the merged manifest. See [ADR 0009](docs/adr/0009-no-internet-permission-in-the-apk.md).

## Ground rules for documents

1. **Say what is true today.** Mark plans as plans and targets as targets. Do not state a result until it has been measured, and say how it was measured. If something has only been run on a laptop, say so.
2. **No invented numbers.** Every statistic needs a source. If a number is unknown, write "to be collected".
3. **State uncertainty plainly.** "We did not find" is better than "nobody has".
4. **One source of truth.** If a design decision changes, update the relevant ADR in `docs/adr/` first, then the documents that refer to it. For what the prototype does, the code and `BUILD_LOG.md` are the source, and the [prototype architecture](docs/15-prototype-architecture.md) is the document to update.
5. **Plain English.** Short sentences, no hype, and explain a term the first time it is used or add it to the [glossary](docs/13-glossary.md).
6. **Keep the plan and the prototype apart.** The design documents describe a wider design than the prototype. When they differ, say so in an "In the prototype" section. Do not delete the plan.
7. **Business statements are hypotheses.** No customer has been approached. Any sentence about who pays, or how much, is labelled as a hypothesis.

## Diagrams

- Use Mermaid in fenced code blocks so diagrams stay editable as text and render on GitHub.
- Put labels that contain punctuation inside double quotes, for example `A["Find peak (task 1)"]`.
- Add new diagrams to [`docs/diagrams.md`](docs/diagrams.md) and link to them from the document that needs them.
- Illustrations go in `docs/assets/` as SVG with a `<title>` and `<desc>` so they are accessible.

## Accessibility of the docs themselves

- Every image needs alt text that conveys what the image shows.
- Do not rely on colour alone to carry meaning in a diagram.
- Use real headings and tables, not bold text and spacing.

## Adding a decision record

Copy the structure of an existing file in `docs/adr/`, give it the next number, and add it to the index in `docs/adr/README.md`. A decision record states the context, the decision, the alternatives considered and the consequences. When a new record changes an older one, say so in both.

## Build log and changelog

- [`BUILD_LOG.md`](BUILD_LOG.md) is a dated diary: what was built, what was measured, what changed and what has not been checked. Add to the bottom. When you tick off an item under "Not yet checked on a phone", write the phone model and the Android version next to it.
- [`CHANGELOG.md`](CHANGELOG.md) lists what each version of the app contains, for someone who only wants to know what changed.
