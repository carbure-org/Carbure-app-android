<p align="center">
  <img src="store/icon.png" alt="Carbure" width="96">
</p>

<h1 align="center">Carbure for Android</h1>

<p align="center">
  <strong>English</strong> · <a href="README.fr.md">Français</a>
</p>

<p align="center">
  <strong>Take back control of your budget.</strong><br>
  The Android app of <a href="https://github.com/carbure-org/Carbure">Carbure</a>, the
  self-hosted household budget manager.
</p>

<p align="center">
  <strong>🔐 Fingerprint or face · 🔔 Push notifications · 🌍 Six languages</strong>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=org.carbure.app"><img src="https://img.shields.io/badge/Google_Play-Android-01875F?style=for-the-badge&logo=googleplay&logoColor=white" alt="Get it on Google Play (Android)"></a><br>
  <sub>📱 Free, without ads or data collection, connected to <strong>your</strong> server</sub>
</p>

<p align="center">
  <a href="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml"><img src="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fcarbure-org%2FCarbure-app-android%2Fbadges%2Fcoverage.json" alt="Line coverage of the unit tests"></a>
  <a href="https://github.com/carbure-org/Carbure-app-android/releases"><img src="https://img.shields.io/github/v/release/carbure-org/Carbure-app-android" alt="Release"></a>
  <a href="https://play.google.com/store/apps/details?id=org.carbure.app"><img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12 and later"></a>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Jetpack Compose"></a>
  <a href="https://carbure.org/en/applications-mobiles/"><img src="https://img.shields.io/badge/docs-carbure.org-EF4860" alt="Docs"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="License: MIT"></a>
</p>

<p align="center">
  <a href="https://www.youtube.com/watch?v=YqSUd7L9fPg"><img src="https://carbure.org/assets/mobile-apps-youtube-play.jpg" alt="Watch “Carbure on iPhone and Android: your budget in your pocket” on YouTube" width="100%"></a>
</p>

<p align="center">
  <img src="store/raw/tx.png" alt="Transactions of the month" width="22%">
  <img src="store/raw/budget.png" alt="Budgets of the month" width="22%">
  <img src="store/raw/insights.png" alt="Insights of the month" width="22%">
  <img src="store/raw/trend.png" alt="Trends over 24 months" width="22%">
</p>

