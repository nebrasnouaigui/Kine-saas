# Plan S6a : encaissement, reçu patient, caisse du jour

Version 0.1 (2026-11-15), NOUVEAU. Aligné sur le PRD v0.4 : S6a couvre TOUS les patients, avec ou sans CNAM (QO-38) ; tarif observé 11,5 DT TTC avec TVA 7 % incluse (QO-8, QO-30 : réponses du CEO, à confirmer par la sœur et un comptable) ; ce qui dépend de « reçu ou facture pour un patient hors CNAM, avec ou sans TVA » reste ISOLÉ et BLOQUÉ (section 0).
Dépend de : S3 (rendez-vous EFFECTUE), S4 (part CNAM portée par la PEC ; un patient hors CNAM n'a pas de PEC). ADR : 009, 016 (amendement v0.3), 017 (**amendement v0.3 : TVA paramétrable, 7 % par défaut**), 005, 006 (amendement v0.3), **023 (documents imprimables)**, **025 (encaissement)**. Hypothèses : H3, H7, H11, H12, H15. Contrat : `openapi.yaml` v0.3 (tags encaissement, cabinet). Aucune donnée réelle : montants et noms fictifs.

## 0. Périmètre et éléments bloqués

Critères du PRD couverts : S6a-1 à S6a-10. Hors périmètre : facture PEC numérotée et HT/TVA/TTC (S6b, bloquée par QO-29 et QO-42), mémoire de séances, déclaration, paiement en ligne, remboursement du patient, antidatage d'un paiement.

**Isolé et BLOQUÉ en attente de QO-38 (reçu ou facture pour un patient hors CNAM, avec ou sans TVA)** : tout vit dans le paquet `facturation.document` et un composant front, rien d'autre de S6a n'en dépend.
| Élément | Où il vit | État |
|---|---|---|
| Texte de la mention du reçu (S6a-8) | `PolitiqueDocumentPatient.cleMention()` -> clé i18n `recu.mention` ; valeur provisoire « Reçu de paiement, ne tient pas lieu de facture » | PROVISOIRE ; non testable en forme finale ; test nommé `..._provisoire` |
| Type de document pour un patient hors CNAM (reçu ou facture) | `PolitiqueDocumentPatient.typeDocument(...)` : RECU codé | BLOQUÉ |
| Séquence de numérotation du document hors CNAM (`RECU` ou `FACTURE`, ADR-016) | même classe, appel unique à `Numerotation.allouer` | BLOQUÉ ; à décider avant la première vraie facture |
| TVA affichée sur le document hors CNAM | `RecuImprimable` (drapeau `afficherTva = false`), `taux_tva_bp_applique` mémorisé en base sans être affiché | BLOQUÉ (affichage seul) |
Ce qui n'est PAS bloqué : calcul du reste à charge, paiements, annulation, reçu numéroté, caisse du jour, impayés, solde patient, paramètres du cabinet (dont le taux de TVA).

## 1. Migration Flyway
`V5__encaissement_recu.sql` (droits explicites au rôle applicatif) :
- `ALTER TABLE cabinet ADD COLUMN taux_tva_bp INT NOT NULL DEFAULT 700 CONSTRAINT ck_cabinet_tva CHECK (taux_tva_bp BETWEEN 0 AND 10000), ADD COLUMN tarif_seance_defaut_millimes BIGINT CONSTRAINT ck_cabinet_tarif CHECK (tarif_seance_defaut_millimes > 0)` (NULL = saisi à chaque encaissement, QO-8). Les cabinets existants reçoivent 700 (ADR-017 amendement).
- `compteur_numerotation(cabinet_id UUID REFERENCES cabinet, type CHECK (IN ('FACTURE','RECU','DECLARATION')), cle VARCHAR(40), dernier_numero INT NOT NULL, PRIMARY KEY (cabinet_id, type, cle))` ; droits SELECT, INSERT, UPDATE.
- `encaissement` : `id`, `cabinet_id`, `rendez_vous_id NOT NULL`, `patient_id NOT NULL`, `pec_id` NULL, `tarif_total_millimes BIGINT NOT NULL CHECK (> 0)`, `part_cnam_millimes BIGINT NOT NULL CHECK (>= 0)`, `reste_a_charge_millimes BIGINT NOT NULL CHECK (>= 0)`, `statut CHECK (IN ('OUVERTE','ABANDONNEE'))`, `created_at`, `updated_at`, `version` ; `UNIQUE (rendez_vous_id)`, `UNIQUE (id, cabinet_id)` ; clés étrangères composites `(rendez_vous_id, patient_id, cabinet_id) -> rendez_vous` et `(pec_id, patient_id, cabinet_id) -> prise_en_charge` (cohérence patient et cabinet) ; index `(cabinet_id, patient_id)`, `(cabinet_id, statut)`. Droits : SELECT, INSERT, UPDATE ; pas de DELETE.
- `paiement_patient` : `id`, `cabinet_id`, `encaissement_id`, `type CHECK (IN ('PAIEMENT','ANNULATION'))`, `montant_millimes BIGINT NOT NULL CHECK (> 0)`, `mode CHECK (IN ('ESPECES','CHEQUE','VIREMENT'))`, `date_paiement DATE NOT NULL`, `annule_paiement_id UUID` NULL, `cree_par UUID NOT NULL`, `created_at` ; `CHECK ((type = 'ANNULATION') = (annule_paiement_id IS NOT NULL))`, `UNIQUE (annule_paiement_id)`, clé composite vers l'encaissement et vers `paiement_patient(id, cabinet_id)` ; index `(cabinet_id, date_paiement)`. Droits : SELECT, INSERT SEULEMENT (ajout seul, comme `audit_log`) ; test.
- `recu` : `id`, `cabinet_id`, `paiement_id NOT NULL UNIQUE`, `annee SMALLINT NOT NULL`, `numero INT NOT NULL`, `statut CHECK (IN ('EMIS','ANNULE'))`, `taux_tva_bp_applique INT NOT NULL`, `created_at` ; `UNIQUE (cabinet_id, annee, numero)`. Droits : SELECT, INSERT, `UPDATE (statut)` seulement ; pas de DELETE.

## 2. Back : fichiers
- `commun/numerotation/` (créé ici, ADR-016) : `Numerotation` (`allouer(UUID cabinetId, TypeNumero type, String cle)`), `PorteeNumerotation`, `TypeNumero`, `FormatNumeroDocument` (affichage `R-2026/0001`, préfixe `R-` pour ne pas confondre avec une facture ; à valider par le PO). SEULE requête native du code (`INSERT ... ON CONFLICT DO UPDATE ... RETURNING`, paramétrée avec `cabinet_id`) ; règle ArchUnit qui l'autorise par nom de paquet.
- `cabinet/` : `ParametresCabinet` gagne `tauxTvaBp` et `tarifSeanceDefautMillimes` ; `TVA_DEFAUT_BP = 700` ; validations (`OUT_OF_RANGE` sur `tauxTvaBp` hors 0 à 10000 et sur un tarif <= 0) ; `PATCH /cabinet/parametres` audité avec ancienne et nouvelle valeur ; la lecture reste `AGENDA_LIRE` (la secrétaire a besoin du tarif par défaut), l'écriture `CABINET_PARAMETRER`.
- `priseencharge/service/PecLecture` (petit service public ajouté ici) : `Optional<PecPourEncaissement> pourEncaissement(UUID pecId)` = tarif CNAM de la PEC ou vide ; aucune entité exposée ; 404 hors cabinet.
- `rendezvous/service/` : `RendezVousLecture.pourEncaissement(UUID id)` (patient, statut, hors accord, PEC, début) et `effectuesDuPatient(UUID patientId)` / `effectuesEntre(from, to)` (identifiants) ; port `GardeStatutSeance` (ADR-025 point 6), appelé avant de quitter EFFECTUE.
- `facturation/` (module) :
  - `service/ResteAChargeCalcul` (pure) : `max(0, total - partCnam)` ; `SoldeCalcul` (pure) : reste moins paiements plus annulations ; `CalculFacture` (pure, ADR-017 point 3 : HT et TVA d'un TTC et d'un taux ; testé avec les trois exemples de l'ADR ; PRIORITÉ P2 : sans écran en S6a, elle peut glisser vers S6b) ; tout en `Millimes`/`long`, jamais de `double` ni `BigDecimal`.
  - `service/EncaissementService` : ouvrir (idempotent), lire, lister les impayés, solde d'un patient, séances à encaisser ; verrou `FOR UPDATE` sur la ligne d'encaissement pour chaque paiement (deux paiements simultanés ne dépassent jamais le reste). Cas d'usage de lecture NON `readOnly` (audit).
  - `service/PaiementService` : enregistrer (montant 1 à solde, mode, date = jour du cabinet, reçu numéroté dans la MÊME transaction, `taux_tva_bp_applique` = taux du cabinet à cet instant), annuler (ligne ANNULATION de même montant et mode, reçu ANNULE, une seule annulation par paiement).
  - `service/CaisseService` : totaux par mode et général d'une date (annulations en négatif le jour de leur saisie).
  - `document/PolitiqueDocumentPatient` (BLOQUÉ QO-38, voir section 0) ; `service/GardeStatutSeanceFacturation` (implémente le port).
  - `api/` : `EncaissementController`, `PaiementController`, `RecuController`, `CaisseController`, DTO records ; chaque méthode `@PreAuthorize("hasAuthority('ENCAISSER')")`.
- Audit (ADR-006 amendement) : `CREATE_ENCAISSEMENT`, `READ_ENCAISSEMENT` (détail, solde patient), `LIST_IMPAYES`, `CREATE_PAIEMENT`, `CANCEL_PAIEMENT`, `READ_RECU`, `READ_CAISSE`, `UPDATE_CABINET_PARAMETRES` ; `patient_id` renseigné chaque fois qu'un patient est concerné ; `details` : identifiants, montants en millimes et mode (pas de nom).
- Règles d'ouverture : séance EFFECTUE (sinon 409 `SEANCE_NON_EFFECTUEE`) ; tarif total = valeur de la requête, sinon `tarif_seance_defaut_millimes` du cabinet, sinon 400 `tarifTotalMillimes` `REQUIRED` (S6a-10) ; part CNAM = tarif CNAM de la PEC si la séance a une PEC ET n'est pas hors accord, sinon 0 ; si la PEC n'a pas de tarif, part 0 et avertissement `TARIF_PEC_MANQUANT` dans la réponse ; reste = `max(0, total - part)`.
- Règles de paiement : `montantMillimes` entre 1 et le solde (sinon 400 `OUT_OF_RANGE`) ; mode ESPECES, CHEQUE ou VIREMENT ; encaissement OUVERTE ; la date de paiement est le jour courant du cabinet (pas d'antidatage).
- Hypothèse signalée au PO : une séance HORS ACCORD (S4) a une part CNAM nulle, donc le reste à charge proposé est le tarif complet (modifiable à l'ouverture).

## 3. Contrat d'API (détail dans `openapi.yaml` v0.3)
| Méthode et chemin | Rôle | Permission |
|---|---|---|
| `POST /encaissements` | ouvrir l'encaissement d'une séance (201 ; 200 si déjà ouvert) | ENCAISSER |
| `GET /encaissements/{id}` | détail avec paiements et solde | ENCAISSER |
| `GET /encaissements?soldeRestant=true&patientId=&page&size` | impayés patients | ENCAISSER |
| `GET /encaissements/a-ouvrir?from&to` | séances EFFECTUE sans encaissement (31 jours maximum) | ENCAISSER |
| `POST /encaissements/{id}/paiements` | enregistrer un paiement (201) avec son reçu | ENCAISSER |
| `POST /paiements/{id}/annulation` | annuler (écriture inverse) | ENCAISSER |
| `GET /recus/{id}` | données du reçu à imprimer | ENCAISSER |
| `GET /caisse?date=` | caisse du jour (défaut : aujourd'hui) | ENCAISSER |
| `GET /patients/{id}/solde` | montant non payé du patient | ENCAISSER |
| `GET/PATCH /cabinet/parametres` | durée (S3), `tauxTvaBp` et `tarifSeanceDefautMillimes` (S6a) | AGENDA_LIRE / CABINET_PARAMETRER |
Nouveaux codes d'erreur : `SEANCE_NON_EFFECTUEE`, `SEANCE_ENCAISSEE`, `PAIEMENT_DEJA_ANNULE`, `ENCAISSEMENT_ABANDONNE`. Aucun `double` : tous les montants sont des entiers en millimes.

## 4. Tests à écrire en premier
Unitaires (sans Spring) :
1. `ResteAChargeCalculTest` : 26 500 et part 11 500 => 15 000 ; hors CNAM 26 500 => 26 500 ; hors CNAM 11 500 (tarif observé) => 11 500 ; part supérieure au total => 0 ; séance hors accord => tarif complet.
2. `SoldeCalculTest` : aucun paiement, partiel (10 000 sur 15 000 => 5 000), total, avec annulation (retour à 15 000).
3. `CalculFactureTest` (ADR-017 point 3, P2) : TTC 115 000 -> HT 107 477, TVA 7 523 ; 138 000 -> 128 972 / 9 028 ; 172 500 -> 161 215 / 11 285 ; TTC 0 et 1 ; taux 0 ; propriété `HT + TVA = TTC` sur 10 000 valeurs.
4. `FormatNumeroDocumentTest` (`R-2026/0001`) ; `PolitiqueDocumentPatientTest` (valeurs provisoires, noms de tests suffixés `_provisoire`).
5. `ParametresCabinetTest` : TVA par défaut 700 à la création ; la valeur par défaut de la colonne lue dans `information_schema` vaut la constante ; -1 et 10001 refusés ; 0 et 10000 acceptés ; tarif 0 refusé.
Intégration (Testcontainers, deux cabinets, patients et séances fictifs) :
6. Numérotation (ADR-016, type RECU) : 20 threads => numéros 1 à 20 distincts sans trou ; échec après allocation => rollback, même numéro au suivant ; 31 décembre 23:30 UTC => numéro 1 de la nouvelle année à Tunis ; annulation => numéro conservé ; deux cabinets indépendants.
7. S6a-1 : séance EFFECTUE d'un patient avec PEC (tarif CNAM 11 500), ouverture avec tarif total 26 500 => part 11 500, reste 15 000.
8. S6a-2 : paiement de 15 000 en espèces => paiement créé, reçu `R-<année>/0001` avec nom du patient, date de la séance, montant, mode ; solde 0 ; `CREATE_PAIEMENT` audité avec `patient_id` ; si l'insertion du paiement échoue après l'allocation, aucun numéro n'est consommé.
9. S6a-3 : paiement partiel de 10 000 => solde 5 000, la séance apparaît dans `GET /encaissements?soldeRestant=true` ; second paiement de 5 000 => solde 0, elle disparaît ; 5 001 => 400 `OUT_OF_RANGE` sur `montantMillimes`.
10. S6a-4 : paiements espèces et chèque du jour => totaux par mode et total général ; autre date exclue ; limite de fuseau (date du cabinet, pas UTC).
11. S6a-5 : annulation => aucune ligne supprimée (comptage SQL), ligne ANNULATION de même montant, reçu ANNULE, numéro conservé, solde remonte ; deuxième annulation => 409 `PAIEMENT_DEJA_ANNULE` ; `CANCEL_PAIEMENT` audité ; le rôle applicatif ne peut ni UPDATE ni DELETE `paiement_patient`, ni DELETE `recu`, et ne peut modifier que `recu.statut` ; l'annulation d'un paiement d'un autre jour apparaît en négatif le jour de sa saisie.
12. S6a-6 : patient sans PEC, tarif 26 500 => part CNAM 0, `pecId` nul, reste 26 500 ; paiement intégral de 26 500 => solde 0 ; même chose avec 11 500 (tarif observé).
13. S6a-7 : la secrétaire ouvre, encaisse, annule et lit la caisse (200 ou 201) ; sans session 401 ; test paramétré par la matrice `ENCAISSER`.
14. S6a-8 (`_provisoire`, BLOQUÉ) : `GET /recus/{id}` renvoie `mentionCle = "recu.mention"` ; le texte exact n'est pas testé côté serveur.
15. S6a-9 : patient avec un encaissement partiel => `GET /patients/{id}/solde` donne le total non payé, le nombre d'encaissements impayés et le nombre de séances à encaisser ; patient sans rien => 0 ; lecture auditée.
16. S6a-10 : patient sans PEC et cabinet sans tarif par défaut : ouverture sans `tarifTotalMillimes` => 400 `REQUIRED` ; avec 11 500 => enregistré ; cabinet avec tarif par défaut 26 500 : ouverture sans tarif => 26 500 ; le tarif d'une créance ouverte ne change pas quand le paramètre du cabinet change (SQL).
17. Garde de statut : quitter EFFECTUE d'une séance avec un paiement non annulé => 409 `SEANCE_ENCAISSEE` ; sans paiement => créance ABANDONNEE ; rouvrir => OUVERTE avec nouvel instantané.
18. Cas limites : PEC sans tarif => part 0 et avertissement `TARIF_PEC_MANQUANT` ; séance hors accord => part 0 ; séance non EFFECTUE => 409 `SEANCE_NON_EFFECTUEE` ; ouverture deux fois => une seule ligne (200 puis la même).
19. Concurrence : deux paiements simultanés de 15 000 sur un reste de 15 000 => un succès, un 400 ; numéros sans trou.
20. TVA et reçu : le reçu mémorise `taux_tva_bp_applique` (700) ; changer ensuite le taux du cabinet à 0 ne change pas les reçus existants (SQL) ; `PATCH /cabinet/parametres` `tauxTvaBp` : refusé -1 et 10001, accepté 0, refusé pour la secrétaire (403), audité avec `{ancien, nouveau}`.
21. Isolation entre cabinets (matrice, 404 identique à un identifiant inexistant, dans les deux sens) : `GET /encaissements/{idA}`, `POST /encaissements/{idA}/paiements`, `POST /paiements/{idA}/annulation`, `GET /recus/{idA}` depuis B => 404 et aucune écriture ; `POST /encaissements` avec un `rendezVousId` de A depuis B => 404 ; `GET /encaissements` et `/caisse` de B sans ligne de A ; `GET /patients/{idA}/solde` depuis B => 404 ; journal de B sans libellé de A ; clés composites : `encaissement` de B visant un rendez-vous de A refusé en SQL ; compteurs de numérotation indépendants.
22. Contrat : `ContratOpenApiTest` étendu aux préfixes `/encaissements`, `/paiements`, `/recus`, `/caisse`, `/cabinet` et aux schémas S6a.
23. ArchUnit : aucun `double`, `float` ni `BigDecimal` dans `facturation` (et `declaration`) ; la seule requête native est dans `commun.numerotation` ; `facturation` ne touche aucun repository d'un autre module ; `rendezvous` ne dépend pas de `facturation`.
24. `LogsSansPiiTest` étendu (aucun nom ni montant nominatif dans les logs).

## 5. Données de démonstration S6a (profil `demo`, fictives)
Chargées par `EncaissementDemo` (module `facturation`, `@Profile("demo")`, tenant explicite, idempotent) APRÈS `PecDemo`. Cabinet A : `tarif_seance_defaut_millimes = 26 500` (fictif), `taux_tva_bp = 700` (défaut). Les paiements sont écrits avec une date explicite (aujourd'hui ou hier) ; la numérotation passe par `Numerotation` (par année du document).
| Patient (série) | Séance | Encaissement | Paiements | Solde | Montre |
|---|---|---|---|---|---|
| P01 (SA1, PEC E1) | 1 | 26 500 dont CNAM 11 500, reste 15 000 | hier : 15 000 espèces | 0 | S6a-1, S6a-2 |
| P01 | 2 | idem | aujourd'hui : 10 000 espèces | 5 000 | S6a-3 |
| P01 | 3 | non ouvert | - | - | « à encaisser » |
| P08 (SA4, hors CNAM) | 1 | 11 500 saisi, part 0 | hier : 11 500 espèces | 0 | S6a-6, S6a-10 |
| P08 | 2 | 11 500 | hier : 11 500 chèque | 0 | |
| P08 | 3 | 11 500 | aujourd'hui : 11 500 espèces, ANNULÉ (écriture inverse, reçu ANNULE), puis 11 500 virement | 0 | S6a-5 |
| P08 | 4 | non ouvert | - | - | |
| P09 (SA7, hors CNAM) | 1 | 11 500 | hier : 11 500 virement | 0 | paiement soldé |
| P09 | 2 | non ouvert | - | - | |
| P18 (SA8, PEC E8) | 1 | 26 500 dont 11 500, reste 15 000 | hier : 15 000 espèces | 0 | |
| P18 | 2 | idem | aucun | 15 000 | impayé |
| P18 | 3 | idem | aujourd'hui : 5 000 chèque | 10 000 | impayé partiel |
| P05 (SA3, PEC E3) | séance hors accord | 26 500, part CNAM 0, reste 26 500 | aucun | 26 500 | hypothèse « hors accord = tarif complet » |
Attendus (vérifiés par `DonneesDemoEncaissementTest`, horloge fixe) : 9 reçus émis (P01 2, P08 4, P09 1, P18 2), dont 1 ANNULE ; numéros sans trou par année ; caisse du jour : espèces 10 000 (10 000 de P01 plus 11 500 de P08 moins 11 500 annulés), chèque 5 000, virement 11 500, total 26 500 ; caisse d'hier : espèces 41 500, chèque 11 500, virement 11 500, total 64 500 ; solde patient : P01 5 000 (1 séance à encaisser), P08 0 (1), P09 0 (1), P18 25 000, P05 26 500 ; cabinet B sans encaissement visible.
Script de démo : encaisser deux séances (une avec PEC, une hors CNAM), imprimer un reçu, annuler une erreur, lire la caisse du jour, ouvrir la liste des impayés.

## 6. Front : fichiers
- `shared/dt.pipe.ts` (millimes -> « 15,000 DT », 3 décimales, locale active, chiffres latins) ; saisie en DT convertie en millimes entiers (aucun flottant).
- `core/api/encaissement.models.ts` (types du contrat), `features/encaissement/` :
  - `encaissement-dialog.component.*` : ouvert par l'action « Encaisser » d'une séance EFFECTUE (agenda) ; champ tarif total prérempli par le tarif par défaut du cabinet, modifiable (obligatoire si aucun défaut, S6a-10) ; la part CNAM n'est affichée QUE si elle est supérieure à 0 (aucune part CNAM hors CNAM, S6a-6) ; reste à charge ; montant proposé = solde ; mode ; avertissement `TARIF_PEC_MANQUANT` ; après paiement, bouton « Imprimer le reçu » ;
  - `recu-imprimable.component.*` (ADR-023) : numéro, nom du patient, date de la séance, montant, mode, mention (clé `recu.mention`, PROVISOIRE, BLOQUÉ QO-38), filigrane « ANNULÉ » si le reçu l'est ; CSS `@media print`, propriétés logiques ; drapeau `afficherTva = false` (BLOQUÉ) ;
  - `caisse-jour.component.*` : sélecteur de date, totaux par mode et général, lignes dont annulations en négatif ;
  - `impayes-liste.component.*` (paginée) et panneau « montant non payé » + « séances à encaisser » dans la fiche patient (S6a-9) ;
  - action « annuler le paiement » avec confirmation.
- `features/cabinet/parametres.component.*` (créé en S3) gagne le taux de TVA (affiché en %, envoyé en points de base) et le tarif de séance par défaut, avec une aide « la TVA n'est pas validée par un comptable ».
- Routes `/caisse`, `/impayes`, `/recus/:id`, gardées par `ENCAISSER` ; entrées de menu `menu.caisse`, `menu.impayes`.
- i18n : `encaissement.*`, `recu.*` (dont `recu.mention`), `caisse.*`, `error.SEANCE_NON_EFFECTUEE`, `error.SEANCE_ENCAISSEE`, `error.PAIEMENT_DEJA_ANNULE`.
- Mock du contrat S6a (jeu de la section 5).
Tests front d'abord : pipe `dt` (15 000 -> « 15,000 DT », 0, 1, grands montants) ; dialogue (tarif préchargé, obligatoire sans défaut, part CNAM masquée hors CNAM, montant maximum = solde, erreur `OUT_OF_RANGE` par champ) ; reçu (cas payé, cas annulé, classes d'impression, pas de `left/right`, mention par clé) ; caisse (totaux, annulation en négatif) ; impayés ; fiche patient (montant non payé) ; RTL ; parité des clés.

## 7. E2E (testeur)
`EncaissementE2E` : encaisser une séance avec PEC (15 000) et une séance hors CNAM (11 500), ouvrir la page d'impression du reçu, annuler le paiement d'une séance et constater le reçu annulé, lire la caisse du jour ; `IsolationEncaissementE2E` : le kiné de B ne voit ni reçu ni caisse de A ; la secrétaire peut encaisser mais ne voit pas les paramètres du cabinet.

## 8. Ordre des tâches
0. Prérequis : S3 et S4 livrées (part CNAM) ; permission `CABINET_PARAMETRER` (S3).
1. `Numerotation` en TDD (test 6) ; calculs purs (1 à 5).
2. `V5` ; entités et repositories ; `EncaissementService` (7, 12, 16, 18) ; `PaiementService` et reçu (8, 9, 19) ; annulation (11) ; caisse (10) ; solde patient (15).
3. Paramètres du cabinet (20) ; garde de statut (17) ; `PolitiqueDocumentPatient` isolée (14).
4. Contrôleurs, contrat, isolation, permissions, ArchUnit (13, 21 à 24).
5. Données de démo (section 5).
6. Front en parallèle dès l'étape 1 sur `openapi.yaml` (mock).
7. E2E ; `mvn verify` ; `npm test` ; revue.

## 9. Définition de fini
Critères S6a-1 à S6a-7, 9 et 10 testés ; S6a-8 testé dans sa forme PROVISOIRE ; matrice d'isolation verte ; aucune écriture UPDATE ou DELETE possible sur `paiement_patient` pour le rôle applicatif (testé) ; aucun `double` dans `facturation` ; reçus sans trou de numérotation sur le jeu de démo.

## 10. Décisions et risques
- BLOQUÉ QO-38 : voir section 0 ; si la réponse est « facture », seule `PolitiqueDocumentPatient`, la séquence de numérotation et le composant d'impression changent.
- À valider par le PO (valeur par défaut codée) : séance hors accord = tarif complet pour le patient ; pas d'antidatage ; annulation par tout détenteur de `ENCAISSER` (auditée) ; caisse : annulation comptée le jour de sa saisie ; préfixe `R-` des numéros de reçu.
- QO-8 : tarif d'une séance avec PEC et d'un patient hors CNAM encore inconnus (11,5 DT observé ; conventionné ou non à confirmer) : tout est saisi ou paramétré, rien en dur.
- La TVA ne sert qu'à S6b et au taux mémorisé du reçu ; gate de mise en production : validation comptable avant la première vraie facture (runbook, pas du code).
- Le reçu imprimé est rendu par le navigateur (ADR-023) : un document modifiable n'a pas de valeur probante, la preuve est la base numérotée.
- Surpaiement et remboursement au patient : hors périmètre ; un trop-perçu se traite par annulation puis nouveau paiement.

## 11. Points où ce plan s'écarte du PO
1. S6a-2 : « PDF » devient document imprimable ou enregistrable en PDF par le navigateur (ADR-023).
2. La TVA et le tarif par défaut du cabinet sont livrés dans S6a (le PRD les attache à S6b), car ils sont des paramètres du même écran et le reçu mémorise le taux.
3. Le tarif total n'est pas porté par la PEC ni figé sur le rendez-vous : il est figé sur la créance d'encaissement (ADR-025, amende ADR-017 point 8).
4. Un reçu par paiement (et non par séance) : un paiement partiel puis un solde donnent deux reçus.
