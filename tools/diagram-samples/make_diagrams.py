"""Draws the built-in diagrams for Sparsh Graph's Diagram mode, and writes each one's parts file.

Run from the repository root:  python tools/diagram-samples/make_diagrams.py
Writes app/src/main/assets/diagrams/<name>.png and <name>.json. The drawings are simplified and made by the team,
in plain black lines on white like a textbook figure, so the app's line finder can feel every outline.
"""
import json, math, os
from PIL import Image, ImageDraw, ImageFont

OUT = os.path.join("app", "src", "main", "assets", "diagrams")
W = H = 1200
INK = (0, 0, 0)
LW = 7

def font(sz):
    for f in ("C:/Windows/Fonts/arialbd.ttf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"):
        if os.path.exists(f):
            return ImageFont.truetype(f, sz)
    return ImageFont.load_default()

F = font(38)

class Fig:
    def __init__(self, name, title, title_hi, overview_en, overview_hi):
        self.im = Image.new("RGB", (W, H), "white")
        self.d = ImageDraw.Draw(self.im)
        self.meta = {"name": name, "title": title, "title_hi": title_hi,
                     "overview_en": overview_en, "overview_hi": overview_hi, "parts": []}
        self.d.text((W / 2, 50), title, font=font(48), fill=INK, anchor="mm")

    def part(self, label, at, text_at, en, hi, label_hi):
        """A labelled part: a leader line from the label to the part, and its facts."""
        tx, ty = text_at
        bbox = self.d.textbbox((tx, ty), label, font=F, anchor="mm")
        # The leader line starts at the point of the label's box nearest the part.
        sx = min(max(at[0], bbox[0] - 10), bbox[2] + 10)
        sy = min(max(at[1], bbox[1] - 8), bbox[3] + 8)
        self.d.line([(sx, sy), at], fill=INK, width=3)
        self.d.ellipse([at[0] - 7, at[1] - 7, at[0] + 7, at[1] + 7], fill=INK)
        self.d.text((tx, ty), label, font=F, fill=INK, anchor="mm")
        self.meta["parts"].append({"label": label, "label_hi": label_hi, "x": round(at[0] / W, 4), "y": round(at[1] / H, 4),
                                   "lx": round(tx / W, 4), "ly": round(ty / H, 4), "en": en, "hi": hi})

    def save(self):
        n = self.meta["name"]
        self.im.save(os.path.join(OUT, n + ".png"), optimize=True)
        with open(os.path.join(OUT, n + ".json"), "w", encoding="utf-8") as f:
            json.dump(self.meta, f, ensure_ascii=False, indent=1)

def blob(d, cx, cy, rx, ry, wob, n=180, seed=0, width=LW):
    pts = []
    for i in range(n + 1):
        a = 2 * math.pi * i / n
        r = 1 + wob * math.sin(3 * a + seed) + wob * 0.5 * math.sin(5 * a + seed * 2)
        pts.append((cx + rx * r * math.cos(a), cy + ry * r * math.sin(a)))
    d.line(pts, fill=INK, width=width, joint="curve")

def mito(d, cx, cy, ang):
    ca, sa = math.cos(ang), math.sin(ang)
    def rot(x, y): return (cx + x * ca - y * sa, cy + x * sa + y * ca)
    outline = [rot(70 * math.cos(t), 32 * math.sin(t)) for t in [2 * math.pi * i / 60 for i in range(61)]]
    d.line(outline, fill=INK, width=5, joint="curve")
    zig = [rot(-55 + i * 10, (18 if i % 2 else -18)) for i in range(12)]
    d.line(zig, fill=INK, width=3)

