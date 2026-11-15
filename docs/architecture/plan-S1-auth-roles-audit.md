# Plan S1 : connexion sécurisée, rôles, journal d'audit

Dépend de : rien (inclut le socle technique). ADR : 001, 002, 004, 005, 006, 007, 008, 010, 011, 014. Hypothèses : H8 (données fictives seulement), H10, H11 (matrice ADR-005 provisoire). Contrat : `openapi.yaml` (tags auth, utilisateurs, audit). MFA : hors S1 (story S1b).

## 0. Socle (première tâche, une seule fois)
Back : `backend/pom.xml` (Spring Boot 3.x parent, Java 21 ; web, security, data-jpa, validation, actuator, flyway-core + flyway-database-postgresql, postgresql, spring-session-jdbc, springdoc ; test : spring-boot-starter-test, spring-security-test, testcontainers postgresql + junit-jupiter, archunit), `KineApplication`, `application.yml` (+ `-test`, `-demo`), logs JSON sans PII.
Front : `ng new frontend` (standalone, signals, routing, SCSS), Angular Material, `@ngx-translate`, stylelint.
Racine : `deploy/docker-compose.yml` (postgres, backend, caddy), `.github` ou CI équivalent exécutant `mvn verify` et `npm test`, `.gitignore`, `README` de démarrage.
Tests d'abord : un test d'intégration « le contexte démarre sur PostgreSQL Testcontainers avec Flyway V1 » et un test ArchUnit vide de règles (sera enrichi).

## 1. Migrations Flyway
`V1__socle_cabinet_utilisateur_audit.sql` :
- `cabinet`, `utilisateur` (colonnes de `overview.md` §3 ; index unique `lower(email)` ; CHECK rôle), `audit_log` (index `(cabinet_id, occurred_at)`), tables `spring_session` et `spring_session_attributes` (script officiel Spring Session pour PostgreSQL).
- `REVOKE UPDATE, DELETE ON audit_log FROM <role_applicatif>` (le rôle applicatif est distinct du propriétaire du schéma qui exécute Flyway ; en test, créer le rôle dans un script d'init Testcontainers).
Aucun jeu de données réel. Profil `demo` : `DemoDataLoader` (cabinet fictif, kiné, secrétaire, e-mails `@example.test`), refuse `kine.env=prod`.
Commande d'onboarding (profil `onboarding`) : crée cabinet + premier KINE à partir d'arguments, mot de passe temporaire imprimé une fois.

## 2. Back : fichiers à créer
- `commun/tenant/` : `TenantContext` (UUID courant via SecurityContext), `TenantIdentifierResolver` (sentinelle nulle si non authentifié), config Hibernate multi-tenant. `commun/erreur/` : `ApiExceptionHandler` (problem+json, codes ADR-008), exceptions métier. `commun/securite/` : config `SecurityFilterChain` (sessions JDBC, cookie HttpOnly/Secure/SameSite=Strict, CSRF cookie, en-têtes, `/api/v1/auth/login` public, reste authentifié, 401 JSON au lieu de redirection). `commun/crypto/` : `AesGcmConverter`, `Hmac` (utilisés dès S2).
- `cabinet/domain/Cabinet`, `CabinetRepository`.
- `utilisateur/domain/` : `Utilisateur`, `Role`, `Permission`, `Permissions` (matrice), `UtilisateurRepository` (`findByEmailIgnoreCase`, `findAllByCabinetId`, `findByIdAndCabinetId`).
- `utilisateur/service/` : `AuthService` (login, verrouillage, compteur, réinitialisation), `UtilisateurService` (création, désactivation, changement de mot de passe, validation de politique), `UtilisateurPrincipal` (UserDetails avec cabinetId et permissions), `KineUserDetailsService`, évènements d'échec/succès d'authentification vers l'audit.
- `utilisateur/api/` : `AuthController`, `UtilisateurController`, DTO records (`LoginRequest`, `Moi`, `CreerUtilisateur`, `ModifierUtilisateur`, `Utilisateur`, `ChangerMotDePasse`).
- `audit/domain/` : `AuditLog`, `AuditAction`, `AuditLogRepository` ; `audit/service/AuditService` (enregistrer, lister avec filtres) ; `audit/api/AuditController`, DTO.
Dates des filtres `from/to` interprétées dans le fuseau du cabinet.

## 3. Tests à écrire en premier (ordre TDD)
Unitaires :
1. `PermissionsTest` : une assertion par (rôle, permission) selon ADR-005.
2. `VerrouillageTest` : 4 échecs = pas de verrou ; 5e = verrouillé 15 min ; succès remet à zéro ; verrou expiré (Clock fixe) = connexion possible ; compte verrouillé avec bon mot de passe = refus.
3. `PolitiqueMotDePasseTest` : < 12 caractères, égal à l'e-mail.
Intégration (Testcontainers + MockMvc, classe de base à deux cabinets A et B) :
4. Critère 1 : login valide = 200 + cookie ; `audit_log` contient LOGIN ; session expirée (avancer l'horloge ou supprimer la session) = 401.
5. Critère 2 : 5 mauvais mots de passe = verrou ; 5 lignes LOGIN_ECHEC (+ COMPTE_VERROUILLE) ; la 6e tentative avec le bon mot de passe est refusée ; réponse 401 identique pour compte inconnu, mauvais mot de passe, verrouillé.
6. Critère 3 : KINE crée SECRETAIRE ; la secrétaire se connecte ; `GET /utilisateurs` et `GET /audit-logs` = 403 pour elle ; mot de passe temporaire force `doitChangerMotDePasse` ; changement de mot de passe puis connexion.
7. Critère 4 : utilisateur du cabinet A, `PATCH /utilisateurs/{id de B}` = 404 ; liste d'utilisateurs ne contient que A ; audit de A ne contient aucune ligne de B (test d'isolation générique pour utilisateur et audit_log).
8. Critère 5 : sans session = 401 JSON problem+json ; avec session sans CSRF sur POST = 403.
9. Critère 6 : lecture SQL brute de `mot_de_passe_hash` : préfixe `{bcrypt}` et différent du clair ; requête HTTP non TLS refusée/redirigée au niveau du proxy (vérifié dans le test e2e ou la config Caddy, `Secure` sur le cookie vérifié en test).
10. Critère 7 : filtres `from/to`, `action`, `utilisateurId` ; tri décroissant ; pagination ; `READ_AUDIT` ajouté ; le rôle applicatif ne peut pas `UPDATE`/`DELETE` `audit_log` (test SQL).
11. Désactivation d'un compte : sa session existante est invalidée (401 à l'appel suivant).
12. ArchUnit : `utilisateur` n'accède pas aux repositories d'autres modules.
13. Test de contrat : springdoc vs `openapi.yaml` (S1 seulement).

