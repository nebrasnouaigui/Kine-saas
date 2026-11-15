# ADR-018 : Statuts de PEC à deux axes (accord, cycle)

Statut : ACCEPTÉ avec l'amendement v0.3 (QO-35 répondue : « Confirmée » = validation interne ; à confirmer par la sœur). Date : 2026-11-15. Hypothèses : H2, H14, H19. Stories : S4, S6b, S7a.

## Contexte
Kine PRO affiche une PEC « Brouillon -> Confirmée -> Déposée -> Remboursée » [O]. Les sources publiques décrivent un accord CNAM qui peut être en attente, accordé, réduit ou refusé [S 2017]. Fusionner les deux dans un seul champ force des états impossibles (« Déposée et accord en attente ») ou perd l'information « réduit ». Alternative non exclue à l'origine : « Confirmée » chez Kine PRO pourrait signifier « accord reçu » (QO-35) : écartée par l'amendement v0.3.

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
  1. (RÉÉCRIT, voir amendement) Confirmer exige : code complet, n° d'assuré complet, `nb_prescrites > 0`, tarif renseigné ; PAS d'accord requis.
  2. `REFUSEE` interdit `CONFIRMEE` ; passer à `REFUSEE` depuis `CONFIRMEE` est permis (l'accord est une information reçue de la CNAM) mais la PEC doit alors être rouverte avant de pouvoir être reconfirmée.
  3. (RÉÉCRIT, voir amendement) Après `CONFIRMEE`, code, n° d'assuré, tarif et séances prescrites sont figés ; accord et `nb_autorisees` restent modifiables jusqu'à `DEPOSEE`.
  4. `DEPOSEE` et `REMBOURSEE` rendent la PEC non modifiable ; remboursement partiel : la PEC reste `DEPOSEE` avec un indicateur « partiel » calculé (montant reçu < montant facturé), jamais un troisième statut.
- Les compteurs (faites, planifiées, restantes) ne sont PAS des statuts : calculés par requête (ADR-024).
- UI : un badge principal (cycle) et une pastille secondaire (accord), pour éviter la complexité de trois objets avec trois jeux de statuts relevée chez Kine PRO.
- Si la sœur répond qu'il n'existe pas de statut d'accord distinct : `statut_accord` est dérivé de `nb_autorisees` (0 + EN_ATTENTE).

## Tests exigés (avant code)
`ReglesPecTest` : table complète des transitions autorisées et interdites (un cas par paire) ; confirmation incomplète refusée avec liste des champs manquants ; `REDUITE` déduit. Intégration : S4 critères 1, 2, 12, isolation, audit.

## Conséquences
- Le câblage S7a (déclaration -> DEPOSEE, remboursement -> REMBOURSEE) passe par une interface du module `priseencharge` (`marquerDeposee(ids)`, `marquerRemboursee(id, ...)`), pas par l'API REST.
- Les valeurs `DEPOSEE` et `REMBOURSEE` sont déjà dans le CHECK dès S4 (migration unique), mais inatteignables jusqu'à S7a.

## Amendement v0.3 (2026-11-15) : « Confirmée » = validation interne (QO-35 répondue par le CEO, à confirmer par la sœur)

L'alternative « Confirmée = accord reçu » est écartée ; le modèle à deux axes est conservé. Ce qui change :
- **Invariant 1 réécrit.** Confirmer exige : code complet (bureau, année, n° d'ordre), n° d'assuré complet (racine ET clé), `nb_prescrites > 0`, tarif CNAM renseigné (> 0). Il n'exige PLUS ni `nb_autorisees > 0` ni un accord ACCORDEE ou REDUITE : confirmer n'est pas un accord CNAM. Le statut d'accord est INCHANGÉ par la confirmation. Règle ajoutée par l'architecte, à valider par le PO : une PEC dont l'accord est REFUSEE ne se confirme pas.
- **Invariant 3 réécrit.** Après CONFIRMEE sont figés : code, n° d'assuré, tarif CNAM, nombre de séances prescrites (ce sont les données de la facture). Une modification de ces champs exige la réouverture auditée (`/reouverture`, retour à BROUILLON). Restent MODIFIABLES sans réouverture, avec audit, tant que le cycle est CONFIRMEE : l'accord (`/accord`) et `nb_autorisees`, parce que l'accord de la CNAM arrive souvent APRÈS la validation interne [S 2017] ; ils se figent à DEPOSEE (et dès qu'une facture active existe, S6b : 409 `FACTURE_ACTIVE`). Écart avec le PRD (S4-12 : « la modification ultérieure des séances autorisées demande une réouverture ») : à valider par le PO ; sinon l'enregistrement d'un accord tardif imposerait réouverture puis reconfirmation.
- **Représentation.** Le cycle reste UNE colonne linéaire `statut_cycle` (BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE) : DEPOSEE implique CONFIRMEE, ce qui interdit par construction l'état « déposée mais pas confirmée » que trois colonnes indépendantes (accord, suivi interne, cycle CNAM) autoriseraient sans CHECK croisé. Le vocabulaire du PRD est préservé à l'écran : « suivi interne » = BROUILLON ou CONFIRMEE (confirmée reste vrai après dépôt) ; « cycle CNAM » = DEPOSEE ou REMBOURSEE. Si la sœur impose un jour des états indépendants, scinder en deux colonnes est une migration additive simple.
- S4 ne pose jamais DEPOSEE ni REMBOURSEE (S4-17) : aucune méthode de `ReglesPec` appelée par l'API de S4 ne les produit ; `marquerDeposee` et `marquerRemboursee` n'existent qu'avec S7a.
- Réouverture : sans facture avant S6b, elle ne vérifie que `statut_cycle = CONFIRMEE` ; le contrôle « facture active » (409 `FACTURE_ACTIVE`) et son port sont créés par S6b, pas avant.
- Compteurs et séance hors accord : ADR-024.
- Tests ajoutés à `ReglesPecTest` : confirmation sans accord accordé (statut d'accord inchangé) ; confirmation refusée si REFUSEE ; confirmation incomplète avec liste des champs manquants ; accord enregistrable en CONFIRMEE ; accord non modifiable en DEPOSEE ; tarif non modifiable en CONFIRMEE ; réouverture rend le tarif modifiable.
