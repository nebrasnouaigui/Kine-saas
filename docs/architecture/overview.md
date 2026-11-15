# Architecture : vue d'ensemble

Version 0.2, 2026-11-15. Entrées : PRD v0.2, stories v0.2, recherche, code livré de S1. Décisions détaillées : `docs/decisions/ADR-001` à `ADR-020`. Contrat d'API : `openapi.yaml` v0.2 (même dossier). Plans : `plan-S1-auth-roles-audit.md` (avec addendum v0.2), `plan-S2-patient-consentement.md` (v0.2), `plan-S3-agenda-series.md` (v0.2).

## 0. État réel du dépôt et hypothèses dont dépend l'architecture

**Constat à confirmer par le CEO (2026-11-15).** Le PRD et `stories.md` marquent S2 et S3 « Implémentées ». Le dépôt ne contient que S1 : une seule migration (`V1__socle_cabinet_utilisateur_audit.sql`), les paquets `commun`, `cabinet`, `utilisateur`, `audit`, `demo`, `onboarding`, et côté front uniquement `core`, `features/auth`, `features/utilisateurs`, `features/audit`. Aucun paquet `patient` ni `rendezvous`. Cette vue d'ensemble et les plans S2 et S3 supposent donc que S2 et S3 restent à coder (variante A). Si elles existent ailleurs, voir la variante B du plan S3.

| Sujet | Statut | Effet sur l'architecture |
|---|---|---|
| H8 hébergement/INPDP/consentement | NON validé juridiquement | ADR-003 conditionnel ; données fictives seules ; porte G-DATA avant donnée réelle |
| H11 rôle secrétaire | NON validé | Matrice de permissions centralisée (ADR-005), changeable en un endroit |
| H4 champs fiche patient | hypothèse | Colonnes S2 simples ; pathologie et médecin en texte libre ; migration facile |
| H5 / H5b multi-praticiens | REVUE : possible, non confirmé (QO-14, QO-37) | `praticien_id NOT NULL` dès S3, sélecteur masqué si un seul praticien (ADR-020) |
| H13 affiliation | autorité = PEC, valeur par défaut sur la fiche patient | Chiffrement partagé (ADR-007 amendement), règle de doublon adaptée (plan S2) |
| H2/H3/H14/H19 process CNAM, statuts, tarifs | NON validé par la sœur | S4 démarrable (ADR-018) ; S6b, S7a, S7b bloquées ; modèle S4-S7 INDICATIF (section 9) |
| H15/H17 TVA, numérotation | NON validé par un comptable | Mécanisme sans trou (ADR-016), arrondis (ADR-017), taux sans valeur par défaut |
| H21 format de fichier | AUCUNE spécification | Interface isolée, désactivée par drapeau (ADR-019) |
| H10 connexion et appareils | hypothèse | Web responsive ; pas de mode hors ligne |
| H1 fonction différenciante | hypothèse | Sans effet sur S1 à S3 |

## 1. Structure du projet
```
kine-saas/
  backend/                      Maven, Java 21, Spring Boot 3
    src/main/java/tn/kine/
      KineApplication.java
      commun/                   tenant, erreurs (problem+json), Clock, Millimes, crypto (AesGcmCipher, AesGcmConverter, Hmac),
                                numerotation (ADR-016, à venir), securite (filtres, CSRF, session)
      cabinet/                  api, service, domain : Cabinet
      utilisateur/              api, service, domain : Utilisateur, Role, Permission, auth ; (S3) PraticienService / GET /praticiens
      audit/                    api, service (AuditService, ports NomsUtilisateurs, NomsPatients), domain : AuditLog
      patient/                  api, service, domain : Patient, Consentement           (S2)
      rendezvous/               api, service, domain : SerieSeances, RendezVous        (S3)
      priseencharge/            PEC : accord, cycle, compteurs                         (S4)
      seance/                   compte-rendu, bilans                                   (S5)
      facturation/              paiement, reçu, facture, numérotation                  (S6a, S6b)
      declaration/              déclaration, remboursement, fichier (port ADR-019)     (S7a, S7b)
      demo/ onboarding/         profils d'exploitation
    src/main/resources/db/migration/       Flyway V1.. (livré : V1)
    src/test/java/...           miroir des packages, AbstractIntegrationTest
  frontend/                     Angular, standalone, signals, Material (ADR-011)
  e2e/                          Maven, Selenium, JUnit 5, Page Objects
  deploy/                       docker-compose.yml, Caddyfile, RUNBOOK.md, scripts de sauvegarde
  docs/
```
Règles : ADR-001 (dépendances entre modules par `service` uniquement, test ArchUnit). Les inversions de dépendance passent par des ports définis par le module appelant (`NomsPatients` dans `audit`, `Praticiens` dans `rendezvous`, `ControleAccord` dans `rendezvous`), implémentés par le module qui détient la donnée.

