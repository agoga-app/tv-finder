"""Dnevnik komunikacije tima TV Finder.

Svaka poruka između agenata (i Aleksandra) ide kroz ovu skriptu, da trag bude
jednak i čitljiv: KOMUNIKACIJA.md za ljude, komunikacija.jsonl za analizu.

Primer:
  python tools/log.py --od "Boby (CTO)" --za "John (PM)" --tip predaja \
      --poruka "Napiši PRD iz Grok razgovora." --prilozi docs/00-izvor/grok-razgovor.md

Tipovi: predaja | pitanje | odgovor | odluka | neslaganje | ispravka | predaja-rezultata | napomena
"""
import argparse
import json
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MD = ROOT / "KOMUNIKACIJA.md"
JSONL = ROOT / "komunikacija.jsonl"
TIPOVI = {"predaja", "pitanje", "odgovor", "odluka", "neslaganje", "ispravka",
          "predaja-rezultata", "napomena"}


def next_id() -> int:
    if not JSONL.exists():
        return 1
    lines = [l for l in JSONL.read_text(encoding="utf-8").splitlines() if l.strip()]
    return len(lines) + 1


def main() -> None:
    sys.stdout.reconfigure(encoding="utf-8")
    p = argparse.ArgumentParser()
    p.add_argument("--od", required=True, help="ko šalje, npr. 'John (PM)'")
    p.add_argument("--za", required=True, help="kome, npr. 'Winston (arhitekta)' ili 'Aleksandar'")
    p.add_argument("--tip", required=True, choices=sorted(TIPOVI))
    p.add_argument("--faza", default="", help="npr. PRD, UX, arhitektura, priče, razvoj, test")
    p.add_argument("--poruka", required=True, help="sama poruka, celim rečenicama")
    p.add_argument("--prilozi", nargs="*", default=[], help="putanje fajlova relativno od korena projekta")
    p.add_argument("--odnosi-se-na", type=int, default=None, help="broj ranije poruke na koju se odgovara")
    a = p.parse_args()

    n = next_id()
    now = datetime.now().strftime("%Y-%m-%d %H:%M")
    rec = {"id": n, "vreme": now, "od": a.od, "za": a.za, "tip": a.tip, "faza": a.faza,
           "poruka": a.poruka, "prilozi": a.prilozi, "odnosi_se_na": a.odnosi_se_na}
    with JSONL.open("a", encoding="utf-8") as f:
        f.write(json.dumps(rec, ensure_ascii=False) + "\n")

    head = f"\n## #{n:03d} · {now} · {a.od} → {a.za}\n"
    meta = f"**Tip:** {a.tip}" + (f" · **Faza:** {a.faza}" if a.faza else "")
    if a.odnosi_se_na:
        meta += f" · **Odgovor na:** #{a.odnosi_se_na:03d}"
    body = f"{meta}\n\n{a.poruka}\n"
    if a.prilozi:
        body += "\n**Prilozi:** " + ", ".join(f"`{x}`" for x in a.prilozi) + "\n"
    with MD.open("a", encoding="utf-8") as f:
        f.write(head + body)
    print(f"#{n:03d} upisano")


if __name__ == "__main__":
    main()
