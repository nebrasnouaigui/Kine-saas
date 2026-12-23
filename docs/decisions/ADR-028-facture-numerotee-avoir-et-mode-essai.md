# ADR-028 : Facture numérotée d'une séance, avoir, mode essai (garde-fou avant la première facture réelle)

Statut : PROPOSÉ (mécanisme ACCEPTÉ par le CEO le 2026-11-21 ; contenu légal, suite de l'avoir, unité et moment d'émission NON confirmés). Date : 2026-11-21. Hypothèses : H7, H15, H17. Questions : QO-29 (point 2), QO-30, QO-37, QO-38 (RÉPONDUE [CC]), QO-42, QO-49. Stories : S6a (plan v0.2, tranches T1 à T3), S6b. Amende ADR-016, 017, 023, 025.

## Contexte
Le comptable (via le CEO) a répondu : un patient qui paie tout lui-même reçoit TOUJOURS une facture avec TVA ; factures numérotées sans trou, remise à 1 chaque année ; on ne supprime jamais une facture. Le CEO a choisi l'option A : le moteur de facture numérotée est livré avant l'encaissement. Le contenu légal (QO-42) et la confirmation écrite du comptable manquent encore : il faut un moyen technique d'empêcher qu'une facture « réelle » soit émise avant, sans bloquer le développement, la démonstration ni les essais de la sœur, et sans consommer de numéros de la vraie suite (elle doit commencer à 1).

