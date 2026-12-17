# Proširenje usluga: Prime Video, Apple TV, EON (+ EON arhiva 7 dana)

**Autor:** Winston (arhitekta) · **Datum:** 2026-12-18 · **Zadatak:** Boby #257, dopuna #258 · **Status:** predlog, čeka TV proveru (Boby, 19.12.)

Kod se ne menja ovim dokumentom. Sve što je označeno **[TV]** je pretpostavka dok Boby ne potvrdi na Aleksandrovom Philipsu.

## 1. Kako se uklapa u postojeću arhitekturu

Prema AD-6 i AD-7 nova usluga je jedan red u `ServiceCatalog` + paket u manifestu `<queries>`. Promena arhitekture nije potrebna, osim tri mesta:

1. **`TitleLinkStrategy`** dobija dve vrednosti: `PRIME_WIKIDATA_P14462` (GTI) i `APPLE_WIKIDATA_P9751_P9586` (serija ili film). `TitleLink` ostaje dozvoljen samo uz `titleLinkVerified = true` (AD-7).
2. **`WikidataClient`**: `wbgetclaims` prima jedno svojstvo po pozivu. Sa pet svojstava (P1874, P8298, P14462, P9751, P9586) predlažem jedan poziv po Q: `action=wbgetentities&ids=Q…&props=claims`, keširan po Q, iz kog se čitaju sva svojstva. Rok od 2 s (AD-7) ostaje isti. Portovi `PrimeIdPort` i `AppleIdPort` po uzoru na `MaxIdPort`.
3. **Usluga bez TMDB provajdera (EON)**: AD-6 kaže da dugme postoji samo za uslugu koju TMDB navodi za naslov. EON TMDB ne navodi (§2.3), pa EON ne može da se doda „kao red u katalogu“. Za EON vidi §4 i §5. To je promena obima, ide Johnu.

