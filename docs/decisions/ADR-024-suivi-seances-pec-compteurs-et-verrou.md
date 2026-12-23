# ADR-024 : Suivi des séances d'une PEC (compteurs calculés, séance hors accord, verrou de la PEC)

Statut : ACCEPTÉ pour S4 (complète ADR-018 et ADR-012). Date : 2026-11-15. **Amendements : v0.2 (2026-11-20, voir plus bas), v0.3 (2026-11-21, ordre global étendu à l'encaissement).** Hypothèses : H14, H19, H24. Stories : S4 (critères 3 à 8, 16, 19), S6a, S6b.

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
3. **`hors_accord` est un attribut de la séance** (ADR-012), posé quand on passe un rendez-vous à EFFECTUE (ou qu'on rattache après coup un rendez-vous EFFECTUE) alors que le verdict est HORS_ACCORD (`restantes = 0` avec un accord ACCORDEE, REDUITE ou REFUSEE) ET que l'appelant a confirmé (`confirmerHorsAccord = true`). Sans confirmation : 409 `HORS_ACCORD_CONFIRMATION_REQUISE`, rien n'est écrit. Quitter EFFECTUE, ou détacher le rendez-vous de la PEC, remet `hors_accord` à faux. Contrainte de base : `CHECK (NOT hors_accord OR (statut = 'EFFECTUE' AND pec_id IS NOT NULL))`.
4. **Port `ControleAccord` défini dans `rendezvous`, implémenté par `priseencharge`** (signature REDÉFINIE par l'amendement). `rendezvous` ne connaît pas la PEC. `priseencharge` dépend de `rendezvous` (service de lecture des compteurs bruts) et jamais l'inverse (règle ArchUnit).
5. **Verrou de la PEC** : tout changement qui peut modifier les compteurs (passage à EFFECTUE, retour depuis EFFECTUE, rattachement ou détachement d'un rendez-vous) prend `SELECT ... FOR UPDATE` sur la ligne `prise_en_charge` (`@Lock(PESSIMISTIC_WRITE)`) AVANT de compter, dans la transaction qui écrit le rendez-vous. Sous READ COMMITTED, la seconde transaction attend le verrou puis compte avec un instantané qui voit le commit de la première : deux saisies simultanées à `restantes = 1` donnent une séance normale et une demande de confirmation. **L'ordre des verrous est fixé par l'amendement (praticien, puis PEC).**
6. **Rattachement** : une PEC ne reçoit que des rendez-vous du MÊME patient (clé étrangère composite `(pec_id, patient_id, cabinet_id)`), et seulement tant que son cycle est BROUILLON ou CONFIRMEE (sinon 409 `PEC_VERROUILLEE`). Rattacher un rendez-vous déjà EFFECTUE réévalue le verdict avec la même confirmation.
7. **Pastille de l'agenda** : la liste des rendez-vous reçoit un résumé de PEC par lot (une requête groupée par page, pas de N+1) via un port `ResumesPec` défini dans `rendezvous` et implémenté par `priseencharge`.

## Conséquences
- Pas de compteur à resynchroniser ; les corrections EFFECTUE -> ABSENT (S4-8) se reflètent immédiatement.
- Une requête groupée supplémentaire par ouverture de PEC et par page d'agenda : négligeable à l'échelle d'un cabinet.
- Cas non couvert, assumé : accord réduit en dessous des séances déjà faites (`depassement > 0`) ; affiché, non corrigé automatiquement.

## Tests exigés (avant code)
`ReglesPecTest` (sans Spring) : table des compteurs (accord en attente, accordé, réduit, refusé, dépassement) ; seuil d'alerte (2 oui, 3 non, accord en attente non). Intégration : deux threads qui marquent EFFECTUE à `restantes = 1` ; rattachement d'un rendez-vous d'un autre patient refusé par la base ; `hors_accord` remis à faux en quittant EFFECTUE ; aucune requête par rendez-vous dans la liste (compteur de requêtes).

## Amendement v0.2 (2026-11-20, plan S4 v0.3) : S3 livrée et séances rétroactives (S4-19)
Contexte : S3 a livré le verrou sur le praticien (ADR-022, `Praticiens.verrouiller`, `FOR UPDATE` sur `utilisateur`) ; le point 5 ci-dessus parlait de « PEC puis rendez-vous » sans connaître ce verrou. S4-19 demande le rattachement après coup d'une série ou d'un rendez-vous déjà EFFECTUE.
1. **Ordre global des verrous, sans exception : (1) praticien, (2) PEC, (3) lignes de `rendez_vous`** (optimiste, `@Version`). Le verrou praticien n'est pris que par `rendezvous` (création de série, replanification, retour à un statut qui occupe le créneau) ; le verrou PEC l'est par `ControleAccordPec` (appelé par `rendezvous` APRÈS le verrou praticien) et par `PecService`. Interdit : prendre le verrou praticien en tenant une PEC ; verrouiller deux PEC dans une même transaction. Un test déterministe (une connexion tient la PEC, une seconde tente `FOR UPDATE NOWAIT` sur le praticien) et une règle ArchUnit (`priseencharge` n'appelle pas `Praticiens.verrouiller`) le garantissent. (Étendu par l'amendement v0.3.)
2. **Signature du port** : `PlacesPec verrouillerEtLire(UUID pecId, UUID patientId)` remplace `Verdict verifier(pecId, nouveau)`. Elle verrouille la PEC, applique 404 (autre cabinet), 400 `pecId` `INVALID` (autre patient), 409 `PEC_VERROUILLEE`, et renvoie `PlacesPec(accordEnAttente, placesNormales)` avec `placesNormales = max(0, autorisees - faites)` lu après le verrou. Le verdict `OK | SANS_ACCORD | HORS_ACCORD` est dérivé par la fonction pure `Repartition.repartir(places, nbEffectues)` de `rendezvous`, ce qui sert aussi bien un rendez-vous qu'un lot (série).
3. **Règle de rétroactivité (S4-19)** : `hors_accord` ne dépend QUE des places normales restantes ; il n'existe aucune comparaison entre la date d'une séance et la date de création ou d'édition de la PEC. Accord EN_ATTENTE : jamais hors accord (« sans accord » à l'affichage). Dans un lot, les séances sont ordonnées par `debut` puis `id` et les dernières sont hors accord (choix sans effet sur les compteurs). Tout ou rien : un surplus sans confirmation annule tout le lot (409 avec `nbHorsAccord`).
4. **Un rendez-vous déjà rattaché à une autre PEC se détache d'abord** (409 `RDV_DEJA_RATTACHE`) : jamais deux verrous de PEC.
5. Aucune promotion automatique : un accord qui augmente ou un détachement ne change pas `hors_accord` des autres séances.
6. Droit SQL : `GRANT UPDATE (pec_id) ON serie_seances` (par colonne) dans `V4`.

## Amendement v0.3 (2026-11-21, plan S6a v0.2) : ordre global étendu à l'encaissement et à la numérotation
Contexte : S6a ajoute deux verrous (la créance, le compteur de numérotation) et un appel de `facturation` quand une séance quitte EFFECTUE.
1. **Ordre global, sans exception : (1) praticien, (2) PEC, (3) ligne `rendez_vous`, (4) ligne `encaissement`, (5) ligne `compteur_numerotation`.** Aucun flux ne remonte dans cet ordre.
2. **Ouvrir un encaissement** : si la séance a une PEC, verrou `FOR UPDATE` de la PEC par `PecLecture.verrouillerEtLireTarif` (le contrôle de la clé étrangère `encaissement.pec_id` prendrait sinon un verrou partagé sur la PEC, en interblocage possible avec `changerStatut` qui tient la PEC puis écrit le rendez-vous) ; puis le rendez-vous en lecture partagée (`FOR SHARE`, relit statut et `pec_id` ; un `pec_id` changé depuis la première lecture donne 409 `VERSION_CONFLICT`) ; puis INSERT (`ux_encaissement_rdv` arbitre les ouvertures concurrentes).
3. **Payer, annuler, émettre une facture ou un avoir, corriger** : verrou de l'encaissement `FOR UPDATE` puis incrément explicite de version (`toucher()`), et non `PESSIMISTIC_FORCE_INCREMENT` qu'Hibernate exécute en `NOWAIT` (la requête perdante échouerait en 500 au lieu d'attendre) ; la séance est relue (lecture simple, sans verrou) ; l'allocation d'un numéro vient en dernier.
4. **Quitter EFFECTUE** (`changerStatut`) : praticien (si le chemin le prend), PEC, verrou `FOR UPDATE` du rendez-vous (nouveau, seulement ce chemin), PUIS port `GardeStatutSeance` (verrou de l'encaissement). Le verrou du rendez-vous AVANT la garde garantit que la garde voit une créance ouverte en parallèle.
5. Interdits (règles ArchUnit) : `facturation` n'appelle pas `Praticiens.verrouiller` ; seul `PecLecture` verrouille une PEC depuis `facturation` ; `priseencharge` n'appelle jamais `facturation` ; `rendezvous` n'appelle `facturation` que par le port (une seule implémentation, R9).
6. Courses résiduelles, neutres : une créance ouverte en même temps que la séance sort d'EFFECTUE ne peut recevoir aucun paiement (le paiement relit EFFECTUE sous verrou, 409).
7. Tests : ordre déterministe (une connexion tient l'encaissement, une seconde tente `FOR UPDATE NOWAIT` sur la PEC puis le rendez-vous) ; sortie contre paiement ; ouverture contre sortie.

## Amendement v0.4 (2026-11-22, plan S6b v0.1, ADR-029 points 3 et 6)
- `depassement` (séances faites au-delà d'un accord réduit après coup) est traité par S6b : ces séances sont `AU_DELA_ACCORD` (non facturables, listées, les plus récentes exclues en premier). Séances `HORS_ACCORD` et `ENCAISSEE_HORS_CNAM` exclues aussi.
- Gardes (lot 2) : la sortie d'EFFECTUE d'une séance sur une facture CNAM active est refusée (409 `SEANCE_FACTUREE`, vérifiée AVANT le retour anticipé « pas de créance ») ; le détachement d'une PEC (méthode ajoutée au port `GardeStatutSeance`, `verifierDetacherDePec`) aussi ; la réouverture d'une PEC facturée est refusée (409 `PEC_FACTUREE`, port `GardePecFacturee` défini dans `priseencharge`, implémenté par `facturation`, jamais d'appel inverse). Ordre global des verrous inchangé : la génération prend le verrou de la PEC puis le compteur, jamais le praticien ni la créance.
- Lot 1 (livré) : lecture seule, aucun verrou (`PecLecture.lireFacturation`).

## Amendement v0.6 (2026-11-29, plan S7a, ADR-031 point 9, revue du lot 1) : la déclaration entre dans l'ordre global
- Ordre global COMPLET : (1) praticien, (2) PEC, TRIÉES par identifiant quand il y en a plusieurs, (3) rendez-vous, (4) encaissement, (5) déclaration, (6) compteur de numérotation. Jamais de retour en arrière : la déclaration est prise APRÈS toute PEC et jamais avant ; elle ne retient pas la PEC liée.
- Flux du lot 1 : ajout = PEC des factures (projection puis `FOR UPDATE` trié, `PecPourDeclaration.verrouiller`) puis déclaration ; retrait et changement de bureau = déclaration seule ; avoir = PEC puis lecture du lien sans verrou. Aucun de ces flux ne prend le verrou praticien.
- Le tri est celui de `UUID.compareTo` (un ordre total identique pour tous les appelants ; il n'a pas à coïncider avec l'ordre de l'index PostgreSQL).