## Options
Document remis à un patient hors CNAM : (1) reçu non fiscal (écarté par la réponse du comptable) ; (2) facture numérotée.
Unité : (a) une facture par séance ; (b) par paiement ; (c) par série. Retenu (a), hypothèse à confirmer (QO-49) : la séance est l'unité de la créance (ADR-025) et du tarif.
Garde-fou : (1) rappel de runbook seul (ADR-017 v0.3, jugé insuffisant par le CEO) ; (2) refuser d'émettre tant que non validé (paiements sans document, démo impossible) ; (3) drapeau modifiable par le kiné dans l'écran (contournable, la confirmation écrite n'est pas son acte) ; (4) **mode essai : documents marqués, suite de numéros séparée, levé par une ligne que l'application ne peut pas écrire**.
Avoir : (i) suite de numéros séparée ; (ii) même suite que les factures. Retenu (ii) : une facture d'annulation est une facture, une seule suite à contrôler ; réversible sans coût tant qu'aucune facture réelle n'existe (le gate garantit ce point).

## Décision
1. **Une facture par séance, pour un patient qui paie tout** (`pec_id` NULL OU séance hors accord, part CNAM figée = 0). Les autres patients (PEC, part CNAM > 0) reçoivent un REÇU non fiscal pour leur part (QO-49 provisoire). Classe unique `PolitiqueDocumentPatient` (type, unité, moment d'émission).
2. **Table `facture`** (factures et avoirs), numéro `annee` + `numero`, `UNIQUE (cabinet_id, essai, annee, numero)`, une facture ACTIVE par encaissement (index unique partiel), un avoir par facture. Montants en millimes ; l'avoir porte les montants de l'origine en NÉGATIF (copiés, jamais recalculés) ; `HT + TVA = TTC` par contrainte. Instantané copié à l'émission : taux de TVA, nom du patient, identification de l'émetteur (le document émis ne change jamais, même si la fiche ou le cabinet changent).
3. **Annulation = avoir** : nouvelle ligne AVOIR avec SON numéro, dans la même suite que les factures ; l'origine passe à ANNULEE (seul UPDATE permis, `UPDATE (statut)`), son numéro reste utilisé ; motif dans une LISTE FERMÉE (`ERREUR_MONTANT`, `ERREUR_PATIENT`, `SEANCE_NON_REALISEE`, `REGULARISATION_CNAM`, `AUTRE`) : pas de texte libre (aucune donnée personnelle, traduction simple). Une nouvelle facture reçoit un NOUVEAU numéro. Aucun DELETE (droit retiré, aucune route). L'avoir n'annule pas les paiements.
4. **Mode essai** : la table `validation_facturation(cabinet_id, confirmee_le, reference)` est en SELECT SEUL pour le rôle applicatif ; sa ligne est insérée par l'exploitant avec le rôle propriétaire après la confirmation écrite du comptable. Sans ligne (défaut de tous les cabinets) : toute facture ou tout avoir est `essai = true`, numéroté dans la suite `FACTURE_ESSAI` (affichage `E-0001/2026`), avec filigrane ; la suite `FACTURE` n'est jamais touchée. Avec ligne : `essai = false`, suite `FACTURE`, premier numéro 1. `essai` est immuable (aucun UPDATE) ; les documents d'essai ne sont jamais convertis. L'état est exposé en lecture seule (`facturationReelle`) pour le bandeau.
5. **Moment d'émission** : automatique dans la transaction du paiement qui amène le solde à 0, ou sur demande (`POST /encaissements/{id}/facture`, idempotent, relit avant d'allouer). Un paiement partiel hors CNAM ne produit aucun document.
6. **Contenu isolé** : les mentions légales vivent dans UN fichier front (`facture-mentions.ts`) et des clés i18n, tests nommés `..._a_confirmer`. Le serveur ne livre que des données.
7. **Format d'affichage** : `0001/2026` (forme « n°/année » observée [CC]) ; reçu `R-0001/2026` ; essai `E-0001/2026`. Le stockage reste `annee` + `numero`.

## Conséquences
- Le mode essai coûte un booléen, une suite de plus et une table minuscule ; il permet de montrer et d'essayer toute la chaîne sans risque fiscal, et garantit que la première vraie facture est le numéro 1.
- La garantie « l'API ne peut pas lever le mode » est SQL ; elle est entamée tant que le conteneur applicatif connaît le mot de passe du propriétaire (D-3) : à solder avant donnée réelle.
- Facture avant paiement permise : une créance non payée peut être facturée ; si le comptable exige « payée », seul `momentEmission()` change.
- La facture copie le nom du patient : à arbitrer avec le droit à l'effacement (D-15, G-DATA) ; la conservation comptable est supposée prioritaire.
- Si le comptable répond « suite séparée pour l'avoir » : migration (type `AVOIR` dans `compteur_numerotation`, index unique incluant le type) ; sans coût de reprise tant qu'aucune facture réelle n'existe.
- S6b palier 2 ajoutera `pec_id` à `facture` et relâchera `encaissement_id` par migration additive ; une seule suite annuelle pour factures PEC et hors CNAM (S6b-11).

## Tests exigés (avant code)
`CalculFactureTest` (dont 26 500 -> 24 766 / 1 734 et 11 500 -> 10 748 / 752 ; avoir opposé exact) ; numérotation (20 threads mêlant factures et avoirs sans trou, rollback, nouvel an à Tunis, deux cabinets, suites réelle et essai indépendantes, aucune ligne `FACTURE` en mode essai) ; migration (contraintes nommées, droits : aucun DELETE, UPDATE de `statut` seulement, `validation_facturation` en lecture seule) ; émission idempotente ; avoir (opposé, propre numéro, origine ANNULEE, deuxième avoir refusé, test `..._suite_avoir_a_confirmer`) ; instantané (renommer le patient ne change pas la facture) ; permissions (secrétaire : émettre oui, avoir non) ; isolation entre cabinets.

## Note v0.2 (2026-11-22, ADR-029 point 9) : la table `facture` est étendue
Comme annoncé au point 2, la facture CNAM vit dans la même table `facture` : migration additive `V6` (lot 2 de S6b : `pec_id`, `praticien_id`, `praticien_nom`, `pec_code`, `base`, `nb_seances`, dates de PEC ; `encaissement_id` et `date_prestation` deviennent NULLABLES ; contrainte `ck_facture_cible` : exactement une cible, séance ou PEC). `V5` et `V5_1` ne sont pas touchées. Mode essai conservé.
