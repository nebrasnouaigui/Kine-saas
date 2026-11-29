# Plan S7a : déclaration CNAM (palier minimal, 2 lots)

Version 0.1 (2026-11-27). Branche à créer : `story/s7a-declaration` depuis `story/s-ui-4a` (dernier commit `999e4d4`). Aucune donnée réelle : bureaux « 99 » et « 13 », noms inventés, comptes `@example.test`, montants fictifs.
Sources lues : `CLAUDE.md`, `stories.md` (S7a lots 1 et 2, H7a-1 à H7a-12, S7b, S-UI 3b, 4b), `PRD.md` (ligne S7a), `workflows-metier.md` (trous 1, 7, 8, 17, 18 ; sections 2.2, 2.7, 2.8, 2.9, 5), `questions-ouvertes.md` (QO-59 à QO-68, QO-28 suite, QO-58), `dette-technique.md` (D-21, D-49, D-71 à D-75, D-85), `captures-parcours/LISEZMOI.md` (parcours, D-C1 à D-C12), `docs/recherche/flux-kinepro.md` et `concurrents.md` (structure de l'écran Déclaration : la capture n'est PAS consignée, voir section 15), ADR-002, 005, 016, 018, 019, 023, 024, 025, 028, 029, 030, `plan-S6b`, `plan-S-UI`, `overview.md`, code (`FacturePecService`, `FactureRepository`, `PecLecture`, `GardePecFacturee`, `VerrouEtPlacesPec`, `Permission(s)`, `AuditAction`, `PorteeNumerotation`, `TypeNumero`, `FacturationReelle`, migrations `V4`, `V5`, `V6`, `V7`, `app.routes.ts`, `menu.ts`, `etapes-pec.ts`, `catalogue-deblocage.ts`, `poids-initial.json`), `openapi.yaml` 0.11.0.
ADR : **ADR-031** (modèle, liens, gardes, numérotation, totaux, verrous) et **ADR-032** (les trois hypothèses du CEO : effets sur la PEC, clôture, avoir). Amendements à écrire au premier commit de documentation : ADR-016 (clé de la suite DECLARATION = année), ADR-024 (ordre des verrous v0.5), ADR-005 (permission `DECLARATION_GERER`), ADR-029 (deux ports). Contrat : `openapi.yaml` 0.11.0 vers **0.12.0** (section 7 ; NON modifié par ce plan, premier travail de T1).

## 0. Périmètre et état de départ

Couvert : lot 1 (L1.1 à L1.16) et lot 2 (L2.1 à L2.11). Hors périmètre : fichier (S7b), remboursement et passage à REMBOURSEE (lot 3), rejet et correction après dépôt (QO-36, QO-63), retour arrière, suppression, règles de regroupement automatiques (QO-43), échéance légale (QO-28), colonne « Type » (H7a-12), permissions modulables par cabinet (D-72).

État de départ constaté dans le code : `facture` porte `pec_id`, `essai`, `type`, `statut`, `nb_seances`, `date_premiere_seance`, `date_derniere_seance`, `client_nom`, `pec_code`, `total_*_millimes`, `taux_tva_bp` (V5, V6) ; `facture_seance` existe ; `compteur_numerotation.type` accepte déjà `DECLARATION` (V5) et `TypeNumero.DECLARATION` existe ; `statut_cycle` accepte DEPOSEE (V4) mais rien ne le pose ; `FacturePecService.avoirEnTransaction` refuse déjà DEPOSEE et REMBOURSEE (`PEC_VERROUILLEE`) ; le bureau est sur `prise_en_charge.bureau_cnam` (VARCHAR 10) ; `cabinet.type` (DEMO) N'EXISTE PAS (S-UI-4b non faite) ; `validation_facturation` est en lecture seule pour l'application, aucun cabinet n'en a : toutes les factures actuelles sont `essai = true`.

## 1. Décisions de ce plan

| # | Décision | Statut |
|---|---|---|
| D1 | Tables `declaration` et `declaration_facture`, ajout seul, REVOKE DELETE ; liens retirés conservés (ADR-031 1, 2) | à valider (ADR-031) |
| D2 | Intégrité par la base : index uniques partiels, clés composites cabinet, clé vers `facture(id, cabinet_id, pec_id, type, essai)` + CHECK `essai = FALSE` et `type = 'FACTURE'` (ADR-031 2) | à valider |
| D3 | Totaux = sommes des factures, calculés, jamais stockés ; test qui fige le choix (QO-66, H7a-5) | HYPOTHÈSE H7a-5, à confirmer par le comptable |
| D4 | Code DEC attribué à la confirmation, suite annuelle par cabinet sans trou, mois du cabinet (H7a-6) | HYPOTHÈSE, à confirmer (QO-67) |
| D5 | « Déposée » = DEPOSEE posé sur les PEC (ADR-032) | HYPOTHÈSE RECOMMANDÉE DU CEO (H7a-2), à confirmer |
| D6 | « Terminée » = clôture manuelle, aucun effet sur les PEC (ADR-032) | HYPOTHÈSE RECOMMANDÉE DU CEO (H7a-3), à confirmer |
| D7 | Avoir refusé sur une facture dans une déclaration (409 `FACTURE_DECLAREE`) tant qu'elle n'en est pas retirée (ADR-032) | HYPOTHÈSE RECOMMANDÉE DU CEO (H7a-8), à confirmer |
| D8 | Ordre des verrous : praticien, PEC (triées), rendez-vous, encaissement, déclaration, compteur (ADR-031 9) | à valider |
| D9 | `facturation` connaît la déclaration par UN port (`DeclarationDeFacture`) ; `declaration` dépend de `facturation` et `priseencharge` | à valider |
| D10 | `DECLARATION_GERER`, KINE seulement ; lots d'impression exigent aussi la permission du document ; seuil d'alerte = paramètre du cabinet (`PUT /cabinet/parametres`, `CABINET_PARAMETRER`) | à valider (écart avec L1.14) |
| D11 | Borne 200 factures par déclaration ; impressions en lot à nombre de requêtes constant | à valider (invention du plan) |
| D12 | Migration `V8__declaration_cnam.sql`, additive ; `V1` à `V7` non touchées | non |
| D13 | Front : un seul chunk paresseux `features/declaration`, UNE entrée de route dans `app.routes.ts`, compensée par le regroupement paresseux des routes d'encaissement (section 9.3) | à valider (budget) |
| D14 | Étape « Déclaration » du stepper de la PEC : ajoutée dans `etapes-pec.ts` pour les comptes qui ont `DECLARATION_GERER` seulement, `Etapes` intact (section 12) | à valider |

## 2. Réconciliation « Terminée » (stories.md critère 5 contre questions-ouvertes)

Constat : dans `stories.md` v0.6 le critère 5 de la v0.5 (« toutes les PEC remboursées ») n'est plus un critère des lots : la table de correspondance dit que 5, 6 et 8 SORTENT des lots, et L2.3 (clôture manuelle, PEC inchangées) est la seule règle en vigueur. La contradiction que `workflows-metier.md` (trou 8, point 5.2) signale tient à des documents restés en lecture v0.5 : `PRD.md` (ligne S7a : « suivi dépôt/remboursement »), `flux-kinepro.md` ([H] « Terminée = toutes remboursées ? »), ADR-018 (conséquences), `workflows-metier.md` section 2.9 (diagramme qui « ne choisit pas »).
Résolution proposée (ADR-032) : DEUX notions indépendantes. Déclaration TERMINEE = clôture manuelle par le kiné d'une déclaration DEPOSEE (lots 1 et 2). PEC REMBOURSEE = lot 3, jamais déduit de TERMINEE, jamais posé par S7a. Une seule méthode (`ReglesDeclaration.peutTerminer`) change si la sœur répond autrement (QO-60). À CONFIRMER par le CEO (question 3).

## 3. Modèle de données et migration

