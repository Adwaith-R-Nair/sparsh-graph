# User research and validation plan

*Status: draft v0.3. A plan. The note below was updated on 20 December 2026.*

Nothing in this document has been carried out yet, as far as the repository records. No session results exist, and every number below is either a target or a blank to be filled in. Whether outreach has started is not recorded here. The plan exists so that the first session with a blind tester is useful, safe and fair to the participant.

**In the prototype.** The app now runs on a phone: the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md). No session with blind users has been held. Before any session, the team should finish the open checks in [testing on a phone](16-testing-on-a-phone.md), especially TalkBack (check 33) and real photos (checks 17 and 18). The first launch now asks who will use the phone and turns on the voice guide for a blind user, which changes what a first session can test without a helper.

- Questions are asked with on-screen buttons, not by voice. Any task that says "ask the phone" means "press the button", and how a participant finds the button without sight is itself something to observe.
- Axis numbers are spoken only after a sighted person confirms them on the teacher's screen. Decide before the session whether the facilitator does this. Without it, every answer is relative ("about a third of the way across").
- Guidance is one spoken word at a time, not pulses.
- A sighted person takes the photo. The built-in practice shapes need no photo and are the safest material for a first session.

The build also has a draw-back step: the participant draws the curve from memory and hears a similarity score. The score is a prototype measure and must not be presented to a participant, or reported, as an assessment of the person.

## 1. Why this plan exists

The README and the PRD both rest on one unproven claim: that a blind student can find the peak, the trough and the crossing of a graph by tracing it on a phone, at least as accurately as from a spoken description, and ideally faster. The PRD lists "tracing does not beat description for users" as a risk. This plan is how the team will find out, and what the team will do if the answer is no.

It supports PRD goals G2 (students can find key features by touch) and G5 (usable without sight from launch to trace).

## 2. Research questions

| ID | Question | How it will be answered |
|---|---|---|
| RQ1 | Can blind users find a peak, a trough and an axis crossing by tracing? | Task success and position error in the tracing condition |
| RQ2 | Is tracing at least as accurate as a spoken description on the same kinds of task? | Within-subject comparison, section 6 |
| RQ3 | Is tracing faster or slower than a spoken description? | Time per task in both conditions |
| RQ4 | Which cue do users rely on: vibration, pitch, or stereo pan? Is any cue confusing or unpleasant? | Observation, debrief questions, a short pitch-only and vibration-only probe if time allows |
| RQ5 | Can a first-time user learn the mapping in a few minutes? | Training time and number of practice attempts before the first correct answer |
| RQ6 | Can the user go from app launch to tracing without sighted help, with TalkBack on? | Observed walkthrough at the end of the session |
| RQ7 | Does guide mode help, or does it take the task away from the user? | Optional guide-mode trial and debrief |
| RQ8 | Is the spoken wording (Hindi and English) clear and at a comfortable pace? | Debrief and noted misunderstandings |
| RQ9 | In a real class, who would hold the phone, and are earbuds acceptable? | Debrief with participants and with any teacher or special educator present |

RQ1 to RQ3 decide whether the core idea holds. RQ4 to RQ9 shape the design.

## 3. Who to recruit

### 3.1 First round: adults

The first sessions will be with **adult blind or low-vision testers (18 or older)**, approached through an NGO that works with blind people or through a college disability cell or equal-opportunity cell. No such organisation has been approached or has agreed yet.

Reasons for starting with adults:

- An adult can give their own informed consent. This keeps the first round simple and fast enough for a 5-day prototype round.
- College students who are blind have recently studied the same class 8 to 10 graphs, so they can tell us what was missing at school.
- Adult screen-reader users can give direct, critical feedback on TalkBack behaviour.

### 3.2 Target mix (targets, not commitments)

