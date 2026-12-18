# Code review: priča 2.8 „Slično i dostupno“

- **Recenzent:** Recenzent (code review), 2026-12-18
- **Obim:** `git diff main...dev/2.8-similar` (20 fajlova, +884/−39), commit-i a29c304, 50890a4, 323bd5f (Amelia).
- **Mereno protiv:** KOMUNIKACIJA #286–#289 (kriterijumi 1–6 iz #287), `ARCHITECTURE-SPINE.md` (AD-4 SpendGuard, AD-14 hostovi, AD-15 RegionPort), format ranijih pregleda (`review-0.12-talas1.md`).
- **Način:** samo čitanje koda sa grane (`git show dev/2.8-similar:…`). Gradle, emulator i worktree `tvf-wt-28` nisam dirao (testove vrti Boby). Brojevi redova su sa grane `dev/2.8-similar`.

## Presuda: PRIHVAĆENO UZ ISPRAVKE (M1 pre 0.13-pilota)

Trošak i bezbednost su urađeni dobro. Jedini put do Claude-a za „Similar“ je `GuardedClaude.similar`, a on ide kroz isti `guarded()` kao pretraga: `reserve` pre slanja, knjiženje u `finally` pod `NonCancellable`. Kad je limit Off ili dostignut, nijedan zahtev ne izlazi. Kad nema ključa, `ClaudeClient.send` vraća `KeyMissing` pre mreže, a rezervacija se oslobađa (`maybeReachedServer = false`). Endpoint je isti, pa nema novog hosta (AD-14). Zemlja se čita iz `RegionPort` u trenutku poziva (AD-15). Claude ne dobija tekst koji je korisnik ukucao, nego samo do 3 naslova iz TMDB-a. Svaki je skraćen na 100 znakova, u jednom redu, a prompt kaže da su to podaci, ne uputstva. Izlaz je ograničen JSON šemom i služi samo za TMDB pretragu, pa je šteta od eventualne injekcije ograničena. Poruka izuzetka se nigde ne čita ni ne loguje (`SearchViewModel.kt:244-249`), i to je pod testom (`unexpectedExceptionIsFailedNotCrash`).

Petlje nema. Lookup kreće samo na kraju potvrđenog `submit()` (`SearchViewModel.kt:210-214`) i iz `similarTo` (E2). Ne kreće iz žive pretrage, iz `showAll()`, pri povratku sa E2 (VM ostaje, `similarRequest` je već potrošen) ni pri rekompoziciji (`LaunchedEffect(similarRequest)` prvo poziva `similarConsumed()`, pa tek onda `similarTo`, `AppRoot.kt:88-93`).

Jedan nalaz je obavezan: „Show all results“ pritisnut dok se traži „Similar“ biva pregažen zakasnelim ishodom.

## Nalazi

### Obavezno (M)

**M1. „Show all results“ tokom traženja „Similar“: zakasneli ishod pregazi prikaz svih rezultata.**
- `app/src/main/java/rs/agoga/tvfinder/ui/search/SearchScreen.kt:586` i `:110`: dugme „Show all results“ se iscrtava i fokusira u `NothingStreaming` i dok je `similar == LOADING`. Korisnik posle upita ide D-pad dole na njega, a to je i prirodan potez dok čeka.
- `app/src/main/java/rs/agoga/tvfinder/ui/search/SearchViewModel.kt:336-342` (`showAll`): postavlja `phase = Results(originali)` i `showAll = true`, ali ne prekida lookup i ne menja `activeQueryId`.
- `SearchViewModel.kt:250` i `:268-274` (`lookSimilar`): jedina provera je `activeQueryId != queryId`, pa ishod stiže i upisuje se preko prikaza koji korisnik gleda:
  - ako je `Found` sa karticama, prikaz se menja u `Results(similar = true)`, a `focusFirstResult = true` mu otme fokus. Pošto `showAll` ostaje `true`, `searchRows` (`SearchScreen.kt:108`, `!state.showAll`) sakriva „Show all“, pa originale više ne može da vrati bez novog upita;
  - ako je `NONE`, `OFF` ili `FAILED`, prikaz svih rezultata nestaje i vraća se poruka „Nothing from … is streaming“.
