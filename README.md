# SaaS kinésithérapeutes (Tunisie)

Monorepo : `backend/` (Spring Boot 3, Java 21), `frontend/` (Angular), `e2e/`, `deploy/`, `docs/`.

## Back-end
- Tests : `cd backend && mvn verify` (Docker requis : Testcontainers PostgreSQL 16).
- Profil `demo` : données FICTIVES uniquement, refuse `KINE_ENV=prod` (comptes : voir « Données de démonstration »).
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

## Données de démonstration
Profil `demo` uniquement (`--spring.profiles.active=demo`, refusé si `KINE_ENV` n'est pas `dev`, `test` ou `demo`). Tout est FICTIF :
noms inventés, e-mails en `@example.test`, adresses IP des plages de documentation (192.0.2.0/24, 198.51.100.0/24). Le chargeur est
relançable sans doublon et reproductible. Mot de passe de démo de tous les comptes : `Demo-Fictif-2026` (fictif ; surchargeable par
`KINE_DEMO_MOT_DE_PASSE`).

**Cabinet Démo (données fictives)** (cabinet A) :

| E-mail | Rôle | État |
|---|---|---|
| `kine@example.test` | KINE (le seul du cabinet) | actif |
| `secretaire@example.test` | SECRETAIRE | actif |
| `sana.fictive@example.test` | SECRETAIRE | actif |
| `rim.imaginaire@example.test` | SECRETAIRE | actif |
| `hela.inventee@example.test` | SECRETAIRE | désactivé (connexion refusée) |
| `mouna.factice@example.test` | SECRETAIRE | verrouillé (5 échecs ; verrou de 15 min reposé à chaque lancement du chargeur) |
| `dalel.simulee@example.test` | SECRETAIRE | mot de passe temporaire : changement exigé à la connexion |

**Cabinet Démo B (fictif)** (cabinet B) : `kine-b@example.test` (KINE, actif). Sert à montrer l'isolation entre cabinets : ses données
n'apparaissent jamais dans les écrans du cabinet A.

**Journal d'accès du cabinet A** : environ 90 entrées réparties sur les 30 derniers jours (connexions réussies et échouées,
déconnexions, verrouillages, création / modification / désactivation de comptes, changements de mot de passe, consultations du
journal), plusieurs acteurs, de quoi dépasser 2 pages de 20 lignes. Les horodatages passés sont écrits par un chemin réservé au
profil demo (INSERT uniquement : le journal reste en ajout seul, le rôle SQL applicatif n'a ni UPDATE ni DELETE). Les dates sont
relatives au premier lancement du chargeur ; une base de démo déjà remplie n'est pas rafraîchie (repartir d'une base vide pour
« rajeunir » le journal).

**Clés de chiffrement FICTIVES et stables (profil `demo` et tests).** Les champs chiffrés (AES-256-GCM, format `v2`, ADR-021) et les index
aveugles (HMAC) dépendent de deux clés, `DATA_KEY_V1` et `BIDX_KEY_V1`. Avec une clé éphémère (tirée au hasard à chaque lancement), une
base de démo persistante deviendrait illisible au redémarrage. Le profil `demo` (`application-demo.yml`) et le profil `test`
(`application-test.yml`) fixent donc des clés FICTIVES, publiques et versionnées (`tn.kine.commun.crypto.CleFictives`) : les données de démo
restent lisibles d'un lancement à l'autre, y compris celles que S2 ajoutera. Ces clés ne protègent RIEN :
- elles ne servent que si `kine.env` vaut `dev`, `test` ou `demo` ; avec `KINE_ENV=prod` (ou toute autre valeur, ou vide), le démarrage
  échoue dès qu'une clé fictive est utilisée (en plus du refus du profil `demo` lui-même) ;
- en démo, les variables `DATA_KEY_V1` / `BIDX_KEY_V1` de l'environnement sont donc IGNORÉES (les clés fictives du profil les remplacent) ;
- ne jamais les réutiliser hors démonstration, ni y mettre de vraie donnée de santé ;
- changer ces clés (ou en changer l'identifiant) rend illisibles les bases de démo existantes : repartir d'une base vide.

Avant la suppression de l'ancien format `v1` (sans AAD), vérifier sur toute base de démo persistante déjà créée :
`select count(*) from utilisateur where mfa_secret_chiffre like 'v1:%';` doit renvoyer 0 (aucune colonne chiffrée n'est écrite par le code
livré, donc 0 attendu). Si ce n'est pas 0, ne pas déployer : garder un décodeur `v1` en lecture seule et un job de réécriture (ADR-021).
