---
title: TV Finder
status: draft
created: 2026-12-17
updated: 2026-12-17
author: John (PM)
---

# PRD: TV Finder

## 0. Svrha dokumenta

Ovaj PRD je ulaz za Sally (UX), Winstona (arhitektura) i kasnije za Johnove epike i priče. Napisan je iz Aleksandrovog razgovora sa Grokom (`docs/00-izvor/grok-razgovor.md`) i njegovih odluka (`docs/00-izvor/odluke-aleksandra.md`). Aplikacija je lična: jedan korisnik, jedan TV, bez prodaje. Zato nema tržišnih ni poslovnih odeljaka. Zahtevi su grupisani po funkcijama, sa globalno numerisanim FR-ovima. Pretpostavke su u tekstu označene sa `[PRETPOSTAVKA]` i skupljene u §9. Tehnička rešenja ovde nisu; tehničke napomene za arhitektu su u `addendum.md`.

## 1. Vizija

Aleksandar uveče sedne ispred TV-a i zna samo otprilike šta hoće da gleda: konkretan naslov, ili „nešto kao Dark, ali kraće“. Danas mora da otvara Netflix, pa Disney+, pa Max, i u svakom da kuca daljinskim. TV Finder je jedno mesto za to pitanje. On kaže šta traži, svojim rečima; aplikacija razume upit, nađe naslove ili predloži nekoliko sa kratkim razlogom, pokaže na kojoj usluzi je svaki naslov dostupan u Srbiji, i jednim klikom otvori pravu aplikaciju, po mogućstvu odmah na tom naslovu.

Vrednost nije u katalogu (to već postoji: TMDB, JustWatch), nego u tome što je sve skupljeno na TV-u, upravlja se daljinskim, i razume obične rečenice.

## 2. Korisnik

### 2.1 Poslovi koje aplikacija obavlja
- Naći gde mogu da gledam naslov koji već znam, bez obilaska aplikacija jednu po jednu.
- Dobiti predlog šta da gledam kad znam samo raspoloženje ili sličan naslov, sa razlogom zašto baš to.
- Odmah pokrenuti gledanje u aplikaciji koju već imam i plaćam.

### 2.2 Ko nije korisnik
Niko drugi. Nema naloga, više profila, drugih uređaja ni objave u prodavnici aplikacija.

### 2.3 Ključna korisnička putovanja

- **UJ-1. Aleksandar zna naslov.** Seda uveče, otvara TV Finder sa početnog ekrana TV-a, unosi „Shogun“. Vidi naslov sa posterom i godinom, ulazi u detalje, vidi da je na Disney+ i da je ta aplikacija instalirana. Pritisne „Gledaj na Disney+“ i Disney+ se otvori na seriji. **Ivični slučaj:** ako za tu uslugu ne može da se otvori baš taj naslov, otvara se aplikacija na početnom ekranu, a TV Finder mu pre toga jasno kaže koji naslov da potraži.
- **UJ-2. Aleksandar zna samo raspoloženje.** Unese „nešto kao Dark, ali kraće, može i film“. Dobije nekoliko predloga, uz svaki jednu rečenicu zašto. Izabere jedan, vidi platforme, pokrene gledanje kao u UJ-1.
- **UJ-3. Naslov nije dostupan kod njega.** Naslov je u Srbiji samo na usluzi koju nema instaliranu, ili ga nema ni na jednoj. Aplikacija to jasno kaže i ne nudi dugme koje ne radi.

## 3. Rečnik

- **Upit** — tekst koji Aleksandar unese (naslov ili opis želje), na srpskom ili engleskom.
- **Naslov** — film ili serija iz TMDB-a.
- **Preporuka** — naslov koji je predložio Claude, uz **razlog** (jedna kratka rečenica). Preporuka se prikazuje samo ako postoji kao naslov u TMDB-u.
- **Usluga** — streaming servis (Netflix, Disney+, Max, Prime Video, SkyShowtime…) na kojoj je naslov dostupan u regionu RS, po TMDB „watch providers“ podacima.
- **Način dostupnosti** — pretplata, iznajmljivanje ili kupovina.
- **Aplikacija usluge** — Android aplikacija te usluge na TV-u.
- **Instalirana usluga** — usluga čija je aplikacija instalirana na Aleksandrovom TV-u.
- **Pokretanje** — otvaranje aplikacije usluge iz TV Findera. **Pokretanje na naslovu** otvara baš taj naslov; **pokretanje na početku** otvara samo početni ekran aplikacije usluge.

## 4. Funkcije

### 4.1 Pretraga
**Opis:** Aleksandar unosi upit. Claude ga tumači: ako je to naslov, pretraga ide na taj naslov; ako je opis želje, prelazi se na preporuke (§4.2). Rezultati su naslovi sa posterom, nazivom, godinom i oznakom film/serija. Ostvaruje UJ-1.