def animal_cell():
    f = Fig("animal_cell", "Animal cell", "जंतु कोशिका",
            "An animal cell: a soft outer membrane, a round nucleus in the middle, and small parts floating in the cytoplasm around it.",
            "जंतु कोशिका: बाहर एक पतली झिल्ली, बीच में गोल केंद्रक, और उसके चारों ओर कोशिकाद्रव्य में छोटे-छोटे भाग।")
    d = f.d
    blob(d, 600, 640, 380, 330, 0.035, seed=1)                      # cell membrane
    d.ellipse([500, 540, 700, 740], outline=INK, width=LW)          # nucleus
    d.ellipse([570, 610, 630, 670], fill=INK)                       # nucleolus
    for i in range(4):                                              # rough ER: wavy arcs around the nucleus
        r = 128 + i * 18
        pts = [(600 + r * math.cos(a), 640 + r * math.sin(a)) for a in [math.radians(200 + k * 2) for k in range(60)]]
        pts = [(x + 6 * math.sin(k / 2), y) for k, (x, y) in enumerate(pts)]
        d.line(pts, fill=INK, width=3)
    for i in range(4):                                              # Golgi body: stacked curves
        d.arc([760 + i * 10, 470 + i * 18, 900 - i * 10, 560 + i * 18], 200, 340, fill=INK, width=5)
    mito(d, 380, 820, 0.4); mito(d, 820, 760, -0.5)
    for (x, y) in [(470, 450), (860, 640), (700, 880)]:              # lysosomes
        d.ellipse([x - 24, y - 24, x + 24, y + 24], outline=INK, width=5)
    for k in range(40):                                             # ribosomes
        a = k * 2.4; r = 60 + (k * 37) % 250
        x, y = 600 + r * math.cos(a) * 1.1, 640 + r * math.sin(a) * 0.95
        if (x - 600) ** 2 + (y - 640) ** 2 > 115 ** 2:
            d.ellipse([x - 4, y - 4, x + 4, y + 4], fill=INK)
    f.part("Cell membrane", (930, 470), (1020, 200), "The thin outer layer. It holds the cell together and lets food in and waste out.",
           "कोशिका की पतली बाहरी परत। यह कोशिका को बाँधे रखती है और भोजन अंदर, कचरा बाहर जाने देती है।", "कोशिका झिल्ली")
    f.part("Nucleus", (665, 580), (1010, 330), "The control centre. It holds the DNA, the instructions for the cell.",
           "कोशिका का नियंत्रण केंद्र। इसमें DNA होता है, जो कोशिका के निर्देश हैं।", "केंद्रक")
    f.part("Nucleolus", (600, 640), (1030, 420), "A dark spot inside the nucleus that makes ribosomes.",
           "केंद्रक के अंदर का गहरा भाग, जो राइबोसोम बनाता है।", "केंद्रिका")
    f.part("Mitochondria", (380, 820), (180, 1080), "The power house. It turns food into energy for the cell.",
           "कोशिका का बिजलीघर। यह भोजन से ऊर्जा बनाता है।", "माइटोकॉन्ड्रिया")
    f.part("Golgi body", (830, 520), (1040, 1000), "Packs and sends out proteins made by the cell.",
           "कोशिका में बने प्रोटीन को पैक करके आगे भेजता है।", "गॉल्जी काय")
    f.part("Endoplasmic reticulum", (455, 540), (250, 330), "A network of tubes that carries materials and helps make proteins.",
           "नलियों का जाल जो सामान ले जाता है और प्रोटीन बनाने में मदद करता है।", "अंतःप्रद्रव्यी जालिका")
    f.part("Lysosome", (470, 450), (160, 440), "Breaks down waste and worn-out parts. The cleaner of the cell.",
           "कचरे और पुराने भागों को तोड़ता है। कोशिका का सफ़ाईकर्मी।", "लाइसोसोम")
    f.part("Cytoplasm", (720, 830), (720, 1120), "The jelly that fills the cell. All the parts float in it.",
           "कोशिका को भरने वाला जेली जैसा पदार्थ। सारे भाग इसमें तैरते हैं।", "कोशिकाद्रव्य")
    f.save()

def flower():
    f = Fig("flower", "Parts of a flower", "फूल के भाग",
            "A flower from the side: petals around the middle, the female part (pistil) in the centre with male parts (stamens) around it, green sepals below, on a stem.",
            "बगल से देखा फूल: बीच के चारों ओर पंखुड़ियाँ, केंद्र में मादा भाग (स्त्रीकेसर), उसके चारों ओर नर भाग (पुंकेसर), नीचे हरे बाह्यदल, और डंठल।")
    d = f.d
    d.line([(600, 1150), (600, 800)], fill=INK, width=LW + 2)                         # stem
    d.ellipse([520, 740, 680, 830], outline=INK, width=LW)                              # receptacle
    for side in (-1, 1):                                                                 # sepals
        d.polygon([(600 + side * 60, 800), (600 + side * 230, 760), (600 + side * 120, 830)], outline=INK, width=LW)
    for side in (-1, 1):                                                                 # petals
        x0 = 600 + side * 80
        pts = [(x0, 760)] + [(x0 + side * (260 * math.sin(t / 30 * math.pi)), 760 - 480 * t / 30) for t in range(31)]
        d.line(pts, fill=INK, width=LW, joint="curve")
    d.ellipse([555, 600, 645, 760], outline=INK, width=LW)                               # ovary
    d.line([(600, 600), (600, 360)], fill=INK, width=LW)                                 # style
    d.ellipse([560, 320, 640, 370], outline=INK, width=LW)                               # stigma
    for side in (-1, 1):                                                                 # stamens
        for k in (1, 2):
            bx = 600 + side * (60 + k * 50)
            top = 450 - k * 30
            d.line([(600 + side * 40, 740), (bx, top)], fill=INK, width=4)
            d.ellipse([bx - 22, top - 44, bx + 22, top], outline=INK, width=5)
    f.part("Petal", (370, 470), (170, 300), "The bright, often coloured part. It attracts insects for pollination.",
           "चमकीला, अक्सर रंगीन भाग। यह परागण के लिए कीड़ों को बुलाता है।", "पंखुड़ी")
    f.part("Stigma", (600, 340), (600, 160), "The sticky top of the pistil. Pollen lands here.",
           "स्त्रीकेसर का चिपचिपा सिरा। पराग यहीं गिरते हैं।", "वर्तिकाग्र")
    f.part("Style", (600, 480), (1000, 160), "The tube that joins the stigma to the ovary.",
           "वह नली जो वर्तिकाग्र को अंडाशय से जोड़ती है।", "वर्तिका")
    f.part("Ovary", (600, 690), (1010, 600), "Holds the ovules. After fertilisation it becomes the fruit.",
           "इसमें बीजांड होते हैं। निषेचन के बाद यही फल बनता है।", "अंडाशय")
    f.part("Anther", (760, 368), (1020, 300), "The top of the stamen. It makes pollen.",
           "पुंकेसर का ऊपरी भाग। यह पराग बनाता है।", "परागकोश")
    f.part("Filament", (700, 560), (1030, 450), "The thin stalk that holds up the anther.",
           "पतला डंठल जो परागकोश को थामे रहता है।", "पुतंतु")
    f.part("Sepal", (790, 790), (1020, 840), "The green leaf-like parts that protect the bud.",
           "हरे पत्ती जैसे भाग जो कली की रक्षा करते हैं।", "बाह्यदल")
    f.part("Receptacle", (540, 785), (190, 900), "The top of the stem where the flower parts are attached.",
           "डंठल का ऊपरी भाग जिस पर फूल के सारे भाग लगे होते हैं।", "पुष्पासन")
    f.part("Stem", (600, 1000), (850, 1060), "Holds the flower up and carries water to it.",
           "फूल को थामे रखता है और उस तक पानी पहुँचाता है।", "तना")
    f.save()