### Déploiement cible
Un reverse proxy (Caddy) : TLS, HSTS, limitation de débit sur `/api/v1/auth/login` (réponse 429), sert les fichiers statiques Angular et proxifie `/api` vers Spring Boot (même origine, pas de CORS). PostgreSQL sur volume chiffré. Hébergement : ADR-003. Sauvegardes et environnements : ADR-013. Pas de Kubernetes.

## 2. Modules et responsabilités
| Module | Responsabilité | Dépend de (par `service` ou port) |
|---|---|---|
| commun | Tenant, erreurs, chiffrement, numérotation, utilitaires | - |
| cabinet | Cabinet (tenant), fuseau, paramètres (futur : TVA, bureau de dépôt, seuils) | commun |
| utilisateur | Comptes, rôles, login, session, verrouillage, mot de passe, praticiens | cabinet, audit |
| audit | Journal en ajout seul, consultation, libellés (ports) | commun |
| patient | Fiche, consentement, recherche, doublons, résumé pour PEC | audit |
| rendezvous | Séries, rendez-vous, statuts, conflits par praticien | patient (résumé), utilisateur (port Praticiens), audit |
| priseencharge (S4) | PEC, accord, cycle, compteurs, implémente `ControleAccord` | patient (résumé), rendezvous (compteurs), utilisateur, audit |
| seance (S5) | Compte-rendu, bilans | rendezvous, audit |
| facturation (S6a, S6b) | Encaissements, reçus, factures, numérotation | priseencharge, rendezvous, commun |
| declaration (S7a, S7b) | Déclaration, remboursement, fichier | facturation, priseencharge, utilisateur |

## 3. Modèle de données

Conventions : clés `UUID` générées par l'application ; `cabinet_id UUID NOT NULL` partout sauf `cabinet` ; `created_at`, `updated_at` `timestamptz` ; `version BIGINT` pour le verrou optimiste ; noms de tables et colonnes en français, snake_case ; montants `*_millimes BIGINT` ; énumérations en `VARCHAR` avec `CHECK`.

### Livré (S1, migration V1)
```
cabinet(id, nom, fuseau, actif, created_at)

utilisateur(id, cabinet_id FK, email UNIQUE global (lower), nom, prenom, mot_de_passe_hash,
  role CHECK(KINE|SECRETAIRE), actif, doit_changer_mdp, tentatives_echec, verrouille_jusqu_a,
  mfa_actif, mfa_secret_chiffre, derniere_connexion, created_at, updated_at, version)

audit_log(id, cabinet_id, utilisateur_id (sans FK), action, ressource_type, ressource_id,
  patient_id, occurred_at, ip, request_id, details jsonb)       -- INSERT/SELECT seulement

spring_session, spring_session_attributes                       -- schéma officiel Spring Session JDBC
```

### Planifié (S2, V2 ; S3, V3), non codé
```
patient(id, cabinet_id FK, nom, prenom, date_naissance, telephone,
  cin_chiffre, cin_bidx, numero_affiliation_chiffre, affiliation_bidx,    -- affiliation = VALEUR PAR DÉFAUT (autorité : PEC)
  type_assure CHECK(ASSURE_PRINCIPAL|AYANT_DROIT) NULL, pathologie, medecin_prescripteur,
  recherche, archive_le NULL, created_at, updated_at, version)
  UNIQUE (id, cabinet_id)

consentement(id, cabinet_id FK, patient_id FK, version_texte, recueilli_le, recueilli_par (utilisateur_id),
  retire_le NULL, retire_par NULL)       -- ajout seul ; le consentement valide = dernier non retiré

serie_seances(id, cabinet_id FK, patient_id FK, praticien_id NOT NULL FK utilisateur(KINE), nombre, jours_semaine,
  heure_debut TIME, duree_minutes, date_debut, created_by, created_at)

rendez_vous(id, cabinet_id FK, patient_id FK, praticien_id NOT NULL FK utilisateur(KINE), serie_id FK NULL,
  debut timestamptz, fin timestamptz, statut CHECK(PLANIFIE|EFFECTUE|ABSENT|ANNULE),
  created_at, updated_at, version)
  EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&)
          WHERE (statut IN ('PLANIFIE','EFFECTUE'))
  FK composites (praticien_id, cabinet_id) -> utilisateur(id, cabinet_id) ; (patient_id, cabinet_id) -> patient(id, cabinet_id)
```
Relations : cabinet 1-N utilisateur, patient, serie_seances, rendez_vous, audit_log ; patient 1-N consentement, serie_seances, rendez_vous ; serie_seances 1-N rendez_vous ; utilisateur (KINE = praticien) 1-N serie_seances, rendez_vous.