`searchUrlPrefix` (Max, #200) je već pravo mesto za link na pretragu u usluzi; Prime i Apple ga dobijaju samo ako ga TV provera potvrdi.

## 2. Nalazi po usluzi

### 2.1 Prime Video (`com.amazon.amazonvideo.livingroom`)

- **TMDB:** `9` (Amazon Prime Video), `119` (isti naziv, koristi se u nekim regionima, npr. Italija), `2100` (sa reklamama); `10` je Amazon Video (iznajmljivanje i kupovina) i nije pretplata. JustWatch Srbija (izvor TMDB podataka) **navodi** „Amazon Prime Video“ za RS (justwatch.com/rs, proveren filter 18.12.). Koji ID tačno stiže za RS (9 ili 119) **mora se proveriti ključem**: `GET /3/watch/providers/tv?watch_region=RS` i `/movie`. Katalog do tada nosi skup `{9, 119, 2100}`.
- **Wikidata:** tri svojstva, sva sa slabom pokrivenošću:

  | Svojstvo | Šta je | Formater | Stavki (ukupno / sa TMDB ID-jem) |
  |---|---|---|---|
  | **P14462** Prime Video GTI | `amzn1.dv.gti.<uuid>` | `https://www.primevideo.com/detail/$1` | 3789 / 3606 |
  | P14440 Prime Video ID | npr. `0TUVXIO58IUNEPNBF8363Z7YGL` | `https://www.primevideo.com/detail/$1` | 272 / 255 |
  | P8055 Amazon Prime Video ID | ASIN amazon.com (SAD), `B[0-9A-Z]{9}` | `https://www.amazon.com/gp/video/detail/$1` | 1392 / 1241 |

  Provera na stvarnim stavkama (API, 18.12.): The Boys (Q48796994) ima samo P8055 `B07QQQ52B3`; The Rings of Power (Q59149852) i Reacher (Q109901438) imaju samo P14440; nijedan Prime original iz uzorka nema GTI. GTI imaju uglavnom stariji filmovi iz kataloga (npr. Casino Royale Q151904 `amzn1.dv.gti.67d67132-66a8-46fb-9b4d-3ebe25602945`, Groundhog Day Q488655).
- **Deep link (izvori: Watchmode „android_url“, Channels DVR forum, više GitHub projekata):** `https://app.primevideo.com/detail?gti=<GTI>`, VIEW na paket. Jedan projekat javlja da TV aplikacija **ne prima** `www.primevideo.com/detail/<id>` (Wikidata formater). Stari zapis (Fire TV): `https://www.amazon.com/piv-apk-play?asin=<ASIN>`. **[TV]** sve tri varijante.
- **Pretraga:** nije nađen dokumentovan link. Kandidati za proveru: `https://app.primevideo.com/search?phrase=<q>` i `am start -a android.intent.action.SEARCH --es query <q>`. **[TV]**, verovatno ne radi.
- **Poznat rizik:** ako nalog ima više profila, aplikacija stane na izboru profila i **zaboravi naslov** (prijave sa TCL Google TV i TiVo). Na TV-u proveriti sa Aleksandrovim nalogom.

### 2.2 Apple TV (`com.apple.atve.androidtv.appletv`)

- **TMDB:** `350` (Apple TV+, od oktobra 2025. zove se „Apple TV“), `2` je Apple TV Store (kupovina i iznajmljivanje). **Rizik:** JustWatch filter za RS 18.12. **ne navodi Apple TV**. Ako TMDB za RS ne vraća 350, po FR-10 dugme se nikad ne pojavljuje, bez obzira na to što je aplikacija instalirana. **Ključem proveriti** `watch/providers/tv?watch_region=RS` i `/3/tv/95396/watch/providers` (Severance) → `results.RS`.
- **Wikidata (dobra pokrivenost):**

  | Svojstvo | Formater | Regex | Stavki (sa TMDB ID-jem) |
  |---|---|---|---|
  | **P9751** Apple TV show ID | `https://tv.apple.com/show/$1` | (nema) | 2920 (2755) |
  | **P9586** Apple TV movie ID | `https://tv.apple.com/movie/$1` | `umc.cmc.[a-z0-9]{22,25}` | 53171 (52764) |

  Provereno 18.12.: Severance Q101096725 → `umc.cmc.1srk2goyh2q2zdxcx605w8vtx`; Ted Lasso Q96407897 → `umc.cmc.vtoh0mn0xn7t3c643xqonfzy`; Slow Horses Q104880809 → `umc.cmc.2szz3fdt71tl1ulnbp8utgq5o`; Killers of the Flower Moon Q66316924 (film, P9586) → `umc.cmc.5x1fg9vferlfeutzpq6rra1zf`. Napomena: ID imaju i naslovi koji nisu Apple originali (The Boys, Breaking Bad), jer su u Apple TV prodavnici; link tada vodi na kupovinu, a ne na pretplatu. Planer zato sme da napravi Apple `TitleLink` samo ako TMDB za naslov u RS navodi 350.
- **Deep link:** Android TV aplikacija nema javnu dokumentaciju. Home Assistant vodič (Shield TV) navodi `https://tv.apple.com` kao app link koji otvara aplikaciju. Format naslova sa tvOS-a (pyatv): `https://tv.apple.com/show/severance/umc.cmc.1srk2goyh2q2zdxcx605w8vtx`, i `https://tv.apple.com/us/show/<slug>/<id>`. **[TV]**: da li aplikacija prima putanju `/show/<id>` bez sluga i zemlje.
- **Pretraga:** kandidat `https://tv.apple.com/search?term=<q>` (postoji na webu). **[TV]**.

### 2.3 EON (`com.ug.eon.android.tv`)

- **TMDB:** EON nije na JustWatch listi za RS (39 usluga, 18.12.), pa ga TMDB ne vraća. Nema provider ID.
- **Wikidata:** postoji stavka usluge (Eon TV, Q85994080), ali **nema svojstva za ID naslova**.
- **Deep link:** ništa javno. Jedini put je da Boby na TV-u pročita intent filtere (§6).
- **Vlasništvo:** SBB i EON u Srbiji su od 2025. u e&PPF grupi; uslovi korišćenja od 1.4.2026. su Yettelovi.

## 3. Preporuka po usluzi

| Usluga | TMDB ID (RS) | Wikidata | Dugme | Uslov | Glavni rizik |
|---|---|---|---|---|---|
| **Prime Video** | 9 / 119 / 2100, [ključ] | P14462 GTI (P14440, P8055 samo kao rezerva **[TV]**) | **Početni ekran**; link na naslov samo kad postoji GTI i TV ga potvrdi | `app.primevideo.com/detail?gti=` radi na TV-u **i** ne gubi naslov na izboru profila | Slaba pokrivenost (originali bez GTI); izbor profila poništava link |
| **Apple TV** | 350, [ključ, možda ga nema za RS] | P9751 / P9586, dobra pokrivenost | **Link na naslov** (ako TV potvrdi), inače početni ekran; pretraga ako `tv.apple.com/search` radi | TMDB vraća 350 za RS | Ako 350 nema za RS, usluga se nikad ne prikazuje; ID vodi i na prodavnicu |
| **EON** | nema | nema | **Samo početni ekran**, i to ne kroz TMDB tok | odluka Johna o obimu (§5) | Bez izvora podataka ne zna se šta je na EON-u; ToS zabranjuje automatski pristup servisu |

Redosled rada: Apple TV (najveća korist ako 350 postoji za RS), pa Prime (početni ekran odmah, link kasnije), pa EON kao zasebna funkcija (§4).

## 4. EON: arhiva „TV unazad 7 dana“ (#258)

EON čuva 7 dana programa na svim kanalima (SBB i Telemach). U arhivi su i filmovi sa filmskih kanala, pa je skup dostupnih filmova mnogo veći od video kluba. Ideja: aplikacija zna koji su filmovi bili na kanalima u poslednjih 7 dana i nudi ih u preporukama.

### (a) Odakle program (EPG)

| Izvor | Šta je | Smemo li | Ocena |
|---|---|---|---|
| EON/Yettel API ili aplikacija | interni, iza prijave | **Ne.** Uslovi EON od 1.4.2026: pretplatnik neće „koristiti bilo koji robot, rezač ili druga automatizovana sredstva za pristup usluzi“ ni načine „prikupljanja ili razlaganja podataka unutar servisa“. | isključeno |
| Javni web TV vodiči (mts.rs, tvprofil, tvarenasport.com) | javne stranice programa | zavisi od uslova sajta; iptv-org/epg ima graber za njih, ali Unlicense pokriva samo kod, ne podatke | samo uz pisanu dozvolu ili uslove koji dozvoljavaju |
| TvProfil XMLTV (tvprofil.net/xmltv) | XMLTV za ex-YU kanale; deo besplatan, deo uz pretplatu | uslovi nisu javno čitljivi (stranica vraća 403 automatu) | **najbolji kandidat**; Aleksandar ih pita za lične uslove ili plati EPG pretplatu |
| iptv-org/epg (GitHub, Unlicense) | grabberi, uklj. `mts.rs`, `tvprofil.com`, `epg.telemach.ba` | kod slobodan, podaci pod uslovima izvornog sajta | koristiti kao uzor formata, ne kao izvor |

Za svaki izvor: samo javni podaci, bez prijave, poštovati `robots.txt` i uslove, jedno preuzimanje dnevno.

### (b) Povezivanje programa sa TMDB naslovom

1. Iz EPG-a uzeti samo filmske stavke (kategorija „film“ ili filmski kanali), sa naslovom, godinom ako postoji, kanalom i vremenom.
2. **TMDB pretraga:** `GET /3/search/movie?query=<lokalni naslov>&year=<godina>&language=sr-RS`, pa ponovo sa `language=hr-HR` i bez godine. Prihvata se rezultat ako se lokalni ili originalni naslov poklapa (normalizovano: latinica, mala slova, bez interpunkcije) i godina ±1.
3. **Claude kao rezerva** samo za neuparene: jedan zbirni poziv dnevno (Haiku 5.5), ulaz je spisak neuparenih (naslov, kanal, godina, opis ako postoji) i najviše 5 TMDB kandidata po stavci; izlaz je TMDB ID ili „nepoznato“. Claude nikad ne izmišlja ID: dozvoljen je samo ID iz ponuđenih kandidata (isto načelo kao AD-7).
4. **Trošak:** ~300 filmskih termina dnevno na 30 filmskih kanala, procena 20–30% neuparenih → ~90 stavki × ~250 tokena ulaza (sa kandidatima) ≈ 25k ulaz + ~5k izlaz = 25k×$0,10/M + 5k×$0,50/M ≈ **$0,005 dnevno, ~$0,15 mesečno**. Pada pod postojeći `SpendGuard` (AD-4).
5. **Keš:** rezultat jednom dnevno, prozor od 7 dana. To traži keš na disku, koji je u v1 odložen (ARCHITECTURE-SPINE, Odloženo). Predlog: jedna Room/JSON datoteka `eon_archive.json` (TMDB ID → kanal, vreme, istek), bez ličnih podataka.

**Rizik koji EPG ne pokriva:** nije svaki termin u arhivi. Prava za catch-up se razlikuju po kanalu i ponekad po filmu. Bez EON podataka aplikacija ne zna sigurno da je baš taj film u arhivi; to se proverava uzorkom na TV-u (§6, korak E5).

### (c) Kako otvoriti EON na programu

Javnog deep linka nema. Moguće je, po redu verovatnoće:
1. **Početni ekran EON-a** + uputstvo na ekranu: „Kanali → <kanal> → vodič → <dan, vreme>“ (sigurno radi).
2. Link na kanal, ako aplikacija ima intent filter za kanal (npr. Android TV `TvContract` kanali, `content://android.media.tv/channel/<id>`, ili sopstvena šema). **[TV]**, pretpostavka.
3. Link na konkretan termin arhive: vrlo malo verovatno bez dokumentacije. **[TV]**.

### (d) Privatnost

Aplikacija **nikad** ne traži, ne čuva i ne prosleđuje EON korisničko ime, lozinku, token ili kolačić, i ne čita podatke iz EON aplikacije. Gledanje ostaje u EON aplikaciji pod Aleksandrovim nalogom. U Claude ide samo javni EPG tekst.

### (e) Ocena i MVP

**Izvodljivo uz ograničenja.** Ograničenja: izvor EPG-a mora imati uslove koji to dozvoljavaju; nema sigurnosti da je svaki termin u arhivi; EON se otvara na početnom ekranu (ili kanalu, ako TV pokaže), ne na samom filmu.

**MVP:**
- Na ekranu naslova, ako je film bio na EON kanalu u poslednjih 7 dana: red **„Na EON-u u poslednjih 7 dana: <kanal>, <dan> <vreme>“** i dugme „Open EON“ (početni ekran ili kanal) sa uputstvom kako do arhive.
- Na početnom ekranu, red „Na EON-u u poslednjih 7 dana“ sa filmovima iz keša (samo upareni, najbolje ocenjeni prvo).
- Claude preporuke mogu da koriste ovaj skup kao „dostupno“ (proširenje `availability` iz TMDB-a), označeno kao EON arhiva.

**Odluke koje nisu moje (Boby → John/Aleksandar, najviše tri pitanja):** 1) izvor EPG-a i da li Aleksandar pristaje na pretplatu ili pitanje TvProfilu; 2) koji filmski kanali su u njegovom EON paketu; 3) da li EON ulazi u obim kao funkcija mimo TMDB toka (promena FR-10).

