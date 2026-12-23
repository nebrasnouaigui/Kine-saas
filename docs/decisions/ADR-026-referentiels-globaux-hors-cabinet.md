# ADR-026 : Référentiels globaux hors cabinet (centres CNAM) : lecture seule, chargés par migration

Statut : ACCEPTÉ pour S4. Date : 2026-11-15. Stories : S4 (sélecteur et validation du bureau d'une PEC), S7a et S7b (bureau de dépôt du cabinet, QO-31). Complète ADR-002 (exceptions au `@TenantId`) et ADR-001 (modules). Source des données : `docs/recherche/ref-bureaux-cnam.md` (observé, non officiel, à valider).

## Contexte
La PEC porte un code de bureau CNAM (`bureau_cnam`) saisi à la main. Un export du concurrent donne la liste de 57 bureaux (code à 2 chiffres, nom, code postal). Cette liste est la même pour tous les cabinets et ne contient aucune donnée de patient. La règle ArchUnit R2 exige `@TenantId` sur toute entité hors `cabinet`, `utilisateur`, `audit` ; R3 interdit les requêtes natives et `JdbcTemplate` hors `commun.numerotation`. Il faut donc une table sans `cabinet_id`, sans casser ces garde-fous ni créer un moyen d'écrire des données partagées depuis l'API.

## Options
1. Constante ou enum Java : simple, mais une correction exige un déploiement et la liste n'est pas interrogeable par l'API de la même façon que les autres données ; pas de statut de vérification.
2. Table globale par cabinet (une copie par cabinet) : respecte R2, mais duplique 57 lignes par cabinet, et chaque correction doit être répétée.
3. Table globale unique, entité JPA en lecture seule, dans un module `referentiel` exempté de R2 par PAQUET, avec une règle ArchUnit de remplacement (R10) et des droits SQL en SELECT seul. Chargement par migration Flyway.
4. Table globale avec `@TenantId` sur un cabinet « système » : détourne le mécanisme du tenant, fragile.

## Décision
Option 3.
1. **Module `referentiel`** (paquet `tn.kine.referentiel`) : `domain` (entité `CentreCnam`), `service` (`CentreCnamService`, public), `api` (contrôleur). Aucune dépendance vers un autre module métier (il ne dépend que de `commun`). `priseencharge` (et plus tard `cabinet`/`declaration`) l'appelle par `referentiel.service` seulement.
2. **Exception à R2 par paquet, pas par liste de classes** : R2 devient « toute `@Entity` hors paquets `cabinet`, `utilisateur`, `audit` et `referentiel` porte `@TenantId` ». Même mécanisme que les exceptions déjà admises (ADR-002) : un paquet, visible d'un coup d'oeil dans `ReglesArchitecture`. Ajouter un paquet à cette liste est un changement revu, motivé dans un ADR.
3. **Règle de remplacement R10** (ArchUnit) : dans `referentiel`, toute entité est `@Immutable` ; tout repository étend `org.springframework.data.repository.Repository` (pas `CrudRepository` ni `JpaRepository`) et ne déclare que des méthodes `find*` ; aucun `@Modifying`, aucun `save` ni `delete`. Aucun autre module n'importe le repository (il passe par le service). R3 reste inchangée : on lit par JPQL ou méthodes dérivées, jamais en natif.
4. **Droits SQL** : le rôle applicatif a SELECT seulement sur `centre_cnam` (pas d'INSERT, UPDATE, DELETE). Seul Flyway (rôle propriétaire du schéma) écrit.
5. **Chargement par migration Flyway, versionnée** : le jeu initial est une migration de données ; une correction future est une NOUVELLE migration (INSERT, UPDATE ciblé). Jamais de mise à jour manuelle en base, jamais d'écran d'édition. L'historique des corrections est ainsi dans le dépôt.
6. **Colonnes** : `code CHAR(2) PRIMARY KEY CHECK (code ~ '^[0-9]{2}$')`, `nom VARCHAR(80) NOT NULL`, `code_postal VARCHAR(10) NULL`, `actif BOOLEAN NOT NULL DEFAULT TRUE`, `source VARCHAR(60) NOT NULL`, `verifie_officiellement BOOLEAN NOT NULL DEFAULT FALSE`. Les valeurs du jeu initial sont celles de `ref-bureaux-cnam.md`, `source = 'KINEPRO_EXPORT_2026-11'`, `verifie_officiellement = FALSE`. Une ligne n'est jamais supprimée (on passe `actif` à faux).
7. **Pas de clé étrangère** de `prise_en_charge.bureau_cnam` vers `centre_cnam`. Un code inconnu AVERTIT mais ne bloque pas : la liste est non officielle et possiblement incomplète (codes absents constatés), et un kiné doit pouvoir saisir la PEC qu'il a sous les yeux. L'API renvoie `bureauCnamNom` nul et un avertissement `BUREAU_CNAM_INCONNU` ; l'écran affiche « 13 (Ben Arous) » si connu, « 99 (bureau inconnu) » sinon.
8. **Endpoint de lecture** `GET /referentiels/centres-cnam` : permission existante `PRISE_EN_CHARGE_LIRE` (pas de nouvelle permission), non paginé (une soixantaine de lignes), trié par code, non audité (aucune donnée de santé ni donnée de cabinet), `Cache-Control: no-store` comme le reste de l'API. Recherche dans le sélecteur faite côté front (liste petite).
9. **Règle générale** pour les référentiels suivants (actes, tarifs conventionnels, etc.) : même modèle (paquet `referentiel`, lecture seule, migration), sans nouvel ADR tant qu'ils restent globaux, publics et en lecture seule. Toute donnée propre à un cabinet reste `@TenantId`.
10. **Bureau de dépôt du cabinet** (S7a, QO-31) : paramètre du CABINET (`cabinet.bureau_depot_cnam`, nullable, ajouté par la migration de S7a), choisi dans le même référentiel, validé par avertissement comme le bureau d'une PEC. Valeur non figée tant que QO-31 n'est pas répondue ; si chaque praticien dépose à un bureau différent, ADR-020 point 7 s'applique (colonne additive sur le praticien).

## Conséquences
- Aucune fuite entre cabinets possible par ce module : il ne contient rien de propre à un cabinet, et l'API ne peut pas y écrire (R10 + SELECT seul).
- Un test d'isolation spécifique n'est pas nécessaire pour la table ; deux tests remplacent la matrice : le jeu de données est identique pour deux cabinets, et l'écriture est impossible (SQL refusé pour le rôle applicatif).
- La liste n'est pas officielle : le champ `verifie_officiellement` garde la trace ; passer à vrai se fait par une migration quand la source est confirmée (CNAM ou sœur kiné).
- Les anomalies de la source (code postal en double de Hammamet et Tataouine) sont chargées telles quelles et documentées ; le code postal n'est pas affiché ni utilisé dans S4, donc le risque est nul pour l'instant.
- Coût : un paquet, une entité, un service, un contrôleur, une migration, une règle ArchUnit. Pas de cache applicatif (57 lignes, lecture rare).
- Réversible : si la liste officielle diffère, une migration corrige ; si un référentiel devait devenir modifiable par cabinet, il quitterait ce paquet et gagnerait `@TenantId`.
