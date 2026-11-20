# Plan S2 : fiche patient et consentement

Version 0.4 (2026-11-20) : alignée sur le back S2 réellement livré (393 tests verts) ; les passages ajoutés ou corrigés sont marqués (v0.4). Base : v0.3 (2026-11-15), alignée sur le PRD v0.4 et `stories.md` v0.4 (réponses de terrain du CEO, à confirmer par la sœur kiné). Remplace la v0.2 ; les passages nouveaux ou modifiés de la v0.3 sont marqués (v0.3).
Dépend de : S1 (livrée) et de la dette « avant S2 » (`overview.md` section 11 : B1 règles ArchUnit, B2 AAD, B3 clés de démo). ADR : 002, 005, 006 (amendement v0.3), 007 (amendement v0.3), 008, 015, 020, **021 (nouveau)**. Hypothèses : H4, H8, H11, H13. Contrat : `openapi.yaml` v0.5 (tag patients). Aucune donnée réelle : tous les exemples et le jeu de démo sont fictifs.

## 0. Ce qui change depuis la v0.2

| # | Changement | Pourquoi |
|---|---|---|
| 1 | Affiliation et qualité FACULTATIVES (colonnes nullables, aucun avertissement CNAM si vides) | QO-38 : des patients ne sont pas inscrits à la CNAM ; S2-11 |
| 2 | `cin` devient `type_piece` (CIN ou PASSEPORT) + `numero_piece` chiffré + index aveugle `piece_bidx` ; les deux sont facultatifs ensemble | QO-15 ; S2-7, S2-12 |
| 3 | Médecin prescripteur ET pathologie, facultatifs ; aucun n'est obligatoire | QO-15 ; S2-13 |
| 4 | Adresse (facultative) ajoutée | tranche S2 du PRD |
| 5 | Complétude : champs obligatoires = nom, prénom, téléphone ; pièce et prescripteur ou pathologie signalés « fiche incomplète » (`champsManquants`) | Hypothèse du PO, **EN ATTENTE DE DÉCISION DU CEO** (S2-14) ; implémentée derrière une politique unique |
| 6 | Chiffrement : AAD par colonne, format `v2`, index aveugle par cabinet et par domaine | ADR-021 |
| 7 | Port `NomsPatients` détaillé, repli « patient indisponible » (S1-8, S1-9, S1-10), suppression de `NomsPatientsParDefaut` | D-3 du CEO ; dette A-3, A-4 |
| 8 | Matrice d'isolation entre cabinets (404) explicite ; jeu de démo de 20 patients | dette A-1, A-2 ; demande du CEO |
| 9 | `Exceptions.Conflit` ne porte pas d'extensions : ajout de `ConflitAvecDetails` (DOUBLON_PATIENT, plus tard CRENEAU_OCCUPE) | constaté dans `ApiExceptionHandler` |
| 10 (v0.4) | Consentement : 409 `CONSENTEMENT_DEJA_ACTIF` au lieu d'un remplacement ; après retrait, le dernier consentement est renvoyé avec `retireLe` ; `version` de la fiche inchangée ; patient archivé en 404 ; `numeroPiece` normalisé par le serveur ; `READ_PATIENT` à chaque lecture | comportement réellement livré par le back S2 ; contrat `openapi.yaml` v0.5 |

## 1. Migration Flyway
`V2__patient_consentement.sql` (propriétaire du schéma ; droits explicites au rôle `${app_role}` dans un bloc `DO` comme V1, revue mineur 6) :
- `ALTER TABLE utilisateur ADD CONSTRAINT ux_utilisateur_id_cabinet UNIQUE (id, cabinet_id)` (clés étrangères composites de S3).
- `patient` :
  - `id UUID PK`, `cabinet_id UUID NOT NULL REFERENCES cabinet(id)`, `nom VARCHAR(100) NOT NULL`, `prenom VARCHAR(100) NOT NULL`, `date_naissance DATE`, `telephone VARCHAR(30) NOT NULL`, `adresse VARCHAR(300)`.
  - Pièce : `type_piece VARCHAR(10) CHECK (type_piece IN ('CIN','PASSEPORT'))`, `numero_piece_chiffre TEXT`, `piece_bidx CHAR(64)`, avec `CHECK ((type_piece IS NULL) = (numero_piece_chiffre IS NULL) AND (numero_piece_chiffre IS NULL) = (piece_bidx IS NULL))` : pas de type sans numéro ni l'inverse.
  - Assurance (facultative) : `numero_affiliation_chiffre TEXT`, `affiliation_bidx CHAR(64)` (`CHECK` : les deux nuls ou les deux renseignés), `type_assure VARCHAR(20) CHECK (type_assure IN ('ASSURE_PRINCIPAL','AYANT_DROIT'))` NULL. Commentaire SQL : « valeur PAR DÉFAUT ; l'autorité est la PEC (S4), H13 ».
  - Clinique légère : `medecin_prescripteur VARCHAR(200)`, `pathologie VARCHAR(500)` (en clair, protégés par le volume chiffré ; décision juridique H8 en attente).
  - `recherche TEXT NOT NULL`, `archive_le TIMESTAMPTZ` (aucun endpoint d'archivage en S2 : la colonne sert au repli du journal et sera utilisée par la story d'effacement), `created_at`, `updated_at`, `version BIGINT NOT NULL DEFAULT 0`, `UNIQUE (id, cabinet_id)`.
  - Index : `(cabinet_id, nom, prenom)`, `(cabinet_id, piece_bidx)`, `(cabinet_id, affiliation_bidx)` (non uniques : le doublon est un avertissement). Pas d'index sur `recherche` (ADR-015). Un `bidx` NULL n'est jamais comparé : deux patients sans affiliation ne sont jamais « en doublon ».
