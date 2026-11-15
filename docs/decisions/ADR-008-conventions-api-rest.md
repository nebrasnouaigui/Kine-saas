# ADR-008 : Conventions d'API REST

Statut : ACCEPTÉ. Date : 2026-11-15.

## Décision
- Préfixe `/api/v1`, JSON UTF-8, noms de ressources en français au pluriel (`patients`, `rendez-vous`, `series`), champs JSON en camelCase français (`dateNaissance`).
- Contrat : `docs/architecture/openapi.yaml` (OpenAPI 3.0) est la référence validée par l'architecte et le dev front. Le backend génère sa spécification avec springdoc ; un test de contrat compare les chemins et schémas avec le fichier du dépôt et échoue en cas d'écart (le YAML du dépôt est mis à jour dans la même PR).
- Erreurs : `application/problem+json` (RFC 7807) avec `type`, `title`, `status`, `code` (stable, majuscules, ex. `VALIDATION_ERROR`) et `errors[]` `{field, code, params}` pour les erreurs de champ. Pas de texte traduit côté serveur : le front traduit `code` via i18n (ADR-010).
- Codes : 400 validation, 401 non authentifié, 403 droit insuffisant, 404 inconnu ou autre cabinet, 409 conflit (doublon, créneau, version), 423 non utilisé.
- Pagination : `page` (base 0), `size` (défaut 20, max 100), réponse `{content, page, size, totalElements}`. Tri : `sort=champ,asc`, liste blanche de champs.
- Dates : `LocalDate` ISO `2026-12-07` ; instants en ISO 8601 avec offset ; fuseau du cabinet `Africa/Tunis` par défaut (ADR-009).
- Verrou optimiste : les ressources modifiables exposent `version` ; `PUT/PATCH` l'exige, 409 `VERSION_CONFLICT` sinon.
- Idempotence : pas de clé d'idempotence en S1 à S3 ; elle sera étudiée pour les paiements (S6).
- Sécurité : CSRF sur les méthodes non sûres, `Cache-Control: no-store` sur toutes les réponses de données patient.
- Jamais d'entité JPA exposée : DTO (records Java) et mappage explicite.

## Conséquences
- Front et back peuvent travailler en parallèle dès le YAML figé.
- Les messages d'erreur affichés sont uniquement dans les fichiers de traduction.

## Amendement v0.2 (2026-11-15), aligné sur le back S1 livré
- **CSRF** : cookie `XSRF-TOKEN` (non HttpOnly, Secure, SameSite=Strict, Path=/), en-tête `X-XSRF-TOKEN` sur POST, PUT, PATCH, DELETE. Exempt : `POST /auth/login`. Le cookie est posé par toute réponse sous `/api/v1` quand il est absent (même un 401) : le front appelle `GET /config` puis `GET /auth/me` au démarrage. Un test back vérifie ce `Set-Cookie` sur un premier GET anonyme ; un test front vérifie que l'intercepteur l'envoie.
- **Codes 403** : `ACCES_REFUSE` (permission), `CSRF_INVALIDE`, `MOT_DE_PASSE_A_CHANGER`. Tant que `doitChangerMotDePasse` est vrai, tout est refusé en 403 `MOT_DE_PASSE_A_CHANGER` sauf `login`, `me`, `mot-de-passe`, `logout` (et `/config` public). Le front redirige vers l'écran de changement.
- **Erreurs de champ** : vocabulaire livré `REQUIRED`, `INVALID_LENGTH`, `INVALID_FORMAT`, `OUT_OF_RANGE`, `INVALID` (contraintes Bean Validation) + codes métier (`TROP_COURT`, `EGAL_EMAIL`, `MOT_DE_PASSE_INCORRECT`, `IDENTIQUE_ANCIEN`, `AUTO_DESACTIVATION_INTERDITE`, `DATE_FUTURE`, `PRATICIEN_INVALIDE`). Les plans S2 et S3 utilisent ce vocabulaire (et non `TOO_LONG` / `INVALID_DATE`). Pour les paramètres de requête, `errors[].field` est le nom du paramètre. Catalogues dans les schémas `CodeErreur` et `CodeErreurChamp` de `openapi.yaml` ; les clients tolèrent un code inconnu.
- **Valeurs nulles** : le back sérialise les champs nuls ; le contrat marque `nullable: true` ; les types front sont `T | null`.
- **Listes non paginées** : autorisées quand le volume est borné par construction (`/utilisateurs`, `/praticiens`) ; elles le disent dans le contrat. Tout le reste est paginé.
- **Ressource sans `version`** : une ressource dont la modification pose un état idempotent (`PATCH /utilisateurs/{id}`) n'expose pas de `version` ; le contrat le dit.
- **Configuration publique** : `GET /config` (sans authentification) renvoie `{environnement: DEV|DEMO|PROD, donneesFictives}`. Source de vérité du bandeau DONNÉES FICTIVES (ADR-013) : le front ne dépend plus d'un drapeau de build, ce qui évite un front « prod » devant un back de démo (ou l'inverse). `donneesFictives` vaut vrai pour tout environnement sauf `PROD`. Aucune information sensible dans cette réponse.
- **429** sur `POST /auth/login` vient du reverse proxy (ADR-004), corps hors problem+json.
- **`ressourceLibelle`** sur le journal d'audit : voir ADR-006, amendement.