#### FR-1: Pretraga upitom običnim rečima
Aleksandar može da unese upit na srpskom ili engleskom i dobije listu naslova koji mu odgovaraju. Ostvaruje UJ-1.
- Upit „Shogun“ vraća seriju Shōgun (2024) među prva tri rezultata.
- Upit sa greškom u kucanju ili na srpskom („kuća od papira“) vraća traženi naslov među prvih pet.
- Svaki rezultat ima poster (ili zamenu kad postera nema), naziv, godinu i oznaku film/serija.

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
**Opis:** Aplikacija zna koje usluge su instalirane na TV-u i nudi pokretanje samo za njih. Ovo je srž proizvoda i najveći rizik (vidi §8, pitanje 1).

#### FR-7: Prepoznavanje instaliranih usluga
Aplikacija prepoznaje koje su od podržanih usluga instalirane na Aleksandrovom TV-u, na Android verziji koju taj TV ima (Android 11 i novije ograničavaju vidljivost drugih aplikacija; to mora da radi i tamo).
- Na stvarnom Philips TV-u, za svaku podržanu uslugu, oznaka „instalirano“ odgovara stvarnom stanju.

#### FR-8: Dugme za pokretanje
Za svaku instaliranu uslugu na kojoj je naslov dostupan, ekran naslova nudi dugme „Gledaj na {usluga}“. Za uslugu koja nije instalirana prikazuje se da je naslov tamo, ali bez dugmeta. Ostvaruje UJ-1, UJ-3.

#### FR-9: Pokretanje na naslovu, sa sigurnim padom na početak
Pritisak na dugme radi pokretanje na naslovu kad je to za tu uslugu moguće. Kad nije, radi pokretanje na početku, a TV Finder pre toga prikaže naziv naslova koji treba potražiti u toj aplikaciji.
- Dugme nikad ne završava greškom ni praznim ekranom: najlošiji ishod je pokretanje na početku.
- Za svaku podržanu uslugu zabeleženo je (i proverom na TV-u potvrđeno) da li radi pokretanje na naslovu ili samo na početku.

**Napomena:** TMDB kaže na kojoj usluzi je naslov, ali ne daje identifikator naslova unutar te usluge. Kako se do pokretanja na naslovu dolazi, odlučuje Winston; PRD traži samo ishod iz FR-9.

#### FR-10: Spisak podržanih usluga proveren na TV-u
Prva verzija podržava usluge koje su dostupne u Srbiji i koje Aleksandar ima na TV-u. Nazivi Android paketa za te usluge su provereni na samom Philips TV-u, ne pretpostavljeni. `[PRETPOSTAVKA dok Aleksandar ne odgovori na pitanje 2: Netflix, Disney+, Max, Prime Video, SkyShowtime]`

### 4.5 Ključevi i podešavanja

#### FR-11: Ključeve unosi samo Aleksandar
TMDB i Anthropic ključ unosi Aleksandar. Ključ nije u izvornom kodu, nije u git-u i ne može se pročitati iz APK-a koji neko drugi dobije. Mesto i način čuvanja bira Winston.
- Pretraga celog repozitorijuma (uključujući istoriju) ne nalazi nijedan ključ.

#### FR-12: Jasna poruka kad ključ nedostaje
Kad ključ nije unet ili ne radi, aplikacija kaže koji ključ i šta da se uradi, umesto da se sruši.

## 5. Šta ovo nije
- Nije proizvod: nema korisničkih naloga, prodaje, reklama, analitike ni objave na Google Play.
- Nije plejer: TV Finder ne pušta video, samo otvara aplikaciju usluge.
- Ne zaobilazi pretplate i ne nudi nelegalne izvore.
- Ne pokušava da zameni JustWatch za druge ljude ni na drugim uređajima (telefon, Samsung/LG, Roku).

## 6. Obim prve verzije (v1)

### 6.1 Ulazi u v1
- Pretraga upitom (FR-1) i pretraga bez Claudea (FR-2).
- Preporuke sa razlogom, samo stvarni naslovi (FR-3, FR-4).
- Detalji i usluge za RS (FR-5, FR-6).
- Prepoznavanje instaliranih usluga i pokretanje, sa padom na početak (FR-7 do FR-10).
- Ključevi van koda (FR-11, FR-12).
- Upravljanje samo daljinskim (vidi §7).

### 6.2 Kasnije, ne u v1
- Lokalne srpske usluge (EON, Arena Cloud, RTS Planeta, PTC Planeta): izvor ih pominje samo kao slabost JustWatcha, Aleksandar ih nije tražio; TMDB ih verovatno slabo pokriva. Otvoreno pitanje, ne v1.
- Lista „za gledanje“, istorija, pamćenje ukusa za bolje preporuke.
- Glasovni unos upita, ako se ne pokaže da je neophodan već u v1 (pitanje 3).
- Plaćeni izvori podataka sa boljim pokretanjem na naslovu (Watchmode, JustWatch Partner API), samo ako besplatni put ne da prihvatljiv rezultat.
- Obaveštenja (novi nastavak serije, naslov stigao na uslugu).

