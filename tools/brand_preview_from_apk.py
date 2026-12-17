"""Pregled banera i ikone iz pravog release APK-a za Sally (priča 0.1a).

Vadi baner i ikone iz gotovog APK-a (ne iz repozitorijuma), proverava da su pikseli isti kao
resursi u app/src/main/res i slaže list za pregled. Treba Pillow i izlaz `aapt2 dump resources`:
  aapt2 dump resources <apk> > res.txt
  python tools/brand_preview_from_apk.py <apk> res.txt app/src/main/res docs/06-pregled/brand-0.1a-iz-apk.png
"""
import re, sys, zipfile, io
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageChops
apk, restxt, res_dir, out = sys.argv[1:5]
text = Path(restxt).read_text(encoding="utf-8", errors="replace")
def paths(name):
    block = re.search(rf"resource 0x[0-9a-f]+ {re.escape(name)}\n((?:\s+\(.*\n)+)", text).group(1)
    return dict(re.findall(r"\((\w*)\) \(file\) (\S+)", block))
z = zipfile.ZipFile(apk)
def img(p): return Image.open(io.BytesIO(z.read(p))).convert("RGBA")
banner_p = paths("drawable/banner")["xhdpi"]
fg_p = paths("mipmap/ic_launcher_foreground")["xxxhdpi"]
leg = paths("mipmap/ic_launcher")
banner, fg = img(banner_p), img(fg_p)
# isti pikseli kao resursi u repozitorijumu
for got, rel in [(banner, "drawable-xhdpi/banner.png"), (fg, "mipmap-xxxhdpi/ic_launcher_foreground.png"), (img(leg["xxxhdpi"]), "mipmap-xxxhdpi/ic_launcher.png")]:
    ref = Image.open(Path(res_dir)/rel).convert("RGBA")
    same = got.size == ref.size and ImageChops.difference(got, ref).getbbox(alpha_only=False) is None
    print(f"{rel}: iz APK-a {'isto' if same else 'RAZLIKUJE SE'} ({got.size[0]}x{got.size[1]})")
font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 22)
sheet = Image.new("RGBA", (1460, 820), (14, 17, 22, 255)); d = ImageDraw.Draw(sheet)
def label(x, y, t): d.text((x, y), t, font=font, fill=(230, 230, 230))
label(30, 20, "baner 320x180, 1:1")
label(30, 270, "Sve slike su iz release APK-a")
label(30, 300, "(priča 0.1a), bez izmena.")
sheet.alpha_composite(banner, (30, 60))
label(400, 20, "baner 2x (NEAREST)")
sheet.alpha_composite(banner.resize((640, 360), Image.NEAREST), (400, 60))
row = Image.new("RGBA", (1100, 220), (30, 34, 40, 255)); rd = ImageDraw.Draw(row)
for i in range(3):
    x = 40 + i * 350
    if i == 1:
        row.alpha_composite(banner, (x, 20)); rd.rectangle((x - 4, 16, x + 324, 204), outline=(255, 255, 255, 255), width=3)
    else:
        rd.rounded_rectangle((x, 20, x + 320, 200), radius=8, fill=(70, 76, 86, 255))
label(30, 440, "u redu aplikacija (fokus)"); sheet.alpha_composite(row, (30, 470))
S = fg.width
full = Image.new("RGBA", (S, S), (0, 0, 0, 255)); full.alpha_composite(fg)
c = full.crop(((S - 288) // 2, (S - 288) // 2, (S + 288) // 2, (S + 288) // 2))
def mask(shape):
    m = Image.new("L", c.size, 0); dm = ImageDraw.Draw(m)
    (dm.ellipse if shape == "krug" else (lambda b, fill: dm.rounded_rectangle(b, radius=56, fill=fill)))((0, 0, 287, 287), fill=255)
    o = Image.new("RGBA", c.size, (0, 0, 0, 0)); o.paste(c, (0, 0), m); return o
label(1160, 20, "ikona: krug"); sheet.alpha_composite(mask("krug").resize((240, 240), Image.LANCZOS), (1160, 60))
label(1160, 320, "zaobljeni kvadrat"); sheet.alpha_composite(mask("sq").resize((240, 240), Image.LANCZOS), (1160, 360))
label(1160, 620, "legacy 48 px"); sheet.alpha_composite(img(leg["mdpi"]), (1160, 660))
label(1300, 620, "96 px"); sheet.alpha_composite(img(leg["xhdpi"]), (1300, 660))
sheet.convert("RGB").save(out)
print("pregled:", out, "| baner:", banner_p, "| foreground xxxhdpi:", fg_p)
