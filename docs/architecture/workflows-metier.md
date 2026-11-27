# Workflows métier : statuts, transitions, gardes et messages

Version 0.1, 2026-11-24. Source de vérité des statuts et des transitions de l'application. Document de cartographie : il décrit ce qui existe, il ne corrige rien. Aucune donnée réelle ni nominative.

## 0. Comment lire ce document

Public : une personne qui ne code pas. Phrases courtes. Les noms techniques (par exemple `EFFECTUE`) sont donnés entre parenthèses ou en code, pour pouvoir les retrouver dans l'écran, l'API ou la base.

Trois niveaux de certitude, toujours marqués :
- **[CODE]** : constaté en lisant le code du back-end au 2026-11-24 (branche `story/s7a-declaration`, dernier commit de code : `880eeec`).
- **[DOC]** : écrit dans les ADR, le PRD ou les stories, mais pas vérifié dans le code.
- **À CONFIRMER** : hypothèse ou point qui dépend de la sœur kiné, du comptable ou du CEO. Rien n'est inventé : la section 5 les rassemble.

Les déclarations CNAM (story S7a) ne sont pas dans le code. Leur section (2.9) est PROVISOIRE : elle reprend les critères de `stories.md` et les hypothèses `H7a-n` de `questions-ouvertes.md`.

### Légende des couleurs sémantiques (pour la future interface)

| Couleur | Sens | Exemple |
|---|---|---|
| Neutre | Rien à faire, ou pas encore commencé | Brouillon, Prévue |
| En cours | Quelque chose est en route, on attend un événement | Accord en attente, Payé en partie |
| Succès | Terminé comme prévu | Faite et payée, Remboursée |
| Attention | Une décision ou une vérification est utile, sans blocage | Presque épuisé, À régulariser |
| Erreur | Bloqué ou refusé, une action corrective est nécessaire | Accord refusé, Facture annulée |

Règle proposée : la couleur ne porte jamais seule l'information. Toujours un mot (et une icône) à côté, pour l'accessibilité et pour le passage en arabe (lecture de droite à gauche).

### Rôles et droits utilisés partout (source : `Permissions.java`, ADR-005) [CODE]

| Rôle | Droits utiles pour ce document |
|---|---|
| KINE | Tous les droits, dont : écrire une PEC (`PRISE_EN_CHARGE_ECRIRE`), annuler un paiement, émettre un avoir, corriger un encaissement (`ENCAISSEMENT_ANNULER`), facture CNAM (`FACTURE_PEC_GERER`), mémoire de séances (`MEMOIRE_SEANCES_LIRE`) |
| SECRETAIRE | Lire et écrire patients et agenda, lire les PEC (`PRISE_EN_CHARGE_LIRE`), encaisser (`ENCAISSER` : ouvrir un encaissement, payer, émettre et lire une facture hors CNAM ou un reçu, caisse, impayés) |

Dans les tableaux, « Kiné » veut dire KINE seul, « Kiné ou secrétaire » veut dire les deux rôles. Le cabinet cible peut être un kiné seul, un kiné avec secrétaire(s) ou plusieurs kinés : aucune règle ne suppose « une seule personne ».

---

## 1. Vue d'ensemble du parcours

Le parcours complet, du patient au remboursement. Les cases en pointillé n'existent pas encore (S7a, S7b).

```mermaid
flowchart TD
    P["Patient (fiche, consentement)"] --> Q{"Le patient est-il pris en charge par la CNAM ?"}
    Q -- "Non, il paie tout" --> RDV
    Q -- "Oui" --> PEC["PEC : brouillon, accord, confirmation"]
    PEC --> RDV["Séances : prévue, faite, absente, annulée"]
    RDV --> ENC["Encaissement de la séance faite (montant figé)"]
    ENC --> PAY["Paiements du patient (ajout seul)"]
    PAY --> DOC{"Quel document pour le patient ?"}
    DOC -- "Hors CNAM ou séance hors accord" --> FAC["Facture avec TVA (une par séance)"]
    DOC -- "Part patient d'une PEC" --> REC["Reçu non fiscal (un par paiement)"]
    RDV --> FPEC["Facture CNAM de la PEC confirmée (à la demande)"]
    PEC --> FPEC
    FPEC --> DECL["Déclaration CNAM (S7a, à venir)"]
    DECL --> DEP["Dépôt : fichier remis sur clé USB (S7b, à venir), PEC passe à Déposée"]
    DEP --> REMB["Remboursement par la CNAM : PEC passe à Remboursée"]
    FAC -- "erreur" --> AV1["Avoir (annule la facture)"]
    FPEC -- "erreur" --> AV2["Avoir (annule la facture CNAM)"]
    style DECL stroke-dasharray: 5 5
    style DEP stroke-dasharray: 5 5
    style REMB stroke-dasharray: 5 5
```

Trois idées à retenir :
1. **Une séance est faite d'abord, encaissée ensuite, facturée après.** Chaque étape fige ce qui précède : une fois facturée, une séance ne peut plus changer de statut sans avoir annulé la facture par un avoir.
2. **Rien ne se supprime.** On annule par une écriture inverse (annulation de paiement, avoir). Les numéros restent utilisés (numérotation sans trou, ADR-016).
3. **Deux circuits d'argent, qui ne se recouvrent pas** (base « part CNAM », ADR-029) : le patient paie sa part (reçu) ou tout (facture) ; la CNAM paie sa part (facture CNAM, puis déclaration). Ce choix de base est une hypothèse (QO-42b, À CONFIRMER).

### 1.1 Qui peut quoi (résumé des droits sur le parcours) [CODE]

| Action | Kiné | Secrétaire |
|---|---|---|
| Créer ou modifier une PEC, enregistrer l'accord, confirmer, rouvrir | Oui | Non (lecture seule) |
| Planifier une séance, la marquer faite, absente, annulée | Oui | Oui |
| Marquer faite une séance au-delà de l'accord (confirmation « hors accord ») | Oui | Non (403, voir trou n°11) |
| Rattacher une série à une PEC | Oui | Non |
| Rattacher ou détacher UN rendez-vous | Oui | Oui (voir trou n°12) |
| Ouvrir un encaissement, enregistrer un paiement, émettre une facture hors CNAM | Oui | Oui |
| Annuler un paiement, émettre un avoir, corriger un encaissement | Oui | Non |
| Aperçu, génération, lecture, impression d'une facture CNAM | Oui | Non |
| Mémoire de séances | Oui | Non |

---

## 2. Les objets, un par un

### 2.1 PEC, axe A : l'accord de la CNAM

Une PEC (prise en charge) a DEUX statuts indépendants (ADR-018). Ici, le premier : ce que la CNAM a répondu. [CODE : `StatutAccord`, `ReglesPec`]

Le kiné donne une **décision** (en attente, accordée, refusée) et un nombre de séances autorisées. Le statut « réduit » est **déduit** : il apparaît tout seul quand le nombre autorisé est inférieur au nombre prescrit. Le nombre prescrit n'est jamais écrasé.

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE : création de la PEC
    EN_ATTENTE --> ACCORDEE : décision accordée, autorisées >= prescrites
    EN_ATTENTE --> REDUITE : décision accordée, autorisées < prescrites
    EN_ATTENTE --> REFUSEE : décision refusée
    ACCORDEE --> REDUITE : correction du nombre autorisé
    REDUITE --> ACCORDEE : correction du nombre autorisé
    ACCORDEE --> REFUSEE : correction
    REDUITE --> REFUSEE : correction
    REFUSEE --> ACCORDEE : correction
    REFUSEE --> REDUITE : correction
    ACCORDEE --> EN_ATTENTE : remise en attente
    REDUITE --> EN_ATTENTE : remise en attente
    REFUSEE --> EN_ATTENTE : remise en attente