def heart():
    f = Fig("heart", "Human heart (simplified)", "मानव हृदय (सरल)",
            "The heart has four chambers: two upper atria and two lower ventricles. The right side, on the viewer's left, pumps blood to the lungs; the left side pumps it to the body.",
            "हृदय में चार कक्ष होते हैं: ऊपर दो आलिंद और नीचे दो निलय। दायाँ भाग, जो देखने वाले के बाएँ है, रक्त फेफड़ों तक भेजता है; बायाँ भाग पूरे शरीर तक।")
    d = f.d
    d.rounded_rectangle([300, 380, 590, 610], radius=70, outline=INK, width=LW)   # right atrium (viewer's left)
    d.rounded_rectangle([610, 380, 900, 610], radius=70, outline=INK, width=LW)   # left atrium
    d.polygon([(300, 630), (590, 630), (590, 1000), (470, 1060)], outline=INK, width=LW)   # right ventricle
    d.polygon([(610, 630), (900, 630), (720, 1080), (610, 1040)], outline=INK, width=LW)   # left ventricle
    d.line([(520, 380), (520, 200)], fill=INK, width=LW); d.line([(560, 380), (560, 200)], fill=INK, width=LW)   # vena cava
    d.arc([600, 150, 900, 420], 180, 360, fill=INK, width=LW)                     # aorta
    d.arc([660, 210, 840, 420], 180, 360, fill=INK, width=LW)
    d.line([(380, 630), (380, 250), (250, 250)], fill=INK, width=LW)             # pulmonary artery
    d.line([(430, 630), (430, 300), (250, 300)], fill=INK, width=LW)
    d.line([(900, 470), (1060, 470)], fill=INK, width=LW); d.line([(900, 520), (1060, 520)], fill=INK, width=LW)   # pulmonary vein
    f.part("Right atrium", (445, 495), (160, 470), "Receives used blood from the body.",
           "शरीर से आया इस्तेमाल हुआ रक्त लेता है।", "दायाँ आलिंद")
    f.part("Left atrium", (755, 560), (1040, 640), "Receives fresh blood from the lungs.",
           "फेफड़ों से आया ताज़ा रक्त लेता है।", "बायाँ आलिंद")
    f.part("Right ventricle", (470, 820), (170, 820), "Pumps used blood to the lungs to pick up oxygen.",
           "इस्तेमाल हुआ रक्त ऑक्सीजन लेने के लिए फेफड़ों तक पंप करता है।", "दायाँ निलय")
    f.part("Left ventricle", (720, 860), (1030, 900), "The strongest chamber. Pumps fresh blood to the whole body.",
           "सबसे मज़बूत कक्ष। ताज़ा रक्त पूरे शरीर में पंप करता है।", "बायाँ निलय")
    f.part("Aorta", (750, 160), (1000, 120), "The largest artery. Carries fresh blood from the heart to the body.",
           "सबसे बड़ी धमनी। हृदय से ताज़ा रक्त शरीर तक ले जाती है।", "महाधमनी")
    f.part("Vena cava", (540, 250), (560, 130), "The big vein that brings used blood back to the heart.",
           "बड़ी शिरा जो इस्तेमाल हुआ रक्त वापस हृदय तक लाती है।", "महाशिरा")
    f.part("Pulmonary artery", (300, 275), (200, 140), "Carries used blood from the heart to the lungs.",
           "इस्तेमाल हुआ रक्त हृदय से फेफड़ों तक ले जाती है।", "फुफ्फुस धमनी")
    f.part("Pulmonary vein", (1000, 495), (1010, 380), "Brings fresh blood from the lungs to the heart.",
           "फेफड़ों से ताज़ा रक्त हृदय तक लाती है।", "फुफ्फुस शिरा")
    f.save()

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    animal_cell(); flower(); heart()
    print("wrote", sorted(os.listdir(OUT)))
