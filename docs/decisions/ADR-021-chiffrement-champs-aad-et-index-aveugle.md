# ADR-021 : Chiffrement des champs, AAD obligatoire par colonne, index aveugle par cabinet et domaine

Statut : ACCEPTÉ (amende ADR-007). Date : 2026-11-15. Hypothèses : H8, H13. Stories : S2 (premières colonnes chiffrées), S4, S7a, S1b. Dette : D-8 de `dette-technique.md`.

## Contexte
`AesGcmCipher` livré avec S1 chiffre sans AAD (données authentifiées associées) : un chiffré copié d'une colonne ou d'une table vers une autre se déchiffre sans erreur. Aucune colonne chiffrée n'est encore écrite par le code livré : `utilisateur.mfa_secret_chiffre` existe mais aucun code ne l'alimente (vérifié : `AesGcmConverter` n'est référencé par aucune entité). Changer le format est donc gratuit AUJOURD'HUI et coûteux après la première donnée de patient (migration de rechiffrement). S2 ajoute les premières colonnes chiffrées (n° de pièce, n° d'affiliation), S4 en ajoute trois (racine, clé, nom de l'assuré).

Deuxième point : l'index aveugle livré (`Hmac.indexAveugle(valeur)`) ne sépare ni les domaines (un CIN et un n° d'affiliation de même valeur donnent le même index) ni les cabinets (la même personne dans deux cabinets donne le même index, donc corrélable par quelqu'un qui lit la base). La normalisation n'enlève que l'espace.

## Options
1. Statu quo (pas d'AAD) : simple, mais un attaquant qui écrit en base (injection, compte applicatif compromis) peut échanger des chiffrés entre colonnes sans que rien ne casse.
2. **AAD statique par colonne** (« patient.numero_piece ») : un convertisseur par colonne, aucun changement de modèle. Bloque le déplacement d'un chiffré vers une autre colonne ou table.
3. AAD liée à la ligne (cabinet + identifiant de la ligne) : bloque aussi l'échange entre deux patients, mais un `AttributeConverter` JPA ne connaît pas la ligne ; il faudrait des écouteurs d'entité et des champs transitoires (complexité disproportionnée au MVP).

## Décision
1. **Option 2, obligatoire pour toute colonne chiffrée présente et future.** `AesGcmCipher.chiffrer(clair, contexte)` et `dechiffrer(stocke, contexte)` : le contexte (« table.colonne ») est passé en AAD (`"kine/" + contexte`, UTF-8).
2. **Nouveau format `v2:<keyId>:<iv>:<texte chiffré>`**. Le format `v1` (sans AAD) est SUPPRIMÉ du code : aucune donnée n'existe. Avant de supprimer, une requête de contrôle (`select count(*) from utilisateur where mfa_secret_chiffre like 'v1:%'`) doit renvoyer 0 sur chaque base de démo existante. Si elle renvoie autre chose, on garde un décodeur `v1` en lecture seule et un job de réécriture.
3. **Un convertisseur par colonne** : classe abstraite `ChampChiffreConverter implements AttributeConverter<String,String>` (dans `commun.crypto`, constructeur `AesGcmCipher`), sous-classes minuscules qui ne fournissent que `contexte()` : `PieceIdentiteConverter` (« patient.numero_piece »), `AffiliationPatientConverter`, `AffiliationRacinePecConverter`, `AffiliationClePecConverter`, `NomAssurePecConverter`, `SecretTotpConverter`, plus tard `IdentifiantPrestataireConverter`. `AesGcmConverter` (sans contexte) est supprimé.
4. **Index aveugle** : `Hmac.indexAveugle(UUID cabinetId, DomaineIndex domaine, String valeur)` = HMAC-SHA256(clé, `domaine ":" cabinetId ":" valeurNormalisée`). Domaines : `CIN`, `PASSEPORT`, `AFFILIATION`. Un CIN et un passeport de même valeur sont des pièces différentes et ne sont jamais en doublon. Patient et PEC partagent `AFFILIATION` (même cabinet). Normalisation unique (trim, majuscules `Locale.ROOT`, suppression de tout blanc Unicode, des tirets, barres obliques, points). Le cabinet dans l'entrée empêche de corréler une même personne entre deux cabinets en lisant la base.
5. **Contrôle d'intégrité gratuit** : l'index aveugle est calculé sur le clair et le cabinet ; une requête d'exploitation (job `ControleCoherenceChiffrement`, runbook, P3) déchiffre et recalcule l'index de chaque ligne : un chiffré échangé entre deux lignes ne correspond plus à l'index de sa ligne. Cela remplace l'AAD de l'option 3.
6. `toString()` et logs : aucun clair, aucun chiffré (inchangé).

## Conséquences
- Coût : environ une demi-journée (cipher, convertisseurs, tests, mise à jour de `CryptoTest`), à faire AVANT la première écriture de S2.
- Toute future colonne chiffrée = une sous-classe de 5 lignes et un contexte unique (règle ArchUnit : un `@Convert` ne peut viser qu'une sous-classe de `ChampChiffreConverter`, et deux sous-classes ne partagent jamais un contexte ; test).
- Changer un contexte après des données réelles est une migration de rechiffrement : les contextes sont figés par ce document.
- Un chiffré échangé entre deux lignes d'une MÊME colonne n'est pas empêché par l'AAD (option 3 écartée) ; il est détecté par le contrôle de l'index (point 5).
- La clé d'index aveugle et la clé de chiffrement restent distinctes (ADR-007).

## Tests exigés (avant le code)
`CryptoTest` mis à jour : aller-retour avec contexte ; chiffré d'un contexte refusé sous un autre contexte (`IllegalStateException`) ; deux chiffrements du même clair différents ; falsification détectée ; rotation `keyId` ; format `v2:` ; absence de lecture `v1`. `ConvertisseursChampsTest` : tous les contextes distincts, un chiffré de `patient.numero_piece` collé dans `patient.numero_affiliation` en SQL direct échoue à la lecture. `HmacTest` : même valeur, cabinets différents => index différents ; domaines différents => index différents ; `"12 34-56/78"`, tabulation, espace insécable => même index que `"12345678"` ; nul => nul. `ConverterJpaTest` (intégration, entité sonde en migration de test) : le convertisseur est bien instancié par Hibernate avec son `AesGcmCipher` injecté (première utilisation réelle d'un `@Convert` à constructeur), colonne SQL brute sans le clair.
