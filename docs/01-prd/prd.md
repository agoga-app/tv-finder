---
title: TV Finder
status: final
created: 2026-12-17
updated: 2026-12-17
author: John (PM)
---

# PRD: TV Finder

## 0. Svrha dokumenta

Ovaj PRD je ulaz za Sally (UX), Winstona (arhitektura) i kasnije za Johnove epike i priče. Napisan je iz Aleksandrovog razgovora sa Grokom (`docs/00-izvor/grok-razgovor.md`) i njegovih odluka (`docs/00-izvor/odluke-aleksandra.md`). Aplikacija je lična: jedan korisnik, jedan TV, bez prodaje. Zato nema tržišnih ni poslovnih odeljaka. Zahtevi su grupisani po funkcijama, sa globalno numerisanim FR-ovima. Pretpostavke su u tekstu označene sa `[PRETPOSTAVKA]` i skupljene u §9. Aleksandrovi odgovori od 2026-12-17 (#013–#015, #030, #033) i rešena neslaganja Sally (#029) i Winstona (#047) su uneti; odluke su u `docs/00-izvor/odluke-aleksandra.md`. Tehnička rešenja ovde nisu; tehničke napomene za arhitektu su u `addendum.md`.

## 1. Vizija

Aleksandar uveče sedne ispred TV-a i zna samo otprilike šta hoće da gleda: konkretan naslov, ili „nešto kao Dark, ali kraće“. Danas mora da otvara Netflix, pa Max, pa Disney+, i u svakom da kuca daljinskim. TV Finder je jedno mesto za to pitanje. On kaže šta traži, glasom ili tastaturom, svojim rečima; aplikacija razume upit, nađe naslove ili predloži nekoliko sa kratkim razlogom, pokaže na kojoj usluzi je svaki naslov dostupan u Srbiji, i jednim klikom otvori pravu aplikaciju, po mogućstvu odmah na tom naslovu.

Vrednost nije u katalogu (to već postoji: TMDB, JustWatch), nego u tome što je sve skupljeno na TV-u, upravlja se daljinskim, i razume obične rečenice.

## 2. Korisnik

### 2.1 Poslovi koje aplikacija obavlja
- Naći gde mogu da gledam naslov koji već znam, bez obilaska aplikacija jednu po jednu.
- Dobiti predlog šta da gledam kad znam samo raspoloženje ili sličan naslov, sa razlogom zašto baš to.
- Odmah pokrenuti gledanje u aplikaciji koju već imam i plaćam.

### 2.2 Ko nije korisnik
Niko drugi. Nema naloga, više profila, drugih uređaja ni objave u prodavnici aplikacija.

### 2.3 Ključna korisnička putovanja

- **UJ-1. Aleksandar zna naslov.** Seda uveče, otvara TV Finder sa početnog ekrana TV-a, otkuca na tastaturi „Shogun“. Vidi naslov sa posterom i godinom, ulazi u detalje, vidi da je na Disney+ i da je ta aplikacija instalirana. Pritisne „Open Disney+“; TV Finder mu krupno pokaže naziv koji da potraži, pa se Disney+ otvori na svom početnom ekranu (u v1 Max i Disney+ ne otvaraju naslov direktno, #013, #047). Da je naslov na Netflixu, dugme bi bilo „Watch on Netflix“ i Netflix bi se, kad je to moguće, otvorio pravo na naslovu.
- **UJ-2. Aleksandar zna samo raspoloženje.** Pritisne dugme za glas i kaže na srpskom „nešto kao Dark, ali kraće, može i film“. Vidi izgovoreni tekst kao upit. Dobije nekoliko predloga, uz svaki jednu rečenicu zašto. Izabere jedan, vidi platforme, pokrene gledanje kao u UJ-1.
- **UJ-3. Naslov nije dostupan kod njega.** Naslov je u Srbiji samo na usluzi koju nema instaliranu, ili ga nema ni na jednoj. Aplikacija to jasno kaže i ne nudi dugme koje ne radi.

## 3. Rečnik

- **Upit** — ono što Aleksandar traži (naslov ili opis želje), uneto **glasom** (najčešće srpski) ili **tastaturom** (najčešće engleski). Glasovni upit se pre obrade pretvara u tekst koji Aleksandar vidi.
- **Naslov** — film ili serija iz TMDB-a.
- **Preporuka** — naslov koji je predložio Claude, uz **razlog** (jedna kratka rečenica). Preporuka se prikazuje samo ako postoji kao naslov u TMDB-u.
- **Usluga** — streaming servis (u v1: Netflix, Max, Disney+) na kojem je naslov dostupan u regionu RS, po TMDB „watch providers“ podacima.
- **Način dostupnosti** — pretplata, iznajmljivanje ili kupovina.
- **Aplikacija usluge** — Android aplikacija te usluge na TV-u.
- **Instalirana usluga** — usluga čija je aplikacija instalirana na Aleksandrovom TV-u.
- **Pokretanje** — otvaranje aplikacije usluge iz TV Findera. **Pokretanje na naslovu** otvara baš taj naslov; **pokretanje na početku** otvara samo početni ekran aplikacije usluge.

## 4. Funkcije

### 4.1 Pretraga
**Opis:** Aleksandar unosi upit glasom ili tastaturom. Claude ga tumači: ako je to naslov, pretraga ide na taj naslov; ako je opis želje, prelazi se na preporuke (§4.2). Rezultati su naslovi sa posterom, nazivom, godinom i oznakom film/serija. Ostvaruje UJ-1, UJ-2.

#### FR-1: Pretraga upitom običnim rečima
Aleksandar može da unese upit na srpskom ili engleskom i dobije listu naslova koji mu odgovaraju. Ostvaruje UJ-1.
- Upit „Shogun“ vraća seriju Shōgun (2024) među prva tri rezultata.
- Upit sa greškom u kucanju ili na srpskom („kuća od papira“) vraća traženi naslov među prvih pet.
- Svaki rezultat ima poster (ili zamenu kad postera nema), naziv, godinu i oznaku film/serija.

#### FR-13: Glasovni upit na srpskom
Aleksandar može da izgovori upit na srpskom (daljinskim, bez tastature) i dobije isti ishod kao da ga je otkucao. Ostvaruje UJ-2. (Odluka #015.)
- Izgovoreni upit „nešto kao Dark, ali kraće“ prikazuje se kao tekst pre ili tokom obrade, da Aleksandar vidi šta je aplikacija čula.
- Strani naslov izgovoren u srpskoj rečenici („pusti mi Stranger Things“) i dalje nalazi taj naslov.
- Kad govor nije prepoznat, Aleksandar dobija kratku poruku i može odmah da ponovi ili pređe na tastaturu.
- Tastatura ostaje ravnopravan način unosa; upiti otkucani na engleskom rade jednako kao srpski.

**Napomena:** Kako se srpski govor pretvara u tekst na Android TV-u (ugrađeno prepoznavanje TV-a ili nešto drugo) odlučuje Winston. Ako srpski na tom TV-u ne radi pouzdano, to je rizik koji Winston vraća PM-u, ne tiho rešenje.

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
**Opis:** Ekran naslova pokazuje osnovne podatke i gde se naslov može gledati u Srbiji. Ostvaruje UJ-1, UJ-3.

#### FR-5: Detalji naslova
Aleksandar može da otvori naslov i vidi poster, naziv, godinu, kratak opis, a za seriju broj sezona.

#### FR-6: Usluge za region RS
Ekran naslova pokazuje usluge na kojima je naslov dostupan u regionu RS, odvojeno po načinu dostupnosti; pretplata je prva. `[PRETPOSTAVKA: region je RS]`
- Naslov koji u RS nema nijednu uslugu prikazuje jasnu poruku „nije dostupno u Srbiji“, bez dugmadi za pokretanje. Ostvaruje UJ-3.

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
- Za svaku podržanu uslugu zabeleženo je (i proverom na TV-u potvrđeno) da li pokretanje na naslovu uopšte može da radi. Za uslugu kod koje to zavisi i od naslova (u v1 Netflix), provera se radi na uzorku od najmanje pet naslova. Max i Disney+ su u v1 pokretanje na početku dok provera na TV-u ne pokaže drugačije (#047).
- Ishod (na naslovu ili na početku) je poznat pre nego što se dugme prikaže, pa dugme i tekst uz njega odgovaraju onome što će se desiti.

**Napomena:** TMDB kaže na kojoj usluzi je naslov, ali ne daje identifikator naslova unutar te usluge. Kako se do pokretanja na naslovu dolazi, odlučuje Winston; PRD traži samo ishod iz FR-9.

#### FR-10: Spisak podržanih usluga proveren na TV-u
Prva verzija podržava tačno tri usluge koje Aleksandar ima: Netflix, Max i Disney+ (#014). Nazivi Android paketa za njih su provereni na samom Philips TV-u, ne pretpostavljeni. Usluga van ove tri koja se pojavi u TMDB podacima prikazuje se kao dostupna, bez dugmeta.

### 4.5 Ključevi i podešavanja

#### FR-11: Ključeve unosi samo Aleksandar
TMDB i Anthropic ključ unosi Aleksandar. Ključ nije u izvornom kodu, nije u git-u i ne može se pročitati iz APK-a koji neko drugi dobije. Mesto i način čuvanja bira Winston.
- Pretraga celog repozitorijuma (uključujući istoriju) ne nalazi nijedan ključ.
- Unos ključa ne traži kucanje pedesetak znakova D-padom; ključ se može zalepiti (na primer sa telefona) ili uneti sa laptopa.
- Ekran nikad ne prikazuje ceo ključ.

**Prihvaćen preostali rizik (#047):** ključ je čitljiv samo onome ko ima fizički, adb ili root pristup baš tom TV-u. Za lični uređaj to je prihvatljivo. Ublaženje van aplikacije: poseban Anthropic workspace sa mesečnim spend limitom, koji podešava Aleksandar (preporuka, prenosi Boby).

#### FR-12: Jasna poruka kad ključ nedostaje
Kad ključ nije unet ili ne radi, aplikacija kaže koji ključ i šta da se uradi, umesto da se sruši.

#### FR-14: Mesečni limit za Claude u Settings
Aleksandar može u Settings aplikacije da podesi mesečni limit potrošnje za Claude i vidi koliko je potrošeno ovog meseca (#030).
- Podrazumevani limit je 5 USD; može se isključiti (Off) ili podesiti od 1 do 50 USD.
- Potrošnja se računa iz stvarne potrošnje koju API prijavi, ne iz procene.
- Kad je limit dostignut ili isključen, preporuke staju do prvog dana sledećeg meseca (ili do promene limita), a pretraga po naslovu radi dalje (FR-2), uz jednu rečenicu objašnjenja.
- Izbor Claude modela je podešavanje koje Aleksandar bira posle malog testa; nije deo ovog zahteva.

### 4.6 Izgled na TV-u

#### FR-15: Agoga logo na TV-u
Aplikacija nosi Agoga logo (Aleksandar, #129). Ime aplikacije ostaje TV Finder dok Aleksandar ne kaže drugačije (#130).
- Na početnom ekranu TV-a, u redu aplikacija, TV Finder ima baner sa Agoga logom; u listi aplikacija ima ikonu sa Agoga znakom.
- Koriste se samo zvanični fajlovi iz `docs/00-izvor/brand`, bez menjanja znaka (boja, proporcija, oblika); dozvoljeno je samo smanjenje i postavljanje na podlogu.
- Već prva instalacija na Aleksandrov TV nosi baner i ikonu.
- Da li i gde se logo pojavljuje u samoj aplikaciji, i kako izgledaju baner i ikona, određuje Sally (#131); logo u aplikaciji ne sme da smeta čitljivosti ni fokusu (NFR-1).

## 5. Šta ovo nije
- Nije proizvod: nema korisničkih naloga, prodaje, reklama, analitike ni objave na Google Play.
- Nije plejer: TV Finder ne pušta video, samo otvara aplikaciju usluge.
- Ne zaobilazi pretplate i ne nudi nelegalne izvore.
- Ne pokušava da zameni JustWatch za druge ljude ni na drugim uređajima (telefon, Samsung/LG, Roku).

## 6. Obim prve verzije (v1)

### 6.1 Ulazi u v1
- Pretraga upitom (FR-1), glasom na srpskom i tastaturom (FR-13), i pretraga bez Claudea (FR-2).
- Preporuke sa razlogom, samo stvarni naslovi (FR-3, FR-4).
- Detalji i usluge za RS (FR-5, FR-6).
- Prepoznavanje instaliranih usluga i pokretanje za Netflix, Max i Disney+, sa padom na početni ekran (FR-7 do FR-10).
- Ključevi van koda (FR-11, FR-12) i Settings sa mesečnim limitom (FR-14).
- Agoga logo na banneru i ikoni od prve instalacije (FR-15).
- Upravljanje samo daljinskim (vidi §7).

### 6.2 Kasnije, ne u v1
- Lokalne srpske usluge (EON, Arena Cloud, RTS Planeta, PTC Planeta): Aleksandar ih nije naveo među uslugama koje koristi (#014). Kasnije.
- Pokretanje za druge usluge (Prime Video, SkyShowtime…): kasnije, ako ih Aleksandar uzme.
- Lista „za gledanje“, istorija, pamćenje ukusa za bolje preporuke.
- Plaćeni izvori podataka sa boljim pokretanjem na naslovu (Watchmode, JustWatch Partner API), samo ako besplatni put ne da prihvatljiv rezultat.
- Obaveštenja (novi nastavak serije, naslov stigao na uslugu).

## 7. Zahtevi koji važe za celu aplikaciju

- **NFR-1 TV i daljinski:** Sve se radi D-pad daljinskim (strelice, OK, nazad) i dugmetom/mikrofonom za glas, bez miša i dodira. Tekst je čitljiv sa kauča (oko 3 m). Detalje razrađuje Sally.
- **NFR-2 Brzina:** Prvi rezultati pretrage po naslovu (direktno iz TMDB-a) stižu za oko 3 s; Claude ih posle dopunjuje. Preporuke stižu za oko 8 s. Ako Claude ne odgovori u roku koji odredi arhitektura, aplikacija prelazi na pretragu po naslovu (FR-2). Dok traje, vidi se da se radi. Granica od 3 s ne važi za odgovor Claudea (#047). Proverljivo (Murat #070): na pravom TV-u, medijana pet merenja najviše 3,0 s od potvrde upita do prvog TMDB rezultata i najviše 8,0 s do prikaza predloga; meri se vremenom koje aplikacija sama prikazuje u Diagnostics.
- **NFR-3 Otpornost:** Bez interneta ili kad TMDB ne odgovori, aplikacija kaže šta nije u redu i ne ruši se.
- **NFR-4 Trošak:** Potrošnja Claude API-ja ima mesečnu granicu koju Aleksandar podešava u Settings, podrazumevano 5 USD (#030, FR-14). Nijedan poziv, ni probni, ne sme da pređe granicu. Model je podešavanje, podrazumevano Haiku 5.5 (#055): sa 5 USD to je nekoliko hiljada upita mesečno; sa Opus 5.5 oko 200 (#047, #059).
- **NFR-5 Uslovi TMDB-a:** Upotreba je nekomercijalna; aplikacija poštuje TMDB uslove, uključujući navođenje izvora podataka.
- **NFR-6 Instalacija:** Aplikacija se instalira direktno na njegov TV (bez prodavnice) i radi na Android verziji tog TV-a. `[PRETPOSTAVKA: TV ima Android TV 11 ili noviji; Boby proverava model i verziju]`
- **NFR-7 Jezik:** Interfejs je na engleskom (#033), uključujući razloge preporuka. Upiti su dvojezični: glas na srpskom, tastatura uglavnom na engleskom.

## 8. Otvorena pitanja i rizici

Odgovoreno 2026-12-17: otvaranje na početnom ekranu je prihvatljivo (#013); usluge su Netflix, Max, Disney+ (#014); unos glasom na srpskom i tastaturom uglavnom na engleskom (#015); limit u Settings, podrazumevano 5 USD (#030); interfejs na engleskom (#033). Preostalo ne blokira priče; do odgovora važe pretpostavke iz §9.

1. Da li je region za dostupnost RS (FR-6).
2. Tačan model Philips TV-a i verzija Androida (NFR-6) — proverava Boby (provera T1).
3. Da li prikazivati iznajmljivanje i kupovinu, ili samo pretplatu (FR-6).
4. Izbor Claude modela — odlučeno: podrazumevano Haiku 5.5 (Aleksandar #055), Opus 5.5 ostaje izbor u podešavanjima; slepi test na 20 upita potvrđuje izbor kad aplikacija proradi (#056).

**Rizik R-1, srpski govor (FR-13, #047):** nije provereno da prepoznavanje govora na Philips TV-u radi za srpski. Prvo se proverava na TV-u (dijagnostika, pre priča za glas). Ako ne radi, glas se ne izbacuje tiho: John to iznosi Aleksandru kao odluku, a do tada važe tastatura i glasovno kucanje na telefonu.

## 9. Pretpostavke

- §4.2 FR-3 — 3 do 10 preporuka po upitu (UX bira 3 do 6).
- §4.3 FR-6 — region dostupnosti je RS; prikazuju se pretplata, iznajmljivanje i kupovina, pretplata prva.
- §7 NFR-6 — TV ima Android TV 11 ili noviji.
- Jedan uređaj, bez naloga, bez sinhronizacije, instalacija direktno na TV.

## 10. Kako znamo da radi

Uspeh za ličnu aplikaciju: posle dve nedelje Aleksandar uveče prvo otvara TV Finder, a ne aplikacije usluga jednu po jednu.
- **SM-1 (glas):** Od otvaranja TV Findera do pokrenute aplikacije usluge za poznati naslov izgovoren glasom: najviše desetak pritisaka daljinskog i oko 30 sekundi. Proverava FR-13, FR-8, FR-9.
- **SM-1b (tastatura):** Isto, kucanjem na ekranskoj tastaturi: oko 45 sekundi; broj pritisaka se ne meri, jer kucanje D-padom košta tri do četiri pritiska po slovu (#029). Proverava FR-1, FR-8, FR-9.
- **SM-2:** Po usluzi i za uzorak od najmanje pet naslova zna se i proverom na TV-u potvrđeno je da li radi pokretanje na naslovu (#047). Proverava FR-9, FR-10.
- **SM-C1 (ne optimizovati):** broj preporuka i dužina razloga. Više teksta na TV-u je gore, ne bolje; protivteža za FR-3.
