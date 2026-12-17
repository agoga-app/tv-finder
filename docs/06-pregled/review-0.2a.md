# Code review: priča 0.2, deo bez TV-a (commit 4032390)

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** `app/build.gradle.kts` (potpis, R8, `checkReleaseMergedManifest`), `app/proguard-rules.pro`, `app/README.md`, `.gitignore`, `tools/check-secrets.py`, `tools/tests/test_check_secrets.py`, `Story02ReleaseContractTest.kt`.
- **Mereno protiv:** priča 0.2 (`docs/04-price/epics.md`), AD-1, AD-13, AD-14, test plan KEY-01, KEY-02, MAN-03, poruke #111–#116.
- **Način:** čitanje koda; Gradle nije puštan (Murat, #115). Pustio sam `python -m unittest discover -s tools/tests` (12 testova, OK). Rupe u skripti sam proverio probama u privremenom repozitorijumu van projekta (rezultati ispod).

## Presuda: PRIHVAĆENO UZ ISPRAVKE

Nema nalaza koji blokiraju: pravih ključeva i keystore-a još nema, pa danas ništa ne curi. Potpis je urađen ispravno. Lozinke dolaze samo iz Gradle svojstava, nijedna poruka o grešci ne ispisuje vrednost, a literal u skripti obara test. R8 je uključen. Provera spojenog manifesta radi nad pravim artefaktom. Glavni nalazi su u `check-secrets.py`: na četiri realna načina curenja skripta kaže „OK“. Te ispravke (N1–N3) treba da stignu pre nego što Aleksandar napravi keystore i pre prve priče koja dodaje ključeve (1.1).

## Odgovor na Bobyjevo pitanje: oblik ključa umesto golog teksta

Traženje po obliku samo po sebi nije rupa. Goli tekst `sk-ant-` ili `eyJ` hvata isto što i oblik, osim ključa koji je prekinut pre 20. znaka posle prefiksa. To je zanemarljivo, a oblik nam štedi lažne pogotke na dokumentima tima. Rupe postoje, ali u kodiranju i u formatu, pa važe za oba pristupa. Probom sam pustio skriptu nad privremenim repozitorijumom sa pet ubačenih curenja. Rezultat je bio `OK: ništa nije nađeno`, izlaz 0, za svih pet:

| Proba | Ishod | Ocena |
|---|---|---|
| ključ u fajlu kodiranom kao UTF-16 (PowerShell 5 `>` i `Out-File` tako pišu na Windows-u) | propušten | **N1**, realno na ovom laptopu |
| ključ u binarnom `AndroidManifest.xml` u APK-u, kao UTF-16LE (tako aapt2 kodira stringove manifesta; tu ključ stiže preko `manifestPlaceholders` / `<meta-data>`) | propušten | **N2**, baš mreža koju KEY-02 treba da bude |
| `tvfinder.release.storePassword: hunter2` (dvotačka je ispravan separator u .properties) | propušten | **N3** |
| ključ prelomljen u dva reda ili sklopljen iz delova (`"sk-ant-" + "api03-…"`) | propušten | preostali rizik, S1 |
| ključ u base64 | propušten | preostali rizik, S1 |

Prelom i base64 su namerno skrivanje, a ne slučajno curenje. Skripta nije pravljena za to i ne treba je praviti, ali to treba zapisati kao poznatu granicu. Test fajl skripte to sam pokazuje: on sklapa lažne ključeve iz delova baš da ga skripta ne bi pogodila.

## Nalazi

### Treba popraviti

**N1. Fajlovi u UTF-16 se ne pretražuju.** `tools/check-secrets.py:64-68` (i `scan_history`, `:79-87`). Skripta traži bajtove `sk-ant-`, a u UTF-16 između svakog znaka stoji nulti bajt. Na Windows-u PowerShell 5 piše UTF-16 kod `echo … > fajl` i `Out-File`, pa je ovo realan put kojim ključ ili `.env` dospe u projekat. Ispravka: ako fajl počinje BOM-om `FF FE` / `FE FF` ili ima mnogo nultih bajtova, dekodirati ga kao UTF-16 i pretražiti tekst; ili pored obrazaca u UTF-8 tražiti i iste obrasce kodirane kao UTF-16LE i UTF-16BE. Dodati test sa fajlom u UTF-16.

**N2. Pretraga APK-a ne vidi UTF-16 stringove (binarni manifest i resursi).** `tools/check-secrets.py:91-101`, `APK_PATTERNS` `:38-42`. aapt2 u binarnom `AndroidManifest.xml` čuva stringove kao UTF-16, a `resources.arsc` može imati i UTF-16 pool. Ključ ubačen preko `manifestPlaceholders` ili `<meta-data android:value>` najčešći je put kojim ključ završi u APK-u, i tu ga skripta ne vidi. Ispravka: svaku iglu (`sk-ant-`, `eyJ`, `NOTREAL`) tražiti i kao `needle.encode("utf-16-le")`. Dodati test sa `AndroidManifest.xml` čiji je sadržaj u UTF-16LE.

**N3. Lozinka za potpisivanje se hvata samo u obliku `ime=vrednost`, a skripta ne zna samu lozinku.** `tools/check-secrets.py:34-35`. Promaši se `ime: vrednost` i `ime vrednost` (oba su ispravna .properties sintaksa). Važnije je da se ne vidi gola lozinka bilo gde drugde: u poruci u `KOMUNIKACIJA.md`, u beleškama, u Kotlin `val`-u. Jedino mesto gde lozinka sme da postoji je `~/.gradle/gradle.properties`, pa ispravka ide odatle. Ako taj fajl postoji, skripta pročita vrednosti `tvfinder.release.storePassword` i `keyPassword` (samo u memoriji, nikad ih ne ispisuje). Zatim traži te tačne bajtove (UTF-8 i UTF-16) u stablu, istoriji i APK-u, uz minimalnu dužinu, npr. 8 znakova, da kratka vrednost ne pravi lažne pogotke. Separator u obrascu proširiti na `[=:\s]`. Ovo je jedini slučaj gde imamo pravu vrednost na laptopu, pa je goli tekst ovde jači od oblika. Isto pretraživanje treba jednom pustiti i nad `app/build/` posle prvog potpisanog builda, da se potvrdi da AGP međufajlovi ne čuvaju lozinku u čistom tekstu (`build/` je ignorisan i skripta ga inače ne gleda).

### Sitnice

**S1. Zapisati poznate granice skripte.** U docstring `check-secrets.py:1-23` i u `app/README.md` dodati: ne hvata ključ prelomljen u više redova ili sklopljen iz delova, ni kodiran (base64, hex); ignorisani fajlovi (`local.properties`, `secrets.*`, `build/`) se ne pretražuju namerno. Base64 se može jeftino delimično pokriti: tražiti tri base64 oblika prefiksa `sk-ant-` (`c2stYW50L`, `NrLWFudC`, `zay1hbnQt`). Nije obavezno.

**S2. Istorija ne pretražuje binarne fajlove, a greška `git log` prolazi kao „OK“.** `tools/check-secrets.py:73-77`. `git log -p` za binarni fajl daje samo „Binary files differ“, pa ključ u commitovanom binarnom fajlu (zip, jar, slika sa metapodacima) ne vidi. Uz to `except CalledProcessError: return hits` guta svaku grešku gita, ne samo „nema commitova“. Pokvaren objekat ili pogrešan `--root` tako tiho daju „OK“. Ispravka: dodati `--text` (ili `-a`) u `git log`, a za „nema commitova“ proveriti `git rev-parse --verify HEAD` i u ostalim slučajevima vratiti izlaz 2.

**S3. Gola igla `eyJ` u APK-u će praviti lažne pogotke kako APK raste.** `tools/check-secrets.py:40`. Pretražuje se svaki raspakovan fajl, uključujući PNG i druge kompresovane podatke. Tri slučajna bajta `eyJ` pojaviće se u nekoj slici pre ili kasnije, pa će neko početi da ignoriše skriptu. Predlog: `eyJ` tražiti samo u `classes*.dex`, `resources.arsc`, `AndroidManifest.xml`, `*.xml`, `assets/**` i `*.properties`/`*.json`, ili tražiti oblik JWT-a kao u stablu. `sk-ant-` i `NOTREAL` mogu ostati svuda.

**S4. KEY-02 traži i „ni `BuildConfig` polje sa ključem“.** Skripta to pokriva samo posredno, preko golog teksta u dex-u. Pošto AD-1 zabranjuje `BuildConfig` polja, jeftina dopuna je test ugovora koji obara build ako se u `app/build.gradle.kts` pojavi `buildConfigField` ili `buildConfig = true`.

**S5. `checkReleaseMergedManifest` je zakačen samo za `assembleRelease` i `check`.** `app/build.gradle.kts`, blok `androidComponents` (`tasks.matching { it.name == "assembleRelease" || it.name == "check" }`). `installRelease` i `bundleRelease` ne zavise od `assembleRelease`, pa `gradlew installRelease` instalira na TV bez provere. README danas vodi kroz `assembleRelease` + `adb install`, ali je sigurnije zakačiti proveru za `packageRelease` (zavise od njega i `assemble` i `install`), ili bar za `installRelease` i `bundleRelease`.

**S6. Testovi ugovora 0.2 gledaju tekst, a ne vezu.** `Story02ReleaseContractTest.kt:73-78`. Test prolazi dok god se u kodu pojavljuje string `"assembleRelease"`, i kad `dependsOn(check)` više nije vezan za taj zadatak. `:57` hvata `storePassword = "…"`, ali ne i `val pw = "…"; storePassword = pw`, a takav literal ne vidi ni skripta (N3 to zatvara posredno). Amelijine mutacije iz #113 su pale, ali samo za oblike koje je sama izabrala. Nije hitno, jer `checkReleaseMergedManifest` sam obara build kad se pokrene.

**S7. README: putanja keystore-a i rečenica o nadogradnji.** `app/README.md:24-25, 33` predlaže konkretnu putanju `%USERPROFILE%\tv-finder-keys\tv-finder-release.jks`. Kriterijum kaže „bez putanja do keystore-a“. Bez imena korisnika ovo je bezopasno, ali kada je Aleksandar prihvati, README pokazuje gde je ključ. Bolje je `<folder van projekta>`, ili da John potvrdi da je predlog u redu. `:52`: „Bez `-r` i bez većeg `versionCode`-a Android odbija nadogradnju“ nije tačno. Sa `-r` i istim `versionCode`-om reinstalacija prolazi, a odbija se samo manji `versionCode` (downgrade). Pravilo +1 ostaje kao timsko pravilo, ali obrazloženje treba ispraviti.

## Šta je provereno i u redu

- **Potpis:** četiri svojstva se čitaju preko `providers.gradleProperty`. Delimičan unos ili nepostojeći fajl obaraju build porukom koja navodi samo imena svojstava, ne vrednosti. Bez svojstava release je nepotpisan. Test zabranjuje `tvfinder.release.` u `gradle.properties` projekta i literal lozinke ili `.jks` putanje u skripti. `.gitignore` sada pokriva `*.jks`, `*.keystore`, `*.aab`, `keystore.properties`, `signing.properties`.
- **Ispis:** `check-secrets.py` pogodak skraćuje na 10 znakova, a test proverava da se ceo ključ ne ispisuje. Za obrazac lozinke tih 10 znakova su `tvfinder.r`, pa se vrednost ne vidi.
- **R8:** `isMinifyEnabled` i `isShrinkResources` u `release` bloku, `proguard-android-optimize.txt`. Prazan `proguard-rules.pro` je ispravan za sada.
- **Manifest:** provera radi nad `SingleArtifact.MERGED_MANIFEST`, pa vidi i dozvole iz biblioteka i iz `src/release`. Pokriva i `uses-permission-sdk-23`, a `allowBackup`, `usesCleartextTraffic`, `fullBackupContent` i `dataExtractionRules` su provereni u spojenom obliku. „Podskup od tri“ umesto „tačno tri“ podržao je Boby (#116), a kriterijum menja John.
- **TMDB token** je Bearer JWT (arhitektura, dijagram), pa ga obrazac JWT pokriva. TMDB v3 ključ od 32 heksa znaka ne koristimo.
- `gradlew` je sada `100755` (S1 iz pregleda 0.1 zatvoren).
