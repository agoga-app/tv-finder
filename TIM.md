# TV Finder — tim i pravila rada

**Naručilac:** Aleksandar. Aplikacija je samo za njegov TV (Philips, Android TV). Odluka od 2026-12-17.
**Tok:** puni BMAD tok razvoja, sa tragom ko je šta uradio i ko je kome šta rekao.

## Tim
| Ko | Uloga | Faza | Izlaz |
|---|---|---|---|
| Boby (CTO) | vodi tok, predaje zadatke, posmatra i beleži za članak; ne piše proizvodni kod | sve | `KOMUNIKACIJA.md`, `docs/BELESKE-ZA-CLANAK.md` |
| John (PM) | zahtevi i obim prve verzije | 1. PRD | `docs/01-prd/` |
| Sally (UX) | ekrani za TV, upravljanje daljinskim, „10 stopa“ čitljivost | 2. UX | `docs/02-ux/` |
| Winston (arhitekta) | arhitektura, ključ za Claude, otvaranje naslova u drugim aplikacijama | 3. Arhitektura | `docs/03-arhitektura/` |
| John (PM) | epici i korisničke priče | 4. Priče | `docs/04-price/` |
| Murat (QA) | plan testova pre koda, provera posle | 5. Test plan, 7. provera | `docs/05-test/` |
| Amelia (programer) | kod, priču po priču | 6. Razvoj | `app/` |
| Recenzent (code review) | pregled svake priče | 6. Razvoj | beleške u priči |

## Pravila
1. Svaka predaja posla, pitanje, odgovor, odluka i neslaganje ide kroz `python tools/log.py`. Bez izuzetka.
2. Svaki agent komituje svoj rad pod svojim imenom (`git -c user.name="John (PM)" -c user.email=john@agoga.local commit ...`).
3. Pitanja za Aleksandra skupljaju se i Boby ih postavlja u grupama do tri. Agenti ne izmišljaju njegove odgovore; neodgovoreno ide kao pretpostavka, jasno označeno.
4. API ključeve (TMDB, Anthropic) unosi samo Aleksandar. Ključ nikad ne ide u git ni u kod.
5. Neslaganje sa prethodnom fazom se ne „popravlja tiho“: agent ga upisuje kao `neslaganje`, upućeno autoru te faze.
