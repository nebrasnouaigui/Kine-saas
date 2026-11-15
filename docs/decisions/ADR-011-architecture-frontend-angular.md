# ADR-011 : Architecture du front Angular

Statut : ACCEPTÉ. Date : 2026-11-15.

## Décision
- Angular (dernière version stable au démarrage), composants standalone, signals, `inject()`, routes paresseuses (`loadComponent`/`loadChildren`), formulaires réactifs typés, Angular Material.
- Pas de NgRx : état local par feature avec services à signals (`PatientsStore` etc.) et `HttpClient`. Réévaluer si l'état partagé devient complexe.
- Arborescence `frontend/src/app/` :
  - `core/` : `auth/` (AuthService, guards fonctionnels, intercepteurs session/CSRF/erreurs), `i18n/`, `api/` (types TypeScript alignés sur l'OpenAPI), `layout/` (shell, menu selon permissions).
  - `shared/` : composants réutilisables (champ de formulaire avec erreurs i18n, dialogue de confirmation, pipes `dt` et dates).
  - `features/` : `auth/`, `utilisateurs/`, `audit/`, `patients/`, `agenda/`, puis `prise-en-charge/`, `seance/`, `facturation/`.
- Intercepteur d'erreurs : 401 => purge de l'état et redirection `/connexion` ; erreurs `problem+json` => message i18n.
- Menu et routes filtrés par permissions renvoyées par `/auth/me` (confort d'affichage ; la sécurité réelle est côté serveur).
- Agenda : grille semaine/jour maison (CSS grid, groupement par jour), sans bibliothèque de calendrier tierce (simplicité, RTL maîtrisé).
- Types d'API : écrits à la main depuis `openapi.yaml` en MVP (générateur envisageable plus tard).
- Responsive : Material + breakpoints `BreakpointObserver` (H10).

## Conséquences
- Peu de dépendances, bonne testabilité (services mockés avec `HttpTestingController`).
- Le contrôle d'accès front n'est qu'ergonomique ; chaque règle est testée côté back.
