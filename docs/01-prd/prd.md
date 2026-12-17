---
title: TV Finder
status: final (izmena 2 posle pilota 0.8)
created: 2026-12-17
updated: 2026-12-17
author: John (PM)
izmene:
  - 2026-12-17 izmena 2 (John, posle pilota 0.8): javna aplikacija, region iz vremenske zone, Max na naslov, glas odložen, Type on phone, animirani splash sa zvukom, premium dizajn (#186, #187, #202-#203, #205-#206, #212, #223, #228, #233-#234, #239)
---

# PRD: TV Finder

## 0. Svrha dokumenta

Ovaj PRD je ulaz za Sally (UX), Winstona (arhitektura) i kasnije za Johnove epike i priče. Napisan je iz Aleksandrovog razgovora sa Grokom (`docs/00-izvor/grok-razgovor.md`) i njegovih odluka (`docs/00-izvor/odluke-aleksandra.md`). Aplikacija je nastala kao lična (jedan korisnik, jedan TV), a od #186 je javna i otvorenog koda, bez prodaje; zato i dalje nema tržišnih ni poslovnih odeljaka. Zahtevi su grupisani po funkcijama, sa globalno numerisanim FR-ovima. Pretpostavke su u tekstu označene sa `[PRETPOSTAVKA]` i skupljene u §9. Aleksandrovi odgovori od 2026-12-17 (#013–#015, #030, #033) i rešena neslaganja Sally (#029) i Winstona (#047) su uneti; odluke su u `docs/00-izvor/odluke-aleksandra.md`. Tehnička rešenja ovde nisu; tehničke napomene za arhitektu su u `addendum.md`.

### 0.1 Izmena 2: šta je pilot promenio (2026-12-17 veče)

Od #187 tim je radio u prototip modu (48 h), a pilot 0.8 je završen na Aleksandrovom TV-u (#233). Aleksandar je odlučio da se od 18.12. vraćamo na pun ciklus (#234), sa premium dizajnom kao prvim zadatkom (#239). Ovaj PRD je usklađen sa onim što je pilot odlučio; stari tekst je zamenjen, a ne ostavljen pored novog. Ukratko:

| Šta | Bilo | Sada | Odluka |
|---|---|---|---|
| Ko koristi | samo Aleksandar, njegov TV | javna aplikacija otvorenog koda (MIT, GitHub `agoga-app/tv-finder`); Aleksandar je prvi korisnik, svako drugi unosi **svoje** ključeve | #186 |
| Region | fiksno RS | automatski iz vremenske zone TV-a (pa jezik TV-a, pa RS), bez IP geolokacije; prikazuje se samo ono što se strimuje u tom regionu, uz „Show all results“ | #202, #203 |
| Max | samo početni ekran | naslov preko Wikidata HBO Max ID (P8298) kad postoji, inače Max pretraga; potvrđeno na TV-u | #201, #208, #223 |
| Glas | srpski glas u v1 (FR-13) | **odložen** (TV i daljinski nemaju mikrofon); dugme Speak uklonjeno | #225, #228 |
| Unos sa telefona | samo za ključeve (T8) | „Type on phone“: QR na TV-u, telefon kuca ili diktira upit kroz malu lokalnu stranicu | #227-#232 |
| Splash | mirni znak 0,5 s (0.1b), animacija „na kraju“ | animirani splash 4 s (kaciga + AGOGA) sa zvukom sintetisanim u kodu, OK preskače | #205, #206, #212, #213 |
| Izgled | DESIGN.md v1 | Sallyn premium predlog usvojen u celini (zlatni fokus #E3C27A, bez teksta ispod plakata, kadar iz filma iza teksta) | #237, #239 |
| Lokalne usluge | kasnije | i dalje kasnije (EON, Prime Video, Apple TV posle punog ciklusa) | #205 |

## 1. Vizija

Aleksandar uveče sedne ispred TV-a i zna samo otprilike šta hoće da gleda: konkretan naslov, ili „nešto kao Dark, ali kraće“. Danas mora da otvara Netflix, pa Max, pa Disney+, i u svakom da kuca daljinskim. TV Finder je jedno mesto za to pitanje. On kuca šta traži svojim rečima, na TV-u ili sa telefona (kucanjem ili diktiranjem na telefonu); aplikacija razume upit, nađe naslove ili predloži nekoliko sa kratkim razlogom, pokaže na kojoj usluzi je svaki naslov dostupan u njegovoj zemlji, i jednim klikom otvori pravu aplikaciju, po mogućstvu odmah na tom naslovu.

Od #186 aplikacija je javna i otvorenog koda: isto važi za svakog ko je instalira na svoj Android TV i unese svoje TMDB i Anthropic ključeve.

Vrednost nije u katalogu (to već postoji: TMDB, JustWatch), nego u tome što je sve skupljeno na TV-u, upravlja se daljinskim, i razume obične rečenice.

## 2. Korisnik

### 2.1 Poslovi koje aplikacija obavlja
- Naći gde mogu da gledam naslov koji već znam, bez obilaska aplikacija jednu po jednu.
- Dobiti predlog šta da gledam kad znam samo raspoloženje ili sličan naslov, sa razlogom zašto baš to.
- Odmah pokrenuti gledanje u aplikaciji koju već imam i plaćam.

### 2.2 Ko je još korisnik, a ko nije (izmena 2, #186)
- **Aleksandar** je prvi korisnik i jedini koji odlučuje o obimu; sve provere na TV-u rade se na njegovom Philips TV-u.
- **Drugi ljudi** mogu da preuzmu kod ili APK sa GitHub-a, instaliraju ga na svoj Android TV i koriste ga sa svojim ključevima. Za njih važi isto što i za Aleksandra: ključ ostaje na njihovom TV-u, limit potrošnje važi za njihov nalog, region se određuje sam.
- Nema naloga, servera, prodaje, analitike ni objave na Google Play. Podrška drugim korisnicima nije obećana (README to kaže).

### 2.3 Ključna korisnička putovanja

- **UJ-1. Aleksandar zna naslov.** Seda uveče, otvara TV Finder sa početnog ekrana TV-a (animirani splash, može da ga preskoči sa OK), otkuca na tastaturi „Shogun“. Vidi naslov sa posterom i godinom, ulazi u detalje, vidi da je na Disney+ i da je ta aplikacija instalirana. Pritisne „Open Disney+“; TV Finder mu krupno pokaže naziv koji da potraži, pa se Disney+ otvori na svom početnom ekranu (Disney+ ne otvara naslov direktno, #013, #047). Da je naslov na Netflixu ili Maxu, dugme bi bilo „Watch on Netflix“ / „Watch on Max“ i usluga bi se otvorila pravo na naslovu kad Wikidata ima ID; Max bez ID-ja otvara svoju pretragu (#223).
- **UJ-2. Aleksandar zna samo raspoloženje.** Pritisne „Type on phone“, skenira QR kod iPhone kamerom i na telefonu izdiktira „nešto kao Dark, ali kraće, može i film“. Upit se pojavi na TV-u i pretraga krene sama. Dobije nekoliko predloga, uz svaki jednu rečenicu zašto. Izabere jedan, vidi platforme, pokrene gledanje kao u UJ-1.
- **UJ-3. Naslov nije dostupan kod njega.** Naslov je u njegovoj zemlji samo na usluzi koju nema instaliranu, ili se tamo ne strimuje nigde. Aplikacija to jasno kaže, podrazumevano ga ne meša sa onim što može da gleda („Show all results“ ga vraća) i ne nudi dugme koje ne radi.

## 3. Rečnik

- **Upit** — ono što Aleksandar traži (naslov ili opis želje), uneto **tastaturom na TV-u** (najčešće engleski) ili **sa telefona** preko „Type on phone“ (kucanje ili diktiranje na telefonu, često srpski). Glas u samoj aplikaciji je odložen (#228).
- **Region** — zemlja za koju se gleda dostupnost; određuje se sama iz vremenske zone TV-a, pa iz jezika TV-a, pa RS (#203).
- **Naslov** — film ili serija iz TMDB-a.
- **Preporuka** — naslov koji je predložio Claude, uz **razlog** (jedna kratka rečenica). Preporuka se prikazuje samo ako postoji kao naslov u TMDB-u.
- **Usluga** — streaming servis (u v1: Netflix, Max, Disney+) na kojem je naslov dostupan u regionu, po TMDB „watch providers“ podacima.
- **Način dostupnosti** — pretplata, iznajmljivanje ili kupovina.
- **Aplikacija usluge** — Android aplikacija te usluge na TV-u.
- **Instalirana usluga** — usluga čija je aplikacija instalirana na Aleksandrovom TV-u.
- **Pokretanje** — otvaranje aplikacije usluge iz TV Findera. **Pokretanje na naslovu** otvara baš taj naslov; **pokretanje na početku** otvara samo početni ekran aplikacije usluge.

## 4. Funkcije

### 4.1 Pretraga
**Opis:** Aleksandar unosi upit tastaturom na TV-u ili sa telefona (FR-16). Claude ga tumači: ako je to naslov, pretraga ide na taj naslov; ako je opis želje, prelazi se na preporuke (§4.2). Rezultati su naslovi sa posterom, nazivom, godinom i oznakom film/serija. Ostvaruje UJ-1, UJ-2.

#### FR-1: Pretraga upitom običnim rečima
Aleksandar može da unese upit na srpskom ili engleskom i dobije listu naslova koji mu odgovaraju. Ostvaruje UJ-1.
- Upit „Shogun“ vraća seriju Shōgun (2024) među prva tri rezultata.
- Upit sa greškom u kucanju ili na srpskom („kuća od papira“) vraća traženi naslov među prvih pet.
- Svaki rezultat ima poster (ili zamenu kad postera nema), naziv, godinu i oznaku film/serija.

#### FR-13: Glasovni upit na srpskom — ODLOŽEN (izmena 2, #228)
**Status:** odložen, nije u v1. TV nema ugrađen mikrofon, a zamenski daljinski nema mikrofon (#225); Aleksandar je odlučio da se mikrofon izbaci kao opcija za sada (#228). Glas sada ide preko diktiranja na telefonu kroz FR-16. Tekst ispod ostaje kao zahtev za kasniju verziju, ako TV ili daljinski dobiju mikrofon.

Aleksandar može da izgovori upit na srpskom (daljinskim, bez tastature) i dobije isti ishod kao da ga je otkucao. Ostvaruje UJ-2. (Odluka #015.)
- Izgovoreni upit „nešto kao Dark, ali kraće“ prikazuje se kao tekst pre ili tokom obrade, da Aleksandar vidi šta je aplikacija čula.
- Strani naslov izgovoren u srpskoj rečenici („pusti mi Stranger Things“) i dalje nalazi taj naslov.
- Kad govor nije prepoznat, Aleksandar dobija kratku poruku i može odmah da ponovi ili pređe na tastaturu.
- Tastatura ostaje ravnopravan način unosa; upiti otkucani na engleskom rade jednako kao srpski.

**Napomena:** Kako se srpski govor pretvara u tekst na Android TV-u (ugrađeno prepoznavanje TV-a ili nešto drugo) odlučuje Winston. Ako srpski na tom TV-u ne radi pouzdano, to je rizik koji Winston vraća PM-u, ne tiho rešenje.

#### FR-16: Type on phone (QR unos sa telefona) — NOVO (izmena 2, #227-#229)
Aleksandar može na ekranu Search da otvori „Type on phone“, skenira QR kod kamerom telefona i na maloj stranici koju TV Finder služi u kućnoj mreži otkuca ili izdiktira upit; upit stiže u polje upita na TV-u i pretraga kreće sama. Ostvaruje UJ-2.
- Radi sa iPhone-om bez instalacije aplikacije na telefonu (potvrđeno na TV-u, #232).
- Bezbednost (Boby #229, ne pregovara se): server radi samo dok je QR ekran otvoren, najviše 120 s; sluša samo na LAN adresi TV-a; jednokratni nasumični token u adresi ističe posle prvog uspešnog slanja; prima samo tekst upita do 300 znakova; **ključevi nikad ne idu ovim putem**; bez nove dozvole i bez nove biblioteke; log bez tela zahteva i tokena.
- Kad telefon ne može do TV-a (npr. izolacija klijenata na ruteru), ekran to ne krije: korisnik i dalje ima tastaturu na TV-u.
- Back ili Close zatvara QR ekran i gasi server.

#### FR-2: Pretraga kad Claude ne odgovori
Ako Claude nije dostupan (nema mreže do Anthropica, istekao ključ, greška), pretraga po naslovu i dalje radi direktno preko TMDB-a, a aplikacija kratko kaže da preporuke trenutno ne rade.
- Sa isključenim ili neispravnim Claude ključem, upit „Shogun“ i dalje vraća rezultat.
- Poruka o grešci ne prikazuje tehničke detalje ni ključ.

### 4.2 Preporuke
**Opis:** Kad upit opisuje želju umesto naslova, Claude predlaže nekoliko naslova sa razlogom. Ostvaruje UJ-2.

#### FR-3: Preporuke sa razlogom
Aleksandar može opisom želje da dobije listu preporuka, svaka sa razlogom od jedne rečenice. Ostvaruje UJ-2.
- Za opisni upit dobija između 3 i 10 preporuka. `[PRETPOSTAVKA: 3–10 je dovoljno; tačan broj je za UX]`
- Svaka preporuka ima razlog koji se odnosi na njegov upit, ne opšti opis naslova.

#### FR-4: Samo stvarni naslovi
Preporuka se prikazuje samo ako je pronađena kao naslov u TMDB-u. Izmišljen ili nepronađen naslov se tiho izostavlja.
- Nijedna prikazana preporuka nema prazne detalje zato što ne postoji u TMDB-u.

### 4.3 Detalji i dostupnost
**Opis:** Ekran naslova pokazuje osnovne podatke i gde se naslov može gledati u regionu korisnika. Ostvaruje UJ-1, UJ-3.

#### FR-5: Detalji naslova
Aleksandar može da otvori naslov i vidi poster, naziv, godinu, kratak opis, a za seriju broj sezona.

#### FR-6: Usluge za region korisnika
Ekran naslova pokazuje usluge na kojima je naslov dostupan u regionu (FR-17), odvojeno po načinu dostupnosti; pretplata je prva.
- Naslov koji u regionu nema nijednu uslugu prikazuje jasnu poruku „Not available in {zemlja}“, bez dugmadi za pokretanje. Ostvaruje UJ-3.

#### FR-17: Region sam od sebe i filter „samo ono što se strimuje“ — NOVO (izmena 2, #202-#203)
Aplikacija sama zna u kojoj je zemlji i podrazumevano prikazuje samo naslove koji se u toj zemlji strimuju; korisnik ništa ne upisuje.
- Region se određuje iz vremenske zone TV-a, pa iz jezika TV-a, pa RS. **Bez IP geolokacije** (novi host i slanje IP-a trećoj strani, loše za javnu aplikaciju). Settings prikazuje region samo za čitanje, sa izvorom („from TV time zone“).
- Rezultati pretrage i Claude preporuke prolaze filter: pretplata, besplatno ili sa reklamama u regionu. Iznajmljivanje i kupovina ne ulaze u podrazumevani prikaz.
- Kad je deo rezultata sakriven, ispod mreže stoje broj sakrivenih i dugme „Show all results“; kad je sve sakriveno, poruka „Nothing from {upit} is streaming in {zemlja}.“ i isto dugme.
- Kartica u rezultatima kaže gde se naslov gleda (logotipi usluga, instalirane prve), da korisnik ne mora da ulazi u svaki naslov (#200).
- Na Aleksandrovom TV-u (Europe/Belgrade, jezik en-GB) region je RS.

### 4.4 Instalirane usluge i pokretanje
**Opis:** Aplikacija zna koje usluge su instalirane na TV-u i nudi pokretanje samo za njih. Ovo je srž proizvoda. Aleksandar je prihvatio da se usluga otvori samo na početnom ekranu kad otvaranje na naslovu nije moguće (#013).

#### FR-7: Prepoznavanje instaliranih usluga
Aplikacija prepoznaje koje su od podržanih usluga instalirane na Aleksandrovom TV-u, na Android verziji koju taj TV ima (Android 11 i novije ograničavaju vidljivost drugih aplikacija; to mora da radi i tamo).
- Na stvarnom Philips TV-u, za svaku podržanu uslugu, oznaka „instalirano“ odgovara stvarnom stanju.

#### FR-8: Dugme za pokretanje
Za svaku instaliranu uslugu na kojoj je naslov dostupan, ekran naslova nudi dugme „Watch on {Service}“ (ili „Open {Service}“ kad se usluga otvara na početku; tekstovi na ekranu su na engleskom, NFR-7). Za uslugu koja nije instalirana prikazuje se da je naslov tamo, ali bez dugmeta. Ostvaruje UJ-1, UJ-3.

#### FR-9: Pokretanje na naslovu, sa sigurnim padom na početak
Pritisak na dugme radi pokretanje na naslovu kad je to za tu uslugu moguće. Kad nije, radi pokretanje na početku, a TV Finder pre toga prikaže naziv naslova koji treba potražiti u toj aplikaciji.
- Dugme nikad ne završava greškom ni praznim ekranom: najlošiji ishod je pokretanje na početku.
- Za svaku podržanu uslugu zabeleženo je (i proverom na TV-u potvrđeno) da li pokretanje na naslovu uopšte može da radi. Za uslugu kod koje to zavisi i od naslova (Netflix i Max), provera se radi na uzorku od najmanje pet naslova.
- **Netflix:** na naslovu kad Wikidata ima Netflix ID (P1874); potvrđeno na TV-u za Stranger Things i Friends (#204, #221).
- **Max (izmena 2):** na naslovu kad Wikidata ima HBO Max ID (P8298); potvrđeno na TV-u za Friends (#223). Bez ID-ja Max se otvara na svom ekranu pretrage (ne početnom), a međukorak kaže „opens on its search screen“ (#208, #211).
- **Disney+:** pokretanje na početku sa međukorakom (Disney+ nema poznat put do naslova ni pretrage, #201).
- Kad se usluga ne otvori na naslovu iako plan to kaže (spor ili odbijen spoljni izvor), pritisak dugmeta još jednom pokušava da nađe ID pre međukoraka (#208).
- Ishod (na naslovu ili na početku) je poznat pre nego što se dugme prikaže, pa dugme i tekst uz njega odgovaraju onome što će se desiti.

**Napomena:** TMDB kaže na kojoj usluzi je naslov, ali ne daje identifikator naslova unutar te usluge. Kako se do pokretanja na naslovu dolazi, odlučuje Winston; PRD traži samo ishod iz FR-9. **Pouka iz pilota (#218):** spoljni izvor može da radi sa laptopa, a da ga uređaj ne dobija (Wikidata je vraćala 403 TV-u zbog User-Agent-a). Zato FR-9 nije ispunjen dok ishod nije viđen na pravom uređaju, ne samo u testu sa snimljenim odgovorima (NFR-8).

#### FR-10: Spisak podržanih usluga proveren na TV-u
Prva verzija podržava tačno tri usluge koje Aleksandar ima: Netflix, Max i Disney+ (#014). Nazivi Android paketa za njih su provereni na samom Philips TV-u, ne pretpostavljeni. Usluga van ove tri koja se pojavi u TMDB podacima prikazuje se kao dostupna, bez dugmeta.

### 4.5 Ključevi i podešavanja

#### FR-11: Ključeve unosi korisnik, svako svoje
TMDB i Anthropic ključ unosi korisnik na svom TV-u (Aleksandar svoje, drugi svoje, #186). Ključ nije u izvornom kodu, nije u git-u, nije u javnom repozitorijumu ni APK-u na GitHub-u, i ne može se pročitati iz APK-a koji neko drugi dobije. Mesto i način čuvanja bira Winston.
- Pretraga celog repozitorijuma (uključujući istoriju) ne nalazi nijedan ključ; svaki push ide tek posle `check-secrets`, uz GitHub secret scanning i push protection (#189, #190).
- Ključ se ne unosi preko „Type on phone“ (FR-16).
- Pre čuvanja ključ prolazi proveru oblika, da se nepotpun unos ne sačuva („Key looks incomplete. Paste it again.“, #199, #208).
- Unos ključa ne traži kucanje pedesetak znakova D-padom; ključ se može zalepiti (na primer sa telefona) ili uneti sa laptopa.
- Ekran nikad ne prikazuje ceo ključ.

**Prihvaćen preostali rizik (#047):** ključ je čitljiv samo onome ko ima fizički, adb ili root pristup baš tom TV-u. Za lični uređaj to je prihvatljivo, i isto važi za svakog drugog korisnika na njegovom TV-u. Ublaženje van aplikacije: poseban Anthropic workspace sa mesečnim spend limitom, koji podešava Aleksandar (preporuka, prenosi Boby).

#### FR-12: Jasna poruka kad ključ nedostaje
Kad ključ nije unet ili ne radi, aplikacija kaže koji ključ i šta da se uradi, umesto da se sruši.

#### FR-14: Mesečni limit za Claude u Settings
Aleksandar može u Settings aplikacije da podesi mesečni limit potrošnje za Claude i vidi koliko je potrošeno ovog meseca (#030).
- Podrazumevani limit je 5 USD; može se isključiti (Off) ili podesiti od 1 do 50 USD.
- Potrošnja se računa iz stvarne potrošnje koju API prijavi, ne iz procene.
- Kad je limit dostignut ili isključen, preporuke staju do prvog dana sledećeg meseca (ili do promene limita), a pretraga po naslovu radi dalje (FR-2), uz jednu rečenicu objašnjenja.
- Izbor Claude modela je podešavanje koje Aleksandar bira posle malog testa; nije deo ovog zahteva.

### 4.6 Izgled na TV-u

#### FR-18: Animirani splash sa zvukom — NOVO (izmena 2, #205, #206, #212)
Pri hladnom startu aplikacija prikazuje animirani splash od 4 s: perom se crta spartanska kaciga, otkriva se AGOGA, jedan zlatni odsjaj; prati ga kratak zvuk (pero, dubok udar na AGOGA, sjaj) sintetisan u kodu, bez preuzetih zvučnih fajlova (repo je javan, licence SFX paketa ne dozvoljavaju uvek redistribuciju, #213).
- OK preskače splash i utišava zvuk; taj pritisak ne stiže do prvog ekrana; D-pad se guta; Back radi kao inače.
- Samo pri hladnom startu (ne pri povratku iz pozadine ni promeni konfiguracije).
- Zvuk ide na media tok (prati jačinu TV-a), vrh oko -12 dBFS. Specifikacija: `docs/02-ux/BRAND.md` (Sally).

#### FR-19: Premium izgled — NOVO (izmena 2, #236, #237, #239)
Aplikacija izgleda kao premium TV proizvod, po Sallynom predlogu usvojenom u celini (`docs/02-ux/premium-predlog/PREDLOG.md`): veća skala slova (ništa ispod 14 sp), kartice bez teksta ispod plakata i panel fokusiranog naslova iznad reda, zlatni fokus `#E3C27A` sa sjajem umesto žutog, staklena traka upita preko kadra iz filma, hero ekran naslova sa kadrom iza teksta, Agoga paleta (zlatna samo kao akcenat).
- Bez nove biblioteke; jedini novi podatak je `backdrop_path` iz postojećih TMDB odgovora.
- Tačne vrednosti su u `docs/02-ux/DESIGN.md` posle Sallyne izmene; kad se PRD i DESIGN.md razlikuju u vrednosti, važi DESIGN.md.
- Ovo je **prvi** zadatak punog ciklusa (#239), pre otplate duga iz prototipa.

#### FR-15: Agoga logo na TV-u
Aplikacija nosi Agoga logo (Aleksandar, #129). Ime aplikacije ostaje TV Finder dok Aleksandar ne kaže drugačije (#130).
- Na početnom ekranu TV-a, u redu aplikacija, TV Finder ima baner sa Agoga logom; u listi aplikacija ima ikonu sa Agoga znakom.
- Koriste se samo zvanični fajlovi iz `docs/00-izvor/brand`, bez menjanja znaka (boja, proporcija, oblika); dozvoljeno je samo smanjenje i postavljanje na podlogu.
- Već prva instalacija na Aleksandrov TV nosi baner i ikonu.
- Da li i gde se logo pojavljuje u samoj aplikaciji, i kako izgledaju baner i ikona, određuje Sally (#131); logo u aplikaciji ne sme da smeta čitljivosti ni fokusu (NFR-1).

## 5. Šta ovo nije
- Nije komercijalni proizvod: kod je javan (MIT) i svako ga može koristiti sa svojim ključevima, ali nema korisničkih naloga, servera, prodaje, reklama, analitike ni objave na Google Play.
- Nije plejer: TV Finder ne pušta video, samo otvara aplikaciju usluge.
- Ne zaobilazi pretplate i ne nudi nelegalne izvore.
- Ne pokušava da zameni JustWatch na drugim uređajima (telefon, Samsung/LG, Roku); radi samo na Android TV-u.

## 6. Obim prve verzije (v1)

### 6.1 Ulazi u v1
- Pretraga upitom (FR-1) tastaturom i sa telefona preko QR-a (FR-16), i pretraga bez Claudea (FR-2).
- Preporuke sa razlogom, samo stvarni naslovi (FR-3, FR-4).
- Detalji i usluge za region iz vremenske zone, sa filterom „samo ono što se strimuje“ (FR-5, FR-6, FR-17).
- Prepoznavanje instaliranih usluga i pokretanje za Netflix i Max na naslovu, Max pretragu i Disney+ početni ekran, sa padom na početni ekran (FR-7 do FR-10).
- Ključevi van koda (FR-11, FR-12) i Settings sa mesečnim limitom (FR-14).
- Agoga logo na banneru i ikoni od prve instalacije (FR-15), animirani splash sa zvukom (FR-18) i premium izgled (FR-19).
- Upravljanje samo daljinskim (vidi §7).

### 6.2 Kasnije, ne u v1
- Glas u aplikaciji (FR-13, epik 3): odložen dok TV ili daljinski nemaju mikrofon (#228).
- Claude web-pretraga za Max linkove kad Wikidata nema ID (#233).
- Lokalne srpske usluge (EON, Arena Cloud, RTS Planeta, PTC Planeta): kasnije; EON je prvi na listi (#205).
- Pokretanje za druge usluge (Prime Video, Apple TV, SkyShowtime…): posle punog ciklusa (#205).
- Lista „za gledanje“, istorija, pamćenje ukusa za bolje preporuke.
- Plaćeni izvori podataka sa boljim pokretanjem na naslovu (Watchmode, JustWatch Partner API), samo ako besplatni put ne da prihvatljiv rezultat.
- Obaveštenja (novi nastavak serije, naslov stigao na uslugu).

## 7. Zahtevi koji važe za celu aplikaciju

- **NFR-1 TV i daljinski:** Sve se radi D-pad daljinskim (strelice, OK, nazad), bez miša i dodira; telefon je samo dodatni način unosa upita (FR-16), nikad jedini. Tekst je čitljiv sa kauča (oko 3 m). Detalje razrađuje Sally.
- **NFR-2 Brzina:** Prvi rezultati pretrage po naslovu (direktno iz TMDB-a) stižu za oko 3 s; Claude ih posle dopunjuje. Preporuke stižu za oko 8 s. Ako Claude ne odgovori u roku koji odredi arhitektura, aplikacija prelazi na pretragu po naslovu (FR-2). Dok traje, vidi se da se radi. Granica od 3 s ne važi za odgovor Claudea (#047). Proverljivo (Murat #070): na pravom TV-u, medijana pet merenja najviše 3,0 s od potvrde upita do prvog TMDB rezultata i najviše 8,0 s do prikaza predloga; meri se vremenom koje aplikacija sama prikazuje u Diagnostics.
- **NFR-3 Otpornost:** Bez interneta ili kad TMDB ne odgovori, aplikacija kaže šta nije u redu i ne ruši se.
- **NFR-4 Trošak:** Potrošnja Claude API-ja ima mesečnu granicu koju Aleksandar podešava u Settings, podrazumevano 5 USD (#030, FR-14). Nijedan poziv, ni probni, ne sme da pređe granicu. Model je podešavanje, podrazumevano Haiku 5.5 (#055): sa 5 USD to je nekoliko hiljada upita mesečno; sa Opus 5.5 oko 200 (#047, #059).
- **NFR-5 Uslovi TMDB-a:** Upotreba je nekomercijalna; aplikacija poštuje TMDB uslove, uključujući navođenje izvora podataka.
- **NFR-6 Instalacija:** Aplikacija se instalira direktno na TV (bez prodavnice, `adb install` ili APK sa GitHub-a) i radi na Androidu 9+ (`minSdk 28`); provereno na Aleksandrovom Philips 70PUS8505, Android 12.
- **NFR-7 Jezik:** Interfejs je na engleskom (#033), uključujući razloge preporuka. Upiti su dvojezični: diktiranje sa telefona često na srpskom, tastatura uglavnom na engleskom. Claude sistemski prompt ne sme da pretpostavlja Srbiju kad region nije RS (dug iz prototipa, priča 5.6).
- **NFR-8 Provera na uređaju (izmena 2, pouka #218):** Svaka funkcija koja zavisi od spoljnog servisa ili druge aplikacije (TMDB, Anthropic, Wikidata, pokretanje usluga, QR unos) nije gotova dok se ishod ne vidi na pravom TV-u sa release buildom. Za dijagnostiku na uređaju dozvoljeno je samo privremeno označeno logovanje iza debug zastavice, nikad ključ, zaglavlje ni telo sa ključem, i uklanja se pre sledećeg izdanja (Murat, test-plan §12).
- **NFR-9 Javni repozitorijum (izmena 2, #186-#190):** U git ne idu ključevi, lični podaci, snimci ekrana TV-a sa ličnim sadržajem ni tuđi posteri i logotipi; svaki push posle `check-secrets`.

## 8. Otvorena pitanja i rizici

Odgovoreno 2026-12-17: otvaranje na početnom ekranu je prihvatljivo (#013); usluge su Netflix, Max, Disney+ (#014); unos glasom na srpskom i tastaturom uglavnom na engleskom (#015); limit u Settings, podrazumevano 5 USD (#030); interfejs na engleskom (#033). Preostalo ne blokira priče; do odgovora važe pretpostavke iz §9.

1. ~~Da li je region za dostupnost RS (FR-6).~~ Rešeno: region iz vremenske zone (FR-17, #203).
2. ~~Tačan model Philips TV-a i verzija Androida (NFR-6).~~ Rešeno: Philips 70PUS8505, Android 12 (#164).
3. ~~Da li prikazivati iznajmljivanje i kupovinu.~~ Rešeno: rezultati podrazumevano samo strimovanje; rent/buy samo na ekranu naslova (FR-17).
4. Izbor Claude modela — odlučeno: podrazumevano Haiku 5.5 (Aleksandar #055), Opus 5.5 ostaje izbor u podešavanjima; slepi test na 20 upita potvrđuje izbor kad aplikacija proradi (#056).

**Rizik R-1, srpski govor (FR-13, #047):** ZATVOREN odlukom #228. TV i daljinski nemaju mikrofon; glas je odložen, a diktiranje ide preko telefona (FR-16).

**Rizik R-2, kućna mreža (FR-16):** ruter sa izolacijom klijenata blokira telefon → TV. Na Aleksandrovoj mreži radi (#232); za druge korisnike README to navodi, a tastatura na TV-u ostaje.

**Rizik R-3, spoljni izvori ID-jeva (FR-9):** Wikidata pravila (User-Agent, limiti) i pokrivenost P1874/P8298 nisu pod našom kontrolom; najlošiji ishod je pretraga ili početni ekran usluge, nikad greška (FR-9).

**Rizik R-4, prototip dug (#188):** sve od 0.2-proto do 0.8-pilot je rađeno bez Recenzenta i Muratovih gate-ova. Dok epik 5 („Dug iz prototipa“) nije zatvoren, 0.8-pilot je pilot, ne v1.

## 9. Pretpostavke

- §4.2 FR-3 — 3 do 10 preporuka po upitu (UX bira 3 do 6).
- §4.3 FR-17 — vremenska zona TV-a dobro pokazuje zemlju korisnika (VPN i putovanja ne menjaju zonu; to je prihvatljivo).
- Bez naloga, bez sinhronizacije, instalacija direktno na TV; svaki TV ima svoje ključeve i svoj limit.

## 10. Kako znamo da radi

Uspeh za ličnu aplikaciju: posle dve nedelje Aleksandar uveče prvo otvara TV Finder, a ne aplikacije usluga jednu po jednu.
- **SM-1 (telefon, izmena 2):** Od otvaranja TV Findera do pokrenute aplikacije usluge za poznati naslov izdiktiran na telefonu preko „Type on phone“: oko 30 sekundi, uključujući skeniranje QR-a. Proverava FR-16, FR-8, FR-9. (Ranije: glas u aplikaciji, FR-13, odložen.)
- **SM-1b (tastatura):** Isto, kucanjem na ekranskoj tastaturi: oko 45 sekundi; broj pritisaka se ne meri, jer kucanje D-padom košta tri do četiri pritiska po slovu (#029). Proverava FR-1, FR-8, FR-9.
- **SM-2:** Po usluzi i za uzorak od najmanje pet naslova zna se i proverom na TV-u potvrđeno je da li radi pokretanje na naslovu (#047). Proverava FR-9, FR-10.
- **SM-C1 (ne optimizovati):** broj preporuka i dužina razloga. Više teksta na TV-u je gore, ne bolje; protivteža za FR-3.
