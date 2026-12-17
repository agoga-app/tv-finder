# Sally (UX), #236: skice predloga "premium" izgleda. Samo za pregled, nije deo aplikacije.
# Pokretanje: python docs/02-ux/premium-predlog/render_mockups.py
# Izvor plakata i logotipa: snimak sa TV-a u ../tv-finder-privatno/tv-ekran-203925.png (pilot, upit "friends").
# Pozadinska slika (backdrop) je SIMULIRANA iz plakata; u aplikaciji bi to bio TMDB backdrop_path (w1280).
import os
from PIL import Image, ImageDraw, ImageFont, ImageFilter, ImageEnhance

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "..", "..", "..", "..", "tv-finder-privatno", "tv-ekran-203925.png")
F = "C:/Windows/Fonts/"

# Predložena paleta (PREDLOG.md, tačka 9)
BG = (12, 14, 17)
SURF = (22, 25, 29)
RAISED = (31, 35, 40)
INK = (243, 241, 236)
INK2 = (184, 187, 191)
MUTED = (140, 144, 150)
GOLD = (227, 194, 122)
ON_GOLD = (12, 14, 17)


def font(name, px):
    return ImageFont.truetype(F + name, px)


def reg(px): return font("segoeui.ttf", px)
def semi(px): return font("seguisb.ttf", px)
def bold(px): return font("segoeuib.ttf", px)


SRC_IM = Image.open(SRC).convert("RGB")
POSTER_X = [96, 388, 680, 972, 1264, 1556]
TITLES = [("Friends", "1994", "Series"), ("Friends Sex and Games", "2026", "Series"),
          ("Natsume's Book of Friends", "2008", "Series"), ("Thomas & Friends", "1984", "Series"),
          ("Spidey and His Amazing Friends", "2021", "Series"), ("Talking Tom and Friends", "2014", "Series")]


def logo(box, inset):
    x0, y0, x1, y1 = box
    return SRC_IM.crop((x0 + inset, y0 + inset, x1 - inset, y1 - inset))


LOGOS = {
    "netflix": logo((100, 644, 168, 712), 11), "max": logo((168, 644, 238, 712), 11),
    "prime": logo((392, 632, 466, 706), 6), "crunchyroll": logo((688, 636, 758, 706), 6),
    "disney": logo((1274, 638, 1344, 710), 11),
}
CARD_LOGOS = [[("netflix", True), ("max", True)], [("prime", False)], [("crunchyroll", False)],
              [("max", True)], [("disney", True)], [("netflix", True)]]


def poster(i, clean=True):
    x = POSTER_X[i]
    p = SRC_IM.crop((100, 331, 352, 709)) if i == 0 else SRC_IM.crop((x + 2, 327, x + 258, 713))
    p = p.resize((260, 390), Image.LANCZOS)
    if clean:  # skloni stare značke: zamagljen pojas iznad njih preko donjih 24 %
        w, h = p.size
        patch = p.crop((0, int(h * 0.55), w, int(h * 0.76))).resize((w, h - int(h * 0.76)))
        p.paste(patch.filter(ImageFilter.GaussianBlur(18)), (0, int(h * 0.76)))
    return p


def rounded(im, r):
    m = Image.new("L", im.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, im.size[0] - 1, im.size[1] - 1), r, fill=255)
    out = Image.new("RGBA", im.size)
    out.paste(im.convert("RGBA"), (0, 0), m)
    return out


def vgrad(w, h, top_a, bot_a, color=BG):
    g = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(g)
    for y in range(h):
        t = y / max(1, h - 1)
        t = t * t * (3 - 2 * t)
        d.line([(0, y), (w, y)], fill=color + (int(top_a + (bot_a - top_a) * t),))
    return g


def hgrad(w, h, left_a, right_a, color=BG):
    g = Image.new("RGBA", (w, h))
    d = ImageDraw.Draw(g)
    for x in range(w):
        t = x / max(1, w - 1)
        t = t * t * (3 - 2 * t)
        d.line([(x, 0), (x, h)], fill=color + (int(left_a + (right_a - left_a) * t),))
    return g


