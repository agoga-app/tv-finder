---
status: final
stepsCompleted: [1, 2, 3, 4]
author: John (PM)
created: 2026-12-17
updated: 2026-12-17 (izmena 2 posle pilota 0.8, John)
inputDocuments:
  - docs/01-prd/prd.md
  - docs/01-prd/addendum.md
  - docs/02-ux/DESIGN.md
  - docs/02-ux/EXPERIENCE.md
  - docs/03-arhitektura/ARCHITECTURE-SPINE.md
  - docs/03-arhitektura/ODLUKE-I-OBRAZLOZENJA.md
  - docs/00-izvor/odluke-aleksandra.md
  - KOMUNIKACIJA.md (#029, #030, #033, #041–#059, #069–#076, #087, #112, #116, #129–#131; izmena 2: #186–#239)
  - docs/02-ux/premium-predlog/PREDLOG.md (izmena 2)
  - docs/06-pregled/review-0.3.md, docs/05-test/gate-0.1b.md (izmena 2, dug)
---

# TV Finder — epici i priče

## Pregled

Ovaj dokument razbija PRD, UX (DESIGN.md + EXPERIENCE.md) i arhitekturu (AD-1 do AD-13) na epike i priče za Ameliju. Redosled je Winstonov predlog iz #049: prvo temelj i provere na TV-u, jer od njih zavise katalog usluga, otvaranje na naslovu i srpski govor.

**Pravila za sve priče**
- Jedna priča = jedna Amelijina sesija. Priča navodi AD-ove koje poštuje; kad se priča i kičma arhitekture razlikuju, važi kičma.
- Tekstovi na ekranu su na engleskom, tačno kako stoje u `EXPERIENCE.md` (AD-12). Priče su na srpskom.
- Svaka priča sa ekranom ima kriterijum „radi samo daljinskim, fokus počinje na …“.
- Nijedna zavisnost van tabele Stack u kičmi; prva priča koja uvodi zavisnost čeka Bobyjevo odobrenje u dnevniku (#023, #051).
- Ključ nikad u kodu, git-u, logu ni testu (FR-11, AD-1). Fixture-i koriste lažne ključeve.
- **[TV]** = priča nije gotova dok se ne proveri na Aleksandrovom Philips TV-u; emulator nije dokaz (TV system image nije instaliran). Rezultat TV provere upisuje se u `docs/05-test/tv-provere.md` (vodi Murat) i u dnevnik.
- Testovi: JVM za `domain/` i mrežne adaptere (MockWebServer); Compose UI testovi sa lažnim portovima i instrumentisani testovi platform adaptera na emulatoru; na TV-u samo debug build uz Bobyjevo DA za tu sesiju, a stvarno ponašanje se proverava kroz Diagnostics u release buildu (konvencija Testovi, #075). Testovi nose ID scenarija iz `docs/05-test/test-plan.md` (#072).

## Izmena 2: stanje posle pilota 0.8 (John, 2026-12-17)

Od #187 do #233 tim je radio u **prototip modu**: vertikalni rezovi do radne aplikacije, bez Recenzenta, bez Muratovih gate-ova i bez ubacivanja grešaka po priči (#188). Pilot 0.8 radi na Aleksandrovom TV-u (#233), a od 18.12. se vraćamo na pun ciklus (#234). Zato svaka priča ispod nosi jednu od oznaka:

- **GOTOVO (pun ciklus)** — urađeno pre #187, sa pregledom i gate-om.
- **GOTOVO U PROTOTIPU (verzija)** — radi u pilotu i viđeno je na TV-u, ali **bez pregleda i gate-a**; ulazi u Epik 5 (dug). Nije „gotovo“ po definiciji iz test plana §7 dok Epik 5 ne prođe.
- **DELIMIČNO** — deo kriterijuma urađen; šta fali piše uz priču i u Epiku 5.
- **NOVO** — priča koje nije bilo u planu; nastala iz odluka pilota.
- **ODLOŽENO** — van v1 po Aleksandrovoj odluci.

### Pregled po pričama

| Priča | Stanje | Verzija | Napomena |
|---|---|---|---|
| 0.1 Build | GOTOVO (pun ciklus) | 0.1 | gate-0.1 |
| 0.1a Logo | GOTOVO (pun ciklus) | 0.1a | gate-0.1a |
| 0.1b Splash 0,5 s | ZAMENJENA pričom 4.6 | 0.1b | gate CONCERNS; TV provera R1 (OK/D-pad tokom splasha) nije urađena → prelazi na splash 4.6, priča 5.4 |
| 0.2 Release na TV | GOTOVO U PROTOTIPU | 0.2a (pun), TV od 0.2-proto | instalacije 0.2–0.8 rade; T1 poznat (#164), ali `tv-provere.md` je prazan → 5.6 |
| 0.3 Tema i fokus | DELIMIČNO | 0.3 | pregled „prihvaćeno uz ispravke“: M1–M3, N1–N4 nisu zatvoreni (5.3); tema se menja u Epiku 6 |
| 0.4 Diagnostics + usluge | DELIMIČNO | 0.2-proto | katalog, `<queries>`, `InstalledAppsPort` rade; ekrana Diagnostics nema → samoprovera 5.5 |
| 0.5 Probno pokretanje | DELIMIČNO | 0.2-proto | `LauncherPort` radi, pokretanje viđeno na TV-u iz same aplikacije; redova u Diagnostics nema (5.5) |
| 0.6 Probno slušanje | ODLOŽENO | — | uz Epik 3 (#228) |
| 0.7 Sesija T1–T7 | DELIMIČNO | — | T1–T5 odgovoreni u dnevniku (#164, #201, #204, #223), T6/T7 bespredmetni (nema mikrofona); upis u `tv-provere.md` → 5.6 |
| 0.8 Lepljenje sa telefona | GOTOVO (zatvoreno nalazom) | — | Google TV aplikacija nije u srpskom App Store-u, Philips tastatura blokirana (#225, #226); ključevi idu preko adb-a (#199); upit ide preko 2.7 |
| 1.1 KeyStore | GOTOVO U PROTOTIPU | 0.2-proto | instrumentisani KEY-06 ne postoji (5.2) |
| 1.2 Keys | DELIMIČNO | 0.2-proto, provera oblika 0.3 | nema dugmeta „Remove“; tekst uputstva pominje Google TV aplikaciju (5.6) |
| 1.3 SpendGuard | GOTOVO U PROTOTIPU | 0.2-proto | 14 JVM testova; mapiranje na SG-ID-jeve u 5.2 |
| 1.4 Settings | DELIMIČNO | 0.2-proto; region i model 0.3 | nema „Check again“, „Apps on this TV“, reda Diagnostics; dugmad umesto liste (#194) → 5.6 i 6.4 |
| 2.1 TMDB + greške | GOTOVO U PROTOTIPU | 0.2-proto | dugme „Check“ za ključ ne postoji (5.6) |
| 2.2 Search | GOTOVO U PROTOTIPU, izmenjena | 0.2–0.3, 0.8 | Speak uklonjen (0.8), fiksno zaglavlje (0.3); `SavedStateHandle` nije urađen (N2, 5.3); Back tokom čekanja ne prekida upit (#194, 5.6) |
| 2.3 Claude klijent | GOTOVO U PROTOTIPU | 0.2-proto | prompt i dalje pretpostavlja Srbiju (#208, 5.6) |
| 2.4 QueryRouter | GOTOVO U PROTOTIPU | 0.2-proto, filter 0.3 | |
| 2.5 Predlozi i poruke | DELIMIČNO | 0.2-proto | T10 nije meren, prikaz vremena u Diagnostics ne postoji; jedna poruka još kaže „try saying a title“ (5.6) |
| **2.6 Region i filter** | **NOVO**, GOTOVO U PROTOTIPU | 0.3-proto | FR-17 (#202, #203, #208) |
| **2.7 Type on phone** | **NOVO**, GOTOVO U PROTOTIPU | 0.8-pilot | FR-16 (#227–#232); bezbednosni pregled QR servera u 5.1 |
| **2.8 Slično i dostupno** | **NOVO**, URAĐENO (čeka pregled i TV) | 0.13-pilot | Aleksandar #286, Boby #287; grana `dev/2.8-similar` |
| 3.1, 3.2 Glas | ODLOŽENO | — | #228 |
| 4.1 Detalji i dostupnost | GOTOVO U PROTOTIPU | 0.2–0.3 | region umesto RS; T9 (provider ID-jevi) nije upisan (5.6) |
| 4.2 Title | GOTOVO U PROTOTIPU | 0.2-proto, fokus 0.8 | |
| 4.3 Plan + Wikidata | GOTOVO U PROTOTIPU, izmenjena | 0.3–0.7 | rok 5 s, ponovni pokušaj 8 s na pritisak (0.3), User-Agent po pravilu Wikimedije (0.7) |
| 4.4 Pokretanje + E3 | GOTOVO U PROTOTIPU | 0.2–0.4 | Netflix i Max na naslovu, Disney+ početak viđeni na TV-u (#221, #223) |
| 4.5 Uzorak + SM-1 | DELIMIČNO | — | Netflix 2 naslova, Max 1 (treba 5 i 3); SM-1 i slepi test B1 nisu rađeni |
| 4.6 Animirani splash | GOTOVO U PROTOTIPU, proširena zvukom | 0.4 (slika), 0.6 (zvuk) | FR-18; R1 iz 0.1b važi i ovde (5.4) |
| **4.7 Max na naslovu** | **NOVO**, GOTOVO U PROTOTIPU | 0.3-proto, TV 0.7 | FR-9 (#201, #208, #223) |
| **5.1–5.8 Dug iz prototipa** | **NOVO** | — | Epik 5 |
| **6.1–6.4 Premium izgled** | **NOVO**, u radu | — | Epik 6, FR-19 (#239); prvi zadatak punog ciklusa |

**Redosled od 18.12. (#239, #234):** Epik 6 (premium izgled, Sally + Amelia) → Epik 5 (dug iz prototipa: Recenzent, Murat, ispravke) → 4.5 → proširenja (EON, Prime Video, Apple TV, Claude web-pretraga za Max) posle toga, kao nove priče.

## Inventar zahteva

### Funkcionalni zahtevi (PRD)

- FR-1: Pretraga upitom običnim rečima (srpski ili engleski), rezultati sa posterom, nazivom, godinom i tipom.
- FR-2: Pretraga po naslovu radi i kad Claude nije dostupan; kratka poruka bez tehničkih detalja.
- FR-3: Preporuke sa razlogom od jedne rečenice za opisni upit (UX: 3 do 6).
- FR-4: Prikazuju se samo preporuke pronađene u TMDB-u.
- FR-5: Detalji naslova: poster, naziv, godina, opis, broj sezona za seriju.
- FR-6: Usluge za region (FR-17) po načinu dostupnosti, pretplata prva; „Not available in {zemlja}.“ bez dugmadi.
- FR-7: Prepoznavanje instaliranih usluga na Androidu 11+.
- FR-8: Dugme za pokretanje samo za instalirane usluge; ostale kao tekst.
- FR-9: Pokretanje na naslovu kad je moguće (Netflix P1874, Max P8298), Max bez ID-ja na pretragu, inače na početku uz prikaz naziva; ishod poznat pre dugmeta; zapis po usluzi i za uzorak od najmanje pet naslova.
- FR-10: Tačno tri usluge u v1 (Netflix, Max, Disney+), paketi provereni na TV-u; ostale usluge bez dugmeta.
- FR-11: Ključeve unosi korisnik, svako svoje (javna aplikacija, #186); ne u kodu, git-u ni APK-u; unos bez kucanja D-padom; provera oblika; nikad ceo ključ na ekranu.
- FR-12: Jasna poruka koji ključ nedostaje ili ne radi i šta da se uradi.
- FR-13: ODLOŽEN (#228). Glasovni upit na srpskom.
- FR-14: Mesečni limit za Claude u Settings (Off, 1–50 USD, podrazumevano 5), potrošnja ovog meseca iz stvarne potrošnje.
- FR-15: Agoga logo na baneru i ikoni od prve instalacije, samo iz zvaničnih fajlova bez menjanja znaka; ime ostaje TV Finder.
- FR-16 (novo): Type on phone: QR, lokalna stranica, upit do 300 znakova, bezbednosni uslovi iz #229.
- FR-17 (novo): Region iz vremenske zone TV-a, filter „samo strimovanje“ sa „Show all results“, gde se gleda na kartici.
- FR-18 (novo): Animirani splash 4 s sa zvukom sintetisanim u kodu, OK preskače.
- FR-19 (novo): Premium izgled po PREDLOG.md (#239).

### Nefunkcionalni zahtevi (PRD)

- NFR-1: Samo daljinski (D-pad, OK, Back), telefon samo kao dodatni unos; čitljivo sa 3 m.
- NFR-2: Medijana pet merenja na TV-u: prvi TMDB rezultati najviše 3,0 s, predlozi najviše 8,0 s; istek roka za Claude vodi na pretragu po naslovu.
- NFR-3: Bez interneta ili kad TMDB ne odgovori: poruka, bez rušenja.
- NFR-4: Nijedan poziv ka Claude-u, ni probni, ne prelazi mesečni limit.
- NFR-5: TMDB uslovi: nekomercijalno, navod TMDB i JustWatch izvora.
- NFR-6: Instalacija direktno na TV, radi na njegovoj Android verziji.
- NFR-7: Interfejs na engleskom, uključujući razloge preporuka; upiti dvojezični; Claude prompt ne pretpostavlja Srbiju.
- NFR-8 (novo): Provera na uređaju za sve što zavisi od spoljnog servisa; privremeno logovanje samo iza debug zastavice, bez ključeva.
- NFR-9 (novo): Javni repozitorijum bez ključeva, ličnih podataka i tuđih slika; push posle `check-secrets`.

### Dodatni zahtevi iz arhitekture

- AR-1 (AD-13): Gradle wrapper 9.6.1, AGP 9.5.3, Kotlin plugini 2.5.0 u korenom `plugins {}`, bez `kotlin-android`; verzije samo u `gradle/libs.versions.toml`; `compileSdk 37.1` (AGP 9 oblik `compileSdk { version = release(37) { minorApiLevel = 1 } }`), `targetSdk 36`, `minSdk 28`; paket `rs.agoga.tvfinder` (#087). Rizik: Kotlin 2.5.0 nije testiran sa AGP 9.5.3, proverava se u prvoj priči.
- AR-2 (AD-13): na TV ide samo potpisan `release` (R8), jedan keystore van repozitorijuma, `allowBackup=false`, `versionCode` raste pri svakoj instalaciji.
- AR-3 (AD-11): Compose for TV, jedna `MainActivity`, `sealed interface Screen` sa stekom u `AppViewModel`, ViewModel po ekranu sa `StateFlow<UiState>`, upit i fokus u `SavedStateHandle`, bez navigation i DI biblioteke (`AppContainer`).
- AR-4 (AD-6): `ServiceCatalog` je jedina tabela usluga; manifest `<queries>` tačno tri paketa; JVM test katalog ↔ manifest.
- AR-5 (AD-8): `InstalledAppsPort` jedini vlasnik `StateFlow<Set<ServiceId>>`, osvežavanje na `onResume` i „Check again“, bez `QUERY_ALL_PACKAGES`.
- AR-6 (AD-7): `LaunchPlanner` → `TitleLink` ili `Home`; `LauncherPort.launch` → `OpenedTitle | OpenedHome | NeedsHome | ServiceUnavailable`; Netflix link `https://www.netflix.com/title/<id>?source=30` + extra `source="30"`; Netflix ID iz Wikidata `P1874`, rok 2 s.
- AR-7 (AD-9): `SpeechPort.listen(): Flow<SpeechEvent>`; `sr-RS`, delimični rezultati, `checkRecognitionSupport` na API 33+, jedan pokušaj bez jezika, pa `RecognizerIntent`, pa `NotAvailable`; `RECORD_AUDIO` pri prvom Speak; `KEYCODE_SEARCH`/`KEYCODE_VOICE_ASSIST` ako stignu.
- AR-8 (AD-1): `KeyStorePort` jedini vlasnik stanja ključa (`Missing | Saved | Rejected`), AES-GCM šifrat u privatnim `SharedPreferences`, AES ključ u `AndroidKeyStore`; zabranjeno `BuildConfig`, `local.properties`, logovanje ključa.
- AR-9 (AD-4): `SpendGuard` jedini piše potrošnju: `reserve()` pod `Mutex`-om, `settle(usage)`, `release()`; knjiga `(yearMonth, usdMicros)`; cena po modelu iz odgovora, model u podešavanjima: podrazumevano `claude-haiku-5-5` (Aleksandar #055), `claude-opus-5-5` kao izbor (#059).
- AR-10 (AD-10): jedan `OkHttpClient` (5 s / 15 s), `Result<T, AppError>`, tabela mapiranja grešaka iz ODLUKE §3, bez hvatanja `CancellationException`, bez logovanja zaglavlja i tela.
- AR-11 (AD-5): TMDB v4 Bearer token; `search/multi` sa `region=RS`; detalji jednim pozivom sa `watch/providers,external_ids,translations`; posteri `w342` preko Coil-a; provider ID-jevi za RS proveravaju se poziv `watch/providers/{movie,tv}?watch_region=RS` (T9).
- AR-12 (AD-2): Claude jedan `POST /v1/messages` sa `output_config.format` `json_schema` (šema u ODLUKE §3), `effort: low` poslat eksplicitno, bez polja `thinking` i bez `fallbacks` (#059), `max_tokens 2048`, `stop_reason` mora biti `end_turn`; isto telo radi za Haiku 5.5 i Opus 5.5; `anthropic-version` po zvaničnoj dokumentaciji u trenutku implementacije.
- AR-13 (AD-3): `QueryRouter` jedini vlasnik rezultata; TMDB i Claude paralelno; čišćenje uvodnih reči; rok 12 s; `flatMapLatest` i odbacivanje tuđeg `queryId`; posle prvog pomeranja fokusa bez preuređivanja kartica; živa pretraga samo TMDB, 3 slova, 300 ms u `SearchViewModel`-u.
- AR-14 (ODLUKE §12): ekran Diagnostics sa proverama T1–T10, poslednji red u Settings, koristi iste portove.

### UX zahtevi

- UX-DR1: Tokeni iz DESIGN.md (boje, tipografija 14–34 sp, razmaci, sigurna zona 48/27 dp, zaobljenja) kao Compose tema; ništa ispod 14 sp.
- UX-DR2: Fokus: žuti okvir 3 dp + uvećanje 1,06, 150 ms; tačno jedan element u fokusu; žuta samo za fokus.
- UX-DR3: Komponente: `query-bar`, `poster-card` (sa zamenom bez postera), `button-primary`, `button-secondary`, `service-label`, `banner`, panel za slušanje, skelet sa pulsiranjem 1,2 s.
- UX-DR4: Pravila daljinskog: nema prelaska preko ivice; Back jedan korak; Back na E1 iz rezultata → Speak, iz trake → izlaz bez dijaloga; Play, brojevi, boje, Meni bez funkcije.
- UX-DR5: Pamćenje fokusa i stanja: povratak na ekran vraća fokus na element sa kog je otišao; posle Home isti ekran, upit i fokus.
- UX-DR6: E1 Search: početni fokus Speak; traka Speak → Type → tekst → ⚙; mreža Titles do 18 (6 u redu); Suggestions 3–6 u jednom redu sa razlogom ispod fokusirane; dugme „Search as title“; prazan E1 sa uputom i primerom.
- UX-DR7: S1 Listening: „Listening…“, delimični tekst, četiri stanja (nije prepoznato, nema dozvole, nema prepoznavanja, Back).
- UX-DR8: S2 tastatura: sistemska tastatura sa postojećim tekstom, živi rezultati posle 3 slova, Search šalje kroz Claude, Back na prvu karticu ili Type.
- UX-DR9: E2 Title: pet stanja odeljka „gde se gleda“, dugmad Netflix → Max → Disney+, „Also on“, „Rent“/„Buy“, nikad fokusabilno dugme koje ne radi.
- UX-DR10: E3 Search in app: naziv u `display`, „type:“ verzija bez dijakritika, naziv za RS i originalni; fokus na Open {Service}; bez odbrojavanja; povratak na E2.
- UX-DR11: E4 Settings: limit levo/desno (Off, $1–$20, $25–$50), odmah sačuvan; Used this month; stanje ključeva; Apps on this TV; Check again; TMDB napomena i verzija; redovi Keys i Diagnostics (#043).
- UX-DR12: Ekran Keys (#043): dva maskirana polja, lepljenje dugog teksta, provera, najviše poslednja 4 znaka.
- UX-DR13: Stanja čekanja, pad na pretragu po naslovu sa porukama po uzroku, prazna stanja i greške iz tabele u EXPERIENCE.md, tačnim tekstom.
- UX-DR14: Pristupačnost: contentDescription na svakom fokusabilnom elementu; instalirano/nije se ne prikazuje samo bojom; bez treperenja.

### Mapa pokrivenosti zahteva

| Zahtev | Priče |
|---|---|
| FR-1 | 2.2, 2.4, 2.5 |
| FR-2 | 2.4, 2.5 |
| FR-3, FR-4 | 2.3, 2.4, 2.5 |
| FR-5, FR-6 | 4.1, 4.2, 2.6 |
| FR-7 | 0.4, 1.4, 4.2 |
| FR-8 | 4.2 |
| FR-9 | 0.5, 4.3, 4.4, 4.5, 4.7, 5.5 |
| FR-10 | 0.4, 0.7, 4.1 |
| FR-11 | 0.2, 1.1, 1.2 |
| FR-12 | 1.4, 2.1, 2.5 |
| FR-13 | 0.6, 0.7, 3.1, 3.2 (ODLOŽENO) |
| FR-14 | 1.3, 1.4 |
| FR-15 | 0.1a, 0.1b, 0.2, 4.6 |
| FR-16 | 2.7, 5.1 |
| FR-17 | 2.6 |
| FR-18 | 4.6, 5.4 |
| FR-19 | 6.1–6.4 |
| NFR-8 | 5.5, 5.2 |
| NFR-9 | 5.1, svaka priča (check-secrets) |
| NFR-1 | 0.3 i svaka priča sa ekranom |
| NFR-2 | 2.4, 2.5 (T10) |
| NFR-3 | 2.1, 2.2, 4.2 |
| NFR-4 | 1.3, 2.3 |
| NFR-5 | 1.4, 4.2 |
| NFR-6 | 0.1, 0.2 |
| NFR-7 | 0.3, 2.3 |
| SM-1, SM-1b | 3.2, 4.5 |
| SM-2 | 4.5 |
| UX-DR1–3 | 0.3 |
| UX-DR4–5 | 0.3, 2.2, 4.2 |
| UX-DR6, UX-DR8 | 2.2, 2.5 |
| UX-DR7 | 3.1 |
| UX-DR9 | 4.2 |
| UX-DR10 | 4.4 |
| UX-DR11 | 1.4 |
| UX-DR12 | 1.2 |
| UX-DR13 | 2.2, 2.5, 4.2 |
| UX-DR14 | 0.3 i svaka priča sa ekranom |

## Spisak epika

| Epik | Šta Aleksandar dobija | Priče | Zavisi od |
|---|---|---|---|
| 0. Temelj i provere na TV-u | TV Finder sa Agoga logom je instaliran na njegovom TV-u i ekran Diagnostics kaže šta taj TV ume: usluge, pokretanje, srpski govor | 10 | — |
| 1. Ključevi i limit potrošnje | Sam unese ključeve i kontroliše koliko Claude sme da potroši | 4 | 0 |
| 2. Pretraga i preporuke | Nađe naslov tastaturom ili sa telefona, samo ono što se strimuje u njegovoj zemlji, ili dobije predloge sa razlogom; radi i bez Claude-a | 7 | 0, 1 |
| 3. Glas na srpskom (ODLOŽENO, #228) | Kaže šta traži na srpskom umesto da kuca | 2 | 0, 2 (i ishod T6) |
| 4. Naslov i pokretanje | Vidi gde se naslov gleda u svojoj zemlji i jednim dugmetom otvori uslugu (Netflix i Max na naslovu); animirani splash sa zvukom | 7 | 0, 1, 2 |
| 5. Dug iz prototipa (novo) | Sve što je pilot uradio brzo prolazi pregled, testove i proveru na uređaju, pa 0.8-pilot postaje v1 kome se veruje | 8 | 0–4, 6 |
| 6. Premium izgled (novo) | Aplikacija izgleda kao premium TV proizvod | 4 | 0.3, 2.2, 4.2, 1.4 |

Izmena 2 (posle pilota): dodate priče 2.6, 2.7, 4.7 i epici 5 i 6; Epik 3 i priča 0.6 ODLOŽENI (#228); stanje svake priče je u tabeli „Izmena 2“ na vrhu. Epik 3 se ne radi dok TV ili daljinski nemaju mikrofon.

Ukupno pre izmene 2: 5 epika i 27 priča (priča 0.1a dodata 2026-12-17 za Agoga logo, #129–#130; priča 0.1b dodata isti dan za splash ekran u aplikaciji, #165–#166; priča 4.6 dodata isti dan za animirani splash na kraju plana, #171–#172; brojevi ostalih priča se ne menjaju). Epik 3 i 4 su međusobno nezavisni: ako provera srpskog govora (T6) ne prođe, Amelia radi Epik 4 dok Aleksandar ne odluči o glasu (PRD R-1).

**Napomena o Epiku 0.** BMAD pravilo kaže da epik nosi vrednost za korisnika, a ne tehnički sloj. Epik 0 je izuzetak sa razlogom: Aleksandar posle njega ima aplikaciju na svom TV-u i odgovore na pitanja koja menjaju obim (radi li srpski govor, otvara li Netflix naslov, koji su tačni paketi). Svaki adapter u njemu dolazi zajedno sa svojim korisnikom, ekranom Diagnostics, a ne unapred.

---

## Epik 0: Temelj i provere na TV-u

Cilj: potpisana aplikacija stiže na Philips TV, a ekran Diagnostics proverava ono od čega zavisi ostatak: Android verzija, paketi tri usluge, probno pokretanje, srpski govor i dugme mikrofona (T1–T7). Kraj epika je odluka: ako T6 ne prođe, John iznosi rizik R-1 Aleksandru pre Epika 3.

### Priča 0.1: Prazan TV Finder se gradi na laptopu

**Stanje (izmena 2):** GOTOVO (pun ciklus), 0.1.

Kao Aleksandar, želim da se aplikacija gradi iz komandne linije na mom laptopu, da bih imao temelj na koji tim dodaje funkcije.

**Poštuje:** AD-11, AD-13, AR-1. **Zavisnosti:** Gradle, AGP, Kotlin plugini, Compose BOM, tv-material, activity-compose, lifecycle — čekaju Bobyjevo odobrenje u dnevniku pre prve instalacije.

**Kriterijumi prihvatanja:**

**Dato** da je Boby odobrio listu zavisnosti iz tabele Stack
**I** da je platforma `platforms;android-37.1` instalirana preko `sdkmanager`-a pre gate-a (preduslov, #087)
**Kada** Amelia napravi projekat `app/` sa paketom `rs.agoga.tvfinder`, `minSdk 28`, `compileSdk 37.1` u AGP 9 obliku `compileSdk { version = release(37) { minorApiLevel = 1 } }`, `targetSdk 36`, Compose BOM 2026.12.00, Gradle wrapper 9.6.1, AGP 9.5.3 i Kotlin pluginima 2.5.0 u korenom `plugins {}` bloku
**Onda** `gradlew.bat buildEnvironment`, `gradlew.bat assembleDebug` i `gradlew.bat testDebugUnitTest` prolaze
**I** sve verzije postoje samo u `gradle/libs.versions.toml`
**I** `org.jetbrains.kotlin.android` se ne primenjuje
**I** `AndroidManifest.xml` ima `android:allowBackup="false"` i leanback launcher kategoriju, a `MainActivity` prikazuje jedan Compose for TV ekran sa tekstom „TV Finder“
**I** debug build ima `applicationIdSuffix ".debug"` i naziv „TV Finder (debug)“, pa je druga aplikacija čija instalacija ili brisanje ne dira ključeve ni knjigu potrošnje release aplikacije (Winston #075/#076, W7)
**I** ako Kotlin 2.5.0 i AGP 9.5.3 ne rade zajedno, Amelia ne menja verzije nego to upisuje Winstonu i Bobyju u dnevnik.

### Priča 0.1a: Agoga logo na baneru i ikoni

**Stanje (izmena 2):** GOTOVO (pun ciklus), 0.1a.

Kao Aleksandar, želim da TV Finder na početnom ekranu mog TV-a nosi Agoga logo, da se vidi čija je aplikacija od prve instalacije.

**Poštuje:** FR-15, AD-13, AD-14. Dodata posle priča 0.1 i 0.2 (deo bez TV-a); radi se pre TV dela priče 0.2. **Zavisi od:** Sallyne specifikacije banera i ikone (#131) u `docs/02-ux/`. Ne uvodi nijednu zavisnost.

**Kriterijumi prihvatanja:**

**Dato** zvanični fajlovi iz `docs/00-izvor/brand` (`logo-agoga-belo.png` i `logo-agoga-crno.png` 421x120, `logo-agoga-kvadrat.png` 640x640) i Sallyna specifikacija
**Kada** Amelia doda baner (`android:banner` na aplikaciji, 320x180 dp) i launcher ikonu po Sallynoj specifikaciji
**Onda** resursi su napravljeni samo smanjivanjem i postavljanjem zvaničnih fajlova na podlogu; znak nije menjan ni po boji, proporciji ni obliku
**I** postupak pravljenja resursa je ponovljiv i zapisan (izvorni fajl, ciljna veličina, podloga), da se resursi mogu ponovo napraviti ako se brend promeni
**I** ime aplikacije ispod banera i u listi aplikacija ostaje „TV Finder“ (debug: „TV Finder (debug)“)
**I** ako Sally odredi logo i u samoj aplikaciji (na primer u Settings), on je nefokusabilan i ne menja redosled fokusa
**I** `checkReleaseMergedManifest` i `tools/check-secrets.py` i dalje prolaze
**I** pregled baner i ikone (snimak iz emulatora ili renderovan PNG) je priložen u dnevniku Sally na potvrdu pre TV instalacije.

### Priča 0.1b: Splash ekran sa Agoga znakom u aplikaciji

**Stanje (izmena 2):** ZAMENJENA pričom 4.6 (0.4-pilot). Gate 0.1b je ostao CONCERNS jer TV provera R1/N1 nije urađena; ta provera sada važi za splash 4.6 i radi se u priči 5.4.

Kao Aleksandar, želim da pri pokretanju TV Findera na mom TV-u oko pola sekunde vidim Agoga znak, da se i na Philipsu vidi čija je aplikacija, iako TV ne prikazuje sistemski splash.

**Poštuje:** FR-15, BRAND.md „Splash“ (izmena 2026-12-17, #166). **Zašto:** na Philips 70PUS8505 (Android 12) sistemski splash se ne vidi; snimak hladnog starta na 8 fps ide pravo sa launchera u aplikaciju (#164, `docs/05-test/snimci-0.2-tv/hladni-start-8fps.png`). Aleksandar je izabrao pravi splash (#165). **Zavisi od:** 0.1a. Ne uvodi nijednu zavisnost: samo Compose koji već postoji, bez `core-splashscreen`.

**Kriterijumi prihvatanja:**

**Dato** da sistemski splash iz 0.1a ostaje kakav jeste (`values-v31` i layer-list ispod Androida 12)
**Kada** se aplikacija pokrene hladno, odnosno Activity nastane bez sačuvanog stanja (`savedInstanceState == null`)
**Onda** prvi Compose kadar je splash: ceo ekran `#000000`, u centru `@drawable/splash_icon` u kutiji 288x288 dp (beli znak širine 150 dp), bez teksta, bez animacije znaka
**I** splash je vidljiv najmanje **500 ms**, mereno od prvog iscrtanog kadra splasha, zatim nestaje prelazom **200 ms** (providnost 1 → 0, linearno) preko prvog ekrana na pozadini `#0E1116`; ukupno oko 700 ms
**I** trajanja su dve imenovane konstante na jednom mestu (500 i 200 ms), ne brojevi rasuti po kodu
**I** dok traje splash i prelaz, D-pad i OK se ne prosleđuju prvom ekranu (ne preskaču splash i ne aktiviraju ništa ispod njega); fokus dobija prvi ekran tek kad splash nestane
**I** Back tokom splasha radi kao inače: zatvara aplikaciju i vraća na launcher, bez čekanja da splash istekne
**I** splash se **ne** prikazuje kad se aplikacija vraća iz pozadine (Activity živa), posle rotacije ili druge promene konfiguracije, ni kad Android ponovo napravi Activity sa sačuvanim stanjem; podatak „splash prikazan“ preživljava promenu konfiguracije (`savedInstanceState == null` je jedini uslov; izmena 2026-12-17, #175/#179)
**I** JVM testovi bez nove zavisnosti (izmena 2026-12-17, neslaganje #175, Murat #178, odluka #179): petlja splasha je suspend funkcija `runSplash` sa ubačenim satom kadrova (u aplikaciji `withFrameMillis`), a test sa lažnim satom pokazuje da se vreme meri od prvog kadra (kadrovi 10000, 10499, 10700 daju vidljiv, vidljiv, gotov), da se gutanje D-pada i OK uključuje pre prvog kadra i isključuje tačno jednom, i na kraju i pri otkazivanju; čiste funkcije u `SplashTiming` pokazuju providnost 1 do 500 ms pa linearno do 0 na 700 ms, da uz sačuvano stanje nema splasha i da se gutaju samo D-pad i OK, a Back nikad. Compose test sat (`compose ui-test`) se za 0.1b ne traži
**I** na TV-u snimak hladnog starta na 8 fps pokazuje najmanje 4 uzastopna kadra crne sa znakom, nijedan beo ni siv kadar pre, tokom ili posle splasha, a znak je iste veličine i na istom mestu kao na sistemskom splashu (na uređaju gde se sistemski vidi, dva splasha izgledaju kao jedan)
**I** na TV-u, pri hladnom startu, nekoliko pritisaka OK i D-pada tokom splasha ne aktivira ništa na prvom ekranu, a fokus posle splasha je na prvom elementu (Murat #178, N1)
**I** `assembleDebug`, `testDebugUnitTest`, `checkReleaseMergedManifest` i `tools/check-secrets.py` i dalje prolaze.

### Priča 0.2: Potpisana aplikacija stiže na TV [TV]

**Stanje (izmena 2):** GOTOVO U PROTOTIPU. Deo bez TV-a prošao gate 0.2a; release se od 0.2-proto do 0.8-pilot instalira na TV (#198, #231). T1 je poznat (#164), ali nije upisan u `tv-provere.md` (5.6). Skup dozvola je sada samo `INTERNET` + interna (RECORD_AUDIO otpao sa glasom).

Kao Aleksandar, želim da TV Finder instaliram na svoj TV preko adb-a, da bih ga otvorio sa početnog ekrana TV-a.

**Poštuje:** AD-13, AR-2, FR-11.

**Kriterijumi prihvatanja:**

**Dato** da postoji lokalni release keystore van repozitorijuma, sa putanjom i lozinkama u `~/.gradle/gradle.properties`
**Kada** se pokrene `gradlew.bat assembleRelease` i `adb install -r app/build/outputs/apk/release/app-release.apk` na TV
**Onda** se TV Finder pojavljuje među aplikacijama na Philips TV-u i otvara se daljinskim
**I** u redu aplikacija na početnom ekranu TV-a vidi se baner sa Agoga logom, a u listi aplikacija ikona sa Agoga znakom (priča 0.1a, FR-15); TV instalacija se radi tek posle 0.1a
**I** R8 je uključen u release buildu
**I** `versionCode` je povećan u odnosu na prethodnu instalaciju, a postupak je zapisan u `app/README.md` (bez putanja do keystore-a i lozinki)
**I** postoji skripta `tools/check-secrets.py` koja pretražuje radno stablo i `git log -p` na obrasce ključeva (`sk-ant-`, `eyJ`) i vraća grešku ako nađe pogodak; trenutno ne nalazi ništa, a njen test sa ugrađenim pogotkom u privremenom fajlu pokazuje da pada (KEY-01)
**I** ista skripta proverava i raspakovan gotov release APK: ne sme da sadrži `sk-ant-`, `eyJ` ni `NOTREAL` (KEY-02), jer git nije jedino mesto gde ključ može da završi
**I** svi lažni ključevi u testovima i fixture-ima su po konvenciji iz test plana §4.6: `test-anthropic-key-NOTREAL-0000WXYZ` i `test-tmdb-token-NOTREAL-0000ABCD`; ništa što počinje sa `sk-ant-` ili `eyJ` (Murat #070, J2)
**I** statička provera spojenog manifesta release builda (zadatak `checkReleaseMergedManifest`, pokreće se uz `assembleRelease` i `check`) dozvoljava samo dozvole iz skupa od tri: `android.permission.INTERNET`, `android.permission.RECORD_AUDIO` i internu `{applicationId}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` koju dodaje androidx.core; svaka druga dozvola obara proveru. U ovoj priči manifest sme da ima podskup tog skupa; dozvole koje ništa ne koristi se ne dodaju (AD-14, #087, Amelia #112, Boby #116)
**I** T1 (model TV-a, Android verzija, SDK) je upisan u `docs/05-test/tv-provere.md`.

### Priča 0.3: Izgled i kretanje daljinskim

**Stanje (izmena 2):** DELIMIČNO. Urađena pre #187, pregled 0.3: „prihvaćeno uz ispravke“ (M1–M3, N1–N4) — ispravke nisu rađene jer je prototip krenuo odmah; idu u 5.3. Tema se menja u Epiku 6 (premium).

Kao Aleksandar, želim da svaki ekran ima isti krupan i taman izgled i isti fokus, da bih sa kauča uvek znao gde sam.

**Poštuje:** AD-11, AD-12, UX-DR1–UX-DR5, UX-DR14.

**Kriterijumi prihvatanja:**

**Dato** prazna aplikacija iz 0.1
**Kada** Amelia doda temu iz DESIGN.md (boje, tipografija, razmaci, sigurna zona 48/27 dp, zaobljenja), fokus (žuti okvir 3 dp, uvećanje 1,06, 150 ms) i navigaciju stekom (`sealed interface Screen`, `AppViewModel`)
**Onda** ekran za probu sa dva dugmeta (`button-primary`, `button-secondary`) i dve kartice `poster-card` (jedna bez postera, sa nazivom u sredini) radi samo daljinskim, fokus počinje na prvom dugmetu
**I** strelica na poslednjem elementu ne prelazi preko ivice, a Back sa drugog ekrana na steku vraća fokus na element sa kog se otišlo
**I** nijedan tekst nije ispod 14 sp i svi tekstovi su iz `res/values/strings.xml` na engleskom
**I** svaki fokusabilni element ima contentDescription
**I** JVM test proverava da `AppViewModel` stek pravilno dodaje i skida ekrane.

### Priča 0.4: Diagnostics pokazuje TV i tri usluge [TV]

**Stanje (izmena 2):** DELIMIČNO (0.2-proto). `ServiceCatalog`, `<queries>` i `InstalledAppsPort` rade; ekran Diagnostics nije napravljen. Samoprovera na uređaju je priča 5.5.

Kao Aleksandar, želim ekran koji kaže koja je verzija Androida na TV-u i koje su od mojih usluga nađene, da bismo znali da aplikacija vidi Netflix, Max i Disney+.

**Poštuje:** AD-6, AD-8, AD-13, AR-4, AR-5, FR-7, FR-10.

**Kriterijumi prihvatanja:**

**Dato** da je aplikacija instalirana na TV-u
**Kada** Amelia doda `ServiceCatalog` (Netflix, Max, Disney+ sa paketima iz ODLUKE §5; `provider_id` skupovi privremeno iz ODLUKE §4, `titleLinkVerified = false`), manifest `<queries>` sa tačno ta tri paketa, `InstalledAppsPort` sa `StateFlow<Set<ServiceId>>` i ekran Diagnostics
**Onda** Diagnostics prikazuje model TV-a, Android verziju, SDK i za svaku od tri usluge paket i „found“ ili „not found“
**I** oznaka se osvežava pri svakom `onResume` (deinstalacija ili instalacija usluge se vidi posle povratka u aplikaciju)
**I** JVM test proverava da su paketi u `<queries>` tačno oni iz `ServiceCatalog`-a
**I** nazivi paketa se ne pojavljuju nigde u Kotlin kodu van `ServiceCatalog`-a
**I** aplikacija ne traži `QUERY_ALL_PACKAGES`
**I** Diagnostics je za sada početni ekran aplikacije; u priči 1.4 prelazi u poslednji red Settings
**I** T2 (stvarni paketi na TV-u) je upisan u `docs/05-test/tv-provere.md`; razlika u odnosu na katalog ide Winstonu kao `neslaganje`.

### Priča 0.5: Diagnostics probno otvara usluge [TV]

**Stanje (izmena 2):** DELIMIČNO (0.2-proto). `LauncherPort` sa četiri ishoda radi i viđen je na TV-u kroz ekran Title; redovi u Diagnostics nisu napravljeni (5.5).

Kao Aleksandar, želim da iz Diagnostics probno otvorim svaku uslugu, i Netflix na poznatom naslovu, da bismo znali šta se od pokretanja može obećati.

**Poštuje:** AD-7, AR-6, FR-9.

**Kriterijumi prihvatanja:**

**Dato** ekran Diagnostics iz 0.4
**Kada** Amelia doda `LauncherPort` sa `launch(plan): LaunchOutcome` (`Home` preko `getLeanbackLaunchIntentForPackage`, pa `getLaunchIntentForPackage`; `TitleLink` sa `ACTION_VIEW`, paketom i extra-ima) i redove „Open Netflix home“, „Open Max home“, „Open Disney+ home“ i „Open Netflix title“ sa poljem za Netflix ID (podrazumevano ID poznatog naslova, npr. Dark)
**Onda** svaki red otvara uslugu, a po povratku Diagnostics prikazuje ishod (`OpenedTitle`, `OpenedHome`, `NeedsHome` ili `ServiceUnavailable`)
**I** `TitleLink` koji dobije `ActivityNotFoundException` ili `SecurityException` vraća `NeedsHome` bez rušenja
**I** usluga koja nije instalirana nema red za otvaranje, nego tekst „not found“
**I** T3, T4 i T5 su upisani u `docs/05-test/tv-provere.md`, uključujući rezultat `adb shell dumpsys package` za Max i Disney+.

### Priča 0.6: Diagnostics probno sluša srpski [TV]

**Stanje (izmena 2):** ODLOŽENO (#228), zajedno sa Epikom 3.

Kao Aleksandar, želim da u Diagnostics izgovorim rečenicu na srpskom i vidim šta je TV čuo, da bismo pre gradnje glasovne pretrage znali da li srpski radi.

**Poštuje:** AD-9, AR-7, FR-13.

**Kriterijumi prihvatanja:**

**Dato** ekran Diagnostics iz 0.4
**Kada** Amelia doda `SpeechPort.listen(): Flow<SpeechEvent>` (`Listening`, `Partial`, `Final`, `Error(NoMatch | NoPermission | NotAvailable)`) sa redosledom pokušaja iz AD-9 i red „Test Serbian voice“
**Onda** Diagnostics prikazuje `isRecognitionAvailable`, podržane jezike (na API 33+), koji je put prepoznavanja upotrebljen (sr-RS, jezik sistema, sistemski prozor) i delimični i konačni tekst
**I** ova priča dodaje dozvolu `RECORD_AUDIO` u manifest (uz Bobyjevo DA iz pregleda #065); `checkReleaseMergedManifest` i dalje prolazi
**I** `RECORD_AUDIO` se traži pri prvom pokušaju, a odbijanje se prikazuje kao `NoPermission`
**I** Diagnostics beleži keycode ako dugme mikrofona na daljinskom stigne do aplikacije (`KEYCODE_SEARCH`, `KEYCODE_VOICE_ASSIST`), ili „not received“
**I** lažna implementacija `SpeechPort`-a postoji za kasnije UI testove.

### Priča 0.7: Sesija provera na TV-u i odluka o glasu [TV]

**Stanje (izmena 2):** DELIMIČNO. T1–T5 su odgovoreni tokom pilota (dnevnik #164, #201, #204, #221, #223), T6/T7 su bespredmetni (TV i daljinski bez mikrofona, #225), odluka o glasu je doneta (#228). Upis u `tv-provere.md` je priča 5.6.

Kao Aleksandar, želim jednu sesiju za TV-om u kojoj se T1–T7 provere i zapišu, da bi tim znao šta gradi, a ja odlučio o glasu ako srpski ne radi.

**Poštuje:** ODLUKE §12, PRD R-1. Ovo nije programerska priča: izvode je Murat i Boby uz Aleksandra, Amelia samo popravlja Diagnostics ako zatreba.

**Kriterijumi prihvatanja:**

**Dato** Diagnostics iz 0.4–0.6 instaliran na TV-u
**Kada** se provere T1–T7 izvedu po tabeli iz ODLUKE §12
**Onda** `docs/05-test/tv-provere.md` ima za svaku proveru rezultat, datum i ko je proveravao
**I** paketi u `ServiceCatalog`-u odgovaraju T2
**I** za T6 je jasno zapisano: srpski radi, radi samo preko jezika sistema ili sistemskog prozora, ili ne radi
**I** ako T6 ne radi, John upisuje `pitanje` Aleksandru o glasu (PRD R-1) pre početka Epika 3; Epik 1, 2 i 4 se nastavljaju.

### Priča 0.8: Unos sa telefona u polje na TV-u [TV]

**Stanje (izmena 2):** GOTOVO (zatvoreno nalazom). Google TV aplikacija nije u srpskom App Store-u, a tastatura Philips aplikacije je blokirana na ovom modelu (#225, #226); ključevi se unose preko `adb shell input text` (#199). Upit sa telefona rešava nova priča 2.7.

Kao Aleksandar, želim da proverimo da mogu da zalepim tekst sa telefona u polje na TV-u, da bih ključeve unosio bez kucanja daljinskim.

**Poštuje:** AD-1, FR-11, T8.

**Kriterijumi prihvatanja:**

**Dato** Diagnostics sa jednim probnim tekstualnim poljem „Paste test“ (ne čuva ništa, prikazuje samo dužinu unetog teksta)
**Kada** Aleksandar preko Google TV aplikacije na telefonu zalepi tekst od 100 znakova u polje
**Onda** Diagnostics prikazuje dužinu 100
**I** isto radi preko `adb shell input text` sa laptopa
**I** rezultat T8 je upisan u `docs/05-test/tv-provere.md`; ako telefon ne radi, put je adb i to se upisuje Sally i Winstonu.

---

## Epik 1: Ključevi i limit potrošnje

Cilj: Aleksandar unese TMDB i Anthropic ključ na TV-u bez kucanja D-padom, ključevi su bezbedno sačuvani, a u Settings podesi mesečni limit i vidi potrošnju. Posle ovog epika aplikacija ima sve što joj treba da pozove TMDB i Claude bez kršenja FR-11 i NFR-4.

### Priča 1.1: Ključevi se čuvaju šifrovano

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto). Instrumentisani test KEY-06 ne postoji (5.2).

Kao Aleksandar, želim da ključevi budu sačuvani samo na mom TV-u i šifrovani, da ih niko ne izvuče iz APK-a ili backup-a.

**Poštuje:** AD-1, AR-8, FR-11.

**Kriterijumi prihvatanja:**

**Dato** prazna aplikacija
**Kada** Amelia doda `KeyStorePort` (adapter `data/keys/`: AES-GCM šifrat u privatnim `SharedPreferences`, AES ključ u `AndroidKeyStore`, neizvoziv)
**Onda** sačuvan ključ se posle restarta aplikacije čita isti, a stanje je `Saved`
**I** bez ključa ili kad dešifrovanje ne uspe, stanje je `Missing`
**I** `Rejected` može da upiše samo adapter koji dobije 401/403 (metoda za to postoji, ali je za sada niko ne zove)
**I** instrumentisani test na uređaju proverava čuvanje, čitanje i brisanje sa lažnim ključem
**I** nigde nema `BuildConfig` polja, `local.properties` unosa ni `Log` poziva sa ključem; `tools/check-secrets.py` prolazi.

### Priča 1.2: Ekran Keys [TV]

**Stanje (izmena 2):** DELIMIČNO (0.2-proto; provera oblika i `KeyboardCapitalization.None` u 0.3, #199, #208). Nema dugmeta „Remove“; uputstvo na ekranu pominje Google TV aplikaciju koja kod nas ne radi (5.6).

Kao Aleksandar, želim ekran sa dva polja u koji zalepim TMDB token i Anthropic ključ, da bih aplikaciju podesio bez kucanja daljinskim.

**Poštuje:** AD-1, AD-11, UX-DR12, FR-11, FR-12.

**Kriterijumi prihvatanja:**

**Dato** `KeyStorePort` iz 1.1
**Kada** Aleksandar otvori ekran Keys (za sada iz Diagnostics; u 1.4 iz Settings)
**Onda** vidi dva polja, „TMDB token“ i „Claude key“, i za svako stanje „Missing“ ili „Saved · ends in XXXX“
**I** radi samo daljinskim, fokus počinje na prvom polju; OK otvara unos, a polje prima lepljenje sa telefona i preko adb-a tekst duži od 200 znakova
**I** ekran nikad ne prikazuje više od poslednja četiri znaka; polje je maskirano i posle unosa
**I** dugme „Remove“ po ključu briše ključ i stanje postaje „Missing“
**I** provera ključa pozivom ka TMDB-u i Anthropicu ne postoji u ovoj priči; dodaje se u 2.1 i 2.3
**I** na TV-u je potvrđeno da Aleksandar može da unese oba ključa putem iz T8.

### Priča 1.3: SpendGuard broji potrošnju i drži limit

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto), 14 JVM testova; mapiranje na SG-ID-jeve i W1–W5 u 5.2.

Kao Aleksandar, želim da aplikacija nikad ne potroši na Claude više od limita koji sam podesio, da bih znao najveći mogući mesečni trošak.

**Poštuje:** AD-4, AR-9, FR-14, NFR-4.

**Kriterijumi prihvatanja:**

**Dato** `SettingsPort` sa limitom (Off ili 1–50 USD, podrazumevano 5), modelom (podrazumevano `claude-haiku-5-5`, Aleksandar #055; izbor i `claude-opus-5-5`) i cenama po MTok za oba modela (iz ODLUKE §2), i `SpendGuard` u `domain/` koji prima `Clock`
**Kada** se pozove `reserve()`, pa `settle(usage)` ili `release()`
**Onda** JVM testovi pokazuju: `reserve()` je odbijen kad je limit Off (`LimitOff`) ili kad `potrošeno + rezervisano + rezervacija > limit` (`SpendLimitReached`), gde je rezervacija najveća moguća cena poziva za izabrani model po AD-4: 3.000 ulaznih + 2.048 izlaznih tokena × cena tog modela, tj. 1.324 µUSD za Haiku 5.5 i 52.960 µUSD za Opus 5.5. Kad se AD-4 i ova priča razlikuju, važi AD-4 (Murat #070 J1, Winston #076)
**I** dva istovremena `reserve()` ne mogu zajedno preći limit
**I** `settle` računa trošak iz `input_tokens` i `output_tokens` × cena, i za odgovor sa `refusal`, `max_tokens` ili neispravnim JSON-om
**I** `release()` bez troška je samo kad zahtev dokazano nije poslat (`KeyMissing`, odbijen `reserve()`, greška pre uspostavljanja veze); poziv bez `usage` koji je mogao da stigne do servera (istek roka, otkazivanje, prekinuta veza, 5xx bez tela) knjiži celu rezervaciju, u `finally` pod `NonCancellable` (W1)
**I** trošak ide u mesec u kome je rađen `reserve()`, i kad `settle()` stigne posle ponoći prvog (W2)
**I** model iz odgovora koji nije u tabeli cena računa se po najskupljoj ceni iz tabele, a Diagnostics prikazuje nepoznat model (W3)
**I** trošak svakog poziva zaokružuje se naviše na ceo µUSD (W4)
**I** ako stvarni trošak pređe rezervaciju, `settle` knjiži stvarni iznos
**I** novi mesec po lokalnom vremenu TV-a počinje od nule, a datum resetovanja je prvi dan sledećeg meseca
**I** smanjenje limita ispod potrošenog odmah znači `SpendLimitReached`
**I** samo `SpendGuard` piše knjigu potrošnje.
**I** trošak se računa po modelu iz odgovora, pa promena modela usred meseca ne kvari knjigu (test sa oba modela u istom mesecu)
**I** model se menja samo podešavanjem, bez promene koda; u Diagnostics postoji red „Claude model“ koji prebacuje Haiku 5.5 / Opus 5.5 za Aleksandrov test (Settings ekran ga za sada nema; ako ga Aleksandar želi tamo, to je posao za Sally).

### Priča 1.4: Ekran Settings sa limitom

**Stanje (izmena 2):** DELIMIČNO (0.2-proto; region i model 0.3). Nema „Check again“, „Apps on this TV“ ni reda Diagnostics; dugmad umesto liste (#194). Ostatak u 5.6, izgled u 6.4.

Kao Aleksandar, želim ekran Settings na kome strelicama menjam mesečni limit i vidim potrošnju, ključeve i usluge na TV-u, da bih sve stanje aplikacije video na jednom mestu.

**Poštuje:** AD-4, AD-5, AD-8, AD-11, UX-DR11, FR-7, FR-12, FR-14, NFR-5.

**Kriterijumi prihvatanja:**

**Dato** `SpendGuard` iz 1.3, Keys iz 1.2 i Diagnostics iz 0.4
**Kada** Aleksandar otvori Settings
**Onda** radi samo daljinskim, fokus počinje na „Monthly Claude limit“
**I** levo/desno menja iznos redom Off, $1 … $20, $25 … $50, podrazumevano $5, i čuva odmah bez dugmeta Save
**I** „Used this month“ prikazuje „$1.20 of $5.00“, a kad je limit dostignut „Limit reached. Suggestions are paused until {1st of next month}.“
**I** „TMDB key“ i „Claude key“ prikazuju „Working“, „Missing“ ili „Not working“ sa jednom rečenicom šta da se uradi (do priča 2.1 i 2.3 stanje „Working“ znači samo „Saved“)
**I** „Apps on this TV“ prikazuje Netflix, Max, Disney+ sa ✓ ili „not found“, a „Check again“ ponovo proverava ključeve i aplikacije
**I** TMDB logo i rečenica „This product uses the TMDB API but is not endorsed or certified by TMDB.“ i verzija su prikazani, nefokusabilni
**I** redovi „Keys“ i „Diagnostics“ su na dnu; Diagnostics više nije početni ekran (početni je privremeno Settings dok 2.2 ne doda Search)
**I** Back vraća na prethodni ekran.

---

## Epik 2: Pretraga i preporuke

Cilj: Aleksandar tastaturom nađe naslov ili opisom dobije 3 do 6 predloga sa razlogom; kad Claude ne radi, pretraga po naslovu radi sama i kaže zašto. Posle ovog epika TV Finder je koristan i bez glasa i bez pokretanja usluga.

### Priča 2.1: TMDB pretraga i jedan rečnik grešaka

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto). Dugme „Check“ na ekranu Keys nije napravljeno (5.6).

Kao Aleksandar, želim da aplikacija pouzdano pretražuje TMDB i da mi greške kaže običnim rečima, da nikad ne vidim tehnički kod.

**Poštuje:** AD-5, AD-10, AR-10, AR-11, FR-1, FR-12, NFR-3.

**Kriterijumi prihvatanja:**

**Dato** TMDB token sačuvan kroz `KeyStorePort`
**Kada** Amelia doda deljeni `OkHttpClient` (5 s / 15 s), `AppError` i `TmdbClient.searchMulti(text)` (`language=en-US`, `region=RS`, samo `movie`/`tv`)
**Onda** MockWebServer testovi pokazuju mapiranje iz ODLUKE §3: nema mreže → `NoNetwork`, nema ključa → `KeyMissing(TMDB)`, 401/403 → `KeyRejected(TMDB)` i `KeyStorePort` stanje `Rejected`, 429 → `RateLimited`, 5xx → `ServiceDown`, istek → `Timeout`, neispravan JSON → `BadResponse`
**I** ova priča dodaje dozvolu `INTERNET`, i od nje `checkReleaseMergedManifest` traži tačno tri dozvole iz skupa iz priče 0.2, ni više ni manje (#112, #116)
**I** adapter ne hvata `CancellationException` i ne loguje zaglavlja ni telo
**I** dugme „Check“ na ekranu Keys za TMDB radi probni poziv `configuration` i postavlja „Working“ ili „Not working“ u Settings
**I** rezultat pretrage mapira se u `TitleCard(TitleRef, naziv, godina, tip, posterPath)`.

### Priča 2.2: Ekran Search sa tastaturom i živim rezultatima

**Stanje (izmena 2):** GOTOVO U PROTOTIPU, izmenjena (0.2-proto, 0.3, 0.8). Izmene pilota: Speak uklonjen i placeholder „Type what you want to watch“ (0.8, #228); fiksno zaglavlje, gde se gleda na kartici, rangiranje (0.3, #200); prvi Back vraća u polje, drugi izlazi (0.3); dugme „Type on phone“ (2.7). Nije urađeno: `SavedStateHandle` (N2), Back tokom čekanja ne prekida upit (#194) → 5.3, 5.6.

Kao Aleksandar, želim da otkucam deo naziva i odmah vidim plakate, da poznat naslov nađem bez kucanja celog naziva.

**Poštuje:** AD-3 (deo: živa pretraga), AD-11, AD-12, UX-DR4–UX-DR6, UX-DR8, UX-DR13, FR-1, NFR-1, NFR-3.

**Kriterijumi prihvatanja:**

**Dato** `TmdbClient` iz 2.1
**Kada** Aleksandar otvori aplikaciju
**Onda** početni ekran je Search, radi samo daljinskim, fokus počinje na Speak (dugme za sada ne radi ništa; glas dolazi u Epiku 3), traka je Speak → Type → tekst upita → ⚙
**I** prazan ekran prikazuje „Say or type what you want to watch“ i ispod „Try: "Shogun" or "nešto kao Dark, ali kraće"“
**I** polje upita ne prima više od 300 znakova (AD-3, W5)
**I** OK na Type otvara sistemsku tastaturu sa postojećim tekstom; posle 3 slova i 300 ms (samo u `SearchViewModel`-u) mreža Titles se puni rezultatima TMDB-a, do 18 kartica, 6 u redu, a fokus ostaje na tastaturi
**I** Back zatvara tastaturu, fokus ide na prvu karticu ako ima rezultata, inače na Type
**I** kartica prikazuje plakat (`w342`) ili zamenu sa nazivom, naziv i red „2024 · Series“ / „2013 · Movie“; posle prvog pomeranja fokusa kartice ne menjaju redosled
**I** Back iz rezultata vraća fokus na Speak, a Back iz trake izlazi iz aplikacije bez dijaloga
**I** prazno i greške prikazuju tačan tekst iz tabele: „No titles match "xyz".“, „No internet. Check the TV's connection.“, „TMDB isn't responding. Try again in a minute.“, „Search is off: the TMDB key is missing.“ sa dugmetom „Open Settings“
**I** posle Home i povratka ekran ima isti upit, rezultate i fokus (`SavedStateHandle`)
**I** OK na kartici u ovom epiku još ne otvara ekran naslova (dolazi u 4.2) i ne ruši aplikaciju.

### Priča 2.3: Claude klijent sa strukturisanim odgovorom

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto; zahtev proveren prema API referenci, #193). Sistemski prompt pretpostavlja Srbiju (#208) i nema dugmeta „Check“ → 5.6.

Kao Aleksandar, želim da Claude moj upit pretvori u pretragu ili u predloge sa razlogom, a da nikad ne potroši preko limita, da bih dobio pametniju pretragu za predvidiv trošak.

**Poštuje:** AD-2, AD-4, AD-10, AD-12, AR-12, FR-3, NFR-4, NFR-7.

**Kriterijumi prihvatanja:**

**Dato** Anthropic ključ kroz `KeyStorePort` i `SpendGuard` iz 1.3
**Kada** Amelia doda `ClaudeClient.ask(query): Result<ClaudeAnswer, AppError>` sa `POST /v1/messages`, modelom iz podešavanja (podrazumevano `claude-haiku-5-5`), `max_tokens 2048`, statičnim sistemskim promptom iz ODLUKE §3, `output_config` sa `effort: low` i `json_schema`, bez polja `thinking` i bez `fallbacks`
**Onda** svaki poziv ide kroz `SpendGuard.reserve()`, a `settle(usage)` se zove za svaki odgovor koji ima `usage`, `release()` kad odgovora nema
**I** MockWebServer fixture-i pokazuju: `title` → 1–3 `search_queries`; `recommend` → do 6 preporuka sa razlogom na engleskom, višak odsečen, prazne odbačene; `unclear`; `refusal`, `max_tokens` i neispravan JSON → `BadResponse(ANTHROPIC)`; 401 → `KeyRejected(ANTHROPIC)`; 429 → `RateLimited`; 529 → `ServiceDown`
**I** `anthropic-version` je vrednost iz zvanične dokumentacije u trenutku implementacije, zapisana u priči sa izvorom
**I** nema `temperature`, `top_p` ni prefill-a
**I** isti testovi prolaze sa modelom `claude-haiku-5-5` i `claude-opus-5-5` u podešavanjima
**I** JVM test proverava da sistemski prompt ima najviše 6.000 znakova, a upit poslat Claude-u najviše 300 (W5)
**I** dugme „Check“ na ekranu Keys za Claude radi jeftin probni poziv kroz isti `SpendGuard` i postavlja „Working“ ili „Not working“
**I** kad `SpendGuard` odbije probni poziv (limit Off ili dostignut), poziv ne ide, stanje ključa ostaje „Saved“ (ne „Not working“), a ispod piše „Not checked: suggestions are off in Settings.“ ili „Not checked: the monthly limit is reached.“ (Murat #070, J3; tekst potvrđuje Sally).

### Priča 2.4: QueryRouter spaja TMDB i Claude i pada na pretragu po naslovu

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto; filter regiona i dostupnost za sve rezultate pre prikaza 0.3).

Kao Aleksandar, želim da rezultati stižu odmah iz TMDB-a, a Claude ih dopunjuje kad stigne, da nikad ne čekam prazan ekran zbog jednog spoljnog servisa.

**Poštuje:** AD-2, AD-3, AD-10, AR-13, FR-1, FR-2, FR-4, NFR-2.

**Kriterijumi prihvatanja:**

**Dato** `TmdbClient` iz 2.1 i `ClaudeClient` iz 2.3
**Kada** Amelia doda `QueryRouter.run(query): Flow<QueryState>` u `domain/`
**Onda** JVM testovi sa lažnim portovima pokazuju: TMDB pretraga očišćenog teksta i Claude poziv idu istovremeno, a TMDB rezultat se emituje čim stigne
**I** uvodni izrazi „pusti mi“, „nađi“, „hoću“, „play“, „find“ se skidaju pre TMDB pretrage („pusti mi Severance“ → „Severance“)
**I** `title` stavlja TMDB pogotke za Claude-ove upite na vrh, bez duplikata po `TitleRef`; `recommend` razrešava svaku preporuku preko `search/movie` ili `search/tv` (naziv + godina ±1 + tip), najviše 6 paralelno, a nerazrešene tiho izostavlja (FR-4)
**I** Claude koji ne odgovori za 12 s daje `ClaudeStatus.Unavailable(Timeout)`, a `titles` ostaju
**I** svaki uzrok (`NoNetwork`, `KeyMissing`, `KeyRejected`, `SpendLimitReached`, `LimitOff`, `ServiceDown`, `BadResponse`, `Timeout`) stiže kao `Unavailable(cause)`
**I** Claude odgovor za upit 1 koji stigne posle upita 2 se ne pojavljuje
**I** posle signala da je fokus pomeren u rezultate, kasnija emitovanja samo dodaju na kraj ili popunjuju `suggestions`.

### Priča 2.5: Predlozi na ekranu Search i poruke kad Claude ne radi [TV za T10]

**Stanje (izmena 2):** DELIMIČNO (0.2-proto). Predlozi i trake po uzroku rade; prikaz vremena za T10 i merenje T10 nisu urađeni; „try saying a title“ više ne važi bez glasa → 5.6.

Kao Aleksandar, želim da opisom dobijem red predloga sa razlogom, a kad Claude ne radi, da mi aplikacija sama pokaže pogotke po naslovu i kaže zašto, da večer ne zavisi od jednog servisa.

**Poštuje:** AD-3, AD-11, AD-12, UX-DR3, UX-DR6, UX-DR13, FR-1, FR-2, FR-3, FR-4, FR-12, NFR-2.

**Kriterijumi prihvatanja:**

**Dato** `QueryRouter` iz 2.4 i ekran Search iz 2.2
**Kada** Aleksandar potvrdi upit tasterom Search na tastaturi
**Onda** dok čeka vidi „Searching for "…"…“ sa skeletom od 6 kartica ili „Finding suggestions…“ sa skeletom od 5, a posle 4 s „Almost there.“
**I** za opisni upit vidi odeljak „Suggestions“ sa 3 do 6 kartica u jednom redu, razlog (najviše 2 reda) samo ispod fokusirane, i dugme „Search as title“ do kog se stiže strelicom gore
**I** kad rezultati stignu posle potvrde upita, fokus sam prelazi na prvu karticu
**I** kad je Claude nedostupan, iznad rezultata je traka sa tačnom rečenicom po uzroku: „Suggestions aren't working right now, so here are title matches.“, „Monthly suggestion limit reached. Title search still works.“, „Suggestions are off in Settings. Showing title matches.“, „Suggestions are off: the Claude key is missing. See Settings.“
**I** kad ni TMDB nema ništa: „No titles match "…". Suggestions aren't working, so try saying a title.“ i fokus na Speak; kad posle FR-4 ne ostane nijedan predlog: „No suggestions for that. Try saying it another way.“
**I** traka nestaje sa sledećim upitom, nije iskačući prozor i nije fokusabilna
**I** Back u bilo kom čekanju prekida zahtev, upit ostaje, fokus na Speak
**I** radi samo daljinskim, fokus posle rezultata počinje na prvoj kartici
**I** Diagnostics prikazuje za poslednji upit vreme od potvrde do prvog TMDB rezultata i do prikaza predloga (ili do pada na pretragu po naslovu), da merenje ne zavisi od štoperice
**I** T10 je izmeren na TV-u sa tim prikazom: po pet upita za naslov i pet opisnih, za Haiku 5.5 i Opus 5.5; NFR-2 je ispunjen kad je medijana pet merenja najviše 3,0 s do prvog TMDB rezultata i najviše 8,0 s do predloga; prekoračenje ide Johnu i Winstonu (Murat #070, J4).

### Priča 2.6: Region iz vremenske zone i filter „samo strimovanje“ — NOVO (izmena 2)

**Stanje:** GOTOVO U PROTOTIPU (0.3-proto, #208); na TV-u region RS iz `Europe/Belgrade` (#203).

Kao Aleksandar, želim da vidim samo ono što stvarno mogu da gledam u svojoj zemlji, i na kartici odmah gde, bez upisivanja zemlje.

**Poštuje:** FR-6, FR-17, NFR-9 (bez novog hosta). **Zašto:** #200, #202, #203.

**Kriterijumi prihvatanja:**

**Dato** `RegionPort` sa redosledom: `android.icu` `TimeZone.getRegion(zona TV-a)`, pa `Locale.country`, pa RS
**Kada** korisnik potvrdi upit
**Onda** dostupnost se učitava za sve rezultate pre prikaza (najviše 6 paralelno, keš, otkazuje se sa upitom), a rezultati i Claude predlozi prolaze filter pretplata/besplatno/sa reklamama u regionu
**I** kad je deo sakriven: „{n} more not streaming in {zemlja}“ i „Show all results“; kad je sve sakriveno: „Nothing from "{upit}" is streaming in {zemlja}.“ i isto dugme
**I** kartica pokazuje do 3 logoa usluga (instalirane prve) i red gde se gleda ili „Not streaming in {zemlja}“ (u Epiku 6 se taj tekst seli u panel naslova)
**I** Settings prikazuje region samo za čitanje sa izvorom („from TV time zone“ / „from TV language settings“ / „default“)
**I** bez IP geolokacije, nove dozvole ili hosta
**I** JVM testovi: Europe/Belgrade → RS, zona bez regiona → Locale, ništa → RS; filter; brojač sakrivenih.

### Priča 2.7: Type on phone (QR) — NOVO (izmena 2)

**Stanje:** GOTOVO U PROTOTIPU (0.8-pilot, #230); na TV-u radi sa iPhone-om (#232). Bezbednosni pregled koda: 5.1 (f).

Kao Aleksandar, želim da skeniram QR kod telefonom i na telefonu otkucam ili izdiktiram upit, jer TV nema mikrofon, a kucanje daljinskim je sporo.

**Poštuje:** FR-16, NFR-1, uslovi iz Bobyjeve bezbednosne presude #229 (ne pregovaraju se). **Zašto:** #225–#229.

**Kriterijumi prihvatanja:**

**Dato** ekran Search
**Kada** korisnik izabere „Type on phone“ (u zaglavlju, odmah desno od polja upita)
**Onda** otvara se QR prozor sa QR kodom (tiha zona 4 modula), adresom, uputom i odbrojavanjem; Back ili Close ga zatvaraju i gase server
**I** server: `java.net.ServerSocket`, samo dok je prozor otvoren i najviše 120 s, bind samo na privatnu LAN IPv4 adresu, nasumičan port 49152–65535, putanja sa 128-bitnim jednokratnim tokenom (poređenje u konstantnom vremenu), token ističe posle prvog uspešnog slanja
**I** stranica: samostalna, bez skripti i spoljnih resursa, CSP `default-src 'none'`, `no-store`, `no-referrer`, polje do 300 znakova
**I** POST sa upitom ide u isti put kao otkucan upit, prozor se zatvara; više od 300 znakova ili telo preko 4096 bajtova → 413; prazan upit → 400 i token ostaje (prihvaćeno odstupanje, Boby #231); sve ostalo → 404
**I** ključevi ne idu ovim putem; log samo port i razlog, nikad telo ni token
**I** bez nove dozvole i biblioteke; QR enkoder je Kotlin port Nayuki generatora (MIT) sa napomenom u `THIRD-PARTY-NOTICES.md`
**I** kad TV nema LAN adresu: „This TV isn't on a home network right now, so your phone can't reach it.“
**I** JVM testovi: QR bit po bit prema referentnom enkoderu, server (token, 404, 413, 400, istek, zatvaranje) na pravom soketu sa lažnim satom
**I** na TV-u: iPhone kamera čita QR sa kauča i upit stiže (TV smoke §12.1).

### Priča 2.8: Slično i dostupno — NOVO (0.13)

**Stanje:** URAĐENO (Amelia, 0.13-pilot, grana `dev/2.8-similar`); čeka pregled, Muratove scenarije i TV.

Kao Aleksandar, kad ono što tražim ne ide ni na jednoj usluzi u mojoj zemlji, želim odmah da vidim nešto slično što MOGU da gledam, umesto samo poruke.

**Poštuje:** FR-4, FR-6, FR-17, AD-4 (SpendGuard), AD-14 (bez novog hosta), AD-15 (RegionPort), NFR-4. **Zašto:** Aleksandar #286, Boby #287.

**Kriterijumi prihvatanja:**

**Dato** potvrđen upit na E1 čiji TMDB naslovi postoje, ali nijedan se ne gleda u regionu TV-a (poruka „Nothing from "{upit}" is streaming in {zemlja}.“)
**Kada** upit završi
**Onda** Claude dobija do 3 tražena naslova (naziv, godina, tip, originalni naziv) i zemlju, poseban sistemski prompt, ista šema odgovora; vraća do 12 kandidata
**I** svaki kandidat se razrešava u TMDB (naziv + godina ±1 + tip), original i duplikati se izbacuju, a ostaju SAMO oni za koje TMDB watch/providers za region kaže flatrate na usluzi iz kataloga; najviše 8, najviše 4 TMDB poziva odjednom, isti keš kao kartice
**I** ispod poruke red „Similar, streaming in {zemlja}“ sa istim karticama (značke, fokus, panel sa razlogom), fokus na prvu; „{n} more not streaming in {zemlja}“ i „Show all results“ ostaju
**I** dok traje: „Looking for something similar that streams in {zemlja}…“; Back tada prekida traženje (poruka i „Show all results“ ostaju)
**I** limit Off ili dostignut, ili nema Claude ključa: nijedan zahtev, kratka poruka („Suggestions are off in Settings, so no similar titles.“); Claude greška ili rok 12 s: „Similar titles aren't available right now.“; ništa dostupno: „Nothing similar is streaming in {zemlja} right now.“; bez pada i bez ključa u poruci
**I** E2 naslova bez usluge u regionu ima dugme „Find something similar“: vraća na E1 (naziv u traci, ista poruka i isti red), Back sa E1 ide kao i inače
**I** bez nove biblioteke, dozvole i hosta
**I** JVM testovi: filter (flatrate na podržanoj usluzi), original, najviše 8, limit Off = 0 zahteva, prazno, greška, rok na virtuelnom vremenu, Back, kasni odgovor posle novog upita, E2 ulaz; Compose UI test reda (emulator, Boby).

---

## Epik 3: Glas na srpskom

Cilj: Aleksandar pritisne Speak, kaže šta traži na srpskom i dobije isti rezultat kao da je otkucao. Počinje tek kad T6 (priča 0.7) kaže da srpski radi, ili kad Aleksandar odluči drugačije (PRD R-1).

### Priča 3.1: Panel Listening [TV]

**Stanje (izmena 2):** ODLOŽENO (#228).

Kao Aleksandar, želim da pritisnem Speak, kažem upit na srpskom i vidim tekst dok govorim, da bih znao šta je TV čuo.

**Poštuje:** AD-9, AD-11, AD-12, UX-DR3, UX-DR7, FR-13.

**Kriterijumi prihvatanja:**

**Dato** `SpeechPort` iz 0.6, ekran Search iz 2.2 i T6 koji pokazuje da srpski radi
**Kada** Aleksandar pritisne OK na Speak
**Onda** otvara se panel preko donje polovine ekrana sa „Listening…“, mikrofonom koji lagano „diše“ i delimičnim tekstom u `display` veličini, i „Press Back to cancel“
**I** pri prvom pritisku sistem traži dozvolu za mikrofon; ako je odbije: „Microphone is off for TV Finder. Turn it on in TV Settings → Apps → TV Finder → Permissions.“ i fokus na Type
**I** nije prepoznato ili tišina: „Didn't catch that. Try again or type it.“ sa dugmadima „Try again“ (fokus) i „Type“
**I** nema prepoznavanja na TV-u: „Voice search isn't available on this TV. Use the keyboard.“, fokus na Type
**I** Back tokom slušanja zatvara panel, ništa se ne šalje, fokus na Speak
**I** ako dugme mikrofona na daljinskom stigne do aplikacije (T7), sa bilo kog ekrana vraća na Search i otvara panel; ako ne stiže, ništa u UX-u od njega ne zavisi
**I** UI test sa lažnim `SpeechPort`-om pokriva sva četiri stanja, a na TV-u je proveren stvarni srpski govor.

### Priča 3.2: Glasovni upit do rezultata [TV]

**Stanje (izmena 2):** ODLOŽENO (#228).

Kao Aleksandar, želim da izgovoreni upit ode u obradu odmah i da ga mogu ispraviti tastaturom, da glas bude najkraći put do gledanja.

**Poštuje:** AD-3, AD-9, FR-13, SM-1.

**Kriterijumi prihvatanja:**

**Dato** panel iz 3.1 i `QueryRouter` iz 2.4
**Kada** prepoznavanje vrati konačan tekst
**Onda** panel se zatvara, tekst stoji u traci upita i ide u isti `QueryRouter` kao otkucan tekst (`Query.source = SPOKEN`), bez potvrde
**I** prepoznat tekst duži od 300 znakova se odseca na 300 (W5)
**I** Back tokom obrade prekida zahtev, fokus na Speak; desno na Type otvara tastaturu sa prepoznatim tekstom za ispravku
**I** na TV-u, upiti „nešto kao Dark, ali kraće“, „pusti mi Stranger Things“ i „kuća od papira“ daju predloge ili traženi naslov među prva tri; rezultat sa tačnim prepoznatim tekstom upisan je u `docs/05-test/tv-provere.md`
**I** SM-1 za glas izmeren na TV-u za tri poznata naslova (pritisci i sekunde do rezultata na ekranu Search; do pokrenute usluge se meri u 4.5).

---

## Epik 4: Naslov i pokretanje

Cilj: sa kartice Aleksandar ulazi u detalje, vidi gde se naslov gleda u Srbiji, i jednim dugmetom otvara Netflix na naslovu kad je moguće, a Max i Disney+ preko međukoraka sa nazivom za pretragu.

### Priča 4.1: Detalji i dostupnost za Srbiju [TV za T9]

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2–0.3); region iz 2.6 umesto fiksnog RS. T9 nije upisan (5.6).

Kao Aleksandar, želim da aplikacija zna na kojim uslugama je naslov u Srbiji i koje su od njih moje, da bi mi ponudila samo ono što stvarno mogu da gledam.

**Poštuje:** AD-5, AD-6, AR-11, FR-5, FR-6, FR-10.

**Kriterijumi prihvatanja:**

**Dato** `TmdbClient` iz 2.1
**Kada** Amelia doda `TmdbClient.details(TitleRef)` (jedan poziv sa `append_to_response=watch/providers,external_ids,translations`, LRU keš 50 u memoriji) i `AvailabilityResolver` u `domain/`
**Onda** detalji daju naziv, originalni naziv, naziv za Srbiju iz `translations` (`sr`), godinu, opis, broj sezona za seriju, poster i `wikidata_id`
**I** `AvailabilityResolver` iz `watch/providers.results.RS` pravi tri grupe (`flatrate`, `rent`, `buy`) i za svaku uslugu iz kataloga kaže da li je u pretplati; jedino on mapira `provider_id` u `ServiceId`
**I** prazno ili bez `RS` znači „nije dostupno u Srbiji“
**I** red „TMDB providers RS“ u Diagnostics poziva `watch/providers/movie?watch_region=RS` i `/tv` i prikazuje ID-jeve za Netflix, Max i Disney+ (T9); `ServiceCatalog` se ažurira tim vrednostima i T9 je upisan
**I** JVM testovi sa fixture-ima pokrivaju film, seriju, naslov bez RS i naslov sa varijantom provider ID-ja (npr. Netflix sa reklamama).

### Priča 4.2: Ekran Title

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2-proto; početni fokus na dugme koje otvara naslov u 0.8).

Kao Aleksandar, želim da sa kartice uđem u detalje i odmah vidim dugme za uslugu koju imam, ili jasnu poruku da naslov kod mene nije dostupan.

**Poštuje:** AD-5, AD-8, AD-11, AD-12, UX-DR3, UX-DR9, UX-DR13, FR-5, FR-6, FR-7, FR-8, NFR-3, NFR-5.

**Kriterijumi prihvatanja:**

**Dato** `AvailabilityResolver` iz 4.1 i `InstalledAppsPort` iz 0.4
**Kada** Aleksandar pritisne OK na kartici u Search
**Onda** ekran Title se otvara odmah sa plakatom, nazivom i godinom sa kartice, a ostalo stiže (opis najviše 3 reda, „2024 · Series · 2 seasons“)
**I** radi samo daljinskim, fokus počinje na prvom dugmetu za gledanje; plakat i tekst nisu fokusabilni; Back vraća na Search sa fokusom na istoj kartici
**I** dugmad postoje samo za instalirane usluge iz v1 na kojima je naslov u pretplati u RS, redom Netflix → Max → Disney+; za sada svako dugme ima oblik „Open {Service}“ sa drugim redom „You'll search for it in {Service}“, a OK još ne otvara uslugu (dolazi u 4.4)
**I** „Also on: …“ je jedan nefokusabilan red sa uslugama iz v1 koje nisu instalirane („Netflix (not installed on this TV)“) i ostalim uslugama u pretplati; „Rent: …“ i „Buy: …“ se prikazuju samo ako TMDB to vraća
**I** stanja: „None of your TV apps have this title.“ + „Available on: …“ i fokus na „Back to results“; „Not available in Serbia.“ bez dugmadi i fokus na „Back to results“; „Can't load where to watch. TMDB isn't responding.“ sa „Try again“ i „Back to results“; skelet jednog dugmeta dok dostupnost ne stigne, OK tada ne radi ništa
**I** nikad nema fokusabilnog dugmeta koje ne radi
**I** ekran nosi TMDB i JustWatch navod izvora (NFR-5)
**I** dugmad se osvežavaju kad se `StateFlow` instaliranih usluga promeni (posle `onResume`).

### Priča 4.3: Plan pokretanja i Netflix ID iz Wikidata

**Stanje (izmena 2):** GOTOVO U PROTOTIPU, izmenjena (0.3–0.7). Rok 2 s je postao 5 s, uz ponovni pokušaj do 8 s na pritisak dugmeta (0.3, #208); Max više nije uvek `Home` (4.7); `User-Agent` po pravilu Wikimedije + `Api-User-Agent` (0.7, #218, #219) — bez toga je TV dobijao 403 dok su testovi prolazili.

Kao Aleksandar, želim da aplikacija pre prikaza dugmeta zna da li će Netflix otvoriti baš taj naslov, da tekst na dugmetu kaže istinu.

**Poštuje:** AD-6, AD-7, AR-6, FR-9.

**Kriterijumi prihvatanja:**

**Dato** detalji sa `wikidata_id` iz 4.1
**Kada** Amelia doda `WikidataClient` (`wbgetclaims`, svojstvo `P1874`, opšti `User-Agent`, keš u memoriji, najviše jedan poziv po otvaranju detalja) i `LaunchPlanner` u `domain/`
**Onda** JVM testovi pokazuju: `TitleLink` nastaje samo kad je `titleLinkVerified = true` za uslugu i postoji Netflix ID; inače `Home(serviceId, searchHint = naziv)`
**I** dok Wikidata ne odgovori (najviše 2 s) plan je `Home`; Wikidata greška nikad ne ide na ekran
**I** Max i Disney+ su uvek `Home` u v1
**I** plan se ponovo računa kad se promeni skup instaliranih usluga
**I** Claude nikad ne učestvuje u izboru usluge, paketa ni linka
**I** ekran Title koristi plan: „Watch on Netflix“ za `TitleLink`, „Open {Service}“ + „You'll search for it in {Service}“ za `Home`.

### Priča 4.4: Pokretanje i međukorak Search in app [TV]

**Stanje (izmena 2):** GOTOVO U PROTOTIPU (0.2–0.4). Na TV-u viđeno: Netflix na naslovu (#204, #221), Max na naslovu (#223), Max pretraga za Dune (#211), Disney+ početni ekran. UI test sa lažnim `LauncherPort`-om ne postoji (Compose UI testova nema, 5.2).

Kao Aleksandar, želim da pritisnem dugme i stignem u uslugu, a kad se usluga otvara na početku, da pre toga krupno vidim koji naziv da potražim.

**Poštuje:** AD-7, AD-8, AD-11, UX-DR10, UX-DR13, FR-8, FR-9.

**Kriterijumi prihvatanja:**

**Dato** `LaunchPlanner` iz 4.3 i `LauncherPort` iz 0.5
**Kada** Aleksandar pritisne „Watch on Netflix“
**Onda** Netflix se otvara na naslovu; ako `launch` vrati `NeedsHome`, prikazuje se međukorak pa početni ekran Netflixa
**I** „Open {Service}“ vodi na međukorak: „{Service} opens on its home screen. Search there for:“, naziv u `display` veličini, „type: …“ bez dijakritika kad naziv ima ō, é, ć i slično, naziv za Srbiju i originalni u drugom redu kad se razlikuju
**I** međukorak radi samo daljinskim, fokus počinje na „Open {Service}“; OK otvara uslugu, Back ili dugme „Back“ vraća na Title; nema automatskog odbrojavanja
**I** po povratku iz usluge Aleksandar zatiče ekran Title tog naslova
**I** ako usluge u trenutku pritiska nema (paket ili launch namera), `launch` vraća `ServiceUnavailable` i ništa se ne otvara (W6); prikazuje se „{Service} wasn't found on this TV.“, `InstalledAppsPort` se odmah osvežava, dugme nestaje, fokus na prvo preostalo dugme ili „Back to results“
**I** UI test sa lažnim `LauncherPort`-om pokriva sva četiri ishoda: `OpenedTitle`, `OpenedHome`, `NeedsHome`, `ServiceUnavailable`
**I** dugme nikad ne završava greškom ni praznim ekranom (FR-9), provereno na TV-u za sve tri usluge.

### Priča 4.5: Provera pokretanja na uzorku naslova i merenje SM-1 [TV]

**Stanje (izmena 2):** DELIMIČNO. Viđeno: Netflix 2 naslova (Stranger Things, Friends), Max 1 (Friends), Disney+ početni ekran. Uzorak 5/3/3, SM-1 (sada preko telefona, PRD izmena 2), SM-1b i slepi test B1 ostaju; radi se posle Epika 5.

Kao Aleksandar, želim da znam za koje naslove Netflix stvarno otvara naslov, i koliko mi treba od otvaranja TV Findera do gledanja, da bismo znali da je prva verzija gotova.

**Poštuje:** AD-7, FR-9, SM-1, SM-1b, SM-2. Izvode Murat i Boby uz Aleksandra; Amelia menja samo `titleLinkVerified` u katalogu.

**Kriterijumi prihvatanja:**

**Dato** sve priče iz Epika 0–2 i 4 (i 3 ako je glas u v1)
**Kada** se na TV-u isproba Netflix na najmanje pet naslova sa Netflix ID-jem i Max i Disney+ na po tri naslova
**Onda** `docs/05-test/tv-provere.md` za svaki naslov ima ishod (otvoren naslov, početni ekran, greška usluge)
**I** `titleLinkVerified` za Netflix postaje `true` samo ako je svih pet otvorilo naslov; inače ostaje `false` i to ide Johnu kao nalaz
**I** SM-1 (glas: najviše desetak pritisaka i oko 30 s) i SM-1b (tastatura: oko 45 s) izmereni na tri poznata naslova do pokrenute usluge
**I** Bobyjev slepi test na 20 Aleksandrovih upita (Haiku 5.5 prema Opus 5.5: razlozi i srpski govor sa engleskim nazivom, #056) je urađen i upisan; Aleksandar potvrđuje ili menja podrazumevani model u podešavanjima
**I** odstupanje od SM-1 ili SM-2 ide Johnu u dnevnik pre nego što se v1 proglasi gotovom.


### Priča 4.6: Animirani splash sa Agoga znakom i spartanskom kacigom (poliranje)

**Stanje (izmena 2):** GOTOVO U PROTOTIPU, proširena (slika 0.4-pilot, zvuk 0.6-pilot). Izvučena napred odlukom #205 (pilot), trajanje 4 s (#206). Dodatni kriterijumi za zvuk su na kraju priče. TV provera R1 (OK/D-pad tokom splasha) nije zapisana → 5.4.

Kao Aleksandar, želim da se pri pokretanju TV Findera AGOGA ispiše motion grafikom i nacrta stilizovana spartanska kaciga, da aplikacija od prvog trenutka izgleda kao naša.

**Poštuje:** FR-15, BRAND.md „Splash“. **Zašto:** Aleksandar je posle splasha iz 0.1b tražio animirani splash, na kraju plana (#171, Boby #172); redosled plana se ne menja (#173). **Zavisi od:** 0.1b i Sallyne specifikacije animacije (crtež kacige kao vektorska putanja i predlog trajanja) u `docs/02-ux/`. Radi se poslednja, posle 4.5. Ne uvodi nijednu zavisnost: samo Compose koji već postoji (`Path`, `Canvas`, animacije iz Compose-a); Lottie i slične biblioteke traže Bobyjevo DA.

**Kriterijumi prihvatanja:**

**Dato** splash iz 0.1b i Sallyna specifikacija animacije
**Kada** se aplikacija pokrene hladno (`savedInstanceState == null`)
**Onda** umesto mirnog znaka iz sloja 2 (0.1b) AGOGA se ispisuje motion grafikom i crta se stilizovana spartanska kaciga, na crnoj `#000000`, belom bojom, crtano kroz Compose `Path`, bez nove biblioteke
**I** ova priča zamenjuje vreme sloja 2 iz 0.1b (500 + 200 ms) trajanjem iz Sallyne specifikacije; trajanja su i dalje imenovane konstante na jednom mestu
**I** OK preskače animaciju: splash odmah prelazi u prvi ekran, a taj pritisak se ne prosleđuje prvom ekranu (ne aktivira ništa ispod); D-pad tokom animacije se guta kao u 0.1b
**I** Back radi kao u 0.1b, a pravila „kad se prikazuje“ iz 0.1b važe nepromenjena
**I** sistemski splash (sloj 1) ostaje kakav jeste, i prelaz iz njega u animaciju nema belog ni sivog kadra
**I** JVM testovi sa lažnim satom kadrova pokrivaju tok animacije, kraj, preskakanje na OK i otkazivanje; na TV-u snimak hladnog starta na 8 fps pokazuje celu animaciju bez belog kadra, a pritisak OK je skraćuje
**I** `assembleDebug`, `testDebugUnitTest`, `checkReleaseMergedManifest` i `tools/check-secrets.py` i dalje prolaze.
**I** (izmena 2, #212–#217) zvuk po BRAND.md „Zvuk splasha (4.6)“: sintetisan u kodu (bez preuzetih fajlova i bez nove biblioteke), na media toku, vrh oko -12 dBFS, počeci vezani za konstante iz `SplashTiming`; OK utišava za 80 ms; `onStop` odmah oslobađa zvuk; samo pri hladnom startu
**I** na TV-u se udar čuje na zvučnicima i pada na otkrivanje AGOGA (bez primetnog kašnjenja).

### Priča 4.7: Max otvara naslov preko Wikidata P8298 — NOVO (izmena 2)

**Stanje:** GOTOVO U PROTOTIPU (0.3-proto; na TV-u potvrđeno u 0.7-pilot, #223).

Kao Aleksandar, želim da „Watch on Max“ otvori baš taj naslov, a kad to nije moguće, Maxovu pretragu umesto početnog ekrana, da manje kucam daljinskim.

**Poštuje:** AD-7 (izmena: Max više nije uvek `Home`), FR-9. **Zašto:** #201, #208, #223.

**Kriterijumi prihvatanja:**

**Dato** detalji sa `wikidata_id` i `WikidataClient` iz 4.3
**Kada** Wikidata ima HBO Max ID (`P8298`, oblik `movie/<uuid>` ili `show/<uuid>`; stari `series/urn:hbo:...` samo kad novog nema)
**Onda** plan je `TitleLink` na `https://play.max.com/<P8298>` sa paketom `com.wbd.stream`, a dugme kaže „Watch on Max“
**I** bez ID-ja plan je `Home` sa pretragom `https://play.max.com/search?q=<naziv>`; ako to ne prođe, launch namera; međukorak kaže „Max opens on its search screen. Search there for:“
**I** `play.max.com` je samo adresa u `VIEW` nameri, ne mrežni poziv; lista hostova (AD-14) se ne menja
**I** JVM testovi: naslov sa P8298 (Friends, Q79784) daje title link; naslov bez P8298 (Dune, Q60834962) daje search link
**I** na TV-u: naslov sa P8298 se otvara u Maxu na tom naslovu, naslov bez njega na Maxovoj pretrazi.

---

## Epik 5: Dug iz prototipa — NOVO (izmena 2)

Cilj: sve što je od #187 do #233 urađeno u prototip modu prolazi ono što je prototip preskočio: Recenzenta, Muratov gate, testove po ID-jevima iz test plana i proveru na uređaju. Kraj epika je Muratov gate „v1 iz pilota“ (PASS ili CONCERNS sa Aleksandrovim prihvatanjem). Do tada je 0.8-pilot pilot, ne v1 (PRD R-4). Prvo ide Epik 6 (#239), pa ovaj epik; priče 5.1–5.3 mogu paralelno sa Epikom 6 ako ne diraju iste fajlove.

### Priča 5.1: Pregled koda 0.2-proto do 0.8-pilot (Recenzent)

Kao Aleksandar, želim da neko ko nije pisao kod pregleda sve što je urađeno u žurbi, da greške nađemo mi, a ne korisnici javne aplikacije.

**Kriterijumi prihvatanja:**

**Dato** razlika `f2a4cde..` (pregled 0.3) do poslednjeg pilot commita, bez Epika 6
**Kada** Recenzent pregleda po oblastima: (a) mrežni adapteri TMDB/Claude/Wikidata i `AppContainer`; (b) `QueryRouter`, region i filter (2.6); (c) `LaunchPlanner`, Max link (4.7), ponovni pokušaj na pritisak; (d) ekrani E1, E2, E3, Settings, Keys; (e) splash 4.6 sa zvukom; (f) **QR server i enkoder (2.7) kao bezbednosni pregled** protiv uslova iz #229; (g) `ServiceCatalogTest` izuzetak za github.com u User-Agent-u (#220)
**Onda** nalazi su u `docs/06-pregled/review-pilot-0.8.md` sa presudom i oznakama M/N kao u ranijim pregledima
**I** svaki M nalaz dobija priču ili ispravku u 5.6 pre gate-a 5.8
**I** Boby potvrđuje bezbednosni deo (f) u dnevniku.

### Priča 5.2: Testovi po test planu za kod iz prototipa (Murat + Amelia)

Kao Aleksandar, želim da postojeći testovi nose ID-jeve iz test plana i da P0 scenariji koji nedostaju budu napisani, da znamo šta je dokazano.

**Kriterijumi prihvatanja:**

**Dato** test plan izmena 2 (`docs/05-test/test-plan.md` §12) i 167 JVM testova iz 0.8-pilot
**Kada** Murat napravi tabelu sledljivosti (scenario ID → test ili „nema“) i Amelia dopiše P0 testove koji fale
**Onda** svaki P0 scenario iz §4 i §12 ima zelen test ili zapisanu TV proveru
**I** odluka o Compose UI testovima na emulatoru (M3 iz pregleda 0.3; `ui-test-junit4` je na odobrenoj listi) je upisana kao Bobyjeva odluka u dnevniku
**I** KEY-06 (instrumentisani KeyStore) ili zapisano zašto ne
**I** nijedan test ne koristi stvarno vreme ni pravi TMDB/Anthropic/Wikidata.

### Priča 5.3: Ispravke iz pregleda 0.3 (M1–M3, N1–N4)

Kao Aleksandar, želim da nalazi iz pregleda 0.3 budu zatvoreni ili svesno odbačeni, da ne ostanu zaboravljeni ispod prototipa.

**Kriterijumi prihvatanja:**

**Dato** `docs/06-pregled/review-0.3.md` i kod posle Epika 6
**Kada** Amelia za svaki nalaz proveri da li još važi (UI je od 0.3 prepisan)
**Onda** M1 (ožičenje fokusa pod testom), M2 (jedna rekurzivna provera za `BackHandler`), M3 (neslaganje o UI testovima upisano; zabrana `ui-test` uklonjena iz ugovornog testa), N1 (blag neuspeh kad fokus ne postoji), N2 (`SavedStateHandle`: upit i fokus prežive gašenje procesa — kriterijum za 2.2), N3 (lifecycle i coroutines deklarisani u katalogu ili Bobyjeva odluka), N4 (`requestFocus` na nekomponovanom elementu u `LazyVerticalGrid` ne ruši aplikaciju) su ispravljeni sa testom ili zatvoreni zapisom „više ne važi, zato što…“
**I** svaki zatvoreni nalaz ima red u dnevniku sa brojem commita.

### Priča 5.4: Splash na TV-u: OK i D-pad ne prolaze (R1 iz 0.1b) [TV]

Kao Aleksandar, želim da pritisak OK tokom splasha samo preskoči animaciju, a nikad ne aktivira nešto na prvom ekranu.

**Kriterijumi prihvatanja:**

**Dato** release build sa splashom 4.6 i zvukom
**Kada** se na TV-u uradi hladni start (`am force-stop`) i tokom splasha pritisne OK nekoliko puta, pa D-pad dole
**Onda** splash se preskače, zvuk se utiša, fokus je na prvom elementu prvog ekrana i ništa nije aktivirano (ni „Open Keys“, ni „Type on phone“)
**I** posle pritiska samo D-pada splash traje do kraja (4 s)
**I** snimak hladnog starta na 8 fps nema beo ni siv kadar
**I** rezultat je upisan u `tv-provere.md` (R1 i N1 iz gate-a 0.1b), čime se gate 0.1b zatvara.

### Priča 5.5: Samoprovera na uređaju (pouka Wikidata 403) [TV]

Kao Aleksandar, želim da posle svake instalacije jednim prolazom vidim da TV stvarno dobija odgovore od TMDB-a, Wikidate i usluga, jer testovi sa snimljenim odgovorima nisu videli da Wikidata odbija TV (#218).

**Poštuje:** NFR-8, AD-14 (bez novog hosta i dozvole). Zamenjuje ekran Diagnostics iz 0.4/0.5 u svedenom obliku; oblik predlaže Winston, tekst Sally.

**Kriterijumi prihvatanja:**

**Dato** release build na TV-u sa unetim ključevima
**Kada** se pokrene samoprovera (red u Settings ili debug zastavica, po Winstonovoj odluci)
**Onda** za TMDB (`configuration`), Wikidata (`wbgetclaims` za poznat naslov, npr. Q79784 P1874, sa pravim User-Agent-om aplikacije) i tri usluge (instalirano da/ne) prikazuje „OK“ ili HTTP kod / razlog, bez ključa, zaglavlja i tela
**I** Claude se u samoproveri ne zove (trošak); njegov dokaz je R2 iz smoke liste
**I** samoprovera je deo smoke liste posle svake instalacije (test-plan §12.1)
**I** JVM test proverava da samoprovera koristi isti `OkHttpClient` i isti User-Agent kao aplikacija, a ne svoj.

### Priča 5.6: Sitan dug iz predaja pilota

Kao Aleksandar, želim da sve što su Amelia i Boby u pilotu označili kao „dug“ bude urađeno ili svesno odloženo.

**Kriterijumi prihvatanja (svaka stavka: urađeno sa testom, ili `odluka` u dnevniku):**

- Back tokom čekanja prekida upit, upit ostaje (#194, priča 2.5).
- Settings: „Check again“ i „Apps on this TV“ (#194, priča 1.4).
- Keys: dugme „Remove“; uputstvo bez Google TV aplikacije (adb ili „Type on phone“ ne služi za ključeve!) — tekst daje Sally.
- Dugme „Check“ za TMDB i Claude ključ (2.1, 2.3), Claude kroz `SpendGuard`.
- Claude sistemski prompt bez fiksne Srbije: region iz `RegionPort`-a (#208, NFR-7).
- Poruka „…so try saying a title“ više ne pominje govor (2.5).
- `tv-provere.md` popunjen iz dnevnika pilota: T1–T5, T8, T9 (provider ID-jevi za RS), R1–R4, sa brojevima poruka kao dokazom.
- `EXPERIENCE.md` bez Speak i „Say or type…“ (Sally; #230).
- `ARCHITECTURE-SPINE.md`: AD-7 (Max link, rokovi 5/8 s, User-Agent), AD-9 odloženo, AD-14 (lokalni QR server, `play.max.com` kao `VIEW` adresa, github.com samo u User-Agent-u), `RegionPort` (Winston).

### Priča 5.7: Pravilo za dijagnostiku na uređaju

Kao Aleksandar, želim da sledeći put kad nešto radi na laptopu a ne na TV-u tim ima siguran način da vidi šta TV radi, bez rizika da ključ završi u logu javne aplikacije.

**Kriterijumi prihvatanja:**

**Dato** iskustvo sa TVF-PLAN (0.5–0.7, #216, #230)
**Kada** Amelia doda jednu debug zastavicu za dijagnostičko logovanje (podrazumevano isključena u release buildu, uključuje se samo za tu sesiju po Bobyjevom DA)
**Onda** dijagnostički log ide samo kroz tu zastavicu sa jednim tagom po temi, nikad ključ, zaglavlje `Authorization`/`x-api-key`, telo zahteva sa ključem ni QR token
**I** JVM/statički test obara build ako se `Log.` poziv sa dijagnostičkim tagom pojavi van zastavice
**I** S1 (logcat bez ključa) prolazi posle sesije sa uključenom zastavicom
**I** pravilo je zapisano u test-plan §12.2 (Murat).

### Priča 5.8: Gate „v1 iz pilota“ (Murat)

Kao Aleksandar, želim jednu jasnu presudu kad pilot postane v1.

**Kriterijumi prihvatanja:**

**Dato** gotove priče 5.1–5.7 i Epik 6
**Kada** Murat pokrene gate iz test-plan §12.3
**Onda** `docs/05-test/gate-v1.md` ima presudu PASS, CONCERNS ili FAIL, sa dokazima (komande, testovi, TV smoke lista, pregled)
**I** CONCERNS ide Aleksandru kao `pitanje` sa listom onoga što prihvata; FAIL vraća priče vlasnicima.

---

## Epik 6: Premium izgled — NOVO (izmena 2, #236, #237, #239)

Cilj: Sallyn predlog (`docs/02-ux/premium-predlog/PREDLOG.md`, 12 tačaka) je u aplikaciji. Aleksandar ga je usvojio u celini, sa tri otvorene odluke (zlatni fokus `#E3C27A`, bez teksta ispod plakata, kadar iz filma iza teksta). **Prvi zadatak punog ciklusa** (#239). Tačne vrednosti su u `DESIGN.md` posle Sallyne izmene; priče ne ponavljaju brojeve, nego upućuju na tačke predloga. Sve priče: bez nove biblioteke, ništa ispod 14 sp, fokus i dalje tačno jedan element, pregled Recenzenta i Muratov gate (pun ciklus, ne prototip).

**Stanje:** u radu (Sally + Amelia, 2026-12-17 veče); DESIGN.md v2 usvojen (#240).

### Priča 6.1: Boje, slova, fokus i pokret (tačke 1, 2, 4, 9, 10)

**Kriterijumi:** tokeni iz DESIGN.md u temi; zlatni fokus sa sjajem i uvećanjem po tački 4 na svim fokusabilnim elementima; žuta `#FFC94D` više ne postoji u kodu; pokret 200 ms FastOutSlowIn; backdrop i panel naslova se smenjuju tek kad fokus stoji (settle iz DESIGN.md v2: 150 ms, Sally #240), bez treperenja pri brzom listanju; Titles i Recommended su po jedan vodoravni red (#240); `DesignTokensTest` ažuriran; TV smoke prolaz (§12.1) bez regresije.

### Priča 6.2: Kartica bez teksta, panel fokusiranog naslova i značke usluga (tačke 3, 6, 7)

**Kriterijumi:** kartica bez teksta ispod plakata; panel iznad reda prikazuje naziv, čipove, značke i „On Netflix and Max“ za fokusirani naslov; instalirana usluga je označena i bez boje (UX-DR14); kartica bez postera i dalje ima naziv; `contentDescription` kartice i dalje kaže naziv, godinu i gde se gleda; filter regiona i „Show all results“ (2.6) rade isto.

### Priča 6.3: Staklena traka upita preko kadra i hero ekran naslova (tačke 5, 8)

**Kriterijumi:** `backdrop_path` iz postojećih TMDB odgovora (bez novog poziva ni hosta), slika preko Coil-a; bez backdrop-a ekran ima mirnu pozadinu, ne prazno; tekst preko slike ima gradijent i čitljiv je sa 3 m; fokus na E2 i dalje počinje na dugmetu koje otvara naslov; TV smoke prolaz.

### Priča 6.4: Settings, Keys i QR prozor (tačke 11, 12)

**Kriterijumi:** grupe na karticama po tački 11; QR na beloj kartici sa tihom zonom 4 modula (iPhone kamera ga čita sa kauča — TV provera); stanje ključa i dalje nikad više od poslednja 4 znaka; sve iz 1.4 što postoji radi isto.

---

## Završna provera (korak 4)

- **Pokrivenost:** svaki FR-1 do FR-19, NFR-1 do NFR-9 i UX-DR1 do UX-DR14 ima bar jednu priču (mapa iznad); FR-13 i UX-DR7 su ODLOŽENI (#228). UX-DR1–DR3 se menjaju Epikom 6.
- **Početni šablon:** arhitektura ne navodi starter šablon; priča 0.1 pravi prazan projekat po AD-13.
- **Zavisnosti unapred:** nijedna priča ne zavisi od kasnije priče. Tri mesta gde ekran privremeno nema funkciju su namerna i rečena u kriterijumima: Speak bez glasa (2.2, glas u 3.1), kartica bez ekrana naslova (2.2, naslov u 4.2), dugme bez pokretanja (4.2, pokretanje u 4.4).
- **Adapteri:** nijedan adapter ne nastaje unapred; svaki dolazi u priči u kojoj ga prvi put koristi ekran (Diagnostics, Settings, Search ili Title).
- **Isti fajlovi u više epika:** Diagnostics dobija redove u 0.4–0.6, 0.8 i 4.1, a Settings u 1.4; to je svesno, jer su to ekrani za proveru, a ne funkcije za Aleksandra.
- **Veličina:** najveće priče su 2.2, 2.5 i 4.2 (ekrani sa mnogo stanja). Ako Amelia proceni da jedna ne staje u sesiju, deli je po stanjima i javlja Johnu u dnevniku pre rada.