```

Toute correction entre ces états est permise tant que le cycle de la PEC n'est pas Déposée ou Remboursée, et chacune est auditée. [CODE : `PecService.enregistrerAccord`, `ReglesPec.accordEnregistrable`]

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| En attente (`EN_ATTENTE`) | Enregistrer la décision de la CNAM (`POST /pec/{id}/accord`) | Kiné | Accordée, Réduite ou Refusée |
| Accordée (`ACCORDEE`) | Corriger le nombre autorisé ; passer à refusée ; remettre en attente | Kiné | Réduite, Refusée, En attente |
| Réduite (`REDUITE`) | Idem | Kiné | Accordée, Refusée, En attente |
| Refusée (`REFUSEE`) | Corriger la décision | Kiné | Accordée, Réduite, En attente. Tant qu'elle est refusée, la PEC ne se confirme pas et ne se facture pas |

Gardes de l'accord :

| Code | HTTP | Quand | Message à afficher | Déblocage |
|---|---|---|---|---|
| `PEC_VERROUILLEE` | 409 | L'accord est saisi alors que la PEC est Déposée ou Remboursée | « Cette PEC est déposée à la CNAM : l'accord ne peut plus être changé. » | Aucun chemin aujourd'hui (trou n°7). Ne peut pas arriver avant S7a |
| `VERSION_CONFLICT` | 409 | Quelqu'un a modifié la PEC entre-temps | « Cette PEC vient d'être modifiée par une autre personne. Rechargez-la, puis recommencez. » | Recharger |
| `REQUIRED` sur `nbAutorisees` | 400 | Décision « accordée » sans nombre de séances | « Indiquez le nombre de séances accordées. » | Compléter le champ |

Effets de l'accord sur le reste (règles, pas des gardes) [CODE, ADR-024] :
- Les compteurs « restantes », « à planifier » et l'alerte sont **calculés**, jamais stockés. Tant que l'accord est En attente, « restantes » est inconnu et aucune alerte n'est affichée.
- Une séance faite alors que l'accord est En attente s'affiche « sans accord » ; l'indication disparaît quand l'accord arrive.
- Si l'accord est réduit APRÈS des séances faites, il apparaît un **dépassement**. Aucune séance n'est modifiée automatiquement. Ces séances seront « au-delà de l'accord » (exclues de la facture CNAM, voir 2.7 et trou n°17).

Libellés proposés :

| État | Libellé en mots simples | Couleur | Prochaine action recommandée |
|---|---|---|---|
| `EN_ATTENTE` | « Réponse de la CNAM attendue » | En cours | « Saisir la réponse de la CNAM dès qu'elle arrive » |
| `ACCORDEE` | « Accord reçu » (+ « X séances accordées ») | Succès | Aucune pour l'accord. Voir le cycle (2.2) |
| `REDUITE` | « Accord réduit : X séances sur Y » | Attention | « Vérifier le planning : il reste X séances à faire » |
| `REFUSEE` | « Accord refusé » | Erreur | « Corriger la décision si c'est une erreur ». Sinon, aucune sortie définie (trou n°6) |

Mise en œuvre (S-UI-3b, 2026-11-26) : ces libellés sont affichés tels quels par la fiche PEC et la liste des PEC (`frontend/src/app/core/statuts/statut-pec.ts`, une ligne de test par ligne du tableau). Précisions : « Accord reçu » ajoute « X séances accordées » ; « Accord réduit : X séances sur Y » prend le singulier (« 1 séance sur 10 ») ; l'ancien libellé « Accord en attente » est remplacé par « Réponse de la CNAM attendue ».

Alerte du compteur (pastille sur la PEC et l'agenda) : « presque épuisé » quand il reste 2 séances ou moins, couleur Attention ; « épuisé » à 0. Sur la fiche PEC (S-UI-3b, U3b.3), « 0 séance restante » est une information de nuance Neutre (l'état normal d'une PEC consommée) ; la pastille de l'agenda reste en Attention. Seuil unique dans le code (`SEUIL_ALERTE_RESTANTES = 2`). [CODE]

### 2.2 PEC, axe B : le cycle

Le deuxième statut : où en est le dossier dans le circuit interne puis CNAM. [CODE : `StatutCycle`]

```mermaid
stateDiagram-v2
    [*] --> BROUILLON : création
    BROUILLON --> CONFIRMEE : confirmation (kiné)
    CONFIRMEE --> BROUILLON : réouverture (kiné)
    CONFIRMEE --> DEPOSEE : dépôt de la déclaration (S7a, à venir)
    DEPOSEE --> REMBOURSEE : remboursement enregistré (S7a, à venir)
    REMBOURSEE --> [*]
```

Aucune route ne permet d'écrire directement le cycle. Les passages vers Déposée et Remboursée n'existent pas encore dans le code : aucune méthode ne les produit. [CODE, ADR-018]

« Confirmée » veut dire **validation interne par le kiné**, pas un accord de la CNAM. [DOC : QO-35, réponse du CEO, À CONFIRMER par la sœur]

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| Brouillon (`BROUILLON`) | Modifier tous les champs (`PUT /pec/{id}`) | Kiné | Brouillon |
| | Enregistrer l'accord | Kiné | Brouillon |
| | Rattacher une série ou une séance | Kiné (série), kiné ou secrétaire (une séance) | Brouillon |
| | Confirmer (`POST /pec/{id}/confirmation`) | Kiné | Confirmée |
| Confirmée (`CONFIRMEE`) | Modifier les champs libres (fréquence, référence d'ordonnance) | Kiné | Confirmée |
| | Enregistrer ou corriger l'accord et le nombre autorisé | Kiné | Confirmée |
| | Rattacher une série ou une séance | idem | Confirmée |
| | Voir l'aperçu et générer la facture CNAM (2.7) | Kiné | Confirmée (le cycle ne change pas) |
| | Rouvrir (`POST /pec/{id}/reouverture`) | Kiné | Brouillon, sauf facture CNAM active (`PEC_FACTUREE`) |
| | Déposer (par une déclaration, S7a) | Kiné | Déposée |
| Déposée (`DEPOSEE`) | Lire. Rien d'autre aujourd'hui. Enregistrer un remboursement (S7a) | Kiné | Remboursée |
| Remboursée (`REMBOURSEE`) | Lire | Tous ceux qui lisent les PEC | Aucun : état final |

Champs figés après la confirmation (la réouverture les libère) : responsable, bureau, année, numéro d'ordre, qualité, n° d'assuré (racine et clé), nom de l'assuré, nombre de séances prescrites, tarif CNAM. Restent libres : fréquence, référence d'ordonnance, accord, nombre autorisé. [CODE : `ReglesPec.CHAMPS_FIGES_APRES_CONFIRMATION`]

Conditions pour confirmer [CODE : `ReglesPec`, `PecService.confirmer`] : code complet (bureau, année, numéro d'ordre), n° d'assuré complet (racine ET clé), au moins 1 séance prescrite, tarif CNAM supérieur à 0, accord différent de « refusé ». Aucun accord reçu n'est exigé.

Gardes du cycle :

| Code | HTTP | Quand | Message à afficher | Déblocage | Qui peut débloquer |
|---|---|---|---|---|---|
| `PEC_INCOMPLETE` | 409 | Confirmer avec des informations manquantes (la liste `champsManquants` est fournie) | « Pour confirmer cette PEC, complétez : [liste des champs]. » | Compléter les champs listés, puis confirmer | Kiné |
| `PEC_REFUSEE` | 409 | Confirmer alors que l'accord est refusé | « L'accord de la CNAM est refusé : cette PEC ne peut pas être confirmée. Si le refus est une erreur, corrigez l'accord. » | Corriger l'accord | Kiné |
| `PEC_FIGEE` | 409 | Modifier un champ figé d'une PEC confirmée (la liste est fournie) | « Cette PEC est confirmée : [champs] ne peuvent plus être modifiés. Rouvrez-la pour les changer. » | Rouvrir la PEC (si aucune facture CNAM active) | Kiné |
| `TRANSITION_INTERDITE` | 409 | Confirmer une PEC qui n'est pas en Brouillon ; rouvrir une PEC qui n'est pas Confirmée | « Cette action n'est pas possible dans l'état actuel de la PEC. Rechargez la page pour voir son état. » | Recharger | Tous |
| `PEC_VERROUILLEE` | 409 | Toute modification, accord, confirmation, réouverture, rattachement, ou changement d'une séance de la PEC, alors que le cycle est Déposée ou Remboursée | « Cette PEC est déposée ou remboursée : elle ne peut plus être modifiée. » | Aucun chemin défini (trou n°7) | Personne aujourd'hui |
| `PEC_FACTUREE` | 409 | Rouvrir une PEC qui a une facture CNAM active | « Cette PEC a une facture CNAM. Pour la rouvrir, le kiné doit d'abord annuler la facture par un avoir. » | Émettre l'avoir (2.7), puis rouvrir | Kiné (la secrétaire n'a pas ce droit, et ne peut pas rouvrir de toute façon) |
| `CODE_PEC_DEJA_UTILISE` | 409 | Un autre dossier du cabinet a le même bureau, la même année et le même numéro | « Une PEC avec ce bureau, cette année et ce numéro existe déjà. Vérifiez le code ou ouvrez le dossier existant. » | Corriger le code | Kiné |
| `VERSION_CONFLICT` | 409 | Modification simultanée | « Cette PEC vient d'être modifiée par une autre personne. Rechargez-la, puis recommencez. » | Recharger | Tous |

Libellés proposés (cycle) :

| État | Libellé en mots simples | Couleur | Prochaine action recommandée |
|---|---|---|---|
| `BROUILLON` | « Brouillon » | Neutre | « Compléter puis confirmer » (si des champs manquent, les nommer) |
| `CONFIRMEE` | « Confirmée (validée par le cabinet) » | En cours | Sans facture : « Générer la facture CNAM quand les séances sont faites ». Avec facture : « Ajouter la facture à une déclaration » (S7a, à venir) |
| `DEPOSEE` | « Déposée à la CNAM » (À CONFIRMER : sens exact, section 5) | En cours | « Aucune, en attente du remboursement de la CNAM » |
| `REMBOURSEE` | « Remboursée » | Succès | « Aucune » |

Mise en œuvre (S-UI-3b) : « Confirmée (validée par le cabinet) » remplace « Confirmée (validation interne) » ; « Déposée à la CNAM » (À CONFIRMER) ; un statut inconnu s'affiche « Statut inconnu ». Le stepper de la fiche PEC (4 étapes : Dossier, Accord CNAM, Séances faites, Facture CNAM) et son UNIQUE bouton principal (Confirmer, Voir l'aperçu et générer la facture, Imprimer la facture, Corriger l'accord si le refus est une erreur) sont décidés par `frontend/src/app/core/statuts/etapes-pec.ts`. L'accord en attente n'a jamais de bouton principal (on attend un tiers). La secrétaire lit « À faire par le kiné : ... » et, pour la facture CNAM qu'elle ne peut pas lire, « La facture CNAM est gérée par le kiné. ».

Combinaisons des deux axes [CODE + DOC] :

| Accord \ Cycle | Brouillon | Confirmée | Déposée ou Remboursée |
|---|---|---|---|
| En attente | Oui | Oui (la confirmation n'exige pas d'accord) | Possible en théorie : À CONFIRMER (section 5, point 6) |
| Accordée ou Réduite | Oui | Oui, seul cas qui permet la facture CNAM | Oui |
| Refusée | Oui | Oui, seulement si le refus est arrivé après la confirmation ; la facture CNAM est refusée | Non prévu : À CONFIRMER |

### 2.3 Séance (rendez-vous)

Une séance est un rendez-vous (`rendez_vous`). Son statut est libre : on peut passer de n'importe quel statut à n'importe quel autre, sous les gardes ci-dessous. Il n'existe pas de table de transitions dans le code. [CODE : `RendezVousService.changerStatut` ; À CONFIRMER si c'est voulu, trou n°20]

```mermaid
stateDiagram-v2
    [*] --> PLANIFIE : création (seule ou en série)
    PLANIFIE --> EFFECTUE : séance faite
    PLANIFIE --> ABSENT : patient absent
    PLANIFIE --> ANNULE : annulée
    EFFECTUE --> PLANIFIE : correction
    EFFECTUE --> ABSENT : correction
    EFFECTUE --> ANNULE : correction
    ABSENT --> PLANIFIE : remise à planifié
    ABSENT --> EFFECTUE : correction
    ANNULE --> PLANIFIE : remise à planifié
    ANNULE --> EFFECTUE : correction
