---
name: TV Finder
description: Lična Android TV aplikacija za jednog korisnika. Tamna, krupna, čitljiva sa kauča na 3 m; premium izgled u Agoga bojama (crno, toplo belo, zlatna samo kao akcenat); fokus se vidi odmah.
status: final
version: 2 (premium, Aleksandar #239)
author: Sally (UX)
updated: 2026-12-17
sources:
  - ../01-prd/prd.md
  - ../01-prd/addendum.md
  - ../00-izvor/odluke-aleksandra.md
  - premium-predlog/PREDLOG.md
canvas:
  note: 'Platno 960x540 dp (Android TV, xhdpi) = 1920x1080 px. 1 dp = 2 px na 1080p. Sve vrednosti ispod su u dp/sp.'
colors:
  bg: '#0C0E11'
  surface: '#16191D'
  surface-raised: '#1F2328'
  surface-focus: '#2A2F36'
  ink-primary: '#F3F1EC'
  ink-secondary: '#B8BBBF'
  ink-muted: '#8C9096'
  accent: '#E3C27A'
  on-accent: '#0C0E11'
  ok: '#7BD88F'
  warn: '#FFB86B'
  error: '#FF8A80'
  scrim: '#0C0E11E6'
  glass: '#FFFFFF1F'
  glass-edge: '#FFFFFF2E'
  accent-glow: '#E3C27A59'
  logo-tile: '#000000'
typography:
  hero:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 64sp
    fontWeight: 700
    lineHeight: 1.0
    letterSpacing: -0.01em
  display:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 44sp
    fontWeight: 700
    lineHeight: 1.1
    letterSpacing: 0em
  headline:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 26sp
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: 0em
  title:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 22sp
    fontWeight: 600
    lineHeight: 1.25
    letterSpacing: 0em
  body:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 19sp
    fontWeight: 400
    lineHeight: 1.45
    letterSpacing: 0em
  label:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 16sp
    fontWeight: 600
    lineHeight: 1.3
    letterSpacing: 0em
  chip:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 15sp
    fontWeight: 600
    lineHeight: 1.2
    letterSpacing: 0.01em
  caption:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 14sp
    fontWeight: 400
    lineHeight: 1.3
    letterSpacing: 0em
rounded:
  sm: 6dp
  md: 10dp
  lg: 16dp
  xl: 24dp
  full: 9999dp
spacing:
  '1': 4dp
  '2': 8dp
  '3': 12dp
  '4': 16dp
  '5': 24dp
  '6': 32dp
  '7': 48dp
  '8': 64dp
  card-gap: 20dp
  safe-x: 48dp
  safe-y: 27dp
motion:
  focus: 200ms
  easing: 'FastOutSlowIn'
  settle: 150ms
  backdrop-fade: 350ms
  panel-fade: 200ms
  poster-fade: 250ms
  screen-fade: 220ms
  screen-offset: 16dp
  skeleton-pulse: 1200ms
components:
  focus-ring:
    color: '{colors.accent}'
    width: 2.5dp
    scale: 1.08
    duration: 200ms
    lift: 3dp
    glow: 16dp
    glow-color: '{colors.accent-glow}'
    unfocused-brightness: 0.82
  button-primary:
    background: '{colors.glass}'
    edge: '{colors.glass-edge}'
    text: '{colors.ink-primary}'
    background-focused: '{colors.accent}'
    text-focused: '{colors.on-accent}'
    height: 60dp
    minWidth: 200dp
    rounded: '{rounded.full}'
    typography: '{typography.title}'
  button-secondary:
    background: '{colors.glass}'
    edge: '{colors.glass-edge}'
    text: '{colors.ink-secondary}'
    background-focused: '{colors.accent}'
    text-focused: '{colors.on-accent}'
    height: 56dp
    rounded: '{rounded.full}'
    typography: '{typography.label}'
  poster-card:
    width: 136dp
    aspect: '2:3'
    rounded: '{rounded.md}'
    gap: '{spacing.card-gap}'
    placeholder: '{colors.surface-raised}'
    logo: 32dp
    logo-scrim: 0.92
    installed-dot: 5dp
    not-installed-alpha: 0.62
  query-bar:
    height: 56dp
    background: '{colors.glass}'
    edge: '{colors.glass-edge}'
    rounded: '{rounded.full}'
    typography: '{typography.headline}'
  title-panel:
    title: '{typography.display}'
    overview-lines: 2
    overview: '{typography.body}'
    badge: 22dp
  hero:
    backdrop: 'w1280'
    title: '{typography.hero}'
    overview-lines: 3
    overview-width: 440dp
    fallback-poster: 200dp
  search-backdrop:
    image: 'w780'
    height: 0.62
    left-fade-end: 0.40
    top-band: 115dp
  chip:
    background: '{colors.glass}'
    height: 32dp
    rounded: '{rounded.full}'
    typography: '{typography.chip}'
  settings-row:
    height: 64dp
    card: '{colors.surface}'
    rounded: '{rounded.lg}'
  phone-qr:
    card: 360dp
    rounded: '{rounded.xl}'
    countdown-bar: 4dp
  banner:
    background: '{colors.surface-raised}'
    icon-color: '{colors.warn}'
    typography: '{typography.body}'
---

# TV Finder — DESIGN

Dokument je na srpskom; tekstovi na ekranu su na engleskom (Aleksandar, #033).

Vizuelni identitet. Ponašanje, ekrani i tokovi su u [EXPERIENCE.md](EXPERIENCE.md). **Verzija 2 (premium)** je usvojena 2026-12-17 (Aleksandar #239: ceo predlog [premium-predlog/PREDLOG.md](premium-predlog/PREDLOG.md), 12 tačaka, uključujući tri otvorene odluke). Gde se v2 razlikuje od v1, pravilo iz v1 je ispod ~~precrtano~~ sa oznakom **[zamenjeno v2]**. Kad se ovaj dokument i EXPERIENCE.md razlikuju u izgledu, pobeđuje ovaj; skica [mockups/kljucni-ekrani.html](mockups/kljucni-ekrani.html) je iz v1 i za izgled je zastarela (skice v2 su privatne, napomena F u predlogu).

## Brand & Style

TV Finder je alat, ali sa izgledom koji se oseća kao dobar TV: miran, taman, krupna slova i slika naslova koja daje atmosferu. Aleksandar ga otvara uveče, u polumraku, sa kauča udaljenog oko 3 m, i hoće da za pola minuta gleda nešto. Na ekranu se ističe jedna stvar: element u fokusu, u Agoga zlatnoj.

- Paleta je Agoga: skoro crna, toplo bela, zlatna samo kao akcenat.
- Slika naslova (TMDB backdrop) sme iza teksta, ali uvek ispod gradijenta koji čuva čitljivost (v2, odluka 3).
- ~~Nema pozadinskih slika preko celog ekrana iza teksta.~~ **[zamenjeno v2, odluka 3]**
- ~~Nema logotipa usluga u bojama na dugmadima.~~ **[zamenjeno v2]**: mali logo usluge sme desno u dugmetu Watch i kao značka na plakatu; fokus (zlatna površina + sjaj + uvećanje) ostaje najjači signal.
- ~~Nema animacija pri otvaranju.~~ **[zamenjeno v2]**: kratki prelazi iz `motion` (fade + mali pomak), bez ukrasnih animacija.

## Colors

- **Pozadina `{colors.bg}` `#0C0E11`** je skoro crna i neutralna (bez plavog tona iz v1). Čista crna u polumraku pravi oreol oko teksta, a čisto bela „curi“; zato je glavni tekst `{colors.ink-primary}` `#F3F1EC`, topla bela.
- **Površine `{colors.surface}` / `{colors.surface-raised}` / `{colors.surface-focus}`** odvajaju grupe tonom.
- **Staklo `{colors.glass}`** (bela 12 %) sa ivicom `{colors.glass-edge}` (bela 18 %): traka upita, dugmad u zaglavlju, sporedna Watch dugmad i čipovi. Pravo zamućenje se ne koristi (`Modifier.blur` radi tek od Androida 12, minSdk je 28); staklo je samo providnost.
- **Zlatna `{colors.accent}` `#E3C27A`** (svetlija Agoga zlatna; `#BFA36D` je na 3 m pretamna) je rezervisana za fokus (okvir, sjaj `{colors.accent-glow}`, površina fokusiranog dugmeta), tačku „instalirano“ na znački usluge i traku odbrojavanja QR-a. Ne koristi se za naslove ni ukras.
- ~~**Žuta `#FFC94D`** je rezervisana za fokus.~~ **[zamenjeno v2, odluka 1]**
- **Zelena `{colors.ok}`** za „● Saved“; **narandžasta `{colors.warn}`** za trake obaveštenja; **crvenkasta `{colors.error}`** za „● Missing“, „● Rejected“ i greške. Nikad crvena pozadina preko celog ekrana.
- **`{colors.logo-tile}`** čisto crna, samo pločica ispod Agoga loga (BRAND.md).

Kontrast na `{colors.bg}`: `ink-primary` oko 17:1, `ink-secondary` oko 10:1, `ink-muted` oko 6:1 (samo `caption` i pomoćni tekst). `on-accent` na `accent` oko 11:1. Tekst preko slike naslova ima najmanje 7:1 zahvaljujući gradijentima (proveriti na TV-u na najsvetlijem backdrop-u).

## Typography

Sistemski Roboto, bez učitanih fontova. Veličine su za platno 960x540 dp.

| Uloga | Veličina | Gde |
|---|---|---|
| `hero` (v2) | 64sp / 700, razmak slova −1 % | naziv na ekranu naslova (E2) |
| `display` | 44sp / 700 (v1: 34) | naziv u panelu iznad reda (E1), naslov QR prozora, naziv na E3 |
| `headline` | 26sp / 600 | tekst upita u traci, naslovi Settings i Keys |
| `title` | 22sp / 600 (v1: 20) | dugmad, koraci na QR prozoru, naslovi grupa |
| `body` | 19sp / 400 / 1,45 (v1: 18) | opis, razlog preporuke, poruke |
| `label` | 16sp / 600 (v1: 500) | „Titles · 8 results“, sporedna dugmad, nazivi u Settings |
| `chip` (v2) | 15sp / 600, razmak slova +1 % | čipovi godina/tip |
| `caption` | 14sp / 400 | TMDB napomena, verzija, „Closes in 45 s“ |

**Ništa ispod 14sp** (ostaje iz v1). Opis u panelu najviše 2 reda, na ekranu naslova najviše 3 reda (do 440 dp širine); višak se seče sa „…“. Bez ispisa velikim slovima, bez kurziva za bitne stvari.

## Layout & Spacing

- **Sigurna zona:** `{spacing.safe-x}` levo i desno, `{spacing.safe-y}` gore i dole (overscan na Philips TV-u). Fokusirani element je uvek u njoj: red koji klizi dovodi fokusiranu karticu unutar sigurne zone.
- **Skala:** 4 / 8 / 12 / 16 / 24 / 32 / 48 / 64 dp (v2 dodaje 48 i 64 za veće blokove). Između kartica `{spacing.card-gap}` 20 dp.
- **E1 Search, odozgo:** zaglavlje (traka upita + „Type on phone“ + Search + zupčanik, sve 56 dp), pa **panel fokusiranog naslova** (fiksan, ne skroluje), pa redovi kartica.
- **Redovi kartica (v2):** „Recommended by Claude“ i „Titles · N results“ su svaki **jedan vodoravni red** koji klizi levo/desno; 6. kartica viri na desnoj ivici ekrana kao znak da ima još (6 × 136 + 5 × 20 = 916 dp). Red se crta od ivice do ivice ekrana, prva kartica počinje na `safe-x`. Gore/dole prelazi između redova; red sa fokusom je uvek ceo vidljiv.
- ~~Mreža rezultata: 6 kartica `poster-card` u redu (860 dp), više redova jedan ispod drugog.~~ **[zamenjeno v2]** (EXPERIENCE.md „Mreža Titles“: levo/desno ostaje, gore/dole je sada između redova Recommended i Titles; Sally ažurira EXPERIENCE.md u punom ciklusu.)
- ~~Red preporuka: ispod reda jedna traka za razlog fokusirane kartice.~~ **[zamenjeno v2]**: razlog je u panelu iznad reda.
- **E2 Title (hero, v2):** slika naslova preko celog ekrana; tekst i dugmad levo, u koloni, dugmad za gledanje jedno ispod drugog. Bez slike: ista kompozicija na `{colors.bg}`, plakat 200 dp desno.
- ~~Ekran naslova: plakat levo (oko 220 dp širine), tekst i dugmad desno.~~ **[zamenjeno v2, odluka 3]**

## Elevation & Depth

- Dubina iz tona, stakla i fokusa. Fokusirani element se poveća (`{components.focus-ring.scale}` 1,08), podigne za `lift` 3 dp i dobije zlatni sjaj (`glow` 16 dp, `{colors.accent-glow}` 35 %), crtan kao nekoliko slojeva oko oblika (ne sistemska senka, da izgleda isto na svakom TV-u).
- Kartice u redu koje nisu u fokusu su na 82 % svetline (`unfocused-brightness`), pa fokusirana „svetli“.
- ~~Bez senki; dubina samo tonom površine i fokusom.~~ **[zamenjeno v2]**
- QR prozor i E3 leže na `{colors.scrim}` (90 %).

## Imagery: slika naslova (v2, odluka 3)

- **Izvor:** TMDB `backdrop_path` iz odgovora pretrage i detalja koje već zovemo (bez novog poziva, ključa ni hosta); slike sa `image.tmdb.org`.
- **E1:** slika fokusiranog naslova gore desno, 62 % visine ekrana, `w780`. Gradijent sleva (`bg` 100 % → 0 % na 40 % širine), gradijent odozdo do `bg`, i tamni pojas 115 dp gore iza zaglavlja.
- **E2 (hero):** `w1280` (najveća dozvoljena: TV dekodira najviše 1280 px širine), preko celog ekrana, gradijent sleva i odozdo.
- **Pokret:** slika se menja tek kad fokus stoji `{motion.settle}` 150 ms (brzo listanje ne učitava slike), pa prelazi crossfade-om `{motion.backdrop-fade}` 350 ms. Nova slika se prikazuje tek kad je učitana; dok se učitava, ostaje stara.
- Bez slike: samo `{colors.bg}`, bez praznog okvira.

## Shapes

`{rounded.md}` za plakate (v1: `sm`), `{rounded.lg}` za kartice grupa u Settings i Keys, `{rounded.xl}` za belu karticu QR-a, `{rounded.full}` za traku upita, dugmad i čipove, `{rounded.sm}` za značke usluga i pločicu Agoga loga. Okvir fokusa prati oblik elementa.

## Motion (v2)

| Šta | Trajanje | Kako |
|---|---|---|
| Fokus (uvećanje, okvir, sjaj, podizanje) | 200 ms | FastOutSlowIn |
| Panel fokusiranog naslova | 200 ms fade | tek kad fokus stoji 150 ms |
| Slika naslova (E1, E2) | 350 ms crossfade | tek kad fokus stoji 150 ms i slika je učitana |
| Plakat kad stigne | 250 ms fade | Coil `crossfade` |
| Prelaz ekrana | 220 ms | fade + pomak 16 dp odozdo |
| Skelet čekanja | 1,2 s ciklus | blago pulsiranje |
| Traka odbrojavanja QR-a | 1 s po koraku | linearno skraćivanje |

~~Fokus 150 ms linearno, bez prelaza ekrana.~~ **[zamenjeno v2]** Napomena: predlog (tačka 10) je imao 250 ms mirovanja fokusa; Boby je za implementaciju tražio oko 150 ms, što je i dalje dovoljno da brzo listanje ne učitava slike. Usvojeno 150 ms.

## Components

- **Fokus (`focus-ring`)** — zlatni okvir 2,5 dp + uvećanje 1,08 + podizanje 3 dp + zlatni sjaj, 200 ms. Uvek tačno jedan element u fokusu. Fokus se nikad ne prikazuje samo bojom: uvek okvir (ili zlatna površina) i uvećanje zajedno. ~~Žuti okvir 3 dp, uvećanje 1,06, 150 ms.~~ **[zamenjeno v2]**
- **Traka upita (`query-bar`)** — staklo, visina 56 dp, potpuno zaobljena, lupa levo, tekst upita u `headline`; prazna: siva uputa "Type what you want to watch". Desno od nje, u istom stilu: „Type on phone“ (ikonica telefona), Search i okruglo dugme Settings (zupčanik). Redosled fokusa: polje, Type on phone, Search, Settings. ~~Ravna traka `surface` 64 dp.~~ **[zamenjeno v2]**
- **Panel fokusiranog naslova (`title-panel`, v2, odluka 2)** — iznad redova: naziv u `display`, red čipova (godina, tip), značke usluga 22 dp sa zlatnom tačkom za instalirane i tekst „On Netflix and Max“, pa opis u `body`, 2 reda, `ink-secondary`. Za karticu iz „Recommended by Claude“ umesto opisa stoji razlog preporuke. Panel prati fokus kroz `settle` (150 ms) i fade 200 ms; kad je fokus u zaglavlju, panel zadržava poslednji fokusirani naslov.
- **Kartica plakata (`poster-card`)** — plakat 2:3, 136 dp, zaobljenje 10 dp, **bez teksta ispod** (v2, odluka 2). Na dnu plakata gradijent (crna 0 → 92 %) i do 3 značke usluga od 32 dp; instalirana usluga = zlatna tačka 5 dp u gornjem desnom uglu značke, neinstalirana na 62 % providnosti. Bez plakata: površina `surface-raised` sa nazivom u sredini (`title`). Kartica van fokusa je na 82 % svetline. ~~Ispod naziv (`label`, 2 reda) i red "2024 · Series"; značke 28 dp na tamnoj pilulici, instalirano = žuti okvir.~~ **[zamenjeno v2]**
- **Čip (`chip`)** — staklo, 32 dp, potpuno zaobljen, tekst `chip`. Nije fokusabilan.
- **Dugme za gledanje (`button-primary`)** — 60 dp, potpuno zaobljeno, ▶ ispred teksta „Watch on Netflix“ / „Open Max“, mali logo usluge desno u dugmetu. Van fokusa staklo; u fokusu zlatna površina, tamni tekst i sjaj. Ispod „Open …“ ostaje red „You'll search for it in Max“ u `label`. Ista širina za sva dugmad na ekranu. ~~56 dp, zaobljenje 10 dp, `surface-raised`, bez logotipa.~~ **[zamenjeno v2]**
- **Sporedno dugme (`button-secondary`)** — staklo, 56 dp, potpuno zaobljeno, `label`; u fokusu zlatna površina. Zaglavlje E1, „Back to results“, „Back“, „Keys“. ~~Providno, 48 dp, u fokusu `surface-focus`.~~ **[zamenjeno v2]**
- **Oznaka usluge (`service-label`)** — „Also on: Prime Video (not installed on this TV)“: običan tekst, nije fokusabilan.
- **Settings i Keys (`settings-row`, v2)** — grupe na karticama `surface`, zaobljenje 16 dp, red 64 dp; naziv levo u `ink-secondary`, vrednost desno u `ink-primary`. Stanje ključa je tačka + reč („● Saved“ zeleno, „● Missing“ crvenkasto, „● Rejected“ crvenkasto) i kraj ključa „…3F9A“ (najviše poslednja 4 znaka po AD-1; predlog je imao i prvih 3, ali prefiks ključa se ne drži kao tekst u APK-u, vidi KeyShape). Agoga logo u podnožju Settings, na crnoj pločici, uz TMDB napomenu i verziju (BRAND.md 3).
- **QR prozor „Type on phone“ (`phone-qr`, v2)** — QR na beloj kartici 360 dp sa zaobljenjem 24 dp (tiha zona 4 modula ostaje) levo; desno naslov u `display` i 3 numerisana koraka u `title`; adresa u `body`; odbrojavanje kao tanka zlatna traka 4 dp koja se skraćuje i „Closes in 45 s“ u `caption`; Close dugme. Pozadina `{colors.bg}`.
- **Traka obaveštenja (`banner`)** — jedan red iznad rezultata, tekst u `warn`, `body`. Nije fokusabilna.
- **Skelet za čekanje** — sivi pravougaonici veličine kartice u `surface`, pulsiranje 1,2 s. Nikad sam spiner na praznom ekranu.
- **Agoga logo (#129)** — beli zvanični wordmark na čisto crnoj pločici, samo u baneru, ikoni, splash-u i podnožju Settings. Nikad na E1, E2 i E3. Detalji: [BRAND.md](BRAND.md). Napomena v2: BRAND.md odeljak 3 kaže da „žuta ostaje za fokus“; od v2 fokus je Agoga zlatna `#E3C27A` (odluka 1), a prozor posle splasha je `#0C0E11`.

## Do's and Don'ts

| Radi | Ne radi |
|---|---|
| Zlatna samo za fokus, tačku „instalirano“ i odbrojavanje | Zlatna za naslove, oznake ili ukras |
| Slika naslova uvek ispod gradijenta | Tekst direktno na svetloj slici |
| Slika se menja tek kad fokus stane (150 ms) | Učitavanje slike za svaku karticu preko koje fokus prođe |
| Gradijenti i providnost | `Modifier.blur` (ne radi ispod Androida 12) |
| Instalirana usluga = dugme, ostalo = tekst | Siva „onemogućena“ dugmad koja se mogu fokusirati |
| Najviše 2 reda opisa u panelu, 3 na E2 | Pasusi teksta, recenzije, ocene sa pet izvora |
| `ink-primary` `#F3F1EC` za glavni tekst | Čisto belo na čisto crnom |
| Fokusirana kartica uvek u sigurnoj zoni 48/27 dp | Dugmad uz samu ivicu ekrana |
| Agoga logo samo iz zvaničnih fajlova, beo na crnom | Prekucan, prebojen ili animiran Agoga znak |
