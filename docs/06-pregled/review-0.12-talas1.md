# Code review: 0.12 talas 1 (5.6 pretraga/ključevi/Claude, Prime Video + Apple TV)

- **Recenzent:** Recenzent (code review), 2026-12-18
- **Obim:** `git diff main...integ/0.12 -- app/ README.md` (31 fajl, +1173/−55): spoj grana `dev/a1-search-keys` (3c91fda, e24c809, a43db30, 72eab04), `dev/a3-prime-appletv` (828e194) i `dev/docs-1812` (samo dokumenti, nisu predmet ovog pregleda).
- **Mereno protiv:** priča 5.6 (`docs/04-price/epics.md`), `ARCHITECTURE-SPINE.md` izmena 2 (AD-1, AD-4, AD-7, AD-14, AD-15), `prosirenje-usluga.md` §2–§3 i §6, `EXPERIENCE.md` izmena 2 (E5 Keys), pregled 5.1 (M1), dnevnik #269–#277.
- **Način:** čitanje koda; `gradlew.bat testDebugUnitTest` na `integ/0.12`: **258/258 zeleno, 0 preskočenih**. Compose UI test `keys_checkShowsResultAndRemoveNeedsConfirm` nisam pokretao (emulator koristi Boby). Kod nisam menjao, granu nisam menjao.

## Presuda: PRIHVAĆENO UZ ISPRAVKE (M1 pre nego što se Keys pokaže Aleksandru)

Bezbednosni deo je urađen dobro. Claude „Check“ ide isključivo kroz `GuardedClaude.checkKey`, rezervacija se traži pre bilo kakvog slanja, a kad je limit Off ili dostignut test dokazuje da server ne dobija nijedan zahtev. Ping koristi isti `send()` kao pretraga, pa nasleđuje ispravku M1 iz 5.1: provera skupa znakova i pravljenje `Request`-a u `try`. TMDB check koristi isti `get()` sa istim zaštitama. Nijedan novi `Log` poziv. `KeyCheckResult` je enum bez poruke. `KeysViewModel.check` hvata izuzetak i ne čita poruku, a test to proverava `assertNoLeak`. LaunchPlanner za Netflix, Max i Disney+ je nepromenjen. Apple ID je ograničen regex-om sa sidrima, namera uvek ide u fiksni paket, a 403 sa Wikidata se ne kešira (postoji test).

Jedan nalaz je obavezan: potvrda za „Remove“ ne ističe. Ostaje naoružana kad fokus pređe na drugo dugme Remove, i ostaje naoružana neograničeno dugo dok fokus stoji na dugmetu (na primer kad se izađe Home tasterom pa vrati). Tada **jedan** OK briše ključ. To je upravo „jedan zalutao pritisak“ koji zadatak zabranjuje, a i odstupanje od E5 (3 s, „fokus ode“).

## Nalazi

### Obavezno (M)

