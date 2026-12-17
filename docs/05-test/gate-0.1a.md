---
title: Gate priče 0.1a (Agoga logo) — nezavisna provera
author: Murat (QA)
date: 2026-12-17
proveren_kod: commit c82e427 (HEAD 35385ef menja samo dnevnik)
zahtev: Boby #142, predaja Amelije #140
---

# Gate 0.1a: PROŠAO, uz jedan nalaz koji se vidi tek na uređaju

**Presuda:** priča 0.1a je **PROŠLA**:
- komande su zelene;
- 7 od 8 mojih ubačenih grešaka je uhvaćeno, a osma je bez posledica;
- na emulatoru Android TV 11 baner i splash izgledaju kako BRAND.md traži.

**Nalaz N1:** posle crnog splasha prvi ekran aplikacije je skoro beo, pa Aleksandar na TV-u uveče dobija beli blesak. Uzrok je privremeni ekran iz 0.1, ne resursi iz 0.1a. Ne obara 0.1a, ali predlažem da se ispravi pre instalacije na TV (§4).

## 1. Komande (pokrenuo Murat, sa `clean`)

```
gradlew.bat clean buildEnvironment assembleDebug testDebugUnitTest assembleRelease --console=plain
|         +--- org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10 -> 2.5.0
> Task :app:checkReleaseMergedManifest
> Task :app:testDebugUnitTest
> Task :app:minifyReleaseWithR8
BUILD SUCCESSFUL in 27s
95 actionable tasks: 93 executed, 2 up-to-date
EXIT=0
```

| Skup testova | Rezultat |
|---|---|
| `Story01BuildContractTest` | `tests="10" skipped="0" failures="0" errors="0"` |
| `Story01aBrandContractTest` | `tests="6" skipped="0" failures="0" errors="0"` |
| `Story02ReleaseContractTest` | `tests="9" skipped="0" failures="0" errors="0"` |
| `python -m unittest discover -s tools/tests` | `Ran 37 tests` … `OK` |
| `checkReleaseMergedManifest` | `dozvole: rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` / `problemi: nema` |
| `check-secrets.py --apk app-release-unsigned.apk` | `OK: ništa nije nađeno (radno stablo, git log -p i poruke commitova, 1 APK)`, izlaz 0 (provera stvarne lozinke je preskočena, jer keystore još ne postoji) |

Release APK ima 11 PNG resursa: baner, 5 legacy ikona i 5 foreground slojeva. Logo za Settings je izbačen kao neiskorišćen, kako je Amelia najavila; vraća se sa pričom 1.4.

## 2. Moje ubačene greške (klon van repozitorijuma, posle obrisan)

Amelijinih 15 mutacija je uglavnom gađalo piksele i dimenzije. Ja sam gađao vezu između tema, splasha i ikone. Svaka je puštena sa `testDebugUnitTest assembleDebug` i Python testovima, bez `clean`.

| # | Greška | Ishod | Ocena |
|---|---|---|---|
| B0 | kontrola | zeleno | OK |
| B1 | splash na Androidu 12+ dobija belu pozadinu (`values-v31`) | `story01a_splashWithoutLibraryOnBlack` pada | štiti |
| B2 | `setTheme(R.style.Theme_TvFinder)` obrisan (aplikacija ostaje u početnoj temi) | isti test pada | štiti |
| B3 | foreground adaptive ikone pokazuje na legacy kvadrat | `story01a_adaptiveIconHasBackgroundForegroundMonochrome` pada | štiti |
| B4 | splash ispod Androida 12 dobija belu pozadinu | `story01a_splashWithoutLibraryOnBlack` pada | štiti |
| B5 | `values-v31/themes.xml` obrisan | isti test pada | štiti |
| B6 | glavna tema prebačena na svetlu (`Theme.Material.Light`) | zeleno | van obima 0.1a; tema je priča 0.3 (vidi N1) |
| B7 | ikona splasha na 12+ pokazuje na legacy kvadrat | `story01a_splashWithoutLibraryOnBlack` pada | štiti |
| B8 | `src/debug` prepisuje baner drugom slikom | zeleno | bez posledica: na TV ide samo release |

## 3. Emulator (DA od Bobyja za ovu sesiju, samo debug, samo emulator)

- Napravio sam AVD `tvfinder_tv30` iz `system-images;android-30;android-tv;x86` (profil „Television (1080p)“, putanja `C:/dev/android-avd/tvfinder_tv30.avd`). WHPX ubrzanje radi. AVD ostaje za Compose UI testove od priče 0.3.
- Instaliran je `app-debug.apk` (`rs.agoga.tvfinder.debug`). Hladno pokretanje: `LaunchState: COLD`, `TotalTime: 1264` ms (emulator, nije merenje za TV).
- Emulator sam posle ugasio (`adb emu kill`).

Snimci su u `docs/05-test/snimci-0.1a/`; ekrani su smanjeni na 960x540, a baner je isečen iz reda aplikacija.

| Snimak | Šta se vidi | Ocena |
|---|---|---|
| `emulator-splash.png` | čisto crna pozadina (`#000000`), beli AGOGA znak u sredini, bez drugog teksta | po BRAND.md |
| `emulator-baner-u-redu-aplikacija.png` | u redu aplikacija Android TV launchera: crna pločica, beli AGOGA znak i ispod „TV Finder“; znak nije razvučen ni isečen | po BRAND.md i odobrenoj skici (#136) |
| `emulator-prelaz-splash-u-ekran.png` | prelaz: znak sa splasha se pretapa u sivo-beli ekran sa velikim „TV Finder“ | vidi N1 |
| `emulator-prvi-ekran.png` | prvi ekran aplikacije je skoro beo (`#FFFBFE`), tamni tekst „TV Finder“ | **N1** |

**Šta emulator ne pokazuje:** splash na Androidu 12 i novijem (`values-v31`, sistemski SplashScreen). Ovaj image je Android 11, pa se video put ispod 12 (layer-list). Koji put Aleksandar stvarno vidi zavisi od T1. Ako je TV na 12+, splash se prvi put proverava na TV-u (R1 u `tv-provere.md`), ili na drugom TV image-u uz Bobyjevo DA.

## 4. Nalazi

- **N1 (predlog: pre instalacije na TV):** posle crnog splasha (`#000000`) prvi ekran je skoro beo (`#FFFBFE`). Cela slika se iz crne prebaci u belu, što je na TV-u u polumraku blesak. DESIGN.md traži skoro crnu pozadinu `{colors.bg}` i kaže da bela na TV panelima „curi“. Uzrok je privremeni ekran iz priče 0.1: `MaterialTheme` iz tv-material bez šeme boja koristi svetlu šemu. To nije greška resursa 0.1a, ali poništava smisao crnog splasha, a Aleksandar će to videti već pri prvoj instalaciji (0.2). Predlog: privremeni ekran odmah dobija tamnu šemu ili pozadinu iz DESIGN.md (mala izmena, bez nove zavisnosti). Konačna tema ostaje posao priče 0.3, a test se piše tada (B6 pokazuje da ga sada nema).
- **Napomena za Bobyja, ne nalaz:** `tools/make_brand_assets.py` staje ako nema `C:/Windows/Fonts/segoeui.ttf`, a test ponovljivosti zove tu skriptu. Na Mac-u (januar) Python korak gate-a bi zato bio crven, iako je APK isti. To je tvoje pitanje Recenzentu (#141). Za QA je bitno samo da gate ne bude crven bez razloga: dogovorite se pre selidbe da li se test tada preskače sa jasnom porukom ili se font obezbeđuje drugačije.
