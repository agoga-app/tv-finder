---
title: Gate priče 0.1b (splash u aplikaciji) — nezavisna provera
author: Murat (QA)
date: 2026-12-17
proveren_kod: commit 0b014b9 (HEAD 1c3141d menja samo dnevnik i .gitignore)
zahtev: neslaganje Amelije #175, pregled #169, ispravke #176, TV snimak #170
---

# Gate 0.1b: CONCERNS (prolazi uz jednu otvorenu proveru na TV-u)

**Presuda:** **CONCERNS**. Priča 0.1b je dovoljno dobra da ostane na TV-u i da tim ide dalje. Ostaje jedna provera koju JVM testovi ne mogu da urade: da pritisak OK tokom splasha zaista ne stiže do prvog ekrana. Kad Boby to potvrdi na TV-u, gate postaje **PASS** bez novog koda.

## 1. Neslaganje #175 (Compose test sat)

Prihvatam Amelijin predlog. Compose test sat (`mainClock.autoAdvance = false`) traži `compose ui-test` i Robolectric ili instrumentacioni test. To je nova zavisnost bez Bobyjevog DA, a za splash od 700 ms ne isplati se. Zamena pokriva istu logiku:

| Šta kriterijum traži | Čime je pokriveno | Ocena |
|---|---|---|
| splash na 0 i 499 ms, nema ga posle 700 ms | `SplashTimingTest` (čiste funkcije) + `SplashLoopTest.timeIsMeasuredFromFirstFrame` (lažni sat: 10000, 10499, 10700) | pokriveno |
| vreme se meri od prvog kadra | `SplashLoopTest.slowFirstFramesDoNotShortenSplash`, Recenzentov F5 pada 4 testa (#176) | pokriveno |
| prelaz 1 → 0 linearno | `SplashTimingTest.fadesLinearlyFrom500To700`, `alpha(550) = 0,75` | pokriveno |
| uz sačuvano stanje nema splasha | `SplashTimingTest.shownOnlyWithoutSavedState` + ugovorni test (`savedInstanceState != null` u MainActivity) | pokriveno |
| gutanje tastera počinje pre prvog kadra i gasi se tačno jednom, i pri otkazivanju | `SplashLoopTest.activeIsTrueBeforeFirstFrame`, `activeIsTrueThenFalseExactlyOnce`, `activeIsFalseOnceWhenCancelledMidSplash` | pokriveno |
| pritisak OK tokom splasha ne stiže do prvog ekrana | `swallowsKey` je pokriven; ožičenje u `dispatchKeyEvent` samo tekstualnim ugovornim testom | **nije pokriveno ponašanje, vidi N1** |
| izgled i trajanje na uređaju | Bobyjev snimak 8 fps na Philipsu (#170) | pokriveno |

## 2. Komande (pokrenuo Murat, čist klon 1c3141d van repozitorijuma)

Amelia radi paralelno u `app/`, pa nisam gradio u radnom stablu.

```
gradlew.bat testDebugUnitTest --console=plain
BUILD SUCCESSFUL in 11s
```

| Skup testova | Rezultat |
|---|---|
| `SplashLoopTest` | `tests="6" failures="0" errors="0"` |
| `SplashTimingTest` | `tests="7" failures="0" errors="0"` |
| `Story01bSplashContractTest` | `tests="6" failures="0" errors="0"` |
| `Story01BuildContractTest` | `tests="10" failures="0" errors="0"` |
| `Story01aBrandContractTest` | `tests="7" failures="0" errors="0"` |
| `Story02ReleaseContractTest` | `tests="9" failures="0" errors="0"` |
| **Ukupno JVM** | **45/45** (isto kao Amelia #176 i Boby #177) |

`assembleRelease`, `tools/tests` (41 OK) i `check-secrets` uzimam iz #176 i #177; nisam ih ponavljao jer 0b014b9 ne menja build ni resurse.

## 3. Dokazi iz drugih ruku

- **Pregled #169 i ispravke #176:** Recenzentovih 5 ubačenih grešaka (F1–F5) sada sve padaju; Amelia je dodala F1a–F1c i proveru za N1. M1, N1, N2 i N3 zatvoreni. M2 je pitanje dokumentacije (Sally), ne koda.
- **TV snimak #170** (Philips, Android 12, build 8b157c9, `LaunchState COLD`, `TotalTime 499 ms`): 5 kadrova sa znakom na 8 fps (3 puna + pretapanje), nijedan beo kadar. Kriterijum „bar 4 uzastopna kadra, bez belog“ ispunjen. Snimci: `docs/05-test/snimci-0.1b-tv/hladni-start-8fps.png`, `splash-na-tv.png`.
- **Napomena:** snimak je napravljen na 8b157c9, pre ispravki iz #176. Ispravke ne menjaju vreme ni izgled (izdvojena petlja, `finally`, komentar), pa snimak važi i za 0b014b9.

## 4. Moja ubačena greška

| # | Greška | Ishod | Ocena |
|---|---|---|---|
| Q1 | u `dispatchKeyEvent` zamenjen redosled: `super.dispatchKeyEvent(event) \|\| SplashTiming.swallowsKey(...)` (prvi ekran dobija OK pre gutanja) | 45/45 zeleno | **ne štiti** |

Ugovorni test traži samo da se tekst poziva `swallowsKey(...)` nalazi u MainActivity, ne i da ide pre `super`. To je granica tekstualnog ugovora bez UI testa.

## 5. Nalazi

- **N1 (CONCERNS, zatvara Boby na TV-u):** ponašanje „OK tokom splasha ne stiže do prvog ekrana“ nije dokazano ni testom ni snimkom (#170 nije pritiskao OK). Predlog: na sledećoj TV sesiji, hladni start (force-stop) i odmah nekoliko puta OK i D-pad dole tokom splasha; očekivano: posle splasha fokus je na prvom elementu prvog ekrana i ništa nije aktivirano. Upisati u `tv-provere.md` kao deo R1. Bez nove zavisnosti i bez novog koda.
- **N2 (predlog Amelii, nije uslov):** ugovorni test može da traži da `swallowsKey(` u `dispatchKeyEvent` stoji pre `super.dispatchKeyEvent(` (Q1 bi tada pao). Jeftino, ali i dalje tekstualno.
- **N3 (za kasnije):** kad Compose UI testovi stignu sa pričom 0.3 (uz Bobyjevo DA za `ui-test`), dodati jedan pravi test: OK tokom splasha ne aktivira prvi ekran. Tada se N1 zatvara i automatski.
- **M2 (Sally, dokumentacija):** posle Back na Androidu 12 ponovno otvaranje je topli start bez splasha. Kod je ispravan; BRAND.md se usklađuje.