```

Seuls Planifié et Effectué occupent le créneau de l'agenda. Absent et Annulé le libèrent. Revenir à Planifié ou Effectué refait le contrôle de conflit (`CRENEAU_OCCUPE`). [CODE]

À côté du statut, une séance porte des informations qui comptent pour l'argent :
- **Rattachée à une PEC** (ou non).
- **Hors accord** : posé quand on marque la séance faite alors qu'il n'y a plus de séance autorisée, avec confirmation explicite. Remis à faux dès qu'on quitte « Effectué » ou qu'on détache la séance. [CODE]
- **Dérivées** (jamais stockées) : « sans accord » (accord de la PEC en attente), « encaissée » (un paiement actif existe), « facturée » (une facture active la contient).

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| Planifié (`PLANIFIE`) | Déplacer, changer la durée ou le praticien (`PATCH /rendez-vous/{id}`) | Kiné ou secrétaire (`AGENDA_ECRIRE`) | Planifié |
| | Marquer effectué (`PUT /rendez-vous/{id}/statut`) | Kiné ou secrétaire. Avec `confirmer` (hors accord) : kiné seul | Effectué |
| | Marquer absent, annuler | Kiné ou secrétaire | Absent, Annulé |
| | Rattacher ou détacher une PEC (`PUT /rendez-vous/{id}/pec`) | Kiné ou secrétaire (`AGENDA_ECRIRE` + `PRISE_EN_CHARGE_LIRE`) | Planifié |
| Effectué (`EFFECTUE`) | Ouvrir l'encaissement (2.4) | Kiné ou secrétaire | Effectué |
| | Rattacher ou détacher une PEC (réévalue « hors accord ») | Idem | Effectué |
| | Corriger le statut (revenir à Planifié, Absent ou Annulé) | Idem | Voir gardes |
| | Déplacer ou changer la durée | Idem | Effectué (aucune garde, trou n°18) |
| Absent (`ABSENT`) | Remettre à planifié ; corriger en effectué ; rattacher | Idem | Planifié, Effectué |
| Annulé (`ANNULE`) | Remettre à planifié ; corriger en effectué ; rattacher | Idem | Planifié, Effectué |

Gardes de la séance :

| Code | HTTP | Quand | Message à afficher | Déblocage | Qui peut débloquer |
|---|---|---|---|---|---|
| `HORS_ACCORD_CONFIRMATION_REQUISE` | 409 | Marquer effectué (ou rattacher une séance déjà effectuée) alors qu'il ne reste aucune séance autorisée. Rien n'est écrit. Fournit `nbHorsAccord` | « Cette séance dépasse les séances accordées par la CNAM. Elle ne sera pas remboursée et restera à la charge du patient. Voulez-vous quand même la marquer comme faite ? » | Confirmer (le bouton envoie `confirmer = true`) | Kiné seul (la secrétaire reçoit 403, trou n°11) |
| `SEANCE_ENCAISSEE` | 409 | Quitter « Effectué » alors qu'un paiement non annulé existe | « Cette séance a déjà un paiement. Pour changer son statut, le paiement doit d'abord être annulé par le kiné. » | Annuler le paiement (2.4), puis changer le statut | Kiné seul (trou n°2) |
| `SEANCE_FACTUREE` | 409 | Quitter « Effectué » OU détacher de la PEC une séance qui figure sur une facture active (facture hors CNAM ou facture CNAM) | « Cette séance est sur une facture. Pour la modifier, le kiné doit d'abord émettre un avoir qui annule la facture. » | Émettre l'avoir (2.6 ou 2.7), puis modifier la séance | Kiné seul (trou n°2) |
| `PEC_VERROUILLEE` | 409 | Passer à ou sortir d'« Effectué », ou rattacher ou détacher, quand la PEC est Déposée ou Remboursée | « La PEC de cette séance est déposée à la CNAM : la séance ne peut plus changer. » | Aucun chemin défini (trou n°7) | Personne aujourd'hui |
| `RDV_DEJA_RATTACHE` | 409 | Rattacher une séance déjà rattachée à une autre PEC | « Cette séance est déjà dans une autre PEC. Détachez-la d'abord, puis rattachez-la ici. » | Détacher puis rattacher | Kiné ou secrétaire |
| `CRENEAU_OCCUPE` | 409 | Déplacer ou remettre à planifié sur un créneau pris chez le même praticien | « Ce créneau est déjà pris chez ce praticien. Choisissez une autre heure. » | Changer l'heure | Kiné ou secrétaire |
| `VERSION_CONFLICT` | 409 | Modification simultanée du rendez-vous | « Ce rendez-vous vient d'être modifié par une autre personne. Rechargez l'agenda. » | Recharger | Tous |
| `pecId` `INVALID` | 400 | Rattacher à la PEC d'un autre patient | « Cette PEC appartient à un autre patient. » | Choisir la bonne PEC | Kiné ou secrétaire |

Libellés proposés (les libellés actuels de l'écran sont Planifié, Effectué, Absent, Annulé) :

| État | Libellé en mots simples | Couleur | Prochaine action recommandée |
|---|---|---|---|
| `PLANIFIE` | « Prévue » | Neutre | « Marquer comme faite après la séance » |
| `EFFECTUE` sans encaissement | « Faite, à encaisser » | Attention | « Encaisser » |
| `EFFECTUE` avec paiement partiel | « Faite, paiement partiel » | En cours | « Encaisser le reste » |
| `EFFECTUE` payée | « Faite et payée » | Succès | Patient hors CNAM : « Remettre la facture ». Patient avec PEC : « Aucune, ou facturer la PEC quand toutes les séances sont faites » |
| `EFFECTUE` « hors accord » | « Faite, hors accord CNAM » | Attention | « Facturer au patient : il paie le tarif complet » |
| `EFFECTUE` « sans accord » | « Faite, accord en attente » | En cours | « Saisir la réponse de la CNAM dans la PEC » |
| `ABSENT` | « Patient absent » | Neutre | « Replanifier si le patient le souhaite » |
| `ANNULE` | « Annulée » | Neutre | « Aucune, ou replanifier » |

Mise en œuvre (S-UI-2 puis S-UI-3b) : table `frontend/src/app/core/statuts/statut-seance.ts`. Depuis le contrat 0.10.0 (D-120), `GET /rendez-vous` porte `encaissement { statut : AUCUN, PARTIEL, SOLDE ; soldeMillimes }` (nul sans créance ouverte) : l'agenda affiche « Faite, à encaisser », « Faite, paiement partiel » et « Faite et payée », avec les actions « Encaisser », « Encaisser le reste » et « Remettre la facture » (patient hors CNAM). « Hors accord » et « accord en attente » priment sur le paiement. Pour une séance faite avec PEC et payée, aucune action d'encaissement n'est proposée.

Précision : une séance « facturée » (sur une facture active) gagne la mention « verrouillée par la facture n° … » et aucune action de changement d'état n'est proposée. Aujourd'hui l'agenda n'indique pas cette situation pour une facture CNAM (D-85).

### 2.4 Encaissement et paiement

L'encaissement est la « créance » d'une séance faite : ce que le patient doit. Il est **figé à l'ouverture** : tarif total, part CNAM, reste à charge. Modifier ensuite la PEC ou le tarif par défaut du cabinet ne change pas une créance ouverte. [CODE : `EncaissementService`, ADR-025]

Montant figé : reste à charge = tarif total - part CNAM (jamais négatif). La part CNAM est le tarif CNAM de la PEC si la séance est rattachée à une PEC ET n'est pas hors accord, sinon 0.

#### Statut stocké de l'encaissement (2 valeurs)

```mermaid
stateDiagram-v2
    [*] --> OUVERTE : ouverture sur une séance effectuée
    OUVERTE --> ABANDONNEE : la séance quitte Effectué, sans paiement actif ni facture
    ABANDONNEE --> OUVERTE : réouverture (nouveaux montants figés)
