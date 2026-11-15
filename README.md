# SaaS kinésithérapeutes (Tunisie)

Monorepo : `backend/` (Spring Boot 3, Java 21), `frontend/` (Angular, à venir), `e2e/`, `deploy/`, `docs/`.

## Back-end
- Tests : `cd backend && mvn verify` (Docker requis : Testcontainers PostgreSQL 16).
- Profil `demo` : données FICTIVES uniquement, refuse `KINE_ENV=prod` (comptes `kine@example.test` / `secretaire@example.test`).
- Onboarding d'un cabinet (commande d'administration) :
  `java -jar kine-backend.jar --spring.profiles.active=onboarding --cabinet.nom="Cabinet X" --kine.email=... --kine.nom=... --kine.prenom=...`
  Le mot de passe temporaire est affiché une seule fois (UTF-8) ; changement forcé à la première connexion.
  Le profil `onboarding` ne démarre aucun serveur web : il peut tourner pendant que le back écoute sur le port 8080.
- `KINE_ENV` : `dev`, `test`, `demo` ou `prod` (casse et espaces ignorés). Toute autre valeur (vide, `production`, faute de frappe)
  fait échouer le démarrage si `DATA_KEY_V1` / `BIDX_KEY_V1` sont absentes ; les clés éphémères ne sont tolérées que pour dev, test et demo.
  Le profil `demo` refuse de démarrer hors de ces trois valeurs.
- Déploiement : `deploy/docker-compose.yml` exige `KINE_ENV`, `DATA_KEY_V1`, `BIDX_KEY_V1`, `KINE_DEMO_MOT_DE_PASSE`, les mots de passe
  de la base (`deploy/.env`, non versionné). Caddy sert `frontend/dist/frontend/browser` (faire `ng build` avant).
- Base : Flyway s'exécute avec `kine_owner` ; l'application se connecte avec `kine_app` (pas de UPDATE/DELETE sur `audit_log`).
