---
title: Adversarial pregled kičme arhitekture — TV Finder v1
reviewed: [ARCHITECTURE-SPINE.md, ODLUKE-I-OBRAZLOZENJA.md]
cross-checked: [docs/02-ux/EXPERIENCE.md]
date: 2026-12-17
method: parovi jedinica nivo niže, svaka poštuje sve AD doslovno, a ipak se ne spajaju
---

# Adversarial pregled kičme — TV Finder v1

## Presuda

Kičma dobro zaključava granice prema spolja (ključevi, Claude ugovor, TMDB kao jedini izvor, katalog usluga), ali ne kaže **ko je vlasnik promenljivog stanja unutar aplikacije**: knjige potrošnje, stanja rezultata upita, stanja ključeva, keševa i trenutka kad se `LaunchPlan` računa. Takođe se na tri mesta direktno sudara sa `docs/02-ux/EXPERIENCE.md` (jezik UI-ja, ekran Settings, uzrok pada Claude-a). Našao sam 12 rupa: 4 kritične, 5 visoke težine, 3 srednje. Svaka ima predlog pravila od jedne ili dve rečenice koje se može dodati kao novi ili pooštren AD.

Težina: **K** = kritična (dve priče se ne spajaju ili se gubi novac/podatak), **V** = visoka (tihi pogrešan prikaz, ponovni rad), **S** = srednja.

---

## R1 — Ko piše u knjigu potrošnje (K)

**Par:** priča „Claude adapter“ (`data/claude`) i priča „QueryRouter + SpendGuard“ (`domain`).

- Developer adaptera vidi `usage.input_tokens/output_tokens` u odgovoru i, pošto AD-4 kaže da se potrošnja „računa iz `usage` svakog odgovora“, a `SettingsPort` drži „potrošnju tekućeg meseca“, upisuje trošak direktno kroz `SettingsPort` u adapteru.
- Developer `QueryRouter`-a čita AD-4 („`SpendGuard` vodi mesečni zbir“) i posle uspešnog `ClaudeAnswer` zove `spendGuard.record(...)`.
- Rezultat: dvostruko knjiženje. Ili obrnuto (oboje pretpostave da drugi knjiži): nula.

**Pogoršanja koja AD-ovi ne pokrivaju:**
1. **Naplaćeni neuspesi.** AD-3 mapira `stop_reason = max_tokens`, `refusal` i neispravan JSON u `ClaudeUnavailable`. Ti odgovori imaju `usage` i Anthropic ih naplaćuje, ali `Result` sa greškom ne nosi `usage`, pa se trošak gubi. Sa thinking-om na Opus 5.5 `max_tokens` odgovor je baš najskuplji.
2. **Probni poziv „Proveri“** sa ekrana Ključevi (ODLUKE §1) troši tokene mimo `QueryRouter`-a i `SpendGuard`-a.
3. **Provera nije atomska.** Dva potvrđena upita u brzom nizu (glas pa OK) oba prođu `potrošeno + 0,05 ≤ limit` pre nego što ijedan zaknjiži.
4. **Prelaz meseca.** `SettingsPort` čuva jedan broj „potrošnja tekućeg meseca“ bez oznake meseca; nije rečeno ko ga nulira i kada (pri čitanju? pri pokretanju?).

**Pravilo (pooštren AD-4):** *Jedini pisac knjige potrošnje je `SpendGuard`, kroz `reserve()` pre poziva i `settle(usage)` posle svakog HTTP odgovora koji ima `usage` (uključujući `refusal`, `max_tokens` i neparsiv JSON), pod `Mutex`-om; svaki poziv ka Anthropic-u, i probni, ide kroz `SpendGuard`. Knjiga se čuva kao `(yearMonth, usdMicros)`, a `SpendGuard` je nulira kad `Clock` pokaže novi mesec; adapteri nikad ne pišu u `SettingsPort`.*

Posledica za ugovor porta: `ClaudePort` vraća `ClaudeCallResult(usage: Usage?, outcome: Result<ClaudeAnswer, AppError>)`, ne goli `Result`.

---

## R2 — Ko drži stanje rezultata upita i šta se dešava sa zakasnelim odgovorom (K)

**Par:** priča „Search ekran / SearchViewModel“ i priča „QueryRouter“.

