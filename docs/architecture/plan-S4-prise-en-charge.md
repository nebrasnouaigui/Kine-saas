# Plan S4 : PEC (prise en charge CNAM) : autorisées, faites, restantes, alerte

Version 0.1 (2026-11-15), NOUVEAU. Aligné sur le PRD v0.4 : QO-35 répondue par le CEO (« Confirmée » = validation interne par le kiné, pas un accord CNAM ; à confirmer par la sœur), QO-38 (S4 ne concerne que les patients AVEC une PEC), QO-15 (la valeur d'affiliation qui fait foi est celle de la PEC).
Dépend de : S3 (rendez-vous), S2 (patient, `PatientResumeLecture.pourPec`, chiffrement ADR-021). ADR : 002, 005 (amendement v0.3), 006 (amendement v0.3), 007 (amendement v0.3), 012, 018 (**amendement v0.3 : confirmer sans accord**), 020, 021, **024 (nouveau : compteurs, hors accord, verrou)**. Hypothèses : H1, H2, H3, H13, H14, H19. Contrat : `openapi.yaml` v0.3 (tag pec). Aucune donnée réelle : codes, n° d'assuré et montants sont fictifs.

## 0. Périmètre, décisions et écarts

Critères du PRD couverts : S4-1 à S4-17 (le critère 10 de S2 et le critère 13 de S4 sont le même avertissement de consentement).
Ce que S4 ne fait PAS : facture, déclaration, DEPOSEE et REMBOURSEE (S7a), calcul de montants dus par la CNAM (S6b), encaissement (S6a). Aucune méthode appelée par l'API de S4 ne produit DEPOSEE ou REMBOURSEE (S4-17).

Deux axes de statut (ADR-018 amendé), plus les compteurs calculés (ADR-024) :
| Champ | Valeurs | Posé par |
|---|---|---|
| `statutAccord` | EN_ATTENTE (défaut), ACCORDEE, REDUITE, REFUSEE | `POST /pec/{id}/accord` (REDUITE déduit si autorisées < prescrites) |
| `statutCycle` | BROUILLON (défaut), CONFIRMEE | `POST /pec/{id}/confirmation` et `/reouverture` (S4) |
| | DEPOSEE, REMBOURSEE | JAMAIS par S4 (S7a, via `marquerDeposee` et `marquerRemboursee`) |
« Confirmée » = validation interne : la confirmation ne change pas le statut d'accord (S4-12).

Écarts avec le PO (à valider, détail section 12) : (1) le cycle reste UNE colonne linéaire (BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE) au lieu de deux colonnes « suivi » et « cycle » ; (2) l'accord et `nb_autorisees` restent modifiables après la confirmation (l'accord arrive en retard) ; (3) la qualité n'est suggérée que pour un assuré principal.

## 1. Migration Flyway
`V4__prise_en_charge.sql` (droits explicites au rôle applicatif ; PAS de DELETE sur `prise_en_charge`) :
- `prise_en_charge` :
  - `id`, `cabinet_id REFERENCES cabinet`, `patient_id NOT NULL`, `responsable_id NOT NULL` (KINE, ADR-020).
  - Code : `bureau_cnam VARCHAR(10) NOT NULL`, `annee SMALLINT NOT NULL CHECK (annee BETWEEN 2000 AND 2100)`, `numero_ordre INT NOT NULL CHECK (numero_ordre > 0)`, `UNIQUE (cabinet_id, bureau_cnam, annee, numero_ordre)` (S4-11).
  - Assuré : `qualite VARCHAR(10) CHECK (qualite IN ('ASSURE','CONJOINT','AUTRE'))` NULL (listes à confirmer, QO-33), `affiliation_racine_chiffree TEXT`, `affiliation_cle_chiffree TEXT`, `affiliation_bidx CHAR(64)` (calculé sur `racine + cle` seulement si les deux existent ; `CHECK (affiliation_bidx IS NULL OR (affiliation_racine_chiffree IS NOT NULL AND affiliation_cle_chiffree IS NOT NULL))`), `nom_assure_chiffre TEXT` (si différent du patient).
  - Séances : `nb_prescrites INT NOT NULL CHECK (nb_prescrites BETWEEN 0 AND 200)`, `nb_autorisees INT NOT NULL DEFAULT 0 CHECK (nb_autorisees BETWEEN 0 AND 200)` (0 = accord en attente ou refusé).
  - Statuts : `statut_accord VARCHAR(10) NOT NULL DEFAULT 'EN_ATTENTE' CHECK (IN ('EN_ATTENTE','ACCORDEE','REDUITE','REFUSEE'))`, `statut_cycle VARCHAR(10) NOT NULL DEFAULT 'BROUILLON' CHECK (IN ('BROUILLON','CONFIRMEE','DEPOSEE','REMBOURSEE'))`.
  - `tarif_cnam_millimes BIGINT CHECK (tarif_cnam_millimes > 0)` NULL, `frequence_par_semaine SMALLINT CHECK (BETWEEN 1 AND 7)`, `reference_ordonnance VARCHAR(60)`, `confirmee_le TIMESTAMPTZ`, `confirmee_par UUID`, `created_at`, `updated_at`, `version`.
  - `UNIQUE (id, cabinet_id)`, `UNIQUE (id, patient_id, cabinet_id)` ; clés étrangères composites `(patient_id, cabinet_id) -> patient`, `(responsable_id, cabinet_id) -> utilisateur`.
