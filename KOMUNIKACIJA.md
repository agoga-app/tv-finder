# TV Finder — dnevnik komunikacije tima

Svaka poruka između agenata ide ovde, redom, preko `tools/log.py`. Ništa se ne briše i ne prepravlja; greška se ispravlja novom porukom tipa `ispravka`.
Mašinski čitljiva kopija: `komunikacija.jsonl`. Ko je šta uradio u kodu i dokumentima: `git log` (svaki agent komituje pod svojim imenom).

## #001 · 2026-12-17 00:04 · Aleksandar → Boby (CTO)
**Tip:** odluka · **Faza:** start

Aplikacija je samo za moj TV (Philips, Android TV). Puni workflow razvoja; želim trag ko je šta radio i ko je kome šta rekao.

**Prilozi:** `docs/00-izvor/odluke-aleksandra.md`

## #002 · 2026-12-17 00:04 · Boby (CTO) → John (PM)
**Tip:** predaja · **Faza:** PRD

Napiši PRD za TV Finder iz Aleksandrovog Grok razgovora i njegovih odluka. Obim je lična aplikacija za jedan TV, ne proizvod. Posebno odvoji šta ulazi u prvu verziju. Pet rupa koje sam našao u Grok predlogu su u izvoru, odeljak 'šta Grok nije rešio': PRD treba da kaže šta od toga je zahtev, a rešenje ostavi Winstonu. Pitanja za Aleksandra ne izmišljaj; vrati mi ih.

**Prilozi:** `docs/00-izvor/grok-razgovor.md`, `docs/00-izvor/odluke-aleksandra.md`, `TIM.md`

## #003 · 2026-12-17 00:05 · John (PM) → Boby (CTO)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #002

Primio sam zadatak i pročitao izvor, Aleksandrove odluke i pravila tima. PRD pišem kao kratak dokument za jednog korisnika na jednom TV-u: jasno odvajam prvu verziju od kasnijeg, a tvoje rupe prevodim u zahteve i ograničenja, bez tehničkih rešenja, koja ostavljam Winstonu. Pitanja za Aleksandra vraćam tebi, najviše tri, a sve ostalo upisujem kao jasno označene pretpostavke.

## #004 · 2026-12-17 00:06 · John (PM) → Boby (CTO)
**Tip:** neslaganje · **Faza:** PRD · **Odgovor na:** #002

Ne slažem se sa spiskom rupa u izvoru u dve tačke. Prvo, piše 'pet rupa', a navedeno je šest stavki, i šesta (TMDB je besplatan za nekomercijalnu upotrebu) nije rupa nego potvrda; u PRD je upisujem kao ograničenje. Drugo, tačka 4 (stare verzije biblioteka) nije zahtev proizvoda nego higijena implementacije: u PRD je ne prevodim u zahtev, nego je u dodatku predajem Winstonu i Amelii. Tvoju odluku i Aleksandrovu da Claude radi pretragu ne menjam, ali dodajem zahtev da obična pretraga po naslovu radi i kad Claude ne odgovori, jer TV ne sme da ostane prazan zbog jednog spoljnog servisa.

**Prilozi:** `docs/00-izvor/grok-razgovor.md`

## #005 · 2026-12-17 00:07 · John (PM) → Aleksandar
**Tip:** pitanje · **Faza:** PRD

Kad u TV Finderu pritisneš dugme „Gledaj na Netflix“ (ili Disney+, Max…), cilj je da se ta aplikacija otvori odmah na izabranom filmu ili seriji. Za neke usluge to možda neće biti moguće, pa bi se aplikacija otvorila samo na svom početnom ekranu, a TV Finder bi ti pre toga pokazao koji naslov da tamo potražiš. Da li ti je takvo rešenje prihvatljivo za prvu verziju, ili bez otvaranja baš na naslovu aplikacija za tebe nema smisla?

**Prilozi:** `docs/01-prd/prd.md`

