# ADR-018 : Statuts de PEC à deux axes (accord, cycle)

Statut : PROPOSÉ (S4 démarrable ; câblage de « Confirmée » conditionné à QO-35). Date : 2026-11-15. Hypothèses : H2, H14, H19. Stories : S4, S6b, S7a.

## Contexte
Kine PRO affiche une PEC « Brouillon -> Confirmée -> Déposée -> Remboursée » [O]. Les sources publiques décrivent un accord CNAM qui peut être en attente, accordé, réduit ou refusé [S 2017]. Fusionner les deux dans un seul champ force des états impossibles (« Déposée et accord en attente ») ou perd l'information « réduit ». Alternative non exclue : « Confirmée » chez Kine PRO pourrait signifier « accord reçu » (QO-35).

## Options
1. Un seul statut à valeurs mélangées : simple, ambigu, ingérable si QO-35 tranche autrement.
2. **Deux colonnes indépendantes, transitions contrôlées par une classe pure.**
3. Historique d'événements complet (event sourcing) : surdimensionné.

## Décision
- Option 2 sur `prise_en_charge` :
  - Axe A, `statut_accord` : `EN_ATTENTE` (défaut), `ACCORDEE`, `REDUITE`, `REFUSEE`. Porte aussi `nb_prescrites` (jamais écrasé) et `nb_autorisees` ; `REDUITE` est posé quand `nb_autorisees < nb_prescrites`, `ACCORDEE` sinon (S4 critère 2).
  - Axe B, `statut_cycle` : `BROUILLON` (défaut), `CONFIRMEE`, `DEPOSEE`, `REMBOURSEE`.
- Qui écrit quoi :
  - Axe A : le kiné (et la secrétaire seulement si H11 le permet) par `POST /pec/{id}/accord`. Corrections entre valeurs permises, chacune auditée.
  - Axe B : `BROUILLON -> CONFIRMEE` et réouverture `CONFIRMEE -> BROUILLON` par actions explicites de S4 (`/confirmation`, `/reouverture`, auditées) ; `CONFIRMEE -> DEPOSEE` UNIQUEMENT par le dépôt d'une déclaration (S7a) ; `DEPOSEE -> REMBOURSEE` UNIQUEMENT par l'enregistrement d'un remboursement (S7a). Aucun `PATCH` libre de `statut_cycle` dans l'API.
- Invariants (classe pure `ReglesPec`, testée sans Spring) :
  1. Confirmer exige : code complet, n° d'assuré complet, `nb_autorisees > 0`, tarif renseigné, `statut_accord` in (`ACCORDEE`, `REDUITE`). Vrai sous les deux lectures de QO-35 (autorisées > 0 implique qu'un accord a été saisi) : seul le libellé de l'écran dépend de la réponse.
  2. `REFUSEE` interdit `CONFIRMEE` et au-delà ; passer à `REFUSEE` depuis `CONFIRMEE` exige la réouverture préalable.
  3. Après `CONFIRMEE`, `nb_autorisees`, tarif et n° d'assuré sont figés : modification = réouverture auditée ; la réouverture est refusée (409 `FACTURE_ACTIVE`) tant qu'une facture non annulée existe (ADR-016 : l'annuler d'abord).
  4. `DEPOSEE` et `REMBOURSEE` rendent la PEC non modifiable ; remboursement partiel : la PEC reste `DEPOSEE` avec un indicateur « partiel » calculé (montant reçu < montant facturé), jamais un troisième statut.
- Les compteurs (faites, planifiées, restantes) ne sont PAS des statuts : calculés par requête (overview §9).
- UI : un badge principal (cycle) et une pastille secondaire (accord), pour éviter la complexité de trois objets avec trois jeux de statuts relevée chez Kine PRO.
- Si la sœur répond que « Confirmée » = « accord reçu » (axes fusionnés) : le modèle reste un sur-ensemble ; on masque l'axe A ou on le déduit, sans migration destructive. Si elle répond qu'il n'existe pas de statut d'accord distinct : `statut_accord` est dérivé de `nb_autorisees` (NULL = EN_ATTENTE).

## Tests exigés (avant code)
`ReglesPecTest` : table complète des transitions autorisées et interdites (un cas par paire) ; confirmation incomplète refusée avec liste des champs manquants ; réouverture refusée avec facture active ; `REDUITE` déduit. Intégration : S4 critères 1, 2, 12, isolation, audit.

## Conséquences
- Le câblage S7a (déclaration -> DEPOSEE, remboursement -> REMBOURSEE) passe par une interface du module `priseencharge` (`marquerDeposee(ids)`, `marquerRemboursee(id, ...)`), pas par l'API REST.
- Les valeurs `DEPOSEE` et `REMBOURSEE` sont déjà dans le CHECK dès S4 (migration unique), mais inatteignables jusqu'à S7a.
