---
title: TV Finder — Agoga logo (banner, ikona, logo u aplikaciji)
author: Sally (UX)
updated: 2026-12-17 (usklađeno sa 0.1a, #152)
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
| Splash ikona, znak 150 dp (xhdpi) | 300 px | smanjenje 0,72× | oštro; xxhdpi/xxxhdpi se ne prave, Android uzima xhdpi |
| Banner u xxhdpi/xxxhdpi (480x270, 640x360), ako bi se ikad tražio | 312–416 px | 0,75–1,0× | na granici, bez rezerve |

**Zaključak:** za ono što v1 traži rezolucija je **dovoljna**: svuda se slika samo smanjuje. Ne fali ništa. Jedino ograničenje: veći banner od 640x360 ili logo preko celog ekrana ne mogu iz ovog PNG-a. Za to bi trebao vektorski izvor (SVG ili PDF) od Aleksandra. Za v1 ne treba, pa ga ne tražim.

## 1. Android TV banner (red aplikacija)

- **Veličina:** 320x180 px, `drawable-xhdpi/banner.png`, u manifestu `android:banner` na `<application>`.
- **Pozadina:** čisto crna `#000000`, preko celog banera, bez zaobljenja (sistem sam zaobli i označi fokus).
- **Znak:** `logo-agoga-belo.png` obrezan na 418x81 i proporcionalno smanjen na **208 px širine** (oko 40 px visine), centriran vodoravno. Gornja ivica znaka je na y = 50 px.
- **Ime aplikacije:** „TV Finder“ ispod znaka, 18 px razmaka. Font je **Segoe UI** regular, 26 px, boja `#E2E3E2` (DNA, tekst na tamnom). Isti je kao na skici koju je Aleksandar odobrio (#136); baner je gotov PNG, pa TV ne mora da ima taj font. Font ne ide u repozitorijum (Microsoft licenca). Skripta proverava SHA-256 fonta; bez tačnog fajla ne pravi baner nego zadržava onaj iz repozitorijuma (Amelia #154). Ime se crta fontom jer nije deo znaka; ne sme da izgleda kao deo wordmarka.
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
| **Splash pri hladnom pokretanju** | da | Bez biblioteke (Boby #137), vidi „Splash“ ispod. Pozadina `#000000`, beli znak širine 150 dp, centriran. Od #165 aplikacija sama drži splash **500 ms** i gasi ga prelazom od **200 ms** (priča 0.1b). Bez animacije tri tačke. Posle splasha prozor je `{colors.bg}` `#0E1116`, nikad beo. |
| **E4 Settings, podnožje** | da | beli wordmark visine 20 dp, levo, u istom redu sa TMDB napomenom i verzijom: `[AGOGA]  v1.0.0`. Nije fokusabilan. Pošto stoji na `{colors.bg}` umesto na crnoj, oko njega je crna pločica (`#000000`, `{rounded.sm}`, 8 dp unutrašnje margine), po DNA pravilu da je logo uvek bela reč na crnom. |
| E1 Search, traka upita | ne | traka je za upit i mikrofon; logo tu odvlači fokus i troši širinu. |
| E2 Title, E3 Search in app | ne | ekran pripada naslovu i usluzi. |
| Čekanje (tri tačke iz „O“ kao loader, kako DNA predlaže) | ne u v1 | već imamo skelet kartica (DESIGN.md), a dva načina čekanja zbunjuju. Može kasnije, ako Aleksandar želi. |

Paleta aplikacije se zbog loga **ne menja**: žuta ostaje rezervisana za fokus. Zlatna `#BFA36D` iz DNA nije uvedena, jer bi se na TV-u mešala sa žutim fokusom. Ako Aleksandar želi da cela aplikacija bude u Agoga bojama (zlato i grafit), to je posebna odluka: menjao bi se fokus, a kontrast bi trebalo ponovo proveriti.

## Splash (usklađeno 2026-12-17, #152; dopunjeno #166, priča 0.1b)

**Zašto dopuna:** na Philips 70PUS8505 (Android 12) sistemski splash se ne vidi. Snimak hladnog starta na 8 fps ide pravo sa launchera u aplikaciju (#164, `docs/05-test/snimci-0.2-tv/hladni-start-8fps.png`). Aleksandar je izabrao pravi splash (#165). Time se ukida moje ranije pravilo „ne zadržava se veštački“: splash se sada namerno drži.

Splash ima dva sloja. Sistemski ostaje da nema belog bleska pre prvog kadra; Compose splash je ono što se na TV-u zaista vidi.

### Sloj 1: sistemski splash (ostaje iz 0.1a, bez izmena)

- **Bez core-splashscreen biblioteke** (Boby #137). Dva puta, oba izgledaju isto:
  - **Android 12+:** sistemski splash iz teme u `values-v31`: `windowSplashScreenBackground` = `#000000`, `windowSplashScreenAnimatedIcon` = `@drawable/splash_icon`.
  - **Ispod Androida 12:** početna tema sa `windowBackground` = layer-list (crna + centriran znak), a MainActivity vraća glavnu temu pre `super.onCreate`.
- **`splash_icon`:** platno 288 dp, providno. Beli znak širine **150 dp** (oko 29 dp visine), centriran. Uglovi znaka su na oko 76 dp od centra, unutar vidljivog kruga od 192 dp (poluprečnik 96 dp). Pravi se samo za mdpi, hdpi i xhdpi (u xhdpi 300 px od izvornih 418 px, samo smanjenje). Gušće gustine se ne prave, jer bi tražile uvećanje izvora.
- **Ista veličina na oba puta:** i ispod Androida 12 znak je širok 150 dp, a ne 56 dp kao na ikoni. Na snimku sa emulatora (Android TV 11) znak od 56 dp je na 3 m jedva tačka. Layer-list zato koristi isti `splash_icon`.
- **Posle splasha:** `windowBackground` glavne teme je `#0E1116` (`{colors.bg}`), a privremeni ekran ima tamnu šemu, da nema belog bleska (Murat #149, zatvoreno u #155).

### Sloj 2: splash u aplikaciji (Compose, priča 0.1b)

| Šta | Odluka |
|---|---|
| Biblioteka | nijedna nova; samo Compose koji već postoji. Bez `core-splashscreen`. |
| Izgled | ceo ekran `#000000`. U centru `Image(painterResource(R.drawable.splash_icon))` u kutiji **288x288 dp**, pa je beli znak širok **150 dp**, isto kao na sistemskom splashu. Bez teksta, bez imena aplikacije, bez animacije znaka. |
| Zašto `splash_icon`, a ne `logo_agoga` | `logo_agoga` je napravljen za 20 dp visine (Settings); za 150 dp bi se uvećavao i bio mutan. `splash_icon` je već tačna veličina i isto mesto kao sistemski splash, pa na uređaju gde se sistemski vidi prelaz između njih se ne primećuje. |
| Trajanje | vidljiv najmanje **500 ms**, mereno od prvog iscrtanog kadra splasha (ne od `onCreate`). Na snimku od 8 fps to je bar 4 kadra. Ne produžava se dok se nešto učitava: E1 ne čeka mrežu. |
| Prelaz | splash nestaje promenom providnosti 1 → 0 za **200 ms**, linearno. Ispod je već iscrtan prvi ekran na `{colors.bg}` `#0E1116`. Ukupno oko 700 ms. Znak se ne pomera i ne skalira. |
| Kad se prikazuje | samo kad Activity nastane iznova, bez sačuvanog stanja (`savedInstanceState == null`): hladan start, ili ponovno otvaranje posle toga što je sistem ugasio proces. **Ne** prikazuje se pri povratku iz pozadine (Activity živa), posle rotacije ili druge promene konfiguracije, ni kad Android ponovo napravi Activity iz sačuvanog stanja. **Posle Back:** od Androida 12 Back na korenskom ekranu ne gasi Activity nego šalje aplikaciju u pozadinu, pa je ponovno otvaranje topli start, bez splasha (Recenzent M2, #169); to je na Philipsu očekivano. Nema posebnog podatka „prikazan“; jedini uslov je `savedInstanceState == null` (#176). |
| Taster OK i D-pad | **ne preskaču** splash. 500 ms je kraće od vremena da se reaguje, a preskakanje bi lako aktiviralo prvi element ispod. Pritisci tokom splasha i prelaza se gutaju; fokus dobija prvi ekran tek kad splash nestane. |
| Taster Back | radi kao inače: vraća na launcher, odmah, bez čekanja (na Androidu 12+ aplikacija ostaje u pozadini, vidi red iznad). Splash ne registruje svoj Back. |
| Konstante | dve imenovane konstante na jednom mestu: `SPLASH_VISIBLE_MS = 500`, `SPLASH_FADE_MS = 200`. Ako Aleksandar posle gledanja na TV-u traži drugo trajanje, menja se samo broj. |
| Pristupačnost | splash nije fokusabilan; `contentDescription = null` (ukras, ime aplikacije TalkBack već čita). |

**Ne:** zlatna, teal, gradijent, animacija tri tačke, zvuk, tekst „Učitavanje“, ponovni splash pri svakom vraćanju u aplikaciju.

## Za Ameliju (konačni resursi)

1. Kao izvor koristi samo `docs/00-izvor/brand/logo-agoga-belo.png` i `logo-agoga-kvadrat.png`. Fajlove ne menjaj; skaliraj LANCZOS-om ili Android Studio Image Asset alatom.
2. `drawable-xhdpi/banner.png` (320x180) prema odeljku 1. Ime „TV Finder“ može kao tekst u PNG-u, jer baner ne podržava sistemski tekst preko slike.
3. `mipmap-anydpi-v26/ic_launcher.xml` sa background (crna boja), foreground (PNG po gustinama) i monochrome; legacy `mipmap-*/ic_launcher.png` iz kvadrata.
4. Splash prema odeljku „Splash“; podnožje Settings sa logom prema odeljku 3 (priča 1.4).
5. Skripta za skicu je [mockups/brand/napravi_pregled.py](mockups/brand/napravi_pregled.py). Možeš je uzeti kao početak, ali ona pravi skicu, ne konačni resurs (font i gustine proveri sama).

## Animirani splash (4.6)

**Ko i zašto:** Sally, 2026-12-17. Aleksandar za pilot traži „seksi“ splash (#205); priča 4.6 se zato povlači napred (prototip/pilot, #187). Ovaj odeljak **zamenjuje izgled i vreme sloja 2** iz 0.1b. Sloj 1 (sistemski splash) ostaje bajt po bajt isti.

**Ideja:** na čistoj crnoj tanka bela linija, kao pero, iscrta spartansku (korintsku) kacigu iz profila; ispod nje se ispiše AGOGA; preko slova jednom pređe zlatni odsjaj; kratko zastane; nestane u aplikaciju. Filmski, tiho, bez crtaćkog izgleda. Skica završnog kadra: [splash-4.6-zavrsni-kadar.png](mockups/brand/splash-4.6-zavrsni-kadar.png).

### Izgled

| Šta | Odluka |
|---|---|
| Pozadina | ceo ekran `#000000` (DNA: čista crna samo uz znak). |
| Kaciga | korintska kaciga **iz profila, okrenuta udesno**: luk perjanice sa kosim vlasima, kupola, obrva iznad oka, bademasti otvor oka, štitnik za nos, obrazni štitnik do brade, urez kod uha, štitnik za vrat koji se širi nazad. Samo linije, bez ispune. Crta se u kodu kao vektorske putanje (Compose `Path`), ne kao slika. |
| Veličina kacige | visina oko **40 % visine ekrana** (na 1080p oko 432 px), vodoravno centrirana. |
| Linija | bela. Obris kacige **2 dp**; detalji (perjanica, oko, obrva, slepoočnica, obraz) **1,25 dp**; vlasi perjanice 1 dp sa providnošću 55 %. Okrugli krajevi i spojevi. |
| Vrh pera | dok se linija crta, na njenom vrhu je mala meka bela tačka (sjaj oko 6 dp, providnost do 60 %), da se vidi da „pero“ crta. Nestaje kad se ta linija završi. |
| Znak AGOGA | postojeći `splash_icon` (beli znak širine **150 dp**, isti kao sistemski splash), ispod kacige, razmak **28 dp**. Slova se **ne crtaju ponovo**: znak se otkriva maskom. Ceo par kaciga + znak je vertikalno centriran. |
| Kamera | ceo par se tokom animacije neprimetno približi: razmera 0,96 → 1,00 (sporo, bez trzaja). |
| Zlatni odsjaj | DNA ima zlato (`#BFA36D`, svetlije `#D5BF8A`), pa je dozvoljen **jedan** prolaz uske dijagonalne trake samo preko slova znaka (ne preko kacige, ne preko crne). Traka je providna → zlatna → providna. Zlatna se ovde ne meša sa žutim fokusom, jer splash nema fokus. Van splasha pravilo iz odeljka 3 važi: zlata u aplikaciji nema. |
| Kraj | ceo sloj (crna, kaciga, znak) bledi 1 → 0, ispod je već iscrtan prvi ekran na `{colors.bg}` `#0E1116`. Nikad beo ni siv kadar. |

### Vreme (ukupno 4,0 s, Aleksandrova odluka #206; meri se od prvog iscrtanog kadra, kao u 0.1b)

| ms | Šta se dešava | Kriva |
|---|---|---|
| 0–100 | samo crna (preuzimanje od sistemskog splasha) | — |
| 100–1500 | obris kacige se iscrtava | brzo pa sporo (FastOutSlowIn) |
| 300–1600 | perjanica: unutrašnji i spoljni luk | brzo pa sporo |
| 800–1750 | oko, obrva, slepoočnica, obraz | brzo pa sporo |
| 1100–1900 | vlasi perjanice, jedna za drugom sleva nadesno | linearno po vlasi |
| 1800–2800 | znak AGOGA se otkriva sleva nadesno, maska sa mekom ivicom (oko 25 % širine znaka) | sporo na kraju (LinearOutSlowIn) |
| 2400–3100 | zlatni odsjaj prelazi preko slova | brzo pa sporo |
| 0–3500 | približavanje 0,96 → 1,00 | brzo pa sporo |
| 2800–3500 | mirno držanje celog kadra (0,7 s) | — |
| 3500–4000 | nestajanje 1 → 0 u aplikaciju (0,5 s) | linearno |

Crtanje kacige traje oko 1,8 s (100–1900), znak 1,0 s, držanje 0,7 s, nestajanje 0,5 s. Sva trajanja su imenovane konstante na jednom mestu (`SplashTiming.kt`); ako Aleksandar na TV-u traži drugačiji ritam, menjaju se samo brojevi tamo. Ukupno tačno **4000 ms**; OK ga uvek skraćuje.

### Daljinski

| Taster | Ponašanje |
|---|---|
| **OK** (DPAD_CENTER, ENTER, NUMPAD_ENTER, BUTTON_A) | **preskače**: splash se gasi na sledećem kadru, bez nestajanja, i odmah je tu prvi ekran. Taj pritisak (i njegovo otpuštanje i ponavljanja dok se drži) **ne stiže** do prvog ekrana, pa ništa ispod ne aktivira. Ovo menja pravilo iz 0.1b „OK ne preskače“: 4 s je dovoljno dugo da neko poželi da preskoči. |
| D-pad (gore, dole, levo, desno i dijagonale) | guta se kao u 0.1b; ne preskače, ne pomera fokus. |
| Back | kao u 0.1b: izlazi odmah, splash ne registruje svoj Back. |
| Jačina zvuka, mediji | prolaze. |

Fokus dobija prvi ekran tek kad splash nestane (kao u 0.1b).

### Kad se prikazuje

Nepromenjeno iz 0.1b: samo kad Activity nastane bez sačuvanog stanja (`savedInstanceState == null`). Ne pri povratku iz pozadine, posle promene konfiguracije ni posle ponovnog pravljenja iz sačuvanog stanja.

### Pristupačnost

Splash nije fokusabilan, nema teksta za čitač (`contentDescription = null`): ukras, ime aplikacije TalkBack već čita. Ako sistem ima isključene animacije, splash i dalje traje svoje vreme (koristi sat kadrova, ne sistemsku skalu animacija); preskače se sa OK.

**Ne:** Lottie ili bilo koja nova biblioteka, zvuk van odeljka „Zvuk splasha (4.6)“ (dodat 2026-12-17, #212), crtani stil, popunjena kaciga, teal, gradijent preko cele pozadine, više od jednog zlatnog odsjaja, tekst „Učitavanje“, ponovni splash pri vraćanju u aplikaciju.

## Zvuk splasha (4.6)

**Ko i zašto:** Sally, 2026-12-17. Aleksandar: „Sjajan splash, može li on da ima i neki ton“ (#212). Boby (#213): zvuk se **sintetiše u kodu** (PCM kroz `AudioTrack`), bez preuzetih zvučnih fajlova, jer je repo javan (MIT), a licence SFX paketa ne dozvoljavaju uvek redistribuciju. Bez nove biblioteke i bez nove dozvole.

**Ideja:** zvuk prati sliku, ne vodi je. Dok pero crta kacigu čuje se jedva čujan dah vazduha; kad se otkrije AGOGA, jedan dubok, topao, nizak udar („thrum“), kao u najavi filma; na zlatni odsjaj sitan visok sjaj; sve utihne pre nego što nestane slika. Premium i filmski; ne gong, ne „ding“, ne crtać.

### Znakovi zvuka (isti sat kao slika: 0 = prvi iscrtani kadar splasha)

| ms | Zvuk | Kako (sinteza) | Nivo |
|---|---|---|---|
| 0–100 | tišina | — | — |
| 100–1900 | „pero“: tihi šum vazduha dok se kaciga crta (obris, perjanica, detalji, vlasi) | beli šum kroz pojasni filtar (oko 1,5–5 kHz), lagano talasanje jačine; ulaz oko 0,12 s, izlaz oko 0,25 s, gotovo na 1900 | vrlo tiho, oko 24 dB ispod udara |
| ~1800 | udar na otkrivanje AGOGA (početak maske znaka) | slojeviti sinusi 55 Hz i 65 Hz, blag pad visine (oko 8 % u prvih 80 ms), meki 2. harmonik (110 Hz) i malo 3. (165 Hz) da se čuje i na zvučnicima TV-a koji ne daju duboki bas; kratak meki šumni „dodir“ za napad; napad oko 6 ms, opadanje oko 1,2 s | najglasniji deo: vrh oko **−12 dBFS** |
| 2400–3100 | sjaj na zlatni odsjaj | tri tiha visoka sinusa (oko 2,6 / 3,5 / 5,3 kHz) sa blagim treperenjem (oko 9 Hz), meki prozor preko celog odsjaja | tiho, oko 20 dB ispod udara |
| 3500–3950 | utišavanje zajedno sa slikom | ukupna jačina linearno 1 → 0 | — |
| 3950–4000 | tišina | — | — |

Ukupno tačno **4,0 s**, ista konstanta kao slika (`SPLASH_TOTAL_MS`). Početci znakova se vezuju za konstante iz `SplashTiming.kt` (pero = `SPLASH_SHELL_START_MS`…`SPLASH_HAIR_END_MS`, udar = `SPLASH_WORDMARK_START_MS`, sjaj = `SPLASH_GLINT_START_MS`…`SPLASH_GLINT_END_MS`, utišavanje = `SPLASH_FADE_START_MS`), pa promena ritma slike pomera i zvuk.

### Tehnički okvir

| Šta | Odluka |
|---|---|
| Format | PCM 16-bit, mono, 44,1 kHz, ceo zvuk unapred (4,0 s, 176 400 uzoraka). |
| Glasnoća | vrh oko **−12 dBFS** (umereno; nikad do 0 dBFS, bez klipovanja). |
| Tok | **media** (`USAGE_MEDIA`, `CONTENT_TYPE_SONIFICATION`): prati jačinu TV-a sa daljinskog; kad je TV utišan, nema ga. |
| Kad se čuje | samo kad se splash prikazuje (Activity bez sačuvanog stanja, hladan start). Ne pri povratku iz pozadine ni posle promene konfiguracije. |
| OK (preskakanje) | zvuk se ne seče tvrdo: brzo utišavanje **80 ms**, pa stop. |
| Kraj / izlazak | kad splash nestane ili Activity stane (Home, Back), zvuk se zaustavlja i oslobađa. |
| Sinhronizacija | zvuk kreće na prvom kadru splasha; ako je zvuk spreman sa zakašnjenjem, kreće od mesta koje odgovara proteklom vremenu, da udar ostane na AGOGA. |

**Za proveru (Boby, na TV-u):** da li se udar čuje na zvučnicima Philipsa (duboki deo često nestaje, zato su tu 2. i 3. harmonik), da li pada tačno na otkrivanje AGOGA (TV može imati kašnjenje zvuka od nekoliko desetina ms) i da li je „pero“ dovoljno tiho da se ne doživi kao šum u signalu. Fajl za slušanje pre TV-a: `tv-finder-privatno/splash-zvuk.wav`.

**Ne:** preuzeti zvučni fajlovi ili zvučne biblioteke, gong, zvonce, melodija, glas, zvuk pri povratku u aplikaciju, glasnije od −12 dBFS, zvuk koji traje posle nestanka slike.
