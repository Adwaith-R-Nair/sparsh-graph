# Problem statement

*Status: written for round one and still the statement of the problem. Figures marked "to be collected" are open questions, not findings. The app now exists as the round two app (20 December 2026, checked against the code). It runs on a OnePlus CPH2447 and passes 321 unit tests and 42 instrumented tests; what it does is in the [README](../README.md) and the [prototype architecture](15-prototype-architecture.md).*

## The situation

Graphs are central to secondary maths and science: linear and quadratic functions, distance-time and velocity-time plots, supply and demand curves, experiment results. In most classrooms they are drawn live on the board while the teacher talks through them.

A blind or low-vision student in that classroom has three options today:

1. **Tactile (embossed) graphics.** Accurate, but they need an embosser or swell paper with a heater, someone trained to prepare them, and preparation ahead of the lesson. Where that equipment is not on hand, the wait can be days. Either way, they rarely exist for a graph the teacher has just drawn.
2. **A verbal description** from the teacher, a classmate or an AI assistant. Immediate, but it replaces the graph with someone else's reading of it. The student hears "it rises to a peak and then falls" without locating the peak themselves.
3. **Skipping the graph.** In practice this is the common outcome for anything drawn live.

## The problem in one sentence

A blind student cannot explore a graph at the moment it is being taught, because the only tools that convey shape by touch are slow and need special equipment.

## Who has the problem

| Person | What they need |
|---|---|
| Blind or low-vision student, classes 8 to 10, maths or science | To explore the same graph as the class, in the same lesson, independently |
| Subject teacher in an inclusive or special school | A way to include that student that takes seconds, not days, and needs no extra equipment |
| Special educator or resource teacher | To prepare accessible graphs from textbooks without an embosser |
| Publisher or ed-tech content team | A way to make existing graph content accessible at scale. This row is about need, not about who pays. The team's current hypothesis on who pays is in the [FAQ](12-faq.md) |

## Why a spoken description is not enough

Reading a graph is a spatial skill. The questions a lesson asks are spatial: where is the maximum, where does the line cross the axis, where is it steepest, are these two intervals rising or falling. A description hands the student the answer. Tracing lets the student find it, which is what the lesson and the exam both require.

Sparsh Graph does not replace description. It puts touch first and keeps spoken questions available.

## Why now, and why a phone

- Phones already combine a camera, a touch surface, a controllable vibration motor and stereo audio. Together these can do the job of an embosser for simple graphs.
- On-device vision-language and speech models now run on mid-range and flagship phones, so axis reading and spoken questions work without a network. Many classrooms have weak or no connectivity, and images of school work should not need to leave the device. The 0.1.0 prototype does not use either kind of model yet: it reads axis numbers with a small text recogniser and takes questions from buttons.
- Touch-and-sound graph exploration has been studied in accessibility research, and some tools let a teacher photograph the board and author a touch layer by hand. What we did not find is an automatic path from a live, hand-drawn graph to that experience, with no sighted authoring step, offline. See [prior art and positioning](14-prior-art-and-positioning.md).

## What success looks like

- A teacher photographs a hand-drawn single-curve graph and the student is tracing it within about 20 seconds (design target).
- The student can find the highest point, the lowest point and an axis crossing by touch.
- The student does this at least as accurately as from a spoken description alone, and ideally faster. This is the comparison we will measure.

## Scope boundaries

In scope: single-curve line graphs on two axes, hand-drawn or printed.

Out of scope for now: multiple overlapping curves, bar and pie charts, scatter plots, geometry diagrams, maps, and any claim about exam accommodation or curriculum compliance.

## Open questions to answer during the prototype round

- How many students at a partner school or NGO take graph-bearing subjects (to be collected).
- Whether students are allowed a phone in lessons, or whether the teacher's phone is passed to the student (to be collected).
- What an embossed page costs and how long it takes locally (to be collected).
- Whether tracing beats spoken description on spatial tasks for real blind users (to be measured).
