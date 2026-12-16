# Review: currency and verification of named technologies

- Reviewer: currency check (web + Maven metadata), 2026-12-17
- Scope: `ARCHITECTURE-SPINE.md` Stack table; `ODLUKE-I-OBRAZLOZENJA.md` §2–9, §14
- Files under review were NOT edited.

## Verdict

**PASS with 2 medium and 3 low findings.** Every version in the Stack table exists and, except the Gradle wrapper, is the latest stable on 2026-12-17. Licenses and the security-crypto deprecation claim are correct. The main risk is the Kotlin 2.5.0 override on AGP 9.5.3: it is needed, but the KGP 2.5.0 / AGP 9.5 pairing is outside JetBrains' published tested range, and the override mechanism is not specified.

## 1. Versions (maven-metadata.xml, fetched 2026-12-17)

| Item | Doc | Latest stable found | Status |
| --- | --- | --- | --- |
| AGP `com.android.tools.build:gradle` | 9.5.3 | 9.5.3 (9.6.0-rc01 is newest, not stable) | OK |
| Gradle wrapper | 9.6.0 | 9.9.4 current; 9.6.1 patch exists | Not "latest" (see F-3) |
| Kotlin (KGP, compose plugin, serialization plugin) | 2.5.0 | 2.5.0 | OK |
| Compose BOM | 2026.12.00 | 2026.12.00; BOM maps ui, foundation, ui-test-junit4 to 1.13.1 | OK |
| androidx.tv:tv-material | 1.1.0 | 1.1.0 (2026-05-06) | OK |
| activity-compose | 1.13.0 | 1.13.0 (1.14.0-alpha03 newer, not stable) | OK |
| lifecycle viewmodel-compose / runtime-compose | 2.11.1 | 2.11.1 (2.12.0-rc01 newer, not stable) | OK |
| kotlinx-coroutines-android / -test | 1.11.0 | 1.11.0 | OK |
| kotlinx-serialization-json | 1.13.0 | 1.13.0 | OK |
| okhttp / mockwebserver3 | 5.5.1 | 5.5.1 | OK |
| coil3 coil-compose / coil-network-okhttp | 3.7.0 | 3.7.0 (2026-12-08) | OK |
| junit:junit | 4.13.2 | 4.13.2 | OK |
| anthropic-java (rejected, §9) | 3.24.0 | 3.24.0 (2026-12-16) | OK |
| compileSdk/targetSdk 36 | — | AGP 9.5 supports up to API 37 | OK (37 possible, not required) |

## 2. Compatibility

Source: https://developer.android.com/build/releases/gradle-plugin (AGP 9.5 table: Gradle min 9.6.0, JDK 17, build-tools 36.0.0, max API 37).