## 5. Šta ovo menja u arhitekturi

- Prime i Apple: samo katalog, manifest `<queries>`, dva nova Wikidata svojstva i jedan poziv `wbgetentities` po Q. Bez novog AD.
- EON: nov port `EonArchivePort` (izvor EPG, uparivanje, keš na disku) i nova vrsta dostupnosti mimo TMDB-a. To je nov AD (AD-15) posle Johnove odluke; do tada ništa od EON-a ne ulazi u kod.

## 6. Provera na TV-u (Boby, adb, 19.12.)

Sve komande sa laptopa, TV povezan (`adb connect <ip>:5555`). Za svaki korak upisati izlaz i šta je ekran pokazao.

**P0. Paketi i verzije**
```
adb shell pm list packages | grep -E "amazonvideo|appletv|ug.eon"
adb shell dumpsys package com.amazon.amazonvideo.livingroom | grep -E "versionName|targetSdk"
adb shell dumpsys package com.apple.atve.androidtv.appletv | grep -E "versionName|targetSdk"
adb shell dumpsys package com.ug.eon.android.tv | grep -E "versionName|targetSdk"
```

**P1. Intent filteri (šeme, hostovi, putanje) — osnov za sve ostalo**
```
adb shell dumpsys package com.amazon.amazonvideo.livingroom > prime.txt
adb shell dumpsys package com.apple.atve.androidtv.appletv > apple.txt
adb shell dumpsys package com.ug.eon.android.tv > eon.txt
```
U svakoj datoteci pročitati odeljke „Activity Resolver Table“ / „Schemes:“, „Authorities:“, „Paths:“ i priložiti ih u log.