| Attribute | Target |
|---|---|
| Number of participants, prototype round | 5 to 8. Fewer is still useful; see section 12 on what small numbers can and cannot show |
| Vision | A mix of blind from birth or early childhood, blind later in life, and low vision |
| Screen reader use | Mostly regular TalkBack or other screen reader users; one or two newer users if available |
| Graph experience | A mix: some who used tactile graphics at school, some who never did |
| Language | Comfortable in Hindi, English, or both |
| Also invited, as observers and for a short interview | One special educator or teacher of blind students, if the partner can arrange it |

### 3.3 Minors: not in the first round

The intended end users are school students in classes 8 to 10, who are minors. The team will **not** test with minors in the first round.

- Testing with minors in India needs verifiable parental or guardian consent, in addition to the child's own agreement and the school's permission.
- Data-protection requirements for children's data are strict and have been changing. The team will confirm the current requirements with the partner organisation or school, and follow the partner's own safeguarding process, rather than rely on this document. This document is not legal advice.
- Any later session with minors would be planned separately, with the partner, with a trusted adult from the school present, and with a revised consent pack.

### 3.4 Who not to recruit

- Friends or relatives of team members as the main sample. They are useful for pilot runs only.
- Sighted people wearing a blindfold as a substitute for blind testers. Blindfolded pilots are for finding bugs in the protocol, and their results will not be reported as user results.

## 4. Outreach message template

To be sent to the partner organisation's coordinator, not directly to individuals, unless the partner asks otherwise. Send as plain text (no image-only posters, no PDF scans) so that a screen reader can read it. A Hindi version will be prepared and checked by a fluent speaker before sending.

```
Subject: Request: 30 to 40 minute feedback sessions on a graph-by-touch app for blind students

Hello,

We are a small student team taking part in a hackathon (iQOO Builders Cup,
Smart Education track). We are building an early prototype of an Android app
called Sparsh Graph. A teacher photographs a hand-drawn graph, and a blind
student explores its shape on the phone screen with one finger, using
vibration and sound.

It is an early prototype. It may not work well, and that is exactly what we
want to learn. We are not selling anything.

We would like to ask for your help in meeting adult volunteers (18 or older)
who are blind or have low vision and who would be willing to try it and tell
us honestly what works and what does not.

What a session involves:
- One person at a time, 30 to 40 minutes, at your premises or another place
  the participant chooses.
- The participant tries a few short tasks on a phone we bring, for example
  finding the highest point of a graph.
- We test the app, not the person. There are no right or wrong answers.

What we promise:
- Taking part is voluntary. The participant can stop at any time without
  giving a reason.
- We do not record names, contact details or photographs. Notes are kept
  under a participant code such as P1.
- No audio or video is recorded unless the participant separately agrees.
- [Reimbursement for travel or time: to be agreed with you.]

Could we speak for ten minutes about whether this is possible, and about any
process you would like us to follow?

Thank you for your time.

[Team name]
[Contact phone and email of the team's research lead]
```

Points to settle with the partner before any session: their own consent or safeguarding process, whether a staff member should be present, the venue, whether and how participants are compensated, and how participants prefer to be contacted.

## 5. Informed-consent checklist

Consent is given by voice, after the facilitator reads the information aloud in the participant's preferred language. A blind participant should not be asked to sign a printed form they cannot read. The facilitator ticks the checklist; the record carries the participant code only. If the partner organisation requires its own form or a witness, that takes priority.

The same information is offered in advance as plain text or audio through the partner, so that nobody hears it for the first time in the room.