- AGP 9.5.3 + Gradle 9.6.0 + JDK 17 + compileSdk 36: **compatible** (exact minimums).
- AGP 9.5.3 built-in Kotlin: confirmed. `gradle-9.5.3.pom` has a runtime dependency on `kotlin-gradle-plugin` and `kotlin-stdlib` **2.2.10**. AGP 9.0–9.5 use 2.2.10 as default and minimum; AGP 9.6 changes the default to 2.5.0 (https://developer.android.com/build/migrate-to-built-in-kotlin). §9 claim "AGP 9.5.3 nosi ugrađeni Kotlin 2.2.10" is **correct** and can drop the "pretpostavka" label.
- Is the 2.5.0 pin needed? **Yes, verified.** Library POMs: coil-core-android 3.7.0 depends on kotlin-stdlib **2.5.0**, kotlinx-serialization-core 1.13.0 on **2.4.10**. A 2.2.10 compiler cannot read that metadata, so staying on AGP's default would fail.
- How to override (official): declare `org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0` on the top-level `buildscript { dependencies { classpath(...) } }`; or declare `org.jetbrains.kotlin.plugin.compose` / `...plugin.serialization` with version ≥2.2.10 in the top-level `plugins {}` and Gradle aligns KGP to it. Do **not** apply `org.jetbrains.kotlin.android` (fails under built-in Kotlin). A known pitfall: mixing a buildscript classpath KGP with `kotlin(...) version "X"` in `plugins {}` gives "plugin is already on the classpath with an unknown version" (kotlinlang Slack thread).
- Compose compiler plugin = Kotlin version: since Kotlin 2.0 the Compose compiler ships with Kotlin as `org.jetbrains.kotlin.plugin.compose`, same version. 2.5.0 exists for compose and serialization plugins. **OK**, as long as both are on `version.ref = "kotlin"` in the catalog.
- **KGP 2.5.0 official tested range:** Gradle 8.14–9.8.1, **AGP 8.8.2–9.4.1** (https://kotlinlang.org/docs/gradle-configure-project.html). AGP 9.5.3 is outside it. Usually works, possibly with a warning, but it is not a tested pairing.

## Findings

### F-1 (medium) Kotlin 2.5.0 on AGP 9.5.3 is outside JetBrains' tested range, and the override mechanism is unspecified
- Where: Spine Stack table; ODLUKE §9 "Napomena za build".
- Evidence: KGP 2.5.0 → AGP 8.8.2–9.4.1 (kotlinlang compatibility table). AGP 9.5.x has KGP 2.2.10 built in.
- Fix: (a) In §9, state the mechanism: `kotlin = "2.5.0"` in `libs.versions.toml`; top-level `plugins { alias(libs.plugins.kotlin.compose) apply false; alias(libs.plugins.kotlin.serialization) apply false }` (Gradle aligns KGP), with the `buildscript` classpath as fallback. Never `org.jetbrains.kotlin.android`. Do not combine the two forms. (b) Record the out-of-range pairing as a known risk. The first story checks `./gradlew buildEnvironment` (should show `kotlin-gradle-plugin:2.2.10 -> 2.5.0`) and builds without warnings. (c) Alternative to keep in reserve: AGP 9.6.0 (now rc01; stable expected soon) defaults to KGP 2.5.0 and removes the override. Note: it needs a newer Gradle, check its table.
- Change the "pretpostavka" wording. The need for 2.5.0 is now verified (Coil 3.7.0 needs stdlib 2.5.0); only the build mechanics remain to confirm.

### F-2 (medium) Netflix launch: `source=30` as query parameter vs. extra
- Where: ODLUKE §6 table (Netflix row).
- Evidence: Home Assistant docs and PR #48516 (tested on one Sony Google TV, 2026) use `https://www.netflix.com/title/<id>?source=30` **in the URL**. Older ADB/StackOverflow recipes use extra `source`="30" (String) with `/watch/<id>`. The doc picks the extra only.
- Fix: build the URI with `?source=30` AND put extra `source`="30". Both are harmless, and it covers both behaviours. Keep `titleLinkVerified=false` until the [TV] check. The claim is supported by sources, but only on one TV model, so the [TV] marker is right.

### F-3 (low) "Sve verzije ... poslednje stabilne" is not true for Gradle
- Gradle 9.6.0 is AGP 9.5's minimum, not the latest (9.9.4 current; 9.6.1 patch exists). Choosing the minimum is defensible, but the sentence in §9 is inaccurate.
- Fix: use **9.6.1** (same minor, bug fixes) or say "minimum for AGP 9.5". Do not go above **9.8.1** (KGP 2.5.0 max tested Gradle).

### F-4 (low) §9 "Napomena za build" labelled as assumption but partly verifiable now
- Covered in F-1: AGP 9.5.3 → KGP 2.2.10 is verified from the POM; the "kotlinx requires newer compiler" reasoning is verified (serialization-core 1.13.0 → stdlib 2.4.10; Coil 3.7.0 → 2.5.0). Coroutines 1.11.0 (2.2.20) and OkHttp 5.5.1 (2.1.21) would not force it alone.

### F-5 (low) TMDB provider IDs: US-verified, not RS-verified
- 8 / 337 / 1899 (and 1796 ads tier, 384 stale old Max) are confirmed live in the US on 2026-10-25 (jellypass PR #50) and historically (TMDbLib #482, TMDB talk). RS has not been checked. The doc already prescribes calling `/3/watch/providers/{movie,tv}?watch_region=RS` in the first story. Keep that as a blocking story task, not optional.

## 3. security-crypto deprecation (§9): CORRECT
- https://developer.android.com/jetpack/androidx/releases/security: 1.1.0-alpha07 (2025-04-09) and 1.1.0-beta01: "Deprecated all APIs in favour of existing platform APIs and direct use of Android Keystore." Stable 1.1.0 (2025-07-30) ships deprecated; no newer release. Direct Keystore (AD-1) is the recommended path.

## 4. Licenses (POM `<licenses>`): CORRECT
- tv-material, activity-compose, lifecycle-viewmodel-compose: Apache 2.0. kotlinx-serialization-json, kotlinx-coroutines-android, kotlin-gradle-plugin: Apache-2.0. okhttp, mockwebserver3: Apache 2.0. coil-compose: Apache 2.0. junit 4.13.2: **Eclipse Public License 1.0**. Gradle: Apache-2.0 (known; not re-fetched).

## 5. Facts that look asserted: checked
- `com.netflix.ninja`: supported (HA docs, ADB gists, StackOverflow, APKMirror Netflix Android TV). [TV] marker appropriate.
- `com.wbd.stream`: confirmed for the Android TV build on APKMirror across 1.0.0.84 to 7.0.0.70 (2026-04-20); package unchanged through the Max → HBO Max rebrand.
- `com.disney.disneyplus`: plausible (APKMirror Disney Android TV); not independently re-checked here. [TV] marker covers it.
- Netflix `source=30`: supported, see F-2.
- TMDB IDs: see F-5.
- Not in scope / not checked: Opus 5.5 / Haiku 5.5 prices in §2 (sourced from a 2026-11-03 cache; re-check on platform.claude.com before fixing the default limit), Wikidata property counts.

## Sources
- https://developer.android.com/build/releases/gradle-plugin
- https://developer.android.com/build/migrate-to-built-in-kotlin
- https://kotlinlang.org/docs/gradle-configure-project.html
- https://slack-chats.kotlinlang.org/t/33227324/if-i-wanted-to-use-the-built-in-kotlin-of-agp-9-1-0-com-andr
- https://developer.android.com/jetpack/androidx/releases/security
- https://dl.google.com/android/maven2/ and https://repo1.maven.org/maven2/ (maven-metadata.xml and POMs, 2026-12-17)
- https://services.gradle.org/versions/all
- https://github.com/home-assistant/home-assistant.io/pull/48516 ; https://www.home-assistant.io/integrations/androidtv_remote/
- https://www.apkmirror.com/apk/warnermedia-direct-llc/max-stream-hbo-tv-movies-android-tv/
- https://github.com/nicklongmore86/jellypass/pull/50 ; https://github.com/jellyfin/TMDbLib/issues/482 ; https://www.themoviedb.org/talk/605707962ac499002acc3e6a
