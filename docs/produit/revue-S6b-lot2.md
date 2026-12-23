# Revue S6b lot 2 : génération de la facture PEC, avoir, gardes

Rapport du `reviewer` (lecture seule), enregistré par le CEO (version condensée). Branche `story/s6b-facture-pec`, code non commité (lot 1 : `ab999c8`). `mvn verify` (copie) : 1395 tests, 0 échec réel (18 erreurs de la copie sans `openapi.yaml`, corrigées dans la copie : verts) ; `npm test` : 1066 verts ; e2e : voir `recette-S6b-lot2.md`.

## Verdict : FEU VERT AVEC RÉSERVES
Aucun bloquant. Deux majeurs de documentation et de méthode, corrigés par le CEO avant commit.

## Mutation sur copies : 7 mutants, 7 tués
409 `LISTE_SEANCES_CHANGEE` supprimé (2 échecs) ; avoir sans libération des lignes (4) ; garde de sortie d'EFFECTUE incomplète (4) ; avoir numéroté dans la mauvaise suite (11) ; TVA sur un total faussé (7) ; avoir sur PEC REMBOURSEE (1) ; détachement d'une séance facturée sans garde (5). Ordre des verrous et front non mutés.

## Majeurs (corrigés)
1. Bilan e2e composite : « 268 verts » cachait 1 rouge corrigé et rejoué seul. Recette et README réécrits (D-90).
2. Rouge non démontré au lot 2 (engagement du §7 du plan non tenu) : écrit au plan §17, compensé par les 7 mutants, dette D-89.

## Mineurs
Liste de séances comparée par nombre et total (D-92) ; `praticien_nom` vide possible (D-91, P2) ; `data-testid` de l'origine de l'avoir (D-94) ; titre et description d'openapi périmés (corrigés, D-93) ; Javadoc de verrous (D-96) ; concurrence avec un encaissement hors CNAM sans PEC (noté au plan).

## Conforme
Numérotation sans trou (`EmissionNumerotee` MANDATORY, compteur en dernier verrou, 200 et 409 ne consomment rien, test pg_locks sans sleep, 20 threads mêlés) ; idempotence 201 puis 200 ; avoir (montants opposés, suite de l'origine, lignes libérées, PEC_VERROUILLEE) ; V6 (contraintes nommées, FK composites, index partiels uniques, droits sans DELETE) ; isolation 404 uniforme ; mode essai conservé ; aucune PII dans logs, DTO ni audit ; permissions nommées, avoir exige ENCAISSEMENT_ANNULER et FACTURE_PEC_GERER ; contrat 0.9.0 ; front (route gardée, parité i18n, CSS logiques, `bdi dir="ltr"`, anti double clic).

## Dette
D-85 à D-97, section 13 de `dette-technique.md`.
