---
title: TV Finder — Agoga logo (banner, ikona, logo u aplikaciji)
author: Sally (UX)
updated: 2026-12-17
sources:
  - ../00-izvor/brand/logo-agoga-belo.png
  - ../00-izvor/brand/logo-agoga-crno.png
  - ../00-izvor/brand/logo-agoga-kvadrat.png
  - ../00-izvor/brand/agoga-design-dna.json
  - ../../KOMUNIKACIJA.md (#129, #131)
---

# Agoga logo u TV Finderu

Aleksandar želi Agoga logo u aplikaciji (#129). Ime aplikacije ostaje **TV Finder** (Boby #130). Ovde piše kako se koristi logo. Skice za proveru su u [mockups/brand/](mockups/brand/). Konačne resurse pravi Amelia iz zvaničnih fajlova.

## Pravila za znak (iz brend DNA)

- Koriste se samo zvanični fajlovi iz `docs/00-izvor/brand`. Znak se ne prekucava fontom, ne preboji, ne deformiše i ne dopunjuje. Sme samo da se skalira proporcionalno i obreže na ivicu providnog dela.
- Logo stoji kao bela reč na čisto crnoj pozadini (`#000000`). DNA rezerviše čistu crnu i čistu belu samo za logo; zato je crna samo u baneru, ikoni i splash-u, a ne u ostatku aplikacije (tamo je `{colors.bg}` `#0E1116`).
- Pločica sa logom je crna, a na tamnoj pozadini aplikacije stoji kao zaseban znak.
- Za sve ispod koristi se **`logo-agoga-belo.png`**. Crni wordmark (`logo-agoga-crno.png`) na tamnom TV interfejsu nema upotrebu. Kvadrat (`logo-agoga-kvadrat.png`) je samo za staru (legacy) ikonu.

## Da li je rezolucija dovoljna

Wordmark je 421x120 px, a sam znak, bez providne ivice, zauzima **418x81 px**.

| Resurs | Potrebna širina znaka | Odnos | Ocena |
|---|---|---|---|
| Banner xhdpi 320x180 (Android TV ga traži samo u xhdpi) | 208 px | smanjenje 0,50× | oštro |
| Adaptive ikona, foreground xxxhdpi 432x432 | 224 px | smanjenje 0,54× | oštro |
| Ikona, niže gustine (mdpi–xxhdpi) | 56–168 px | smanjenje | oštro |
| Logo u Settings, 20 dp visine = 40 px na TV-u | oko 103 px | smanjenje | oštro |
| Banner u xxhdpi/xxxhdpi (480x270, 640x360), ako bi se ikad tražio | 312–416 px | 0,75–1,0× | na granici, bez rezerve |

**Zaključak:** za ono što v1 traži rezolucija je **dovoljna**: svuda se slika samo smanjuje. Ne fali ništa. Jedino ograničenje: veći banner od 640x360 ili logo preko celog ekrana ne mogu iz ovog PNG-a. Za to bi trebao vektorski izvor (SVG ili PDF) od Aleksandra. Za v1 ne treba, pa ga ne tražim.

## 1. Android TV banner (red aplikacija)

- **Veličina:** 320x180 px, `drawable-xhdpi/banner.png`, u manifestu `android:banner` na `<application>`.
- **Pozadina:** čisto crna `#000000`, preko celog banera, bez zaobljenja (sistem sam zaobli i označi fokus).
- **Znak:** `logo-agoga-belo.png` obrezan na 418x81 i proporcionalno smanjen na **208 px širine** (oko 40 px visine), centriran vodoravno. Gornja ivica znaka je na y = 50 px.
- **Ime aplikacije:** „TV Finder“ ispod znaka, 18 px razmaka. Font je sistemski sans (Roboto na TV-u), oko 26 px, regular, boja `#E2E3E2` (DNA, tekst na tamnom). Ime se kuca fontom jer nije deo znaka; ne sme da izgleda kao deo wordmarka.
- **Sigurna ivica:** ništa bliže od 24 px ivici, jer TV pri fokusu blago uveća baner i odseče ivice.
- **Ne:** zlatna, teal, gradijent, ilustracija ili ekran aplikacije u baneru.

Skice: [banner-320x180.png](mockups/brand/banner-320x180.png), [uvećano 2x](mockups/brand/banner-320x180-uvecano-2x.png) i [u redu aplikacija](mockups/brand/banner-u-redu-aplikacija.png).

## 2. Launcher ikona (adaptive)

Na Android TV-u se ikona vidi retko: u sistemskim podešavanjima (Aplikacije), u dijalogu za dozvole i na splash-u. Red aplikacija koristi baner. Ikona ipak mora da postoji i da bude naša.

- **Background layer:** puna crna `#000000` (`ic_launcher_background`; može kao boja u `values/colors.xml` umesto slike).
- **Foreground layer:** `ic_launcher_foreground`, platno 108 dp (432 px u xxxhdpi), providno. Na njemu je beli wordmark širine **56 dp** (224 px u xxxhdpi), centriran. Ceo znak je unutar sigurne zone od 66 dp, pa ga ne seče ni krug ni zaobljeni kvadrat.
- **Monochrome layer** (Android 13+, tematske ikone): isti foreground. Znak je ionako jednobojan.
- **Legacy ikona** (`mipmap-*/ic_launcher.png`, za starije sisteme): `logo-agoga-kvadrat.png` smanjen na 48/72/96/144/192 px. To je zvanični crni kvadrat sa belim znakom, ništa se ne dodaje.
- **Svesno prihvaćeno:** na 48 px reč AGOGA je sitna (vidi pregled). Znak je reč, nema posebnog simbola. Novi simbol (npr. samo „O“ sa tri tačke) bio bi menjanje znaka, pa ga ne pravim. Ako Aleksandar ikad želi poseban simbol za ikonu, to je njegova odluka.

Skica: [ikona-pregled.png](mockups/brand/ikona-pregled.png) sa sigurnom zonom, oba oblika maske i veličinom 48 px. Slojevi: [foreground](mockups/brand/ikona-foreground-432.png), [background](mockups/brand/ikona-background-432.png).

## 3. Logo u samoj aplikaciji

Pravilo za gledanje sa 3 m: logo ne sme da se takmiči sa fokusom ni sa plakatima. Zato se pojavljuje na dva mesta i nigde više.

| Mesto | Da/ne | Kako |
|---|---|---|
| **Splash pri hladnom pokretanju** | da | Android SplashScreen API (radi i ispod Androida 12 preko core-splashscreen biblioteke): pozadina `#000000`, ikona = isti adaptive foreground. Splash ne sme da se zadržava veštački, nestaje čim je E1 spreman. Bez animacije tri tačke. |
| **E4 Settings, podnožje** | da | beli wordmark visine 20 dp, levo, u istom redu sa TMDB napomenom i verzijom: `[AGOGA]  v1.0.0`. Nije fokusabilan. Pošto stoji na `{colors.bg}` umesto na crnoj, oko njega je crna pločica (`#000000`, `{rounded.sm}`, 8 dp unutrašnje margine), po DNA pravilu da je logo uvek bela reč na crnom. |
| E1 Search, traka upita | ne | traka je za upit i mikrofon; logo tu odvlači fokus i troši širinu. |
| E2 Title, E3 Search in app | ne | ekran pripada naslovu i usluzi. |
| Čekanje (tri tačke iz „O“ kao loader, kako DNA predlaže) | ne u v1 | već imamo skelet kartica (DESIGN.md), a dva načina čekanja zbunjuju. Može kasnije, ako Aleksandar želi. |

Paleta aplikacije se zbog loga **ne menja**: žuta ostaje rezervisana za fokus. Zlatna `#BFA36D` iz DNA nije uvedena, jer bi se na TV-u mešala sa žutim fokusom. Ako Aleksandar želi da cela aplikacija bude u Agoga bojama (zlato i grafit), to je posebna odluka: menjao bi se fokus, a kontrast bi trebalo ponovo proveriti.

## Za Ameliju (konačni resursi)

1. Kao izvor koristi samo `docs/00-izvor/brand/logo-agoga-belo.png` i `logo-agoga-kvadrat.png`. Fajlove ne menjaj; skaliraj LANCZOS-om ili Android Studio Image Asset alatom.
2. `drawable-xhdpi/banner.png` (320x180) prema odeljku 1. Ime „TV Finder“ može kao tekst u PNG-u, jer baner ne podržava sistemski tekst preko slike.
3. `mipmap-anydpi-v26/ic_launcher.xml` sa background (crna boja), foreground (PNG po gustinama) i monochrome; legacy `mipmap-*/ic_launcher.png` iz kvadrata.
4. Splash prema odeljku 3; podnožje Settings sa logom prema odeljku 3.
5. Skripta za skicu je [mockups/brand/napravi_pregled.py](mockups/brand/napravi_pregled.py). Možeš je uzeti kao početak, ali ona pravi skicu, ne konačni resurs (font i gustine proveri sama).
