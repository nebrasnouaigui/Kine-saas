# Tests end-to-end (Selenium, Chrome headless)

Ils testent l'application RÉELLE : front Angular (`ng serve`, configuration par défaut, PAS la config mock) avec le proxy `/api` vers le back Spring Boot (profil `demo`) sur PostgreSQL 16 (Docker). Données FICTIVES uniquement (e-mails `@example.test`).

## Tout relancer (depuis la racine du dépôt)

```bash
bash e2e/scripts/stack.sh up      # base jetable + back (profil demo, qui crée aussi le cabinet B) + ng serve. ~3 min
cd e2e && mvn test                # 103 tests (2 ignorés : RTL arabe, S2 et S3), ~16 min
bash e2e/scripts/stack.sh down    # arrête tout (ATTENTION : tue ce qui écoute sur 8080 et 4200, supprime le conteneur kine-e2e-pg)
```

Prérequis : Docker Desktop démarré, Java 21, Maven, Node, Chrome (le chromedriver est téléchargé par Selenium Manager), `backend/target/kine-backend-0.1.0-SNAPSHOT.jar` construit (`cd backend && mvn -DskipTests package`).

Ports : front `127.0.0.1:4200`, back `8080`, PostgreSQL `55432` par défaut (pour ne pas heurter un PostgreSQL local sur 5432). Si ce port est réservé par Windows (`netsh interface ipv4 show excludedportrange protocol=tcp`), définir `KINE_E2E_PG_PORT=56432` pour `stack.sh` ET passer `-De2e.db=jdbc:postgresql://localhost:56432/kine` à `mvn test`. Les mots de passe de la base sont locaux et sans valeur (voir `scripts/stack.sh`).
Les journaux de la pile sont dans `e2e/.run/` (ignoré par git). `stack.sh status` vérifie l'état.

## Organisation

- `pages/` : Page Objects (`ConnexionPage`, `ShellPage`, `ChangerMotDePassePage`, `UtilisateursPage`, `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`, S3 : `AgendaPage`, `SerieDialogPage`, `DeplacerDialogPage`, `DureeDialogPage`, `ParametresPage`), sélecteurs `data-testid` uniquement (une exception documentée : les `mat-option` du filtre d'action, voir `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`).
- `support/` : `ApiClient` (HTTP réel, cookies gérés à la main car le JDK n'envoie pas un cookie Secure en http), `Db` (lecture SQL de vérification, vieillissement de sessions), `Fixtures`, `AgendaApi` (S3 : séries et rendez-vous par l'API, dates calculées à l'horloge au fuseau de Tunis, nettoyage), `E2EBase`, `AgendaE2EBase` (S3 : annule en fin de test les rendez-vous créés, remet la durée par défaut à 30 min) (Chrome headless, `WebDriverWait` uniquement, pas de `Thread.sleep`).
- `tests/` : un test par critère, nommé et décrit d'après le critère (`@DisplayName`).

Les tests créent leurs propres comptes (secrétaires à e-mail unique) et sont rejouables sur la même base ; le cabinet B (`kine-b@example.test`) est créé par le profil demo ; il n'y a plus d'étape d'onboarding dans `stack.sh`.

## S3 (agenda, séries, durée variable)

Quatre classes (21 tests, 1 ignoré) : `AgendaE2E` (12), `IsolationAgendaE2E` (3), `ParametresCabinetE2E` (4), `AgendaRtlE2E` (2 dont 1 ignoré). Voir `docs/produit/recette-S3.md`.
- Les rendez-vous créés par les tests sont ANNULÉS en fin de test (ils restent visibles dans l'agenda avec le statut « Annulé ») ; les tests sont rejouables sur la même base. Les créneaux de test sont à 13h00, 18h00 et après 19h00, que la démo n'occupe pas.
- L'API limite une liste de rendez-vous à 31 jours : `AgendaApi.listerPeriode` découpe en tranches.
- `-De2e.tours10=40` augmente le nombre de tours du test de création simultanée (`AgendaE2E.critere10_...`, défaut 10), qui détecte une anomalie intermittente du back (voir BUG-1 de la recette S3).
- Depuis S3, la page d'arrivée après connexion est l'agenda (`/agenda`) : les tests S1 et S2 qui attendaient l'écran d'accueil ont été mis à jour.
