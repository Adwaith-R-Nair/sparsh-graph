# Prior art and positioning

*Status: draft v0.1. Sources were checked on the web in December 2026; re-verify before quoting in a pitch.*

## Summary

Exploring graphs by touch and sound is established. Research groups have rendered graphs on ordinary touchscreens with vibration, pitch and stereo audio since at least 2012, and one company shipped a tablet app in which a teacher photographs the whiteboard and adds vibration and audio by hand. Sonification of digital charts is a shipped feature in several mainstream products. Extracting data from chart images is also a mature research area. What Sparsh Graph adds is narrower than "a new way for blind students to read graphs": it is fast, automatic capture of a live, hand-drawn classroom graph on an ordinary phone, with no sighted authoring step, fully offline, with spoken questions in an Indian language. We did not find a system that combines all of these, but each part on its own has precedent, and the team should say so.

## How to read the tables

- "Year" is the year we could confirm from a source page. Where the year came only from a search excerpt or a file name, it is marked "unverified".
- "Source" is a page we actually opened or that appeared in our search results with the stated content. Some papers were confirmed only at the level of title, authors and abstract. Those are flagged.
- Nothing here was tested hands-on. Product details come from vendor or documentation pages and may be out of date.

## Prior work

### A. Touch and sound exploration on touchscreens (research and research-derived products)

