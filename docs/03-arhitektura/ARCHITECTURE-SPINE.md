---
name: 'TV Finder v1'
type: architecture-spine
purpose: build-substrate
altitude: feature
paradigm: 'slojevi sa portovima i adapterima (ui -> domain <- data/platform), jedna Activity, jednosmerni tok stanja'
scope: 'cela v1 aplikacija TV Finder za jedan Philips Android TV, jednog korisnika'
status: final
created: '2026-12-17'
updated: '2026-12-18 (izmena 2, priča 5.6)'
binds: [FR-1, FR-2, FR-3, FR-4, FR-5, FR-6, FR-7, FR-8, FR-9, FR-10, FR-11, FR-12, FR-14, FR-16, FR-17, FR-18, FR-19, NFR-1, NFR-2, NFR-3, NFR-4, NFR-5, NFR-6, NFR-7, NFR-8, NFR-9]
sources: [docs/01-prd/prd.md, docs/01-prd/addendum.md, docs/00-izvor/grok-razgovor.md, docs/00-izvor/odluke-aleksandra.md, docs/02-ux/EXPERIENCE.md, TIM.md, KOMUNIKACIJA.md (#010, #021, #023, #026-#028, #030-#038; izmena 2: #201-#204, #208, #218-#223, #228-#230, #251, #257, #259, #268), docs/03-arhitektura/prosirenje-usluga.md]
companions: [ODLUKE-I-OBRAZLOZENJA.md, .memlog.md, reviews/]
---

# Kičma arhitekture — TV Finder v1

Ovo je ugovor o doslednosti: šta svaka priča mora da poštuje da bi delovi koje Amelia pravi priču po priču ostali spojivi. Obrazloženja, odbačene alternative, troškovi, izvori i spisak provera na TV-u su u `ODLUKE-I-OBRAZLOZENJA.md`. Oznaka **[TV]** znači: mora se potvrditi na pravom Philips TV-u pre nego što se smatra gotovim. Kad se ovaj dokument i neka kasnija numerisana odluka u `KOMUNIKACIJA.md` razlikuju, važi kasnija odluka, a Winston ažurira kičmu.

> **Izmena 2 (2026-12-18, priča 5.6).** Kičma usklađena sa pilotom 0.8–0.11 i odlukama iz dnevnika: AD-7 (Max link preko Wikidata `P8298`, rokovi 5/8 s, User-Agent po pravilu Wikimedije), AD-9 **ODLOŽENO** (glas, #228), AD-14 (lokalni QR server, `VIEW` adrese, github.com samo u User-Agent-u, bez `RECORD_AUDIO`), novi **AD-15 `RegionPort`** (#203), AD-3/AD-5/AD-12 bez fiksne Srbije i bez govora. Odeljak „U radu 18.12.“ na kraju: Prime Video i Apple TV u katalogu, samoprovera (5.5). Gde se dnevnik razlikovao od ranijeg teksta, važio je dnevnik.

## Paradigma

Slojevi sa portovima i adapterima, u jednom Gradle modulu `app/`.

- `ui/` — Compose for TV ekrani i ViewModel-i. Zna samo za `domain/`.
- `domain/` — čist Kotlin (bez `android.*` importa): modeli, portovi (interfejsi), slučajevi upotrebe (`QueryRouter`, `AvailabilityResolver`, `LaunchPlanner`, `SpendGuard`), `ServiceCatalog`. Testira se na JVM-u.
- `data/` — adapteri za mrežu i skladište: `tmdb/`, `claude/`, `wikidata/`, `keys/`, `settings/`.
- `platform/` — adapteri za Android: `packages/`, `launcher/`, `region/` (AD-15), `phoneinput/` (lokalni QR server, AD-14). `speech/` ne postoji (AD-9 odloženo).
- `di/` — `AppContainer` u `Application` klasi: ručno spajanje, svi adapteri i slučajevi upotrebe su jedinstveni (singleton) za život procesa. Bez DI biblioteke.

```mermaid
flowchart LR
  UI[ui: ekrani + ViewModel] --> D[domain: modeli, portovi, slučajevi upotrebe]
  DATA[data: tmdb, claude, wikidata, keys, settings] -->|implementira portove| D
  PLAT[platform: packages, launcher, region, phoneinput] -->|implementira portove| D
  DI[di: AppContainer] --> UI
  DI --> DATA
  DI --> PLAT
```

Strelica znači „zavisi od“. `domain` zavisi samo od Kotlin standardne biblioteke i coroutines.

## Invarijante i pravila

### AD-1 — Ključevi žive samo na TV-u, šifrovani Keystore-om

- **Binds:** FR-11, FR-12, TIM.md pravilo 4
- **Prevents:** ključ u git-u, APK-u, logu ili poruci o grešci; dva mesta čuvanja; dva vlasnika stanja ključa.
- **Rule:** TMDB token i Anthropic ključ unosi Aleksandar na ekranu `Keys` (ulaz iz Settings), lepljenjem sa telefona ili preko `adb shell input text`; kucanje D-padom nije predviđeni put. Čuvaju se isključivo kroz `KeyStorePort` (adapter `data/keys/`): AES-GCM šifrat u privatnim `SharedPreferences`, AES ključ u `AndroidKeyStore`, neizvoziv. Neuspelo dešifrovanje znači `KeyMissing`. `KeyStorePort` je jedini vlasnik stanja ključa (`Missing | Saved | Rejected`); `Rejected` upisuje samo adapter koji je dobio 401/403. Zabranjeno: `BuildConfig` polja, ključ u `local.properties`, resursima ili assets, `Log.*` ili izuzeci sa ključem ili zaglavljima. UI prikazuje najviše poslednja 4 znaka. Proxy server ne postoji. Ključ se unosi sa računara (`adb shell input text`) ili tastaturom TV-a; „Type on phone“ (AD-14) ključeve ne prima. Dugme „Remove“ na Keys briše ključ samo kroz `KeyStorePort` (stanje `Missing`); dugme „Check“ šalje jedan probni poziv kroz isti adapter (TMDB `GET /3/configuration`; Claude kroz `SpendGuard`, AD-4), a `Rejected` i dalje upisuje samo adapter koji je dobio 401/403.

### AD-2 — Claude ugovor: jedan poziv, strukturisan JSON, nikad direktno na ekran

- **Binds:** FR-1, FR-3, FR-4, FR-13
- **Prevents:** slobodan tekst od Claude-a u UI-ju; izmišljen naslov na ekranu; različiti oblici odgovora.
- **Rule:** Jedan `POST /v1/messages` po potvrđenom upitu. Telo je isto za oba dozvoljena modela (`claude-haiku-5-5` podrazumevano, `claude-opus-5-5` u podešavanjima): bez polja `thinking` (oba rade adaptivno; `disabled` Opus 5.5 odbija), `output_config.effort = "low"` eksplicitno, bez `temperature`/`top_p`/`top_k`, bez prefill-a i bez `fallbacks` (Haiku 5.5 ga ne podržava). Format je `output_config.format` tipa `json_schema` (šema u `ODLUKE-I-OBRAZLOZENJA.md` §3). Odgovor se parsira u `ClaudeAnswer` (domain): `intent = title` daje 1–3 `search_queries` za TMDB; `intent = recommend` daje do 6 `recommendations` sa `reason` (jedna rečenica, engleski, #035); `intent = unclear` vodi na TMDB pretragu sirovog teksta. Svaka preporuka se pre prikaza razrešava u TMDB naslov (naziv + godina ±1 + tip); bez pogotka se tiho izostavlja (FR-4). Claude nikad ne bira uslugu, paket ni link za pokretanje.

### AD-3 — `QueryRouter` je jedini vlasnik rezultata upita; Claude je opcioni sloj

- **Binds:** FR-1, FR-2, FR-3, NFR-2, NFR-3
- **Prevents:** prazan ekran kad Claude ne radi; kasni odgovor za stari upit koji prepisuje novi; dva pravila spajanja; trošak po slovu.
- **Rule:**
  - `QueryRouter.run(query: Query): Flow<QueryState>`, gde `Query(id, text, source)`, a `QueryState(queryId, titles: List<TitleCard>, suggestions: List<Suggestion>, claude: ClaudeStatus)`. ViewModel skuplja preko `flatMapLatest`, pa novi upit otkazuje stari; stanje sa tuđim `queryId` se odbacuje.
  - Upit se pre obrade skraćuje na najviše 300 znakova (polje za unos i stranica „Type on phone“ ne primaju više), za TMDB i za Claude isto.
  - Na potvrdu upita (Search u polju ili upit stigao sa telefona, AD-14) istovremeno idu TMDB `search/multi` sa očišćenim sirovim tekstom (skinuti uvodni izrazi tipa „pusti mi“, „nađi“, „play“, „find“) i Claude poziv, ako ga `SpendGuard` dozvoli. TMDB rezultat se emituje čim stigne.
  - Spajanje: `title` → TMDB pogoci za Claude-ove upite idu na vrh `titles`, duplikati po `TitleRef` se izbacuju; `recommend` → razrešene stavke idu u `suggestions` (poseban odeljak), `titles` ostaje; `unclear` ili Claude nedostupan → `titles` ostaje, `claude = Unavailable(cause)`.
  - Rok za Claude je `withTimeout(12 s)` unutar `QueryRouter`-a; istek je `Unavailable(Timeout)`.
  - Back tokom čekanja otkazuje skupljanje toka (i TMDB i Claude poziv); upit ostaje u polju. Otkazan Claude poziv knjiži se po AD-4 (cela rezervacija ako je zahtev mogao da stigne).
  - Claude sistemski prompt ne pominje fiksnu zemlju: region dolazi iz `RegionPort`-a (AD-15).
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
  - Trošak = `input_tokens` i `output_tokens` iz odgovora × cena po MTok za model iz **zahteva** (onaj za koji je napravljena rezervacija; Boby #250, N2 — ranije „iz polja `model` odgovora“), iz tabele cena u podešavanjima. Ako model nije u tabeli, koristi se najskuplja cena iz tabele. Svaki poziv se zaokružuje **naviše** na ceo µUSD.
  - Knjiga je `(yearMonth, usdMicros: Long)` u lokalnom vremenu TV-a; novi mesec počinje od nule, datum resetovanja je prvi dan sledećeg meseca. Limit: `Off` ili 1–50 USD, podrazumevano 5 USD. Adapteri ne pišu u podešavanja. Druga linija odbrane: spend limit na Anthropic workspace-u koji podešava Aleksandar.

### AD-5 — TMDB je jedini izvor naslova i dostupnosti

- **Binds:** FR-1, FR-4, FR-5, FR-6, NFR-5
- **Prevents:** dva identiteta istog naslova; dostupnost iz drugog izvora; dva mesta koja mapiraju `provider_id` u uslugu.
- **Rule:** Identitet naslova je `TitleRef(mediaType: MOVIE|TV, tmdbId: Int)`. Dostupnost dolazi samo iz TMDB `watch/providers`, za region iz `RegionPort`-a (AD-15; na Aleksandrovom TV-u `RS`), grupe `flatrate`/`free`/`ads` (pretplata, prva), `rent`, `buy`. Filter „samo strimovanje“ (FR-17) skriva naslove bez pretplate u regionu, uz „Show all results“; nepoznata dostupnost (greška TMDB-a) ne skriva naslov. Detalji: jedan poziv `/<movie|tv>/<id>?language=en-US&append_to_response=watch/providers,external_ids,translations`; naziv za region iz `translations`, uz originalni naziv. Mapiranje `provider_id` → `ServiceId` radi samo `AvailabilityResolver` iz `ServiceCatalog`-a. Settings (odeljak About) i ekran naslova nose TMDB i JustWatch navod izvora (NFR-5).

### AD-6 — Katalog usluga je jedina tabela usluga

- **Binds:** FR-7, FR-8, FR-9, FR-10
- **Prevents:** naziv paketa ili provider ID rasut po kodu; manifest koji se ne poklapa sa kodom.
- **Rule:** `ServiceCatalog` (domain) je jedina lista podržanih usluga: `ServiceId`, prikazni naziv, skup TMDB `provider_id`, Android paket, `TitleLinkStrategy`, `titleLinkVerified: Boolean`. Nazivi paketa se ne pojavljuju nigde drugde u Kotlin kodu. `AndroidManifest.xml` `<queries>` sadrži tačno pakete iz kataloga (proverava test). Usluga iz TMDB-a koja nije u katalogu prikazuje se bez dugmeta (FR-10).

### AD-7 — Plan pokretanja se zna pre dugmeta; najgori ishod je početni ekran

- **Binds:** FR-8, FR-9, SM-2, NFR-8
- **Prevents:** dugme koje završava greškom; UI koji ne zna da li će otvoriti naslov ili početak; zastareo plan; ID naslova od Claude-a; tiho „nema ID-ja“ kad nas Wikimedia odbija.
- **Rule:**
  - `LaunchPlanner` za svaku uslugu koja je dostupna i instalirana vraća `LaunchPlan.TitleLink(serviceId, uri, extras)` ili `LaunchPlan.Home(serviceId, searchHint = naziv naslova)`. `TitleLink` sme da nastane samo ako je `titleLinkVerified = true` i postoji ID naslova u toj usluzi; ID dolazi isključivo iz Wikidata preko `external_ids.wikidata_id`, nikad od Claude-a, i mora da prođe proveru oblika (negativni testovi, M4 iz 5.1).
  - **Netflix:** Wikidata `P1874` → `https://www.netflix.com/title/<id>?source=30` i extra `source = "30"` (String), paket `com.netflix.ninja`. Potvrđeno na TV-u (#204, #221).
  - **Max:** Wikidata `P8298` (`show/<uuid>` ili `movie/<uuid>`) → `https://play.max.com/<P8298>`, paket `com.wbd.stream` (potvrđeno na TV-u, #223). Bez `P8298` plan je `Home` sa `searchUrlPrefix`: `https://play.max.com/search?q=<naziv>` otvara Max na ekranu pretrage (polje se ne popunjava, #201, #211), a međukorak kaže „opens on its search screen“; ako ni to ne prođe, launch namera paketa.
  - **Disney+:** samo `Home` (nema prihvaćenog linka ni `SEARCH` namere, #201).
  - **Rokovi:** dok se E2 crta, Wikidata ima najviše **5 s** (`SCREEN_DEADLINE_MS`); do tada i posle isteka plan je `Home`. Kad je plan `Home` a usluga ume link, pritisak dugmeta pita Wikidata još jednom, najviše **8 s** (`PRESS_DEADLINE_MS`), pa otvara link pre E3 (#208). Dupli OK ne pokreće dva puta (N6).
  - **Wikimedia User-Agent:** svaki Wikidata zahtev nosi `User-Agent` i `Api-User-Agent` = `Http.USER_AGENT` = `TVFinder/<versionName> (https://github.com/agoga-app/tv-finder) okhttp/<verzija>` (verzija iz `BuildConfig`, kontakt je URL javnog repoa, bez ličnih podataka). Bez toga Wikimedia vraća 403 sa uređaja, a sa laptopa 200 (#218). Keš u `WikidataClient`-u pamti **samo uspehe** (ID ili potvrđeno „nema svojstva“); 403, 429, 5xx i greška mreže **nikad se ne keširaju** kao „nema ID-ja“.
  - Plan se ponovo računa svaki put kad se promeni `StateFlow` instaliranih usluga (AD-8).
  - `LauncherPort.launch(plan): LaunchOutcome` vraća `OpenedTitle`, `OpenedHome`, `NeedsHome` ili `ServiceUnavailable`. `ServiceUnavailable` znači da paketa ili launch namere više nema u trenutku pritiska: ništa se ne otvara, `InstalledAppsPort` se odmah osvežava, a UI prikazuje Sallynu poruku za nestalu uslugu. `TitleLink` koji dobije `ActivityNotFoundException` ili `SecurityException` vraća `NeedsHome` bez otvaranja; UI tada prikazuje E3 i poziva `launch(Home)`. `Home` koristi `getLeanbackLaunchIntentForPackage`, pa `getLaunchIntentForPackage`.

### AD-8 — „Instalirano“ ima jednu definiciju i jednog vlasnika

- **Binds:** FR-7, NFR-6
- **Prevents:** zastarela oznaka; dugme koje ništa ne radi; širok pristup paketima.
- **Rule:** `InstalledAppsPort` (adapter `platform/packages`) je jedini vlasnik i izlaže `StateFlow<Set<ServiceId>>`. Usluga je instalirana ako `PackageManager.getPackageInfo` nađe paket iz kataloga **i** postoji leanback ili obična launch namera. Osvežava se na svaki `onResume` i na „Check again“; ne čuva se između pokretanja. Bez `QUERY_ALL_PACKAGES`.

### AD-9 — Govor — **ODLOŽENO** (#228)

- **Status:** odloženo zajedno sa Epikom 3. TV nema mikrofon, zamenski daljinski takođe (#225); Aleksandar je glas izbacio (#228). Glas za upit ide preko diktiranja na telefonu, kroz „Type on phone“ (AD-14).
- **Šta to znači danas:** nema `SpeechPort`-a ni `platform/speech/`, nema `RECORD_AUDIO` (AD-14 ga zabranjuje, test manifesta ga obara), nema reakcije na `KEYCODE_SEARCH`/`KEYCODE_VOICE_ASSIST`. `QuerySource.SPOKEN` u kodu je ostatak i ne sme da dobije posebnu logiku.
- **Ako se vrati:** prethodno pravilo (git istorija ovog fajla do 2026-12-17) je polazna tačka; vraćanje traži novu Johnovu priču i Bobyjevo DA za dozvolu.

### AD-10 — Jedna mreža, jedan rečnik grešaka

- **Binds:** FR-2, FR-12, NFR-3
- **Prevents:** tehnički detalji na ekranu; dva rečnika grešaka; progutano otkazivanje.
- **Rule:** Jedan deljeni `OkHttpClient` (povezivanje 5 s, čitanje 15 s). Adapteri vraćaju `Result<T, AppError>`; `AppError` = `NoNetwork | KeyMissing(which) | KeyRejected(which) | RateLimited(which) | ServiceDown(which) | BadResponse(which) | Timeout(which) | SpendLimitReached | LimitOff`. Claude nedostupnost je `ClaudeStatus.Unavailable(cause: AppError)`, da bi UI izabrao tačnu rečenicu. Mapiranje HTTP statusa i `stop_reason` u `AppError` je tabela u `ODLUKE-I-OBRAZLOZENJA.md` §3 i jedino je mesto tog pravila. Adapteri nikad ne hvataju `CancellationException`. UI prikazuje samo tekst iz `strings.xml` za tu grešku. Nijedan interceptor ne loguje zaglavlja ni telo zahteva.

### AD-11 — UI: Compose for TV, jedna Activity, stanje kao jedini izvor istine

- **Binds:** NFR-1, svi ekrani iz `docs/02-ux/EXPERIENCE.md`
- **Prevents:** mešanje Leanback i Compose; navigacija koja gubi stanje ili fokus; ekrani koji sami zovu mrežu.
- **Rule:** Jedna `MainActivity`, ekrani u Compose for TV (`androidx.tv:tv-material`). Navigacija je `sealed interface Screen` sa stekom u `AppViewModel`-u; bez navigation biblioteke. Svaki ekran ima ViewModel koji živi dok je ekran na steku i izlaže `StateFlow<UiState>`; upit i ključ fokusiranog elementa čuvaju se u `SavedStateHandle`. Composable ne poziva portove direktno. Fokus, raspored i tekstovi su Sallyni (`docs/02-ux/`).

### AD-12 — Jezik

- **Binds:** FR-1, FR-3, #033, #035
- **Prevents:** mešani jezici u UI-ju; razlozi preporuka na drugom jeziku od interfejsa.
- **Rule:** Interfejs je na engleskom: svi tekstovi u `res/values/strings.xml`, tačno kako ih piše `EXPERIENCE.md`. Claude-ov `reason` je na engleskom. Upit može biti na srpskom ili engleskom (tastatura TV-a ili telefon). Timski dokumenti ostaju na srpskom.

### AD-13 — Build, potpis i instalacija

- **Binds:** NFR-6, FR-11, operativni okvir
- **Prevents:** reinstalacija koja briše ključeve i potrošnju; ključ u backup-u; dva načina da aplikacija stigne na TV.
- **Rule:** Aleksandrova aplikacija na TV-u je potpisan `release` build (R8 uključen), potpisan jednim lokalnim keystore-om van repozitorijuma. `debug` build ima `applicationIdSuffix ".debug"` i naziv „TV Finder (debug)“, pa je druga aplikacija sa svojim podacima: njegova instalacija ili brisanje, i instrumentisani testovi, nikad ne diraju ključeve ni knjigu potrošnje release aplikacije. Debug sme na TV samo uz Bobyjevo DA za tu sesiju. `android:allowBackup="false"`. `versionCode` se ručno povećava pri svakoj instalaciji na TV (`adb install -r`). `compileSdk` je 37.1 (`compileSdk { version = release(37) { minorApiLevel = 1 } }`), `targetSdk` 36, `minSdk` 28: Compose BOM 2026.12.00 (Compose 1.13.1, androidx.core 1.19.0) traži kompajliranje protiv 37.1, a `compileSdk` ne menja ponašanje aplikacije na TV-u. Platforma `platforms;android-37.1` se instalira ručno preko `sdkmanager`-a, ne automatskim preuzimanjem iz AGP-a. Verzije zavisnosti postoje samo u `gradle/libs.versions.toml`. Repozitorijumi su samo `google()` i `mavenCentral()` (`gradlePluginPortal()` samo u `pluginManagement` ako zatreba); bez JitPack-a i drugih. `gradle-wrapper.properties` nosi `distributionSha256Sum` za Gradle 9.6.1 sa gradle.org, a `gradle-wrapper.jar` se proverava protiv zvaničnog checksuma. Kotlin plugini (`compose`, `serialization`) se pinuju na 2.5.0 u korenom `plugins {}` bloku; `org.jetbrains.kotlin.android` se ne primenjuje (AGP 9 ugrađeni Kotlin). Umesto ekrana `Diagnostics` (0.4/0.5) postoji samoprovera iz Settings (priča 5.5, vidi „U radu 18.12.“), koja koristi iste portove i isti `OkHttpClient` kao ostatak aplikacije.

### AD-14 — Bezbednosni okvir: dozvole, adrese, ključevi u logu

- **Binds:** FR-11, FR-16, NFR-6, NFR-9, Bobyjev pregled zavisnosti (#065, uslovi 2–7), #229
- **Prevents:** tiho proširenje dozvola ili mrežnih adresa kroz neku priču; ključ u Logcat-u, poruci o grešci ili na ekranu; QR server koji prima išta osim upita ili živi duže nego što treba.
- **Rule:**
  - **Dozvole:** manifest traži samo `INTERNET`. Jedini dozvoljen izuzetak u spojenom manifestu je `${applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (interna, androidx.core, #084). `RECORD_AUDIO` je **zabranjen** (AD-9; test manifesta i `checkReleaseMergedManifest` ga obaraju). `<queries>` ima tačno pakete iz `ServiceCatalog`-a, bez `QUERY_ALL_PACKAGES`; `android:usesCleartextTraffic="false"`; `allowBackup="false"`.
  - **Udaljene adrese koje aplikacija zove:** samo `api.anthropic.com`, `api.themoviedb.org`, `image.tmdb.org` i `www.wikidata.org` (bez SPARQL-a i `query.wikidata.org`). Bazne adrese su konstante; test hostova proverava da ih nema više.
  - **`VIEW` adrese (ne zovu se, predaju se drugoj aplikaciji u nameri):** `www.netflix.com` i `play.max.com` (link na naslov i Max pretraga, #208). Svaka nova (npr. `tv.apple.com`, `app.primevideo.com`) ulazi u test hostova kao `VIEW` adresa tek posle TV provere.
  - **`github.com`** se sme pojaviti tačno jednom, samo u `Http.USER_AGENT`, kao kontakt po pravilu Wikimedije (#220); aplikacija ga nikad ne zove.
  - **Lokalni QR server (`platform/phoneinput`, FR-16, uslovi #229):** `java.net.ServerSocket` samo u `PhoneInputServer`, bind isključivo na privatnu LAN IPv4 adresu TV-a (javne odbijene), nasumičan port 49152–65535; radi samo dok je QR sloj otvoren, najviše 120 s, i staje na Close/Back/onStop ili posle prvog uspešnog slanja. Jednokratni 128-bit token u putanji `/t/<32 heksa>`, poređenje u konstantnom vremenu; rok za ceo zahtev 3 s, jedna spora veza ne blokira server (M3 iz 5.1). Prima samo tekst upita do 300 znakova (UTF-8, telo do 4096 B): veće → 413, prazno → 400 i token važi, sve ostalo → 404. Stranica bez skripti i spoljnih resursa, CSP `default-src 'none'`, `no-store`, `no-referrer`. Ključevi ovim putem **nikad** ne idu. URL lokalnog servera je jedina adresa sastavljena u kodu (statički test). Bez nove dozvole.
  - **Ključ i logovanje:** ključ se ne pojavljuje u logu, izuzetku, poruci o grešci ni na ekranu (najviše poslednja 4 znaka, AD-1). `KeyShape` pušta samo `[A-Za-z0-9_.-]`, a zahtev se gradi u `try`, jer OkHttp u poruci izuzetka ne redaktuje `x-api-key` (M1 iz 5.1). `Log.v/d/i` se iz release-a uklanja R8 pravilom, a `checkReleaseDexLogging` obara build ako ostanu; dijagnostika samo po test-plan §12.2 (priča 5.7). QR token i tekst upita sa telefona se ne loguju.
  - Nova dozvola, adresa, repozitorijum ili zavisnost traži Bobyjevo DA u dnevniku pre koda. Nazivi paketa potvrđuju se na TV-u sa `adb shell pm list packages`; nijedan APK se ne preuzima sa apkmirror ili sličnih sajtova.

### AD-15 — Region dolazi iz `RegionPort`-a, ne iz koda

- **Binds:** FR-6, FR-17, NFR-7, #202, #203
- **Prevents:** fiksno „RS“ rasuto po kodu i promptu; geo-IP servis trećeg lica (novi host i slanje korisnikovog IP-a); region koji se unosi ručno.
- **Rule:** `RegionPort` (domain) izlaže `region: DetectedRegion(code, source)`, gde je `code` ISO 3166-1 alpha-2 (isti ključ kao TMDB `watch/providers`), a `source` je `TIME_ZONE | LOCALE | DEFAULT`. Izbor je čista funkcija `RegionDetector.detect` (JVM test): prvo region vremenske zone TV-a preko ICU (`android.icu.util.TimeZone.getRegion(TimeZone.getDefault().id)`; Europe/Belgrade → RS, #203), pa `Locale.getDefault().country`, pa `RS`. Adapter `platform/region/RegionAdapter` računa jednom po procesu, bez dozvola i bez mreže. Region koriste: TMDB dostupnost i filter (AD-5), poruke sa nazivom zemlje, Claude sistemski prompt (AD-3) i Settings (samo za čitanje, sa izvorom). Niko drugi ne određuje zemlju.

## Konvencije doslednosti

| Tema | Konvencija |
| --- | --- |
| Paket aplikacije | `rs.agoga.tvfinder` (`applicationId` i koren paketa) |
| Imena | Ekran `XxxScreen` + `XxxViewModel` + `XxxUiState`; port `XxxPort` u `domain/port`; adapter `XxxAdapter` ili `XxxClient` u `data/` ili `platform/` |
| Identitet naslova | `TitleRef(mediaType, tmdbId)`; nikad naziv kao ključ |
| Usluga | `ServiceId` enum: `NETFLIX`, `MAX`, `DISNEY_PLUS` (od 18.12. u radu i `PRIME_VIDEO`, `APPLE_TV`); red u `ServiceCatalog` + paket u `<queries>` |
| JSON | kotlinx.serialization, `ignoreUnknownKeys = true`, DTO klase samo u `data/*/dto`, mapiranje u domain modele u adapteru |
| Keš | samo u memoriji, vlasnik je adapter: `TmdbClient` (detalji po `TitleRef`, LRU 50) i `WikidataClient` (ID po `Q` i svojstvu); ViewModel ne kešira |
| Asinhronost | `suspend` i `Flow` u portovima; mrežni rad na `Dispatchers.IO` unutar adaptera; ViewModel koristi `viewModelScope`; nema `GlobalScope` ni `runBlocking` van testova |
| Greške | `AppError` (AD-10); izuzeci ne izlaze iz adaptera |
| Podešavanja | `SettingsPort`: model, limit, cene po MTok; knjigu potrošnje piše samo `SpendGuard` |
| Logovanje | `Log.v/d/i` uklonjeni iz release-a (R8 + `checkReleaseDexLogging`); dijagnostika samo iza zastavice (test-plan §12.2, 5.7); nikad ključ, zaglavlje, telo zahteva, QR token ni upit sa telefona |
| Tekstovi | samo iz `strings.xml`, engleski; nema tvrdo upisanih rečenica u composable-ima |
| Testovi | JVM testovi za `domain/` i adaptere (MockWebServer); Compose UI testovi sa lažnim portovima samo na emulatoru `tvfinder_tv30` (`ui-test-junit4`, #255), nikad na Aleksandrovom TV-u; TV provere stvarnog ponašanja: smoke lista i samoprovera u release buildu (`docs/05-test/tv-provere.md`) |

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
| Test: androidx.compose.ui:ui-test-junit4, ui-test-manifest | iz BOM-a (1.13.1), samo androidTest/debug (#255) |
| Test: androidx.test:runner / androidx.test.ext:junit | 1.7.0 / 1.3.0, samo androidTest (#255) |

Licence i razlog za svaku zavisnost: `ODLUKE-I-OBRAZLOZENJA.md` §9. Boby pregleda svaku zavisnost pre instalacije; Amelia ne dodaje ništa van ove tabele bez Bobyjevog odobrenja u dnevniku.

## Strukturni nacrt

```mermaid
flowchart LR
  subgraph TV[Philips Android TV]
    APP[TV Finder]
    NF[Netflix com.netflix.ninja]
    MX[Max com.wbd.stream]
    DP[Disney+ com.disney.disneyplus]
    QR[QR server, samo LAN, do 120 s]
    KS[Android Keystore]
  end
  PH[Telefon u kućnoj mreži] -->|HTTP, jednokratni token, samo tekst upita| QR
  APP -->|HTTPS, Bearer token| TMDB[api.themoviedb.org]
  APP -->|HTTPS, x-api-key| ANT[api.anthropic.com /v1/messages]
  APP -->|HTTPS, bez ključa, Wikimedia User-Agent| WD[www.wikidata.org API]
  APP -->|slike| IMG[image.tmdb.org]
  APP -->|Intent| NF
  APP -->|Intent| MX
  APP -->|Intent| DP
  APP --> QR
  APP --> KS
```

```mermaid
sequenceDiagram
  participant U as Aleksandar
  participant R as QueryRouter
  participant G as SpendGuard
  participant T as TMDB
  participant C as Claude
  U->>R: potvrđen upit (tastatura ili telefon), queryId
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
      platform/    # packages/, launcher/, region/, phoneinput/ (QR server)
      ui/          # search/, title/, searchinapp/, settings/, keys/, theme/ (samoprovera: vidi U radu 18.12.)
    src/main/res/values/strings.xml     # engleski
    src/test/      # JVM testovi: domain, adapteri sa MockWebServer, fixtures/
    src/androidTest/                    # Compose UI testovi, samo emulator tvfinder_tv30 (#255)
  gradle/libs.versions.toml             # jedine verzije zavisnosti
  gradlew, gradlew.bat, gradle/wrapper/
```

## Mapa zahteva na arhitekturu

| Zahtev | Gde živi | Uređuje |
| --- | --- | --- |
| FR-1 pretraga | `QueryRouter`, `data/tmdb`, `data/claude`, `ui/search` | AD-2, AD-3, AD-5 |
| FR-2 bez Claude-a | `QueryRouter` | AD-3, AD-10 |
| FR-3, FR-4 preporuke | `data/claude`, `QueryRouter` | AD-2, AD-3, AD-12 |
| FR-5, FR-6 detalji i region | `data/tmdb`, `AvailabilityResolver`, `ui/title` | AD-5 |
| FR-7 instalirane | `platform/packages` | AD-6, AD-8 |
| FR-8, FR-9 pokretanje | `LaunchPlanner`, `data/wikidata`, `platform/launcher`, `ui/searchinapp` | AD-6, AD-7 |
| FR-10 tri usluge | `ServiceCatalog`, manifest | AD-6 |
| FR-11, FR-12 ključevi | `data/keys`, `ui/keys`, `ui/settings` | AD-1, AD-10, AD-13 |
| FR-13 glas | ODLOŽENO | AD-9 |
| FR-16 Type on phone | `platform/phoneinput`, `util/qr`, `ui/search` | AD-3, AD-14 |
| FR-17 region i filter | `RegionPort`, `platform/region`, `QueryRouter` | AD-5, AD-15 |
| NFR-8 provera na uređaju | samoprovera (5.5), smoke lista | AD-7, AD-10, U radu 18.12. |
| NFR-4 trošak, limit u Settings | `SpendGuard`, `data/settings`, `ui/settings` | AD-4 |
| NFR-5 TMDB uslovi | `ui/title`, `ui/settings` | AD-5 |
| NFR-6 instalacija | build, manifest | AD-13, AD-14 |
| Bezbednost (Boby #065) | manifest, `di/AppContainer`, `data/keys` | AD-1, AD-14 |

## Odloženo

- **Lokalne srpske usluge, SkyShowtime** — PRD §6.2; dodaju se kao red u `ServiceCatalog` + `<queries>`, bez promene arhitekture. Prime Video i Apple TV su u radu (vidi ispod).
- **EON i arhiva 7 dana** — ne ide kroz TMDB tok; kad John odluči o obimu, dobija sledeći slobodan broj (AD-16), ne AD-15 kako je predloženo u `prosirenje-usluga.md` §5 (AD-15 je sada `RegionPort`).
- **Plaćeni izvori deep linkova (Watchmode, JustWatch Partner)** — samo ako TV provera pokaže da besplatni put nije prihvatljiv (PRD §6.2, #021).
- **Keš na disku, lista za gledanje, istorija** — v1 kešira samo u memoriji (konvencija Keš).
- **Govor u aplikaciji** — AD-9, Epik 3 (#228).
- **Predaja upita pretrazi u aplikaciji usluge** — samo ako TV provera pokaže da usluga to izlaže; do tada međukorak „Search in app“.
- **Prompt caching** — sistemski prompt je kraći od minimalnog keširanog prefiksa; preispitati ako prompt poraste.
- **CI i automatsko potpisivanje** — nema potrebe za jedan uređaj.

## U radu 18.12. (talas 1, #268) — status: čeka TV proveru večeras

- **Prime Video** (`com.amazon.amazonvideo.livingroom`, TMDB `{9, 119, 2100}` dok ključ ne pokaže koji stiže za RS): red u `ServiceCatalog` + `<queries>`, **samo `Home`** (`titleLinkVerified = false`). Link `app.primevideo.com/detail?gti=` (Wikidata `P14462`) tek posle TV provere i rešenja za izbor profila (`prosirenje-usluga.md` §2.1, §6 P2).
- **Apple TV** (`com.apple.atve.androidtv.appletv`, TMDB `350`): red u katalogu; `TitleLink` preko Wikidata `P9751` (serija) / `P9586` (film) → `tv.apple.com/show|movie/<id>`, ali `titleLinkVerified` ostaje `false` dok TV ne potvrdi najkraći oblik koji aplikacija prima, i samo kad TMDB za naslov u regionu navodi `350` (ID postoji i za prodavnicu). Ako TMDB za RS ne vraća `350`, dugme se po FR-10 ne pojavljuje (`prosirenje-usluga.md` §2.2, §6 P3, P6).
- Oba: nijedan nov host (Wikidata isti), nova dozvola ni zavisnost; `tv.apple.com`/`app.primevideo.com` su samo `VIEW` adrese (AD-14) i ulaze u test hostova tek posle TV provere. Wikidata čita više svojstava za isti Q; keš i pravilo „403 se ne kešira“ iz AD-7 važe za sva svojstva.
- **Samoprovera (priča 5.5, NFR-8):** red **„Run self-check“** u Settings otvara ekran Self-check (oblik i tekst: `EXPERIENCE.md` E6); debug zastavica nije potrebna jer ništa ne loguje. Provere: TMDB `GET /3/configuration` sa sačuvanim ključem, Wikidata `wbgetclaims` za poznat naslov (Q79784 `P1874`) i instalirane usluge iz `InstalledAppsPort`-a. Mora koristiti **isti deljeni `OkHttpClient`** iz `AppContainer`-a i **isti `Http.USER_AGENT`** (sa `Api-User-Agent` za Wikidatu) kao aplikacija, nikad svoj klijent ili zaglavlja; to proverava JVM test. Rezultat je `OK` ili HTTP kod / razlog iz `AppError` (AD-10), bez ključa, zaglavlja, URL-a sa parametrima i tela. Claude se ne zove (trošak); njegov dokaz je „Check“ na ekranu Keys, koji ide kroz `SpendGuard` (AD-4) i ne šalje se kad je limit `Off` ili dostignut.
