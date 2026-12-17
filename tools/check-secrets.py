"""Provera tajni za TV Finder (priča 0.2, KEY-01 i KEY-02, AD-1, AD-14).

Traži ključeve na tri mesta:
  1. radno stablo: svi fajlovi koje git prati, plus novi fajlovi koji nisu u .gitignore;
  2. istorija: `git log -p --all` (ključ obrisan iz stabla ostaje u istoriji);
  3. gotov APK (opcija --apk): svaki raspakovan fajl iz APK-a.

U stablu i istoriji traži se OBLIK ključa, a ne goli tekst, jer dokumenti tima
pominju „sk-ant-“ i „eyJ“ kao primere:
  - Anthropic ključ: sk-ant- pa najmanje 20 znakova base64url;
  - JWT (TMDB token): tri dela eyJ... razdvojena tačkom;
  - lozinka za potpisivanje upisana u fajl projekta (tvfinder.release.*Password=...),
    osim mesta za vrednost u dokumentaciji (vrednost počinje sa „<“).
U APK-u se traži i goli tekst: sk-ant-, eyJ i NOTREAL (lažni ključevi iz testova
ne smeju da završe u aplikaciji).

Pogodak se ispisuje skraćen (prvih 10 znakova), da skripta sama ne bi prepisala ključ.
Izlaz: 0 = ništa nije nađeno, 1 = nađen pogodak, 2 = greška u pozivu (npr. nema APK-a).

Primeri:
  python tools/check-secrets.py
  python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
"""
import argparse
import re
import subprocess
import sys
import zipfile
from pathlib import Path

TREE_PATTERNS = {
    "Anthropic ključ": re.compile(rb"sk-ant-[A-Za-z0-9_\-]{20,}"),
    "JWT (TMDB token)": re.compile(rb"eyJ[A-Za-z0-9_\-]{8,}\.eyJ[A-Za-z0-9_\-]{8,}\.[A-Za-z0-9_\-]{8,}"),
    "lozinka za potpisivanje": re.compile(
        rb"tvfinder\.release\.(?:storePassword|keyPassword)\s*=[ \t]*(?!<)[^\s]+"),
}

APK_PATTERNS = {
    "sk-ant-": re.compile(rb"sk-ant-"),
    "eyJ": re.compile(rb"eyJ"),
    "NOTREAL": re.compile(rb"NOTREAL"),
}

# Ova skripta i njen test sadrže obrasce, ali ne i ključeve; ipak ih ne preskačemo:
# obrasci su napisani tako da sami sebe ne pogađaju.


def short(match: bytes) -> str:
    text = match.decode("utf-8", errors="replace")
    return text[:10] + "…"


def git(root: Path, *args: str) -> bytes:
    return subprocess.run(["git", *args], cwd=root, check=True, capture_output=True).stdout


def scan_tree(root: Path) -> list[str]:
    hits = []
    files = git(root, "ls-files", "-z", "--cached", "--others", "--exclude-standard").split(b"\0")
    for name in sorted({f for f in files if f}):
        path = root / name.decode("utf-8", errors="replace")
        if not path.is_file():
            continue
        data = path.read_bytes()
        for line_no, line in enumerate(data.splitlines(), start=1):
            for label, pattern in TREE_PATTERNS.items():
                for m in pattern.finditer(line):
                    hits.append(f"stablo: {path.relative_to(root)}:{line_no}: {label} ({short(m.group(0))})")
    return hits


def scan_history(root: Path) -> list[str]:
    hits = []
    try:
        log = git(root, "log", "-p", "--all", "--no-color", "--no-ext-diff")
    except subprocess.CalledProcessError:
        return hits  # repozitorijum bez ijednog commita
    commit = "?"
    for line in log.splitlines():
        if line.startswith(b"commit "):
            commit = line[7:19].decode()
            continue
        if not line.startswith(b"+") or line.startswith(b"+++"):
            continue
        for label, pattern in TREE_PATTERNS.items():
            for m in pattern.finditer(line):
                hits.append(f"git log: commit {commit}: {label} ({short(m.group(0))})")
    return hits


def scan_apk(apk: Path) -> list[str]:
    hits = []
    with zipfile.ZipFile(apk) as z:
        for info in z.infolist():
            if info.is_dir():
                continue
            data = z.read(info)
            for label, pattern in APK_PATTERNS.items():
                if pattern.search(data):
                    hits.append(f"apk: {apk.name}!{info.filename}: {label}")
    return hits


def main() -> int:
    sys.stdout.reconfigure(encoding="utf-8")
    sys.stderr.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--root", default=str(Path(__file__).resolve().parent.parent),
                   help="koren git repozitorijuma (podrazumevano: koren projekta)")
    p.add_argument("--apk", action="append", default=[], help="gotov APK za proveru; može više puta")
    a = p.parse_args()

    root = Path(a.root).resolve()
    for apk in a.apk:
        if not Path(apk).is_file():
            print(f"GREŠKA: nema APK-a {apk}", file=sys.stderr)
            return 2

    hits = scan_tree(root) + scan_history(root)
    for apk in a.apk:
        hits += scan_apk(Path(apk))

    if hits:
        print(f"NAĐENO {len(hits)}:")
        for h in hits:
            print("  " + h)
        return 1
    checked = "radno stablo i git log -p" + (f" i {len(a.apk)} APK" if a.apk else "")
    print(f"OK: ništa nije nađeno ({checked}).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
