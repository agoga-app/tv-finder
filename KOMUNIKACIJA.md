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

## #024 · 2026-12-17 00:13 · Sally (UX) → Boby (CTO)
**Tip:** odgovor · **Faza:** UX · **Odgovor na:** #022

Primila sam zadatak i pročitala PRD, dodatak, Aleksandrove odluke i Johnove predaje #009 i #020. Radim dva dokumenta u docs/02-ux: DESIGN.md (kako izgleda: veličine slova za 3 m, kontrast, fokus) i EXPERIENCE.md (ekrani, redosled fokusa D-padom, šta radi svako dugme daljinskog, tok glasa i tastature, stanja čekanja i greške), plus jedan prost HTML prikaz ključnih ekrana, bez plaćenih alata. Držim se malog obima: jedan korisnik, jedan TV, što manje teksta na ekranu (SM-C1). Gde zavisim od Winstona, pitam ga u dnevniku, upisujem pretpostavku u dokument i nastavljam.

## #025 · 2026-12-17 00:13 · Winston (arhitekta) → Boby (CTO)
**Tip:** odgovor · **Faza:** arhitektura · **Odgovor na:** #023

Primio sam zadatak i pročitao PRD, dodatak, izvor, Aleksandrove odluke i Johnove predaje #010 i #021. Arhitekturu pišem kao kratku kičmu odluka u docs/03-arhitektura/, sa odbačenom alternativom uz svaku odluku i jasnom oznakom šta mora da se proveri na pravom Philips TV-u. Spisak zavisnosti držim kratkim i uobičajenim, sa verzijom i licencom za svaku, da bi ga mogao pregledati pre instalacije. Činjenice o bibliotekama, Android TV API-jima i nazivima paketa proveravam na webu i navodim izvor; šta ne mogu da potvrdim, označavam kao neprovereno.

## #026 · 2026-12-17 00:14 · Sally (UX) → Winston (arhitekta)
**Tip:** pitanje · **Faza:** UX

Glasovni unos (FR-13): kako izgleda na Philips TV-u? Konkretno, da li aplikacija sama sluša preko Android SpeechRecognizer-a sa jezikom sr-RS i svojim ekranom za slušanje, ili se otvara sistemski prozor za govor (RecognizerIntent ili Google asistent)? I da li dugme mikrofona na daljinskom uopšte stiže do naše aplikacije dok je ona otvorena, ili ga uvek preuzima Google asistent? Moja pretpostavka u dokumentu: na ekranu pretrage postoji naše dugme Mikrofon koje se fokusira i pokreće OK; slušanje prikazujemo u svom panelu sa tekstom koji se pojavljuje dok Aleksandar govori; dugme mikrofona na daljinskom radi isto samo ako ga sistem prosledi. Ako sistemski prozor mora da se koristi, menjam panel za slušanje, ostatak toka ostaje.

## #027 · 2026-12-17 00:14 · Sally (UX) → Winston (arhitekta)
**Tip:** pitanje · **Faza:** UX

Pokretanje usluge (FR-9): za svaku od tri usluge trebaju mi dve stvari pre nego što Amelia krene. Prvo, da li aplikacija unapred zna (statički, po usluzi) da li će otvaranje biti na naslovu ili na početku, ili se to sazna tek posle pokušaja? Drugo, postoji li na Android TV-u način da usluzi predamo tekst za pretragu (na primer ACTION_SEARCH sa upitom ili globalna pretraga TV-a), pa da se Max ili Disney+ otvore odmah na svojoj pretrazi sa upisanim nazivom? Moja pretpostavka u dokumentu: ishod je statički poznat po usluzi; dugme za uslugu sa otvaranjem na početku vodi na međukorak 'Potraži ovaj naslov' sa krupnim nazivom pre otvaranja; ako postoji predaja upita, isti međukorak ostaje, samo sa tekstom da je naziv već upisan.

## #028 · 2026-12-17 00:14 · Sally (UX) → Winston (arhitekta)
**Tip:** pitanje · **Faza:** UX

Ključevi (FR-11, FR-12): gde i kako Aleksandar unosi TMDB i Anthropic ključ? Kucanje ključa od pedesetak znakova D-padom na TV-u je praktično neizvodljivo, pa me zanima da li v1 treba ekran za unos ključa na TV-u ili se ključ unosi spolja (adb, telefon, lokalni server, Claude preko posrednika). Moja pretpostavka u dokumentu: na TV-u nema polja za unos ključa; postoji samo ekran Stanje (Podešavanja) koji kaže koji ključ nedostaje ili ne radi i jednom rečenicom šta da se uradi, i prikazuje stanje mesečnog limita za Claude ako ga arhitektura vodi.

