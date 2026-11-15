# Plan S2 : fiche patient et consentement

Version 0.2 (2026-11-15) : intègre l'amendement S2 du PRD v0.2 (impacts 1 à 5 de `stories.md`). Les passages nouveaux ou modifiés sont marqués (v0.2).
Dépend de : S1. ADR : 002, 005, 006, 007 (amendement), 008 (amendement), 015, 020. Hypothèses : H4 (champs), H8 (forme du consentement : provisoire), H11, H13. Contrat : `openapi.yaml` (tag patients).

Constat (v0.2) : le dépôt ne contient que la migration V1 et le code de S1 ; S2 n'est pas codée. Les changements d'amendement s'intègrent donc DIRECTEMENT dans V2 : aucune migration corrective, aucun rattrapage de données. Si le CEO indique que S2 a été codée ailleurs, ajouter seulement une migration `V<n>` sans changement de schéma (la règle de doublon est applicative) et rejouer les tests 14 à 19.

Rappel : données de démonstration fictives uniquement ; le texte de consentement livré est un BROUILLON (version `2026-11-BROUILLON`) à faire valider par le juriste avant G-DATA.

## 1. Migration Flyway
`V2__patient_consentement.sql` :
- `patient` : colonnes de `overview.md` ; `cin_chiffre` et `numero_affiliation_chiffre` `TEXT` ; `cin_bidx`, `affiliation_bidx` `CHAR(64)` ; `recherche TEXT NOT NULL` ; index `(cabinet_id, recherche)`, `(cabinet_id, cin_bidx)`, `(cabinet_id, affiliation_bidx)` (non uniques : le doublon est un avertissement, pas une interdiction) ; CHECK `type_assure`.
- (v0.2) `numero_affiliation_chiffre` et `affiliation_bidx` RESTENT sur `patient` : valeur PAR DÉFAUT, l'autorité est la PEC (S4). Commentaire SQL sur les deux colonnes. `type_assure` reste NULL-able (inconnu).
- (v0.2) `UNIQUE (id, cabinet_id)` sur `patient` pour permettre les clés étrangères composites des tables suivantes (ADR-020, défense en profondeur multi-tenant). `ALTER TABLE utilisateur ADD CONSTRAINT ux_utilisateur_id_cabinet UNIQUE (id, cabinet_id)` dans la même migration (utile à S3).
- `consentement` : FK patient, index `(cabinet_id, patient_id, recueilli_le DESC)`. Ajout seul : le retrait renseigne `retire_le`, `retire_par`.
- Permissions du rôle applicatif : pas de `DELETE` sur `consentement`.

