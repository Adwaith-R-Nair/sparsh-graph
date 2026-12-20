# Risk register

*Status: draft v0.3. The register in section 2 was written before the build. Section 1a, first written for 0.1.0, was updated on 20 December 2026 for the round two app.*

## 1. Purpose and how to read this

This register lists what could stop Sparsh Graph from working, from being useful to blind students, or from being shown well at the finale. It extends the short risk table in the [PRD](02-prd.md) and draws on the open items in the [high-level design](03-high-level-design.md) and [low-level design](04-low-level-design.md).

When the register in section 2 was written, nothing had been built. Its ratings are estimates before the build, not measurements. The app now runs on a phone (the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md)); section 1a records what the build changed.

**Scales**

| Rating | Likelihood | Impact |
|---|---|---|
| High | We expect to meet this unless we act | Breaks the core flow, misleads a student, or loses the demo |
| Medium | Could go either way | Weakens a feature or costs about a day of the prototype round |
| Low | Unlikely, but possible | An inconvenience with a known workaround |

**Categories:** technical, user, demo, business, schedule.

**Owner roles:** vision lead (vision and models), trace lead (trace engine, haptics and audio), app lead (app, accessibility, user sessions and pitch). The roles are described in the [roadmap](09-roadmap.md).

## 1a. In the prototype

*Added on 19 December 2026, from the code and [`BUILD_LOG.md`](../BUILD_LOG.md). The ratings in section 2 are left as they were written, so the change can be seen.*

### Risks whose position has changed

| ID | What the build changed |
|---|---|
| R01 | Still the top technical risk, and now sharper. Extraction passes its tests and is scored on about 600 computer-made photos with shadows, tilt, blur, glare and clutter (results in the [build log](../BUILD_LOG.md)). It has not seen one real photo. The planned messy photo set does not exist yet |
| R02 | A teacher can now mark the axes with three taps when detection fails. Ruled paper and graph paper pass on drawn test photos |
| R03 | The two refusal rules are built and tested. One gap is known: a second curve that is clearly shorter than the first is dropped without a message. The trace screen draws the extracted curve, but not on top of the photo, so a sighted check on the phone means comparing the two by eye. The laptop tests do write overlay pictures |
| R04 | The mitigation is different and stricter. No axis value is spoken until a teacher confirms both axes ([ADR 0008](adr/0008-numbers-only-after-teacher-confirmation.md)). The remaining risk is a teacher typing or accepting a wrong value (R39) |
| R05 | Does not apply as written, because there is one reader and it never unlocks numbers. The effect the risk described is now certain by design: numbers are spoken only when a teacher is present |
| R06, R07, R08 | Changed. There is no vision-language model for axis numbers. The language model is Gemini Nano through ML Kit GenAI where the phone has it (not on the test phone), otherwise a cloud model; the app never waits on a model to trace. R41 and R42 below cover the cloud side |
| R09 | A low-latency audio stream on its own thread is built. The delay has not been measured or felt on a phone |
| R10 | The capability check and the pulse-rate fallback are built. A strength setting is not. Not felt on a phone |
| R11 | Four vibration bands, pitch, pan and a spoken rescue word are built. There are no guide pulses. Nobody has tried to follow a line with eyes closed yet |
| R13 | The custom trace view is built and takes TalkBack's hover events as tracing. Not checked on a phone |
| R14 | Applies again in a new form: speech recognition is the phone's own recogniser ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)). Hindi needs the language pack; without it the app opens the Google voice window or asks to download the pack. The buttons remain for every question |
| R15 | Answers and landmark cues come from the same list of landmarks, and unit tests cover the answers. There is no phrasing model, so the numeral check is not needed |
| R16 | No session with blind users has been held. Outreach emails to six organisations are drafted and logged as "to send" in [the enquiry log](business/outreach/enquiry-log.csv) |
| R21 | Mitigated: Sparsh's camera speaks aiming words and takes the photo itself ([ADR 0015](adr/0015-sparsh-camera-with-spoken-aiming.md)). How well the rules suit real paper and light is untested |
| R24 | The question buttons stay as the fallback for voice |
| R27 | Closed: the app runs end to end on a phone |
| R30 | Not done, as far as the repository shows. No list of component licences exists, and the repository itself has no licence yet |
| R31 | Reworded. See the row in section 2 |