- [ ] The facilitator has said who the team is and that this is a student hackathon project.
- [ ] The purpose has been explained: to learn whether exploring graphs by touch and sound works.
- [ ] The participant knows the session takes 30 to 40 minutes and what they will be asked to do.
- [ ] The participant knows the app is being tested, not them.
- [ ] The participant knows they can skip any task, take a break, or stop at any time, with no reason needed and no loss of any agreed reimbursement.
- [ ] The participant knows what is written down: task results, times, and their comments, under a code such as P1.
- [ ] The participant knows what is not collected: name, contact details, photographs, medical details.
- [ ] Audio recording: asked as a separate question. Answer recorded as yes or no. Default is no.
- [ ] Video or photographs of hands on the phone: asked as a separate question. Answer recorded as yes or no. Default is no. Faces are never filmed.
- [ ] The participant knows the phone will vibrate and play tones, and that volume and vibration strength can be turned down or off at any moment.
- [ ] The participant has been asked whether they have any condition that makes vibration or sound uncomfortable, and told they need not explain.
- [ ] The participant knows how results will be used: in summary form, in the project documents and the hackathon presentation, with no individual identified.
- [ ] The participant knows how to withdraw their data afterwards: by telling the partner coordinator their session date and time slot.
- [ ] The participant has been asked "Do you have any questions?" and the questions have been answered.
- [ ] The participant has said, in their own words or with a clear yes, that they agree to take part.
- [ ] The participant is 18 or older (asked, not documented).

## 6. The core experiment

### 6.1 What is compared

| Condition | What the participant gets |
|---|---|
| **T: Tracing** | The planned trace experience: vibration near the line, pitch for height, stereo pan for left-right position. Feature cues on. Guide mode off. Spoken questions off. |
| **D: Spoken description** | A scripted spoken description of the same kind of graph, read by the phone's text to speech at a fixed rate. The participant may replay it as often as they like. The tracing area is silent and still. |

The description script follows one fixed template for every graph, written before the sessions and not changed between participants. It states the overall shape, then the features in left-to-right order, using the same relative wording the app plans to use ("about two thirds of the way across, near the top"). The description must be a fair, good description. A weak description would make tracing look better than it is.

### 6.2 Tasks

Four tasks per graph, always in this order, each read aloud by the facilitator:

| Task | Instruction | Answer |
|---|---|---|
| K1 Find peak | "Find the highest point of the graph." | Rest a finger on the spot and say "here" |
| K2 Find trough | "Find the lowest point of the graph." | Rest a finger on the spot and say "here" |
| K3 Find crossing | "Find a place where the graph crosses the horizontal axis." | Rest a finger on the spot and say "here" |
| K4 Rising or falling | "Between the start and the first turning point, is the graph rising or falling? And after the last turning point?" | Spoken answer |

In both conditions the answer for K1 to K3 is given the same way: a finger on the same tracing area, so position error can be compared. In condition D the participant is pointing from memory of the description; in condition T they are pointing at something they can feel and hear. This asymmetry is the point of the comparison, and it is also a limitation, so K1 to K3 are additionally scored by a spoken answer ("left, middle or right third; top, middle or bottom third") in both conditions.

### 6.3 Stimuli

- Two graph sets, **A** and **B**, with two graphs each, plus one practice graph used by everyone.
- Each graph is a single curve with exactly one clear peak, one clear trough and at least one crossing of the horizontal axis.
- Sets A and B are matched: same number of turning points, similar prominence, features in different positions so that answers do not transfer.
- For this experiment the graphs are loaded as prepared GraphModel files, not photographed live. This removes the camera and vision pipeline from the comparison, so a vision failure cannot be mistaken for a tracing failure. Photo capture is tried separately at the end of the session.

### 6.4 Design

Within-subject: every participant does both conditions. Counterbalanced: the order of conditions and the pairing of condition with graph set rotate across participants, so that practice, fatigue and set difficulty do not all favour one condition.

| Order | First block | Second block | Assigned to |
|---|---|---|---|
| O1 | Tracing on set A | Description on set B | P1, P5 |
| O2 | Description on set A | Tracing on set B | P2, P6 |
| O3 | Tracing on set B | Description on set A | P3, P7 |
| O4 | Description on set B | Tracing on set A | P4, P8 |

Participants are assigned to orders in arrival sequence. With fewer than four participants the design is not balanced, and the write-up will say so.

