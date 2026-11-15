# ADR-002 : Multi-tenant par colonne `cabinet_id`

Statut : ACCEPTÉ. Date : 2026-11-15.

## Contexte
Plusieurs cabinets sur la même instance ; l'isolation est un critère d'acceptation de chaque story (fuite entre cabinets = incident grave de données de santé).

## Options
1. Une base ou un schéma par cabinet : isolation forte, mais migrations et exploitation multipliées.
2. **Schéma partagé, colonne `cabinet_id` sur chaque table métier**, filtrage automatique.
3. Idem + Row Level Security PostgreSQL.

## Décision
- Option 2 pour le MVP. Toute table métier porte `cabinet_id UUID NOT NULL` (FK `cabinet`), indexé, premier élément des index composites.
- Mécanisme : `@TenantId` Hibernate 6 sur les entités métier (filtre automatique en lecture, valeur posée à l'insertion) avec un `CurrentTenantIdentifierResolver` qui lit le `cabinet_id` du principal authentifié. Sans authentification, le resolver renvoie un UUID nul sentinelle qui ne correspond à rien (échec fermé).
- Exceptions explicites : `cabinet`, `utilisateur` (recherche par e-mail avant connaissance du tenant) et `audit_log` n'utilisent pas `@TenantId` ; leurs repositories prennent `cabinetId` en paramètre et sont couverts par des tests dédiés.
- Requêtes natives : `@TenantId` ne s'applique pas ; elles sont interdites sauf revue, et doivent contenir `cabinet_id = :cabinetId`.
- Une ressource d'un autre cabinet répond **404** (pas 403) : on ne confirme pas son existence.
- Test d'isolation obligatoire par ressource : base abstraite d'intégration qui crée deux cabinets et vérifie que toutes les lectures, listes, mises à jour renvoient vide/404 en croisé, y compris `findById`.
- Risque connu : comportement de `@TenantId` sur certains accès (`findById`, requêtes natives, cache de second niveau désactivé). Si un test d'isolation révèle une faille, on bascule sur des méthodes de repository explicites `findByIdAndCabinetId`, sans changer le contrat.
- Évolution (hors MVP) : Row Level Security Postgres en seconde barrière, avec `SET LOCAL app.cabinet_id`.

## Conséquences
- Un seul schéma à migrer et sauvegarder.
- Les jobs hors requête (démo seed, purge) doivent fixer le tenant explicitement.
- Les identifiants sont des UUID aléatoires (non énumérables).
