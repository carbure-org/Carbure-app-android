<p align="center">
  <img src="store/icon.png" alt="Carbure" width="96">
</p>

<h1 align="center">Carbure pour Android</h1>

<p align="center">
  <a href="README.md">English</a> · <strong>Français</strong>
</p>

<p align="center">
  <strong>Reprenez le contrôle de votre budget.</strong><br>
  L'application Android de <a href="https://github.com/carbure-org/Carbure">Carbure</a>, le
  gestionnaire de budget du foyer auto-hébergé.
</p>

<p align="center">
  <strong>🔐 Empreinte ou visage · 🔔 Notifications push · 🌍 Six langues</strong>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=org.carbure.app"><img src="https://img.shields.io/badge/Google_Play-Android-01875F?style=for-the-badge&logo=googleplay&logoColor=white" alt="Disponible sur Google Play (Android)"></a><br>
  <sub>📱 Gratuite, sans publicité ni collecte de données, connectée à <strong>votre</strong> serveur</sub>
</p>

<p align="center">
  <a href="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml"><img src="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <a href="https://github.com/carbure-org/Carbure-app-android/actions/workflows/ci.yml"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fcarbure-org%2FCarbure-app-android%2Fbadges%2Fcoverage.json" alt="Couverture des tests unitaires (lignes)"></a>
  <a href="https://github.com/carbure-org/Carbure-app-android/releases"><img src="https://img.shields.io/github/v/release/carbure-org/Carbure-app-android" alt="Release"></a>
  <a href="https://play.google.com/store/apps/details?id=org.carbure.app"><img src="https://img.shields.io/badge/Android-12%2B-3DDC84?logo=android&logoColor=white" alt="Android 12 et plus"></a>
  <a href="https://kotlinlang.org/"><img src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin, Jetpack Compose"></a>
  <a href="https://carbure.org/applications-mobiles/"><img src="https://img.shields.io/badge/docs-carbure.org-EF4860" alt="Documentation"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="Licence MIT"></a>
</p>

<p align="center">
  <a href="https://www.youtube.com/watch?v=YqSUd7L9fPg"><img src="https://carbure.org/assets/mobile-apps-youtube-play.jpg" alt="Voir la vidéo « Carbure sur iPhone et Android : votre budget, dans votre poche » sur YouTube" width="100%"></a>
</p>

<p align="center">
  <img src="store/raw/tx.png" alt="Transactions du mois" width="22%">
  <img src="store/raw/budget.png" alt="Budgets du mois" width="22%">
  <img src="store/raw/insights.png" alt="Aperçus du mois" width="22%">
  <img src="store/raw/trend.png" alt="Tendances sur 24 mois" width="22%">
</p>