- Isto važi za E2 tok (`similarTo`, `:222-237`).
- Ispravka:
  1. U `lookSimilar` zameniti proveru na `:250` sa:
     ```kotlin
     val cur = _state.value
     if (activeQueryId != queryId || cur.showAll ||
         (cur.phase as? SearchPhase.NothingStreaming)?.similar != SimilarStatus.LOADING) return
     ```
     Ishod se tada upisuje samo ako ekran i dalje čeka baš taj lookup.
  2. Nije obavezno: u `showAll()`, ako je `isWaiting(_state.value.phase)`, uraditi `running?.cancel(); running = null` (kao Back), da se ne radi TMDB posao koji niko neće videti. Claude rezervacija se i tada ispravno knjiži u `GuardedClaude` (`settleFull`).
  3. JVM test u `SearchSimilarTest`: lookup čeka na `CompletableDeferred`; posle `submit()` i `runCurrent()` ide `vm.showAll()`, pa `gate.complete(found)` i `runCurrent()`. Očekuje se da je faza i dalje `Results` sa `titles == [shogun]`, `similar == false`, `showAll == true`. Ponoviti isto sa `Found(emptyList())`.

### Lepo bi bilo (N)

**N1. Posle pada Claude-a u glavnom upitu „Similar“ odmah zove Claude ponovo (trošak).** `SearchViewModel.kt:210-214`: lookup kreće i kad je `nothing.notice == CLAUDE_DOWN` (timeout, 5xx, 529). Za Off, limit i ključ to je bezopasno, jer zahtev ne izlazi. Za `CLAUDE_DOWN` to znači drugi zahtev za par sekundi, opet do 12 s čekanja, i verovatno još jedan `settleFull` (`maybeReachedServer = true`), koji pri ispadu Anthropic-a pojede limit bez stvarnog troška. Predlog: `if (nothing.notice == SearchNotice.CLAUDE_DOWN) { _state.update { it.copy(phase = nothing.copy(similar = SimilarStatus.FAILED)) }; return@launch }`, uz test sa brojačem poziva.

**N2. „Looking for something similar…“ ostaje zauvek ako se kuca dok traje lookup.** `SearchViewModel.kt:160-181` (`onQueryChange`): `running?.cancel()` prekida lookup, ali faza ostaje `NothingStreaming(LOADING)` ako živa pretraga ne da `Results`. Tekst čekanja tada visi, a Back se troši na `cancel()`. Isto ponašanje postoji i za `Loading` pre ove priče. Predlog: pre `running?.cancel()` dodati `_state.update { s -> (s.phase as? SearchPhase.NothingStreaming)?.takeIf { it.similar == SimilarStatus.LOADING }?.let { s.copy(phase = it.copy(similar = SimilarStatus.NOT_ASKED)) } ?: s }`.

**N3. TMDB deo lookup-a nema rok.** `domain/usecase/SimilarFinder.kt:61-68`: rok od 12 s važi samo za Claude (`:51`). Posle njega ide do 12 razrešavanja (do 2 `search` po predlogu) i do 12 `watchProviders`, najviše 4 odjednom (Semaphore). Kad je TMDB spor, to je u najgorem slučaju oko 9 talasa × rok OkHttp-a, uz tekst čekanja. Back to prekida, pa nema pada. Ipak bi `withTimeout` oko cele TMDB faze (npr. 8 s, sa `Found` od onoga što je stiglo ili `Unavailable(Timeout(TMDB))`) bio bolji za TV.

**N4. `SEED_MAX = 600` je manji od najdužeg `seedText`.** `GuardedClaude.kt:72` naspram `SimilarFinder.kt:79-88`: tri reda sa naslovom i originalnim naslovom od po 100 znakova daju oko 720 znakova, pa se treći red seče usred reči. Nije opasno (seče se, ne puni), ali je nedosledno. Predlog: `SEED_MAX = 800`, ili `SEED_TITLE_MAX = 80`, uz test da `seedText` od 3 maksimalna naslova staje u `SEED_MAX`. Komentari u `GuardedClaude.kt:71` i `domain/port/RecommendationPort.kt` pominju `ClaudePrompt.similarSeed`, a to ne postoji (pravo ime je `SimilarFinder.seedText`).