### New risks found during the build

| ID | Risk | Category | Likelihood | Impact | Mitigation | Early warning sign | Owner role |
|---|---|---|---|---|---|---|---|
| R34 | The first run on a phone finds a blocker (OpenCV does not load, the tone stutters, the camera round trip fails), with little time left in the prototype round | Schedule | Medium | High | Do the first-run checks in [testing on a phone](16-testing-on-a-phone.md) before anything else. Practice shapes need no photo and no OpenCV, so the trace can be tried even if extraction fails | Diagnostics shows "OpenCV loaded: false", or the app does not open | App lead |
| R35 | The starting values, tuned only on computer-made drawings, fail on real paper, real light or a real camera | Technical | High | High | Collect at least ten real photos first. Change one value at a time and rerun the whole drawn set, never tune on one photo | The first real photos go to the retake screen, or give a curve that does not match the drawing | Vision lead |
| R36 | A blind student cannot find the right question button without sight, so asking is slow or needs a helper | User | Medium | High | Built: the first tap on a button speaks its name and the second tap uses it, "Stop" stays in one corner, and the button panel does not scroll. Untested with any user. Try it with TalkBack on and with eyes closed before any session. Voice input stays a planned feature | A team member with eyes closed cannot ask "highest point" without help | App lead |
| R37 | A photo taken at an angle gives a stretched or squeezed curve, and the app presents it without a warning, because only rotation is corrected | Technical | Medium | High | Ask for a square-on photo (the home screen says so). Try angled photos on a phone and record the result. Perspective correction stays planned | An angled photo of a known curve is read, and the peak is in the wrong place | Vision lead |
| R38 | Removing the INTERNET permission makes ML Kit text recognition fail or crash on a phone ([ADR 0009](adr/0009-no-internet-permission-in-the-apk.md)) | Technical | Low | Medium | Checked in the library's code that the failed upload is caught. Check it on the first phone. The teacher can always type the values by hand | The app closes, or nothing is proposed, when "Teacher: numbers" is opened | Vision lead |
| R39 | A teacher confirms a wrong axis value, and the app then speaks wrong numbers as confirmed | User | Medium | High | The numbers screen shows the plot box and the ticks that were read, over the photo. The fields say which edge each value belongs to | A teacher in a trial confirms values without looking at the photo | App lead |
| R40 | The phone has no offline Hindi voice, so the app speaks English, or the Hindi sentences are wrong or unnatural | User | Medium | Medium | Diagnostics shows whether a Hindi voice was found. Install one in the phone's text to speech settings. With the online AI on, the natural voice can speak Hindi. A native Hindi speaker reads every sentence before any session | Diagnostics shows "No offline Hindi voice: speaking English" | App lead |
| R41 | The online AI says something wrong or harmful: a number not in the graph, advice to take a medicine, a dangerous press in another app, or the natural voice answering a sentence instead of reading it | Technical | Medium | High | Answers are checked before use: allowed actions only, numbers only from the app's facts ([ADR 0013](adr/0013-voice-questions-with-a-checked-cloud-ai.md)); the assistant refuses pay, send money, PIN and delete; the expiry rule overrules the AI; medicine answers say a doctor or pharmacist should confirm; the natural voice is stopped if it drifts from its script ([ADR 0014](adr/0014-natural-voice-checked-against-its-script.md)) | "How the AI decided" in Settings shows refusals | App lead |
| R42 | The cloud AI is unavailable or unsafe to rely on: no network in class, a leaked or exhausted API key, photos of minors sent to a service | Technical | Medium | Medium | The core works offline and every AI feature says why when it cannot run; the key lives only in the git-ignored `local.properties` and should have a spending limit; graph photos never leave the phone; the assistant's use of the online AI is off until a user or parent agrees; the online AI can be switched off in Settings | AI requests failing in "How the AI decided" | App lead |

## 2. Register