The app connects to **your** Carbure server, through its REST API: no data goes through a
third-party service, except push notifications, which are off by default: once enabled,
they go through the [Carbure Push](https://carbure.org/en/applications-mobiles/#notifications-push) relay, then
Firebase Cloud Messaging. It is available on [**Google Play**](https://play.google.com/store/apps/details?id=org.carbure.app) (Android 12); the
[iPhone](https://github.com/carbure-org/Carbure-app-ios) app has the same screens.

👉 **Features in detail, screen by screen: [carbure.org/en/applications-mobiles](https://carbure.org/en/applications-mobiles/)**

## Features

- 🔐 **Login** to your server (API address), with **fingerprint or face** (strong biometrics:
  password encrypted by a Keystore key that requires biometrics at each use),
  **two-factor authentication** (TOTP code or recovery code, enrollment with recovery codes)
  and a **demo mode** on [demo.carbure.org](https://demo.carbure.org/).
- 🔗 **Login link** (App Link `https://carbure.org/app/?server=…&user=…`, or a QR code scanned
  by the camera): server and username filled in after confirmation.
- 🛡️ **Version check**: before each login, `GET /health`; the app refuses a server that
  requires a newer version of the app (`min_mobile_version`).
- 💳 **Transactions** of the month: categorization (category tree), checking off, filter of
  the transactions already checked.
- 🎯 **Budgets**: progress per category, ring of the budget spent, sub-budgets, transactions
  of the category, change of the amount of the month.
- 📊 **Insights**: insights of the server and a square chart (spent, planned, left).
- 📈 **Trends** over 24 months: income, spending, balance, selection of a month with the
  finger, summary (averages, cumulative balance, months over budget).
- 🔄 **Bank synchronization** with a live log (SSE).
- ⚙️ **Settings**: server, system / light / dark theme (saved in the profile), biometrics,
  test push notification.
- 🔔 **Push notifications** (FCM, "Notifications" channel; Google Play version only):
  synchronization, large expense, watched rule, budget reached.
- 🌍 **Languages**: French, English, German, Spanish, Italian and Portuguese, like the web
  portal and the iOS app (the language of the phone, or the one chosen for the app in the
  settings of Android 13 and later).

## Getting started

1. Install **Carbure** from [Google Play](https://play.google.com/store/apps/details?id=org.carbure.app)
   (Android 12 or later). Without Google services (a Fairphone on /e/OS, for example), the
   `foss` version is the same app without push notifications, built for F-Droid (see
   [Publishing on F-Droid](#publishing-on-f-droid)).
2. Enter the address of **your** Carbure server, or tap **Try the demo** to discover the
   app on [demo.carbure.org](https://demo.carbure.org/).
3. No server yet? Install one at home in a few minutes:
   [installation guide](https://carbure.org/en/installation/).

## Configuration

- **Server**: entered in the app (⚙ button of the login screen, or **Settings**); the
  default value is in `core/data/ServerConfiguration.kt`.
- **Identifier**: `org.carbure.app` (`applicationId` and `namespace`).
- **Push notifications**: the FCM token is sent to the server at each login
  (`platform: "android"`, with the model and the versions of Android and of the app). A
  token received after the login, or renewed by Firebase, is sent with `POST /device`
  (`PushRegistrar`, server 1.11.0 and later); the server goes through the Carbure Push
  relay, which holds the service account of the Firebase project.
- **App Links**: the `carbure.org` site must serve `/.well-known/assetlinks.json` with the
  SHA-256 fingerprint of the app signing key shown by the Play Console (Play App Signing;
  not the one of the upload key) so that the `https://carbure.org/app/…` links open the app
  directly (`adb shell pm get-app-links org.carbure.app` → `verified`).
- **Compatibility**: the server is not updated at the same time as the app; it only adds
  routes and optional parameters, and publishes the minimum version of the app in
  `GET /health`.

## Development

### Requirements

- **Java 25** for Gradle (the JDK of Android Studio works; otherwise Gradle downloads it,
  see `gradle/gradle-daemon-jvm.properties`) and the Android SDK (Android Studio, or the
  command-line tools); Gradle 9 through the `./gradlew` wrapper. The code compiles for
  Java 17.
- Android **12** (API 31) minimum, target API 36.
- A Carbure server (or the demo server); for local development, the server starts with
  `./start.sh` in the [Carbure](https://github.com/carbure-org/Carbure) repository
  (`http://10.0.2.2:8000/api/` from the emulator). Clear-text HTTP is allowed for the
  servers of the local network.

### Git hooks

Once per clone, the hooks of the repository (`.githooks/`) catch before a commit or a push
what the CI would refuse:

```bash
git config core.hooksPath .githooks
```

| Hook | Check |
|---|---|
| `pre-commit` | no secret (`google-services.json`, `keystore.properties`, keystores); `strings.xml` generated from `scripts/gen_strings.py` |
| `commit-msg` | Conventional Commits (`type(scope): description`), as the titles of the pull requests |
| `pre-push` | `./gradlew detekt testPlayDebugUnitTest` (a minute or two) |

`--no-verify` skips them (`git commit --no-verify`, `git push --no-verify`).

### Build and test

Two *flavors*: **`play`** for Google Play, with the push notifications of Firebase, and
**`foss`** for F-Droid, without any Google library, so without push (see
[Publishing on F-Droid](#publishing-on-f-droid)).

```bash
./gradlew assemblePlayDebug      # debug APK: app/build/outputs/apk/play/debug/
./gradlew installPlayDebug       # install on the connected device or emulator
./gradlew installFossDebug       # the F-Droid flavor, without push (same app identifier)
./gradlew testPlayDebugUnitTest  # unit tests (models, logic of the screens)
./gradlew jacocoUnitTestCoverageCheck  # tests + coverage, fails under 90 % of the logic
                                 # report: app/build/reports/jacoco/jacocoUnitTestReport/
./gradlew lintPlayDebug lintFossDebug  # Android lint, like the CI
./gradlew verifyRoborazziPlayDebug  # screen tests: compared with app/src/test/screenshots, like the CI
./gradlew recordRoborazziPlayDebug  # records the screenshots again after a wanted change of the UI
./gradlew detekt                 # static analysis (detekt, ktlint, Compose rules), like the CI
./gradlew detekt --auto-correct  # fixes the Kotlin formatting (ktlint)
./gradlew checkFossDependencies  # fails if the foss flavor depends on a Google library
./gradlew assembleRelease        # minified (R8) release builds of both flavors, unsigned without a key
./gradlew bundlePlayRelease      # Google Play App Bundle (R8), signed: see below
```

Before a release, check the compatibility with the server (a real Carbure server in
Docker, see [e2e/README.md](e2e/README.md)):

```bash
e2e/run.sh
```

### Code organization

Kotlin, **Jetpack Compose** (Material 3), Hilt, Retrofit + OkHttp, kotlinx.serialization,
Navigation Compose, androidx.biometric, Firebase Messaging (`play` flavor only). Same split
as the iOS app (MVVM): Compose screen → ViewModel → `CarbureRepository` (data of the month,
in memory) → `CarbureApi` (Retrofit).

| Folder (`app/src/main/java/org/carbure/app/`) | Content |
|---|---|
| `CarbureApplication.kt`, `MainActivity.kt`, `CarbureApp.kt` | Application (notification channel), single activity (notification permission, login links), navigation |
| `features/<screen>/` | Screens and ViewModels: login, splash, main, transaction, category, budget, insight, trend, banksync, settings, menu |
| `core/` | `data/` (repository, server configuration, login links), `network/` (API, session, interceptors), `services/` (encrypted credentials, device, FCM notifications), `theme/` |
| `shared/` | Components, theme, formats of amounts and dates, category icons |
| `app/src/play/`, `app/src/foss/` | Push of the flavors: `FirebasePushProvider` and `CarbureMessagingService` (FCM) in `play`, `NoPushProvider` in `foss` |
| `app/src/test/` | JUnit unit tests |
| `scripts/gen_strings.py` | Generates `values/strings.xml` (English) and `values-fr`, `-de`, `-es`, `-it`, `-pt` from a single table (one column per language) |
| `store/` | Google Play visuals |
| `fastlane/`, `fdroid/` | F-Droid listing and build recipe |

The texts of the app are changed in `scripts/gen_strings.py`, then:

```bash
python3 scripts/gen_strings.py
```

**Adding a language** (Dutch, `nl`, for example):

1. in `scripts/gen_strings.py`, add `"nl"` to `TRANSLATIONS` and the Dutch text as the last
   column of each row (the script checks that none is missing and that the `%1$s`/`%1$d`
   are those of the English text);
2. run `python3 scripts/gen_strings.py`, which writes `values-nl/strings.xml`;
3. add `<locale android:name="nl"/>` to `app/src/main/res/xml/locales_config.xml`, so that
   the language is offered in the settings of the app (Android 13 and later);
4. complete the list of languages in this README and in `README.fr.md`, then
   `./gradlew lintPlayDebug` (reports a missing translation).

### Publishing on Google Play

The App Bundle (`.aab`) is signed with the **upload key**; Google Play signs it again with
the app key (Play App Signing). The upload key and its passwords are **never** committed
(`.gitignore`: `keystore.properties`, `*.jks`).

**Locally**, with a `keystore.properties` file at the root of the project (or a link to the
one kept outside the repository):

```properties
storeFile=/path/to/carbure-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

```bash
./gradlew bundlePlayRelease
# app/build/outputs/bundle/playRelease/app-play-release.aab
```

**Version**: `versionName` and `versionCode` are written in `app/build.gradle.kts`, where
F-Droid reads them too. At each release, both change in one commit (`versionCode` + 1: each
upload to Google Play requires a greater one), then the `v<versionName>` tag is pushed.
Without `keystore.properties` or the variables below, the App Bundle is not signed.

**Through the CI**: the `Release` workflow builds the signed App Bundle and the signed
F-Droid APK (see [Publishing on F-Droid](#publishing-on-f-droid)) at each `vX.Y.Z` tag
(attached to the GitHub release, with their SHA-256) or on demand (*Run workflow*,
artifacts of the run). The workflow fails if the tag is not `v<versionName>` or if the
`versionCode` is not greater than the one of the previous tag. Secrets of the repository:

| Secret | Content |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | the `.jks` file in base64 (`base64 -w0 carbure-upload.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | password of the keystore |
| `ANDROID_KEY_ALIAS` | alias of the key (`upload`) |
| `ANDROID_KEY_PASSWORD` | password of the key |
| `GOOGLE_SERVICES_JSON_BASE64` | `app/google-services.json` of the Firebase project, in base64 (`base64 -w0 google-services.json`): without it, the release fails |
| `ANDROID_FOSS_KEYSTORE_BASE64` | the keystore of the foss key (`carbure-foss-release.p12`) in base64 |
| `ANDROID_FOSS_KEYSTORE_PASSWORD`, `ANDROID_FOSS_KEY_ALIAS`, `ANDROID_FOSS_KEY_PASSWORD` | its passwords and alias (`carbure-foss`) |

**Push notifications**: without `app/google-services.json` (never committed, see
`.gitignore`), the app builds and works, without push. With this file of the Carbure
Firebase project, the Google Services plugin is downloaded and applied automatically
(without it, it is not even downloaded); the release writes it from the
`GOOGLE_SERVICES_JSON_BASE64` secret. The CI of the pull requests
(`.github/workflows/ci.yml`) builds and tests the app without Firebase.

### Publishing on F-Droid

The **`foss`** flavor is the one of F-Droid (and of phones without Google services, like a
Fairphone on /e/OS): no proprietary Google library, checked by
`./gradlew checkFossDependencies` in the CI. As the server can only send push through
Firebase, it has **no notifications**: no Firebase service, no `POST_NOTIFICATIONS`
permission, and the settings say that this version cannot receive any.

- **Reproducible build**: F-Droid builds the `foss` flavor itself from the `v<versionName>`
  tag (JDK 21, without the `gradle/gradle-daemon-jvm.properties` file, without any change to
  the build files), checks that its unsigned APK is `carbure-foss-<version>.apk` of the
  GitHub release without its signature, then distributes the latter, signed with **our
  foss key** (SHA-256 fingerprint of the certificate
  `d825675b1ed49fbc689b3226ee2178b4401f45c5f83a74248ecdaed925617947`,
  `AllowedAPKSigningKeys` of the recipe). The `Release` workflow builds this APK like
  F-Droid, checks its signature and builds it a second time, unsigned, to compare them
  (`apksigcopier compare`). The build is deterministic: no git hash
  (`vcsInfo.include = false`), no encrypted list of dependencies, no date or path.
- **Foss key**: separate from the upload key and the Google Play key. It must never be lost
  (without it, no more updates for F-Droid users): locally, `foss.storeFile`,
  `foss.storePassword`, `foss.keyAlias`, `foss.keyPassword` in `keystore.properties`. The
  Google Play app and the F-Droid one have the same identifier but not the same signature:
  one must be uninstalled to install the other.
- **Recipe**: `fdroid/org.carbure.app.yml`, to submit by a merge request to the
  [fdroiddata](https://gitlab.com/fdroid/fdroiddata) repository. Then F-Droid follows the new
  tags on its own (`UpdateCheckMode: Tags`), with the `versionName` and `versionCode` of
  `app/build.gradle.kts`.
- **Listing**: title, descriptions, icon, screenshots and release notes in
  `fastlane/metadata/android/<language>/`, read by F-Droid at each version. The notes of a
  release go in `changelogs/<versionCode>.txt` (500 characters at most).
- **App Links**: so that the `https://carbure.org/app/…` links also open the F-Droid app,
  `assetlinks.json` must also list the fingerprint of the foss key above.

## Support

<p>
  <a href="https://discord.gg/QsxYw4Rx9D"><img src="https://img.shields.io/badge/Discord-Join%20the%20server-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Join the Carbure Discord server"></a>
  <a href="https://www.youtube.com/@carbure-org"><img src="https://img.shields.io/badge/YouTube-Watch%20the%20videos-FF0000?style=for-the-badge&logo=youtube&logoColor=white" alt="Watch the Carbure videos on YouTube"></a>
</p>

Questions and help on [Discord](https://discord.gg/QsxYw4Rx9D), FAQ in the
[support pages](https://carbure.org/en/assistance/). A bug of the app?
[Open an issue](https://github.com/carbure-org/Carbure-app-android/issues); a bug of the
server goes to the [Carbure](https://github.com/carbure-org/Carbure/issues) repository. A
security vulnerability is reported privately
([SECURITY.md](https://github.com/carbure-org/Carbure/blob/main/SECURITY.md)).

## Contributing

Contributions are welcome: read [AGENTS.md](AGENTS.md) (coding rules, issues, branches and
pull requests) and pick an [open issue](https://github.com/carbure-org/Carbure-app-android/issues). If Carbure is useful to you, a ⭐ on
the [main repository](https://github.com/carbure-org/Carbure) helps other people discover
it.

## License

[MIT](LICENSE) © 2023-2026 Ludovic Toinel, like the Carbure server.