## 4. Front : fichiers
- `core/auth/` : `auth.service.ts` (signal `moi`, login, logout, `chargerMoi`), `auth.guard.ts` (connecté), `permission.guard.ts`, `csrf.interceptor.ts`, `erreur.interceptor.ts` (401 => `/connexion`), `session.model.ts`.
- `core/i18n/i18n.service.ts` ; `public/i18n/fr.json`, `ar.json` (clés `auth.*`, `utilisateurs.*`, `audit.*`, `error.*`, `validation.*`).
- `core/layout/shell.component.*` (barre, menu filtré par permissions, sélecteur de langue FR/AR, bandeau DONNÉES FICTIVES si démo).
- `features/auth/connexion.component.*` ; `features/auth/changer-mot-de-passe.component.*`.
- `features/utilisateurs/utilisateurs-liste.component.*`, `utilisateur-creation-dialog.component.*`.
- `features/audit/audit-journal.component.*` (table paginée, filtres dates).
- `app.routes.ts` : `/connexion`, `/utilisateurs` et `/audit` protégés par `permissionGuard`.
Tests front d'abord : `AuthService` (login met à jour le signal, logout le vide), intercepteur 401, guards (refus redirige), connexion (erreur affichée via clé i18n, bouton désactivé pendant l'appel), liste utilisateurs et menu masquant « utilisateurs » et « journal » pour une secrétaire, parité des clés `fr.json` / `ar.json`.

## 5. E2E (testeur)
`e2e/` : Page Objects `ConnexionPage`, `UtilisateursPage`, `AuditPage`. Scénario démo : connexion kiné, création secrétaire, connexion secrétaire (menus absents), retour kiné, journal avec les connexions. Données fictives du profil `demo`.

## 6. Ordre des tâches
1. Contrat `openapi.yaml` approuvé (fait). 2. Socle (section 0). 3. Back : V1 + tenant + erreurs + sécurité + audit (tests 4, 8, 10), puis utilisateur (2, 3, 5, 6, 7, 9, 11). 4. Front en parallèle dès l'étape 3 sur mocks `HttpTestingController` : i18n + shell, connexion, utilisateurs, audit. 5. Branchement front-back, e2e. 6. `mvn verify` et `npm test`, revue.

