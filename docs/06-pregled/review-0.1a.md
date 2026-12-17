# Code review: priča 0.1a (Agoga logo na baneru i ikoni), commit c82e427

- **Recenzent:** Recenzent (code review), 2026-12-17
- **Obim:** manifest, `MainActivity.kt`, teme (`values/`, `values-v31/`), `splash_background.xml`, adaptive ikona, PNG resursi, `tools/make_brand_assets.py`, `tools/tests/test_brand_assets.py`, `Story01aBrandContractTest.kt`, dopuna `app/README.md`.
- **Mereno protiv:** priča 0.1a (`docs/04-price/epics.md`), `docs/02-ux/BRAND.md`, poruke #136–#144.
- **Način:** čitanje koda; Gradle nije puštan (Murat, #142). `python -m unittest discover -s tools/tests`: 37 testova, OK (Pillow 13.0.0, Windows).

## Presuda: PRIHVAĆENO UZ ISPRAVKE

Nema nalaza koji blokiraju. Resursi su napravljeni iz zvaničnih fajlova, a ponovljivost je zaključana testom koji poredi piksele. Sally je potvrdila pregled (#144). Kriterijumi priče su ispunjeni. Dve stvari treba popraviti: znak se na sistemskom splash-u (Android 12+) **uvećava** oko 2,7 puta, i skripta za resurse zavisi od Windows fonta (Bobyjevo pitanje). Treba ih zatvoriti pre TV dela priče 0.2: prva se vidi na TV-u, druga lomi Python testove na Mac-u.

## Odgovori na tri pitanja

### 1. Segoe UI i Mac (Boby #141)

Za aplikaciju to nije problem: gotov `banner.png` je u repozitorijumu, a font treba samo za ponovno pravljenje resursa. **Za tim jeste problem, i to u januaru:**

- Na Mac-u nema `C:/Windows/Fonts/segoeui.ttf`, pa `make_brand_assets.py:72-73` staje sa `sys.exit`. Tada `test_generator_reproduces_committed_resources` (`tools/tests/test_brand_assets.py:57-69`) daje ERROR. Ceo `python -m unittest discover -s tools/tests` pada, a u istom pokretanju su i testovi `check-secrets.py`, pa gate na Mac-u postaje crven zbog fonta.
- I na Windows-u test može da pocrveni, a da se brend nije promenio. Dovoljno je da Windows ažuriranje zameni `segoeui.ttf` ili da `pip` podigne Pillow sa drugim FreeType-om, i tekst se rasterizuje za piksel drugačije. Ni font ni Pillow nisu zaključani.
- Segoe UI ne sme da se stavi u repozitorijum: Microsoftova licenca ne dozvoljava deljenje fajla fonta. Deljenje piksela (PNG u APK-u) je uobičajena upotreba i nije prepreka.
- Prelazak na Roboto (Apache-2.0, sme u repozitorijum) bi rešio sve, ali menja piksele koje je Aleksandar odobrio (#136). To bi bila nova potvrda Sally i Aleksandra, ne ispravka koda.

Predlog (N2): Segoe UI ostaje. Skripta zapisuje SHA-256 fonta i staje ako se razlikuje. Test ponovljivosti za `banner.png` radi `skipTest` sa jasnim razlogom kada font nije tačno taj fajl, a ostale resurse i dalje proverava. Testovi piksela banera (dimenzije, sigurna ivica, znak 208 px, sive nijanse) rade svuda, jer čitaju sam PNG. Pillow zaključati u `tools/requirements.txt` (`Pillow==13.0.0`). Usput: `BRAND.md` §1 kaže „sistemski sans (Roboto na TV-u)“, a odobrena skica i resurs su Segoe UI. Sally treba da uskladi tekst sa onim što je odobreno.

### 2. Splash bez biblioteke na Androidu 11 i 12+

**Android 11 i niže (API 28–30): radi ispravno.** Početna tema `Theme.TvFinder.Starting` (`values/themes.xml`) ima `windowBackground` = layer-list (crna + `@mipmap/ic_launcher_foreground` u centru), a sistem je prikazuje kao starting window. `MainActivity.kt` zove `setTheme(R.style.Theme_TvFinder)` pre `super.onCreate`, pre nego što prozor napravi decor. Prvi kadar je već Compose sadržaj, pa nema veštačkog zadržavanja ni sivog bljeska. Znak se crta u svojoj veličini (56 dp, iz PNG-a odgovarajuće gustine), pa je oštar, iako mali.

**Android 12+ (API 31+): radi, ali znak se uvećava (N1).** `values-v31/themes.xml` zamenjuje ceo stil, pa je `windowSplashScreenBackground` crna, a `windowSplashScreenAnimatedIcon` foreground. To je ispravno, a sistemski splash nestaje na prvom kadru. Problem je veličina. Po Android dokumentaciji, ikona splash-a bez pozadine zauzima 288x288 dp (vidljivo u krugu od 192 dp). Sistem zato rasteže ceo foreground od 108 dp na 288 dp, 2,67 puta. Znak tada ima oko 149 dp širine. Na TV-u xhdpi to je oko 298 px, nacrtano iz `mipmap-xhdpi/ic_launcher_foreground.png` u kome je znak širok 112 px. Wordmark će biti mekan i mutan. To ruši i pretpostavku iz `BRAND.md` („svuda se slika samo smanjuje“).

Takođe nije potvrđeno da Philips launcher na Androidu 12+ uopšte prikazuje sistemski splash. Sally je to već zapisala kao proveru na TV-u (#144), i to je ispravno.

### 3. Da li se znak menja osim skaliranjem

U kodu ne: obrezivanje na alfa-okvir (`mark()`, `:58-60`), `LANCZOS` smanjivanje (Pillow za RGBA radi sa premultiplikovanom alfom, pa nema tamnih ivica), postavljanje na crnu ili providnu podlogu, i za legacy smanjen zvanični kvadrat. Test sivih nijansi i test ponovljivosti to čuvaju. Promene koje nisu u našem kodu:

- **Uvećanje na splash-u 12+** (N1 iznad). To je jedina stvarna promena, a ispravka je sopstveni resurs za splash.
- **Zaokruživanje visine** pri skaliranju na celu širinu (npr. baner 208x40 umesto 40,3; mdpi foreground 56x11 umesto 10,85). Odnos se menja najviše oko 1,4 %, okom nevidljivo, i to je neizbežno kod rastera. Prihvatljivo.
- **Monochrome sloj** na Androidu 13+ sistem prebojava u boju teme (tematske ikone). To je Sallyna odluka u `BRAND.md` §2, a TV launcheri tematske ikone ne koriste. Samo napomena.
- **Maske adaptive ikone** (krug, zaobljen kvadrat) ne seku znak, jer je ceo u sigurnoj zoni od 66 dp, što test proverava.

## Nalazi

### Treba popraviti

**N1. Splash na Androidu 12+ uvećava znak oko 2,7 puta.** `app/src/main/res/values-v31/themes.xml:7`. `windowSplashScreenAnimatedIcon` pokazuje na foreground od 108 dp, a sistem ga crta na 288 dp. Ispravka: skripta pravi poseban resurs, npr. `drawable-<gustina>/splash_icon.png`. Platno je 288 dp, a znak je širine koju Sally odredi (unutar kruga od 192 dp, npr. 150 dp), smanjen iz zvaničnog fajla bar u `xhdpi` (znak oko 300 px od izvornih 418, dakle samo smanjenje). Ispod 12 može da ostane foreground (ili isti resurs, ako Sally želi isti izgled na oba). Za `xxhdpi` i više izvor nije dovoljno velik: znak bi tražio 450+ px od 418. Ili se te gustine ne prave (sistem tada smanjuje iz najbliže veće, ili uzima xhdpi), ili Sally prihvata blago uvećanje. Dodati test da splash ikona postoji i da je znak u krugu od 192 dp. Na TV-u pogledati oba puta (T-provera u 0.2).

**N2. Skripta resursa i Python gate zavise od Windows fonta i nezaključanog Pillow-a.** `tools/make_brand_assets.py:36, 72-73`, `tools/tests/test_brand_assets.py:57-69`. Detalji i predlog su u odgovoru 1: SHA-256 fonta, `skipTest` samo za reprodukciju banera kada fonta nema, `tools/requirements.txt` sa `Pillow==13.0.0`. Rok je pre prelaska na Mac, a najkasnije pre sledeće promene brenda.

### Sitnice

**S1. Legacy `mipmap-*/ic_launcher.png` se nikad ne koristi.** `minSdk` je 28, a `mipmap-anydpi-v26/ic_launcher.xml` važi za svaki API 26+, pa pet legacy PNG-ova ide u APK bez upotrebe (shrinker ih ne uklanja jer su referencirani imenom). Bezopasno, i `BRAND.md` ih traži. Sally može da odluči da ih ukloni iz specifikacije. Do tada nije ispravka.

**S2. Pillow je nova alatka u timu bez zapisanog DA.** Nije zavisnost aplikacije i ne ulazi u APK. Amelia je to navela u #138, a Boby nije prigovorio. Ipak, AD-14 traži DA za svaku novu zavisnost, a Python testovi sada bez Pillow-a ne rade. Predlog: jedna rečenica Bobyjevog DA u dnevniku i verzija u `tools/requirements.txt` (vidi N2).

**S3. `BRAND.md` i kod se razilaze u dve tačke.** Font (Roboto u tekstu, Segoe UI u odobrenoj skici i resursu) i splash (`BRAND.md` §3 kaže core-splashscreen biblioteka, a Boby #137 je tražio bez nje). Kod prati novije odluke, pa je ovo zadatak za Sally da uskladi dokument, a ne ispravka koda.

## Šta je provereno i u redu

- Manifest: `android:banner="@drawable/banner"`, `android:icon="@mipmap/ic_launcher"`, labela je i dalje `@string/app_name` („TV Finder“, debug „TV Finder (debug)“). Stari vektorski baner je obrisan. Nema nove dozvole ni biblioteke, a katalog nema `splashscreen`.
- Baner je 320x180 samo u `xhdpi`, sigurna ivica od 24 px je čisto crna, znak 208 px na y=50, sve u sivim nijansama. Testovi to proveravaju piksel po piksel.
- Adaptive ikona: crna boja kao background, foreground u pet gustina sa znakom od 56 dp unutar sigurne zone od 66 dp, monochrome isti.
- Izvor je zaključan SHA-256 i u skripti i u testu, a skripta odbija promenjen izvor (test).
- Test ponovljivosti sada poredi i boju, ne samo alfu (`getbbox(alpha_only=False)`), što je Amelia sama našla mutacijom.
- Logo za Settings postoji kao resurs. Nefokusabilnost i pločica dolaze u priči 1.4, kako je zapisano.
- Postupak (izvor, veličina, podloga) je zapisan u `app/README.md` i u docstringu skripte.
