---
title: TV Finder — provere na pravom TV-u
author: Murat (QA)
created: 2026-12-17
updated: 2026-12-17 (izmena 2: Smoke §12.1 kao tabela po instalaciji, prepis pilota, dnevnik dijagnostike; gate pilota M1)
status: struktura spremna; nijedan rezultat još nije upisan
companion: test-plan.md (§12.1 smoke, §12.2 dijagnostika), trace-5.2.md
---

# Provere na Aleksandrovom Philips TV-u

> **Izmena 2 (posle pilota 0.8).** Ovo je **jedino mesto za rezultate sa TV-a** (test-plan §12.3; nalaz M1 iz `gate-pilot-0.8.md`). Dnevnik (`KOMUNIKACIJA.md`) je trag ko je kome šta rekao, ne zapis rezultata: posle sesije u dnevnik ide jedna rečenica i broj odeljka ovde.
> Redosled u ovom fajlu: **S0 Smoke** (posle svake instalacije, zamenjuje R1–R4) → **P Prepis pilota** (priča 5.6) → **D Dijagnostičke sesije** (§12.2) → stari spisak T/K/L/S. Glas (T6, T7, V1, V2, SM-1 glasom) je **odložen** (§12.0, #228) — ne radi se dok John ne vrati Epik 3.

## Kako se koristi ovaj spisak

Ovo je spisak za sesije za TV-om. Aleksandar drži daljinski i gleda ekran; Boby sedi uz laptop i kuca komande (sve što počinje sa `adb`). Aleksandar ne mora ništa da kuca na laptopu, osim ključeva, koje unosi samo on.

Za svaku proveru:
1. Pročitajte **Šta proveravamo** (jedna rečenica).
2. Uradite **Korake** redom.
3. Uporedite sa **Očekivanim**.
4. U polje **Rezultat** upišite: `PROŠLO`, `NIJE PROŠLO` ili `DELIMIČNO`, i ukratko šta se stvarno videlo (tačan tekst sa ekrana, ako ga ima). Upišite datum i ko je proveravao.
5. Ako nešto nije prošlo, ništa se ne popravlja na licu mesta: Boby to upisuje u dnevnik (`python tools/log.py`) vlasniku, a mi idemo na sledeću proveru.

Rezultat se upisuje **direktno u ovaj fajl**, u red „Rezultat“ ispod provere. Ništa nije unapred popunjeno: prazno polje znači „nije još provereno“.

**Šta nikad ne radimo tokom provera:** ne deinstaliramo TV Finder (briše ključeve i potrošnju), ne instaliramo „debug“ verziju na TV, ne čitamo ključ naglas i ne kucamo ga u komande koje se čuvaju u ovom fajlu.

## Priprema (Boby, jednom)

- Na TV-u uključene „Developer options“ i „Network debugging“ (ili USB debugging).
- Laptop i TV na istoj mreži; `adb connect <IP adresa TV-a>` uspeva.
- Na TV-u instaliran potpisan `release` TV Findera (`adb install -r …app-release.apk`), sa većim `versionCode` nego prošli put.
- Pre svake instalacije Boby proverava potpis: `apksigner verify --print-certs app-release.apk`; potpisnik ne sme biti „Android Debug“ (gate 0.2a, N4). Zatim `python tools/check-secrets.py --apk app-release.apk` mora reći OK.
- Telefon sa Google TV aplikacijom, povezan sa ovim TV-om (za T8 i K1).

| Kad | Provere | Uz koju priču | Okvirno trajanje |
|---|---|---|---|
| Sesija 1 | R1, T1–T7 | 0.2–0.7 | 1,5–2 h |
| Sesija 2 | T8, K1 | 0.8, 1.2 | 30 min |
| Sesija 3 | R1–R4, T9, T10 | 2.5, 4.1 | 45 min |
| Sesija 4 | V1, V2 | 3.1, 3.2 (samo ako T6 kaže da srpski radi) | 30 min |
| Sesija 5 | R1–R4, L1, L2, SM-1, SM-1b, B1, S1, S2, S3 | 4.4, 4.5 | oko 2 h |

**Posle pilota (izmena 2) ovaj raspored više ne važi kako je napisan.** Sesije 1–3 su u suštini odrađene u prototipu, ali rezultati postoje samo u dnevniku (prepisuju se u odeljak P). Od sada: **posle svake instalacije S0 Smoke (~10 min)**; sledeća sesija = S0 na prvom buildu posle Epika 6, pa L2, SM-1b, B1, S2, S3 za priču 4.5. Telefon sa Google TV aplikacijom više nije uslov (nije u srpskom App Store-u, #225); unos ide preko QR-a (smoke 5) ili adb-a.

---

## S0 — Smoke posle svake instalacije (test-plan §12.1, ~10 min)

**Pravila:**
- Release build, Aleksandrov potpis, `adb install -r` sa većim `versionCode`. Pre instalacije Boby: `apksigner verify --print-certs` (nije „Android Debug“) i `python tools/check-secrets.py --apk <apk>` = OK.
- Za svaku instalaciju **nova kopija tabele ispod** (najnovija na vrhu odeljka), sa popunjenim zaglavljem. Staru ne brisati.
- Rezultat: `PROŠLO` · `NIJE` · `DELIMIČNO` · `NIJE RAĐENO` (i zašto). U „Šta se videlo“ tačan tekst sa ekrana kad ga ima; nikad ključ, token ni ceo URL sa tokenom.
- Kad korak 6 ili 7 ne otvori naslov: ne pogađati uzrok sa laptopa — dijagnostika po §12.2 i zapis u odeljak D.
- Instalacija je „proverena“ tek kad su svih 12 koraka upisani. Ako deo nije mogao (Aleksandar nije kod TV-a), piše `NIJE RAĐENO` i instalacija **nije** proverena; to ide i u dnevnik.
- „Radi na TV-u“ ≠ „prošlo gate“: ova tabela je dokaz za gate 5.8 samo ako je zaglavlje potpuno.

### Šablon (kopirati za svaku instalaciju)

**Instalacija:** verzija ___ · `versionCode` ___ · commit ___ · datum/vreme ___ · izvodi ___ · Aleksandar prisutan: da / ne · dijagnostička zastavica: isključena / uključena (D-___)
**Pre instalacije:** potpis nije debug ___ · `check-secrets --apk` OK ___

| # | Korak | Očekivano | Pokriva | Rezultat | Šta se videlo |
|---|---|---|---|---|---|
| 1 | Hladni start (`adb shell am force-stop rs.agoga.tvfinder`, pa sa launchera): ceo splash; pa ponovo i tokom splasha OK 2–3 puta i D-pad dole | 4 s bez belog/sivog kadra; zvuk na AGOGA; OK preskače i utišava; posle preskoka fokus na prvom elementu, **ništa aktivirano** (ni Open Keys ni Type on phone); sam D-pad ne skraćuje | FR-18, SP-01, R27, 0.1b R1, priča 5.4 | | |
| 2 | Pretraga tastaturom: „Friends“ | rezultati za ~3 s, plakati, kartica kaže gde se gleda | FR-1, REL-01 | | |
| 3 | Filter regiona: naslov koji se u RS samo iznajmljuje/kupuje, pa „Show all results“; Settings → region | sakriveni broj ili „Nothing from … is streaming in Serbia.“; „Show all results“ vraća; Settings „RS (from TV time zone)“ | FR-17, RG-02, RG-03 | | |
| 4 | Claude preporuke: „something like Dark but shorter“ | red „Recommended by Claude“, razlog ispod fokusirane kartice, ništa van regiona | FR-3, REL-02 | | |
| 5 | Type on phone: QR iPhone kamerom, izdiktirati upit na srpskom; pa ista adresa drugi put | stranica se otvori, upit stiže, pretraga krene, QR se zatvori; drugi pokušaj ne radi (token istekao) | FR-16, PH-03 | | |
| 6 | Netflix naslov: Friends → „Watch on Netflix“ | Netflix otvara **seriju** (posle izbora profila), ne početni ekran | FR-9, REL-03, R23, MAN-05 | | |
| 7 | Max naslov: Friends → „Watch on Max“; Max pretraga: Dune → Max | Friends otvoren u Maxu; Dune: međukorak „Max opens on its search screen“, pa Max pretraga | FR-9, MX-01, MX-02, MAN-05 | | |
| 8 | Disney+: naslov na Disney+ → Open Disney+ | međukorak sa nazivom, pa početni ekran Disney+; Back vraća na Title | FR-9, LN-03, MAN-05 | | |
| 9 | Settings limit: levo/desno, izaći i ući; Off pa korak 4 | vrednost sačuvana odmah; „Used this month“ ima smisla; Off → traka „Suggestions are off…“ | FR-14, UI-E01 | | |
| 10 | Keys: u TMDB polje `abc`, Save | „Key looks incomplete. Paste it again.“; sačuvani ključ ostaje; nigde više od poslednja 4 znaka | FR-11, KEY-07, KEY-10 | | |
| 11 | Ključevi preživeli instalaciju | pretraga radi bez ponovnog unosa; „Used this month“ isti kao pre | REL-04, KEY-06 (delom) | | |
| 12 | Logcat posle sesije: `adb logcat -d` u fajl van repoa, `findstr /i "sk-ant eyJ x-api-key Authorization /t/"`, fajl obrisati | nema pogodaka iz TV Findera (ni QR tokena posle `/t/`) | S1, KEY-09, R24 | | |

**Ukupno:** ___ / 12 PROŠLO · instalacija proverena: da / ne · poruka u dnevniku #___

---

## P — Prepis TV rezultata pilota iz dnevnika (priča 5.6, nalaz M1)

Rezultati iz prototipa (0.2-proto do 0.8-pilot) postoje samo kao poruke. Prepisuje se ovde sa brojem poruke; **ne izmišlja se** ono što poruka ne kaže. Kolona „Viđeno od Aleksandra“: `da` samo ako poruka to kaže (gate N2).

| Provera | Verzija | Rezultat | Šta se videlo (iz poruke) | Viđeno od Aleksandra | Poruka # |
|---|---|---|---|---|---|
| T1 model / Android / SDK | | | | | |
| T2 paketi Netflix / Max / Disney+ | | | | | |
| Netflix otvara naslov (T3 / L1) | | | | | #221 |
| Max otvara naslov | | | | | #223 |
| Max pretraga (Dune) | | | | | #211 |
| Disney+ početni ekran (T5 / L1) | | | | | |
| Wikidata 403 sa TV-a (uzrok i ispravka) | | | | | #215, #218 |
| Type on phone (QR) | | | | | #232 |
| Unos ključeva (adb, K1) | | | | | #225, #226 |
| Region RS | | | | | |
| Splash: animacija i zvuk | | | | | |
| Claude preporuke, limit (rezime #233 bez potvrde, N2) | | | | | #233 |

---

## D — Dijagnostičke sesije (test-plan §12.2)

Svaka sesija sa uključenom dijagnostičkom zastavicom dobija red. Bez Bobyjevog DA u dnevniku zastavica se ne uključuje. Posle sesije obavezno smoke korak 12 sa uključenom zastavicom.

| D-# | Datum | Verzija | Zašto (šta se traži) | Tagovi (`TVF-…`) | Bobyjevo DA # | Isključena posle (datum) | Korak 12 čist | Nalaz (bez ključa, tokena, upita) |
|---|---|---|---|---|---|---|---|---|
| | | | | | | | | |

---

## R — posle svake instalacije (oko 5 minuta)

> **Zamenjeno odeljkom S0** (izmena 2): R1 = smoke 2, R2 = smoke 4, R3 = smoke 6, R4 = smoke 11. Ostaje ovde samo kao istorija; novi rezultati idu u S0.

### R1 — Aplikacija se otvara i traži
**Šta proveravamo:** da nova verzija radi na TV-u kao što je radila na laptopu.
**Koraci:** 1) Na početnom ekranu TV-a otvorite TV Finder. 2) Otkucajte „Shogun“ i potvrdite.
**Očekivano:** aplikacija se otvara bez greške; među rezultatima je Shōgun (2024). (Pre Epika 2 dovoljno je da se otvori.)
**Rezultat:**  ·  **Datum / ko:**

### R2 — Predlozi stižu
**Šta proveravamo:** da Claude odgovor radi i u verziji za TV.
**Koraci:** Upit „something like Dark but shorter“.
**Očekivano:** red sa 3 do 6 predloga, ispod fokusiranog jedna rečenica na engleskom.
**Rezultat:**  ·  **Datum / ko:**

### R3 — Dugme za Netflix
**Šta proveravamo:** da ekran naslova radi u verziji za TV.
**Koraci:** Nađite „Dark“, otvorite ga.
**Očekivano:** vidi se dugme za Netflix („Watch on Netflix“ ili „Open Netflix“). (Od priče 4.2.)
**Rezultat:**  ·  **Datum / ko:**

### R4 — Ključevi i potrošnja ostali posle instalacije
**Šta proveravamo:** da nova verzija nije obrisala ono što je Aleksandar uneo.
**Koraci:** Otvorite Settings.
**Očekivano:** „TMDB key“ i „Claude key“ nisu „Missing“; „Used this month“ je isti iznos kao pre instalacije (ili veći, ako je bilo upita).
**Rezultat:**  ·  **Datum / ko:**

---

## T — provere iz arhitekture (ODLUKE §12)

### T1 — Model TV-a i Android verzija (NFR-6)
**Šta proveravamo:** na kojoj verziji Androida aplikacija stvarno radi.
**Koraci (Boby):** `adb shell getprop ro.product.model`, `adb shell getprop ro.build.version.release`, `adb shell getprop ro.build.version.sdk`. Uporedite sa ekranom Diagnostics.
**Očekivano:** Android 11 ili noviji (SDK 30+). Ako je stariji, to ide Johnu i Winstonu, jer PRD pretpostavlja 11+. Diagnostics prikazuje iste vrednosti.
**Rezultat:** model: ___ · Android: ___ · SDK: ___ ·  **Datum / ko:**

### T2 — Tačni paketi Netflix, Max, Disney+ (FR-10)
**Šta proveravamo:** da su nazivi aplikacija koje TV Finder traži isti kao na TV-u.
**Koraci (Boby):** `adb shell pm list packages | findstr -i "netflix wbd disney"`. Aleksandar otvori Diagnostics i pročita red za svaku uslugu.
**Očekivano:** postoje `com.netflix.ninja`, `com.wbd.stream`, `com.disney.disneyplus`; u Diagnostics sve tri „found“. Svaka razlika ide Winstonu kao `neslaganje`.
**Rezultat:** Netflix: ___ · Max: ___ · Disney+: ___ ·  **Datum / ko:**

### T3 — Netflix otvara poznat naslov (FR-9)
**Šta proveravamo:** da li Netflix može da se otvori pravo na seriji.
**Koraci:** U Diagnostics izaberite „Open Netflix title“ sa ponuđenim ID-jem (Dark). Sačekajte da se Netflix otvori, pa se vratite u TV Finder dugmetom Back ili Home → TV Finder.
**Očekivano:** Netflix se otvara na stranici serije Dark. Po povratku Diagnostics piše `OpenedTitle`. Ako se Netflix otvori na svom početnom ekranu ili pokaže svoju grešku, upišite tačno šta se videlo.
**Rezultat:**  ·  **Datum / ko:**

### T4 — Max i Disney+: da li uopšte primaju link (FR-9)
**Šta proveravamo:** da li Max i Disney+ mogu da se otvore na naslovu ili samo na početku.
**Koraci (Boby):** `adb shell dumpsys package com.disney.disneyplus` i `adb shell dumpsys package com.wbd.stream` (sačuvati izlaz u fajl van repozitorijuma i ovde upisati samo nalaz); `adb shell cmd package query-activities -a android.intent.action.SEARCH com.wbd.stream` i isto za Disney+.
**Očekivano:** zapis da li postoje filteri za linkove ili pretragu. Dok se ne dokaže drugačije, Max i Disney+ ostaju „otvori početni ekran“.
**Rezultat:** Max: ___ · Disney+: ___ ·  **Datum / ko:**

### T5 — Početni ekran sve tri usluge (FR-9)
**Šta proveravamo:** da najgori ishod uvek radi.
**Koraci:** U Diagnostics redom „Open Netflix home“, „Open Max home“, „Open Disney+ home“; posle svake se vratite u TV Finder.
**Očekivano:** svaka usluga se otvara na svom početnom ekranu; Diagnostics piše `OpenedHome`; TV Finder se nijednom ne zatvori sa greškom.
**Rezultat:** Netflix: ___ · Max: ___ · Disney+: ___ ·  **Datum / ko:**

### T6 — Srpski govor (FR-13, rizik R-1)
**Šta proveravamo:** da li TV razume srpski. Od ovoga zavisi da li glas ulazi u prvu verziju.
**Koraci:** U Diagnostics „Test Serbian voice“. Prvi put TV pita za mikrofon: dozvolite. Recite jasno, normalnim glasom, tri rečenice, jednu po jednu:
1. „nešto kao Dark, ali kraće“
2. „pusti mi Stranger Things“
3. „kuća od papira“
**Očekivano:** Diagnostics prikazuje da li je prepoznavanje dostupno, koje jezike podržava i koji put je upotrebljen, a ispod tačan tekst koji je TV čuo. Upišite doslovno šta je čuo.
**Rezultat (zaokružite jedno):** srpski radi · radi samo preko jezika sistema ili sistemskog prozora · ne radi
Čuo je: 1) ___ 2) ___ 3) ___ ·  **Datum / ko:**
Ako „ne radi“: John pita Aleksandra o glasu pre Epika 3.