```

Tant qu'il est ouvert, l'encaissement reçoit des paiements, des annulations de paiement, une correction ou une facture sans changer de statut. [CODE]

#### États affichés (CALCULÉS, jamais stockés) [CODE : `SoldeCalcul`]

Solde = reste à charge - paiements + annulations.

```mermaid
stateDiagram-v2
    [*] --> AEncaisser : séance faite, pas encore d'encaissement
    AEncaisser --> RienPaye : ouverture
    RienPaye --> Partiel : paiement inférieur au solde
    RienPaye --> Solde : paiement du solde entier
    Partiel --> Solde : paiement du reste
    Solde --> Partiel : annulation d'un paiement
    Partiel --> RienPaye : annulation du dernier paiement
    Solde --> RienPaye : annulation du paiement
    RienPaye --> Abandonne : séance corrigée avant tout paiement
    Abandonne --> RienPaye : réouverture
```

#### Le paiement

Un paiement est une ligne qui ne change jamais. Annuler un paiement, c'est ajouter une ligne inverse (même montant, même mode, date du jour de la saisie). Une seule annulation par paiement. Les modes sont espèces, chèque, virement. Pas d'antidatage : la date est le jour courant du cabinet. [CODE]

```mermaid
stateDiagram-v2
    [*] --> Actif : paiement enregistré
    Actif --> Annule : ligne d'annulation ajoutée (kiné)
    Annule --> [*]
```

| État | Actions possibles | Qui | État suivant |
|---|---|---|---|
| À encaisser (séance faite, aucune créance) | Ouvrir l'encaissement (`POST /encaissements`), avec ou sans tarif saisi (sinon tarif par défaut du cabinet) | Kiné ou secrétaire | Ouvert, rien payé |
| Ouvert, rien payé (`OUVERTE`, solde = reste à charge) | Payer (`POST /encaissements/{id}/paiements`) : de 1 millime jusqu'au solde | Kiné ou secrétaire | Partiel ou Soldé |
| | Corriger : refiger le montant et la part CNAM d'après l'état actuel de la séance (`POST /encaissements/{id}/corriger`) | Kiné seul | Ouvert, rien payé |
| | Émettre la facture (si le document est une facture), idempotent | Kiné ou secrétaire | Idem, une facture active existe |
| Partiel | Payer le reste | Kiné ou secrétaire | Soldé |
| | Annuler un paiement (`POST /paiements/{id}/annulation`) | Kiné seul | Partiel ou Rien payé |
| Soldé (solde = 0) | Annuler un paiement | Kiné seul | Partiel ou Rien payé |
| | Facture émise automatiquement au solde 0 (patient hors CNAM) | Automatique | Idem |
| Abandonné (`ABANDONNEE`) | Rouvrir par une nouvelle ouverture (montants refigés d'après la séance actuelle) | Kiné ou secrétaire | Ouvert, rien payé |

Quand le document est une **facture** (patient hors CNAM ou séance hors accord) : la facture est émise automatiquement dans le même geste que le paiement qui amène le solde à 0, ou sur demande. Un paiement partiel ne produit aucun document. Quand le document est un **reçu** (patient avec PEC) : un reçu numéroté par paiement (2.5). [CODE : `PolitiqueDocumentPatient`, `PaiementService`]

Gardes de l'encaissement et du paiement :

| Code | HTTP | Quand | Message à afficher | Déblocage | Qui peut débloquer |
|---|---|---|---|---|---|
| `SEANCE_NON_EFFECTUEE` | 409 | Ouvrir, payer ou corriger alors que la séance n'est plus « Effectué » | « Cette séance n'est pas marquée comme faite. Marquez-la d'abord comme faite dans l'agenda. » | Marquer la séance faite | Kiné ou secrétaire |
| `ENCAISSEMENT_ABANDONNE` | 409 | Payer ou émettre une facture sur une créance abandonnée | « Cet encaissement a été abandonné parce que la séance a été corrigée. Rouvrez-le depuis la séance, dans l'agenda. » | Ouvrir à nouveau l'encaissement (agenda) | Kiné ou secrétaire |
| `OUT_OF_RANGE` sur `montantMillimes` | 400 | Montant inférieur à 1 millime ou supérieur au solde | « Le montant doit être compris entre 0,001 DT et le solde restant ([solde]). » | Corriger le montant | Kiné ou secrétaire |
| `OUT_OF_RANGE` sur `tarifTotalMillimes` | 400 | Tarif hors bornes | « Le tarif saisi est hors limites. » | Corriger | Kiné ou secrétaire |
| `REQUIRED` sur `tarifTotalMillimes` | 400 | Ni tarif saisi ni tarif par défaut du cabinet | « Saisissez le tarif de la séance, ou demandez au kiné de renseigner le tarif par défaut dans les paramètres du cabinet. » | Saisir le tarif | Kiné ou secrétaire (paramètre : kiné) |
| `VERSION_CONFLICT` | 409 | Version périmée (double clic, deux onglets) ou PEC de la séance changée pendant l'ouverture | « Cet encaissement vient d'être modifié. Rechargez-le avant de continuer. » | Recharger | Tous |
| `PAIEMENT_DEJA_ANNULE` | 409 | Annuler un paiement déjà annulé, ou une ligne qui est elle-même une annulation | « Ce paiement est déjà annulé. » | Aucune action nécessaire | |
| `ENCAISSEMENT_NON_CORRIGEABLE` (raison `PAIEMENT_ACTIF`) | 409 | Corriger alors qu'un paiement non annulé existe | « Pour corriger ce montant, annulez d'abord les paiements de cette séance. » | Annuler les paiements | Kiné |
| `ENCAISSEMENT_NON_CORRIGEABLE` (raison `FACTURE_ACTIVE`) | 409 | Corriger alors qu'une facture active existe | « Pour corriger ce montant, annulez d'abord la facture par un avoir. » | Émettre l'avoir (2.6) | Kiné |
| `ENCAISSEMENT_NON_CORRIGEABLE` (raison `ENCAISSEMENT_ABANDONNE`) | 409 | Corriger une créance abandonnée | « Cet encaissement est abandonné. Rouvrez-le depuis la séance : les montants seront alors recalculés. » | Rouvrir l'encaissement | Kiné ou secrétaire |
| `DOCUMENT_NON_FACTURABLE` | 409 | Émettre une facture pour un patient avec PEC (document = reçu), ou quand le reste à charge est 0 | Cas reçu : « Cette séance donne droit à un reçu, pas à une facture. » Cas reste à charge 0 : « Il n'y a rien à facturer au patient : la CNAM prend toute la séance en charge. » | Aucun | |

Avertissements non bloquants affichés sur l'encaissement [CODE : `AvertissementEncaissement`, `RegularisationCalcul`] :
- `TARIF_PEC_MANQUANT` : « Le tarif CNAM de la PEC est vide : la part CNAM est comptée à 0 et le patient reçoit un reçu. Renseignez le tarif dans la PEC. »
- `PART_CNAM_A_REGULARISER` : « La PEC de cette séance a changé depuis l'encaissement : la part CNAM est à régulariser. » Parcours en quatre pas, tous réservés au kiné : annuler le paiement, émettre l'avoir si une facture existe, corriger, ré-encaisser (trou n°13).

Libellés proposés :

| État affiché | Libellé en mots simples | Couleur | Prochaine action recommandée |
|---|---|---|---|
| À encaisser | « À encaisser » | Attention | « Ouvrir l'encaissement » |
| Ouvert, rien payé | « Rien payé : [reste à charge] » | Attention | « Enregistrer le paiement » |
| Partiel | « Payé en partie : reste [solde] » | En cours | « Encaisser le reste » |
| Soldé | « Payé » | Succès | Facture : « Remettre la facture » ; reçu : « Imprimer le reçu » |
| Abandonné | « Encaissement abandonné » | Neutre | « Rouvrir si la séance est de nouveau faite » |
| Paiement annulé | « Paiement annulé » | Erreur | « Enregistrer le bon paiement si nécessaire » |
| Reste à charge 0 (la CNAM prend tout) | « Rien à payer par le patient » | Neutre | « Aucune » (trou n°15) |
| Avertissement part CNAM | « Part CNAM à régulariser » | Attention | « Demander au kiné de corriger l'encaissement » |

Mise en œuvre (S-UI-3b) : `frontend/src/app/core/statuts/statut-encaissement.ts` nomme ces états et `etapes-encaissement.ts` en tire le stepper à 3 étapes (Séance faite, Payée, Document remis) et le bouton principal : Encaisser, Encaisser le reste, Remettre la facture, Imprimer le reçu, Rouvrir. « Rien à payer par le patient » (trou n°15) est de nuance Neutre, sans bouton ni formulaire de paiement. « Rouvrir » un encaissement abandonné rappelle `POST /encaissements` (idempotent) avec le tarif de l'instantané ; si la séance n'est plus faite, le message `SEANCE_NON_EFFECTUEE` s'affiche. « Document remis » reste « en cours » : l'application ne sait pas que le document a été remis. Le dialogue d'encaissement s'ouvre en plein écran sous 768 px.

### 2.5 Reçu

Un reçu non fiscal est remis pour la part que paie un patient AVEC PEC. Il porte un numéro `R-0001/2026`. Un reçu par paiement (pas par annulation). Mention « ne tient pas lieu de facture ». Provisoire (QO-49, À CONFIRMER). [CODE : `Recu`, `StatutRecu`]

```mermaid
stateDiagram-v2
    [*] --> EMIS : paiement d'un patient avec PEC
    EMIS --> ANNULE : annulation du paiement
