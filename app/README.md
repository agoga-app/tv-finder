# TV Finder: build, potpis i instalacija na TV

Ovaj fajl ne sme da sadrži putanju do keystore-a ni lozinke (AD-13). Na mestima `<...>` stoje vaše vrednosti, a one se upisuju samo na laptopu.

## Komande

| Šta | Komanda (iz korena projekta) |
|---|---|
| Testovi | `gradlew.bat testDebugUnitTest` i `python -m unittest discover -s tools/tests` |
| Debug APK (samo emulator) | `gradlew.bat assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK za TV | `gradlew.bat assembleRelease` → `app/build/outputs/apk/release/app-release.apk` |
| Provera tajni | `python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk` |
| Provera potpisa | `"%ANDROID_HOME%\build-tools\37.0.0\apksigner.bat" verify --print-certs app/build/outputs/apk/release/app-release.apk` |
| Instalacija na TV | `adb connect <IP adresa TV-a>`, pa `adb install -r app/build/outputs/apk/release/app-release.apk` |

`assembleRelease` uključuje R8 (skraćivanje koda i resursa) i zadatak `checkReleaseMergedManifest`, koji se pokreće pre pakovanja (`packageRelease`), pa i uz `installRelease` i `bundleRelease`. Taj zadatak obara build ako spojeni manifest ima ijednu dozvolu osim `INTERNET` i interne `rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, ako backup i prenos podataka nisu isključeni, ako postoji `networkSecurityConfig` ili ako je aplikacija `debuggable` (AD-14). Izveštaj je u `app/build/reports/manifest/release-merged-manifest.txt`. Uz `assembleRelease` ide i `checkReleaseDexLogging`: obara build ako bilo koji `classes*.dex` u release APK-u poziva `Log.v`, `Log.d` ili `Log.i` (M5; `proguard-rules.pro` ih uklanja), izveštaj u `app/build/reports/dex/release-log-calls.txt`.

Release se nikad ne potpisuje debug ključem: build pada ako bi release dobio bilo koji potpis osim `release`, ili ako bi bio `debuggable`.

## Potpis za release (jednom, radi Aleksandar)

Na TV ide samo release potpisan jednim ključem. Ako se ključ izgubi, novu verziju nije moguće instalirati preko stare: aplikacija mora da se obriše, a sa njom i ključevi za TMDB i Claude i knjiga potrošnje. Zato napravite rezervnu kopiju fajla `.jks` i lozinke van laptopa (npr. u menadžeru lozinki).

1. Napravite keystore u folderu van projekta (ne u `C:\agoga-lab\tv-finder` ni ispod njega). Komanda je iz JDK 17; pita za lozinku i za podatke o vlasniku, a lozinka se ne kuca u komandi:

   ```
   "C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot\bin\keytool.exe" -genkeypair -v -keystore "<folder van projekta>\tv-finder-release.jks" -alias tvfinder -keyalg RSA -keysize 4096 -validity 10000
   ```

   Keystore je PKCS12 (podrazumevano u JDK 17), pa je lozinka ključa ista kao lozinka keystore-a. Lozinka neka ima najmanje 8 znakova; kraću `check-secrets.py` ne može da traži.

2. U fajl `%USERPROFILE%\.gradle\gradle.properties` (ne u `gradle.properties` projekta) dodajte četiri reda. U putanji koristite kose crte `/`:

   ```
   tvfinder.release.storeFile=<folder van projekta>/tv-finder-release.jks
   tvfinder.release.storePassword=<lozinka iz koraka 1>
   tvfinder.release.keyAlias=tvfinder
   tvfinder.release.keyPassword=<ista lozinka iz koraka 1>
   ```

3. `gradlew.bat assembleRelease` sada pravi potpisan `app-release.apk`.
4. Proverite potpis: `apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk` (komanda iz tabele gore). Potpisnik mora biti vaš ključ, nikad „Android Debug“.
5. Jednom, posle ovog prvog potpisanog builda: `python tools/check-secrets.py --dir app/build --apk app/build/outputs/apk/release/app-release.apk`. Skripta pročita lozinku iz `~/.gradle/gradle.properties` samo u memoriji, ne ispisuje je, i traži je u projektu, istoriji gita, APK-u i u `app/build/`. Mora reći OK.

Ponašanje builda:
- nijedno od četiri svojstva nije upisano: release se gradi nepotpisan (`app-release-unsigned.apk`); takav APK TV odbija;
- upisan je samo deo svojstava, ili `storeFile` ne pokazuje na postojeći fajl: build pada sa porukom koja kaže šta nedostaje;
- `tools/check-secrets.py` obara proveru ako se lozinka za potpisivanje nađe u ijednom fajlu projekta, u istoriji gita ili u APK-u; `.gitignore` ne pušta `*.jks` ni `*.keystore`.

