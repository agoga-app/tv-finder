---
title: TV Finder — dodatak uz PRD
created: 2026-12-17
author: John (PM)
---

# Dodatak uz PRD: tehnički ulaz za arhitektu

Ovo nije deo zahteva. Skupljeno iz izvora da Winston i Amelia ne moraju ponovo da kopaju po Grok razgovoru. Sve ovde je Grokov predlog ili Bobyjev nalaz, ne odluka.

## Grokova mapa usluga → Android paket (nepotvrđeno, FR-10 traži proveru na TV-u)
U v1 su samo Netflix, Max i Disney+ (Aleksandar, #014). Ostali redovi ostaju kao podatak za kasnije.
| Usluga | Paket po Groku | Napomena |
|---|---|---|
| Netflix | `com.netflix.ninja` | TV verzija |
| Disney+ | `com.disney.disneyplus` | |
| Max | `com.wbd.stream` | Grok: „ili slično“ |
| Prime Video | `com.amazon.amazonvideo.livingroom` | TV verzija; kasnije, ne v1 |
| SkyShowtime | ? | Grok: „proveriti lokalno“; kasnije, ne v1 |
| Hulu | — | nije dostupan u Srbiji |

## Bobyjevi nalazi i gde su u PRD-u
| # | Nalaz | PRD |
|---|---|---|
| 1 | Anthropic ključ u APK-u izložen | FR-11, FR-12 (zahtev), rešenje: Winston |
| 2 | TMDB ne daje ID naslova unutar usluge | FR-9 (ishod + pad na početak), rešenje: Winston |
| 3 | Android 11+ ne vidi druge aplikacije bez deklaracije | FR-7 |
| 4 | Stare verzije biblioteka u Grok kodu (Retrofit 2.9, coroutines 1.7.3) | nije zahtev proizvoda; Winston/Amelia biraju aktuelne verzije |
| 5 | Nazivi paketa delom nagađani | FR-10 |
| 6 | TMDB besplatan za nekomercijalnu upotrebu | NFR-5 (ograničenje) |

## Opcije koje je Grok pomenuo (nisu odluke)
- Plaćeni izvori sa boljim deep linkovima: Watchmode, JustWatch Partner API. U PRD-u su „kasnije“, samo ako besplatni put ne da prihvatljivo pokretanje na naslovu.
- Stack po Groku: Kotlin, Leanback ili Jetpack Compose for TV, Retrofit, PackageManager. Winston bira slobodno.
- Grokov prototip (MainActivity, DetailsActivity, ApiClient, ClaudeClient, CardPresenter) nije u projektu; tim kreće od nule.

## Okruženje (Boby, 2026-12-17)
Android SDK u `C:/dev/android-sdk`, JDK 17, adb; TV system image za emulator nije instaliran. FR-7, FR-9 i FR-10 se moraju proveriti na stvarnom Philips TV-u, emulator nije dovoljan.

## Glas na srpskom (FR-13)
Aleksandar glasom pita na srpskom, a tastaturom uglavnom na engleskom (#015). Grok glas nije pominjao. Za Winstona: proveriti da li prepoznavanje govora koje TV nudi radi za srpski i kako se mešaju srpske rečenice i engleski nazivi naslova; to se proverava na pravom TV-u, ne u emulatoru.
