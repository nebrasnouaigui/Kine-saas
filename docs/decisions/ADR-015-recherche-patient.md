# ADR-015 : Recherche de patient insensible à la casse et aux accents

Statut : ACCEPTÉ. Date : 2026-11-15. Story : S2 critère 3.

## Options
1. Extension PostgreSQL `unaccent` + `pg_trgm` : puissant, mais `unaccent` n'est pas IMMUTABLE (fonction enveloppe nécessaire), moins portable.
2. **Colonne `recherche` normalisée par le code Java à l'écriture** : minuscules, décomposition Unicode NFD, suppression des diacritiques (et des marques arabes : tashkeel, tatweel), espaces compactés ; la requête normalise les mots saisis de la même façon.

## Décision
- Option 2. `patient.recherche` = normalisation de `nom + ' ' + prenom + ' ' + telephone(chiffres seuls)`. Recherche : chaque mot saisi doit apparaître (`LIKE %mot%`) dans `recherche` (ET logique), donc « ben sal » trouve « Ben Salah », « salah ben » aussi.
- Passe par JPQL/Specification (le filtre `@TenantId` s'applique, ADR-002). Pas d'index spécialisé en MVP (volumétrie d'un cabinet : quelques milliers de lignes) ; index `pg_trgm` à ajouter si la mesure le justifie.
- CIN et affiliation exclus de la recherche partielle (chiffrés, ADR-007) ; recherche exacte possible via index aveugle (`?cin=`) pour la détection de doublon.
- La normalisation est recalculée à chaque création/modification de nom, prénom, téléphone.

## Conséquences
- Test unitaire de la fonction de normalisation (accents FR, arabe) ; la même logique n'est pas dupliquée côté front (le serveur filtre).
