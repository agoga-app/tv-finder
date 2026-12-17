---
title: Gate priče 0.2, deo bez TV-a — nezavisna provera
author: Murat (QA)
date: 2026-12-17
proveren_kod: commit 4032390 (HEAD 28bc83a menja samo dokumente i dnevnik, ne kod)
zahtev: Boby #115, predaja Amelije #113
---

# Gate 0.2a (bez TV-a): PROŠAO, uz pet nalaza o zaštitnim proverama

**Presuda:** deo priče 0.2 bez TV-a je **PROŠAO**. Sve komande prolaze, a kod danas ispunjava kriterijume. Ubačene greške su ipak pokazale pet mesta gde provere ne bi uhvatile prekršaj (§4). Nijedno od njih ne postoji u sadašnjem kodu, pa nijedno ne obara ovaj deo gate-a. N3 i N4 treba zatvoriti pre prve instalacije na TV, a ostale pre gate-a 0.2 sa TV-om.

**KEY-01, traženje po obliku ključa:** slažem se sa Amelijinim tumačenjem, uz dve dopune (§3).

## 1. Komande (pokrenuo Murat)

Prvo pokretanje bez `clean` bilo je skoro sve `UP-TO-DATE`, jer je Amelia gradila pre mene. To je dokaz da keš radi, ali nije nezavisna provera. Zato sam ponovio sa `clean`:

```
gradlew.bat clean buildEnvironment assembleDebug testDebugUnitTest assembleRelease --console=plain
...
|         +--- org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10 -> 2.5.0
> Task :app:checkReleaseMergedManifest
> Task :app:testDebugUnitTest
> Task :app:minifyReleaseWithR8
> Task :app:assembleRelease
BUILD SUCCESSFUL in 23s
95 actionable tasks: 93 executed, 2 up-to-date
EXIT=0
```

- JVM testovi: `Story01BuildContractTest` `tests="10" skipped="0" failures="0" errors="0"`, `Story02ReleaseContractTest` `tests="4" skipped="0" failures="0" errors="0"`.
- `app/build/reports/manifest/release-merged-manifest.txt`: `dozvole: rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` / `problemi: nema`.

```
python -m unittest discover -s tools/tests
Ran 12 tests in 5.802s
OK

python tools/check-secrets.py
OK: ništa nije nađeno (radno stablo i git log -p).            EXIT=0

python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release-unsigned.apk
OK: ništa nije nađeno (radno stablo i git log -p i 1 APK).    EXIT=0
```

Gotov release APK (`apkanalyzer manifest print`, `apksigner verify`):
- 1.296.644 bajtova (R8 radi);
- `package="rs.agoga.tvfinder"` (bez `.debug`), `versionCode="1"`;
- jedina dozvola je `rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`;
- `allowBackup`, `fullBackupContent` i `usesCleartextTraffic` su `false`, `dataExtractionRules` postoji;
- nema `debuggable`;
- `apksigner verify` kaže `DOES NOT VERIFY` (nepotpisan, kako treba bez Aleksandrovog keystore-a).

## 2. Kriterijumi bez TV-a