```

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| Émis (`EMIS`) | Lire et imprimer (`GET /recus/{id}`) | Kiné ou secrétaire | Émis |
| | Annuler le paiement qui l'a généré (le reçu suit automatiquement) | Kiné seul | Annulé |
| Annulé (`ANNULE`) | Lire et imprimer (affiché annulé, numéro conservé) | Kiné ou secrétaire | Aucun : état final |

Il n'y a pas d'action directe sur un reçu : son état suit celui du paiement. Pas de garde propre.

| État | Libellé en mots simples | Couleur | Prochaine action |
|---|---|---|---|
| `EMIS` | « Reçu remis » | Succès | « Imprimer le reçu si le patient le demande » |
| `ANNULE` | « Reçu annulé (paiement annulé) » | Erreur | « Aucune. Le numéro reste utilisé » |

Mise en œuvre (S-UI-3b, D-C9) : le reçu affiche le nom du cabinet (celui de la session) et le code de la PEC de la séance (lue après le reçu : encaissement, puis PEC ; une lecture en échec laisse le reçu intact). Aucun autre texte du reçu n'est changé.

### 2.6 Facture hors CNAM (une par séance) et avoir

Pour un patient qui paie tout lui-même (pas de PEC, ou séance hors accord), le document est toujours une **facture avec TVA**, une par séance. [DOC : réponse du comptable via le CEO, QO-38 ; unité « une par séance » = QO-49, À CONFIRMER] Numérotation sans trou, remise à 1 chaque année. Tant que le comptable n'a pas confirmé par écrit, les factures sont des **factures d'essai** (numéro `E-0001/2026`, filigrane). [CODE : mode essai, ADR-028]

```mermaid
stateDiagram-v2
    [*] --> EMISE : solde à 0 (automatique) ou demande
    EMISE --> ANNULEE : avoir émis (kiné)
    ANNULEE --> [*]
```

L'**avoir** est une nouvelle ligne de type « avoir », avec SON numéro dans la même suite, aux montants opposés. L'avoir lui-même ne s'annule pas. Après l'avoir, la facture d'origine est « annulée » et son numéro reste utilisé. Une nouvelle facture reçoit un NOUVEAU numéro. [CODE]

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| (pas de facture) | Émettre la facture (`POST /encaissements/{id}/facture`), idempotent : une redemande renvoie la même, sans nouveau numéro | Kiné ou secrétaire | Émise |
| Émise (`EMISE`) | Lire et imprimer (`GET /factures/{id}`) | Kiné ou secrétaire | Émise |
| | Annuler par un avoir (`POST /factures/{id}/avoir`), motif dans une liste fermée : erreur de montant, erreur de patient, séance non réalisée, régularisation CNAM, autre | Kiné seul | Annulée (+ un avoir créé) |
| Annulée (`ANNULEE`) | Lire | Kiné ou secrétaire | Aucun : état final |
| | Émettre une NOUVELLE facture si la séance reste encaissée (nouveau numéro) | Kiné ou secrétaire | Nouvelle facture Émise |
| Avoir (type `AVOIR`, statut `EMISE`) | Lire et imprimer | Kiné ou secrétaire | Aucun : état final |

Gardes :

| Code | HTTP | Quand | Message à afficher | Déblocage | Qui |
|---|---|---|---|---|---|
| `FACTURE_DEJA_ANNULEE` | 409 | Avoir sur une facture déjà annulée, ou sur un avoir | « Cette facture est déjà annulée. Un avoir ne peut pas être annulé : si besoin, émettez une nouvelle facture. » | Émettre une nouvelle facture | Kiné ou secrétaire |
| `DOCUMENT_NON_FACTURABLE` | 409 | Voir 2.4 | Voir 2.4 | | |
| `ENCAISSEMENT_ABANDONNE` | 409 | Émettre la facture d'une créance abandonnée | Voir 2.4 | Rouvrir l'encaissement | Kiné ou secrétaire |
| `ACCES_REFUSE` | 403 | La secrétaire demande un avoir | « Seul le kiné peut annuler une facture. Demandez-lui d'émettre l'avoir. » | Demander au kiné | Kiné |
| `RESSOURCE_INTROUVABLE` | 404 | Facture d'un autre cabinet, ou facture CNAM demandée par la route des factures de séance | « Facture introuvable. » | | |

Point d'attention : l'avoir n'annule **pas** les paiements. Après un avoir, le patient a toujours payé ; il faut annuler les paiements séparément si c'était une erreur (trou n°14).

Libellés proposés :

| État | Libellé en mots simples | Couleur | Prochaine action |
|---|---|---|---|
| Pas de facture, solde > 0 | « Facture à émettre au paiement complet » | En cours | « Encaisser le solde : la facture sera émise automatiquement » |
| Pas de facture, solde 0 (cas après avoir) | « Payé, pas de facture » | Attention | « Émettre une nouvelle facture » |
| `EMISE` | « Facture n° … » (+ « d'essai » si essai) | Succès | « Imprimer et remettre au patient » |
| `ANNULEE` | « Facture annulée (avoir n° …) » | Erreur | « Émettre une nouvelle facture si la séance est due » |
| Avoir | « Avoir n° … » | Neutre | « Aucune » |

### 2.7 Facture CNAM d'une PEC (à la demande) et son avoir

Une seule facture ACTIVE par PEC. Elle regroupe les séances faites de la PEC. Le montant est la part CNAM : tarif CNAM de la PEC multiplié par le nombre de séances facturables, TVA calculée sur le total. [DOC : ADR-029, base `PART_CNAM` = hypothèse QO-42b, À CONFIRMER] Elle ne reprend ni le n° d'assuré ni le nom de l'assuré (QO-42a, À CONFIRMER). Même suite de numéros que les factures hors CNAM (une seule suite par cabinet et par année).

Elle se génère **à la demande**, depuis une PEC confirmée, après un **aperçu obligatoire** : la demande de génération répète le nombre de séances et le total vus à l'aperçu ; si l'un a changé, le serveur refuse (`LISTE_SEANCES_CHANGEE`) et n'écrit rien. [CODE : `FacturePecService`]

```mermaid
stateDiagram-v2
    [*] --> APERCU : PEC confirmée, aperçu consulté
    APERCU --> EMISE : génération (liste inchangée)
    APERCU --> APERCU : refus, aperçu relu
    EMISE --> ANNULEE : avoir émis (PEC non déposée)
    ANNULEE --> APERCU : séances libérées, nouvelle facture possible
