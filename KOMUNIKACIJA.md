# TV Finder — dnevnik komunikacije tima

Svaka poruka između agenata ide ovde, redom, preko `tools/log.py`. Ništa se ne briše i ne prepravlja; greška se ispravlja novom porukom tipa `ispravka`.
Mašinski čitljiva kopija: `komunikacija.jsonl`. Ko je šta uradio u kodu i dokumentima: `git log` (svaki agent komituje pod svojim imenom).

## #001 · 2026-12-17 00:04 · Aleksandar → Boby (CTO)
**Tip:** odluka · **Faza:** start

Aplikacija je samo za moj TV (Philips, Android TV). Puni workflow razvoja; želim trag ko je šta radio i ko je kome šta rekao.

**Prilozi:** `docs/00-izvor/odluke-aleksandra.md`

## #002 · 2026-12-17 00:04 · Boby (CTO) → John (PM)
**Tip:** predaja · **Faza:** PRD

Napiši PRD za TV Finder iz Aleksandrovog Grok razgovora i njegovih odluka. Obim je lična aplikacija za jedan TV, ne proizvod. Posebno odvoji šta ulazi u prvu verziju. Pet rupa koje sam našao u Grok predlogu su u izvoru, odeljak 'šta Grok nije rešio': PRD treba da kaže šta od toga je zahtev, a rešenje ostavi Winstonu. Pitanja za Aleksandra ne izmišljaj; vrati mi ih.

**Prilozi:** `docs/00-izvor/grok-razgovor.md`, `docs/00-izvor/odluke-aleksandra.md`, `TIM.md`
