"""KEY-01 i KEY-02: test same skripte tools/check-secrets.py (priča 0.2).

Pokretanje iz korena projekta:  python -m unittest discover -s tools/tests -v
Lažni ključevi se sklapaju u toku testa, da ovaj fajl sam ne bi bio pogodak.
"""
import os
import subprocess
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path

SCRIPT = Path(__file__).resolve().parents[1] / "check-secrets.py"

# Oblik pravog ključa, sklopljen u toku testa (nikad ceo u izvornom kodu).
FAKE_ANTHROPIC = "sk-" + "ant-" + "api03-" + "A1b2C3d4E5f6G7h8I9j0" * 4
FAKE_JWT = "ey" + "JhbGciOiJIUzI1NiJ9." + "ey" + "JhdWQiOiIxMjM0NTY3ODkwIn0." + "Zm9vYmFyYmF6cXV4cXV1eA"
# Konvencija iz test plana §4.6: lažni ključ sa oznakom NOTREAL.
FAKE_NOTREAL = "test-anthropic-key-" + "NOTREAL" + "-0000WXYZ"


def run(*args, cwd):
    return subprocess.run(
        [sys.executable, "-I", str(SCRIPT), *args],
        cwd=cwd, capture_output=True, text=True, encoding="utf-8",
    )


def git(cwd, *args):
    subprocess.run(
        ["git", "-c", "user.name=test", "-c", "user.email=test@example.invalid",
         "-c", "commit.gpgsign=false", *args],
        cwd=cwd, check=True, capture_output=True,
    )


class CheckSecretsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        git(self.root, "init", "-q")
        (self.root / "README.md").write_text("Ključ se zove sk-ant- ili eyJ, ali ovo nije ključ.\n", encoding="utf-8")
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "init")

    def tearDown(self):
        self.tmp.cleanup()

    def test_KEY01_cleanRepositoryPasses(self):
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_KEY01_anthropicKeyInUntrackedFileFails(self):
        (self.root / "notes.txt").write_text(f"key={FAKE_ANTHROPIC}\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("notes.txt", r.stdout)
        self.assertNotIn(FAKE_ANTHROPIC, r.stdout + r.stderr, "skripta ne sme da ispiše ceo ključ")

    def test_KEY01_jwtInTrackedFileFails(self):
        (self.root / "Config.kt").write_text(f'val token = "{FAKE_JWT}"\n', encoding="utf-8")
        git(self.root, "add", "-A")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("Config.kt", r.stdout)

    def test_KEY01_keyOnlyInGitHistoryFails(self):
        f = self.root / "old.txt"
        f.write_text(FAKE_ANTHROPIC + "\n", encoding="utf-8")
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "oops")
        f.unlink()
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "remove")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("git log", r.stdout)

    def test_KEY01_signingPasswordInProjectFileFails(self):
        (self.root / "gradle.properties").write_text("tvfinder.release." + "storePassword=hunter2\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_KEY01_signingPlaceholderInDocsPasses(self):
        (self.root / "README.md").write_text("tvfinder.release.storePassword=<vaša lozinka>\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_KEY01_notrealFixtureInTreeIsAllowed(self):
        (self.root / "fixture.json").write_text(f'{{"key": "{FAKE_NOTREAL}"}}\n', encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def _apk(self, name, payload: bytes):
        apk = self.root / name
        with zipfile.ZipFile(apk, "w", compression=zipfile.ZIP_DEFLATED) as z:
            z.writestr("AndroidManifest.xml", b"\x03\x00\x08\x00binary")
            z.writestr("classes.dex", b"dex\n035\x00" + payload)
        return apk

    def test_KEY02_cleanApkPasses(self):
        apk = self._apk("clean.apk", b"nothing to see")
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_KEY02_apkWithNotrealFails(self):
        apk = self._apk("notreal.apk", FAKE_NOTREAL.encode())
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("classes.dex", r.stdout)

    def test_KEY02_apkWithAnthropicKeyFails(self):
        apk = self._apk("ant.apk", FAKE_ANTHROPIC.encode())
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_KEY02_apkWithJwtFails(self):
        apk = self._apk("jwt.apk", FAKE_JWT.encode())
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_KEY02_missingApkIsAnError(self):
        r = run("--root", str(self.root), "--apk", str(self.root / "nema.apk"), cwd=self.root)
        self.assertEqual(2, r.returncode, r.stdout + r.stderr)


if __name__ == "__main__":
    unittest.main()
