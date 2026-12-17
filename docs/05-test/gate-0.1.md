---
title: Gate priče 0.1 — nezavisna provera
author: Murat (QA)
date: 2026-12-17
proveren_kod: commit 6ba9ab2 (764631d dodaje samo review, bez izmene koda)
zahtev: Boby #097, predaja Amelije #094
---

# Gate 0.1: PROŠAO, uz četiri nalaza o snazi testova

**Presuda:** gate 0.1 je **PROŠAO**. Sve tri komande gate-a prolaze bez ijednog `-x`, posle `clean`. Sadašnje stanje koda ispunjava kriterijume priče, a to sam proverio i na gotovom APK-u, ne samo kroz testove. Testovi ugovora ipak ne štite sve što tvrde (§3). Nalazi N1 i N3 moraju biti zatvoreni pre gate-a priče 0.2, jer 0.2 gradi na istim testovima. Za 0.1 ne blokiraju, jer je stvarno stanje danas ispravno.

## 1. Komande (pokrenuo Murat, ne Amelia)

```
cd C:/agoga-lab/tv-finder
set JAVA_HOME=C:/Program Files/Microsoft/jdk-17.0.21.21-hotspot
gradlew.bat clean buildEnvironment assembleDebug testDebugUnitTest --console=plain
```

Izlaz (izvod, ceo log je lokalni i nije u repozitorijumu):

```
> Task :app:clean
> Task :buildEnvironment
+--- com.android.application:com.android.application.gradle.plugin:9.5.3
|    \--- com.android.tools.build:gradle:9.5.3
|         +--- org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10 -> 2.5.0
+--- org.jetbrains.kotlin.plugin.compose:org.jetbrains.kotlin.plugin.compose.gradle.plugin:2.5.0
...
> Task :app:checkDebugAarMetadata
...
> Task :app:assembleDebug
> Task :app:compileDebugUnitTestKotlin
> Task :app:testDebugUnitTest

BUILD SUCCESSFUL in 18s
45 actionable tasks: 45 executed
EXIT=0
```