| ID | Risk | Category | Likelihood | Impact | Mitigation | Early warning sign | Owner role |
|---|---|---|---|---|---|---|---|
| R01 | Free-hand curves vectorise badly under glare, shadow, faint chalk or broken strokes | Technical | High | High | Start collecting the messy photo set on day 1. Tune thresholds on it, not on clean samples. Spoken retake guidance. Supplied whiteboard and marker for the stage demo | Extraction fails on the first batch of real board photos while passing on clean drawings | Vision lead |
| R02 | Axis detection picks the wrong lines (board edge, ruled paper, table grid), so the plot rectangle is wrong | Technical | Medium | High | Prefer the longest horizontal and vertical pair that meet. Fall back to the bounding box of all ink with a relative scale. Say aloud when no axes were found | Plot rectangle in debug overlays does not match the drawn axes on notebook photos | Vision lead |
| R03 | The extractor keeps the wrong component (a label, an arrow, a second curve) or passes a wrong shape without triggering the retake rule | Technical | Medium | High | Span and similar-component failure rules. Golden-image tests with hand-labelled key points. Show the extracted curve over the photo for a sighted check during testing | Extracted curve in the overlay differs from the drawing but no retake prompt appears | Vision lead |
| R04 | Tick labels are misread and a wrong number is spoken | Technical | Medium | High | Two-reader agreement rule. Relative scale by default. Measure the error rate when both readers agree | Any agreed reading in the test set that is wrong | Vision lead |
| R05 | The two readers rarely agree on hand-written ticks, so numbers are almost never spoken | Technical | High | Medium | Accept the relative scale as the normal case for board graphs. One-tap sighted confirmation. Keep the pitch and demo script independent of numbers | Agreement on the first hand-written samples is rare | Vision lead |
| R06 | The vision-language model is too slow or too large on the phone to meet the tick reading target | Technical | Medium | Medium | Tracing starts before tick reading ends. Try a smaller model or lower image resolution. Skip tick reading if it fails to load | First on-device timing run is well over the 12 second target | Vision lead |
| R07 | The NPU path is not available or not stable on the finale phone | Technical | High | Medium | CPU and GPU paths from day 1, kept working throughout. Treat NPU as an improvement, not a dependency | No working NPU run within the first hours of the finale | Vision lead |
| R08 | Models do not release memory cleanly, causing slowdowns or the app being stopped during tracing | Technical | Medium | High | Single inference executor. Close models explicitly. Check memory on a real device early. Tracing must not depend on any model | Memory stays high after conversion in the first device check | Vision lead |
| R09 | Touch to haptic and audio delay is noticeable, so the line feels smeared or late | Technical | Medium | High | Low-latency audio stream. Short one-shot haptic effects refreshed per touch event. Measure delay on day 1 with a synthetic curve | The line seems to trail the finger during fast swipes | Trace lead |
| R10 | The vibration motor has no amplitude control, or its response differs a lot between phones | Technical | Medium | Medium | Check for amplitude control at start. Pulse-rate fallback. Per-device strength setting. Retune on the finale phone | Vibration feels the same near and far from the line on a test phone | Trace lead |
| R11 | One vibration motor gives coarse localisation, so users cannot stay on the line | User | High | High | Combine vibration with pitch and pan. Guide pulses. Tune the capture radius. Measure with users | Sighted testers with eyes closed cannot follow a simple line | Trace lead |
| R12 | Students expect pitch to follow the finger's height and find the mapping confusing | User | Medium | Medium | Short spoken first-use instructions. "Play" overview before tracing. Ask about it in user sessions | Testers move the finger up and down and report that nothing changes | Trace lead |
| R13 | TalkBack touch exploration conflicts with the tracing surface, or controls are hard to reach without sight | Technical | Medium | High | Custom tracing view that handles touch directly. Controls outside it, all labelled. Run the full flow with TalkBack and screen curtain from day 2 | A team member cannot go from launch to trace with the screen curtain on | App lead |
| R14 | Hindi speech recognition is unreliable in a noisy room or with mixed Hindi and English | Technical | High | Medium | Push to talk. Ask to repeat once, then offer the fixed question menu. Keyword rules that tolerate common misrecognitions | Test questions recorded in a normal room are often transcribed wrongly | App lead |
| R15 | A spoken answer disagrees with what the finger feels | Technical | Low | High | Deterministic resolvers over the same feature list the trace engine uses. Numeral check on phrasing. Unit tests on synthetic curves | Any test where the spoken peak and the haptic peak cue differ | App lead |
| R16 | Sessions with blind users cannot be arranged within the five prototype days | Schedule | High | High | Start outreach on day 1. Accept a remote or single-person session. If none happen, say so plainly and present sighted eyes-closed trials as a stand-in, not as evidence | No confirmed session date by the end of day 2 | App lead |
| R17 | Tracing does not beat spoken description for finding peaks and crossings | User | Medium | High | Measure it honestly. If it does not, present touch as a complement and lead with guided exploration | Testers finish tasks faster from a description in the first session | App lead |
| R18 | Sessions involve minors, and consent or safeguarding is handled poorly | User | Low | High | Work through an organisation that already supports the students. Informed consent from adults and guardians. No photos, names or recordings kept without permission | No clear consent process agreed before a session is booked | App lead |
| R19 | Phones are not allowed in class, or handing the teacher's phone to a student is impractical | User | Medium | Medium | Ask teachers and the partner organisation during the prototype round. Support the self-study scenario fully. Keep local transfer between phones as an open design item | Teachers in early conversations say phones are banned in lessons | App lead |
| R20 | Tone and speech are disruptive in class, or earbuds are not acceptable | User | Medium | Medium | Earbud use by default. Volume and pitch range settings. Ask in user sessions | Testers or teachers raise noise as a concern unprompted | Trace lead |
| R21 | Hall lighting, a glossy board or camera distance breaks capture during the live demo | Demo | High | High | Supplied whiteboard and marker. Rehearse in the hall as early as possible. Spoken framing guidance. A second attempt built into the demo script | First capture in the hall needs more than one retake | Vision lead |
| R22 | A judge draws something outside scope (two curves, a circle, a bar chart) | Demo | Medium | Medium | Say the scope before the judge draws. Let the retake prompt show the "never guess" rule working. Have a simple spoken request ready ("one line, left to right") | Rehearsal volunteers draw out-of-scope shapes when given no guidance | App lead |
| R23 | The blindfolded judge cannot find the peak in the time available | Demo | Medium | High | Start with the "Play" overview. Offer guide mode after a set time. Rehearse with first-time users and time them | First-time rehearsal volunteers need longer than the demo slot allows | Trace lead |
| R24 | The hall is too noisy for the tone or for voice questions | Demo | High | Medium | Mirror pitch and vibration strength on the big screen. Earbuds for the judge. Fixed question menu as a fallback for voice | Tone cannot be heard at arm's length during hall rehearsal | Trace lead |
| R25 | The phone overheats, throttles or runs low on battery during repeated demos | Demo | Low | Medium | Models released after conversion. Charger and power bank at the table. Cool-down gaps between runs | Conversion time grows across repeated rehearsal runs | Vision lead |
| R26 | Scope grows during the build (multi-curve, other chart types, extra languages) and the core flow is left unfinished | Schedule | Medium | High | Fixed scope in the PRD. Feature freeze points in the roadmap. Anything new goes to the "after the Cup" list | A day ends with new features started and a milestone not met | App lead |
| R27 | Late integration: the modules work alone but not together | Schedule | Medium | High | Agree the `GraphModel` format on day 1. End-to-end run by the end of day 2. One integrated build every day | No end-to-end run on a phone by the end of day 2 | App lead |
| R28 | A team member is unavailable, or fatigue causes errors late in the 30 hour finale | Schedule | Medium | High | Each module has a named backup. Planned rest blocks. No code changes in the last two hours except blockers | A module that only one person can build or explain | App lead |
| R29 | The finale phone differs from what was publicly reported (motor, speakers, software restrictions) | Technical | Medium | Medium | Do not hard-code device assumptions. Check capabilities at run time. Spend the first finale block on a device check | A capability check returns something unexpected in the first finale hour | Trace lead |
| R30 | Model, library or dataset licences do not allow the planned use or a later paid service | Business | Low | Medium | List every component and its licence during the prototype round. Replace anything unclear before the finale | A component with no clear licence text | Vision lead |
| R31 | Nobody pays. The current hypothesis is a yearly fee per school (Rs 15,000 per school per year as a price to test), paid by CSR programmes and foundations and not by students. No funder, NGO or school has been approached. An earlier version of this row named textbook publishers as the customer | Business | Medium | Medium | Treat the model and the price as hypotheses and label them so wherever they appear. Hold conversations with NGOs that serve schools for the blind before building anything for payment. Keep the student app free and independent of revenue | No funder or NGO contact shows interest in early conversations | App lead |
| R32 | Claims in the pitch go beyond the evidence (speed, accuracy, benefit to users) | Business | Medium | High | Every number in the pitch is labelled as a target or as a measurement with its sample size. Limits are stated up front | A slide contains a number with no source in the metrics log | App lead |
| R33 | The app is taken as a replacement for tactile graphics or as an exam accommodation | User | Low | Medium | State the non-goals in the app and the pitch. Present it as a tool for the lesson moment | Questions from teachers or judges about exam use | App lead |

