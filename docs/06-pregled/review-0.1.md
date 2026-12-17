# Code review: priča 0.1 (Prazan TV Finder se gradi na laptopu)

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** commitovi `f45e319` i `6ba9ab2`, sve van `docs/` (build skripte, katalog verzija, wrapper, manifest, `MainActivity`, resursi, `Story01BuildContractTest`), plus `.gitignore` kao deo temelja.
- **Mereno protiv:** kriterijumi priče 0.1 (`docs/04-price/epics.md`), AD-11, AD-13, AD-14 (`docs/03-arhitektura/ARCHITECTURE-SPINE.md`), Bobyjevi uslovi (`docs/06-pregled/boby-pregled-zavisnosti.md`), gate 0.1 (`docs/05-test/test-plan.md`).
- **Način:** samo čitanje fajlova; Gradle nije puštan (Murat nezavisno proverava gate). Checksumi wrappera provereni su nezavisno protiv services.gradle.org.

## Presuda: PRIHVAĆENO UZ ISPRAVKE

Nema nalaza koji blokiraju. Kod je mali, čist i drži se kriterijuma. Dva nalaza „treba popraviti“ tiču se bezbednosnih mreža (backup/prenos podataka i test repozitorijuma koji ne hvata `maven { url }`), i jedan `.gitignore` propust za keystore. Mogu se zatvoriti u maloj ispravci ili, uz Bobyjevo DA, kao prvi korak priče 0.2.

## Provera kriterijuma