Index principaux : `utilisateur(lower(email))` unique ; `patient(cabinet_id, recherche)`, `(cabinet_id, cin_bidx)`, `(cabinet_id, affiliation_bidx)` ; `rendez_vous(cabinet_id, debut)`, `(cabinet_id, praticien_id, debut)`, `(patient_id)` ; `audit_log(cabinet_id, occurred_at)`, `(cabinet_id, patient_id)`.

## 4. Sécurité
- Authentification et sessions : ADR-004. Rôles et permissions : ADR-005. Isolation : ADR-002. Audit : ADR-006. Chiffrement : ADR-007. Hébergement : ADR-003.
- Livré et à garder : session cookie `SESSION` (HttpOnly, Secure, SameSite=Strict, durée absolue 12 h), CSRF cookie `XSRF-TOKEN` + en-tête `X-XSRF-TOKEN` (login exempté), filtre « mot de passe à changer » (403 `MOT_DE_PASSE_A_CHANGER` partout sauf login, me, mot-de-passe, logout), 401 générique `IDENTIFIANTS_INVALIDES`, verrouillage 5 échecs / 15 min.
- Autres mesures : en-têtes de sécurité (CSP stricte sans CDN, X-Content-Type-Options, frame-ancestors none), `Cache-Control: no-store`, validation d'entrée stricte (Bean Validation), requêtes paramétrées uniquement, pas de PII dans les logs (logs JSON avec `request_id`, `cabinet_id`, `utilisateur_id`), dépendances scannées en CI (OWASP dependency-check), secrets hors dépôt.
- Aucune inscription publique ; comptes créés par le kiné (S1) ; premier cabinet par commande d'administration (ADR-004).

## 5. i18n et RTL
ADR-010 : ngx-translate, `fr.json` et `ar.json`, propriétés CSS logiques, `dir` sur `<html>`, locales `fr-TN` et `ar-TN`, chiffres latins, erreurs d'API par code stable traduit côté front (`error.<code>` et codes de champ, catalogues dans `openapi.yaml`).

## 6. Conventions d'API
ADR-008 (et amendement v0.2). Contrat : `openapi.yaml`. Résumé : `/api/v1`, DTO en records, problem+json, pagination `page/size` (sauf listes bornées déclarées), 404 pour toute ressource hors cabinet, CSRF et cookie de session, `GET /config` public pour l'environnement.

## 7. Chiffrement et sauvegardes (résumé)
TLS partout, volume chiffré, AES-256-GCM applicatif sur CIN, affiliation (patient et PEC), identifiant prestataire, secret TOTP, index aveugle HMAC à séparation de domaine, clés hors base (ADR-007 amendement). Sauvegardes `pg_dump` quotidiennes chiffrées, restauration testée mensuellement, RPO 24 h (ADR-013) ; attention aux numéros légaux après restauration (ADR-016).