### T7 — Dugme mikrofona na daljinskom (FR-13)
**Šta proveravamo:** da li dugme mikrofona na daljinskom stiže do TV Findera ili ga uzima Google asistent.
**Koraci:** Dok je otvoren Diagnostics, pritisnite dugme mikrofona na daljinskom.
**Očekivano:** Diagnostics piše primljen kod (`KEYCODE_SEARCH` ili `KEYCODE_VOICE_ASSIST`) ili „not received“. Oba ishoda su prihvatljiva; samo se zapisuje.
**Rezultat:**  ·  **Datum / ko:**

### T8 — Lepljenje sa telefona (FR-11)
**Šta proveravamo:** da Aleksandar može da unese dug tekst bez kucanja daljinskim.
**Koraci:** 1) U Diagnostics fokusirajte polje „Paste test“. 2) Na telefonu u Google TV aplikaciji otvorite tastaturu i zalepite probni tekst od tačno 100 znakova (Boby ga pošalje; nije ključ). 3) Zatim isto preko laptopa: Boby `adb shell input text "<probni tekst>"`.
**Očekivano:** Diagnostics prikazuje dužinu 100 u oba slučaja. Ako telefon ne radi, put za ključeve je adb i to se upisuje Sally i Winstonu.
**Rezultat:** telefon: ___ · adb: ___ ·  **Datum / ko:**