Poznate granice `check-secrets.py` (zapisane i u samoj skripti): ne hvata ključ prelomljen u više redova ili sklopljen iz delova, ključ kodiran drugačije osim base64 prefiksa, ključ u kompresovanom fajlu u gitu, ni ignorisane fajlove (`local.properties`, `secrets.*`, `build/`) osim preko `--dir`. To je posao pregleda koda.

## versionCode: pravilo

`versionCode` je u `app/build.gradle.kts` (`defaultConfig`) i postoji samo na tom mestu.

1. Pre svake instalacije na TV povećajte `versionCode` za 1. Jedini izuzetak je prva instalacija, koja ide sa vrednošću 1.
2. Napravite `gradlew.bat assembleRelease`, pa `python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk`.
3. Instalirajte sa `adb install -r ...`. `-r` zadržava podatke aplikacije. Android odbija samo manji `versionCode` (vraćanje na stariju verziju); isti prolazi. Pravilo +1 je timsko: da se po broju na TV-u zna koja je verzija instalirana. Aplikacija se nikad ne briše, jer bi brisanje odnelo ključeve i knjigu potrošnje.
4. Dodajte red u tabelu ispod.

| versionCode | versionName | Datum | Priča | Ko je instalirao |
|---|---|---|---|---|
| 1 | 0.1 | (prva instalacija, priča 0.2) | 0.2 | |

## Debug build

Debug je druga aplikacija (`rs.agoga.tvfinder.debug`, naziv „TV Finder (debug)“), sa svojim podacima. Ide samo na emulator; na TV samo uz Bobyjevo DA za tu sesiju (AD-13).

## Agoga logo: baner, ikona, splash (priča 0.1a)

Resursi se prave samo iz zvaničnih fajlova u `docs/00-izvor/brand`, po `docs/02-ux/BRAND.md`. Znak se obreže na ivicu providnog dela (418x81) i samo proporcionalno smanji (LANCZOS); ne menja se ni boja ni oblik.

| Resurs | Izvor | Ciljna veličina | Podloga |
|---|---|---|---|
| `drawable-xhdpi/banner.png` | `logo-agoga-belo.png` | 320x180; znak 208 px širine na y=50, ispod „TV Finder“ (Segoe UI 26 px, `#E2E3E2`) | crna `#000000` |
| `mipmap-*/ic_launcher_foreground.png` (i monochrome) | `logo-agoga-belo.png` | platno 108 dp, znak 56 dp širine u centru | providno; background je boja `#000000` |
| `mipmap-*/ic_launcher.png` (legacy) | `logo-agoga-kvadrat.png` | 48 dp (48–192 px) | zvanični kvadrat, bez dodataka |
| `drawable-*/logo_agoga.png` | `logo-agoga-belo.png` | visina 20 dp (podnožje Settings, priča 1.4) | providno |
| `drawable-{mdpi,hdpi,xhdpi}/splash_icon.png` | `logo-agoga-belo.png` | platno 288 dp, znak 150 dp u krugu od 192 dp (Android 12+ splash); gušće gustine se ne prave, da se znak ne uvećava | providno; pozadina splasha `#000000` |

Ponovno pravljenje (posle promene brenda; skripta staje ako izvor nije zvanični fajl, po SHA-256):

```
python -m pip install -r tools/requirements.txt
python tools/make_brand_assets.py
python -m unittest discover -s tools/tests
```

Natpis na baneru je Segoe UI sa Windows-a (font ne ide u repozitorijum zbog licence). Skripta proverava SHA-256 fonta; ako font fali ili je drugačiji (npr. na Mac-u), baner se ne pravi i ostaje onaj iz repozitorijuma, a test ponovljivosti banera se preskače uz razlog. Svi ostali resursi i testovi rade i tada.

Ako se zvanični fajlovi promene, Sally prvo potvrđuje novi izgled; tek onda se ažuriraju SHA-256 vrednosti u skripti i testu. Pregled iz gotovog APK-a za Sally: `tools/brand_preview_from_apk.py`.

Splash je bez dodatne biblioteke: na Androidu 12+ sistemski SplashScreen (`values-v31/themes.xml`), a ispod 12 početna tema sa crnom pozadinom; oba puta prikazuju isti `splash_icon` (znak 150 dp, Sally #157). `MainActivity` vraća glavnu temu pre `super.onCreate`, pa se splash ne zadržava. Glavna tema ima pozadinu `#0E1116` ({colors.bg} iz DESIGN.md), a privremeni ekran tamnu šemu, pa posle crnog splasha nema belog bleska; konačna tema je u priči 0.3.