## 2. Back : fichiers
- `commun/crypto/` (déjà présent depuis S1, partagé avec S4 et S7a, ADR-007 amendement) :
  - (v0.2) `Hmac.indexAveugle(DomaineIndex domaine, String valeur)` : séparation de domaine (`CIN`, `AFFILIATION`), normalisation unique (trim, majuscules `Locale.ROOT`, suppression de tous les espaces blancs dont l'insécable, tirets, barres obliques, points). Remplace la signature actuelle à un argument (aucun appelant avant S2). Le dossier n'a plus de classe `BlindIndex` : le plan v0.1 la nommait ainsi, la classe livrée s'appelle `Hmac`.
  - `AesGcmConverter` inchangé. La PEC (S4) l'utilisera telle quelle sur `affiliation_racine` et `affiliation_cle` et appellera `indexAveugle(AFFILIATION, racine + cle)`.
  - (v0.2) Clés fictives stables pour les profils `demo` et test (voir ADR-007 amendement : sinon les champs chiffrés d'une base de démo persistante deviennent illisibles au redémarrage).
- `patient/domain/` : `Patient` (`@TenantId cabinet`, `@Convert(AesGcmConverter)` sur CIN et affiliation, `@Version`), `Consentement`, `PatientRepository` (Specification pour la recherche ; `findByCinBidx` ; (v0.2) `findByAffiliationBidxAndTypeAssureIsNullOrTypeAssureNot(bidx, AYANT_DROIT)` ou requête JPQL équivalente `typeAssure IS NULL OR typeAssure <> AYANT_DROIT`), `ConsentementRepository` (`findFirstByPatientIdAndRetireLeIsNullOrderByRecueilliLeDesc`).
- `patient/service/` : `NormalisationRecherche` (fonction pure, ADR-015), `PatientService` (créer avec détection de doublon, modifier, lire, rechercher), `ConsentementService` (enregistrer, retirer), `PatientResumeLecture` (interface publique, voir ci-dessous), `PatientNoms` (implémente le port `NomsPatients` du module `audit`, ADR-006 amendement).
- `patient/api/` : `PatientController`, `ConsentementController`, DTO records, mappage explicite. (v0.2) `toString()` des records contenant CIN ou affiliation ne les imprime jamais (même précaution que `Moi`).
- Config clés : `kine.crypto.data-key-v1`, `kine.crypto.bidx-key-v1` (placeholders obligatoires hors test ; l'appli ne démarre pas sans eux en profil prod).
- Audit : `CREATE_PATIENT`, `READ_PATIENT`, `UPDATE_PATIENT` (details = noms de champs modifiés, pas de valeurs), `SEARCH_PATIENT` (details = nombre de résultats), `CREATE_CONSENTEMENT`, `UPDATE_CONSENTEMENT`. (v0.2) Filtre `patientId` ajouté à `GET /audit-logs` (« qui a ouvert ce dossier » ; ajout non cassant ; le contrat de ce paramètre est ajouté à `openapi.yaml` avec cette PR) et `ressourceLibelle` rempli pour les lignes à `patient_id` (via `NomsPatients`).
- Permissions : `PATIENT_LIRE`, `PATIENT_ECRIRE`, `CONSENTEMENT_ECRIRE` pour KINE et SECRETAIRE (H11).

### Règle de doublon (v0.2, remplace celle du plan v0.1)
- CIN : inchangée. Même `cin_bidx` dans le cabinet : doublon.
- Affiliation : la comparaison ne s'applique QUE si la fiche créée ou modifiée n'est pas `AYANT_DROIT` ET aux seules fiches existantes dont `type_assure` est nul ou `ASSURE_PRINCIPAL`. Une fiche `AYANT_DROIT` ne déclenche jamais l'avertissement d'affiliation et n'en est jamais la cible (n° d'assuré partagé dans une famille [D], QO-32). Un type inconnu (nul) est traité comme assuré principal : on préfère un avertissement en trop.
- Réponse : 409 `DOUBLON_PATIENT` avec `patientsExistants` (résumés) et `champsEnDoublon` (`CIN`, `AFFILIATION`, ou les deux) ; avec `confirmerDoublon=true` : création. Idem en `PUT` si CIN, affiliation OU `typeAssure` change (passer de principal à ayant droit ne déclenche rien ; l'inverse réévalue).
- `GET /patients?numeroAffiliation=` n'applique PAS cette règle : il renvoie toute la famille (utile à la pré-saisie et à la recherche).
- Alternative écartée : conserver l'avertissement et le rendre purement informatif ; le PO a retenu la suppression pour les ayants droit (critère S2-9).

### Résumé patient exposé à la PEC (v0.2)
`PatientResumeLecture` (interface publique du module `patient`, aucune entité exposée) :
- `Optional<PatientResume> resume(UUID id)` et `Map<UUID, PatientResume> resumes(Collection<UUID>)` : id, nom, prénom, téléphone, date de naissance, `consentementRecueilli` (agenda, S3).
- (v0.2) `Optional<PatientPourPec> pourPec(UUID id)` : `record PatientPourPec(UUID id, String nom, String prenom, TypeAssure typeAssure, String affiliationParDefaut, boolean consentementRecueilli)`. Sert à la pré-saisie de la PEC (S4 critère 10 : n° et qualité pré-remplis, modifiables, la fiche patient n'est pas modifiée) et à l'avertissement de consentement (S4 critère 13).
- Règles : vide si le patient est d'un autre cabinet ; `affiliationParDefaut` est déchiffrée seulement dans cet objet ; `toString()` ne l'imprime pas ; `pourPec` n'audite pas elle-même : le cas d'usage S4 qui l'appelle écrit sa propre ligne d'audit (`READ_PEC`, `patient_id` renseigné) puisque c'est lui qui livre l'affiliation à l'écran.
- La qualité PEC (assuré / conjoint / autre) est une liste distincte (QO-33) : `PatientPourPec` ne fait aucune conversion `typeAssure` -> qualité PEC ; la suggestion de pré-saisie est faite par S4.

### Validation (v0.2, alignée sur le back livré)
`nom`, `prenom` obligatoires et non vides ; date de naissance non future ; téléphone format souple ; erreurs par champ avec les codes DÉJÀ livrés par `ApiExceptionHandler` : `REQUIRED`, `INVALID_LENGTH`, `INVALID_FORMAT`, `OUT_OF_RANGE`, `INVALID`, plus `DATE_FUTURE` pour la naissance (plan v0.1 écrivait `TOO_LONG` et `INVALID_DATE` : abandonnés, voir ADR-008 amendement).

## 3. Tests à écrire en premier
Unitaires :
1. `NormalisationRechercheTest` : « Ben Salah », « BEN  SALAH », « bén sâlah » => même résultat ; noms arabes avec tashkeel ; téléphone réduit aux chiffres.
2. `AesGcmConverterTest` : aller-retour, deux chiffrements du même clair différents, falsification détectée, rotation `keyId`.
3. `HmacTest` (v0.2, remplace `BlindIndexTest`) : même valeur normalisée => même index ; clé différente => index différent ; `"12 34-56/78"`, `"1234 5678"` (espace insécable), tabulation => même index que `"12345678"` ; (v0.2) domaines différents (`CIN` / `AFFILIATION`) pour une même valeur => index différents ; valeur nulle => nul.
Intégration (Testcontainers, base à deux cabinets) :
4. Critère 1 : secrétaire crée avec nom, prénom, téléphone => 201 ; patient dans le cabinet de la secrétaire ; ligne `CREATE_PATIENT`.
5. Critère 2 : sans nom ou prénom => 400 `VALIDATION_ERROR` avec `errors` par champ (`REQUIRED`) ; nom trop long => `INVALID_LENGTH` ; naissance future => `DATE_FUTURE`.
6. Critère 3 : 3 patients dont « Ben Salah » ; `q=ben sal`, `q=BEN`, `q=bén` => seuls les correspondants ; recherche limitée au cabinet ; `SEARCH_PATIENT` auditée sans le terme.
7. Critère 4 : `consentementRecueilli=false` à l'ouverture ; `POST consentements` => date, version, utilisateur enregistrés, indicateur vrai ; retrait => faux, historique conservé.
8. Critère 5 (CIN et affiliation d'assurés principaux) : doublon de CIN => 409 `DOUBLON_PATIENT` avec l'identifiant existant et `champsEnDoublon=[CIN]` ; avec `confirmerDoublon=true` => 201 ; deux assurés principaux de même affiliation => 409 avec `[AFFILIATION]` ; pas de fuite des doublons d'un autre cabinet.
9. Critère 6 : `GET /patients/{id}` => `READ_PATIENT` ; `PUT` => `UPDATE_PATIENT`, details sans valeurs ; si l'audit échoue (simulé), l'opération échoue.
10. Critère 7 : SQL brut sur `cin_chiffre` et `numero_affiliation_chiffre` : ne contient pas le clair ; colonnes `*_bidx` renseignées ; lecture via API renvoie le clair.
11. Isolation : cabinet B => 404 sur `GET/PUT /patients/{id de A}` et sur consentements ; listes sans fuite.
12. Verrou optimiste : `PUT` avec ancienne `version` => 409 `VERSION_CONFLICT`.
13. Contrat : OpenAPI patients à jour (dont `champsEnDoublon`, filtre `patientId` de l'audit).
Nouveaux tests (v0.2, amendement) :
14. Critère S2-9 : deux `AYANT_DROIT` de même affiliation => 201 sans 409 ; même CIN => 409 `[CIN]`.
15. Matrice de la règle d'affiliation (test paramétré, une ligne par cas) : nouveau principal / existant principal => 409 ; nouveau ayant droit / existant principal => 201 ; nouveau principal / existant ayant droit seul => 201 ; type nul / existant principal => 409 ; type nul / existant ayant droit seul => 201.
16. `PUT` qui change `typeAssure` : ayant droit -> principal avec affiliation partagée par un principal => 409 ; principal -> ayant droit => 200.
17. `GET /patients?numeroAffiliation=` renvoie principal ET ayants droit d'une même famille.
18. `PatientResumeLectureTest.pourPec` : renvoie l'affiliation par défaut déchiffrée et le type ; vide pour un patient d'un autre cabinet ; `consentementRecueilli` vrai/faux selon le dernier consentement non retiré ; `toString()` sans affiliation ; archive : patient archivé -> vide (à confirmer en revue).
19. Audit lisible : une ligne `READ_PATIENT` renvoie `ressourceLibelle = "Nom Prénom"` du patient ; patient d'un autre cabinet jamais résolu ; `GET /audit-logs?patientId=` ne renvoie que les lignes de ce patient du cabinet.
20. ArchUnit : seul `commun.crypto` contient du code de chiffrement ; `patient` ne dépend d'aucun repository d'un autre module.

## 4. Front : fichiers
- `core/api/patient.models.ts` (types `T | null` pour les champs nullables du contrat).
- `features/patients/` : `patients.store.ts` (signals : résultats, requête, chargement, debounce 300 ms), `patients-liste.component.*` (champ de recherche, tableau paginé, bouton nouveau), `patient-formulaire.component.*` (réactif typé, erreurs par champ via `validation.*` et `errors[]` serveur), `patient-detail.component.*` (bandeau « consentement non recueilli », bouton d'enregistrement du consentement, bouton retrait), `consentement-dialog.component.*` (texte du consentement lu depuis i18n, version affichée), `doublon-dialog.component.*` (« Ouvrir la fiche existante » ou « Créer quand même »).
- (v0.2) Libellé du champ `numeroAffiliation` : « n° d'affiliation par défaut (repris dans les nouvelles PEC) » (clé `patient.affiliationParDefaut`), avec une aide courte ; visible pour tous les types (critère S2-8 le teste pour `AYANT_DROIT`).
- (v0.2) `doublon-dialog` : affiche un message par champ de `champsEnDoublon` (`doublon.cin`, `doublon.affiliation`) ; aucun message d'affiliation pour un ayant droit (le serveur ne le renvoie pas ; le front ne refait pas la règle).
- Routes : `/patients`, `/patients/nouveau`, `/patients/:id`, `/patients/:id/modifier`, gardées par `PATIENT_LIRE`/`PATIENT_ECRIRE`.
- i18n : `patient.*`, `consentement.*`, `doublon.*` (texte du consentement en FR, version brouillon ; AR à fournir après validation juridique).
- Journal d'audit (S1, à compléter ici) : colonne ressource = `audit.ressource.<type>` + `ressourceLibelle`.
Tests front d'abord : store (debounce, vide si 0 résultat), formulaire (champs obligatoires, affichage des erreurs serveur par champ, libellé « par défaut » pour un ayant droit), détail (bandeau selon l'état, disparition après enregistrement), dialogue doublon (deux issues ; un message par champ), composant liste (RTL : classes logiques, pas de `left/right`), parité des clés.

## 5. E2E
Scénario démo : se connecter en secrétaire, créer un patient fictif, enregistrer le consentement, le retrouver en tapant une partie du nom sans accents. (v0.2) Créer ensuite deux ayants droit fictifs de même n° d'affiliation : aucun avertissement d'affiliation. Vérifier côté kiné que l'audit contient CREATE_PATIENT et READ_PATIENT avec le nom du patient lisible.

## 6. Ordre des tâches
1. V2 + `NormalisationRecherche`, `Hmac` à domaines (tests 1 à 3). 2. Entités et repository, `PatientService` (4, 5, 6, 10). 3. Consentement (7), doublons (8, 14 à 17), audit (9, 19), isolation et version (11, 12). 4. `PatientResumeLecture` (18). 5. Contrôleurs + contrat (13, 20). 6. Front en parallèle dès l'étape 2. 7. E2E. 8. `mvn verify`, `npm test`, revue.

## 7. Définition de fini
Critères 1 à 10 de S2 (le critère 10, avertissement de consentement à la création d'une PEC, est livré par S4-13) testés ; aucune donnée patient dans les logs ; clés de chiffrement hors dépôt ; texte de consentement marqué brouillon et inscrit dans le registre G-DATA.

## 8. Risques
- Texte de consentement et forme (écrit/électronique) non validés (H8) : version stockée, remplaçable sans migration.
- Champs H4 susceptibles de changer après l'interview (Q15) : colonnes simples, ajout par nouvelle migration.
- Le type `Consentement` nullable dans l'API est volontaire (patient sans consentement).
- (v0.2) Champ n° d'affiliation : autorité = PEC. Si la sœur confirme qu'il n'y a jamais de n° au niveau du patient (QO-32), la colonne `patient.numero_affiliation_chiffre` devient dépréciée : l'écran la masque et le back cesse de l'alimenter, sans migration destructive (la colonne reste, nulle). Inversement, si le n° est bien par patient, la PEC garde sa copie (figée à la confirmation) et la valeur par défaut reste utile.
- (v0.2) Règle de doublon permissive pour les ayants droit : un vrai doublon d'un ayant droit (même personne créée deux fois) n'est détecté que par le CIN ; un ayant droit sans CIN (enfant) peut être saisi en double : accepté tant que QO-32 n'est pas tranchée ; atténuation possible plus tard : avertir sur (nom, prénom, date de naissance) identiques.
- (v0.2) Composition du n° d'assuré (QO-32 : 12 chiffres contre racine + clé) : le patient garde un champ libre unique ; l'index aveugle est calculé sur la valeur normalisée ; la comparaison patient/PEC par index n'est fiable que si la saisie concatène racine et clé sans séparateur significatif. Ne pas en faire une règle bloquante avant la réponse.
- (v0.2) Dérive de normalisation : changer la fonction de normalisation de l'index aveugle après des données réelles impose un recalcul de tous les index (job de re-indexation) ; la figer ici, avant toute donnée.
- (v0.2) Champs Kine PRO non repris au MVP : photo, étiquettes, fonction, notes internes [O FK 1]. Pas de besoin terrain établi ; à reconsidérer après l'interview (QO-15). Chaque ajout futur est une colonne ou une table additive.