### T9 — TMDB brojevi usluga za Srbiju (FR-6)
**Šta proveravamo:** pod kojim brojem TMDB vodi Netflix, Max i Disney+ za Srbiju. Bez ovoga ekran naslova ne zna koje dugme da pokaže.
**Koraci:** Posle unosa TMDB ključa, u Diagnostics izaberite „TMDB providers RS“.
**Očekivano:** za svaku od tri usluge prikazan je jedan ili više brojeva. Upišite ih. Ako se razlikuju od 8 (Netflix), 1899 (Max) i 337 (Disney+), Amelia ih unosi u katalog pre priče 4.2.
**Rezultat:** Netflix: ___ · Max: ___ · Disney+: ___ ·  **Datum / ko:**

### T10 — Brzina sa TV mreže (NFR-2)
**Šta proveravamo:** koliko se čeka na TV-u, za oba Claude modela.
**Koraci:** Boby meri štopericom na telefonu, od pritiska na Search na tastaturi do pojave prvih kartica, pa do pojave predloga. Pet upita sa Haiku 5.5 (podrazumevano), pa u Diagnostics „Claude model“ prebaciti na Opus 5.5 i istih pet upita, pa vratiti na Haiku 5.5.
Upiti: „Shogun“, „Severance“, „kuća od papira“, „something like Dark but shorter“, „funny movie for a rainy Sunday“.
**Očekivano:** prvi rezultati oko 3 s, predlozi oko 8 s (PRD NFR-2). Upisuje se medijana; odstupanje ide Johnu i Winstonu, ne blokira.