```mermaid
flowchart TD
    R["Recruit adult participants through partner"] --> C["Consent by voice (checklist)"]
    C --> TR["Training on practice graph: both conditions"]
    TR --> AS{"Assign order by arrival sequence"}
    AS --> O1["O1: Tracing on A, then Description on B"]
    AS --> O2["O2: Description on A, then Tracing on B"]
    AS --> O3["O3: Tracing on B, then Description on A"]
    AS --> O4["O4: Description on B, then Tracing on A"]
    O1 --> TK["Each graph: K1 peak, K2 trough, K3 crossing, K4 rising or falling"]
    O2 --> TK
    O3 --> TK
    O4 --> TK
    TK --> DB["Debrief and preference"]
    DB --> AN["Analysis: paired comparison per participant"]
    AN --> DEC{"Decision rules in section 12"}
```

### 6.5 Limits of this design

- A small sample can show a direction and reveal problems. It cannot prove a general result, and the team will not claim statistical significance from it.
- Participants are adults, not the class 8 to 10 students the app is for.
- A quiet room is not a classroom.
- A few minutes of training is not weeks of use. Tracing may improve with practice more than listening does, or the reverse.

## 7. Session protocol (30 to 40 minutes)

One participant, one facilitator, one note-taker. The note-taker introduces themselves aloud at the start so the participant knows who is in the room.

| Step | Minutes | What happens |
|---|---|---|
| 1. Welcome and consent | 5 | Introductions, purpose, consent checklist |
| 2. Background questions | 3 | Screen reader use, experience with graphs and tactile graphics, preferred language |
| 3. Training | 7 | Hold the phone, find the tracing area, learn the three cues on the practice graph, hear a practice description |
| 4. Block 1 | 8 | Two graphs, four tasks each, in the first condition |
| 5. Break | 2 | Water, rest hands and ears. Longer if wanted |
| 6. Block 2 | 8 | Two graphs, four tasks each, in the second condition |
| 7. Debrief | 5 | Preference, comfort, wording, classroom fit. Optional: try guide mode, try taking a photo |
| Total | 38 | Stop at 40 even if tasks remain; a tired participant gives poor data and a poor experience |

```mermaid
flowchart LR
    W["Welcome and consent: 5 min"] --> B["Background: 3 min"]
    B --> T["Training: 7 min"]
    T --> B1["Block 1: 8 min"]
    B1 --> BR["Break: 2 min"]
    BR --> B2["Block 2: 8 min"]
    B2 --> D["Debrief: 5 min"]
    W -.->|"participant may stop at any point"| X["Stop, thank, no questions asked"]
    B1 -.-> X
    B2 -.-> X
```

### 7.1 Facilitator script

Read in the participant's preferred language. The wording can be natural, but every point must be covered.

**Welcome**

> "Thank you for coming. I am [role] and with me is [role], who will take notes. We are students building an early version of an app that lets you explore a graph on a phone by touch and sound. It is unfinished and parts of it may not work. We are testing the app, not you. If something is hard, that is the app's fault, and that is the most useful thing you can show us."

> "This takes 30 to 40 minutes. You can skip anything, take a break, or stop completely at any time. You do not need to give a reason."

Then go through the consent checklist in section 5.

**Background**

> "Do you use a screen reader on your phone? Which one, and for about how long?"
> "At school, how did you learn graphs? Did you have tactile or embossed graphs?"
> "Would you like the app to speak Hindi or English today?"

**Training**

> "I am placing the phone in your hands. The long edge is towards you. The tracing area is the large area in the middle. There is a raised sticker at the bottom left corner so you can find where it starts."

> "Move one finger slowly from left to right. The sound you hear goes higher when the graph is higher. The sound also moves from your left ear to your right ear as you move across. When your finger is on the line itself, the phone vibrates, and it is strongest right on the line."

> "Take your time. Tell me when you have found the line." (Wait. Do not guide the hand unless asked.)

> "Now you will hear a description of a different graph. You can ask to hear it again as many times as you like."

