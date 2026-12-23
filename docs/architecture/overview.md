# Architecture : vue d'ensemble

Version 0.5, 2026-11-20. Entrées : PRD v0.4, `stories.md` v0.4 (réponses de terrain du CEO, à confirmer par la sœur kiné), `questions-ouvertes.md`, `dette-technique.md`, recherche (dont `docs/recherche/ref-bureaux-cnam.md`), code livré de S1. Décisions détaillées : `docs/decisions/ADR-001` à `ADR-026`. Contrat d'API : `openapi.yaml` v0.5 (même dossier). Plans : `plan-S1-auth-roles-audit.md`, `plan-S2-patient-consentement.md` (v0.4), `plan-S3-agenda-series.md` (v0.3), `plan-S4-prise-en-charge.md` (v0.2), `plan-S6a-encaissement-recu.md`. Aucune donnée réelle dans ces documents : exemples et jeux de démo fictifs ; la liste des bureaux CNAM est un référentiel public, pas une donnée de santé.
Changements de la v0.5 : contrat et plan S2 alignés sur le back S2 livré (409 `CONSENTEMENT_DEJA_ACTIF` au lieu d'un remplacement, dernier consentement renvoyé avec `retireLe` après retrait, patient archivé en 404, `version` de la fiche inchangée par le consentement, `numeroPiece` normalisé par le serveur, `READ_PATIENT` à chaque lecture) ; aucune décision d'architecture nouvelle, aucun ADR modifié.
Changements de la v0.4 : référentiels globaux hors cabinet (ADR-026) avec le module `referentiel` et la table `centre_cnam` (migration `V4_1`) ; exception à la règle ArchUnit R2 par paquet et nouvelle règle R10 ; endpoint `GET /referentiels/centres-cnam` ; bureau de dépôt du cabinet consigné comme paramètre de S7a (valeur non figée, QO-31).

## 0. État réel du dépôt et hypothèses dont dépend l'architecture

Le dépôt contient S1 (livrée, back et front) : migration `V1`, paquets `commun` (tenant, erreurs, crypto, sécurité, config), `cabinet`, `utilisateur`, `audit`, `demo`, `onboarding` ; front `core`, `features/auth`, `utilisateurs`, `audit` ; `e2e/` Selenium ; CI back seulement. Aucun paquet `patient`, `rendezvous`, `priseencharge`, `facturation`, `referentiel`. S2, S3, S4 et S6a sont à coder (plans ci-dessus).

| Sujet | Statut | Effet sur l'architecture |
|---|---|---|
| H8 hébergement, INPDP, consentement | NON validé juridiquement | ADR-003 conditionnel ; données fictives seules ; porte G-DATA avant donnée réelle |
| H11 rôle secrétaire | provisoire (la sœur travaille seule, QO-17) | Matrice centralisée (ADR-005), une ligne par changement |
| QO-15 champs de la fiche | RÉPONDUE [C] | Pièce CIN ou passeport chiffrée, prescripteur ou pathologie ; affiliation facultative (ADR-021) |
| QO-38 patients hors CNAM | PARTIELLE [C] | Aucune story hors S4 et S7 ne suppose une PEC ; reçu ou facture hors CNAM : ISOLÉ et BLOQUÉ (plan S6a section 0) |
| QO-13 durée de créneau | RÉPONDUE [C] | Durée par défaut, par série, par séance ; `fin` seule vérité (ADR-022) |
| QO-35 sens de « Confirmée » | RÉPONDUE [C] | Validation interne ; ADR-018 amendé ; S4 débloquée |
| QO-30 TVA 7 % | RÉPONDUE [C] | Paramètre du cabinet, 7 % par défaut (ADR-017 amendé) ; validation comptable = gate de mise en production |
| QO-26 dépôt sur clé USB | RÉPONDUE [C] | S7b Must ; format derrière une interface (ADR-019) ; impressions secondaires (ADR-023) |
| H2, H3, H14, H19 process CNAM | partiellement validé | S4 codable ; S6b, S7a, S7b restent bloquées |
| H15, H17 TVA, numérotation | NON validé par un comptable | Mécanisme sans trou (ADR-016) ; taux paramétrable |
| H21 format de fichier | AUCUNE spécification | Interface isolée, désactivée par drapeau (ADR-019) |
| H10 PC, connexion fiable | CONFIRMÉE [C] | Web, PC d'abord ; pas de hors-ligne |
| Liste des bureaux CNAM (57) | OBSERVÉE [O] dans un export d'un concurrent, NON officielle, à valider (CNAM ou sœur) ; une anomalie de doublon (Hammamet 30 / Tataouine 73) | Référentiel global en lecture seule chargé par migration, avertissement et non blocage sur code inconnu (ADR-026) |
| H18 bureau d'en-tête = bureau de dépôt du cabinet, bureau de ligne = bureau de l'assuré | [D], recoupement structurel favorable, NON confirmé (QO-31) | Paramètre du cabinet côté S7a, valeur non figée (section 3 prospective) |
| S5 (compte-rendu, bilan) | PROPOSÉ hors MVP, décision du CEO en attente | Aucun effet sur S2 à S6a |

## 1. Structure du projet
```
kine-saas/
  backend/                      Maven, Java 21, Spring Boot 3
    src/main/java/tn/kine/
      KineApplication.java
      commun/                   tenant, erreurs (problem+json, ConflitAvecDetails), Clock, Millimes,
                                crypto (AesGcmCipher v2 + convertisseurs par colonne, Hmac), numerotation (S6a, ADR-016),
                                securite (filtres, CSRF, session), config
      cabinet/                  Cabinet + paramètres (durée par défaut S3 ; TVA et tarif par défaut S6a) ; api : /cabinet/parametres
      utilisateur/              Utilisateur, Role, Permission, auth ; (S3) Praticiens, PraticienResolver, GET /praticiens
      audit/                    AuditService, ports NomsUtilisateurs, NomsPatients, FuseauCabinet ; AuditLog
      referentiel/              Données de référence GLOBALES en lecture seule : CentreCnam, CentreCnamService, GET /referentiels/centres-cnam   (S4, ADR-026)
      patient/                  Patient, Consentement, recherche, doublons, PatientResumeLecture, PatientNoms      (S2)
      rendezvous/               SerieSeances, RendezVous, conflits, ports ControleAccord, ResumesPec, GardeStatutSeance (S3, S4, S6a)
      priseencharge/            PEC : accord, cycle, compteurs, implémente ControleAccord et ResumesPec ; nomme le bureau par referentiel.service   (S4)
      facturation/              encaissement, paiement, reçu, caisse (S6a) ; facture CNAM d'une PEC, mémoire de séances (S6b ; lots 1 et 2 livrés : mémoire, aperçu, génération, séances liées, gardes, avoir)
      declaration/              déclaration, remboursement, fichier (port ADR-019)                                       (S7a, S7b)
      demo/ onboarding/         profils d'exploitation ; chargeurs de démo par module (PatientDemo, AgendaDemo, PecDemo, EncaissementDemo)
    src/main/resources/db/migration/       Flyway V1 (livré), V2 S2, V3 S3, V4 S4, V4_1 référentiel centres CNAM, V4_2 jours fériés, V5 S6a (paramètres, mode essai, compteurs, encaissement, facture ; GELÉE), V5_1 S6a (paiement_patient, recu), V6 S6b lot 2 (facture CNAM : colonnes PEC sur `facture`, `facture_seance` ; LIVRÉE, additive)
    src/test/java/...           miroir des packages, AbstractIntegrationTest, AbstractApiTest (deux cabinets)
  frontend/                     Angular, standalone, signals, Material (ADR-011) ; shared/bureau-cnam (sélecteur et pipe, S4)
  e2e/                          Maven, Selenium, JUnit 5, Page Objects
  deploy/                       docker-compose.yml, Caddyfile, RUNBOOK.md, scripts de sauvegarde
  docs/
```
Règles : ADR-001 (dépendances entre modules par `service` uniquement, test ArchUnit). Les inversions de dépendance passent par des ports définis par le module appelant, implémentés par le module qui détient la donnée : `NomsPatients` et `FuseauCabinet` (dans `audit`), `ControleAccord`, `ResumesPec`, `GardeStatutSeance` (dans `rendezvous`). Pas de `@ConditionalOnMissingBean` pour fournir un port par défaut (ordre de configuration fragile) : on supprime la valeur par défaut quand l'implémentation arrive.

### Déploiement cible
Un reverse proxy (Caddy) : TLS, HSTS, limitation de débit sur `/api/v1/auth/login` (réponse 429), sert les fichiers statiques Angular et proxifie `/api` vers Spring Boot (même origine, pas de CORS). PostgreSQL sur volume chiffré. Hébergement : ADR-003. Sauvegardes et environnements : ADR-013. Pas de Kubernetes.

## 2. Modules et responsabilités
| Module | Responsabilité | Dépend de (par `service` ou port) |
|---|---|---|
| commun | Tenant, erreurs, chiffrement, numérotation, utilitaires | rien |
| cabinet | Cabinet (tenant), fuseau, paramètres (durée, TVA, tarif par défaut) ; plus tard bureau de dépôt (S7a) | commun, audit (service d'audit seulement), referentiel (S7a, validation du bureau) |
| utilisateur | Comptes, rôles, login, session, verrouillage, mot de passe, praticiens | cabinet, audit |
| audit | Journal en ajout seul, consultation, libellés (ports) | commun |
| referentiel (S4, ADR-026) | Données de référence publiques, globales (hors cabinet), lecture seule, chargées par migration : centres CNAM | commun seulement |
| patient | Fiche, consentement, recherche, doublons, résumé pour PEC et agenda | audit |
| rendezvous | Séries, rendez-vous, durée variable, statuts, conflits par praticien | patient (résumé), utilisateur (port Praticiens), audit |
| priseencharge (S4) | PEC, accord, cycle, compteurs ; implémente `ControleAccord` et `ResumesPec` ; nom et avertissement du bureau CNAM | patient (résumé), rendezvous (lecture des compteurs bruts), utilisateur, audit, referentiel (service) |
| facturation (S6a, S6b) | Encaissements, paiements, reçus, caisse ; factures de séance et de PEC ; mémoire de séances ; base `BaseFacturePec` (PART_CNAM, un seul @Bean) | priseencharge (`PecLecture` seule : tarif, accord, compteurs), patient, utilisateur (`Praticiens`), rendezvous (lecture), cabinet (paramètres), commun (numérotation) |
| declaration (S7a, S7b) | Déclaration, remboursement, fichier | facturation, priseencharge, utilisateur, cabinet (bureau de dépôt), referentiel |
Dépendances interdites (ArchUnit) : `rendezvous` vers `priseencharge`, `facturation` et `referentiel` ; `audit` vers `cabinet` ; `commun` vers n'importe quel module ; `referentiel` vers tout module sauf `commun` ; aucun module n'importe l'entité ni le repository de `referentiel` (seulement `referentiel.service`).

## 3. Modèle de données

Conventions : clés `UUID` générées par l'application ; `cabinet_id UUID NOT NULL` partout sauf `cabinet` ET sauf les tables de référence globales du paquet `referentiel` (ADR-026) ; `created_at`, `updated_at` `timestamptz` ; `version BIGINT` pour le verrou optimiste ; noms français, snake_case ; montants `*_millimes BIGINT` ; énumérations en `VARCHAR` avec `CHECK` ; clés étrangères COMPOSITES `(x_id, cabinet_id)` vers les tables parentes (ADR-020 : une ligne ne peut jamais viser une ressource d'un autre cabinet) ; chaque migration accorde explicitement ses droits au rôle applicatif (pas de DELETE sauf besoin avéré ; SELECT seul pour les tables de référence).

### Livré (S1, V1)
```
cabinet(id, nom, fuseau, actif, created_at)
utilisateur(id, cabinet_id FK, email UNIQUE global (lower), nom, prenom, mot_de_passe_hash, role CHECK(KINE|SECRETAIRE), actif,
  doit_changer_mdp, tentatives_echec, verrouille_jusqu_a, mfa_actif, mfa_secret_chiffre, derniere_connexion, created_at, updated_at, version)
audit_log(id, cabinet_id, utilisateur_id (sans FK), action, ressource_type, ressource_id, patient_id, occurred_at, ip, request_id, details jsonb)  -- INSERT/SELECT seulement
spring_session, spring_session_attributes
```

### Planifié (non codé)
```
-- V2 (S2)
utilisateur + UNIQUE (id, cabinet_id)
patient(id, cabinet_id, nom, prenom, date_naissance NULL, telephone NOT NULL, adresse NULL,
  type_piece CHECK(CIN|PASSEPORT) NULL, numero_piece_chiffre NULL, piece_bidx NULL,            -- ensemble ou aucun (CHECK)
  numero_affiliation_chiffre NULL, affiliation_bidx NULL, type_assure CHECK(ASSURE_PRINCIPAL|AYANT_DROIT) NULL,   -- FACULTATIFS, valeur PAR DÉFAUT
  medecin_prescripteur NULL, pathologie NULL, recherche NOT NULL, archive_le NULL, created_at, updated_at, version,
  UNIQUE (id, cabinet_id))                                                                        -- pas de DELETE
consentement(id, cabinet_id, patient_id, version_texte, recueilli_le, recueilli_par, retire_le NULL, retire_par NULL)  -- ajout seul (UPDATE retire_* seulement)

-- V3 (S3)
cabinet + duree_seance_defaut_minutes INT NOT NULL DEFAULT 30 CHECK (5..480)
serie_seances(id, cabinet_id, patient_id, praticien_id NOT NULL, nombre 1..30, jours_semaine VARCHAR(80), heure_debut, duree_minutes 5..480, date_debut, created_by, created_at)
rendez_vous(id, cabinet_id, patient_id, praticien_id NOT NULL, serie_id NULL, debut, fin, statut CHECK(PLANIFIE|EFFECTUE|ABSENT|ANNULE), created_at, updated_at, version,
  CHECK (fin > debut),
  CONSTRAINT ex_rendez_vous_creneau EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&) WHERE (statut IN ('PLANIFIE','EFFECTUE')),
  UNIQUE (id, cabinet_id), UNIQUE (id, patient_id, cabinet_id))           -- durée = fin - debut, jamais stockée (ADR-022)

-- V4 (S4)
prise_en_charge(id, cabinet_id, patient_id, responsable_id NOT NULL, bureau_cnam VARCHAR(10) (SANS FK vers centre_cnam), annee, numero_ordre, UNIQUE (cabinet_id, bureau_cnam, annee, numero_ordre),
  qualite CHECK(ASSURE|CONJOINT|AUTRE) NULL, affiliation_racine_chiffree NULL, affiliation_cle_chiffree NULL, affiliation_bidx NULL, nom_assure_chiffre NULL,
  nb_prescrites, nb_autorisees DEFAULT 0, statut_accord (EN_ATTENTE|ACCORDEE|REDUITE|REFUSEE), statut_cycle (BROUILLON|CONFIRMEE|DEPOSEE|REMBOURSEE),
  tarif_cnam_millimes NULL, frequence_par_semaine NULL, reference_ordonnance NULL, confirmee_le, confirmee_par, created_at, updated_at, version,
  UNIQUE (id, cabinet_id), UNIQUE (id, patient_id, cabinet_id),
  FK composite (confirmee_par, cabinet_id) -> utilisateur (fk_pec_confirmee_par), CHECK ck_pec_bureau (btrim(bureau_cnam) <> ''))   -- pas de DELETE
GRANT UPDATE (pec_id) ON serie_seances TO <rôle applicatif>   -- droit par colonne (rattachement rétroactif S4-19)
-- ordre global des verrous : praticien -> PEC -> rendez-vous (jamais Praticiens.verrouiller depuis priseencharge, règle ArchUnit)
serie_seances + pec_id NULL ; rendez_vous + pec_id NULL, hors_accord BOOLEAN DEFAULT false
  FK composite (pec_id, patient_id, cabinet_id) -> prise_en_charge ; CHECK (NOT hors_accord OR (statut = 'EFFECTUE' AND pec_id IS NOT NULL))
-- compteurs : calculés par requête groupée, jamais stockés (ADR-024)

-- V4_2 (S3b, ADR-027) : jour_ferie(id, cabinet_id @TenantId, jour DATE, libelle VARCHAR(80), created_by ; UNIQUE (cabinet_id, jour)), table vide, GRANT SELECT/INSERT/DELETE (DELETE physique audité, sur cette seule table)

-- V4_1 (S4, ADR-026) : donnée de référence GLOBALE, sans cabinet_id, SELECT seul pour le rôle applicatif
centre_cnam(code CHAR(2) PRIMARY KEY CHECK (code ~ '^[0-9]{2}$'), nom VARCHAR(80) NOT NULL, code_postal VARCHAR(10) NULL,
  actif BOOLEAN NOT NULL DEFAULT TRUE, source VARCHAR(60) NOT NULL, verifie_officiellement BOOLEAN NOT NULL DEFAULT FALSE)
  -- 57 lignes issues de docs/recherche/ref-bureaux-cnam.md (observé, non officiel, à valider) ; ni fax ni téléphone ;
  -- correction = nouvelle migration, jamais de mise à jour manuelle ni de suppression (on désactive)

-- V5 (S6a, T1 à T3, FIGÉE depuis le commit du lot 1)
cabinet + taux_tva_bp INT NOT NULL DEFAULT 700 CHECK (0..10000), tarif_seance_defaut_millimes NULL CHECK (1..100000000), identifiant_fiscal NULL, adresse NULL
validation_facturation(cabinet_id PK, confirmee_le, reference)           -- SELECT seulement pour le rôle applicatif : absente = MODE ESSAI (ADR-028)
compteur_numerotation(cabinet_id, type CHECK(FACTURE|FACTURE_ESSAI|RECU|DECLARATION), cle, dernier_numero, PK (cabinet_id, type, cle))   -- ADR-016
encaissement(id, cabinet_id, rendez_vous_id UNIQUE, patient_id, pec_id NULL, hors_accord, tarif_total_millimes, part_cnam_millimes, reste_a_charge_millimes,
  statut CHECK(OUVERTE|ABANDONNEE), created_at, updated_at, version)                               -- instantané figé (ADR-025)
facture(id, cabinet_id, type CHECK(FACTURE|AVOIR), essai, annee, numero, date_emission, patient_id, encaissement_id, facture_origine_id NULL, statut CHECK(EMISE|ANNULEE),
  motif_avoir NULL (liste fermée), taux_tva_bp, total_ttc/ht/tva_millimes, date_prestation, client_nom, emetteur_*, cree_par, created_at,
  UNIQUE (cabinet_id, essai, annee, numero))                                                       -- INSERT/SELECT, UPDATE (statut) seulement (ADR-028)
-- V5_1 (S6a, T4)
paiement_patient(id, cabinet_id, encaissement_id, type CHECK(PAIEMENT|ANNULATION), montant_millimes > 0, mode CHECK(ESPECES|CHEQUE|VIREMENT),
  date_paiement, annule_paiement_id NULL UNIQUE (FK composite vers la MÊME créance), cree_par, created_at)   -- INSERT/SELECT seulement
recu(id, cabinet_id, paiement_id UNIQUE, annee, numero, statut CHECK(EMIS|ANNULE), created_at, UNIQUE (cabinet_id, annee, numero))  -- UPDATE (statut) seulement ; pas de taux de TVA (le reçu n'est pas un document fiscal, D10)
```
Relations : cabinet 1-N de toutes les tables SAUF `centre_cnam` (globale) ; patient 1-N consentement, serie_seances, rendez_vous, prise_en_charge, encaissement ; serie_seances 1-N rendez_vous ; prise_en_charge 1-N rendez_vous (rattachés) ; rendez_vous 0-1 encaissement ; encaissement 1-N paiement_patient ; paiement_patient 0-1 recu ; utilisateur (KINE = praticien) 1-N serie_seances, rendez_vous, prise_en_charge (responsable). Lien « mou » sans clé étrangère : `prise_en_charge.bureau_cnam` désigne (par valeur) `centre_cnam.code` ; un code absent AVERTIT sans bloquer (liste non officielle, ADR-026).

Index principaux : `utilisateur(lower(email))` unique ; `patient(cabinet_id, nom, prenom)`, `(cabinet_id, piece_bidx)`, `(cabinet_id, affiliation_bidx)` ; `rendez_vous(cabinet_id, debut)`, `(cabinet_id, praticien_id, debut)`, `(pec_id, statut)` ; `paiement_patient(cabinet_id, date_paiement)` ; `audit_log(cabinet_id, occurred_at)`, `(cabinet_id, patient_id)` ; `centre_cnam(code)` par sa clé primaire (57 lignes, aucun autre index).

### Prospective (INDICATIF, bloqué ou hors MVP) : S5, S7a, S7b
```
-- S5 (proposé hors MVP)
compte_rendu_seance(rendez_vous_id UNIQUE, eva 0..10, notes, techniques), bilan(patient_id, pec_id NULL, type INITIAL|FINAL, eva, notes)
-- S6b : REMPLACÉ par la migration V6 (plan S6b section 2, ADR-029), livrée au lot 2 ; V5 et V5_1 intactes. Écarts : colonne `facture_seance.rang`, clé composite de la ligne vers (facture, patient, cabinet), `ux_facture_id_patient_cabinet`
-- V6 (lot 2, PRÉVUE) : facture + pec_id, praticien_id, praticien_nom, pec_code, base, nb_seances, dates de PEC ; encaissement_id et date_prestation NULLABLES ; ck_facture_cible ;
--   ux_facture_pec_active (pec_id) WHERE type='FACTURE' AND statut='EMISE' ; facture_seance(facture_id, rendez_vous_id, date_seance, montant_ttc_millimes, liberee,
--   ux_facture_seance_active (rendez_vous_id) WHERE NOT liberee) ; droits : UPDATE (statut) sur facture, UPDATE (liberee) sur facture_seance, aucun DELETE
-- hors S6b : cabinet + seuil_alerte_declaration_jours, seuil_retard_paiement_jours
-- S7a (BLOQUÉ, palier minimal : regroupement manuel)
cabinet + bureau_depot_cnam VARCHAR(10) NULL      -- bureau de dépôt du cabinet, en-tête de déclaration ; VALEUR NON FIGÉE (QO-31) ;
                                                  -- choisi dans centre_cnam (même sélecteur), validé par avertissement ; ajouté par la migration de S7a
                                                  -- (si la réponse est « un bureau de dépôt par praticien » : colonne additive sur utilisateur, ADR-020 point 7)
declaration(...), declaration_facture(declaration_id, facture_id UNIQUE), remboursement_cnam(...) ajout seul, utilisateur + identifiant_prestataire_chiffre NULL
-- S7b (BLOQUÉ)
export_declaration(id, cabinet_id, declaration_id, format_id, genere_par, genere_le, sha256, nb_lignes)   -- ADR-019, jamais le fichier
```
Flux : Patient -> PEC (accord, cycle) -> séances EFFECTUE rattachées -> Facture (S6b) -> Déclaration (S7a) -> fichier (S7b) -> dépôt -> remboursement(s). Encaissement patient (S6a) : séance EFFECTUE -> créance figée -> paiements -> reçus, indépendant de la chaîne CNAM et valable pour un patient sans PEC. Interfaces déjà décidées : `priseencharge` expose `marquerDeposee(ids)` et `marquerRemboursee(...)` à `declaration` (aucun `PATCH` libre du cycle, ADR-018) ; `facturation` consomme une vue de la PEC (tarif, code, affiliation) ; `GenerateurFichierDeclaration` ne connaît que `DeclarationPourFichier` (ADR-019), qui porte des CODES de bureau, jamais leur nom.

## 4. Sécurité
- Authentification et sessions : ADR-004. Rôles et permissions : ADR-005 (amendement v0.3 : `CABINET_PARAMETRER`). Isolation : ADR-002. Audit : ADR-006 (amendement v0.3). Chiffrement : ADR-007 et **ADR-021 (AAD obligatoire par colonne)**. Hébergement : ADR-003. Référentiels globaux : ADR-026.
- Livré et à garder : session cookie `SESSION` (HttpOnly, Secure, SameSite=Strict, durée absolue 12 h), CSRF cookie `XSRF-TOKEN` + en-tête `X-XSRF-TOKEN` (login exempté), filtre « mot de passe à changer », 401 générique `IDENTIFIANTS_INVALIDES`, verrouillage 5 échecs / 15 min.
- Autres mesures : en-têtes de sécurité (CSP stricte sans CDN, X-Content-Type-Options, frame-ancestors none), `Cache-Control: no-store`, validation d'entrée stricte, requêtes paramétrées, pas de PII dans les logs (logs JSON avec `request_id`, `cabinet_id`, `utilisateur_id`), dépendances scannées en CI, secrets hors dépôt.
- Isolation, défense en profondeur : `@TenantId` sur chaque entité métier (règle ArchUnit R2), clés étrangères composites, 404 identique pour tout objet d'un autre cabinet, matrice d'isolation testée par story et dans les deux sens, index aveugle différent par cabinet (ADR-021). **Exceptions à `@TenantId`, par paquet : `cabinet`, `utilisateur`, `audit` (ADR-002) et `referentiel` (ADR-026). Le paquet `referentiel` est protégé autrement : entités `@Immutable`, repositories en lecture seule (règle ArchUnit R10), SELECT seul pour le rôle applicatif, aucune donnée propre à un cabinet. Tout nouveau paquet dispensé de `@TenantId` exige un ADR.**
- Garde-fous automatiques à poser AVANT S2 (section 11, B1) : `@PreAuthorize` sur chaque méthode de contrôleur, `@TenantId` sur chaque entité, aucune requête native hors `commun.numerotation`, dépendances entre modules.
- Aucune inscription publique ; comptes créés par le kiné (S1) ; premier cabinet par commande d'administration (ADR-004).

## 5. i18n et RTL
ADR-010 : ngx-translate, `fr.json` et `ar.json` (`public/i18n`), propriétés CSS logiques, `dir` sur `<html>`, locales `fr-TN` et `ar-TN`, chiffres latins, erreurs d'API par code stable traduit côté front (`error.<code>`). Le repli « patient indisponible » du journal est une clé du front (`audit.patient_indisponible`). Les documents imprimables (reçu) sont rendus par le navigateur donc RTL gratuit (ADR-023). Dates et heures affichées dans le fuseau du cabinet (dette E-7 avant S3). Bouton AR masqué tant que `ar.json` n'est pas traduit (M-6). Les noms de bureaux CNAM viennent de l'API (noms propres, non traduits) ; ils s'affichent dans un élément `<bdi>` pour ne pas casser l'ordre en RTL ; un nom arabe serait une colonne additive du référentiel.

## 6. Conventions d'API
ADR-008 (et amendements). Contrat : `openapi.yaml`. Résumé : `/api/v1`, DTO en records, problem+json avec extensions (`ConflitAvecDetails`), pagination `page/size` (sauf listes bornées déclarées : `/praticiens`, `/referentiels/centres-cnam`), 404 pour toute ressource hors cabinet, CSRF et cookie de session, `GET /config` public, montants en millimes entiers, taux en points de base. Les ressources de référence se lisent sous `/referentiels/...`, en GET seulement. Le test de contrat (`ContratOpenApiTest`) est étendu à chaque story (préfixes de chemins et schémas de la story) dans la même PR ; toute valeur YAML contenant « : » est entre guillemets.

## 7. Chiffrement et sauvegardes (résumé)
TLS partout, volume chiffré, AES-256-GCM applicatif v2 avec AAD par colonne sur n° de pièce, affiliation (patient et PEC), nom de l'assuré, identifiant prestataire, secret TOTP ; index aveugle HMAC par cabinet et domaine ; clés hors base ; contrôle de cohérence index/chiffré (ADR-021). Pathologie et prescripteur en clair en base en attendant l'avis juridique. Le référentiel des centres CNAM n'est pas chiffré (donnée publique). Sauvegardes `pg_dump` quotidiennes chiffrées, restauration testée mensuellement, RPO 24 h (ADR-013) ; attention aux numéros légaux après restauration (ADR-016).

## 8. Ordre de réalisation recommandé (back et front en parallèle sur le contrat)
1. Dette bloquante avant S2 (section 11) : B2 (AAD), B1 (ArchUnit), B3 (clés de démo), en parallèle de l'ajout du job `npm test` à la CI.
2. S2 : back et front en parallèle sur `openapi.yaml` (le front code contre le mock étendu) ; amendement du journal (S1-8 à S1-10) livré avec S2.
3. S3 : prérequis E-7 (fuseau) ; `ContrainteCreneauTest` en premier ; back et front en parallèle.
4. S4 (après S3) : le référentiel des centres CNAM (`V4_1`, module `referentiel`, règle R10) est la première tâche et peut avancer en parallèle de S3 une fois B1 posé ; puis S6a (après S4 pour la part CNAM ; le front de S6a peut démarrer dès que le contrat est figé).
5. Pendant ce temps, sans code : réponses de la sœur (QO-25, 27, 29, 31, 42, 43..., et « la liste des bureaux CNAM est-elle complète et à jour ? »), avis comptable (TVA, numérotation, hors CNAM), fichier de référence anonymisé (QO-40) pour débloquer S6b, S7a, S7b ; S1b (MFA) avant toute donnée réelle ; G-DATA (ADR-003).
6. S6b, S7a, S7b : plans à écrire quand leurs questions bloquantes sont levées ; le plan S7a reprendra le bureau de dépôt du cabinet (section 3 prospective, plan S4 section 13).

## 9. Interfaces entre modules (déjà décidées pour éviter les cycles)
- `rendezvous` -> port `ControleAccord` (`verifier(pecId, patientId, nouveauStatut)` : OK, SANS_ACCORD, HORS_ACCORD) implémenté par `priseencharge` ; port `ResumesPec` (pastille de l'agenda, par lot) ; port `GardeStatutSeance` implémenté par `facturation` ; `priseencharge` lit les compteurs bruts par `RendezVousLecture`.
- `audit` -> ports `NomsUtilisateurs`, `NomsPatients`, `FuseauCabinet`.
- `facturation` -> `PecLecture` (tarif CNAM, cycle, accord, compteurs ; types imbriqués `CyclePec`, `AccordPec`, `PecPourFacturation`), `RendezVousLecture`, paramètres du cabinet.
- S6b (ADR-029) : `GardeStatutSeance` gagne `verifierDetacherDePec` (livré, lot 2) ; nouveau port `GardePecFacturee` défini dans `priseencharge.service`, implémenté par `facturation` (une seule implémentation, `priseencharge` n'importe rien de `facturation`) ; `BaseFacturePec` (interface, une implémentation `BaseFacturePartCnam`, choisie par un seul @Bean `ConfigurationFacturePec`).
- `referentiel.service.CentreCnamService` (lecture seule : `lister()`, `nomsParCodes(codes)`, `existe(code)`) : appelé par `priseencharge` (nom et avertissement du bureau d'une PEC) et plus tard par `cabinet` ou `declaration` (bureau de dépôt). Aucun module n'importe l'entité ni le repository.
- Invariants à tester dès qu'ils existent : isolation par cabinet sur chaque nouvelle table (sauf les tables de référence globales, testées en lecture seule) ; audit de chaque lecture et écriture de PEC, d'encaissement, de reçu (ADR-006) avec `patient_id` renseigné ; permissions selon la matrice (ADR-005) ; somme des lignes égale au total ; numéros sans trou ; aucun `double` ni `BigDecimal` dans `facturation` et `declaration` ; aucune écriture UPDATE ou DELETE sur `paiement_patient` ; aucune écriture applicative sur `centre_cnam`.

## 10. Ce qui dépend d'une réponse (et de qui)
| Décision d'architecture | Réponse attendue |
|---|---|
| Portée de la numérotation (cabinet ou praticien) | QO-37, QO-29 (comptable) |
| Régime de la TVA, validation du 7 % | comptable (gate de mise en production) |
| Base de la facture (part CNAM ou total) | QO-42 |
| Reçu ou facture hors CNAM, avec ou sans TVA | QO-38 (isolé dans `PolitiqueDocumentPatient`) |
| Regroupement des déclarations, bureau d'en-tête (bureau de dépôt du cabinet : paramètre de S7a, valeur non figée) | QO-43, QO-31 |
| Prestataire par praticien | QO-37 |
| Format et unité du total d'en-tête du fichier | QO-25, QO-27, QO-40 |
| PEC contre prestation | QO-34 |
| Composition du n° d'assuré (racine + clé) | QO-32 |
| Liste des bureaux CNAM complète et à jour ; source officielle ; code postal de Hammamet (30) et de Tataouine (73) | la sœur kiné ou la CNAM (correction par migration, sans effet sur le schéma) |

## 11. Dette à solder avant S2 (et ce qui peut attendre)

Base : `dette-technique.md` (classement du PO) et `revue-S1.md`. Efforts estimés en jours d'un développeur backend, hors imprévus. Constat : aucune colonne chiffrée n'est écrite par le code livré (`AesGcmConverter` n'est utilisé par aucune entité), donc modifier le format de chiffrement coûte aujourd'hui une demi-journée et coûtera une migration de rechiffrement après la première donnée.

### 11.1 BLOQUANT pour le code de S2 (à faire dans cet ordre)
| # | Élément | Contenu précis | Effort | Pourquoi bloquant |
|---|---|---|---|---|
| B2 | Décision AAD et mise en oeuvre (D-8) | **Décision : AAD OBLIGATOIRE pour toutes les colonnes chiffrées, présentes et futures** (ADR-021). `AesGcmCipher.chiffrer(clair, contexte)` ; format `v2` ; `v1` supprimé après vérification `count(*) ... like 'v1:%' = 0` ; `ChampChiffreConverter` + sous-classes par colonne ; `AesGcmConverter` supprimé ; `CryptoTest` mis à jour ; test `ConverterJpaTest` (entité sonde, migration de test V9001) | 0,5 j | Après la première donnée, un changement de format exige un job de rechiffrement. S2 écrit les premières colonnes |
| B1 | Règles ArchUnit (M-7, version réduite utile à S2) | (R1) toute méthode publique d'un `@RestController` hors `AuthController` et `ConfigController` porte `@PreAuthorize` ; (R2) toute `@Entity` hors des paquets `cabinet`, `utilisateur`, `audit` porte un champ `@TenantId` (**amendée par ADR-026 : le paquet `referentiel` s'ajoute à la liste des paquets dispensés, au moment de S4 ; avant S4 il n'existe pas**) ; (R3) aucun appel à `createNativeQuery` ni `JdbcTemplate` dans `main` hors `commun.numerotation` (exception créée par S6a) ; (R4) règles de dépendance des modules `patient`, `rendezvous`, `priseencharge`, `facturation` et `commun` ne dépendant d'aucun module ; (R5) un `@Convert` ne vise qu'une sous-classe de `ChampChiffreConverter` ; (R10, ajoutée par ADR-026 avec S4) dans `referentiel`, entités `@Immutable`, repositories étendant `Repository` sans `save*`, `delete*` ni `@Modifying`, aucun import du repository ni de l'entité hors du paquet | 0,5 j (R1 à R5) ; R6 : 0,25 j dans S4 | S2 introduit les premiers contrôleurs et les premières entités `@TenantId` sur des données de santé : un `@PreAuthorize` ou un `@TenantId` oublié est une fuite. Les garde-fous doivent exister avant le code qu'ils gardent |
| B3 | Clés de chiffrement fictives STABLES pour le profil `demo` (part de D-5) | `application-demo.yml` : `DATA_KEY_V1` et `BIDX_KEY_V1` fictives, jamais utilisables en production (le profil `demo` refuse de démarrer si `kine.env` vaut prod) ; documenter dans le runbook | 0,25 j | Le chargement de démo de S2 écrit des champs chiffrés ; avec les clés éphémères actuelles, une base de démo persistante devient illisible au redémarrage |
Total bloquant : environ 1,25 j. Ordre : B2 (indépendante, décidée) puis B1 puis B3, B1 et B3 en parallèle possible.
Dans S2 lui-même (pas de la dette) : tâche 1 = `Hmac` (cabinet, domaine, normalisation des tirets et barres) 0,25 j ; `ConflitAvecDetails` 0,25 j ; retrait de `NomsPatientsParDefaut` ; tests A-1 à A-4 (isolation des patients, critères S1-8 à S1-10).

### 11.2 À faire AVANT DE CLORE S2 (pas avant de commencer)
| # | Élément | Effort | Pourquoi |
|---|---|---|---|
| M-3a | Job CI front : `npm ci && npm test` (`.github/workflows/ci.yml`, ligne « frontend » en commentaire) | 0,25 j | Règle CLAUDE.md « `mvn verify` et `npm test` avant de dire que c'est fini » ; S2 ajoute beaucoup de code front. Les e2e en CI (E-4) peuvent attendre l'exposition publique ; le testeur les exécute en local par `e2e/scripts/stack.sh` |
| T-1 | Extension du test de contrat à `/patients` et schémas S2 (et à chaque story suivante) | dans S2 | Règle ADR-008 |
| A-6b | Retrait de `JpaSpecificationExecutor` de `AuditLogRepository` et interdiction de `CrudRepository` pour `audit` et `utilisateur` | 0,25 j | S2 modifie `AuditService.consulter` (filtre `patientId`) : à faire dans cette modification |

### 11.3 PEUT ATTENDRE (avec son seuil)
| Seuil | Éléments | Effort indicatif |
|---|---|---|
| Avant S3 | E-7 : dates et heures dans le fuseau du cabinet (`FormatDatePipe` actuel utilise le fuseau du navigateur), source = `GET /cabinet/parametres` ; permission `CABINET_PARAMETRER` ; port `FuseauCabinet` | 0,5 j + 0,25 j |
| Avant S6a | Rien de plus : la numérotation (`commun/numerotation`) est créée par S6a | - |
| Avant donnée réelle | D-1 S1b MFA (prérequis absolu), D-5 refuser l'absence de `KINE_ENV`, D-2 M-4, D-3 M-5 (job Flyway séparé), D-6, D-7, D-4, D-11 ; avis juridique d'hébergement (G-DATA) ; validation comptable de la TVA avant la première vraie facture | MFA 2 à 3 j ; D-5 0,25 j ; D-2 0,5 j ; D-3 1 j ; le reste 0,5 j |
| Avant exposition publique | E-1 limitation de débit, E-2 en-têtes du SPA, E-3 recette derrière Caddy, E-4 e2e en CI, E-5, E-8 | 4 à 5 j au total |
| Au fil de l'eau | D-9, D-10, E-6, E-9 à E-12 (hygiène) | |

## 12. Décisions encore à prendre par le CEO

Une seule décision BLOQUE l'écriture de tests (S4) ; les autres ont une valeur par défaut codée derrière une classe ou une constante unique et peuvent être tranchées avant la recette de la story.

| # | Décision | Bloque le code ? | Valeur par défaut codée | Où |
|---|---|---|---|---|
| 1 | S4-12 : condition de confirmation d'une PEC (code, n° d'assuré complet, prescrites > 0, tarif, SANS accord requis ; PEC refusée non confirmable) et accord/autorisées modifiables après confirmation | OUI pour `ReglesPecTest` de S4 (réponse en une ligne) ; pas pour S2, S3, S6a | proposition du PO + ajouts de l'architecte (ADR-018 amendé) | plan S4 section 10 |
| 2 | S2-14 : champs obligatoires à l'enregistrement (hypothèse du PO « EN ATTENTE DE DÉCISION DU CEO » : nom, prénom, téléphone ; pièce et prescripteur/pathologie seulement signalés « fiche incomplète ») | NON : politique unique `PolitiquePatient` | hypothèse du PO | plan S2 section 2.2 |
| 3 | S5 : hors MVP (recommandé), reste, ou limite relevée à 9 | NON (aucun effet sur S2 à S6a) | hors MVP | PRD |
| 4 | QO-38 : RÉPONDUE [CC] (facture avec TVA pour un patient hors CNAM) ; reste la confirmation écrite du comptable, AVANT la première vraie facture (mode essai actif d'ici là, ADR-028) | NON : isolé dans `PolitiqueDocumentPatient` et `facture-mentions.ts` | facture numérotée en MODE ESSAI (`E-0001/2026`, filigrane) | plan S6a v0.2 section 0 |
| 5 | S6a : séance hors accord facturée au patient au tarif complet ; pas d'antidatage ; annulation, avoir et correction réservés au KINE (`ENCAISSEMENT_ANNULER`, la secrétaire encaisse et imprime) ; `confirmerHorsAccord` exige `PRISE_EN_CHARGE_ECRIRE` (D-31, T8b) ; caisse : annulation comptée le jour de sa saisie ; préfixe `R-` | NON | valeurs du plan v0.2 (livrées, lot 2) | plan S6a v0.2 sections 1 et 6 |
| 6 | Qui obtient l'avis du comptable (TVA 7 %, numérotation sans trou, portée par cabinet ou par praticien) | NON pour S6a ; OUI avant S6b et avant la première vraie facture | - | ADR-016, ADR-017 |
| 7 | Texte du consentement et forme (écrit ou électronique) ; pathologie et prescripteur en clair en base ; avis juridique d'hébergement | NON pour le code ; OUI avant G-DATA | brouillon `2026-11-BROUILLON`, volume chiffré | ADR-003, ADR-007 |
| 8 | Borne de durée de séance (8 h dans le PRD) et durée par défaut initiale (30 min) | NON | 5 à 480 min, 30 min | ADR-022 |
| 9 | Fichier de référence anonymisé de S7b (QO-40) | OUI pour S7b seulement | - | ADR-019 |
| 10 | Bureau CNAM inconnu d'une PEC : AVERTIR (recommandé) ou BLOQUER ; liste des 57 bureaux chargée telle qu'observée (non officielle) dès S4 ou après confirmation de la sœur | NON : classe `AvertissementsPec` et migration de correction | avertir sans bloquer ; chargement tel quel, `verifie_officiellement` faux | ADR-026, plan S4 section 10 |

## 13. Points où l'architecture s'écarte du product owner
| # | PO | Architecture | Où |
|---|---|---|---|
| 1 | Statuts de PEC : suivi interne et cycle CNAM séparés | UNE colonne linéaire BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE (pas d'état « déposée non confirmée ») ; vocabulaire du PRD gardé à l'écran | ADR-018 |
| 2 | S4-12 : modifier les séances autorisées après confirmation demande une réouverture | l'accord et `nb_autorisees` restent modifiables jusqu'au dépôt (l'accord arrive en retard) ; une PEC refusée ne se confirme pas | ADR-018, plan S4 |
| 3 | S4-10 : qualité pré-remplie pour un ayant droit | suggestion seulement pour un assuré principal (listes différentes, QO-33) | plan S4 |
| 4 | S3 : `pec_id` sur rendez_vous dès S3 « si possible » | ajouté par la migration de S4 (la table PEC n'existe pas en V3) ; S3-15 reste vrai | ADR-012, plan S3 |
| 5 | S6a-2 : reçu « en PDF » | document imprimable rendu par le navigateur, pas de PDF serveur | ADR-023 |
| 6 | TVA rattachée à S6b | paramètre du cabinet et taux mémorisé livrés avec S6a (même écran de réglage) | ADR-017, plan S6a |
| 7 | Tarif figé sur le rendez-vous au passage à EFFECTUE (ADR-017 point 8) | figé sur la créance d'encaissement à son ouverture (le tarif hors CNAM est inconnu à EFFECTUE) | ADR-025 |
| 8 | S1-9 : la ligne affiche « patient indisponible » | le back renvoie `ressourceLibelle` nul ; le front traduit le repli | ADR-006 |
| 9 | S1 critère 8 : nom du patient dans le journal (décidé) | conservé ; ajout de l'exclusion des patients archivés | ADR-006 |
| 10 | Fiche : `telephone` obligatoire (hypothèse du PO) | suivi (la v0.2 ne rendait obligatoires que nom et prénom) ; décision 2 ci-dessus | plan S2 |
| 11 | Bureau CNAM de la PEC : saisie libre (aucun critère de liste) | liste de référence en sélecteur avec recherche, saisie hors liste ACCEPTÉE avec avertissement ; critère S4-18 à inscrire dans `stories.md` | ADR-026, plan S4 |

## 14. Risques techniques suivis
- `@TenantId` et requêtes natives : règles ArchUnit R2 et R3, tests d'isolation par story, clés étrangères composites.
- Exception à R2 pour le paquet `referentiel` (ADR-026) : une entité de donnée de cabinet placée par erreur dans ce paquet échapperait au filtre ; atténué par R10, SELECT seul en base et revue obligatoire de tout paquet dispensé.
- Référentiel des bureaux CNAM non officiel, possiblement incomplet, avec une anomalie de doublon : avertissement non bloquant, champ `verifie_officiellement`, correction par migration ; le fichier de déclaration ne porte que des codes.
- Numéro de migration `V4_1` : SOLDÉ (D-46). La chaîne livrée est V1, V2, V3, V4, V4_1, V4_2, V5 (gelée), V5_1 ; l'ordre de version 4 < 4.1 < 4.2 < 5 < 5.1 est vérifié par les tests de migration.
- Contrainte d'exclusion des créneaux : analysée dans ADR-022, NON exécutée à ce jour ; `ContrainteCreneauTest` est la première tâche de S3.
- Extension `btree_gist` indisponible chez l'hébergeur : S3 bloquée (ADR-003).
- Normalisation de l'index aveugle et contextes AAD : figés avant toute donnée (ADR-021).
- Restauration de sauvegarde et numéros déjà imprimés (ADR-016) : procédure d'exploitation.
- Défaut de modèle si PEC et prestation divergent (QO-34) : on ajoute un lien, pas un second compteur.
- Pas de suppression d'une PEC saisie par erreur (aucun DELETE) : statut ABANDONNEE ajoutable par migration additive.
- Dépendance au seul retour de la sœur : toute décision de S6b à S7b est réversible tant qu'aucune table n'est migrée.

## 15. S6b : décisions de rangement (2026-11-22, plan S6b v0.1, ADR-029)
- Base de la facture CNAM : PART_CNAM (tarif CNAM de la PEC x séances facturables), HYPOTHÈSE QO-42b isolée derrière `BaseFacturePec` ; la base est enregistrée sur chaque facture (lot 2). Passer à TOTAL coûte 1 à 2 jours (dette D-70).
- QO-34 (moment de génération) : tranchée MVP, génération à la demande depuis une PEC CONFIRMEE ; une facture ACTIVE par PEC ; accord ACCORDEE ou REDUITE requis (hypothèse QO-55).
- Lot 1 livré (mémoire de séances et aperçu, lecture seule, contrat 0.9.0) ; lot 2 livré (V6, génération idempotente, séances liées, gardes SEANCE_FACTUREE et PEC_FACTUREE, avoir, signaux `SEANCES_NON_FACTUREES` et `ACCORD_REDUIT_APRES_FACTURE`, `Encaissement.factureCnam`, `FacturationPec.essai`). `FacturePecService` ne prend que le verrou de la PEC puis le compteur ; `EmissionNumerotee` est partagée avec la facture de séance ; `ContextePec` et `CalculFacturePec` sont partagés entre mémoire, aperçu et génération (D-77).
