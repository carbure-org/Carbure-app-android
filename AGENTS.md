# AGENTS.md

Rules for coding agents and contributors on Carbure for Android (same conventions as
[Carbure](https://github.com/carbure-org/Carbure/blob/main/AGENTS.md)). Pending work:
the [issues](https://github.com/carbure-org/Carbure-app-android/issues).

## Project

Android app of Carbure, client of the REST API of a Carbure server; same screens as the
iOS app (`carbure-org/Carbure-app-ios`). Kotlin, Jetpack Compose (Material 3), Hilt,
Retrofit + OkHttp, kotlinx.serialization, Navigation Compose, androidx.biometric. Two
flavors: **`play`** (Google Play, push notifications by Firebase Cloud Messaging through
the Carbure Push relay) and **`foss`** (F-Droid, no Google library, no push). Android 12
(API 31) minimum, target API 36.

## Specifications and documentation

The specifications of Carbure (features, API of the server, data model, security, mobile
apps) and the user documentation live in the documentation repository
[carbure-org/Carbure-docs](https://github.com/carbure-org/Carbure-docs), published on
[carbure.org](https://carbure.org/); the screens of the app are specified on the page
**Applications mobiles** (`docs/applications-mobiles.md` and `.en.md`). Read them before
changing a behavior shared with the server or the iOS app; a change of behavior updates
them in a pull request there (French `page.md` and English `page.en.md`), linked to the one
of this repository. The App Links file `docs/.well-known/assetlinks.json` lives there too.

## Layout

| Path | Content |
|---|---|
| `app/src/main/java/org/carbure/app/` | `CarbureApplication`, `MainActivity` (single activity, login links), `CarbureApp` (navigation) |
| `…/features/<screen>/` | Compose screens and their ViewModels: login, splash, main, transaction, category, budget, insight, trend, banksync, settings, menu |
| `…/core/` | `data/` (`CarbureRepository`, server configuration, login links), `network/` (`CarbureApi` Retrofit, session, interceptors), `services/` (encrypted credentials, device, push), `theme/` |
| `…/shared/` | Components, theme, amount and date formats, category icons, error messages |
| `app/src/play/`, `app/src/foss/` | Push of each flavor: `FirebasePushProvider` + `CarbureMessagingService` (play), `NoPushProvider` (foss) |
| `app/src/test/` | JUnit unit tests on the JVM (models, ViewModels, repository, network) |
| `app/src/androidTest/` | Device tests on an emulator: Compose screens in `ui/`, start of the app, links, Keystore in `device/` |
| `app/src/sharedTest/` | Fakes shared by both (server, session, credentials, biometrics) |
| `scripts/gen_strings.py` | Single table of the texts: generates `values/strings.xml` and `values-fr`, `-de`, `-es`, `-it`, `-pt` |
| `e2e/` | Compatibility tests against a real Carbure server in Docker (`e2e/run.sh`) |
| `fastlane/`, `fdroid/` | F-Droid listing and build recipe |
| `store/` | Google Play visuals |

## Commands

```bash
./gradlew assemblePlayDebug              # debug APK
./gradlew jacocoUnitTestCoverageCheck    # unit tests + coverage (≥ 90 % of the logic), as the CI
./gradlew lintPlayDebug lintFossDebug    # Android lint, as the CI
./gradlew connectedPlayDebugAndroidTest  # device tests on the running emulator, as the CI (API 31 and 36); clears the data of the app
./gradlew detekt                         # detekt + ktlint + Compose rules, as the CI (--auto-correct formats)
./gradlew checkFossDependencies          # foss flavor without any Google library
./gradlew assembleDebug assembleRelease  # both flavors, release minified by R8, as the CI
python3 scripts/gen_strings.py           # after changing a text
e2e/run.sh                               # before a release: against a real server (../Carbure)
cd store && python3 generate.py android  # Google Play visuals (Pillow) from store/raw/ (demo mode, French, 9:41):
                                         # titled 1260 × 2520, feature-graphic.png 1024 × 500, 512 px icon
```

## Local environment

- LF line endings.
- Git hooks of the repository, once per clone: `git config core.hooksPath .githooks`
  (pre-commit: no secret, `strings.xml` generated; commit-msg: Conventional Commits;
  pre-push: detekt and unit tests). The CI stays the reference.
- Machine-specific notes (JDK, Android SDK, emulator) go in an untracked
  `CLAUDE.local.md`, not here.

## Feature parity

The Android app and the iOS app (`carbure-org/Carbure-app-ios`) offer **the same features**:
same screens, same behaviors, same data shown, same texts in the 6 languages. Only the look
and the conventions of each platform differ.

- **The first app that implements a feature is the reference.** The second app follows
  it: read its pull request and its code first, then reproduce its behavior, its texts
  (same wording in every language) and its API calls. Diverge only for a platform constraint, and
  say why in the pull requests of both apps.
- A feature, or a change of behavior, in this app opens an issue in
  `carbure-org/Carbure-app-ios` (same title, link to this PR, same milestone), unless it
  exists; the PR links it. A feature is finished when both apps ship it.
- When the second app finds a gap or a better solution, it says so in an issue of the
  first app instead of silently doing something else.
- The page **Applications mobiles** of Carbure-docs describes the feature once for both
  apps.
- Only a feature that cannot exist on the other platform (for example a flavor, a store or
  a system integration) stays in one app; its PR says so.

## Rules

- **MVVM**, same split as the iOS app: Compose screen (no logic) → ViewModel (state) →
  `CarbureRepository` → `CarbureApi`. A feature added to one app
  is added to the other (see [Feature parity](#feature-parity)).
- **Texts**: every user-facing string is a resource, written in `scripts/gen_strings.py`
  in the 6 languages of the portal (en, fr, de, es, it, pt; same `%1$s` placeholders),
  never by hand in `values*/strings.xml`.
- **Compatibility with the server**: the server is not updated with the app; it only adds
  routes and optional fields, and publishes the oldest app it supports in `GET /health`
  (`min_mobile_version`). Decode new fields as optional so that the app keeps working with
  an older server; never rely on an unreleased route.
- **foss**: no proprietary Google library (checked by `checkFossDependencies`); the push
  code stays behind the flavor's provider.
- **Accessibility**: content descriptions on icons and interactive elements, contrast of
  the Material 3 theme kept (WCAG 2.2 AA).
- **Secrets**: never commit `app/google-services.json`, `keystore.properties` or a
  keystore (`.gitignore`); never log a password, a token or a push token.
- **Release**: `versionName` and `versionCode` (+ 1) change together in
  `app/build.gradle.kts`, with the release notes
  `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` (every locale, 500
  characters at most), then the tag `v<versionName>` is pushed: `release.yml` publishes the
  GitHub release (AAB + F-Droid APK) and sends the AAB to the internal testing track of
  Google Play; promotion to production is done by hand in the Play Console.
- **Tests**: the CI of every carbure-org repository runs only the lint and the unit tests
  (and builds). End-to-end tests run only in
  [Carbure-release](https://github.com/carbure-org/Carbure-release), on the complete
  environment (`./run.sh`: every component together, before a release); a component keeps
  its end-to-end tests in its repository, but no CI job of its own runs them.
- README in English with its French version (see [README](#readme)); code, comments,
  commits in English.

## README

Shared by every carbure-org repository:

- `README.md` in English, `README.fr.md` its French version, changed together; a language
  switch at the top of both.
- Header, in this order: icon, title, language switch, tagline, highlights line, call to
  action (demo or store buttons), badges, then the YouTube video of the project if it has
  one (server: the teaser; mobile apps: the mobile video).
- Badges, flat style, in this order: CI (one or more workflows) · version · platform ·
  stack · docs · license.
- Chapters, in this order: Features, the presentation chapters of the project, Getting
  started, its technical chapters, Development, Support, Contributing, License (in French:
  Fonctionnalités, Démarrer, Développement, Assistance, Contribuer, Licence).
- The Carbure README presents the server; each mobile app is presented in its own
  repository; the organization profile (`carbure-org/.github`) presents the whole project.

## Issues, branches, PRs and commits

- Every change starts from an issue; the PR says `Closes #<n>`.
- Never push to `main`: branch from `origin/main` as `<type>/<issue>-<short-topic>`.
- PRs are squash-merged and the **PR title becomes the commit of `main`**: it follows
  [Conventional Commits](https://www.conventionalcommits.org/), checked by CI:
  `type(scope): description`
  — English, imperative, lowercase start, no final period (types `feat`, `fix`,
  `security`, `perf`, `refactor`, `docs`, `test`, `ci`, `chore`, `build`, `revert`;
  breaking change `type(scope)!: …`).
- Commit messages inside a branch: same format; body = bullet list of changes.
- A PR that takes up someone else's work credits them: the squash commit ends with
  `Co-authored-by: Name <id+login@users.noreply.github.com>`, and the PR body says where
  the work comes from.
- Label the PR with its kind (`enhancement`, `bug`, `documentation`…).

## Definition of done

- Feature parity: the iOS app already has the feature, or its issue in
  `carbure-org/Carbure-app-ios` is open and linked (or the PR says why the feature is Android-only).
- Unit tests green with coverage ≥ 90 %, lint and detekt clean (a finding is fixed, or suppressed in place with its reason), `checkFossDependencies` green, debug
  and release builds of both flavors (CI).
- New logic tested (ViewModel, repository, models).
- Change of an API call: `e2e/run.sh` green against the current server.
- Follow-up work in a GitHub issue, `README.md` and `README.fr.md` updated if behavior changes, and the page
  **Applications mobiles** of Carbure-docs (French **and** English).