- `consentement` : `id`, `cabinet_id`, `patient_id`, `version_texte VARCHAR(40) NOT NULL`, `recueilli_le TIMESTAMPTZ NOT NULL`, `recueilli_par UUID NOT NULL`, `retire_le`, `retire_par` ; clé étrangère composite `(patient_id, cabinet_id) -> patient(id, cabinet_id)` ; index `(cabinet_id, patient_id, recueilli_le DESC)`.
- Droits du rôle applicatif : `patient` SELECT, INSERT, UPDATE (PAS de DELETE : l'effacement est une story ultérieure) ; `consentement` SELECT, INSERT, `UPDATE (retire_le, retire_par)` seulement, pas de DELETE. Test : un DELETE sur chacune est refusé pour `kine_app`.
- Migration de test `db/migration-test/V9001__crypto_probe.sql` : entité sonde `@TenantId` avec colonne chiffrée, pour le test de première utilisation d'un `@Convert` à constructeur (ADR-021).

## 2. Back : fichiers
### 2.1 `commun` (partagé, ADR-021)
- `crypto/AesGcmCipher` (format `v2`, `chiffrer(clair, contexte)`, `dechiffrer(stocke, contexte)`), `crypto/ChampChiffreConverter` (abstraite) et ses sous-classes `PieceIdentiteConverter` (« patient.numero_piece »), `AffiliationPatientConverter` (« patient.numero_affiliation »), `SecretTotpConverter` (« utilisateur.mfa_secret »), `crypto/Hmac` + `DomaineIndex {CIN, PASSEPORT, AFFILIATION}`, `indexAveugle(UUID cabinetId, DomaineIndex, String)`. `AesGcmConverter` supprimé.
- `erreur/Exceptions.ConflitAvecDetails(code, Map<String,Object> extensions)` + méthode du handler qui écrit les extensions à la racine du problem+json (`patientsExistants`, `champsEnDoublon`) ; mappage de `DataIntegrityViolationException` (SQLSTATE 23505 unicité) en 409 sans fuite du message SQL. Testé via un faux contrôleur.
### 2.2 `patient` (module)
- `domain/` : `Patient` (`@TenantId UUID cabinetId`, `@Convert` sur les deux colonnes chiffrées, `@Version`, `toString()` sans donnée), `Consentement`, `TypePiece`, `TypeAssure`, `PatientRepository` (Specification pour la recherche, requêtes JPQL pour les doublons et pour la projection nom/prénom), `ConsentementRepository` (`findFirstByPatientIdAndRetireLeIsNullOrderByRecueilliLeDesc`), `FicheCompletude` (fonction pure : `champsManquants(patient)` = `PIECE_IDENTITE` si pas de pièce, `PRESCRIPTEUR_OU_PATHOLOGIE` si les deux sont vides ; l'affiliation n'est JAMAIS un champ manquant).
- `service/` :
  - `PolitiquePatient` : UNE classe qui dit quels champs sont obligatoires à l'enregistrement (`NOM`, `PRENOM`, `TELEPHONE`) et lesquels sont signalés. **EN ATTENTE DE DÉCISION DU CEO** : si le CEO rend la pièce et le prescripteur/pathologie obligatoires, on déplace deux entrées de « signalés » vers « obligatoires » (erreurs `REQUIRED` sur `typePiece`, `numeroPiece` et sur `medecinPrescripteur`/`pathologie`) : une heure, quatre tests. Aucune autre classe ne code cette règle.
  - `NormalisationRecherche` (fonction pure, ADR-015), `PatientService` (créer avec détection de doublon, modifier, lire, rechercher ; cas d'usage de lecture NON `readOnly` car ils écrivent l'audit), `ConsentementService` (enregistrer, retirer), `DetecteurDoublon` (fonction pure + requêtes), `ValidationPatient`.
  - **Règles du consentement (v0.4, livrées, contrat v0.5)** :
    - **Enregistrer** (`POST /patients/{id}/consentements`) : s'il existe déjà un consentement courant (`retire_le` nul), réponse **409 `CONSENTEMENT_DEJA_ACTIF`** et rien n'est écrit. Il n'y a AUCUN remplacement silencieux : pour changer de version du texte, il faut d'abord retirer explicitement (`DELETE .../consentements/courant`) puis enregistrer le nouveau. L'historique est conservé (une ligne par consentement, jamais supprimée).
    - **Retirer** : pose `retire_le` et `retire_par` sur le consentement courant ; 404 s'il n'y a rien à retirer.
    - **Lecture (décision 1 de la v0.4)** : `Patient.consentement` renvoie le DERNIER consentement du patient (le plus récent par `recueilli_le`). Après un retrait, c'est donc ce consentement AVEC `retireLe` renseigné (l'écran peut afficher « retiré le ... ») ; il est nul seulement si le patient n'en a jamais eu. `consentementRecueilli` vaut vrai si et seulement s'il existe un consentement courant (non retiré) : faux après un retrait.
    - **Version de la fiche** : l'enregistrement et le retrait d'un consentement ne modifient PAS `patient.version` (le consentement est une ligne distincte, aucun `UPDATE` de `patient`). Un formulaire de modification ouvert pendant ce temps ne provoque donc pas de `VERSION_CONFLICT`.
  - **Lecture de fiche (v0.4)** : `GET /patients/{id}` écrit `READ_PATIENT` à CHAQUE appel, y compris celui du formulaire de modification (aucune lecture « technique » non journalisée). Un patient archivé (`archive_le` non nul) répond 404 `RESSOURCE_INTROUVABLE`, avec un corps identique à celui d'un identifiant inconnu ou d'un autre cabinet.
  - `PatientResumeLecture` (interface publique, voir 2.4) et `PatientNoms` (implémente le port `NomsPatients` d'`audit`, voir 2.5).
- `api/` : `PatientController`, `ConsentementController`, DTO records (`toString()` des records qui portent pièce ou affiliation n'imprime jamais ces valeurs, comme `Moi`), mappage explicite. Permissions : `PATIENT_LIRE`, `PATIENT_ECRIRE`, `CONSENTEMENT_ECRIRE` (KINE et SECRETAIRE, H11) ; chaque méthode porte `@PreAuthorize` (règle ArchUnit B1).
- Audit : `CREATE_PATIENT`, `READ_PATIENT`, `UPDATE_PATIENT` (details = noms de champs modifiés, jamais de valeurs), `SEARCH_PATIENT` (details = nombre de résultats, jamais le terme), `CREATE_CONSENTEMENT`, `UPDATE_CONSENTEMENT` ; chaque ligne porte `patient_id`.
### 2.3 Règle de doublon (v0.3)
- **Pièce** : si `typePiece` et `numeroPiece` sont renseignés, index `HMAC(cabinet, domaine = typePiece, valeur normalisée)` ; tout autre patient NON archivé du cabinet avec le même `piece_bidx` est un doublon (champ `PIECE`). Un CIN et un passeport de même valeur ne sont jamais en doublon (domaines distincts).
- **Affiliation** : comparée seulement si la fiche créée ou modifiée en a une (une fiche sans affiliation, cas hors CNAM, ne déclenche JAMAIS rien : S2-11) ET n'est pas `AYANT_DROIT` ; et seulement aux fiches existantes dont `type_assure` est nul ou `ASSURE_PRINCIPAL`. Un type inconnu (nul) est traité comme assuré principal : un avertissement en trop vaut mieux qu'un doublon raté.
- Réponse : 409 `DOUBLON_PATIENT` avec `patientsExistants` (résumés) et `champsEnDoublon` (`PIECE`, `AFFILIATION`, ou les deux) ; avec `confirmerDoublon=true` : création. Idem en `PUT` si pièce, affiliation OU `typeAssure` change.
- `GET /patients?numeroPiece=&typePiece=` et `?numeroAffiliation=` : recherche exacte (index aveugle), sans la règle de doublon (renvoie toute la famille) ; `typePiece` absent => les deux domaines.
### 2.4 `PatientResumeLecture` (interface publique du module `patient`, aucune entité exposée)
- `Optional<PatientResume> resume(UUID id)`, `Map<UUID, PatientResume> resumes(Collection<UUID>)` : id, nom, prénom, téléphone, date de naissance, `consentementRecueilli`, `champsManquants`. Vide pour un autre cabinet ET pour un patient archivé (à confirmer en revue).
- `Optional<PatientPourPec> pourPec(UUID id)` : `record PatientPourPec(UUID id, String nom, String prenom, TypeAssure typeAssure, String affiliationParDefaut, boolean consentementRecueilli)`. `affiliationParDefaut` est déchiffrée seulement ici, NULL si le patient est hors CNAM ; `toString()` sans affiliation ; l'appelant S4 écrit sa propre ligne d'audit `READ_PEC` avec `patient_id`.
### 2.5 Port `NomsPatients` pour S1 (critères 8, 9 et 10)
- Le module `audit` définit le port (déjà livré : `noms(UUID cabinetId, Collection<UUID> patientIds)`) ; `patient.service.PatientNoms` l'implémente : une requête de PROJECTION (`select p.id, p.nom, p.prenom ...`, aucune colonne chiffrée chargée), filtrée par `@TenantId` ET par un contrôle `cabinetId == TenantContext.courant()` (sinon carte vide : échec fermé). Format `"Nom Prénom"` (identique à `NomsUtilisateurs`). Patient archivé, inexistant ou d'un autre cabinet : absent de la carte.
- `AuditService.consulter` renvoie `ressourceLibelle = null` pour ces lignes ; le FRONT affiche `audit.patient_indisponible` quand `patientId` est renseigné et `ressourceLibelle` est nul (repli S1-9, aucune erreur).
- `NomsPatientsParDefaut` est SUPPRIMÉE dans la même PR (son `@ConditionalOnMissingBean` dépend de l'ordre des configurations et risquerait de créer deux beans). Test : un seul bean `NomsPatients`, de type `PatientNoms`.
- `AuditService.consulter` gagne le filtre `patientId` (`GET /audit-logs?patientId=`) : la lecture reste auditée (`READ_AUDIT`, `details.patientId` = identifiant technique).
- Démo : `AuditAmorcageDemo.ajouter` gagne un paramètre `patientId` (lignes `READ_PATIENT` de démonstration).
### 2.6 Validation
`nom`, `prenom`, `telephone` obligatoires et non vides ; `nom`, `prenom` <= 100, `telephone` <= 30 et format souple (chiffres, espaces, `+`, `-`, `.`, parenthèses, 6 à 30 caractères : `INVALID_FORMAT`) ; date de naissance non future (`DATE_FUTURE`) ; `numeroPiece` : **(v0.4) le serveur normalise PUIS valide et reste l'autorité** : 5 à 20 caractères alphanumériques APRÈS normalisation (volontairement souple : CIN à 8 chiffres et passeports alphanumériques, formats stricts reportés) ; un numéro saisi avec espaces ou tirets est accepté s'il est valide après normalisation, et ni le contrat (pas de `minLength`/`maxLength` sur la saisie brute) ni le front ne rejettent la saisie brute sur ces bornes ; `typePiece` sans `numeroPiece` (ou l'inverse) : 400 `REQUIRED` sur le champ manquant ; `numeroAffiliation` <= 30 ; `pathologie` <= 500 ; `medecinPrescripteur` <= 200. Codes de champ déjà livrés : `REQUIRED`, `INVALID_LENGTH`, `INVALID_FORMAT`, `OUT_OF_RANGE`, `INVALID`, `DATE_FUTURE`.

## 3. Contrat d'API (détail dans `openapi.yaml` v0.5)
`GET /patients`, `POST /patients`, `GET /patients/{id}`, `PUT /patients/{id}`, `POST /patients/{id}/consentements`, `DELETE /patients/{id}/consentements/courant`, plus `GET /audit-logs?patientId=`. Écarts avec le contrat v0.2 (v0.3) : `PatientEcriture` remplace `cin` par `typePiece` + `numeroPiece`, ajoute `adresse`, rend `telephone` obligatoire ; `PatientResume` et `Patient` gagnent `champsManquants` ; `champsEnDoublon` vaut `PIECE` ou `AFFILIATION` ; paramètres de recherche `numeroPiece` et `typePiece` à la place de `cin`. Précisions de la v0.5 (alignées sur le back livré) : 409 `CONSENTEMENT_DEJA_ACTIF` sur `POST .../consentements` (nouveau code au catalogue `CodeErreur`) ; `Patient.consentement` = dernier consentement avec `retireLe` après un retrait ; 404 pour un patient archivé ; `version` de la fiche inchangée par le consentement ; `numeroPiece` sans bornes de longueur dans le schéma ; `READ_PATIENT` à chaque lecture.

## 4. Tests à écrire en premier
Unitaires (sans Spring) :
1. `NormalisationRechercheTest` : « Ben Salah », « BEN  SALAH », « bén sâlah » => même résultat ; noms arabes avec tashkeel ; téléphone réduit aux chiffres.
2. ADR-021 : `CryptoTest` (AAD, `v2`, rotation, falsification), `HmacTest` (domaines, cabinets, normalisation `"12 34-56/78"`, tabulation, insécable, nul), `ConvertisseursChampsTest` (contextes uniques ; chiffré collé dans une autre colonne refusé).
3. `FicheCompletudeTest` : pièce absente seule ; prescripteur et pathologie absents ; pathologie seule suffit ; aucun champ manquant ; l'affiliation absente n'est jamais manquante.
4. `ValidationPatientTest` : table des champs obligatoires de `PolitiquePatient` (changer la politique casse exactement les tests voulus) ; formats ; type sans numéro ; **(v0.4)** numéro de pièce saisi avec espaces ou tirets (`"12 34-56 78"`) accepté car valide après normalisation, numéro de 4 ou 21 caractères alphanumériques refusé, caractères non alphanumériques seuls refusés.
5. `DetecteurDoublonTest` : matrice paramétrée, une ligne par cas : pièce identique même type ; CIN contre passeport de même valeur (pas de doublon) ; nouveau principal / existant principal => AFFILIATION ; nouveau ayant droit / existant principal => rien ; nouveau principal / existant ayant droit seul => rien ; type nul / existant principal => AFFILIATION ; type nul / existant ayant droit seul => rien ; affiliation absente => rien.
Intégration (Testcontainers, `AbstractApiTest`, deux cabinets, patients fictifs) :
6. S2-1 : la secrétaire crée avec nom, prénom, téléphone => 201, patient dans son cabinet, ligne `CREATE_PATIENT` avec `patient_id` ; la réponse porte `champsManquants = [PIECE_IDENTITE, PRESCRIPTEUR_OU_PATHOLOGIE]`.
7. S2-2 : sans nom, prénom ou téléphone => 400 `VALIDATION_ERROR`, une erreur `REQUIRED` par champ ; nom trop long => `INVALID_LENGTH` ; naissance future => `DATE_FUTURE` ; l'absence de pièce, de prescripteur et de pathologie n'est PAS une erreur (politique par défaut).
8. S2-3 : 3 patients dont « Ben Salah » ; `q=ben sal`, `q=BEN`, `q=bén` => correspondants seulement ; un nom arabe se retrouve ; recherche limitée au cabinet ; `SEARCH_PATIENT` sans le terme dans `details`.
9. S2-4 (**corrigé en v0.4 : 409 puis retrait explicite, JAMAIS de remplacement**) :
   - `consentementRecueilli = false` et `consentement` nul à l'ouverture d'un patient sans consentement ;
   - `POST consentements` => 201, date, version du texte, utilisateur enregistrés, indicateur vrai, ligne `CREATE_CONSENTEMENT` ;
   - un SECOND `POST consentements` alors qu'un consentement courant existe => **409 `CONSENTEMENT_DEJA_ACTIF`**, aucune ligne créée (SQL : toujours 1 ligne), le consentement courant est inchangé ;
   - `DELETE consentements/courant` => 204, ligne `UPDATE_CONSENTEMENT` ; ensuite `GET /patients/{id}` renvoie `consentementRecueilli = false` ET `consentement` = le dernier consentement avec `retireLe` renseigné (pas nul) ; l'historique est conservé (1 ligne en SQL) ;
   - après ce retrait, un nouveau `POST consentements` => 201 (nouvelle version du texte) ; SQL : 2 lignes ; `GET` renvoie le nouveau, `retireLe` nul, indicateur vrai ;
   - `DELETE` sans consentement courant => 404 ;
   - **la `version` de la fiche patient est IDENTIQUE avant et après `POST` puis `DELETE` de consentement** (et un `PUT` fait avec l'ancienne version, juste après un consentement, réussit : pas de `VERSION_CONFLICT`).
10. S2-5 : doublon de pièce => 409 `DOUBLON_PATIENT` avec l'identifiant existant et `champsEnDoublon=[PIECE]` ; `confirmerDoublon=true` => 201 ; deux principaux de même affiliation => 409 `[AFFILIATION]` ; aucun doublon détecté d'un cabinet à l'autre (même pièce dans B => 201 sans `patientsExistants`).
11. S2-6 : `GET /patients/{id}` => `READ_PATIENT` **à chaque appel (v0.4 : deux `GET` successifs, dont celui du formulaire de modification => deux lignes `READ_PATIENT`)** ; `PUT` => `UPDATE_PATIENT` avec les noms de champs ; si l'audit échoue (simulé), l'opération échoue ; lecture ET audit passent en transaction non `readOnly` ; **(v0.4)** `GET /patients/{id}` d'un patient archivé (SQL direct `archive_le`) => 404 `RESSOURCE_INTROUVABLE` au corps identique (mêmes `status`, `code`, `type`, `title`, forme) à celui d'un identifiant inexistant.
12. S2-7 : SQL brut (propriétaire) sur `numero_piece_chiffre` (CIN, puis passeport) et `numero_affiliation_chiffre` : commence par `v2:`, ne contient pas le clair ; `piece_bidx` et `affiliation_bidx` renseignés ; lecture par l'API => clair ; patient sans affiliation : colonnes NULL, lecture sans erreur.
13. S2-8 et S2-9 (API) : deux `AYANT_DROIT` de même affiliation => 201 sans 409 ; même pièce => 409 `[PIECE]` ; `PUT` qui change `typeAssure` (ayant droit -> principal avec affiliation partagée par un principal => 409 ; principal -> ayant droit => 200) ; `GET ?numeroAffiliation=` renvoie principal ET ayants droit.
14. S2-11 : patient hors CNAM créé sans affiliation ni type => 201, `numeroAffiliation` et `typeAssure` nuls dans la réponse, aucune erreur ni 409 ; DEUX patients hors CNAM sans affiliation => jamais de doublon d'affiliation.
15. S2-12 : `typePiece=PASSEPORT` + numéro => 201 ; ni type ni numéro => 201 ; type sans numéro => 400 `numeroPiece` `REQUIRED` ; numéro sans type => 400 `typePiece` `REQUIRED` ; modification de la pièce met à jour `piece_bidx` ; **(v0.4)** numéro `"0000 0001"` ou `"0000-0001"` => 201, stocké et indexé comme `00000001` (même `piece_bidx` qu'un second patient saisi sans séparateur : doublon détecté).
16. S2-13 : prescripteur seul, pathologie seule, les deux : enregistrés et renvoyés ; aucun : `champsManquants` contient `PRESCRIPTEUR_OU_PATHOLOGIE`.
17. S2-14 (politique par défaut) : fiche sans pièce => `PIECE_IDENTITE` listée ; fiche complète => liste vide.
18. Verrou optimiste : `PUT` avec ancienne `version` => 409 `VERSION_CONFLICT`.
19. `PatientResumeLectureTest.pourPec` : affiliation par défaut déchiffrée et type ; NULL pour un patient hors CNAM ; vide pour un autre cabinet et pour un patient archivé ; `consentementRecueilli` selon le dernier consentement non retiré ; `toString()` sans affiliation.
20. **S1-8, S1-9, S1-10 (amendement du journal)** :
    - S1-8 : après `READ_PATIENT`, `GET /audit-logs` par le KINE renvoie `ressourceLibelle = "Nom Prénom"` pour cette ligne.
    - S1-9 : SQL brut sur `audit_log` : aucune colonne ne contient de nom (seulement `patient_id`) ; après modification du nom du patient, le journal affiche le NOM COURANT ; patient archivé (SQL direct `archive_le`) => `ressourceLibelle = null` (HTTP 200, pas d'erreur) ; `patient_id` d'un autre cabinet inséré en SQL dans le journal de A => `ressourceLibelle = null`, aucun nom de B divulgué.
    - S1-10 : la SECRETAIRE appelle `GET /audit-logs` => 403 `ACCES_REFUSE` sans aucun nom dans le corps ; la consultation par le KINE écrit `READ_AUDIT`.
    - `GET /audit-logs?patientId=` ne renvoie que les lignes de ce patient du cabinet ; avec un `patientId` de l'autre cabinet => page vide.
    - Un seul bean `NomsPatients`.
21. Contrat : `ContratOpenApiTest` étendu au préfixe `/patients` et aux schémas `PatientEcriture`, `Patient`, `PatientResume`, `Consentement`, `ProblemeDoublon` (chemins, méthodes, propriétés, `required`, `nullable`) ; **(v0.4)** réponse 409 déclarée sur `POST /patients/{id}/consentements` et code `CONSENTEMENT_DEJA_ACTIF` présent dans `CodeErreur`.
22. `LogsSansPiiTest` étendu : créer un patient fictif (pièce `00000001`, téléphone `00000101`) puis vérifier que les logs capturés ne contiennent ni pièce, ni affiliation, ni téléphone, ni nom.
23. ArchUnit (en plus de B1) : seul `commun.crypto` touche `AesGcmCipher` ; `patient` ne dépend d'aucun repository d'un autre module ; `NomsPatients` n'est implémenté que par `PatientNoms`.
24. Permissions : test paramétré par la matrice (SECRETAIRE écrit et lit ; 401 sans session) ; DELETE SQL sur `patient` et `consentement` refusé au rôle applicatif.

## 5. Tests d'isolation entre cabinets (404)
Classe `PatientIsolationTest` (deux cabinets A et B, un patient fictif dans chacun, connexions de la secrétaire ET du kiné de B) ; la réponse à l'identifiant d'un patient de A doit être IDENTIQUE à celle d'un identifiant inexistant (même statut 404, même `code` `RESSOURCE_INTROUVABLE`, même forme de corps) :
| Appel par le cabinet B sur une ressource de A | Attendu |
|---|---|
| `GET /patients/{idA}` | 404 |
| `PUT /patients/{idA}` | 404, rien modifié (SQL) |
| `POST /patients/{idA}/consentements` | 404, aucune ligne créée |
| `DELETE /patients/{idA}/consentements/courant` | 404, consentement de A intact |
| `GET /patients?q=<nom d'un patient de A>` | page vide |
| `GET /patients?numeroPiece=<pièce de A>` et `?numeroAffiliation=<aff. de A>` | page vide (aucun indice d'existence) |
| `POST /patients` avec la pièce d'un patient de A | 201, jamais de 409 ni de `patientsExistants` |
| `GET /audit-logs?patientId=<idA>` (kiné de B) | page vide |
| `GET /audit-logs` (kiné de B) après une lecture de A | aucune ligne de A, aucun libellé de A |
| `NomsPatients.noms(cabinetB, [idA])` | carte vide |
| `NomsPatients.noms(cabinetA, [idA])` appelé sous l'identité de B | carte vide (échec fermé) |
Dans les deux sens (A vers B). Cas SQL : `consentement` avec `patient_id` de A et `cabinet_id` de B refusé par la clé étrangère composite. Cas sans authentification : 401 partout. (v0.4) Le 404 d'un patient archivé du MÊME cabinet est lui aussi identique au 404 d'un identifiant inconnu (test 11).

## 6. Données de démonstration S2 (profil `demo`, fictives)
Chargées par `PatientDemo` (module `patient`, `@Profile("demo")`, appelé par `DemoDataLoader`, tenant fixé par `TenantContext.executerPour(cabinetId, ...)`, idempotent : rien n'est écrit si le cabinet a déjà des patients). Noms inventés sur le modèle des comptes de démo (nom = qualificatif irréel), pièces `0000xxxx`, passeports `XX000xxx`, affiliations `9900xxxx`, téléphones `00 000 xxx`, aucun lien avec une personne réelle. Écriture par les services (chiffrement et index aveugle réels), sans ligne d'audit automatique (le journal de démo reste maîtrisé par `AuditAmorcageDemo`). Les identifiants P01 à P20 sont réutilisés par les démos de S3, S4 et S6a.

| Id | Nom Prénom (fictifs) | Assurance | Pièce | Prescripteur / pathologie | Consentement | Sert à montrer |
|---|---|---|---|---|---|---|
| P01 | Fictif Amel | principal, aff. 99000001 | CIN 00000001 | oui / lombalgie (exemple) | donné | PEC réduite, série 30 min (S3, S4) |
| P02 | Fictif Karim | ayant droit de P01, aff. 99000001 | CIN 00000002 | oui | donné | S2-9 : pas d'avertissement d'affiliation |
| P03 | Fictif Nour | ayant droit de P01, aff. 99000001 | aucune | pathologie seule | NON recueilli | fiche incomplète (pièce), S4-13 |
| P04 | Imaginaire Sami | principal, aff. 99000004 | CIN 00000004 | oui | donné | PEC avec alerte 2 restantes |
| P05 | Imaginaire Leila | principal, aff. 99000005 | CIN 00000005 | oui | donné | PEC épuisée, séance hors accord |
| P06 | Inventé Walid | principal, aff. 99000006 | PASSEPORT XX000006 | oui | donné | S2-12 passeport ; PEC en attente d'accord |
| P07 | Inventée Hana | principal, aff. 99000007 | CIN 00000007 | oui | donné | deux PEC, une confirmée |
| P08 | Ben Salah Exemple | HORS CNAM | CIN 00000008 | oui | donné | recherche « ben sal » ; série sans PEC ; encaissement intégral |
| P09 | Simulé Mariem | HORS CNAM | CIN 00000009 | pathologie seule | donné | paiement soldé |
| P10 | Simulé Tarek | HORS CNAM | PASSEPORT XX000010 | oui | NON recueilli | bandeau consentement, passeport |
| P11 | Témoin Salma | HORS CNAM | aucune | pathologie seule | donné | fiche incomplète (pièce) |
| P12 | Témoin Bilel | principal, aff. 99000012 | CIN 00000012 | aucun | donné | fiche incomplète (prescripteur ou pathologie) |
| P13 | Modèle Ines | HORS CNAM | aucune | aucun | donné | fiche incomplète (les deux) |
| P14 | Modèle Fares | principal, aff. 99000014 | CIN 00000014 | oui | RETIRÉ | bandeau « consentement non recueilli » après retrait |
| P15 | Bouazza Hédi | HORS CNAM | CIN 00000015 | oui | donné | recherche insensible aux accents |
| P16 | تجريبي سلمى | HORS CNAM | CIN 00000016 | oui | donné | nom arabe, RTL, recherche |
| P17 | Anonyme Moez | principal, aff. 99000017 | CIN 00000017 | oui | donné | PEC refusée |
| P18 | Anonyme Dorra | principal, aff. 99000018 | CIN 00000018 | oui | donné | patiente avec impayé partiel |
| P19 | Fictif Rafik | principal, aff. 99000019 | CIN 00000019 | oui | donné | ARCHIVÉ (`archive_le`) : « patient indisponible » dans le journal |
| P20 | Fictif Sarra | HORS CNAM | CIN 00000020 | oui | donné | date de naissance vide |
Bilan (vérifié par `DonneesDemoPatientsTest` ; le tableau fait foi) : 20 patients ; 12 avec CNAM (P01 à P07, P12, P14, P17, P18, P19) et 8 hors CNAM (P08, P09, P10, P11, P13, P15, P16, P20) ; consentements : 17 donnés, 2 non recueillis (P03, P10), 1 retiré (P14) ; 4 fiches incomplètes (P03, P11, P12, P13) ; 3 patients partageant l'affiliation 99000001 (P01, P02, P03) ; 2 passeports (P06, P10) ; 1 nom arabe (P16) ; 1 patient archivé (P19, absent des recherches).
Cabinet B (démo d'isolation) : B01 « Ben Salah Exemple » avec la MÊME pièce 00000008 que P08 (aucun avertissement entre cabinets), B02, B03 ; le kiné B ne voit jamais P01 à P20 et inversement.
Journal de démo : quelques lignes `READ_PATIENT` et `CREATE_PATIENT` avec `patient_id` (dont P19 archivé) ; `DonneesDemoTest` est adapté (borne de 100 lignes relevée de la valeur nécessaire) ; nouveau `DonneesDemoPatientsTest` : 20 patients du cabinet A, chiffrés en SQL (jamais de clair), rechargement sans doublon, aucun patient visible du cabinet B, clés fictives stables (le chargement après redémarrage relit les valeurs), P19 : libellé `null` dans le journal.
Clés de chiffrement du profil `demo` : fictives et stables (dette B3), jamais utilisables en production (le profil `demo` refuse de démarrer si `kine.env` vaut prod).

## 7. Front : fichiers
- `core/api/patient.models.ts` (types alignés sur le contrat, `T | null` pour les champs nullables ; `ChampManquant`), mise à jour de `AUDIT_ACTIONS` si besoin, `PERMISSIONS` inchangé en S2.
- `features/patients/` : `patients.store.ts` (signals : résultats, requête, chargement, debounce 300 ms), `patients-liste.component.*` (recherche, tableau paginé, pastille « fiche incomplète » avec info-bulle listant les champs, bouton nouveau), `patient-formulaire.component.*` (formulaire réactif typé ; blocs « Identité et contact » (nom, prénom, naissance, téléphone, adresse), « Pièce d'identité » (liste type : aucune, CIN, passeport + numéro), « Médecin prescripteur / pathologie », « Assurance CNAM (facultative) » (n° d'affiliation par défaut, type d'assuré) replié par défaut ; AUCUN message CNAM quand le bloc est vide, S2-11 ; erreurs par champ via `validation.*` et `errors[]` serveur), `patient-detail.component.*` (bandeau « consentement non recueilli », bandeau « fiche incomplète » listant les champs manquants, boutons consentement et retrait), `consentement-dialog.component.*`, `doublon-dialog.component.*` (un message par champ de `champsEnDoublon` : `doublon.piece`, `doublon.affiliation` ; le front ne refait pas la règle).
- Libellé du champ affiliation : « n° d'affiliation par défaut (repris dans les nouvelles PEC) » (clé `patient.affiliationParDefaut`), visible pour tous les types (S2-8).
- Journal d'audit (`features/audit`, amendement S1) : colonne ressource = type + `ressourceLibelle` ; si `patientId` est renseigné et `ressourceLibelle` nul : clé `audit.patient_indisponible` ; filtre facultatif par patient (lien depuis la fiche « qui a consulté ce dossier »).
- Routes `/patients`, `/patients/nouveau`, `/patients/:id`, `/patients/:id/modifier`, gardées par `PATIENT_LIRE` / `PATIENT_ECRIRE` ; entrée de menu `menu.patients` (`MENU` dans `shell.component.ts`).
- Mock (`mock-backend.interceptor.ts`) : étendu au contrat S2 pour développer sans back (20 patients fictifs de la section 6, hors fichier de production, comme le mock S1).
- i18n : `patient.*`, `consentement.*`, `doublon.*`, `audit.patient_indisponible`, `completude.*` ; FR livré, AR en `TODO_AR` toléré tant que le bouton AR est masqué (M-6).
- (v0.4) Écarts de comportement à refléter côté front et mock : le bouton « Enregistrer le consentement » n'est proposé que s'il n'y a pas de consentement courant (sinon le back répond 409 `CONSENTEMENT_DEJA_ACTIF`, traduit par `error.CONSENTEMENT_DEJA_ACTIF`) ; après un retrait, `consentement` est renvoyé avec `retireLe` (afficher « retiré le ... » et le bandeau « consentement non recueilli ») ; enregistrer ou retirer un consentement ne change pas `version` (ne pas recharger la fiche pour la version) ; le champ numéro de pièce n'impose pas les bornes 5 à 20 sur la saisie brute (le serveur tranche) ; ouvrir le formulaire de modification écrit un `READ_PATIENT`.
Tests front d'abord : store (debounce, vide si 0 résultat) ; formulaire (obligatoires nom, prénom, téléphone ; bloc CNAM vide sans erreur ni avertissement ; passeport ; type de pièce sans numéro refusé ; erreurs serveur par champ) ; détail (bandeaux consentement et fiche incomplète, disparition après enregistrement) ; dialogue de doublon (deux issues, un message par champ) ; liste (RTL : propriétés logiques) ; journal (libellé, repli « patient indisponible ») ; parité des clés.

## 8. E2E (testeur)
`PatientsE2E` : se connecter en secrétaire, créer un patient hors CNAM (3 champs) sans aucun avertissement CNAM, voir « fiche incomplète », ajouter un passeport, enregistrer le consentement, le retrouver par une partie du nom sans accents ; créer deux ayants droit de même affiliation sans avertissement. `IsolationPatientsE2E` (A-1) : le kiné de B ouvre `/patients/<idA>` (écran « introuvable », même message qu'un identifiant inexistant), recherche par nom et pièce de A sans résultat. `JournalPatientE2E` (A-2) : critères S1-8, S1-9 (modifier le nom, relire le journal ; P19 archivé affiche « patient indisponible »), S1-10 (la secrétaire n'a pas l'entrée de menu et reçoit 403).

## 9. Ordre des tâches
0. Dette avant S2 (B1 ArchUnit, B2 AAD, B3 clés de démo : `overview.md` section 11).
1. `Hmac` (domaines, cabinet, normalisation) et tests ADR-021 ; test `ConverterJpaTest` (sonde).
2. `ConflitAvecDetails` et mappage d'intégrité ; V2 ; entités, repositories ; `NormalisationRecherche`, `FicheCompletude`, `PolitiquePatient`, `ValidationPatient`, `DetecteurDoublon` (tests 1 à 5).
3. `PatientService` : création, lecture, modification, recherche, audit (6, 7, 8, 11, 12, 14 à 18).
4. Consentement (9), doublons (10, 13), verrou (18), `PatientResumeLecture` (19).
5. Port `NomsPatients`, filtre `patientId`, suppression de `NomsPatientsParDefaut` (20).
6. Contrôleurs, contrat, isolation, permissions, logs (21 à 24, section 5).
7. Données de démo (section 6).
8. Front en parallèle dès l'étape 2 sur `openapi.yaml` (mock), puis câblage.
9. E2E, `mvn verify`, `npm test`, revue.

## 10. Définition de fini
Critères 1 à 9 et 11 à 13 de S2 testés ; critère 14 testé dans sa forme par défaut (indicateur, pas de blocage) ; critère 10 livré par S4-13 ; critères S1-8, S1-9, S1-10 verts ; matrice d'isolation verte dans les deux sens ; aucune donnée de patient dans les logs ; clés hors dépôt (hors clés fictives de démo) ; texte de consentement marqué brouillon (`2026-11-BROUILLON`) et inscrit au registre G-DATA ; `ContratOpenApiTest` étendu.

## 11. Risques et décisions en attente
- **Complétude (S2-14) : EN ATTENTE DE DÉCISION DU CEO.** Défaut codé = hypothèse du PO. Une fois la décision prise : un changement de politique (section 2.2), pas de migration ; si les pièces deviennent obligatoires, les fiches déjà créées sans pièce restent valides jusqu'à leur prochaine modification (à décider).
- Téléphone obligatoire (nouveau par rapport à la v0.2 qui ne rendait obligatoires que nom et prénom) : suit le PO ; un enfant ou une personne sans téléphone devra recevoir celui d'un proche.
- Formats de pièce souples : un CIN mal saisi n'est pas rejeté ; à resserrer après l'interview.
- Texte de consentement et forme (écrit ou électronique) non validés (H8, QO-41) : la version est stockée, le texte est remplaçable sans migration.
- (v0.4) Changer de version du texte de consentement impose deux gestes (retirer, puis enregistrer) : voulu, pour que tout retrait reste une trace explicite et auditée (`UPDATE_CONSENTEMENT`) ; si la sœur trouve cela lourd, une opération « renouveler » atomique (retrait puis création dans une transaction, deux lignes d'audit) pourra s'ajouter SANS changer le comportement de `POST` (hors S2).
- Autorité de l'affiliation = PEC : si la sœur confirme qu'il n'y a jamais de n° au niveau du patient (QO-32), `patient.numero_affiliation_chiffre` devient dépréciée (masquée, plus alimentée, sans migration destructive). La pré-saisie d'une PEC découpe cette valeur unique en racine et clé selon un séparateur, sinon la laisse entière dans la racine (S4).
- Règle de doublon permissive pour les ayants droit : un ayant droit sans pièce (enfant) peut être saisi en double ; atténuation possible plus tard : avertir sur (nom, prénom, date de naissance).
- Pathologie et prescripteur en clair en base (volume chiffré seulement) : à trancher avec l'avis juridique (ADR-007).
- Changer la normalisation de l'index aveugle ou le contexte d'un convertisseur après des données réelles impose un recalcul complet : figés ici (ADR-021).
- Champs Kine PRO non repris : photo, étiquettes, fonction, notes internes.
