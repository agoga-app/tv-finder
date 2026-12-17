"""Priča 0.1a: test skripte tools/make_brand_assets.py i gotovih resursa u app/src/main/res.

Pokretanje iz korena projekta:  python -m unittest discover -s tools/tests -v
Treba Pillow (alat za pravljenje resursa; nije zavisnost aplikacije).
"""
import hashlib
import importlib.util
import tempfile
import unittest
from pathlib import Path

from PIL import Image, ImageChops

ROOT = Path(__file__).resolve().parents[2]
BRAND = ROOT / "docs" / "00-izvor" / "brand"
RES = ROOT / "app" / "src" / "main" / "res"
SCRIPT = ROOT / "tools" / "make_brand_assets.py"

# Zvanični fajlovi (Boby #130); ako se promene, ovaj test i resursi se namerno obnavljaju.
OFFICIAL_SHA256 = {
    "logo-agoga-belo.png": "5d113f631930dd1011f35b972c022e4303bc3adf6fe75954585c827e3329cb07",
    "logo-agoga-kvadrat.png": "929608161760be55a699a86c79f1862d9558be6ba8a564dec176c1edc203ffca",
}
DENSITY = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
MARK_RATIO = 418 / 81  # znak obrezan na ivicu providnog dela


def load_script():
    spec = importlib.util.spec_from_file_location("make_brand_assets", SCRIPT)
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod


def white_bbox(img: Image.Image, threshold=128):
    """Okvir svetlih piksela (znak i tekst su beli/svetli na crnom ili providnom)."""
    rgba = img.convert("RGBA")
    lum = rgba.convert("L")
    alpha = rgba.getchannel("A")
    mask = ImageChops.multiply(lum.point(lambda v: 255 if v >= threshold else 0), alpha.point(lambda a: 255 if a >= 128 else 0))
    return mask.getbbox()


def is_grayscale(img: Image.Image, tolerance=2) -> bool:
    rgb = img.convert("RGBA")
    for r, g, b, a in rgb.getdata():
        if a and (abs(r - g) > tolerance or abs(g - b) > tolerance or abs(r - b) > tolerance):
            return False
    return True


class BrandAssetsTest(unittest.TestCase):
    def test_official_sources_are_unchanged(self):
        for name, digest in OFFICIAL_SHA256.items():
            self.assertEqual(digest, hashlib.sha256((BRAND / name).read_bytes()).hexdigest(), name)

    def test_generator_reproduces_committed_resources(self):
        # Ponovljivost (kriterijum 0.1a): skripta iz zvaničnih fajlova pravi tačno iste piksele kao u repozitorijumu.
        mod = load_script()
        with tempfile.TemporaryDirectory() as tmp:
            written = mod.build(BRAND, Path(tmp))
            self.assertTrue(written)
            for rel in written:
                committed = RES / rel
                self.assertTrue(committed.is_file(), f"nema {rel} u app/src/main/res")
                a = Image.open(Path(tmp) / rel).convert("RGBA")
                b = Image.open(committed).convert("RGBA")
                self.assertEqual(a.size, b.size, rel)
                self.assertIsNone(ImageChops.difference(a, b).getbbox(alpha_only=False), f"{rel} se razlikuje od izlaza skripte")

    def test_banner_is_320x180_black_with_mark_208px(self):
        banner = Image.open(RES / "drawable-xhdpi" / "banner.png")
        self.assertEqual((320, 180), banner.size)
        rgb = banner.convert("RGB")
        # Sigurna ivica 24 px: ništa osim čiste crne (BRAND.md §1).
        for x in range(320):
            for y in list(range(24)) + list(range(156, 180)):
                self.assertEqual((0, 0, 0), rgb.getpixel((x, y)), f"piksel ({x},{y}) u sigurnoj ivici")
        for y in range(180):
            for x in list(range(24)) + list(range(296, 320)):
                self.assertEqual((0, 0, 0), rgb.getpixel((x, y)), f"piksel ({x},{y}) u sigurnoj ivici")
        mark = rgb.crop((0, 0, 320, 100))  # znak je u gornjem delu, tekst ispod y=108
        left, top, right, bottom = white_bbox(mark)
        self.assertAlmostEqual(208, right - left, delta=2)
        self.assertAlmostEqual(50, top, delta=2)
        self.assertAlmostEqual(160, (left + right) / 2, delta=1.5)
        self.assertAlmostEqual(MARK_RATIO, (right - left) / (bottom - top), delta=0.25)
        self.assertTrue(is_grayscale(banner), "znak i tekst ne smeju biti prebojeni")

    def test_adaptive_foreground_in_every_density_inside_safe_zone(self):
        for density, scale in DENSITY.items():
            fg = Image.open(RES / f"mipmap-{density}" / "ic_launcher_foreground.png")
            canvas = round(108 * scale)
            self.assertEqual((canvas, canvas), fg.size, density)
            self.assertEqual("RGBA", fg.mode, density)
            self.assertEqual(0, fg.getpixel((0, 0))[3], f"{density}: pozadina foreground-a mora biti providna")
            left, top, right, bottom = white_bbox(fg)
            self.assertAlmostEqual(56 * scale, right - left, delta=2, msg=density)
            # Ceo znak unutar kruga sigurne zone od 66 dp (poluprečnik 33 dp oko centra).
            c, r = canvas / 2, 33 * scale
            for (x, y) in [(left, top), (right, top), (left, bottom), (right, bottom)]:
                self.assertLessEqual(((x - c) ** 2 + (y - c) ** 2) ** 0.5, r + 1, f"{density}: ugao znaka van sigurne zone")
            self.assertTrue(is_grayscale(fg), density)

    def test_legacy_icon_is_official_square_scaled(self):
        for density, scale in DENSITY.items():
            icon = Image.open(RES / f"mipmap-{density}" / "ic_launcher.png")
            self.assertEqual((round(48 * scale),) * 2, icon.size, density)

    def test_settings_logo_is_20dp_high_in_every_density(self):
        for density, scale in DENSITY.items():
            logo = Image.open(RES / f"drawable-{density}" / "logo_agoga.png")
            self.assertEqual(round(20 * scale), logo.height, density)
            self.assertAlmostEqual(MARK_RATIO, logo.width / logo.height, delta=0.1, msg=density)
            self.assertTrue(is_grayscale(logo), density)

    def test_script_refuses_changed_source(self):
        mod = load_script()
        with tempfile.TemporaryDirectory() as tmp:
            src = Path(tmp) / "brand"
            src.mkdir()
            for name in OFFICIAL_SHA256:
                (src / name).write_bytes((BRAND / name).read_bytes())
            with Image.open(src / "logo-agoga-belo.png") as im:
                im.convert("RGBA").transpose(Image.FLIP_LEFT_RIGHT).save(src / "logo-agoga-belo.png")
            with self.assertRaises(SystemExit):
                mod.build(src, Path(tmp) / "out")


if __name__ == "__main__":
    unittest.main()
