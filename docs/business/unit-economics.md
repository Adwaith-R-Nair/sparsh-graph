# Unit economics

*Measured on 19 December 2026 with the app's real prompts against OpenRouter, model `openai/gpt-6-luna` (USD 0.10 per million input tokens, 0.50 per million output tokens). Rupee figures use about Rs 85 per USD. Usage per student is an assumption, marked as such.*

## Cost of one AI call (measured)

| Call | Tokens (measured) | Cost per call |
|---|---|---|
| A voice question on a graph ("where is the highest point?") | about 300 | about USD 0.0001 |
| A Lens photo read aloud, or a diagram photo explained | about 2,500 to 2,800 (OpenRouter reported USD 0.00048 for one) | about USD 0.0005 |
| The same calls on a phone with Gemini Nano (on-device) | runs on the phone | **0** |
| Anything offline: tracing, built-in diagrams, quizzes, offline Lens, scam warnings | none | **0** |

## Cost per student (assumption: a heavy user)

20 school days a month, 10 voice questions and 5 photos a day:

- 20 x (10 x 0.0001 + 5 x 0.0005) = **USD 0.07 a month**, about **Rs 6**.
- Rounded up for retries and longer answers: **Rs 7 to 8 a month, under Rs 100 a year**.

## Against the price (hypothesis)

| | Per student per year |
|---|---|
| School licence, Rs 15,000 for 30 students | Rs 500 |
| Cloud AI, heavy user, worst case | under Rs 100 |
| Cloud AI on a phone with on-device Gemini Nano | Rs 0 |
| **Gross margin** | **above 80 percent, up to 100 percent on-device** |

## Cost controls already in the app

- The AI is asked only when a question is spoken; tracing and the fixed questions never call it.
- On-device first: Gemini Nano wherever the phone has it, the cloud only as a fallback the user can switch off.
- Low reasoning effort and short answers (`reasoning.effort = low`), which also cut latency to about 2 to 4 seconds.
- The OpenRouter key has a spending cap (to be set by the team), and is revoked after judging.