**P2. Prime Video**
```
adb shell cmd package query-activities --brief -a android.intent.action.VIEW -d "https://app.primevideo.com/detail?gti=amzn1.dv.gti.67d67132-66a8-46fb-9b4d-3ebe25602945" com.amazon.amazonvideo.livingroom
adb shell am start -W -a android.intent.action.VIEW -d "https://app.primevideo.com/detail?gti=amzn1.dv.gti.67d67132-66a8-46fb-9b4d-3ebe25602945" com.amazon.amazonvideo.livingroom
adb shell am start -W -a android.intent.action.VIEW -d "https://www.primevideo.com/detail/0TUVXIO58IUNEPNBF8363Z7YGL" com.amazon.amazonvideo.livingroom
adb shell am start -W -a android.intent.action.VIEW -d "https://www.amazon.com/gp/video/detail/B07QQQ52B3" com.amazon.amazonvideo.livingroom
adb shell am start -W -a android.intent.action.VIEW -d "https://app.primevideo.com/search?phrase=reacher" com.amazon.amazonvideo.livingroom
adb shell am start -W -a android.intent.action.SEARCH --es query "reacher" com.amazon.amazonvideo.livingroom
```
Za svaki: da li se otvorio naslov (Casino Royale / Rings of Power / The Boys), početni ekran, izbor profila ili greška. Ako se pojavi izbor profila: izabrati profil i zapisati da li se naslov ipak otvori. Ponoviti prvu komandu dok je aplikacija već otvorena (topli start).

