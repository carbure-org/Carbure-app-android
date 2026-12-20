# Tests de compatibilité avec le serveur

À lancer avant chaque release de l'app : ils vérifient que l'app et le serveur Carbure
s'accordent toujours (routes, paramètres, réponses), sur un **vrai serveur** et non un
serveur simulé comme les tests unitaires. Ce sont les mêmes vérifications que celles de
l'app iOS (`Carbure-app-ios/e2e`).

```bash
e2e/run.sh                          # le dépôt serveur ../Carbure, tel quel (branche courante)
e2e/run.sh --server-ref v1.14.0     # un tag ou une branche du dépôt serveur (worktree)
e2e/run.sh --server-dir ~/Carbure   # un autre clone du serveur
e2e/run.sh --build                  # reconstruire d'abord l'image du serveur (carbure:dev)
e2e/run.sh --keep                   # laisser le serveur tourner après les tests
```

Le script :

1. démarre dans Docker l'API du dépôt serveur (`php -S` avec son routeur de test
   `tests/e2e/server/router.php`, `APP_ENV=e2e`) et une base MariaDB, avec les images du
   serveur (voir [Images Docker](#images-docker)), sur le port 8092
   (`E2E_PORT`) : il peut tourner en même temps que celui de l'app iOS (8091) ;
2. lance `ServerCompatibilityTest` sur la JVM (`./gradlew :app:testPlayDebugUnitTest`), avec
   l'URL du serveur (`-Pcarbure.e2e.server`) ;
3. arrête le serveur. Le rapport est dans
   `app/build/reports/tests/testPlayDebugUnitTest/index.html`.

Avant chaque test, la base est recréée avec le jeu de données du serveur
(`tests/e2e/server/seed.php` : utilisateurs `admin` et `marie`, mot de passe
`<utilisateur>-password`, catégories, budgets et transactions du mois).

## Images Docker

Ce dépôt n'a pas d'image à lui : les tests réutilisent celles du serveur, déjà présentes
pour sa pile de développement, au lieu d'en construire et d'en télécharger d'autres
versions.

| Service | Image | Origine |
|---|---|---|
| API | `carbure:dev` (`CARBURE_IMAGE`) | `docker/Dockerfile` du serveur (PHP, mysqli, APCu comme en production), construite par `./start.sh` ou par ce script ; l'API y tourne avec `php -S` et le routeur de test, à la place de nginx et PHP-FPM |
| Base | MariaDB du serveur (`CARBURE_DB_IMAGE`) | lue dans `docker/docker-compose.yml` du clone serveur |

Après un changement de `docker/` côté serveur (nouvelle version de PHP…) : `e2e/run.sh
--build`, ou `./start.sh --build` dans le serveur.

## Ce qui est vérifié

Les tests passent par le code réseau de l'app, assemblé comme Hilt le fait dans l'app :
`NetworkModule` et ses intercepteurs, `ApiAuthService`, `CarbureRepository`,
`ThemeRepository` et `PushRegistrar`. Pas d'émulateur : ce code ne dépend pas d'Android.

| Domaine | Vérification |
|---|---|
| Version | Le serveur accepte cette version de l'app (`min_mobile_version` de `/health`) |
| Connexion | Connexion, profil, mauvais mot de passe (message « identifiants invalides ») |
| Double authentification | Enrôlement d'une app d'authentification quand le serveur l'exige, codes de secours, connexion suivante |
| Lecture | Données du mois (catégories, transactions, budgets, indicateurs, totaux), sous-budgets, tendances |
| Écriture | Pointage, recatégorisation, budget (montant propre ou somme des sous-catégories, note), thème : relus sur le serveur |
| Données modifiées | Versions des données (`X-Carbure-Changes`, `GET /changes`) et types modifiés par une écriture (`X-Carbure-Changed`, serveur 1.11.0 et suivants) |
| Notifications | Un jeton push renouvelé après la connexion est enregistré (`POST device`, serveur 1.11.0 et suivants) |
| Lecture seule | Un membre `viewer` lit le mois ; ses écritures sont refusées en `403 read_only`, et l'app passe en lecture seule (serveur 1.14.0 et suivants) |

## Prérequis

- Docker Desktop démarré (le script trouve sa commande `docker` même hors du `PATH`).
- Un clone du [serveur Carbure](https://github.com/carbure-org/Carbure) à côté de ce dépôt
  (`../Carbure`), ou `--server-dir`.
- Une version du serveur qui a le routeur de test : toutes depuis 1.0.2.
- Un JDK pour lancer Gradle : à défaut, le script prend celui d'Android Studio.

Avant une release, tester au moins la dernière version publiée du serveur (ce
qu'ont les utilisateurs) et `main` (la prochaine). Une fonction arrivée plus tard
côté serveur est vérifiée selon la version : par exemple, avant 1.14.0 le profil n'a
pas de rôle et l'app doit alors laisser tout faire.

## Dans Android Studio

Démarrer le serveur (`e2e/run.sh --keep`, ou `CARBURE_SERVER_DIR=../Carbure docker
compose -f e2e/server/compose.yml up -d`, une fois l'image `carbure:dev` construite), puis
ajouter la variable
d'environnement `CARBURE_E2E_SERVER=http://127.0.0.1:8092/api/` à la configuration
d'exécution de `ServerCompatibilityTest`. Sans elle, la suite est ignorée : les tests
unitaires et la CI ne la lancent pas.
