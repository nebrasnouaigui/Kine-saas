# Revue S6a, lot 1 : paramètres de facturation, numérotation, encaissement, facture d'essai

Rapport du `reviewer` (lecture seule), condensé par le CEO. Branche `story/s6a-encaissement`, code non commité. Mutations sur copies ; mvn test ciblé 329 verts, npm test 710 verts.

## Verdict : À CORRIGER
Isolation, droits SQL, numérotation sans trou, mode essai (l'API ne peut pas le lever), ordre des verrous, audit, calculs entiers, ArchUnit, i18n et contrat conformes.

## Majeurs
- M-1 : l'écran Paramètres n'efface jamais l'identifiant fiscal ni l'adresse (le contrat et le back disent qu'une chaîne blanche efface) ; un test fige le comportement fautif. Le tarif par défaut non effaçable doit donner une erreur de champ.
- M-2 : aucun plafond sur les montants ; 1e15 millimes accepté à l'ouverture puis 500 à l'émission (débordement `multiplyExact`). Plafond unique 100 000 000 millimes partout.

## Trous de tests révélés par mutation
Avoir recalculé au taux courant (O), allocation de numéro avec commit (Q), patient archivé (T1), VERSION_CONFLICT d'ouverture (E) ; `@PreAuthorize` sans test de valeur (D-54).

## Mineurs
m-1 V5 découpée : décision CEO, V5 figée au commit du lot 1, T4 crée V5_1 ; m-2 coercion Jackson (D-55) ; m-3 constante morte ; m-4 sous-chaînes courtes face à des données aléatoires ; m-5 règles ArchUnit sans test négatif / allowEmpty ; m-6 valeur rejetée non testée dans les logs ; m-7 CHECK de cohérence de la facture (D-52) ; m-8 GRANT UPDATE trop large (D-52) ; m-9 a11y du dialogue ; m-10 mock de régularisation divergent ; m-11 sans suite.

## Suggestion retenue
Ligne textuelle d'essai dans le corps de la facture (« Facture d'essai »), pas seulement le filigrane.

## Choix acceptés
`FOR UPDATE` + `toucher()` à la place de `PESSIMISTIC_FORCE_INCREMENT` (NOWAIT d'Hibernate) ; lecture et émission idempotente auditées ; bandeau d'essai dans Paramètres seulement ; V5 en un fichier ; exclusion de T4 à T8 du test de contrat ; bundle initial 653,12 kB (D-21).

## Dette : section 10 de dette-technique.md (D-48 à D-57).
## Le lot 2 (T4 à T9) peut démarrer après correction de M-1 et M-2.
