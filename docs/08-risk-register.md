# Risk register

*Status: draft v0.1. A plan that will be updated during the build.*

## 1. Purpose and how to read this

This register lists what could stop Sparsh Graph from working, from being useful to blind students, or from being shown well at the finale. It extends the short risk table in the [PRD](02-prd.md) and draws on the open items in the [high-level design](03-high-level-design.md) and [low-level design](04-low-level-design.md).

Nothing has been built or tested yet. Likelihood and impact are the team's estimates before the build, not measurements. They will be revised at the end of each prototype day and at each finale checkpoint.

**Scales**

| Rating | Likelihood | Impact |
|---|---|---|
| High | We expect to meet this unless we act | Breaks the core flow, misleads a student, or loses the demo |
| Medium | Could go either way | Weakens a feature or costs about a day of the prototype round |
| Low | Unlikely, but possible | An inconvenience with a known workaround |

**Categories:** technical, user, demo, business, schedule.

**Owner roles:** vision lead (vision and models), trace lead (trace engine, haptics and audio), app lead (app, accessibility, user sessions and pitch). The roles are described in the [roadmap](09-roadmap.md).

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
| R31 | Publishers and ed-tech companies do not pay for a per-title conversion service | Business | Medium | Medium | Treat the business model as a hypothesis. Hold conversations after the Cup before building the tool. Keep the student app independent of revenue | No publisher contact shows interest in early conversations | App lead |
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