`checkDebugAarMetadata` je izvršen i nije preskočen (to je bila blokada iz #083).

Rezultat testova (`app/build/test-results/testDebugUnitTest/TEST-rs.agoga.tvfinder.Story01BuildContractTest.xml`): `tests="7" skipped="0" failures="0" errors="0"`:
`story01_sdkLevelsMatchAd13`, `story01_manifestRequestsOnlyApprovedPermissions`, `story01_manifestDisablesBackupAndCleartext`, `story01_onlyGoogleAndMavenCentralRepositories`, `story01_mainActivityHasLeanbackLauncherCategory`, `story01_debugBuildHasOwnName`, `story01_versionsLiveOnlyInVersionCatalog`.

## 2. Kriterijumi priče 0.1, provereni nezavisno

| Kriterijum | Kako sam proverio | Stanje |
|---|---|---|
| `buildEnvironment`, `assembleDebug`, `testDebugUnitTest` prolaze bez `-x` | §1 | ispunjeno |
| Kotlin 2.5.0 radi sa AGP 9.5.3 (R12) | `kotlin-gradle-plugin:2.2.10 -> 2.5.0` u `buildEnvironment`, kod se prevodi | ispunjeno; R12 zatvoren |
| compileSdk 37.1, targetSdk 36, minSdk 28 | `apkanalyzer manifest print app-debug.apk`: `compileSdkVersion="37"`, `targetSdkVersion="36"`; `app/build.gradle.kts` | ispunjeno |
| Paket i debug sufiks | APK: `package="rs.agoga.tvfinder.debug"` | ispunjeno |
| `allowBackup=false`, `usesCleartextTraffic=false`, leanback launcher | spojeni manifest debug APK-a (`apkanalyzer`) | ispunjeno |
| Dozvole po AD-14 | spojeni manifest ima samo `rs.agoga.tvfinder.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (izuzetak iz #086) | ispunjeno |
| Verzije samo u `libs.versions.toml`, bez `kotlin-android` | čitanje skripti | ispunjeno danas (test slab, §3 N3) |
| Wrapper sa `distributionSha256Sum` | `gradle-wrapper.properties`; `sha256sum gradle-wrapper.jar` = `497c8c2a…a9c7`, isto kao u #082 i u reviewu | ispunjeno |
| `MainActivity` prikazuje jedan Compose for TV ekran „TV Finder“ | čitanje koda (`R.string.home_title`) | ispunjeno; UI test po planu tek u 0.3 |
| `connectedDebugAndroidTest` | plan za 0.1 ga ne traži; Compose UI testovi počinju u 0.3 | nije primenljivo |

## 3. Da li testovi stvarno štite ono što tvrde: provera mutacijama

U kopiji projekta van repozitorijuma (u mom privremenom folderu; pravi kod nisam menjao) ubacio sam po jednu namernu grešku i pokrenuo `gradlew.bat testDebugUnitTest --rerun`. Test koji štiti pravilo mora da padne.

| # | Ubačena greška | Rezultat | Ocena |
|---|---|---|---|
| M0 | bez izmene (kontrola) | 7/7 prolazi | očekivano |
| M1 | `allowBackup="true"` | 1 test pada | štiti |
| M2 | dodata dozvola `CAMERA` | 1 test pada | štiti |
| M3 | `maven { url = uri("https://repo.example.com/maven") }` u `settings.gradle.kts` | **7/7 prolazi** | **ne štiti** (isto kao review N2) |
| M4 | `kotlin-android` dodat preko kataloga (`libs.versions.toml` + `alias(libs.plugins.kotlin.android) apply false`) | **7/7 prolazi** | **ne štiti** |
| M5 | `FAIL_ON_PROJECT_REPOS` → `PREFER_SETTINGS` | **7/7 prolazi** | **ne štiti** |
| M6 | `android.builder.sdkDownload=true` | 1 test pada | štiti |

Dodatno, M1 bez `--rerun` (obično `gradlew.bat testDebugUnitTest`): `> Task :app:testDebugUnitTest UP-TO-DATE`, `BUILD SUCCESSFUL`.

### Nalazi

- **N1 (najvažniji): testovi ugovora se ne pokreću ponovo kad se promeni fajl koji čitaju.** Testovi čitaju `AndroidManifest.xml`, build skripte, `settings.gradle.kts`, `gradle.properties` i `strings.xml` preko `File`, ali ti fajlovi nisu deklarisani kao ulaz zadatka `testDebugUnitTest`. Posle promene samo tih fajlova Gradle kaže `UP-TO-DATE` i prijavljuje zeleno, iako bi test pao (M1). Gate je ispravan samo zato što počinje sa `clean`. Svakodnevno `testDebugUnitTest` (opšti gate §7.1) bi tiho propustio prekršaj. Popravka: u `app/build.gradle.kts` deklarisati te fajlove kao `inputs.files(...)` za `Test` zadatke (ili `--rerun` u gate komandi). Uz to: pokazati da posle promene manifesta zadatak nije `UP-TO-DATE`.
- **N2: test repozitorijuma ne hvata `maven { url }` (M3).** Recenzent je to već prijavio kao svoj N2; mutacija to potvrđuje.
- **N3: test ne hvata `kotlin-android` dodat preko kataloga (M4).** Traže se samo stringovi `org.jetbrains.kotlin.android` i `kotlin("android")` u build skriptama, a `libs.versions.toml` se ne čita. Popravka: proveriti i `libs.versions.toml` na `org.jetbrains.kotlin.android`, a u skriptama na `kotlin.android`.
- **N4: nijedan test ne proverava `FAIL_ON_PROJECT_REPOS` (M5).** To je jedina zaštita od repozitorijuma u modulu `app` (review to navodi kao „u redu“, ali bez testa). Popravka: tvrdnja da `settings.gradle.kts` sadrži `RepositoriesMode.FAIL_ON_PROJECT_REPOS`.

Recenzentove sitnice S2 (leanback kategorija nije vezana za `MAIN` i `.MainActivity`) i S3 (`.debug` sufiks nije vezan za `debug {}` blok) su istog tipa. Nisam ih posebno mutirao, ali iz koda testa se vidi da su tačne.

## 4. Šta dalje

- N1, N3 i N4 su upućeni Amelii kao `neslaganje`. N2 je kod Recenzenta. Rok je pre gate-a 0.2. Za svaku popravku treba pokazati da je test crven sa odgovarajućom mutacijom iz tabele §3.
- Pri gate-u 0.2 ponovo puštam M1–M6 i dodajem mutacije za MAN-03 i `check-secrets.py`.