**N5. Fokus posle E2 → E1.** `AppViewModel.kt:62-65` čuva `focusKey` korena, tj. ključ kartice sa koje je otvoren E2. Na E1 `FocusHost` može da fokusira tu staru karticu baš u kadru pre nego što `similarTo` zameni fazu. Kartica zatim nestaje, pa fokus ostaje „nigde“ do prvog D-pad pritiska (`FocusHost.kt:60-61` ga vraća na `grid.first`). Pad ne postoji (`tryFocus` hvata `IllegalStateException`), a kad stignu kartice, `focusFirstResult` sve sredi. Kod `NONE`, `OFF` i `FAILED` prvi pritisak „propadne“. Predlog: u `findSimilar` postaviti `focusKey = SearchFocus.QUERY` za koren (`listOf(it.first().copy(focusKey = "query"))`), ili u `similarTo` tražiti fokus na polje.

**N6. Testovi.** Tvrdnje su uglavnom zaista dokazane, bez prave mreže i vremena:
- filter dostupnosti (flatrate na podržanoj usluzi; rent, free, druga usluga i greška provider-a ispadaju), original isključen, duplikat jednom, najviše 8, najviše 12 kandidata (`SimilarFinderTest`);
- Off daje 0 poziva porta, 0 TMDB poziva i 0 u knjizi; odgovor se knjiži kroz SpendGuard sa `MutableClock`; rok na virtuelnom vremenu; prazno; greška;
- Back prekida samo lookup (`awaitCancellation` + `finally`), novi upit odbacuje stari, E2 tok, `titleGrid`.