> "Is the volume comfortable? Is the vibration comfortable? We can change either now or later."

**Before each block**

> "For the next two graphs you will explore by [tracing / listening to a description]. For each graph I will ask four short questions. When you have an answer, rest your finger on the spot and say 'here'. If you are not sure, say so. You can also say 'skip'."

**Each task**

> "Find the highest point of the graph." (Start timing when the instruction finishes. Stop at "here", "skip", or 60 seconds.)
> "How sure are you, from 1, not sure at all, to 5, completely sure?"

**Debrief**

> "Which way did you prefer for finding the highest point, and why?"
> "Which signal helped you most: the vibration, the pitch, or the left-right sound? Was any of them confusing or annoying?"
> "Was anything uncomfortable for your hand or your ears?"
> "Was the speech clear? Too fast, too slow?"
> "If this worked well, would you have used it in class? Who would hold the phone? Would earbuds be acceptable?"
> "What should we change first?"

> "Thank you. That was very helpful. Is there anything you said today that you would like us not to use?"

### 7.2 Facilitator rules

- Do not touch the participant or move their hand without asking first and getting a yes.
- Do not hint. If the participant asks "is that right?", say "I will tell you at the end of the block".
- Do not explain the app's design during the tasks. Explain afterwards if asked.
- Say aloud what you are doing ("I am taking the phone to load the next graph").
- If the app crashes, apologise, restart, and mark the trial as a technical failure. It is not a participant failure.
- If the participant seems tired or frustrated, offer a break or to stop. Do not push to finish the table.

## 8. What to record

Per task trial:

| Field | How it is measured |
|---|---|
| Success | K1 to K3: finger rests within the tolerance radius of the true feature (target tolerance: 0.08 in normalised plot units, to be tuned in pilots). K4: both spoken answers correct |
| Coarse success | Spoken third-of-the-area answer matches the true feature position |
| Time | Seconds from the end of the instruction to "here". Capped at 60 s. From app touch logs where available, with a stopwatch as backup |
| Position error | Normalised distance between the finger and the true feature, from the app's touch log |
| Errors | Count of wrong "here" answers before the final one; wrong feature type (for example a trough given as the peak); facilitator help needed |
| Confidence | Self-rating, 1 to 5, asked after each task |
| Comments | What the participant says, written as close to their words as possible |
| Technical failure | Yes or no, with a note |

Per session: order code, language used, earbuds or speaker, volume and vibration settings chosen, training time, number of description replays, stated preference, debrief answers, anything that surprised the observers.

The app's touch log for a session holds finger positions and timestamps only. It is stored on the test phone under the participant code and deleted after the results table is filled in.

## 9. Results table template

Blank on purpose. To be filled in after sessions. Do not fill in from pilots with team members.

### 9.1 Per-trial sheet (one per participant)

Participant code: ____ Order: ____ Language: ____ Output: earbuds / speaker Date: ____

| Block | Condition | Graph | Task | Success (Y/N) | Coarse success (Y/N) | Time (s) | Position error | Errors | Confidence (1 to 5) | Technical failure (Y/N) | Comments |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | | | K1 peak | | | | | | | | |
| 1 | | | K2 trough | | | | | | | | |
| 1 | | | K3 crossing | | | | | | | | |
| 1 | | | K4 rising or falling | | | n/a | n/a | | | | |
| 1 | | | K1 peak | | | | | | | | |
| 1 | | | K2 trough | | | | | | | | |
| 1 | | | K3 crossing | | | | | | | | |
| 1 | | | K4 rising or falling | | | n/a | n/a | | | | |
| 2 | | | K1 peak | | | | | | | | |
| 2 | | | K2 trough | | | | | | | | |
| 2 | | | K3 crossing | | | | | | | | |
| 2 | | | K4 rising or falling | | | n/a | n/a | | | | |
| 2 | | | K1 peak | | | | | | | | |
| 2 | | | K2 trough | | | | | | | | |
| 2 | | | K3 crossing | | | | | | | | |
| 2 | | | K4 rising or falling | | | n/a | n/a | | | | |