```

(« Aperçu » n'est pas un statut stocké : c'est l'écran avant la génération.)

Séances reprises dans la facture : celles qui sont faites, rattachées à la PEC, dans l'ordre chronologique. Sont **exclues et listées avec leur raison** [CODE : `SelectionSeancesFacturables`] :
- `HORS_ACCORD` : « Séance hors accord : facturée au patient, pas à la CNAM ».
- `AU_DELA_ACCORD` : « Au-delà du nombre de séances accordé » (les plus récentes d'abord).
- `ENCAISSEE_HORS_CNAM` : « Déjà encaissée hors CNAM » (la facturer à la CNAM ferait un doublon ; passer par la régularisation, 2.4).

Mise en œuvre (S-UI-3b, U3b.5) : chaque séance exclue porte sa raison ET ce que cela change pour le patient, dans l'aperçu et dans la confirmation de génération : HORS_ACCORD « Elle est facturée au patient, pas à la CNAM. », AU_DELA_ACCORD « Elle dépasse l'accord : la CNAM ne la paie pas, le patient la règle. », ENCAISSEE_HORS_CNAM « La facturer à la CNAM ferait un doublon : elle reste réglée par le patient. ». Une facture déjà générée se lit au présent (« Séances facturées », « Facture d'essai, sans valeur fiscale »). Les motifs de blocage (PEC non confirmée, accord en attente ou refusé, tarif manquant, aucune séance facturable, PEC verrouillée) sont des messages de déblocage ; PEC non confirmée et accord requis proposent leur première action (Confirmer la PEC, Enregistrer ou Corriger l'accord).

Signaux calculés après génération (jamais stockés) : `SEANCES_NON_FACTUREES` (« Des séances faites depuis ne figurent pas sur la facture »), `ACCORD_REDUIT_APRES_FACTURE` (« L'accord a été réduit après la facture : elle porte plus de séances que l'accord »). La facture, elle, ne change jamais : la correction est l'avoir puis une nouvelle facture.

| État (code) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| PEC Brouillon | Aperçu possible, génération refusée (`PEC_NON_CONFIRMEE`) | Kiné (`FACTURE_PEC_GERER`) | Aucun |
| PEC Confirmée, sans facture active | Voir l'aperçu (`GET /pec/{id}/facturation`) | Kiné | Aperçu |
| | Générer (`POST /pec/{id}/facture`), avec le nombre de séances et le total attendus | Kiné | Émise |
| Émise (`EMISE`) | Lire et imprimer (`GET /factures-pec/{id}`) | Kiné | Émise |
| | Redemander la génération : renvoie la même facture, aucun nouveau numéro | Kiné | Émise |
| | Annuler par un avoir (`POST /factures-pec/{id}/avoir`, motif dans la liste fermée) | Kiné (`ENCAISSEMENT_ANNULER` ET `FACTURE_PEC_GERER`) | Annulée |
| Annulée (`ANNULEE`) | Lire | Kiné | Aucun : état final |
| | Générer une nouvelle facture (nouveau numéro, les séances sont libérées) | Kiné | Nouvelle facture Émise |
| Avoir | Lire et imprimer | Kiné | Aucun : état final |

Gardes :

| Code | HTTP | Quand | Message à afficher | Déblocage | Qui |
|---|---|---|---|---|---|
| `PEC_NON_CONFIRMEE` | 409 | Générer pour une PEC en Brouillon | « Cette PEC n'est pas confirmée : confirmez-la pour pouvoir la facturer. » | Confirmer la PEC (2.2) | Kiné |
| `ACCORD_REQUIS` (raison `EN_ATTENTE`) | 409 | Accord non encore reçu | « La CNAM n'a pas encore répondu : saisissez son accord dans la PEC pour pouvoir facturer. » | Enregistrer l'accord (2.1) | Kiné |
| `ACCORD_REQUIS` (raison `REFUSEE`) | 409 | Accord refusé | « La CNAM a refusé la prise en charge : cette PEC ne peut pas être facturée. Si le refus est une erreur, corrigez l'accord. » | Corriger l'accord (2.1) | Kiné |
| `TARIF_PEC_MANQUANT` | 409 | Pas de tarif CNAM sur la PEC | « Le tarif CNAM de la PEC n'est pas renseigné : renseignez-le pour pouvoir facturer. » | Compléter le tarif (rouvrir la PEC si elle est confirmée : le tarif est figé) | Kiné |
| `AUCUNE_SEANCE_FACTURABLE` | 409 | Aucune séance faite et facturable | « Aucune séance à facturer pour cette PEC. Marquez d'abord des séances comme faites et rattachez-les à la PEC. » | Marquer des séances faites, ou les rattacher | Kiné ou secrétaire (agenda) |
| `PEC_VERROUILLEE` | 409 | Générer ou annuler par un avoir quand la PEC est Déposée ou Remboursée | « Cette PEC est déposée à la CNAM : sa facture ne peut plus être changée. » | Aucun chemin défini (trou n°7) | Personne aujourd'hui |
| `LISTE_SEANCES_CHANGEE` | 409 | Le nombre de séances ou le total a changé depuis l'aperçu. Rien n'est écrit | « La liste des séances a changé depuis que vous avez ouvert l'aperçu. Relisez l'aperçu mis à jour, puis générez de nouveau. » | Relire l'aperçu, générer | Kiné |
| `FACTURE_DEJA_ANNULEE` | 409 | Avoir sur une facture annulée ou sur un avoir | « Cette facture CNAM est déjà annulée. Générez une nouvelle facture si besoin. » | Générer une nouvelle facture | Kiné |
| `SEANCE_FACTUREE`, `PEC_FACTUREE` | 409 | Voir 2.3 et 2.2 | Voir 2.3 et 2.2 | Émettre l'avoir ici | Kiné |
| `ACCES_REFUSE` | 403 | La secrétaire demande l'aperçu, la facture ou l'avoir | « Cette partie est réservée au kiné. » | Demander au kiné | Kiné |
| `VALIDATION_ERROR` | 400 | Nombre de séances ou total égal à 0 dans la demande | « Relisez l'aperçu avant de générer. » | Relire l'aperçu | Kiné |

Mémoire de séances (document lié à la PEC, pas une facture) : non numérotée, non conservée, calculée à la demande, audité à chaque lecture. Contient les séances faites non hors accord. `GET /pec/{id}/memoire-seances`, droit `MEMOIRE_SEANCES_LIRE` (kiné seul). Aucun état propre. [CODE]

Libellés proposés :

| État | Libellé en mots simples | Couleur | Prochaine action |
|---|---|---|---|
| Pas de facture, non générable | « Facture CNAM impossible : [raison] » (raison en mots simples, voir gardes) | Attention | La première action de déblocage de la ligne correspondante |
| Pas de facture, générable | « Facture CNAM à générer (X séances, [total]) » | Attention | « Vérifier l'aperçu puis générer » |
| `EMISE` | « Facture CNAM n° … émise » (+ « d'essai ») | En cours | « Ajouter à une déclaration » (S7a, à venir) ; avant S7a : « Imprimer » |
| `EMISE` + signal `SEANCES_NON_FACTUREES` | « Facture émise, mais des séances faites depuis n'y figurent pas » | Attention | « Annuler par un avoir puis générer une nouvelle facture, ou laisser » À CONFIRMER (pas de facture complémentaire prévue) |
| `EMISE` + signal accord réduit | « Facture émise, accord réduit depuis » | Attention | « Vérifier avec la CNAM ; annuler par un avoir si nécessaire » |
| `ANNULEE` | « Facture CNAM annulée (avoir n° …) » | Erreur | « Générer une nouvelle facture » |
| Avoir | « Avoir n° … » | Neutre | « Aucune » |

### 2.8 Avoir (récapitulatif)

L'avoir n'a pas de cycle propre : c'est une facture de type `AVOIR` au statut `EMISE`, qui ne s'annule pas. Voir 2.6 et 2.7. Points communs [CODE] :
- Un seul avoir par facture. Une deuxième demande donne `FACTURE_DEJA_ANNULEE`.
- Motif obligatoire, liste fermée de 5 valeurs : `ERREUR_MONTANT`, `ERREUR_PATIENT`, `SEANCE_NON_REALISEE`, `REGULARISATION_CNAM`, `AUTRE`. Libellés proposés : « Erreur de montant », « Erreur de patient », « Séance non réalisée », « Régularisation CNAM », « Autre ».
- Montants repris de la facture d'origine en négatif, jamais recalculés. Même suite de numéros, même régime (essai ou réel).
- L'avoir d'une facture CNAM libère ses séances : elles redeviennent facturables.
- L'avoir ne touche ni les paiements du patient, ni le cycle de la PEC.
- Droit : `ENCAISSEMENT_ANNULER` (hors CNAM) ; `ENCAISSEMENT_ANNULER` ET `FACTURE_PEC_GERER` (CNAM). Kiné seul aujourd'hui.
- L'avoir d'une facture CNAM est refusé si la PEC est Déposée ou Remboursée (`PEC_VERROUILLEE`).

Mise en œuvre (S-UI-3b, U3b.7, D-C10) : la confirmation d'un avoir dit ce qui change (« Un avoir annule la facture »), que les séances sont « libérées » et redeviennent facturables (pas « annulées »), que l'annulation ne se défait pas et que seul le kiné peut la faire ; le bouton s'appelle « Annuler la facture par un avoir », jamais « OK ».

### 2.9 Déclaration CNAM (S7a, À VENIR, PROVISOIRE)

Rien n'existe dans le code. Cette section reprend `stories.md` (S7a, critères provisoires) et les hypothèses `H7a-n` de `questions-ouvertes.md` (questions 59 à 68). Tout est À CONFIRMER auprès de la sœur et du comptable. Une déclaration ne reprend que des factures liées à une PEC (jamais une facture hors CNAM). Le fichier à remettre sur clé USB relève de S7b, derrière l'interface du format (ADR-019).

```mermaid
stateDiagram-v2
    [*] --> BROUILLON : création, ajout de factures
    BROUILLON --> CONFIRMEE : confirmation, code DEC attribué
    CONFIRMEE --> DEPOSEE : date de dépôt saisie, PEC passent à Déposée
    DEPOSEE --> TERMINEE : clôture (règle À CONFIRMER)
    TERMINEE --> [*]
