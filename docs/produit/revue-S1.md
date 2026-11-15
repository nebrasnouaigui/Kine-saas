# Revue S1 (connexion sécurisée, rôles, journal d'audit)

Source : rapport de l'agent `reviewer`, enregistré par le CEO (le reviewer n'a pas le droit d'écrire). Version condensée, fidèle aux constats. Aucune donnée réelle.

## Verdict : à corriger (B-1 à B-4), puis feu vert avec réserves

Base solide : isolation, session, CSRF, audit en ajout seul, absence de PII dans les logs. Les 4 bloquants se corrigent en quelques minutes à une demi-heure chacun ; aucune nouvelle revue complète n'est nécessaire. Les réserves majeures concernent l'exploitation et doivent être levées avant toute exposition hors poste local.

## Exécuté vs lu seulement
- Exécuté : `mvn -B verify` (86 tests, 0 échec, sur une copie car la pile e2e verrouille le jar) ; `ng test --no-watch` (13 fichiers, 68 tests) ; contrôles d'artefacts (jar postérieur aux sources, mock présent dans `main.js`, `ar.json` en `TODO_AR`).
- Lu seulement : la pile derrière Caddy (TLS, HSTS, redirection, IP d'audit), les 38 e2e (non rejoués), comportement sous charge.

## Bloquants (avant le commit)
- **B-1** `commun/crypto/CryptoConfig.java:19,29,34` : clé exigée seulement si `kine.env` vaut exactement `prod`. Avec `Prod`, `production`, valeur vide ou faute, clés éphémères sans erreur : données chiffrées de S2 illisibles après redémarrage. Corriger : clé éphémère autorisée seulement pour `{dev,test,demo}` (trim, minuscules), échec au démarrage sinon ; tests PROD / vide / inconnu.
- **B-2** `UtilisateurService.java:111-113` : ancien mot de passe erroné non compté (essais illimités avec une session volée, contourne ADR-004). Piège : `ValidationMetier` annule la transaction, donc le compteur serait perdu : écrire compteur + audit `LOGIN_ECHEC` dans une transaction qui committe (`noRollbackFor` ou méthode d'`AuthService`), puis lever l'exception ; révoquer la session au verrouillage. Test : 5 faux « ancien » → verrou, puis le bon refusé.
- **B-3** `application-onboarding.yml` : l'onboarding démarre le serveur web (« port 8080 already in use » quand le back tourne). Ajouter `spring.main.web-application-type: none` ; test ou note README.
- **B-4** `deploy/docker-compose.yml:30`, `deploy/Caddyfile:10` : le volume monte `../frontend/dist` alors que le build produit `dist/frontend/browser/`. Monter `../frontend/dist/frontend/browser:/srv/frontend:ro` et vérifier par `docker compose up` + `curl`. La pile Compose n'a jamais été exécutée.

## Majeurs (avant toute exposition hors poste local)
- **M-1** Limitation de débit absente (Caddyfile commenté, module absent de `caddy:2`) alors qu'ADR-004 et le contrat la promettent : déni de service par verrouillage du compte du kiné, force brute entre verrous. Image `xcaddy` + module, ou limiteur applicatif (Bucket4j) sur `/auth/login` ; test.
- **M-2** Critère 6 (HTTPS uniquement) non vérifié ; le SPA n'a ni CSP, `frame-ancestors`, nosniff, Referrer-Policy (clickjacking possible). Bloc `header` global dans Caddy, `Cache-Control: no-cache` sur `index.html`, et une recette derrière Caddy (80→443, HSTS, cookie Secure, IP d'audit réelle).
- **M-3** CI : seul `mvn verify` tourne ; ajouter `npm ci && npm test` (règle CLAUDE.md) puis l'e2e.
- **M-4** Le changement de mot de passe ne révoque pas les autres sessions de l'utilisateur ; ajouter révocation + `changeSessionId` et un test.
- **M-5** Valeurs par défaut dangereuses du compose : `KINE_ENV=demo` par défaut (compte démo à mot de passe fixe du dépôt exposé si `KINE_DOMAIN` est renseigné), clés `DATA_KEY_V1` / `BIDX_KEY_V1` sans `:?`, le conteneur applicatif reçoit le mot de passe du propriétaire de la base (Flyway) : une compromission permettrait de modifier `audit_log`. Exiger les variables (`:?`), Flyway dans un job séparé ou documenter le risque dans ADR-006.
- **M-6** L'interface arabe est exposée alors que `ar.json` est un squelette `TODO_AR` (le test de parité passe trivialement). Masquer le bouton AR tant que non traduit ; faire échouer le test de parité sur `TODO_AR`.
- **M-7** Garde-fous ArchUnit trop faibles sans `@TenantId` : ajouter 3 règles (repositories `utilisateur`/`audit` non assignables à `CrudRepository`/`JpaRepository` ; chaque méthode publique de `@RestController` hors `auth`/`config` porte `@PreAuthorize` ; aucun `createNativeQuery`/`JdbcTemplate` dans `main`). `AuditLogRepository` expose `JpaSpecificationExecutor` sans filtre.

## Mineurs
1. `Hmac.java:21` : `"\s+"` = espace seul en Java 21 ; écrire `"\\s+"` + test tabulation/saut de ligne. **Avant S2.**
2. `AuditController.java:55-58` : `from` après `to` → 200 page vide ; renvoyer 400 `VALIDATION_ERROR` (peut attendre, à faire avec S2).
3. `OnboardingRunner.java:40` : `System.out.println` à l'encodage de la console Windows ; UTF-8 explicite ou ASCII (cosmétique).
4. Utilisateur Spring par défaut généré (« Using generated security password ») : exclure `UserDetailsServiceAutoConfiguration` ou déclarer un `UserDetailsService` vide.
5. `application-test.yml` livré dans le jar de production : le déplacer vers `src/test/resources`.
6. `application.yml:22-23` : placeholder Flyway `app_role: kine_app` en dur ; utiliser `${KINE_DB_APP_USER:kine_app}` ; prévoir les droits des futures tables (V2+).
7. `AuthService.java:36,50-53` : `RevocationSessions` injecté en `required=false` (révocation silencieusement inactive si absent) ; injection par constructeur. Commentaire de `RevocationSessions.java:19` inexact.
8. Création concurrente du même e-mail → 500 ; mapper `DataIntegrityViolationException` → 409 `EMAIL_DEJA_UTILISE`. `modifier` audite aussi quand rien n'a changé.
9. Tests faibles : `AuthApiTest.java:148-151` (rejeu avec nouveau client, assertion non probante), parité i18n.
10. Le mock Angular est dans l'artefact de production (`app.config.ts:22`, mot de passe fictif dans `main.js`) ; passer par `fileReplacements`.
11. Accessibilité et RTL : pas de repère `<main>`, boutons FR/AR sans `aria-label`/`lang`, `mat-paginator` sans libellé, formats de date en dur au fuseau du navigateur (ADR-009). CSS en propriétés logiques : OK.
12. Hygiène : fichiers temporaires (`e2e/.run/…`) à supprimer après les runs ; `deploy/init-roles.sh` interpole le mot de passe dans un heredoc non quoté ; pas de `HEALTHCHECK` ni d'attente de la base ; double Javadoc dans `e2e/support/Config.java`.
13. `README.md` racine obsolète (« frontend à venir », rien sur le front, l'e2e, le déploiement, `--server.port` pour l'onboarding).
14. Échecs de connexion sur e-mail inconnu non audités (défendable car `cabinet_id` est obligatoire, mais contraire à ADR-004) : amender ADR-004 et la story, ou log technique sans e-mail (IP, `request_id`).

## Remarques
- Conforme (lu) : message 401 identique, calcul bcrypt factice, verrou pessimiste, BCrypt coût 12, politique 12 caractères ; session neuve au login, expirations 30 min / 12 h, révocation à la désactivation ; cookies HttpOnly/Secure/SameSite=Strict ; CSRF par cookie ; permissions par `@PreAuthorize` ; 404 identique hors cabinet ; aucune requête native ; `REVOKE` testé ; audit dans la même transaction (`MANDATORY`) ; `ressourceLibelle` jamais stocké ; `toString` neutres, Hibernate à `warn` ; crypto AES-GCM versionnée ; aucun secret réel.
- Écarts du testeur : à corriger avant le feu vert = B1 (→ B-2) et B3 (→ B-3). Peuvent attendre : B2 (mineur 2) et B4 (mineur 3).
- Critère 9 (S2) : repli « patient indisponible » à livrer avec S2.
- L'ajout seul de l'audit ne vaut que contre le rôle applicatif ; le propriétaire de la base peut modifier le journal (M-5). Une chaîne de hachage pourrait compléter après le MVP.
- Jeton CSRF non renouvelé au login (risque faible) ; désactivation d'un cabinet sans révocation des sessions ; pas de longueur maximale de mot de passe (BCrypt tronque à 72 octets : vérifier et plafonner, par ex. 128) ; pas d'AAD dans AES-GCM (sans effet avant S2).
- Le test de contrat ne couvre que chemins, méthodes, propriétés, `required`, `nullable` (pas les codes d'erreur ni les en-têtes).

---

# Contrôle des correctifs (2e passage du reviewer)

Source : rapport de l'agent `reviewer`, enregistré par le CEO. Aucune donnée réelle.

## Verdict : feu vert avec réserves, aucun bloquant
Le feu vert vaut pour le commit local. L'exposition hors poste local reste conditionnée à la dette ci-dessous.

## Exécuté / lu
- Exécuté : `mvn -B verify` sur une copie (121 tests, 0 échec) ; `ng test --no-watch` (13 fichiers, 77 tests) ; recherche dans le dernier `dist/` : aucune occurrence du mock ni du mot de passe démo.
- Lu seulement : code back et front, docker-compose.yml, Caddyfile, init-roles.sh, résultats de la re-recette e2e (48 tests, 2 échecs N1 et N2, non rejoués par le reviewer).
- Note : le dev-backend dit avoir lancé la pile Compose sur une copie (HTTPS, SPA, API répondent) ; le reviewer écrit qu'elle n'a jamais été exécutée. Écart à lever lors de la recette derrière Caddy.

## Vérification par correctif
B-1, B-2, B-3, B-4, M-5 (partiel), M-6 et mineurs 1 à 8 : corrigés dans le code. N2 corrigé. N1 corrigé (l'accueil n'a plus de `<main>`), e2e à rejouer. Aucune régression constatée (isolation par cabinet, audit en ajout seul, droits des rôles, CSRF).
Réserves de détail :
- B-1 : sans `KINE_ENV`, `application.yml` retombe sur `dev` (clés éphémères, simple WARN). Seul Compose protège (`:?`).
- B-2 : `UtilisateurServiceTest` est un test à mocks, non probant sur `noRollbackFor` ; la preuve du commit réel vient de l'e2e. Pas de test d'intégration côté `mvn verify`.

## Peut attendre (3 suggestions)
1. Refuser l'absence totale de `KINE_ENV` hors profil dev explicite.
2. Test d'intégration `mvn` pour B-2 (API réelle, compteur et audit committés en base malgré le 400).
3. Compose : healthcheck postgres + `depends_on: service_healthy` + `restart` ; documenter que la production exige `SPRING_PROFILES_ACTIVE` vide.

## Dette à lever avant toute exposition publique
- M-1 limitation de débit absente.
- M-2 en-têtes de sécurité du SPA (CSP, frame-ancestors, nosniff, Referrer-Policy, Cache-Control sur index.html) ; recette derrière Caddy (80→443, HSTS, cookie Secure, IP d'audit) ; critère 6 PARTIEL.
- M-3 CI : ajouter `npm ci && npm test`, puis l'e2e.
- M-4 changement de mot de passe : révoquer les autres sessions + `changeSessionId`.
- M-5 le conteneur applicatif reçoit encore le mot de passe du propriétaire de la base (Flyway) : job Flyway séparé ou documenter le risque dans ADR-006.
- M-7 règles ArchUnit (repositories non CrudRepository, @PreAuthorize sur chaque contrôleur, aucune requête native) ; `AuditLogRepository` expose `JpaSpecificationExecutor`.
- Mineur 14 e-mail inconnu non audité (amender ADR-004 ou log technique sans e-mail).
- Mineur 9 test de rejeu `AuthApiTest` à renforcer.
- Mineur 11 formats de date et fuseau (ADR-009).
- Mineur 12 `init-roles.sh` (heredoc non quoté), pas de HEALTHCHECK, doublon Javadoc `e2e/support/Config.java`.
- Mineur 13 README racine (partiellement mis à jour par le dev-backend ; relire).
- Remarques : longueur maximale de mot de passe (plafonner à 128, BCrypt tronque à 72 octets) ; jeton CSRF non renouvelé au login ; désactivation d'un cabinet sans révocation des sessions ; pas d'AAD dans AES-GCM ; le test de contrat ne couvre pas les codes d'erreur ni les en-têtes.
- Écarts de contrat à documenter : code `OUT_OF_RANGE` sur `to` (GET /audit-logs, from > to) ; verrouillage au 5e échec du changement de mot de passe ; `KINE_DEMO_MOT_DE_PASSE` exigé même hors demo.

## À faire avant S2 (obligatoire)
- Isolation des patients (404 entre cabinets A et B) et critères 8, 9 et 10 complets dans les e2e.
- Fournir le port `NomsPatients` (S2) et le repli « patient indisponible » (critère 9).
- Corriger `Hmac` : déjà fait (mineur 1).