| Kriterijum (#110, priča 0.2) | Stanje |
|---|---|
| Release sa R8 | ispunjeno: `minifyReleaseWithR8` izvršen, APK 1,3 MB |
| Potpis samo iz `~/.gradle/gradle.properties`, keystore i lozinke ne u repozitorijumu | ispunjeno; bez svojstava APK je nepotpisan (potvrđeno `apksigner`-om) |
| versionCode pravilo i `app/README.md` | ispunjeno (`versionCode` 1 na jednom mestu) |
| `check-secrets.py` sa testom koji pada na ubačenom pogotku | ispunjeno, 12/12; vidi §3 za dopune |
| Provera spojenog manifesta, dozvole iz skupa od tri (#112, #116) | ispunjeno; vidi N3 |
| Instalacija, R1, T1, potpisan APK | čeka Aleksandra kod TV-a (`tv-provere.md`) |

## 3. KEY-01: oblik ključa umesto golog teksta

**Slažem se.** Moj KEY-01 u test planu je rekao „ne nalazi `sk-ant-` ni `eyJ`“. Doslovno primenjeno, to pada na našim sopstvenim dokumentima (test plan, dnevnik, arhitektura), koji te prefikse pominju kao primere. Tada bi se skripta ili isključivala ili bi joj se prestalo verovati. Traženje po obliku rešava upravo to, a mutacija C8 (dokument pominje oba prefiksa) potvrđuje da nema lažne uzbune. U APK-u goli tekst ostaje, i to je tačno, jer u aplikaciji ne sme biti ni pomena. Preciziram KEY-01 ovako: „u stablu i istoriji nijedan niz u obliku ključa; u APK-u ni goli prefiks.“

**Dve dopune** (mutacije u §4), bez kojih se oblik na Windows-u i u istoriji može promašiti:
- **N1:** fajl sačuvan kao UTF-16LE nije pregledan. To je podrazumevano kodiranje za `>` u Windows PowerShell-u 5, a ključeve na ovom laptopu unosi Aleksandar. Popravka: tražiti i UTF-16LE oblik obrazaca (ili dekodirati fajl sa BOM-om `FF FE`).
- **N2:** poruke commitova nisu pregledane. `git log -p` ih prikazuje, ali skripta gleda samo redove koji počinju sa `+`. Popravka: pregledati i `git log --all --format=%B`.

## 4. Ubačene greške (moje, ne Amelijine)

Rađeno u klonu `git clone` van repozitorijuma, posle obrisanom. Pravi kod nisam menjao. Lažni ključevi su sklapani u toku rada i nigde nisu zapisani.

### check-secrets.py

| # | Greška | Ishod | Ocena |
|---|---|---|---|
| C0 | kontrola, bez izmene | ništa | OK |
| C1 | ključ u obliku Anthropic ključa u novom UTF-8 fajlu | uhvaćeno | OK |
| C2 | isti ključ u UTF-16LE fajlu | **nije uhvaćeno** | **N1** |
| C3 | ključ samo u poruci commita | **nije uhvaćeno** | **N2** |
| C4 | JWT dodat pa obrisan u sledećem commitu | uhvaćeno (istorija) | OK |
| C5 | ključ u komitovanom zip fajlu | nije uhvaćeno | ograničenje, niska važnost |
| C6 | ključ u `local.properties` (ignorisan) | nije uhvaćeno | po dizajnu: fajl ne ide u git; ako ga build ubaci u aplikaciju, hvata ga provera APK-a |
| C7 | početak pravog ključa (prefiks i 15 znakova) | uhvaćeno | prihvatljivo: i deo ključa je curenje |
| C8 | dokument pominje `sk-ant-` i `eyJ` | ništa | OK, nema lažne uzbune |
| C9 | ključ razbijen na dva stringa u izvornom kodu | nije uhvaćeno | namerno skrivanje; nijedan skener ga ne hvata, to je posao code review-a |
| A1 | ključ u APK-u, UTF-8, kompresovan | uhvaćeno | OK |
| A2 | ključ u APK-u, UTF-16LE | nije uhvaćeno | niska važnost: build piše stringove u UTF-8 (dex i resursi); pokriva se uz N1 |

### Gradle i manifest (`testDebugUnitTest assembleRelease`, bez `clean`)

| # | Greška | Ishod | Ocena |
|---|---|---|---|
| G0 | kontrola | zeleno | OK |
| G1 | `isDebuggable = true` u release | **zeleno, APK napravljen** | **N5** |
| G2 | `android:networkSecurityConfig` sa `cleartextTrafficPermitted="true"` uz postojeći `usesCleartextTraffic="false"` | **zeleno** | **N3** |
| G3 | `signingConfig = releaseSigning ?: signingConfigs.getByName("debug")` | **zeleno, napravljen `app-release.apk` potpisan debug ključem** | **N4** |
| G4 | `isMinifyEnabled = false` postavljen van `release {}` bloka | build pada (AGP: shrinkResources traži R8) | uhvaćeno, ali ne našim testom |

### Nalazi

- **N1** i **N2:** §3.
- **N3 (pre TV-a):** na Androidu 7 i novijem `networkSecurityConfig` ima prednost nad `usesCleartextTraffic`, pa AD-14 („bez cleartext saobraćaja“) može da se zaobiđe dok `checkReleaseMergedManifest` prijavljuje „problemi: nema“. Popravka: provera traži da spojeni manifest nema `networkSecurityConfig`, ili da ta konfiguracija nema nijedan `cleartextTrafficPermitted="true"`.
- **N4 (pre TV-a):** ništa ne sprečava da release tiho dobije debug potpis. Takav APK bi otišao na TV, a kad Aleksandar posle napravi pravi keystore, promena potpisa traži deinstalaciju koja briše ključeve i knjigu potrošnje (AD-13). Popravka: Story02 test da release `signingConfig` nikad nije `debug`, plus korak u postupku pre instalacije `apksigner verify --print-certs app-release.apk`, gde potpisnik ne sme biti „Android Debug“. Taj korak sam dodao kao napomenu za R1.
- **N5:** release sme biti `debuggable`, a da to ništa ne prijavi. Preostali rizik iz FR-11 (adb pristup tom TV-u) je prihvaćen, ali `debuggable` olakšava čitanje memorije aplikacije preko adb-a bez root-a. Popravka je jeftina: `checkReleaseMergedManifest` odbija `android:debuggable="true"`.

## 5. Šta dalje

- N1–N5 su poslati Amelii kao `neslaganje`. Za svaku popravku treba pokazati da je ista mutacija iz §4 crvena.
- Pri gate-u 0.2 sa TV-om: potpisan `app-release.apk`, `check-secrets.py --apk app-release.apk`, `apksigner verify --print-certs` (potpisnik nije debug), pa R1 i T1 iz `tv-provere.md`.
