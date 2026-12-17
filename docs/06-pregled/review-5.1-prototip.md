# Code review: priča 5.1, kod iz prototip moda (pilot 0.2 do 0.9)

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** `main` na `ccd696c` (0.9-pilot, posle `aa97141`): `domain/`, `data/` (keys, settings, tmdb, claude, wikidata, net), `di/AppContainer.kt`, `platform/` (packages, launcher, region, phoneinput), `ui/`, `Splash*`, `util/qr`, `proguard-rules.pro`, manifest. Oblasti (a) do (g) iz priče 5.1.
- **Mereno protiv:** priča 5.1 u `docs/04-price/epics.md`, Bobyjevi bezbednosni uslovi za QR (#229) i Amelijina predaja (#230), AD-1, AD-4 (W1 do W5), AD-7, AD-10, AD-14, Muratov gate `docs/05-test/gate-pilot-0.8.md` (N4). Cene modela proverene prema Anthropic referenci (Haiku 5.5: 0,10/0,50 USD po MTok za upit do 100K, Opus 5.5: 4/20 USD); tabela `DefaultPrices` se slaže.
- **Način:** čitanje koda, bajtkod OkHttp 5.5.1 (`javap`) za M1, `gradlew.bat --offline :app:testDebugUnitTest` (176/176 na čistom stablu). Ubačeno 5 namernih grešaka u proizvodni kod, posle svake `git checkout`, stablo čisto. Proizvodni kod nisam menjao. adb i TV nisu dirani.
- **Napomena o imenu fajla:** priča 5.1 traži `review-pilot-0.8.md`; Boby je u predaji zadao ovo ime. Sadržaj pokriva i 0.9.

## Presuda: PRIHVAĆENO UZ ISPRAVKE (M1 pre bilo kakvog javnog izdanja)

QR server je urađen savesno i ispunjava skoro sve uslove iz #229: vezan samo na LAN adresu, nasumičan port, token od 128 bita iz `SecureRandom`, poređenje u konstantnom vremenu, jednokratan i vremenski ograničen token, ograničena zaglavlja (8 KiB) i telo (4 KiB), odbijen `Transfer-Encoding`, nijedan ulaz se ne vraća u stranicu (nema XSS-a), stroga CSP bez skripti, `no-store`, `nosniff`, `no-referrer`. Ključevi su u AndroidKeyStore (AES-GCM, neizvoziv), `KeysUiState.toString` ne ispisuje unos, polje je lozinka bez autokorekcije. SpendGuard je ispravno zaključan i zaokružuje naviše.

Ali jedna greška izlaže ceo Anthropic ključ: ključ sa jednim „čudnim“ znakom u sredini (prelom reda iz lepljenja, ćirilično slovo sa TV tastature) prolazi proveru oblika, OkHttp onda baca izuzetak čija poruka sadrži **ceo ključ**, izuzetak niko ne hvata, aplikacija pada, a stek sa ključem ide u logcat. Usput se knjiži puna rezervacija za poziv koji nikad nije poslat. To je M1. Uz to tri od pet ubačenih grešaka (jedna u potrošnji, jedna u QR serveru, jedna u proveri Max ID-ja) prolaze sve testove.

## Provera ubacivanjem grešaka

| # | Greška ubačena u kod | Šta bi se desilo | Testovi |
|---|---|---|---|
| G1 | `PhoneInputServer.run`: posle ispravnog POST-a samo `onQuery`, bez `end(SUBMITTED)` | token ostaje važeći posle slanja, server radi do 120 s | pada `PhoneInputServerTest.serverServesPageThenOneSubmitThenStops` |
| G2 | `GuardedClaude.ask`: `maybeReachedServer -> guard.release` umesto `settleFull` | istek ili 5xx bez `usage` se ne knjiži, limit se probija (krši W1) | **prolaze 176/176** |
| G3 | `PhoneInputServer.run`: `c.soTimeout = 0` umesto `CLIENT_TIMEOUT_MS` | jedna veza koja ništa ne šalje zauvek drži jedinu nit servera | **prolaze 176/176** |
| G4 | `RegionFilter.isStreaming`: nepoznata dostupnost skriva naslov | greška TMDB-a prazni ekran | padaju 3: `ResultsFeedbackTest.regionFilter_…`, `PhoneInputAndTitleFocusTest.phoneQueryRunsSearchAndClosesOverlay`, `ScreenViewModelsTest.search_claudeDownStillShows…` |
| G5 | `WikidataClient.MAX_ID_NEW` olabavljen na `^(movie|show)/.+$` | bilo šta iz Wikidata (javno izmenljivo) ide u VIEW nameru ka Max-u | **prolaze 176/176** |

## Nalazi po težini

### Visoko

**M1. Ceo Anthropic ključ u poruci izuzetka, pad aplikacije i lažno knjižen trošak.**
- `data/claude/ClaudeClient.kt:60-65`: `Request.Builder()…header("x-api-key", key)` se pravi **van** `try`. OkHttp 5.5.1 (`_HeadersCommonKt.headersCheckValue`) za znak ispod 0x20 (osim taba) ili od 0x7F naviše baca `IllegalArgumentException("Unexpected char 0x.. at N in x-api-key value: <vrednost>")`; vrednost izostavlja samo za `Authorization`, `Cookie`, `Proxy-Authorization`, `Set-Cookie` (`_UtilCommonKt.isSensitiveHeader`). `x-api-key` nije na toj listi, pa poruka nosi ceo ključ.
- `domain/model/Keys.kt:30-37` (`KeyShape.looksComplete`) proverava samo početak i dužinu; `KeysViewModel.onInput` (`ui/keys/KeysViewModel.kt:55-61`) samo `trim` sa krajeva. Ključ sa prelomom reda ili ćiriličnim „а“ u sredini se čuva.
- `domain/usecase/GuardedClaude.kt:24-30`: izuzetak ostavlja `reply == null`, pa `finally` zove `settleFull`: knjiži se puna rezervacija (do 0,05 USD na Opusu) za zahtev koji nije poslat.
- `ui/search/SearchViewModel.kt:151` (i `:132`): `collect` bez `catch` u `viewModelScope`, pa izuzetak ruši proces; Android upisuje `FATAL EXCEPTION` sa porukom (ključem) u logcat, što čita svako sa adb-om i ide u bugreport.
- Isto važi za TMDB (`data/tmdb/TmdbClient.kt:101-104`): tu je zaglavlje `Authorization`, pa se token ne vidi, ali svaka pretraga ruši aplikaciju dok se ključ ne obriše.

Ispravka: (1) `KeyShape` proverava i skup znakova: TMDB `^[A-Za-z0-9._-]+$` (JWT), Anthropic `^[A-Za-z0-9_-]+$`; nepoznat znak daje „Key looks incomplete. Paste it again.“. (2) U oba klijenta pravljenje `Request`-a ide u `try` i `IllegalArgumentException` postaje `KeyRejected` sa `maybeReachedServer = false` (pa `release`, ne `settleFull`); poruka izuzetka se ne koristi (isto pravilo kao `ioError`). (3) `SearchViewModel` hvata neočekivan izuzetak toka (`.catch { }` -> faza `Failed`), da nijedna greška adaptera ne ruši aplikaciju (AD-10: „izuzeci ne izlaze iz adaptera“). Testovi: ključ sa `\n` i sa `č` u sredini -> `KeyShape` odbija; `ClaudeClient.ask` sa takvim ključem u `FakeKeys` vraća `Failed`, ne baca, i nijedan `toString` rezultata ne sadrži ključ; `GuardedClaude` tada radi `release`.

### Srednje

**M2. Pravilo W1 (knjiženje pri nepoznatom ishodu) nije pod testom (G2).**
`GuardedClaude.kt:28-36` je jedino mesto koje bira `settle` / `settleFull` / `release`, a `SpendGuardTest` proverava samo `SpendGuard`. Zamena `settleFull` sa `release` prolazi, a to znači da istek od 12 s ili 5xx bez tela ne troše limit. Ispravka: `GuardedClaudeTest` sa lažnim portom za svih pet grana: `Answered` -> `settle(usage)`; `Failed` sa `usage` -> `settle`; `Failed` sa `maybeReachedServer` -> puna rezervacija; `Failed` bez -> 0; otkazivanje i `withTimeout` iz `QueryRouter` -> puna rezervacija (provera kroz `ledger`). Posle M1 i grana „izuzetak pri pravljenju zahteva“ -> 0.

**M3. QR server: jedna spora ili prazna veza drži jedinu nit (G3).**
`platform/phoneinput/PhoneInputServer.kt:96-97`: veze se služe jedna po jedna, a `soTimeout` od 5 s važi **po čitanju**, ne za ceo zahtev. `PhoneInputProtocol.readHead` čita bajt po bajt do 8 KiB, pa uređaj u mreži koji šalje jedan bajt na 4,9 s drži nit satima: telefon ne može da pošalje upit (DoS dok je QR otvoren), provera isteka u `run()` se ne dostiže, a posle `close()` prihvaćeni soket ostaje otvoren dok napadač ne prestane, iako #229 kaže „server samo dok je QR ekran otvoren i najviše 120 s“. Bez napadača: Safari i Chrome na telefonu često otvore i praznu „preconnect“ vezu; ako server nju prihvati prvu, korisnik čeka 5 s. Ispravka: rok za ceo zahtev po satu `clock` (npr. 3 s za zaglavlje i telo), pre svakog čitanja `soTimeout = min(preostalo, 1 s)`; prihvaćeni soket se pamti i zatvara u `end()`; po želji dve niti (mali fiksni izvršilac) da prazna veza ne blokira pravu. Test na pravom soketu: veza koja šalje bajt na 1 s ne sprečava drugu vezu da pošalje upit, i server staje na 120 s lažnog sata i dok ta veza visi.

**M4. Provera Max i Netflix ID-ja iz Wikidata nije pod negativnim testom (G5).**
`data/wikidata/WikidataClient.kt:72-78` su jedina zaštita između javno izmenljivog Wikidata svojstva i `ACTION_VIEW` ka `https://play.max.com/<P8298>` (`domain/usecase/LaunchPlanner.kt:91-95`). Regex je dobar, ali olabavljen prolazi sve testove. Ispravka: testovi da `parseMax` odbija `movie/../search`, `movie/<uuid>?x=1`, `movie/<uuid>/x`, `show/` + velika slova, a `parse` (Netflix) odbija `123abc`, `12`, `1234567890123`.

**M5. Stalni `Log.i` u release-u (Murat N4).**
`SplashSoundPlayer.kt:37` (merenje „talas: N ms“), `platform/phoneinput/PhoneInputAdapter.kt:43, 55, 61` (port i razlog). Ne nose tajne (proverio sam: ni token, ni URL, ni telo), ali `proguard-rules.pro` nema `-assumenosideeffects`, pa sve ostaje u APK-u. Ispravka (5.7): u `proguard-rules.pro` `-assumenosideeffects class android.util.Log { public static int v(...); public static int d(...); public static int i(...); }` (ostaju `w`/`e`), i test koji traži to pravilo. Usput: komentar u `proguard-rules.pro:1-2` („pravila … dodaju priče koje uvode te biblioteke“) više nije tačan.

### Nisko

**N1. `Call.await` curi odgovor pri otkazivanju.** `data/net/Http.kt:45-46`: ako odgovor stigne baš kad je korutina otkazana (živa pretraga otkazuje na svaki taster), `cont.resume(response)` se odbacuje, a `Response` se ne zatvara, pa veza ostaje zauzeta do GC-a. Ispravka: `cont.resume(response) { _, _, _ -> response.close() }`.

**N2. Odgovor sa drugačijim `model` se knjiži po ceni Opusa.** `domain/usecase/SpendGuard.kt:106-110`: cena se traži po polju `model` iz odgovora; ako API vrati drugi oblik imena (npr. sa datumom) za `claude-haiku-5-5`, poziv se knjiži po najskupljoj ceni (40 puta više) i limit od 5 USD se „potroši“ posle desetina upita. Nisam mogao da proverim šta API vraća za ove modele; Settings bi to pokazao (`unknownModelSeen`). Ispravka: kad je model iz odgovora nepoznat, a počinje traženim modelom, uzeti cenu traženog; W3 (najskuplja) samo za stvarno nepoznat. Test.

**N3. `max_tokens` 2048 uz razmišljanje koje se ne gasi.** `data/claude/ClaudeClient.kt:85, 123`: Haiku 5.5 i Opus 5.5 podrazumevano razmišljaju (na Opusu 5.5 se ne može isključiti; `effort: low` ga smanjuje). Ako razmišljanje i JSON pređu 2048, `stop_reason` je `max_tokens`, korisnik vidi „Claude down“, a trošak se knjiži. Isto za `refusal`. Za sada samo pratiti: ako se na TV-u vidi „Claude down“ bez mrežne greške, podići na 4096 i uskladiti `MAX_OUTPUT_TOKENS` u rezervaciji.

**N4. Sitnice QR servera.** (a) `PhoneInputProtocol.clean` (`PhoneInputProtocol.kt:137`) skida samo kontrolne znakove (Cc), ne i nevidljive (Cf: U+202E, U+200B); predlog: i `Character.getType(c) == FORMAT`. (b) `PhoneInputServer.run` hvata samo `IOException` (`:91, :100`); neočekivan `RuntimeException` gasi nit bez `onClosed` (UI se ipak zatvori na odbrojavanju); predlog: `catch (e: Exception)` -> `end(FAILED)`. (c) `MainActivity.onStop` ne zatvara QR: server radi do 120 s i kad je aplikacija u pozadini, a upit sa telefona tada troši Claude. Predlog: `SearchViewModel.dismissPhoneInput()` na `ON_STOP`. (d) `Host` zaglavlje se ne proverava; bez tokena DNS rebinding ne daje ništa, pa samo napomena.

**N5. Fokus posle zatvaranja QR ekrana verovatno ne ide na „Type on phone“.** `ui/search/SearchScreen.kt:207-217`: dok je QR otvoren, `FocusHost` pretrage se skida; kad se vrati, početni fokus je `rememberedFocus`, a to je fokus pročitan jednom pri nastanku ekrana (`AppRoot`, `remember { entry.focusKey }`), na hladnom startu `null` -> prvi element (polje ili „Open Keys“). Komentar u `PhoneInputOverlay.kt` tvrdi suprotno. Proveriti na TV-u; ispravka: `dismissPhoneInput` iz Close/Back postavlja `FocusTarget(SearchFocus.PHONE)`.

**N6. E2: planovi se računaju jedan za drugim.** `ui/title/TitleViewModel.kt:92`: `planner.plan` za Netflix pa Max, svaki do 5 s čekanja Wikidata, pa prvo otvaranje naslova sa obe usluge može biti 10 s „Loading“. Ispravka: `async` po usluzi. Usput: `watch` (`:104-117`) na dvostruki OK za `Home` plan pokreće dva ponovna računanja i dva pokretanja; dovoljno je zanemariti pritisak dok jedno traje.

**N7. Performanse na slabom ARM32 TV-u.** (a) Redovi rezultata su `Row` + `horizontalScroll` + `forEach` (`SearchScreen.kt:386, 401, 442`): sve kartice (do ~26) se komponuju i svi plakati traže odjednom. Za 0.9 je prihvatljivo; ako TV koči pri prvom prikazu, `LazyRow` (uz N4 iz pregleda 0.3: `requestFocus` na nekomponovanom elementu) ili najviše 12 naslova. (b) QR se ponovo crta svake sekunde zbog odbrojavanja (`PhoneInputOverlay.kt:62`, ~500 pravougaonika); sitno, ali `QrCode` u `remember` + `drawWithCache` bi to uklonio. (c) `QueryRouter.kt:94`: prvi prikaz čeka dostupnost za sve rangirane naslove (odluka #202), pa je prvi kadar spor koliko i najsporiji od ~20 poziva `watch/providers` sa 6 paralelnih; to je svesna odluka, samo da se meri na TV-u. Fokus (`FocusSurface`) i pozadina (`BackdropImage`, `SETTLE_MS`) su dobro urađeni: animacija se čita samo u fazi crtanja.

**N8. Ostaci iz prototipa.** `AvailabilityResolver.Resolved.notAvailableInSerbia` (`LaunchPlanner.kt:24`), `TitleDetails.availabilityRs` (`Titles.kt:65`), `WhereToWatch.NotInSerbia` posle uvođenja regiona; `Http.USER_AGENT` kaže `TVFinder/0.7` i ručno upisan `okhttp/5.5.1` (`Http.kt:39`) dok je aplikacija 0.9 (predlog: verzija iz `BuildConfig`, ugovorni test proverava oblik, ne broj); `SearchInAppViewModel` jedini nema `testScope`; komentari „PROTOTIP“ u `ServiceCatalog` uz `titleLinkVerified = true` (pun tok traži `false` do SM-2).

### Napomene (bez ispravke)

- **(g) `ServiceCatalogTest` i github.com:** izuzetak je uzan i dobro zaključan: tačno jedno pojavljivanje, samo u `Http.USER_AGENT`, i to kao kontakt po pravilu Wikimedije; aplikacija ga ne zove. U redu.
- QR enkoder (Nayuki port) je pokriven poređenjem sa segno bit po bit i nezavisnim mini dekoderom; licenca je navedena. U redu.
- `RegionFilter` (nepoznato = prikaži) i `QueryRouter` (otkazivanje kroz `channelFlow`, odbacivanje tuđeg `queryId`) rade kako piše; G4 hvataju tri testa.
- `LauncherAdapter` uvek postavlja paket usluge i hvata `ActivityNotFound`/`Security`; Netflix ID je samo cifre; URL pretrage za Max je URL-kodiran.
- Manifest: samo `INTERNET`, `allowBackup=false`, `usesCleartextTraffic=false` (ne utiče na lokalni server, koji je HTTP po odluci #229).

## Šta treba uraditi

| Nalaz | Ko | Gde |
|---|---|---|
| M1 | Amelia (kod + testovi), Boby potvrđuje | 5.6, pre gate-a 5.8 i pre svakog javnog izdanja |
| M2, M4 | Amelia + Murat (5.2, P0) | testovi, bez izmene proizvodnog koda |
| M3 | Amelia, Boby potvrđuje kao bezbednosni deo (f) | 5.6 |
| M5 | Amelia + Murat | 5.7 |
| N1 do N8 | Amelia, po proceni | 5.6 ili nova priča; N5 i N6 proveriti na TV-u (Boby) |

## Ponovni pregled (posle #250 i #251)

- **Recenzent:** Recenzent (code review, odvojena instanca od autorke), 2026-12-18
- **Obim:** `ccd696c..a4ec180` na `main` (0.10-pilot): `d3d59b1`, `0800e58`, `8881fd9`, `e07fc1a`, `a4ec180`. Mereno protiv nalaza M1 do M5 i N1 do N8 gore i Bobyjevog naloga #250.
- **Način:** čitanje diff-a proizvodnog koda i testova; `gradlew.bat --offline :app:testDebugUnitTest` na čistom stablu **209/209**; `:app:assembleRelease` sa `checkReleaseDexLogging` OK (izveštaj: `dex: 1`, `Log.v/d/i: nema`). Ponovo ubačene greške G2, G3, G5 i šest novih (G6 do G11), plus jedna u R8 pravilima (G12); posle svake `git checkout`, stablo čisto, a release je posle G12 ponovo sklopljen iz čistog stabla. Proizvodni kod nisam menjao. adb i TV nisu dirani.

### Presuda: PRIHVAĆENO

Svih pet nalaza srednje i visoke težine je zatvoreno, i svaki je sada pod testom koji pada kad se greška vrati. M1 je zatvoren u tri sloja (oblik ključa, provera pre zaglavlja i `try` oko pravljenja zahteva, `.catch` u `SearchViewModel`), pa ni ključ sa „čudnim“ znakom koji bi prošao jedan sloj ne izlazi u poruku izuzetka. Otvorene stavke ispod su niske i ne blokiraju gate 5.8 ni izdanje.

### Ponovno ubacivanje grešaka

| # | Greška | Testovi |
|---|---|---|
| G2 (stara) | `GuardedClaude`: `maybeReachedServer -> release` umesto `settleFull` | pada `GuardedClaudeTest.failedThatMayHaveReachedServerBooksFullReservation` |
| G3 (stara, u novom kodu) | `DeadlineInput.read`: `client.soTimeout = 0` (čitanje bez isečka) | pada `PhoneInputServerTest.m3_slowConnectionDoesNotStopAnotherFromSubmitting` |
| G5 (stara) | `MAX_ID_NEW` olabavljen na `^(movie|show)/.+$` | pada `WikidataClientTest.m4_maxIdRejectsAnythingElse` |
| G6 (nova, rok QR servera) | `DeadlineInput.read`: provera roka `left <= 0` izbačena, ostaje samo `!tokenValid()` | pada `m3_slowConnectionDoesNotStopAnotherFromSubmitting` |
| G7 (nova, M1) | `KeyShape.allowedChar` -> `c.isLetterOrDigit() \|\| …` (pušta ćirilicu i „č“) | pada `KeyLeakTest.key04_keyShapeRejectsForeignCharsInTheMiddle`; `m1_claude…` i `m1_tmdb…` i dalje prolaze jer `try` u klijentu hvata izuzetak OkHttp-a (drugi sloj radi) |
| G8 (nova, LazyRow) | `clampToVisible` vraća `wanted` bez stezanja na vidljive | pada `FocusOrderTest.n7_verticalMoveIntoALazyRailLandsOnAVisibleCard` |
| G9 (nova, LazyRow) | `FocusRequester.tryFocus` bez `runCatching` | **prolaze 209/209** (vidi N9) |
| G10 (nova, M1) | `.catch` u `SearchViewModel.submit` izbačen | pada `ScreenViewModelsTest.m1_flowExceptionGivesFailedAndNeverACrash` |
| G11 (nova, M3) | `end()` ne zatvara `current` | **prolaze 209/209**, ali ponašanje ostaje ispravno: `DeadlineInput` posle najviše jednog isečka vidi `!tokenValid()` i zatvara vezu; `m3_closeAlsoClosesTheAcceptedConnection` to i meri. Dva sloja, test pokriva ishod, ne svaki sloj. Bez ispravke. |
| G12 (nova, M5) | iz `proguard-rules.pro` izbačen samo `public static int i(...);` | `assembleRelease` pada u `checkReleaseDexLogging`: „Release poziva dijagnostički log (M5): app-release.apk!classes.dex: Log.i“ |

### Nalazi, jedan po jedan

| Nalaz | Stanje | Dokaz |
|---|---|---|
| **M1** ključ u poruci izuzetka | **zatvoren** | `KeyShape.allowedChar`/`charsetOk` samo `[A-Za-z0-9_.-]` (`Keys.kt`); `ClaudeClient.ask` i `TmdbClient.get` proveravaju `charsetOk` pre zaglavlja i prave `Request` u `try`, `IllegalArgumentException` -> `KeyRejected`, `maybeReachedServer = false`, poruka se ne čita; `SearchViewModel` `.catch` (`submit` -> `Failed`, živa pretraga preskače, `CancellationException` se prosleđuje). Testovi: `KeyLeakTest` (ključ sa `\n`, `\r\n`, ćiriličnim „а“; 0 zahteva ka serveru; nijedan podniz duži od 4 znaka u `toString`, stanju ključa ni steku, za 401/403/429/500/529, loš JSON, istek i ugašen server), `GuardedClaudeTest.m1_keyWithForeignCharIsReleasedNotCharged`, `ScreenViewModelsTest.m1_flowExceptionGivesFailedAndNeverACrash`. G7 i G10 padaju. |
| **M2** W1 pod testom | **zatvoren** | `GuardedClaudeTest`: `Answered`, `Failed` sa `usage`, `maybeReachedServer`, nikad poslat, port koji baca, otkazivanje rokom rutera, ključ sa lošim znakom, `cl08`, `cl13`. G2 pada. |
| **M3** QR: spora veza drži nit | **zatvoren** | Rok 3 s po satu `clock` za ceo zahtev, čitanje u isečcima od 250 ms, posle svakog isečka provera roka i `tokenValid()`; `end()` zatvara prihvaćenu vezu. Testovi: spora veza ne sprečava drugu da pošalje upit, server staje na 120 s i dok veza visi, `close()` zatvara prihvaćenu vezu. G3 i G6 padaju. Ostatak (bez ispravke): server je i dalje jednonitan, pa niz sporih veza iz mreže može da odloži pravi upit po 3 s svaka; „dve niti“ je bio predlog „po želji“, za aplikaciju na jednom kućnom TV-u u redu. |
| **M4** Max i Netflix ID | **zatvoren** | `WikidataClientTest.m4_maxIdAcceptsOnlyTheTwoKnownShapes`, `m4_maxIdRejectsAnythingElse`, `m4_netflixIdIsOnly3To12Digits`. G5 pada. |
| **M5** `Log.i` u release-u | **zatvoren** | `-assumenosideeffects` za `Log.v/d/i` u `proguard-rules.pro`, zastareo komentar ispravljen; `CheckDexLoggingTask` čita `method_ids` iz svakog `classes*.dex` release APK-a i obara `assembleRelease` i `check`; `Story02ReleaseContractTest.m5_…`. G12 pada sa tačnim imenom poziva. |
| N1 `Call.await` curi odgovor | **zatvoren** | `cont.resume(response) { _, _, _ -> response.close() }` (`Http.kt`). Bez testa (trka teška za JVM test); kod je tačan. |
| N2 cena po modelu iz odgovora | **zatvoren** | `Reservation.model`, `settle` računa po modelu iz zahteva, nepoznat model iz odgovora samo se prijavljuje; `SpendGuardTest.n2_priceComesFromTheRequestedModelNotTheResponse`, `unknownRequestedModelUsesMostExpensivePriceAndIsReported`. |
| N3 `max_tokens` 2048 uz razmišljanje | **nije zatvoren (namerno)** | Bio je samo „pratiti“; nije u #250. `cl08` sada potvrđuje da je `max_tokens` loš odgovor i da se trošak knjiži. Ostaje praćenje na TV-u. |
| N4 sitnice QR servera | **zatvoren (a, b, c); d samo napomena** | (a) `clean` briše Cf znakove, `n4_invisibleFormatCharsAreStripped`; (b) `run` hvata `Exception` -> `FAILED`, `onClosed` u `finally`, `n4_unexpectedRuntimeException…`, `n4_onQueryThatThrows…`; (c) `MainActivity.onStop` -> `phoneInput.closeOpen()`, bez JVM testa (proverava Boby na TV-u, kako piše u #251). |
| N5 fokus posle zatvaranja QR | **nije zatvoren** | `dismissPhoneInput` i dalje ne postavlja `FocusTarget(SearchFocus.PHONE)`; nije bio u #250, stavljen je na Bobyjevu TV listu (#251). Nisko. |
| N6 planovi jedan za drugim, dupli OK | **zatvoren** | `async`/`awaitAll` u `TitleViewModel.where`; `pressing` posao zanemaruje drugi OK; `n6_plansForServicesAreComputedConcurrently`, `n6_doubleOkOnHomeButtonLaunchesOnce`. |
| N7 performanse | **delimično (prihvaćeno)** | (a) `LazyRow` sa ključevima, `clampToVisible`, `initialRailIndex`, `tryFocus`; (b) `QrPicture` `@Immutable` + `drawWithCache` sa jednom putanjom; (c) svesno nije rađeno, filter regiona ima prednost (#202), Boby prihvatio u #252. |
| N8 ostaci iz prototipa | **zatvoren** | `notAvailableInRegion`, `TitleDetails.availability`, `WhereToWatch.NotInRegion`; UA iz `BuildConfig.VERSION_NAME` i `OkHttp.VERSION` (`buildConfig = true`, bez `buildConfigField`); `SearchInAppViewModel` ima `testScope`; „PROTOTIP“ komentari uz `titleLinkVerified` zamenjeni potvrdama sa TV-a (#221, #223). Sitno, bez ispravke: ime resursa `title_not_in_serbia` (tekst je već po regionu) i tri komentara „Prototip“ (`Services.kt:27`, `QueryRouter.kt:35`, `FocusHost.kt:46`) koja opisuju odluke, ne privremen kod. |

### Novo (nisko, ne blokira)

**N9. `tryFocus` nije pod testom (G9).** `ui/focus/FocusHost.kt`: `runCatching { requestFocus() }` je jedina zaštita od pada kad fokus traži karticu koju `LazyRow` nije komponovao (brzo držanje levo/desno, `FocusTarget` na karticu van ekrana). Vraćanje na golo `requestFocus()` prolazi svih 209 testova. Pored toga `runCatching` guta i svaku drugu grešku fokusa bez traga. Predlog: pri sledećem dodiru ovog fajla hvatati samo `IllegalStateException`, a na TV-u (Boby, N7 iz #251) držati desno kroz ceo red od 20+ kartica i gore/dole između redova sa kartice dalje od 6.

**N10. `checkReleaseDexLogging` nema sopstveni test.** Danas radi (G12 to dokazuje), ali kad bi parser `method_ids` posle izmene formata ili zadatka tiho vraćao prazno, release bi prolazio. Predlog (5.7, Murat): JVM test koji pušta `logMethods` na mali dex sa jednim `Log.i` pozivom i očekuje `i`. Nisko.

### Otvoreno posle ovog pregleda

| Stavka | Ko | Kada |
|---|---|---|
| N5, N4 (c), N7 (a) na TV-u | Boby | sledeća instalacija 0.10 |
| N3 praćenje „Claude down“ bez mrežne greške | Boby, Amelia ako se vidi | pilot |
| N9, N10 | Amelia, Murat | po proceni, uz sledeću priču koja dira `FocusHost` ili `build.gradle.kts` |
