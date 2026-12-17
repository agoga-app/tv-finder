---
title: TV Finder v1 — plan testova
author: Murat (QA)
created: 2026-12-17
updated: 2026-12-17 (izmena 2 posle pilota 0.8, §12)
status: v1 + izmena 2 (obim posle pilota; TV smoke lista; pravilo za dijagnostiku na uređaju; gate plan za dug iz prototipa)
workflow: bmad-testarch-test-design (Create, sistemski nivo sa razradom po epiku i priči)
workflowStatus: complete
stepsCompleted: [step-01-detect-mode, step-02-load-context, step-03-risk-and-testability, step-04-coverage-plan, step-05-generate-output]
inputDocuments:
  - TIM.md
  - docs/01-prd/prd.md
  - docs/01-prd/addendum.md
  - docs/02-ux/EXPERIENCE.md (DESIGN.md pregledan)
  - docs/03-arhitektura/ARCHITECTURE-SPINE.md (AD-1 do AD-14)
  - docs/03-arhitektura/ODLUKE-I-OBRAZLOZENJA.md (§2, §3, §6, §11, §12)
  - docs/04-price/epics.md (5 epika, 24 priče)
  - docs/06-pregled/boby-pregled-zavisnosti.md
  - KOMUNIKACIJA.md (#050, #061, #064, #065, #067)
companion: tv-provere.md
---

# TV Finder v1 — plan testova

## 0. Kako je ovaj plan nastao i šta nije

> **Izmena 2 (2026-12-17, posle pilota 0.8):** obim se promenio (PRD izmena 2, epics.md „Izmena 2“). Šta od §1–§11 više ne važi, nove oblasti, TV smoke lista, pravilo za dijagnostiku na uređaju i gate plan za dug iz prototipa su u **§12**. Kad se §12 i raniji odeljak razlikuju, važi §12. Ocena pilota: `gate-pilot-0.8.md`.

- Ništa još nije napravljeno. U ovom dokumentu nema nijednog rezultata ni nađenog defekta; on kaže **šta** se testira, **na kom nivou**, **kojim redom** i **šta mora da prođe** pre nego što Boby i Aleksandar prihvate priču. Rezultati provera na TV-u upisuju se u `tv-provere.md`, a rezultati automatskih testova su izlaz `gradlew.bat` komandi u priči.
- Workflow `bmad-testarch-test-design` sam pokrenuo bez korisnika. Odluke koje bi inače pitao, zabeležene ovde:
  1. **Režim:** sistemski nivo (postoje PRD i arhitektura), ali sa razradom po epiku i priči, jer je zadatak tako tražio. Umesto dva dokumenta iz šablona (arhitektura + QA) pravim jedan `test-plan.md` i `tv-provere.md`, na mestu koje su odredili Boby i John (`docs/05-test/`).
  2. **Napredak workflow-a** ne čuvam u posebnom fajlu u BMAD folderu; stanje je u zaglavlju ovog dokumenta, da sve bude u repozitorijumu projekta.
  3. **Playwright/Pact podešavanja** iz TEA konfiguracije ne važe: ovo je Android/Kotlin aplikacija bez web UI-ja i bez ugovora između servisa. Alati su samo oni sa Winstonove liste.
  4. **Jezik:** srpski (latinica), tehnički izrazi na engleskom, kako je traženo.
- **Test biblioteke:** samo `junit 4.13.2`, `kotlinx-coroutines-test 1.11.0`, `mockwebserver3 5.5.1` i `androidx.compose.ui:ui-test-junit4` (iz BOM-a). Ništa drugo nije potrebno: `java.time.Clock` za sat, JDK XML parser za proveru manifesta, `apkanalyzer` iz već instaliranih `cmdline-tools` za proveru gotovog APK-a. Ako se ovo promeni, prvo `pitanje` Bobyju (#064).

## 1. Nivoi testova i gde se šta pokreće

| Nivo | Gde radi | Šta pokriva | Komanda |
|---|---|---|---|
| **U — JVM unit** | laptop, bez uređaja | `domain/` (`SpendGuard`, `QueryRouter`, `LaunchPlanner`, `AvailabilityResolver`, `ServiceCatalog`), ViewModel-i (sa `Dispatchers.setMain` iz coroutines-test), čišćenje upita, mapiranje grešaka | `gradlew.bat testDebugUnitTest` |
| **A — JVM adapter** | laptop, MockWebServer | `TmdbClient`, `ClaudeClient`, `WikidataClient`: tačan zahtev (putanja, zaglavlja, telo), parsiranje fixture-a, tabela grešaka iz ODLUKE §3 | isto |
| **S — statičke provere** | laptop | manifest ↔ katalog, dozvole, adrese (AD-14), nazivi paketa samo u `ServiceCatalog`-u, tajne u stablu i istoriji, gotov release APK | `testDebugUnitTest` + `python tools/check-secrets.py` + `apkanalyzer` |
| **C — Compose UI** | emulator sa Android TV image-om | ekrani sa **lažnim portovima**: fokus i D-pad, tačni tekstovi iz `EXPERIENCE.md`, stanja i greške, maskiranje ključa | `gradlew.bat connectedDebugAndroidTest` |
| **I — instrumentisani platform** | emulator | `KeyStorePort` (AndroidKeyStore postoji i na emulatoru), `LauncherPort` negativni put (usluga nije instalirana), `InstalledAppsPort` prazan skup | isto |
| **TV — ručna provera** | Aleksandrov Philips TV, release build | sve što zavisi od stvarnog TV-a: T1–T10, unos ključa, srpski govor, pokretanje usluga, merenja SM-1/SM-2 | po `tv-provere.md` |

**Pravilo nivoa:** test ide na najniži nivo koji može da dokaže tvrdnju. Logika (limit, spajanje, plan pokretanja) se nikad ne proverava kroz UI; UI test proverava samo da ekran tačno prikaže stanje koje mu je dato i da se fokus ponaša kako Sally kaže.

**Šta emulator NE dokazuje** (ODLUKE §11, dodatak PRD-a): FR-7, FR-9, FR-10, FR-13, T8 i latenciju. Emulator nema Netflix/Max/Disney+ ni pouzdano srpsko prepoznavanje govora. Za to postoji samo TV.

### 1.1 Emulator: koji image (instalira Boby posle pregleda)

Na laptopu je sada samo `system-images;android-35;google_apis;x86_64` (telefon, ne TV). Proverio sam spisak dostupnih paketa sa `sdkmanager --list` (bez instalacije):

- **Preporuka: `system-images;android-30;android-tv;x86`** — Android TV 11. To je najniža verzija koju PRD pretpostavlja za Aleksandrov TV (NFR-6) i prva sa ograničenom vidljivošću paketa (FR-7), pa UI i instrumentisani testovi rade na „najgorem“ realnom slučaju. Čist Android TV, ne Google TV, jer je Philips Android TV.
- **Posle T1:** ako TV ima noviji Android, Boby dodaje i image iste API verzije (dostupni su `android-31`, `-33`, `-34` i `-36` u varijanti `android-tv;x86`, a `android-36` i u `x86_64`). Dva image-a su dovoljna; više ne.
- AVD: rezolucija 1920x1080, profil „Television (1080p)“. Na emulatoru ide samo `debug` build (AD-13).

### 1.2 Važno ograničenje: testovi se ne pokreću na Aleksandrovom TV-u

`debug` i `release` imaju isti `applicationId` (`rs.agoga.tvfinder`) i različit potpis. Instalacija debug test APK-a na TV bi tražila deinstalaciju release verzije, a to briše ključeve i knjigu potrošnje (AD-13, ODLUKE §10). Zato: **nivoi C i I rade samo na emulatoru**; na TV ide samo potpisan release, a provere na TV-u idu kroz ekran Diagnostics i ručne korake. Predlog da debug dobije `applicationIdSuffix ".debug"` poslao sam Winstonu (§11, W7).

## 2. Testabilnost arhitekture

### 2.1 Šta je već dobro (ne treba menjati)
- `domain/` je čist Kotlin, portovi su interfejsi, `SpendGuard` prima `Clock`, adapteri primaju `baseUrl` i `OkHttpClient` (ODLUKE §11). Gotovo sva rizična logika je na nivou U/A.
- Jedan vlasnik za svako stanje (ključ, potrošnja, instalirane usluge, rezultat upita) znači jedno mesto za test, a ne pet.
- Tabela grešaka (ODLUKE §3) je jedino pravilo mapiranja: test je tabela sa istim redovima.
- Ekran Diagnostics koristi iste portove kao aplikacija, pa je TV provera stvarna, a ne simulacija.
- UX traži `contentDescription` na svakom fokusabilnom elementu: UI testovi nalaze elemente po njemu, bez posebnih oznaka u kodu.

### 2.2 Testabilnost: šta nedostaje (upućeno autorima, §11)
1. **Prekinut ili istekao Claude poziv i trošak** (W1): `withTimeout(12 s)` i `flatMapLatest` prekidaju poziv bez `usage`, pa `release()` vraća rezervaciju. Ne znamo da li Anthropic naplaćuje zahtev koji je klijent prekinuo; ako naplaćuje, knjiga potcenjuje trošak i NFR-4 se ne može dokazati.
2. **Prelaz meseca između `reserve()` i `settle()`** (W2): nije rečeno kom mesecu ide trošak.
3. **Nepoznat `model` u odgovoru** (W3): ako API vrati naziv koji nije u tabeli cena (npr. sa datumom), pravilo ne postoji.
4. **Zaokruživanje** (W4): Haiku ulaz košta 0,1 µUSD po tokenu, a knjiga je u celim `usdMicros`; smer zaokruživanja nije propisan.
5. **Veličina ulaza** (W5): rezervacija pretpostavlja najviše 2.000 ulaznih tokena, a dužina upita nije ograničena; sistemski prompt sam je ~1.500.
6. **`launch(Home)` za uslugu koja je nestala** (W6): `LaunchOutcome` nema ishod „nije nađena“, a UX ima poruku za to.
7. **Isti `applicationId` za debug i release** (W7), vidi §1.2.

### 2.3 Arhitektonski značajni zahtevi (ASR)
| ASR | Izvor | Status |
|---|---|---|
| Nijedan Claude poziv, ni probni, ne prelazi mesečni limit | NFR-4, FR-14, AD-4 | **ACTIONABLE** — U testovi + W1–W5 |
| Pretraga po naslovu radi bez Claude-a | FR-2, AD-3 | **ACTIONABLE** — U + C |
| Ključ nikad u gitu, APK-u, logu, izuzetku ni ceo na ekranu | FR-11, AD-1, AD-14 | **ACTIONABLE** — S + A + C + TV |
| Dugme za pokretanje nikad ne završava greškom | FR-9, AD-7 | **ACTIONABLE** — U + I + TV |
| Vidljivost tri paketa na Androidu 11+ bez `QUERY_ALL_PACKAGES` | FR-7, AD-6, AD-8, AD-14 | **ACTIONABLE** — S + TV |
| Release (R8) build je ono što ide na TV, a testovi rade na debug-u | AD-13 | **ACTIONABLE** — release provera na TV-u (R13) |
| Srpski govor na Philips TV-u | FR-13, PRD R-1 | **FYI** — odlučuje T6; plan ga samo meri |

## 3. Registar rizika

Verovatnoća (P) i uticaj (I) 1–3, skor = P × I; **≥ 6 je visok rizik** i mora imati ublaženje pre prihvatanja priče koja ga nosi.

| ID | Kat. | Rizik (izvor) | P | I | Skor | Ublaženje (testovi) | Vlasnik |
|---|---|---|---|---|---|---|---|
| R01 | SEC | Ključ procuri u log, izuzetak, poruku, Diagnostics, git ili APK (FR-11, AD-1, AD-14, Boby #065 uslov 6) | 2 | 3 | **6** | KEY-01…KEY-09 | Amelia / Murat |
| R02 | BUS | Paralelni pozivi ili promena modela zajedno pređu limit (NFR-4, AD-4) | 2 | 3 | **6** | SG-01…SG-12 | Amelia |
| R03 | BUS | Prekinut/istekao poziv naplaćen, a nije upisan (AD-3 `withTimeout` + AD-4 `release`) | 2 | 3 | **6** | SG-13, CL-14; čeka W1 | Winston → Amelia |
| R04 | BUS | Ulaz veći od pretpostavljenih 2.000 tokena, stvarni trošak veći od rezervacije (AD-4) | 1 | 3 | 3 | SG-14; čeka W5 | Winston |
| R05 | DATA | Pogrešan mesec u knjizi (vremenska zona, prelaz meseca usred poziva) (AD-4) | 2 | 2 | 4 | SG-08…SG-10; čeka W2 | Amelia |
| R06 | TECH | Claude ne radi → prazan ekran ili zaglavljeno čekanje (FR-2, AD-3, NFR-3) | 2 | 3 | **6** | QR-04…QR-08, UI-S07…S10 | Amelia |
| R07 | TECH | Kasni Claude odgovor za stari upit prepiše novi (AD-3) | 2 | 2 | 4 | QR-09…QR-11 | Amelia |
| R08 | TECH | Tri usluge nevidljive na Androidu 11+ ili pogrešni paketi (FR-7, FR-10, AD-6, AD-8) | 2 | 3 | **6** | MAN-01…MAN-05, TV T2 | Amelia / Boby |
| R09 | TECH | Dugme za pokretanje završi greškom ili praznim ekranom (FR-9, AD-7) | 2 | 3 | **6** | LP-01…LP-07, LN-01…LN-04, TV T5, L1 | Amelia |
| R10 | TECH | Netflix link ne otvara naslov (SM-2, ODLUKE §6) | 2 | 2 | 4 | TV T3, L2 (uzorak 5); `titleLinkVerified=false` do tada | Murat / Boby |
| R11 | BUS | Srpski govor ne radi na TV-u (FR-13, PRD R-1) | 3 | 2 | **6** | TV T6; UI-V01…V05 sa lažnim `SpeechPort`-om | John (odluka) |
| R12 | TECH | Kotlin 2.5.0 i AGP 9.5.3 ne rade zajedno (ODLUKE §9) | 2 | 2 | 4 | gate priče 0.1 | Amelia → Winston/Boby |
| R13 | TECH | R8 u release-u pokvari JSON (kotlinx.serialization) ili ekrane, a testovi rade samo na debug-u (AD-13) | 2 | 3 | **6** | REL-01…REL-03 na TV-u posle svake instalacije | Amelia / Murat |
| R14 | DATA | TMDB provider ID-jevi za RS drugačiji od pretpostavljenih 8/337/1899 (T9) | 2 | 3 | **6** | TV T9 pre 4.2; AV-01…AV-06 | Amelia / Boby |
| R15 | OPS | Reinstalacija ili promena potpisa obriše ključeve i potrošnju (AD-13) | 1 | 3 | 3 | REL-04 (`adb install -r` čuva podatke); §1.2 | Boby |
| R16 | PERF | Latencija sa TV mreže iznad NFR-2 (T10) | 2 | 2 | 4 | TV T10 za oba modela | Murat |
| R17 | OPS | Lepljenje sa telefona ne radi na Philips-u (T8) | 2 | 1 | 2 | TV T8; adb kao rezervni put | Boby |
| R18 | TECH | Dugme mikrofona na daljinskom ne stiže do aplikacije (T7) | 3 | 1 | 3 | TV T7; UX ne zavisi od njega | — |
| R19 | BUS | Tehnički tekst ili pogrešna rečenica na ekranu (AD-10, FR-2, FR-12) | 1 | 2 | 2 | ERR-01, UI-S07…S12 | Amelia |
| R20 | TECH | Wikidata spora/429 → dugme kaže „Watch“, a otvori početak (AD-7) | 2 | 2 | 4 | LP-03, LP-04, WD-01…WD-04 | Amelia |
| R21 | TECH | Fokus i D-pad se ponašaju drugačije od UX-a (NFR-1, UX-DR4/5) | 2 | 2 | 4 | UI-F01…F06 na emulatoru, TV prolaz | Amelia |

**Najviši rizici, redom pažnje:** R02/R03 (novac), R01 (ključ), R06 i R09 (aplikacija „ne radi“ sa kauča), R08 i R14 (bez njih nema dugmadi), R13 (testirano nije isto što je instalirano), R11 (odluka o glasu).

## 4. Ključne oblasti, scenario po scenario

Oznake: nivo U/A/S/C/I/TV (§1); prioritet P0 (novac, ključ, „ne radi“, bez zaobilaznice) do P3.

### 4.1 SpendGuard (priča 1.3; koriste ga 2.3 i 2.4)

Rezervacija po AD-4 = najveća moguća cena poziva za izabrani model: 2.000 ulaznih + 2.048 izlaznih tokena. Po ODLUKE §2: **Haiku 5.5 = 2.000×0,10 + 2.048×0,50 = 1.224 µUSD (0,001224 USD)**; **Opus 5.5 = 2.000×4 + 2.048×20 = 48.960 µUSD (0,04896 USD)**. Testovi računaju iz tabele cena u lažnom `SettingsPort`-u, ne iz konstanti, pa promena cena ne lomi testove.

| ID | Scenario | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| SG-01 | Limit `Off` → `reserve()` vraća `LimitOff`, ništa se ne rezerviše | U | P0 | R02 |
| SG-02 | Limit $1, potrošeno 0,96 USD: Opus `reserve()` odbijen (`SpendLimitReached`), Haiku prihvaćen | U | P0 | R02 |
| SG-03 | Granica: `potrošeno + rezervisano + rezervacija == limit` je dozvoljeno, za 1 µUSD više nije | U | P0 | R02 |
| SG-04 | Dva istovremena `reserve()` (dve korutine, `runTest`): limit $1, potrošeno 0,95, Opus → tačno jedan prolazi | U | P0 | R02 |
| SG-05 | 50 istovremenih Haiku `reserve()` blizu limita: zbir prihvaćenih rezervacija nikad ne prelazi limit | U | P0 | R02 |
| SG-06 | `settle(usage)`: trošak = `input_tokens`×ulazna + `output_tokens`×izlazna cena za `model` **iz odgovora**; rezervacija se oslobađa | U | P0 | R02 |
| SG-07 | `settle` se zove i za `refusal`, `max_tokens` i neispravan JSON (sa `usage`); `release()` samo kad odgovora nema | U | P0 | R02, R03 |
| SG-08 | Promena modela usred meseca: Haiku `settle`, pa prebacivanje na Opus, pa Opus `settle` → zbir tačan; sledeća rezervacija koristi Opus | U | P0 | R02 |
| SG-09 | Prelaz meseca po lokalnom vremenu (`Clock` u `Europe/Belgrade`): 31.12. 23:59 potrošeno $5 (limit dostignut) → 1.1. 00:00 potrošeno 0, `reserve()` prolazi; datum resetovanja = 1. sledećeg meseca; deo za poziv čiji `reserve()` i `settle()` padaju u različite mesece **čeka W2** | U | P0 | R05 |
| SG-10 | Vremenska zona: trenutak koji je 31.12. po UTC a 1.1. po Beogradu ide u januar | U | P1 | R05 |
| SG-11 | Smanjenje limita ispod potrošenog → sledeći `reserve()` odmah `SpendLimitReached`; povećanje ga odmah otpušta | U | P0 | R02 |
| SG-12 | Samo `SpendGuard` piše knjigu: lažni `SettingsPort` broji upise, a test adaptera (2.3) i `QueryRouter`-a (2.4) potvrđuje nula upisa van `SpendGuard`-a | U | P1 | R02 |
| SG-13 | Korutina prekinuta posle `reserve()` (otkazan upit, istek roka) ne ostavlja „zaglavljenu“ rezervaciju; **šta se upisuje (release ili cela rezervacija) čeka W1** | U | P0 | R03 |
| SG-14 | Upit duži od dogovorene granice se skraćuje ili odbija pre poziva, tako da ulaz ostane u rezervaciji; **granica čeka W5** | U | P1 | R04 |
| SG-15 | Knjiga preživi restart procesa (stvarni `SettingsPort` adapter) | I | P1 | R02 |
| SG-16 | Zaokruživanje troška na cele µUSD ide naviše; **čeka W4** | U | P1 | R02 |

### 4.2 Claude klijent i pad na TMDB (priče 2.3, 2.4, 2.5)

Fixture-i u `app/src/test/resources/fixtures/claude/`: `title.json`, `recommend.json`, `recommend-7-items.json` (višak se odseca), `recommend-empty-reason.json`, `unclear.json`, `refusal.json`, `max-tokens.json`, `bad-json.json`, `401.json`, `429.json`, `529.json`, `500.json`, `400.json`. Svi koriste lažni ključ (§4.6).

| ID | Scenario | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| CL-01 | Telo zahteva (snimljeno MockWebServer-om): `model` iz podešavanja, `max_tokens: 2048`, `output_config.effort = "low"`, `output_config.format.type = "json_schema"` sa šemom iz ODLUKE §3; **nema** polja `thinking`, `fallbacks`, `temperature`, `top_p`, `top_k` ni prefill poruke asistenta | A | P0 | R02 |
| CL-02 | Zaglavlja: `x-api-key`, `anthropic-version` (vrednost zapisana u priči sa izvorom), `content-type: application/json` | A | P1 | — |
| CL-03 | CL-01 i CL-02 prolaze i sa `claude-haiku-5-5` i sa `claude-opus-5-5` (parametrizovan test) | A | P0 | R02 |
| CL-04 | `title` → 1–3 `search_queries` | A | P1 | — |
| CL-05 | `recommend` → do 6 preporuka; 7. se odseca; prazan `reason` ili naziv se odbacuje | A | P1 | — |
| CL-06 | `unclear` → `ClaudeAnswer` sa `intent = unclear` | A | P2 | — |
| CL-07 | `stop_reason = refusal` → `BadResponse(ANTHROPIC)` **i** `settle(usage)` | A | P0 | R02, R06 |
| CL-08 | `stop_reason = max_tokens` → `BadResponse(ANTHROPIC)` i `settle` | A | P0 | R02, R06 |
| CL-09 | Neispravan JSON u `content` → `BadResponse(ANTHROPIC)` i `settle` | A | P0 | R02, R06 |
| CL-10 | 401/403 → `KeyRejected(ANTHROPIC)` i `KeyStorePort` stanje `Rejected` | A | P0 | R06 |
| CL-11 | 429 → `RateLimited`; 529 i 500 → `ServiceDown`; ostali 4xx (400) → `BadResponse` | A | P1 | R06 |
| CL-12 | Nema mreže (server ugašen) → `NoNetwork` i `release()` | A | P1 | R06 |
| CL-13 | `SpendGuard` odbije → poziv se **ne šalje** (MockWebServer `requestCount == 0`), rezultat `SpendLimitReached` ili `LimitOff` | A | P0 | R02 |
| CL-14 | Server ne odgovara (bez odgovora do isteka) → `Timeout(ANTHROPIC)`; knjiženje po odluci W1 | A | P0 | R03, R06 |
| CL-15 | Otkazivanje korutine izlazi kao `CancellationException`, nije pretvoreno u `AppError` | A | P1 | R07 |
| CL-16 | Dugme „Check“ za Claude ide kroz isti `SpendGuard` (probni poziv rezerviše i plaća); kad je limit `Off` ili dostignut, ponašanje po odgovoru Johna (J3) | A | P1 | R02 |

| ID | Scenario `QueryRouter` (lažni portovi, virtuelno vreme) | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| QR-01 | TMDB pretraga i Claude poziv počinju istovremeno; TMDB rezultat se emituje pre Claude-ovog | U | P1 | R06 |
| QR-02 | Čišćenje uvodnih izraza: „pusti mi Severance“ → „Severance“; „nađi“, „hoću“, „play“, „find“; tekst bez uvodnog izraza ostaje isti | U | P1 | — |
| QR-03 | `title`: TMDB pogoci za Claude-ove upite idu na vrh, duplikati po `TitleRef` izbačeni | U | P1 | — |
| QR-04 | Claude ne odgovori 12 s (virtuelno vreme, `advanceTimeBy`) → `Unavailable(Timeout)`, `titles` ostaju, stanje se ne zaglavi u čekanju | U | P0 | R06 |
| QR-05 | Za svaki uzrok (`NoNetwork`, `KeyMissing`, `KeyRejected`, `RateLimited`, `ServiceDown`, `BadResponse`, `Timeout`, `SpendLimitReached`, `LimitOff`) → `Unavailable(cause)` sa tim uzrokom i TMDB `titles` (parametrizovano) | U | P0 | R06 |
| QR-06 | `SpendGuard` odbije → Claude port se ne zove, TMDB radi | U | P0 | R02, R06 |
| QR-07 | Claude i TMDB oba ne rade → stanje greške za TMDB (ne beskonačno čekanje) | U | P0 | R06 |
| QR-08 | `recommend`: svaka preporuka razrešena preko `search/movie` ili `search/tv` (naziv, godina ±1, tip); nerazrešena tiho izostavljena (FR-4); najviše 6 paralelnih poziva | U | P0 | — |
| QR-09 | Kasni odgovor: Claude za upit 1 stiže posle upita 2 → ne pojavljuje se u stanju (test na `SearchViewModel`-u, jer je tamo `flatMapLatest`) | U | P0 | R07 |
| QR-10 | Stanje sa tuđim `queryId` se odbacuje i kad stigne mimo `flatMapLatest`-a | U | P1 | R07 |
| QR-11 | Posle signala „fokus u rezultatima“ kasnija emitovanja samo dodaju na kraj ili pune `suggestions`; redosled postojećih kartica isti | U | P1 | R07 |
| QR-12 | Živa pretraga: manje od 3 slova → ništa; posle 3 slova i 300 ms → jedan TMDB poziv; kucanje brže od 300 ms → jedan poziv za poslednji tekst; **Claude port i `SpendGuard.reserve()` se ne zovu nijednom** | U | P0 | R02 |
| QR-13 | Govor i tastatura idu istim putem: `Query.source = SPOKEN` daje isto stanje kao `TYPED` za isti tekst | U | P2 | — |

### 4.3 Vidljivost paketa i katalog (priče 0.4, 4.1)

| ID | Scenario | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| MAN-01 | `<queries>` u `src/main/AndroidManifest.xml` ima tačno pakete iz `ServiceCatalog`-a (ni manje ni više) | S (JVM) | P0 | R08 |
| MAN-02 | Nazivi paketa (`com.netflix.ninja`, `com.wbd.stream`, `com.disney.disneyplus`) ne postoje u Kotlin kodu van `ServiceCatalog.kt` (JVM test pretražuje `src/main/java`) | S | P1 | R08 |
| MAN-03 | **Spojeni** manifest gotovog release APK-a (`apkanalyzer manifest print`): dozvole tačno `INTERNET` i `RECORD_AUDIO`, nema `QUERY_ALL_PACKAGES`, `allowBackup="false"`, `usesCleartextTraffic="false"`, `<queries>` sadrži tri paketa (biblioteke mogu da dodaju stvari koje izvorni manifest nema) | S | P0 | R01, R08 |
| MAN-04 | Bazne adrese u `AppContainer` su tačno četiri iz AD-14; JVM test pretražuje `src/main` i ne nalazi druge `https://` hostove osim Netflix linka za pokretanje (to je `Intent`, ne mrežni poziv) | S | P1 | R01 |
| MAN-05 | Paketi na TV-u (T2) odgovaraju katalogu; razlika ide Winstonu kao `neslaganje` | TV | P0 | R08 |
| AV-01…AV-06 | `AvailabilityResolver`: film; serija sa `number_of_seasons`; naslov bez `RS` → „nije dostupno“; prazan `RS`; varijanta provider ID-ja (Netflix sa reklamama 1796) mapira se u `NETFLIX`; usluga van kataloga ide u „Also on“ bez dugmeta; redosled `flatrate` → `rent` → `buy` | U/A | P0 (AV-01, 03, 05), P1 ostalo | R14 |

### 4.4 Plan pokretanja i pad na početni ekran (priče 0.5, 4.3, 4.4)

| ID | Scenario | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| LP-01 | `TitleLink` samo kad je `titleLinkVerified = true` **i** postoji Netflix ID; u svim ostalim kombinacijama `Home(serviceId, searchHint = naziv)` | U | P0 | R09 |
| LP-02 | Max i Disney+ uvek `Home` u v1, i kad Wikidata ima njihov ID | U | P0 | R09 |
| LP-03 | Wikidata ne odgovori za 2 s (virtuelno vreme) → `Home`; kad odgovor stigne kasnije, plan se ne menja dok je dugme već prikazano (ili se menja po pravilu iz 4.3; dugme i tekst uvek odgovaraju planu) | U | P1 | R20 |
| LP-04 | Wikidata greška (429, 5xx, neispravan JSON) → `Home`, ništa na ekranu | U/A | P1 | R20 |
| LP-05 | Promena `StateFlow` instaliranih usluga → plan se ponovo računa; usluga koja nestane nema plan | U | P0 | R09 |
| LP-06 | Netflix plan: URI `https://www.netflix.com/title/<id>?source=30`, paket `com.netflix.ninja`, extra `source = "30"` kao String | U | P1 | R10 |
| LP-07 | `LaunchPlanner` nema zavisnost od Claude porta (provera konstruktora u code review-u; Claude nikad ne bira uslugu ni link) | review | P1 | — |
| LN-01 | `TitleLink` za neinstaliran paket na emulatoru → `ActivityNotFoundException` uhvaćen → `NeedsHome`, bez rušenja | I | P0 | R09 |
| LN-02 | `Home` za neinstaliran paket → ishod „nije nađena“ (**čeka W6**), bez rušenja | I | P0 | R09 |
| LN-03 | UI: `NeedsHome` → međukorak „Search in app“, pa `launch(Home)` | C | P0 | R09 |
| LN-04 | UI: usluga nestala → „{Service} wasn't found on this TV.“, ponovna provera, dugme nestaje, fokus na prvo preostalo dugme ili „Back to results“ | C | P1 | R09 |
| WD-01…WD-04 | `WikidataClient`: `wbgetclaims` sa `P1874`, opšti `User-Agent`, keš u memoriji (drugi poziv za isti `Q` ne ide na server), najviše jedan poziv po otvaranju detalja | A | P1 | R20 |

### 4.5 Ostali adapteri i UI

- **TMDB (2.1, 4.1):** TM-01 `searchMulti` šalje `language=en-US`, `region=RS`, Bearer token; vraća samo `movie`/`tv` (`person` se izbacuje). TM-02 tabela grešaka (isti redovi kao CL-10…CL-12 + `Timeout`), 401/403 upisuje `Rejected(TMDB)`. TM-03 `details` jednim pozivom sa `append_to_response=watch/providers,external_ids,translations`, naziv za Srbiju iz `translations` (`sr`). TM-04 LRU keš 50: 51. naslov izbacuje najstariji. TM-05 „Check“ poziva `configuration`. Fixture-i u `fixtures/tmdb/`: `search-shogun.json`, `search-with-person.json`, `details-movie.json`, `details-tv.json`, `details-no-rs.json`, `details-netflix-ads-variant.json`, `providers-rs-movie.json`, `providers-rs-tv.json`.
- **ERR-01:** svaki `AppError` ima tačno jednu rečenicu u `strings.xml`, istu kao u `EXPERIENCE.md`; JVM test prolazi kroz sve vrednosti `AppError` i proverava da mapiranje postoji (nijedan `else` sa tehničkim tekstom).
- **Compose UI na emulatoru (lažni portovi):**
  - UI-F01…F06 (fokus, 0.3/2.2/4.2/1.4): početni fokus po ekranu (Speak, prvo dugme, Monthly Claude limit, Open {Service}); nema prelaska preko ivice; Back jedan korak; Back na E1 iz rezultata → Speak; pamćenje fokusa posle Back sa E2; D-pad se šalje kroz `performKeyInput`.
  - UI-S01…S12 (Search, 2.2/2.5): prazan ekran sa uputom; mreža do 18 kartica, 6 u redu; kartica bez postera; „Searching for "…"…“ i skelet 6; „Finding suggestions…“ i skelet 5, posle 4 s „Almost there.“; Suggestions 3–6 sa razlogom samo ispod fokusirane; „Search as title“ strelicom gore; četiri rečenice trake po uzroku (UI-S07…S10); „No titles match "…". Suggestions aren't working, so try saying a title.“; „No suggestions for that. Try saying it another way.“ (UI-S12); traka nije fokusabilna i nestaje sa sledećim upitom.
  - UI-T01…T07 (Title, 4.2): pet stanja odeljka „gde se gleda“ tačnim tekstom; redosled Netflix → Max → Disney+; „Also on“ i „Rent/Buy“ nefokusabilni; **nijedno fokusabilno dugme koje ne radi** (prolazak D-padom kroz sve fokusabilne elemente u svakom stanju); TMDB i JustWatch navod.
  - UI-E01…E04 (Settings, 1.4): niz Off, $1…$20, $25…$50 strelicama; čuvanje odmah; „$1.20 of $5.00“; „Limit reached. Suggestions are paused until {1st of next month}.“; „Check again“ poziva ponovnu proveru.
  - UI-V01…V05 (Listening, 3.1, lažni `SpeechPort`): četiri stanja tačnim tekstom i fokusom, plus Back bez slanja.
  - UI-K01…K03 (Keys, 1.2): vidi §4.6.

### 4.6 Ključ se nikad ne loguje i nikad ceo ne prikazuje

**Konvencija za lažne ključeve (važi za sve testove i fixture-e):** `test-anthropic-key-NOTREAL-0000WXYZ` i `test-tmdb-token-NOTREAL-0000ABCD`. Ne počinju sa `sk-ant-` ni `eyJ`, pa ih `tools/check-secrets.py` ne prijavljuje, a jedinstveni su, pa ih test lako traži u izlazu.

| ID | Scenario | Nivo | Prioritet | Rizik |
|---|---|---|---|---|
| KEY-01 | `tools/check-secrets.py` na radnom stablu i `git log -p` ne nalazi `sk-ant-` ni `eyJ`; ugrađen pogodak u privremenom fajlu vraća grešku (test same skripte) | S | P0 | R01 |
| KEY-02 | Gotov release APK (raspakovan) ne sadrži `sk-ant-`, `eyJ`, `NOTREAL` ni `BuildConfig` polje sa ključem | S | P0 | R01 |
| KEY-03 | MockWebServer: ključ je samo u `x-api-key` / `Authorization` zaglavlju, nikad u URL-u ni telu | A | P0 | R01 |
| KEY-04 | Za svaki `AppError` i svaki izuzetak iz adaptera: `toString()` i `message` ne sadrže lažni ključ ni njegov deo duži od 4 znaka | A | P0 | R01 |
| KEY-05 | Nijedan OkHttp interceptor ne loguje zaglavlja ni telo (test proverava listu interceptora deljenog klijenta) | A | P1 | R01 |
| KEY-06 | `KeyStorePort`: čuvanje, čitanje posle novog objekta adaptera, brisanje; neuspelo dešifrovanje → `Missing` | I | P0 | R01 |
| KEY-07 | UI-K01: ekran Keys i Diagnostics sa lažnim ključem: nijedan čvor u Compose stablu ne sadrži više od poslednja 4 znaka („…WXYZ“ da, „0000WXYZ“ ne) | C | P0 | R01 |
| KEY-08 | UI-K02: polje prima tekst duži od 200 znakova; UI-K03: „Remove“ → „Missing“ | C | P1 | — |
| KEY-09 | Na TV-u posle sesije: `adb logcat -d` ne sadrži `sk-ant`, `eyJ`, `x-api-key` ni `Authorization` (S1 u `tv-provere.md`) | TV | P0 | R01 |

### 4.7 Release build (R13, R15)

- **REL-01** posle svake instalacije na TV: aplikacija se otvara, pretraga po naslovu vraća rezultat (dokaz da R8 nije pokvario TMDB JSON).
- **REL-02** opisni upit vraća predloge (dokaz za Claude JSON i šemu).
- **REL-03** ekran Title za Netflix naslov pokazuje dugme (dokaz za Wikidata JSON i katalog).
- **REL-04** `adb install -r` sa većim `versionCode`: ključevi i „Used this month“ ostaju isti.
Ovo su koraci R1–R4 u `tv-provere.md`; traju oko pet minuta.

## 5. Plan po epiku i priči

„Test prvo“ znači: Amelia piše test (crven) pre koda. Za logiku bez UI-ja to je pravilo; za ekrane prvo ekran, pa UI test, jer se raspored menja dok se gradi.

| Priča | Automatski testovi (nivo) | Test prvo? | TV provera | Gate za prihvatanje (pored opšteg, §7) |
|---|---|---|---|---|
| 0.1 Build | — (gradi se okvir); jedan prazan JVM test da `testDebugUnitTest` stvarno radi | — | — | `buildEnvironment`, `assembleDebug`, `testDebugUnitTest` prolaze; verzije samo u `libs.versions.toml`; wrapper sa `distributionSha256Sum`; ako Kotlin/AGP ne rade zajedno, zapis u dnevniku, verzije nepromenjene |
| 0.2 Release na TV [TV] | KEY-01 (skripta + njen test), KEY-02, MAN-03 | da (skripta) | T1, R1, R4 | APK se otvara na TV-u; `check-secrets.py` prazan; spojeni manifest po AD-14; T1 upisan |
| 0.3 Tema i fokus | `AppViewModel` stek (U); UI-F01…F03 na probnom ekranu (C); tipografija iz teme ≥ 14 sp (U nad tokenima) | stek: da | — | UI testovi zeleni na emulatoru; svi tekstovi iz `strings.xml`; svaki fokusabilni element ima `contentDescription` |
| 0.4 Diagnostics + usluge [TV] | MAN-01, MAN-02, MAN-03; `InstalledAppsPort` prazan skup na emulatoru (I) | MAN-01: da | T2 | T2 upisan; paketi = katalog ili `neslaganje` Winstonu |
| 0.5 Probno pokretanje [TV] | LN-01, LN-02 (I) | da | T3, T4, T5 | nijedan red ne ruši aplikaciju; ishodi upisani |
| 0.6 Probno slušanje [TV] | lažni `SpeechPort` postoji; redosled pokušaja AD-9 kao U test nad lažnim prepoznavačem ako je izdvojen | — | T6, T7 | T6 zapisan jednom od tri vrednosti iz priče 0.7 |
| 0.7 Sesija za TV-om [TV] | — | — | T1–T7 | `tv-provere.md` popunjen sa datumom i imenom; ako T6 ne radi, Johnovo `pitanje` Aleksandru pre Epika 3 |
| 0.8 Lepljenje [TV] | — | — | T8 | dužina 100 prikazana za telefon ili adb; put upisan |
| 1.1 KeyStore | KEY-04 (deo za adapter ključeva), KEY-06 (I) | da | — | KEY-06 zelen na emulatoru; KEY-01 prazan |
| 1.2 Keys [TV] | KEY-07, KEY-08 (C) | ne | K1 | Aleksandar uneo oba ključa putem iz T8; nijedan prikaz duži od 4 znaka |
| 1.3 SpendGuard | SG-01…SG-16 (U), SG-15 (I) | **da, obavezno** | — | svi SG P0 zeleni; SG-13, SG-14, SG-16 i deo SG-09 po odlukama W1, W5, W4 i W2 (do odluke označeni `@Ignore` sa razlogom i brojem poruke, ne obrisani) |
| 1.4 Settings | UI-E01…E04, UI-F (C); ERR-01 deo za ključeve | ne | — | početni fokus na limitu; tačni tekstovi; „Check again“ radi |
| 2.1 TMDB + greške | TM-01, TM-02, TM-05 (A), ERR-01 (U), KEY-03, KEY-04, KEY-05 (A) | **da** | — | tabela grešaka pokrivena red po red |
| 2.2 Search + živa pretraga | QR-12 (U nad `SearchViewModel`); UI-S01…S04, UI-F04…F06 (C) | QR-12: da | — | QR-12 zelen (nula Claude poziva dok kuca); stanje preživi Home (C ili ručno na emulatoru) |
| 2.3 Claude klijent | CL-01…CL-16 (A) | **da** | — | CL P0 zeleni za oba modela; `anthropic-version` sa izvorom u priči |
| 2.4 QueryRouter | QR-01…QR-11, QR-13 (U) | **da** | — | QR P0 zeleni; nijedan test ne koristi stvarno vreme (`delay` samo virtuelni) |
| 2.5 Predlozi i poruke [TV za T10] | UI-S05…S12 (C) | ne | T10, R2 | sve četiri rečenice trake po uzroku; T10 izmeren za oba modela i upisan |
| 3.1 Listening [TV] | UI-V01…V05 (C) | ne | V1 | četiri stanja zelena; stvarni srpski govor proveren |
| 3.2 Glas do rezultata [TV] | QR-13 (U); Back tokom obrade (C) | ne | V2, SM-1 (do ekrana Search) | tri rečenice sa prepoznatim tekstom upisane |
| 4.1 Detalji i RS [TV za T9] | TM-03, TM-04 (A), AV-01…AV-06 (U) | **da** | T9 | katalog ažuriran vrednostima iz T9 pre priče 4.2 |
| 4.2 Title | UI-T01…T07 (C), LP-05 deo za osvežavanje dugmadi | ne | REL-03 | nijedno fokusabilno dugme koje ne radi, u svih pet stanja |
| 4.3 LaunchPlanner + Wikidata | LP-01…LP-07 (U), WD-01…WD-04 (A) | **da** | — | LP P0 zeleni |
| 4.4 Pokretanje [TV] | LN-03, LN-04 (C) | ne | L1 | sve tri usluge otvorene sa TV-a; nijedno dugme ne završi greškom |
| 4.5 Uzorak i SM-1 [TV] | — | — | L2, SM-1, SM-1b, B1, S1 | `titleLinkVerified` za Netflix = `true` samo ako je 5/5 otvorilo naslov; odstupanja Johnu |

## 6. NFR: šta je dokaz

| NFR | Prag | Dokaz | Status praga |
|---|---|---|---|
| NFR-1 daljinski, 3 m | ponašanje iz `EXPERIENCE.md`; ≥ 14 sp | UI-F, UI-S/T/E/V na emulatoru; prolaz daljinskim na TV-u (S2 u `tv-provere.md`) | definisan |
| NFR-2 brzina | „oko 3 s“ TMDB, „oko 8 s“ predlozi; orijentaciono (PRD §9) | T10: 5 upita po modelu, štoperica, medijana | **predlog** tumačenja (medijana ≤ 3,0 s i ≤ 8,0 s) poslat Johnu (J4); do potvrde odstupanje ide Johnu, ne blokira |
| NFR-3 otpornost | nema rušenja, poruka iz tabele | CL-12, TM-02, UI-S greške; na TV-u isključen Wi-Fi (S3) | definisan |
| NFR-4 trošak | nijedan poziv preko limita | SG-01…SG-16, CL-13, QR-06, QR-12 | definisan; W1–W5 otvoreni |
| NFR-5 TMDB uslovi | logo i rečenica, JustWatch navod | UI-E (About), UI-T (navod) | definisan |
| NFR-6 instalacija | radi na verziji TV-a | T1, R1–R4 | definisan |
| NFR-7 engleski | svi tekstovi iz `strings.xml` | ERR-01, UI testovi traže tačan engleski tekst | definisan |
| Bezbednost (AD-14) | dozvole, adrese, ključ | MAN-03, MAN-04, KEY-01…KEY-09 | definisan |

Konačnu ocenu NFR-a (prošlo / nije) daje faza 7 (provera posle razvoja) iz ovih dokaza, ne ovaj plan.

## 7. Gate-ovi kvaliteta

### 7.1 Opšti gate za svaku priču (pre nego što je Boby prihvati)
1. `gradlew.bat testDebugUnitTest` zelen, **bez izuzetka**. Za jednog korisnika nema smisla „95% prolazi“: svaki crveni P0 ili P1 test blokira.
2. Ako priča ima ekran: `gradlew.bat connectedDebugAndroidTest` zelen na emulatoru iz §1.1.
3. **Nestabilan test je kvar, ne slučajnost.** Test koji jednom padne pa prođe se ne ponavlja dok ne prođe: popravlja se ili se označava `@Ignore` sa razlogom i brojem poruke u dnevniku, i Boby to vidi. Nijedan test ne koristi stvarno spavanje (`Thread.sleep`, stvaran `delay`); vreme je virtuelno (`runTest`) ili `Clock`.
4. `python tools/check-secrets.py` prazan (od priče 0.2).
5. Testovi navedeni u §5 za tu priču postoje i nose ID iz ovog plana u imenu ili komentaru (npr. `SG04_twoConcurrentReservesNeverExceedLimit`), da se pokrivenost može pratiti.
6. Code review (Recenzent) je prošao.
7. Nijedan test ne zove pravi TMDB, Anthropic ni Wikidata. Pravi pozivi postoje samo na TV-u.

### 7.2 Gate za priču označenu [TV] (pre nego što je Aleksandar prihvati)
1. Opšti gate je prošao.
2. Release build instaliran sa većim `versionCode`; R1–R4 iz `tv-provere.md` prošli.
3. Provera iz kolone „TV provera“ (§5) upisana u `tv-provere.md` sa rezultatom, datumom i imenom; Aleksandar je video ishod.
4. Ishod „nije prošlo“ ide u dnevnik vlasniku (Winston za katalog i pokretanje, John za obim i glas) pre sledeće priče koja od njega zavisi.

### 7.3 Gate za kraj v1 (posle 4.5)
- Svi P0 scenariji iz §4 imaju zelen test ili zapisanu TV proveru.
- Svi rizici sa skorom ≥ 6 imaju ublaženje koje je prošlo, ili Aleksandarovu odluku u dnevniku da ga prihvata (npr. R11 glas).
- S1 (logcat bez ključa) prošao; KEY-02 na poslednjem APK-u prošao.
- SM-1, SM-1b, SM-2 i slepi test (B1) upisani; odstupanja kod Johna.
- Procenat pokrivenosti koda nije gate: alat za to nije na listi, a za ovu veličinu aplikacije spisak scenarija iz §4 je bolja mera od broja.

## 8. Redosled izvođenja

- **Svaki commit (Amelia, lokalno):** `testDebugUnitTest` (cilj: ispod jednog minuta za ceo JVM skup).
- **Svaka priča sa ekranom:** `connectedDebugAndroidTest` na emulatoru.
- **Svaka instalacija na TV:** R1–R4 (pet minuta).
- **Sesije za TV-om:** 0.7 (T1–T7, oko 1,5–2 h), 0.8 i 1.2 (T8, K1, oko 30 min), 2.5 i 4.1 (T10, T9, oko 45 min), 3.x (V1, V2, oko 30 min), 4.4 i 4.5 (L1, L2, SM-1, B1, S1, oko 2 h). Ukupno Aleksandrovog vremena oko 5–6 sati, raspoređeno.
- Nema CI-ja (kičma, Odloženo): sve se pokreće na laptopu.

## 9. Procena rada (rasponi)

| Šta | Procena |
|---|---|
| P0 testovi (SpendGuard, Claude, QueryRouter P0, ključ, manifest, pokretanje) | ~20–30 h Amelije |
| P1 testovi (adapteri, ostatak QueryRouter-a, Wikidata, UI fokus) | ~15–25 h |
| P2/P3 (ostala UI stanja) | ~6–12 h |
| Fixture-i (tmdb, claude, wikidata) | ~3–5 h |
| TV sesije (Murat + Boby, Aleksandar prisutan) | ~6–9 h |
| **Ukupno** | **~50–80 h**, raspoređeno kroz priče, ne kao posebna faza |

## 10. Pretpostavke

- Emulator iz §1.1 instalira Boby posle pregleda; do tada nivoi C i I čekaju, a U/A/S rade.
- TMDB i Anthropic ključ unosi samo Aleksandar, samo na TV-u. Emulator nema prave ključeve, pa REL-02 i REL-03 postoje samo na TV-u.
- Rezultati FR-3 „razlog se odnosi na upit“ i kvalitet razumevanja srpskog su subjektivni; meri ih slepi test na 20 upita (B1), sud je Aleksandrov.
- Uzorak za SM-2 bira se na TV-u među naslovima za koje ekran Title nudi „Watch on Netflix“ (dostupni u RS i sa Netflix ID-jem u Wikidata).

## 11. Neslaganja i otvorena pitanja (upisano u dnevnik)

**Winstonu (arhitektura) — #069:**
- W1 Prekinut ili istekao poziv bez `usage`: `release()` ili knjiženje cele rezervacije? Predlog: knjižiti celu rezervaciju (konzervativno), jer ne znamo da li Anthropic naplaćuje prekinut zahtev.
- W2 Prelaz meseca između `reserve()` i `settle()`: predlog da trošak ide u mesec u kome je rađen `reserve()`, uz test SG-09.
- W3 `model` u odgovoru koji nije u tabeli cena: predlog da se koristi najskuplja cena iz tabele.
- W4 Zaokruživanje na cele µUSD: predlog naviše, po pozivu.
- W5 Granica dužine upita, da ulaz ostane u 2.000 tokena rezervacije.
- W6 `LaunchOutcome` nema ishod za uslugu koja je nestala, a UX ima poruku „{Service} wasn't found on this TV.“.
- W7 Isti `applicationId` za debug i release: predlog `applicationIdSuffix ".debug"`; i konvencija „Testovi“ treba da kaže da Compose UI testovi rade na emulatoru.

**Johnu (priče) — #070:**
- J1 Priča 1.3 kaže fiksno „+ 0,05 USD“, a AD-4 rezervaciju po modelu (Haiku 0,001224, Opus 0,04896 USD); test prati kičmu, tekst priče treba ispraviti.
- J2 Priča 0.2: dodati konvenciju lažnih ključeva (§4.6) i proveru gotovog APK-a (KEY-02), inače skripta ili pada na fixture-ima ili ne vidi APK.
- J3 Priča 2.3: šta „Check“ za Claude prikazuje kad je limit Off ili dostignut (poziv ne sme da ode); predlog: stanje ostaje „Saved“, uz rečenicu o limitu, a ne „Not working“.
- J4 Priča 2.5 / NFR-2: brojčani prag za T10 (predlog: medijana od 5 merenja ≤ 3,0 s i ≤ 8,0 s); i predlog da Diagnostics prikazuje vreme poslednjeg upita, da merenje ne zavisi od štoperice.


## 12. Izmena 2: obim posle pilota 0.8 (Murat, 2026-12-17)

Od #187 do #233 rađeno je u prototip modu, bez mojih gate-ova i bez Recenzenta (#188). Pilot radi na TV-u (#233), ali to nije isto što i „prošlo gate“. Ovaj odeljak usklađuje plan sa PRD izmenom 2 i daje tri stvari koje pilot pokazuje da fale: smoke listu za TV, pravilo za posmatranje uređaja i plan gate-ova za otplatu duga (Epik 5).

### 12.0 Šta se u §1–§11 menja

| Gde | Bilo | Sada | Razlog |
|---|---|---|---|
| R11, R18, UI-V01…V05, V1, V2, T6, T7, QR-13 | glas | **odloženo**, ne gate | #228, Epik 3 odložen |
| MAN-03 | dozvole `INTERNET` + `RECORD_AUDIO` | tačno `INTERNET` + interna androidx; **`RECORD_AUDIO` sada obara proveru** | glas izbačen (0.8) |
| MAN-04 | četiri hosta iz AD-14 | četiri hosta + `VIEW` adrese (`www.netflix.com`, `play.max.com`) + `github.com` samo u User-Agent-u + lokalni QR server samo u `PhoneInputServer` | #208, #220, #230 |
| LP-02 | Max i Disney+ uvek `Home` | Max `TitleLink` kad Wikidata ima `P8298`, inače Max pretraga; Disney+ `Home` | 4.7, #223 |
| LP-03 | rok Wikidata 2 s | 5 s pri crtanju E2, ponovni pokušaj do 8 s na pritisak | #208 |
| WD-01 | „opšti User-Agent“ | User-Agent po pravilu Wikimedije (`TVFinder/<v> (https://github.com/agoga-app/tv-finder) okhttp/…`) + `Api-User-Agent`; 403 se ne kešira kao „nema ID“ | #218, #219 |
| §4.1 rezervacija | 2.000 ulaznih (1.224 / 48.960 µUSD) | 3.000 ulaznih po AD-4: **1.324 µUSD Haiku, 52.960 µUSD Opus** | priča 1.3, Boby #193 |
| R13 (R8 u release-u) | rizik | rizik se **ostvario** u drugom obliku: release na uređaju se ponašao drugačije od JVM testa (Wikidata 403 samo sa TV-a) | #215, #218 |
| R17 (lepljenje sa telefona) | rizik | ostvaren: Google TV app nije u srpskom App Store-u, Philips tastatura blokirana; ključevi preko adb-a | #225, #226 |
| Nivo C (Compose UI na emulatoru) | traži se za svaku priču sa ekranom | **ne postoji nijedan** Compose UI test; odluka o `ui-test-junit4` je Bobyjeva (M3, priča 5.2) | pregled 0.3, #188 |
| `FR-6` „Not available in Serbia“ | fiksno RS | region iz `RegionPort`-a | FR-17 |

**Novi rizici:**

| ID | Kat. | Rizik | P | I | Skor | Ublaženje | Vlasnik |
|---|---|---|---|---|---|---|---|
| R22 | SEC | QR server prima nešto drugo osim upita, ostane otvoren, sluša van LAN-a ili token procuri u log (FR-16, #229) | 2 | 3 | **6** | PH-01…PH-08; bezbednosni pregled 5.1(f) | Amelia / Boby |
| R23 | TECH | Spoljni servis radi sa laptopa, a ne sa uređaja (UA, TLS, rokovi) — testovi sa fixture-ima to ne vide (#218) | 3 | 3 | **9** | TV smoke §12.1 posle **svake** instalacije; samoprovera 5.5; WD-05 | Murat / Boby |
| R24 | SEC | Privremeno dijagnostičko logovanje ostane u izdanju ili upiše ključ/token (TVF-PLAN 0.5–0.7) | 2 | 3 | **6** | pravilo §12.2, statički test 5.7, S1 | Amelia |
| R25 | BUS | Pogrešan region (zona bez regiona, VPN) sakrije sve rezultate | 2 | 2 | 4 | RG-01…RG-04; „Show all results“ uvek dostupan | Amelia |
| R26 | SEC | Javni repo: ključ, lični podatak, snimak TV-a ili tuđa slika u istoriji (#186, #238) | 2 | 3 | **6** | KEY-01/02 pre svakog push-a, GitHub push protection, pregled priloga u 5.1 | Boby |
| R27 | TECH | OK tokom splasha aktivira nešto na prvom ekranu (0.1b R1 nikad proveren na TV-u) | 2 | 2 | 4 | SP-01, TV smoke korak 1, priča 5.4 | Murat |

**Novi scenariji (nivo i prioritet kao u §4):**

| ID | Scenario | Nivo | Prioritet | Postoji test u 0.8? |
|---|---|---|---|---|
| PH-01 | Token 128-bit, putanja `/t/<32 heksa>`, poređenje u konstantnom vremenu; pogrešan token → 404 | U | P0 | da (`PhoneInputServerTest`) |
| PH-02 | > 300 znakova ili telo > 4096 B → 413; prazan upit → 400 i token važi; sve ostalo → 404 | U | P0 | da |
| PH-03 | Posle prvog uspešnog POST-a token ističe, server staje | U | P0 | da |
| PH-04 | Istek 120 s (lažni sat), Close i Back gase server | U | P0 | da |
| PH-05 | Bind samo na privatnu LAN IPv4, javne adrese odbijene; `ServerSocket` samo u `PhoneInputServer` | S | P0 | da (`ServiceCatalogTest`) |
| PH-06 | Stranica bez skripti i spoljnih resursa, CSP `default-src 'none'`, `no-store`, `no-referrer` | U | P1 | delimično — proveriti u 5.2 |
| PH-07 | Log nikad ne sadrži telo zahteva ni token (test hvata izlaz `log` lambda) | U | P0 | **ne** — 5.2 |
| PH-08 | QR enkoder bit po bit prema referentnom (v1/v4/v9, 8 maski) | U | P1 | da (`QrCodeTest`) |
| RG-01 | Europe/Belgrade → RS; zona bez regiona → `Locale.country`; ništa → RS | U | P1 | da (`region_timeZoneFirst_thenLocale_thenRs`) |
| RG-02 | Filter: samo flatrate/free/ads u regionu; rent/buy sakriven; Claude predlozi prolaze isti filter | U | P0 | da (`ResultsFeedbackTest`, deo) |
| RG-03 | Sve sakriveno → „Nothing from … is streaming in …“ + „Show all results“; deo sakriven → broj | U/C | P1 | VM deo da, ekran ne |
| RG-04 | „Show all results“ vraća sve, bez novog TMDB poziva | U | P2 | proveriti u 5.2 |
| MX-01 | Wikidata `P8298` `show/<uuid>` → `https://play.max.com/show/<uuid>`, paket `com.wbd.stream` | U | P0 | da (`TitleLinkFixturesTest`) |
| MX-02 | Bez `P8298` → `https://play.max.com/search?q=<naziv>`; međukorak „opens on its search screen“ | U | P1 | da (Dune) |
| WD-05 | User-Agent i `Api-User-Agent` po pravilu Wikimedije; 403 pa 200 → ID nađen (greška se ne kešira) | A | P0 | da (`userAgentFollowsWikimediaPolicy`, `forbiddenIsNeverCachedAsNoId`) |
| WD-06 | Pritisak dugmeta kad je plan `Home` a usluga ume link → jedan ponovni pokušaj (≤ 8 s) pre E3 | U | P1 | proveriti u 5.2 |
| SP-01 | OK tokom splasha preskače i ne stiže do prvog ekrana (pritisak, otpuštanje, ponavljanja); D-pad se guta; Back prolazi | U + TV | P0 | U da (`SplashTimingTest`, `SplashLoopTest`); **TV ne** |
| SP-02 | Zvuk: vrh −12 dBFS, počeci iz `SplashTiming`, 4000 ms, utišavanje 80 ms na OK | U | P2 | da (`SplashSoundTest`) |
| KEY-10 | Provera oblika ključa pre čuvanja (`eyJ` i > 100 za TMDB, `sk-ant-` za Anthropic) bez da prefiksi budu jedan string u kodu | U + S | P1 | da (`keyShape_rejectsTruncatedOrCapitalizedKeys`; `check-secrets --apk` čist) |

### 12.1 TV smoke lista (posle svake instalacije na TV, ~10 min)

Ovo zamenjuje R1–R4 iz §4.7 kao minimum posle svake instalacije, jer pilot je pokazao da baš ono što zavisi od uređaja i mreže (Wikidata, pokretanje usluga, QR) testovi ne vide. Izvodi Boby ili Murat uz Aleksandra; rezultat (PROŠLO / NIJE / DELIMIČNO, verzija, datum, ko) ide u `tv-provere.md` pod „Smoke“ i u dnevnik. Release build, potpis Aleksandrov, `adb install -r` sa većim `versionCode`.

| # | Korak | Očekivano | Pokriva |
|---|---|---|---|
| 1 | **Hladni start** (`adb shell am force-stop rs.agoga.tvfinder`, pa otvaranje sa launchera): gledati ceo splash, pa ponoviti i tokom splasha pritisnuti **OK** 2–3 puta i D-pad dole | animacija 4 s bez belog/sivog kadra; **zvuk** se čuje (udar na AGOGA); OK preskače i utišava; posle preskoka fokus na prvom elementu, **ništa aktivirano** (ni Open Keys ni Type on phone); samo D-pad ne skraćuje splash | FR-18, SP-01, R27, 0.1b R1 |
| 2 | **Pretraga** tastaturom: „Friends“ | rezultati za ~3 s, plakati, kartica kaže gde se gleda | FR-1, REL-01 |
| 3 | **Filter regiona**: upit sa naslovom koji se u RS ne strimuje (npr. samo rent/buy), pa „Show all results“ | sakriveni broj ili „Nothing from … is streaming in Serbia.“; „Show all results“ ih vraća; Settings: „RS (from TV time zone)“ | FR-17, RG-02/03 |
| 4 | **Claude preporuke**: „something like Dark but shorter“ | red „Recommended by Claude“ sa razlogom ispod fokusirane kartice; ništa van regiona | FR-3, REL-02 |
| 5 | **Type on phone**: QR skenirati iPhone kamerom, izdiktirati upit na srpskom | stranica se otvori, upit stiže na TV, pretraga krene, QR se zatvori; drugi pokušaj sa istom adresom → ne radi (token istekao) | FR-16, PH-03 |
| 6 | **Netflix naslov**: Friends → „Watch on Netflix“ | Netflix se otvara **na seriji** (posle izbora profila); ne početni ekran | FR-9, REL-03, R23 |
| 7 | **Max naslov**: Friends → „Watch on Max“; **Max pretraga**: Dune → Max | Friends otvoren u Maxu; Dune: međukorak „Max opens on its search screen“, pa Max pretraga | FR-9, MX-01/02 |
| 8 | **Disney+ početni ekran**: naslov na Disney+ → Open Disney+ | međukorak sa nazivom, pa početni ekran Disney+; Back vraća na Title | FR-9, LN-03 |
| 9 | **Settings limit**: levo/desno na limitu, izaći i ući | vrednost sačuvana odmah; „Used this month“ ima smisla; Off zaustavlja preporuke (korak 4 daje traku „Suggestions are off…“) | FR-14, UI-E01 |
| 10 | **Keys validacija**: u polje TMDB uneti skraćen token (npr. `abc`), Save | „Key looks incomplete. Paste it again.“, sačuvani ključ ostaje; ekran nikad ne pokazuje više od poslednja 4 znaka | FR-11, KEY-07, KEY-10 |
| 11 | **Ključevi preživeli instalaciju** | pretraga radi bez ponovnog unosa; „Used this month“ isti | REL-04 |
| 12 | **Logcat posle sesije**: `adb logcat -d` | nema `sk-ant`, `eyJ`, `x-api-key`, `Authorization`, QR tokena (32 heksa posle `/t/`) | S1, KEY-09, R24 |

Kad korak 6 ili 7 ne otvori naslov: **ne** pretpostavljati uzrok sa laptopa; uključiti dijagnostiku po §12.2 i gledati uređaj (pouka #218). Kad je deo liste nemoguć (npr. Aleksandar nije kod TV-a), instalacija nije „proverena“ i to piše u dnevniku.

### 12.2 Pravilo za posmatranje uređaja (dijagnostičko logovanje)

Pilot je pokazao da je jedini način da se vidi šta TV radi bio privremeni log (TVF-PLAN, 0.5–0.7, #216), i da je bio neophodan: bez njega Wikidata 403 ne bi bio nađen (#218). Pravilo da to ostane bezbedno u javnoj aplikaciji:

1. **Samo iza debug zastavice.** Dijagnostički log ide kroz jedno mesto (npr. `DiagLog`) koje ništa ne radi dok zastavica nije uključena. U release buildu je podrazumevano isključena; uključuje se samo za jednu sesiju, uz Bobyjevo DA u dnevniku, i isključuje posle nje.
2. **Označeno.** Jedan tag po temi (`TVF-PLAN`, `TVF-NET`…), da se `logcat` filtrira i da statički test nađe svaki poziv.
3. **Nikad ključ.** Ni ključ, ni njegov deo duži od 4 znaka, ni zaglavlja (`Authorization`, `x-api-key`), ni URL sa upitom koji nosi tajnu, ni telo zahteva ka Anthropicu, ni QR token, ni tekst upita sa telefona. Dozvoljeno: korak, HTTP kod, klasa izuzetka, ID naslova (TMDB, Q-broj), trajanje, do 200 znakova tela **odgovora** javnog servisa (Wikidata, TMDB greška).
4. **Privremeno.** Svaka dijagnostika ima vlasnika i rok („do sledećeg izdanja“); uklanja se ili ostaje iza zastavice, nikad kao stalan `Log.i` u release-u.
5. **Operativni log** (upozorenja o kvaru bez ikakvih korisničkih podataka, npr. „AudioTrack nije primio ceo talas“) sme da ostane bez zastavice. Merenja i tragovi toka (npr. „talas: N ms“, port QR servera) idu iza zastavice — nalaz za 5.7.
6. **Dokaz:** statički test (priča 5.7) obara build ako dijagnostički tag postoji van `DiagLog`-a; korak 12 smoke liste (S1) posle svake sesije sa uključenom zastavicom.

### 12.3 Plan pregleda i gate-ova za dug iz prototipa (Epik 5)

Redosled: Epik 6 (premium, pun ciklus sa pregledom i gate-om po §7) ide prvi (#239); dug se otplaćuje odmah posle, a 5.1 i 5.2 mogu paralelno sa Epikom 6 jer ne menjaju kod.

| Korak | Ko | Ulaz | Izlaz | Prolazi kad |
|---|---|---|---|---|
| G1 — pregled koda (5.1) | Recenzent; Boby za deo (f) | razlika od `f2a4cde` (pregled 0.3) do pilota 0.8, po oblastima a–g | `docs/06-pregled/review-pilot-0.8.md` | presuda upisana; svaki M ima vlasnika |
| G2 — sledljivost (5.2) | Murat | 176 JVM testova (0.9-pilot), §4 i §12.0 | tabela „scenario → test / TV / nema“ u `docs/05-test/trace-5.2.md` (urađeno 2026-12-17: 24/55 P0 pokriveno, 19 delimično, 5 nema, 5 čeka DA #244, 2 samo TV) | svi P0 imaju zelen test ili TV dokaz; rupe imaju priču |
| G3 — testovi koji fale (5.2) | Amelia, test prvo | rupe iz G2: `trace-5.2.md` §3 (P0 bez testa: CL-08, CL-13, QR-07, LP-05, KEY-04) i §4 (testovi sa stvarnim vremenom) | novi testovi sa ID-jem u imenu | zeleni, bez stvarnog vremena i pravih servisa |
| G4 — ispravke 0.3 (5.3) | Amelia | M1–M3, N1–N4 | ispravka sa testom ili „više ne važi, zato…“ | Recenzent potvrdi |
| G5 — splash R1 na TV-u (5.4) | Murat + Boby uz Aleksandra | release posle Epika 6 | `tv-provere.md` R1/N1 | zatvara gate 0.1b |
| G6 — samoprovera + pravilo logovanja (5.5, 5.7) | Winston (oblik), Amelia | §12.2 | samoprovera + statički test | smoke korak 12 čist sa uključenom zastavicom |
| G7 — sitan dug (5.6) | vlasnici po stavci | lista u 5.6 | urađeno ili `odluka` | nijedna stavka bez traga |
| G8 — gate „v1 iz pilota“ (5.8) | Murat | G1–G7, Epik 6, smoke §12.1 na poslednjem buildu | `docs/05-test/gate-v1.md` | PASS; ili CONCERNS koje Aleksandar prihvati u dnevniku |

**Pravila do zatvaranja duga:**
- Svaka nova instalacija na TV prolazi §12.1 i opšti gate §7.1 tačke 1, 3, 4, 7 (JVM zeleno, bez nestabilnih testova, `check-secrets`, bez pravih servisa u testovima). Tačka 2 (Compose UI) čeka Bobyjevu odluku iz 5.2; tačka 6 (Recenzent) važi za sav **novi** kod od 18.12.
- „Radi na TV-u“ i „prošlo gate“ se u dnevniku pišu odvojeno. Pilot je prvo, ne drugo.
- `tv-provere.md` je jedino mesto za rezultate sa TV-a; dnevnik je trag, ne zapis rezultata (pilot je sve ostavio samo u dnevniku).