| Name | Who | Year | What it does | How it differs from Sparsh Graph | Source |
|---|---|---|---|---|---|
| Vibro-audio interface | Nicholas Giudice and colleagues, VEMI Lab, University of Maine | 2012 (ASSETS paper) | Conveys graphical information on a commercial Android tablet using vibration plus audio. The prototype ran on a 7 inch Samsung Galaxy tablet. Reported as a viable way to learn spatial information without vision. | Graphics are prepared in advance, not captured from a photo. Research prototype, not a classroom tool. This is the direct ancestor of our trace idea. | https://umaine.edu/vemi/wp-content/uploads/sites/220/2016/08/Giudice-etal2012-vibro-audio-interface-ASSETS12.pdf |
| Later vibro-audio work, including a master's thesis and design guidelines | HariPrasath Palani, Nicholas Giudice and colleagues, University of Maine | Thesis 2013; guidelines paper 2020 (both years from search excerpts, unverified) | Behavioural studies of touchscreen vibro-audio graphics, later condensed into perceptual parameters and design guidelines for haptic graphics on touchscreens. | Gives design rules we should follow (line width, spacing and so on). Does not address capture from photos. We have not read the guideline values yet. | https://umaine.edu/vemi/?p=2474 and https://umaine.edu/vemi/resource/touchscreen-based-haptic-information-access-assisting-blind-visually-impaired-users-perceptual-parameters-design-guidelines |
| Haptic tablet app for maths graphics | Jenna Gorlewicz, Vanderbilt University | 2012 | Android tablet app: the screen vibrates when the finger touches a line, and points can produce tones. Tested with students at a Nashville high school. Includes a sketching tool. | Same core interaction as ours, a decade earlier. Content was authored on the tablet, not extracted from a photo of a hand-drawn graph. | https://news.vanderbilt.edu/2012/03/05/haptic-tablet/ |
| ViTAL (Vibratory Touchscreen Applications for Learning) | Company formed by Jenna Gorlewicz and Corrine Mueller | Piloted in US school systems by 2016 | Software that renders visual content as vibration, sound and speech on tablets. Piloted in several US school districts. | A commercial attempt at the same interaction. Current status of the company and product is unknown to us. | https://insights.samsung.com/2016/09/06/want-a-more-inclusive-classroom-this-new-software-could-help |
| Vital "Quick Sketch" | Vital (vital.education) | 2019 | In the Vital tablet app, a teacher draws an image or "snap[s] a picture of the white board with the tablet's camera", then uses a finger or stylus to add vibration and audio feedback and text labels. The student feels and hears the graphic on the tablet. Android listing; included in a paid subscription. | **Closest prior work we found.** It already covers "photo of the whiteboard to touch and sound in the lesson". The difference is that the teacher traces the content and assigns feedback by hand. We found no statement that it extracts the curve automatically, reads axes, answers spoken questions, or supports Indian languages. Offline behaviour and current availability are unknown. | https://www.vital.education/post/new-release-quick-sketch |
| Spatial audio-enhanced multimodal graph rendering | Robinson, Kalal, Tennison, Giudice, Gorlewicz (Saint Louis University and University of Maine) | 2024 (year from search excerpt, unverified) | Vibration, pitch and directional stereo output for histograms and scatter plots on touchscreens. Formative test with 5 blind or visually impaired participants: spatial audio helped trend identification, at the cost of a skewed mental picture of the graph. | Uses the same three channels we plan to use (vibration, pitch, stereo pan). Its caution about stereo pan distorting the mental image applies to us directly. No photo capture. | https://par.nsf.gov/servlets/purl/10503889 |
| Multisensory learning of graphic primitives | Doore and colleagues, VEMI Lab (IEEE Access) | 2024 (from search excerpt, unverified) | Compared haptic-only, language-only and combined presentations of graphics. Search excerpts report that haptic-only renderings gave the least accurate responses, and language with or without haptics performed similarly. | Evidence against a strong "touch beats description" claim. Supports our design choice to offer both, and means our own comparison must be measured, not assumed. We read only the excerpt. | https://umaine.edu/vemi/?p=4968 |
| TactualPlot | Chundury, Elmqvist and colleagues, University of Maryland | 2023 (IEEE VIS) | Touchscreen exploration of scatter plots where touch yields sonified feedback based on data density under the fingertips. Developed with a blind collaborator. | Audio only, no vibration. Works from data, not from a photo. Scatter plots, not hand-drawn curves. | https://content.ieeevis.org/year/2023/paper_v-full-1245.html |
| AudioFunctions | Taibbi, Bernareggi, Gerino, Ahmetovic, Mascetti, University of Milan | 2014 (ICCHP) | iPad prototype for exploring function graphs by touch with sonification. Evaluated with 7 blind participants. | Input is a typed function, not a photo. Audio only. | https://www.springerprofessional.de/audiofunctions-eyes-free-exploration-of-mathematical-functions-o/2191074 |
| AudioFunctions.web | Ahmetovic, Bernareggi, Guerreiro and colleagues | 2019 | Web app using sonification, earcons and speech to explore function graphs on phones, tablets and computers. | Typed functions only. Needs a browser. | https://air.unimi.it/bitstream/2434/697934/2/ahmetovic2019audiofunctions.pdf |
| GraficiAccessibili | Gatto, Gaggi, Grosset, Guiotto Nai Fovino, University of Padua (IEEE Access) | 2024 | Mobile app to draw lines and parabolas on the Cartesian plane with sonification and haptic feedback for curves and axes. Tested with users. | Sound plus haptics on a phone, as we plan. Limited to lines and parabolas entered in the app, not captured graphs. | https://www.math.unipd.it/~gaggi/doc/access24.pdf |
| EquiLearn | Zheng, Jha, Zhu, City College of New York | 2026 (IEEE copyright; venue not confirmed) | iOS app for blind and low vision college students: pitch follows the y value, proximity haptics mark the curve, and an assistant ("EquiChat") answers questions grounded in the equation and finger position. VoiceOver-compatible maths keyboard. | Very close to our trace plus ask design, and recent. Differences: input is a typed or spoken equation, not a photo; iOS, not Android; the paper does not describe offline operation or Indian languages. | https://ccvcl.org/publications/EquiLearn-URTC-2026-Camera-Ready.pdf |
| Slide-Tone and Tilt-Tone | Fan, Siu, Law, Zhen, O'Modhrain, Follmer, Stanford SHAPE Lab | 2022 | One degree of freedom haptic devices (a motorised slider and a tilting platform) paired with sonification to convey line graph shape. Speech gives values on request. | Custom hardware, not a touchscreen. Note for the team: this is not touchscreen sonification, as an earlier note assumed. | https://shape.stanford.edu/research/SlideToneTiltTone |
| BLEARNSH | Unnamed maker, listed on a side project marketplace | 2026 | Web prototype: upload an image of a graph, an assistant explains it by voice, and the phone vibrates as the user touches supported elements. | Shows that "image in, vibration plus assistant out" is an idea others are already trying. Web app (offline behaviour unknown), early prototype, listed for sale. No evidence of deterministic curve extraction or testing. | https://www.sideprojectors.com/project/118194/blearnsh-learning-beyond-sight |

