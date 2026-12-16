---
title: Pregled kičme arhitekture TV Finder v1 (rubrika "good spine")
reviewer: nezavisni recenzent
date: 2026-12-17
reviewed: [ARCHITECTURE-SPINE.md, ODLUKE-I-OBRAZLOZENJA.md]
against: [docs/01-prd/prd.md, docs/01-prd/addendum.md]
---

# Pregled kičme: TV Finder v1

## Presuda

Kičma je čvrsta i gotovo spremna za priče: paradigma je jasna, 12 AD-ova pokriva sve FR/NFR, a katalog usluga, ugovor sa Claude-om, model grešaka i čuvanje ključeva su dobro zatvoreni. Pre prve priče treba popraviti tri praznine u kojima bi dve nezavisno napravljene priče mogle da se razidu. To su: (1) kako se TMDB i Claude rezultati spajaju na ekranu (AD-3), (2) gde Aleksandar postavlja mesečni limit (NFR-4 nema ekran), (3) dva različita izvora istine za „instalirano“ (AD-7 i AD-8). Uz to treba odlučiti koja varijanta build-a ide na TV i šta se dešava sa backup-om i ključevima pri reinstalaciji.

Ocena po stavkama rubrike:

| Stavka | Ocena | Napomena |
| --- | --- | --- |
| Pokriva prave tačke razilaženja, ne propušta nijednu | Delimično | Propušteno: spajanje rezultata, ekran podešavanja, definicija „instalirano“, stanje plana pokretanja dok se čeka Wikidata, premalo preporuka posle FR-4 filtera |
| Svako pravilo je proverljivo i sprečava navedeno razilaženje | Uglavnom | AD-3 („zamenjuje ili dopunjuje“) nije proverljivo; AD-9 je uži od companion-a |
| „Odloženo“ ne dozvoljava razilaženje | Da, uz jednu sitnicu | Vlasnik keša u memoriji nije imenovan |
| Pokriva svaki FR/NFR | Da po mapi, ne po suštini za NFR-4 | Limit postoji u `SettingsPort`, ali nema UI puta da ga Aleksandar postavi |
| Svaka dimenzija je odlučena, odložena ili otvoreno pitanje (uklj. build, instalacija, potpis, okruženja) | Delimično | Debug ili release na TV-u, backup, R8, `versionCode`, nadogradnja i zamena potpisa nisu odlučeni |
| Bez kontradikcija kičma ↔ companion | Manje kontradikcije | Debug ili release instalacija; AD-9 i §7; tvrdnja o backup-u u §1 bez pravila; ekran „O aplikaciji“ nije u strukturi |

## Nalazi

### N1 — VISOKO: AD-3 ne određuje kako se TMDB i Claude rezultati spajaju

**Gde:** AD-3 („Claude rezultat ga zamenjuje ili dopunjuje kad stigne“), sekvencijalni dijagram.

**Problem:** „zamenjuje ili dopunjuje“ je izbor, ne pravilo. Priča za `QueryRouter` i priča za ekran rezultata mogu da izaberu različito. Neodlučeno je i ovo:
- šta se dešava za `intent=title` (zamena, spajanje ili dodavanje na vrh), a šta za `recommend` (posebna sekcija ili zamena liste);
- duplikati (isti `TitleRef` iz oba izvora);
- zakasneli odgovor: Aleksandar pošalje novi upit, a Claude odgovor na stari stigne posle. Nigde nema pravila o otkazivanju ili ID-u generacije upita;
- fokus na D-padu: ako se lista zameni dok je fokus na trećoj kartici, fokus skače (NFR-1). AD-11 to prepušta Sally, ali Sally ne zna da lista može da se promeni ispod fokusa;
- „živi rezultati tokom kucanja“ uvode TMDB poziv po slovu, bez debounce-a. PRD to ne traži.

**Predlog:** proširiti AD-3 proverljivim pravilom, na primer:
- `QueryRouter` izlaže jedan `StateFlow<QueryResult>` sa `queryId`. Odgovor sa starim `queryId` se odbacuje, a prethodni posao se otkazuje (`Job.cancel`) na novi upit.
- `title`: rezultati razrešeni preko Claude-a idu na vrh, dedup po `TitleRef`, a ostatak TMDB liste ostaje ispod.
- `recommend`: zasebna sekcija „Preporuke“ iznad TMDB rezultata, a TMDB lista se ne briše.
- `unclear` ili `ClaudeUnavailable`: TMDB lista ostaje nepromenjena.
- Kad Aleksandar pomeri fokus, lista se više ne preuređuje; novi sadržaj se samo dodaje.
- Živi TMDB tokom kucanja ili se izbacuje iz v1, ili dobija debounce (npr. 400 ms) i minimum od 2 znaka.

