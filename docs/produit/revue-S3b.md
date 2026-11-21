# Revue S3b : jours fériés du cabinet

Rapport du `reviewer` (lecture seule), enregistré par le CEO (condensé). Branche `story/s3b-jours-feries`, code non commité. npm test 511 verts ; mvn verify 827 tests dont 1 rouge flaky hors S3b ; mutations sur copies (11 back, 7 front) presque toutes détectées.

## Verdict : code S3b OK ; feu vert suspendu à M-1 (corrigé ensuite)
Isolation, droits, migration V4_2, audit, générateur, contrat 0.7.0 et front conformes. Oracle des 7 200 combinaisons indépendant du code testé.

## Majeur
- M-1 : `PecConfidentialiteTest` (S4) fait `doesNotContain("88")` sur un chiffré aléatoire : ~1 % de rouge par exécution. Sentinelles longues.

## Mineurs
m-1 course sur doublon sans vérifier le code d'erreur ; m-2 assertion AssertJ à un seul nom de contrainte ; m-3 règle ArchUnit redondante ; m-4 test i18n par liste manuelle ; m-5 basculement d'année non testé ; m-6 focus et annonce de la confirmation de suppression ; m-7 aria-labelledby statique, testid dupliqué ; m-8 mock sans contrôle from/to ; m-9 libellé libre dans l'audit (D-43) ; m-10 e2e : balayage et horloge (D-45) ; m-11/m-12 sans suite.

## Choix acceptés
Libellé vide -> REQUIRED ; `sauterJoursFeries=false` sans lecture des fériés ; avertissement calculé côté front (D-42) ; 0 séance : rien (critère S3b-3.4) ; année non affichée invisible (D-40) ; DELETE physique audité avec date et libellé conservés dans l'audit ; V4_2 (D-46) ; bundle initial 652,73 kB (D-21).

## Dette : section 9 de dette-technique.md (D-40 à D-46).
