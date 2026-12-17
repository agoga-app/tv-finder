"""Provera tajni za TV Finder (priča 0.2, KEY-01 i KEY-02, AD-1, AD-14).

Traži ključeve i lozinku za potpisivanje na ovim mestima:
  1. radno stablo: svi fajlovi koje git prati, plus novi fajlovi koji nisu u .gitignore;
  2. istorija: `git log -p --text --all` (i binarni fajlovi) i poruke svih commitova;
  3. gotov APK (opcija --apk): svaki raspakovan fajl iz APK-a;
  4. folder po izboru (opcija --dir), npr. app/build posle prvog potpisanog builda.

Svaki sadržaj se gleda u UTF-8 i u UTF-16 (LE i BE): PowerShell 5 piše UTF-16, a aapt2
tako čuva stringove binarnog AndroidManifest.xml (Recenzent #119 N1, N2; Murat #122 N1).

U stablu, istoriji i folderu traži se OBLIK ključa, a ne goli tekst, jer dokumenti tima
pominju „sk-ant-“ i „eyJ“ kao primere:
  - Anthropic ključ: sk-ant- pa najmanje 20 znakova base64url;
  - Anthropic ključ u base64 (tri moguća poravnanja prefiksa sk-ant-);
  - JWT (TMDB token): tri dela eyJ... razdvojena tačkom;
  - lozinka za potpisivanje upisana uz ime svojstva (tvfinder.release.*Password sa = ili :), sa
    vrednošću od najmanje 8 znakova, osim mesta za vrednost u dokumentaciji (<...>, {...}, $...).
U APK-u se traži goli tekst sk-ant-, NOTREAL (lažni ključevi iz testova ne smeju u aplikaciju)
i base64 prefiks; eyJ kao goli tekst samo u dex, arsc, xml, assets, json i properties fajlovima,
a u ostalim (slike i slično) samo oblik JWT-a, da slučajni bajtovi ne prave lažne pogotke.

Stvarna lozinka za potpisivanje: ako ~/.gradle/gradle.properties (ili --gradle-properties)
ima tvfinder.release.storePassword ili keyPassword, vrednosti se čitaju samo u memoriji i traže
kao tačni bajtovi svuda gde i ostalo. Vrednost se nikad ne ispisuje, ni delimično; kraća od
8 znakova se ne traži (previše lažnih pogodaka), uz poruku.

Pogodak oblika ključa ispisuje se skraćen (prvih 10 znakova), da skripta sama ne prepiše ključ.

Poznate granice (namerno se ne jure; to je posao pregleda koda):
  - ključ prelomljen u više redova ili sklopljen iz delova („sk-ant-“ + „api03-…“);
  - ključ kodiran drugačije osim base64 prefiksa (hex, ceo base64 JWT-a, šifrovano);
  - ključ unutar kompresovanog fajla u gitu (zip, jar);
  - ignorisani fajlovi (local.properties, secrets.*, build/) se ne pretražuju, osim preko --dir;
    ako build ubaci nešto iz njih u aplikaciju, to hvata provera APK-a.

Izlaz: 0 = ništa nije nađeno, 1 = nađen pogodak, 2 = greška (nema APK-a, foldera, git ne radi).

Primeri:
  python tools/check-secrets.py
  python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk
  python tools/check-secrets.py --dir app/build
"""
import argparse
import os
import re
import subprocess
import sys
import zipfile
from pathlib import Path

MIN_PASSWORD_LENGTH = 8

# Base64 oblici prefiksa „sk-ant-“ za tri moguća poravnanja (Recenzent #119, S1).
# Sklapaju se iz base64 kodiranja, da ova skripta sama ne sadrži obrazac; posle prefiksa mora da sledi
# još najmanje 20 base64 znakova (pravi kodiran ključ), pa pominjanje prefiksa u dokumentima nije pogodak.
def _b64_prefixes() -> list[bytes]:
    import base64
    out = []
    for pad in (b"", b"x", b"xx"):
        enc = base64.b64encode(pad + b"sk-ant-" + b"xxx")
        start = {b"": 0, b"x": 2, b"xx": 3}[pad]
        out.append(enc[start:start + 8])
    return out


B64_PREFIX = re.compile(b"(?:" + b"|".join(re.escape(x) for x in _b64_prefixes()) + rb")[A-Za-z0-9+/]{20,}")

