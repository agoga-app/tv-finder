---
name: 'TV Finder v1'
type: architecture-spine
purpose: build-substrate
altitude: feature
paradigm: 'slojevi sa portovima i adapterima (ui -> domain <- data/platform), jedna Activity, jednosmerni tok stanja'
scope: 'cela v1 aplikacija TV Finder za jedan Philips Android TV, jednog korisnika'
status: final
created: '2026-12-17'
updated: '2026-12-17'
binds: [FR-1, FR-2, FR-3, FR-4, FR-5, FR-6, FR-7, FR-8, FR-9, FR-10, FR-11, FR-12, FR-13, NFR-1, NFR-2, NFR-3, NFR-4, NFR-5, NFR-6]
sources: [docs/01-prd/prd.md, docs/01-prd/addendum.md, docs/00-izvor/grok-razgovor.md, docs/00-izvor/odluke-aleksandra.md, docs/02-ux/EXPERIENCE.md, TIM.md, KOMUNIKACIJA.md (#010, #021, #023, #026-#028, #030-#038)]
companions: [ODLUKE-I-OBRAZLOZENJA.md, .memlog.md, reviews/]
---

# Kičma arhitekture — TV Finder v1

Ovo je ugovor o doslednosti: šta svaka priča mora da poštuje da bi delovi koje Amelia pravi priču po priču ostali spojivi. Obrazloženja, odbačene alternative, troškovi, izvori i spisak provera na TV-u su u `ODLUKE-I-OBRAZLOZENJA.md`. Oznaka **[TV]** znači: mora se potvrditi na pravom Philips TV-u pre nego što se smatra gotovim. Kad se ovaj dokument i neka kasnija numerisana odluka u `KOMUNIKACIJA.md` razlikuju, važi kasnija odluka, a Winston ažurira kičmu.

## Paradigma

Slojevi sa portovima i adapterima, u jednom Gradle modulu `app/`.

- `ui/` — Compose for TV ekrani i ViewModel-i. Zna samo za `domain/`.
- `domain/` — čist Kotlin (bez `android.*` importa): modeli, portovi (interfejsi), slučajevi upotrebe (`QueryRouter`, `AvailabilityResolver`, `LaunchPlanner`, `SpendGuard`), `ServiceCatalog`. Testira se na JVM-u.
- `data/` — adapteri za mrežu i skladište: `tmdb/`, `claude/`, `wikidata/`, `keys/`, `settings/`.
- `platform/` — adapteri za Android: `speech/`, `packages/`, `launcher/`.
- `di/` — `AppContainer` u `Application` klasi: ručno spajanje, svi adapteri i slučajevi upotrebe su jedinstveni (singleton) za život procesa. Bez DI biblioteke.

```mermaid
flowchart LR
  UI[ui: ekrani + ViewModel] --> D[domain: modeli, portovi, slučajevi upotrebe]
  DATA[data: tmdb, claude, wikidata, keys, settings] -->|implementira portove| D
  PLAT[platform: speech, packages, launcher] -->|implementira portove| D
  DI[di: AppContainer] --> UI
  DI --> DATA
  DI --> PLAT
```

Strelica znači „zavisi od“. `domain` zavisi samo od Kotlin standardne biblioteke i coroutines.

## Invarijante i pravila

### AD-1 — Ključevi žive samo na TV-u, šifrovani Keystore-om

- **Binds:** FR-11, FR-12, TIM.md pravilo 4
- **Prevents:** ključ u git-u, APK-u, logu ili poruci o grešci; dva mesta čuvanja; dva vlasnika stanja ključa.
- **Rule:** TMDB token i Anthropic ključ unosi Aleksandar na ekranu `Keys` (ulaz iz Settings), lepljenjem sa telefona ili preko `adb shell input text`; kucanje D-padom nije predviđeni put. Čuvaju se isključivo kroz `KeyStorePort` (adapter `data/keys/`): AES-GCM šifrat u privatnim `SharedPreferences`, AES ključ u `AndroidKeyStore`, neizvoziv. Neuspelo dešifrovanje znači `KeyMissing`. `KeyStorePort` je jedini vlasnik stanja ključa (`Missing | Saved | Rejected`); `Rejected` upisuje samo adapter koji je dobio 401/403. Zabranjeno: `BuildConfig` polja, ključ u `local.properties`, resursima ili assets, `Log.*` ili izuzeci sa ključem ili zaglavljima. UI prikazuje najviše poslednja 4 znaka. Proxy server ne postoji.

### AD-2 — Claude ugovor: jedan poziv, strukturisan JSON, nikad direktno na ekran

- **Binds:** FR-1, FR-3, FR-4, FR-13
- **Prevents:** slobodan tekst od Claude-a u UI-ju; izmišljen naslov na ekranu; različiti oblici odgovora.
- **Rule:** Jedan `POST /v1/messages` po potvrđenom upitu. Telo je isto za oba dozvoljena modela (`claude-haiku-5-5` podrazumevano, `claude-opus-5-5` u podešavanjima): bez polja `thinking` (oba rade adaptivno; `disabled` Opus 5.5 odbija), `output_config.effort = "low"` eksplicitno, bez `temperature`/`top_p`/`top_k`, bez prefill-a i bez `fallbacks` (Haiku 5.5 ga ne podržava). Format je `output_config.format` tipa `json_schema` (šema u `ODLUKE-I-OBRAZLOZENJA.md` §3). Odgovor se parsira u `ClaudeAnswer` (domain): `intent = title` daje 1–3 `search_queries` za TMDB; `intent = recommend` daje do 6 `recommendations` sa `reason` (jedna rečenica, engleski, #035); `intent = unclear` vodi na TMDB pretragu sirovog teksta. Svaka preporuka se pre prikaza razrešava u TMDB naslov (naziv + godina ±1 + tip); bez pogotka se tiho izostavlja (FR-4). Claude nikad ne bira uslugu, paket ni link za pokretanje.

### AD-3 — `QueryRouter` je jedini vlasnik rezultata upita; Claude je opcioni sloj

- **Binds:** FR-1, FR-2, FR-3, NFR-2, NFR-3
- **Prevents:** prazan ekran kad Claude ne radi; kasni odgovor za stari upit koji prepisuje novi; dva pravila spajanja; trošak po slovu.
- **Rule:**
  - `QueryRouter.run(query: Query): Flow<QueryState>`, gde `Query(id, text, source = TYPED|SPOKEN)`, a `QueryState(queryId, titles: List<TitleCard>, suggestions: List<Suggestion>, claude: ClaudeStatus)`. ViewModel skuplja preko `flatMapLatest`, pa novi upit otkazuje stari; stanje sa tuđim `queryId` se odbacuje.
  - Upit se pre obrade skraćuje na najviše 300 znakova (polje za unos ne prima više; govor se odseca), za TMDB i za Claude isto.
  - Na potvrdu upita (OK u polju ili `Final` iz govora) istovremeno idu TMDB `search/multi` sa očišćenim sirovim tekstom (skinuti uvodni izrazi tipa „pusti mi“, „nađi“, „play“, „find“) i Claude poziv, ako ga `SpendGuard` dozvoli. TMDB rezultat se emituje čim stigne.
  - Spajanje: `title` → TMDB pogoci za Claude-ove upite idu na vrh `titles`, duplikati po `TitleRef` se izbacuju; `recommend` → razrešene stavke idu u `suggestions` (poseban odeljak), `titles` ostaje; `unclear` ili Claude nedostupan → `titles` ostaje, `claude = Unavailable(cause)`.
  - Rok za Claude je `withTimeout(12 s)` unutar `QueryRouter`-a; istek je `Unavailable(Timeout)`.
  - Živa pretraga dok Aleksandar kuca ide samo na TMDB, posle 3 slova, sa odlaganjem od 300 ms koje postoji jedino u `SearchViewModel`-u; Claude se tada ne zove.
  - Posle prvog pomeranja fokusa u rezultate, kasnija emitovanja samo dodaju na kraj odeljka ili popunjuju `suggestions`; postojeće kartice ne menjaju redosled.

### AD-4 — `SpendGuard` je jedini koji piše potrošnju

- **Binds:** NFR-4, #030, #032
- **Prevents:** dvostruko ili nijedno upisivanje troška; izgubljen trošak neuspelih, a naplaćenih odgovora; probni poziv mimo limita; prekoračenje pri paralelnim pozivima.
- **Rule:** Svaki poziv ka Anthropic-u, uključujući proveru ključa, ide kroz `SpendGuard` (izmene po Muratovom #069, W1–W5):
  - `reserve()` pre poziva, pod `Mutex`-om. Odbija ako je limit `Off` ili `potrošeno + rezervisano + rezervacija > limit`. Rezervacija je najveća moguća cena poziva za izabrani model: 3.000 ulaznih + 2.048 izlaznih tokena (Haiku 5.5: 1.324 µUSD; Opus 5.5: 52.960 µUSD). Granicu ulaza obezbeđuju: upit najviše 300 znakova (AD-3) i sistemski prompt najviše 6.000 znakova (JVM test).
  - Rezervacija pamti mesec u kome je napravljena; ceo trošak tog poziva knjiži se u taj mesec, i kad `settle` stigne posle ponoći prvog u mesecu.
  - `settle(usage)` za svaki odgovor koji ima `usage`, i kad je `stop_reason` `refusal` ili `max_tokens`, i kad JSON ne valja.
  - Poziv bez `usage` koji je mogao da stigne do Anthropic-a (istek roka, otkazivanje preko `flatMapLatest`, prekinuta veza, 5xx bez tela) knjiži **celu rezervaciju**; knjiženje se radi u `finally` pod `NonCancellable`. `release()` bez troška samo kad zahtev dokazano nije poslat: `KeyMissing`, `reserve()` odbijen, ili greška pre uspostavljanja veze (DNS, odbijena veza).
  - Trošak = `input_tokens` i `output_tokens` iz odgovora × cena po MTok za model iz polja `model` odgovora, iz tabele cena u podešavanjima. Ako model nije u tabeli, koristi se najskuplja cena iz tabele, a Diagnostics prikazuje nepoznat model. Svaki poziv se zaokružuje **naviše** na ceo µUSD.
  - Knjiga je `(yearMonth, usdMicros: Long)` u lokalnom vremenu TV-a; novi mesec počinje od nule, datum resetovanja je prvi dan sledećeg meseca. Limit: `Off` ili 1–50 USD, podrazumevano 5 USD. Adapteri ne pišu u podešavanja. Druga linija odbrane: spend limit na Anthropic workspace-u koji podešava Aleksandar.

### AD-5 — TMDB je jedini izvor naslova i dostupnosti

- **Binds:** FR-1, FR-4, FR-5, FR-6, NFR-5
- **Prevents:** dva identiteta istog naslova; dostupnost iz drugog izvora; dva mesta koja mapiraju `provider_id` u uslugu.
- **Rule:** Identitet naslova je `TitleRef(mediaType: MOVIE|TV, tmdbId: Int)`. Dostupnost dolazi samo iz TMDB `watch/providers`, region `RS`, grupe `flatrate` (prva), `rent`, `buy`. Detalji: jedan poziv `/<movie|tv>/<id>?language=en-US&append_to_response=watch/providers,external_ids,translations`; naziv za Srbiju iz `translations` (`sr`), uz originalni naziv. Mapiranje `provider_id` → `ServiceId` radi samo `AvailabilityResolver` iz `ServiceCatalog`-a. Settings (odeljak About) i ekran naslova nose TMDB i JustWatch navod izvora (NFR-5).

### AD-6 — Katalog usluga je jedina tabela usluga

- **Binds:** FR-7, FR-8, FR-9, FR-10
- **Prevents:** naziv paketa ili provider ID rasut po kodu; manifest koji se ne poklapa sa kodom.
- **Rule:** `ServiceCatalog` (domain) je jedina lista podržanih usluga: `ServiceId`, prikazni naziv, skup TMDB `provider_id`, Android paket, `TitleLinkStrategy`, `titleLinkVerified: Boolean`. Nazivi paketa se ne pojavljuju nigde drugde u Kotlin kodu. `AndroidManifest.xml` `<queries>` sadrži tačno pakete iz kataloga (proverava test). Usluga iz TMDB-a koja nije u katalogu prikazuje se bez dugmeta (FR-10).

### AD-7 — Plan pokretanja se zna pre dugmeta; najgori ishod je početni ekran

- **Binds:** FR-8, FR-9, SM-2
- **Prevents:** dugme koje završava greškom; UI koji ne zna da li će otvoriti naslov ili početak; zastareo plan.
- **Rule:**
  - `LaunchPlanner` za svaku uslugu koja je dostupna i instalirana vraća `LaunchPlan.TitleLink(serviceId, uri, extras)` ili `LaunchPlan.Home(serviceId, searchHint = naziv naslova)`. `TitleLink` sme da nastane samo ako je `titleLinkVerified = true` i postoji ID naslova u toj usluzi; ID dolazi iz Wikidata preko `external_ids.wikidata_id` (Netflix `P1874`), nikad od Claude-a. Dok Wikidata ne odgovori (najviše 2 s), plan je `Home`.
  - Plan se ponovo računa svaki put kad se promeni `StateFlow` instaliranih usluga (AD-8).
  - `LauncherPort.launch(plan): LaunchOutcome` vraća `OpenedTitle`, `OpenedHome`, `NeedsHome` ili `ServiceUnavailable`. `ServiceUnavailable` znači da paketa ili launch namere više nema u trenutku pritiska (usluga uklonjena posle provere): ništa se ne otvara, `InstalledAppsPort` se odmah osvežava, a UI prikazuje Sallynu poruku za nestalu uslugu. `TitleLink` koji dobije `ActivityNotFoundException` ili `SecurityException` vraća `NeedsHome` bez otvaranja; UI tada prikazuje međukorak „Search in app“ i poziva `launch(Home)`. `Home` koristi `getLeanbackLaunchIntentForPackage`, pa `getLaunchIntentForPackage`.
  - Netflix link: `https://www.netflix.com/title/<id>?source=30` i extra `source = "30"` (String), paket `com.netflix.ninja`.

### AD-8 — „Instalirano“ ima jednu definiciju i jednog vlasnika

- **Binds:** FR-7, NFR-6
- **Prevents:** zastarela oznaka; dugme koje ništa ne radi; širok pristup paketima.
- **Rule:** `InstalledAppsPort` (adapter `platform/packages`) je jedini vlasnik i izlaže `StateFlow<Set<ServiceId>>`. Usluga je instalirana ako `PackageManager.getPackageInfo` nađe paket iz kataloga **i** postoji leanback ili obična launch namera. Osvežava se na svaki `onResume` i na „Check again“; ne čuva se između pokretanja. Bez `QUERY_ALL_PACKAGES`.

### AD-9 — Govor je samo drugi način da se dobije tekst upita

- **Binds:** FR-13, NFR-1
- **Prevents:** posebna logika za glasovne upite; glas koji zaobilazi prikaz teksta; različito tumačenje grešaka govora.
- **Rule:** `SpeechPort.listen(): Flow<SpeechEvent>` sa `Listening`, `Partial(text)`, `Final(text)`, `Error(NoMatch | NoPermission | NotAvailable)`. Adapter: `SpeechRecognizer` sa `EXTRA_LANGUAGE = "sr-RS"` i `EXTRA_PARTIAL_RESULTS`; na API 33+ prvo `checkRecognitionSupport`; na grešku jezika jedan pokušaj bez `EXTRA_LANGUAGE`; ako ni to ne radi, sistemski `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`; ako nema prepoznavanja, `NotAvailable`. `RECORD_AUDIO` traži `SearchViewModel` pri prvom pritisku na Speak; odbijanje je `NoPermission`. Dugme mikrofona na daljinskom (`KEYCODE_SEARCH`, `KEYCODE_VOICE_ASSIST`) pokreće isto, ako stigne do aplikacije. `Final(text)` ulazi u polje upita, pa u isti `QueryRouter` kao otkucan tekst. **[TV]** dostupnost srpskog i dolazak dugmeta mikrofona.

### AD-10 — Jedna mreža, jedan rečnik grešaka

- **Binds:** FR-2, FR-12, NFR-3
- **Prevents:** tehnički detalji na ekranu; dva rečnika grešaka; progutano otkazivanje.
- **Rule:** Jedan deljeni `OkHttpClient` (povezivanje 5 s, čitanje 15 s). Adapteri vraćaju `Result<T, AppError>`; `AppError` = `NoNetwork | KeyMissing(which) | KeyRejected(which) | RateLimited(which) | ServiceDown(which) | BadResponse(which) | Timeout(which) | SpendLimitReached | LimitOff`. Claude nedostupnost je `ClaudeStatus.Unavailable(cause: AppError)`, da bi UI izabrao tačnu rečenicu. Mapiranje HTTP statusa i `stop_reason` u `AppError` je tabela u `ODLUKE-I-OBRAZLOZENJA.md` §3 i jedino je mesto tog pravila. Adapteri nikad ne hvataju `CancellationException`. UI prikazuje samo tekst iz `strings.xml` za tu grešku. Nijedan interceptor ne loguje zaglavlja ni telo zahteva.

### AD-11 — UI: Compose for TV, jedna Activity, stanje kao jedini izvor istine

- **Binds:** NFR-1, svi ekrani iz `docs/02-ux/EXPERIENCE.md`
- **Prevents:** mešanje Leanback i Compose; navigacija koja gubi stanje ili fokus; ekrani koji sami zovu mrežu.
- **Rule:** Jedna `MainActivity`, ekrani u Compose for TV (`androidx.tv:tv-material`). Navigacija je `sealed interface Screen` sa stekom u `AppViewModel`-u; bez navigation biblioteke. Svaki ekran ima ViewModel koji živi dok je ekran na steku i izlaže `StateFlow<UiState>`; upit i ključ fokusiranog elementa čuvaju se u `SavedStateHandle`. Composable ne poziva portove direktno. Fokus, raspored i tekstovi su Sallyni (`docs/02-ux/`).

### AD-12 — Jezik

- **Binds:** FR-1, FR-3, FR-13, #033, #035
- **Prevents:** mešani jezici u UI-ju; razlozi preporuka na drugom jeziku od interfejsa.
- **Rule:** Interfejs je na engleskom: svi tekstovi u `res/values/strings.xml`, tačno kako ih piše `EXPERIENCE.md`. Claude-ov `reason` je na engleskom. Upit može biti na srpskom ili engleskom; govor se prepoznaje kao `sr-RS` (AD-9). Timski dokumenti ostaju na srpskom.

### AD-13 — Build, potpis i instalacija

- **Binds:** NFR-6, FR-11, operativni okvir
- **Prevents:** reinstalacija koja briše ključeve i potrošnju; ključ u backup-u; dva načina da aplikacija stigne na TV.
- **Rule:** Aleksandrova aplikacija na TV-u je potpisan `release` build (R8 uključen), potpisan jednim lokalnim keystore-om van repozitorijuma. `debug` build ima `applicationIdSuffix ".debug"` i naziv „TV Finder (debug)“, pa je druga aplikacija sa svojim podacima: njegova instalacija ili brisanje, i instrumentisani testovi, nikad ne diraju ključeve ni knjigu potrošnje release aplikacije. Debug sme na TV samo uz Bobyjevo DA za tu sesiju. `android:allowBackup="false"`. `versionCode` se ručno povećava pri svakoj instalaciji na TV (`adb install -r`). `compileSdk` je 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`), `targetSdk` 36, `minSdk` 28: Compose BOM 2026.12.00 (Compose 1.13.1, androidx.core 1.19.0) traži kompajliranje protiv 37.1, a `compileSdk` ne menja ponašanje aplikacije na TV-u. Platforma `platforms;android-37.1` se instalira ručno preko `sdkmanager`-a, ne automatskim preuzimanjem iz AGP-a. Verzije zavisnosti postoje samo u `gradle/libs.versions.toml`. Repozitorijumi su samo `google()` i `mavenCentral()` (`gradlePluginPortal()` samo u `pluginManagement` ako zatreba); bez JitPack-a i drugih. `gradle-wrapper.properties` nosi `distributionSha256Sum` za Gradle 9.6.1 sa gradle.org, a `gradle-wrapper.jar` se proverava protiv zvaničnog checksuma. Kotlin plugini (`compose`, `serialization`) se pinuju na 2.5.0 u korenom `plugins {}` bloku; `org.jetbrains.kotlin.android` se ne primenjuje (AGP 9 ugrađeni Kotlin). Ekran `Diagnostics` je poslednji red u Settings i koristi iste portove kao ostatak aplikacije.

### AD-14 — Bezbednosni okvir: dozvole, adrese, ključevi u logu

- **Binds:** FR-11, NFR-6, Bobyjev pregled zavisnosti (#065, uslovi 2–7)
- **Prevents:** tiho proširenje dozvola ili mrežnih adresa kroz neku priču; ključ u Logcat-u, poruci o grešci ili na Diagnostics ekranu.
- **Rule:** Manifest traži samo `INTERNET` i `RECORD_AUDIO`. Jedini dozvoljen izuzetak u spojenom manifestu je `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, interna dozvola nivoa signature koju sama dodaje androidx.core (#084); test manifesta dozvoljava tačno ove tri; `<queries>` ima tačno tri paketa iz `ServiceCatalog`-a, bez `QUERY_ALL_PACKAGES`; `android:usesCleartextTraffic="false"`. Aplikacija razgovara samo sa `api.anthropic.com`, `api.themoviedb.org`, `image.tmdb.org` i `www.wikidata.org` (SPARQL i `query.wikidata.org` se ne koriste). Bazne adrese su konstante u `di/AppContainer` i u testovima se proverava da ih nema više. Nova dozvola, adresa, repozitorijum ili zavisnost traži Bobyjevo DA u dnevniku pre koda. Ključ se ne pojavljuje u logu, izuzetku, poruci o grešci ni na Diagnostics ekranu, koji prikazuje samo „postoji / ne postoji“ i poslednja 4 znaka (AD-1). Nazivi paketa u katalogu potvrđuju se na TV-u sa `adb shell pm list packages`; nijedan APK se ne preuzima sa apkmirror ili sličnih sajtova.

## Konvencije doslednosti

| Tema | Konvencija |
| --- | --- |
| Paket aplikacije | `rs.agoga.tvfinder` (`applicationId` i koren paketa) |
| Imena | Ekran `XxxScreen` + `XxxViewModel` + `XxxUiState`; port `XxxPort` u `domain/port`; adapter `XxxAdapter` ili `XxxClient` u `data/` ili `platform/` |
| Identitet naslova | `TitleRef(mediaType, tmdbId)`; nikad naziv kao ključ |
| Usluga | `ServiceId` enum: `NETFLIX`, `MAX`, `DISNEY_PLUS` |
| JSON | kotlinx.serialization, `ignoreUnknownKeys = true`, DTO klase samo u `data/*/dto`, mapiranje u domain modele u adapteru |
| Keš | samo u memoriji, vlasnik je adapter: `TmdbClient` (detalji po `TitleRef`, LRU 50) i `WikidataClient` (ID po `Q` i svojstvu); ViewModel ne kešira |
| Asinhronost | `suspend` i `Flow` u portovima; mrežni rad na `Dispatchers.IO` unutar adaptera; ViewModel koristi `viewModelScope`; nema `GlobalScope` ni `runBlocking` van testova |
| Greške | `AppError` (AD-10); izuzeci ne izlaze iz adaptera |
| Podešavanja | `SettingsPort`: model, limit, cene po MTok; knjigu potrošnje piše samo `SpendGuard` |
| Logovanje | `Log` samo u debug buildu, bez ključeva, zaglavlja i tela zahteva |
| Tekstovi | samo iz `strings.xml`, engleski; nema tvrdo upisanih rečenica u composable-ima |
| Testovi | JVM testovi za `domain/` i adaptere (MockWebServer); Compose UI testovi sa lažnim portovima na emulatoru (debug build); instrumentisani testovi `platform/` adaptera na emulatoru, a na TV-u samo debug build (`.debug`, AD-13); TV provere stvarnog ponašanja kroz Diagnostics u release buildu |

## Stack

| Naziv | Verzija |
| --- | --- |
| JDK (build) | 17 |
| Gradle (wrapper) | 9.6.1 |
| Android Gradle Plugin | 9.5.3 |
| Kotlin (plugini compose i serialization) | 2.5.0 |
| compileSdk / targetSdk / minSdk | 37.1 / 36 / 28 (compileSdk podignut zbog Compose 1.13.x, #083) |
| Compose BOM | 2026.12.00 (ui, foundation 1.13.1) |
| androidx.tv:tv-material | 1.1.0 |
| androidx.activity:activity-compose | 1.13.0 |
| androidx.lifecycle: viewmodel-compose, runtime-compose | 2.11.1 |
| kotlinx-coroutines-android | 1.11.0 |
| kotlinx-serialization-json | 1.13.0 |
| com.squareup.okhttp3:okhttp | 5.5.1 |
| io.coil-kt.coil3: coil-compose, coil-network-okhttp | 3.6.3 (3.7.x tek posle 2026-12-22 i uz Bobyjevo DA, #065) |
| Claude model (podešavanje) | podrazumevano `claude-haiku-5-5` (#055), izbor `claude-opus-5-5`; oba sa effort `low` |
| Test: junit | 4.13.2 |
| Test: kotlinx-coroutines-test | 1.11.0 |
| Test: com.squareup.okhttp3:mockwebserver3 | 5.5.1 |
| Test: androidx.compose.ui:ui-test-junit4 | iz BOM-a (1.13.1) |

Licence i razlog za svaku zavisnost: `ODLUKE-I-OBRAZLOZENJA.md` §9. Boby pregleda svaku zavisnost pre instalacije; Amelia ne dodaje ništa van ove tabele bez Bobyjevog odobrenja u dnevniku.

## Strukturni nacrt

```mermaid
flowchart LR
  subgraph TV[Philips Android TV]
    APP[TV Finder]
    NF[Netflix com.netflix.ninja]
    MX[Max com.wbd.stream]
    DP[Disney+ com.disney.disneyplus]
    SR[Sistemsko prepoznavanje govora]
    KS[Android Keystore]
  end
  APP -->|HTTPS, Bearer token| TMDB[api.themoviedb.org]
  APP -->|HTTPS, x-api-key| ANT[api.anthropic.com /v1/messages]
  APP -->|HTTPS, bez ključa| WD[www.wikidata.org API]
  APP -->|slike| IMG[image.tmdb.org]
  APP -->|Intent| NF
  APP -->|Intent| MX
  APP -->|Intent| DP
  APP --> SR
  APP --> KS
```

```mermaid
sequenceDiagram
  participant U as Aleksandar
  participant R as QueryRouter
  participant G as SpendGuard
  participant T as TMDB
  participant C as Claude
  U->>R: potvrđen upit (tekst ili govor), queryId
  par odmah
    R->>T: search/multi (očišćen sirov tekst)
    T-->>R: titles -> emit
  and ako je reserve() uspeo
    R->>G: reserve()
    R->>C: messages (json_schema), rok 12 s
    C-->>R: intent + upiti ili preporuke + usage
    R->>G: settle(usage)
    R->>T: razrešavanje stavki
    T-->>R: titles/suggestions -> emit
  end
```

Okruženja: postoji samo jedno, Aleksandrov TV. Build na laptopu (`gradlew.bat assembleRelease`), instalacija `adb install -r` preko mreže ili USB-a. Nema servera, CI-ja ni prodavnice.

```text
tv-finder/
  app/
    src/main/AndroidManifest.xml        # <queries> = paketi iz ServiceCatalog; allowBackup=false
    src/main/java/rs/agoga/tvfinder/
      di/          # AppContainer: ručno spajanje
      domain/      # model/, port/, usecase/ (QueryRouter, AvailabilityResolver, LaunchPlanner, SpendGuard), ServiceCatalog
      data/        # tmdb/, claude/, wikidata/, keys/, settings/ (+ dto/ u svakom)
      platform/    # speech/, packages/, launcher/
      ui/          # search/, title/, searchinapp/, settings/, keys/, diagnostics/, theme/
    src/main/res/values/strings.xml     # engleski
    src/test/      # JVM testovi: domain, adapteri sa MockWebServer, fixtures/
    src/androidTest/                    # samo platform/ i dijagnostika, pokreće se na TV-u
  gradle/libs.versions.toml             # jedine verzije zavisnosti
  gradlew, gradlew.bat, gradle/wrapper/
```

## Mapa zahteva na arhitekturu

| Zahtev | Gde živi | Uređuje |
| --- | --- | --- |
| FR-1 pretraga | `QueryRouter`, `data/tmdb`, `data/claude`, `ui/search` | AD-2, AD-3, AD-5 |
| FR-2 bez Claude-a | `QueryRouter` | AD-3, AD-10 |
| FR-3, FR-4 preporuke | `data/claude`, `QueryRouter` | AD-2, AD-3, AD-12 |
| FR-5, FR-6 detalji i RS | `data/tmdb`, `AvailabilityResolver`, `ui/title` | AD-5 |
| FR-7 instalirane | `platform/packages` | AD-6, AD-8 |
| FR-8, FR-9 pokretanje | `LaunchPlanner`, `data/wikidata`, `platform/launcher`, `ui/searchinapp` | AD-6, AD-7 |
| FR-10 tri usluge | `ServiceCatalog`, manifest | AD-6 |
| FR-11, FR-12 ključevi | `data/keys`, `ui/keys`, `ui/settings` | AD-1, AD-10, AD-13 |
| FR-13 glas | `platform/speech`, `ui/search` | AD-9 |
| NFR-4 trošak, limit u Settings | `SpendGuard`, `data/settings`, `ui/settings` | AD-4 |
| NFR-5 TMDB uslovi | `ui/title`, `ui/settings` | AD-5 |
| NFR-6 instalacija | build, manifest | AD-13, AD-14 |
| Bezbednost (Boby #065) | manifest, `di/AppContainer`, `data/keys` | AD-1, AD-14 |

## Odloženo

- **Lokalne srpske usluge, Prime Video, SkyShowtime** — PRD §6.2; dodaju se kao red u `ServiceCatalog` + `<queries>`, bez promene arhitekture.
- **Plaćeni izvori deep linkova (Watchmode, JustWatch Partner)** — samo ako TV provera pokaže da besplatni put nije prihvatljiv (PRD §6.2, #021).
- **Keš na disku, lista za gledanje, istorija** — v1 kešira samo u memoriji (konvencija Keš).
- **Cloud prepoznavanje govora (plaćeno, novi ključ)** — samo ako TV provera pokaže da srpski ne radi; tada ide kao rizik Johnu.
- **Predaja upita pretrazi u aplikaciji usluge** — samo ako TV provera pokaže da usluga to izlaže; do tada međukorak „Search in app“.
- **Prompt caching** — sistemski prompt je kraći od minimalnog keširanog prefiksa; preispitati ako prompt poraste.
- **CI i automatsko potpisivanje** — nema potrebe za jedan uređaj.
