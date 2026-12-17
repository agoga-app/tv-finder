---
title: TV Finder v1 — odluke, obrazloženja i provere na TV-u
author: Winston (arhitekta)
created: 2026-12-17
status: final
companion_of: ARCHITECTURE-SPINE.md
---

# TV Finder v1 — odluke i obrazloženja

`ARCHITECTURE-SPINE.md` kaže šta važi. Ovaj dokument kaže zašto, šta je odbačeno, koliko košta i šta se mora proveriti na pravom TV-u. Oznake: **[TV]** = proverava se na Aleksandrovom Philips TV-u; **neprovereno** = nisam mogao da potvrdim iz pouzdanog izvora, ne gradi se na tome bez TV provere.

## 1. Gde živi Anthropic ključ (AD-1)

**Odluka:** ključ unosi Aleksandar u samoj aplikaciji na TV-u; čuva se kao AES-GCM šifrat u privatnim `SharedPreferences`, a AES ključ je u Android Keystore (neizvoziv). Isto važi za TMDB token. Nema proxy servera.

**Realan rizik, rečeno otvoreno.** Bobyjeva primedba je tačna za aplikaciju koja se deli: ključ upisan u APK izvlači svako ko ima APK. Ovde APK ne sadrži ključ, pa kopija APK-a nikome ništa ne daje (FR-11 ispunjen). Ključ postoji samo na jednom TV-u u Aleksandrovoj kući. Da bi ga neko izvukao, treba mu fizički pristup tom TV-u sa uključenim adb-om i root pristupom, ili rupa u samom Androidu. Za lični uređaj to je mali rizik, a šteta je ograničena spend limitom (vidi §2). Keystore ne štiti od napadača koji kontroliše uređaj; štiti od kopiranja fajla sa podešavanjima i od slučajnog curenja kroz backup.

**Odbačeno: proxy (npr. Cloudflare Worker sa ključem na serveru).** Rešava izvlačenje ključa sa uređaja, ali uvodi: novi nalog i servis koji neko mora da održava, novu tajnu (token između TV-a i proxy-ja, koja opet živi na TV-u, pa je dobitak mali), još jednu tačku otkaza i kašnjenja (NFR-2), i trošak održavanja za jednog korisnika. Za jedan TV cena je veća od rizika koji uklanja.

**Odbačeno: ključ u `BuildConfig`/`local.properties`.** Krši FR-11 i TIM.md pravilo 4 (ključ bi bio u APK-u).

**Ublaženje koje preporučujem Aleksandru (nije blokirajuće):** poseban Anthropic workspace samo za TV Finder, sa mesečnim spend limitom u Console-u. Tako je i najgori slučaj (ukraden ključ) ograničen na taj iznos. **neprovereno:** tačan naziv i mesto opcije u Console-u; Boby proverava kad Aleksandar pravi ključ.