### 3.1 Chaîne Flyway
`V1` à `V7`, puis **`V8__declaration_cnam.sql`** (additive : aucune colonne de `facture` ni de `prise_en_charge` n'est modifiée). Contraintes NOMMÉES (leçon D-28). Droits explicites par bloc `DO` comme `V6` et `V7` (`${app_role}`). Montants jamais stockés dans ces tables. S-UI-4b, si elle est livrée après, prend `V9`.

### 3.2 `cabinet` (ALTER)
`seuil_alerte_declaration_jours INT NOT NULL DEFAULT 30` avec `ck_cabinet_seuil_declaration CHECK (BETWEEN 1 AND 365)` ; constante `Cabinet.SEUIL_DECLARATION_DEFAUT_JOURS` comparée à la base par un test (comme le taux de TVA). `UPDATE` sur `cabinet` est déjà accordé (V1).

### 3.3 `facture` (ALTER, une seule contrainte)
`ALTER TABLE facture ADD CONSTRAINT ux_facture_declarable UNIQUE (id, cabinet_id, pec_id, type, essai);` : cible de la clé composite du lien. Aucun droit changé (`essai`, `type`, `pec_id` restent sans UPDATE).

### 3.4 `declaration`
| Colonne | Type | Remarque |
|---|---|---|
| `id` | UUID PK | `pk_declaration` |
| `cabinet_id` | UUID NOT NULL | FK `fk_declaration_cabinet` ; `ux_declaration_id_cabinet UNIQUE (id, cabinet_id)` (cible des clés composites) |
| `bureau_cnam` | VARCHAR(10) NOT NULL | même forme que `prise_en_charge.bureau_cnam` ; `ck_declaration_bureau CHECK (btrim(bureau_cnam) <> '')` |
| `statut` | VARCHAR(10) NOT NULL | `ck_declaration_statut` : BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE ; défaut BROUILLON |
| `code_annee` `code_mois` `code_numero` | SMALLINT, SMALLINT, INT NULL | `ck_declaration_code` : mois 1..12, numéro > 0 ; `ux_declaration_code UNIQUE (cabinet_id, code_annee, code_numero)` (les NULL des brouillons ne collisionnent pas) |
| `creee_le` | TIMESTAMPTZ NOT NULL DEFAULT now() | |
| `cree_par` | UUID NOT NULL | FK composite `(cree_par, cabinet_id)` vers `utilisateur (id, cabinet_id)` |
| `confirmee_le` `deposee_le` `terminee_le` | TIMESTAMPTZ NULL | instants des gestes |
| `date_depot` | DATE NULL | jour saisi par le kiné (jour du cabinet) |
| `version` | BIGINT NOT NULL DEFAULT 0 | convention des autres tables |

Cohérence statut/dates par UN CHECK nommé `ck_declaration_coherence` : BROUILLON = code, confirmee_le, date_depot, deposee_le, terminee_le tous NULL ; CONFIRMEE = code et confirmee_le NON NULL, le reste NULL ; DEPOSEE = + `date_depot` et `deposee_le` NON NULL, `terminee_le` NULL ; TERMINEE = tout NON NULL. Droits : `SELECT, INSERT` ; `UPDATE (bureau_cnam, statut, code_annee, code_mois, code_numero, confirmee_le, deposee_le, terminee_le, date_depot, version)` ; `REVOKE DELETE, TRUNCATE`. (Une transition arrière reste possible en SQL propriétaire seulement : l'application ne l'écrit jamais ; test de la machine d'états.) Index `ix_declaration_statut (cabinet_id, statut)`.

### 3.5 `declaration_facture` (lien, ajout seul sauf `retiree`)
| Colonne | Type | Remarque |
|---|---|---|
| `id` | UUID PK | |
| `cabinet_id` | UUID NOT NULL | |
| `declaration_id` | UUID NOT NULL | FK composite `fk_decl_fact_declaration (declaration_id, cabinet_id)` vers `declaration (id, cabinet_id)` |
| `facture_id` `pec_id` | UUID NOT NULL | |
| `type_facture` | VARCHAR(10) NOT NULL | `ck_decl_fact_type CHECK (type_facture = 'FACTURE')` |
| `essai` | BOOLEAN NOT NULL | `ck_decl_fact_essai CHECK (essai = FALSE)` |
| FK facture | | `fk_decl_fact_facture FOREIGN KEY (facture_id, cabinet_id, pec_id, type_facture, essai) REFERENCES facture (id, cabinet_id, pec_id, type, essai)` : refuse tout lien vers un avoir, une facture d'essai, une facture hors CNAM (pec_id NULL) ou une facture d'un autre cabinet |
| `ajoutee_le` `ajoutee_par` | TIMESTAMPTZ DEFAULT now(), UUID | FK composite vers `utilisateur` |
| `retiree` | BOOLEAN NOT NULL DEFAULT FALSE | |
| `retiree_le` `retiree_par` | TIMESTAMPTZ, UUID NULL | `ck_decl_fact_retrait CHECK (retiree = (retiree_le IS NOT NULL AND retiree_par IS NOT NULL))` |

Index uniques partiels : `ux_declaration_facture_active (facture_id) WHERE NOT retiree` (L1.5, filet de la concurrence) ; `ux_declaration_facture_pec_active (pec_id) WHERE NOT retiree` (une PEC dans une seule déclaration active). Index `ix_decl_fact_declaration (cabinet_id, declaration_id)`. Droits : `SELECT, INSERT` ; `UPDATE (retiree, retiree_le, retiree_par)` ; `REVOKE DELETE, TRUNCATE`.

### 3.6 Ce qui n'est PAS stocké
Totaux (somme calculée), nom du patient (copie `facture.client_nom`), fréquence prescrite (lue sur la PEC à l'affichage : valeur courante, « - » si absente, L1.12), bureau de la facture (lu sur la PEC), état « en alerte » (calculé). Contrôle de cohérence (D-71, D-74), requêtes fournies aux tests et au runbook, alerte et jamais correction : (a) pour chaque déclaration, `SUM(f.total_ttc)` des liens non retirés égale le résumé de l'API ; (b) aucune déclaration CONFIRMEE ou plus avec un lien retiré après `confirmee_le` ; (c) continuité des codes DEC par (cabinet, année) : `1..max` ; (d) chaque PEC d'une déclaration DEPOSEE ou TERMINEE est en cycle DEPOSEE.

## 4. États et transitions de la déclaration

```mermaid
stateDiagram-v2
    [*] --> BROUILLON : création (bureau choisi)
    BROUILLON --> CONFIRMEE : confirmation (code DEC attribué)
    CONFIRMEE --> DEPOSEE : dépôt (date saisie, PEC passent à DEPOSEE)
    DEPOSEE --> TERMINEE : clôture manuelle
    TERMINEE --> [*]
```

| De | Geste (route) | Vers | Effets | Gardes (409 sauf mention) |
|---|---|---|---|---|
| (aucun) | `POST /declarations` | BROUILLON | ligne `declaration`, aucun code | 400 `bureauCnam` REQUIRED ; avertissement `BUREAU_CNAM_INCONNU` non bloquant |
| BROUILLON | ajouter, retirer, changer le bureau | BROUILLON | liens, bureau | `DECLARATION_FIGEE` hors BROUILLON ; bureau : `DECLARATION_NON_VIDE` si un lien non retiré existe |
| BROUILLON | `POST .../confirmation` | CONFIRMEE | alloue DEC (dernier verrou), pose `confirmee_le` ; résumé inchangé | `DECLARATION_VIDE`, `DECLARATION_INCOMPLETE` (facture devenue non déclarable : liste, rien d'écrit, aucun numéro consommé) |
| CONFIRMEE | `POST .../depot` | DEPOSEE | `date_depot`, `deposee_le` ; `marquerDeposees` sur les PEC (ADR-032, H7a-2) ; factures inchangées | date : 400 `OUT_OF_RANGE` (futur, ou avant le jour de confirmation : borne à confirmer) ; `DECLARATION_INCOMPLETE` si une PEC n'est pas déposable |
| DEPOSEE | `POST .../cloture` | TERMINEE | `terminee_le` ; AUCUN effet sur les PEC (H7a-3) | `ReglesDeclaration.peutTerminer` |
| tout autre couple (saut, retour, répétition) | | | rien n'est écrit (statut, dates, PEC, audit) | `TRANSITION_INTERDITE` |

Une seule classe pure `ReglesDeclaration` porte la table des transitions (aucun `if` de statut ailleurs) ; test paramétré sur les 16 couples (L2.4). Concurrence (L2.5) : chaque geste prend `declaration FOR UPDATE`, relit le statut, puis agit ; le second de deux clics simultanés reçoit `TRANSITION_INTERDITE`. Les PEC et l'audit de la transition sont écrits une seule fois.

## 5. Règles métier

### 5.1 Éligibilité d'une facture (ADR-031 3)
Déclarable si : type FACTURE (pas AVOIR), statut EMISE (pas ANNULEE), `pec_id` non nul, `essai = false`, aucun lien non retiré. Ordre des raisons de refus (fixé par test) : `HORS_CNAM`, `AVOIR`, `ANNULEE`, `ESSAI`, puis `DEJA_DECLAREE`, puis `BUREAU_DIFFERENT`, puis `DECLARATION_PLEINE`.
Garde mode essai et cabinet de démonstration, trois couches : (1) base : le lien ne peut pas viser `essai = true` (clé + CHECK) ; (2) service : `ReglesDeclarabilite` lit `facture.essai`, jamais l'état courant du cabinet (une facture `E-` le reste après la levée du mode essai) ; (3) requête de proposition : même prédicat, plus l'état de l'écran (`modeEssai` vrai si le cabinet n'est pas en facturation réelle, `nbEssaiIgnorees` : nombre de factures d'essai non proposées). Le cabinet de démonstration (S-UI-4b : essai forcé, la ligne de levée est refusée en base pour un cabinet DEMO) n'a donc que des factures `essai = true` : exclu sans règle propre. Tests : S7a prouve avec un cabinet sans ligne `validation_facturation` (cas réel de la pile démo aujourd'hui) ; S-UI-4b ajoute B7 (cabinet `DEMO` : ajout direct = 409 `FACTURE_ESSAI_NON_DECLARABLE`, liste vide).

### 5.2 Alerte « à déclarer » (H7a-9)
`ancienneteJours = jours entre facture.date_derniere_seance et le jour du cabinet` (fuseau cabinet) ; `enAlerte = ancienneteJours > seuil` (« plus de N jours » ; borne testée à 30 et 31 jours, test `..._a_confirmer`). Aucune échéance légale n'est affichée ni calculée (QO-28). Le seuil modifié recalcule sans rien écrire sur les factures.

### 5.3 Totaux (D3)
`TotauxDeclaration.somme(factures)` : somme des TTC, HT, TVA. Test figé : 3 x (TTC 115,000, HT 107,477, TVA 7,523) donne 345,000 / 322,431 / 22,569 ; contre-exemple dans le test : le recalcul global donnerait 322,430 / 22,570 (documenté, non retenu). Taux mêlés (7 % et 0 %) : somme des lignes. Test d'intégration de cohérence (D-71) sur chaque statut et après chaque transition (résumé inchangé).

### 5.4 Numérotation DEC (D4)
`Numerotation.allouer(cabinetId, DECLARATION, PorteeNumerotation.cleDeclaration(instant, fuseau))` (= année), DERNIER verrou, dans la transaction du passage à CONFIRMEE. `FormatCodeDeclaration` : `DEC/MM/AAAA/NNN`. Contrôle de continuité étendu au type DECLARATION.

### 5.5 Dépôt
`PecPourDeclaration.verrouiller(pecIds triés)` puis `marquerDeposees` : chaque PEC doit être CONFIRMEE (sinon `DECLARATION_INCOMPLETE`, rien d'écrit). `ReglesPec.deposable(cycle)` ; `PriseEnCharge.deposer()` ; aucune autre méthode ne produit DEPOSEE (test S4-17 conservé, nouveau test : un seul appelant, ArchUnit).

## 6. Modules, ports, ordre des verrous

```
declaration ──> facturation.service.FacturesPourDeclaration   (lecture : propositions, par ids, lot d'impression)
declaration ──> priseencharge.service.PecPourDeclaration      (lecture + verrou par lot, marquerDeposees)
declaration ──> cabinet (fuseau, seuil), referentiel (bureau), utilisateur (nom de l'auteur), audit, commun.numerotation
facturation ──> facturation.service.DeclarationDeFacture      (port défini ici, implémenté par declaration : garde d'avoir et FactureRef.declaration)
```
Règles ArchUnit ajoutées : `facturation` et `priseencharge` n'importent rien de `declaration` ; `DeclarationDeFacture` a une seule implémentation (R9) ; `PecPourDeclaration` n'est utilisée que par `declaration.service` ; repositories de `declaration` basés sur `Repository` (R6 : ni `findById`, ni `findAll`, ni `delete*`) ; entités `@TenantId` (R2) ; aucune requête native (R3).
Ordre global (ADR-024 v0.5) : praticien, PEC (triées par id), rendez-vous, encaissement, déclaration, compteur. Tableau des flux : voir ADR-031 point 9. Test d'ordre : une connexion tient la déclaration, une seconde tente `FOR UPDATE NOWAIT` sur la PEC liée (doit réussir : la déclaration ne retient jamais une PEC en sens inverse) ; ajout et avoir concurrents sur la même facture (un seul gagne, aucun interblocage) ; deux déposer simultanés (un seul réussit).

## 7. Contrat d'API 0.12.0 (additif ; à reporter dans `openapi.yaml` par la PREMIÈRE tâche de T1)

Tag `declaration`. Tout sous `/api/v1`. Réponses `Cache-Control: no-store`. Montants en millimes entiers. 401 sans session, 403 `ACCES_REFUSE` sans permission, 404 uniforme (`RESSOURCE_INTROUVABLE`) pour une ressource d'un autre cabinet ou inconnue.

| Méthode et chemin | Permission | Audit | Lot, tranche |
|---|---|---|---|
| `POST /declarations` `{bureauCnam}` : 201 `Declaration` | `DECLARATION_GERER` | `CREATE_DECLARATION` | 1, T1 |
| `GET /declarations?statut=&page=&size=` : `PageDeclarations` (`DeclarationResume` : id, code ou null, statut, bureauCnam, creeeLe, nbFactures, totalTtcMillimes) | `DECLARATION_GERER` | `LIST_DECLARATION` | 1, T1 |
| `GET /declarations/{id}` : `Declaration` (résumé + lignes triées par numéro de facture) | `DECLARATION_GERER` | `READ_DECLARATION` | 1, T1 |
| `PUT /declarations/{id}/bureau` `{bureauCnam}` : `Declaration` | `DECLARATION_GERER` | `UPDATE_DECLARATION` (BUREAU) | 1, T1 |
| `GET /factures-a-declarer` : `ADeclarer` (`seuilJours`, `modeEssai`, `nbEssaiIgnorees`, `tronque`, `items` triés par bureau puis numéro, au plus 500) | `DECLARATION_GERER` | `LIST_A_DECLARER` | 1, T2 |
| `GET /factures-a-declarer/resume` : `{seuilJours, nbADeclarer, nbEnAlerte, modeEssai}` (pastille du menu) | `DECLARATION_GERER` | aucun (comptes seuls) | 1, T2 |
| `GET /declarations/{id}/factures-proposees` : `ADeclarer` filtré sur le bureau du brouillon + `nbAutreBureau` | `DECLARATION_GERER` | `LIST_A_DECLARER` | 1, T2 |
| `PUT /cabinet/parametres` : champ `seuilAlerteDeclarationJours` (1 à 365), `GET` idem | `CABINET_PARAMETRER` | `UPDATE_CABINET_PARAMETRES` (existant) | 1, T2 |
| `POST /declarations/{id}/factures` `{factureIds}` (1 à 50, atomique) : `Declaration` | `DECLARATION_GERER` | `UPDATE_DECLARATION` (AJOUT) | 1, T3 |
| `POST /declarations/{id}/factures/{factureId}/retrait` : `Declaration` (aucun verbe DELETE) | `DECLARATION_GERER` | `UPDATE_DECLARATION` (RETRAIT) | 1, T3 |
| `POST /declarations/{id}/confirmation` : `Declaration` | `DECLARATION_GERER` | `TRANSITION_DECLARATION` | 2, T4 |
| `POST /declarations/{id}/depot` `{dateDepot?}` : `Declaration` | `DECLARATION_GERER` | `TRANSITION_DECLARATION` | 2, T5 |
| `POST /declarations/{id}/cloture` : `Declaration` | `DECLARATION_GERER` | `TRANSITION_DECLARATION` | 2, T5 |
| `GET /declarations/{id}/factures-imprimables` : `{declaration, factures: FacturePec[]}` | `DECLARATION_GERER` ET `FACTURE_PEC_GERER` | `READ_DECLARATION` + `READ_FACTURE` par facture | 2, T6 |
| `GET /declarations/{id}/memoires-seances` : `{declaration, memoires: MemoireSeances[]}` | `DECLARATION_GERER` ET `MEMOIRE_SEANCES_LIRE` | `READ_DECLARATION` + `READ_MEMOIRE_SEANCES` par PEC | 2, T6 |
| `GET /declarations/{id}/fichier` : 404 tant que `kine.declaration.fichier.actif` est faux | `DECLARATION_GERER` | aucun | 2, T6 |

Schémas : `Declaration` (id, code nullable, `codeAffiche` nullable, statut, bureauCnam, avertissements `[BUREAU_CNAM_INCONNU]`, creeeLe, creeParNom, confirmeeLe, dateDepot, termineeLe, `resume {nbFactures, totalTtcMillimes, totalHtMillimes, totalTvaMillimes}`, `lignes`), `LigneDeclaration` (factureId, `numeroAffiche`, dateEmission, `clientNom`, pecId, pecCode, bureauCnam, nbSeances, datePremiereSeance, dateDerniereSeance, frequenceParSemaine nullable, totalTtcMillimes), `ADeclarerItem` (LigneDeclaration + `ancienneteJours`, `enAlerte`, `autreBureau`). Additifs : `FactureRef.declaration {id, codeAffiche, statut}` nullable (alimenté par le port), `ParametresCabinet.seuilAlerteDeclarationJours`, permission `DECLARATION_GERER` dans `/auth/moi`, énumération d'audit, codes d'erreur ci-dessous. Une réponse ne contient ni téléphone, ni date de naissance, ni adresse, ni pièce, ni n° d'affiliation, ni nom de l'assuré (test de schéma).
Écarts avec `stories.md` à valider : (a) le seuil se règle dans `PUT /cabinet/parametres` (L1.14) ; (b) un identifiant de REÇU `R-` passé à l'ajout répond 404 (ce n'est pas une facture), un identifiant de facture hors CNAM répond 409 `FACTURE_HORS_CNAM` (L1.10) ; (c) « Terminer » a la route `/cloture`.

### 7.1 Codes d'erreur et messages de déblocage (catalogue front, `deblocage.<CODE>[.<RAISON>].{quoi,comment,qui}`)

| Code | HTTP | Quand | quoi (FR proposé) | comment | qui |
|---|---|---|---|---|---|
| `BUREAU_DIFFERENT` | 409 | ajouter une facture d'un autre bureau (extension `bureauDeclaration`, `bureauFacture`) | « Cette facture est d'un autre bureau CNAM que la déclaration. » | « La mettre dans une déclaration de son bureau (le bureau d'une déclaration ne change plus dès qu'elle contient une facture). » + lien « Créer une déclaration » | KINE |
| `FACTURE_DEJA_DECLAREE` raison `BROUILLON` | 409 | facture dans une autre déclaration en préparation (ext. `declarationId`, `codeAffiche`) | « Cette facture est déjà dans une déclaration en préparation. » | « La retirer de cette déclaration (possible tant qu'elle est en préparation), puis l'ajouter ici. » + lien vers la déclaration | KINE |
| `FACTURE_DEJA_DECLAREE` raison `FIGEE` | 409 | facture dans une déclaration confirmée, déposée ou terminée | « Cette facture est déjà dans la déclaration [code], qui ne peut plus être modifiée. » | variante « sans issue » : aucun chemin inventé | PERSONNE |
| `FACTURE_NON_DECLARABLE` raison `ANNULEE` / `AVOIR` | 409 | facture annulée par un avoir ; ou ligne d'avoir | « Une facture annulée ou un avoir ne se déclare pas. » | « Déclarer la nouvelle facture émise après l'avoir. » | KINE |
| `FACTURE_ESSAI_NON_DECLARABLE` | 409 | facture d'essai (`E-`) | « Une facture d'essai n'a pas de valeur fiscale : elle ne se déclare pas. » | « Les factures réelles seront déclarables quand le cabinet aura passé la validation de facturation. » | PERSONNE (tant que le mode essai dure) |
| `FACTURE_HORS_CNAM` | 409 | facture d'un patient hors CNAM | « Cette facture n'est pas liée à une PEC : seules les factures CNAM se déclarent. » | aucun | PERSONNE |
| `FACTURE_DECLAREE` raison `BROUILLON` (sur l'avoir) | 409 | avoir d'une facture dans un brouillon (H7a-8) | « Cette facture est dans une déclaration en préparation : on ne peut pas l'annuler tant qu'elle y est. » | « La retirer d'abord de la déclaration, puis émettre l'avoir. » + lien vers la déclaration | KINE |
| `FACTURE_DECLAREE` raison `FIGEE` | 409 | avoir d'une facture dans une déclaration confirmée ou plus | « Cette facture est dans une déclaration confirmée ou déposée : elle ne peut plus être annulée. » | « Aucune correction n'est possible pour l'instant. » (variante sans issue, QO-36, QO-63, QO-65) | PERSONNE |
| `DECLARATION_FIGEE` (ext. `statut`) | 409 | ajouter, retirer, changer le bureau hors BROUILLON | « Cette déclaration est confirmée : elle ne peut plus être modifiée. » | « Recharger la page. Aucun retour en arrière n'existe pour l'instant. » | PERSONNE |
| `DECLARATION_VIDE` | 409 | confirmer sans facture | « Cette déclaration ne contient aucune facture. » | « Ajoutez au moins une facture, puis confirmez. » + lien « Ajouter des factures » | KINE |
| `DECLARATION_NON_VIDE` | 409 | changer le bureau d'un brouillon qui contient des factures | « Le bureau ne peut plus changer : la déclaration contient des factures. » | « Retirez toutes les factures, ou créez une autre déclaration. » | KINE |
| `DECLARATION_INCOMPLETE` (ext. `factures:[{factureId, raison}]`) | 409 | confirmer ou déposer alors qu'une facture ou une PEC n'est plus conforme | « Certaines factures ne peuvent plus être déclarées : [liste]. » | « Retirez-les de la déclaration, puis confirmez de nouveau. » | KINE |
| `DECLARATION_PLEINE` | 409 | plus de 200 factures | « Une déclaration ne peut pas dépasser 200 factures. » | « Créez une seconde déclaration pour le reste. » | KINE |
| `TRANSITION_INTERDITE` (existant) | 409 | transition hors table | message existant « Recharger » | recharger | TOUS |
| `VALIDATION_ERROR` champs | 400 | `bureauCnam` REQUIRED ; `factureIds` REQUIRED ou hors 1..50 (`OUT_OF_RANGE`) ; `dateDepot` `OUT_OF_RANGE` (extension `min`, `max`) | messages par champ (i18n) | corriger | KINE |
| `ACCES_REFUSE` (existant) | 403 | secrétaire | « Cette partie est réservée au kiné. » | demander au kiné | KINE |

Le catalogue `catalogue-deblocage.ts` reçoit ces entrées avec leurs clés `fr.json` ; `ar.json` les mêmes clés en `TODO_AR` (test de parité). `PEC_VERROUILLEE` existe déjà (PERSONNE) ; son texte « déposée ou remboursée » reste exact.

## 8. Back : fichiers

Nouveau paquet `tn.kine.declaration` :
- `domain` : `Declaration` (entité `@TenantId`, méthodes de transition sans setter public), `StatutDeclaration`, `DeclarationFacture` (entité, `retirer()`), `DeclarationRepository` et `DeclarationFactureRepository` (basés sur `Repository`, R6 ; `findByIdAndCabinetId`, `findByIdForUpdate(id, cabinetId)`, `liensActifs(declarationId, cabinetId)`, `lienActifDeFacture(factureId, cabinetId)`, agrégats groupés pour la liste).
- `service` : `DeclarationService` (créer, lister, lire, bureau, ajouter, retirer ; verrous dans l'ordre D8), `TransitionsDeclarationService` (confirmer, déposer, clore), `ReglesDeclaration` (pure : table des transitions, `peutTerminer`, fenêtre de `dateDepot`), `ReglesDeclarabilite` (pure : raisons, `bureauCompatible`), `TotauxDeclaration` (pure), `FormatCodeDeclaration` (pure), `AlerteADeclarer` (pure : ancienneté, seuil), `ADeclarerService` (liste, résumé, propositions), `ImpressionsDeclarationService` (lots), `DeclarationDeFactureImpl` (implémente le port), `VuesDeclaration` (records).
- `api` : `DeclarationController`, `ADeclarerController` (R1 : `@PreAuthorize` sur chaque méthode), DTO, `CacheControl: no-store`.
Modifiés :
- `facturation.service` : `FacturesPourDeclaration` (nouveau, lecture seule, prédicat de proposition en JPQL dans `FactureRepository.proposables(cabinetId)`), `DeclarationDeFacture` (port), `FacturePecService.avoirEnTransaction` (appel du port après `PEC_VERROUILLEE`), `FacturePecService.lireLot(ids)` (impression, requêtes constantes), `FactureRef` (champ `declaration`), `MemoireSeancesService.lireLot(pecIds)`.
- `priseencharge` : `PecPourDeclaration` (lecture et verrou par lot, `marquerDeposees`), `ReglesPec.deposable`, `PriseEnCharge.deposer()`.
- `utilisateur.domain` : `Permission.DECLARATION_GERER` (KINE par `allOf`, absent de la liste de la SECRETAIRE ; test de la matrice).
- `cabinet` : colonne et paramètre `seuilAlerteDeclarationJours` (`Cabinet`, `ParametresCabinet`, `ModificationParametres`, `CabinetController`).
- `audit` : `AuditAction` (`CREATE_DECLARATION`, `LIST_DECLARATION`, `READ_DECLARATION`, `UPDATE_DECLARATION`, `TRANSITION_DECLARATION`, `LIST_A_DECLARER`), `TypeRessource.DECLARATION`.
- `commun` : `PorteeNumerotation.cleDeclaration` ; `Contraintes` (`DECLARATION_FACTURE_ACTIVE`, `DECLARATION_FACTURE_PEC_ACTIVE`, `DECLARATION_CODE`) ; codes d'erreur de la section 7.1.
- `db/migration/V8__declaration_cnam.sql`. Configuration `kine.declaration.fichier.actif=false`.
- Démo (`demo`) : AUCUNE déclaration de démonstration (les factures de la pile démo sont d'essai, donc non déclarables : le jeu ne peut pas en montrer).

## 9. Front (Angular standalone, signals, Material, composants S-UI)

### 9.1 Fichiers (tous sous `features/declaration/`, un seul chunk paresseux)
`declaration.routes.ts` ; `a-declarer-page.component` (regroupé par bureau, pastille d'alerte, état vide, message « mode essai : les factures d'essai ne se déclarent pas ») ; `declarations-liste.component` ; `declaration-detail.component` (résumé, tableau, ajout, retrait, boutons de transition, impressions, bouton « Générer fichier » désactivé) ; `ajouter-factures-dialog.component` ; dialogues de confirmation des gestes irréversibles (`confirmer`, `deposer`, `terminer`, U3b.7) ; `declaration-imprimable`, `factures-lot-imprimables`, `memoires-lot-imprimables` (HTML imprimé, `dir` hérité, montants et numéros en `dir="ltr"`, un document par page) ; `declaration.service.ts` ; `mock-declaration.ts` (mock de développement, même schéma que `mock-facture-pec.ts`). `core/statuts/statut-declaration.ts` (libellé, nuance, prochaine action : UNE table, un cas de test par ligne, source unique D-23) et `core/statuts/etapes-declaration.ts` (stepper à 4 étapes Brouillon, Confirmée, Déposée, Terminée et UN bouton principal : Confirmer, Déposer, Terminer, aucun). Les composants `Etapes`, `ProchaineAction`, `MessageDeblocage` de S-UI-1b sont CONSOMMÉS, pas modifiés. Mobile 390 px : le tableau devient une liste de cartes. Libellés honnêtes : « Déposée le jj/mm/aaaa » (jamais « acceptée »), « Terminée (clôturée par vous) ».
Autres fichiers modifiés : `core/layout/menu.ts` (entrée « Déclarations », zone `plus`, permission `DECLARATION_GERER`, pastille du nombre de factures en alerte, appel seulement si la permission est présente), `core/api/models.ts` (type `Permission`, additif), `core/erreurs/catalogue-deblocage.ts` et `fr.json`/`ar.json` (section 7.1), `core/statuts/etapes-pec.ts` et `features/prise-en-charge/pec-detail.component` (étape « Déclaration », section 12), `core/api/facture-pec.models.ts` (`FactureRef.declaration`), `features/cabinet/parametres.component` (champ du seuil), mocks.

### 9.2 Routes
Une seule entrée dans `app.routes.ts` : `{ path: 'declarations', title: 'titre.declarations', canActivate: [permissionGuard], data: { permission: 'DECLARATION_GERER', preload: false }, loadChildren: () => import('./features/declaration/declaration.routes').then(m => m.DECLARATION_ROUTES) }` ; `factures-a-declarer` est enfant de `declarations/` sous le chemin `declarations/a-declarer` côté front (le chemin d'API reste `/factures-a-declarer`). Sous-routes : `''` liste, `a-declarer`, `:id`, `:id/imprimer`, `:id/factures-imprimables`, `:id/memoires-imprimables`. La permission est portée par `permissionGuard` (écran) ET par le serveur (la vraie barrière).

### 9.3 Budget de bundle (D-21, `poids-initial.json` = 340 974 octets, marge NULLE)
Le seul ajout dans le bundle initial est l'entrée de route ci-dessus (quelques centaines d'octets). Rien d'autre n'entre dans l'initial : écrans, services, mocks (`environment.intercepteursMock` vide en production), catalogue de déblocage, `core/statuts`, menu et pastille (le shell est déjà un chunk paresseux) ; `Permission` est un type effacé ; les textes sont dans `public/i18n/*.json` (HTTP). Compensation prévue, faite AVANT d'ajouter la route et mesurée : regrouper les entrées `caisse`, `impayes`, `encaissements/:id`, `recus/:id` en un `encaissement.routes.ts` chargé paresseusement (une entrée au lieu de quatre, URLs inchangées, `data-testid` inchangés). Gate : `npm run build:poids` doit rester `<=` 340 974 ; sinon on s'arrête et le CEO arbitre (« relever = arbitrage écrit du CEO », D4 de S-UI). Mesure consignée dans D-21 à la fin de chaque lot.

### 9.4 i18n et RTL
Toutes les chaînes en `fr.json` (clés `declaration.*`, `deblocage.*`, `menu.declarations`, `titre.declarations`), les mêmes clés en `TODO_AR` dans `ar.json` (le test de parité d'ADR-010 couvre) ; l'arabe reste masqué (`arabeActif = false`). CSS en propriétés logiques (cliquet RTL de S-UI-1b), `dir="ltr"` sur codes `DEC/...`, numéros de facture, montants, bureau.

## 10. Tranches verticales et ordre de livraison

Règle : back d'abord (contrat 0.12.0 posé en premier), puis front sur le mock puis sur l'API réelle ; les deux peuvent partir en parallèle une fois le contrat reporté. Chaque tranche : rouge démontré avant le vert (leçon D-68, D-75, D-89 : consigner la sortie du test rouge), `mvn verify` et `npm test` verts avant la suivante. Un commit par lot.

### Lot 1 : déclaration brouillon et alerte « à déclarer »

| Tranche | Contenu (DB, API, écran) | Démontrable |
|---|---|---|
| T0 (documents, 1 h) | Amendements ADR-016, 024, 005, 029 ; contrat 0.12.0 dans `openapi.yaml` ; alignement des documents de la section 14 | relecture |
| T1 Déclarations vides | `V8` (cabinet, facture, declaration, declaration_facture, droits), `DECLARATION_GERER`, création, liste, détail, changement de bureau, audit ; front : menu « Déclarations », liste, création, détail vide, route paresseuse, regroupement des routes d'encaissement | le kiné crée un brouillon du bureau « 99 » (avertissement si bureau inconnu) ; la secrétaire ne voit pas le menu |
| T2 « À déclarer » | `FacturesPourDeclaration`, prédicat de proposition, `seuilAlerteDeclarationJours`, `GET /factures-a-declarer`, `/resume`, `/factures-proposees` ; front : « À déclarer » groupé par bureau, pastille du menu, état vide, message essai, champ du seuil dans Paramètres | sur un cabinet de test en facturation réelle : trois factures dont une en alerte, la facture hors CNAM et la facture d'essai absentes |
| T3 Ajouter, retirer, totaux, garde d'avoir | liens, contraintes, concurrence, retrait, résumé, `DeclarationDeFacture` et garde `FACTURE_DECLAREE`, `FactureRef.declaration` ; front : dialogue d'ajout, tableau, retrait, résumé, message de déblocage sur l'avoir | ajouter deux factures, voir 230,000 TTC, retirer, la retrouver « à déclarer » avec le même numéro ; l'avoir est refusé tant qu'elle est dans le brouillon |
| E1 e2e lot 1 (testeur) | section 11.4 | parcours rejoué sur pile neuve |
Commit : `feat(S7a-lot1): ...`.

### Lot 2 : Confirmer, Déposer, Terminer, impressions en lot

| Tranche | Contenu | Démontrable |
|---|---|---|
| T4 Confirmer | `TransitionsDeclarationService.confirmer`, numérotation DEC, gardes `DECLARATION_VIDE` et `DECLARATION_INCOMPLETE`, `DECLARATION_FIGEE` ; front : dialogue de confirmation, code affiché | `DEC/11/2026/001` apparaît ; ajout et retrait refusés ensuite |
| T5 Déposer et Terminer | `PecPourDeclaration.marquerDeposees`, `ReglesPec.deposable`, dépôt, clôture, machine d'états 16 couples, concurrence ; front : dialogues irréversibles (U3b.7), stepper de la déclaration, étape « Déclaration » dans le stepper de la PEC | PEC passe à « Déposée à la CNAM » ; « Terminée » n'écrit rien sur les PEC |
| T6 Impressions et fichier désactivé | `factures-imprimables`, `memoires-seances` par lot (requêtes constantes), route `fichier` en 404 ; front : trois documents imprimables, bouton « Générer fichier » désactivé sans appel réseau | impression de 3 factures et 3 mémoires, une par page |
| E2 e2e lot 2 + revue | section 11.4 ; mesure du bundle | rien n'est « fini » sans le feu vert du reviewer |
Commit : `feat(S7a-lot2): ...`.

## 11. Tests d'abord (à écrire AVANT le code de la tranche)

### 11.1 Back, par tranche
T1 : `DeclarationMigrationTest` (contraintes nommées exactes ; `REVOKE DELETE, TRUNCATE` : un DELETE direct avec le rôle applicatif est refusé sur `declaration` et `declaration_facture` ; UPDATE limité aux colonnes listées : un UPDATE de `cabinet_id`, de `essai` ou de `facture_id` est refusé ; `ck_declaration_coherence` : brouillon avec code refusé, confirmée sans code refusée) ; `DeclarationApiTest` (L1.1 : création, bureau inconnu = avertissement, bureau absent = 400 par champ ; L1.4 changement de bureau vide accepté et audité, non vide 409 `DECLARATION_NON_VIDE`) ; `DeclarationPermissionsTest` (L1.14 : KINE 200 ou 201, SECRETAIRE 403, sans session 401, une ligne dans la matrice ouvre les routes sans autre changement, mais ni `FACTURE_PEC_GERER` ni `MEMOIRE_SEANCES_LIRE` ne sont accordées) ; `DeclarationAuditTest` (L1.15 : même transaction, échec d'audit = échec de l'action, aucun nom de patient dans `details`) ; `DeclarationMinimisationTest` (L1.16 : champs interdits absents du schéma et des réponses, `Cache-Control: no-store`, logs sans nom ni montant nominatif) ; `ArchitectureTest` (règles de la section 6) ; test de la matrice `Permissions` (KINE a `DECLARATION_GERER`, SECRETAIRE non).
T2 : `ReglesDeclarabiliteTest` (matrice : FACTURE EMISE non essai PEC ; avoir ; ANNULEE ; essai ; hors CNAM ; ordre des raisons) ; `ProposablesCoherenceTest` (le prédicat JPQL et la fonction pure rendent le même verdict sur toute la matrice) ; `ADeclarerApiTest` (L1.2, L1.8, L1.9, L1.10, L1.11 : seuil 30 et 31 jours, jour du cabinet, regroupement par bureau, facture dans un brouillon sortie de la liste, état vide, seuil modifié recalculé sans écriture, `modeEssai`, `nbEssaiIgnorees`) ; `ModeEssaiDeclarationTest` (cabinet sans ligne `validation_facturation` : liste vide et message ; cabinet qui quitte ensuite l'essai : les anciennes factures `E-` restent exclues ; cabinet réel : factures réelles proposées, `E-` exclues) ; `SeuilCabinetTest` (bornes 1 et 365, défaut égal à la constante) ; `AlerteADeclarerTest` (pure).
T3 : `TotauxDeclarationTest` (3 x 115,000 = 345,000 / 322,431 / 22,569, contre-exemple 322,430 / 22,570 documenté, taux 7 % et 0 % mêlés ; `..._a_confirmer`) ; `AjoutFacturesApiTest` (L1.3, L1.4 `BUREAU_DIFFERENT` par l'écran et l'appel direct, ordre des refus, `FACTURE_NON_DECLARABLE`, `FACTURE_ESSAI_NON_DECLARABLE`, `FACTURE_HORS_CNAM`, 404 pour un identifiant de reçu, atomicité du lot, `DECLARATION_PLEINE` à 201) ; `DeclarationConcurrenceTest` (L1.5 : deux ajouts simultanés de la même facture à D1 et D2, un seul réussit, un seul lien non retiré, répété ; ajout et avoir simultanés sur la même facture : un seul gagne, pas d'interblocage ; retrait et confirmation simultanés en T4) ; `RetraitApiTest` (L1.6 : numéro, date, statut, montants et lignes de séances inchangés avant et après ; aucun numéro consommé ; contrôle de continuité intact ; audité ; `DECLARATION_FIGEE` hors BROUILLON) ; `LiensAjoutSeulTest` (L1.7 : retirer puis rajouter crée un NOUVEAU lien, l'ancien reste) ; `MigrationLiensTest` (la base refuse un lien vers une facture d'essai, un avoir, une facture hors CNAM, un lien entre deux cabinets, deux liens non retirés d'une facture ou d'une PEC) ; `AvoirFactureDeclareeTest` (L1.8 : `FACTURE_DECLAREE` raison BROUILLON puis avoir possible après retrait ; ordre `PEC_VERROUILLEE` avant `FACTURE_DECLAREE` ; la facture émise après l'avoir est proposable) ; `FactureRefDeclarationTest` (`FactureRef.declaration` alimenté) ; `CoherenceTotauxIT` (D-71 : résumé égal à la somme SQL des factures liées, à chaque statut et après chaque transition) ; compteur de requêtes de la lecture du détail (constant).
T4 : `NumeroDeclarationTest` (ADR-016 : 20 threads en parallèle donnent 1..20 sans trou ; échec simulé après l'allocation : rollback, même numéro à la reprise ; 31 décembre 23:30 UTC = 1er janvier 00:30 à Tunis : repart à 001 pour l'année du cabinet ; deux cabinets indépendants ; format `DEC/MM/AAAA/NNN` et mois du cabinet) ; `ConfirmerDeclarationTest` (L2.1 : statut, code, `confirmee_le`, résumé inchangé ; `DECLARATION_VIDE` ; `DECLARATION_INCOMPLETE` avec liste et AUCUN numéro consommé ; ajout, retrait, bureau refusés ensuite ; deux confirmations simultanées de deux déclarations : suite sans trou) ; `ConfirmationRetraitConcurrenceTest` (jamais une confirmée avec un lien retiré, répété).
T5 : `ReglesDeclarationTest` (table des 16 couples : 3 valides, 13 `TRANSITION_INTERDITE`, rien d'écrit ni d'audité) ; `DeposerDeclarationTest` (L2.2 : statut, `date_depot`, PEC à DEPOSEE dans la même transaction ; cycle « suivi interne » inchangé ; factures inchangées ; PEC non déposable : 409 et RIEN d'écrit, aucune PEC à moitié déposée ; dates : défaut = jour du cabinet, futur refusé, avant la confirmation refusé, `..._a_confirmer`) ; `ClotureDeclarationTest` (L2.3 : TERMINEE, PEC restent DEPOSEE, aucune REMBOURSEE, plus aucune transition ; `..._a_confirmer`) ; `ConcurrenceTransitionsTest` (L2.5 : deux « Déposer » simultanés, un seul réussit, PEC posées une fois, un seul événement d'audit) ; `OrdreDesVerrousTest` (section 6) ; `SeulDeposeePecTest` (S4-17 : aucune route ni méthode autre que `PecPourDeclaration.marquerDeposees` ne produit DEPOSEE ; ArchUnit) ; `PecVerrouilleeApresDepotTest` (l'accord, la séance et l'avoir de la PEC sont refusés après dépôt : comportement existant conservé, message « sans issue »).
T6 : `ImpressionsLotApiTest` (L2.7 et L2.8 : factures dans l'ordre des numéros, identiques à la lecture individuelle ; mémoires recalculés, un par PEC ; permissions doubles : `DECLARATION_GERER` seul = 403 ; audit `READ_FACTURE` et `READ_MEMOIRE_SEANCES` par élément avec `patient_id` ; compteur de requêtes constant pour 1, 20 et 200 factures) ; `DeclarationImprimableDonneesTest` (L2.6 : mêmes totaux que l'écran, pas de n° d'affiliation, de téléphone ni de date de naissance, aucune mention « compatible CNAM ») ; `FichierDesactiveTest` (L2.9 : 404 tant que le drapeau est faux ; le drapeau est faux par défaut) ; `ArchitectureFichierTest` (la déclaration n'appelle le générateur que par l'interface d'ADR-019 : sans objet tant que le port n'existe pas, test présent mais ignoré avec renvoi à S7b).

### 11.2 Isolation entre cabinets (dans chaque tranche, base d'intégration à deux cabinets)
Pour chaque route (toutes celles de la section 7) : le cabinet B lit, liste, modifie, ajoute, retire, confirme, dépose, clôt, imprime une déclaration de A : 404 IDENTIQUE à un identifiant inexistant, rien d'écrit, dans les DEUX sens (L1.13). B ajoute à sa déclaration une facture de A : 404. En base : un lien reliant une déclaration de B à une facture de A est refusé par la clé composite. `GET /factures-a-declarer` de A et de B sont indépendants (une facture de A ne figure jamais chez B). Le journal de B ne contient aucun identifiant ni libellé de A. La suite des codes DEC de B est indépendante de celle de A. Les `findBy...` de `declaration` portent `cabinetId` en paramètre ET sont filtrés par `@TenantId` (ADR-002) ; test d'une requête sans tenant : vide. Cabinet DEMO : couvert par B7 de S-UI-4b.

### 11.3 Front (Vitest, avant le code)
`statut-declaration.spec` (une ligne de test par ligne de la table : libellé, nuance, prochaine action) ; `etapes-declaration.spec` (table de décision : brouillon vide, brouillon rempli, confirmée, déposée, terminée ; UN seul bouton principal) ; `etapes-pec.spec` étendu (section 12) ; `catalogue-deblocage.spec` (chaque code de la section 7.1 a une entrée, le bon rôle, les variantes `.BROUILLON` et `.FIGEE`, « sans issue » pour PERSONNE) ; `i18n-s7a.spec` (clés `declaration.*` et `deblocage.*` présentes en fr et en TODO_AR ; aucune chaîne en dur dans les composants ; aucun mot « compatible », « accepté par la CNAM » ni promesse de date, grep en test) ; specs des composants (liste, détail, dialogue d'ajout, dialogues irréversibles avec libellés d'action et jamais « OK », mobile 390 px sans débordement) ; `impression.spec` (`dir="ltr"` sur codes, numéros, montants ; un document par page ; mêmes totaux que l'écran) ; `bouton-fichier.spec` (désactivé, aucune requête au clic) ; `menu.spec` (entrée visible seulement avec `DECLARATION_GERER`, zone `plus`, pastille) ; `poids.spec` ou étape de build (gate `build:poids`) ; mock : mêmes codes d'erreur que le serveur.

### 11.4 e2e (testeur ; dossiers `e2e/tests` et `e2e/pages`)
Prérequis : un cabinet de test en facturation réelle (ligne `validation_facturation` insérée par SQL avec le rôle propriétaire, comme `ParametresFacturationE2E` ; D-51) ; la pile démo seule ne permet RIEN (factures d'essai). `DeclarationLot1E2E` : « À déclarer » (trois factures, une en alerte, facture hors CNAM et facture d'essai absentes ; pastille), création du brouillon, ajout de deux factures, résumé 230,000 / 214,954 / 15,046, retrait, retour dans « À déclarer », avoir refusé tant qu'elle est dans le brouillon puis possible après retrait ; secrétaire : menu absent, URL directe vers la page d'accès refusé (U3a.7), 403 de l'API ; isolation à deux cabinets. `DeclarationLot2E2E` : confirmation (code DEC), ajout refusé, dépôt (PEC « Déposée à la CNAM » sur la fiche), clôture, trois impressions, bouton fichier désactivé sans requête ; mobile 390 x 844 (`MobileShellE2E` étendu : entrée dans « Plus »). Les valeurs 230,000 / 214,954 / 15,046 sont celles de la somme de deux factures fictives à 115,000 (107,477 + 107,477 et 7,523 + 7,523).

## 12. Impacts sur l'existant

### 12.1 e2e et specs existants
- Pile démo : aucune déclaration possible (essai) : AUCUN e2e existant ne change de comportement. Menu : l'entrée « Déclarations » est dans la zone `plus` (la barre basse de `MobileShellE2E` garde ses trois onglets) et n'apparaît pas pour la secrétaire (`SecretaireE2E` inchangé) ; à vérifier : les assertions de `ShellPage` sur le NOMBRE d'entrées de la feuille « Plus » du kiné (le nombre passe de 4 à 5).
- `PEC_VERROUILLEE` : message et code inchangés ; `FACTURE_DECLAREE` n'apparaît que sur une facture liée, donc jamais dans les e2e existants. L'ordre des gardes de l'avoir (`FACTURE_DEJA_ANNULEE`, `PEC_VERROUILLEE`, puis `FACTURE_DECLAREE`) laisse les tests d'avoir de S6b intacts ; ajout d'un seul cas.
- `FactureRef` gagne un champ nullable : tests de contrat (`openapi.yaml`) à mettre à jour ; les specs qui comparent `FactureRef` par égalité stricte sont à adapter.
- `ParametresCabinet` gagne `seuilAlerteDeclarationJours` : `CabinetParametresFacturationApiTest`, le spec de `parametres.component` et les mocks (`mock-backend`) doivent le porter.
- Migration : les tests de migration de S6a et S6b ne changent pas (aucune colonne de `facture` modifiée) ; la liste des contraintes de `facture` gagne `ux_facture_declarable` s'il en existe une liste exhaustive.
- Suites d'effacement des tests (`truncate ... cascade`) : `declaration` et `declaration_facture` DOIVENT figurer dans l'ordre de vidage (FK vers `cabinet` et `facture`), sans DELETE accordé à l'application.

### 12.2 Design S-UI
- `Etapes` n'est PAS modifié (U1b.4 : « accepte une étape de plus sans modification »). L'étape « Déclaration » s'ajoute dans `etapes-pec.ts` APRÈS le lot 2 (tranche T5), pour les seuls comptes qui ont `DECLARATION_GERER` (le serveur ne renvoie la permission qu'au KINE) : le stepper de la secrétaire reste à 4 étapes, donc ses specs et ses e2e ne changent pas ; celui du kiné passe à 5 étapes (« Étape 2 sur 5 » dans le texte pour lecteur d'écran : les specs de `etapes-pec` et `pec-detail` et les e2e qui lisent ce texte sont à mettre à jour, liste faite par le dev front en début de T5).
- Table de décision (étend `EntreeEtapesPec` d'un champ optionnel `declaration`) : facture d'essai active : étape « à venir », détail « Une facture d'essai ne se déclare pas » ; facture réelle active, hors déclaration : « en cours », détail « À ajouter à une déclaration » ; dans un BROUILLON : « en cours », « Dans la déclaration en préparation » ; CONFIRMEE : « en cours », « Déclaration prête, pas encore déposée » ; DEPOSEE ou TERMINEE : « fait », « Déposée le jj/mm/aaaa ». Bouton principal : `DECLARER` (« Ajouter à une déclaration », lien vers `declarations/a-declarer`) UNIQUEMENT pour une facture réelle active hors déclaration ; pour une facture d'essai ou déjà déclarée, `IMPRIMER_FACTURE` reste le bouton principal : AUCUN e2e actuel (factures d'essai) ne change de bouton principal.
- Libellé du cycle : `statut-pec.ts` affiche déjà « Déposée à la CNAM » (À CONFIRMER) ; le test `statuts-source-unique.spec.ts` impose que les statuts de déclaration soient définis dans `core/statuts` seulement.
- Message sans issue de `PEC_VERROUILLEE` (U3a.6, « écrit pour être réutilisé par S7a ») réutilisé tel quel pour `FACTURE_DECLAREE.FIGEE` et `FACTURE_DEJA_DECLAREE.FIGEE`.
- Checklist « Premiers pas » (S-UI-4a) : inchangée (aucune étape de déclaration).

## 13. Risques

| # | Risque | Effet | Parade |
|---|---|---|---|
| R1 | Un dépôt par erreur est irréversible (H7a-2 + H7a-10, trou 7) : la PEC est verrouillée pour toujours dans S7a | perte de maîtrise sur une facture, la sœur se bloque | confirmation U3b.7 explicite ; date visible ; message « sans issue » honnête ; question 2 au CEO avant la première déclaration réelle ; lot de correction (QO-36, QO-63, QO-65) à planifier |
| R2 | Aucune facture réelle n'existe tant que `validation_facturation` n'a pas de ligne (comptable, D-51) | la sœur ne peut rien déclarer ; la démo montre des listes vides | recette sur un cabinet de test avec la ligne posée par l'exploitant ; message « mode essai » explicite ; question 6 au CEO |
| R3 | Interblocage entre ajout, avoir, génération, dépôt | transactions annulées en production | ordre D8 écrit, PEC triées, tests `NOWAIT`, concurrence répétée ; filet 40P01 existant |
| R4 | Budget de bundle à marge nulle | blocage du build ou régression silencieuse | route unique et paresseuse, compensation par regroupement des routes d'encaissement, gate `build:poids` avant chaque commit, arbitrage CEO si insuffisant |
| R5 | Hypothèses non confirmées (H7a-1, 2, 3, 5, 6, 8) : sens de « bureau », « Déposée », « Terminée », TVA, code DEC | rework après la première vraie déclaration | chacune isolée en un point (`ReglesDeclarabilite.bureauCompatible`, `PecPourDeclaration.marquerDeposees`, `ReglesDeclaration.peutTerminer`, `TotauxDeclaration`, `FormatCodeDeclaration`/clé de portée, port `DeclarationDeFacture`) ; tests `_a_confirmer` ; ADR-032 dit le coût de chaque refus |
| R6 | Le résumé suppose que la somme des TVA est acceptée (QO-66) ; un écart d'un millime avec un recalcul est visible côté CNAM | refus de dépôt ou correction manuelle | confirmation du comptable sur un cas anonymisé avant la première vraie déclaration |
| R7 | Portée de la numérotation par cabinet (QO-37) | série de codes DEC à reprendre si un prestataire par praticien | à trancher AVANT la première déclaration réelle (clé de portée = une fonction) |
| R8 | Impressions en lot lourdes (200 factures) | lenteur, mémoire | borne 200, requêtes constantes testées, rendu côté navigateur |
| R9 | Volume d'audit des lots (une ligne par facture et par PEC) | journal bruyant (cf. D-25) | accepté (traçabilité de lecture) ; regroupement possible plus tard |
| R10 | Un lien retiré est conservé : lecture de l'historique des retraits absente du MVP | peu de visibilité | l'audit porte chaque retrait ; écran d'historique hors périmètre |
| R11 | La capture de l'écran de référence n'est pas consignée dans `docs/recherche/` | structure de l'écran connue par `stories.md` seulement | demander au chercheur de la consigner (anonymisée) ; sans effet sur le code |

## 14. Documents à aligner (par PO, chercheur ou architecte, sans bloquer le code)
`stories.md` : L1.14 (seuil sous `CABINET_PARAMETRER`), L1.10 (404 pour un reçu), route `/cloture`, valeurs d'exemple de la démo e2e ; `PRD.md` ligne S7a (« suivi dépôt/remboursement » sorti des lots) ; `workflows-metier.md` : trou 8 et point 5.2 (contradiction résolue), section 2.9 (codes d'erreur définitifs, diagramme, libellés), index des codes (section 3) ; `flux-kinepro.md` ([H] Terminée) ; `questions-ouvertes.md` (QO-59, QO-60, QO-65 : défauts codés confirmés ou non) ; ADR-016, 024, 005, 029, 018 (amendements) ; `overview.md` (modèle `declaration` et `declaration_facture` remplace « `declaration_facture(declaration_id, facture_id UNIQUE)` » ; module `declaration` : dépendances) ; `dette-technique.md` (D-21 mesure, D-71 soldé en test, D-49 hors périmètre) ; `deploy/RUNBOOK.md` (requêtes de contrôle de la section 3.6, ligne `validation_facturation` pour le cabinet de test).

## 15. Questions et décisions à trancher par le CEO

Bloquantes pour le CODE : aucune (chaque hypothèse a un défaut codé et isolé). À trancher AVANT la première vraie déclaration :
1. **Confirmer ou refuser les trois hypothèses recommandées** : H7a-8 (avoir refusé tant que la facture est dans un brouillon), H7a-2 (« Déposée » pose DEPOSEE sur les PEC), H7a-3 (« Terminée » = clôture manuelle). Coût de chaque refus : ADR-032 (environ 0,5 jour chacune, sans migration ; refuser H7a-3 au profit de « toutes remboursées » exige d'abord le lot 3).
2. **Accepter qu'un dépôt par erreur soit définitif dans S7a** (DEPOSEE verrouille la PEC, aucun retour, trou 7), ou demander un « annuler le dépôt » (nouvelle règle : nouvelle story, à décider avec la sœur, QO-65).
3. **Valider la résolution de « Terminée »** : deux notions séparées (déclaration clôturée, PEC remboursée en lot 3).
4. **Quand le comptable valide-t-il la facturation réelle ?** Sans la ligne `validation_facturation`, la sœur ne peut rien déclarer (R2) ; accepter la recette sur un cabinet de test.
5. **Valider l'écart de permission** : le seuil d'alerte se règle dans Paramètres (KINE), pas par une route de `DECLARATION_GERER`.
6. **Valider la borne de 200 factures par déclaration** (invention du plan).
7. **Valider l'audit** : une ligne par déclaration pour la lecture du détail (pas une ligne par patient), lignes par patient pour les impressions en lot.
8. **Budget de bundle** : accepter la compensation par regroupement des routes d'encaissement ; si le gate échoue malgré elle, arbitrer un relèvement écrit (D4 de S-UI).
9. **Étape « Déclaration » du stepper** : visible pour le kiné seulement (stepper à 5 étapes, specs et e2e du texte « sur 4 » à mettre à jour) et bouton principal « Ajouter à une déclaration » seulement pour une facture réelle.
10. Questions déjà ouvertes pour la sœur et le comptable (non bloquantes) : QO-59, QO-60, QO-61, QO-64 (avec QO-31), QO-66, QO-67, QO-37 (portée de la numérotation, avant la première déclaration réelle), QO-28 suite, QO-63, QO-65.

## 16. Définition de fini
Chaque tranche : tests écrits d'abord (rouge consigné), `mvn verify` et `npm test` verts, `npm run build:poids` verte, e2e du lot rejoués sur pile neuve, 404 uniforme vérifié dans les deux sens, aucune donnée réelle (grep de motifs), `openapi.yaml` 0.12.0 conforme au code (test de contrat), `workflows-metier.md` section 2.9 et `dette-technique.md` mis à jour, feu vert du reviewer par lot. Une story = une branche = un commit propre par lot.

## 17. Réalisé : lot 1, BACK seulement (tranches T1 à T3), branche `story/s7a-lot1`, NON commité

Décisions du CEO appliquées : H7a-8, H7a-2 et H7a-3 comme défauts codés (seule H7a-8 est dans le code du lot 1), dépôt définitif, « Terminée » = clôture manuelle sans marquer remboursé, seuil dans Paramètres, borne de 200 factures, audit une ligne par déclaration (détail) et par appel (liste), contrat 0.12.0 reporté dans `openapi.yaml`.

### 17.1 Livré
- `V8__declaration_cnam.sql` (additive, `V1` à `V7` intactes) : `cabinet.seuil_alerte_declaration_jours` (1 à 365, défaut 30), `ux_facture_declarable` sur `facture`, tables `declaration` et `declaration_facture` (contraintes nommées du plan 3.4 et 3.5, `REVOKE DELETE, TRUNCATE`, `UPDATE` par colonne).
- Module `tn.kine.declaration` : `domain` (`Declaration`, `DeclarationFacture`, `StatutDeclaration`, deux repositories `Repository` sans accès générique), `service` (`DeclarationService` : créer, lister, lire, bureau, ajouter, retirer ; `ADeclarerService` ; `DeclarationDeFactureImpl` ; classes pures `ReglesDeclarabilite`, `TotauxDeclaration`, `AlerteADeclarer`, `FormatCodeDeclaration` ; `VuesDeclaration`), `api` (`DeclarationController`, `ADeclarerController`).
- Ports : `facturation.service.FacturesPourDeclaration` (lecture, projection des PEC, prédicat de proposition en JPQL dans `FactureRepository.PROPOSABLE`), `facturation.service.DeclarationDeFacture` (garde d'avoir et `FactureRef.declaration`, une seule implémentation), `priseencharge.service.PecPourDeclaration` (lecture et verrou trié des PEC ; `marquerDeposees` est du lot 2).
- `FacturePecService.avoirEnTransaction` : garde `FACTURE_DECLAREE` après `PEC_VERROUILLEE` (sous le verrou de la PEC). `FactureRef.declaration` alimenté sur l'aperçu de facturation (`factureActive`) et sur `Encaissement.factureCnam`.
- `Permission.DECLARATION_GERER` (KINE seulement, par `allOf`), `AuditAction` (`CREATE_DECLARATION`, `LIST_DECLARATION`, `READ_DECLARATION`, `UPDATE_DECLARATION`, `LIST_A_DECLARER`), `TypeRessource.DECLARATION`, `Contraintes` (3 noms), paramètre `seuilAlerteDeclarationJours` (`Cabinet`, `ParametresCabinet`, `ModificationParametres`, `CabinetService`, `CabinetController`).
- Contrat 0.12.0 dans `docs/architecture/openapi.yaml` : lot 1 et lot 2 (le lot 2 marqué `x-livraison: S7a lot 2 ... NON livré`, absent du code, vérifié par test). `ContratOpenApiTest` resserré (chemins et méthodes du lot 1, schémas, énumérations, codes d'erreur, aucune route `delete` ni `patch`, aucune donnée de santé dans les schémas, lot 2 absent du code).

### 17.2 Ordre des verrous réalisé (plan 6)
Ajout = les PEC des factures (projection puis `FOR UPDATE` TRIÉ par identifiant) puis la déclaration `FOR UPDATE`, puis relecture des factures (état validé). Retrait et changement de bureau = déclaration seule. Avoir = PEC puis lecture du lien (sans verrou). Aucun verrou praticien. Ce qui est prouvé, et par quoi : `DeclarationConcurrenceTest` prouve le comportement observable (deux ajouts de la même facture : un seul gagne ; ajout contre avoir : l'un gagne, l'autre voit l'état validé ; ajouts croisés sans interblocage ; ajout contre retrait ; verrou de la PEC pris AVANT celui de la déclaration, la déclaration ne retient pas la PEC ; un retrait, et par effet de bord un ajout et un changement de bureau, attendent un `SELECT ... FOR UPDATE` tenu sur la déclaration : seul le retrait est tué par la suppression de `@Lock(PESSIMISTIC_WRITE)`, l'ajout et le changement de bureau attendent aussi par la clé étrangère ou l'UPDATE). Il ne prouve PAS que les PEC sont verrouillées TRIÉES : les ajouts croisés passent aussi sans tri parce que le verrou de la première PEC sérialise les deux lots. Le tri est prouvé par `PecPourDeclarationTest` (ordre des appels à `findByIdForUpdate` sur des identifiants reçus dans le désordre). `FactureRepository.findPecIds` rend en plus les PEC triées (`order by`), contrôlé par `DeclarationTenantRepositoryTest` mais non décisif (PostgreSQL trie déjà pour le `distinct`). Les règles d'import sont tenues par ArchUnit.

### 17.3 Écarts avec le plan (à signaler)
1. Route du seuil : `PATCH /cabinet/parametres` (existant) et non `PUT` (D-159).
2. `FactureRepository.PROPOSABLE` désigne l'entité `DeclarationFacture` PAR SON NOM dans le JPQL (aucune dépendance de code ; couplage de nom caché ; D-160).
3. `ck_decl_fact_retrait` plus strict que le plan (D-163). `ux_declaration_code` est une CONTRAINTE `UNIQUE` (comme écrit au plan).
4. `ADeclarerItem.autreBureau` toujours faux (D-161). `GET /declarations/{id}/factures-proposees` ne refuse pas une déclaration non BROUILLON (lecture seule).
5. `AuditAction.TRANSITION_DECLARATION` est au contrat, pas dans le code (lot 2). Amendements d'ADR (T0) non écrits (D-165).
6. Tests : les noms du plan 11.1 sont repris, sauf `CoherenceTotauxIT` (`*IT` est ignoré, le pom n'a pas de failsafe) devenu `CoherenceTotauxTest` ; `MigrationLiensTest` et `DeclarationMigrationTest` séparés ; ajout de `DeclarationTenantRepositoryTest` (double ceinture du tenant), `DetailRequetesConstantesTest` (requêtes constantes, D-166), `ModeEssaiDeclarationTest`, `FactureRefDeclarationTest`.
7. Tests existants modifiés : `ContratOpenApiTest` (version 0.12.0, tests S7a), `ArchitectureTest` (7 règles S7a, R6 et décimaux étendus), `ReglesArchitecture.MODULES` (+ `declaration`), `PremiersPasServiceTest` (constructeur de `ParametresCabinet`), `FacturePecTestBase` rendue `public` (pour la réutiliser depuis `tn.kine.declaration`).
8. Aucune déclaration de démonstration (plan 8) : rien dans `demo`.

### 17.4 Non fait (lot 2 et front)
Confirmer (code DEC, `Numerotation` type `DECLARATION`), déposer (`marquerDeposees`, `ReglesPec.deposable`, `PriseEnCharge.deposer`), terminer, machine d'états sur 16 couples, impressions en lot et mémoires, route `fichier`, `OrdreDesVerrousTest` complet du plan (la partie ajout est faite), tout le front (`features/declaration`, menu, catalogue de déblocage, étape « Déclaration » du stepper, champ du seuil dans Paramètres, mocks) et les e2e (E1, E2).

### 17.5 Mutations (sur le code de production, avec restauration vérifiée par `cmp`) : 11 mutants, 11 tués
| Mutant | Où | Tests qui le tuent |
|---|---|---|
| M1 filtre `cabinet_id` : `@TenantId` retiré de `Declaration` et `findByIdAndCabinetId` sans filtre | `Declaration`, `DeclarationRepository` | `DeclarationTenantRepositoryTest`, `DeclarationIsolationTest` (4 échecs sur 8) |
| M2a garde d'essai du service : la raison `ESSAI` n'est plus rendue | `ReglesDeclarabilite` | `ReglesDeclarabiliteTest`, `AjoutFacturesApiTest` (6 échecs) |
| M2b garde d'essai de la requête de proposition : `f.essai = false` retiré | `FactureRepository.PROPOSABLE` | `ProposablesCoherenceTest`, `ADeclarerApiTest`, `ModeEssaiDeclarationTest` (5 échecs) |
| M3 garde d'avoir sur facture déclarée neutralisée | `FacturePecService` | `AvoirFactureDeclareeTest`, `FactureRefDeclarationTest` (2 échecs) |
| M4a TVA recalculée sur le total au lieu de la somme | `TotauxDeclaration` | `TotauxDeclarationTest`, `CoherenceTotauxTest`, `AjoutFacturesApiTest` (6 échecs) |
| M4b total TTC = somme des HT | `TotauxDeclaration` | idem (6 échecs) |
| M5a borne portée à 201 | `DeclarationService` | `AjoutFacturesApiTest` (2 échecs) |
| M5b borne exclusive (`>=` au lieu de `>`) | `DeclarationService` | `AjoutFacturesApiTest` (1 échec) |
| M6 ordre des verrous inversé (déclaration avant PEC) | `DeclarationService.ajouterEnTransaction` | `DeclarationConcurrenceTest.l_ajout_prend_le_verrou_de_la_pec_avant_celui_de_la_declaration...` (« could not obtain lock on row in relation declaration ») |
| M7 `bureauCompatible` toujours vrai | `ReglesDeclarabilite` | `ReglesDeclarabiliteTest`, `AjoutFacturesApiTest` (3 échecs) |
| M8 retrait sans effet (le lien n'est pas marqué retiré) | `DeclarationService.retirer` | `RetraitApiTest`, `AvoirFactureDeclareeTest` (8 échecs et 1 erreur) |

Mutant équivalent non tenté : retirer SEULEMENT la condition `cabinetId = :cabinetId` d'une requête sans toucher `@TenantId` (la double ceinture d'ADR-002 garde l'isolation : M1 retire les deux).

### 17.6 Tests et résultat
- `mvn test` COMPLET sur la branche (état final) : **1659 tests, 0 échec, 0 erreur, 0 ignoré, BUILD SUCCESS** (avant S7a : 1463). +196 : 183 tests dans `tn.kine.declaration` (23 classes, dont 4 purs), 5 dans `ContratOpenApiTest`, 7 règles ArchUnit ajoutées à `ArchitectureTest` (49 règles au total), 1 ligne de la matrice `PermissionsTest`. `mvn verify` NON lancé : le repackage écraserait `target/kine-backend-0.1.0-SNAPSHOT.jar`, utilisé par le back de la pile du CEO (jar verrouillé) ; le pom n'a pas de failsafe, donc `verify` n'ajoute que ce repackage : à faire par le testeur.
- ROUGE démontré AVANT le code, par tranche : T1 (75 tests lancés, 18 ÉCHECS et 56 ERREURS : 404 sur les routes absentes, `relation "declaration" does not exist`, `UnsupportedOperationException` des squelettes) ; T2 (44 lancés, 27 échecs : 404 sur `/factures-a-declarer`, champ `seuilAlerteDeclarationJours` absent) ; T3 (84 lancés, 60 échecs et 1 erreur : 404 sur ajout et retrait, `FACTURE_DECLAREE` jamais rendu, `declaration` absent de `FactureRef`). Les sorties sont dans le compte rendu du développeur ; la matrice `PermissionsTest` a elle aussi été rouge (`la_matrice_couvre_toutes_les_permissions`) avant sa ligne.
- Isolation DANS LES DEUX SENS : `DeclarationIsolationTest` (404 identique à un identifiant inconnu pour détail, bureau, propositions, ajout, retrait, lot mêlé ; aucune écriture ; listes et propositions indépendantes ; journal sans identifiant de l'autre) et `DeclarationTenantRepositoryTest` (double ceinture du tenant : même avec le cabinet propriétaire en paramètre, rien sous le tenant de l'autre ni sans tenant).
- Intégrité par la base : `DeclarationMigrationTest` (contraintes nommées, `REVOKE DELETE/TRUNCATE`, `UPDATE` par colonne, cohérence statut et dates, code DEC unique) et `MigrationLiensTest` (la base refuse un lien vers une facture d'essai par la clé composite ET par le CHECK, vers un avoir, vers une facture hors CNAM, entre deux cabinets dans les deux sens, deux liens actifs d'une facture ou d'une PEC ; un retrait garde sa date et son auteur ; une réadjonction crée une NOUVELLE ligne).

## 18. Réalisé (front) : lot 1, tranches T1 à T3, branche `story/s7a-lot1`, NON commité

Détail, comptes, mutations et écarts : `docs/produit/recette-S7a-lot1-front.md`. En bref : écrans `features/declaration/` (liste, « À déclarer », détail, deux boîtes), `core/statuts/statut-declaration.ts`, étape « Déclaration » du stepper de la PEC (kiné seul, `etapes-pec.ts`, `Etapes` intact), catalogue de déblocage (11 codes du plan 7.1), menu « Déclarations » avec pastille, champ du seuil dans Paramètres, mock complet (`?mock=reel`), `npm run test:ci` 143 fichiers / 2115 tests verts, bundle initial 340 849 octets (limite 340 974, rien consigné). Hors lot 1, non fait : confirmer, déposer, terminer, impressions en lot, bouton « Générer fichier », stepper de la déclaration (`etapes-declaration`).