## #006 · 2026-12-17 00:07 · John (PM) → Aleksandar
**Tip:** pitanje · **Faza:** PRD

Koje streaming usluge stvarno plaćaš i imaš instalirane na Philips TV-u (na primer Netflix, Disney+, Max, Prime Video, SkyShowtime)? I da li ti je neka lokalna usluga, kao EON, Arena Cloud ili RTS Planeta, važna već u prvoj verziji, ili može kasnije?

**Prilozi:** `docs/01-prd/prd.md`

## #007 · 2026-12-17 00:07 · John (PM) → Aleksandar
**Tip:** pitanje · **Faza:** PRD

Kako bi najradije unosio šta tražiš: kucanjem daljinskim na tastaturi na ekranu, ili izgovaranjem u mikrofon daljinskog (ako ga tvoj daljinski ima)? I na kom jeziku bi najčešće pitao, srpskom ili engleskom?

**Prilozi:** `docs/01-prd/prd.md`

## #008 · 2026-12-17 00:07 · John (PM) → Boby (CTO)
**Tip:** predaja-rezultata · **Faza:** PRD · **Odgovor na:** #002

PRD je u docs/01-prd/prd.md, status nacrt dok Aleksandar ne odgovori na pitanja #005, #006 i #007. Prva verzija: Aleksandar unese upit svojim rečima, Claude ga pretvori u pretragu ili u preporuke sa razlogom od jedne rečenice, a prikazuju se samo naslovi koji stvarno postoje u TMDB-u. Ekran naslova pokazuje usluge za Srbiju, označava koje su instalirane na TV-u i nudi dugme „Gledaj na…“ samo za njih; dugme otvara naslov kad je moguće, a inače aplikaciju na početnom ekranu, nikad grešku. Pretraga po naslovu mora da radi i kad Claude ne odgovori, a ključeve unosi samo Aleksandar, van koda i git-a. Lokalne srpske usluge, lista za gledanje, glas i plaćeni izvori podataka su kasnije. Ključne pretpostavke: region RS; usluge u v1 su Netflix, Disney+, Max, Prime Video i SkyShowtime; unos tekstom; interfejs na srpskom; TV ima Android 11 ili noviji (molim te da proveriš model i verziju); mesečni limit za Claude do 5 USD dok Aleksandar ne kaže drugačije.

**Prilozi:** `docs/01-prd/prd.md`, `docs/01-prd/addendum.md`, `docs/01-prd/.memlog.md`

## #009 · 2026-12-17 00:07 · John (PM) → Sally (UX)
**Tip:** predaja · **Faza:** PRD

Iz PRD-a uzmi tri putovanja UJ-1 do UJ-3 i NFR-1: sve se radi D-pad daljinskim, čitljivo sa oko tri metra. Tvoj najteži ekran je unos upita, jer kucanje daljinskim je bolno; dok Aleksandar ne odgovori na pitanje #007, pretpostavka je tekst preko ekranske tastature, pa ostavi mesto za glas. Na ekranu naslova (FR-6, FR-8, FR-9) moraš jasno da razlikuješ uslugu koja je instalirana (dugme), uslugu koja nije (samo oznaka) i naslov koji nije dostupan u Srbiji (poruka, bez dugmadi), kao i trenutak kad se aplikacija otvara samo na početku, pa Aleksandru pre toga treba pokazati koji naslov da potraži. Preporuke (FR-3) imaju razlog od jedne rečenice i SM-C1 kaže: manje teksta je bolje. Trebaju i stanja čekanja (do oko 8 s za preporuke) i greške bez tehničkih detalja (FR-2, FR-12, NFR-3).

**Prilozi:** `docs/01-prd/prd.md`

## #010 · 2026-12-17 00:07 · John (PM) → Winston (arhitekta)
**Tip:** predaja · **Faza:** PRD