### B. Commercial or shipped sonification

| Name | Who | Year | What it does | How it differs from Sparsh Graph | Source |
|---|---|---|---|---|---|
| Desmos Audio Trace | Desmos Studio | Year of first release not confirmed | In the Desmos graphing calculator, a keyboard shortcut enters audio trace mode. The curve is played as sound, arrow keys move a point along it, and the screen reader reads coordinates and points of interest. | Works on typed equations in a browser with a screen reader and keyboard. No photo input, no vibration, no direct finger tracing of position. | https://help.desmos.com/hc/en-us/articles/37064105800333-Audio-Trace |
| SAS Graphics Accelerator | SAS | Announced 2017 | Free browser extension that gives text descriptions, tables and interactive sonification of charts. Pitch maps to value and left to right position in the sound maps to the x axis. | Desktop browser, digital charts with data behind them. English interface. Not for photographed graphs. | https://support.sas.com/software/products/graphics-accelerator/ |
| Highcharts Sonification module | Highcharts | Year not confirmed | Developer module that plays chart data as instrument or speech tracks. | A library for web developers. The chart must already exist as data. | https://www.highcharts.com/docs/sonification/getting-started |
| Chart2Music | Open source project | Year not confirmed | JavaScript library that adds sonification, screen reader text and keyboard navigation to web charts. | Same as above: needs chart data and a developer. | https://www.npmjs.com/package/chart2music |
| Apple Audio Graphs (VoiceOver) | Apple | 2021 (WWDC21, iOS 15) | System API that lets apps expose chart data so VoiceOver can play it as an audio graph with a summary. | Only for charts inside apps that adopt the API. No camera input, no vibration tracing. iOS only. | https://developer.apple.com/videos/play/wwdc2021/10122/ |
| The vOICe, "Hearing a Printed Graph" | Peter Meijer | Page undated | General image to sound software. A camera pointed at a printed graph produces a soundscape in which the curve, axis and grid can be heard. | A camera to sound path for printed graphs has existed for years. It sonifies the whole image as a scan, with no curve extraction, no touch tracing and no vibration. The page describes the Windows version. | https://www.seeingwithsound.com/prgraph.htm |

### C. Tactile hardware (the incumbents)

| Name | Who | Year | What it does | How it differs from Sparsh Graph | Source |
|---|---|---|---|---|---|
| Swell (capsule) paper and heat fusers such as PIAF | Several vendors | Long established | Black lines printed or drawn on capsule paper rise when the sheet passes through a heater. | Gives true raised lines, which a phone cannot. Needs the paper and the heater on site. Can be fairly quick if both are at hand, so "days" is not always accurate. | https://www.washington.edu/doit/node/4820 |
| Braille embossers with graphics, for example the ViewPlus Tiger series | ViewPlus and others | Long established | Emboss tactile graphics and braille from a computer file. | Needs the embosser, a digital file and usually a trained preparer. | https://www.washington.edu/doit/node/4820 |
| Graphiti and Graphiti Plus | Orbit Research (announced with APH) | 2016 announcement | Refreshable pin array, 60 by 40 pins (2,400), variable pin height. Can connect to a computer, phone or HDMI source. Supports drawing by touch. | Real tactile output, refreshable in real time. Dedicated, costly hardware. | https://www.orbitresearch.com/product/graphiti |
| Dot Pad | Dot Inc. (Seoul) | Year of release not confirmed | Refreshable tactile display with a 2,400 pin graphics area and a 20 cell braille line. Connects by Bluetooth. | Real tactile output from a connected phone or tablet. Dedicated hardware. | https://shop.rnib.org.uk/products/dot-pad |
| Monarch | APH with HumanWare | Reported launch 2024 (unverified) | 10 line by 32 cell braille and tactile graphics display with access to a library of tactile images. A 2026 Braille Monitor article puts the price at about 15,000 US dollars. | The strongest tactile option. Price puts it out of reach for most Indian schools. Price figure is from one secondary source. | https://aph.org/product/monarch |

### D. Description-based tools

