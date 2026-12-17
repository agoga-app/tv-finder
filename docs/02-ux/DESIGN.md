---
name: TV Finder
description: Lična Android TV aplikacija za jednog korisnika. Tamna, krupna, čitljiva sa kauča na 3 m; fokus se vidi odmah, sve ostalo je u drugom planu.
status: final
author: Sally (UX)
updated: 2026-12-17
sources:
  - ../01-prd/prd.md
  - ../01-prd/addendum.md
  - ../00-izvor/odluke-aleksandra.md
canvas:
  note: 'Platno 960x540 dp (Android TV, xhdpi) = 1920x1080 px. 1 dp = 2 px na 1080p. Sve vrednosti ispod su u dp/sp.'
colors:
  bg: '#0E1116'
  surface: '#1A1F27'
  surface-raised: '#242B35'
  surface-focus: '#2E3744'
  ink-primary: '#F2F4F7'
  ink-secondary: '#B4BCC8'
  ink-muted: '#8A94A3'
  accent: '#FFC94D'
  on-accent: '#0E1116'
  ok: '#7BD88F'
  warn: '#FFB86B'
  error: '#FF8A80'
  scrim: '#0E1116E6'
typography:
  display:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 34sp
    fontWeight: 700
    lineHeight: 1.15
  headline:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 26sp
    fontWeight: 600
    lineHeight: 1.2
  title:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 20sp
    fontWeight: 600
    lineHeight: 1.25
  body:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 18sp
    fontWeight: 400
    lineHeight: 1.4
  label:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 16sp
    fontWeight: 500
    lineHeight: 1.3
  caption:
    fontFamily: 'Roboto (sistemski)'
    fontSize: 14sp
    fontWeight: 400
    lineHeight: 1.3
rounded:
  sm: 6dp
  md: 10dp
  full: 9999dp
spacing:
  '1': 4dp
  '2': 8dp
  '3': 12dp
  '4': 16dp
  '5': 24dp
  '6': 32dp
  safe-x: 48dp
  safe-y: 27dp
components:
  focus-ring:
    color: '{colors.accent}'
    width: 3dp
    scale: 1.06
    duration: 150ms
  button-primary:
    background: '{colors.surface-raised}'
    text: '{colors.ink-primary}'
    background-focused: '{colors.accent}'
    text-focused: '{colors.on-accent}'
    height: 56dp
    minWidth: 200dp
    rounded: '{rounded.md}'
    typography: '{typography.title}'
  button-secondary:
    background: transparent
    text: '{colors.ink-secondary}'
    background-focused: '{colors.surface-focus}'
    text-focused: '{colors.ink-primary}'
    height: 48dp
    rounded: '{rounded.md}'
    typography: '{typography.label}'
  poster-card:
    width: 130dp
    aspect: '2:3'
    rounded: '{rounded.sm}'
    gap: '{spacing.4}'
    placeholder: '{colors.surface-raised}'
  query-bar:
    height: 64dp
    background: '{colors.surface}'
    typography: '{typography.headline}'
  banner:
    background: '{colors.surface-raised}'
    icon-color: '{colors.warn}'
    typography: '{typography.body}'
  service-label:
    text: '{colors.ink-secondary}'
    typography: '{typography.body}'
---

# TV Finder — DESIGN

