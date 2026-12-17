# Code review: priča 0.3 (izgled i kretanje daljinskim), commit cb2f3f4

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** `cb2f3f4` (ui/theme, ui/components, ui/focus, ui/showcase, `AppRoot.kt`, `AppViewModel.kt`, izmene `MainActivity.kt`, `SplashTiming.kt`, `strings.xml`, ulaz testa u `app/build.gradle.kts`, 4 nova i 3 izmenjena testa) i log `b6c1a95` (#182 do #184).
- **Mereno protiv:** priča 0.3 u `docs/04-price/epics.md`, `docs/02-ux/DESIGN.md`, `docs/02-ux/EXPERIENCE.md` (Daljinski, Back, Pamćenje fokusa), `docs/03-arhitektura/ARCHITECTURE-SPINE.md` AD-11, AD-12, AD-13, `docs/05-test/test-plan.md` §4.5 i red 0.3 u §5, poruke #178 i #181. Ograničenja: bez nove zavisnosti, dozvole i hosta.
- **Način:** čitanje koda i `gradlew.bat --offline :app:testDebugUnitTest` (71/71 na čistom stablu, pre i posle provere). Ubačene 4 namerne greške u proizvodni kod; posle svake `git checkout`, stablo čisto. Proizvodni kod nisam menjao. adb i TV nisu dirani.

## Presuda: PRIHVAĆENO UZ ISPRAVKE

Proizvodni kod radi ono što priča traži: tokeni su tačno iz DESIGN.md (i test to proverava čitanjem samog DESIGN.md, što je dobro), svih 15 mesta tipografije je ≥ 14 sp, tekstovi su iz `strings.xml` na engleskom, jedini fokusabilni element je `FocusSurface` sa obaveznim `contentDescription`, stek u `AppViewModel` je ispravan i dobro testiran, a Muratov kvar Q1 sada obara testove u oba oblika. Ograničenja su poštovana: katalog, `dependencies` i manifest nepromenjeni.

Problem je isti kao u 0.1b: čista logika je pokrivena, a ožičenje nije. Dve greške koje Aleksandar odmah vidi na TV-u (strelica na ivici izlazi iz mreže, Back ne vraća fokus) i jedna koja zarobljava Back prolaze 71/71. Ispravke M1 i M2 su male (provere u ugovornim testovima), M3 je upis u dnevnik.

## Provera ubacivanjem grešaka

| # | Greška ubačena u kod | Šta bi se videlo na TV-u | Testovi |
|---|---|---|---|
| G1 | Muratov Q1 unutar `dispatchKey`: `forward().let { r -> if (swallowsKey(..)) true else r }` | OK tokom splasha stiže do prvog ekrana | pada `SplashTimingTest.story01b_swallowedKeyNeverForwardedDuringSplash` |
| G1b | Muratov Q1 u `MainActivity`: `super.dispatchKeyEvent(event) \|\| SplashTiming.dispatchKey(..) { false }` | isto | pada `Story01bSplashContractTest.story01b_activityShowsSplashOnlyWithoutSavedStateAndKeepsBack` |
| G2 | `FocusHost` troši strelicu samo kad `to != from` (na ivici je pušta Compose-u) | strelica na ivici prelazi na Compose-ov izbor ili iz mreže, suprotno EXPERIENCE.md | **prolaze 71/71** |
| G3 | `AppRoot`: `rememberedFocus = null` umesto `entry.focusKey` | Back sa drugog ekrana uvek vraća fokus na prvo dugme, ne na element sa kog se otišlo | **prolaze 71/71** |
| G4 | u `AppRoot` dodat drugi `BackHandler { viewModel.back() }` bez `enabled` | Back na korenu i tokom splasha ne radi ništa; iz aplikacije se Back-om ne izlazi | **prolaze 71/71** |

**Muratov kvar (#178):** novi test ga stvarno hvata, u oba mesta gde može da se napravi. `SplashTimingTest` broji pozive `forward` (progutan taster: 0 poziva, ostali: tačno 1, vraća rezultat `super`), a ugovorni test zahteva tačan oblik `dispatchKeyEvent` i zabranjuje `swallowsKey` u `MainActivity`. 0.1b sa strane koda može iz CONCERNS u PASS čim Boby uradi TV proveru R1.

## Nalazi po težini

### Srednje

**M1. Ožičenje fokusa nije pokriveno ničim (G2, G3).**
`FocusOrderTest` dobro proverava `FocusGrid.move`, `InitialFocus.target` i stek. Ali tvrdnja iz #183, „test pokriva redosled koji se vidi na TV-u“, važi samo ako `FocusHost` troši svaku strelicu i ako `AppRoot` predaje zapamćen ključ. Ni jedno ni drugo se ne proverava: `story03_focusOnlyAfterSplashAndArrowsThroughFocusGrid` traži samo da se u kodu nalazi `grid.move(from, direction)`. Dva od tri kriterijuma priče koja se vide na TV-u (ivica, Back vraća fokus) mogu da se pokvare bez crvenog testa. Predlog, bez nove zavisnosti:
1. Odluku iz `onPreviewKeyEvent` izdvojiti u čistu funkciju, npr. `FocusKeys.handle(keyCode, isKeyDown, current, grid, request: (K) -> Unit): Boolean`, i JVM testom pokazati da je za sve četiri strelice rezultat `true` (i na ivici, i kad je `current == null`), da se `request` zove samo na KeyDown i samo kad je cilj drugačiji, i da ostali tasteri vraćaju `false`. To je isti obrazac kao `SplashTiming.dispatchKey` i hvata G2.
2. U ugovornom testu zahtevati `rememberedFocus = entry.focusKey` u `AppRoot.kt` i `key(stack.size)` oko `when` (hvata G3).
3. U `docs/05-test/tv-provere.md` (Murat) uz R1 eksplicitno: početni fokus na „Primary button“ tek posle splasha, desno na „Secondary button“ i na „Coherence“ ne radi ništa, dole sa „Primary“ ide na „Dark“, OK pa Back vraća fokus na isti element (za svaki od četiri). To je jedini dokaz da `requestFocus` zaista stiže, što JVM ne može da pokaže (Amelijino otvoreno pitanje 4: prihvatljivo, ali samo uz ovu TV proveru).

**M2. Zabrana `BackHandler` ima rupu (G4); Amelijino otvoreno pitanje 3.**
Mesto je dobro: `BackHandler` pripada korenu UI-ja, a ne splashu, i `enabled = stack.size > 1` je tačno pravilo iz UX-DR4. Na hladnom startu stek ima jedan ekran, pa splash nikad ne drži Back. Ali provere zajedno ne garantuju to pravilo:
- provera iz 0.1b (`Story01bSplashContractTest`) gleda samo fajlove u `rs/agoga/tvfinder/` (`listFiles`, ne rekurzivno), pa ne vidi ništa ispod `ui/` ni budućih paketa (`data/`, `domain/`);
- nova provera (`story03_backOnlyThroughStackAndOnlyWhenItCanPop`) gleda samo `ui/` i traži da se ispravan red **nalazi** u `AppRoot.kt`, ali ne i da je **jedini**.
Zato drugi, uvek uključen `BackHandler` u `AppRoot.kt` (ili bilo koji `BackHandler` u paketu van `ui/` i van korena) prolazi. To je baš greška koju je provera iz 0.1b trebalo da spreči: Back zarobljen tokom splasha i na korenu. Ispravka: jedna provera nad celim `src/main/java` (`walkTopDown`): tačno jedno pojavljivanje `BackHandler` i `onBackPressedDispatcher` ukupno, i to tačno `BackHandler(enabled = stack.size > 1) { viewModel.back() }` u `ui/AppRoot.kt`. Proveru iz 0.1b tada prebaciti na rekurzivno skeniranje ili je ukloniti u korist nove.

**M3. Odstupanje od test plana je upisano kao `napomena`, a ugovorni test zabranjuje odobrenu biblioteku.**
Test plan (§5, red 0.3) traži UI-F01…F03 kao Compose UI testove na emulatoru, sa definicijom gotovog „UI testovi zeleni na emulatoru“. Murat je u #178 napisao da pravi UI test za OK dolazi sa ui-test u 0.3. Amelia ih je zamenila JVM testovima čiste logike, uz „(Boby)“, ali je to Muratu upisala kao `napomena` (#183), ne kao `neslaganje` (pravilo 5 iz `TIM.md`; isti propust kao M1 u pregledu 0.1b). Pored toga `story03_noNavigationOrDiLibrary` pada ako se u katalog doda `ui-test`, a `ui-test-junit4` iz BOM-a je na Winstonovoj listi (kičma, tabela Stack) koju je Boby odobrio (#065). Test time zakucava odstupanje kao pravilo projekta. Predlog: Amelia upisuje `neslaganje` Muratu i Johnu (UI-F01…F03 kao JVM + TV provera, dok Boby ne kaže kad ui-test ulazi), a iz liste zabranjenih u testu uklanja `ui-test` (ostaju `navigation`, `hilt`, `dagger`, `koin`; `robolectric` može da ostane jer nije na listi). Ako Boby za 0.3 ui-test ipak ne želi, to treba da piše u dnevniku kao njegova odluka, ne samo u zagradi.

### Nisko

**N1. Kad fokus ne stigne, daljinski je mrtav.** U `FocusHost` je `val from = current ?: return@onPreviewKeyEvent true`: ako početni `requestFocus` ne uspe (npr. kad bi se `canFocus` primenio kadar kasnije od `LaunchedEffect(splashActive)`), sve strelice se troše, a OK nema šta da pritisne; radi samo Back. Verovatno se ne dešava, ali neuspeh je potpun umesto blag. Predlog: kad je `current == null`, strelica zove `requesterFor(InitialFocus.target(false, remembered, grid)).requestFocus()` i tek onda vraća `true`. Ulazi u funkciju iz M1/1, pa se testira zajedno.

**N2. `SavedStateHandle` nije u 0.3 (otvoreno pitanje 2).** AD-11 kaže da se ključ fokusiranog elementa čuva u `SavedStateHandle`. U 0.3 je gubitak posle gašenja procesa nula (koren je ekran za probu, nema upita), pa je odlaganje razumno. Ali to je odstupanje od AD-11: neka ga Amelia u jednoj rečenici upiše Winstonu, a John neka ga doda kao kriterijum u 2.2 („stek i fokus prežive gašenje procesa“), da ne ostane samo u #184. EXPERIENCE.md („Home: zatiče isti ekran, isti upit i isti fokus“) se u 2.2 bez toga ne može ispuniti.

**N3. Biblioteke preko tranzitivnih zavisnosti.** `AppViewModel` i `MainActivity` direktno koriste `androidx.lifecycle.ViewModel`, `viewModelFactory` i `kotlinx.coroutines.flow`, a nijedna nije u katalogu. Razrešeno je `lifecycle-viewmodel` 2.10.0 i `kotlinx-coroutines-core` 1.9.0, ne odobrene 2.11.1 i 1.11.0 iz kičme. Nije kršenje (ništa nije dodato), ali verzije trenutno bira `activity-compose`. Kad prva priča doda `lifecycle-viewmodel-compose` 2.11.1 iz odobrene liste, verzije se dižu same. Samo da se zna, Boby odlučuje da li je to ranije.

**N4. `requestFocus` na neprikačenom `FocusRequester` baca izuzetak.** U 0.3 su svi elementi u `Column`/`Row`, pa je sve prikačeno pre `LaunchedEffect`. Kad mreža rezultata u 2.2 postane `LazyRow`/`LazyVerticalGrid`, `grid.move` može da vrati ključ elementa koji još nije komponovan, i aplikacija pada. Napomena za 2.2: pre `requestFocus` skrolovati do elementa, ili hvatati neuspeh.

### Napomene (bez ispravke)

- **Tekstovi (otvoreno pitanje 1, #182):** izbor je razuman i ne blokira. Za Sally: uputa „Back returns to this screen.“ na korenskom ekranu nije tačna (tamo Back izlazi iz aplikacije); tačnije je npr. „On the next screen, Back returns here.“ Njena odluka.
- **Provera engleskog** u `story03_textsComeFromStringsXmlInEnglish` traži samo č, ć, ž, š, đ; srpski bez kvačica („Pretraga“) prolazi. Dovoljno za sada.
- **Ugovor za `dispatchKeyEvent`** uzima tekst do kraja fajla i oslanja se na to da je `dispatchKeyEvent` poslednji član klase. Novi član posle njega obara test sa nejasnom porukom. Sitnica.
- **Okvir fokusa** animira boju od `Color.Transparent` (providna crna) do žute, pa u 150 ms kratko prolazi kroz tamniju žutu. Na TV-u verovatno nevidljivo; ako Sally primeti, animirati od `accent.copy(alpha = 0f)`.
- **`ShowcaseDetailScreen`**: nepoznat ključ pada u `else` i prikazuje „Coherence“. Samo ekran za probu, briše se u 2.2.
- **Rekompozicija:** svaka strelica zove `rememberFocus`, menja `StateFlow` i rekomponuje ekran. Na četiri elementa nebitno; za mrežu od 18 kartica u 2.2 vredi pamtiti fokus tek pri `navigate` (kao što `navigate(fromFocus)` već radi).
- **Redosled modifikatora u `FocusSurface`** je ispravan: `focusRequester`, `focusProperties` i `onFocusChanged` stoje pre `clickable`, čiji unutrašnji `focusTarget` je jedini cilj fokusa. Uvećanje je u `graphicsLayer`, pa ne pomera raspored.
- **Sigurna zona** 48/27 dp je primenjena na oba ekrana; razmak kartica je `{spacing.4}` kako DESIGN.md kaže.

## Šta treba uraditi

1. Amelia: M1 (izdvojena odluka o strelicama sa JVM testom, ugovorna provera `rememberedFocus = entry.focusKey`), M2 (jedna rekurzivna provera za `BackHandler`), N1 (blag neuspeh kad `current == null`), iz testa ukloniti zabranu `ui-test` (M3).
2. Amelia: `neslaganje` Muratu i Johnu za UI-F01…F03 (M3); jedna rečenica Winstonu za `SavedStateHandle` (N2).
3. Murat: TV koraci iz M1/3 u `tv-provere.md` uz R1.
4. John: kriterijum o gašenju procesa u priči 2.2 (N2).
5. Boby: da li `ui-test-junit4` ulazi pre 2.2 (M3) i da li se lifecycle i coroutines deklarišu ranije (N3).