| Name | Who | Year | What it does | How it differs from Sparsh Graph | Source |
|---|---|---|---|---|---|
| Be My AI (in Be My Eyes) | Be My Eyes, using OpenAI models | 2023 | The user takes a photo and receives a detailed text description, then asks follow-up questions. Free for blind and low vision users. | This is the "just describe it" alternative, and it already works on a photo of a hand-drawn graph. It needs a network connection, gives no touch access to shape, and its description of a curve can be wrong without the user knowing. We did not test its accuracy on graphs. | https://techcrunch.com/2023/03/14/gpt-4s-first-app-is-a-virtual-volunteer-for-the-visually-impaired |
| Seeing AI | Microsoft | App predates 2019; photo touch exploration added 2019 | Describes photos in speech and answers questions about them. A 2019 update lets users touch a photo to hear where objects are. | General scenes, not graphs: our search found no mention of chart or graph support. Shows that "explore a photo by touch" for objects is shipped. | https://apps.apple.com/app/id999062298 and https://techcrunch.com/2019/03/12/blind-users-can-now-explore-photos-by-touch-with-microsofts-seeing-ai/ |

### E. Chart-to-data extraction and chart-to-tactile conversion

| Name | Who | Year | What it does | How it differs from Sparsh Graph | Source |
|---|---|---|---|---|---|
| Digitizer Auditory Graph | Stephen Choi and Bruce Walker, Georgia Tech | 2010 (CHI Extended Abstracts) | Title: "Digitizer auditory graph: making graphs accessible to the visually impaired". A search excerpt describes it as letting users take or upload an image of a line graph (webcam, camera or phone camera) and hear an auditory graph of the digitised image. **We confirmed the citation but could not open the paper, so the description is unverified.** | If the description is right, "photo of a line graph to sound" was published in 2010. It would differ from ours in having no touch tracing or vibration, and it predates phone-based offline models. The team must read this paper before any pitch. | https://doi.org/10.1145/1753846.1753999 (record: https://api.crossref.org/works/10.1145%2F1753846.1753999) |
| ChartOCR | Luo, Li, Wang, Lin (Microsoft Research) | 2021 (WACV) | Hybrid deep learning and rule-based extraction of data from chart images. Trained on rendered charts. | Targets clean rendered charts, not hand-drawn ones. Server-class models. Not an accessibility tool. | https://openaccess.thecvf.com/content/WACV2021/papers/Luo_ChartOCR_Data_Extraction_From_Charts_Images_via_a_Deep_Hybrid_WACV_2021_paper.pdf |
| Chart-RCNN | arXiv 2211.14362 | 2022 (from arXiv number) | Title: "Efficient Line Chart Data Extraction from Camera Images". We saw only the title. | Shows that camera photos of line charts are an existing research target. Details unverified. | https://arxiv.org/pdf/2211.14362 |
| WebPlotDigitizer | Ankit Rohatgi (Automeris) | Version 3.7 archived 2015; first release earlier | Open source tool to extract numerical data from images of plots, with automatic, semi-automatic and manual modes. | Built for sighted users who calibrate axes by clicking. Not real time, not accessible, not for hand-drawn input. | https://github.com/automeris-io/WebPlotDigitizer |
| plotdigitizer (Python) | Open source, PyPI | Year not confirmed | Command line tool to extract raw data from plot images. | Same limits as above. | https://pypi.org/project/plotdigitizer |
| Chart4Blind | Moured, Baumgarten-Egemole, Roitberg, Muller, Schwarz, Stiefelhagen (KIT) | 2024 (IUI) | Interface that converts bitmap line charts to SVG, CSV and alt text for embossing, 2D tactile displays and screen readers. Sighted users converted a chart in about 4 minutes on average. | The nearest research match for "line chart image to accessible form". Needs a sighted operator and several minutes, and outputs to tactile hardware or screen readers, not touch and sound on a phone. Printed charts, not hand-drawn. | https://arxiv.org/abs/2403.06693 |
| ChartFormer | Moured and colleagues (KIT and METU) | 2024 (ICCHP) | Vision-language model that converts raster chart images into tactile-ready SVGs. Pilot study with four blind participants on a 2D tactile display. | Automatic conversion from chart images exists in research. Output is for tactile displays. Rendered charts, not hand-drawn. | https://arxiv.org/abs/2405.19117 |
| TACTICS | Way and Barner | 1997 | Early prototype that converted visual images to raised graphics on microcapsule paper. | Shows automatic image to tactile conversion is a decades-old goal. Needs swell paper hardware. | https://comp.nus.edu.sg/~leowwk/cs6101/resources/Automatic%20Visual%20to%20Tactile%20Translation%20I%20-%20Way%20-%20IEEE%20Trans%20Rehab%20Eng%201997.pdf |
| TactileNet | arXiv 2504.04722 | 2025 | Generates tactile graphics from photos or text prompts using adapted image generation models. | General images, not graphs. A generative model produces the shape, which is the opposite of our "no generative model touches the curve" rule. | https://arxiv.org/abs/2504.04722 |
| MAIDR | arXiv 2403.00717 | 2024 (from arXiv number) | Multimodal (braille, text, sonification) access to statistical visualisations. We saw only the title and a short excerpt. | Works on charts generated from data, not photos. | https://arxiv.org/pdf/2403.00717 |

