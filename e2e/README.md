# Tests end-to-end (Selenium, Chrome headless)

Ils testent l'application RÉELLE : front Angular (`ng serve`, configuration par défaut, PAS la config mock) avec le proxy `/api` vers le back Spring Boot (profil `demo`) sur PostgreSQL 16 (Docker). Données FICTIVES uniquement (e-mails `@example.test`).

## Tout relancer (depuis la racine du dépôt)

```bash
bash e2e/scripts/stack.sh up      # base jetable + back (profil demo, qui crée aussi le cabinet B) + ng serve. ~3 min
cd e2e && mvn test                # 146 tests (3 ignorés : RTL arabe, S2, S3 et S4), ~30 min
bash e2e/scripts/stack.sh down    # arrête tout (ATTENTION : tue ce qui écoute sur 8080 et 4200, supprime le conteneur kine-e2e-pg)
```

Prérequis : Docker Desktop démarré, Java 21, Maven, Node, Chrome (le chromedriver est téléchargé par Selenium Manager), `backend/target/kine-backend-0.1.0-SNAPSHOT.jar` construit (`cd backend && mvn -DskipTests package`).

Ports : front `127.0.0.1:4200`, back `8080`, PostgreSQL `55432` par défaut (pour ne pas heurter un PostgreSQL local sur 5432). Si ce port est réservé par Windows (`netsh interface ipv4 show excludedportrange protocol=tcp`), définir `KINE_E2E_PG_PORT=56432` pour `stack.sh` ET passer `-De2e.db=jdbc:postgresql://localhost:56432/kine` à `mvn test`. Les mots de passe de la base sont locaux et sans valeur (voir `scripts/stack.sh`).
Les journaux de la pile sont dans `e2e/.run/` (ignoré par git). `stack.sh status` vérifie l'état.

## Organisation

- `pages/` : Page Objects (`ConnexionPage`, `ShellPage`, `ChangerMotDePassePage`, `UtilisateursPage`, `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`, S3 : `AgendaPage`, `SerieDialogPage`, `DeplacerDialogPage`, `DureeDialogPage`, `ParametresPage`, S4 : `PecListePage`, `PecDetailPage`, `PecFormulairePage`, `AccordDialogPage`, `HorsAccordDialogPage`, `RattacherDialogsPage`, `PecAgendaPage`), sélecteurs `data-testid` uniquement (une exception documentée : les `mat-option` du filtre d'action, voir `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`).
- `support/` : `ApiClient` (HTTP réel, cookies gérés à la main car le JDK n'envoie pas un cookie Secure en http), `Db` (lecture SQL de vérification, vieillissement de sessions), `Fixtures`, `AgendaApi` (S3 : séries et rendez-vous par l'API, dates calculées à l'horloge au fuseau de Tunis, nettoyage), `E2EBase`, `AgendaE2EBase` (S3 : annule en fin de test les rendez-vous créés, remet la durée par défaut à 30 min) (Chrome headless, `WebDriverWait` uniquement, pas de `Thread.sleep`).
- `tests/` : un test par critère, nommé et décrit d'après le critère (`@DisplayName`).

Les tests créent leurs propres comptes (secrétaires à e-mail unique) et sont rejouables sur la même base ; le cabinet B (`kine-b@example.test`) est créé par le profil demo ; il n'y a plus d'étape d'onboarding dans `stack.sh`.

## S3 (agenda, séries, durée variable)

Quatre classes (21 tests, 1 ignoré) : `AgendaE2E` (12), `IsolationAgendaE2E` (3), `ParametresCabinetE2E` (4), `AgendaRtlE2E` (2 dont 1 ignoré). Voir `docs/produit/recette-S3.md`.
- Les rendez-vous créés par les tests sont ANNULÉS en fin de test (ils restent visibles dans l'agenda avec le statut « Annulé ») ; les tests sont rejouables sur la même base. Les créneaux de test sont à 13h00, 18h00 et après 19h00, que la démo n'occupe pas.
- L'API limite une liste de rendez-vous à 31 jours : `AgendaApi.listerPeriode` découpe en tranches.
- `-De2e.tours10=40` augmente le nombre de tours du test de création simultanée (`AgendaE2E.critere10_...`, défaut 10), qui détecte une anomalie intermittente du back (voir BUG-1 de la recette S3).
- Depuis S3, la page d'arrivée après connexion est l'agenda (`/agenda`) : les tests S1 et S2 qui attendaient l'écran d'accueil ont été mis à jour.

## S4 (prise en charge CNAM)

Sept classes (43 tests, 1 ignoré) : `PecE2E` (13 : création, pré-saisie, bureau et référentiel, doublon, consentement, qualité, hors CNAM), `PecSuiviE2E` (9 : accord, compteurs, alerte, hors accord, sans accord, recalcul), `PecConfirmationE2E` (6 : confirmation, incomplète, refusée, réouverture, champs figés, cycle CNAM), `RattachementRetroactifE2E` (4 : S4-19 dont la démo E9), `PecAgendaE2E` (3 : pastille), `IsolationPecE2E` (6 : cabinet B, secrétaire en lecture seule), `PecRtlE2E` (2 dont 1 ignoré). Voir `docs/produit/recette-S4.md`. Dernière exécution complète sur pile neuve : 146 tests, 143 verts, 3 ignorés. `PecApi.remplacement` construit le corps complet d'un PUT /pec (remplacement).
- `support/PecApi` prépare les PEC, accords et rattachements par l'API ; les numéros d'ordre sont uniques par exécution (le code d'une PEC est unique par cabinet et il n'existe pas de suppression) et l'année vient de l'horloge. Les PEC créées par les tests restent en base (rejouable sur la même pile).
- Les tests qui modifient des données utilisent des patients fictifs UNIQUES (`patientUnique()`) ; les patients de démo ne sont que lus, sauf P12 (reçoit une PEC, démo prévue par le plan) et P09/E9 (`RattachementRetroactifE2E.critere19_demo_e9_...`) : ce dernier rattache la série SA7 et n'est donc rejouable que sur une pile NEUVE (`stack.sh up`) ; sinon il est ignoré (`Assumptions`).
- Les compteurs répétés d'une page (plusieurs PEC dans la fiche, pastille de chaque carte d'agenda) sont lus DANS leur ligne ou leur carte (`pec-ligne-<id>`, `rdv-<id>`), car leurs `data-testid` sont identiques d'une PEC à l'autre.
- Les champs du formulaire de PEC sont saisis sans clic préalable (`PecFormulairePage.saisir`) : le libellé flottant d'un champ vide intercepte le clic de Selenium.