| Upit | Haiku: prvi rezultati (s) | Haiku: predlozi (s) | Opus: prvi rezultati (s) | Opus: predlozi (s) |
|---|---|---|---|---|
| Shogun | | | | |
| Severance | | | | |
| kuća od papira | | | | |
| something like Dark but shorter | | | | |
| funny movie for a rainy Sunday | | | | |
| **medijana** | | | | |

**Datum / ko:**

---

## K, V, L — provere iz priča

### K1 — Unos oba ključa (priča 1.2, FR-11)
**Šta proveravamo:** da Aleksandar sam unese ključeve i da se nigde ne vide celi.
**Koraci:** Settings → Keys. Aleksandar fokusira „TMDB token“, zalepi ga putem iz T8; isto za „Claude key“.
**Očekivano:** oba reda pišu „Saved · ends in XXXX“ (samo poslednja četiri znaka); nijedan ekran ne pokazuje ceo ključ; posle zatvaranja i ponovnog otvaranja aplikacije i dalje „Saved“.
**Rezultat:**  ·  **Datum / ko:**

### V1 — Panel Listening sa pravim glasom (priča 3.1)
**Šta proveravamo:** da glasovna pretraga radi na ekranu Search, ne samo u Diagnostics.
**Koraci:** Na Search pritisnite Speak, recite „Shogun“. Zatim Speak i ćutite 5 sekundi. Zatim Speak pa Back dok slušate.
**Očekivano:** 1) vidi se „Listening…“ i tekst dok govorite, pa rezultati. 2) „Didn't catch that. Try again or type it.“ 3) panel se zatvara, ništa se ne traži.
**Rezultat:**  ·  **Datum / ko:**