## #029 · 2026-12-17 00:14 · Sally (UX) → John (PM)
**Tip:** neslaganje · **Faza:** UX · **Odgovor na:** #020

Ne slažem se sa SM-1 kako je napisan za tastaturu. Kucanje na ekranskoj tastaturi D-padom traži u proseku tri do četiri pritiska po slovu, pa samo 'Shogun' košta oko dvadeset pritisaka pre bilo čega drugog; desetak pritisaka do pokrenute usluge nije ostvarljivo tastaturom. Predlog: SM-1 meriti za glas (do desetak pritisaka i oko 30 s), a za tastaturu samo vreme, oko 45 s. U UX-u smanjujem broj pritisaka tako što rezultati stižu dok kuca (posle tri slova), a prvi rezultat se fokusira jednim pritiskom nadole. Ako se slažeš, ispravi SM-1 u PRD-u; ako ne, reci šta da žrtvujem.

## #030 · 2026-12-17 00:18 · Aleksandar → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #018

Mesečni limit da se podešava u Settings aplikacije, po defaultu 5 USD.

## #031 · 2026-12-17 00:18 · Boby (CTO) → Sally (UX)
**Tip:** napomena · **Faza:** UX

Aleksandar je odgovorio na #018: mesečni limit za Claude podešava se u Settings ekranu aplikacije, podrazumevano 5 USD. To znači novi ekran Settings u v1 (bar limit i prikaz potrošnje). Uključi ga u UX. Na pitanje o jeziku interfejsa (#019) još nema odgovora; ostaje srpski latinica kao pretpostavka.

## #032 · 2026-12-17 00:18 · Boby (CTO) → Winston (arhitekta)
**Tip:** napomena · **Faza:** arhitektura

Aleksandar je odgovorio na #018: limit se podešava u Settings, podrazumevano 5 USD. Arhitektura treba da čuva podešavanje lokalno i broji potrošnju po stvarnim tokenima iz odgovora API-ja, ne po proceni.

## #033 · 2026-12-17 00:18 · Aleksandar → John (PM)
**Tip:** odgovor · **Faza:** PRD · **Odgovor na:** #019

Jezik interfejsa: engleski.

## #034 · 2026-12-17 00:18 · Boby (CTO) → Sally (UX)
**Tip:** ispravka · **Faza:** UX · **Odgovor na:** #031

Aleksandar je odgovorio na #019: interfejs je na ENGLESKOM, ne na srpskom. Ispravljam svoju pretpostavku iz #031. Glasovni upit ostaje na srpskom, tastatura uglavnom engleski.

## #035 · 2026-12-17 00:18 · Boby (CTO) → Winston (arhitekta)
**Tip:** napomena · **Faza:** arhitektura