## Comparison matrix

Values are our reading of the sources above, not test results. "unknown" means we did not find a statement either way. The Sparsh Graph row describes design targets. A first prototype exists (version 0.1.0), but it has not run on a phone or been tried by a user, so no cell in that row is a measurement.

| Approach | Works on a live hand-drawn graph | Time to ready | Needs special hardware | Works offline | Conveys shape by touch | Student explores independently |
|---|---|---|---|---|---|---|
| Embossed graphics (embosser) | partly (must be redrawn as a file first) | unknown (depends on local setup) | yes | yes | yes | yes |
| Swell paper with heat fuser | partly (if drawn or copied onto capsule paper) | unknown | yes | yes | yes | yes |
| Refreshable tactile displays (Graphiti, Dot Pad, Monarch) | partly (Graphiti accepts an HDMI or device source; automatic clean-up of a board photo unknown) | unknown | yes | unknown | yes | yes |
| Verbal description by teacher or classmate | yes | seconds | no | yes | no | no |
| Image description apps (Be My AI, Seeing AI) | partly (will describe a photo; accuracy on hand-drawn graphs unknown) | seconds | no | no for Be My AI; unknown for Seeing AI | no | partly (student can ask, but cannot check the shape) |
| Sonification of digital charts (Desmos, SAS, Highcharts, Chart2Music, Apple Audio Graphs) | no | seconds, once the equation or data exists | no | unknown | no | yes |
| Camera image to sound (The vOICe; Digitizer Auditory Graph, unverified) | partly (printed graphs shown; hand-drawn unknown) | unknown | no | unknown | no | unknown |
| Touchscreen vibro-audio research prototypes (Maine, Vanderbilt, Saint Louis) | no (graphics prepared in advance) | unknown | no | unknown | partly (vibration on a flat screen, not raised lines) | yes |
| Vital Quick Sketch | yes (teacher photographs the board, then traces it by hand) | unknown | no | unknown | partly | partly (needs teacher authoring first) |
| Equation-entry touch apps (AudioFunctions, GraficiAccessibili, EquiLearn) | no | seconds, once the equation is typed | no | unknown | partly for apps with haptics; no for audio-only | yes |
| Chart image to data or tactile file (ChartOCR, WebPlotDigitizer, Chart4Blind, ChartFormer) | unknown (sources show printed or rendered charts) | about 4 minutes with a sighted operator for Chart4Blind; unknown for others | no for the software; yes for tactile output | unknown | no on its own | no (sighted operator or developer needed) |
| Sparsh Graph (design target. A prototype is built, not yet run on a phone or tested with users) | yes (target) | about 20 seconds (target, not measured) | no | yes (target) | partly (vibration, not raised lines) | yes (target, after someone takes the photo) |

## What is not new