- `ALTER TABLE serie_seances ADD COLUMN pec_id UUID` et `ALTER TABLE rendez_vous ADD COLUMN pec_id UUID, ADD COLUMN hors_accord BOOLEAN NOT NULL DEFAULT FALSE` ; clé étrangère composite `(pec_id, patient_id, cabinet_id) -> prise_en_charge(id, patient_id, cabinet_id)` sur les deux (le rendez-vous et la série ne peuvent viser qu'une PEC du MÊME patient et du même cabinet ; ignorée quand `pec_id` est NULL) ; `CHECK (NOT hors_accord OR (statut = 'EFFECTUE' AND pec_id IS NOT NULL))` ; index `rendez_vous (pec_id, statut)`.
- Test de migration : les rendez-vous de S3 existants gardent `pec_id` NULL et `hors_accord` faux.

## 2. Back : fichiers
### 2.1 Module `priseencharge`
- `domain/` : `PriseEnCharge` (`@TenantId`, `@Version`, `@Convert` avec `AffiliationRacinePecConverter`, `AffiliationClePecConverter`, `NomAssurePecConverter` d'ADR-021 ; `toString()` sans donnée), `StatutAccord`, `StatutCycle`, `QualitePec`, `PriseEnChargeRepository` (JPQL ; `findByIdForUpdate` avec `@Lock(PESSIMISTIC_WRITE)` ; recherche par patient ; AUCUNE requête native).
- `service/` :
  - `ReglesPec` (classe PURE, testée sans Spring) : transitions du cycle, `champsManquantsPourConfirmer(pec)`, `modifiable(champ, cycle)`, déduction de REDUITE, constante `SEUIL_ALERTE_RESTANTES = 2`, calcul des compteurs à partir de nombres bruts (ADR-024).
  - `PecService` : créer, modifier, lire, lister, enregistrer l'accord, confirmer, rouvrir, rattacher une série, pré-saisie. Cas d'usage de lecture NON `readOnly` (ils écrivent l'audit).
  - `CompteursPecService` : compteurs par une requête groupée de `RendezVousLecture` (module `rendezvous`) ; première et dernière séance (date locale du cabinet).
  - `PrefillAffiliation` (pure) : découpe la valeur unique du patient en racine et clé (séparateur `/`, `-` ou espace : on coupe au DERNIER séparateur ; sans séparateur tout va dans la racine et la clé reste vide à saisir) ; `SuggestionQualite` (pure) : `ASSURE_PRINCIPAL` -> `ASSURE`, `AYANT_DROIT` -> aucune suggestion (listes différentes, QO-33).
  - `CodePec` (pure) : affichage `bureau/annee/numero sur 4 chiffres` (exemple fictif `99/2026/0001`).
  - Implémentations des ports de `rendezvous` : `ControleAccordPec` (`ControleAccord`) et `ResumesPecAgenda` (`ResumesPec`) ; `ResponsableResolver` : réutilise `PraticienResolver`, public dans `utilisateur.service` depuis S3 (règles d'ADR-020 point 4).
- `api/` : `PecController`, DTO records (`toString()` sans n° d'assuré), mappage explicite. Chaque méthode porte `@PreAuthorize`.
### 2.2 Modifications de `rendezvous`
- Entités : `RendezVous.pecId`, `RendezVous.horsAccord` ; `SerieSeances.pecId`.
- Ports CRÉÉS ICI, définis dans `rendezvous.service` : `ControleAccord { Verdict verifier(UUID pecId, UUID patientId, StatutRendezVous nouveau) }` (verrouille la PEC, 404 si elle n'est pas du cabinet, `PEC_VERROUILLEE` si DEPOSEE ou REMBOURSEE, `OK | SANS_ACCORD | HORS_ACCORD`) et `ResumesPec { Map<UUID, ResumePec> resumes(Collection<UUID> pecIds) }` (`ResumePec` : id, code, statut d'accord en texte, `restantes`, `alerte`) ; service de lecture public `RendezVousLecture` (`compter(Collection<UUID> pecIds)` renvoie pour chaque PEC : EFFECTUE normales, EFFECTUE hors accord, PLANIFIE, premier et dernier `debut` EFFECTUE).
- `RendezVousService.changerStatut(..., confirmerHorsAccord)` : si le rendez-vous a une PEC et le nouveau statut est EFFECTUE, appelle `ControleAccord` ; `HORS_ACCORD` sans confirmation => 409 `HORS_ACCORD_CONFIRMATION_REQUISE` (rien n'est écrit) ; avec confirmation => `hors_accord = true` ; quitter EFFECTUE remet `hors_accord` à faux. Nouveau : `PUT /rendez-vous/{id}/pec` (rattacher ou détacher, même contrôle) ; `SerieRequest.pecId` (tous les rendez-vous créés portent la PEC) ; la liste des rendez-vous renvoie `pec` (résumé, une requête groupée par page) et `horsAccord`.
- Aucune dépendance de `rendezvous` vers `priseencharge` ; `priseencharge` dépend de `rendezvous` (règles ArchUnit).
### 2.3 Audit et permissions
- Audit : `CREATE_PEC`, `READ_PEC` (détail et pré-saisie, `patient_id` renseigné), `LIST_PEC`, `UPDATE_PEC` (`details.operation` = CHAMPS, ACCORD, CONFIRMATION, REOUVERTURE, RATTACHEMENT ; statuts et nombres de séances seulement, JAMAIS n° d'assuré, racine, clé ni nom de l'assuré) ; changement de statut hors accord : `UPDATE_RDV` avec `details.horsAccord = true`.
- Permissions (ADR-005 amendement) : lecture `PRISE_EN_CHARGE_LIRE` (KINE, SECRETAIRE) ; création, modification, accord, confirmation, réouverture `PRISE_EN_CHARGE_ECRIRE` (KINE aujourd'hui) ; rattachement d'un rendez-vous `AGENDA_ECRIRE` + `PRISE_EN_CHARGE_LIRE`.
### 2.4 Règles métier (résumé testable)
1. Création : patient du cabinet (404 sinon) ; `nbPrescrites` 0 à 200 ; responsable résolu (ADR-020) ; accord EN_ATTENTE, cycle BROUILLON ; code unique par cabinet.
2. Accord : `decision` ACCORDEE avec `nbAutorisees >= 1` => REDUITE si `< nbPrescrites`, sinon ACCORDEE ; REFUSEE => 0 autorisée ; EN_ATTENTE => 0 ; `nbPrescrites` jamais écrasé ; autorisé en BROUILLON et CONFIRMEE, refusé en DEPOSEE et REMBOURSEE (`PEC_VERROUILLEE`). Un accord REFUSEE sur une PEC déjà CONFIRMEE est permis : elle reste CONFIRMEE (pastille « refusée » à l'écran), et ne pourra être reconfirmée qu'après réouverture.
3. Confirmation (ADR-018 amendé) : exige code complet (toujours vrai), racine ET clé d'affiliation, `nbPrescrites > 0`, `tarifCnamMillimes > 0` ; sinon 409 `PEC_INCOMPLETE` avec `champsManquants` ; refusée si accord REFUSEE (409 `PEC_REFUSEE`) ; ne change pas le statut d'accord ; `confirmee_le`, `confirmee_par` posés.
4. Figés après CONFIRMEE : bureau, année, numéro d'ordre, racine, clé, nom de l'assuré, qualité, tarif, `nbPrescrites` (409 `PEC_FIGEE` avec la liste des champs refusés) ; libres : `frequenceParSemaine`, `referenceOrdonnance`, accord, `nbAutorisees`. Réouverture : seulement depuis CONFIRMEE (409 `TRANSITION_INTERDITE` sinon), audit, retour à BROUILLON. DEPOSEE et REMBOURSEE : rien n'est modifiable (`PEC_VERROUILLEE`).
5. Rattachement : même patient, même cabinet, cycle BROUILLON ou CONFIRMEE ; rattacher un rendez-vous déjà EFFECTUE réévalue le verdict avec la même confirmation ; détacher remet `hors_accord` à faux.
6. Pré-saisie (`GET /pec/pre-saisie?patientId=`) : renvoie le patient (avec `consentementRecueilli`), affiliation par défaut découpée, qualité suggérée, responsable par défaut ; AUCUNE écriture sur le patient (S4-10) ; auditée `READ_PEC`.

## 3. Contrat d'API (détail dans `openapi.yaml` v0.3)
| Méthode et chemin | Rôle | Permission |
|---|---|---|
| `GET /pec/pre-saisie?patientId=` | valeurs proposées à la création | PRISE_EN_CHARGE_LIRE |
| `POST /pec` | créer (201) | PRISE_EN_CHARGE_ECRIRE |
| `GET /pec?patientId=&statutCycle=&page&size` | liste paginée de résumés (sans n° d'assuré) | PRISE_EN_CHARGE_LIRE |
| `GET /pec/{id}` | détail avec compteurs | PRISE_EN_CHARGE_LIRE |
| `PUT /pec/{id}` | modifier (verrou `version`) | PRISE_EN_CHARGE_ECRIRE |
| `POST /pec/{id}/accord` | enregistrer l'accord | PRISE_EN_CHARGE_ECRIRE |
| `POST /pec/{id}/confirmation` | confirmer (validation interne) | PRISE_EN_CHARGE_ECRIRE |
| `POST /pec/{id}/reouverture` | rouvrir | PRISE_EN_CHARGE_ECRIRE |
| `POST /pec/{id}/rattachements` | rattacher tous les rendez-vous d'une série (`serieId`) | PRISE_EN_CHARGE_ECRIRE + AGENDA_ECRIRE |
| `PUT /rendez-vous/{id}/pec` | rattacher ou détacher un rendez-vous (`pecId` nul = détacher) | AGENDA_ECRIRE |
Changements de contrat dans le tag agenda (additifs) : `SerieRequest.pecId`, `RendezVous.pec` et `horsAccord`, `ChangerStatut.confirmerHorsAccord`, code d'erreur 409 `HORS_ACCORD_CONFIRMATION_REQUISE`. Nouveaux codes : `CODE_PEC_DEJA_UTILISE`, `PEC_INCOMPLETE`, `PEC_REFUSEE`, `PEC_FIGEE`, `PEC_VERROUILLEE`, `TRANSITION_INTERDITE`, `HORS_ACCORD_CONFIRMATION_REQUISE` ; les problèmes `PEC_INCOMPLETE` et `PEC_FIGEE` portent l'extension `champsManquants` (schéma `ProblemePec`, via `ConflitAvecDetails`). Aucun point d'entrée n'accepte `statutCycle` en écriture.

## 4. Tests à écrire en premier
Unitaires (sans Spring) :
1. `ReglesPecTest` : table COMPLÈTE des transitions du cycle (un cas par paire de statuts, autorisées et interdites) ; confirmation sans accord (accord inchangé) ; confirmation incomplète avec la liste des champs manquants (racine seule ; clé seule ; prescrites 0 ; tarif absent ou 0) ; confirmation refusée si REFUSEE ; accord enregistrable en CONFIRMEE (y compris REFUSEE, la PEC reste CONFIRMEE) ; accord et réouverture refusés en DEPOSEE ; champs figés après CONFIRMEE et libres après réouverture ; REDUITE déduit (10 prescrites, 8 autorisées) ; ACCORDEE si autorisées >= prescrites.
2. `CompteursPecTest` (ADR-024) : accord en attente (`restantes` nul) ; 8 autorisées et 3 faites => restantes 5 ; 4 planifiées => à planifier 1 ; 0 restante ; dépassement (accord réduit sous les faites) ; hors accord exclus des faites ; seuil d'alerte : 2 oui, 3 non, accord en attente non.
3. `PrefillAffiliationTest` (`99000001`, `99000001/12`, `99000001-12`, `99000001 12`, vide, nul) ; `SuggestionQualiteTest` ; `CodePecTest` (`99/2026/0001`).
Intégration (Testcontainers, deux cabinets, patients et PEC fictifs, clés de test) :
4. S4-1 : création (code `99/2026/0001`, 10 prescrites, tarif 11 500, accord EN_ATTENTE implicite) => 201, `statutCycle = BROUILLON`, `nbAutorisees = 0`, faites 0, `restantes` nul, ligne `CREATE_PEC` avec `patient_id`.
5. S4-2 : accord ACCORDEE avec 8 => `statutAccord = REDUITE`, autorisées 8, restantes 8, `nbPrescrites` toujours 10 ; `UPDATE_PEC` (operation ACCORD) avec les nombres.
6. S4-3 et S4-4 : 8 autorisées, 3 rendez-vous EFFECTUE et 4 PLANIFIE rattachés => faites 3, planifiées 4, restantes 5, à planifier 1.
7. S4-5 : restantes 2 => `alerte = true` ; restantes 3 => faux ; accord en attente => faux.
8. S4-6 : restantes 0, passer un rendez-vous à EFFECTUE sans confirmation => 409 `HORS_ACCORD_CONFIRMATION_REQUISE`, statut inchangé en SQL, aucune ligne d'audit de changement ; avec `confirmerHorsAccord = true` => 200, `horsAccord = true`, `faites` inchangé, `horsAccord` compté à part, `UPDATE_RDV` avec `details.horsAccord = true`.
9. S4-7 : accord EN_ATTENTE : EFFECTUE accepté sans confirmation, compté dans faites ; la réponse du rendez-vous porte `pec.statutAccord = EN_ATTENTE` (l'écran affiche « sans accord ») ; l'accord enregistré ensuite fait disparaître le signal.
10. S4-8 : EFFECTUE puis ABSENT => compteurs recalculés, `hors_accord` remis à faux, modification auditée.
11. S4-9 : deux PEC du même patient, affiliations différentes ; chacune ses compteurs et son n° ; rattacher un rendez-vous à l'une ne change pas l'autre.
12. S4-10 : patient avec affiliation par défaut `99000001/12` et type `AYANT_DROIT` : pré-saisie renvoie racine `99000001`, clé `12`, aucune qualité suggérée ; patient principal : qualité `ASSURE` ; création d'une PEC avec valeurs modifiées => stockage chiffré sur la PEC (SQL brut : `v2:`, jamais le clair), `affiliation_bidx` renseigné, patient INCHANGÉ (version et colonnes identiques en SQL) ; patient hors CNAM : champs vides.
13. S4-11 : même bureau, année et numéro dans le même cabinet => 409 `CODE_PEC_DEJA_UTILISE` ; même code dans le cabinet B => 201 ; deux créations simultanées du même code : une seule réussit.
14. S4-12 : BROUILLON complète => CONFIRMEE, accord inchangé (EN_ATTENTE reste EN_ATTENTE), cycle seulement CONFIRMEE (jamais DEPOSEE) ; incomplète => 409 `PEC_INCOMPLETE` avec `champsManquants` ; accord REFUSEE => 409 `PEC_REFUSEE` ; après confirmation : modifier le tarif ou `nbPrescrites` => 409 `PEC_FIGEE` ; enregistrer un accord (8 autorisées) => 200 ; `reouverture` => BROUILLON, tarif modifiable ; confirmer deux fois => 409 `TRANSITION_INTERDITE` ; confirmation et réouverture auditées.
15. S4-13 : patient sans consentement : `GET /pec/pre-saisie` et `GET /pec/{id}` portent `patient.consentementRecueilli = false` ; la création n'est pas bloquée (201).
16. S4-14 : un seul KINE actif : création sans `responsableId` => responsable = ce KINE ; deux KINE : le KINE connecté par défaut ; `responsableId` invalide ou d'un autre cabinet => 400 `PRATICIEN_INVALIDE` ; la règle « secrétaire sans responsable => `REQUIRED` » est testée sur `PraticienResolver` (la secrétaire n'a pas `PRISE_EN_CHARGE_ECRIRE` dans la matrice H11 actuelle).
17. S4-15 : lecture, liste, modification et accord audités avec `patient_id` ; aucun `details` ne contient n° d'assuré, racine, clé ni nom de l'assuré (assertion de recherche du clair dans le JSON) ; colonnes `affiliation_racine_chiffree`, `affiliation_cle_chiffree`, `nom_assure_chiffre` en `v2:` ; `LogsSansPiiTest` étendu ; `toString()` des entités et DTO sans donnée.
18. S4-16 : patient hors CNAM : `GET /pec?patientId=` => 200 et page vide ; ses rendez-vous renvoient `pec = null` et `horsAccord = false` ; aucune erreur ; `POST /pec` reste possible.
19. S4-17 : `PUT /pec/{id}` avec `statutCycle: DEPOSEE` (propriété inconnue) ne change pas le cycle ; aucune route ne l'écrit (test d'architecture : aucune méthode de `PecService` n'appelle `StatutCycle.DEPOSEE` ou `REMBOURSEE`) ; une PEC DEPOSEE posée en SQL refuse accord, modification, rattachement (409 `PEC_VERROUILLEE`).
20. Rattachement : rendez-vous d'un autre patient => 400 (`pecId` `INVALID`) et clé composite en SQL ; PEC d'un autre cabinet => 404 ; série créée avec `pecId` => tous ses rendez-vous rattachés ; `POST /pec/{id}/rattachements {serieId}` rattache les rendez-vous non rattachés ; rattacher un rendez-vous déjà EFFECTUE sur une PEC épuisée demande la confirmation.
21. Concurrence (ADR-024) : deux threads passent deux rendez-vous à EFFECTUE avec `restantes = 1` : un succès normal et une demande de confirmation ; jamais deux séances « normales ».
22. Liste de l'agenda : une page de rendez-vous avec 3 PEC distinctes exécute un nombre de requêtes constant (pas de N+1).
23. Isolation entre cabinets (matrice, dans les deux sens, 404 identique à un identifiant inexistant) : `GET`, `PUT`, `accord`, `confirmation`, `reouverture`, `rattachements` sur une PEC de A depuis B => 404 et aucune écriture (SQL) ; `GET /pec?patientId=<patient de A>` depuis B => page vide ; `PUT /rendez-vous/{id}/pec` avec une PEC de A => 404 ; série de B avec `pecId` de A => 404 ; `GET /pec/pre-saisie?patientId=<patient de A>` depuis B => 404 ; même code de PEC dans les deux cabinets : aucun conflit ; clé composite : `rendez_vous` de B visant une PEC de A refusé en SQL ; journal de B sans ligne ni libellé de A.
24. Permissions : secrétaire `GET /pec` => 200, `POST /pec`, accord, confirmation => 403 ; non authentifié 401 ; test paramétré par la matrice.
25. Contrat : `ContratOpenApiTest` étendu au préfixe `/pec` et aux schémas `Pec`, `PecResume`, `PecEcriture`, `AccordRequest`, `Compteurs`, `PecPreSaisie`.
26. ArchUnit : `rendezvous` ne dépend pas de `priseencharge` ; `priseencharge` ne touche ni repository ni entité de `rendezvous` et de `patient` ; `StatutCycle.DEPOSEE` et `REMBOURSEE` ne sont référencés que par la migration, l'enum et (plus tard) S7a.

## 5. Données de démonstration S4 (profil `demo`, fictives)
Chargées par `PecDemo` (module `priseencharge`, `@Profile("demo")`, tenant explicite, idempotent) APRÈS `AgendaDemo`, par `PecService` (chiffrement et index réels) et par `ControleAccord` pour les séances hors accord (confirmation passée par le chargeur). Bureau fictif `99`, année 2026, tarif CNAM 11 500, n° d'assuré fictifs `9900xxxx` + clé `1x`. Les compteurs attendus sont exacts car `AgendaDemo` fixe `k` séances passées par série.

| PEC | Patient, série | Code | Prescrites | Accord | Cycle | Attendu (faites / planifiées / restantes / à planifier) | Montre |
|---|---|---|---|---|---|---|---|
| E1 | P01, SA1 | 99/2026/0001 | 10 | REDUITE (8) | BROUILLON | 3 / 4 / 5 / 1 | S4-2, S4-3, S4-4 ; à confirmer en démo (S4-12) |
| E2 | P04, SA2 | 99/2026/0002 | 10 | ACCORDEE (10) | CONFIRMEE | 8 / 2 / 2 / 0, ALERTE | S4-5 |
| E3 | P05, SA3 | 99/2026/0003 | 6 | ACCORDEE (6) | BROUILLON | 6 / 1 / 0 / 0, 1 hors accord | S4-6 (confirmation « hors accord ») |
| E4 | P06, SA5 | 99/2026/0004 | 8 | EN_ATTENTE | BROUILLON | 2 / 4 / inconnu / inconnu | S4-7 (« sans accord ») |
| E5 | P07, SA6 | 99/2026/0005 | 6 | ACCORDEE (6) | CONFIRMEE | 2 / 4 / 4 / 0 | S4-9 (première PEC) |
| E6 | P07, aucune | 99/2026/0006 | 10 | EN_ATTENTE | BROUILLON | 0 / 0 / inconnu / inconnu | S4-9 : n° d'assuré DIFFÉRENT de E5 |
| E7 | P17, SA9 | 99/2026/0007 | 8 | REFUSEE | BROUILLON | 0 / 2 / 0 / 0, 1 hors accord | accord refusé |
| E8 | P18, SA8 | 99/2026/0008 | 8 | ACCORDEE (8) | CONFIRMEE | 3 / 3 / 5 / 2 | base du cas d'impayé partiel de S6a |
Patients SANS PEC (S4-16) : P08, P09, P10, P11, P13, P15, P16, P20 (hors CNAM) ; P02 (ayant droit de P01 : montre la pré-saisie de l'affiliation par défaut), P03 (sans consentement : avertissement S4-13), P12 (principal complet, prêt à créer), P14 (consentement retiré), P19 (archivé).
Journal : quelques lignes `READ_PEC` et `CREATE_PEC` de démonstration avec `patient_id`. Tests : `DonneesDemoPecTest` : 8 PEC, compteurs attendus ci-dessus lus par l'API, n° d'assuré chiffrés en SQL, E5 et E6 de n° différents, aucune PEC pour les patients hors CNAM, rechargement sans doublon, cabinet B sans PEC visible, E1 confirmable par un appel de démonstration (champs complets).
Script de démo : créer une PEC pour P12, enregistrer un accord réduit, marquer des séances faites, voir l'alerte puis la confirmation de dépassement, confirmer la PEC et constater que l'accord n'a pas changé.

## 6. Front : fichiers
- `core/api/pec.models.ts` (types alignés sur le contrat : `Pec`, `PecResume`, `Compteurs`, `StatutAccord`, `StatutCycle`, `PecPreSaisie`), `core/api/models.ts` : `AUDIT_ACTIONS` et `TYPES_RESSOURCE` complétés (le client tolère l'inconnu).
- `features/prise-en-charge/` :
  - `pec.store.ts` (signals : PEC du patient, détail, compteurs, erreurs) ;
  - `pec-liste.component.*` : onglet « Prises en charge » de la fiche patient ; pour un patient SANS PEC (hors CNAM) : aucune alerte, aucun compteur, seul le bouton « Créer une PEC » (S4-16) ;
  - `pec-formulaire.component.*` : champs du code (bureau, année, n° d'ordre), qualité, n° d'affiliation (racine et clé, préremplis depuis la fiche, modifiables), nom de l'assuré si différent, séances prescrites, tarif (saisi en DT, envoyé en millimes), fréquence, référence d'ordonnance, responsable (sélecteur SEULEMENT si plusieurs praticiens) ; bandeau non bloquant « consentement non recueilli » avec lien vers la fiche (S4-13) ; messages par champ, dont `CODE_PEC_DEJA_UTILISE` affiché sur les trois champs du code ;
  - `pec-detail.component.*` : badge principal = cycle (« Brouillon », « Confirmée (validation interne) », plus tard « Déposée », « Remboursée »), pastille secondaire = accord ; panneau de compteurs (prescrites, autorisées, faites, hors accord, planifiées, restantes, à planifier) ; alerte « N séances restantes » ; actions « Enregistrer l'accord », « Confirmer » (liste des champs manquants quand `PEC_INCOMPLETE`), « Rouvrir », « Rattacher une série » ; mention « sans accord » sur les séances faites tant que l'accord est en attente ;
  - `accord-dialog.component.*` (décision, nombre autorisé ; affiche « réduit » quand autorisées < prescrites) ;
  - `hors-accord-dialog.component.*` : ouvert quand `PUT statut` répond 409 `HORS_ACCORD_CONFIRMATION_REQUISE`, rejoue la requête avec `confirmerHorsAccord = true` ;
  - `pec-pastille.component.*` pour l'agenda (code court, restantes, couleur d'alerte), absent quand `pec` est nul.
- Agenda (S3) : les blocs de rendez-vous affichent la pastille ; l'action « marquer effectué » gère le dialogue de dépassement ; le dialogue de série gagne une liste « PEC » (PEC du patient, facultative).
- Routes `/patients/:id/pec/nouveau`, `/pec/:id`, gardées par `PRISE_EN_CHARGE_LIRE` / `PRISE_EN_CHARGE_ECRIRE` ; la secrétaire voit les PEC sans boutons d'écriture.
- i18n : `pec.*`, `accord.*`, `cycle.*`, `error.CODE_PEC_DEJA_UTILISE`, `error.PEC_INCOMPLETE`, `error.PEC_FIGEE`, `error.PEC_VERROUILLEE`, `error.HORS_ACCORD_CONFIRMATION_REQUISE`, `error.TRANSITION_INTERDITE`.
- Mock du contrat S4 dans `mock-backend.interceptor.ts` (jeu de la section 5).
Tests front d'abord : formulaire (préremplissage depuis la pré-saisie, valeurs modifiables, bandeau de consentement, responsable masqué avec un seul praticien, erreurs par champ) ; détail (badges et pastille distincts, compteurs, alerte à 2 et pas à 3, rien si accord en attente, actions selon le cycle et la permission) ; dialogue de dépassement (ouvert sur 409, rejoue avec confirmation, annulation sans écriture) ; patient sans PEC (aucun compteur ni alerte) ; pastille d'agenda ; RTL ; parité des clés.

## 7. E2E (testeur)
`PecE2E` : en kiné, créer une PEC pour P12 (pré-saisie, bandeau de consentement pour P03), enregistrer un accord réduit, marquer des séances faites jusqu'à l'alerte puis jusqu'à la confirmation « hors accord », confirmer la PEC et vérifier que l'accord n'a pas changé ; `IsolationPecE2E` : un kiné de B ouvre `/pec/<id de A>` et obtient « introuvable » ; secrétaire : lecture seule.

## 8. Ordre des tâches
0. Prérequis : S2 et S3 livrées ; `PraticienResolver` dans `utilisateur.service`.
1. `ReglesPec`, `CompteursPec`, `PrefillAffiliation`, `SuggestionQualite`, `CodePec` en TDD (tests 1 à 3).
2. `V4` ; entités et repositories ; `PecService` de base (4, 5, 11, 13, 17) ; convertisseurs ADR-021 pour la PEC.
3. Ports de `rendezvous` et `RendezVousLecture` ; hors accord, rattachements, concurrence (6 à 10, 20 à 22).
4. Confirmation, réouverture, figement (14), pré-saisie et consentement (12, 15), responsable (16), patient sans PEC (18), S4-17 (19).
5. Contrôleurs, contrat, isolation, permissions, ArchUnit (23 à 26).
6. Données de démo (section 5).
7. Front en parallèle dès l'étape 1 sur `openapi.yaml` (mock), puis câblage.
8. E2E ; `mvn verify` ; `npm test` ; revue.

## 9. Définition de fini
Critères S4-1 à S4-17 testés ; S2-10 vérifié par S4-13 ; matrice d'isolation verte ; aucun n° d'assuré, racine, clé ni nom d'assuré dans les logs ni dans `audit_log.details` ; compteurs identiques en démo quel que soit le jour ; l'ADR-018 amendé est la référence pour les transitions.

## 10. Décisions à confirmer (valeur par défaut codée, à valider)
- Condition de confirmation (S4-12) : code complet, n° d'assuré complet (racine ET clé), prescrites > 0, tarif > 0, sans exiger d'accord (proposition du PO ; ajout de l'architecte : une PEC REFUSEE ne se confirme pas). C'est la seule décision qui bloque l'écriture des tests de S4.
- Accord et autorisées modifiables après confirmation (écart avec le PRD).
- Qualité : liste ASSURE, CONJOINT, AUTRE (QO-33) ; suggestion seulement pour un assuré principal.
- Seuil d'alerte : 2 (S4-5), constante unique.

## 11. Risques
- QO-32 (composition du n° d'assuré) : le découpage de la pré-saisie est une heuristique ; la confirmation exige les DEUX parties ; aucune règle de format avant la réponse.
- Séance déjà faite avant l'accord puis accord réduit en dessous (`depassement > 0`) : affiché, jamais corrigé automatiquement ; S6b devra décider du traitement.
- Pas de suppression d'une PEC saisie par erreur (aucun DELETE) : elle reste en BROUILLON ; un statut ABANDONNEE pourra être ajouté (migration additive) si la sœur le demande.
- QO-34 (PEC contre prestation) : le compteur suit la PEC (H19) ; si une PEC porte plusieurs prestations, on ajoute un lien, pas un second compteur.
- Verrou de la PEC : sérialise les saisies d'une même PEC (négligeable à l'échelle d'un cabinet) ; ordre de verrouillage fixe, testé.
- La matrice H11 donne la lecture seule des PEC à la secrétaire : la sœur travaille seule (QO-17), sans effet immédiat.

## 12. Points où ce plan s'écarte du PO
1. Colonnes de statut : une colonne linéaire `statut_cycle` ; l'API et l'écran gardent le vocabulaire « suivi interne » (Brouillon, Confirmée) et « cycle CNAM » (Déposée, Remboursée). S7a-4 se lit « la PEC reste confirmée » (implicite).
2. S4-12 : après la confirmation, l'accord et `nb_autorisees` restent modifiables ; la réouverture n'est exigée que pour code, assuré, tarif, prescrites.
3. S4-10 : la qualité n'est pré-remplie que pour un assuré principal (`ASSURE`).
4. Une PEC REFUSEE ne se confirme pas (ajout).
5. Le critère « pastille dans l'agenda » est livré avec S4 (port `ResumesPec`).