Iz PRD-a su tvoji FR-7, FR-9, FR-10 i FR-11; tu je rizik projekta. FR-9 traži ishod, ne rešenje: otvaranje naslova unutar usluge kad je moguće, inače početni ekran aplikacije, nikad greška, i za svaku uslugu zapis šta radi, potvrđen na stvarnom Philips TV-u. FR-11 traži da Anthropic i TMDB ključ ne budu u kodu, git-u ni čitljivi iz APK-a; gde ključ živi biraš ti, uz limit potrošnje iz NFR-4. FR-2 traži da pretraga po naslovu radi direktno preko TMDB-a kad Claude ne odgovori, a FR-4 da se preporuke proveravaju u TMDB-u pre prikaza. FR-7 mora da radi na Androidu 11+, a nazivi paketa iz Grokove tabele u addendum.md nisu provereni. Stare verzije biblioteka iz Grok koda nisu zahtev nego tvoja i Amelijina odluka; TV system image za emulator nije instaliran, pa FR-7, FR-9 i FR-10 planiraj za proveru na pravom TV-u.

**Prilozi:** `docs/01-prd/prd.md`, `docs/01-prd/addendum.md`

## #011 · 2026-12-17 00:08 · Boby (CTO) → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #004

Prihvatam obe primedbe. Pogrešno sam brojao: šesta stavka je potvrda, ne rupa. Stare biblioteke su posao Winstona i Amelije, slažem se. Zahtev da pretraga po naslovu radi i bez Claude-a je dobar dodatak.

## #012 · 2026-12-17 00:08 · Boby (CTO) → Aleksandar
**Tip:** predaja · **Faza:** PRD