## 3. The top five risks

These are the risks that would do the most damage and that we most expect to meet. They get attention first.

### R01 Curve extraction on messy drawings

The whole product depends on getting a correct curve from an ordinary photo. Classical vision is predictable but brittle. The plan is to face this on day 1 of the prototype round with real photos of boards and notebooks, and to tune against a set of at least 30 messy images. The retake rule matters as much as the success rate: a refused photo is acceptable, a wrong curve is not (see R03).

### R11 Coarse haptic localisation

A single motor shakes the whole phone and cannot point. If users cannot stay on the line, the central idea is weakened. The mitigation is built into the design: pitch carries the shape wherever the finger is, and vibration only has to confirm closeness. This must be tried with eyes closed on day 1, before any vision work is integrated.

### R16 No sessions with blind users in time

Five days is short for arranging sessions through another organisation. Without them, nothing can be said about whether the app helps the people it is for. Outreach starts on day 1 and the decision point is the end of day 2. If no session happens, the write-up will say so. Trials with sighted people who close their eyes are useful for finding bugs but will not be presented as user evidence.

### R17 Tracing may not beat description

This is the main product hypothesis and it may be false. The comparison of tracing against spoken description on find-peak and find-crossing tasks is planned so that either result is useful. If description wins on speed, touch is repositioned as a complement and guided exploration leads.