- **Tracing a graph on a touchscreen with vibration and sound.** Published on commodity Android tablets in 2012 by two separate groups (University of Maine and Vanderbilt), with many follow-up studies.
- **Pitch for height and stereo pan for horizontal position.** Standard sonification mappings, used in SAS Graphics Accelerator and in the 2024 Saint Louis University touchscreen work, which also combined them with vibration.
- **Photographing the whiteboard so a blind student can feel and hear it during the lesson.** Vital's Quick Sketch described exactly this in 2019, with manual authoring by the teacher.
- **Turning a camera image of a graph into sound.** The vOICe demonstrates it for printed graphs. The 2010 Digitizer Auditory Graph paper appears to cover line graphs specifically (unverified).
- **Extracting curve data from a chart image.** ChartOCR, WebPlotDigitizer and others. Camera images of line charts are also a research target.
- **Converting chart images for blind users.** Chart4Blind and ChartFormer do this for tactile displays, embossers and screen readers.
- **Touch exploration plus an assistant that answers questions about the graph.** EquiLearn (2026) pairs haptics and sonification with a conversational assistant, for typed equations on iOS.
- **Describing a photo of a graph in speech.** Be My AI and similar tools do this today.
- **Guide cues toward features, and speech for values on request.** Present in several systems, for example Desmos points of interest and Slide-Tone speech output.

## What we believe is new

Worded as what we did not find, after the searches listed below. These are not proofs of absence.

- **We did not find** a shipped or published system that takes a photo of a hand-drawn single-curve graph and, with no sighted person tracing or correcting it, produces a touch and sound trace on the same phone. Vital Quick Sketch is the nearest, and it relies on manual authoring.
- **We did not find** a touch and sound graph tool that states it runs the whole path (extraction, axis reading, speech in, speech out) on the device with no network.
- **We did not find** a touch and sound graph tool with spoken questions in Hindi or another Indian language. Our one search aimed at Indian work returned nothing relevant, which is weak evidence: Indian projects may exist that our search terms missed.
- **We did not find** prior work that states a photo-to-touch time target of the order of 20 seconds for hand-drawn input, or reports one. Ours is also only a target.
- **The combination** of deterministic curve extraction (no generative model shapes the curve) with a cross-checked axis reading is a design choice we did not see stated elsewhere. We have not searched specifically for it, so this is the weakest of the five points.

The honest one-line version: the interaction is borrowed; the contribution is the automatic, offline, classroom-speed capture step and the local-language question layer.

**In the prototype.** The five points above describe the full design. The 0.1.0 prototype supports only part of them, and a pitch that shows the prototype must say so:

- Photo of a hand-drawn curve to a touch and sound trace on the same phone, with no sighted tracing: built, and tested on computer-made drawings only. A sighted person still takes the photo.
- The whole path on the device with no network: holds for what is built, and the APK has no INTERNET permission. But "speech in" is not built, and axis reading is by a small text recogniser, not a vision-language model.
- Spoken questions in Hindi: not built. Questions are buttons with Hindi labels, and answers are spoken in Hindi when the phone has an offline Hindi voice.
- The 20 second target: not measured.
- A cross-checked axis reading: not built as a cross-check between two readers. The check is a teacher's confirmation.

## Claims to avoid

- "The first app that lets blind students feel graphs on a phone." False: see section A, from 2012 onward.
- "Nobody has done photo to touch." False as stated: Vital Quick Sketch did a manual version in 2019, and BLEARNSH is a 2026 prototype with image upload and vibration.
- "A new way to sonify graphs" or any claim to have invented the vibration, pitch and pan mapping.
- "Replaces tactile graphics" or "replaces an embosser". A flat vibrating screen does not give raised lines, and the 2024 studies above report mixed results for haptic-only access.
- "Tracing is better than description." Not shown. One study excerpt reports haptic-only access was the least accurate condition. Say "we will measure this".
- "Tactile graphics always take days." Swell paper can be quick where the paper and heater exist. Say "need equipment and preparation that most classrooms do not have at hand", and collect local figures.
- "20 seconds" as a result. It is a design target until measured.
- "Tested with blind students" or any efficacy claim, until testing has happened.
- "Works on any graph." Scope is single-curve graphs.
- With the 0.1.0 prototype: "uses a vision-language model", "understands spoken questions", "two readers verify the numbers" or "runs on the NPU". None of these is in the build.
- Any accuracy figure for the prototype that does not say it was measured on computer-made drawings on a laptop.
- "AI description tools cannot handle graphs." We did not test them. Say that they give a description, not touch access, and that they generally need a network.
- "No competitors in India." We did not find any, from a single search. That is not the same thing.
- Any price comparison quoting exact figures for Monarch, Graphiti or Dot Pad without re-checking the vendor page.
- Any statement that existing extraction tools "fail on hand-drawn graphs". We did not find evidence either way.