Dodati JVM test za svaki slučaj.

### N2 — VISOKO: NFR-4 „limit koji Aleksandar može da postavi“ nema ekran

**Gde:** AD-4, konvencija `SettingsPort`, strukturni nacrt `ui/` (search, results, details, keys, status, diagnostics, theme).

**Problem:** limit, model i cene su u `SettingsPort`, ali nijedan ekran ih ne menja. Priča za NFR-4 ili će napraviti novi ekran van strukture, ili će limit ostati tvrdo 5 USD, što je suprotno PRD-u. Ni prelaz na Haiku („promena jednog podešavanja“, companion §2) nema UI put. Isto važi za trenutnu potrošnju: Aleksandar ne vidi koliko je potrošio. Ekran „O aplikaciji“ (AD-5) takođe nije u `ui/`.

**Predlog:** dodati `ui/settings/` (limit, model sa izborom između dva poznata ID-ja, prikaz potrošnje u tekućem mesecu, verzija i TMDB/JustWatch navod kao „O aplikaciji“) ili jasno napisati da `ui/status` ima tu ulogu. U AD-4 dodati da se limit i model menjaju samo na tom ekranu i da se podrazumevane cene čitaju iz jedne konstante u `data/settings`.

### N3 — SREDNJE: dva izvora istine za „instalirano“ (AD-7 i AD-8)

**Gde:** AD-8 (`getPackageInfo` znači instalirano), AD-7 (ako nema leanback ni launch intenta, „usluga se tretira kao neinstalirana“).

**Problem:** paket može da postoji, a da nema launch intent (onemogućen, delimično ažuriran, mobilni build). Po AD-8 dugme se prikazuje, a po AD-7 se usluga tek posle pritiska proglašava neinstaliranom. Tada je dugme već pritisnuto i završava se ničim, što krši FR-9 („dugme nikad ne završava greškom“). Priče za `platform/packages` i `platform/launcher` bi napravile različite definicije.

**Predlog:** jedna definicija u AD-8: `installed = getPackageInfo uspeva I (getLeanbackLaunchIntentForPackage ?: getLaunchIntentForPackage) != null`, računato u `InstalledAppsPort`. AD-7 tada ne odlučuje o instaliranosti, a launcher na izvršenju samo ponavlja istu proveru kao poslednju odbranu, uz poruku iz `strings.xml`.

### N4 — SREDNJE: operativni okvir nije zatvoren (varijanta build-a, backup, nadogradnja, potpis)

**Gde:** spine „Okruženja…“ (`assembleDebug` i `assembleRelease`, release potpisan lokalno); companion §10 instalira `app-debug.apk`; konvencija „Log samo u debug buildu“; companion §1 tvrdi da Keystore „štiti od slučajnog curenja kroz backup“.

**Problemi:**
1. **Kontradikcija:** kičma pominje potpisan release, a companion instalira debug APK. Ako na TV-u živi debug, logovanje je uključeno na stvarnom uređaju, a skriveni ekran „Dijagnostika“ nije ograničen.
2. **Zamena potpisa:** prelaz sa debug na release potpis traži deinstalaciju. Deinstalacija briše `SharedPreferences` i Keystore unos, pa se ključevi i potrošnja meseca gube. `SpendGuard` tada kreće od nule, što je rupa u NFR-4. Gubitak lokalnog release keystore-a ima isti efekat.
3. **Backup:** nema pravila za `android:allowBackup` ni `dataExtractionRules`. Šifrat bi mogao da se vrati na drugi uređaj ili posle reinstalacije bez Keystore ključa, a nije odlučeno šta se onda dešava (dešifrovanje pada → `KeyMissing`?).
4. Neodlučeno: R8/minify za release (kotlinx.serialization i OkHttp pravila), politika `versionCode`/`versionName`, preduslov na TV-u (režim za programere, mrežni adb), kako se pristupa skrivenoj dijagnostici.

