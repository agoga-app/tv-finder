# Boby: bezbednosni pregled zavisnosti (2026-12-17)

**Presuda: DA, uz uslove ispod.** Lista je kratka i čista: sve biblioteke su od Google-a (AndroidX, AGP), JetBrains-a (Kotlin, coroutines, serialization), Square-a (OkHttp) i Coil tima, sa Apache-2.0 licencom (JUnit 4 je EPL-1.0, samo za testove). Nijedna biblioteka nije „community“ paket nepoznatog autora.

## Provera verzija (pravilo: stabilna verzija, objavljena pre bar dve nedelje)
Datumi su iz `Last-Modified` zaglavlja POM fajla na Google Maven / Maven Central.

| Zavisnost | Verzija | Objavljeno | Ocena |
|---|---|---|---|
| Gradle wrapper | 9.6.1 | 2026-06-26 | OK |
| Android Gradle Plugin | 9.5.3 | 2026-11-25 | OK (22 dana) |
| Kotlin (compose, serialization plugini) | 2.5.0 | 2026-12-02 | OK, na granici (15 dana) |
| Compose BOM | 2026.12.00 | 2026-12-02 | OK, na granici (15 dana) |
| androidx.tv:tv-material | 1.1.0 | 2026-05-06 | OK |
| activity-compose | 1.13.0 | 2026-03-11 | OK |
| lifecycle viewmodel/runtime-compose | 2.11.1 | 2026-11-19 | OK |
| kotlinx-coroutines-android / -test | 1.11.0 | 2026-05-07 | OK |
| kotlinx-serialization-json | 1.13.0 | 2026-11-11 | OK |
| okhttp / mockwebserver3 | 5.5.1 | 2026-10-22 | OK |
| **coil-compose / coil-network-okhttp** | **3.7.0** | **2026-12-08** | **NE (9 dana). Koristiti 3.6.3 (2026-09-18).** |
| junit | 4.13.2 | 2021-02-13 | OK |

## Uslovi (obavezni)
1. **Coil 3.6.3** umesto 3.7.0. Prelazak na 3.7.x tek posle 2026-12-22 i uz moje DA.
2. **Repozitorijumi samo `google()` i `mavenCentral()`** (`gradlePluginPortal()` samo u `pluginManagement` ako zatreba). Bez JitPack-a i bez bilo kog drugog repozitorijuma.
3. **Gradle wrapper sa `distributionSha256Sum`** u `gradle-wrapper.properties`, sa vrednošću sa gradle.org za 9.6.1. `gradle-wrapper.jar` se proverava protiv zvaničnog checksuma.
4. **Dozvole u manifestu samo `INTERNET` i `RECORD_AUDIO`.** Bilo šta drugo traži moje DA. `<queries>` sadrži tačno tri paketa (Netflix, Max, Disney+), bez `QUERY_ALL_PACKAGES`.
5. **Aplikacija razgovara samo sa ovim adresama:** `api.anthropic.com`, `api.themoviedb.org`, `image.tmdb.org`, `www.wikidata.org` (ili `query.wikidata.org` ako Amelia koristi SPARQL; tada to javi). Bez cleartext saobraćaja (`usesCleartextTraffic=false`). Svaka nova adresa traži moje DA.
6. **Ključevi se nikad ne loguju.** Ni u Logcat-u, ni u porukama o grešci, ni u Diagnostics ekranu (tamo samo „postoji / ne postoji“ i poslednja 4 znaka). Murat ovo proverava testom.
7. **Nazivi paketa Max i Disney+** su iz apkmirror.com samo kao izvor informacije. Provera ide na Aleksandrovom TV-u preko `adb shell pm list packages`. Nikakav APK se ne skida sa apkmirror ili sličnih sajtova.
8. **Kotlin 2.5.0 + AGP 9.5.3**: JetBrains ih je testirao zajedno samo do AGP 9.4.1 (Winstonova napomena). Ako build u priči 0.1 padne zbog toga, Amelia ne menja verzije na svoju ruku. Javlja Winstonu i meni u dnevniku.

## Šta se skida na laptop (traži Aleksandrovo DA pre priče 0.1)
- Gradle 9.6.1 distribucija sa services.gradle.org (oko 150 MB) i zavisnosti iznad u `~/.gradle` (nekoliko stotina MB).
- Android TV system image za emulator, preko `sdkmanager` sa dl.google.com (Murat kaže koji).
- Sve je od zvaničnih izvora. Posle projekta se briše ono što se ne koristi.

## Šta NIJE pregledano
- Tranzitivne zavisnosti pojedinačno. Pregledaću `./gradlew :app:dependencies` posle prvog build-a i javiti ako se pojavi nešto van ovih izdavača.