### V2 — Tri srpske rečenice do rezultata (priča 3.2)
**Šta proveravamo:** da rečenice iz T6 daju pravi ishod.
**Koraci:** Na Search, glasom, redom: „nešto kao Dark, ali kraće“, „pusti mi Stranger Things“, „kuća od papira“.
**Očekivano:** 1) predlozi sa razlogom; 2) Stranger Things među prva tri; 3) Money Heist (La casa de papel) među prva tri.
**Rezultat (i tačan prepoznat tekst):** 1) ___ 2) ___ 3) ___ ·  **Datum / ko:**

### L1 — Pokretanje sve tri usluge sa ekrana naslova (priča 4.4, FR-9)
**Šta proveravamo:** da dugme uvek stigne u uslugu.
**Koraci:** Za po jedan naslov na Netflixu, Maxu i Disney+ (Boby bira naslove koje ekran Title nudi sa dugmetom): pritisnite dugme; ako se pojavi ekran „Search in app“, pročitajte naziv i pritisnite „Open {usluga}“; posle se vratite u TV Finder.
**Očekivano:** svaka usluga se otvori (na naslovu ili na svom početnom ekranu); nijednom greška ni prazan ekran; po povratku je otvoren isti ekran naslova.
**Rezultat:** Netflix: ___ · Max: ___ · Disney+: ___ ·  **Datum / ko:**