### 9.2 Summary across participants

| Task | Tracing: trials | Tracing: successes | Tracing: median time (s) | Tracing: median confidence | Description: trials | Description: successes | Description: median time (s) | Description: median confidence |
|---|---|---|---|---|---|---|---|---|
| K1 peak | | | | | | | | |
| K2 trough | | | | | | | | |
| K3 crossing | | | | | | | | |
| K4 rising or falling | | | | | | | | |
| All tasks | | | | | | | | |

| Session-level item | Count or note |
|---|---|
| Participants completed | |
| Participants who stopped early | |
| Preferred tracing | |
| Preferred description | |
| No preference, or "both together" | |
| Reported discomfort (vibration) | |
| Reported discomfort (sound) | |
| Completed launch-to-trace with TalkBack unaided | |
| Trials lost to technical failure | |

Report counts ("5 of 8"), not percentages, while numbers are this small.

## 10. Accessibility of the session itself

- **Before:** all information sent as plain text or audio, in Hindi or English as preferred. Directions to the venue described in words, with a named meeting point and an offer to meet the participant there.
- **Venue:** a quiet room at the partner's premises or another place the participant already knows. Step-free where needed. Seating with a table so the phone can rest flat.
- **Timing:** the participant picks the slot. Allow a buffer between sessions so nobody is rushed.
- **In the room:** everyone present says who they are. Nobody enters or leaves silently. Guide dogs and companions are welcome.
- **The phone:** tactile markers (raised stickers) at the corners of the tracing area. A case with good grip. TalkBack on, at the participant's preferred speech rate where the test phone allows it.
- **Audio:** clean earbuds with fresh or wiped tips for each participant, or the participant's own. Speaker mode if they prefer not to use earbuds. Volume starts low and is raised by the participant.
- **Language:** the facilitator speaks the participant's preferred language. Task wording is prepared in both Hindi and English in advance.
- **Consent:** by voice, never by a printed form alone.
- **Low-vision participants:** ask whether they want the screen visible or dimmed, and note which.
- **Afterwards:** a short plain-text summary of what the team learned, sent through the partner to anyone who wants it.

## 11. Ethics

- **No identities stored.** Notes use codes (P1, P2). No names, phone numbers, addresses, photographs of faces or medical details are written down. Any contact list stays with the partner organisation, not the team.
- **Right to stop.** Stated at the start and again before each block. Stopping has no consequence, including for any agreed reimbursement.
- **No recording without consent.** Audio and video are off by default. Each needs its own explicit yes. Faces are never filmed. Any recording is deleted once notes are checked, and is never posted publicly without a further, specific yes.
- **Minimal data.** Only what section 8 lists. Touch logs are deleted after analysis.
- **Storage.** Results sheets live in a private team folder, not in the public repository. Only summary counts and anonymised quotes go into public documents.
- **Honesty with participants.** This is a hackathon prototype. Nobody is promised a finished product, a release date or a place in schools.
- **No harm.** Vibration and tone can be turned down or off at once. Sessions end at 40 minutes. Nobody is tested on their maths ability, and no score is shared with the partner or anyone else.
- **Respect for time.** Reimbursement for travel or time is agreed with the partner in advance and given regardless of how the session goes.
- **Honest reporting.** Results are reported as they come out, including if tracing does worse than description. Pilot runs with team members or blindfolded sighted people are never presented as user results.
- **Minors.** Not in this round. See section 3.3.

## 12. Pass or fail: what would make the team change direction

These thresholds are targets set in advance, before any data exists, so that the team cannot move them after seeing results. They are judgement rules for a small sample, not statistical tests.