**P3. Apple TV**
```
adb shell cmd package query-activities --brief -a android.intent.action.VIEW -d "https://tv.apple.com/show/umc.cmc.1srk2goyh2q2zdxcx605w8vtx" com.apple.atve.androidtv.appletv
adb shell am start -W -a android.intent.action.VIEW -d "https://tv.apple.com/show/umc.cmc.1srk2goyh2q2zdxcx605w8vtx" com.apple.atve.androidtv.appletv
adb shell am start -W -a android.intent.action.VIEW -d "https://tv.apple.com/show/severance/umc.cmc.1srk2goyh2q2zdxcx605w8vtx" com.apple.atve.androidtv.appletv
adb shell am start -W -a android.intent.action.VIEW -d "https://tv.apple.com/us/show/severance/umc.cmc.1srk2goyh2q2zdxcx605w8vtx" com.apple.atve.androidtv.appletv
adb shell am start -W -a android.intent.action.VIEW -d "https://tv.apple.com/movie/umc.cmc.5x1fg9vferlfeutzpq6rra1zf" com.apple.atve.androidtv.appletv
adb shell am start -W -a android.intent.action.VIEW -d "https://tv.apple.com/search?term=ted%20lasso" com.apple.atve.androidtv.appletv
```
Očekivano: Severance (serija), Killers of the Flower Moon (film), ekran pretrage. Zapisati koja je najkraća varijanta koja radi.

