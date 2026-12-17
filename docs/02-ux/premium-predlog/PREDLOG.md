# Premium izgled: predlog za pregled (#236)

**Autor:** Sally (UX) · **Datum:** 2026-12-17 · **Status:** predlog, ništa nije promenjeno u kodu ni na TV-u.
**Zahtev:** Aleksandar #236: više rada na dizajnu, veličini fontova i elementima koji daju premium utisak. Sutra zajedno biramo šta ulazi.

Vrednosti su u dp/sp na platnu 960x540 dp (1 dp = 2 px na 1080p). Napor: **S** do pola dana, **M** oko dan, **L** više dana. Nijedna tačka ne traži novu biblioteku: sve ide sa Compose, tv-material i Coil-om koje već imamo.

Skice (1920x1080, plakati i logotipi isečeni sa snimka TV-a, pozadinska slika je **simulirana** iz plakata jer bez TMDB ključa ne mogu da povučem pravi backdrop):
- `mockup-1-pretraga-pre-vs-posle.png`: pretraga, pre i posle
- `mockup-2-pretraga-posle.png`: pretraga posle, pun ekran
- `mockup-3-naslov-posle.png`: ekran naslova posle
- `mockup-4-zaglavlje-detalj.png`: zaglavlje pretrage uvećano, sa merama
- `render_mockups.py`: skripta koja ih pravi (Pillow)

## Tri odluke za Aleksandra
1. **Zlatna umesto žute za fokus:** `#FFC94D` → `#E3C27A` (svetlija verzija Agoga zlatne `#BFA36D`, koja je na 3 m pretamna). Kontrast na pozadini oko 11:1.
2. **Bez teksta ispod plakata:** naziv, godina i usluge fokusirane kartice prelaze u zaglavlje iznad reda. Plakati su veći, ekran mirniji.
3. **Slika naslova iza teksta:** ukida se moje pravilo iz DESIGN.md „nema pozadinskih slika preko celog ekrana iza teksta“. Čitljivost čuvaju gradijenti (tačka 5).

## Predlog po tačkama

| # | Šta | Pre | Posle | Napor | Novi podaci |
|---|---|---|---|---|---|
| 1 | **Skala slova** (vidi tabelu ispod) | 6 uloga, 14–34 sp | 8 uloga, 14–64 sp | S | ne |
| 2 | **Razmaci** | 4/8/12/16/24/32, safe 48/27 | dodati 48 i 64 dp za veće blokove; safe zona ista | S | ne |
| 3 | **Kartica plakata** | 130 dp, 6 u redu, zaobljenje 6 dp, ispod 3–4 reda teksta | 136 dp, zaobljenje 10 dp, razmak 20 dp, bez teksta ispod; 6. kartica viri na desnoj ivici kao znak da ima još | M | ne |
| 4 | **Fokus kartice** | okvir 3 dp `#FFC94D`, uvećanje 1,06, 150 ms, bez dubine | okvir 2,5 dp zlatni + zlatni sjaj (obojena senka 16 dp, 35 %), uvećanje 1,08, podizanje 3 dp; kartice van fokusa na 82 % svetline | S | ne |
| 5 | **Zaglavlje pretrage** | ravna traka `surface`, dugmad u redu | traka upita kao „staklo“ (bela 12 % + ivica bela 18 %, visina 56 dp, potpuno zaobljena, lupa levo); „Type on phone“ i zupčanik u istom stilu. Iza: backdrop fokusiranog naslova desno gore (62 % visine), gradijent sleva (pozadina 100 % → 0 % na 40 % širine) i odozdo, plus tamni pojas 115 dp ispod trake | M | da: `backdrop_path` (vidi napomenu A) |
| 6 | **Panel fokusiranog naslova** | nema | iznad reda: naziv 44 sp bold, čipovi godina/tip, značke usluga, „On Netflix and Max“, opis 2 reda 18 sp | M | ne (opis već stiže u `TitleCard.overview`) |
| 7 | **Značke usluga na plakatu** | 28 dp na tamnoj „pilulici“, instalirano = žuti okvir | 32 dp na donjem gradijentu plakata (crna 0 → 92 %), instalirano = zlatna tačka 5 dp u uglu, neinstalirano 62 % providnosti | S | ne |
| 8 | **Ekran naslova (hero)** | plakat levo 260 dp, naziv 34 sp, dugmad 56 dp | backdrop preko celog ekrana, gradijent sleva i odozdo; naziv 64 sp bold; čipovi (godina, tip, opciono žanr); opis 3 reda 19 sp do 440 dp širine; dugme Watch 60 dp, potpuno zaobljeno, ▶ ispred teksta, mali logo usluge desno u dugmetu; u fokusu zlatna površina + sjaj; sporedna Watch dugmad kao staklo. Bez backdrop-a: ista kompozicija na čistoj pozadini, plakat 200 dp desno | M | da: `backdrop_path`; žanr traži listu žanrova (napomena B) |
| 9 | **Boje** (Agoga crno/belo/zlatno, zlatna samo kao akcenat) | plavkasta tamna `#0E1116`, žuta `#FFC94D` | `bg #0C0E11`, `surface #16191D`, `surface-raised #1F2328`, `surface-focus #2A2F36`, `ink-primary #F3F1EC` (topla bela), `ink-secondary #B8BBBF`, `ink-muted #8C9096`, `accent #E3C27A`. Zlatna samo: fokus, tačka „instalirano“, odbrojavanje QR-a. `ok/warn/error` ostaju | S | ne |
| 10 | **Pokret** | 150 ms linearno, bez prelaza ekrana | fokus 200 ms, FastOutSlowIn; backdrop i panel naslova: fade 300–400 ms tek kad fokus stoji 250 ms (da brzo listanje ne treperi); plakati se pojavljuju fade 250 ms (Coil `crossfade`); prelaz ekrana fade 220 ms + pomak 16 dp; skelet pulsira 1,2 s kao do sada | S | ne |
| 11 | **Settings i Keys** | redovi teksta jedan ispod drugog | grupe na karticama `surface` (zaobljenje 16 dp), red 64 dp, naziv levo `ink-secondary`, vrednost desno `ink-primary`; stanje kao tačka + reč („● Working“ zeleno, „● Missing“ crvenkasto); ključ prikazan kao `sk-ant-…3F9` (prva i zadnja 3 znaka); Agoga logo ostaje u podnožju | M | ne |
| 12 | **QR prozor (Type on phone)** | QR i tekst na zatamnjenju | QR na beloj kartici 360 dp sa zaobljenjem 24 dp (tiha zona 4 modula ostaje), levo; desno naslov 44 sp i 3 numerisana koraka (22 sp); odbrojavanje kao tanka zlatna traka 4 dp koja se skraćuje + „Closes in 45 s“ 14 sp; iza zamućeni ekran zamenjen tamnim scrim-om 90 % | S | ne |

