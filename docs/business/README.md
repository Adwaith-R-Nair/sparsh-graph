# Sparsh: business case

*Written 20 December 2026 for the iQOO Builders Cup. Every figure has a source below. Everything marked "hypothesis" has not been tested with a buyer yet. No school, NGO or funder has signed anything.*

## One line

Sparsh turns whatever the teacher draws, shares or hands out into something a blind student can touch, hear and answer, on a phone the student already has, in the lesson that is happening right now.

## Who uses it, who pays

| | Who | Why they care |
|---|---|---|
| **User** | Blind and low-vision students in classes 6 to 12, and their teachers | Graphs and diagrams are skipped for the one student who cannot see them. Tactile graphics need an embosser and days of preparation |
| **Payer 1: state** | Samagra Shiksha inclusive-education cells (district and state) | They already fund aids for children with special needs, up to **Rs 3,500 per child per year** [1], and the ADIP scheme already hands out **accessible smartphones** to visually impaired students [2]. Sparsh is software for phones they already buy |
| **Payer 2: CSR** | Company CSR programmes | Companies reported **Rs 396.57 crore** of "special education" CSR in FY 2023-24, up from Rs 191.08 crore two years earlier [3] |
| **Payer 3: NGOs** | Organisations that run resource centres for blind students (Vision Empower, NAB, Saksham, Enable India, Xavier's Resource Centre) | Their trainers need a tool for STEM content that works without an embosser |
| **Channel: phone makers** | iQOO / vivo and other OEMs | A built-in accessibility suite is a reason to choose a phone; licensed per device (hypothesis) |

## Price (hypothesis)

- **Student app:** free. Every core feature works offline on the phone.
- **School licence:** **Rs 15,000 per school per year** for up to 30 students: the teacher progress report, the teacher's number check, training, and support. That is about **Rs 500 per student**, **one seventh of the Rs 3,500 per-child allowance** [1].
- **Anchor:** a desktop embosser is listed at about Rs 3.7 lakh, and a refreshable tactile display at USD 15,500 [4]. Sparsh costs less per year than a ream of swell paper per class.

## What it costs us to serve one student (measured)

See [unit-economics.md](unit-economics.md). In short: on a phone with an on-device model (Gemini Nano, such as the iQOO 16) the AI costs **Rs 0**. With the cloud model, a heavy user costs about **Rs 7 to 8 a month**, or under Rs 100 a year, so the school licence keeps more than 80 percent margin even if every student uses the cloud every school day.

## Market (honest)

- UDISE 2024-25 counts **21,16,019 children with special needs** in classes 1 to 12; recent releases no longer publish the split by type of disability [5]. The number of blind students in classes 9 to 12 is collected but not published, and we say so instead of inventing it.
- The national blindness survey estimates about **0.24 million blind children** in India [6].
- The market is **small and funder-paid**. That is why the plan goes through payers who already fund aids, not through app-store sales.

## How we get the first schools (next 90 days)

1. **Week 1:** enquiries to five organisations (drafts in [outreach/](outreach/)), logged in [outreach/enquiry-log.csv](outreach/enquiry-log.csv).
2. **Weeks 2 to 6:** one pilot with one resource centre or one school, 5 to 10 students, free. We measure: time to find the highest point by touch versus by a spoken description, quiz results from the progress report, and teacher time saved.
3. **Weeks 6 to 12:** a pilot report to one district inclusive-education coordinator, asking for a paid licence for the next term. A letter of intent template is in [outreach/letter-of-intent-template.md](outreach/letter-of-intent-template.md).
4. **In parallel:** a CSR proposal to fund 20 schools for one year (20 x Rs 15,000 = Rs 3 lakh).

## Why us, and why now

- **Phones are already in their hands.** The ADIP scheme lists an accessible smartphone among the aids it gives to visually impaired students [2], and Samagra Shiksha staff already train students on smartphones [7].
- **On-device AI makes it free to run.** The AI runs on the phone where it can (Gemini Nano), and the core never needs the network.
- **It reaches beyond the classroom.** The same engine reads any screen and guides a finger to any button in any app. That gives a second market later: elderly people with low vision, paid for by families. This stays on the roadmap and is not part of this pitch.

## Risks we know about

| Risk | What we do |
|---|---|
| No blind student has tested it yet | First pilot is the top priority; until then every claim is labelled as untested |
| Hindi wording not checked by a native teacher of blind students | Listed for review in the pilot |
| Cloud key in the APK | Spending cap on the key; on-device model first; key revoked after judging |
| States pay late | Start with CSR and NGO grants; the state cell is the third payer, not the first |

## Sources

1. Samagra Shiksha, inclusive education component: aids and appliances up to Rs 3,500 per child with special needs per year. https://samagra.education.gov.in/inclusive.html
2. Lok Sabha answer (December 2025): an accessible smartphone is among the learning materials given to visually impaired persons under ADIP. https://eparlib.sansad.in/bitstream/123456789/3015726/1/AU74_r4QUzk.pdf
3. PIB release 2244948: CSR "special education" spending Rs 191.08 crore (FY 2021-22), Rs 319.50 crore, Rs 396.57 crore (FY 2023-24).
4. Embosser listed at about Rs 3.7 lakh (IndiaMART retailer listing); APH Monarch refreshable tactile display listed at USD 15,500. Seen as listings; recheck before quoting.
5. UDISE+ 2024-25, children with special needs in classes 1 to 12: 21,16,019 (as summarised in the team's research; recheck on udiseplus.gov.in before quoting).
6. National Blindness and Visual Impairment Survey 2015-19. https://npcbvi.mohfw.gov.in/writeReadData/mainlinkFile/File341.pdf
7. Smartphones for visually impaired students, Chittorgarh, Rajasthan. https://en.themooknayak.com/amp/story/education/smartphones-simplify-education-for-visually-impaired-students-in-rajasthan