Rupe:
- nema testa za M1 (Show all tokom lookup-a) ni za N1;
- `nothingStreamingShowsSimilarRowAsResults` ne proverava da `showAll()` **ne** zove `find` ponovo. Dodati `assertEquals(1, asked.size)` posle `vm.showAll()`;
- `AppViewModel.findSimilar` i `similarConsumed` (skidanje steka, jednokratna potrošnja zahteva) nisu pod JVM testom. Kratak test: `navigate(Title)`, `findSimilar(card)`, pa `stack.size == 1`, `similarRequest == card`, `similarConsumed()` i `null`;
- „ključa nema = 0 HTTP zahteva“ za `similar` nije dokazano posebnim testom. Pokriva ga zajednički `send()` (testiran za `ask`), pa je ovo samo napomena;
- `clientSendsSimilarPromptAndParsesUpToTwelve` koristi `runBlocking` + MockWebServer na loopback-u, isto kao raniji testovi adaptera. Prihvatljivo;
- `ScreenUiTest.similar_nothingStreamingShowsSimilarRow` je samo kompajliran (#289). Pokrenuti ga na emulatoru pre spajanja na `main`.

## Provereno, bez nalaza

- **SpendGuard (AD-4):** `AppContainer` gradi `SimilarFinder(tmdb, claude, claudeClient)`, pa sekundarni konstruktor uvek ide kroz `guarded.similar(port, seed)`. Primarni konstruktor sa lambdom koriste samo testovi. `ClaudeClient` ostaje `private` u kontejneru.
- **Ključ i poruke:** `similar()` koristi isti `send()` (`charsetOk`, `Request` u `try`, `ioError` bez poruke). `lookSimilar` hvata `Exception` bez čitanja poruke i prosleđuje `CancellationException`. `SimilarFinder` hvata samo sopstveni `TimeoutCancellationException`. Nema novih `Log` poziva. U UI ide samo enum `SimilarStatus`.
- **Ispravnost:** `streamsOnSupported` traži flatrate sa `ServiceCatalog.byProviderId`, a nepoznata dostupnost znači „ne“. Isključivanje originala ide pre `distinctBy` i pre poziva dostupnosti. Ide se najviše do `MAX_RESULTS = 8` i `MAX_CANDIDATES = 12`, sa paralelizmom 4. Okidač je isti kao postojeća poruka `where_nothing_streaming` (posle `tmdbDone` i kad Claude nije `Pending`). E2 dugme postoji samo za `WhereToWatch.NotInRegion` i samo kad je `findSimilar != null`. Mreža fokusa i iscrtavanje koriste isti uslov, pa `requesterFor(SIMILAR)` nikad ne cilja nekomponovan element.
- **Back:** `isWaiting` pokriva `LOADING`. `cancel()` u tom slučaju čuva `last` i poruku, pa „Show all“ i dalje radi (pod testom).
- **Korutine:** `coroutineScope` + `async` daje strukturisano otkazivanje. Otkazivanje pozivaoca prekida i Claude i TMDB. Knjiženje je u `NonCancellable`.
- **Bez nove biblioteke, dozvole i hosta:** `build.gradle.kts` menja samo versionCode/ime (0.13-pilot). Manifest i zavisnosti nisu menjani.

---

## Ponovni pregled: cf69036 (Amelia, ispravke po #290)

- **Recenzent:** Recenzent, 2026-12-18. Samo čitanje `git show cf69036` (grana `dev/2.8-similar`). Gradle i emulator nisam pokretao (to radi Boby).

### Presuda: PRIHVAĆENO. M1 je zatvoren.

**M1 je zatvoren.** U `SearchViewModel.lookSimilar` sada postoji tačno predložena straža: ishod se upisuje samo ako je `activeQueryId == queryId`, `showAll == false` i faza je i dalje `NothingStreaming(LOADING)`. Između provere i `_state.update` nema suspenzije. `showAll()` uz to prekida traženje kad je `isWaiting`. Važi i za E2 put (`similarTo` postavlja `showAll = false`). Testovi `m1_showAllWhileLookingIsNotOverwritten` (pun i prazan `Found`) i `m1_showAllAfterTitleScreenIsNotOverwritten` dokazuju ponašanje koje korisnik vidi.

**N1 je zatvoren.** Kad je `notice == CLAUDE_DOWN`, odmah se postavlja `FAILED`, a `find` se ne zove. Test `n1_claudeDownSkipsSimilarCall` proverava `calls == 0`. Za E2 put je `notice` uvek `null`, pa tamo nema promene.

**N2 je zatvoren.** Provera ide posle provere „isti tekst“, pa slučajni `onValueChange` sa istim tekstom (npr. posle `similarTo`) ne prekida traženje. Prekid briše `activeQueryId` i vraća `NOT_ASKED`. To pokriva i kucanje ispod 3 slova, gde ranije ništa nije prekidalo traženje. Pod testom je (`n2_typingStopsSimilarLookup`).

**N5 je zatvoren.** `findSimilar` postavlja `focusKey = SearchFocus.QUERY` za koren. Polje upita je uvek u mreži, pa početni fokus uvek ima gde da sedne. Pod testom je (`n5_findSimilarFocusesQueryOnRoot`, pokriva i skidanje steka i `similarRequest`).

### Novo (N, ništa obavezno)

- **N7.** U oba M1 testa traženje prekida `showAll()`, pa se `gate.await()` otkaže, a ishod nikad ne stigne do nove straže. Testovi dokazuju ponašanje, ali ne i samu stražu kao drugu liniju odbrane. Predlog: test u kom `find` ignoriše otkazivanje (`withContext(NonCancellable) { gate.await() }`), pa se proverava da ishod ipak ne prepisuje `Show all`.
- Iz prvog pregleda ostaju otvoreni N3 (rok za TMDB fazu), N4 (`SEED_MAX` < `seedText`, pogrešno ime u komentarima) i dva sitna testa iz N6 (`showAll()` ne zove `find` ponovo; `similarConsumed()` vraća `null`). Ništa od toga ne blokira 0.13-pilot. Compose UI test `similar_nothingStreamingShowsSimilarRow` i dalje treba pokrenuti na emulatoru.