L'app se connecte à **votre** serveur Carbure, par son API REST : aucune donnée ne passe
par un service tiers, sauf les notifications push, désactivées par défaut : une fois
activées, elles passent par le relais [Carbure Push](https://carbure.org/applications-mobiles/#notifications-push), puis Firebase
Cloud Messaging. Elle est disponible sur
[**Google Play**](https://play.google.com/store/apps/details?id=org.carbure.app) (Android 12) ;
l'app [iPhone](https://github.com/carbure-org/Carbure-app-ios) offre les mêmes écrans.

👉 **Fonctionnalités détaillées, écran par écran : [carbure.org/applications-mobiles](https://carbure.org/applications-mobiles/)**

## Fonctionnalités

- 🔐 **Connexion** à son serveur (adresse de l'API), avec **empreinte ou visage** (biométrie
  forte : mot de passe chiffré par une clé du Keystore qui exige la biométrie à chaque
  usage), **double authentification** (code TOTP ou code de secours, enrôlement avec codes
  de secours) et **mode démo** sur [demo.carbure.org](https://demo.carbure.org/).
- 🔗 **Lien de connexion** (App Link `https://carbure.org/app/?server=…&user=…`, ou QR code
  scanné par l'appareil photo) : serveur et identifiant pré-remplis après confirmation.
- 🛡️ **Contrôle de version** : avant chaque connexion, `GET /health` ; l'app refuse un serveur
  qui exige une version plus récente (`min_mobile_version`).
- 💳 **Transactions** du mois : catégorisation (arborescence des catégories), pointage, filtre
  des transactions déjà pointées.
- 🎯 **Budgets** : progression par catégorie, anneau du budget consommé, sous-budgets,
  transactions de la catégorie, modification du montant du mois.
- 📊 **Aperçus** : insights du serveur et graphique en carrés (dépensé, prévu, reste).
- 📈 **Tendances** sur 24 mois : revenus, dépenses, solde, sélection d'un mois au doigt,
  synthèse (moyennes, solde cumulé, mois en dépassement).
- 🔄 **Synchronisation bancaire** avec journal en direct (SSE).
- ⚙️ **Réglages** : serveur, thème système / clair / sombre (enregistré dans le profil),
  biométrie, notification push de test.
- 🔔 **Notifications push** (FCM, canal « Notifications » ; version Google Play seulement) :
  synchronisation, dépense importante, règle surveillée, budget atteint.
- 🌍 **Langues** : français, anglais, allemand, espagnol, italien et portugais, comme le
  portail web et l'app iOS (celle du téléphone, ou celle choisie pour l'app dans les
  réglages d'Android 13 et suivants).

## Démarrer

1. Installez **Carbure** depuis [Google Play](https://play.google.com/store/apps/details?id=org.carbure.app)
   (Android 12 ou plus). Sans services Google (un Fairphone sous /e/OS, par exemple), la
   version `foss` est la même app sans notifications push, construite pour F-Droid (voir
   [Publier sur F-Droid](#publier-sur-f-droid)).
2. Saisissez l'adresse de **votre** serveur Carbure, ou touchez **Essayer la démo** pour
   découvrir l'app sur [demo.carbure.org](https://demo.carbure.org/).
3. Pas encore de serveur ? Installez-le chez vous en quelques minutes :
   [guide d'installation](https://carbure.org/installation/).

## Configuration

- **Serveur** : saisi dans l'app (bouton ⚙ de l'écran de connexion, ou **Réglages**) ;
  la valeur par défaut est dans `core/data/ServerConfiguration.kt`.
- **Identifiant** : `org.carbure.app` (`applicationId` et `namespace`).
- **Notifications push** : le jeton FCM est envoyé au serveur à chaque connexion
  (`platform: "android"`, avec le modèle et les versions d'Android et de l'app). Un jeton
  arrivé après la connexion, ou renouvelé par Firebase, est envoyé par `POST /device`
  (`PushRegistrar`, serveur 1.11.0 et plus) ; le serveur passe par le relais Carbure Push,
  qui détient le compte de service du projet Firebase.
- **App Links** : le site `carbure.org` doit servir `/.well-known/assetlinks.json` avec
  l'empreinte SHA-256 de la clé de signature de l'app affichée par la Play Console
(Play App Signing ; pas celle de la clé d'upload) pour que
  les liens `https://carbure.org/app/…` ouvrent l'app directement
  (`adb shell pm get-app-links org.carbure.app` → `verified`).
- **Compatibilité** : le serveur n'est pas mis à jour en même temps que l'app ; il
  n'ajoute que des routes et des paramètres facultatifs, et publie la version minimale de
  l'app dans `GET /health`.

## Développement

### Prérequis

- **Java 25** pour Gradle (le JDK d'Android Studio convient ; sinon Gradle le télécharge,
  voir `gradle/gradle-daemon-jvm.properties`) et le SDK Android (Android Studio, ou les
  outils en ligne de commande) ; Gradle 9 par le wrapper `./gradlew`. Le code compile
  pour Java 17.
- Android **12** (API 31) minimum, cible API 36.
- Un serveur Carbure (ou le serveur de démo) ; pour développer en local, le serveur se
  lance avec `./start.sh` dans le dépôt [Carbure](https://github.com/carbure-org/Carbure)
  (`http://10.0.2.2:8000/api/` depuis l'émulateur). Le HTTP en clair est autorisé pour
  les serveurs du réseau local.

### Hooks git

Une fois par clone, les hooks du dépôt (`.githooks/`) attrapent avant un commit ou un push
ce que la CI refuserait :

```bash
git config core.hooksPath .githooks
```

| Hook | Vérification |
|---|---|
| `pre-commit` | aucun secret (`google-services.json`, `keystore.properties`, keystores) ; `strings.xml` générés depuis `scripts/gen_strings.py` |
| `commit-msg` | Conventional Commits (`type(scope): description`), comme les titres des pull requests |
| `pre-push` | `./gradlew detekt testPlayDebugUnitTest` (une à deux minutes) |

`--no-verify` les saute (`git commit --no-verify`, `git push --no-verify`).

### Compiler et tester

Deux variantes (*flavors*) : **`play`** pour Google Play, avec les notifications push de
Firebase, et **`foss`** pour F-Droid, sans aucune bibliothèque de Google, donc sans push
(voir [Publier sur F-Droid](#publier-sur-f-droid)).

```bash
./gradlew assemblePlayDebug      # APK de debug : app/build/outputs/apk/play/debug/
./gradlew installPlayDebug       # installer sur l'appareil ou l'émulateur connecté
./gradlew installFossDebug       # la variante F-Droid, sans push (même identifiant d'app)
./gradlew testPlayDebugUnitTest  # tests unitaires (modèles, logique des écrans)
./gradlew jacocoUnitTestCoverageCheck  # tests + couverture, échoue sous 90 % de la logique
                                 # rapport : app/build/reports/jacoco/jacocoUnitTestReport/
./gradlew lintPlayDebug lintFossDebug  # lint Android, comme la CI
./gradlew verifyRoborazziPlayDebug  # tests d'écran : comparés à app/src/test/screenshots, comme la CI
./gradlew recordRoborazziPlayDebug  # réenregistre les captures après un changement voulu de l'interface
./gradlew detekt                 # analyse statique (detekt, ktlint, règles Compose), comme la CI
./gradlew detekt --auto-correct  # corrige la mise en forme du Kotlin (ktlint)
./gradlew checkFossDependencies  # échoue si la variante foss dépend d'une bibliothèque de Google
./gradlew assembleRelease        # builds release minifiés (R8) des deux variantes, non signés sans clé
./gradlew bundlePlayRelease      # App Bundle de Google Play (R8), signé : voir ci-dessous
```

Avant une release, vérifier la compatibilité avec le serveur (vrai serveur Carbure dans
Docker, voir [e2e/README.md](e2e/README.md)) :

```bash
e2e/run.sh
```

### Organisation du code

Kotlin, **Jetpack Compose** (Material 3), Hilt, Retrofit + OkHttp, kotlinx.serialization,
Navigation Compose, androidx.biometric, Firebase Messaging (variante `play` seulement).
Même découpage que l'app iOS
(MVVM) : écran Compose → ViewModel → `CarbureRepository` (données du mois, en mémoire) →
`CarbureApi` (Retrofit).

| Dossier (`app/src/main/java/org/carbure/app/`) | Contenu |
|---|---|
| `CarbureApplication.kt`, `MainActivity.kt`, `CarbureApp.kt` | Application (canal de notifications), activité unique (permission de notifications, liens de connexion), navigation |
| `features/<écran>/` | Écrans et ViewModels : login, splash, main, transaction, category, budget, insight, trend, banksync, settings, menu |
| `core/` | `data/` (dépôt, configuration du serveur, liens de connexion), `network/` (API, session, intercepteurs), `services/` (identifiants chiffrés, appareil, notifications FCM), `theme/` |
| `shared/` | Composants, thème, formats des montants et des dates, icônes des catégories |
| `app/src/play/`, `app/src/foss/` | Push des variantes : `FirebasePushProvider` et `CarbureMessagingService` (FCM) dans `play`, `NoPushProvider` dans `foss` |
| `app/src/test/` | Tests unitaires JUnit |
| `scripts/gen_strings.py` | Génère `values/strings.xml` (anglais) et `values-fr`, `-de`, `-es`, `-it`, `-pt` depuis une seule table (une colonne par langue) |
| `store/` | Visuels de Google Play |
| `fastlane/`, `fdroid/` | Fiche F-Droid et recette de construction |

Les textes de l'app se modifient dans `scripts/gen_strings.py`, puis :

```bash
python3 scripts/gen_strings.py
```

**Ajouter une langue** (par exemple le néerlandais, `nl`) :

1. dans `scripts/gen_strings.py`, ajouter `"nl"` à `TRANSLATIONS` et le texte néerlandais
   en dernière colonne de chaque ligne (le script vérifie qu'aucune ne manque et que les
   `%1$s`/`%1$d` sont ceux de l'anglais) ;
2. lancer `python3 scripts/gen_strings.py`, qui écrit `values-nl/strings.xml` ;
3. ajouter `<locale android:name="nl"/>` à `app/src/main/res/xml/locales_config.xml`, pour
   que la langue soit proposée dans les réglages de l'app (Android 13 et suivants) ;
4. compléter la liste des langues de ce README et de `README.md`, puis `./gradlew lintPlayDebug`
   (signale une traduction manquante).

### Publier sur Google Play

L'App Bundle (`.aab`) est signé avec la **clé d'upload** ; Google Play le re-signe avec la
clé de l'app (Play App Signing). La clé d'upload et ses mots de passe ne sont **jamais**
versionnés (`.gitignore` : `keystore.properties`, `*.jks`).

**En local**, avec un fichier `keystore.properties` à la racine du projet (ou un lien vers
celui gardé hors du dépôt) :

```properties
storeFile=/chemin/vers/carbure-upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```

```bash
./gradlew bundlePlayRelease
# app/build/outputs/bundle/playRelease/app-play-release.aab
```

**Version** : `versionName` et `versionCode` sont écrits dans `app/build.gradle.kts`, où
F-Droid les lit aussi. À chaque release, les deux changent dans un commit (`versionCode` + 1 :
chaque envoi sur Google Play en exige un plus grand), puis le tag `v<versionName>` est poussé.
Sans `keystore.properties` ni les variables ci-dessous, l'App Bundle n'est pas signé.

**Par la CI** : le workflow `Release` construit l'App Bundle signé et l'APK F-Droid signé
(voir [Publier sur F-Droid](#publier-sur-f-droid)) à chaque tag `vX.Y.Z` (joints à la
release GitHub, avec leur SHA-256) ou à la demande (*Run workflow*, artefacts du run). Le
workflow échoue si le tag n'est pas `v<versionName>` ou si le `versionCode` n'est pas plus
grand que celui du tag précédent.
Secrets du dépôt :

| Secret | Contenu |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | le fichier `.jks` en base64 (`base64 -w0 carbure-upload.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | mot de passe du keystore |
| `ANDROID_KEY_ALIAS` | alias de la clé (`upload`) |
| `ANDROID_KEY_PASSWORD` | mot de passe de la clé |
| `GOOGLE_SERVICES_JSON_BASE64` | `app/google-services.json` du projet Firebase, en base64 (`base64 -w0 google-services.json`) : sans lui, la release échoue |
| `ANDROID_FOSS_KEYSTORE_BASE64` | le keystore de la clé foss (`carbure-foss-release.p12`) en base64 |
| `ANDROID_FOSS_KEYSTORE_PASSWORD`, `ANDROID_FOSS_KEY_ALIAS`, `ANDROID_FOSS_KEY_PASSWORD` | ses mots de passe et son alias (`carbure-foss`) |

**Notifications push** : sans `app/google-services.json` (jamais versionné, voir
`.gitignore`), l'app se compile et fonctionne, sans push. Avec ce fichier du projet
Firebase de Carbure, le plugin Google Services est téléchargé et appliqué automatiquement
(sans lui, il n'est même pas téléchargé) ; la release l'écrit depuis le secret
`GOOGLE_SERVICES_JSON_BASE64`. La CI des pull requests (`.github/workflows/ci.yml`)
compile et teste l'app sans Firebase.

### Publier sur F-Droid

La variante **`foss`** est celle de F-Droid (et des téléphones sans services Google, comme
un Fairphone sous /e/OS) : aucune bibliothèque propriétaire de Google, vérifié par
`./gradlew checkFossDependencies` dans la CI. Le serveur ne sachant envoyer de push que
par Firebase, elle n'a **pas de notifications** : ni service Firebase, ni permission
`POST_NOTIFICATIONS`, et les réglages indiquent que cette version ne peut pas en recevoir.

- **Build reproductible** : F-Droid compile lui-même la variante `foss` depuis le tag
  `v<versionName>` (JDK 21, sans le fichier `gradle/gradle-daemon-jvm.properties`, sans
  aucune modification des fichiers de build), vérifie que son APK non signé est
  `carbure-foss-<version>.apk` de la release GitHub sans sa signature, puis distribue ce
  dernier, signé avec **notre clé foss** (empreinte SHA-256 du certificat
  `d825675b1ed49fbc689b3226ee2178b4401f45c5f83a74248ecdaed925617947`, `AllowedAPKSigningKeys`
  de la recette). Le workflow `Release` construit cet APK comme F-Droid, vérifie sa
  signature et le reconstruit une seconde fois, non signé, pour le comparer
  (`apksigcopier compare`). Le build est déterministe : ni hash git
  (`vcsInfo.include = false`), ni liste chiffrée des dépendances, ni date ou chemin.
- **Clé foss** : distincte de la clé d'upload et de la clé de Google Play. Elle ne doit
  jamais être perdue (sans elle, plus de mise à jour pour les utilisateurs F-Droid) : en
  local, `foss.storeFile`, `foss.storePassword`, `foss.keyAlias`, `foss.keyPassword` dans
  `keystore.properties`. L'app de Google Play et celle de F-Droid ont le même identifiant
  mais pas la même signature : il faut désinstaller l'une pour installer l'autre.
- **Recette** : `fdroid/org.carbure.app.yml`, à proposer par une merge request au dépôt
  [fdroiddata](https://gitlab.com/fdroid/fdroiddata). Ensuite F-Droid suit les nouveaux tags
  tout seul (`UpdateCheckMode: Tags`), avec le `versionName` et le `versionCode` de
  `app/build.gradle.kts`.
- **Fiche** : titre, descriptions, icône, captures et notes de version dans
  `fastlane/metadata/android/<langue>/`, lus par F-Droid à chaque version. Les notes d'une
  release vont dans `changelogs/<versionCode>.txt` (500 caractères au plus).
- **App Links** : pour que les liens `https://carbure.org/app/…` ouvrent aussi l'app de
  F-Droid, `assetlinks.json` doit lister aussi l'empreinte de la clé foss ci-dessus.

## Assistance

<p>
  <a href="https://discord.gg/QsxYw4Rx9D"><img src="https://img.shields.io/badge/Discord-Rejoindre%20le%20serveur-5865F2?style=for-the-badge&logo=discord&logoColor=white" alt="Rejoindre le serveur Discord de Carbure"></a>
  <a href="https://www.youtube.com/@carbure-org"><img src="https://img.shields.io/badge/YouTube-Voir%20les%20vid%C3%A9os-FF0000?style=for-the-badge&logo=youtube&logoColor=white" alt="Voir les vidéos de Carbure sur YouTube"></a>
</p>

Questions et entraide sur le [Discord](https://discord.gg/QsxYw4Rx9D), FAQ dans
l'[assistance](https://carbure.org/assistance/). Un bug de l'app ?
[Ouvrez une issue](https://github.com/carbure-org/Carbure-app-android/issues) ; un bug du serveur va
dans le dépôt [Carbure](https://github.com/carbure-org/Carbure/issues). Une faille de sécurité se
signale en privé ([SECURITY.md](https://github.com/carbure-org/Carbure/blob/main/SECURITY.md)).

## Contribuer

Les contributions sont les bienvenues : lisez [AGENTS.md](AGENTS.md) (règles du code,
issues, branches et pull requests) et choisissez une [issue ouverte](https://github.com/carbure-org/Carbure-app-android/issues). Si
Carbure vous est utile, une ⭐ sur le [dépôt principal](https://github.com/carbure-org/Carbure)
aide d'autres personnes à le découvrir.

## Licence

[MIT](LICENSE) © 2023-2026 Ludovic Toinel, comme le serveur Carbure.
