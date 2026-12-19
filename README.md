<p align="center">
  <img src="store/icon.png" alt="Carbure" width="96">
</p>

<h1 align="center">Carbure pour Android</h1>

<p align="center">
  <strong>Reprenez le contrôle de votre budget.</strong><br>
  L'application Android de <a href="https://github.com/ltoinel/Carbure">Carbure</a>, le
  gestionnaire de budget du foyer auto-hébergé.
</p>

<p align="center">
  <img src="store/raw/tx.png" alt="Transactions du mois" width="22%">
  <img src="store/raw/budget.png" alt="Budgets du mois" width="22%">
  <img src="store/raw/insights.png" alt="Aperçus du mois" width="22%">
  <img src="store/raw/trend.png" alt="Tendances sur 24 mois" width="22%">
</p>

L'app se connecte à **votre** serveur Carbure, par son API REST : aucune donnée ne passe
par un service tiers, sauf les notifications push (relais
[Carbure Push](https://github.com/ltoinel/Carbure-push), puis Firebase Cloud Messaging).
Elle reprend les écrans de l'app [iPhone](https://github.com/ltoinel/Carbure-app-ios) et
sera prochainement disponible sur **Google Play**.

👉 **Fonctionnalités détaillées, écran par écran : [carbure.org/applications-mobiles](https://carbure.org/applications-mobiles/)**

## Fonctionnalités

- **Connexion** à son serveur (adresse de l'API), avec **empreinte ou visage** (biométrie
  forte : mot de passe chiffré par une clé du Keystore qui exige la biométrie à chaque
  usage), **double authentification** (code TOTP ou code de secours, enrôlement avec codes
  de secours) et **mode démo** sur [demo.carbure.org](https://demo.carbure.org/).
- **Lien de connexion** (App Link `https://carbure.org/app/?server=…&user=…`, ou QR code
  scanné par l'appareil photo) : serveur et identifiant pré-remplis après confirmation.
- **Contrôle de version** : avant chaque connexion, `GET /health` ; l'app refuse un serveur
  qui exige une version plus récente (`min_mobile_version`).
- **Transactions** du mois : catégorisation (arborescence des catégories), pointage, filtre
  des transactions déjà pointées.
- **Budgets** : progression par catégorie, anneau du budget consommé, sous-budgets,
  transactions de la catégorie, modification du montant du mois.
- **Aperçus** : insights du serveur et graphique en carrés (dépensé, prévu, reste).
- **Tendances** sur 24 mois : revenus, dépenses, solde, sélection d'un mois au doigt,
  synthèse (moyennes, solde cumulé, mois en dépassement).
- **Synchronisation bancaire** avec journal en direct (SSE).
- **Réglages** : serveur, thème système / clair / sombre (enregistré dans le profil),
  biométrie, notification push de test.
- **Notifications push** (FCM, canal « Notifications ») : synchronisation, dépense
  importante, règle surveillée, budget atteint.
- **Langues** : français, anglais, allemand, espagnol, italien et portugais, comme le
  portail web et l'app iOS (celle du téléphone, ou celle choisie pour l'app dans les
  réglages d'Android 13 et suivants).

## Prérequis

- **Java 25** pour Gradle (le JDK d'Android Studio convient ; sinon Gradle le télécharge,
  voir `gradle/gradle-daemon-jvm.properties`) et le SDK Android (Android Studio, ou les
  outils en ligne de commande) ; Gradle 9 par le wrapper `./gradlew`. Le code compile
  pour Java 17.
- Android **12** (API 31) minimum, cible API 36.
- Un serveur Carbure (ou le serveur de démo) ; pour développer en local, le serveur se
  lance avec `./start.sh` dans le dépôt [Carbure](https://github.com/ltoinel/Carbure)
  (`http://10.0.2.2:8000/api/` depuis l'émulateur). Le HTTP en clair est autorisé pour
  les serveurs du réseau local.

## Compiler et tester

```bash
./gradlew assembleDebug          # APK de debug : app/build/outputs/apk/debug/
./gradlew installDebug           # installer sur l'appareil ou l'émulateur connecté
./gradlew testDebugUnitTest      # tests unitaires (modèles, logique des écrans)
./gradlew jacocoUnitTestCoverageCheck  # tests + couverture, échoue sous 90 % de la logique
                                 # rapport : app/build/reports/jacoco/jacocoUnitTestReport/
./gradlew lintDebug              # lint Android, comme la CI
./gradlew assembleRelease        # build release minifié (R8), non signé sans clé
./gradlew bundleRelease          # App Bundle de Google Play (R8), signé : voir ci-dessous
```

Avant une release, vérifier la compatibilité avec le serveur (vrai serveur Carbure dans
Docker, voir [e2e/README.md](e2e/README.md)) :

```bash
e2e/run.sh
```

## Publier sur Google Play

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
./gradlew bundleRelease -PversionName=1.2.0
# app/build/outputs/bundle/release/app-release.aab
```

Chaque envoi sur Google Play exige un `versionCode` plus grand que le précédent : celui de
`app/build.gradle.kts` augmente de 1 à chaque release.
Sans `keystore.properties` ni les variables ci-dessous, l'App Bundle n'est pas signé.

**Par la CI** : le workflow `Release` construit l'App Bundle signé à chaque tag `vX.Y.Z`
(joint à la release GitHub, avec son SHA-256) ou à la demande (*Run workflow*, artefact
du run). Son `versionName` est celui du tag, son `versionCode` celui de `app/build.gradle.kts` :
le workflow échoue s'il n'est pas plus grand que celui du tag précédent.
Secrets du dépôt :

| Secret | Contenu |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | le fichier `.jks` en base64 (`base64 -w0 carbure-upload.jks`) |
| `ANDROID_KEYSTORE_PASSWORD` | mot de passe du keystore |
| `ANDROID_KEY_ALIAS` | alias de la clé (`upload`) |
| `ANDROID_KEY_PASSWORD` | mot de passe de la clé |
| `GOOGLE_SERVICES_JSON_BASE64` | `app/google-services.json` du projet Firebase, en base64 (`base64 -w0 google-services.json`) : sans lui, la release échoue |

**Notifications push** : sans `app/google-services.json` (jamais versionné, voir
`.gitignore`), l'app se compile et fonctionne, sans push. Avec ce fichier du projet
Firebase de Carbure, le plugin Google Services est appliqué automatiquement ; la release
l'écrit depuis le secret `GOOGLE_SERVICES_JSON_BASE64`. La CI des pull requests
(`.github/workflows/ci.yml`) compile et teste l'app sans Firebase.

## Organisation du code

Kotlin, **Jetpack Compose** (Material 3), Hilt, Retrofit + OkHttp, kotlinx.serialization,
Navigation Compose, androidx.biometric, Firebase Messaging. Même découpage que l'app iOS
(MVVM) : écran Compose → ViewModel → `CarbureRepository` (données du mois, en mémoire) →
`CarbureApi` (Retrofit).

| Dossier (`app/src/main/java/org/carbure/app/`) | Contenu |
|---|---|
| `CarbureApplication.kt`, `MainActivity.kt`, `CarbureApp.kt` | Application (canal de notifications), activité unique (permission de notifications, liens de connexion), navigation |
| `features/<écran>/` | Écrans et ViewModels : login, splash, main, transaction, category, budget, insight, trend, banksync, settings, menu |
| `core/` | `data/` (dépôt, configuration du serveur, liens de connexion), `network/` (API, session, intercepteurs), `services/` (identifiants chiffrés, appareil, notifications FCM), `theme/` |
| `shared/` | Composants, thème, formats des montants et des dates, icônes des catégories |
| `app/src/test/` | Tests unitaires JUnit |
| `scripts/gen_strings.py` | Génère `values/strings.xml` (anglais) et `values-fr`, `-de`, `-es`, `-it`, `-pt` depuis une seule table (une colonne par langue) |
| `store/` | Visuels de Google Play |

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
4. compléter la liste des langues en haut de ce README, puis `./gradlew lintDebug`
   (signale une traduction manquante).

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

## Visuels de Google Play

Les captures brutes (mode démo, en français, barre d'état à 9:41) sont dans `store/raw/` ;
les visuels titrés (1260 × 2520), l'image de présentation (`feature-graphic.png`,
1024 × 500) et l'icône 512 px se génèrent avec Pillow :

```bash
cd store && python3 generate.py android
```

## État

Tâches restantes (projet Firebase, signature de release et App Links…) :
[TODO.md](TODO.md).

## Licence

Dépôt privé, tous droits réservés. © 2023-2026 Ludovic Toinel.
