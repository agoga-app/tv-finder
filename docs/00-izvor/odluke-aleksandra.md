# Aleksandrove odluke

| Datum | Pitanje | Odluka |
|---|---|---|
| 2026-12-17 | Za koga je aplikacija? | Samo za njegov TV. Nema prodaje, nema drugih korisnika. |
| 2026-12-17 | Koji TV? | Philips, Android TV. |
| 2026-12-17 | Koji tok razvoja? | Puni BMAD tok (PRD → UX → arhitektura → priče → test plan → razvoj → provera), sa tragom ko je šta uradio i ko je kome šta rekao. |
| 2026-12-17 | Claude u aplikaciji | Claude radi i pretragu i preporuke (iz Grok razgovora). |
| 2026-12-17 | Izvor podataka | TMDB API (iz Grok razgovora). |

## Okruženje (proverio Boby 2026-12-17)
- Laptop: Android SDK u `C:/dev/android-sdk` (platforme 34, 36, 37; build-tools 36 i 37; emulator; system image android-35), JDK 17, adb. Android Studio nije potreban za build iz komandne linije.
- TV system image za emulator nije instaliran (proveriti pre testa).