**M1. Potvrda za Remove ne ističe i preživljava prelaz fokusa između dva Remove dugmeta.**
- `app/src/main/java/rs/agoga/tvfinder/ui/keys/KeysScreen.kt:61`: `if (!key.endsWith(REMOVE)) viewModel.cancelRemove()`. Fokus koji pređe sa `tmdb_remove` na `anthropic_remove` (D-pad dole, ista kolona u `KeysGrid`) završava na `_remove`, pa se potvrda **ne** poništava. Scenario: OK na TMDB Remove (dugme kaže „Confirm“), dole, gore, pa **jedan** OK na TMDB Remove briše TMDB ključ. Komentar u `KeysUiState` („Fokus van dugmeta poništava“) i E5 kažu suprotno.
- `app/src/main/java/rs/agoga/tvfinder/ui/keys/KeysViewModel.kt:107-118` (`remove`): nema vremenskog ograničenja. E5 (`EXPERIENCE.md`, Remove, tačke 1–2) traži 3 s. Ekran Keys je list steka, pa ViewModel živi i kad aplikacija ode u pozadinu. Kad se korisnik vrati, fokus je i dalje na „Confirm“, i jedan OK briše ključ, makar prošli sati.
- Ispravka:
  1. U `KeysViewModel` dodati `private var confirmJob: Job? = null` i `const val CONFIRM_MS = 3_000L`. U `remove` pri prvom pritisku: `confirmJob?.cancel(); confirmJob = scope.launch { delay(CONFIRM_MS); _state.update { if (it.confirmRemove == which) it.copy(confirmRemove = null) else it } }`. Pri drugom pritisku i u `cancelRemove`: `confirmJob?.cancel()`.
  2. U `KeysScreen.kt:61` poništavati za svaki fokus osim baš naoružanog dugmeta: `val armed = state.confirmRemove?.let { (if (it == KeyKind.TMDB) TMDB else ANTHROPIC) + REMOVE }; if (key != armed) viewModel.cancelRemove()`. Čistije je da VM dobije `onFocus(key)` i sam odluči.
  3. JVM testovi u `Story56KeyCheckTest` (runTest, virtuelno vreme): (a) `remove(TMDB)`, `advanceTimeBy(3_001)`, `remove(TMDB)` samo ponovo traži potvrdu, ključ ostaje; (b) `remove(TMDB)`, fokus na `anthropic_remove`, pa nazad, `remove(TMDB)` ne briše. Ako (2) ostane u Composable-u, (b) ide u `ScreenUiTest` (DPAD_DOWN/UP između dva Remove).

### Lepo bi bilo (N)