```

Deux lectures de « Terminée » existent dans les documents (section 5, point 2) ; le diagramme ne choisit pas.

| État (code prévu) | Actions possibles | Qui | État suivant |
|---|---|---|---|
| Brouillon | Ajouter des factures PEC non déjà déclarées ; retirer une facture ; confirmer | Kiné (`DECLARATION_GERER`, KINE seul par défaut) | Confirmée |
| Confirmée | Générer le fichier (S7b) ; saisir la date de dépôt | Kiné | Déposée |
| Déposée | Suivre l'ancienneté (alerte « en retard » au-delà de 30 jours, seuil réglable) ; enregistrer un remboursement (hors lots 1 et 2) | Kiné | Terminée |
| Terminée | Lire | Kiné | Aucun : état final |

Règles provisoires : pas de suppression ni de retour arrière (H7a-10) ; code `DEC/MM/AAAA/NNN` attribué à la confirmation (H7a-6) ; remboursement partiel = la PEC reste Déposée avec un indicateur « partiel » (ADR-018, hypothèse) ; la date d'une facture ne change jamais à la déclaration (H7a-4).

Gardes prévues (à créer, noms non fixés) : facture déjà déclarée ; facture hors CNAM refusée ; facture annulée refusée ; retrait impossible après confirmation ; dépôt impossible avant confirmation. Message et déblocage proposés quand les codes existeront, par exemple : « Cette facture est déjà dans la déclaration [code]. Retirez-la de cette déclaration (possible tant qu'elle est en préparation) pour l'utiliser ailleurs. »

Libellés proposés (provisoires) :

| État | Libellé en mots simples | Couleur | Prochaine action |
|---|---|---|---|
| Brouillon | « Déclaration en préparation » | Neutre | « Ajouter les factures puis confirmer » |
| Confirmée | « Déclaration prête, pas encore déposée » | En cours | « Générer le fichier et le déposer, puis saisir la date de dépôt » |
| Déposée | « Déposée, en attente du remboursement » (À CONFIRMER : sens de « déposée ») | En cours | « Aucune, en attente de la CNAM ; relancer si plus de 30 jours » |
| Déposée en retard | « Déposée depuis N jours : en retard » | Attention | « Relancer la CNAM » |
| Terminée | « Terminée » (À CONFIRMER : sens) | Succès | « Aucune » |

---

## 3. Index des codes d'erreur

Les codes de la chaîne PEC, séance, encaissement, facture, et la section où chacun est détaillé.

| Code | Section | Code | Section |
|---|---|---|---|
| `ACCORD_REQUIS` | 2.7 | `PEC_INCOMPLETE` | 2.2 |
| `AUCUNE_SEANCE_FACTURABLE` | 2.7 | `PEC_NON_CONFIRMEE` | 2.7 |
| `CODE_PEC_DEJA_UTILISE` | 2.2 | `PEC_REFUSEE` | 2.2 |
| `CRENEAU_OCCUPE` | 2.3 | `PEC_VERROUILLEE` | 2.1, 2.2, 2.3, 2.7 |
| `DOCUMENT_NON_FACTURABLE` | 2.4, 2.6 | `RDV_DEJA_RATTACHE` | 2.3 |
| `ENCAISSEMENT_ABANDONNE` | 2.4 | `SEANCE_ENCAISSEE` | 2.3 |
| `ENCAISSEMENT_NON_CORRIGEABLE` | 2.4 | `SEANCE_FACTUREE` | 2.3, 2.7 |
| `FACTURE_DEJA_ANNULEE` | 2.6, 2.7 | `SEANCE_NON_EFFECTUEE` | 2.4 |
| `HORS_ACCORD_CONFIRMATION_REQUISE` | 2.3 | `TARIF_PEC_MANQUANT` | 2.7 |
| `LISTE_SEANCES_CHANGEE` | 2.7 | `TRANSITION_INTERDITE` | 2.2 |
| `PAIEMENT_DEJA_ANNULE` | 2.4 | `VERSION_CONFLICT` | 2.1 à 2.4 |
| `PEC_FACTUREE` | 2.2 | `PEC_FIGEE` | 2.2 |

Les messages actuellement affichés par l'application sont dans `frontend/public/i18n/fr.json` (clés `error.*`). Les messages de ce document sont des PROPOSITIONS ; les écarts de fond avec les messages actuels sont notés dans la section 4.

---

## 4. Trous et incohérences constatés

Sévérité : **Haute** (risque d'argent perdu, de blocage sans issue ou de donnée fausse), **Moyenne** (confusion ou friction réelle), **Basse** (confort, cohérence). Aucune correction n'est faite ici. Total : 24 constats.

| N° | Sévérité | Type | Constat | Où |
|---|---|---|---|---|
| 1 | Haute | Écart entre doc et code | ADR-018 (amendement v0.3) dit que l'accord et le nombre autorisé se figent dès qu'une facture active existe (409 `FACTURE_ACTIVE`). Le code n'a pas cette garde : l'enregistrement de l'accord ne refuse que Déposée et Remboursée. `FACTURE_ACTIVE` n'existe que comme raison de `ENCAISSEMENT_NON_CORRIGEABLE`. ADR-029 ne la reprend pas. Conséquence : l'accord peut passer à refusé ou en attente après la facture CNAM, sans signal (seul « accord réduit après facture » est signalé). | `PecService.enregistrerAccord` ; ADR-018 v0.3 ; ADR-029 point 6 |
| 2 | Haute | Message sans déblocage possible pour le rôle concerné | `SEANCE_ENCAISSEE`, `SEANCE_FACTUREE`, `PEC_FACTUREE` demandent d'annuler un paiement ou d'émettre un avoir. Ces actions sont réservées au kiné, alors que les erreurs surviennent surtout chez la secrétaire (elle change les statuts dans l'agenda). Elle ne peut pas non plus consulter la facture CNAM. Le message ne dit pas « demandez au kiné ». | `fr.json` (`error.SEANCE_*`, `error.PEC_FACTUREE`) ; `Permissions` |
| 3 | Moyenne | Message sans déblocage | `ENCAISSEMENT_NON_CORRIGEABLE` n'a qu'un message. Le serveur envoie pourtant une raison (`PAIEMENT_ACTIF`, `FACTURE_ACTIVE`, `ENCAISSEMENT_ABANDONNE`) qui n'est pas exploitée. Pour `ENCAISSEMENT_ABANDONNE`, le message actuel (« tant qu'un paiement ou une facture est actif ») est faux : le déblocage est de rouvrir l'encaissement. | `fr.json` ; `EncaissementService.corriger` |
| 4 | Moyenne | Message faux | `DOCUMENT_NON_FACTURABLE` est aussi levé quand le reste à charge est 0, alors que le message dit « donne droit à un reçu ». | `FactureService.emettreSousVerrou` ; `fr.json` |
| 5 | Basse | Message trompeur | `PAIEMENT_DEJA_ANNULE` est aussi renvoyé quand on vise une ligne d'annulation (qui n'est pas un paiement annulé). | `PaiementService.annulerDansTransaction` |
| 6 | Moyenne | Statut sans sortie | Une PEC dont l'accord est refusé n'a aucun état final (abandonnée, clôturée, archivée). Elle reste en Brouillon ou Confirmée indéfiniment dans les listes. Une PEC Confirmée et refusée peut être rouverte mais pas reconfirmée. La seule sortie est de corriger l'accord. | `StatutCycle` ; `ReglesPec.refusConfirmation` |
| 7 | Haute | Statut sans sortie (à venir avec S7a) | Après Déposée, `PEC_VERROUILLEE` bloque la modification, l'accord, tout changement de séance, la génération et l'avoir de la facture CNAM. Aucun circuit de rejet ou de correction (QO-36, QO-63) et pas de retour arrière (H7a-10). Une erreur de clic sur « Déposée » serait irréversible. Le message `PEC_VERROUILLEE` n'indique aucun déblocage. | `VerrouEtPlacesPec` ; `FacturePecService.avoir` ; `questions-ouvertes.md` 63 et 65 |
| 8 | Moyenne | Écart entre documents | Sens de « Terminée » (déclaration) : `stories.md` S7a critère 5 dit toutes les PEC remboursées ; `questions-ouvertes.md` H7a-3 dit clôture manuelle, les PEC restent Déposée, suivi du remboursement hors lots 1 et 2. Dans la seconde lecture, Remboursée n'est jamais posé aux lots 1 et 2. | `stories.md` S7a ; `questions-ouvertes.md` 59 et 60 |
| 9 | Moyenne | Termes différents pour la même notion | « Annulation » s'écrit de cinq façons : séance `ANNULE`, reçu `ANNULE`, facture `ANNULEE`, paiement `ANNULATION`, encaissement `ABANDONNEE`. Genre et vocabulaire variables. | enums du code ; `fr.json` |
| 10 | Basse | Termes différents pour la même notion | « PEC » et « prise en charge » ; « séance » et « rendez-vous » ; « encaissement » (écran) et « créance » (ADR) ; « Accord reçu » (statut) et « Accordée » (choix de décision) ; « hors accord » (séance en trop confirmée), « sans accord » (accord en attente), « au-delà de l'accord » (dépassement) et « hors CNAM » (patient sans PEC) ; « facture » désigne la facture du patient ET la facture CNAM (routes, droits et destinataires différents) ; « Confirmée » et « Déposée » existent pour la PEC ET pour la déclaration (S7a). | `fr.json` ; ADR |
| 11 | Moyenne | Action sans permission claire | Pour une séance au-delà de l'accord, le serveur répond d'abord 409 (confirmation requise), puis exige `PRISE_EN_CHARGE_ECRIRE` pour `confirmer = true` : la secrétaire obtient 403 (« vous n'avez pas le droit ») sans chemin. Impasse 409 puis 403. À vérifier côté écran. `dette-technique.md` D-31 décrit encore l'ancienne situation (la secrétaire peut confirmer) : écart doc et code. | `RendezVousController.changerStatut` ; D-31 |
| 12 | Moyenne | Action sans permission claire | Rattacher ou détacher UN rendez-vous à une PEC est ouvert à la secrétaire (`AGENDA_ECRIRE` + `PRISE_EN_CHARGE_LIRE`), alors que cela change qui paie (part CNAM). Seule la confirmation « hors accord » est réservée au kiné. Rattacher une SÉRIE exige `PRISE_EN_CHARGE_ECRIRE`. Asymétrie non expliquée. | `RendezVousController.rattacher` ; `PecController.rattacher` |
| 13 | Moyenne | Chemin de déblocage trop long | « Part CNAM à régulariser » (PEC rattachée après l'encaissement) : quatre pas, tous réservés au kiné (annuler le paiement, avoir, corriger, ré-encaisser). Pas de bouton ni de guide. | `EncaissementService.corriger` ; ADR-025 v0.2 |
| 14 | Moyenne | État sans libellé | Après un avoir hors CNAM, les paiements restent : la séance est « payée » sans facture active. Aucun état ni message ne l'exprime ; la nouvelle facture se demande à la main. L'annulation d'un paiement est une écriture inverse, sans notion de remboursement réel au patient. À CONFIRMER avec le comptable. | `FactureService.avoirDansTransaction` |
| 15 | Moyenne | Statut sans sortie | Un encaissement dont le reste à charge est 0 (la CNAM prend toute la séance) reste ouvert indéfiniment : le paiement est refusé (montant de 1 à 0, `OUT_OF_RANGE`), la facture est refusée (`DOCUMENT_NON_FACTURABLE`). Il n'est ni « payé » ni « à encaisser ». | `PaiementService.payerDansTransaction` |
| 16 | Basse | Message vague | `VERSION_CONFLICT` dit « la fiche a été modifiée » pour une PEC, un rendez-vous ou un encaissement. `TRANSITION_INTERDITE` ne dit pas pourquoi. Confirmer une PEC deux fois n'est pas idempotent (`TRANSITION_INTERDITE`), contrairement à l'émission de facture. | `fr.json` ; `PecService` |
| 17 | Haute | Perte financière silencieuse | Quand l'accord est réduit APRÈS des séances faites, ces séances restent « faites » normales, avec une créance dont la part CNAM a été comptée. Elles seront exclues de la facture CNAM (`AU_DELA_ACCORD`). Le signal « part CNAM à régulariser » ne se déclenche que si la PEC ou « hors accord » change, pas ici. Le compteur « dépassement » existe mais n'est pas relié aux encaissements déjà ouverts. Constat déduit de la lecture du code, à vérifier par un test. | `RegularisationCalcul` ; `SelectionSeancesFacturables` ; ADR-024 point 5 |
| 18 | Moyenne | Garde manquante | Déplacer une séance facturée (`PATCH /rendez-vous/{id}` : début, durée, praticien) n'est pas bloqué : `SEANCE_FACTUREE` ne garde que le changement de statut et le détachement. La facture garde l'ancienne date. Même constat pour une séance encaissée. | `RendezVousService.modifier` |
| 19 | Basse | Écart entre doc et code | ADR-016 écrit l'index unique de la facture active avec la valeur `GENEREE` ; le code et ADR-029 utilisent `EMISE`. | ADR-016 ; ADR-029 point 2 |
| 20 | Moyenne | Statut sans règle | Aucune table de transitions pour la séance : tout statut mène à tout statut (Absent vers Effectué, Annulé vers Effectué). Aucune garde sur la date : une séance future peut être marquée faite. À CONFIRMER si c'est voulu (souplesse de correction ou oubli). | `RendezVousService.changerStatutEnTransaction` |
| 21 | Basse | Règle sans borne | `ACCORDEE` avec un nombre autorisé supérieur au nombre prescrit n'est pas refusé (seule la borne 200 existe). | `ReglesPec.calculerAccord` |
| 22 | Moyenne | Écart i18n | L'arabe est à l'état de brouillon pour les libellés (712 occurrences préfixées `TODO_AR`), dont les messages d'erreur. Aucun message de déblocage n'existe en arabe. | `ar.json` |
| 23 | Basse | Statuts calculés sans source unique (traité en S-UI-3b : `frontend/src/app/core/statuts/`, garde-fou `statuts-source-unique.spec.ts` ; reste l'arithmétique de paiement des écrans d'encaissement, D-131) | Les états « Payé », « Partiel », « À encaisser », « Facturée », « Sans accord » sont calculés à la lecture. Aucune source unique ne les nomme : chaque écran risque de les recalculer à sa façon. | `SoldeCalcul` ; `RegularisationCalcul` |
| 24 | Basse | 404 sans explication | Un patient archivé rend l'encaissement, la facture et le paiement « introuvables » (404). Aucun message ne dit pourquoi ni quoi faire. | `VueurEncaissement.patientOu404` |

---

## 5. Points À CONFIRMER

Rien n'est affirmé ici : ce sont des questions pour la sœur kiné, le comptable ou le CEO.

1. **Sens de « Déposée »** (PEC et déclaration). Hypothèse retenue provisoirement (H7a-2) : le kiné atteste avoir remis le fichier sur clé USB ; aucun accusé de réception ; pas de retour arrière. Alternatives : la CNAM a confirmé la réception ; autre. Source : QO-59.
2. **Sens de « Terminée »** (déclaration). Deux hypothèses contradictoires dans les documents : toutes les PEC remboursées (`stories.md` S7a critère 5) ou clôture manuelle par le kiné (H7a-3). Chez Kine PRO, la question de ce qui déclenche « Terminée » reste sans réponse. Source : QO-60.
3. **Sens de « Confirmée »** (PEC) : validation interne du cabinet [CEO, QO-35], à confirmer par la sœur.
4. **Un statut d'accord distinct du cycle** existe-t-il vraiment dans le travail de la sœur ? (ADR-018 prévoit de le dériver du nombre autorisé si elle répond non.)
5. **Facturer quand l'accord est en attente ou refusé** : le code refuse (`ACCORD_REQUIS`) ; c'est une hypothèse (QO-55, `ReglesFacturePec.accordSuffisant`).
6. **PEC Déposée avec accord « en attente » ou « refusé »** : combinaison possible en théorie, non traitée.
7. **Rejet ou remboursement partiel par la CNAM** : nouvelle facture avec nouveau numéro, ou même numéro ? Circuit de correction après dépôt (QO-36, QO-63).
8. **Base de la facture CNAM** : part CNAM seule ou total payé (QO-42b). Contenu légal, n° d'assuré et nom de l'assuré sur la facture (QO-42a, D-73).
9. **Document du patient avec PEC** : reçu non fiscal pour la part patient (QO-49), et unité « une facture par séance » pour le patient hors CNAM.
10. **Avoir** : suite de numéros commune avec les factures (choix provisoire, ADR-028) ; l'avoir annule-t-il aussi le paiement dans la pratique ? (trou n°14).
11. **Rôle de la secrétaire** : qui prépare les dossiers CNAM, qui annule un paiement, qui voit la facture CNAM (QO-17, QO-58, H11, D-72).
12. **Séance hors accord** : qui décide de la confirmer, et quelle séance la CNAM refusera réellement (D-31, D-36).
13. **Statut de séance libre** : les retours en arrière (Absent vers Effectué, etc.) et la marque « faite » d'une séance future sont-ils voulus ? (trou n°20)
14. **Délai de dépôt** : à partir de quelle date court-il, que se passe-t-il au-delà (QO-28).
15. **Regroupement des factures en déclaration** : qui décide du lot, un bureau par déclaration (QO-43, QO-64).

---

## 6. Sources

Code (sous `backend/src/main/java/tn/kine/`) : `PecService`, `ReglesPec`, `StatutCycle`, `StatutAccord`, `RendezVousService`, `RendezVousController`, `VerrouEtPlacesPec`, `EncaissementService`, `PaiementService`, `FactureService`, `FacturePecService`, `ReglesFacturePec`, `SelectionSeancesFacturables`, `GardeStatutSeanceFacturation`, `Permissions`, `Permission`. Messages : `frontend/public/i18n/fr.json` et `ar.json`.

Documents : ADR-005, 016, 018, 019, 023, 024, 025, 028, 029 ; `docs/produit/stories.md` (S4, S6a, S6b, S7a) ; `docs/produit/questions-ouvertes.md` ; `docs/produit/dette-technique.md` ; `docs/recherche/flux-kinepro.md`, `concurrents.md`.

Ce document doit être mis à jour à chaque story qui ajoute ou modifie un statut, une transition, une garde ou un code d'erreur (en premier lieu S7a).
