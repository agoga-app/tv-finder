---
name: TV Finder
status: final (izmena 2)
author: Sally (UX)
updated: 2026-12-18
sources:
  - ../01-prd/prd.md
  - ../01-prd/addendum.md
  - ../00-izvor/odluke-aleksandra.md
  - ../../KOMUNIKACIJA.md (#009, #020, #022, #030–#035; izmena 2: #202–#203, #208, #225–#232, #239–#240, #245, #262, #268)
---

# TV Finder — EXPERIENCE

Kako aplikacija radi: ekrani, fokus, daljinski, tokovi i stanja. Kako izgleda: [DESIGN.md](DESIGN.md), tokeni se navode kao `{colors.accent}`. Kad se skica i ovaj tekst razlikuju, važi tekst.

Dokument je na srpskom; **tekstovi koji se vide na ekranu su na engleskom** (Aleksandar, #033) i navedeni su tačno onako kako treba da se ispišu.

> **Izmena 2 (2026-12-18, posle pilota 0.8).** Šta se promenilo u odnosu na prvu verziju:
> - **Glas je izbačen** (Aleksandar #228; TV nema mikrofon, zamenski daljinski takođe, #225). Nema dugmeta Speak, panela Listening, dugmeta mikrofona ni teksta „Say or type…“. Epik 3 je odložen; ako se vrati, ovaj dokument dobija novi odeljak.
> - **Umesto glasa: „Type on phone“** (QR, #227–#232). Diktiranje radi preko tastature telefona.
> - **Premium izgled (DESIGN.md v2, #239) je implementiran** u 0.9-pilot (#245): staklena traka upita, slika fokusiranog naslova iza zaglavlja, panel fokusiranog naslova iznad reda, kartice bez teksta ispod, svaki odeljak rezultata je jedan vodoravni red (ne mreža).
> - **Region iz vremenske zone TV-a** i filter „samo strimovanje“ (#202, #203): svuda gde je pisalo „Serbia“ sada stoji naziv regiona.
> - **Polje za tekst otvara tastaturu tek na OK** (#262): fokus na polju ne otvara tastaturu sam.
> - Nove stavke koje se prave danas (18.12., #268): Settings „Apps on this TV“, „Check again“, „Run self-check“; Keys „Check“ i „Remove“. Opisane su kao namera (E4, E5, E6); izgled prati DESIGN.md v2 (`settings-row`).

## Foundation

- **Uređaj:** jedan Philips Android TV, 1920x1080, Aleksandar sedi oko 3 m od ekrana. Jedan korisnik, bez naloga i profila.
- **Ulaz:** daljinski (strelice, OK, Back, Home) i, za tekst upita, telefon preko „Type on phone“. Nema miša, dodira, mikrofona ni fizičke tastature.
- **UI sistem:** Compose for TV (AD-11), sistemska ekranska tastatura TV-a.
- **Jezik interfejsa:** engleski (#033). Razlozi preporuka koje vraća Claude takođe na engleskom (Boby #035).
- **Jezik upita:** srpski ili engleski, ravnopravno. Na telefonu se upit kuca ili diktira tastaturom telefona (srpski radi na iPhone-u).

## Information Architecture

Četiri ekrana, dva ekrana iz Settings i dva sloja preko E1. Nema menija, tabova ni bočne trake: sve kreće od pretrage.

| # | Površina | Do nje se stiže | Svrha | FR |
|---|---|---|---|---|
| E1 | **Search** (početni ekran) | otvaranje aplikacije | upit tastaturom ili sa telefona; ispod zaglavlja redovi rezultata | FR-1, FR-2, FR-3, FR-16, FR-17 |
| E2 | **Title** | OK na kartici u E1 | detalji, gde se gleda u regionu, dugmad za pokretanje | FR-5 – FR-9 |
| E3 | **Search in app** (međukorak) | OK na dugmetu usluge koja se ne otvara na naslovu | pokaže krupno koji naslov da potraži, pa otvori uslugu | FR-9 |
| E4 | **Settings** | dugme zupčanik u E1 | limit za Claude, potrošnja, model, region, aplikacije na TV-u, ulaz u Keys i samoproveru | FR-7, FR-12, FR-14, NFR-4, NFR-5, NFR-8 |
| E5 | **Keys** | Settings → Keys, ili „Open Keys“ na E1 kad ključ nedostaje | unos, provera i brisanje ključeva | FR-11, FR-12 |
| E6 | **Self-check** | Settings → Run self-check | da li TV stvarno dobija odgovore od TMDB-a i Wikidate i koje su usluge instalirane | NFR-8 (priča 5.5) |
| S2 | **Sistemska tastatura** (sloj) | OK na polju upita | kucanje upita | FR-1 |
| S3 | **Type on phone** (sloj preko E1) | dugme Type on phone | QR kod; upit stiže sa telefona | FR-16 |

E1 ima dva odeljka ispod zaglavlja, zavisno od toga kako Claude protumači upit; svaki je **jedan vodoravni red** (DESIGN.md v2):
- **Titles** — do 18 rezultata, šesta kartica viri na desnoj ivici.
- **Recommended by Claude** — 3 do 6 predloga, razlog stoji u panelu fokusiranog naslova.

```
 E1 Search ──OK na kartici──▶ E2 Title ──OK "Watch on Netflix"──▶ Netflix (na naslovu)
   │  ▲                         │
   │  └────────Back─────────────┤
   │                            └──OK "Open Disney+"──▶ E3 Search in app ──OK──▶ Disney+ (početni ekran)
   ├──OK na polju───▶ S2 Tastatura ──Search──▶ E1 (čekanje → rezultati)
   ├──OK Type on phone──▶ S3 QR ──upit sa telefona──▶ E1 (čekanje → rezultati)
   └──OK ⚙──▶ E4 Settings ──▶ E5 Keys / E6 Self-check
```

## Daljinski: šta radi svako dugme

| Dugme | Radnja |
|---|---|
| Strelice | pomeraju fokus. Nema prelaska preko ivice: na poslednjoj kartici u redu strelica desno ne radi ništa. Izuzetak: na redu limita u Settings, levo/desno menja iznos. |
| OK | aktivira element u fokusu; na polju za tekst otvara tastaturu. |
| Back | jedan korak unazad: zatvara sloj (S2, S3) ili E3, prekida čekanje, vraća sa E2/E4 na E1 i sa E5/E6 na E4. Na E1 vidi ispod. |
| Home | sistemsko. Kad se Aleksandar vrati u aplikaciju, zatiče isti ekran, isti upit i isti fokus. |
| Play/Pauza, brojevi, boje, Meni, mikrofon | nemaju funkciju. |

**Back na E1:**
1. Fokus u rezultatima → fokus ide na polje upita. Rezultati ostaju.
2. Fokus u zaglavlju (ili nema rezultata) → izlaz iz aplikacije (sistemski). Nema dijaloga „da li želiš da izađeš“.

**Pamćenje fokusa:** kad se vrati na ekran (Back sa E2 na E1, povratak iz Netflixa, Back sa E5 na E4), fokus je tačno na elementu sa kog je otišao.

## Ekrani i redosled fokusa

### E1 Search

```
┌──────────────────────────────────────────────────────────────────────────┐
│ (🔍 Type what you want to watch) [Type on phone] [Search] (⚙)   ░backdrop│  ← staklena traka upita
│                                                                          │
│  Friends                                                                 │  ← panel fokusiranog naslova
│  1994 · Series     ▣ ▣  On Netflix and Max                               │
│  Six friends navigate life and love in Manhattan…                        │
│                                                                          │
│  Titles · 12 results                                                     │
│  ┌────┐ ┌────┐ ┌────┐ ┌────┐ ┌────┐ ┌──                                  │
│  │▣ ▣ │ │    │ │    │ │    │ │    │ │                                    │
│  └────┘ └────┘ └────┘ └────┘ └────┘ └──                                  │
└──────────────────────────────────────────────────────────────────────────┘
```

- **Početni fokus** (posle splasha): **polje upita**. Fokus na polju ne otvara tastaturu; opis za čitač ekrana: "Search text. Press OK to type."
- **Zaglavlje, levo → desno:** polje upita → **Type on phone** → **Search** → ⚙ Settings. Zaglavlje je fiksno; skroluju se samo redovi ispod.
- **Dole iz zaglavlja:** u prvi red, na prvu (ili zapamćenu) karticu. Gore iz prvog reda → polje upita. Gore/dole između redova Titles i Recommended by Claude.
- **Kartica:** plakat sa značkama usluga (zlatna tačka = instalirano na TV-u). Naziv, godina, tip, gde se gleda i opis su u panelu iznad reda, ne ispod kartice. Za predlog, u panelu umesto opisa stoji razlog.
- **Kad rezultati stignu posle Search ili upita sa telefona:** fokus sam prelazi na prvu karticu. Kad stižu živi rezultati dok kuca (S2), fokus ostaje na tastaturi.
- **Prazan E1:** u polju siva uputa **"Type what you want to watch"**; ispod, nefokusabilno: **"Try: "Shogun" or "nešto kao Dark, ali kraće""**.
- **Ključ nedostaje:** na vrhu traka **"Add your TMDB and Claude keys to start searching."** sa dugmetom **Open Keys** (vodi na E5).
- **Filter regiona:** prikazuju se samo naslovi koji se strimuju u regionu. Kad je deo sakriven, na kraju reda: **"{n} more not streaming in {region}"** i dugme **Show all results**. Kad je sve sakriveno: **"Nothing from "{upit}" is streaming in {region}."** i **Show all results** (fokus na njemu).

### S2 Tastatura

1. OK na polju upita → otvara se sistemska tastatura sa postojećim tekstom. Svoju tastaturu ne pravimo.
2. **Živi rezultati:** posle 3 slova i 300 ms red Titles se puni rezultatima pretrage po naslovu (samo TMDB, bez Claudea).
3. **Search** na tastaturi (ili dugme Search u zaglavlju) → ceo upit ide kroz TMDB i Claude.
4. Search/Done ili strelica zatvaraju tastaturu i vraćaju fokus na okvir polja. Upit ostaje.

### S3 Type on phone (QR) — kako radi od 0.8-pilot

Za upit koji je lakše izgovoriti ili otkucati na telefonu. Ključevi ovim putem **ne idu** (Boby #229).

```
┌──────────────────────────────────────────────────────────────────────────┐
│  ┌──────────┐   Type on your phone                                       │
│  │ ▓▓ QR ▓▓ │   1. Scan the code with your phone camera.                 │
│  │ ▓▓▓▓▓▓▓▓ │   2. Type or dictate what you want to watch.               │
│  └──────────┘   3. Tap Search on TV. Works on your home Wi-Fi.           │
│                 Or open this address on your phone: http://…             │
│                 ▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬▬  Closes in 87 s       [ Close ]      │
└──────────────────────────────────────────────────────────────────────────┘
```

1. OK na **Type on phone** → sloj sa QR kodom (bela kartica, `phone-qr`), tri koraka, adresa za ručno otvaranje, zlatna traka odbrojavanja i **"Closes in {n} s"**. Fokus na **Close**.
2. Telefon otvara malu stranicu koju TV služi u kućnoj mreži: polje (fokusirano), dugme **Search on TV** i uputa **"Tap the mic on your keyboard to dictate"**. Diktiranje je mikrofon tastature telefona, ne naš.
3. Posle slanja: sloj se zatvara, upit stoji u polju, pretraga kreće (TMDB + Claude), fokus na prvu karticu kad stignu rezultati. Adresa važi samo za jedno slanje.
4. **Close**, **Back** ili istek 120 s zatvaraju sloj; fokus se vraća na **Type on phone**. Odlazak aplikacije u pozadinu (Home) takođe zatvara sloj.
5. TV nije u kućnoj mreži: umesto QR-a **"This TV isn't on a home network right now, so your phone can't reach it."**, fokus na Close.
6. Prazno slanje sa telefona: stranica ostaje, adresa i dalje važi; TV ne reaguje.

### E2 Title

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ░░░░░░░░░░░░░░░░░░ slika naslova preko celog ekrana ░░░░░░░░░░░░░░░░░░░░ │
│  Friends                                                                 │
│  1994 · Series · 10 seasons                                              │
│  Six friends navigate life and love in Manhattan…                        │
│  [ ▶ Watch on Netflix ]  ← fokus                                         │
│  [ ▶ Watch on Max     ]                                                  │
│  Also on: Disney+ (not installed on this TV)                             │
└──────────────────────────────────────────────────────────────────────────┘
```

Odeljak „gde se gleda“, redom (FR-6, FR-8, FR-10):

1. **Dugmad** — samo za usluge iz kataloga koje su instalirane i na kojima je naslov u pretplati u regionu, redosled po katalogu. Oblici:
   - **"Watch on {Service}"** — otvara se na naslovu (Netflix i Max kad Wikidata ima ID naslova; Apple TV kad TV provera to potvrdi).
   - **"Open {Service}"** sa redom **"You'll search for it in {Service}"** — otvara se preko E3 (Disney+, Prime Video, Max bez ID-ja).
2. **"Also on: …"** — nefokusabilan red: usluge iz kataloga koje nisu instalirane ("Netflix (not installed on this TV)") i ostale usluge iz TMDB-a u pretplati.
3. **"Rent: …" / "Buy: …"** — po jedan red, samo ako TMDB to vraća.

**Fokus na E2:** početni fokus je na prvom dugmetu koje otvara naslov („Watch on…“), inače na prvom dugmetu. Gore/dole između dugmadi. Back → E1, fokus na kartici sa koje je došao.

| Slučaj | Tekst na ekranu | Fokus |
|---|---|---|
| Ima bar jedno dugme | kao gore | prvo „Watch on…“ |
| Dostupno samo na uslugama koje nisu instalirane ili nisu u katalogu | **"None of your TV apps have this title."**, ispod **"Available on: {usluge}"** | **Back to results** |
| Nije dostupno u regionu | **"Not available in {region}."** | **Back to results** |
| TMDB nije odgovorio | **"Can't load where to watch. TMDB isn't responding."** | **Try again**, ispod **Back to results** |
| Čekanje | **"Loading where to watch…"** na mestu dugmadi | ostaje gde jeste; OK ne radi ništa dok ne stigne |
| Usluga nestala posle provere | **"{Service} wasn't found on this TV."**; dugme nestaje | prvo preostalo dugme ili **Back to results** |

Nikad nema dugmeta koje se može fokusirati a ne radi.

### E3 Search in app

```
│          Disney+ opens on its home screen. Search there for:             │
│                              SHŌGUN                                      │
│                      type: Shogun · 2024 · Series                        │
│                   [ Open Disney+ ]   [ Back ]                            │
```

- Prva rečenica zavisi od usluge: **"{Service} opens on its home screen. Search there for:"** ili, za Max bez ID-ja naslova, **"Max opens on its search screen. Search there for:"**.
- Naziv krupno; ako ima znakove teške za kucanje (ō, é, ć), ispod **"type: Shogun"**. Naziv za region, originalni u drugom redu ako se razlikuje.
- Fokus na **Open {Service}**. Back ili **Back** vraća na E2. Nema odbrojavanja.

### E4 Settings

```
┌──────────────────────────────────────────────────────────────────────────┐
│  Settings                                                                │
│  Claude suggestions                                                      │
│    Monthly Claude limit        ◀  $5  ▶                 ← početni fokus  │
│    Used this month             $1.20 of $5.00                            │
│    Claude model                Haiku 5.5                                 │
│  This TV                                                                 │
│    Region                      RS (from TV time zone)                    │
│    Keys                        Open                                      │
│    Apps on this TV             Netflix ●  Max ●  Disney+ ●               │
│                                Prime Video: not found  Apple TV: not found│
│    [ Check again ]                                                       │
│    [ Run self-check ]                                                    │
│  ▣ AGOGA   This product uses the TMDB API…            Version 0.12-pilot │
└──────────────────────────────────────────────────────────────────────────┘
```

Postojeći redovi (limit, potrošnja, model, region, Keys) ostaju kako rade u pilotu: limit levo/desno (Off, $1 … $50, podrazumevano $5, čuva se odmah), „Used this month“ ili **"Limit reached. Suggestions are paused until {datum}."**, region samo za čitanje (**"RS (from TV time zone)"**, **"… (from TV language settings)"** ili **"… (default)"**).

**Redosled fokusa (gore/dole):** Monthly Claude limit → Claude model → Keys → Check again → Run self-check. „Used this month“, „Region“ i „Apps on this TV“ nisu fokusabilni. Back → E1, fokus na ⚙.

#### Novo (18.12.): Apps on this TV, Check again, Run self-check

| Element | Namera | Tekst i stanja |
|---|---|---|
| **Apps on this TV** (prikaz) | Aleksandar za sekund vidi koje usluge TV Finder vidi na TV-u, za sve usluge iz kataloga (od danas i Prime Video i Apple TV). | Po usluzi: **"{Service} ●"** (zlatna tačka) kad je instalirana, **"{Service}: not found"** kad nije. Nikad samo boja. Ako ne staje u jedan red, prelama se u drugi; ne skraćuje se. |
| **Check again** (dugme) | Ponovo pročita instalirane aplikacije (isto što se radi pri svakom povratku u aplikaciju). Bez mreže i bez troška. | Posle OK red „Apps on this TV“ se odmah osveži; ispod dugmeta 3 s **"Checked."** (`caption`). Fokus ostaje na dugmetu. |
| **Run self-check** (dugme) | Otvara E6. Jedan prolaz koji posle svake instalacije pokazuje da TV stvarno dobija odgovore (pouka Wikidata 403, #218). | — |

### E5 Keys

Unos ključa ide sa računara (`adb shell input text`) ili kucanjem tastaturom TV-a. „Type on phone“ **ne** služi za ključeve.

```
┌──────────────────────────────────────────────────────────────────────────┐
│  Keys                                                                    │
│    TMDB read access token        ● Saved, ends in 3F9A                   │
│    [ Paste the key here ] [ Save ] [ Check ] [ Remove ]                  │
│    Anthropic API key             ● Missing                               │
│    [ Paste the key here ] [ Save ]                                       │
│  Send a key from a computer: adb shell input text <key>.                 │
│  Type on phone is for searches only.                                     │
└──────────────────────────────────────────────────────────────────────────┘
```

- **Uputstvo (zamenjuje tekst sa Google TV aplikacijom):** **"Send a key from a computer: adb shell input text <key>. Type on phone is for searches only."**
- **Stanje ključa** (tačka + reč, `settings-row`): **"● Missing"**, **"● Saved, ends in XXXX"** (najviše poslednja 4 znaka, AD-1), **"● Rejected. Paste a new one."**. Pogrešan oblik pri Save: **"Key looks incomplete. Paste it again."**, sačuvani ključ ostaje.
- **Redosled fokusa:** po redu levo → desno: polje → Save → Check → Remove; dole u polje sledećeg ključa. Početni fokus: polje prvog ključa koji je Missing, inače polje TMDB-a. Back → E4, fokus na Keys.
- **Check** i **Remove** postoje samo kad je ključ Saved ili Rejected (nema dugmeta koje ništa ne radi).

**Check** (novo) — jedan probni poziv:

| Stanje | Tekst u redu stanja | Napomena |
|---|---|---|
| Traje | **"Checking…"** | fokus ostaje na Check; Back prekida i vraća prethodno stanje |
| Radi | **"● Working"** | |
| Ključ odbijen (401/403) | **"● Rejected. Paste a new one."** | isto stanje kao kad ga odbije pretraga |
| Nema mreže | **"Can't check: no internet."** | stanje ključa se ne menja |
| Servis ne odgovara | **"Can't check: TMDB isn't responding."** / **"Can't check: Claude isn't responding."** | stanje ključa se ne menja |
| Claude, limit Off | **"Can't check: suggestions are off in Settings."** | poziv se ne šalje |
| Claude, limit dostignut | **"Can't check: monthly limit reached."** | poziv se ne šalje |

Za Claude, ispod dugmeta stalno stoji `caption` **"Uses a tiny amount of Claude credit."**; trošak ulazi u „Used this month“.

**Remove** (novo) — bez iskačućeg prozora (vidi Interaction Primitives), u dva pritiska:
1. Prvi OK: dugme postaje **"Press OK again to remove"** (zlatna površina) na 3 s.
2. Drugi OK u tih 3 s: ključ se briše, stanje **"● Missing"**, fokus ide na polje tog ključa. Ako prođe 3 s, fokus ode ili se pritisne Back, dugme se vraća u **Remove** i ništa se ne briše.

### E6 Self-check

Otvara se iz Settings i **odmah** kreće. Claude se ovde ne zove (trošak); njegov dokaz je Keys → Check.

```
┌──────────────────────────────────────────────────────────────────────────┐
│  Self-check                                                              │
│  Everything works.                                                       │
│    TMDB (search)              ● OK                                       │
│    Wikidata (title links)     ● OK                                       │
│    Netflix app                ● Installed                                │
│    Max app                    ● Installed                                │
│    Disney+ app                ● Installed                                │
│    Prime Video app            Not found                                  │
│    Apple TV app               Not found                                  │
│    Claude                     Not checked here. Use Keys → Check.        │
│  [ Run again ]  [ Back ]                                                 │
└──────────────────────────────────────────────────────────────────────────┘
```

- **Linije za mrežu:** **"Checking…"** → **"● OK"** ili razlog: **"● HTTP {kod}"**, **"● No internet"**, **"● Timed out"**, **"● Key missing"**, **"● Key rejected"** (samo TMDB). Nikad ključ, zaglavlje, adresa sa parametrima ni telo odgovora.
- **Linije za usluge:** **"● Installed"** ili **"Not found"**, za svaku uslugu iz kataloga.
- **Zbir na vrhu:** dok traje **"Checking…"**; posle **"Everything works."** ili **"{n} checks failed."** (neinstalirana usluga nije greška i ne broji se).
- **Fokus:** dok traje, na **Back**; kad se završi, pojavljuje se **Run again** levo od Back, a fokus ostaje na Back (ne skače sam). Back prekida proveru i vraća na E4, fokus na Run self-check.

## Voice and Tone

UI tekst je na engleskom: kratko, celim rečenicama, sentence case, bez uzvičnika, bez tehničkih reči (izuzetak: HTTP kod na E6 i `adb` na E5, jer su za onoga ko podešava TV). Aplikacija se obraća sa „you“, o sebi retko i bez „we“.

| Radi | Ne radi |
|---|---|
| "Searching for "shogun"…" | "Loading…" |
| "Finding suggestions…" | "Claude AI is analyzing your query" |
| "Suggestions aren't working right now, so here are title matches." | "Error 529: Anthropic API overloaded" |
| "No internet. Check the TV's connection." | "Network exception" |
| "Not available in Serbia." | "Unfortunately, the requested content is not available in your region." |
| "Watch on Netflix" | "Launch Netflix application" |

Razlozi preporuka (Claude): jedna rečenica na engleskom, oko 90 znakova, o upitu, ne opšti opis naslova (FR-3).

## State Patterns

### Čekanje (NFR-2)
| Šta | Tekst i prikaz | Napomena |
|---|---|---|
| Pretraga po naslovu | **"Searching for "…"…"** i skelet reda | oko 3 s |
| Predlozi | **"Finding suggestions…"** i skelet reda | Claude rok 12 s (AD-3) |
| Detalji naslova | E2 se otvara odmah sa onim što je bilo na kartici | |

**Back u bilo kom čekanju prekida zahtev** (i Claude poziv); upit ostaje u polju, fokus na polje upita (priča 5.6).

### Kad Claude ne odgovori (FR-2)
Ista reakcija za: nema veze do Anthropica, ključ nedostaje ili ne radi, limit potrošen ili Off, greška, prekoračen rok.
1. Pretraga po naslovu preko TMDB-a ide uvek, sa istim tekstom upita.
2. Iznad rezultata traka, jedna rečenica:
   - **"Suggestions aren't working right now, so here are title matches."**
   - **"Monthly suggestion limit reached. Title search still works."** / **"Suggestions are off in Settings. Showing title matches."**
   - **"Suggestions are off: the Claude key is missing. See Settings."**
3. Ako ni TMDB nema ništa: **"No titles match "…". Suggestions aren't working, so try a title instead."** Fokus na polje upita. *(Zamenjuje „…so try saying a title.“ iz vremena glasa.)*
4. Traka nestaje sa sledećim upitom.

### Prazno i greške
| Stanje | Tekst na ekranu | Fokus / akcija |
|---|---|---|
| Nema rezultata | **"No titles match "xyz"."** | polje upita |
| Predlozi: Claude vratio samo nepostojeće naslove | **"No suggestions for that. Try asking another way."** | polje upita |
| Nema interneta (NFR-3) | **"No internet. Check the TV's connection."** | **Try again** |
| TMDB ne odgovara | **"TMDB isn't responding. Try again in a minute."** | **Try again** |
| TMDB ključ nedostaje ili ne radi | **"Search is off: the TMDB key is missing."** / **"Search is off: the TMDB key isn't working."** | **Open Settings** |
| Nema plakata | površina sa nazivom u sredini kartice | — |

Instalirane usluge se proveravaju pri svakom povratku u aplikaciju i na „Check again“.

## Interaction Primitives

- Jedan fokus, uvek vidljiv (`{components.focus-ring}`: zlatni okvir, uvećanje, sjaj).
- OK aktivira, Back vraća. Nema dugog pritiska. Jedini dvostruki pritisak je **Remove** na E5 (namerno, umesto dijaloga).
- Skrolovanje samo tako što fokus vuče red; nema slobodnog skrolovanja.
- Jedina vrednost koja se menja strelicama levo/desno je limit u Settings.
- **Zabranjeno:** iskačući prozori koji traže potvrdu, trejleri koji kreću sami, vrteške koje se same okreću, skrivene prečice, dijalog pri izlasku, fokus koji sam skače dok Aleksandar ne radi ništa (osim prelaska na prvi rezultat posle Search ili upita sa telefona).

## Accessibility Floor

- Ništa ispod 14 sp; poruke ≥ 18 sp; kontrast ≥ 7:1 (DESIGN.md v2).
- Fokus se vidi okvirom i uvećanjem, ne samo bojom.
- „Instalirano / nije“ i stanje ključa se ne prikazuju samo bojom, nego rečima.
- Svaki fokusabilni element ima contentDescription (koriste ga i Compose UI testovi).
- Nema treperenja; pulsiranje skeleta je sporo (1,2 s).

## Key Flows

Broj u zagradi je broj pritisaka daljinskog.

### Tok 1 (UJ-2) — Aleksandar zna samo raspoloženje, sa telefona

1. Otvara TV Finder. Fokus na polju upita.
2. Desno (1), OK na **Type on phone** (2). QR na ekranu.
3. Skenira kamerom telefona, diktira „nešto kao Dark, ali kraće, može i film“, tapne **Search on TV**.
4. QR nestaje; upit je u polju, ispod "Finding suggestions…". Stiže red predloga, fokus na prvom, razlog u panelu.
5. Desno (3) do Coherence; OK (4). E2: Coherence. Ako je na Maxu sa ID-jem: "Watch on Max", OK (5) i Max se otvara na filmu.

### Tok 2 (UJ-1) — Aleksandar zna naslov, tastaturom

1. Otvara TV Finder. Fokus na polju; OK (1) otvara tastaturu.
2. Kuca „fri“. Živi rezultati: Friends je prvi.
3. Done ili strelica zatvara tastaturu; dole do prve kartice, OK. E2: fokus na "Watch on Netflix".
4. **Vrhunac:** OK. Netflix se otvara na seriji (posle izbora profila).

### Tok 3 (UJ-3) — naslov nije dostupan kod njega

E2: "None of your TV apps have this title." i "Available on: SkyShowtime". Fokus na "Back to results". Za dve sekunde zna da večeras to ne gleda.

### Tok 4 — Claude ključ ne radi

Upit „pusti mi Severance“. Pretraga po naslovu ide sama (uvodne reči „pusti mi“ se skidaju pre TMDB-a); traka: "Suggestions are off: the Claude key is missing. See Settings." Severance je među rezultatima.

### Tok 5 — posle instalacije nove verzije

Settings (⚙) → **Run self-check**. Za nekoliko sekundi: "Everything works." Ako Wikidata kaže "● HTTP 403", dugmad „Watch on…“ će otvarati početni ekran: to ide Bobyju pre nego što Aleksandar primeti.

## Šta arhitektura mora da podrži (sažetak za Winstona)

1. Lokalni QR server samo dok je S3 otvoren, jednokratna adresa, samo tekst upita (AD-14, #229).
2. Po usluzi unapred poznat oblik pokretanja: na naslovu, na pretrazi u usluzi ili na početku (AD-7).
3. Živa pretraga po naslovu direktno preko TMDB-a dok kuca.
4. Rok za Claude, automatski pad na TMDB pretragu sa uzrokom; Back prekida oba zahteva.
5. Ponovna provera instaliranih usluga pri svakom povratku i na „Check again“.
6. Region iz vremenske zone TV-a za filter, poruke i Claude prompt.
7. Probni poziv za svaki ključ (Claude kroz `SpendGuard`) i brisanje ključa kroz `KeyStorePort`.
8. Samoprovera sa istim `OkHttpClient`-om i User-Agent-om kao aplikacija; razlog greške bez ključa i tela.