## How we searched

Date: 15 December 2026. General web search, plus opening the source pages listed in the tables. About 30 searches and 12 page reads.

Search terms used:

- Giudice Palani "vibro-audio interface" touchscreen graphical information blind
- Vanderbilt Android tablet app vibration audio graphs visually impaired students math Gorlewicz
- Stanford "Slide-Tone" touchscreen sonification graph blind
- TactualPlot touchscreen sonification scatter plot blind
- Desmos audio trace accessibility graphing calculator screen reader
- SAS Graphics Accelerator sonification blind users
- Highcharts sonification module documentation
- Chart2Music library sonification charts screen reader
- Apple VoiceOver Audio Graphs AXChart accessibility iOS 15
- Dot Pad tactile graphics display Dot Inc 2400 pins
- Orbit Research Graphiti interactive tactile graphics display pins camera
- APH Monarch multiline braille tactile graphics display
- Be My Eyes "Be My AI" image description GPT-4 blind users
- Microsoft Seeing AI app describe photos charts blind
- ChartOCR data extraction from chart images deep hybrid framework WACV 2021
- WebPlotDigitizer extract data from plot images
- automatic tactile graphic generation from images blind research tool
- smartphone camera photo of hand-drawn graph sonification haptic blind students app
- "Digitizer Auditory Graph" camera image line graph blind
- BLEARNSH "Learning Beyond Sight" graph image haptics blind students
- EquiLearn blind low vision math learning haptic sonification graphs mobile
- swell paper PIAF tactile graphics machine braille embosser ViewPlus
- India blind students graphs accessible app sonification haptic smartphone Hindi IIT tactile diagrams
- photograph whiteboard hand-drawn chart convert accessible blind real-time classroom sonification tactile sketch recognition
- ChartFormer vision language model converting chart images into tactile accessible SVGs
- Vital education app tablet vibration audio graphics visually impaired ViTAL Gorlewicz
- AudioFunctions eyes-free exploration of mathematical functions tablets

Limits of this search:

- English-language sources only. No search of patent databases, app stores or Indian-language sources.
- Only one search targeted Indian work.
- Several papers were confirmed by title, authors and abstract or excerpt, not read in full.
- No product was installed or tried.

### Leads that could not be verified, or only partly

| Lead | Status |
|---|---|
| "Stanford Slide-Tone is touchscreen sonification" | Corrected. Slide-Tone exists (Stanford, 2022) but is a motorised slider device, not a touchscreen technique. |
| Digitizer Auditory Graph accepts camera or phone photos of line graphs | Citation confirmed (Choi and Walker, CHI 2010 Extended Abstracts). The description of what it does comes from a search excerpt only. The publisher page refused access. Must be read. |
| Years and details of the Palani thesis (2013) and the Palani, Fink, Giudice guidelines paper (2020) | Seen in search excerpts and VEMI Lab page titles. Papers not opened. |
| Hahn, Mueller, Gorlewicz study comparing tablet graphics with embossed graphics (22 participants; embossed reported only about 6 percent more accurate) | Seen in search excerpts only. Not included in the tables as a separate row. Worth reading: it would support the viability of the approach. |
| A finding of "no significant difference between vibration-only, audio-only and combined feedback" for touchscreen line graphs | Seen in one search excerpt with no clear citation. Dropped from the tables. |
| "Sonify", a mobile app combining audio and tactile interaction for linear graphs | Mentioned in one search excerpt. No source page found. Dropped. |
| Current availability of Vital, ViTAL and Quick Sketch | Not confirmed. The Quick Sketch post is from 2019. |
| Whether Seeing AI handles charts or graphs | Not found. |
| Whether any description app works offline | Not found. |
| Release years for Desmos Audio Trace, Highcharts sonification, Chart2Music and Dot Pad | Not confirmed from the pages we opened. |
| EquiLearn venue | The file name suggests URTC 2026. The PDF shows a 2026 IEEE copyright. Venue not confirmed. |
| PlotDigitizer as a distinct product from WebPlotDigitizer | Only the Python package "plotdigitizer" on PyPI was confirmed. |
| Any Indian project on touch and sound graphs | None found. Not evidence of absence. |