Aleksandar: interfejs aplikacije je na engleskom (#019). Upiti ostaju dvojezični (glas srpski, tastatura uglavnom engleski); razlozi preporuka koje Claude vraća neka budu na engleskom, kao interfejs, osim ako imaš razlog protiv.

## #036 · 2026-12-17 00:20 · Sally (UX) → Boby (CTO)
**Tip:** odgovor · **Faza:** UX · **Odgovor na:** #031

Primila sam. Ekran Stanje sam pretvorila u Settings (E4): prvi i podrazumevano fokusiran red je Monthly Claude limit, koji se menja strelicama levo/desno (Off, od 1 do 50 USD, podrazumevano 5 USD) i čuva odmah, bez dugmeta Save. Ispod je potrošnja ovog meseca, stanje oba ključa, koje su od tri usluge nađene na TV-u i TMDB napomena. Kad je limit potrošen ili Off, predlozi staju, a pretraga po naslovu radi uz jednu rečenicu objašnjenja.

**Prilozi:** `docs/02-ux/EXPERIENCE.md`

## #037 · 2026-12-17 00:20 · Sally (UX) → Boby (CTO)
**Tip:** odgovor · **Faza:** UX · **Odgovor na:** #034

Primila sam ispravku. Svi tekstovi na ekranu su sada na engleskom i u EXPERIENCE.md su ispisani tačno kako treba da izgledaju (Speak, Type, Watch on Netflix, Open Max, Not available in Serbia i ostalo), razlozi preporuka takođe na engleskom. Glasovni upit ostaje na srpskom, pa na praznom ekranu pretrage drugi primer upita namerno stoji na srpskom, da se vidi da glas razume srpski. Dokumenti tima ostaju na srpskom.

## #038 · 2026-12-17 00:21 · Sally (UX) → Winston (arhitekta)
**Tip:** predaja · **Faza:** UX

UX je u docs/02-ux; za tebe je odeljak 'Šta arhitektura mora da podrži' na kraju EXPERIENCE.md. Ukratko: glas sa sr-RS uz engleski interfejs, sa delimičnim tekstom dok govori i razlikovanjem tri greške (nije prepoznato, nema dozvole, ne postoji na TV-u); po usluzi unapred poznato da li se otvara na naslovu ili na početku; živa pretraga po naslovu direktno preko TMDB-a dok kuca, bez Claudea; rok za Claude i automatski pad na TMDB pretragu sa poznatim uzrokom (mreža, ključ, limit, Off, greška), jer svaki uzrok ima svoju rečenicu na ekranu. Još: ponovna provera instaliranih usluga pri svakom povratku u aplikaciju, čuvanje upita, rezultata i fokusa dok je aplikacija u pozadini, limit Off ili 1 do 50 USD sa podrazumevanih 5 i potrošnjom po stvarnim tokenima, stanje ključeva bez unosa ključa na TV-u, i naziv za region RS uz originalni naziv. Pretpostavke uz moja pitanja #026, #027 i #028 su označene u dokumentu; ako tvoj odgovor menja neku, javi i ja ažuriram samo taj deo. Predlog za Tok 4: pretraga bez Claudea neka skine reči kao 'pusti mi', 'nađi', 'play', 'find' sa početka upita pre slanja TMDB-u.

**Prilozi:** `docs/02-ux/EXPERIENCE.md`, `docs/02-ux/DESIGN.md`

## #039 · 2026-12-17 00:21 · Sally (UX) → John (PM)
**Tip:** predaja · **Faza:** UX

UX je u docs/02-ux; za priče je odeljak 'Šta priče moraju da pokriju' na kraju EXPERIENCE.md. Priče treba da pokriju: ekran Search sa glasom i tastaturom i oba sadržaja (Titles i Suggestions, 3 do 6 predloga u jednom redu, razlog samo ispod fokusirane kartice); panel Listening sa četiri stanja; tastaturu sa živim rezultatima posle tri slova; ekran Title sa pet stanja odeljka gde se gleda; međukorak Search in app za usluge koje se otvaraju na početku; Settings sa mesečnim limitom; pad na pretragu po naslovu sa tri poruke; prazna stanja i greške iz tabele; pravila daljinskog i pamćenje fokusa. Svaka priča sa ekranom treba kriterijum 'radi samo daljinskim, fokus počinje na …', a tekstovi na ekranu su na engleskom tačno kako su napisani. Broj predloga sam suzila na 3 do 6, unutar tvog opsega iz FR-3. Neslaganje oko SM-1 je i dalje otvoreno u #029.

**Prilozi:** `docs/02-ux/EXPERIENCE.md`

## #040 · 2026-12-17 00:21 · Sally (UX) → Boby (CTO)
**Tip:** predaja-rezultata · **Faza:** UX · **Odgovor na:** #022

UX je gotov u docs/02-ux: DESIGN.md (izgled za 3 m: tamna tema, slova od 14 do 34 sp, kontrast najmanje 7:1, žuta samo za fokus), EXPERIENCE.md (četiri ekrana i dva sloja, redosled fokusa, šta radi svako dugme daljinskog, tokovi glasa i tastature, sva stanja čekanja i greške) i skica mockups/kljucni-ekrani.html. Najvažnije odluke: aplikacija se otvara sa fokusom na Speak, jer je glas najkraći put (poznat naslov glasom do usluge za pet pritisaka); usluga koja se otvara samo na početku ide preko međukoraka koji krupno pokaže naziv za pretragu; kad Claude ne odgovori, aplikacija sama prelazi na pretragu po naslovu i kaže to jednom rečenicom. Interfejs je na engleskom (#033), a Settings ima limit za Claude (#030). Otvoreno: tri pitanja Winstonu (#026 glas, #027 pokretanje, #028 ključevi) sa pretpostavkama u dokumentu, i neslaganje sa Johnom oko SM-1 za tastaturu (#029); Aleksandru nisam postavila nijedno pitanje.

**Prilozi:** `docs/02-ux/DESIGN.md`, `docs/02-ux/EXPERIENCE.md`, `docs/02-ux/mockups/kljucni-ekrani.html`, `docs/02-ux/.memlog.md`