**Predlog:** dodati AD-13 „Build i instalacija“:
- na TV-u se instalira samo `release`, potpisan jednim ključem van git-a (sa rezervnom kopijom tog keystore-a na mestu koje Aleksandar bira);
- `debug` služi samo za razvoj, a ako ide na TV, poštuje ista pravila o logovanju;
- `allowBackup=false` i prazna `dataExtractionRules`;
- neuspelo dešifrovanje → brisanje šifrata i `KeyMissing(which)`;
- nadogradnja uvek sa `adb install -r` i rastućim `versionCode`;
- R8 uključen, uz test release build-a na TV-u;
- dijagnostika je dostupna samo u debug build-u ili iza skrivene kombinacije tastera (odluka zapisana).

U „Odloženo“ ostaviti samo CI.

### N5 — NISKO-SREDNJE: AD-9 je uži od companion §7

**Problem:** kičma kaže samo „na grešku jezika pokušava jednom bez `EXTRA_LANGUAGE`“. Companion §7 dodaje proveru `checkRecognitionSupport` na API 33+, pad na sistemski `RecognizerIntent` prozor, hvatanje `KEYCODE_SEARCH`/`KEYCODE_VOICE_ASSIST` i pad na tastaturu. Priča koja čita samo kičmu napraviće manje od onoga što companion obećava Sally (#026).

**Predlog:** u Rule AD-9 upisati ceo lanac redom (API 33+ provera → `sr-RS` → bez jezika → `RecognizerIntent` → poruka i fokus na tastaturu) i reći da su `KEYCODE_SEARCH`/`KEYCODE_VOICE_ASSIST` isti tok kao dugme na ekranu.

### N6 — NISKO: manje praznine u pravilima

- **Premalo preporuka posle FR-4 filtera:** ako od 3–10 preporuka posle TMDB razrešavanja ostane 0–2, nije rečeno šta se prikazuje. Predlog: prikazati koliko je ostalo; ako je 0, ostaje TMDB lista uz kratku poruku. Upisati u AD-2.
- **Plan pokretanja dok Wikidata odgovara:** AD-7 kaže „plan se zna pre dugmeta“, ali ne kaže šta je plan dok poziv traje. Predlog: plan je `Home` dok ne stigne `TitleLink`. Wikidata se ne zove kada je `titleLinkVerified=false`, što je u v1 slučaj za sve tri usluge dok T3 ne prođe. Rok za Wikidata poziv: 3 s.
- **Port za Wikidata nije imenovan:** dodati `ServiceTitleIdPort` u `domain/port` da `LaunchPlanner` ne zavisi od `data/wikidata`.
- **„Proveri“ za Anthropic ključ** (companion §1) troši tokene mimo `SpendGuard`-a. Predlog: i taj poziv ide kroz `SpendGuard`.
- **Jedna konstanta za `anthropic-version`** i za opcioni `fallbacks` beta header. Companion ostavlja izbor Ameliji; to treba da bude jedna odluka zapisana u `data/claude`, a ne izbor po priči.
- **Sekret-sken iz FR-11** postoji samo kao udica u companion §11. Upisati ga u Rule AD-1 kao obavezan test.
- **Mesec u `SpendGuard`-u** se računa po lokalnom vremenu TV-a, a Anthropic račun po UTC-u. Nije bitno uz drugu liniju odbrane, ali vredi jedna rečenica.

### N7 — NISKO: „Odloženo“

Stavke ne mogu da razdvoje dve priče, uz jedan izuzetak. Keš u memoriji (TMDB detalji, Wikidata ID-jevi) nema vlasnika. Predlog: keš živi u adapterima `data/tmdb` i `data/wikidata` (iza porta), nikad u ViewModel-u.

## Šta je dobro

- Jasni slojevi i portovi; `domain` bez Androida; zgodni za JVM testove.
- `ServiceCatalog` + test manifest ↔ katalog: dobro sprovodivo pravilo (AD-6).
- `titleLinkVerified` podrazumevano `false`: pošteno i bezbedno za FR-9.
- Claude kao opcioni sloj, strukturisan JSON i FR-4 razrešavanje preko TMDB-a: rizik halucinacija je dobro zatvoren.
- Otvoreno rečena ograničenja prema PRD-u (companion §13) i spisak TV provera T1–T10.

## Pokrivenost FR/NFR (provereno)

FR-1–FR-13 i NFR-1–NFR-6 se pojavljuju u `binds` i u mapi. Suštinska praznina postoji samo kod NFR-4 (N2). NFR-6 je delimično pokriven: minSdk 28 je u redu, ali instalacija i nadogradnja nisu zatvorene (N4).

Napomena: brojeve verzija iz Stack tabele i cene modela nisam nezavisno proverio. Pregled se odnosi na strukturu i doslednost, ne na tačnost verzija.