- AD-3: TMDB rezultat se prikazuje čim stigne, Claude ga „zamenjuje ili dopunjuje“. AD-11: ViewModel izlaže `StateFlow<UiState>`.
- Developer A pravi `QueryRouter.route(q): Flow<QueryResult>` koji emituje dva puta. Developer B pravi `suspend fun route(q): QueryResult` i očekuje jedan rezultat, pa sam paralelno zove TMDB u ViewModel-u. Oba poštuju AD-ove.
- **Trka:** Aleksandar potvrdi „nešto mračno“, pa pre Claude odgovora (do 20 s) izgovori „Severance“. Zakasneli Claude odgovor za prvi upit pregazi rezultate drugog. Nijedan AD ne traži poništavanje ili oznaku upita.
- **„Zameni ili dopuni“** nije definisano: kad `intent = title`, da li Claude-ovi TMDB pogoci zamenjuju mrežu sirovog teksta? Kad `recommend`, UX prebacuje E1 na red „Suggestions“, što je drugi oblik stanja. Deduplikacija po `TitleRef` nije propisana.
- **Živa pretraga dok kuca** (UX 0,4 s debounce): da li je debounce u ViewModel-u ili u `QueryRouter`-u? Dva developera će ga napraviti na dva mesta.

**Pravilo (novi AD-13):** *`QueryRouter` izlaže `fun results(q: Query): Flow<QueryState>` sa `queryId`, a `SearchViewModel` ga skuplja kroz `flatMapLatest`, pa novi upit poništava stari (i njegov Claude poziv); nijedan rezultat bez trenutnog `queryId` ne sme da stigne do `UiState`. Pravilo spajanja je u `QueryRouter`-u: `title` zamenjuje mrežu sirovog teksta, `recommend` daje zaseban `Suggestions` sadržaj, duplikati po `TitleRef` se uklanjaju; debounce žive pretrage živi samo u `SearchViewModel`-u, a živa pretraga zove TMDB port direktno, ne `QueryRouter`.*

---

## R3 — Dva rečnika grešaka i gubitak uzroka (K)

**Par:** priča „Claude adapter“ i priča „Search ekran (traka obaveštenja)“; drugi par „Status/Settings ekran“ i `QueryRouter`.

- AD-10 kaže: adapter vraća jedan od 7 `AppError` (`KeyMissing`, `KeyRejected`, `RateLimited`, `SpendLimitReached`…). AD-3 kaže: svaka Claude greška „se mapira u `ClaudeUnavailable`“ — tip koji nije u AD-10 listi.
- Developer adaptera mapira u `AppError`; developer `QueryRouter`-a kolapsira sve u `ClaudeUnavailable` (doslovno AD-3). UX (`EXPERIENCE.md` „Kad Claude ne odgovori“ i tačka 4 sažetka) traži **različitu rečenicu po uzroku**: mreža / ključ nedostaje / limit / Off / greška. Posle kolapsa uzrok je izgubljen, pa ekran ne može da ispuni UX.
- Nedefinisano mapiranje: `stop_reason=refusal` i `max_tokens` (→ `BadResponse`?), Anthropic 529 overloaded (→ `ServiceDown` ili `RateLimited`?), `RateLimited` nema `which`, pa se ne zna da li je TMDB ili Claude. Wikidata 429 u `LaunchPlanner`-u nema definisan ishod (pretpostavljam `Home`, ali nije napisano).
- **Korutine:** „izuzeci ne izlaze iz adaptera“ + „sve mapiraj u Result“ → naivni `catch (e: Exception)` proguta `CancellationException`, pa `flatMapLatest` iz R2 ne može da poništi poziv.
- Rok: AD-10 Claude čitanje 20 s; UX `[PRETPOSTAVKA]` 10 s rok pa pad. Nije rečeno ko drži rok (OkHttp timeout ili `withTimeout` u `QueryRouter`-u).

**Pravilo (pooštren AD-10 i AD-3):** *`AppError` je jedini rečnik i dobija `ClaudeOff` i `Timeout(which)`, a `RateLimited` dobija `which`; `ClaudeUnavailable` je omotač `ClaudeUnavailable(cause: AppError)` koji nosi uzrok do `UiState`, a tabela HTTP status / `stop_reason` → `AppError` po servisu je deo kičme (refusal, max_tokens, neparsiv JSON → `BadResponse(CLAUDE)`; 529 → `ServiceDown(CLAUDE)`). Adapteri nikad ne hvataju `CancellationException`; rok za Claude je `withTimeout` u `QueryRouter`-u (vrednost u podešavanjima), a OkHttp timeout je samo mrežna zaštita.*

