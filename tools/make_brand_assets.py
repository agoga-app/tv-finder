"""Pravi Agoga resurse za TV Finder iz zvaničnih fajlova (priča 0.1a, FR-15, docs/02-ux/BRAND.md).

Izvor: samo docs/00-izvor/brand/logo-agoga-belo.png (wordmark) i logo-agoga-kvadrat.png (legacy ikona).
Znak se ne menja: obreže se na ivicu providnog dela (418x81) i samo proporcionalno smanji (LANCZOS),
pa se postavi na podlogu. Pre rada se proverava SHA-256 izvora; ako se izvor promenio, skripta staje,
jer novi brend treba da prođe kroz Sally pre nego što se resursi obnove.

Pravi (putanje relativno od app/src/main/res):
  drawable-xhdpi/banner.png                 320x180, crna, znak 208 px širine na y=50, ispod „TV Finder“
  mipmap-<gustina>/ic_launcher_foreground.png  platno 108 dp, providno, znak 56 dp širine u centru
  mipmap-<gustina>/ic_launcher.png          legacy ikona: zvanični kvadrat na 48 dp
  drawable-<gustina>/logo_agoga.png         znak visine 20 dp (podnožje Settings, priča 1.4)
  drawable-<m/h/xhdpi>/splash_icon.png      Android 12+ splash: platno 288 dp, znak 150 dp u krugu od 192 dp;
                                            samo do xhdpi, jer bi gušće gustine tražile uvećanje izvora (418 px)
Background adaptive ikone je boja (values/colors.xml), monochrome je isti foreground (mipmap-anydpi-v26).

Natpis „TV Finder“ na baneru je Segoe UI (C:/Windows/Fonts/segoeui.ttf), 26 px, #E2E3E2, kao na
Sallynoj odobrenoj skici (#136). Font se proverava po SHA-256. Ako ga nema ili je drugačiji (Mac, nova
verzija Windows-a), baner se NE pravi i ostaje onaj iz repozitorijuma; ostali resursi se prave normalno
(Recenzent #145 N2). Segoe UI ne ide u repozitorijum zbog licence.

Treba Pillow==13.0.0 iz tools/requirements.txt (alat za resurse, nije zavisnost aplikacije; Boby #147).
Pokretanje iz korena projekta:  python tools/make_brand_assets.py
"""
import hashlib
import sys
from dataclasses import dataclass, field
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
BRAND = ROOT / "docs" / "00-izvor" / "brand"
RES = ROOT / "app" / "src" / "main" / "res"

OFFICIAL_SHA256 = {
    "logo-agoga-belo.png": "5d113f631930dd1011f35b972c022e4303bc3adf6fe75954585c827e3329cb07",
    "logo-agoga-kvadrat.png": "929608161760be55a699a86c79f1862d9558be6ba8a564dec176c1edc203ffca",
}
DENSITY = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
FONT = Path("C:/Windows/Fonts/segoeui.ttf")
FONT_SHA256 = "704eada12961a27fd271f7d3b09e2066520e758390c1776744eff430fee30f6e"
BANNER_REL = "drawable-xhdpi/banner.png"

BANNER_SIZE = (320, 180)
BANNER_MARK_WIDTH = 208
BANNER_MARK_TOP = 50
BANNER_TEXT = "TV Finder"
BANNER_TEXT_PX = 26
BANNER_TEXT_GAP = 18
BANNER_TEXT_COLOR = (226, 227, 226, 255)  # #E2E3E2
ICON_CANVAS_DP = 108
ICON_MARK_DP = 56
LEGACY_DP = 48
SETTINGS_LOGO_DP = 20
SPLASH_CANVAS_DP = 288
SPLASH_MARK_DP = 150  # pretpostavka do Sallyne potvrde (#152); unutar kruga od 192 dp
SPLASH_DENSITIES = ("mdpi", "hdpi", "xhdpi")


@dataclass
class BuildResult:
    written: list[str] = field(default_factory=list)
    skipped: dict[str, str] = field(default_factory=dict)


def verify_sources(src: Path) -> None:
    for name, digest in OFFICIAL_SHA256.items():
        actual = hashlib.sha256((src / name).read_bytes()).hexdigest()
        if actual != digest:
            sys.exit(f"Izvor {name} nije zvanični fajl (SHA-256 se ne poklapa); resursi se ne prave.")