TREE_PATTERNS = {
    "Anthropic ključ": re.compile(rb"sk-ant-[A-Za-z0-9_\-]{20,}"),
    "Anthropic ključ u base64": B64_PREFIX,
    "JWT (TMDB token)": re.compile(rb"eyJ[A-Za-z0-9_\-]{8,}\.eyJ[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}"),
    # Ime svojstva, pa = ili :, pa vrednost od najmanje 8 znakova koja nije mesto za vrednost (<...>, {...}, $...).
    "lozinka za potpisivanje": re.compile(
        rb"tvfinder\.release\.(?:storePassword|keyPassword)[ \t]*[=:][ \t]*[^\s<{$\"'`][^\s\"'`]{7,}"),
}

APK_PATTERNS_EVERYWHERE = {
    "sk-ant-": re.compile(rb"sk-ant-"),
    "NOTREAL": re.compile(rb"NOTREAL"),
    "Anthropic ključ u base64": B64_PREFIX,
    "JWT (TMDB token)": TREE_PATTERNS["JWT (TMDB token)"],
}
APK_BARE_EYJ = re.compile(rb"eyJ")
APK_TEXT_ENTRY = re.compile(
    r"(^classes\d*\.dex$|^resources\.arsc$|\.xml$|^assets/|\.json$|\.properties$|\.txt$|\.kotlin_builtins$)")


class GitError(Exception):
    pass


def short(match: bytes) -> str:
    text = match.decode("utf-8", errors="replace")
    return text[:10] + "…"


def views(data: bytes):
    """UTF-8 sadržaj, pa isti sadržaj pročitan kao UTF-16 LE i BE (oba poravnanja), ako ima nultih bajtova."""
    yield data
    if b"\x00" not in data:
        return
    for codec in ("utf-16-le", "utf-16-be"):
        for offset in (0, 1):
            yield data[offset:].decode(codec, errors="ignore").encode("utf-8", errors="ignore")


def password_hits(data: bytes, passwords: list[bytes]) -> bool:
    for view in views(data):
        if any(p in view for p in passwords):
            return True
    return False


def git(root: Path, *args: str) -> bytes:
    r = subprocess.run(["git", *args], cwd=root, capture_output=True)
    if r.returncode != 0:
        raise GitError(f"git {' '.join(args[:2])} nije uspeo (izlaz {r.returncode})")
    return r.stdout


def has_commits(root: Path) -> bool:
    r = subprocess.run(["git", "rev-parse", "--verify", "-q", "HEAD"], cwd=root, capture_output=True)
    return r.returncode == 0


def scan_bytes(data: bytes, where: str, passwords: list[bytes], by_line: bool = True) -> list[str]:
    hits = []
    for view in views(data):
        lines = view.splitlines() if by_line else [view]
        for line_no, line in enumerate(lines, start=1):
            for label, pattern in TREE_PATTERNS.items():
                for m in pattern.finditer(line):
                    loc = f"{where}:{line_no}" if by_line else where
                    hits.append(f"{loc}: {label} ({short(m.group(0))})")
    if passwords and password_hits(data, passwords):
        hits.append(f"{where}: stvarna lozinka za potpisivanje iz ~/.gradle/gradle.properties")
    return sorted(set(hits))


def scan_tree(root: Path, passwords: list[bytes]) -> list[str]:
    hits = []
    files = git(root, "ls-files", "-z", "--cached", "--others", "--exclude-standard").split(b"\0")
    for name in sorted({f for f in files if f}):
        path = root / name.decode("utf-8", errors="replace")
        if path.is_file():
            hits += scan_bytes(path.read_bytes(), f"stablo: {path.relative_to(root)}", passwords)
    return hits


def scan_history(root: Path, passwords: list[bytes]) -> list[str]:
    if not has_commits(root):
        return []
    hits = []
    log = git(root, "log", "-p", "--text", "--all", "--no-color", "--no-ext-diff", "--format=commit %H")
    commit = "?"
    added = []

    def flush():
        if added:
            hits.extend(scan_bytes(b"\n".join(added), f"git log: commit {commit}", passwords, by_line=False))
            added.clear()

    for line in log.splitlines():
        if line.startswith(b"commit ") and len(line) == 47:
            flush()
            commit = line[7:19].decode()
        elif line.startswith(b"+") and not line.startswith(b"+++"):
            added.append(line[1:])
    flush()
    messages = git(root, "log", "--all", "--format=%h%x00%B%x01")
    for record in messages.split(b"\x01"):
        if b"\x00" not in record:
            continue
        sha, body = record.split(b"\x00", 1)
        hits += scan_bytes(body, f"git log: poruka commita {sha.strip().decode()}", passwords, by_line=False)
    return hits


