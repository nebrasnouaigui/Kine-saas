# Revue S6b lot 1 : mémoire de séances et aperçu de la facture PEC

Rapport du `reviewer` (lecture seule), enregistré par le CEO (version condensée). Branche `story/s6b-facture-pec`, code non commité (plan : `392d759`). `mvn verify` (copie) : 1265 verts ; `npm test` : 966 verts ; e2e non rejoués par le reviewer (testeur : 17 nouveaux verts, non-régression ciblée 101 verts).

## Verdict : FEU VERT AVEC RÉSERVES
Aucun bloquant. Un trou de test (M-1) et deux défauts cosmétiques corrigés avant commit.

## Mutation sur copies : back 15 mutants (11 tués), front 5 (5 tués)
Survivants : M7 (fuseau UTC de l'aperçu : gap réel, voir M-1) ; M6 et M6b (filtres de cabinet de `effectuesDeLaPec` et `rendezVousSansPec` : défense en profondeur, le filtre amont suffit, test de repository en dette D-76) ; M9 (`no-store` de la mémoire : équivalent, Spring Security l'ajoute déjà).

## Majeur (corrigé avant commit)
**M-1.** Le test de limite de fuseau (31 décembre 23:30 UTC = 1er janvier à Tunis) n'existait que pour la mémoire. `FacturePecService.jour()` n'avait aucun test équivalent : les dates des lignes de l'aperçu sont montrées au kiné et reprises à la génération (T3). Ajouter le test dans `FacturationPecApiTest`.

## Mineurs
COSM-1 (formulaire PEC : champs étirés, lignes qui se touchent) et COSM-2 (numéro d'essai coupé au tiret) : corrigés. Duplication entre les deux services et double lecture du cabinet : D-77.

## Conforme
DTO sans téléphone, date de naissance, affiliation ni nom d'assuré ; 404 uniforme (PEC d'un autre cabinet, patient archivé) ; audit avec `patient_id` dans la transaction ; permissions `FACTURE_PEC_GERER` et `MEMOIRE_SEANCES_LIRE` pour le KINE seulement, une ligne pour changer ; millimes entiers, `CalculFacture.depuisTtc` sur le total (115 000 donne 107 477 / 7 523) ; `BaseFacturePec` avec un seul `@Bean` figé par test et règle ArchUnit ; front sans appel HTTP sans permission, CSS logiques, `data-testid` uniques ; contrat 0.9.0 additif ; fins de ligne de `fr.json` et `ar.json` inchangées (diff de 64 lignes).

## Choix acceptés
Types imbriqués dans `PecLecture` avec règle ArchUnit comparée par classe de premier niveau ; aperçu sans verrou (le verrou vient avec T3) ; audit en transaction non `readOnly` ; bouton « Générer » désactivé par constante ; `premiereSeance` et `derniereSeance` requises et nullables.

## Dette
D-69 à D-84, section 12 de `dette-technique.md`.