**N1. Keys E5 odstupa od Sallynog teksta i pravila (#272). Amelia je u #277 Sally poslala samo `keys_hint`.**
- `app/src/main/res/values/strings.xml:123-145`: „Confirm“ umesto „Press OK again to remove“. Check poruke („Check: key works.“ i ostale) umesto „● Working“, „Can't check: no internet.“, „Can't check: TMDB isn't responding.“ i ostalih iz tabele E5. `keys_hint` se razlikuje od „Send a key from a computer: adb shell input text <key>. Type on phone is for searches only.“. `keys_state_missing` je „Not set“, a E5 kaže „● Missing“. Neka Sally ili Boby izaberu jednu verziju, pa da se izjednače dokument i kod.
- `KeysScreen.kt:99-118`: Check i Remove postoje i kad ključ nije sačuvan, a E5 kaže „samo kad je ključ Saved ili Rejected“. Nema `caption` „Uses a tiny amount of Claude credit.“ ispod Claude Check-a. Posle brisanja fokus ostaje na Remove (E5: ide na polje). Save je jedno dugme dole, a ne u redu. Ništa od ovoga ne ruši aplikaciju. Ako se uvede pravilo „dugmad samo kad je Saved“, fokus se **pre** brisanja mora prebaciti na polje, inače nestaje komponovan element koji ima fokus.

**N2. Uspešan Check ne skida stanje „Rejected“.** `KeysViewModel.kt:87-104`: ako je ključ ranije označen kao odbijen (`markRejected`), a Check sada vrati OK, ekran istovremeno prikazuje „Rejected. Paste a new one.“ i „Check: key works.“. Predlog: na `KeyCheckResult.OK` pozvati novu metodu `KeyStorePort.clearRejected(kind)`, koja briše `rejectedSlot` i vraća `Saved(last4)`. Uz to ide test.

**N3. `AppContainer.claudePing` je javan i pruža put oko SpendGuard-a.** `app/src/main/java/rs/agoga/tvfinder/di/AppContainer.kt` (`val claudePing: ClaudePingPort = claudeClient`). Danas ga koristi samo `UiDeps.from` (`ui/UiDeps.kt:40-41`), i to ispravno kroz `c.claude.checkKey(c.claudePing)`, ali to vezivanje nije pod testom. Predlog: `claudePing` napraviti `private`, a iz `AppContainer` izložiti `val checkClaudeKey: suspend () -> AppResult<Unit> = { claude.checkKey(claudeClient) }`. Tada nijedan kod van `di/` ne može da pozove `ping` direktno.

**N4. Prekinut Claude Check knjiži punu rezervaciju.** `domain/usecase/GuardedClaude.kt:44` (`null -> settleFull`): ako se ekran Keys napusti dok Check traje, `viewModelScope` se otkazuje i knjiži se `reservationMicros(model)` (računato na `MAX_INPUT_TOKENS`/`MAX_OUTPUT_TOKENS`), a ping je 16 izlaznih tokena. To je konzervativno i u skladu sa AD-4 (W1), pa nije greška. Ipak, za ping bi bila dovoljna manja rezervacija (`reserve(model, maxOut = PING_MAX_TOKENS)`). Isto važi za Back tokom čekanja na pretragu, ali tamo je puna rezervacija opravdana.

**N5. Apple TV `titleLinkVerified = true` pre TV provere.** `domain/model/Services.kt:93`. Ovo je svesna odluka (#275). Ako TV ne prihvati namenu, postoji pad na početni ekran (`ActivityNotFound` daje NeedsHome, pa E3). Ako aplikacija primi adresu, a ne otvori naslov, korisnik ostaje na Apple TV početnom ekranu bez poruke. Večeras posle P3 obavezno upisati ishod u `tv-provere.md` i po potrebi okrenuti na `false`.

**N6. Testovi.** Tvrdnje su zaista pokrivene: SpendGuard i Off/reached sa `requestCount == 0`, `x-api-key`, oblik ping tela, 401 daje Rejected, release za neposlat zahtev, 403 se ne kešira, regex `umc.cmc.`, P9751/P9586 po tipu, rokovi 5 s i 8 s u `runTest`, Back prekida tok (`awaitCancellation` + `finally`). Mreža je samo MockWebServer na loopback-u. Dve napomene:
- `Story56KeyCheckTest` koristi `runBlocking` + `withTimeout(5_000)` (pravo vreme, samo kao gornja granica). Prihvatljivo, ali ako se doda tajmer iz M1, taj test mora u `runTest`.
- `ScreenUiTest.keys_checkShowsResultAndRemoveNeedsConfirm` je samo kompajliran (#277). Pokrenuti ga na emulatoru pre spajanja na `main`. Poslednja tri `press` u tom testu ne proveravaju da je potvrda poništena posle LEFT/RIGHT, jer je posle brisanja `confirmRemove` već `null`. Test zato ne bi uhvatio M1.

## Provereno, bez nalaza

- **Ključ u logu, UI-ju ili padu:** `ClaudeClient.send` (ping i ask) ima `charsetOk` i pravi `Request` u `try`. `IOException` ide kroz `ioError` bez poruke. `KeysUiState.toString` ne ispisuje unos. `KeyCheckUi` ne nosi tekst. `TmdbClient.checkKey` koristi postojeći `get()` (`Authorization` je osetljivo zaglavlje u OkHttp-u, a postoji i `charsetOk`). Nema novih `Log` poziva u `app/src/main`.
- **SpendGuard:** `GuardedClaude.guarded` zove `reserve` pre `call(model)`, a `Denied` vraća pre slanja. Knjiženje je u `finally` pod `NonCancellable`. `checkNeverUsesTheSearchPort` dokazuje da Check ne zove pretragu.
- **LaunchPlanner:** grane Netflix, Max i HOME_ONLY su netaknute. `canLinkTitle` je samo proširen uslovom za Apple. Prime Video je HOME_ONLY bez `searchUrlPrefix` (nema VIEW adrese). Apple bira seriju ili film po `card.ref.mediaType == TV`. URI se gradi samo od ID-ja koji je prošao `^umc\.cmc\.[a-z0-9]{22,25}$`. `LauncherAdapter` za TitleLink uvek radi `setPackage(ServiceCatalog[...].androidPackage)`. Provider ID-jevi 9/119/2100 i 350 odgovaraju §3; 10 i 2 (kupovina) su namerno van kataloga. Manifest `<queries>` ima tačno pet paketa, bez novih dozvola, a `ServiceCatalogTest` dozvoljava `tv.apple.com` samo kao VIEW adresu.
- **Wikidata:** odgovor koji nije 2xx i `IOException` vraćaju `null` i ne keširaju se. Nema claim-a znači da se kešira „nema ID-ja“. Keš je po (Q, svojstvo), pa P9751 i P9586 ne smetaju jedan drugom.
- **Back tokom čekanja:** `searchConsumesBack` vraća true u Loading bez obzira na fokus. `cancel()` briše `activeQueryId` pre `running?.cancel()`, pa zakasnela emisija ne vraća rezultate. `.catch` prosleđuje `CancellationException` dalje, pa nema lažnog „TMDB down“. Polje upita je uvek komponovano, pa `FocusTarget(QUERY)` ne pada.
- **Prompt:** `ClaudePrompt.countryName` koristi `runCatching` za nevažeći region, a prazan kod daje „their country“. Region je samo kod sa uređaja, bez korisničkog teksta u sistemskom promptu.
- **Fokus na Keys:** sva četiri nova dugmeta su uvek komponovana, pa `requesterFor` nikad ne cilja nepostojeći element. Zakasneli ishod Check-a posle Remove ili Save se odbacuje (`checks[which] == Checking`).

## Van obima

Settings „Check again“ i „Apps on this TV“ iz 5.6 su na grani `dev/a2-settings-selfcheck` (#278) i nisu u ovom diff-u. Pregledaju se u sledećem talasu.

---

## Grana dev/a2

- **Obim:** `git diff main...dev/a2-settings-selfcheck -- app/` (21 fajl, +1138/−34; be03388, 3fd9a5a, dc6009a, fc93eb6). Priča 5.5 (samoprovera), 5.6 Settings („Apps on this TV“, „Check again“, `RegionAdapter.refresh()`), 5.7 (`DiagLog`, `DiagLogContractTest`), premešteni logovi u `SplashSoundPlayer.kt` i `PhoneInputAdapter.kt`, izdvojen `WikidataClient.claimsRequest()`.
- **Način:** samo čitanje koda i `git merge-tree` (probni spoj sa `integ/0.12` bez menjanja grana). JVM testove ove grane **nisam** ponovo pokretao, jer je na glavnom checkout-u `integ/0.12`, a granu ne menjam. Oslanjam se na Amelijin gate iz #278 (247/247, assembleRelease i checkReleaseDexLogging zeleni).

### Presuda za dev/a2: PRIHVAĆENO UZ ISPRAVKE (M2, mala izmena)

Ništa ne curi. TMDB samoprovera ponavlja zaštite iz 5.1: `charsetOk` i `Request` u `try`. Bearer je samo u zaglavlju `Authorization`. U rezultat ide samo enum ili HTTP kod. Poruka izuzetka se nikad ne čita. Telo se čita samo za Wikidata ID. Claude se ne zove, a izvor proverava test.

`DiagLog` u release buildu ne može da se uključi, i to iz tri razloga:
1. `DiagGate(debugBuild = BuildConfig.DEBUG)` je `val`, a `setEnabled` radi `on && available`.
2. Red „Diagnostic log“ se ne prikazuje kad je `available == false`.
3. R8 i dalje uklanja `Log.i`, a `checkReleaseDexLogging` to proverava.

Zastavica se ne pamti. `DiagLogContractTest` je dobar: proverava i sopstveni detektor. QR token (32 heksa) i port idu samo kroz `DiagLog` i `scrub`. `PhoneInputEnd` je enum, pa razlog zaustavljanja ne nosi token. Dve poruke `Log.w` u PhoneInput-u nemaju podatke.

`claimsRequest` je doslovno izvučen kod: isti URL, `User-Agent` i `Api-User-Agent`. Keš, 403 i parseri su nepromenjeni, pa se Netflix i Max link ponašaju isto. U probnom spoju sa `integ/0.12` i Apple `claim()` automatski koristi `claimsRequest`.

### Obavezno (M)

**M2. „Run self-check“ može da zaglavi u „Checking…“ ili da obori aplikaciju na neočekivan izuzetak.**
- `app/src/main/java/rs/agoga/tvfinder/ui/settings/SettingsViewModel.kt:134-137`: `scope.launch { val report = check.run(); ... }` nema `catch`. `SelfCheckPort` u KDoc-u kaže „Nikad ne baca“, ali `SelfCheckClient.call` (`data/selfcheck/SelfCheckClient.kt:87-95`) hvata samo `IOException`. `IllegalStateException` ili `IllegalArgumentException` iz OkHttp-a, `SecurityException` iz `installedApps.refresh()` ili izuzetak iz `keys.read` izlaze u `viewModelScope` i ruše proces. Ovo je isti obrazac koji je u pregledu 5.1 bio M1 (#250, AD-10). `KeysViewModel.check` u `integ/0.12` to već radi ispravno. Verovatnoća je mala, ali ispravka je tri reda, a večeras je TV.
- Ispravka:
  1. U `SelfCheckClient.call` dodati posle `catch (e: IOException)`: `catch (e: CancellationException) { throw e } catch (_: Exception) { CheckOutcome.Unexpected }`. Poruka se ne čita.
  2. U `SettingsViewModel.runSelfCheck`: `val report = try { check.run() } catch (e: CancellationException) { throw e } catch (_: Exception) { SelfCheckReport(CheckOutcome.Unexpected, CheckOutcome.Unexpected, emptyList()) }`.
  3. JVM test: lažni `SelfCheckPort` koji baca `IllegalStateException(<lažni ključ>)` daje `Done` sa `Unexpected`, ne ostaje `Running`, a `assertNoLeak` važi za `state.toString()`.

### Lepo bi bilo (N)

**N7. Spoj sa `integ/0.12` ima dva konflikta.** `ui/UiDeps.kt` (obe grane dodaju parametre i menjaju `from`) i `androidTest/.../UiFakes.kt`. Oba su mehanička: zadržati `checkTmdbKey`/`checkClaudeKey` i `selfCheck`. `WikidataClient.kt`, `AppContainer.kt`, `AppRoot.kt` i `strings.xml` se spajaju automatski. Posle spoja ponovo pokrenuti `testDebugUnitTest`: „Apps on this TV“ će tada sam pokazati Prime Video i Apple TV, a `settingsGrid` test bi to trebalo da izdrži.

**N8. `TimeZone.setDefault(null)` u `platform/region/RegionAdapter.kt:22`** je bezbedan na Androidu: sledeći `getDefault()` čita sistemsku zonu, a framework isto radi sam na `ACTION_TIMEZONE_CHANGED`. Menja zonu celog procesa, pa ga treba držati samo ovde. Nov region posle „Check again“ ne briše `TmdbClient` keš detalja (dostupnost po TitleRef), pa već otvoren naslov do restarta pokazuje dostupnost starog regiona. Za večeras nije bitno, jer se region na TV-u ne menja.

**N9. `DiagLog.scrub` i zaglavlje sa „Bearer“.** `util/diag/DiagLog.kt:63`: `SECRET_HEADER` hvata samo prvu reč posle dvotačke. Za „Authorization: Bearer abc…“ to „sakriva“ reč `Bearer`, a vrednost ostaje. Ako je kraća od 20 znakova, `LONG_TOKEN` je ne hvata. Pravi ključevi su duži, a sve je samo u debug buildu, ali neka regex pokrije celu vrednost: `\s*[:=]\s*(?:bearer\s+)?\S+`. Treba dodati i test sa kratkom vrednošću.

**N10. Samoprovera traži TMDB ključ, a ne menja stanje ključa** (401 ne radi `markRejected`). To je namerno i pod testom, ali onda se ekran samoprovere i ekran Keys mogu razlikovati: „HTTP 401“ ovde, a „Saved“ na Keys. Sally neka odluči da li pod „HTTP 401“ ide „Key rejected. Check it in Keys.“.

### Provereno, bez nalaza (dev/a2)

- Fokus: `settingsGrid` dodaje redove samo kad element postoji. `remember(...)` ključevi prate iste uslove kao kartice, pa `requesterFor` ne cilja nekomponovan element. Zapamćen fokus sa E4 je `keys`, koji uvek postoji.
- Samoprovera koristi deljeni `http` iz `AppContainer`-a (test proverava instancu i User-Agent). Nema novog hosta: `configuration` je na `api.themoviedb.org`. Bez ključa se ne šalje nijedan zahtev.
- `RegionAdapter.region` sada nije `lazy`, nego `@Volatile` + izračunavanje pri prvom čitanju. Trka dve niti daje isti rezultat, pa nije problem.

---

## Ponovni pregled (integ/0.12b: 88552ab, d225086)

- **Način:** samo čitanje, `git -C C:/agoga-lab/tvf-wt-integ show 88552ab d225086`. Gradle nisam pokretao, jer Boby tamo vrti gate.

### Presuda: M1 i M2 ZATVORENI. Za 0.12 važi PRIHVAĆENO; Remove, Check i samoprovera nemaju otvorenih M nalaza.

**M1 (Keys Remove): zatvoreno.**
- `KeysViewModel.remove`: prvi pritisak pokreće `confirmJob` (`delay(CONFIRM_MS = 3_000)`), a tajmer briše potvrdu samo ako je i dalje za isti ključ. Svaki novi `remove` i `cancelRemove` otkazuju stari tajmer, pa ponovno naoružavanje dobija punih 3 s. Drugi pritisak u roku briše ključ.
- `KeysScreen.kt`: `keepsRemoveConfirm(key, armed)` zadržava potvrdu samo kad je fokus baš na naoružanom dugmetu (`tmdb_remove` za TMDB). Prelaz na `anthropic_remove` sada poništava potvrdu. Stanje se čita iz `viewModel.state.value` u trenutku fokusa, ne iz zastarelog snimka.
- Testovi (`runTest`, virtuelno vreme): istek posle 2.999 ms i 3.001 ms, posle isteka OK samo naoružava, ponovno naoružavanje daje novih 3 s, a prelaz fokusa i povratak ne brišu. Test prelaza proverava čistu funkciju `keepsRemoveConfirm` i ručni `cancelRemove`. Sama Compose veza (`focus` lambda) ostaje za UI test na emulatoru. Prihvatljivo, jer je logika izvučena i jednolinijska.

**M2 (samoprovera): zatvoreno.**
- `SelfCheckClient.call`: posle `IOException` sledi `CancellationException` (prosleđuje se dalje), pa svaki drugi `Exception` daje `Unexpected`, bez čitanja poruke.
- `SettingsViewModel.runSelfCheck`: `check.run()` je u `try`. Izuzetak koji nije Cancellation daje `Done(Unexpected, Unexpected, [])`, pa ekran nikad ne ostaje na „Checking…“ i aplikacija ne pada. Ovo hvata i izuzetke van `call` (`keys.read`, `installedApps.refresh`).
- Test `m2_selfCheckThatThrows…` proverava `Done`, `Unexpected` i da lažni ključ nije u `state.toString()`.

**N-ispravke, provereno:**
- N2: `KeyStorePort.clearRejected` (podrazumevano ništa za lažnjake). `KeyStoreAdapter` briše `rejectedSlot` i vraća `Saved(last4)` samo ako ključ postoji. Poziva se samo na `KeyCheckResult.OK`. Test pokazuje i da neuspela provera ne skida Rejected.
- N3: `claudePing` je `private`. `AppContainer.checkClaudeKey = { claude.checkKey(claudePing) }` je jedini izlaz, a `UiDeps.from` ga samo prosleđuje.
- N9: `SECRET_HEADER` sada hvata `(?:bearer\s+)?\S+`, a postoji i test sa kratkom vrednošću.

### Novo (samo N, ništa blokirajuće)

**N11.** `KeysViewModel.check`: `keyStore.clearRejected(which)` je van `try`. `KeyStoreAdapter.decrypt` je zaštićen, a `commit()` praktično ne baca, pa je rizik zanemarljiv. Ako se dira, staviti ga u postojeći `try`.

**N12.** Nijedan test ne gađa direktno novi `catch (_: Exception)` u `SelfCheckClient.call`; M2 test ide preko lažnog porta u ViewModel-u. Može lažni `OkHttpClient` sa interceptorom koji baca `IllegalStateException`, pa da ishod bude `Unexpected`.

Ostaje iz prvog pregleda: N1 (E5 tekstovi i pravila, Sally), N4, N5 (Apple P3 večeras), N6 (Keys UI test na emulatoru), N7 (rešiti pri spajanju), N8 i N10.
