---
title: TV Finder — sledljivost testova (priča 5.2, gate G2)
author: Murat (QA)
created: 2026-12-17
baseline: aa97141 (0.9-pilot), 176 JVM testova u app/src/test + tools/tests (Python, check-secrets)
workflow: bmad-testarch-trace (faza 1: matrica; faza 2 — odluka gate-a — ide u 5.8)
inputs:
  - docs/05-test/test-plan.md (§4, §12)
  - docs/04-price/epics.md (priča 5.2)
  - docs/05-test/gate-pilot-0.8.md (M1, M2, N1)
  - KOMUNIKACIJA.md #243, #244, #246
---

# Sledljivost testova posle pilota (priča 5.2)

> Ovaj fajl je izlaz koraka G2 iz `test-plan.md` §12.3 (tamo je radni naziv bio `sledljivost-pilot.md`; Boby je tražio `trace-5.2.md`, §12.3 je usklađen).
> Testove nisam pokretao: Boby je na istom commitu (aa97141) nezavisno dobio 176/176 (#246), a ova priča ne menja kod. Status „zeleno“ ispod znači „postoji i prolazi po #246“.

## 0. Kratko

| Šta | Broj |
|---|---|
| JVM testova (`@Test` u `app/src/test`) | **176** u 24 klase |
| ...od toga vezanih za bar jedan scenario ID iz §4/§12 | **113** (64 %) |
| ...vezanih samo za FR/ugovor priče (splash 4.6, brend 0.1a, dizajn/premium FR-19, build 0.1) | **63** — to nije rupa, nego obim koji plan nije razradio po ID-u |
| Testova koji ID nose u imenu (gate §7.1 tačka 5, N1) | **3** (`FocusOrderTest.story03_uiF01/F02/F03`) + 17 Python testova `test_KEY01_*`/`test_KEY02_*` |
| P0 scenarija u §4 + §12 (bez glasa, odloženog u §12.0) | **55** |
| P0 **pokriveno** (test postoji i dokazuje tvrdnju) | **24** (44 %) |
| P0 **delimično** (test postoji, fali tačno navedena tvrdnja) | **19** (35 %) |
| P0 **nema testa** | **5** (9 %) |
| P0 **blokirano na DA** (#244: `ui-test-junit4`, preuzimanje čeka Aleksandra) | **5** (9 %) |
| P0 **samo TV**, još nije upisano u `tv-provere.md` | **2** (4 %) |

**Presuda koraka G2: NIJE ZATVOREN.** Kriterijum priče 5.2 („svaki P0 ima zelen test ili zapisanu TV proveru“) danas važi za 24 od 55. Pet rupa i devetnaest delimičnih imaju tačan opis testa u §3; to je posao Amelije (G3, test prvo). Pet blokiranih čeka jedno DA i emulator `tvfinder_tv30`.

**Vreme i pravi servisi (kriterijum 5.2 „nijedan test ne koristi stvarno vreme ni pravi TMDB/Anthropic/Wikidata“):** pravi servisi — **čisto** (svi adapteri idu na MockWebServer, nijedan test ne zna stvarnu adresu). Stvarno vreme — **6 testova ga koristi** (§4). Nijedan danas ne puca, ali to je baš vrsta testa koja jednom padne na sporom laptopu ili pod opterećenjem Mac-a (§7.1 tačka 3).

## 1. Legenda

- **Nivo:** U JVM unit · A JVM adapter (MockWebServer) · S statička provera · C Compose UI (emulator) · I instrumentisani (emulator) · TV ručno na Philipsu.
- **Status:** `POKRIVENO` · `DELIMIČNO` (fali tvrdnja iz kolone „Šta fali“) · `NEMA` · `BLOKIRANO-DA` (Compose UI / instrumentisani; čeka Aleksandrovo DA za `ui-test-junit4` + `ui-test-manifest`, #244) · `TV-ČEKA` (dokaz je samo na TV-u, nije u `tv-provere.md`) · `N/P` (ne primenjuje se u 0.9) · `*` = test postoji, ali koristi stvarno vreme (§4).
- Nazivi testova su `Klasa.metoda`, paket `rs.agoga.tvfinder…` izostavljen.

## 2. Matrica: zahtev → scenario → test → status

### 2.1 Novac: SpendGuard i Claude (FR-14, NFR-4, AD-4; R02, R03, R05)

| FR / NFR | ID | P | Nivo | Test(ovi) | Status | Šta fali |
|---|---|---|---|---|---|---|
| FR-14, NFR-4 | SG-01 | P0 | U | `SpendGuardTest.limitOffDenies` | POKRIVENO | — |
| NFR-4 | SG-02 | P0 | U | `SpendGuardTest.overLimitDenies` (samo Haiku) | DELIMIČNO | isto stanje knjige, oba modela: Opus `Denied(SpendLimitReached)`, Haiku `Granted` |
| NFR-4 | SG-03 | P0 | U | `SpendGuardTest.overLimitDenies` (granica −1.324 / −1.323 µUSD) | POKRIVENO | — |
| NFR-4 | SG-04 | P0 | U | `SpendGuardTest.concurrentReservationsCannotExceedLimitTogether` | POKRIVENO | — |
| NFR-4 | SG-05 | P0 | U | isti test (50 paralelnih Opus) | POKRIVENO | invarijanta ista; Haiku varijanta je P2 |
| NFR-4 | SG-06 | P0 | U | `bothModelsInSameMonth`, `actualCostAboveReservationIsBooked`, `unknownModelInResponseUsesMostExpensivePriceAndIsReported` (W3) | POKRIVENO | — |
| NFR-4 | SG-07 | P0 | U | `notSentCallIsReleasedAndRefusalWithUsageIsSettled`, `settleFullBooksWholeReservationAndReleaseBooksNothing` | POKRIVENO | adapterski deo za `max_tokens` je CL-08 |
| NFR-4 | SG-08 | P0 | U | `bothModelsInSameMonth` | DELIMIČNO | posle `settings.setModel(OPUS)` sledeći `reserve()` rezerviše 52.960 µUSD (sada se proverava samo zbir) |
| NFR-4 | SG-09 | P0 | U | `settleBooksIntoReservationMonthEvenAfterMidnight` (W2 = mesec rezervacije) | POKRIVENO | — |
| NFR-4 | SG-10 | P1 | U | — (`MutableClock` je uvek UTC) | NEMA | sat u `Europe/Belgrade`: 31.12. 23:30Z = 1.1. 00:30 lokalno → januar |
| FR-14 | SG-11 | P0 | U | `loweringLimitBelowSpentDeniesImmediately` | DELIMIČNO | povećanje limita odmah ponovo daje `Granted`, bez novog `refresh()` |
| NFR-4 | SG-12 | P1 | U | — | NEMA | lažni ledger broji upise; `QueryRouter` + `ClaudeClient` tok upisuje samo kroz `SpendGuard` |
| NFR-4 | SG-13 | P0 | U | `cancelledCallBooksFullReservation`* (W1 = knjiži celu rezervaciju) | POKRIVENO* | prevesti na `runTest` (§4) |
| NFR-4 | SG-14 | P1 | U/A | `answeredCallPassesQueryClippedTo300`, `QueryRouterTest.queryIsCleanedForTmdbAndClipped`, `ClaudeClientTest.requestFollowsContract`, `systemPromptFitsReservation` | POKRIVENO | — |
| NFR-4 | SG-15 | P1 | I | — | BLOKIRANO-DA | knjiga preživi novi objekat stvarnog `SettingsPort` adaptera |
| NFR-4 | SG-16 | P1 | U | `costRoundsUpToWholeMicros` | POKRIVENO | — |
| FR-3, NFR-4 | CL-01 | P0 | A | `ClaudeClientTest.requestFollowsContract` | POKRIVENO | — |
| — | CL-02 | P1 | A | `requestFollowsContract` (`x-api-key`, `anthropic-version`) | POKRIVENO | `content-type` se ne proverava (P3) |
| NFR-4 | CL-03 | P0 | A | samo Haiku | DELIMIČNO | isti ugovor tela za `claude-opus-5-5` (parametrizovano ili drugi test) |
| FR-1 | CL-04 | P1 | A | `titleIntentParsed` | POKRIVENO | — |
| FR-3 | CL-05 | P1 | A | `recommendIntentParsedDefensively` | DELIMIČNO | 7 preporuka → ostaje 6 |
| — | CL-06 | P2 | A | — | NEMA | `intent = unclear` → `ClaudeIntent.UNCLEAR` |
| FR-2 | CL-07 | P0 | A | `refusalAndBadJsonKeepUsageForSettle` | POKRIVENO | — |
| FR-2 | CL-08 | P0 | A | — | **NEMA** | §3 #1 |
| FR-2 | CL-09 | P0 | A | `refusalAndBadJsonKeepUsageForSettle` | POKRIVENO | — |
| FR-12 | CL-10 | P0 | A | `unauthorizedMarksKeyRejected` (401) | DELIMIČNO | 403 → isto `KeyRejected(ANTHROPIC)` i `Rejected` u `KeyStorePort` |
| NFR-3 | CL-11 | P1 | A | `overloadedIsServiceDown` (529) | DELIMIČNO | 429 → `RateLimited`, 500 → `ServiceDown`, 400 → `BadResponse` |
| NFR-3 | CL-12 | P1 | A/U | domen: `notSentCallIsReleased…` | DELIMIČNO | adapter: ugašen server → `NoNetwork`, `maybeReachedServer=false` |
| NFR-4 | CL-13 | P0 | U | — | **NEMA** | §3 #2 |
| FR-2 | CL-14 | P0 | A/U | ruter: `QueryRouterTest.claudeDeadlineGivesTimeoutAndKeepsTmdbTitles`*; knjiženje: SG-13 | DELIMIČNO | adapter: `SocketPolicy.NoResponse` (ili zakašnjelo telo) → `Timeout(ANTHROPIC)`, `maybeReachedServer=true`, bez `usage` |
| — | CL-15 | P1 | U | posredno `cancelledCallBooksFullReservation` (otkazivanje izlazi kao `null`, ne kao `AppError`) | DELIMIČNO | direktno: `ClaudeClient.ask` otkazan → `CancellationException`, ne `ClaudeReply.Failed` |
| — | CL-16 | P1 | — | — | N/P | dugme „Check“ ne postoji u 0.9 |

### 2.2 Pretraga i pad bez Claude-a (FR-1, FR-2, FR-3, FR-4; R06, R07)

| FR | ID | P | Nivo | Test(ovi) | Status | Šta fali |
|---|---|---|---|---|---|---|
| FR-2 | QR-01 | P1 | U | — | NEMA | redosled emitovanja: stanje sa TMDB `titles` stiže pre stanja sa Claude odgovorom |
| FR-1 | QR-02 | P1 | U | `queryIsCleanedForTmdbAndClipped` („pusti mi“, „find“) | DELIMIČNO | „nađi“, „hoću“, „play“ |
| FR-1 | QR-03 | P1 | U | `titleIntentPutsClaudeHitsOnTopWithoutDuplicates`* | POKRIVENO* | — |
| FR-2 | QR-04 | P0 | U | `claudeDeadlineGivesTimeoutAndKeepsTmdbTitles`* | POKRIVENO* | prevesti na `runTest` + `advanceTimeBy(12_000)` sa stvarnim rokom iz koda |
| FR-2 | QR-05 | P0 | U | `claudeUnavailableFallsBackToTitleSearch` (SpendLimitReached), `claudeDeadline…` (Timeout) | DELIMIČNO | §3 #6 |
| FR-2, NFR-4 | QR-06 | P0 | U | `claudeUnavailableFallsBackToTitleSearch` (lambda vraća grešku; `SpendGuard` nije u lancu) | DELIMIČNO | pokriva se istim testom kao CL-13 |
| FR-2, NFR-3 | QR-07 | P0 | U | — | **NEMA** | §3 #3 |
| FR-3, FR-4 | QR-08 | P0 | U | `recommendationsResolveByYearPlusMinusOneAndDropMisses` | DELIMIČNO | 7+ preporuka → najviše 6 `search` poziva (lažni TMDB broji pozive i maksimalnu istovremenost) |
| FR-1 | QR-09 | P0 | U | posredno `ScreenViewModelsTest.search_claudeDownStillShowsTitlesWithNoticeAndDropsForeignQueryId` | DELIMIČNO | §3 #7 |
| FR-1 | QR-10 | P1 | U | `search_claudeDownStillShows…DropsForeignQueryId` | POKRIVENO | — |
| FR-19 | QR-11 | P1 | U | — | NEMA | posle fokusa u rezultatima redosled postojećih kartica isti, nove samo na kraj (važi i za jedan red, premium v2) |
| FR-1, NFR-4 | QR-12 | P0 | U | `QueryRouterTest.liveSearchNeverCallsClaude` | DELIMIČNO | §3 #8 |
| — | QR-13 | P2 | — | — | N/P | glas odložen (§12.0) |
| NFR-7 | ERR-01 | P1 | U | posredno `Story03UiContractTest.story03_textsComeFromStringsXmlInEnglish` | DELIMIČNO | prolaz kroz svaku vrednost `AppError` × `Backend` → `SearchNotice`/`SearchFailure` → postoji `R.string` i tekst je iz `EXPERIENCE.md` |

### 2.3 Usluge, region i pokretanje (FR-6, FR-7, FR-8, FR-9, FR-10, FR-17; R08, R09, R14, R20, R25)

| FR | ID | P | Nivo | Test(ovi) | Status | Šta fali |
|---|---|---|---|---|---|---|
| FR-7 | MAN-01 | P0 | S | `ServiceCatalogTest.manifestQueriesMatchCatalogExactly` | POKRIVENO | — |
| FR-10 | MAN-02 | P1 | S | — | NEMA | `com.netflix.ninja`, `com.wbd.stream`, `com.disney.disneyplus` u `src/main/java` samo u `ServiceCatalog` (Services.kt) |
| FR-7, AD-14 | MAN-03 | P0 | S | `Story01BuildContractTest.story01_manifestRequestsOnlyApprovedPermissions`, `…DisablesBackupAndCleartext`, `…noBackupAndNoDeviceTransfer`, `Story02….mergedManifestCheckRejectsCleartextConfigAndDebuggable`, `PhoneInputAndTitleFocusTest.phoneButtonSitsNextToQueryAndThereIsNoMic` | DELIMIČNO | §3 #9 |
| AD-14 | MAN-04 | P1 | S | `ServiceCatalogTest.onlyApprovedHosts`, `lanServerIsTheOnlyComposedAddressAndStaysLocal` | POKRIVENO | — |
| FR-10 | MAN-05 | P0 | TV | pilot: dnevnik (#221, #223, #211), ne `tv-provere.md` | TV-ČEKA | T2 / smoke 6–8 upisani u `tv-provere.md` (M1, 5.6) |
| FR-6 | AV-01 | P0 | U/A | `TitleLinkFixturesTest.strangerThingsTv66732…` (tv), `duneMovie438631…` (film) | POKRIVENO | — |
| FR-5 | AV-02 | P1 | A | `TmdbClientTest.detailsParseProvidersRsTranslationAndWikidata` (`number_of_seasons`) | POKRIVENO | — |
| FR-6 | AV-03 | P0 | A | `TmdbClientTest.detailsWithoutRsAreNotAvailableInSerbia` | POKRIVENO | — |
| FR-6 | AV-04 | P1 | U | — | NEMA | `RS` postoji, a liste prazne → „nije dostupno“, ne pad |
| FR-6 | AV-05 | P0 | A | `detailsParseProvidersRs…` (1796 → NETFLIX) | POKRIVENO | — |
| FR-6 | AV-06 | P1 | U | `ScreenViewModelsTest.title_buttonsOnlyForInstalledV1Services…` (SkyShowtime u „Also on“), `ResultsFeedbackTest.providerLine_…` | POKRIVENO | — |
| FR-6 | AV-07 (redosled flatrate→rent→buy) | P1 | U | — | NEMA | `AvailabilityResolver.resolve` redosled grupa |
| FR-9 | LP-01 | P0 | U | `strangerThingsTv66732_planIsNetflixTitleLink`, `title_buttonsOnly…` | DELIMIČNO | negativ: Netflix bez P1874 → `Home(NETFLIX, searchHint = naziv)`; i `titleLinkVerified=false` → `Home` čak i sa ID-jem |
| FR-9 | LP-02 (izmena §12.0) | P0 | U | `duneMovie438631…` (Max bez ID → pretraga; Disney `searchUri == null` preko `homePlan`) | DELIMIČNO | `planner.plan(DISNEY_PLUS, details sa Q-ID)` → `Home`, Wikidata se **ne zove** za Disney+ |
| FR-9 | LP-03 | P1 | U | `pressRetry_slowWikidataStillOpensTitleLink`* | POKRIVENO* | stvarni rokovi 5 s / 8 s (`SCREEN_DEADLINE_MS`, `PRESS_DEADLINE_MS`) pod virtuelnim vremenom |
| FR-9 | LP-04 | P1 | U/A | `WikidataClientTest.missingClaimOrErrorIsNull` (adapter) | DELIMIČNO | plan: Wikidata 429/5xx/loš JSON → `Home`, bez greške na ekranu |
| FR-7, FR-8 | LP-05 | P0 | U | — | **NEMA** | §3 #4 |
| FR-9 | LP-06 | P1 | U/A | `WikidataClientTest.readsP1874AndCaches` (URI, extra `source="30"`) | POKRIVENO | — |
| — | LP-07 | P1 | review | — | N/P za JVM | ide u pregled 5.1 (konstruktor `LaunchPlanner` bez Claude porta) |
| FR-9 | LN-01 | P0 | I | — | BLOKIRANO-DA | `TitleLink` za neinstaliran paket → `ActivityNotFoundException` uhvaćen → `NeedsHome` |
| FR-9 | LN-02 (W6 rešen: `ServiceUnavailable`) | P0 | I | — | BLOKIRANO-DA | `Home` za neinstaliran paket → `ServiceUnavailable`, bez rušenja |
| FR-9 | LN-03 | P0 | C | VM deo: `title_buttonsOnly…needsHomeGoesToSearchInApp` | BLOKIRANO-DA | ekran: E3 „Search in app“ → „Open {Service}“ → `launch(Home)` |
| FR-9 | LN-04 | P1 | C | — | BLOKIRANO-DA | poruka „{Service} wasn't found on this TV.“ + fokus; VM deo za `ServiceUnavailable` takođe **NEMA** (U, može odmah) |
| FR-9 | WD-01…04 | P1 | A | `readsP1874AndCaches`, `missingClaimOrErrorIsNull` | POKRIVENO | „jedan poziv po otvaranju detalja“ (P3) |
| FR-9 | WD-05 | P0 | A | `userAgentFollowsWikimediaPolicy`, `forbiddenIsNeverCachedAsNoId` | POKRIVENO | napomena N-b u §5 |
| FR-9 | WD-06 | P1 | U | `pressRetry_slowWikidataStillOpensTitleLink`* | POKRIVENO* | — |
| FR-9 | MX-01 | P0 | U | `maxIdParser_prefersNewMovieShowForm` (parser + URI) | DELIMIČNO | §3 #10 |
| FR-9 | MX-02 | P1 | U | `duneMovie438631_noMaxId_maxGoesToSearchLink` | POKRIVENO | — |
| FR-17 | RG-01 | P1 | U | `ResultsFeedbackTest.region_timeZoneFirst_thenLocale_thenRs` | POKRIVENO | — |
| FR-17 | RG-02 | P0 | U | `regionFilter_hidesRentOnlyAndUnavailable_showAllRestores`, `providerLine_…` (ads) | DELIMIČNO | §3 #11 |
| FR-17 | RG-03 | P1 | U/C | VM: `regionFilter_…` (`NothingStreaming`, `hiddenCount`) | DELIMIČNO / ekran BLOKIRANO-DA | tekst „Nothing from … is streaming in …“ i broj na ekranu |
| FR-17 | RG-04 | P2 | U | `regionFilter_…` (`reduce(showAll=true)`) | DELIMIČNO | VM: „Show all results“ ne zove `runQuery`/TMDB ponovo |

### 2.4 Ključ i bezbednost (FR-11, FR-12, AD-1, AD-14; R01, R22, R24, R26)

| FR | ID | P | Nivo | Test(ovi) | Status | Šta fali |
|---|---|---|---|---|---|---|
| FR-11 | KEY-01 | P0 | S | `tools/tests/test_check_secrets.py` `test_KEY01_*` (7) + review N1–N3, S2 | POKRIVENO | Python, nije u 176; pokreće se uz gate |
| FR-11 | KEY-02 | P0 | S | `test_KEY02_*` (5), `Story02ReleaseContractTest.story02_noBuildConfigFields`; `check-secrets --apk` (Boby #246) | POKRIVENO | — |
| FR-11 | KEY-03 | P0 | A | `requestFollowsContract`, `searchMultiKeepsMoviesAndTvAndSendsBearer` (ključ JESTE u zaglavlju) | DELIMIČNO | §3 #12 |
| FR-11 | KEY-04 | P0 | A | — | **NEMA** | §3 #5 |
| FR-11 | KEY-05 | P1 | A | — (samo komentar u `Http.kt`) | NEMA | `Http.client().interceptors` i `.networkInterceptors` prazni |
| FR-11 | KEY-06 | P0 | I | — | BLOKIRANO-DA | §3 „Blokirano“ |
| FR-11 | KEY-07 | P0 | C | VM: `ScreenViewModelsTest.keys_saveClearsInputsAndNeverPrintsThem` | BLOKIRANO-DA | Compose stablo Keys + Settings: nijedan čvor sa više od 4 poslednja znaka |
| FR-11 | KEY-08 | P1 | C | — | BLOKIRANO-DA | polje > 200 znakova; „Remove“ → „Missing“ |
| FR-11 | KEY-09 | P0 | TV | — | TV-ČEKA | smoke korak 12 (S1) |
| FR-11 | KEY-10 | P1 | U+S | `ResultsFeedbackTest.keyShape_rejectsTruncatedOrCapitalizedKeys`; `check-secrets --apk` | POKRIVENO | — |
| FR-12 | (bez ID) | — | A/U | `ClaudeClientTest.missingKeyIsNotSent`, `TmdbClientTest.missingKeyNeverCallsServer`, `TmdbClientTest.unauthorizedMarksKeyRejected`, `ScreenViewModelsTest.search_missingKeysShowPrompt…` | POKRIVENO | — |
| FR-16 | PH-01 | P0 | U | `tokenIs128RandomBitsAsHex`, `everythingElseIs404` | POKRIVENO | konstantno vreme poređenja nije merljivo testom; ide u 5.1(f) |
| FR-16 | PH-02 | P0 | U | `bodyLimitIs300Characters`, `headerSizeIsLimited`, `everythingElseIs404`, `postDeliversQueryFromFormOrPlainText` | POKRIVENO | — |
| FR-16 | PH-03 | P0 | U | `serverServesPageThenOneSubmitThenStops`, `submitAfterCloseIsNotDelivered`, `expiredTokenIs404EvenOnTheRightPath` | POKRIVENO | — |
| FR-16 | PH-04 | P0 | U | `serverStopsAfter120sOnTheFakeClock`*, `closeStopsOnceAndFreesThePort`, `PhoneInputAndTitleFocusTest.countdownTicksAndClosesAt120s`, `closeAndServerEndCloseTheOverlay` | POKRIVENO* | `Thread.sleep(100)` (§4) |
| FR-16 | PH-05 | P0 | U+S | `lanAddressIsSiteLocalIpv4PreferringWlanAndEth`, `ServiceCatalogTest.lanServerIsTheOnlyComposedAddressAndStaysLocal`, `noLanAddressShowsUnavailable` | POKRIVENO | — |
| FR-16 | PH-06 | P1 | U | `getWithTokenServesSelfContainedPage` (CSP, `no-store`, bez skripti) | DELIMIČNO | zaglavlje `Referrer-Policy: no-referrer` (postoji u kodu, test ga ne traži) |
| FR-16 | PH-07 | P0 | U | `serverServesPageThenOneSubmitThenStops` (log bez tokena i upita, samo put uspeha) | DELIMIČNO | §3 #13 |
| FR-16 | PH-08 | P1 | U | `QrCodeTest` (7 testova) | POKRIVENO | — |

### 2.5 Splash, brend, izgled, fokus (FR-15, FR-18, FR-19, NFR-1, NFR-7; R21, R27)

| FR | ID | P | Nivo | Test(ovi) | Status | Šta fali |
|---|---|---|---|---|---|---|
| FR-18 | SP-01 | P0 | U + TV | U: `SplashTimingTest.okAndDpadSwallowedWhileSplashActive`, `story46_okSkipsAndIsNeverForwarded`, `story46_dpadSwallowedButDoesNotSkip`, `story46_missedKeyUpDoesNotEatNextPress`, `story46_backAndOtherKeysForwardedExactlyOnce`, `backAndVolumeNeverSwallowed`, `SplashLoopTest.story46_okSkipEndsSplashOnNextFrame` | DELIMIČNO (U zeleno, **TV-ČEKA**) | smoke korak 1 na Philipsu (M3, priča 5.4) |
| FR-18 | SP-02 | P2 | U | `SplashSoundTest` (8) | POKRIVENO | `deterministicAndFast` meri stvarno vreme (§4) |
| FR-18 | (bez ID, ugovor 0.1b/4.6) | — | U/S | `SplashTimingTest` ostalih 8, `SplashLoopTest` ostalih 6, `Story01bSplashContractTest` (6) | zeleno | — |
| FR-15 | (bez ID, 0.1a) | — | S | `Story01aBrandContractTest` (7) | zeleno | — |
| NFR-1 | UI-F01…F03 (logika) | P1 | U | `FocusOrderTest` (7), `AppViewModelTest` (5), `Story03UiContractTest.story03_focusOnlyAfterSplash…`, `…backOnlyThroughStack…`, `PhoneInputAndTitleFocusTest.titleInitialFocusPrefersButtonThatOpensTheTitle`, `ResultsFeedbackTest.focus_upFromFirstResultRow…` | POKRIVENO (logika) | — |
| NFR-1 | UI-F01…F06 (ekran, D-pad kroz `performKeyInput`) | P1 | C | — | BLOKIRANO-DA | — |
| NFR-1, NFR-7, FR-19 | (bez ID: tokeni, ≥ 14 sp, tekstovi iz `strings.xml`, `contentDescription`) | — | U/S | `DesignTokensTest` (7), `Story03UiContractTest` ostalih 5, `PremiumDesignContractTest` (7) | zeleno | — |
| FR-14 | UI-E01…E04 | P1 | C | VM: `ScreenViewModelsTest.settings_limitStepsAndMoney` | BLOKIRANO-DA (ekran) | VM deo pokriven |
| FR-1/2/3 | UI-S01…S12 | P1–P2 | C | VM: `search_claudeDownStillShows…`, `search_missingKeys…`, `regionFilter_…` | BLOKIRANO-DA (ekran) | — |
| FR-5, FR-8 | UI-T01…T07 | P1 | C | VM: `title_buttonsOnly…` | BLOKIRANO-DA (ekran) | — |
| FR-1 | (bez ID: rangiranje naslova #200) | — | U | `ResultsFeedbackTest.ranking_exactThenPrefixThenRest_noiseDropped` | zeleno | predlog: novi ID **QR-14** u sledećoj izmeni plana |

### 2.6 Build i release (AD-13; R13, R15)

| Šta | ID | Test(ovi) | Status |
|---|---|---|---|
| Okvir builda, verzije, repozitorijumi | gate 0.1 (bez ID) | `Story01BuildContractTest` 7 od 10 (`leanback`, `debugBuildHasOwnIdAndName` = W7, `sdkLevelsMatchAd13`, `versionsLiveOnlyInVersionCatalog`, `kotlinAndroidPluginIsNotUsed`, dva za repozitorijume) | zeleno |
| Release potpis, R8, `versionCode` | R13/R15, REL-04 preduslov | `Story02ReleaseContractTest` 7 od 9 | zeleno |
| REL-01…REL-04 | TV | smoke koraci 2, 4, 6, 11 | TV-ČEKA (upis u `tv-provere.md`) |

## 3. P0 testovi koje treba napisati (G3, Amelia, test prvo)

Redosled je po riziku. Svaki novi test nosi ID u imenu (`CL08_maxTokensIsBadResponseAndKeepsUsage`). Sve na JVM-u, bez stvarnog vremena (`runTest`, `StandardTestDispatcher`, `advanceTimeBy`) i bez pravih servisa.

**Nema testa (5):**

1. **CL-08** · A · `ClaudeClientTest` — MockWebServer 200 sa `stop_reason = "max_tokens"` i `usage` → `ClaudeReply.Failed(BadResponse(ANTHROPIC))`, `usage` nije `null` (`inputTokens`, `outputTokens` iz odgovora), `maybeReachedServer = true`. Pa preko `GuardedClaude`: knjiga = `settle(usage)`, ne `settleFull`.
2. **CL-13** (zatvara i **QR-06**) · U · `SpendGuardTest` ili novi `GuardedClaudeTest` — `RecommendationPort` lažnjak broji pozive. (a) `SpendLimit.Off` → `ask()` = `Err(LimitOff)`, broj poziva porta 0, knjiga prazna, `reservedMicros == 0`. (b) knjiga na `limit − 1.323` → `Err(SpendLimitReached)`, 0 poziva. (c) `QueryRouter` sa pravim `GuardedClaude` iz (a): TMDB `titles` stižu, `claude = Unavailable(LimitOff)`.
3. **QR-07** · U · `QueryRouterTest` — lažni TMDB vraća `Err(NoNetwork)` (pa posebno `Err(ServiceDown(TMDB))`), Claude vraća `Err(...)`: tok se **završava** (`toList()` pod `runTest` bez `withTimeout`), poslednje stanje `tmdbDone = true`, `titles` prazno, TMDB greška vidljiva u stanju (`tmdbError` ili ekvivalent); `SearchViewModel.reduce` daje `SearchPhase.Failed`, ne `Loading`.
4. **LP-05** · U · `ScreenViewModelsTest` (ili `TitleViewModelTest`) — `InstalledAppsPort` sa `MutableStateFlow(setOf(NETFLIX, MAX))`; posle prvog crtanja `installed.value = setOf(NETFLIX)` → dugme za Max nestaje, Max ide u „Also on“ sa `notInstalled = true`; vraćanje Max-a → dugme se vraća sa novim planom. Bez novog TMDB poziva.
5. **KEY-04** · A · novi `KeyLeakTest` — lažni ključ jedinstvenog oblika (`test-anthropic-key-NOTREAL-0000WXYZ`, `test-tmdb-token-NOTREAL-0000ABCD`, §4.6). Za svaki odgovor iz tabele grešaka (401, 403, 429, 500, 529, loš JSON, ugašen server, istek) oba klijenta: `AppError.toString()`, `ClaudeReply.toString()`, svaki uhvaćen izuzetak (`message`, `stackTraceToString()`) i `QueryState.toString()` **ne sadrže** ključ ni nijedan njegov podniz duži od 4 znaka (`"0000WXYZ"` ne, `"WXYZ"` sme).

**Delimično, P0 — fali tačno ovo (14 sa jasnom tvrdnjom; ostalih 5 delimičnih P0 su SG-02/08/11 i CL-03/10, jedna linija svaki, u tabeli §2.1):**

6. **QR-05** · U — parametrizovano kroz `NoNetwork`, `KeyMissing(ANTHROPIC)`, `KeyRejected(ANTHROPIC)`, `RateLimited`, `ServiceDown`, `BadResponse`, `Timeout`, `SpendLimitReached`, `LimitOff`: `claude == Unavailable(cause)` sa **tim** uzrokom i TMDB `titles` netaknute.
7. **QR-09** · U · `SearchViewModel` pod `runTest` — `runQuery` za upit 1 emituje Claude stanje posle `delay(5_000)`, upit 2 se pošalje posle 1 s; posle `advanceUntilIdle()` u stanju nema ništa od upita 1 (`flatMapLatest`), i to bez oslanjanja na `queryId` filter (QR-10 je odvojen).
8. **QR-12** · U · `SearchViewModel` pod `runTest` — kucanje „da“ → 0 poziva `live`; „dar“ + `advanceTimeBy(299)` → 0; `+1` → tačno 1; „d“,„da“,„dar“,„dark“ u razmaku od 100 ms → jedan poziv sa „dark“; `GuardedClaude`/`SpendGuard.reserve()` lažnjak: 0 poziva.
9. **MAN-03** · S — `Story01BuildContractTest.story01_manifestRequestsOnlyApprovedPermissions` i `CheckMergedManifestTask` (`app/build.gradle.kts`, red ~104) i dalje **dozvoljavaju `RECORD_AUDIO`**, a §12.0 kaže da ga sada obara. Apk danas ima samo `INTERNET` (#246), ali provera ne bi pala da se vrati. Zahtev: dozvoljeno = `{INTERNET}` u izvornom i `{INTERNET, <applicationId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION}` u spojenom; test sa `RECORD_AUDIO` u privremenom manifestu → provera pada. (Izmena koda builda — Amelia; ja ga ne menjam.)
10. **MX-01** · U · `TitleLinkFixturesTest` — Wikidata lažnjak vraća `P8298 = show/<uuid>` za Q-ID naslova na Max-u; `planner.plan(MAX, details)` = `TitleLink(MAX, "https://play.max.com/show/<uuid>", …)` i `ServiceCatalog` paket za MAX = `com.wbd.stream`. I: vrednost sa `../` ili `urn:` oblikom → `Home` sa pretragom.
11. **RG-02** · U — (a) `free` i `ads` u regionu se računaju kao „streaming“ i ne skrivaju se; (b) Claude predlozi (`suggestions`) prolaze isti filter: predlog samo sa `rent` je sakriven i ulazi u `hiddenCount`.
12. **KEY-03** · A — u `ClaudeClientTest` i `TmdbClientTest`: `req.url.toString()` i `req.body.utf8()` **ne sadrže** ključ; ključ je samo u `x-api-key` / `Authorization`. Isto za `WikidataClient` (ne sme da nosi nijedan ključ ni u zaglavlju).
13. **PH-07** · U — svi putevi kraja servera (`TIMEOUT`, `CLOSED`, `FAILED`), 404 sa pogrešnim tokenom, 413 i 400: nijedna linija `log` lambde ne sadrži token, upit, telo ni deo putanje posle `/t/`. Plus statički: `PhoneInputAdapter` prosleđuje `log` samo u tagovani `Log` iza zastavice (veza sa 5.7).
14. **LP-01** · U — (a) Netflix bez P1874 → `Home(NETFLIX, searchHint = naziv)`; (b) katalog sa `titleLinkVerified = false` za Netflix i ID iz Wikidata → `Home` (lažni katalog ili parametar).
15. **LP-02** · U — `planner.plan(DISNEY_PLUS, details sa wikidataId)` → `Home(DISNEY_PLUS, …, searchUri = null)` i lažni Wikidata port sa **0** poziva.
16. **CL-14** · A — MockWebServer bez odgovora (ili `bodyDelay` veći od roka) i klijent sa kratkim `readTimeout` → `Failed(Timeout(ANTHROPIC))`, `maybeReachedServer = true`, `usage == null`; preko `GuardedClaude` → `settleFull` (W1).
17. **QR-08** · U — 8 preporuka → najviše 6 `search` poziva; lažni TMDB meri maksimalnu istovremenost (≤ 6).
18. **SP-01 (TV deo)** — nije test koda: smoke korak 1 u `tv-provere.md` (priča 5.4).

**Samo TV, upisati (2):** MAN-05 (smoke 6–8 / T2) i KEY-09 (smoke 12). Oba u prvoj sesiji posle Epika 6.

## 4. Testovi koji koriste stvarno vreme (prevesti na virtuelno, P1, G3)

| Test | Šta je stvarno | Predlog |
|---|---|---|
| `QueryRouterTest.claudeDeadlineGivesTimeoutAndKeepsTmdbTitles` | rok 50 ms, `delay(60_000)` pod `runBlocking` | `runTest`; rok iz koda (12 s) + `advanceTimeBy` |
| `QueryRouterTest.titleIntentPutsClaudeHitsOnTopWithoutDuplicates` | `delay(20)` | `runTest` |
| `SpendGuardTest.cancelledCallBooksFullReservation` | `withTimeoutOrNull(50)` stvarno | `runTest` + `advanceTimeBy` |
| `TitleLinkFixturesTest.pressRetry_slowWikidataStillOpensTitleLink` | `delay(500)`, rok 50 ms, `Dispatchers.Default`, petlja `delay(20)` | `TestScope` kao u `PhoneInputAndTitleFocusTest`; rokovi 5 s / 8 s iz `LaunchPlanner` |
| `PhoneInputServerTest.serverStopsAfter120sOnTheFakeClock` | `Thread.sleep(100)` da proveri „još radi“ | izložiti jedan „tick“ (`pollOnce()`) ili ostaviti uz zapis; pravi soket je u redu |
| `SplashSoundTest.deterministicAndFast` | `System.nanoTime()` prag brzine | prag je merenje performansi, ne ispravnosti; ili izbaciti prag ili ga držati velikodušnim i zapisati |

`runBlocking { withTimeout(5_000) { … } }` u adapterskim testovima je samo osigurač protiv zaglavljivanja, ne merenje vremena — u redu.

## 5. Blokirano na DA (#244) i KEY-06

- **Compose UI (C):** UI-F01…F06 (ekranski deo), UI-S01…S12, UI-T01…T07, UI-E01…E04, KEY-07, KEY-08, LN-03, LN-04, RG-03 (ekran). Boby je dao CTO DA za `androidx.compose.ui:ui-test-junit4` + `ui-test-manifest` (BOM 2026.12.00, samo `androidTest`/`debug`, emulator `tvfinder_tv30`); preuzimanje čeka Aleksandrovo DA. Ovo nisu rupe u radu tima, nego čekanje na odluku.
- **Instrumentisani (I):** KEY-06, SG-15, LN-01, LN-02. U projektu danas **nema** `testInstrumentationRunner` ni `androidx.test` zavisnosti. `ui-test-junit4` tranzitivno donosi `androidx.test` (core, ext-junit, espresso-core → runner); Boby neka to potvrdi u istom DA, da ne bude drugog preuzimanja. Ako runner ne stigne tranzitivno, treba posebno DA.
- **KEY-06 (kriterijum 5.2):** radi se na emulatoru `tvfinder_tv30` čim stigne DA, u istom paketu sa LN-01/LN-02: sačuvaj → novi objekat adaptera → pročitaj; obriši → `Missing`; pokvaren šifrat (ručno izmenjen `SharedPreferences` unos) → `Missing`, bez izuzetka. **Do tada** jedini dokaz je smoke korak 11 (ključevi preživeli `adb install -r`), koji pokazuje čuvanje, ali ne i put pokvarenog šifrata. Ako Aleksandar kaže NE za preuzimanje, KEY-06 ostaje TV-only i to upisujem kao prihvaćen rizik u gate 5.8.

**Napomene van P0:**
- N-a. Konvencija lažnih ključeva (§4.6) se ne poštuje svuda: `ClaudeClientTest` koristi `test-key-NOTREAL`, `TmdbClientTest` `test-token-NOTREAL`. Za KEY-04 je potreban jedinstven sufiks (`0000WXYZ`), da test podniza ima smisla.
- N-b. `Http.USER_AGENT` je zakucan na `TVFinder/0.7`, a aplikacija je 0.9; `userAgentFollowsWikimediaPolicy` zaključava baš taj string. Pravilo Wikimedije traži tačan identitet klijenta; predlog za 5.6: verzija iz `BuildConfig.VERSION_NAME`, test proverava oblik (regex), ne broj.
- N-c. LN-04 ima i JVM deo koji ne čeka DA: `TitleViewModel` posle `LaunchOutcome.ServiceUnavailable` → poruka, `installed.refresh()`, dugme nestaje, fokus na sledeće dugme ili „Back to results“.