def scan_apk(apk: Path, passwords: list[bytes]) -> list[str]:
    hits = []
    with zipfile.ZipFile(apk) as z:
        for info in z.infolist():
            if info.is_dir():
                continue
            data = z.read(info)
            where = f"apk: {apk.name}!{info.filename}"
            found = set()
            for view in views(data):
                for label, pattern in APK_PATTERNS_EVERYWHERE.items():
                    if pattern.search(view):
                        found.add(label)
                if APK_TEXT_ENTRY.search(info.filename) and APK_BARE_EYJ.search(view):
                    found.add("eyJ")
            hits += [f"{where}: {label}" for label in sorted(found)]
            if passwords and password_hits(data, passwords):
                hits.append(f"{where}: stvarna lozinka za potpisivanje iz ~/.gradle/gradle.properties")
    return hits


def scan_dir(folder: Path, passwords: list[bytes]) -> list[str]:
    hits = []
    for path in sorted(p for p in folder.rglob("*") if p.is_file()):
        data = path.read_bytes()
        where = f"folder: {path.relative_to(folder)}"
        hits += scan_bytes(data, where, passwords, by_line=False)
        if zipfile.is_zipfile(path) and path.suffix in {".apk", ".aab", ".jar", ".zip"}:
            hits += scan_apk(path, passwords)
    return hits


def parse_properties(text: str) -> dict[str, str]:
    """Dovoljan čitač .properties formata: ključ, pa =, : ili razmak, pa vrednost."""
    props = {}
    for raw in text.splitlines():
        line = raw.strip()
        if not line or line[0] in "#!":
            continue
        m = re.match(r"([^=:\s]+)\s*[=:\s]\s*(.*)$", line)
        if m:
            props[m.group(1)] = m.group(2).strip()
    return props


def signing_passwords(path: Path) -> tuple[list[bytes], str]:
    """Vraća lozinke kao bajtove (UTF-8) i poruku bez ijednog dela vrednosti."""
    if not path.is_file():
        return [], f"provera stvarne lozinke preskočena: nema {path.name} sa svojstvima tvfinder.release.*"
    props = parse_properties(path.read_text(encoding="utf-8", errors="replace"))
    values = {props.get(k) for k in ("tvfinder.release.storePassword", "tvfinder.release.keyPassword")}
    values = {v for v in values if v}
    if not values:
        return [], "provera stvarne lozinke preskočena: u gradle.properties nema tvfinder.release.*Password"
    usable = sorted({v for v in values if len(v) >= MIN_PASSWORD_LENGTH})
    note = "stvarna lozinka za potpisivanje se traži (vrednost se ne ispisuje)"
    if len(usable) < len(values):
        note += f"; lozinka kraća od {MIN_PASSWORD_LENGTH} znakova je prekratka za traženje i preskočena je"
    return [v.encode("utf-8") for v in usable], note


def default_gradle_properties() -> Path:
    home = os.environ.get("GRADLE_USER_HOME") or str(Path.home() / ".gradle")
    return Path(home) / "gradle.properties"


def main() -> int:
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--root", default=str(Path(__file__).resolve().parent.parent),
                   help="koren git repozitorijuma (podrazumevano: koren projekta)")
    p.add_argument("--apk", action="append", default=[], help="gotov APK za proveru; može više puta")
    p.add_argument("--dir", action="append", default=[], help="folder za proveru (npr. app/build); može više puta")
    p.add_argument("--gradle-properties", default=None,
                   help="fajl sa lozinkama za potpis (podrazumevano ~/.gradle/gradle.properties)")
    a = p.parse_args()

    root = Path(a.root).resolve()
    for apk in a.apk:
        if not Path(apk).is_file():
            print(f"GREŠKA: nema APK-a {apk}", file=sys.stderr)
            return 2
    for folder in a.dir:
        if not Path(folder).is_dir():
            print(f"GREŠKA: nema foldera {folder}", file=sys.stderr)
            return 2

    props_path = Path(a.gradle_properties) if a.gradle_properties else default_gradle_properties()
    passwords, note = signing_passwords(props_path)
    print(note)

    try:
        hits = scan_tree(root, passwords) + scan_history(root, passwords)
    except GitError as e:
        print(f"GREŠKA: {e}; proveri --root ({root})", file=sys.stderr)
        return 2
    for apk in a.apk:
        hits += scan_apk(Path(apk), passwords)
    for folder in a.dir:
        hits += scan_dir(Path(folder), passwords)

    if hits:
        print(f"NAĐENO {len(hits)}:")
        for h in hits:
            print("  " + h)
        return 1
    parts = ["radno stablo", "git log -p i poruke commitova"]
    if a.apk:
        parts.append(f"{len(a.apk)} APK")
    if a.dir:
        parts.append(f"{len(a.dir)} folder")
    print(f"OK: ništa nije nađeno ({', '.join(parts)}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
