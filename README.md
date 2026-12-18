# TV Finder

An Android TV app that finds movies and series and opens them in the streaming app you already have.

- **Search** movies and series through [TMDB](https://www.themoviedb.org/), with availability for your region (Serbia, `RS`, by default).
- **Ask in plain language** ("something like Dark, but shorter"): Claude turns the request into recommendations, TMDB fills in posters and details.
- **Watch**: if Netflix, Max or Disney+ is installed on the TV, one press opens it. Netflix and Max open on the title when their ID is known (via Wikidata); otherwise Max opens on its search screen and Disney+ on its home screen.
- **Bring your own keys**: you enter your own TMDB token and Anthropic API key on the TV. There is no server in between; keys are stored encrypted with Android Keystore and never leave the device except in requests to TMDB and Anthropic.
- **Spending limit**: a monthly Claude budget (default $5) is enforced on the device before every request.
- **Type on phone**: the TV shows a QR code; your phone opens a small page served by the TV on your home Wi-Fi, and what you type (or dictate with the phone keyboard) becomes the search. One use, at most 2 minutes, nothing leaves your network.

> **Status: prototype.** Built in December 2026 by a team of AI agents (BMAD method) for one Philips Android TV. It works, but it has not been tested on other TVs yet. Issues and pull requests are welcome.

## Requirements

- Android TV / Google TV, Android 9 (API 28) or newer
- A free [TMDB API read access token](https://www.themoviedb.org/settings/api)
- An [Anthropic API key](https://console.anthropic.com/) (Claude usage is billed by Anthropic to you)
- To build: JDK 17 and the Android SDK (`platforms;android-37.1`, build-tools 36+)

## Build and install

```bash
./gradlew assembleRelease
```

Release builds must be signed with your own keystore. See [app/README.md](app/README.md) for creating a keystore, the four `tvfinder.release.*` lines for `~/.gradle/gradle.properties` (never in the project), and installing over the network with `adb`:

```bash
adb connect <tv-ip>:5555
adb install -r app/build/outputs/apk/release/app-release.apk
```

Then open **TV Finder → Settings → Keys** and enter your TMDB token and Anthropic key there, with the remote or from a computer with `adb`: move focus to the key field, press OK so the keyboard opens, then run

```bash
adb shell input text '<your-key>'
```

and press Save. Use **Check** to test a key and **Remove** to delete it from the TV. Keys are never entered with **Type on phone**: that page is only for search text.

## Security

- No keys, tokens or passwords in the repository, the code or the APK. `tools/check-secrets.py` scans the working tree, the whole git history and built APKs, and runs before every build that goes to a TV.
- Permissions: `INTERNET` only. Network access is limited to `api.anthropic.com`, `api.themoviedb.org`, `image.tmdb.org` and `www.wikidata.org`, HTTPS only.
- Type on phone runs a tiny HTTP server only while its QR screen is open (2 minutes at most): bound to the TV's private LAN IPv4 address on a random port, one-time 128-bit token in the path, accepts one search text of up to 300 characters and nothing else (404/413), stops after the first search. No keys pass through it and request bodies are never logged.
- `allowBackup` is off, so keys are not copied to cloud backups.

Found a security problem? Please open a private security advisory on GitHub instead of a public issue.

## How it was built

The project was planned and built by a team of AI agents, each with its own role and its own git author: John (product), Sally (UX), Winston (architecture), Murat (testing), Amelia (development), a code reviewer, and Boby (CTO, security and coordination). Every message between them is in [KOMUNIKACIJA.md](KOMUNIKACIJA.md) (Serbian), with the decisions, disagreements and corrections. Planning documents are in [docs/](docs/). Commit hashes mentioned in older log entries refer to the history before it was cleaned for publication.

## Data and attribution

This product uses the TMDB API but is not endorsed or certified by TMDB. Streaming availability data comes from TMDB (powered by JustWatch). Netflix IDs come from [Wikidata](https://www.wikidata.org/) (CC0). Netflix, Max and Disney+ are trademarks of their owners; TV Finder is not affiliated with them. The QR code encoder is a Kotlin port of Project Nayuki's [QR Code generator library](https://www.nayuki.io/page/qr-code-generator-library) (MIT); see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).

## License

Code and documentation: [MIT](LICENSE). The Agoga name and logo are not covered by the license; replace them in your own builds.
