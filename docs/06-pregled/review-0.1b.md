# Code review: priča 0.1b (splash ekran u aplikaciji), commit 8b157c9

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** `Splash.kt`, `SplashTiming.kt`, izmena `MainActivity.kt`, `SplashTimingTest.kt`, `Story01bSplashContractTest.kt`, ulaz testova u `app/build.gradle.kts`.
- **Mereno protiv:** priča 0.1b (`docs/04-price/epics.md`), `docs/02-ux/BRAND.md` „Splash“, sloj 2, poruke #165–#168, Bobyjeva ograničenja (bez nove zavisnosti, plugina, dozvole i hosta; release nikad debuggable).
- **Način:** čitanje koda i `gradlew.bat --offline :app:testDebugUnitTest` (38/38 na čistom stablu, pre i posle provere). Ubačeno 5 namernih grešaka u proizvodni kod da se vidi da li testovi padaju, posle svake `git checkout`, stablo čisto. adb i TV nisu dirani.

## Presuda: PRIHVAĆENO UZ ISPRAVKE

Proizvodni kod je ispravan: vreme od kadra, matematika providnosti, redosled modifikatora, gutanje tastera i Back rade kako spec traži. Bobyjeva ograničenja su poštovana. Problem su testovi: tri od pet ubačenih grešaka, uključujući jednu koja bi daljinski ostavila mrtav do kraja sesije, prolaze kroz svih 38 testova. Ispravka M1 je obavezna pre zatvaranja priče. Bobyjev TV snimak (8 fps) može da ide paralelno, jer M1 ne menja ponašanje.

## Provera ubacivanjem grešaka

| # | Greška ubačena u kod | Šta bi videlo na TV-u | Testovi |
|---|---|---|---|
| F1 | uklonjen `onSplashActive(false)` u `Splash.kt` | D-pad i OK se gutaju zauvek, aplikacija ne reaguje na daljinski | **prolaze 38/38** |
| F2 | zamenjen redosled `.background(...)` i `.graphicsLayer { alpha }` (isti pokret kao F1) | crna podloga ne bledi, samo znak; posle 500 ms tvrdi rez umesto prelaza | **prolaze 38/38** |
| F3 | `KEYCODE_BACK` dodat u skup tastera koji se gutaju | Back ne radi tokom splasha | pada `backAndVolumeNeverSwallowed` |
| F4 | celobrojno deljenje u `alpha()` | nema prelaza, skok 1 → 0 | pada `fadesLinearlyFrom500To700` |
| F5 | `val firstFrameMs = 0L` umesto `withFrameMillis { it }` | splash nestaje na prvom kadru (elapsed = vreme rada uređaja) | **prolaze 38/38** |

Zaključak: `SplashTimingTest` je dobar test čistih funkcija (F3, F4 hvata). `Story01bSplashContractTest` proverava samo da li se u izvornom kodu nalazi neki tekst, pa ne hvata ožičenje: ko zove `onSplashActive(false)`, od kog trenutka se meri vreme, kojim redom idu modifikatori.

## Nalazi po težini

### Srednje

**M1. Ožičenje splasha nije pokriveno testom; odstupanje od kriterijuma nije upisano kao neslaganje.**
Kriterijum traži Compose test sat (`mainClock.autoAdvance = false`). Amelia je ispravno rekla da to traži `compose ui-test` (nova zavisnost), ali zamena pokriva samo `SplashTiming`, a ne petlju u `SplashHost`. Upravo tu su F1 i F5. Predlog bez nove zavisnosti: petlju izdvojiti u čistu `suspend` funkciju, npr. `suspend fun runSplash(nextFrameMs: suspend () -> Long, setElapsed: (Long) -> Unit, setActive: (Boolean) -> Unit)`. `SplashHost` je zove sa `{ withFrameMillis { it } }`, a JVM test je pokreće kroz `runBlocking` sa lažnim satom koji vraća zadate vremena kadrova (`kotlinx-coroutines-core` je već na `debugUnitTestRuntimeClasspath` preko Compose runtime-a, 1.9.0, provereno; ništa se ne dodaje u katalog). Test onda proverava: vreme se meri od prvog kadra (kadrovi 10 000, 10 499, 10 700 → vidljiv, vidljiv, gotov), `setActive(false)` se zove tačno jednom na kraju, i zove se i kad se korutina otkaže (vidi N1). Za F2 dovoljna je jeftina provera redosleda u ugovornom testu (regex `graphicsLayer\s*\{[^}]*}\s*\.background`). Odstupanje od kriterijuma (nema Compose test sata) Amelia treba da upiše kao `neslaganje` Johnu i Muratu, po pravilu 5 iz `TIM.md`; u #168 je samo pomenuto.

**M2. Na Philipsu (Android 12) splash se ne prikazuje pri „novom otvaranju posle Back“, kako BRAND.md kaže.**
Od Androida 12, Back na korenskoj launcher Activity ne zove `finish()`, već premešta zadatak u pozadinu (važi za sve aplikacije, bez obzira na `targetSdk`). Activity ostaje živa, ponovno otvaranje je topli start bez `onCreate`, pa splasha nema. Kod je tu dosledan pravilu „Activity živa → ne prikazuje se“; netačan je red u tabeli BRAND.md („hladan start i novo otvaranje posle Back“). Upućeno Sally i Bobyju: Boby na TV-u ne treba da očekuje splash posle Back + ponovnog otvaranja, osim ako je sistem u međuvremenu ugasio proces. Ako Aleksandar želi splash i tada, to je nova odluka (npr. eksplicitan `finish()` na Back), ne ispravka 0.1b.