### L2 — Uzorak naslova za Netflix, Max i Disney+ (priča 4.5, SM-2)
**Šta proveravamo:** za koje naslove Netflix stvarno otvara naslov. Od ovoga zavisi da li dugme sme da kaže „Watch on Netflix“.
**Koraci:** Najmanje pet Netflix naslova koje ekran Title nudi (mešano filmovi i serije) i po tri za Max i Disney+. Za svaki pritisnite dugme i upišite šta se otvorilo.
**Očekivano:** ishod za svaki naslov. Netflix dobija „otvara naslov“ (`titleLinkVerified = true`) samo ako je **svih pet** otvorilo baš taj naslov; inače ostaje „početni ekran“ i to ide Johnu.

| # | Usluga | Naslov (godina) | Otvorilo se: naslov / početni ekran / greška usluge |
|---|---|---|---|
| 1 | Netflix | | |
| 2 | Netflix | | |
| 3 | Netflix | | |
| 4 | Netflix | | |
| 5 | Netflix | | |
| 6 | Max | | |
| 7 | Max | | |
| 8 | Max | | |
| 9 | Disney+ | | |
| 10 | Disney+ | | |
| 11 | Disney+ | | |

**Datum / ko:**

### SM-1 i SM-1b — Od otvaranja TV Findera do gledanja
**Šta proveravamo:** koliko pritisaka i sekundi treba za poznat naslov (PRD §10).
**Koraci:** Boby broji pritiske daljinskog i meri vreme od otvaranja TV Findera do trenutka kad se usluga otvori. Tri poznata naslova, jednom glasom (SM-1, ako je glas u v1), jednom tastaturom (SM-1b).
**Očekivano:** glasom najviše desetak pritisaka i oko 30 s; tastaturom oko 45 s (pritisci se ne broje). Odstupanje ide Johnu pre nego što se v1 proglasi gotovom.