def backdrop(w, h, i=0):
    """Simulacija TMDB backdrop-a 16:9: plakat razvučen i zamagljen. Pravi backdrop je oštra 16:9 slika."""
    p = poster(i, clean=True)
    b = p.crop((0, 40, 260, 186)).resize((w, h), Image.LANCZOS).filter(ImageFilter.GaussianBlur(w / 260))
    return ImageEnhance.Brightness(b).enhance(0.8)


def glow(canvas, box, r, color, radius, alpha):
    x0, y0, x1, y1 = box
    pad = radius * 3
    layer = Image.new("RGBA", (x1 - x0 + 2 * pad, y1 - y0 + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(layer).rounded_rectangle((pad, pad, pad + x1 - x0, pad + y1 - y0), r, fill=color + (alpha,))
    layer = layer.filter(ImageFilter.GaussianBlur(radius))
    canvas.alpha_composite(layer, (x0 - pad, y0 - pad))


def shadow(canvas, box, r, radius=28, alpha=150, dy=14):
    x0, y0, x1, y1 = box
    glow(canvas, (x0, y0 + dy, x1, y1 + dy), r, (0, 0, 0), radius, alpha)


def glass(canvas, box, r, fill_a=26, line_a=40):
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    d.rounded_rectangle(box, r, fill=(255, 255, 255, fill_a), outline=(255, 255, 255, line_a), width=2)
    canvas.alpha_composite(layer)


def text(d, xy, s, f, fill, anchor="la"):
    d.text(xy, s, font=f, fill=fill, anchor=anchor)


def wrap(d, s, f, width):
    words, lines, cur = s.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if d.textlength(t, font=f) <= width:
            cur = t
        else:
            lines.append(cur)
            cur = w
    lines.append(cur)
    return lines


def mag_icon(d, cx, cy, s, color, w=5):
    d.ellipse((cx - s, cy - s, cx + s * 0.6, cy + s * 0.6), outline=color, width=w)
    d.line((cx + s * 0.45, cy + s * 0.45, cx + s * 1.15, cy + s * 1.15), fill=color, width=w + 1)


def gear_icon(d, cx, cy, s, color):
    import math
    for k in range(8):
        a = k * math.pi / 4
        d.line((cx + math.cos(a) * s * 0.55, cy + math.sin(a) * s * 0.55, cx + math.cos(a) * s, cy + math.sin(a) * s), fill=color, width=int(s * 0.38))
    d.ellipse((cx - s * 0.72, cy - s * 0.72, cx + s * 0.72, cy + s * 0.72), fill=color)
    d.ellipse((cx - s * 0.3, cy - s * 0.3, cx + s * 0.3, cy + s * 0.3), fill=RAISED)


def phone_icon(d, cx, cy, s, color):
    d.rounded_rectangle((cx - s * 0.55, cy - s, cx + s * 0.55, cy + s), s * 0.18, outline=color, width=4)
    d.line((cx - s * 0.18, cy + s * 0.72, cx + s * 0.18, cy + s * 0.72), fill=color, width=4)


def badges(canvas, x, y, items, size):
    x, y, size = int(x), int(y), int(size)
    d = ImageDraw.Draw(canvas)
    for name, installed in items:
        lg = rounded(LOGOS[name].resize((size, size), Image.LANCZOS), size // 5)
        if not installed:
            lg.putalpha(lg.getchannel("A").point(lambda a: int(a * 0.62)))
        canvas.alpha_composite(lg, (x, y))
        if installed:  # zlatna tačka "instalirano" umesto žutog okvira
            r = max(5, size // 9)
            d.ellipse((x + size - r - 2, y - r + 2, x + size + r - 2, y + r + 2), fill=GOLD, outline=BG, width=3)
        x += size + size // 4


# ---------------------------------------------------------------- PRETRAGA posle
def search_after(Z=1.0):
    W, H = int(1920 * Z), int(1080 * Z)
    P = lambda v: int(v * Z)
    c = Image.new("RGBA", (W, H), BG + (255,))
    # backdrop fokusiranog naslova: desno gore, 62 % visine ekrana
    bw, bh = P(1300), P(731)
    c.alpha_composite(backdrop(bw, bh).convert("RGBA"), (W - bw, 0))
    c.alpha_composite(hgrad(P(820), bh, 255, 0), (W - bw, 0))
    c.alpha_composite(vgrad(W, P(330), 0, 255), (0, bh - P(330)))
    c.alpha_composite(vgrad(W, P(230), 170, 0), (0, 0))  # gornji scrim za traku upita
    d = ImageDraw.Draw(c)

    # traka upita (staklo)
    y0, hgt = P(54), P(112)
    glass(c, (P(96), y0, P(1250), y0 + hgt), P(56), 30, 46)
    d = ImageDraw.Draw(c)
    mag_icon(d, P(160), y0 + hgt // 2 - P(4), P(20), INK2, P(5))
    text(d, (P(212), y0 + hgt // 2), "friends", semi(P(52)), INK, "lm")
    # Type on phone (sporedno, staklo) i Settings (krug)
    glass(c, (P(1282), y0, P(1650), y0 + hgt), P(56), 22, 40)
    d = ImageDraw.Draw(c)
    phone_icon(d, P(1342), y0 + hgt // 2, P(22), INK2)
    text(d, (P(1384), y0 + hgt // 2), "Type on phone", semi(P(36)), INK2, "lm")
    glass(c, (P(1712), y0, P(1712) + hgt, y0 + hgt), hgt // 2, 22, 40)
    d = ImageDraw.Draw(c)
    gear_icon(d, P(1712) + hgt // 2, y0 + hgt // 2, P(24), INK2)

    # panel fokusiranog naslova (zamenjuje tekst ispod svake kartice)
    text(d, (P(96), P(200)), "Friends", bold(P(88)), INK)
    cx, cy = P(100), P(322)
    for chip in ["1994", "Series"]:
        tw = d.textlength(chip, font=semi(P(30)))
        glass(c, (cx, cy, cx + tw + P(40), cy + P(52)), P(26), 24, 0)
        d = ImageDraw.Draw(c)
        text(d, (cx + P(20), cy + P(26)), chip, semi(P(30)), INK, "lm")
        cx += int(tw) + P(56)
    badges(c, cx + P(6), cy + P(4), [("netflix", True), ("max", True)], P(44))
    d = ImageDraw.Draw(c)
    text(d, (cx + P(130), cy + P(26)), "On Netflix and Max", reg(P(32)), INK2, "lm")
    ov = ("Six young people from New York City, on their own and struggling to survive in the real world, "
          "find the companionship, comfort and support they get from each other.")
    lines = wrap(d, ov, reg(P(36)), P(1120))
    lines = lines[:1] + [lines[1] + "…"] if len(lines) > 2 else lines
    for k, line in enumerate(lines):
        text(d, (P(96), P(398) + k * P(52)), line, reg(P(36)), INK2)

    # red rezultata: 5 kartica 148 dp (296 px), razmak 24 dp
    text(d, (P(96), P(518)), "Titles", semi(P(34)), INK2)
    text(d, (P(96) + d.textlength("Titles", font=semi(P(34))) + P(18), P(518)), "8 results", reg(P(34)), MUTED)
    pw, ph, gap, py = P(272), P(408), P(40), P(596)
    for i in range(6):
        x = P(96) + i * (pw + gap)
        focused = i == 0
        im = poster(i, clean=False).resize((pw, ph), Image.LANCZOS)
        if not focused:
            im = ImageEnhance.Brightness(im).enhance(0.82)
        im = im.convert("RGBA")
        im.alpha_composite(vgrad(pw, int(ph * 0.4), 0, 235, (0, 0, 0)), (0, ph - int(ph * 0.34)))
        if focused:
            s = 1.08
            fw, fh = int(pw * s), int(ph * s)
            fx, fy = x - (fw - pw) // 2, py - (fh - ph) // 2 - P(6)
            glow(c, (fx, fy, fx + fw, fy + fh), P(22), GOLD, P(26), 95)
            shadow(c, (fx, fy, fx + fw, fy + fh), P(22), P(30), 170, P(18))
            c.alpha_composite(rounded(im.resize((fw, fh), Image.LANCZOS), P(22)), (fx, fy))
            ImageDraw.Draw(c).rounded_rectangle((fx - P(5), fy - P(5), fx + fw + P(5), fy + fh + P(5)), P(26), outline=GOLD, width=P(5))
            badges(c, fx + P(10), fy + fh - P(12) - P(68), CARD_LOGOS[i], P(68))
        else:
            shadow(c, (x, py, x + pw, py + ph), P(20), P(22), 120, P(12))
            c.alpha_composite(rounded(im, P(20)), (x, py))
            badges(c, x + P(8), py + ph - P(10) - P(66), CARD_LOGOS[i], P(66))
    d = ImageDraw.Draw(c)
    return c.convert("RGB")


# ---------------------------------------------------------------- NASLOV posle
def title_after():
    W, H = 1920, 1080
    c = Image.new("RGBA", (W, H), BG + (255,))
    c.alpha_composite(backdrop(W, H).convert("RGBA"), (0, 0))
    c.alpha_composite(hgrad(1500, H, 252, 0), (0, 0))
    c.alpha_composite(hgrad(700, H, 120, 0), (0, 0))
    c.alpha_composite(vgrad(W, 420, 0, 245), (0, H - 420))
    d = ImageDraw.Draw(c)
    text(d, (96, 150), "Friends", bold(128), INK)
    cx, cy = 102, 320
    for chip in ["1994", "Series", "Comedy"]:
        tw = d.textlength(chip, font=semi(32))
        glass(c, (cx, cy, cx + tw + 44, cy + 56), 28, 24, 0)
        d = ImageDraw.Draw(c)
        text(d, (cx + 22, cy + 28), chip, semi(32), INK, "lm")
        cx += int(tw) + 60
    ov = ("Six young people from New York City, on their own and struggling to survive in the real world, "
          "find the companionship, comfort and support they get from each other while living in Manhattan.")
    lines = wrap(d, ov, reg(38), 880)
    lines = lines[:2] + [lines[2] + "…"] if len(lines) > 3 else lines
    for k, line in enumerate(lines):
        text(d, (96, 420 + k * 56), line, reg(38), INK2)

    # Watch dugmad: primarno u fokusu (zlatno), sporedno staklo
    bx, by, bw, bh = 96, 624, 640, 120
    glow(c, (bx, by, bx + bw, by + bh), 60, GOLD, 30, 110)
    shadow(c, (bx, by, bx + bw, by + bh), 60, 26, 150, 14)
    ImageDraw.Draw(c).rounded_rectangle((bx - 10, by - 6, bx + bw + 10, by + bh + 6), 64, fill=GOLD)
    d = ImageDraw.Draw(c)
    d.polygon([(bx + 44, by + 38), (bx + 44, by + 82), (bx + 80, by + 60)], fill=ON_GOLD)
    text(d, (bx + 108, by + bh // 2), "Watch on Netflix", bold(46), ON_GOLD, "lm")
    lg = rounded(LOGOS["netflix"].resize((64, 64), Image.LANCZOS), 14)
    c.alpha_composite(lg, (bx + bw - 64 - 34, by + 28))

    by2 = by + bh + 36
    glass(c, (bx, by2, bx + bw, by2 + 104), 52, 30, 46)
    d = ImageDraw.Draw(c)
    d.polygon([(bx + 46, by2 + 34), (bx + 46, by2 + 70), (bx + 76, by2 + 52)], fill=INK)
    text(d, (bx + 108, by2 + 52), "Watch on Max", semi(40), INK, "lm")
    lg = rounded(LOGOS["max"].resize((56, 56), Image.LANCZOS), 12)
    c.alpha_composite(lg, (bx + bw - 56 - 38, by2 + 24))

    d = ImageDraw.Draw(c)
    text(d, (96, 930), "Also on:", reg(32), MUTED)
    badges(c, 230, 928, [("prime", False)], 44)
    d = ImageDraw.Draw(c)
    text(d, (290, 930), "Prime Video (not installed on this TV)", reg(32), INK2)
    text(d, (96, 1000), "Data and images: TMDB. Availability in Serbia.", reg(28), MUTED)
    return c.convert("RGB")


# ---------------------------------------------------------------- PRE vs POSLE
def before_vs_after(after):
    W, H = 1920, 1080
    c = Image.new("RGB", (W, H), (0, 0, 0))
    d = ImageDraw.Draw(c)
    for k, (im, label, sub) in enumerate([(SRC_IM, "PRE", "prototip, snimak sa TV-a 17.12"),
                                           (after, "POSLE", "predlog #236")]):
        x = 20 + k * 950
        c.paste(im.resize((920, 518), Image.LANCZOS), (x, 300))
        col = INK if k == 0 else GOLD
        text(d, (x, 120), label, bold(84), col)
        text(d, (x, 222), sub, reg(40), INK2)
    notes = ["kartice 130 → 136 dp, bez teksta ispod", "pozadina = slika naslova u fokusu",
             "staklena traka upita, zlatni fokus sa sjajem"]
    for k, n in enumerate(notes):
        text(d, (970, 850 + k * 62), "· " + n, reg(40), INK)
    for k, n in enumerate(["tekst ispod svake kartice: 3–4 reda", "6 malih kartica, ravna površina",
                           "žuti okvir 3 dp, bez dubine"]):
        text(d, (20, 850 + k * 62), "· " + n, reg(40), INK2)
    return c


# ---------------------------------------------------------------- DETALJ zaglavlja
def header_detail():
    big = search_after(2.0)  # 2x render, isečak levog gornjeg dela (1x: 0..650, 0..540)
    c = Image.new("RGBA", (1920, 1080), (0, 0, 0, 255))
    c.alpha_composite(big.crop((0, 0, 1300, 1080)).convert("RGBA"), (0, 0))
    d = ImageDraw.Draw(c)
    marks = [(1, (1180, 220)), (2, (560, 330)), (3, (820, 470)), (4, (520, 760)), (5, (1060, 760)), (6, (720, 980))]
    notes = [("Traka upita, staklo", "bela 12 % + ivica 18 %, 56 dp"),
             ("Upit", "26 sp semibold, #F3F1EC"),
             ("Naslov u fokusu", "44 sp bold, fade 200 ms"),
             ("Čipovi", "15 sp semibold, staklo"),
             ("Značke usluga", "22 dp, zlatna tačka = instalirano"),
             ("Opis", "18 sp, 2 reda, ink-secondary")]
    for n, (x, y) in marks:
        d.ellipse((x - 30, y - 30, x + 30, y + 30), fill=GOLD, outline=BG, width=4)
        text(d, (x, y + 2), str(n), bold(36), ON_GOLD, "mm")
    d.rectangle((1300, 0, 1920, 1080), fill=(16, 18, 22))
    text(d, (1340, 50), "Zaglavlje, 2x", bold(52), INK)
    for k, (a, b) in enumerate(notes):
        y = 160 + k * 145
        d.ellipse((1340, y, 1396, y + 56), fill=GOLD)
        text(d, (1368, y + 30), str(k + 1), bold(34), ON_GOLD, "mm")
        text(d, (1420, y - 2), a, semi(38), INK)
        text(d, (1420, y + 50), b, reg(32), INK2)
    return c.convert("RGB")


if __name__ == "__main__":
    after = search_after()
    after.save(os.path.join(HERE, "mockup-2-pretraga-posle.png"))
    before_vs_after(after).save(os.path.join(HERE, "mockup-1-pretraga-pre-vs-posle.png"))
    title_after().save(os.path.join(HERE, "mockup-3-naslov-posle.png"))
    header_detail().save(os.path.join(HERE, "mockup-4-zaglavlje-detalj.png"))
    print("ok")
