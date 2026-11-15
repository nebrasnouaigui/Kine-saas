# ADR-024 : Suivi des séances d'une PEC (compteurs calculés, séance hors accord, verrou de la PEC)

Statut : ACCEPTÉ pour S4 (complète ADR-018 et ADR-012). Date : 2026-11-15. Hypothèses : H14, H19. Stories : S4 (critères 3 à 8, 16), S6a, S6b.

## Contexte
S4 doit afficher autorisées, faites, planifiées, restantes et alerter, et empêcher qu'une séance soit comptée au-delà de l'accord sans confirmation explicite. Deux saisies simultanées (deux onglets, secrétaire et kiné) ne doivent pas dépasser l'accord. Le modèle indicatif d'`overview.md` §9 posait déjà « calculé, jamais stocké ».

## Décision
1. **Compteurs calculés par requête groupée, jamais stockés.** Sur `rendez_vous` rattachés à la PEC (`pec_id`) :
   - `faites` = statut EFFECTUE et `hors_accord = false` ;
   - `horsAccord` = statut EFFECTUE et `hors_accord = true` ;
   - `planifiees` = statut PLANIFIE ;
   - `autorisees` = `prise_en_charge.nb_autorisees` (0 tant que l'accord est EN_ATTENTE ou REFUSEE) ;
   - `restantes` = `max(0, autorisees - faites)` ; NULL (inconnu) tant que `statut_accord = EN_ATTENTE` ;
   - `aPlanifier` = `max(0, restantes - planifiees)` ; NULL si `restantes` est NULL ;
   - `depassement` = `max(0, faites - autorisees)` : non nul seulement si l'accord est réduit APRÈS que des séances ont été faites ; aucune séance n'est modifiée automatiquement, S6b décidera du traitement ;
   - `alerte` = `restantes` non NULL et `restantes <= SEUIL_ALERTE_RESTANTES` (constante 2 dans `ReglesPec`, un seul endroit) ;
   - première et dernière séance = plus petit et plus grand `debut` (date locale du cabinet) des rendez-vous EFFECTUE de la PEC.
2. **« Sans accord » n'est pas stocké** : une séance EFFECTUE d'une PEC dont l'accord est EN_ATTENTE est « sans accord » à l'affichage (S4-7) ; l'indicateur disparaît quand l'accord arrive.
3. **`hors_accord` est un attribut de la séance** (ADR-012), posé quand on passe un rendez-vous à EFFECTUE alors que le verdict est HORS_ACCORD (`restantes = 0` avec un accord ACCORDEE, REDUITE ou REFUSEE) ET que l'appelant a confirmé (`confirmerHorsAccord = true`). Sans confirmation : 409 `HORS_ACCORD_CONFIRMATION_REQUISE`, rien n'est écrit. Quitter EFFECTUE remet `hors_accord` à faux. Contrainte de base : `CHECK (NOT hors_accord OR (statut = 'EFFECTUE' AND pec_id IS NOT NULL))`.
4. **Port `ControleAccord` défini dans `rendezvous`, implémenté par `priseencharge`** : `Verdict verifier(UUID pecId, StatutRendezVous nouveau)` avec `OK`, `SANS_ACCORD`, `HORS_ACCORD`. `rendezvous` ne connaît pas la PEC. `priseencharge` dépend de `rendezvous` (service de lecture des compteurs bruts) et jamais l'inverse (règle ArchUnit).
5. **Verrou de la PEC** : tout changement qui peut modifier les compteurs (passage à EFFECTUE, retour depuis EFFECTUE, rattachement ou détachement d'un rendez-vous) prend `SELECT ... FOR UPDATE` sur la ligne `prise_en_charge` (`@Lock(PESSIMISTIC_WRITE)`) AVANT de compter, dans la transaction qui écrit le rendez-vous. Sous READ COMMITTED, la seconde transaction attend le verrou puis compte avec un instantané qui voit le commit de la première : deux saisies simultanées à `restantes = 1` donnent une séance normale et une demande de confirmation. Ordre fixe des verrous : PEC puis rendez-vous (pas d'interblocage).
6. **Rattachement** : une PEC ne reçoit que des rendez-vous du MÊME patient (clé étrangère composite `(pec_id, patient_id, cabinet_id)`), et seulement tant que son cycle est BROUILLON ou CONFIRMEE (sinon 409 `PEC_VERROUILLEE`). Rattacher un rendez-vous déjà EFFECTUE réévalue le verdict avec la même confirmation.
7. **Pastille de l'agenda** : la liste des rendez-vous reçoit un résumé de PEC par lot (une requête groupée par page, pas de N+1) via un port `ResumesPec` défini dans `rendezvous` et implémenté par `priseencharge`.

## Conséquences
- Pas de compteur à resynchroniser ; les corrections EFFECTUE -> ABSENT (S4-8) se reflètent immédiatement.
- Une requête groupée supplémentaire par ouverture de PEC et par page d'agenda : négligeable à l'échelle d'un cabinet.
- Cas non couvert, assumé : accord réduit en dessous des séances déjà faites (`depassement > 0`) ; affiché, non corrigé automatiquement.

## Tests exigés (avant code)
`ReglesPecTest` (sans Spring) : table des compteurs (accord en attente, accordé, réduit, refusé, dépassement) ; seuil d'alerte (2 oui, 3 non, accord en attente non). Intégration : deux threads qui marquent EFFECTUE à `restantes = 1` ; rattachement d'un rendez-vous d'un autre patient refusé par la base ; `hors_accord` remis à faux en quittant EFFECTUE ; aucune requête par rendez-vous dans la liste (compteur de requêtes).
