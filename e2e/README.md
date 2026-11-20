# Tests end-to-end (Selenium, Chrome headless)

Ils testent l'application RÉELLE : front Angular (`ng serve`, configuration par défaut, PAS la config mock) avec le proxy `/api` vers le back Spring Boot (profil `demo`) sur PostgreSQL 16 (Docker). Données FICTIVES uniquement (e-mails `@example.test`).

## Tout relancer (depuis la racine du dépôt)

```bash
bash e2e/scripts/stack.sh up      # base jetable + back (profil demo, qui crée aussi le cabinet B) + ng serve. ~3 min
cd e2e && mvn test                # 82 tests (1 ignoré : RTL arabe), ~15 min
bash e2e/scripts/stack.sh down    # arrête tout (ATTENTION : tue ce qui écoute sur 8080 et 4200, supprime le conteneur kine-e2e-pg)
```

Prérequis : Docker Desktop démarré, Java 21, Maven, Node, Chrome (le chromedriver est téléchargé par Selenium Manager), `backend/target/kine-backend-0.1.0-SNAPSHOT.jar` construit (`cd backend && mvn -DskipTests package`).

Ports : front `127.0.0.1:4200`, back `8080`, PostgreSQL `55432` par défaut (pour ne pas heurter un PostgreSQL local sur 5432). Si ce port est réservé par Windows (`netsh interface ipv4 show excludedportrange protocol=tcp`), définir `KINE_E2E_PG_PORT=56432` pour `stack.sh` ET passer `-De2e.db=jdbc:postgresql://localhost:56432/kine` à `mvn test`. Les mots de passe de la base sont locaux et sans valeur (voir `scripts/stack.sh`).
Les journaux de la pile sont dans `e2e/.run/` (ignoré par git). `stack.sh status` vérifie l'état.

## Organisation

- `pages/` : Page Objects (`ConnexionPage`, `ShellPage`, `ChangerMotDePassePage`, `UtilisateursPage`, `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`), sélecteurs `data-testid` uniquement (une exception documentée : les `mat-option` du filtre d'action, voir `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`).
- `support/` : `ApiClient` (HTTP réel, cookies gérés à la main car le JDK n'envoie pas un cookie Secure en http), `Db` (lecture SQL de vérification, vieillissement de sessions), `Fixtures`, `E2EBase` (Chrome headless, `WebDriverWait` uniquement, pas de `Thread.sleep`).
- `tests/` : un test par critère, nommé et décrit d'après le critère (`@DisplayName`).

Les tests créent leurs propres comptes (secrétaires à e-mail unique) et sont rejouables sur la même base ; le cabinet B (`kine-b@example.test`) est créé par le profil demo ; il n'y a plus d'étape d'onboarding dans `stack.sh`.