### R21 Capture fails in the demo hall

The live demo depends on one photo, taken in lighting the team cannot control, of a drawing made by someone else. Mitigations are a supplied board and marker, early rehearsal in the hall, spoken framing guidance and a script that allows a second attempt without embarrassment.

## 4. Go or no-go after the prototype round

At the end of day 5 the team reviews the evidence and decides what to take to the finale, if shortlisted. The checks use the targets in the PRD. Any pass threshold not already in the PRD will be agreed and written into this document on day 1, before results exist.

```mermaid
flowchart TD
    A["Day 5 review: evidence pack ready"] --> B{"Photo to trace works end to end in airplane mode?"}
    B -- No --> N1["No-go: stop and write up what was learned"]
    B -- Yes --> C{"Any wrong shape or wrong number presented as fact?"}
    C -- Yes --> D{"Fixable by a stricter retake or agreement rule before the finale?"}
    D -- No --> N1
    D -- Yes --> R1["Go with reduced scope: stricter rules, relative scale only"]
    C -- No --> E{"Curve extraction meets the agreed threshold on the messy photo set?"}
    E -- No --> R2["Go with reduced scope: constrain capture to whiteboard and marker"]
    E -- Yes --> F{"Sessions with blind users held?"}
    F -- No --> R3["Go, with user evidence stated as missing"]
    F -- Yes --> G{"Testers can find a peak and a crossing by touch?"}
    G -- No --> R4["Go with repositioning: lead with guide mode and the overview"]
    G -- Yes --> GO["Go: full planned finale scope"]
```

**Decision rules**

- **No-go** means the team does not present the app as working. It applies only when there is no end-to-end flow, or when the app presents wrong shapes or numbers and no rule change can stop it.
- **Go with reduced scope** keeps the core promise and removes what cannot be trusted. The pitch states the reduction.
- **Go** still carries every known limit into the pitch.
- Whether the team reaches the finale is decided by the organisers' shortlist. This flow decides only what the team would bring.

## 5. Review routine

| When | What happens |
|---|---|
| End of each prototype day | Each owner updates likelihood, impact and warning signs for their risks. New risks are added with the next free ID |
| End of prototype day 2 | Check R16 and R27 specifically, since both have a day 2 decision point |
| End of prototype day 5 | Go or no-go review using the flow above |
| Each finale checkpoint | Review the demo and schedule risks. Close risks that no longer apply, with a one-line reason |

Closed risks stay in the table, marked as closed, so the history is kept.