| Kriterijum / uslov | Stanje | Gde |
|---|---|---|
| Paket `rs.agoga.tvfinder`, minSdk 28, compileSdk 37.1 u AGP 9 obliku, targetSdk 36 | ispunjeno | `app/build.gradle.kts:7-18` |
| Compose BOM 2026.12.00, AGP 9.5.3, Kotlin 2.5.0, wrapper 9.6.1 | ispunjeno | `gradle/libs.versions.toml:4-9`, `gradle/wrapper/gradle-wrapper.properties:4` |
| Kotlin plugin u korenom `plugins {}`, bez `org.jetbrains.kotlin.android` | ispunjeno | `build.gradle.kts:2-5`, `app/build.gradle.kts:1-4` |
| Verzije samo u `libs.versions.toml` | ispunjeno | build skripte nemaju literal verzije |
| `allowBackup="false"`, leanback launcher, jedan Compose for TV ekran „TV Finder“ | ispunjeno (vidi N1 za backup) | `AndroidManifest.xml:15,27`, `MainActivity.kt:20-37` |
| Debug `.debug` i „TV Finder (debug)“ | ispunjeno | `app/build.gradle.kts:24-27`, `app/src/debug/res/values/strings.xml:4` |
| Jedna Activity (AD-11) | ispunjeno | manifest i test |
| Repozitorijumi samo `google()`/`mavenCentral()`, `FAIL_ON_PROJECT_REPOS` (uslov 2) | ispunjeno u kodu; test slab (N2) | `settings.gradle.kts:2-15` |
| `distributionSha256Sum` i provera `gradle-wrapper.jar` (uslov 3) | ispunjeno, nezavisno potvrđeno | `gradle-wrapper.properties:3`; jar SHA-256 `497c8c2a…a9c7` = zvanični `gradle-9.6.1-wrapper.jar.sha256`; distribucija `9c0f7fae…9e14` = zvanični `.sha256` |
| Dozvole (uslov 4, AD-14) | ispunjeno: izvorni manifest nema nijednu | `AndroidManifest.xml:4-5` |
| `usesCleartextTraffic="false"` (uslov 5) | ispunjeno | `AndroidManifest.xml:20` |
| JVM test da `testDebugUnitTest` stvarno radi (gate 0.1) | ispunjeno, 7 testova | `Story01BuildContractTest.kt` |
| Gate komande zelene | nije provereno ovde (Murat, #097) | — |

## Nalazi

### Treba popraviti

**N1. `allowBackup="false"` ne zaustavlja prenos uređaj-na-uređaj pri targetSdk 36.**
`app/src/main/AndroidManifest.xml:15`. Za aplikacije sa targetSdk 31 i više, `allowBackup="false"` gasi samo backup u oblak; D2D prenos (novi uređaj, prenos preko kabla/Wi-Fi) i dalje kopira podatke aplikacije. AD-13 kaže da sprečava „ključ u backup-u“, a kasnije priče čuvaju šifrovan ključ i knjigu potrošnje. Keystore ključ se ne prenosi, pa bi preneti šifrovani blob bio neupotrebljiv (greška pri dešifrovanju), a knjiga potrošnje bi otišla na drugi uređaj. Ispravka: dodati `android:dataExtractionRules="@xml/data_extraction_rules"` sa `<cloud-backup>` i `<device-transfer>` koji isključuju sve domene (`root`, `file`, `database`, `sharedpref`, `external`), i `android:fullBackupContent="false"` za API 28–30. Dodati proveru u `story01_manifestDisablesBackupAndCleartext`. Sada je jeftino, dok podataka još nema.

**N2. Test repozitorijuma ne hvata `maven { url = uri("...") }`.**
`app/src/test/java/rs/agoga/tvfinder/Story01BuildContractTest.kt:113-120`. Regex `^\s*(\w+)\(\)\s*$` hvata samo gole pozive (`jcenter()`, `mavenLocal()`), a `settings.contains("maven(")` hvata samo `maven("url")`. Blok `maven { url = uri("https://nesto.example") }` (najčešći oblik u Kotlin DSL-u) prolazi test zeleno, osim ako u adresi piše „jitpack“. Isto važi za `ivy { }` i `exclusiveContent { }`. Ovo je jedina automatska straža Bobyjevog uslova 2. Ispravka: u blokovima `repositories { }` dozvoliti tačno `google()` i `mavenCentral()` (npr. izvući telo svakog `repositories {…}` bloka i proveriti da posle uklanjanja ta dva poziva i belina ne ostaje ništa), ili bar dodati `maven\s*[({]`, `ivy\s*\{`, `exclusiveContent` i `url\s*=` kao zabranjene obrasce. Pokazati da je test crven sa ubačenim `maven { url = uri("https://example.com") }`.

**N3. `.gitignore` ne pokriva `*.jks`.**
`.gitignore:4`. Ignoriše se samo `*.keystore`, a Android Studio i `keytool` primeri najčešće prave `*.jks`. Priča 0.2 pravi release keystore; AD-13 kaže „van repozitorijuma“, ali `.gitignore` je mreža ako neko ipak stavi fajl u projekat. Dodati `*.jks`, i usput `*.aab`, `.kotlin/` (Kotlin daemon tu piše `errors/*.log`; folder već postoji u radnom stablu) i `keystore.properties`/`signing.properties` ako se takav fajl planira.

### Sitnice

**S1. `gradlew` je u gitu bez izvršnog bita.** `git ls-files -s gradlew` daje `100644`. Na Windows-u ne smeta, ali agenti prelaze na Mac u januaru i tamo `./gradlew` pada sa „Permission denied“. Ispravka: `git update-index --chmod=+x gradlew`. Uz to, `.gitattributes` sa `gradlew text eol=lf` i `*.bat text eol=crlf` (sada se oslanja na `core.autocrlf=true` na laptopu).

**S2. Test leanback launchera ne vezuje kategoriju za `MainActivity` i `MAIN` akciju.** `Story01BuildContractTest.kt:35-49`. Traži `LEANBACK_LAUNCHER` bilo gde u manifestu. Prošao bi i kad je kategorija u intent-filteru bez `android.intent.action.MAIN`, a tada se aplikacija ne vidi na početnom ekranu TV-a. Proveriti da `.MainActivity` ima intent-filter sa oba: akcijom `MAIN` i kategorijom `LEANBACK_LAUNCHER`.

**S3. Test sufiksa `.debug` gleda ceo fajl.** `Story01BuildContractTest.kt:75-77`. `contains("applicationIdSuffix = \".debug\"")` prolazi i ako je red u `release { }` bloku, što bi release i debug zamenilo baš onako kako W7 hoće da spreči. Vezati proveru za `debug {` blok (regex `debug\s*\{[^}]*applicationIdSuffix\s*=\s*"\.debug"`).

**S4. Test dozvola čita samo izvorni manifest, a dozvoljava i `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.** `Story01BuildContractTest.kt:55-60`. Ta dozvola se po AD-14 pojavljuje samo u spojenom manifestu; u izvornom joj nije mesto, pa je dozvoljavanje ovde mrtva grana koja slabi test (ako je neko ručno upiše u izvorni manifest, test ćuti). Pravi test je MAN-03 nad spojenim manifestom u 0.2, kako komentar i kaže. Predlog: u izvornom manifestu dozvoliti samo `INTERNET` i `RECORD_AUDIO`, a izuzetak ostaviti za MAN-03.

## Šta je provereno i u redu

- Wrapper: `distributionUrl` je services.gradle.org preko https, `validateDistributionUrl=true`; oba checksuma se poklapaju sa zvaničnim fajlovima (provereno ovde, ne samo iz #082).
- Nema tajni, ključeva ni putanja do keystore-a u commitovima; `local.properties` je ignorisan i nije u gitu.
- `FAIL_ON_PROJECT_REPOS` sprečava repozitorijume u modulu `app`.
- Zavisnosti u katalogu su tačno one koje 0.1 koristi; lifecycle, OkHttp, Coil i serialization čekaju svoje priče, što je u skladu sa komentarom u katalogu.
- `android.builder.sdkDownload=false` odgovara AD-13 (platforma samo preko `sdkmanager`-a).
- Tekst „TV Finder“ dolazi iz `strings.xml` (AD-12). Automatske provere ekrana nema; po test planu Compose UI testovi počinju u 0.3, pa to nije nalaz.