Dokument je na srpskom; tekstovi na ekranu su na engleskom (Aleksandar, #033). Na engleskom su nazivi kraći, pa granice iz Typography lakše staju.

Vizuelni identitet. Ponašanje, ekrani i tokovi su u [EXPERIENCE.md](EXPERIENCE.md). Skica ključnih ekrana je u [mockups/kljucni-ekrani.html](mockups/kljucni-ekrani.html); ova dva dokumenta pobeđuju kad se skica i tekst razlikuju.

## Brand & Style

TV Finder je alat, ne izlog. Aleksandar ga otvara uveče, u polumraku, sa kauča udaljenog oko 3 m, i hoće da za pola minuta gleda nešto. Zato je izgled miran i taman, slova su krupna, a na ekranu je jedna stvar koja se ističe: element u fokusu. Plakati naslova nose boju; interfejs oko njih ne nosi.

Nema logotipa usluga u bojama na dugmadima (Netflix crvena i Disney plava bi se borile sa fokusom), nema animacija pri otvaranju, nema pozadinskih slika preko celog ekrana iza teksta.

## Colors

- **Pozadina `{colors.bg}`** je skoro crna, ne potpuno crna: na TV panelima čista crna u polumraku pravi oreol oko teksta, a čisto bela (`#FFFFFF`) „curi“. Zato je glavni tekst `{colors.ink-primary}`, a ne bela.
- **Površine `{colors.surface}` i `{colors.surface-raised}`** odvajaju traku upita, kartice i dugmad samo tonom. Bez linija i senki.
- **Žuta `{colors.accent}`** je rezervisana za fokus: okvir fokusiranog elementa i pozadina fokusiranog dugmeta. Ne koristi se za ukras, naslove ni oznake. Kad je nešto žuto, tu je daljinski.
- **Zelena `{colors.ok}`** samo za oznaku ✓ uz nađene aplikacije na ekranu Settings. Na ekranu naslova se instalirana usluga ne označava bojom nego time što ima dugme.
- **Narandžasta `{colors.warn}`** za ikonicu u traci obaveštenja (Claude ne radi, limit potrošen).
- **Crvenkasta `{colors.error}`** za ikonicu na ekranima greške. Nikad crvena pozadina preko celog ekrana.

Kontrast (na `{colors.bg}`): `ink-primary` oko 17:1, `ink-secondary` oko 10:1, `ink-muted` oko 6:1 (samo za `caption`, nikad za nešto što treba pročitati da bi se nastavilo). Fokusirano dugme: `on-accent` na `accent` oko 12:1. Cilj je 7:1 za sav tekst koji se čita, jer TV i udaljenost jedu kontrast.

## Typography

Sistemski Roboto, bez učitanih fontova. Veličine su za platno 960x540 dp (na 1080p ekranu se množe sa 2 u pikselima).

| Uloga | Veličina | Gde |
|---|---|---|
| `display` | 34sp | naziv na međukoraku E3 Search in app, tekst koji se čuje dok govori |
| `headline` | 26sp | naziv naslova na ekranu naslova, tekst upita u traci |
| `title` | 20sp | naslovi odeljaka, tekst na dugmadima |
| `body` | 18sp | opis naslova, razlog preporuke, poruke |
| `label` | 16sp | naziv i godina ispod plakata, sporedna dugmad |
| `caption` | 14sp | samo TMDB napomena i verzija na ekranu Settings |

Ništa ispod 14sp. Opis naslova najviše 3 reda, razlog preporuke najviše 2 reda, naziv ispod plakata najviše 2 reda; višak se seče sa „…“. Bez ispisa velikim slovima, bez kurziva za bitne stvari (kurziv se na daljinu slabo čita).

## Layout & Spacing

- **Sigurna zona:** `{spacing.safe-x}` levo i desno, `{spacing.safe-y}` gore i dole (oko 5% zbog overscan-a na Philips TV-u). Ništa fokusabilno van nje.
- **Skala:** 4 / 8 / 12 / 16 / 24 / 32 dp. Između odeljaka `{spacing.6}`, između kartica u redu `{spacing.4}`.
- **Mreža rezultata:** 6 kartica `poster-card` u redu (6 × 130 + 5 × 16 = 860 dp, staje u 864 dp sigurne širine; uvećanje fokusa ivične kartice sme da pređe u sigurnu zonu, ne van ekrana). Ispod trake upita vidi se jedan pun red i gornji deo drugog (da se zna da ima još); red koji dobije fokus klizi gore tako da je ceo vidljiv.
- **Red preporuka:** isto 3 do 6 kartica u jednom redu, bez skrolovanja; ispod reda jedna traka za razlog fokusirane kartice.
- **Ekran naslova:** plakat levo (oko 220 dp širine), tekst i dugmad desno. Dugmad za gledanje su u jednoj koloni, jedno ispod drugog, da strelica gore/dole ima jasan smisao.

## Elevation & Depth

Bez senki. Dubina se dobija samo tonom površine i fokusom: fokusirani element se poveća (`{components.focus-ring.scale}`), dobije žuti okvir i svetliju površinu. Panel za slušanje (S1) i međukorak E3 leže preko ekrana na `{colors.scrim}`.

## Shapes

`{rounded.sm}` za plakate, `{rounded.md}` za dugmad, traku upita i trake obaveštenja, `{rounded.full}` samo za okruglo dugme mikrofona. Okvir fokusa prati oblik elementa.

## Components

- **Fokus (`focus-ring`)** — žuti okvir 3 dp, uvećanje 1,06, prelaz 150 ms. Uvek tačno jedan element u fokusu. Fokus se nikad ne prikazuje samo bojom: uvek okvir i uvećanje zajedno.
- **Traka upita (`query-bar`)** — levo okruglo dugme Speak (mikrofon), pored njega dugme Type, zatim tekst poslednjeg upita u `headline` (ili siva uputa "Say or type what you want to watch" kad je prazno), desno malo dugme Settings (zupčanik). Visina 64 dp.
- **Kartica plakata (`poster-card`)** — plakat 2:3, ispod naziv (`label`, 2 reda) i red "2024 · Series" u `ink-secondary`. Bez plakata: površina `surface-raised` sa nazivom ispisanim u sredini (`title`). U fokusu: okvir i uvećanje, naziv prelazi u `ink-primary`.
- **Dugme za gledanje (`button-primary`)** — tekst "Watch on Netflix" (otvara naslov) ili "Open Max" sa drugim redom u `label` "You'll search for it in Max". Širina iste za sva dugmad na ekranu, poravnata levo. Bez logotipa usluge u boji.
- **Oznaka usluge (`service-label`)** — običan tekst bez okvira i bez fokusa: "Also on: Netflix (not installed on this TV)", "SkyShowtime". Izgleda kao tekst, ne kao dugme, da Aleksandar ne pokušava da ga pritisne.
- **Traka obaveštenja (`banner`)** — jedan red iznad rezultata, ikonica u `warn`, rečenica u `body`. Nije fokusabilna. Ne zatvara se, nestaje sa sledećim upitom.
- **Panel za slušanje** — preko donje polovine ekrana: veliko okruglo dugme mikrofona koje lagano „diše“ dok sluša, ispod njega tekst koji se čuje u `display`, ispod toga "Press Back to cancel" u `label`.
- **Skelet za čekanje** — sivi pravougaonici veličine kartice plakata u `surface`, sa blagim pulsiranjem (1,2 s ciklus). Nikad sam spiner na praznom ekranu.

- **Agoga logo (#129)** — beli zvanični wordmark na čisto crnoj pozadini, samo u baneru, ikoni, splash-u i podnožju Settings. Nikad na E1, E2 i E3. Detalji, provera rezolucije i skice: [BRAND.md](BRAND.md).

## Do's and Don'ts

| Radi | Ne radi |
|---|---|
| Žuta samo za fokus | Žuta za naslove, oznake ili ukras |
| Instalirana usluga = dugme, ostalo = tekst | Siva „onemogućena“ dugmad koja se mogu fokusirati |
| Najviše 3 reda opisa, 2 reda razloga | Pasusi teksta, recenzije, ocene sa pet izvora |
| `ink-primary` `#F2F4F7` za glavni tekst | Čisto belo na čisto crnom |
| Sve u sigurnoj zoni 48/27 dp | Dugmad uz samu ivicu ekrana |
| Plakat nosi boju | Logotipi usluga u boji na dugmadima |
| Agoga logo samo iz zvaničnih fajlova, beo na crnom | Prekucan, prebojen ili animiran Agoga znak |