| Naslov | Glas: pritisci | Glas: sekunde | Tastatura: sekunde |
|---|---|---|---|
| | | | |
| | | | |
| | | | |

**Datum / ko:**

### B1 — Slepi test modela na 20 upita (priča 4.5, #056)
**Šta proveravamo:** da li je Haiku 5.5 dovoljno dobar ili Aleksandar prelazi na Opus 5.5.
**Koraci:** Vodi Boby po svom postupku iz #056; ovde se upisuje samo ishod.
**Očekivano:** Aleksandar potvrđuje ili menja podrazumevani model.
**Rezultat:** izabrani model: ___ · kratko zašto: ___ ·  **Datum / ko:**

---

## S — bezbednost i otpornost

### S1 — Ključ se ne vidi u zapisu TV-a (FR-11, AD-14)
**Šta proveravamo:** da TV Finder ne zapisuje ključ u sistemski log.
**Koraci (Boby, na kraju sesije 5, posle bar jednog upita sa predlozima):** `adb logcat -d > logcat.txt` (fajl van repozitorijuma), pa `findstr /i "sk-ant eyJ x-api-key Authorization" logcat.txt`. Posle provere fajl obrisati.
**Očekivano:** nijedan pogodak iz TV Findera. Svaki pogodak je kvar za Ameliju, ne upisuje se ovde sadržaj, samo da je nađen.
**Rezultat:**  ·  **Datum / ko:**

### S2 — Samo daljinskim, sa kauča (NFR-1)
**Šta proveravamo:** da se sve radi daljinskim i da se sve čita sa oko 3 m.
**Koraci:** Aleksandar sa kauča prođe Tok 2 iz UX-a (Shogun tastaturom), otvori Settings, promeni limit i vrati ga, i iz ekrana naslova se vrati Back-om.
**Očekivano:** uvek se vidi gde je fokus; nijedan tekst nije presitan; Back uvek vodi jedan korak nazad; fokus se vraća na karticu sa koje je otišao.
**Rezultat:**  ·  **Datum / ko:**

### S3 — Bez interneta (NFR-3)
**Šta proveravamo:** da aplikacija ne pada kad nema mreže.
**Koraci:** Isključite Wi-Fi na TV-u, otkucajte „Shogun“; zatim uključite Wi-Fi i pritisnite „Try again“.
**Očekivano:** „No internet. Check the TV's connection.“ bez rušenja; posle uključenja rezultati stižu.
**Rezultat:**  ·  **Datum / ko:**
