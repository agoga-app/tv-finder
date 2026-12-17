# Aleksandrove odluke

| Datum | Pitanje | Odluka |
|---|---|---|
| 2026-12-17 | Za koga je aplikacija? | Samo za njegov TV. Nema prodaje, nema drugih korisnika. |
| 2026-12-17 | Koji TV? | Philips, Android TV. |
| 2026-12-17 | Koji tok razvoja? | Puni BMAD tok (PRD → UX → arhitektura → priče → test plan → razvoj → provera), sa tragom ko je šta uradio i ko je kome šta rekao. |
| 2026-12-17 | Claude u aplikaciji | Claude radi i pretragu i preporuke (iz Grok razgovora). |
| 2026-12-17 | Izvor podataka | TMDB API (iz Grok razgovora). |
| 2026-12-17 | Otvaranje samo na početnom ekranu usluge, kad otvaranje na naslovu nije moguće? | Može. (#013, odgovor na #005) |
| 2026-12-17 | Koje usluge ima i da li su lokalne (EON, Arena Cloud, RTS Planeta) bitne u v1? | Netflix, Max, Disney+. Lokalne nije naveo, pa idu kasnije. (#014, odgovor na #006) |
| 2026-12-17 | Kako unosi upit i na kom jeziku? | Glasom na srpskom, i tastaturom, uglavnom na engleskom. Glas ulazi u prvu verziju. (#015, odgovor na #007; tumačenje Boby #016 i John) |
| 2026-12-17 | Mesečni limit za Claude (#018) | Podešava se u Settings aplikacije, podrazumevano 5 USD (#030). |
| 2026-12-17 | Jezik interfejsa (#019) | Engleski. |
| 2026-12-17 | Model za Claude | Haiku 5.5 kao podrazumevani („najverovatnije“, #055); potvrda posle slepog testa na 20 upita. |
| 2026-12-17 | Splash na TV-u (#165) | „Pravi splash ekran“: sistemski splash se na Philipsu (Android 12) ne vidi, pa aplikacija sama prikazuje Agoga znak oko pola sekunde pri pokretanju. Menja pravilo iz BRAND.md „ne zadržava se veštački“. |
| 2026-12-17 | Animirani splash (#171) | „Splash treba da bude fensi animiran“: motion grafikom se ispisuje AGOGA i crta stilizovana spartanska kaciga. Radi se **na kraju**, posle glavnih funkcija; do tada ostaje splash iz 0.1b. |
| 2026-12-17 | Redosled priča (#173) | „Ne, redom po planu“: ostaje redosled iz epics.md (0 → 1 → 2 → 4, epik 3 posle T6); pretraga se ne izvlači napred. |
| 2026-12-17 | Javni kod (#186) | Kod je javan na GitHubu, u organizaciji Agoga (agoga-app); javno idu kod, dokumenti i dnevnik agenata, očišćeni od ličnih podataka; beleške za članak i Grok razgovor ostaju privatni; licenca MIT, Agoga logo izuzet. Cilj: da i drugi ljudi mogu da koriste aplikaciju (svako unosi svoje ključeve). |
| 2026-12-17 | Prototip za 48 h (#187) | „Imamo manje od 48h da završimo app, napravi promenu, da prototipujemo, pa ćemo se vratiti na full ciklus.“ Do kraja roka: vertikalni rezovi do radne aplikacije, bez pune revizije i ubacivanja grešaka po priči; bezbednosna pravila ostaju. Posle roka povratak na pun ciklus i otplata duga. |

## Okruženje (proverio Boby 2026-12-17)
- Laptop: Android SDK u `C:/dev/android-sdk` (platforme 34, 36, 37; build-tools 36 i 37; emulator; system image android-35), JDK 17, adb. Android Studio nije potreban za build iz komandne linije.
- TV system image za emulator nije instaliran (proveriti pre testa).
| 2026-12-17 | Pilot (#205) | Pilot = animirani („seksi“) splash (priča 4.6 se izvlači napred) + izbor naslova koji radi do kraja (pretraga, filter za zemlju, otvaranje usluge). Nove usluge (EON, Prime Video, Apple TV) posle pilota. |
| 2026-12-17 | Glas i QR (#228) | Mikrofon se izbacuje kao opcija za sada (TV i zamenski daljinski nemaju mikrofon; dugme Speak se uklanja, epik 3 odlozen). Pravi se „Type on phone“: QR kod na TV-u, iPhone otvara malu lokalnu stranicu za kucanje/diktiranje upita. |
| 2026-12-17 | Premium dizajn (#239) | Sallyn predlog (#237) usvojen u celini, ukljucujuci tri otvorene odluke: zlatni fokus #E3C27A umesto zutog, bez teksta ispod plakata (panel fokusiranog naslova iznad reda), kadar iz filma iza teksta na ekranu naslova. Prvo implementacija, pa pun ciklus. |
