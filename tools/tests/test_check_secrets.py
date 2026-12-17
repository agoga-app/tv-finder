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


def run(*args, cwd, gradle_properties=None):
    # Testovi nikad ne čitaju pravi ~/.gradle/gradle.properties: uvek se daje privremena putanja.
    props = gradle_properties or (Path(cwd) / "nema-gradle.properties")
    return subprocess.run(
        [sys.executable, "-I", str(SCRIPT), "--gradle-properties", str(props), *args],
        cwd=cwd, capture_output=True, text=True, encoding="utf-8",
    )


# Lažna lozinka za potpis, sklopljena u toku testa; nikad ne sme da se pojavi u izlazu skripte.
FAKE_PASSWORD = "Tv" + "Finder" + "-" + "Lozinka" + "-7319"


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
        (self.root / "gradle.properties").write_text("tvfinder.release." + "storePassword=hunter2-lozinka\n", encoding="utf-8")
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


    # --- Ispravke posle pregleda 0.2a (Recenzent #119, Murat #122) ---

    def test_review_N1_utf16leFileFails(self):
        (self.root / "ps.txt").write_bytes(b"\xff\xfe" + f"key={FAKE_ANTHROPIC}\r\n".encode("utf-16-le"))
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("ps.txt", r.stdout)

    def test_review_N1_utf16beFileWithoutBomFails(self):
        (self.root / "be.txt").write_bytes(f"token {FAKE_JWT}\n".encode("utf-16-be"))
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_murat_N2_keyOnlyInCommitMessageFails(self):
        (self.root / "a.txt").write_text("a\n", encoding="utf-8")
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", f"privremeno {FAKE_ANTHROPIC}")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("poruka commita", r.stdout)

    def test_review_S2_keyInCommittedBinaryFileFails(self):
        f = self.root / "blob.bin"
        f.write_bytes(b"\x00\x01\x02" + FAKE_ANTHROPIC.encode() + b"\x00")
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "binary")
        f.unlink()
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "remove")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_review_S2_gitErrorIsNotOk(self):
        not_repo = Path(tempfile.mkdtemp())  # van svakog git repozitorijuma
        self.addCleanup(lambda: __import__("shutil").rmtree(not_repo))
        r = run("--root", str(not_repo), cwd=self.root)
        self.assertEqual(2, r.returncode, r.stdout + r.stderr)

    def test_review_S2_repositoryWithoutCommitsIsOk(self):
        empty = self.root / "prazan"
        empty.mkdir()
        git(empty, "init", "-q")
        r = run("--root", str(empty), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_review_N3_passwordWithColonSeparatorFails(self):
        (self.root / "notes.properties").write_text("tvfinder.release." + "keyPassword: hunter2-lozinka\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def _props(self, password=FAKE_PASSWORD):
        props = self.root.parent / (self.root.name + "-gradle.properties")
        props.write_text(
            "org.gradle.jvmargs=-Xmx2g\n"
            f"tvfinder.release.storePassword={password}\n"
            f"tvfinder.release.keyPassword : {password}\n",
            encoding="utf-8",
        )
        self.addCleanup(props.unlink)
        return props

    def test_review_N3_realPasswordInTreeFailsAndIsNeverPrinted(self):
        (self.root / "KOMUNIKACIJA.md").write_text(f"Lozinka je {FAKE_PASSWORD}, zapamti.\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root, gradle_properties=self._props())
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("KOMUNIKACIJA.md", r.stdout)
        out = r.stdout + r.stderr
        for i in range(4, len(FAKE_PASSWORD) + 1):
            self.assertNotIn(FAKE_PASSWORD[:i], out, "lozinka se ne ispisuje ni delimično")

    def test_review_N3_realPasswordInHistoryFails(self):
        f = self.root / "old.txt"
        f.write_text(FAKE_PASSWORD + "\n", encoding="utf-8")
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "x")
        f.unlink()
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", "y")
        r = run("--root", str(self.root), cwd=self.root, gradle_properties=self._props())
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertNotIn(FAKE_PASSWORD, r.stdout + r.stderr)

    def test_review_N3_realPasswordInApkAsUtf16Fails(self):
        apk = self._apk("pw.apk", b"")
        with zipfile.ZipFile(apk, "a") as z:
            z.writestr("res/xml/x.xml", FAKE_PASSWORD.encode("utf-16-le"))
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root, gradle_properties=self._props())
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertNotIn(FAKE_PASSWORD, r.stdout + r.stderr)

    def test_review_N3_realPasswordInBuildDirFails(self):
        build = self.root.parent / (self.root.name + "-build")
        (build / "intermediates" / "signing").mkdir(parents=True)
        (build / "intermediates" / "signing" / "config.json").write_text(
            f'{{"storePassword":"{FAKE_PASSWORD}"}}', encoding="utf-8")
        self.addCleanup(lambda: __import__("shutil").rmtree(build))
        r = run("--root", str(self.root), "--dir", str(build), cwd=self.root, gradle_properties=self._props())
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("config.json", r.stdout)
        self.assertNotIn(FAKE_PASSWORD, r.stdout + r.stderr)

    def test_review_N3_noGradlePropertiesIsSkippedWithMessage(self):
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)
        self.assertIn("preskočen", r.stdout)

    def test_review_N3_shortPasswordIsSkippedNotPrinted(self):
        r = run("--root", str(self.root), cwd=self.root, gradle_properties=self._props("abc12"))
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)
        self.assertIn("prekratk", r.stdout)
        self.assertNotIn("abc12", r.stdout + r.stderr)

    def test_review_N2_keyInUtf16BinaryManifestFails(self):
        apk = self.root / "manifest16.apk"
        with zipfile.ZipFile(apk, "w", compression=zipfile.ZIP_DEFLATED) as z:
            z.writestr("AndroidManifest.xml", b"\x03\x00\x08\x00\x01" + FAKE_ANTHROPIC.encode("utf-16-le"))
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)
        self.assertIn("AndroidManifest.xml", r.stdout)

    def test_review_N2_notrealUtf16InResourcesFails(self):
        apk = self.root / "arsc16.apk"
        with zipfile.ZipFile(apk, "w") as z:
            z.writestr("resources.arsc", b"\x02\x00\x0c\x00" + FAKE_NOTREAL.encode("utf-16-le"))
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_review_S3_bareEyjInImageIsNotAHit(self):
        apk = self.root / "img.apk"
        with zipfile.ZipFile(apk, "w") as z:
            z.writestr("res/drawable/a.png", b"\x89PNG\r\n\x1a\n" + b"..eyJ..")
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(0, r.returncode, r.stdout + r.stderr)

    def test_review_S3_bareEyjInDexIsAHit(self):
        apk = self._apk("eyj.apk", b"prefix eyJ suffix")
        r = run("--root", str(self.root), "--apk", str(apk), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)

    def test_review_S1_base64PrefixOfAnthropicKeyFails(self):
        import base64
        encoded = base64.b64encode(("x" + FAKE_ANTHROPIC).encode()).decode()
        (self.root / "b64.txt").write_text(encoded + "\n", encoding="utf-8")
        r = run("--root", str(self.root), cwd=self.root)
        self.assertEqual(1, r.returncode, r.stdout + r.stderr)


if __name__ == "__main__":
    unittest.main()