---

## R4 — Jezik UI-ja i razloga: kičma i UX kažu suprotno (K)

**Par:** priča „strings.xml / bilo koji ekran“ (piše je Amelia po AD-12) i ista priča po `EXPERIENCE.md`.

- AD-12: svi tekstovi srpski latinica, engleski samo kao `values-en` ako Aleksandar odluči (#019); Claude `reason` na srpskom.
- `EXPERIENCE.md`: „tekstovi koji se vide na ekranu su na engleskom (Aleksandar, #033)“ i „razlozi preporuka … takođe na engleskom (Boby #035)“. Svi UX tekstovi su navedeni doslovno na engleskom.
- Dve priče koje obe poštuju svoj izvor proizvode različit `strings.xml` i različit sistemski prompt. Kičma je ovde zastarela u odnosu na novije odluke (#033, #035).

**Pravilo (zamena AD-12):** *Jezik UI-ja i `reason` određuje poslednja numerisana Aleksandrova odluka u `KOMUNIKACIJA.md` (trenutno #033/#035: engleski); podrazumevani `res/values/strings.xml` je na tom jeziku, a sistemski prompt jezik `reason`-a uzima iz iste konstante. Upit ostaje na bilo kom jeziku, govor ostaje `sr-RS`.*

---

## R5 — `LaunchPlan` računat jednom, instalirano proverava se stalno (V)

**Par:** priča „Details ekran + LaunchPlanner“ i priča „launcher adapter“; treći učesnik „InstalledAppsPort“.

- AD-7: `LaunchPlanner` računa plan „pri otvaranju detalja“. AD-8: instalirane se proveravaju „na svaki `onResume`“. Aleksandar otvori detalje, pritisne Netflix, vrati se Back-om (onResume), ili deinstalira/instalira aplikaciju: instalirano je osveženo, plan nije. Ko ga preračunava? Nije propisano.
- AD-7 daje launcher adapteru pravo da „uslugu tretira kao neinstaliranu“ kad nema launch intent-a. To je **drugi vlasnik** stanja „instalirano“ pored `InstalledAppsPort`. Port launchera ne vraća ishod, pa UI ne zna da se to desilo.
- **Neslaganje sa međukorakom E3:** UI bira E3 („Potraži ovaj naslov“) samo za `Home`. Kad `TitleLink` padne na `Home` unutar adaptera (AD-7), korisnik završi na početnom ekranu usluge **bez** E3 i bez naziva koji treba da potraži.
- Oblik `TitleLink(uri, extras)`: domain ne sme `android.*`, pa `extras` nije `Bundle`; Netflix extra `source` mora biti String `"30"`. Developer A koristi `Map<String, Any>`, developer B `Map<String, String>`; adapter mora da pogađa tip. Plan ne nosi `ServiceId`.
- Koje grupe dostupnosti daju dugme? `flatrate` sigurno; da li „Netflix“ u `buy` (redak, ali TMDB to vraća) dobija dugme? `AvailabilityResolver` i `LaunchPlanner` oba mapiraju `provider_id → ServiceId` iz kataloga; dva mesta za isto mapiranje.

**Pravilo (pooštren AD-7 i AD-8):** *`DetailsViewModel` preračunava `LaunchPlan` iz keširanih detalja i Wikidata ID-ja kad god `InstalledAppsPort` emituje novo stanje (njegov `StateFlow`, osvežen na `onResume`), a `LauncherPort.launch(plan): LaunchOutcome` (`OpenedTitle`, `OpenedHome`, `NotInstalled`) vraća ishod; na `TitleLink → Home` pad UI prikazuje E3 posle povratka, a na `NotInstalled` traži osvežavanje `InstalledAppsPort`-a, nikad sam ne menja stanje. `LaunchPlan` nosi `ServiceId`, `extras: Map<String, String>`, a `AvailabilityResolver` je jedini koji mapira `provider_id` u `ServiceId` i daje dugme samo za `flatrate`.*

---

## R6 — Keš u memoriji: ko ga drži i koliko živi (V)

**Par:** priča „TMDB adapter“ i priča „LaunchPlanner / DetailsViewModel“.

- „Odloženo“ i ODLUKE §6 kažu: TMDB detalji i Wikidata ID-jevi se keširaju u memoriji tokom sesije. Ne kaže se gde. Developer A stavi `HashMap` u `TmdbClient`; developer B keš u `DetailsViewModel`; developer C u `LaunchPlanner` za Wikidata. Dupli keš, ili keš u ViewModel-u koji nestaje Back-om, pa svako vraćanje na isti naslov ponovo zove Wikidata (429).
- „Sesija“ nije definisana (proces? dok je Activity živa? dok je aplikacija u prvom planu?).
- Ključ keša: `TitleRef` nije dovoljan jer detalji imaju `sr-RS` pa `en-US` dopunu; da li se kešira spojeni rezultat?
- UX: E2 se otvara „odmah sa onim što je bilo na kartici“. Kartica iz pretrage i detalji imaju različit oblik; kičma nema deljeni model `TitleSummary` koji Search prosleđuje Details-u.

**Pravilo (novi AD-14):** *Keševi su isključivo u adapterima `data/` (TMDB detalji po `TitleRef`, spojeni sr-RS+en-US; Wikidata po QID-u), ograničeni LRU-om (npr. 100 stavki), žive koliko proces, i niko iznad adaptera ne kešira odgovore porta. Navigacija na detalje nosi `Screen.Details(summary: TitleSummary)` gde je `TitleSummary(ref, name, year, posterPath)` jedini model kartice za sve liste.*

---

## R7 — Stanje ključeva ima dva vlasnika (V)

**Par:** priča „Ključevi ekran (Proveri)“ i priča „Status/Settings ekran“; posredno `QueryRouter`.

- Ključevi ekran radi probni poziv i zna „radi / ne radi“. `QueryRouter` u radu dobija `KeyRejected(CLAUDE)`. Status ekran (UX E4: **Working / Missing / Not working** i „Check again“) treba da prikaže jedno od toga. `KeyStorePort` samo čuva šifrat; nijedan port ne drži `KeyStatus`. Svaki ekran će izmisliti svoj.
- Probni poziv za Anthropic: kroz koji port? Ako ga Keys ViewModel radi direktno preko OkHttp-a, krši AD-11 i zaobilazi `SpendGuard` (R1).
- Promena ključa: ako Claude adapter dekriptuje ključ jednom i drži ga u polju, novi ključ ne važi do restarta; ako dekriptuje na svaki poziv, Keystore operacija ide na glavnoj niti (R9).
- UX `[PRETPOSTAVKA #028]` kaže da na TV-u nema polja za unos ključa, a ODLUKE §1 kaže da ga ima. Ekran „Ključevi“ (kičma) i E4 Settings (UX) nisu isti ekran; struktura `ui/` u kičmi nema `settings/`, a UX nema `keys`/`status`.

**Pravilo (novi AD-15):** *`KeyStatusRepository` (implementira `KeyStatusPort`) je jedini vlasnik `StateFlow<Map<KeyId, KeyStatus>>` (`Missing`, `Unverified`, `Working`, `Rejected`); pišu mu samo `KeyStorePort` pri čuvanju (→ `Unverified`), probni poziv kroz `TmdbPort.ping()`/`ClaudePort.ping()` (Claude ping ide kroz `SpendGuard`) i svaki adapter koji dobije 401/403 (→ `Rejected`). Adapteri čitaju ključ iz `KeyStorePort` na svaki poziv preko in-memory dekriptovane kopije koju `KeyStorePort` poništava pri upisu; ekrani su `ui/settings` (E4) i `ui/keys`, a mapu ekrana usklađuje Sally pre prve UI priče.*

---

## R8 — Podešavanja: konfiguracija i knjiga u istom portu, bez vlasnika podrazumevanih vrednosti (V)

**Par:** priča „Settings ekran (limit ◀ $5 ▶)“ i priča „SpendGuard“.

- `SettingsPort` drži i konfiguraciju (model, limit, cene) i promenljivu knjigu (potrošnja). Settings ekran piše limit na svaki pritisak strelice; `SpendGuard` piše potrošnju. Dva pisca istog `SharedPreferences` fajla, `apply()` vs `commit()` nije propisano, nema obaveštenja (UX: „red potrošnje odmah prikazuje Limit reached“ kad se limit smanji).
- UX ima **Off** kao vrednost limita; kičma nema taj pojam (limit 0? null? poseban flag?). Dva developera, dve predstave.
- Model i cene po MTok su nezavisna podešavanja: promena modela na Haiku bez promene cena tiho knjiži Opus cene. Gde su podrazumevane vrednosti (domain konstante? adapter?) nije rečeno. Procena 0,05 USD je u AD-4 tvrdo upisana, iako AD-4 kaže da brojke nisu u poslovnoj logici.
- Kičma ne kaže kako se menja model ni cene (nema UI-ja za to u UX-u) — znači samo kroz kod, pa „u podešavanjima, ne u kodu“ je fikcija.

**Pravilo (pooštren AD-4 / konvencija Podešavanja):** *`SettingsPort` nosi samo konfiguraciju i izlaže je kao `StateFlow<Settings>`; limit je `SpendLimit.Off | SpendLimit.Usd(Int)`, a model i cene su jedan zapis `ModelPricing(modelId, inPerMTok, outPerMTok, estimatePerCall)` iz tabele podrazumevanih vrednosti u `data/settings`, tako da se ne mogu razići. Knjiga potrošnje je zaseban `SpendLedgerPort` čiji je jedini pisac `SpendGuard` (R1), takođe izložen kao `StateFlow`.*

---

## R9 — Niti i dispečeri (V)

**Par:** priča „TMDB/Claude adapter“ i priča „ViewModel“.

- Konvencija „suspend i Flow u portovima, `viewModelScope`“ ne kaže ko prelazi na `Dispatchers.IO`. OkHttp `execute()` je blokirajući; Keystore dekriptovanje i `SharedPreferences` čitanje su I/O. Developer adaptera pretpostavlja da ViewModel zove sa IO; developer ViewModel-a pretpostavlja da su portovi main-safe. Rezultat: mrežni poziv na glavnoj niti (`NetworkOnMainThreadException` u debug-u ili zamrznut fokus na TV-u).
- `SpeechRecognizer` mora na glavnoj niti; adapter koji sve gura na IO ga lomi.
- `SpendGuard` u domain-u bez `Mutex`-a (R1).

**Pravilo (novi red u Konvencijama „Asinhronost“):** *Svaka suspend funkcija i Flow porta je main-safe: adapter sam prelazi na injektovan `IoDispatcher` za mrežu, Keystore i disk, a `platform/speech` ostaje na `Main`; domain ne zna za dispečere, a deljeno promenljivo stanje u domain-u (`SpendGuard`, keš u adapterima) čuva `Mutex`.*

---

## R10 — Opseg ViewModel-a bez navigation biblioteke (S)

**Par:** priča „AppViewModel / navigacija“ i priča „DetailsScreen“.

- AD-11: stek `Screen` u `AppViewModel`-u, svaki ekran ima svoj ViewModel, bez navigation biblioteke. Bez `NavBackStackEntry` svi `viewModel()` pozivi u jednoj Activity dele `ViewModelStoreOwner` Activity-ja: otvaranje drugog naslova vrati **isti** `DetailsViewModel` sa starim naslovom, osim ako ga developer ne keyuje. Jedan developer keyuje po `TitleRef`, drugi ne; ViewModel-i se nikad ne čiste.
- UX tačka 6: „čuvanje stanja (upit, rezultati, fokus) dok je aplikacija u pozadini“. Ništa u kičmi ne kaže `SavedStateHandle` ni šta preživljava smrt procesa.

**Pravilo (pooštren AD-11):** *Svaki unos u steku dobija stabilan ključ (`Screen` + argument), ViewModel se pravi sa `viewModel(key = …)` i fabrikom iz `AppContainer`-a, a `AppViewModel` čisti ViewModel-e skinute sa steka; upit i stek `Screen`-ova idu u `SavedStateHandle`, rezultati se posle smrti procesa ponovo traže, ne čuvaju.*

---

## R11 — Govor: ko šalje upit i ko traži dozvolu (S)

**Par:** priča „SpeechAdapter“ i priča „SearchViewModel“; plus `MainActivity`.

- AD-9: `Final(text)` „ulazi u isti `QueryRouter` … pošto se prikaže u polju“. Ko potvrđuje: ViewModel na `Final`, ili čeka OK? UX kaže automatski (rezultati stižu posle glasa). Dvosmisleno.
- `RECORD_AUDIO` se traži „pri prvom pritisku“; zahtev za dozvolu traži Activity (`ActivityResultLauncher`), a composable ne sme zvati portove. Ko je vlasnik? `SpeechPort` ne može (nema Activity), ViewModel ne može.
- Dugme mikrofona na daljinskom (`KEYCODE_SEARCH`/`VOICE_ASSIST`) stiže u `MainActivity.dispatchKeyEvent`, ne u `SearchScreen`. Nije propisan put do `SearchViewModel`-a.
- UX razlikuje „nije prepoznato / nema dozvole / ne postoji na TV-u“; `Error(kind)` nema definisan skup.

**Pravilo (pooštren AD-9):** *`SearchViewModel` na `Final(text)` upisuje tekst u stanje i odmah ga šalje kao potvrđen upit; `Error.kind` je `NoMatch | NoPermission | Unavailable | LanguageUnsupported | Other`. Dozvolu traži `SearchScreen` preko `rememberLauncherForActivityResult` na zahtev iz `UiState`, a `MainActivity` prosleđuje taster mikrofona kao događaj u `AppViewModel`, koji ga predaje aktivnom ekranu.*

---

## R12 — Dijagnostika zaobilazi portove (S)

**Par:** priča „Dijagnostika ekran“ (Murat) i priče za `platform/*`.

- Dijagnostika (ODLUKE §7) prikazuje `isRecognitionAvailable`, podržane jezike, stanje paketa, probno pokretanje. Najlakše je da `ui/diagnostics` direktno koristi `PackageManager` i `SpeechRecognizer`, čime: (a) krši AD-11 (ekran zove platformu), (b) dokazuje da radi **drugi** kod, ne onaj koji koriste prave priče, pa T3, T5, T6 ne dokazuju FR-9/FR-13.
- Netflix `titleLinkVerified` postaje `true` posle TV provere, ali `ServiceCatalog` je statičan domain kod; dijagnostika mora moći da pokrene `TitleLink` iako je zastavica `false`, a to `LaunchPlanner` po AD-7 zabranjuje.

**Pravilo (novi red uz AD-7/AD-9):** *Dijagnostika koristi isključivo iste portove kao prave priče (`InstalledAppsPort`, `LauncherPort`, `SpeechPort`) i dobija samo jedan dodatni ulaz, `LaunchPlanner.forcedTitleLink(service, ref)`, dostupan samo u debug buildu; `titleLinkVerified` se menja isključivo izmenom `ServiceCatalog`-a kroz priču, posle zapisa T3 u dnevnik.*

---

## Manje primedbe (bez novog pravila)

- AD-2 „3–10 preporuka“ vs UX „3 do 6“: odseca li `data/claude` na 10 ili `QueryRouter` na 6? Predlog: šema i prompt traže do 6, aplikacija odseca na 6.
- AD-3 „TMDB put uvek radi“ ne važi kad TMDB ključ nedostaje; tada nema ni pretrage ni rezolucije Claude preporuka. Treba jedan red: bez TMDB ključa E1 prikazuje samo „TMDB key missing, see Settings“, Claude se ne zove (preporuke se ionako ne mogu razrešiti, a trošile bi novac).
- AD-2 „Claude nikad ne bira uslugu“ ne kaže šta radi dugme UX „Search as title“ (prisilni `intent=title`): ide li u Claude ponovo (trošak) ili samo na TMDB sirovi tekst? Predlog: samo TMDB, bez Claude-a.
- AD-7 „najviše jedan Wikidata poziv po otvaranju detalja“: kad Disney+/Max dobiju linkove trebaće tri svojstva; propisati `wbgetentities&props=claims` jednim pozivom za sve iz kataloga.
- AD-10 globalni timeout 5/15 s i Claude 20 s: OkHttp nema timeout po zahtevu bez `newBuilder()`; propisati `sharedClient.newBuilder().readTimeout(...)` za Claude da ne nastanu dva nezavisna klijenta.

## Redosled popravke

1. R1 + R8 (novac), R3 (uzrok greške, potreban za UX), R4 (jezik, utiče na svaki `strings.xml`) pre prve priče koja dira Claude ili UI tekst.
2. R2, R5, R6, R7, R9 pre priča Search, Details i Settings.
3. R10–R12 pre prve UI priče i dijagnostike.