def mark(src: Path) -> Image.Image:
    wm = Image.open(src / "logo-agoga-belo.png").convert("RGBA")
    return wm.crop(wm.getchannel("A").getbbox())  # 418x81, samo obrezivanje providne ivice


def scaled_to_width(img: Image.Image, width: int) -> Image.Image:
    return img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)


def scaled_to_height(img: Image.Image, height: int) -> Image.Image:
    return img.resize((round(img.width * height / img.height), height), Image.LANCZOS)


def font_problem() -> str:
    """Prazno ako je font tačno onaj sa odobrene skice; inače razlog zašto se baner ne pravi."""
    if not FONT.is_file():
        return f"nema fonta {FONT.name} (Segoe UI sa Windows-a)"
    if hashlib.sha256(FONT.read_bytes()).hexdigest() != FONT_SHA256:
        return f"font {FONT.name} nije isti fajl kao na odobrenoj skici (SHA-256 se razlikuje)"
    return ""


def make_banner(wm: Image.Image) -> Image.Image:
    out = Image.new("RGBA", BANNER_SIZE, (0, 0, 0, 255))
    logo = scaled_to_width(wm, BANNER_MARK_WIDTH)
    out.alpha_composite(logo, ((BANNER_SIZE[0] - logo.width) // 2, BANNER_MARK_TOP))
    draw = ImageDraw.Draw(out)
    font = ImageFont.truetype(str(FONT), BANNER_TEXT_PX)
    width = draw.textlength(BANNER_TEXT, font=font)
    draw.text(((BANNER_SIZE[0] - width) / 2, BANNER_MARK_TOP + logo.height + BANNER_TEXT_GAP),
              BANNER_TEXT, font=font, fill=BANNER_TEXT_COLOR)
    return out.convert("RGB")


def foreground(wm: Image.Image, scale: float) -> Image.Image:
    size = round(ICON_CANVAS_DP * scale)
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    logo = scaled_to_width(wm, round(ICON_MARK_DP * scale))
    out.alpha_composite(logo, ((size - logo.width) // 2, (size - logo.height) // 2))
    return out


def splash_icon(wm: Image.Image, scale: float) -> Image.Image:
    size = round(SPLASH_CANVAS_DP * scale)
    width = round(SPLASH_MARK_DP * scale)
    if width > wm.width:
        sys.exit(f"splash_icon bi tražio uvećanje znaka ({width} > {wm.width} px); ta gustina se ne pravi.")
    out = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    logo = scaled_to_width(wm, width)
    out.alpha_composite(logo, ((size - logo.width) // 2, (size - logo.height) // 2))
    return out


def save(img: Image.Image, out_root: Path, rel: str, written: list[str]) -> None:
    path = out_root / rel
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path, format="PNG", optimize=True)
    written.append(rel)


def build(src: Path = BRAND, out_root: Path = RES, banner: bool = True) -> BuildResult:
    verify_sources(src)
    wm = mark(src)
    square = Image.open(src / "logo-agoga-kvadrat.png").convert("RGBA")
    result = BuildResult()
    written = result.written
    problem = font_problem() if banner else "baner nije tražen"
    if problem:
        result.skipped[BANNER_REL] = problem
    else:
        save(make_banner(wm), out_root, BANNER_REL, written)
    for density in SPLASH_DENSITIES:
        save(splash_icon(wm, DENSITY[density]), out_root, f"drawable-{density}/splash_icon.png", written)
    for density, scale in DENSITY.items():
        save(foreground(wm, scale), out_root, f"mipmap-{density}/ic_launcher_foreground.png", written)
        legacy = round(LEGACY_DP * scale)
        save(square.resize((legacy, legacy), Image.LANCZOS), out_root, f"mipmap-{density}/ic_launcher.png", written)
        save(scaled_to_height(wm, round(SETTINGS_LOGO_DP * scale)), out_root, f"drawable-{density}/logo_agoga.png", written)
    return result


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    result = build()
    for rel in result.written:
        print(f"napravljeno: app/src/main/res/{rel}")
    for rel, reason in result.skipped.items():
        print(f"PRESKOČENO: app/src/main/res/{rel} ({reason}); ostaje onaj iz repozitorijuma")