| Signal | Threshold (target) | If met | If not met |
|---|---|---|---|
| S1 Tracing works at all | Find-peak succeeds in tracing in at least 3 of every 4 valid trials | Continue | **Stop and fix the trace engine** before any other feature work. Check capture radius, pitch range, cue timing |
| S2 Tracing is not worse than description | Tracing successes across K1 to K3 are equal to or higher than description successes | Keep "touch first" as the lead message | **Change direction:** reposition touch as a complement to description, and lead with guided exploration, as the PRD risk table already states |
| S3 Speed | Median tracing time per task is no more than twice the description time | Continue | Make "Play" overview and guide mode the default first step; shorten the path to each feature |
| S4 Learnability | Most participants find the line on the practice graph within the 7 minute training | Continue | Redesign onboarding: a spoken tutorial, a simpler first graph, stronger cues |
| S5 Comfort | No more than one participant reports discomfort from vibration or sound | Continue | Lower default intensity, change frequency range, add a quieter cue set |
| S6 Preference | At least half of participants would choose tracing, alone or with description, for finding features | Continue | Interview further on why; consider description first with tracing as an optional check |
| S7 Non-visual use | Most participants complete launch to trace with TalkBack without sighted help | Continue | Fix the blocking screens before adding features. See the accessibility guidelines |

Hard stop conditions, regardless of the table:

- Any participant is distressed or hurt by the session: pause all sessions and review the protocol with the partner.
- More than a third of trials are lost to technical failure: the prototype is not ready for users; return to engineering testing first.

If the planned number of sessions cannot be arranged in the prototype round, the team will say so plainly in the submission and will not present pilot data as validation.

## 13. How results feed back into the design

| Finding | Design response | Document to update |
|---|---|---|
| Users lose the line often | Increase capture radius, add an "off the line" direction cue | LLD section 4 |
| Pitch is hard to judge | Try a different frequency range or mapping; test discrete steps | LLD section 4, PRD open questions |
| Stereo pan is ignored or unusable with one earbud | Reduce reliance on pan; add a position cue that works in mono | LLD section 4, accessibility guidelines |
| Vibration is too weak or too coarse on the test phone | Change the haptic technique per device; lean more on audio | LLD section 4.3 |
| Feature cues are missed or mistaken | Redesign cue patterns so peak, trough and crossing differ more | LLD section 4.2 |
| Guide mode is preferred | Make guide mode easier to reach; keep free tracing available | PRD F12 |
| Description wins on accuracy | Apply rule S2 above; revise the README positioning | README, PRD |
| Spoken wording is misunderstood | Rewrite the phrases; re-check with a fluent speaker | Accessibility guidelines |
| TalkBack flow blocks users | Fix before adding features | Accessibility guidelines, test plan |
| Earbuds are not acceptable in class | Prioritise speaker mode at low volume, or one-ear use | PRD open questions |

After each day of sessions the team holds a short review: what was seen, which threshold moved, what changes before the next session. Changes to the app between participants are logged with the session number, because a change mid-study affects how results can be compared.

## 14. Schedule (planned)

| When | Activity |
|---|---|
| Before the prototype round | Contact partner organisations. Prepare graph sets, description scripts, Hindi and English wording |
| Prototype days 1 to 2 | Pilot the protocol inside the team, with a blindfold, to find protocol and app bugs only |
| Prototype days 3 to 5 | Sessions with adult blind and low-vision participants, if a partner has agreed. Daily review |
| Before the finale | Write up results with counts and quotes. Apply the decision rules. Update the PRD and README claims to match |
| Finale | No new user study is planned in the 30 hours. Demo wording reflects what was and was not validated |

## 15. Open items

- No partner organisation has been confirmed.
- Reimbursement amount and form: to be agreed with the partner.
- Tolerance radius for "success" and the 60 second cap: to be tuned in pilots, then frozen before the first real session.
- Whether a second round with school students is feasible, and under what consent process: to be discussed with the partner.
- Whether the description condition should also be compared against the app's own spoken question answering (PRD F14 to F16) in a later round.