**P4. EON**
```
adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LEANBACK_LAUNCHER com.ug.eon.android.tv
adb shell monkey -p com.ug.eon.android.tv -c android.intent.category.LEANBACK_LAUNCHER 1
adb shell cmd package query-activities --brief -a android.intent.action.VIEW -d "content://android.media.tv/channel/1" com.ug.eon.android.tv
adb shell cmd package query-activities --brief -a android.intent.action.SEARCH com.ug.eon.android.tv
adb shell content query --uri content://android.media.tv/channel --projection _id:display_name:package_name
```
Ako P1 pokaže sopstvenu šemu za EON (npr. `eon://…`), probati je sa `am start -W -a android.intent.action.VIEW -d "<uri>" com.ug.eon.android.tv`.

**P5. EON arhiva (ručno, bez adb)**
1. Otvoriti EON i snimiti put do arhive: Kanali → filmski kanal → vodič unazad.
2. Za 3 filma sa različitih filmskih kanala iz poslednjih 7 dana zapisati: kanal, dan, vreme, da li je „play“ dozvoljen. To je uzorak za rizik „nije svaki termin u arhivi“.
3. Tokom puštanja jednog termina iz arhive: `adb logcat -d | grep -E "ActivityTaskManager|START u0"` i zapisati intent (ako se vidi URI termina, to je kandidat za link na program).

**P6. TMDB za RS (Aleksandrov ključ, na laptopu, ne ide u git)**
```
curl -s -H "Authorization: Bearer $TMDB_TOKEN" "https://api.themoviedb.org/3/watch/providers/tv?watch_region=RS" | python -c "import sys,json;[print(p['provider_id'],p['provider_name']) for p in json.load(sys.stdin)['results'] if any(k in p['provider_name'] for k in ('Amazon','Prime','Apple','EON'))]"
curl -s -H "Authorization: Bearer $TMDB_TOKEN" "https://api.themoviedb.org/3/tv/95396/watch/providers" | python -c "import sys,json;print(json.load(sys.stdin)['results'].get('RS'))"
curl -s -H "Authorization: Bearer $TMDB_TOKEN" "https://api.themoviedb.org/3/tv/76479/watch/providers" | python -c "import sys,json;print(json.load(sys.stdin)['results'].get('RS'))"
```
(95396 Severance, 76479 The Boys.) Ponoviti prvu komandu sa `/movie`.

## 7. Izvori

- Wikidata API (`wbgetentities`, `wbsearchentities`) i Query Service, 18.12.2026, User-Agent `TVFinder/research`: svojstva P8055, P14440, P14462, P9586, P9751; stavke Q48796994, Q101096725, Q96407897, Q104880809, Q59149852, Q109901438, Q66316924, Q151904, Q85994080.
- JustWatch Srbija, lista usluga: https://www.justwatch.com/rs
- TMDB forum, ID-jevi provajdera (9/119): https://www.themoviedb.org/talk/6558a99b0816c700e01ae3a3, https://www.themoviedb.org/talk/6066b49563d71300402c7672
- Watchmode API (android_url za Prime): https://api.watchmode.com/
- Channels DVR forum, Prime GTI na `com.amazon.amazonvideo.livingroom`: https://community.getchannels.com/t/adbtuner-a-channel-tuning-application-for-networked-google-tv-android-tv-devices/36822/3761
- GitHub projekti sa Prime GTI i problemom profila: https://github.com/maxgen1-alt/Mytv/pull/11, https://github.com/Ayush-Chaudhary/free-my-tv/pull/7
- Prime Video na Android TV (stari manifest, `piv-apk-play`): https://www.linkedin.com/pulse/prime-video-launcher-android-tv-solution-will-blaschko-ma
- Home Assistant, Android TV app linkovi: https://community.home-assistant.io/t/android-tv-remote-app-links-deep-linking-guide/567921
- pyatv, Apple TV URL format: https://pyatv.dev/development/apps/
- EON uslovi korišćenja od 1.4.2026: https://sbb.rs/wp-content/uploads/2026/04/eon-uslovi-koriscenja-od-1-4-2026.pdf
- EON TV unazad 7 dana: https://sbb.rs/question/eon-tv-unazad-7-dana/
- iptv-org/epg (Unlicense, grabberi `mts.rs`, `tvprofil.com`, `epg.telemach.ba`): https://github.com/iptv-org/epg
- TvProfil XMLTV: https://tvprofil.net/xmltv/