### Nisko

**N1. `onSplashActive(false)` nije u `finally`.** Danas se korutina ne otkazuje dok je Activity živa (`show` je konstantan, kompozicija se gasi tek sa Activity), pa zaglavljeno gutanje tastera nije moguće. Ali uslov je krhak: svaka buduća izmena (ključ na `LaunchedEffect`, `show` kao stanje, drugi `ViewCompositionStrategy`) ostavlja daljinski mrtav, bez simptoma u testovima (F1). Predlog: `try { ... } finally { finished = true; onSplashActive(false) }`.

**N2. Merenje počinje kadar kasnije nego što komentar kaže.** `LaunchedEffect` se pokreće posle primene prve kompozicije, pa prvi `withFrameMillis` čeka **sledeći** kadar. Splash je zato vidljiv oko 500 ms plus jedan kadar (oko 17 ms na 60 Hz), plus koliko traje prvi, obično spor, kadar. Spec kaže „najmanje 500 ms“, pa je to na sigurnoj strani. Samo ispraviti komentar u `Splash.kt` („od prvog kadra posle prvog iscrtavanja splasha“), da TV merenje (4 kadra na 8 fps) niko ne poredi sa pogrešnim očekivanjem.

**N3. `started` u `rememberSaveable` nikad ne utiče na odluku.** `rememberSaveable` vraća vrednost samo iz sačuvanog stanja, a tada je `restored == true` i `shouldShow` je već `false`. Grana `restored = false, alreadyStarted = true` ne može da se desi. Pored toga, upis `started = true` u efektu poništava `SplashHost` (vrednost je čitana u `remember { }` pri prvoj kompoziciji), pa ima jedna suvišna rekompozicija. Ne smeta, ali ugovorni test zahteva prisustvo mrtvog stanja. Predlog: ostaviti kao zaštitu uz komentar da je pojas uz tregere, ili ukloniti i iz testa; Amelijina odluka.

**N4. Izlazak usred splasha.** Ako se pritisne Home (ili Back, vidi M2) dok splash traje, Compose pauzira sat kadrova na `ON_STOP`. Pri povratku prvi kadar može još da nosi poslednju providnost splasha, a gutanje tastera traje do tog kadra; posle toga je `elapsed` veći od 700 ms i splash odmah nestaje. Nije u suprotnosti sa spec, samo da Boby ne bude iznenađen ako to uhvati na snimku.

### Napomene (bez ispravke)

- **Providnost:** `alpha(500) = 1`, `alpha(550) = 0,75`, `alpha(700) = 0`, linearno, deljenje je `Float`. Redosled `graphicsLayer` pa `background` je ispravan: bledi ceo sloj, i crna i znak.
- **Rekompozicija:** `elapsedMs` se čita samo u bloku `graphicsLayer { }`, pa se po kadru menja samo sloj, bez rekompozicije. `finished` daje jednu rekompoziciju na kraju. Nema curenja: lambda `onSplashActive` drži Activity, ali je kompozicija ionako u vlasništvu te Activity.
- **Tasteri:** `Activity.dispatchKeyEvent` dobija taster pre hijerarhije pogleda, pa Compose ništa ne vidi; vraćanjem `true` nema ni ViewRootImpl pomeranja fokusa. Back, jačina zvuka, mediji i brojevi prolaze. Otpuštanje OK posle kraja splasha (a pritisak tokom) stiže do prvog ekrana bez pritiska; Compose `clickable` na to ne reaguje. `splashActive` se postavlja u `onCreate` pre `setContent`, pa je pokriven i interval pre prvog kadra.
- **Sačuvano stanje:** promena konfiguracije usred splasha pravi novu Activity sa `restored = true`, splash nestaje odmah, a gutanje je isključeno od starta. U skladu sa spec.
- **Bobyjeva ograničenja:** `dependencies` i `libs.versions.toml` nepromenjeni, manifest nepromenjen (nema dozvole ni hosta), provera „release nije debuggable“ u `finalizeDsl` netaknuta. Jedina izmena gradle fajla je ulaz testa `src/main/java`; time je stari ulaz `MainActivity.kt` postao suvišan (sitnica).
- **Sloj 1:** SHA-256 sistemskog splasha zaključan na stanje iz 0.1a i test prolazi, pa sistemski splash nije diran.

## Šta treba uraditi

1. Amelia: M1 (izdvojena petlja sa lažnim satom, test redosleda modifikatora) i N1 (`finally`); N2 komentar. Upis odstupanja od Compose test sata kao `neslaganje` Johnu i Muratu.
2. Sally: M2, ispraviti red „Kad se prikazuje“ u BRAND.md za Android 12+ ili tražiti odluku od Aleksandra preko Bobyja.
3. Boby: TV snimak 8 fps ide po planu; posle Back + ponovnog otvaranja splash se na Philipsu ne očekuje (M2).