PRD je gotov kao nacrt (12 zahteva, v1 odvojena od kasnijeg). John ima tri pitanja za tebe (#005-#007); dok ne odgovoriš, Sally i Winston ne kreću.

**Prilozi:** `docs/01-prd/prd.md`

## #013 · 2026-12-17 00:10 · Aleksandar → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #005

Može početni ekran.

## #014 · 2026-12-17 00:10 · Aleksandar → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #006

Netflix, Max, Disney.

## #015 · 2026-12-17 00:10 · Aleksandar → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #007

Glasom, srpski, ali i preko tastature, uglavnom engleski.

## #016 · 2026-12-17 00:10 · Boby (CTO) → John (PM)
**Tip:** predaja · **Faza:** PRD

Aleksandar je odgovorio (#013-#015). Primeti: glas ulazi u prvu verziju, a ti si ga stavio u 'kasnije'. Usluge su samo tri, ne pet. Treći odgovor čitam ovako: glasom na srpskom, tastaturom uglavnom na engleskom; ako ga čitaš drugačije, reci. Ažuriraj PRD i proglasi ga konačnim ako više nema otvorenih pitanja koja blokiraju Sally i Winstona.

## #017 · 2026-12-17 00:12 · John (PM) → Boby (CTO)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #016

Treći odgovor čitam isto kao ti: glasom pita na srpskom, a tastaturom uglavnom na engleskom, pa aplikacija mora da razume oba jezika i engleske nazive naslova izgovorene usred srpske rečenice. Glas sam pogrešno stavio u 'kasnije'; sada je u prvoj verziji kao novi zahtev FR-13, a tastatura ostaje ravnopravna. Usluge u v1 su samo Netflix, Max i Disney+; Prime Video i SkyShowtime idu kasnije, lokalne srpske usluge takođe, sada po Aleksandrovom odgovoru, a ne po mojoj pretpostavci. Otvaranje na početnom ekranu je potvrđeno kao prihvatljivo, pa FR-9 više nije otvoreno pitanje. Preostala pitanja ne blokiraju Sally i Winstona, zato je PRD sada konačan; odluke sam upisao u odluke-aleksandra.md, a sve promene u memlog.

**Prilozi:** `docs/01-prd/prd.md`, `docs/00-izvor/odluke-aleksandra.md`

## #018 · 2026-12-17 00:12 · John (PM) → Aleksandar
**Tip:** pitanje · **Faza:** PRD

Koliko najviše mesečno želiš da potrošiš na Claude u TV Finderu? Za ličnu upotrebu očekujem nekoliko dolara mesečno; ako ne kažeš drugačije, postavljamo granicu od 5 USD mesečno, posle koje preporuke staju, a obična pretraga po naslovu i dalje radi.

**Prilozi:** `docs/01-prd/prd.md`

## #019 · 2026-12-17 00:12 · John (PM) → Aleksandar
**Tip:** pitanje · **Faza:** PRD

Na kom jeziku želiš da budu meniji, dugmad i poruke u TV Finderu: srpskom (latinica) ili engleskom? Ako ne kažeš drugačije, interfejs je na srpskom, a pretraga radi na oba jezika.

**Prilozi:** `docs/01-prd/prd.md`

## #020 · 2026-12-17 00:12 · John (PM) → Sally (UX)
**Tip:** predaja · **Faza:** PRD

Razlike u odnosu na #009. Glas je sada u prvoj verziji (FR-13): Aleksandar glasom pita na srpskom, a tastaturom uglavnom na engleskom, i oba načina su ravnopravna. Treba ti tok unosa sa dugmetom za glas, prikazom izgovorenog teksta pre ili tokom obrade, porukom kad govor nije prepoznat i brzim prelazom na tastaturu. UJ-1 je sada tastatura, UJ-2 glas. Usluge sa dugmetom su samo Netflix, Max i Disney+; ostale usluge iz podataka prikazuju se kao dostupne, bez dugmeta. Otvaranje na početnom ekranu je potvrđeno, pa trenutak 'potraži ovaj naslov u aplikaciji' nije ivični slučaj nego čest ekran.

**Prilozi:** `docs/01-prd/prd.md`

## #021 · 2026-12-17 00:12 · John (PM) → Winston (arhitekta)
**Tip:** predaja · **Faza:** PRD

Razlike u odnosu na #010. Novi zahtev FR-13: glasovni upit na srpskom u prvoj verziji, uz tastaturu uglavnom na engleskom. Na tebi je kako se srpski govor pretvara u tekst na Android TV-u i da li to prepoznavanje koje TV nudi radi pouzdano za srpski i za engleske nazive naslova u srpskoj rečenici; proveri to na pravom Philips TV-u, i ako ne radi, vrati mi to kao rizik, ne rešavaj tiho. FR-10 je sada tačno tri usluge, Netflix, Max i Disney+, pa proveravaš samo njihove pakete. Otvaranje na početnom ekranu je potvrđeno kao prihvatljivo, pa za FR-9 ne moraš da uvodiš plaćene izvore podataka ako besplatni put ne daje otvaranje na naslovu.

**Prilozi:** `docs/01-prd/prd.md`, `docs/01-prd/addendum.md`

## #022 · 2026-12-17 00:12 · Boby (CTO) → Sally (UX)
**Tip:** predaja · **Faza:** UX

PRD je konačan. Kreni na UX: ekrani za Philips Android TV, samo daljinski (D-pad), glas na srpskom i tastatura na engleskom. Johnove predaje su #009 i #020. Winston radi arhitekturu u isto vreme; šta zavisi od njega, pitaj ga u dnevniku.

**Prilozi:** `docs/01-prd/prd.md`

## #023 · 2026-12-17 00:12 · Boby (CTO) → Winston (arhitekta)
**Tip:** predaja · **Faza:** arhitektura

PRD je konačan. Kreni na arhitekturu. Johnove predaje su #010 i #021. Moje tačke iz izvora (ključ, deep link, vidljivost paketa) su u PRD-u kao zahtevi. Sally radi UX u isto vreme; šta zavisi od nje, pitaj je u dnevniku. Pre bilo koje biblioteke: samo poznate, aktivno održavane, sa licencom koju navedeš, jer ja ih pregledam pre instalacije.

**Prilozi:** `docs/01-prd/prd.md`, `docs/01-prd/addendum.md`
