# TV Finder: build, potpis i instalacija na TV

Ovaj fajl ne sme da sadrži putanju do keystore-a ni lozinke (AD-13). Na mestima `<...>` stoje vaše vrednosti, a one se upisuju samo na laptopu.

## Komande

| Šta | Komanda (iz korena projekta) |
|---|---|
| Testovi | `gradlew.bat testDebugUnitTest` i `python -m unittest discover -s tools/tests` |
| Debug APK (samo emulator) | `gradlew.bat assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk` |
| Release APK za TV | `gradlew.bat assembleRelease` → `app/build/outputs/apk/release/app-release.apk` |
| Provera tajni | `python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk` |
| Instalacija na TV | `adb connect <IP adresa TV-a>`, pa `adb install -r app/build/outputs/apk/release/app-release.apk` |

`assembleRelease` uključuje R8 (skraćivanje koda i resursa) i zadatak `checkReleaseMergedManifest`. Taj zadatak obara build ako spojeni manifest ima ijednu dozvolu osim `INTERNET`, `RECORD_AUDIO` i interne `rs.agoga.tvfinder.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, ili ako backup i prenos podataka nisu isključeni (AD-14). Izveštaj je u `app/build/reports/manifest/release-merged-manifest.txt`.

## Potpis za release (jednom, radi Aleksandar)

Na TV ide samo release potpisan jednim ključem. Ako se ključ izgubi, novu verziju nije moguće instalirati preko stare: aplikacija mora da se obriše, a sa njom i ključevi za TMDB i Claude i knjiga potrošnje. Zato napravite rezervnu kopiju fajla `.jks` i lozinke van laptopa (npr. u menadžeru lozinki).

1. Napravite keystore van projekta. Komanda je iz JDK 17; pita za lozinku i za podatke o vlasniku, a lozinka se ne kuca u komandi:

   ```
   mkdir "%USERPROFILE%\tv-finder-keys"
   "C:\Program Files\Microsoft\jdk-17.0.21.21-hotspot\bin\keytool.exe" -genkeypair -v -keystore "%USERPROFILE%\tv-finder-keys\tv-finder-release.jks" -alias tvfinder -keyalg RSA -keysize 4096 -validity 10000
   ```

   Keystore je PKCS12 (podrazumevano u JDK 17), pa je lozinka ključa ista kao lozinka keystore-a.

2. U fajl `%USERPROFILE%\.gradle\gradle.properties` (ne u `gradle.properties` projekta) dodajte četiri reda. U putanji koristite kose crte `/`:

   ```
   tvfinder.release.storeFile=<putanja do .jks fajla, npr. C:/Users/<korisnik>/tv-finder-keys/tv-finder-release.jks>
   tvfinder.release.storePassword=<lozinka iz koraka 1>
   tvfinder.release.keyAlias=tvfinder
   tvfinder.release.keyPassword=<ista lozinka iz koraka 1>
   ```

3. `gradlew.bat assembleRelease` sada pravi potpisan `app-release.apk`.

Ponašanje builda:
- nijedno od četiri svojstva nije upisano: release se gradi nepotpisan (`app-release-unsigned.apk`); takav APK TV odbija;
- upisan je samo deo svojstava, ili `storeFile` ne pokazuje na postojeći fajl: build pada sa porukom koja kaže šta nedostaje;
- `tools/check-secrets.py` obara proveru ako se lozinka za potpisivanje nađe u ijednom fajlu projekta ili u istoriji gita; `.gitignore` ne pušta `*.jks` ni `*.keystore`.

## versionCode: pravilo

`versionCode` je u `app/build.gradle.kts` (`defaultConfig`) i postoji samo na tom mestu.

1. Pre svake instalacije na TV povećajte `versionCode` za 1. Jedini izuzetak je prva instalacija, koja ide sa vrednošću 1.
2. Napravite `gradlew.bat assembleRelease`, pa `python tools/check-secrets.py --apk app/build/outputs/apk/release/app-release.apk`.
3. Instalirajte sa `adb install -r ...`. Bez `-r` i bez većeg `versionCode`-a Android odbija nadogradnju; zato se aplikacija nikad ne briše, jer bi brisanje odnelo ključeve i knjigu potrošnje.
4. Dodajte red u tabelu ispod.

| versionCode | versionName | Datum | Priča | Ko je instalirao |
|---|---|---|---|---|
| 1 | 0.1 | (prva instalacija, priča 0.2) | 0.2 | |

## Debug build

Debug je druga aplikacija (`rs.agoga.tvfinder.debug`, naziv „TV Finder (debug)“), sa svojim podacima. Ide samo na emulator; na TV samo uz Bobyjevo DA za tu sesiju (AD-13).
