# Contributing

This repository is at idea stage: it holds design documents only. These notes keep the documents consistent as the team builds.

## Ground rules for documents

1. **Say what is true today.** Mark plans as plans and targets as targets. Do not state a result until it has been measured, and say how it was measured.
2. **No invented numbers.** Every statistic needs a source. If a number is unknown, write "to be collected".
3. **State uncertainty plainly.** "We did not find" is better than "nobody has".
4. **One source of truth.** If a design decision changes, update the relevant ADR in `docs/adr/` first, then the documents that refer to it.
5. **Plain English.** Short sentences, no hype, and explain a term the first time it is used or add it to the [glossary](docs/13-glossary.md).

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

Copy the structure of an existing file in `docs/adr/`, give it the next number, and add it to the index in `docs/adr/README.md`. A decision record states the context, the decision, the alternatives considered and the consequences.

## Commits

Small commits with a clear subject line, for example `docs: add scale verification diagram`.

## Code

Application code will be added under `app/` during the prototype round. Coding conventions will be added to this file at that point.