## 7. Zahtevi koji važe za celu aplikaciju

- **NFR-1 TV i daljinski:** Sve se radi D-pad daljinskim (strelice, OK, nazad), bez miša i dodira. Tekst je čitljiv sa kauča (oko 3 m). Detalje razrađuje Sally.
- **NFR-2 Brzina:** Rezultati pretrage za naslov stižu za oko 3 s, preporuke za oko 8 s; dok traje, vidi se da se radi. `[PRETPOSTAVKA: granice su orijentacione, potvrđuje ih test na TV-u]`
- **NFR-3 Otpornost:** Bez interneta ili kad TMDB ne odgovori, aplikacija kaže šta nije u redu i ne ruši se.
- **NFR-4 Trošak:** Potrošnja Claude API-ja ostaje mala za ličnu upotrebu i ima gornju granicu koju Aleksandar može da postavi. `[PRETPOSTAVKA: mesečni limit određuje Aleksandar; predlog do 5 USD]`
- **NFR-5 Uslovi TMDB-a:** Upotreba je nekomercijalna; aplikacija poštuje TMDB uslove, uključujući navođenje izvora podataka.
- **NFR-6 Instalacija:** Aplikacija se instalira direktno na njegov TV (bez prodavnice) i radi na Android verziji tog TV-a. `[PRETPOSTAVKA: TV ima Android TV 11 ili noviji; Boby proverava model i verziju]`

## 8. Otvorena pitanja

Prva tri idu Aleksandru odmah (preko Bobyja). Ostala su u v1 pokrivena pretpostavkama.

1. **Pokretanje na početku umesto na naslovu.** Ako se za neku uslugu ne može otvoriti baš izabrani naslov, nego samo početni ekran aplikacije, da li je to za prvu verziju prihvatljivo? *(Odlučuje šta je uspeh v1 i koliko Winston sme da uloži u FR-9.)*
2. **Koje usluge stvarno koristi.** Koje streaming usluge plaća i ima na Philips TV-u, i da li mu je neka lokalna (EON, Arena Cloud, RTS Planeta) bitna već u prvoj verziji? *(Odlučuje FR-10 i da li lokalne usluge ostaju „kasnije“.)*
3. **Kako unosi upit.** Da li će upite kucati daljinskim na ekranskoj tastaturi ili bi ih izgovarao u mikrofon daljinskog, i na kom jeziku najčešće? *(Odlučuje Sallyjev glavni ekran i da li je glasovni unos u v1.)*
4. Mesečni limit za Claude API (NFR-4).
5. Da li je region za dostupnost RS (FR-6).
6. Tačan model Philips TV-a i verzija Androida (NFR-6) — Boby može da proveri sa Aleksandrom.
7. Da li prikazivati iznajmljivanje i kupovinu, ili samo pretplatu (FR-6).
8. Jezik interfejsa: srpski ili engleski.

## 9. Pretpostavke

- §4.2 FR-3 — 3 do 10 preporuka po upitu.
- §4.3 FR-6 — region dostupnosti je RS; prikazuju se pretplata, iznajmljivanje i kupovina, pretplata prva.
- §4.4 FR-10 — podržane usluge u v1: Netflix, Disney+, Max, Prime Video, SkyShowtime. Hulu ispada jer nije dostupan u Srbiji.
- §6.2 — lokalne srpske usluge su kasnije, ne v1.
- §6.2 — unos upita u v1 je tekstom preko ekranske tastature; glas je kasnije.
- §7 NFR-2 — orijentacione granice brzine 3 s / 8 s.
- §7 NFR-4 — mesečni limit za Claude do 5 USD.
- §7 NFR-6 — TV ima Android TV 11 ili noviji.
- Interfejs je na srpskom (latinica); upiti mogu biti na srpskom ili engleskom.
- Jedan uređaj, bez naloga, bez sinhronizacije, instalacija direktno na TV.

## 10. Kako znamo da radi

Uspeh za ličnu aplikaciju: posle dve nedelje Aleksandar uveče prvo otvara TV Finder, a ne aplikacije usluga jednu po jednu.
- **SM-1:** Od otvaranja TV Findera do pokrenute aplikacije usluge za poznati naslov: najviše oko 30 sekundi i desetak pritisaka daljinskog. Proverava FR-1, FR-8, FR-9.
- **SM-2:** Za svaku podržanu uslugu zna se i proverom na TV-u potvrđeno je da li radi pokretanje na naslovu. Proverava FR-9, FR-10.
- **SM-C1 (ne optimizovati):** broj preporuka i dužina razloga. Više teksta na TV-u je gore, ne bolje; protivteža za FR-3.