## 8. Ordre de réalisation recommandé
1. S1 livrée. Retouches de contrat S1 (liste dans le rapport d'architecture) et correctifs de socle (`Hmac`, clés de démo) AVANT S2.
2. S2 puis S3 (plans v0.2 ; S2 d'abord : S3 dépend du patient et du port `Praticiens`). Back et front en parallèle sur `openapi.yaml`.
3. S4, S5, S6a (palier 1 du PRD, sans attendre la sœur) : plans à écrire ensuite (ADR-016, 017, 018 les préparent). S1b MFA avant G-DATA.
4. Interview CNAM et avis comptable, puis S6b, S7a ; S7b seulement si débloquée.
5. G-DATA (ADR-003) avant toute donnée réelle.

## 9. Prospective S4, S6a/b, S7a/b (INDICATIF : rien à migrer avant les réponses de la sœur)

Ce qui suit fixe la forme pour que S2 et S3 ne bloquent rien. Aucune de ces tables n'est créée avant le plan détaillé de la story et, pour S6b, S7a et S7b, avant la levée des questions bloquantes. Les noms et colonnes peuvent changer.

### 9.1 Flux
```
Patient -> PEC (accord, cycle) -> séances EFFECTUE rattachées -> Facture (numérotée, HT/TVA/TTC, figée)
        -> Déclaration (regroupe des factures, totaux = somme des lignes) -> [fichier, S7b] -> dépôt -> remboursement(s)
Encaissement patient (S6a) : séance EFFECTUE -> paiement -> reçu (numéroté), indépendant de la chaîne CNAM
```

### 9.2 Modèle de données indicatif
```
-- S4 (palier 1)
prise_en_charge(id, cabinet_id, patient_id, responsable_id (KINE), bureau_cnam, annee, numero_ordre,
  UNIQUE (cabinet_id, bureau_cnam, annee, numero_ordre),
  qualite CHECK(ASSURE|CONJOINT|AUTRE),                                -- listes à confirmer (QO-33)
  affiliation_racine_chiffree, affiliation_cle_chiffree, affiliation_bidx, nom_assure_chiffre NULL,
  nb_prescrites, nb_autorisees NULL, statut_accord, statut_cycle,       -- ADR-018
  tarif_cnam_millimes, frequence_par_semaine, jours_semaine, reference_ordonnance, version, ...)
rendez_vous + pec_id NULL, hors_accord BOOLEAN DEFAULT false           -- migration additive
-- compteurs faites / planifiées / restantes / à planifier : calculés par requête, jamais stockés
--   faites = EFFECTUE de la PEC hors hors_accord ; restantes = autorisées - faites ; à planifier = max(0, restantes - planifiées)
-- passage à EFFECTUE : verrou de la ligne PEC (ou incrément de version) pour que deux saisies simultanées ne dépassent pas l'accord

-- S5
compte_rendu_seance(rendez_vous_id UNIQUE, eva 0..10, notes, techniques), bilan(patient_id, pec_id NULL, type INITIAL|FINAL, eva, notes)

-- S6a
paiement_patient(id, cabinet_id, rendez_vous_id, montant_millimes, mode ESPECES|CHEQUE|VIREMENT, date, type PAIEMENT|ANNULATION, annule_paiement_id NULL)
                                                                       -- ajout seul ; annulation = écriture inverse
recu(id, cabinet_id, paiement_id UNIQUE, annee, numero, statut EMIS|ANNULE)   -- numérotation ADR-016, type RECU
rendez_vous + tarif_total_millimes NULL                                -- figé au passage à EFFECTUE

-- S6b (BLOQUÉ)
facture(id, cabinet_id, pec_id, annee, numero, date_facture, statut GENEREE|ANNULEE, taux_tva_bp,
  total_ttc_millimes, total_ht_millimes, tva_millimes, motif_annulation, annule_par, annule_le,
  UNIQUE (cabinet_id, annee, numero), UNIQUE (pec_id) WHERE statut='GENEREE')   -- ADR-016, ADR-017
facture_seance(facture_id, rendez_vous_id UNIQUE WHERE facture active)  -- séances figées par la facture ; une séance n'est facturée qu'une fois
compteur_numerotation(cabinet_id, type, cle, dernier_numero)           -- ADR-016
cabinet + taux_tva_bp NULL, bureau_depot_cnam NULL, seuil_alerte_declaration_jours, seuil_retard_paiement_jours

-- S7a (BLOQUÉ, palier minimal : regroupement manuel)
declaration(id, cabinet_id, praticien_id, bureau_depot, mois, annee, numero, code, statut BROUILLON|CONFIRMEE|DEPOSEE|TERMINEE,
  date_depot, total_ttc_millimes, total_ht_millimes, tva_millimes)     -- totaux figés à la confirmation = somme des lignes
declaration_facture(declaration_id, facture_id UNIQUE)                 -- une facture dans une seule déclaration
remboursement_cnam(id, cabinet_id, declaration_id, pec_id, date, montant_millimes)   -- ajout seul ; permet le paiement partiel
utilisateur + identifiant_prestataire_chiffre NULL                     -- ADR-020

-- S7b (BLOQUÉ, hors MVP)
export_declaration(id, cabinet_id, declaration_id, format_id, genere_par, genere_le, sha256, nb_lignes)   -- ADR-019, jamais le fichier
```

### 9.3 Interfaces entre modules (déjà décidées pour éviter les cycles)
- `rendezvous` -> port `ControleAccord` (`verdictEffectuee(pecId)` : OK, SANS_ACCORD, HORS_ACCORD) implémenté par `priseencharge` ; les compteurs lisent `rendez_vous` via un service de lecture de `rendezvous`.
- `priseencharge` expose `marquerDeposee(pecIds)` et `marquerRemboursee(pecId, ...)` à `declaration` ; aucun `PATCH` libre du cycle dans l'API (ADR-018).
- `facturation` consomme une vue de la PEC (tarif, code, affiliation) et des séances EFFECTUE ; `declaration` consomme les factures ; `GenerateurFichierDeclaration` (ADR-019) ne connaît que le modèle neutre `DeclarationPourFichier`.

### 9.4 Invariants à tester dès qu'ils existent
Isolation par cabinet sur chaque nouvelle table (classe de base à deux cabinets) ; audit de chaque lecture et écriture de PEC, facture, déclaration (ADR-006) avec `patient_id` renseigné ; permissions : `PRISE_EN_CHARGE_*`, `ENCAISSER`, `BORDEREAU_GERER` selon la matrice ADR-005 (la secrétaire n'a pas la facturation ni la déclaration, H11) ; somme des lignes = total ; numéros sans trou ; aucun `double` ni `BigDecimal` dans `facturation` et `declaration`.

### 9.5 Ce qui dépend d'une réponse (et de qui)
| Décision d'architecture | Réponse attendue |
|---|---|
| Portée de la numérotation (cabinet ou praticien) | QO-37, QO-29 (comptable) |
| Taux de TVA, régime, arrondi | QO-30 (comptable) |
| Base de la facture (part CNAM ou total) | QO-42 |
| Sens de « Confirmée », liaison déclaration/PEC | QO-35 |
| Regroupement des déclarations, bureau d'en-tête | QO-43, QO-31 |
| Prestataire par praticien | QO-37 |
| Format et unité du total d'en-tête du fichier | QO-25, QO-27, QO-40 (CNAM, fichier de référence) |
| PEC contre prestation | QO-34 |

## 10. Risques et points ouverts pour le CEO / PO

### 10.1 À trancher par le CEO
1. **Statut réel de S2 et S3** : codées ailleurs ou non ? (variante A ou B du plan S3 ; aucun autre arbitrage ne bloque tant que la réponse n'est pas donnée).
2. **Multi-praticiens** : livrer `praticien_id NOT NULL`, le port `Praticiens` et `GET /praticiens` avec S3 (recommandé, coût faible, sélecteur masqué) ; déclencher S1c (comptes KINE multiples) seulement après QO-14 et QO-37. Accord sur « NOT NULL » à la place de « nullable » (ADR-020 point 2).
3. **Rôle d'un kiné collaborateur** : toutes les permissions du KINE (défaut) ou rôle restreint (une ligne dans la matrice) ? Question à poser à la sœur.
4. **`GET /config`** pour l'indicateur « DONNÉES FICTIVES » (remplace le drapeau de build du front) : accord.
5. **Journal d'audit avec noms de patients** (`ressourceLibelle`) lisible par le KINE : accord (ADR-006 amendement) ; alternative : afficher seulement l'identifiant.
6. **Numérotation** : exiger le sans-trou pour factures ET reçus (recommandé, coût nul), et décider la portée (cabinet ou praticien) AVANT la première vraie facture.
7. **TVA** : qui obtient la réponse du comptable, et valeur de démonstration (7 %) uniquement dans le profil `demo`, jamais par défaut dans le code.
8. **Chiffrement des notes cliniques (S5)** au niveau champ : à décider avec l'avis juridique (H8) avant S5.
9. **Hébergement et G-DATA** (ADR-003) : toujours en attente de l'avis juridique ; bloque toute donnée réelle.
10. **Export vers la CNAM (S7b)** : décision go/no-go après QO-26, QO-25, QO-40 ; ne pas promettre de « compatible CNAM ».
11. **Rétention du journal d'audit** (12 mois proposé), **onboarding manuel** des cabinets, **texte de consentement** brouillon : points déjà ouverts, inchangés.
12. **Limitation des essais sur le changement de mot de passe** (l'ancien mot de passe erroné n'incrémente pas le verrouillage) : accepter le risque en MVP ou ajouter le compteur.

### 10.2 Risques techniques suivis
- `@TenantId` et requêtes natives (compteurs de numérotation, contraintes) : tests d'isolation sur chaque nouvelle table ; clés étrangères composites contre les références inter-cabinets.
- Clés de chiffrement éphémères hors `prod` : base de démo persistante illisible après redémarrage ; clés fictives stables dès S2.
- Normalisation de l'index aveugle : figer avant toute donnée (une modification impose une ré-indexation complète).
- Restauration de sauvegarde et numéros déjà imprimés (ADR-016) : procédure d'exploitation.
- Défaut de modèle si PEC et prestation divergent (QO-34) : on ajoute un lien, pas un second compteur (stories S4).
- Dépendance au seul retour de la sœur : toute décision S4-S7 est réversible tant qu'aucune table n'est migrée ; c'est pourquoi la section 9 est indicative.