## 7. Définition de fini
Critères 1 à 7 de S1 couverts par un test nommé d'après le critère ; isolation testée pour `utilisateur` et `audit_log` ; aucun mot de passe ou PII dans les logs (test de capture de logs sur le login) ; contrat à jour.

## 8. Risques
- `@TenantId` et exceptions (ADR-002) : se prouve dès S1 par les tests croisés.
- Cookie CSRF et SPA : valider tôt en e2e.
- Rôle PostgreSQL séparé propriétaire/application : à prévoir dans le compose et dans Testcontainers dès le début.

---

## Addendum v0.2 (2026-11-15) : après livraison de S1 (back et front)

### A. Alignement du contrat sur le livré
`openapi.yaml` v0.2 décrit le comportement réel : codes 403 (`ACCES_REFUSE`, `CSRF_INVALIDE`, `MOT_DE_PASSE_A_CHANGER`), erreurs de champ, cookie CSRF, liste d'utilisateurs non paginée. Quatre ajouts rendent le contrat utile au front et obligent à retoucher du code (voir la liste dans le rapport de l'architecte) :
1. `GET /config` public (`environnement`, `donneesFictives`) : remplace le drapeau de build `environment.donneesFictives` du front.
2. `AuditLog.ressourceLibelle` (résolu à la lecture, ADR-006 amendement).
3. Schémas : `required`, `nullable`, catalogues `CodeErreur` / `CodeErreurChamp`, enum `Permission` complet.
4. Tests : `Set-Cookie XSRF-TOKEN` sur un premier GET anonyme ; test de contrat springdoc mis à jour.
Écart de nommage : le plan v0.1 listait `KineUserDetailsService`, `BlindIndex`, `Utilisateur` DTO ; le livré a `UtilisateurPrincipal`, `Hmac`, `UtilisateurDto`. Le contrat prime, les noms de classes sont libres.

### B. Évolution : plusieurs comptes KINE par cabinet (story S1c, CONDITIONNELLE)
Déclencheur : confirmation du multi-praticiens (QO-14, QO-37). Tant que non déclenchée, S1 ne change pas. Contenu (détail et justification : ADR-020) :
- Étendre `RoleCreable` à `KINE` ; `CreerUtilisateur.role` accepte `KINE` ; même politique de mot de passe temporaire ; audit `CREATE_UTILISATEUR` avec le rôle.
- Garde-fou `DERNIER_KINE_ACTIF` (409) à la désactivation, dans la transaction.
- Matrice inchangée : tout KINE a toutes les permissions ; rôle « collaborateur » restreint seulement sur décision du CEO (une ligne dans `Permissions`).
- Port `Praticiens` + `GET /praticiens` : livrés avec S3 (pas S1c).
- MFA (S1b) obligatoire pour chaque KINE avant G-DATA.
Tests à écrire d'abord : création d'un second KINE par un KINE ; refus par une secrétaire (403) ; désactivation du dernier KINE actif refusée ; deux désactivations concurrentes ne laissent pas le cabinet sans KINE ; l'e-mail reste unique globalement ; isolation inchangée.

### C. Identifiant prestataire et bureau de dépôt (S7a, rien à migrer maintenant)
- `identifiant_prestataire` : sur le PRATICIEN (`utilisateur.identifiant_prestataire_chiffre`, chiffré avec le composant partagé d'ADR-007).
- `bureau_depot_cnam` : sur le CABINET par défaut ; surcharge nullable sur le praticien seulement si la sœur le demande.
- Ajoutés par la migration de S7a, colonnes NULL-ables, avec `PUT /utilisateurs/{id}/prestataire` et `PUT /cabinet/parametres-declaration` (KINE). Aucune migration avant les réponses QO-31 et QO-37.

### D. Points de vigilance relevés à la relecture du livré (à traiter, sans changer le contrat)
- `Hmac` : la normalisation ne retire que le caractère espace (voir ADR-007 amendement) ; à corriger avant S2.
- `CryptoConfig` : clés éphémères hors `prod` ; avec une base de démo persistante les champs chiffrés de S2 seraient illisibles après redémarrage ; fixer des clés fictives stables pour `demo` et test.
- `PUT /auth/mot-de-passe` : un « ancien mot de passe » erroné n'incrémente pas le compteur de verrouillage ; risque faible (il faut déjà une session valide), à décider avec le CEO s'il faut limiter les essais.
- Unicité globale de l'e-mail : `409 EMAIL_DEJA_UTILISE` révèle à un KINE qu'une adresse existe dans un autre cabinet ; acceptable en MVP (inscription fermée, acteur authentifié).