**Kako se ključ unosi (odgovor Sally na #028).** Sallyna pretpostavka „bez unosa na TV-u“ ne može da stoji: ključ mora nekako da stigne u aplikaciju, a lokalni server ili posebna aktivnost koja prima ključ spolja povećavaju površinu napada više nego jedno polje. Zato postoji ekran `Keys` (ulaz iz Settings) sa dva polja (TMDB Read Access Token, Anthropic API key), maskirana, sa dugmetom „Proveri“ koje radi jedan jeftin probni poziv (TMDB `configuration`; za Anthropic poziv sa `max_tokens` malim). Kucanje D-padom nije predviđeni put. Predviđeni putevi, redom:
1. **Tastatura telefona preko Google TV aplikacije** (Aleksandar zalepi ključ iz menadžera lozinki na telefonu u fokusirano polje na TV-u). **[TV] neprovereno** da Philips TV prima unos sa telefona.
2. **adb sa Aleksandrovog laptopa:** fokusira polje i sam otkuca `adb shell input text "<ključ>"`. Ključ tada prolazi kroz istoriju komandi njegovog laptopa; to je njegov uređaj i njegova odluka.
Polje mora da prihvati lepljenje i dug tekst; UI nikad ne prikazuje ceo ključ, samo poslednja četiri znaka.

## 2. Model i trošak po upitu (NFR-4)

**Odluka (ažurirano posle #055/#056):** podrazumevani model je `claude-haiku-5-5`; `claude-opus-5-5` ostaje izbor u Settings. Oba sa `output_config.effort = "low"` i strukturisanim izlazom. Model, limit i tabela cena su podešavanja, ne kod. Izbor potvrđuje Bobyjev slepi test na 20 Aleksandrovih upita kad aplikacija proradi.

Cene proverene uživo 2026-12-17 (https://platform.claude.com/docs/en/about-claude/pricing.md), po milion tokena ulaz / izlaz:
- Haiku 5.5: 0,10 / 0,50 USD za promptove do 100.000 tokena (naši su ~1.500, pa viša tarifa od 0,50 / 2,50 USD nikad ne važi);
- Opus 5.5: 4 / 20 USD.
Oba modela koriste noviji tokenizator (oko 30% više tokena za isti tekst), pa je procena ulaza podignuta na ~1.500 tokena.

| Stavka | Procena po upitu |
| --- | --- |
| Ulaz: sistemski prompt + upit | ~1.500 tokena |
| Izlaz: JSON (title ~150, recommend do ~500) + thinking pri `low` | ~400–1.500 tokena |
| **Haiku 5.5 (podrazumevano)** | 0,00015 + 0,0002–0,00075 ≈ **0,0004–0,0009 USD** |
| **Opus 5.5 (izbor)** | 0,006 + 0,008–0,030 ≈ **0,014–0,036 USD** |

Sa limitom od 5 USD (#030; `Off` ili 1–50 USD): Haiku 5.5 daje oko **5.500–12.000 upita mesečno**, pa limit za ličnu upotrebu praktično ne udara; Opus 5.5 oko **140–350**. `SpendGuard` računa trošak po stvarnim tokenima iz `usage` i po modelu iz odgovora, pa promena modela usred meseca ne kvari knjigu.

**Odbačeno kao podrazumevano: Opus 5.5.** Bolji je u razumevanju mešanog srpsko-engleskog upita i u razlozima, ali je ~40 puta skuplji; Aleksandar je izabrao Haiku (#055). Ako slepi test pokaže da su Haiku-ovi razlozi ili tumačenje srpskog govora slabi, prelaz je jedno podešavanje.

**Šta važi za oba modela (provereno u claude-api skill-u, odeljci Haiku 5.5 i Opus 5.5):**
- strukturisan izlaz `output_config.format` podržavaju oba modela;
- `effort` podržavaju oba, sa `low` do `max`; oba imaju podrazumevano `medium`, pa se `low` šalje eksplicitno;
- thinking je adaptivan i uključen kad se polje `thinking` izostavi; Haiku dozvoljava `disabled` (do `high`), Opus 5.5 ga odbija sa 400, zato ugovor polje `thinking` ne šalje;
- `temperature`/`top_p`/`top_k` i prefill se ne šalju (400 na oba);
- `fallbacks` se ne šalje: Haiku 5.5 nema server-side fallback (lista modela vraća 400), pa je ugovor isti za oba bez njega;
- oba mogu vratiti `stop_reason: refusal` → `BadResponse(ANTHROPIC)`, pa TMDB put.

## 3. Ugovor aplikacija ↔ Claude (AD-2)

**Zahtev** (raw HTTPS preko OkHttp-a):
- `POST https://api.anthropic.com/v1/messages`, zaglavlja `x-api-key`, `anthropic-version`, `content-type: application/json`. Vrednost `anthropic-version` Amelia pinuje prema zvaničnoj dokumentaciji u trenutku implementacije (**neprovereno** koja je aktuelna preporučena vrednost; ne izmišljati).
- Telo: `model` (iz podešavanja), `max_tokens: 2048`, `system` (fiksni tekst, vidi dole), `messages: [{role: user, content: <upit>}]`, `output_config: { effort: "low", format: { type: "json_schema", schema: <šema> } }`. Bez `temperature`/`top_p` (odbijaju se na novijim modelima/verzijama API-ja) i bez prefill-a.
- Bez `fallbacks` i bez `thinking` polja (vidi §2: telo je isto za Haiku 5.5 i Opus 5.5). `stop_reason = refusal` se tretira kao `ClaudeUnavailable(BadResponse)`.

**Šema odgovora:**
```json
{
  "type": "object",
  "additionalProperties": false,
  "required": ["intent", "search_queries", "recommendations"],
  "properties": {
    "intent": { "type": "string", "enum": ["title", "recommend", "unclear"] },
    "search_queries": {
      "type": "array",
      "items": {
        "type": "object", "additionalProperties": false,
        "required": ["query", "media_type", "year"],
        "properties": {
          "query": { "type": "string" },
          "media_type": { "type": "string", "enum": ["movie", "tv", "any"] },
          "year": { "type": ["integer", "null"] }
        }
      }
    },
    "recommendations": {
      "type": "array",
      "items": {
        "type": "object", "additionalProperties": false,
        "required": ["title", "original_title", "year", "media_type", "reason"],
        "properties": {
          "title": { "type": "string" },
          "original_title": { "type": "string" },
          "year": { "type": ["integer", "null"] },
          "media_type": { "type": "string", "enum": ["movie", "tv"] },
          "reason": { "type": "string" }
        }
      }
    }
  }
}
```
Granice (1–3 upita, 3–6 preporuka po Sallynom UX-u, unutar FR-3; razlog do ~120 znakova) piše sistemski prompt, a aplikacija ih sprovodi posle parsiranja (odseca višak, odbacuje prazno); ne oslanjamo se na `minItems`/`maxItems` u šemi (**neprovereno** da ih strukturisan izlaz podržava).

**Sistemski prompt (sadržaj, ne doslovan tekst):** ti si pomoćnik za pretragu filmova i serija na TV-u u Srbiji; upit može biti srpski (često iz govora, bez dijakritika ili sa greškama) ili engleski; ako korisnik traži konkretan naslov, vrati `intent=title` i 1–3 upita za TMDB na originalnom ili engleskom nazivu (npr. „kuća od papira“ → „Money Heist“ i „La casa de papel“); ako opisuje želju, vrati `intent=recommend` i do 6 stvarnih naslova sa godinom i razlogom od jedne rečenice na engleskom (#035) koji se odnosi na upit; ako ne razumeš, `intent=unclear`. Prompt je statičan string u `data/claude/`, menja se samo kroz priču.

**Obrada odgovora:** `stop_reason` mora biti `end_turn`; inače `ClaudeUnavailable`. JSON parsira kotlinx.serialization; neispravan JSON → `ClaudeUnavailable`. Svaka preporuka se razrešava TMDB pretragom (`search/movie` ili `search/tv` sa `query = original_title`, `year`), prvi pogodak sa poklapanjem godine ±1; bez pogotka se izostavlja (FR-4). Razrešavanje ide paralelno, najviše 6 poziva.

**Mapiranje grešaka u `AppError` (jedino mesto ovog pravila, AD-10):**

| Uslov | TMDB / Wikidata | Claude |
| --- | --- | --- |
| nema mreže, DNS, odbijena veza | `NoNetwork` | `NoNetwork` |
| ključ nije sačuvan ili dešifrovanje ne uspe | `KeyMissing(TMDB)` | `KeyMissing(ANTHROPIC)` |
| HTTP 401 / 403 | `KeyRejected(TMDB)` | `KeyRejected(ANTHROPIC)` |
| HTTP 429 | `RateLimited(..)` | `RateLimited(ANTHROPIC)` |
| HTTP 5xx, 529 | `ServiceDown(..)` | `ServiceDown(ANTHROPIC)` |
| istek roka | `Timeout(..)` | `Timeout(ANTHROPIC)` |
| neispravan JSON, `stop_reason` ≠ `end_turn` (`refusal`, `max_tokens`), ostali 4xx | `BadResponse(..)` | `BadResponse(ANTHROPIC)` |
| `SpendGuard.reserve()` odbijen | — | `SpendLimitReached` ili `LimitOff` |

Wikidata greška nikad ne ide na ekran: plan pokretanja tada ostaje `Home`.

## 4. TMDB (AD-5)

- Autentikacija: v4 „API Read Access Token“ kao `Authorization: Bearer` na v3 endpointima. Jedan token, unosi ga Aleksandar.
- Pretraga: `GET /3/search/multi?query=…&language=en-US&region=RS` (filtrira `media_type` na `movie`/`tv`). Sirov tekst ide i ovde (FR-2, AD-3).
- Detalji: `GET /3/<movie|tv>/<id>?language=en-US&append_to_response=watch/providers,external_ids,translations`. Interfejs je engleski (#033), pa je opis na engleskom; naziv za Srbiju iz `translations` (`sr`) uz originalni naziv (Sally E3). Za seriju `number_of_seasons` (FR-5).
- Dostupnost: `watch/providers.results.RS` → `flatrate`, `rent`, `buy`; prikaz po tom redu (FR-6). Prazno ili nema `RS` → „Nije dostupno u Srbiji“.
- Mapiranje usluga po `provider_id`: Netflix 8, Disney Plus 337, HBO Max 1899 (izvor: javni projekti koji su ID-jeve proverili uživo 2026, vidi §14). TMDB ima i varijante (npr. Netflix sa reklamama 1796, stari Max 384), pa katalog nosi **skup** ID-jeva po usluzi. **[TV]/prva priča:** pozvati `GET /3/watch/providers/movie?watch_region=RS` i `…/tv?watch_region=RS` sa Aleksandrovim tokenom i upisati tačne ID-jeve za RS u katalog.
- Slike: `https://image.tmdb.org/t/p/w342{poster_path}` preko Coil-a; bez postera → zamenski prikaz (FR-1).
- Uslovi (NFR-5): nekomercijalno; TMDB logo i rečenica da proizvod koristi TMDB API ali ga TMDB ne podržava niti sertifikuje; za dostupnost navod da podaci dolaze od JustWatch-a. Tačan tekst Amelia preuzima sa TMDB stranice o uslovima pri implementaciji.

## 5. Vidljivost paketa na Androidu 11+ (AD-8)

`AndroidManifest.xml`:
```xml
<queries>
    <package android:name="com.netflix.ninja" />
    <package android:name="com.wbd.stream" />
    <package android:name="com.disney.disneyplus" />
</queries>
```
Deklarisan `<package>` čini aplikaciju vidljivom u `PackageManager` upitima (izvor: developer.android.com, §14). Odbačeno: `QUERY_ALL_PACKAGES` (preširoko, nepotrebno za tri poznata paketa) i `<intent>` upiti po šemi (ne znamo pouzdano koje intent filtere usluge objavljuju).

## 6. Pokretanje po usluzi (AD-6, AD-7) — odgovor Sally na #027

TMDB ne daje ID naslova unutar usluge. Besplatan izvor koji to daje je **Wikidata**: TMDB `external_ids.wikidata_id` → `GET https://www.wikidata.org/w/api.php?action=wbgetclaims&entity=<Q>&property=<P>&format=json`, sa opštim `User-Agent` (pravilo Wikimedie). Wikidata podaci su CC0. Odgovori se keširaju u memoriji tokom sesije; Wikidata vraća 429 pri gustim upitima, pa najviše jedan poziv po otvaranju detalja.

| Usluga | Paket | Paket provera | Pokretanje na naslovu | Stanje |
| --- | --- | --- | --- | --- |
| Netflix | `com.netflix.ninja` | potvrđen u javnim izvorima (Home Assistant, StackOverflow); **[TV]** | `ACTION_VIEW`, data `https://www.netflix.com/title/<id>?source=30`, paket `com.netflix.ninja`, i extra `source` = `"30"` (String) — oba, jer izvori se razlikuju. ID iz Wikidata `P1874` (Netflix ID, ~32.900 stavki). | `titleLinkVerified=false` dok **[TV]** ne potvrdi; tada `true` |
| Disney+ | `com.disney.disneyplus` | potvrđen (APKMirror, Android TV build 26.x); **[TV]** | Wikidata `P7595` (film) / `P7596` (serija) sa šablonom `disneyplus.com/movies/wd/…` i `/series/wp/…`. **neprovereno** da TV aplikacija otvara taj link; pokrivenost mala (~2.700 stavki), format verovatno zastareo. | `Home` u v1; link samo ako **[TV]** potvrdi |
| Max | `com.wbd.stream` | potvrđen (APKMirror, Android TV build), Play Store id isti; **[TV]** | Wikidata `P8298` (HBO Max ID, ~720 stavki, šablon `hbomax.com/$1`, star domen). **neprovereno**. | `Home` u v1 |

Odgovori na Sallyna pitanja:
1. **Da li se unapred zna ishod?** Da, pre prikaza dugmeta. `LaunchPlanner` zna po usluzi (statički: `titleLinkVerified`) i po naslovu (da li Wikidata ima ID). Posledica za UX: za Netflix ishod zavisi od naslova, ne samo od usluge; Max i Disney+ su u v1 uvek „na početku“. UI dobija `LaunchPlan` i bira međukorak „Potraži ovaj naslov“ samo za `Home`.
2. **Predaja teksta za pretragu usluzi?** Ne postoji standardan Android TV način da se drugoj aplikaciji preda upit za njenu pretragu. `ACTION_SEARCH` je namenjen aplikaciji koja ga sama objavljuje u svom manifestu; da li ga Netflix, Max ili Disney+ izlažu spolja je **neprovereno**. **[TV]** provera: `adb shell cmd package query-activities -a android.intent.action.SEARCH <paket>` i `adb shell dumpsys package <paket>`. Dok se ne dokaže suprotno, međukorak ostaje „potraži ovaj naslov“ bez tvrdnje da je naziv upisan.

Pad (AD-7): svaki `TitleLink` se izvršava u `try`; `ActivityNotFoundException`/`SecurityException` → `Home`. Napomena: aplikacija usluge može da primi link i sama prikaže svoju grešku; to ne možemo da otkrijemo, zato je `titleLinkVerified` podrazumevano `false` i postaje `true` tek posle ručne TV provere na nekoliko naslova (SM-2).

Odbačeno za FR-9: Watchmode/JustWatch Partner API (plaćeno, PRD §6.2 i #021 kažu kasnije); Claude da pogađa ID u usluzi (izmišljao bi, krši duh FR-4); preuzimanje sa JustWatch sajta (krši uslove).

## 7. Srpski govor na Android TV-u (AD-9) — odgovor Sally na #026

Šta znam: Android TV ima sistemsko prepoznavanje govora (na Google TV/Android TV uređajima obično Google aplikacija za TV, paket `com.google.android.katniss`), dostupno aplikacijama preko standardnog `SpeechRecognizer` API-ja i `RecognizerIntent`. Mikrofon daljinskog prolazi kroz sistemsku uslugu daljinskog. Šta ne znam: javni izvori ne potvrđuju da Google prepoznavanje na Android TV-u poštuje `EXTRA_LANGUAGE` za srpski; jedan izveštaj pokazuje rad u `en-US` na uređaju podešenom na engleski, a druge aplikacije su imale greške sa jezikom. **Dostupnost srpskog na Aleksandrovom Philips TV-u je neprovereno i to je glavni rizik FR-13.**

Dizajn:
1. **Primarno:** naše dugme Mikrofon na ekranu pretrage → `SpeechRecognizer.createSpeechRecognizer` sa `EXTRA_LANGUAGE="sr-RS"`, `EXTRA_PARTIAL_RESULTS=true`; naš panel za slušanje prikazuje delimičan tekst. Sallyna pretpostavka je tačna. Na API 33+ pre slušanja `checkRecognitionSupport`. Greške za Sallyna tri stanja: `NoMatch` (nije prepoznato), `NoPermission` (odbijen `RECORD_AUDIO`), `NotAvailable` (nema prepoznavanja na TV-u).
2. **Ako servis odbije jezik:** jedan pokušaj bez `EXTRA_LANGUAGE` (jezik sistema), pa sistemski prozor `RecognizerIntent.ACTION_RECOGNIZE_SPEECH`.
3. **Ako srpski ne radi nikako:** tastatura, uključujući glasovno kucanje na telefonu preko Google TV aplikacije (Gboard na telefonu podržava srpski; **[TV]** da li Philips prima unos sa telefona).
4. **Dugme mikrofona na daljinskom:** na većini Android TV uređaja ga preuzima sistemski asistent; da li stiže do aplikacije kao `KEYCODE_SEARCH`/`KEYCODE_VOICE_ASSIST` je **neprovereno**. Aplikacija ga hvata ako stigne (isti tok kao naše dugme), ali UX ne sme da zavisi od njega.

Engleski naziv u srpskoj rečenici („pusti mi Stranger Things“): prepoznavač može da napiše „Strejndžer tings“; Claude (AD-2) to ispravlja u upit „Stranger Things“, a TMDB pretraga ga nalazi. Bez Claude-a (FR-2) to može da ne uspe; prihvatljivo, jer je to režim kvara.

**[TV]** prva priča pravi skriveni ekran „Dijagnostika“ koji pokazuje: Android verziju, `isRecognitionAvailable`, podržane jezike (API 33+), rezultat probnog slušanja na srpskom, stanje tri paketa i ishod probnog pokretanja. Ako srpski ne radi, to ide Johnu kao rizik (već najavljeno, §13).

## 8. UI toolkit (AD-11)

**Odluka:** Compose for TV, `androidx.tv:tv-material` 1.1.0 (stabilno od 2026-05-06) na Compose BOM 2026.12.00, jedna Activity. Lazy liste iz standardnog Compose foundation-a (TV lazy liste iz `tv-foundation` su povučene), pa `tv-foundation` ne uvodimo.

**Odbačeno: Leanback.** Stariji View sistem sa Presenter/Fragment modelom, sporiji razvoj, a za ovaj mali UI ne donosi ništa što Compose for TV nema (fokus, kartice, dugmad, D-pad). Mešanje dva sistema bi udvostručilo obrasce fokusa.

**Odbačeno: navigation-compose.** Četiri do pet ekrana; stek u ViewModel-u je jednostavniji i manje zavisnosti za pregled.

## 9. Zavisnosti za Bobyjev pregled

Sve verzije biblioteka proverene 2026-12-17 na Google Maven (`dl.google.com/android/maven2`) i Maven Central (`repo1.maven.org`) kao poslednje stabilne; Gradle je namerno 9.6.1 (vidi red). Licence: AndroidX, Kotlin, kotlinx, OkHttp i Coil su Apache 2.0; JUnit 4 je EPL 1.0.

| Zavisnost | Verzija | Licenca | Zašto | Gde |
| --- | --- | --- | --- | --- |
| Gradle wrapper | 9.6.1 | Apache-2.0 | build iz komandne linije; najnovija zakrpa linije 9.6 (minimum za AGP 9.5 je 9.6.0; najnoviji Gradle 9.9.4 nije u JetBrains-ovom testiranom opsegu za Kotlin 2.5.0, koji ide do 9.8.1) | build |
| com.android.tools.build:gradle (AGP) | 9.5.3 | Apache-2.0 | Android build; radi sa JDK 17 i build-tools 36 | build |
| Kotlin + plugin `compose` + plugin `serialization` | 2.5.0 | Apache-2.0 | jezik, Compose kompajler, JSON kodovi | build |
| androidx.compose:compose-bom | 2026.12.00 | Apache-2.0 | usklađene verzije Compose biblioteka (ui, foundation 1.13.1) | app |
| androidx.compose.ui:ui, androidx.compose.foundation:foundation | iz BOM-a | Apache-2.0 | osnova Compose-a | app |
| androidx.tv:tv-material | 1.1.0 | Apache-2.0 | TV komponente (fokus, kartice, dugmad) | app |
| androidx.activity:activity-compose | 1.13.0 | Apache-2.0 | `setContent` u Activity | app |
| androidx.lifecycle:lifecycle-viewmodel-compose, lifecycle-runtime-compose | 2.11.1 | Apache-2.0 | ViewModel i bezbedno skupljanje `StateFlow` | app |
| org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.11.0 | Apache-2.0 | asinhronost | app |
| org.jetbrains.kotlinx:kotlinx-serialization-json | 1.13.0 | Apache-2.0 | JSON za TMDB, Claude, Wikidata | app |
| com.squareup.okhttp3:okhttp | 5.5.1 | Apache-2.0 | HTTP klijent | app |
| io.coil-kt.coil3:coil-compose, coil-network-okhttp | 3.6.3 | Apache-2.0 | posteri iz TMDB-a, preko istog OkHttp-a; 3.7.0 (2026-12-08) odbijen po pravilu od dve nedelje (Boby #065) | app |
| junit:junit | 4.13.2 | EPL-1.0 | JVM testovi | test |
| org.jetbrains.kotlinx:kotlinx-coroutines-test | 1.11.0 | Apache-2.0 | testovi coroutines | test |
| com.squareup.okhttp3:mockwebserver3 | 5.5.1 | Apache-2.0 | lažni TMDB/Claude/Wikidata server u testovima | test |
| androidx.compose.ui:ui-test-junit4 | iz BOM-a | Apache-2.0 | Compose testovi na uređaju | androidTest |

**Bobyjev pregled (#065, `docs/06-pregled/boby-pregled-zavisnosti.md`): DA uz uslove**, uneti u kičmu kao AD-13 i AD-14: Coil 3.6.3; samo `google()` i `mavenCentral()`; wrapper sa `distributionSha256Sum`; dozvole samo `INTERNET` i `RECORD_AUDIO`, bez cleartext saobraćaja; samo četiri adrese (`api.anthropic.com`, `api.themoviedb.org`, `image.tmdb.org`, `www.wikidata.org`); ključ se nikad ne loguje; nazivi paketa se potvrđuju na TV-u preko adb-a. Kotlin 2.5.0 i Compose BOM 2026.12.00 prolaze na granici (15 dana).

**compileSdk 37.1 (Amelia #083, odluka Winstona):** Compose BOM 2026.12.00 (Compose 1.13.1, androidx.core 1.19.0) u AAR metapodacima traži `minCompileSdk=37` i `minCompileMinorSdk=1`, pa `checkDebugAarMetadata` pada sa compileSdk 36. Izabrano je (A): `compileSdk` 37.1 uz `targetSdk` 36 i `minSdk` 28; `compileSdk` određuje samo koje API-je kod sme da pozove pri prevođenju, ne ponašanje na TV-u. Odbačeno (B), stariji BOM: proverio sam da i 2026.11.01 (Compose 1.13.0, `ui-android` 1.13.0) traži 37.1, pa bi trebalo ići na liniju Compose 1.12.x, što je nova i starija lista za Bobyjev pregled bez dobitka; activity 1.13.0 (min 36), lifecycle 2.11.1 (min 34) i tv-material 1.1.0 (min 35) prolaze i sa 37.1. Platforma `platforms;android-37.1` postoji u stabilnom kanalu (`dl.google.com/android/repository/repository2-3.xml`); sintaksa `compileSdk { version = release(37) { minorApiLevel = 1 } }` je AGP 9.x oblik (izvori: https://github.com/GoogleCloudPlatform/repository-gardener/pull/207 , https://github.com/SergioLopez000/android-book-tracker/pull/97 ; zvaničnu stranicu nisam našao, pa je Amelia potvrđuje prvim zelenim build-om).

Svesno izostavljeno (manje za pregled): Retrofit (za ~6 endpointa tanak omotač nad OkHttp-om je dovoljan), Hilt/Koin (ručno spajanje u `AppContainer`), navigation-compose, DataStore (dovoljni `SharedPreferences`), `androidx.security:security-crypto` (Jetpack ga je označio kao zastareo; Keystore se koristi direktno), Room (nema baze u v1), zvanični `com.anthropic:anthropic-java` 3.24.0 (Apache-2.0; README ne navodi Android, a uvodi Jackson, kotlin-reflect, jsonschema-generator i opentelemetry, oko 15 tranzitivnih zavisnosti i rizik sa R8 — za jedan endpoint ne isplati se).

Napomena za build: AGP 9.5.3 nosi ugrađeni Kotlin (KGP 2.2.10, potvrđeno u POM-u). Kotlin 2.5.0 je nužan (kotlinx-serialization 1.13.0 traži kotlin-stdlib 2.4.10; Coil 3.7.0, koji je tražio 2.5.0, zamenjen je sa 3.6.3). Pinuje se tako što se plugini `org.jetbrains.kotlin.plugin.compose` i `…plugin.serialization` deklarišu na 2.5.0 u korenom `plugins {}` bloku; `kotlin-android` se ne primenjuje (AGP 9 ugrađeni Kotlin, https://developer.android.com/build/migrate-to-built-in-kotlin). JetBrains navodi KGP 2.5.0 kao testiran sa AGP do 9.4.1 (https://kotlinlang.org/docs/gradle-configure-project.html), pa je AGP 9.5.3 van testiranog opsega: **rizik, potvrđuje Amelia u prvoj priči** (`gradlew buildEnvironment` + prazan build). Ako ne prođe, Amelia javlja Winstonu i Bobyju pre bilo kakve promene verzije.

## 10. Struktura projekta

Vidi „Strukturni nacrt“ u kičmi. Jedan modul `app/`. Sve verzije samo u `gradle/libs.versions.toml`. Build za TV: `gradlew.bat assembleRelease` (R8 uključen, AD-13); testovi: `gradlew.bat testDebugUnitTest`; instalacija: `adb connect <ip-tv>` pa `adb install -r app/build/outputs/apk/release/app-release.apk`. Na TV ide samo release potpisan jednim lokalnim keystore-om: promena potpisa traži deinstalaciju, a ona briše ključeve i knjigu potrošnje. Keystore je van repozitorijuma, putanja i lozinke u `~/.gradle/gradle.properties` na laptopu, nikad u git-u. `allowBackup=false`, pa ključevi ne idu u backup. `debug` build samo za emulator.

## 11. Udice za testiranje (za Murata)

- **Domain je čist Kotlin** → `QueryRouter`, `LaunchPlanner`, `SpendGuard`, `AvailabilityResolver`, `ServiceCatalog` testiraju se JVM testovima sa lažnim portovima, bez emulatora.
- **Adapteri mreže** primaju `baseUrl` i `OkHttpClient` kroz konstruktor → MockWebServer sa JSON fixture-ima u `src/test/resources/fixtures/{tmdb,claude,wikidata}/`. Fixture za Claude pokriva: `title`, `recommend`, `unclear`, `refusal`, `max_tokens`, neispravan JSON, 401, 429, 529.
- **Odluke iz Muratovog #069 (W1–W7)** su u kičmi (AD-3, AD-4, AD-7, AD-13, konvencija Testovi): cela rezervacija za poziv bez `usage` koji je mogao da stigne do servera, mesec rezervacije, najskuplja cena za nepoznat model, zaokruživanje naviše na ceo µUSD, upit do 300 znakova i sistemski prompt do 6.000 znakova, `ServiceUnavailable`, `applicationIdSuffix ".debug"`. Obrazloženje za W1: ne znamo da li Anthropic naplaćuje zahtev koji je klijent prekinuo, pa knjiga sme samo da precenjuje, nikad da potcenjuje; cena greške je najviše 1.324 µUSD po prekidu na Haiku-u.
- **Sat i potrošnja:** `SpendGuard` prima `Clock` → test prelaza meseca, limita `Off`/1–50, paralelnih `reserve()` (dva istovremena poziva ne smeju zajedno preći limit) i `settle` za `refusal`/`max_tokens`.
- **Zastareli odgovori:** test `QueryRouter`-a gde Claude odgovor za upit 1 stiže posle upita 2 i ne sme da se pojavi; test spajanja (`title` dedupe po `TitleRef`, `recommend` u `suggestions`, `Unavailable(cause)` za svaki uzrok).
- **Ugovor katalog ↔ manifest:** JVM test čita `AndroidManifest.xml` i proverava da su `<queries>` paketi tačno oni iz `ServiceCatalog`.
- **Tajne:** test/skripta koja pretražuje repozitorijum i istoriju (`git log -p`) na obrasce ključeva (`sk-ant-`, `eyJ` za TMDB JWT) — FR-11.
- **Portovi za Android** (`SpeechPort`, `InstalledAppsPort`, `LauncherPort`) imaju lažne implementacije za UI testove; stvarne se proveravaju samo na TV-u.
- **Dijagnostički ekran** (§7) je Muratov alat za FR-7, FR-9, FR-10, FR-13 na pravom TV-u.
- Emulator: TV system image nije instaliran; emulator nije dokaz za FR-7, FR-9, FR-10, FR-13.

## 12. Spisak provera na pravom TV-u

| # | Šta | Kako | Zahtev |
| --- | --- | --- | --- |
| T1 | Model TV-a i Android verzija | `adb shell getprop ro.product.model`, `ro.build.version.release`, `ro.build.version.sdk` | NFR-6 |
| T2 | Tačni paketi tri usluge | `adb shell pm list packages \| findstr -i "netflix wbd disney"` | FR-10 |
| T3 | Netflix otvara naslov | dijagnostika: pokreni plan za poznat naslov (npr. Dark) | FR-9, SM-2 |
| T4 | Disney+ i Max linkovi | `adb shell dumpsys package com.disney.disneyplus`, isto za `com.wbd.stream`; ručni pokušaj linka | FR-9 |
| T5 | Pad na početni ekran | dijagnostika: `Home` za sve tri | FR-9 |
| T6 | Srpski govor | dijagnostika: `isRecognitionAvailable`, podržani jezici, probno slušanje | FR-13 |
| T7 | Dugme mikrofona na daljinskom | dijagnostika beleži primljen keycode | FR-13 |
| T8 | Unos ključa sa telefona | Google TV aplikacija → lepljenje u polje | FR-11 |
| T9 | TMDB provider ID-jevi za RS (**blokira** katalog: 8/337/1899 su potvrđeni samo za US) | jednokratan poziv `watch/providers/movie?watch_region=RS` i `/tv` | FR-6 |
| T10 | Latencija | vreme do prvog TMDB rezultata i do Claude preporuka sa TV mreže, za Haiku 5.5 i Opus 5.5 | NFR-2 |

## 13. Gde se arhitektura ne slaže sa PRD-om ili ga ograničava (predato Johnu)

1. **FR-9 / SM-2:** „za svaku uslugu zapis da li radi pokretanje na naslovu“ za Netflix zavisi i od naslova (da li Wikidata ima Netflix ID), ne samo od usluge. Max i Disney+ su u v1 realno samo početni ekran.
2. **NFR-2 (3 s za naslov):** sa Claude-om u putu 3 s nije garantovano (thinking je uključen na oba modela; Haiku 5.5 je brži, ali mreža sa TV-a nije izmerena); rešeno tako da TMDB rezultat sirovog teksta stiže prvi (AD-3), a Claude ga dopunjuje.
3. **NFR-4:** rešeno: podrazumevani Haiku 5.5 (#055) daje oko 5.500–12.000 upita za 5 USD; Opus 5.5 ostaje izbor (oko 140–350 upita).
4. **FR-11:** ispunjen za APK i git; ključ je i dalje čitljiv onome ko ima root/adb pristup baš tom TV-u. Rečeno otvoreno, prihvatljivo za lični uređaj.
5. **FR-13:** srpski govor na Philips TV-u je neproveren; ako ne radi, to je rizik proizvoda, ne tiho rešenje.

## 14. Izvori

- Anthropic modeli, strukturisan izlaz, effort, thinking i fallbacks po modelu: Claude API skill (odeljci Migrating to Claude Haiku 5.5 i Claude Opus 5.5); cene: https://platform.claude.com/docs/en/about-claude/pricing.md (provereno 2026-12-17)
- Anthropic Java SDK (verzija, licenca, bez pomena Androida): https://github.com/anthropics/anthropic-sdk-java ; POM https://repo1.maven.org/maven2/com/anthropic/anthropic-java-core/3.24.0/
- Compose for TV izdanja: https://developer.android.com/jetpack/androidx/releases/tv
- AGP 9.5 kompatibilnost (Gradle 9.6.0, JDK 17, API 37): https://developer.android.com/build/releases/gradle-plugin
- Vidljivost paketa: https://developer.android.com/training/package-visibility/declaring
- Verzije biblioteka: https://dl.google.com/android/maven2/ i https://repo1.maven.org/maven2/ (maven-metadata.xml, 2026-12-17)
- Netflix `source=30` i `com.netflix.ninja`: https://github.com/home-assistant/home-assistant.io/pull/48516 , https://www.home-assistant.io/integrations/androidtv_remote/ , https://coderoad.ru/35556634/Movie-Deeplink-для-Netflix-Android-TV-app-com-netflix-ninja
- Max paket `com.wbd.stream` (Android TV build): https://www.apkmirror.com/apk/warnermedia-direct-llc/max-stream-hbo-tv-movies-android-tv/
- Disney+ paket `com.disney.disneyplus` (Android TV build): https://www.apkmirror.com/apk/disney/disney-android-tv/
- Android TV deep link vodič (provera intent filtera preko adb): https://community.home-assistant.io/t/android-tv-remote-app-links-deep-linking-guide/567921
- Wikidata svojstva P1874, P7595, P7596, P8298 i broj stavki: https://www.wikidata.org/w/api.php (wbgetentities, haswbstatement pretraga, 2026-12-17)
- TMDB provider ID-jevi (8, 337, 1899; varijante 1796, 384): https://github.com/juanjecilla/muviss-kmp/issues/585 , https://github.com/tijlk/qmdb/issues/4 , https://www.themoviedb.org/talk/605707962ac499002acc3e6a
- Govor na Android TV-u (katniss, jezik, mikrofon daljinskog): https://github.com/MrPitonych/NoGmsVoice , https://github.com/piermark/omarchytv/issues/90 , https://github.com/makefunstuff/herdr-android/pull/55 , https://sanju.sh/tv-voice
