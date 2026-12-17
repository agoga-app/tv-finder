---
name: TV Finder
status: final
author: Sally (UX)
updated: 2026-12-17
sources:
  - ../01-prd/prd.md
  - ../01-prd/addendum.md
  - ../00-izvor/odluke-aleksandra.md
  - ../../KOMUNIKACIJA.md (#009, #020, #022, #030–#035)
---

# TV Finder — EXPERIENCE

Kako aplikacija radi: ekrani, fokus, daljinski, tokovi i stanja. Kako izgleda: [DESIGN.md](DESIGN.md), tokeni se navode kao `{colors.accent}`. Skica ključnih ekrana: [mockups/kljucni-ekrani.html](mockups/kljucni-ekrani.html). Kad se skica i ovaj tekst razlikuju, važi tekst.

Dokument je na srpskom; **tekstovi koji se vide na ekranu su na engleskom** (Aleksandar, #033) i navedeni su tačno onako kako treba da se ispišu. Pretpostavke koje čekaju odgovor su označene sa `[PRETPOSTAVKA #N]`, gde je N broj pitanja u `KOMUNIKACIJA.md`.

## Foundation

- **Uređaj:** jedan Philips Android TV, 1920x1080, Aleksandar sedi oko 3 m od ekrana. Jedan korisnik, bez naloga i profila.
- **Ulaz:** samo daljinski: strelice (D-pad), OK, Back, Home i, ako ga sistem prosledi, dugme mikrofona. Nema miša, dodira ni fizičke tastature.
- **UI sistem:** nativni Android TV obrasci (fokus, sistemska ekranska tastatura, sistemske dozvole). Ovaj dokument opisuje samo ono što je naše. Izbor Compose for TV ili Leanback je Winstonov; ništa ovde ne zavisi od tog izbora.
- **Jezik interfejsa:** engleski (#033). Razlozi preporuka koje vraća Claude takođe na engleskom (Boby #035).
- **Jezik upita:** glasom najčešće srpski, tastaturom najčešće engleski (#015). Oba puta su ravnopravna i završavaju istim rezultatom. Prepoznavanje govora radi sa srpskim (sr-RS) iako je interfejs engleski.

## Information Architecture

Četiri ekrana i dva sloja preko ekrana. Nema menija, tabova ni bočne trake: sve kreće od pretrage.

| # | Površina | Do nje se stiže | Svrha | FR |
|---|---|---|---|---|
| E1 | **Search** (početni ekran) | otvaranje aplikacije | upit glasom ili tastaturom; ispod trake upita rezultati ili predlozi | FR-1, FR-2, FR-3, FR-13 |
| E2 | **Title** | OK na kartici u E1 | detalji, gde se gleda u Srbiji, dugmad za pokretanje | FR-5 – FR-9 |
| E3 | **Search in app** (međukorak) | OK na dugmetu usluge koja se otvara na početku | pokaže krupno koji naslov da potraži, pa otvori uslugu | FR-9 |
| E4 | **Settings** | dugme zupčanik u E1 | mesečni limit za Claude (podešava se), potrošnja, stanje ključeva, usluge nađene na TV-u, TMDB napomena | FR-7, FR-11, FR-12, NFR-4, NFR-5, #030 |
| S1 | **Listening** (sloj preko E1) | dugme Speak ili mikrofon na daljinskom | glasovni upit sa tekstom koji se čuje | FR-13 |
| S2 | **Sistemska tastatura** (sloj preko E1) | dugme Type | kucanje upita | FR-1 |

E1 ima dva sadržaja ispod trake upita, zavisno od toga kako Claude protumači upit:
- **Titles** — mreža plakata (do 18 rezultata, 6 u redu), kad je upit naslov.
- **Suggestions** — jedan red od 3 do 6 kartica sa razlogom ispod fokusirane, kad je upit opis želje.

Odluka o broju predloga: PRD dozvoljava 3 do 10 (FR-3); biram **3 do 6**, jer toliko staje u jedan red bez skrolovanja, a SM-C1 kaže da je manje teksta bolje.

```
 E1 Search ──OK na kartici──▶ E2 Title ──OK "Watch on Netflix"──▶ Netflix (na naslovu)
   │  ▲                         │
   │  └────────Back─────────────┤
   │                            └──OK "Open Max"──▶ E3 Search in app ──OK──▶ Max (početni ekran)
   ├──OK Speak──▶ S1 Listening ──kraj govora──▶ E1 (čekanje → rezultati)
   ├──OK Type───▶ S2 Tastatura ──Search──▶ E1 (čekanje → rezultati)
   └──OK ⚙──────▶ E4 Settings
```

## Daljinski: šta radi svako dugme

Isto pravilo na svakom ekranu, bez skrivenih prečica.

| Dugme | Radnja |
|---|---|
| Strelice | pomeraju fokus. Nema prelaska preko ivice: na poslednjoj kartici u redu strelica desno ne radi ništa. Izuzetak: na redu limita u Settings, levo/desno menja iznos. |
| OK | aktivira element u fokusu. |
| Back | jedan korak unazad: zatvara sloj (S1, S2, E3), prekida čekanje, vraća sa E2/E4 na E1. Na E1 vidi ispod. |
| Mikrofon na daljinskom | sa bilo kog ekrana aplikacije: vraća na E1 i otvara S1. `[PRETPOSTAVKA #026]` Radi samo ako ga sistem prosledi aplikaciji; ako ga uvek preuzima Google asistent, u v1 se koristi dugme Speak na ekranu. |
| Home | sistemsko. Kad se Aleksandar vrati u aplikaciju, zatiče isti ekran, isti upit i isti fokus. |
| Play/Pauza, brojevi, boje, Meni | nemaju funkciju u v1. |

**Back na E1:**
1. Fokus u rezultatima → fokus ide na traku upita (na Speak). Rezultati ostaju.
2. Fokus u traci upita → izlaz iz aplikacije (sistemski). Nema dijaloga „da li želiš da izađeš“.

**Pamćenje fokusa:** kad se vrati na ekran (Back sa E2 na E1, povratak iz Netflixa), fokus je tačno na elementu sa kog je otišao.

## Ekrani i redosled fokusa

### E1 Search

```
┌──────────────────────────────────────────────────────────────────────────┐
│  (●Speak)  [Type]   "nešto kao Dark, ali kraće"                      [⚙] │  ← traka upita
│                                                                          │
│  Suggestions                                   [Search as title]         │
│  ┌────┐ ┌────┐ ┌────┐ ┌────┐ ┌────┐                                      │
│  │1899│ │    │ │    │ │    │ │    │                                      │
│  └────┘ └────┘ └────┘ └────┘ └────┘                                      │
│  1899           Coherence  ...                                           │
│  2022 · Series                                                           │
│  "Same time-loop mystery, but only one season."                          │  ← razlog fokusirane
└──────────────────────────────────────────────────────────────────────────┘
```

- **Početni fokus pri otvaranju:** **Speak**. Glas je najkraći put; Type je jedan pritisak desno.
- **Traka upita, levo → desno:** Speak → Type → (tekst upita; OK otvara tastaturu sa tim tekstom) → ⚙ Settings.
- **Dole iz trake:** u prvi red rezultata, na prvu karticu. U Suggestions je u zaglavlju i dugme **Search as title** (kad je Claude pogrešno shvatio da je upit opis); stiže se strelicom gore iz reda predloga.
- **Mreža Titles:** levo/desno po redu, gore/dole između redova (fokus na karticu u istoj koloni). Gore iz prvog reda → Speak.
- **Kad rezultati stignu posle glasa ili Search na tastaturi:** fokus sam prelazi na prvu karticu, da Aleksandar ne troši pritisak. Kad stižu živi rezultati dok kuca (S2), fokus ostaje na tastaturi.
- **Kartica:** plakat, naziv, red „2024 · Series“ ili „2013 · Movie“.
- **Prazan E1 (nema upita):** u traci siva uputa **"Say or type what you want to watch"**; ispod, nefokusabilno: **"Try: "Shogun" or "nešto kao Dark, ali kraće""**. Drugi primer je namerno na srpskom: pokazuje da glas razume srpski.

### S1 Listening (glas na srpskom)

```
┌──────────────────────────────────────────────────────────────────────────┐
│  (●Speak)  [Type]                                                   [⚙] │
│ ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ │
│ ░░                          ( ◉ )  Listening…                        ░░ │
│ ░░             "nešto kao Dark, ali kraće, može i film"              ░░ │
│ ░░                      Press Back to cancel                         ░░ │
└──────────────────────────────────────────────────────────────────────────┘
```

Tok (FR-13):
1. OK na **Speak** (ili mikrofon na daljinskom) → panel S1, **"Listening…"**, mikrofon „diše“.
2. Dok Aleksandar govori, tekst se pojavljuje u panelu (`display`), reč po reč ako prepoznavanje to daje. `[PRETPOSTAVKA #026]`
3. Kraj govora (tišina, odluka prepoznavanja) → panel se zatvara, prepoznati tekst stoji u traci upita i **odmah ide u obradu**, bez potvrde. Tekst je vidljiv tokom čekanja, što ispunjava FR-13 („vidi šta je aplikacija čula“).
4. Ako je čuo pogrešno: Back prekida obradu, fokus je na Speak; OK za ponovo, ili desno na Type, gde tastatura dobija prepoznati tekst da ga ispravi.

Stanja u S1:
| Stanje | Tekst na ekranu | Fokus |
|---|---|---|
| Govor nije prepoznat ili tišina | **"Didn't catch that. Try again or type it."** | dugmad **Try again** (fokus) i **Type** u panelu |
| Mikrofon nije dozvoljen | sistemski dijalog za dozvolu pri prvom pokušaju; ako odbije: **"Microphone is off for TV Finder. Turn it on in TV Settings → Apps → TV Finder → Permissions."** | **Type** |
| Prepoznavanje govora ne postoji na TV-u ili ne podržava srpski | **"Voice search isn't available on this TV. Use the keyboard."** Dugme Speak ostaje i vodi na istu poruku. | **Type** |
| Back tokom slušanja | panel se zatvara, ništa se ne šalje | Speak |

Napomena: strani naslov u srpskoj rečenici („pusti mi Stranger Things“) prikazuje se onako kako ga je prepoznavanje zapisalo; razumevanje je Claudeov posao (FR-13), ne UX-ov. Ako prepoznavanje uporno piše naslov fonetski („strejndžer tings“), to je rizik koji Winston proverava na TV-u.

### S2 Tastatura (uglavnom engleski)

1. OK na **Type** (ili na tekstu upita) → otvara se sistemska ekranska tastatura TV-a sa postojećim tekstom upita. `[PRETPOSTAVKA]` Koristi se sistemska tastatura (Gboard za TV ili tastatura proizvođača); svoju ne pravimo.
2. **Živi rezultati:** posle 3 slova i kratke pauze (oko 0,4 s) mreža Titles ispod trake upita se puni rezultatima pretrage po naslovu (direktno TMDB, bez Claudea). Ako je Shōgun već prvi, Aleksandar ne mora da kuca dalje.
3. **Search** (taster Enter/Search na tastaturi) → ceo upit ide kroz Claude (naslov ili predlozi), kao kod glasa.
4. **Back** zatvara tastaturu; fokus ide na prvu karticu ako ima rezultata, inače na Type. Upit ostaje.

Ovo smanjuje broj pritisaka za poznat naslov, ali ne do desetak; vidi neslaganje #029 Johnu oko SM-1.

### E2 Title

```
┌──────────────────────────────────────────────────────────────────────────┐
│  ┌──────────┐   Shōgun                                                   │
│  │          │   2024 · Series · 2 seasons                                │
│  │  plakat  │   Overview, three lines max…                               │
│  │          │                                                            │
│  │          │   [ Watch on Disney+                 ]  ← fokus            │
│  │          │   [ Open Max                         ]                     │
│  └──────────┘     You'll search for it in Max                            │
│                 Also on: Netflix (not installed on this TV)              │
│                 Rent: Apple TV, Google Play                              │
└──────────────────────────────────────────────────────────────────────────┘
```

Odeljak „gde se gleda“ uvek ima ovaj redosled (FR-6, FR-8, FR-10):

1. **Dugmad** — samo za instalirane usluge iz v1 (Netflix, Max, Disney+) na kojima je naslov u pretplati u RS. Jedno dugme po usluzi, u koloni, redosled Netflix → Max → Disney+. Dva oblika:
   - **"Watch on {Service}"** — usluga se otvara na naslovu.
   - **"Open {Service}"** sa drugim redom **"You'll search for it in {Service}"** — usluga se otvara na početnom ekranu, preko E3. `[PRETPOSTAVKA #027]` Oblik dugmeta je unapred poznat po usluzi.
2. **"Also on: …"** — jedan red teksta, nefokusabilan: usluge iz v1 koje nisu instalirane („Netflix (not installed on this TV)“) i sve ostale usluge iz TMDB-a u pretplati („SkyShowtime“).
3. **"Rent: …" / "Buy: …"** — po jedan red teksta, samo ako TMDB to vraća. `[PRETPOSTAVKA PRD §9]` Ako Aleksandar kaže da mu ne treba, ovi redovi se brišu bez druge promene.

**Fokus na E2:** početni fokus je na prvom dugmetu za gledanje. Gore/dole između dugmadi. Plakat i tekst nisu fokusabilni. Back → E1, fokus na kartici sa koje je došao.

**Stanja „gde se gleda“:**
| Slučaj | Tekst na ekranu | Fokus |
|---|---|---|
| Ima bar jedno dugme | kao gore | prvo dugme |
| Dostupno samo na uslugama koje nisu instalirane ili nisu u v1 (UJ-3) | **"None of your TV apps have this title."**, ispod **"Available on: SkyShowtime"** | **Back to results** |
| Nije dostupno u Srbiji ni na jednoj usluzi (FR-6) | **"Not available in Serbia."** Bez dugmadi za gledanje. | **Back to results** |
| Podaci o dostupnosti nisu stigli (greška TMDB-a) | **"Can't load where to watch. TMDB isn't responding."** | **Try again**, ispod **Back to results** |
| Čekanje na dostupnost | detalji se vide odmah ako ih ima; na mestu dugmadi skelet jednog dugmeta | na skeletu; OK ne radi ništa dok ne stigne |

Nikad nema dugmeta koje se može fokusirati a ne radi (UJ-3).

### E3 Search in app (pokretanje na početku)

Ovo je čest ekran, ne ivični slučaj (#013, #020). Svrha: Aleksandar vidi i zapamti naziv pre nego što ga Max ili Disney+ dočeka na svom početnom ekranu.

```
┌──────────────────────────────────────────────────────────────────────────┐
│ ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ │
│ ░░          Max opens on its home screen. Search there for:          ░░ │
│ ░░                                                                   ░░ │
│ ░░                          SHŌGUN                                   ░░ │
│ ░░                  type: Shogun · 2024 · Series                     ░░ │
│ ░░                                                                   ░░ │
│ ░░                   [ Open Max ]   [ Back ]                         ░░ │
└──────────────────────────────────────────────────────────────────────────┘
```

- Naziv u `display`. Ako naziv ima znakove koje je teško ukucati (ō, é, ć), ispod piše verzija za kucanje (**"type: Shogun"**). Prikazuje se naziv koji TMDB vraća za region, a originalni u drugom redu ako se razlikuje.
- Fokus na **Open {Service}**. OK otvara uslugu. Back ili dugme **Back** vraća na E2.
- Nema automatskog odbrojavanja: Aleksandar sam odlučuje kad je zapamtio naziv. Cena je jedan pritisak više.
- Kad se vrati u TV Finder, zatiče E2 tog naslova, da može ponovo da pogleda naziv.
- `[PRETPOSTAVKA #027]` Ako Winston nađe način da usluzi preda tekst pretrage, E3 ostaje, samo rečenica postaje **"Max opens on search with the title filled in."**

### E4 Settings

Jedan ekran, sve staje bez skrolovanja. Fokusabilna su samo dva reda; ostalo je prikaz.

```
┌──────────────────────────────────────────────────────────────────────────┐
│  Settings                                                                │
│                                                                          │
│  Monthly Claude limit          ◀  $5  ▶          ← fokus                 │
│  Used this month               $1.20 of $5.00                            │
│                                                                          │
│  TMDB key                      Working                                   │
│  Claude key                    Working                                   │
│  Apps on this TV               Netflix ✓   Max ✓   Disney+ — not found   │
│                                                                          │
│  [ Check again ]                                                         │
│                                                                          │
│  TMDB logo  This product uses the TMDB API but is not endorsed or        │
│             certified by TMDB.                              v1.0.0       │
└──────────────────────────────────────────────────────────────────────────┘
```

| Red | Ponašanje |
|---|---|
| **Monthly Claude limit** (#030) | početni fokus. Levo/desno menja iznos: Off, $1, $2 … $20, zatim $25, $30 … $50. Podrazumevano $5. Čuva se odmah, bez dugmeta Save. **Off** znači: predlozi isključeni, radi samo pretraga po naslovu. |
| **Used this month** | „$1.20 of $5.00“; kad je limit dostignut: **"Limit reached. Suggestions are paused until {1st of next month}."** Potrošnja po stvarnim tokenima (Boby #032). |
| **TMDB key / Claude key** | **Working**, **Missing** ili **Not working**, i za Missing/Not working jedna rečenica šta da se uradi. `[PRETPOSTAVKA #028]` Na TV-u nema polja za unos ključa (pedesetak znakova D-padom nije realno); rečenica upućuje na način koji izabere Winston. |
| **Apps on this TV** | za Netflix, Max, Disney+: ✓ ili „not found“ (FR-7). |
| **Check again** | ponovo proverava ključeve i instalirane aplikacije. |
| TMDB napomena, verzija, Agoga logo | NFR-5, `caption`, nefokusabilno; logo prema [BRAND.md](BRAND.md) §3. |

Fokus: gore/dole između **Monthly Claude limit** i **Check again**. Back → E1.

Kad se limit smanji ispod već potrošenog iznosa, red potrošnje odmah prikazuje „Limit reached…“; ništa se ne pita.

## Voice and Tone

UI tekst je na engleskom: kratko, celim rečenicama, sentence case, bez uzvičnika, bez tehničkih reči. Aplikacija govori kao neko ko sedi pored njega; obraća se sa „you“, o sebi retko i bez „we“.

| Radi | Ne radi |
|---|---|
| "Searching for "shogun"…" | "Loading…" |
| "Finding suggestions…" | "Claude AI is analyzing your query" |
| "Suggestions aren't working right now, so here are title matches." | "Error 529: Anthropic API overloaded" |
| "No internet. Check the TV's connection." | "Network exception" |
| "Not available in Serbia." | "Unfortunately, the requested content is not available in your region." |
| "Watch on Netflix" | "Launch Netflix application" |

Razlozi preporuka (Claude): jedna rečenica na engleskom, najviše oko 90 znakova, o upitu, ne opšti opis naslova (FR-3). Primer: "Same time-loop mystery, but only one season."

## State Patterns

### Čekanje (NFR-2)
| Šta | Tekst i prikaz | Napomena |
|---|---|---|
| Pretraga po naslovu | **"Searching for "…"…"** i skelet od 6 kartica | oko 3 s |
| Predlozi | **"Finding suggestions…"** i skelet od 5 kartica | posle 4 s dodaje se **"Almost there."** |
| Claude ne odgovori u roku | prelazi na pretragu po naslovu (ispod) | `[PRETPOSTAVKA]` rok 10 s; tačan broj daje Winston |
| Detalji naslova | E2 se otvara odmah sa onim što je bilo na kartici (plakat, naziv, godina), ostalo stiže | |

Back u bilo kom čekanju prekida zahtev; upit ostaje u traci, fokus na Speak.

### Kad Claude ne odgovori (FR-2)
Ista reakcija za: nema veze do Anthropica, ključ istekao ili pogrešan, limit potrošen ili Off, greška, prekoračen rok.
1. Aplikacija **sama** pokreće pretragu po naslovu preko TMDB-a sa istim tekstom upita. Aleksandar ne pritiska ništa.
2. Iznad rezultata traka obaveštenja, jedna rečenica, zavisno od uzroka:
   - **"Suggestions aren't working right now, so here are title matches."**
   - **"Monthly suggestion limit reached. Title search still works."** (i kad je limit Off: **"Suggestions are off in Settings. Showing title matches."**)
   - **"Suggestions are off: the Claude key is missing. See Settings."**
3. Ako ni TMDB nema ništa za taj tekst (tipično za opisni upit): **"No titles match "…". Suggestions aren't working, so try saying a title."** Fokus na Speak.
4. Traka nestaje sa sledećim upitom. Ne ponavlja se kao iskačući prozor.

### Prazno i greške
| Stanje | Tekst na ekranu | Fokus / akcija |
|---|---|---|
| Nema rezultata | **"No titles match "xyz"."** | Speak |
| Predlozi: Claude vratio samo nepostojeće naslove (FR-4 ih izbaci) | **"No suggestions for that. Try saying it another way."** | Speak |
| Predlozi: posle FR-4 ostalo 1 ili 2 | prikaži koliko ih ima, bez poruke | prva kartica |
| Nema interneta (NFR-3) | **"No internet. Check the TV's connection."** | **Try again** |
| TMDB ne odgovara | **"TMDB isn't responding. Try again in a minute."** | **Try again** |
| TMDB ključ nedostaje ili ne radi (FR-12) | **"Search is off: the TMDB key is missing."** / **"…the TMDB key isn't working."** | **Open Settings** |
| Nema plakata | površina sa nazivom u sredini kartice | — |
| Usluga se nije otvorila (aplikacija obrisana posle provere) | **"Max wasn't found on this TV."**; aplikacija ponovo proverava instalirane usluge, dugme nestaje | prvo preostalo dugme ili **Back to results** |

Instalirane usluge se proveravaju pri svakom povratku u aplikaciju, ne samo pri pokretanju, da dugme nikad ne vodi u prazno (FR-9).

## Interaction Primitives

- Jedan fokus, uvek vidljiv (`{components.focus-ring}`).
- OK aktivira, Back vraća. Nema dugog pritiska, nema dvostrukog pritiska.
- Skrolovanje samo vertikalno u mreži Titles, i to tako što fokus vuče red; nema slobodnog skrolovanja.
- Jedina vrednost koja se menja strelicama levo/desno je limit u Settings.
- **Zabranjeno:** iskačući prozori koji traže potvrdu, trejleri koji kreću sami, vrteške koje se same okreću, skrivene prečice na Play/brojevima, dijalog pri izlasku.

## Accessibility Floor

Jedan korisnik, ali pravila za gledanje sa 3 m su obavezna:
- Sav tekst koji se čita je ≥ 16sp, poruke ≥ 18sp, kontrast ≥ 7:1 (DESIGN.md, Colors i Typography).
- Fokus se vidi okvirom i uvećanjem, ne samo bojom.
- „Instalirano / nije“ se ne prikazuje samo bojom nego postojanjem dugmeta i rečima.
- Svaki fokusabilni element ima kratak opis za sistemski čitač ekrana (contentDescription): košta malo, a pomaže i automatskim testovima (Murat).
- Nema treperenja ni brzih animacija; pulsiranje skeleta je sporo (1,2 s).

## Inspiration & Anti-patterns

- **Uzeto od Google TV pretrage:** traka sa mikrofonom kao prvim fokusom i tekst koji se pojavljuje dok govori.
- **Uzeto od JustWatch-a:** podela dostupnosti na pretplatu, iznajmljivanje i kupovinu, pretplata prva.
- **Odbačeno, Netflix početni ekran:** beskonačni redovi i trejleri koji kreću sami. Ovde je jedan red ili jedna mreža, a odluka je za pola minuta.
- **Odbačeno, „onemogućena“ siva dugmad:** na TV-u se ne vidi razlika između sivog i nefokusiranog dugmeta; zato neinstalirana usluga nije dugme nego tekst.

## Key Flows

Broj u zagradi je broj pritisaka daljinskog.

### Tok 1 (UJ-2) — Aleksandar zna samo raspoloženje, glasom

Utorak, 21:40, upravo je spustio daljinski posle vesti.

1. Otvara TV Finder sa početnog ekrana TV-a. Fokus je na Speak.
2. OK (1). Panel "Listening…". Kaže: „nešto kao Dark, ali kraće, može i film“. Tekst se ispisuje dok govori.
3. Panel se zatvara; upit je u traci, ispod "Finding suggestions…". Posle oko 6 s stiže red od 5 predloga, fokus na prvom, ispod razlog: "Same time-loop mystery, but only one season."
4. Desno (2) do Coherence; razlog: "A 90-minute film with the same parallel-worlds feeling."
5. OK (3). E2: Coherence, 2013, Movie. Fokus na "Open Max", ispod "You'll search for it in Max".
6. OK (4). E3: krupno COHERENCE.
7. **Vrhunac:** OK (5). Otvara se Max; Aleksandar u pretrazi Maxa kuca naziv koji je upravo video. Od otvaranja TV Findera do Maxa: pet pritisaka i oko 25 sekundi.

Greška u toku: Claude ne odgovori → posle roka "Suggestions aren't working right now…" i najverovatnije "No titles match…"; fokus na Speak, Aleksandar kaže naziv koji zna.

### Tok 2 (UJ-1) — Aleksandar zna naslov, tastaturom

Subota, 20:15, prijatelj mu je rekao za Shōgun.

1. Otvara TV Finder. Fokus na Speak; desno (1), OK na Type (2). Otvara se tastatura.
2. Kuca „sho“ (oko 10 pritisaka). Ispod trake već stižu živi rezultati; Shōgun (2024) je prvi.
3. Back (≈13) zatvara tastaturu, fokus je na prvoj kartici, Shōgun.
4. OK (≈14). E2: Shōgun, 2024, Series, 2 seasons. Fokus na "Watch on Disney+".
5. **Vrhunac:** OK (≈15). Disney+ se otvara na seriji.

Ako Disney+ ume samo početni ekran: dugme je "Open Disney+", a između 4. i 5. koraka je E3 (+1 pritisak).

### Tok 3 (UJ-3) — naslov nije dostupan kod njega

1. Iz rezultata OK na The Bear. E2: "None of your TV apps have this title." i ispod "Available on: SkyShowtime".
2. Nema dugmeta Watch. Fokus je na "Back to results".
3. **Vrhunac:** za dve sekunde zna da večeras to ne gleda, umesto da obilazi tri aplikacije. OK ili Back vraća na rezultate, fokus na The Bear.

### Tok 4 — Claude ključ ne radi

1. Aleksandar glasom kaže „pusti mi Severance“.
2. "Searching for "pusti mi Severance"…". Claude ključ ne radi.
3. Aplikacija sama traži po naslovu; traka: "Suggestions are off: the Claude key is missing. See Settings." TMDB pretraga sa celom rečenicom može da promaši.
4. **Vrhunac:** kaže samo „Severance“ (1) i dobija rezultat. Aplikacija nije stala zbog jednog spoljnog servisa.

Predlog Winstonu: pretraga bez Claudea sme da skine uobičajene reči sa početka upita („pusti mi“, „nađi“, „hoću“, „play“, „find“) pre slanja TMDB-u. Mala lokalna obrada koja spasava Tok 4 već u 3. koraku.

### Tok 5 — podešavanje limita

1. Sa E1 gore do trake, desno do ⚙ (≈3), OK (≈4). E4, fokus na Monthly Claude limit, $5.
2. Desno pet puta (≈9): $10. Sačuvano odmah.
3. **Vrhunac:** red ispod odmah kaže "$1.20 of $10.00". Back vraća na E1.

## Šta arhitektura mora da podrži (sažetak za Winstona)

1. Glas: slušanje sa sr-RS uz engleski interfejs, delimični tekst tokom govora, razlikovanje „nije prepoznato“ / „nema dozvole“ / „ne postoji na TV-u“ (#026).
2. Po usluzi unapred poznat oblik pokretanja: na naslovu ili na početku (#027); opciono predaja teksta pretrage.
3. Živa pretraga po naslovu direktno preko TMDB-a dok kuca (bez Claudea, zbog troška i brzine).
4. Rok za Claude i automatski pad na TMDB pretragu, sa uzrokom (mreža / ključ / limit / Off / greška) da bi poruka bila tačna.
5. Ponovna provera instaliranih usluga pri svakom povratku u aplikaciju i na „Check again“.
6. Čuvanje stanja (upit, rezultati, fokus) dok je aplikacija u pozadini.
7. Podešavanje limita (Off, $1–$50, podrazumevano $5) čuvano lokalno, potrošnja ovog meseca po stvarnim tokenima, datum resetovanja.
8. Stanje ključeva za Settings, bez unosa ključa na TV-u (#028).
9. Naziv za region RS i originalni naziv naslova (za E3).

## Šta priče moraju da pokriju (sažetak za Johna)

E1 sa oba načina unosa i oba sadržaja (Titles, Suggestions), S1 sa četiri stanja, S2 sa živim rezultatima, E2 sa pet stanja odeljka „gde se gleda“, E3, E4 Settings sa limitom, pad na pretragu po naslovu sa tri poruke, prazna stanja i greške iz tabele, pravila daljinskog i pamćenje fokusa. Svaka priča koja dodaje ekran treba kriterijum „radi samo daljinskim, fokus počinje na …“. Svi tekstovi na ekranu su na engleskom, tačno kako su ovde napisani.
