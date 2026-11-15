# ADR-004 : Authentification par session serveur, verrouillage, MFA

Statut : ACCEPTÉ (session, verrouillage) ; MFA TOTP ACCEPTÉ comme prérequis de G-DATA, planifié après S1 (story S1b). Date : 2026-11-15. Hypothèses : H8, H10.

## Contexte
SPA Angular + API sur le même domaine. Exigence « authentification forte » (CLAUDE.md), expiration de session, verrouillage après 5 échecs (S1 critères 1, 2, 5, 6).

## Options
1. JWT dans le localStorage : exposé au vol par XSS, révocation difficile.
2. JWT en cookie HttpOnly + refresh : plus de pièces mobiles.
3. **Session serveur (Spring Session JDBC), cookie HttpOnly, Secure, SameSite=Strict, + CSRF.**
4. OAuth2/Keycloak externe : puissant mais composant supplémentaire à héberger et à sécuriser ; surdimensionné pour 2 rôles.

## Décision
- Option 3. Sessions stockées dans PostgreSQL (tables `spring_session*` dans Flyway, `initialize-schema=never`). Révocation immédiate (logout, désactivation, verrouillage), pas de secret de signature à gérer.
- Même origine (Angular servi par le reverse proxy, API sous `/api`) : pas de CORS ouvert ; SameSite=Strict + jeton CSRF (`CookieCsrfTokenRepository`, en-tête `X-XSRF-TOKEN` par intercepteur Angular).
- Expiration : inactivité 30 min ; durée absolue 12 h. 401 si expirée.
- Mots de passe : `DelegatingPasswordEncoder` (BCrypt coût 12 par défaut, migrable). Politique : 12 caractères minimum, différent de l'e-mail. Jamais loggés.
- Verrouillage : 5 échecs consécutifs => verrouillage 15 min (`tentatives_echec`, `verrouille_jusqu_a`) ; compteur remis à zéro au succès. Chaque échec est audité. Réponse toujours 401 générique (pas d'énumération de comptes). Limitation de débit par IP au niveau du reverse proxy.
- Fixation de session : nouvelle session au login. Logout invalide la session.
- Premier accès d'un compte créé par le kiné : mot de passe temporaire, `doit_changer_mdp = true`, changement forcé.
- **MFA TOTP (S1b)** : obligatoire pour le rôle KINE avant G-DATA (ADR-003), recommandé pour SECRETAIRE ; secret TOTP chiffré (ADR-007), codes de secours hachés. Hors périmètre de S1 pour ne pas gonfler la tranche, mais le schéma de S1 prévoit `mfa_actif` pour éviter une migration lourde.
- Création initiale d'un cabinet et de son premier KINE : hors API publique (aucun auto-enregistrement). Commande d'administration (profil Spring `onboarding`, ou script SQL documenté) en MVP. Profil `demo` : jeu de données fictives (ADR-013).

## Conséquences
- Un aller-retour PostgreSQL par requête pour la session : négligeable à cette échelle.
- Pas de scalabilité horizontale sans état, inutile ici.
- L'e2e et le front doivent gérer le jeton CSRF.