### Skala slova (tačka 1)

| Uloga | Pre | Posle | Gde |
|---|---|---|---|
| `hero` (nova) | – | 64 sp / 700 / 1,0, razmak slova −1 % | naziv na ekranu naslova |
| `display` | 34 / 700 / 1,15 | 44 / 700 / 1,1 | naziv u panelu pretrage, naslov QR prozora, E3 |
| `headline` | 26 / 600 / 1,2 | 26 / 600 / 1,2 (isto) | upit u traci, naslovi Settings/Keys (28 sp) |
| `title` | 20 / 600 / 1,25 | 22 / 600 / 1,25 | dugmad, naslovi odeljaka |
| `body` | 18 / 400 / 1,4 | 19 / 400 / 1,45 | opis, poruke |
| `label` | 16 / 500 / 1,3 | 16 / 600 / 1,3 | „Titles · 8 results“, sporedna dugmad |
| `chip` (nova) | – | 15 / 600 / 1,2, razmak slova +1 % | čipovi godina/tip/žanr |
| `caption` | 14 / 400 / 1,3 | 14 / 400 / 1,3 (isto) | TMDB napomena, verzija, odbrojavanje |

Pravilo „ništa ispod 14 sp“ ostaje. Font ostaje sistemski Roboto. Opcija za kasnije: serifni naslov (Agoga DNA, npr. Source Serif 4) samo za `hero`; traži dodavanje fajla fonta u `res/font` (nije biblioteka), napor S.

## Napomene za Boby-ja i tim
- **A. `backdrop_path`:** TMDB ga vraća u istim odgovorima pretrage i detalja koje već zovemo; treba ga dodati u `TmdbDto`, `TitleCard` i `TmdbImages` (`w1280` za ceo ekran, `w780` za zaglavlje pretrage). Nema novog poziva ni ključa.
- **B. Žanr čip:** traži `genre_ids` + jednom keširanu listu žanrova (`/genre/movie/list`, `/genre/tv/list`). Opciono; bez toga čipovi su samo godina i tip.
- **C. Zamućenje:** `Modifier.blur` radi tek od Androida 12, a minSdk je 28; zato predlog koristi gradijente i providnost, ne pravo zamućenje. Obojena senka za zlatni sjaj radi od API 28.
- **D. Ugovor:** `DesignTokensTest` poredi tokene sa DESIGN.md. Šta god se usvoji, prvo menjam DESIGN.md (ja), pa Amelia tokene i test u istoj priči.
- **E. Fokus i čitljivost:** fokus i dalje uvek ima okvir + uvećanje zajedno. Tekst preko backdrop-a ima najmanje 7:1 zahvaljujući gradijentu (proveriti na TV-u na najsvetlijem backdrop-u, npr. animirani naslovi).
- **F. Skice:** sadrže isečke TMDB plakata, logotipa usluga i snimka ekrana TV-a, pa nisu u javnom repou; Boby ih je premestio u privatni folder (`tv-finder-privatno/premium-predlog`).

## Predlog redosleda ako se sve usvoji
1. Boje + skala slova + fokus + Coil crossfade (tačke 1, 4, 9, 10): jedna priča, S–M, najveći efekat za najmanje rada.
2. Kartica bez teksta + panel naslova + značke (3, 6, 7): M.
3. Backdrop u zaglavlju i hero ekran naslova (5, 8): M, posle dodavanja `backdrop_path`.
4. Settings/Keys i QR (11, 12): S–M, kad prođe ostalo.
