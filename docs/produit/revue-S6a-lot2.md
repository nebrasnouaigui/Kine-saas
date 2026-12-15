# Revue S6a lot 2 : paiements, reçu, annulation, caisse, impayés, garde du statut, correction

Rapport du `reviewer` (lecture seule), enregistré par le CEO (version condensée). Branche `story/s6a-encaissement`, code non commité (lot 1 : `ff290a7`). `mvn verify` (copie hors dépôt) : 1201 verts ; `npm test` : 906 verts ; e2e non rejoués par le reviewer (testeur : 225 verts, 6 ignorés RTL, 0 rouge après correction du test S3b).

## Verdict : FEU VERT AVEC RÉSERVES
Aucun majeur. Trois mineurs corrigés avant commit.

## Mutation sur copies : 10 mutants, 10 tués
Signe de l'annulation dans la caisse ; garde SEANCE_ENCAISSEE ; droit PRISE_EN_CHARGE_ECRIRE (T8b) ; `recu.annuler()` ; contrôle du montant ; jour du paiement en UTC ; facture automatique au solde nul ; net payé (annulation ajoutée au lieu de soustraite) ; garde SEANCE_FACTUREE ; `patient_id` de l'audit du paiement. Les tests écrits après le code testent bien le comportement.

## Conforme
Aucun `log.` dans `facturation/` ; DTO sans téléphone ni date de naissance ; `Cache-Control: no-store` ; 404 uniforme et clés composites prouvés en SQL ; audit avec `patient_id` dans la transaction (échec fermé) ; millimes en `long`, aucun double ni BigDecimal ; `V5_1` : SELECT et INSERT seulement sur `paiement_patient`, `UPDATE(statut)` sur `recu`, clé composite d'annulation ; reçu alloué dans la transaction du paiement ; ordre de contrôle créance, séance, montant 400, version 409 ; ordre des verrous praticien, PEC, rendez-vous, créance, compteur ; front sans flottant, sans `process` ni `fs`, CSS logiques, parité i18n 642 clés, `data-testid` uniques, aria-live et focus.

## Mineurs (corrigés avant commit)
1. `CabinetService` : méthode de démo insérée entre le Javadoc de `modifierParametres` et sa signature.
2. `EncaissementService` et `PaiementService` : noms pleinement qualifiés en ligne, ordre des imports.
3. Front `annuler-paiement-dialog` : sur 409 `PAIEMENT_DEJA_ANNULE`, le détail parent n'était pas relu.

## Choix acceptés
Montant contrôlé avant la version (plan §15 b) ; secrétaire autorisée à lire la caisse (QO-52) ; nom vide d'un patient archivé dans les listes (D-59) ; 403 de `confirmerHorsAccord` sans nécessité (D-60) ; pas de facture pour un paiement partiel hors CNAM (QO-50) ; avertissement de rattachement P2 refusé pour ce lot (D-58).

## Dette
D-58 à D-68, section 11 de `dette-technique.md`.
