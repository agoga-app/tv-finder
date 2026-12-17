---
title: Gate pilota 0.8 — šta je dokazano testom, a šta samo na TV-u
author: Murat (QA)
date: 2026-12-17
proveren_kod: commit 25b82b7 (0.8-pilot na TV-u; versionCode 8, versionName 0.8-pilot), u odvojenom git worktree-u, bez Sallynih i Amelijinih izmena koje su u toku
zahtev: Boby #233 (povratak na pun ciklus), Aleksandar #234; John #242 (Epik 5)
---

# Gate pilota 0.8: CONCERNS

**Presuda: CONCERNS.** Pilot radi ono što je Aleksandar tražio od pilota (#205) i to je viđeno na njegovom TV-u. Bezbednosne P0 provere koje mogu da se pokrenu na laptopu prolaze. Ali sve od 0.2-proto do 0.8-pilot nastalo je bez Recenzenta i bez mog gate-a (#188), Compose UI testova nema nijednog, rezultati sa TV-a postoje samo kao poruke u dnevniku (`tv-provere.md` je prazan), a nekoliko funkcija iz Bobyjevog rezimea #233 nema u dnevniku nijednu Aleksandrovu potvrdu. Zato 0.8-pilot jeste **pilot koji radi**, a nije **v1 koja je prošla gate**. FAIL nije, jer nijedan P0 koji sam mogao da proverim ne pada i nijedan nalaz ne izlaže ključ.

Šta je potrebno za PASS: Epik 5 (priče 5.1–5.8) i TV smoke lista iz `test-plan.md` §12.1 na poslednjem buildu.

## 1. Šta sam pokrenuo (nezavisno, 2026-12-17 veče)

Radno stablo `main` u tom trenutku menjaju Sally i Amelia (premium, #239, #240), pa sam proveru radio na čistom checkout-u commita `25b82b7` u privremenom worktree-u (samo `local.properties` kopiran, putanja do SDK-a).

```
gradlew.bat testDebugUnitTest assembleRelease --console=plain -q
EXIT=0
```

- JVM: **23 klase, 167 testova, 0 preskočenih, 0 neuspelih, 0 grešaka** (zbir iz `app/build/test-results/testDebugUnitTest/*.xml`). Isti broj kao Amelia (#230) i Boby (#231).
- Spojeni manifest release-a: `dozvole: android.permission.INTERNET, rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` / `problemi: nema`. `RECORD_AUDIO` je otišao sa glasom.
- `python tools/check-secrets.py` → `OK: ništa nije nađeno (radno stablo, git log -p i poruke commitova)`.
- `python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk` → `OK … 1 APK`.
- TVF-PLAN: u `src/main` ostao je samo komentar u `Http.kt`; `PlanTrace` ne postoji. Privremena dijagnostika je stvarno uklonjena (#230).
- `Log.` pozivi u `src/main`: 8, u `SplashSoundPlayer` (merenje „talas: N ms“ + upozorenja) i `PhoneInputAdapter` (nema LAN adrese, port i razlog). Nijedan ne sadrži ključ, telo ni token — proverio sam čitanjem, ne testom (vidi N4).

Nisam pokretao: `connectedDebugAndroidTest` (nema testova), ništa na TV-u (ova provera je bez TV-a).

## 2. Funkcija po funkcija: test ili samo TV

Legenda: **T** = dokazano automatskim testom koji sam pokrenuo; **TV-A** = Aleksandar potvrdio na TV-u (broj poruke); **TV-B** = samo Bobyjev zapis ili rezime, bez Aleksandrove potvrde u dnevniku; **—** = nije dokazano.

| Funkcija | Test (T) | Na TV-u | Ocena |
|---|---|---|---|
| Animirani splash 4 s | T: `SplashTimingTest` (14), `SplashLoopTest` (7), `Story01bSplashContractTest` (6) | TV-A: „Sjajan splash“ (#212, na 0.4) | dokazano |
| OK preskače splash i ne stiže do prvog ekrana | T: gutanje i jedan `forward` po tasteru | **—** na TV-u; samo emulator (#210). Isti propust kao 0.1b R1/N1, i dalje otvoren | **CONCERN** (5.4) |
| Zvuk splasha | T: `SplashSoundTest` (8: oblik talasa, −12 dBFS, vreme) | TV-B: „Splash sa zvukom instaliran“ (#221), „rade … splash sa zvukom“ (#233). Nema zapisa da se udar čuje na zvučnicima Philipsa ni kašnjenja, što je Amelia tražila (#217) | **CONCERN** |
| Pretraga (TMDB) | T: `TmdbClientTest` (7), `QueryRouterTest` (6) | TV-A/B: „PRETRAGA RADI“ (#199, 0.2) | dokazano |
| Region iz vremenske zone | T: `region_timeZoneFirst_thenLocale_thenRs` | TV-B: zona Europe/Belgrade → RS proverena adb-om (#203) | dokazano za RS |
| Filter „samo strimovanje“ + Show all | T: `regionFilter_hidesRentOnlyAndUnavailable_showAllRestores` | **—** nema poruke da je filter viđen na TV-u (0.3 instaliran #209, sledeći testovi su bili Max i Netflix) | **CONCERN** (smoke 3) |
| Claude preporuke | T: `ClaudeClientTest` (8), `QueryRouterTest`, VM test sa Claude-om dole | TV-B: samo rezime #233; nijedan upis sa upitom i rezultatom | **CONCERN** (smoke 4; REL-02 nikad upisan) |
| Type on phone (QR) | T: `PhoneInputServerTest` (12), `QrCodeTest` (7), `PhoneInputAndTitleFocusTest` (6), statički `lanServerIsTheOnlyComposedAddressAndStaysLocal` | TV-A: „QR kod radi“ (#232) | dokazano; bezbednosni pregled koda tek u 5.1(f) |
| Netflix na naslovu | T: `TitleLinkFixturesTest` (4), `WikidataClientTest` (4, uključujući User-Agent i 403 se ne kešira) | TV-A: Stranger Things preko adb (#204), Friends iz aplikacije (#221) | dokazano — **ali tek na TV-u**; testovi su bili zeleni i dok TV nije radio (vidi §3) |
| Max na naslovu | T: P8298 → `play.max.com/show/…` | TV-A: „Radi i na Max“ (#222), Friends (#223) | dokazano (1 naslov) |
| Max pretraga bez ID-ja | T: Dune bez P8298 → search link | TV-A/B: Dune otvara Max pretragu (#211) | dokazano |
| Disney+ početni ekran + međukorak | T: VM `title_buttonsOnlyForInstalledV1Services_needsHomeGoesToSearchInApp` | **—** nema zapisa pritiska Disney+ dugmeta na TV-u u pilotu | **CONCERN** (smoke 8) |
| Settings limit | T: `SpendGuardTest` (14), `settings_limitStepsAndMoney` | **—** | **CONCERN** (smoke 9) |
| Keys: provera oblika | T: `keyShape_rejectsTruncatedOrCapitalizedKeys`, `keys_saveClearsInputsAndNeverPrintsThem` | TV-B: problem uočen na TV-u (#199), ispravka 0.3 nije ponovo probana na TV-u | **CONCERN** (smoke 10) |
| Ključ van gita i APK-a | T + S: `check-secrets` stablo, istorija, APK (pokrenuo) | — | dokazano |
| Ključ van logcat-a (S1) | — | **—** S1 nije rađen ni posle sesija sa TVF-PLAN | **CONCERN** (smoke 12) |
| Ključevi preživljavaju instalaciju (REL-04) | — | TV-B: implicitno (instalacije 0.3–0.8 „u pozadini“ bez ponovnog unosa) | verovatno; nije upisano |

Zbir: od 17 redova 8 je dokazano (test + TV, ili samo test gde TV nije potreban), 1 je verovatno ali nije upisano (REL-04), a **8 je CONCERN**. Nijedan nije FAIL.

## 3. Pouka koju gate mora da zapamti (Wikidata 403)

Od 0.2 do 0.6 JVM testovi za Netflix link su bili zeleni (fixture-i, MockWebServer), a na TV-u je dugme svaki put otvaralo početni ekran. Uzrok je bio van koda koji testovi vide: Wikimedia je odbijala TV-ov `okhttp/5.5.1` User-Agent sa 403, dok je curl sa laptopa dobijao 200 (#218). Nađeno je tek privremenim logovanjem na uređaju (TVF-PLAN, #216). Posledice za plan (već u `test-plan.md` §12):

- R23 (skor 9): „radi sa laptopa, ne radi sa uređaja“ je najveći rizik projekta, iznad novca i ključa, jer ga nijedan nivo ispod TV-a ne može da vidi.
- Posle **svake** instalacije: TV smoke lista §12.1, ne samo R1–R4.
- Samoprovera na uređaju (priča 5.5) sa pravim User-Agent-om aplikacije.
- Dijagnostika na uređaju je dozvoljena i potrebna, ali samo po pravilu §12.2 (debug zastavica, tag, nikad ključ).

## 4. Nalazi

**M1. Nijedan rezultat sa TV-a nije u `tv-provere.md`.** Sve TV provere pilota (T1–T5 u suštini, Netflix, Max, QR) postoje samo kao poruke u dnevniku, bez verzije, koraka i tačnog teksta sa ekrana. Za javni repo i budući gate to nije dovoljno. → priča 5.6 (prepis iz dnevnika sa brojevima poruka), a od sada smoke lista upisuje direktno.

**M2. Nema nijednog Compose UI testa.** Test plan §7.1 tačka 2 traži `connectedDebugAndroidTest` za svaku priču sa ekranom; pilot ima 0. Fokus, Back i tekstovi na ekranu su dokazani samo ViewModel testovima i očima na TV-u. Isto je bio M3 u pregledu 0.3, nikad rešen. → Bobyjeva odluka u 5.2; dok je nema, TV smoke lista je jedini dokaz ponašanja ekrana.

**M3. OK tokom splasha na TV-u nikad nije proveren** (0.1b R1/N1 → sada splash 4.6). JVM pokazuje logiku, ali `dispatchKeyEvent` na Philipsu nije viđen. → 5.4, smoke korak 1.

**N1. Testovi ne nose ID-jeve iz plana** (osim `Story02ReleaseContractTest`). Pokrivenost se zato ne može pratiti bez čitanja svakog testa. → tabela sledljivosti u 5.2; novi testovi nose ID.

**N2. Rezime #233 i dnevnik se razlikuju.** #233 kaže da „rade“ Claude preporuke, Disney+ i limit, a za njih u dnevniku nema Aleksandrove potvrde. Ne mislim da ne rade; kažem da nije zapisano da je viđeno. „Radi na TV-u“ i „prošlo gate“ treba pisati odvojeno.

**N3. Rezervacija u test planu §4.1 je bila pogrešna** (2.000 ulaznih tokena, 1.224 / 48.960 µUSD); priča 1.3 i kod rade sa 3.000 (1.324 / 52.960 µUSD), što je Boby proverio (#193). Ispravljeno u §12.0; test `reservationIsMaxCostPerAd4` prati kod.

**N4. Stalni `Log.i` u release-u.** „talas: N ms“ (`SplashSoundPlayer`) i port QR servera (`PhoneInputAdapter`) nisu tajne, ali su merenje i trag toka, ne upozorenje o kvaru. Po pravilu §12.2 idu iza debug zastavice. Test koji bi obarao build za `Log.` sa tokenom ili telom ne postoji (PH-07). → 5.7.

**N5. Tekstovi zaostali iz vremena glasa:** „…Suggestions aren't working, so try saying a title.“ i uputstvo na ekranu Keys koje pominje Google TV aplikaciju (ne radi u Srbiji, #225). Nije bezbednosno, ali korisnik dobija savet koji ne može da sprovede. → 5.6.

## 5. Šta prihvatam kao odstupanje (bez uslova)

- Prazan upit sa telefona → 400 uz važeći token (Boby #231): telefon može da pokuša ponovo, token i dalje ističe posle prvog uspešnog slanja i na 120 s.
- `github.com` u User-Agent-u i statičkom testu hostova (#220): to je kontakt po pravilu Wikimedije, aplikacija ga ne zove. Slažem se sa izuzetkom; test proverava da se javlja tačno jednom, samo u `Http.USER_AGENT`.

## 6. Šta tražim pre PASS-a (redom)

1. TV smoke lista §12.1 na poslednjem buildu (posle Epika 6), upisana u `tv-provere.md` — zatvara redove CONCERN iz §2 i M3.
2. 5.1 pregled koda sa bezbednosnim delom za QR server.
3. 5.2 sledljivost + Bobyjeva odluka o Compose UI testovima (M2).
4. 5.6 prepis TV rezultata pilota u `tv-provere.md` (M1) i tekstovi iz N5.
5. 5.7 pravilo logovanja u kodu (N4).
6. Gate „v1 iz pilota“ (5.8).

Privremeni worktree za ovu proveru je obrisan posle pokretanja; u repou nije ostalo ništa osim ovog fajla.
