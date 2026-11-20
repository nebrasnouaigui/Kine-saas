# PRD : MVP du SaaS pour kinésithérapeutes libéraux en Tunisie

Version 0.5, 2026-11-20. Auteur : Product Owner.
Entrées : `docs/recherche/` (concurrents, flux-kinepro, observations-kinepro-complement, ref-bureaux-cnam, besoins-kine, reglementation, questions-terrain, synthese) et réponses de terrain du CEO (v0.4 et v0.5).
Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (dont l'analyse de 3 fichiers de déclaration par le CEO), [C] réponse du CEO « à confirmer par la sœur kiné », [CC] réponse du CEO obtenue auprès du comptable, « à faire confirmer par écrit par le comptable avant la première vraie facture », [H] hypothèse à valider. Les réponses [C] ne sont PAS encore confirmées par la sœur ; les réponses [CC] ne sont PAS encore confirmées par écrit. Hypothèses numérotées H1...H27 ; chaque story cite celles dont elle dépend (`stories.md`). Aucune donnée réelle dans ce document : tous les exemples sont fictifs ; aucune donnée personnelle ou bancaire du cabinet.

Statut de validation : le process CNAM réel de la sœur kiné n'est confirmé qu'en partie (réponses [C] du CEO), la réglementation n'est PAS vérifiée juridiquement. La TVA (7 %), la numérotation sans trou et la facture pour le patient hors CNAM viennent du comptable via le CEO [CC] : confirmation écrite requise AVANT la première vraie facture (gate de mise en production). Questions ouvertes : `questions-ouvertes.md` (QO-n). Dette technique de S1 : `dette-technique.md`.

## DÉCISIONS DU CEO EN ATTENTE (v0.5)

Le PO n'en a tranché aucune. Détail, options et recommandations : `questions-ouvertes.md`, section « Décisions du CEO en attente ».
1. **S5 (compte-rendu et bilan) : PROPOSÉ HORS MVP.** Sans S5 le MVP compte 8 stories (S1, S2, S3, S4, S6a, S6b, S7a, S7b) ; avec S5 il en compterait 9, au-dessus de la limite de 8. Options : (a) hors MVP (recommandée, règle v0.3 appliquée) ; (b) S5 reste et une autre story sort ou fusionne ; (c) limite portée à 9. Argument ajouté en v0.5 : le bilan observé chez Kine PRO est un modèle par région avec pages de questions typées [O], donc un chantier de conception clinique avec la sœur. Le texte de S5 reste dans `stories.md` tant que le CEO n'a pas décidé.
2. **S4-12 : condition de confirmation d'une PEC.** Proposition PO : champs complets et séances prescrites > 0, sans exiger d'accord (le plan S4 v0.2 y ajoute n° d'assuré complet, tarif > 0 et refus d'une PEC refusée).
3. **S2-14 : fiche patient incomplète.** Proposition PO : indicateur non bloquant, plutôt que des champs obligatoires.
4. **Découpage S6a / S6b** (nouveau, voir section 4) : le patient hors CNAM reçoit une facture numérotée avec TVA [CC], donc le moteur de facture est un prérequis de S6a pour ces patients. Trois options (A, B, C) dans `stories.md` ; aucune n'est figée.
5. **Périmètre du catalogue d'actes du cabinet** (code, nom, durée par défaut, prix, remboursable ou non) : proposé, décision du CEO en attente. Recommandation PO : pas de catalogue dans le MVP.
6. (à signaler) **S3-17 : jours fériés sautés dans une série** : petit ajout de périmètre proposé, décision du CEO en attente.

## Journal des changements

### v0.4 -> v0.5 (2026-11-20) : réponses du comptable (via le CEO) et enseignements des dernières captures de Kine PRO
Réponses [CC] : « RÉPONDUE le 2026-11-20, source : CEO, à faire confirmer par écrit par le comptable avant la première vraie facture ».
- QO-30 RÉPONDUE : OUI, 11,5 DT par séance TTC, TVA de 7 % incluse, facturé à la CNAM. Le taux reste un paramètre du cabinet (7 % par défaut, mémorisé par facture). Complète la réponse du 2026-11-15 (qui est facturé).
- QO-29 RÉPONDUE : numérotation SANS TROU, y compris quand on « supprime » une facture (réponse ambiguë). Interprétation retenue : on ne supprime jamais une facture ; l'annulation se fait par une écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé. MARQUÉE « à confirmer par le comptable ». Et OUI : la numérotation repart à 1 chaque année (confirme la forme observée « n°/année »). Recoupe la section 14 du plan S4 (2026-11-16).
- QO-38 RÉPONDUE : pour un patient hors CNAM on remet TOUJOURS une FACTURE avec TVA, pas un simple reçu. Conséquence majeure : le moteur de facture numérotée (S6b) devient prérequis de S6a pour ces patients. Découpage proposé au CEO, NON figé (décision 4).
- Blocages levés : S6a (la mention du reçu hors CNAM n'est plus « ouverte », elle est remplacée par la facture) ; S6b n'est plus bloquée que par QO-42 (contenu légal de la facture, à poser au comptable), QO-29 et QO-30 étant répondues.
- Captures (marquées [O], [D], [H], voir `observations-kinepro-complement.md`) : S4 accepte des séances rattachées APRÈS COUP à une PEC sans les signaler « hors accord » à tort (critère S4-19, H24) ; valeurs de qualité Assuré lui-même / Conjoint(e) / autres à confirmer (S4-20, QO-33) ; critère S4-18 de l'architecte inscrit (bureau choisi dans la liste de référence, code inconnu = avertissement non bloquant) ; catalogue d'actes du cabinet (H25, décision 5) ; jours fériés d'une série (S3-17, H27) ; méthodes de paiement (S6a-11) ; type de PEC ATMP (H26, hors MVP tant que non clarifié) ; S5 : modèle de bilan par région (hors MVP, pistes consignées sans critères).
- QO-27 : le code « 71 » est probablement le code de l'acte de kinésithérapie [D, à confirmer]. QO-31 : le bureau d'en-tête de la déclaration est celui de dépôt du cabinet [D, déduit]. QO-32 : n° d'assuré = « 00 » + racine (8) + clé (2) [O/D].
- Nouvelles questions : QO-44 à QO-49 (rétroactivité, catalogue d'actes, ATMP, jours fériés, bilan par région, document patient). Sections « À poser à la sœur » et « À poser au comptable » mises à jour.
- Nouvel apport [H] : la suite de numéros de facture est UNE pour toutes les factures du cabinet (PEC et hors CNAM), alors que la déclaration ne reprend que celles liées à une PEC : la suite des numéros d'un fichier de déclaration n'est donc pas forcément continue (ce qui peut expliquer la facture « 002 » absente observée).
- Impacts architecture à signaler (documents de l'architecte NON modifiés) : voir `stories.md`, section « Impacts v0.5 ».

### v0.3 -> v0.4 (2026-11-15) : réponses de terrain du CEO (à confirmer par la sœur kiné)
- QO-35 RÉPONDUE : « Confirmée » = validation interne par le kiné, PAS un accord CNAM [C, déduit de l'historique d'un dossier]. S4 débloquée ; les deux axes restent séparés (suivi interne : Brouillon / Confirmée ; cycle CNAM : Déposée / Remboursée) ; l'accord (en attente / accordé / réduit / refusé) reste un statut distinct.
- QO-26 RÉPONDUE : dépôt sur clé USB avec les fichiers Freed, pas de papier ; une solution en ligne E-CNAM (nouvelle version juillet 2026) est peut-être proposée, à confirmer. S7b passe COULD -> MUST ; les impressions de S7a deviennent secondaires ; le format reste isolé derrière une interface (ADR-019). S5 : voir décision 1.
- QO-30 RÉPONDUE : TVA 7 % confirmée [C ; recoupée par le calcul sur 3 fichiers et des captures]. Devient un PARAMÈTRE du cabinet, 7 % par défaut ; validation par un comptable avant la mise en production. REMPLACE la règle « jamais de valeur par défaut dans le code ». Impact ADR-017 (amendé v0.3 par l'architecte).
- QO-38 PARTIELLE : des patients non inscrits à la CNAM existent. S2 : n° d'affiliation et qualité facultatifs ; S3 : série possible sans PEC ; S4 : uniquement les patients avec PEC ; S6a : tous les patients ; S7 : uniquement les factures liées à une PEC. (Le reste est répondu en v0.5.)
- QO-17 : la sœur travaille seule ; rôle secrétaire utile mais non prioritaire (H11 reste provisoire).
- QO-20 : PC d'abord, connexion fiable ; pas de mode hors-ligne dans le MVP.
- QO-13 : durée de créneau variable (par patient ou par acte) : S3 gère une durée par série ou par séance, avec durée par défaut paramétrable au cabinet.
- QO-15 : champs indispensables de la fiche patient : identité et contact, CIN ou passeport (chiffré), médecin prescripteur ou pathologie. L'assurance CNAM n'est pas indispensable sur la fiche (la valeur qui fait foi est sur la PEC).
- QO-8 (partiel) : tarif observé 11,5 DT par séance, TTC (TVA 7 % incluse) ; reste à confirmer conventionné vs non conventionné.
- Nouveau document : `dette-technique.md`. Nouvelles sections « À poser à la sœur » et « À poser au comptable » dans `questions-ouvertes.md`.

### v0.2 -> v0.3 (2026-11-15) : correction du statut et décisions du CEO
- CORRECTION DE STATUT : seule S1 est livrée. S2 et S3 étaient indûment marquées « Implémentée » ; elles repassent à « À faire / prête ».
- DÉCIDÉ (CEO) : `praticien_id` est OBLIGATOIRE (NOT NULL) sur séries et rendez-vous, rempli automatiquement pour un cabinet à un seul kiné (H5b, S3, S4). Suit ADR-020.
- DÉCIDÉ (CEO) : un kiné collaborateur a les droits complets du KINE (S1c, conditionnelle à QO-14 et QO-37) ; le rôle restreint est reporté.
- DÉCIDÉ (CEO) : le journal d'audit affiche le nom du patient (champ calculé à la lecture, jamais stocké), accès réservé par permission. Amendement de S1 (critères 8 et 9).

### v0.1 -> v0.2
- Concurrent : Kine PRO existe (captures [O]) ; le module CNAM devient la PARITÉ minimale, pas un différenciateur seul.
- Flux CNAM : Patient -> PEC (facture) -> Déclaration en lots -> fichier -> dépôt -> remboursement [O FK 3, 5 ; D FK 6].
- Périmètre : S6 et S7 scindées en paliers (S6b, S7a, S7b) ; MVP = 8 stories.
- Hypothèses : H5 revue ; H7 revue ; H13 à H21 ajoutées. Objectifs : O4 reformulé ; O8, O9 ajoutés.

## 1. Problème

Le kiné libéral tunisien gère des cycles de séances répétitives (10 à 15 [H]) payés en partie par la CNAM, selon un process lent :
- prise en charge (PEC) théoriquement reçue avant de commencer, en pratique en retard : les séances commencent parfois 3 à 4 semaines avant l'édition du document de PEC [O, v0.5] ; séances parfois réduites par le médecin contrôleur ; paiement CNAM en retard (délai légal 1 mois, 3 à 4 mois selon le syndicat en 2017, nouveaux retards en 2026) [S : économiste maghrébin 2017, AllAfrica/La Presse 2026] ;
- déclaration des factures à la CNAM en lots, déposés 6 à 12 mois après les séances [D, 3 fichiers analysés, H16], sur une clé USB contenant les fichiers Freed [C, QO-26] : le risque est d'oublier ou de retarder des factures, avec un éventuel délai légal de dépôt non confirmé [QO-28] ;
- tarif bas (11,5 DT/séance TTC, TVA 7 % incluse, facturé à la CNAM [CC, QO-30] ; reste à charge patient d'environ 15 DT [S partiel]) donc peu de marge d'erreur : une séance non facturée ou hors accord est une perte sèche ;
- trésorerie tendue : besoin de savoir qui doit quoi (patient et CNAM) [S : synthese, opportunité 2] ;
- une partie des patients n'est pas inscrite à la CNAM [C, QO-38] (le cabinet vend aussi des actes non CNAM [D]) : ils paient intégralement, sans PEC, et reçoivent TOUJOURS une facture numérotée sans trou avec TVA [CC] : le cabinet doit tenir une numérotation de factures légale, pas seulement un carnet de reçus.

Aujourd'hui : un concurrent tunisien, Kine PRO, couvre déjà le flux complet (PEC, facture, déclaration, fichier) [O, FK]. Ses faiblesses probables [H] : complexité de type ERP (trois objets et trois jeux de statuts, plateforme Odoo avec restes de données de démonstration [O]), pas de consentement visible [O], mobile/arabe/rappels inconnus, sécurité non documentée. Le coût de changement (habitudes, historique) est le principal frein.

Hypothèse de valeur centrale [H1] : le suivi de la PEC et de la déclaration CNAM, plus simple, plus sûr (consentement, rôles, audit) et bilingue, est ce qui fait changer le kiné. Positionnement : remplaçant plus simple et plus sûr, pas pionnier. Puisque la sœur dépose un fichier sur clé USB, un remplaçant qui ne génère pas ce fichier est inutilisable pour elle : S7b est une condition d'adoption [C].

## 2. Utilisateurs

| Rôle | Description | Statut |
|---|---|---|
| Kiné (propriétaire du cabinet) | Cible principale, cabinet seul ou petit cabinet. Première testeuse : la sœur, qui travaille seule [C, QO-17]. Rôle « responsable » d'une PEC. | [S] CLAUDE.md, [C] |
| Kiné associé / praticien supplémentaire | Peut exister : Kine PRO a un champ « responsable » et des menus RH [O FK 2]. Le MVP n'est PAS organisé pour lui, mais le modèle de données le prévoit (`praticien_id` obligatoire). DÉCIDÉ : s'il existe, il a les droits complets du KINE (S1c, conditionnelle à QO-14 et QO-37) ; rôle restreint reporté. | [D], H5b, QO-14 |
| Secrétaire | Gère agenda, accueil, encaissement. La sœur travaille seule [C, QO-17] : rôle utile mais NON prioritaire ; déjà livré dans S1 ; matrice de permissions (H11) provisoire. | [H11], [C] |
| Patient | Reçoit une facture numérotée (patient hors CNAM [CC]) ou un justificatif de sa part (patient avec PEC, document à préciser, QO-49), donne son consentement. Pas d'accès à l'application dans le MVP. Certains patients ne sont pas inscrits à la CNAM [C, QO-38]. | Décision PO, [C], [CC] |

Les stories ont pour acteur patient uniquement quand un bénéfice patient direct existe (S2 consentement, S6a document de paiement).

## 3. Objectifs mesurables

Cibles initiales, à recalibrer après l'interview (aucune base de référence mesurée).

| # | Objectif | Mesure | Cible |
|---|---|---|---|
| O1 | Adoption réelle | La sœur utilise l'appli pour tous ses patients d'une semaine complète (« lundi ») | 1 semaine complète sans retour au papier/ancien outil |
| O2 | Zéro séance hors accord non vue | Séances faites au-delà des séances autorisées sans alerte préalable (une séance rattachée après coup à une PEC n'est PAS hors accord pour cette seule raison, S4-19) | 0 |
| O3 | Rapidité d'agenda | Créer un patient + une série de 10 séances | moins de 2 min, test utilisateur |
| O4 | Déclaration (remplace « bordereau ») | Créer une déclaration de factures confirmées et en tirer le fichier à copier sur la clé USB (S7b) ; impressions secondaires | moins de 2 min pour 10 factures, sans ressaisie [conditionné à S6b, S7a, S7b] |
| O5 | Visibilité trésorerie | Montants dus par la CNAM (par déclaration et ancienneté) et par les patients consultables | 100 % des séances faites rattachées à un statut de paiement |
| O6 | Sécurité | Accès à un dossier patient tracé dans le journal d'audit, lisible par le kiné avec le nom du patient | 100 % des lectures/écritures tracées ; 0 accès sans authentification |
| O7 | Intention de payer | Prix mensuel acceptable annoncé par la sœur et 2 autres kinés | à collecter, H9 |
| O8 | Aucune facture oubliée | PEC confirmées avec facture non déclarée depuis plus de N jours (seuil configurable) sans alerte | 0 [S7a] |
| O9 | Fichier accepté (S7b, Must depuis v0.4) | Fichier généré accepté par la CNAM au premier dépôt | 100 % sur un échantillon de 3 déclarations réelles, mesuré par la sœur |
| O10 | Numérotation sans trou (nouveau v0.5) | Trous dans la suite des factures d'un cabinet pour une année (contrôle de continuité d'ADR-016) | 0 ; aucune facture émise supprimable |

## 4. Périmètre du MVP

8 stories dans le MVP si S5 sort (décision 1 du CEO en attente). Détail, critères Given/When/Then et questions bloquantes dans `stories.md`. L'amendement du journal d'audit (affichage du nom du patient) est un amendement de S1, pas une neuvième story.

| Story | Intitulé | MoSCoW | Statut (état réel du dépôt, 2026-11-20) |
|---|---|---|---|
| S1 | Connexion sécurisée par cabinet, rôles, journal d'audit | Must | LIVRÉE (back et front) ; amendement v0.3 à faire (nom du patient dans le journal) ; dette : `dette-technique.md` |
| S2 | Fiche patient (identité, CIN/passeport, prescripteur ou pathologie ; affiliation facultative) + consentement | Must | À faire / prête (plan S2 v0.2) ; critères mis à jour v0.4 |
| S3 | Agenda avec série de séances (durée par série ou par séance ; série sans PEC possible ; jours fériés sautés, S3-17 en attente de décision) | Must | À faire / prête (plan S3 v0.2, à faire vérifier par l'architecte pour la durée) |
| S4 | PEC : autorisées / faites / restantes + statuts (accord, cycle) ; bureau choisi dans la liste ; rattachement après coup ; patients avec PEC seulement | Must | Prête (après S3) ; DÉBLOQUÉE ; plan S4 v0.2 ; critères S4-18 à S4-20 ajoutés v0.5 |
| S5 | Séance : compte-rendu et bilan simple (EVA, notes) | Should | PROPOSÉ HORS MVP, décision du CEO en attente |
| S6a | Encaissement et suivi des paiements, document remis au patient, caisse du jour (tous patients, avec ou sans CNAM) | Must | Prête pour l'encaissement ; le DOCUMENT remis à un patient hors CNAM est une facture numérotée avec TVA [CC] : découpage S6a/S6b en attente du CEO |
| S6b | Facture numérotée (HT/TVA/TTC, TVA paramétrable 7 % par défaut, numérotation sans trou, annulation par avoir), facture PEC, impression facture et mémoires de séances | Must | BLOQUÉE UNIQUEMENT PAR QO-42 (contenu légal) ; QO-29, QO-30, QO-38 répondues [CC] ; gate de mise en production : confirmation écrite du comptable |
| S7a | Déclaration CNAM (regroupement de factures liées à une PEC, alerte « à déclarer », suivi dépôt/remboursement ; impressions secondaires) | Must | BLOQUÉE en attente de la sœur ; palier minimal débloquable |
| S7b | Générateur du fichier de déclaration (clé USB), derrière une interface (ADR-019) | Must (depuis v0.4) | BLOQUÉE en attente du fichier de référence et de QO-25, QO-27 (en partie éclairée), QO-40 |

Hors compte, conditionnelle : S1c (plusieurs comptes KINE par cabinet, droits complets), seulement après QO-14 et QO-37. La sœur travaillant seule [C], S1c est improbable pour le premier cabinet.

Pourquoi chaque « Must » (une ligne) :
- S1 : sans authentification, rôles et audit, on ne peut pas toucher à des données de santé (non négociable, CLAUDE.md).
- S2 : sans patient rien n'existe, et le consentement tracé est exigé probablement par la loi 2004-63 et distingue l'appli de Kine PRO [O].
- S3 : le quotidien du kiné est une série de séances rapprochées ; sans agenda, l'appli n'est pas utilisable lundi.
- S4 : la PEC est le conteneur CNAM (accord, séances autorisées, n° d'assuré) dont dépendent facture et déclaration, et le suivi « restantes » évite la perte sèche ; elle doit accepter les séances commencées avant son édition [O].
- S6a : le patient paie en espèces un reste à charge élevé (~15 DT), ou la totalité s'il n'est pas à la CNAM ; le kiné doit enregistrer le paiement, remettre le bon document et connaître sa caisse.
- S6b : la facture est portée par la PEC, est le prérequis de toute déclaration, et c'est aussi le document OBLIGATOIRE du patient hors CNAM [CC] ; la numérotation sans trou et la TVA se tiennent en un seul endroit.
- S7a : le dépôt en lots et le remboursement tardif sont la douleur n°1 sourcée ; l'alerte « à déclarer » protège la trésorerie.
- S7b : la sœur dépose sur une clé USB des fichiers Freed et rien d'autre [C, QO-26] ; sans fichier généré, l'appli ne remplace pas son outil actuel.

Pourquoi S5 est « proposé hors MVP » : utile cliniquement [H6], mais ne conditionne ni la valeur CNAM ni la trésorerie ; c'est le premier à sortir quand S7b devient Must (règle v0.3). Décision du CEO en attente. Enseignements v0.5 (pistes, sans critères) : modèle de bilan par région avec pages de questions typées (nombre avec unité et norme, choix unique, choix multiples, texte long, obligatoire ou non) [O] ; deux notes distinctes, partageable et privée [O] ; graphique d'évolution des mesures répétées [D, piste de différenciation] ; réponses chiffrées avec AAD (ADR-021) ; contenu clinique à CONCEVOIR avec la sœur, ne pas copier celui de Kine PRO.

### Découpage S6a / S6b : proposition au CEO (non figée)
Constat : le patient hors CNAM reçoit une facture numérotée sans trou avec TVA [CC]. Le plan S6a v0.1 prévoyait un reçu numéroté `R-` isolé derrière `PolitiqueDocumentPatient` (BLOQUÉ en attente de QO-38) : la réponse arrive, et le document devient une facture de la séquence FACTURE (ADR-016, amendement v0.3). Options (détail et critères dans `stories.md`) :
- A : premier palier de S6b = moteur de facture numérotée + facture hors CNAM, livré AVANT S6a ; S6a = encaissement et suivi des paiements. Recommandation du PO, non tranchée.
- B : S6a absorbe la facture hors CNAM ; S6b = facture PEC + mémoires de séances.
- C : S6a livre un justificatif non fiscal provisoire, interdit en production ; S6b ensuite. Écartée par le PO (un patient hors CNAM ne serait pas servi lundi).
Dans tous les cas le MVP reste à 8 stories.

### Catalogue d'actes du cabinet (proposé, décision du CEO en attente)
[O] Kine PRO tient un catalogue d'actes (code, nom, description, prix hors taxe, taxe, « remboursable CNAM », montant PEC CNAM, durée) ; [D] le code constant « 71 » des lignes du fichier de déclaration est probablement le code de l'acte de kinésithérapie ; le cabinet vend aussi des actes non CNAM (bien-être) avec d'autres tarifs et durées. Où l'inscrire sans élargir le MVP : S3 (durée par défaut) et S6a (tarifs). Recommandation du PO : PAS de catalogue dans le MVP ; la durée par défaut du cabinet (S3-11) et le tarif par défaut ou saisi (S6a-10) couvrent « lundi » ; le code d'acte du fichier reste une constante isolée dans le générateur (S7b, ADR-019). Un catalogue minimal (option b) ajouterait une table, un écran et son usage dans S3 et S6a : proposé, décision du CEO en attente.

### Paliers de livraison
1. Palier 0 (en cours) : S1 livrée ; dette « avant S2 » (voir `dette-technique.md`), puis S2 et S3 à coder, puis l'amendement S1 (nom du patient dans le journal, qui n'a de sens qu'une fois S2 livrée).
2. Palier 1 (immédiat après S3) : S4 (débloquée), puis, selon la décision 4 du CEO : (option A) premier palier de S6b (moteur de facture, facture hors CNAM) puis S6a ; (options B ou C) S6a. L'impression du mémoire de séances (première partie de S6b) reste possible.
3. Palier 2 (QO-42 levée ; TVA 7 % paramétrable) : facture numérotée sur PEC (S6b). Confirmation écrite du comptable avant la première vraie facture.
4. Palier 3 (après règles de regroupement et de dépôt) : déclaration (S7a), d'abord en regroupement manuel.
5. Palier 4 (après fichier de référence et validation CNAM) : fichier (S7b), Must : le fichier de référence (QO-40) est à obtenir tôt, en parallèle des paliers 1 à 3.

Ordre de livraison conseillé (provisoire jusqu'à la décision 4) : S1 (livrée), S2, S3, amendement S1, S4, S6a et S6b selon l'option retenue, S7a, S7b. S5 : selon la décision du CEO. Chaque story est une tranche verticale (DB, API, écran) démontrable.

### Exigences non fonctionnelles (transverses)
- Sécurité : HTTPS, chiffrement au repos des données de santé (dont CIN/passeport et n° d'assuré sur la PEC), mots de passe hachés, expiration de session, verrouillage après échecs, isolation stricte entre cabinets, sauvegardes [H8].
- Audit : toute lecture/écriture d'un dossier patient, d'une PEC, d'une facture ou d'une déclaration est journalisée. DÉCIDÉ : le journal affiche le nom du patient, calculé à la lecture à partir de l'identifiant (jamais stocké dans le journal) ; la lecture du journal est réservée à la permission d'audit (KINE).
- i18n/RTL : tous les textes passent par des clés ; FR livré, AR préparé ; livraison de l'arabe hors MVP.
- Montants en dinar tunisien : entiers en millimes, 3 décimales à l'affichage ; arrondis calculés (HT/TVA) documentés et testés.
- TVA : taux paramétrable par cabinet, 7 % par défaut [CC, QO-30] ; chaque facture mémorise le taux appliqué à sa création. REMPLACE « jamais de valeur par défaut dans le code ». Gate de mise en production : confirmation écrite d'un comptable avant la première vraie facture.
- Numérotation (CONFIRMÉE par le comptable via le CEO [CC], à faire confirmer par écrit) : toute facture est numérotée SANS TROU, allouée en transaction, jamais réattribuée ; la numérotation repart à 1 chaque année (séquence annuelle, forme observée « n°/année ») ; une facture émise n'est JAMAIS supprimée : l'annulation est une écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé [interprétation du PO, à confirmer par le comptable] ; une seule suite pour toutes les factures du cabinet, qu'elles soient liées à une PEC ou à un patient hors CNAM [H].
- Compatibilité : PC d'abord, connexion fiable [C, QO-20] ; AUCUN mode hors-ligne dans le MVP ; responsive en second plan [H10].
- Isolation du format de fichier : le générateur de fichier de déclaration est derrière une interface (ADR-019), pour changer de format ou passer à un dépôt en ligne sans toucher la déclaration.
- Aucune donnée réelle de patient en production avant validation juridique d'hébergement et de conformité INPDP ; échanges de captures et de fichiers avec la sœur ANONYMISÉS (pas de noms, n° d'assuré, codes PEC, factures, identifiant prestataire, compte bancaire du cabinet). Les fichiers Freed du CEO ne sont jamais copiés dans le dépôt : seule leur structure est consignée.

## 5. HORS MVP (explicitement)

| Exclu | Raison / source |
|---|---|
| S5 compte-rendu et bilan simple (PROPOSÉ, décision du CEO en attente) | Règle v0.3 : S7b Must => S5 sort pour tenir 8 stories ; utile cliniquement mais ne conditionne pas la valeur CNAM ; v0.5 : bilan par région = chantier de conception clinique [O] |
| Modèles de bilan par région, pages de questions typées, notes privée/partageable, graphique d'évolution | Pistes S5 (v0.5, [O], [D]) ; contenu à concevoir avec la sœur |
| Catalogue d'actes du cabinet (proposé hors MVP, décision du CEO en attente) | Voir section 4 ; ajoute du périmètre ; QO-45 |
| Type de PEC ATMP (accidents du travail et maladies professionnelles) | [H] onglet observé dans la fiche cabinet ; fréquence et flux inconnus (QO-46) ; le MVP ne traite qu'un type de PEC |
| Ressources de l'agenda : salles, équipements, RH | Observés chez Kine PRO [O] ; aucun besoin terrain établi |
| Fiche du cabinet étendue (compte bancaire sur les rapports, abonnement éditeur) | Observée [O] ; aucune donnée bancaire dans le dépôt ; non exprimée comme besoin |
| Mode hors-ligne | PC avec connexion fiable [C, QO-20] |
| « Import Qr code » | Contenu du QR inconnu [FK 3, H] ; saisie manuelle de la PEC suffit |
| Entité « Prestation » (plan de traitement) distincte de la PEC | Décision H19 : le compteur suit la PEC ; à reconsidérer si QO-34 montre plusieurs prestations par PEC |
| RH, messagerie, suivi d'activité, groupes (menus Kine PRO) | Aucun besoin terrain établi [FK] ; périmètre ERP à éviter |
| Photo, étiquettes, fonction du patient | Idem ; reconsidérer après interview |
| Multi-praticiens complet (agenda par praticien, RH, déclarations par praticien) | MVP = cabinet seul [C] ; le modèle de données porte `praticien_id` NOT NULL (H5b, décidé) ; comptes KINE multiples = S1c, conditionnelle |
| Rôle restreint de « kiné collaborateur » | DÉCIDÉ : reporté ; un collaborateur a les droits complets du KINE |
| Évolution du rôle secrétaire (au-delà de S1 et S6a) | Non prioritaire [C, QO-17] |
| Liste de méthodes de paiement paramétrable | MVP : liste fixe espèces, chèque, virement (S6a-11) ; à reconsidérer après QO-9 |
| Rappels SMS/WhatsApp | Coût et canal non validés |
| Prise de RDV en ligne publique, portail patient | Hors piste MVP |
| Paiement en ligne | Cadre BCT non étudié ; espèces dominantes [H12] |
| Télétransmission CNAM / dépôt en ligne E-CNAM par API | Existence d'une API non démontrée [FK 7, S] ; la nouvelle version E-CNAM (juillet 2026) est à confirmer [C] ; le format de fichier reste derrière une interface (ADR-019) pour l'accueillir plus tard |
| Comptabilité, dépenses, déclarations fiscales | Régime fiscal non couvert ; la TVA n'est calculée que pour la facture (S6b) |
| Facture électronique à valeur fiscale certifiée | Cadre légal non trouvé ; la facture du MVP est numérotée et conservée, sans certification |
| Numérisation d'ordonnance | Surface de risque ; saisie de références suffit |
| Exercices à domicile, statistiques d'activité | Non exprimé comme besoin |
| Soins à domicile, remplaçants | Besoin non établi |
| Interface en arabe | Prévue (i18n/RTL), livrée après le MVP |
| Import CSV/Excel de migration depuis Kine PRO | Coût de changement élevé [SY], mais format d'export inconnu (QO-12) ; à planifier après interview |
| Application mobile native | Web responsive suffit |

## 6. Hypothèses [H] et stories dépendantes

| ID | Hypothèse | Source | Stories |
|---|---|---|---|
| H1 | Le suivi PEC (autorisées/faites/restantes) et la déclaration sont la fonction différenciante ; avec Kine PRO, c'est la parité minimale et le différenciateur devient simplicité + consentement + sécurité + bilingue | BK, SY, FK | S4, S7a |
| H2 | Process CNAM : accord préalable avec nb de séances, séances parfois réduites, dépôt en déclaration ; détails inconnus. ÉCLAIRÉ par captures : statuts et documents imprimés [O] ; dépôt sur clé USB [C] | BK [S 2017], FK 3, 5 | S4, S7a |
| H3 | Tarifs : 11,5 DT par séance TTC [O FK 3, C QO-8, CC QO-30], facturé à la CNAM ; reste à charge ~15 DT ; conventionné vs non conventionné à confirmer ; plusieurs tarifs par acte probables [D, H25] ; saisis par séance (paramétrables), jamais codés en dur | BK, FK 3, OC 2 | S4, S6a, S6b |
| H4 | Champs fiche patient : identité et contact, CIN ou passeport, médecin prescripteur ou pathologie [C, QO-15] ; assurance CNAM facultative ; le n° d'affiliation est porté par la PEC (H13) | BK, FK 1 | S2, S4 |
| H5 | REVUE : le MVP vise un cabinet seul [C] ; plusieurs kinés par cabinet restent possibles. Voir H5b | BK, FK 2 | S3, S1 |
| H5b | DÉCIDÉ (CEO, v0.3) : le modèle de données porte `praticien_id` OBLIGATOIRE (NOT NULL) sur série, rendez-vous et PEC (`responsable_id`) dès S3 ; rempli automatiquement pour un cabinet à un seul kiné, sélecteur masqué. L'identifiant prestataire de la déclaration est par praticien [D, H20]. Comptes KINE multiples : S1c, conditionnelle | FK 2, FK 6 ; ADR-020 | S1, S3, S4, S7a |
| H6 | Bilan simple : EVA 0-10 + notes libres. REVUE v0.5 : Kine PRO propose des bilans par région à pages de questions typées [O] : « EVA + notes » est probablement trop court pour la cible ; à concevoir avec la sœur (QO-48) | BK, OC 4 | S5 (proposé hors MVP) |
| H7 | REVUE v0.5 : le patient hors CNAM reçoit TOUJOURS une facture numérotée avec TVA, pas un reçu [CC, QO-38] ; la facture CNAM est portée par la PEC (S6b). Reste inconnu : le document remis pour la part patient d'un patient AVEC PEC, et l'unité de facturation (QO-49) | RG, FK 3, QT C3 | S6a, S6b |
| H8 | Hébergement, INPDP, rôles responsable de traitement / sous-traitant, consentement : à valider juridiquement | RG | S1, S2 |
| H9 | Capacité et volonté de payer faibles ; prix à définir | SY risque 2 | O7 |
| H10 | CONFIRMÉE [C, QO-20] : PC, connexion fiable ; pas de hors-ligne | QT Q9 | S1 à S7b |
| H11 | La sœur travaille seule ; secrétaire utile mais non prioritaire [C, QO-17] ; matrice de permissions provisoire | CLAUDE.md, QT Q1 | S1, S5, S6a, S6b |
| H12 | Encaissement principalement en espèces ; autres méthodes (chèque, virement, autre) à confirmer, QO-9 ; Kine PRO a un menu de méthodes de paiement [O] | BK, QT Q7, OC 3 | S6a |
| H13 | Le n° d'affiliation (racine + clé ; n° d'assuré de 12 chiffres = « 00 » + racine 8 + clé 2 [O/D]) est porté par la PEC ; la fiche patient n'en garde qu'une valeur par défaut FACULTATIVE (patient hors CNAM possible [C]). Qualité : liste assuré/ayant droit sur le patient (facultative) ; sur la PEC au moins « Assuré lui-même » et « Conjoint(e) » [O], autres à confirmer | FK 1, 3, OC 1 | S2, S4 |
| H14 | Une PEC a deux axes de statut, plus l'accord : accord (EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE) ; cycle (BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE). CONFIRMÉE [C, QO-35] : CONFIRMEE = validation interne par le kiné, pas un accord CNAM | FK 3, BK | S4, S7a |
| H15 | TVA de 7 % incluse dans le tarif de 11,5 DT [D : HT = TTC/1,07, vérifié ; C puis CC : confirmée, facturée à la CNAM, QO-30] ; paramètre du cabinet, 7 % par défaut ; confirmation écrite du comptable avant la première vraie facture | FK 4 | S6b, S7a |
| H16 | Les déclarations sont déposées par lots, 6 à 12 mois après les séances [D, 3 fichiers] ; un délai légal de dépôt peut exister (à confirmer) | FK 5, 6 | S7a |
| H17 | Les factures sont numérotées sans trou, repartent à 1 chaque année [CC, QO-29, réponse partiellement ambiguë : interprétation « jamais de suppression, annulation par avoir, le numéro reste utilisé » à confirmer par le comptable]. Les n° de facture se suivent sur l'année à travers les déclarations [D] ; un trou observé (facture 002 absente d'une déclaration) peut s'expliquer par une facture non déclarée ou hors CNAM, la suite étant unique pour le cabinet [H] | FK 6 | S6b, S7a |
| H18 | Bureau CNAM : l'en-tête du fichier porte un bureau constant, celui de DÉPÔT du cabinet [D, déduit, v0.5] ; chaque ligne le bureau de l'assuré [D] ; à confirmer (QO-31) | FK 5, 6 ; ref-bureaux-cnam | S7a, S7b |
| H19 | Le compteur « restantes » suit la PEC ; la prestation (programmé/affecté/réalisé) n'est pas modélisée au MVP | FK 2, 8 | S4 |
| H20 | L'identifiant prestataire est propre à un praticien ; un cabinet à plusieurs kinés dépose une déclaration par praticien [D, non vérifié] | FK 6 | S1, S7a |
| H21 | Le format de fichier observé (largeur fixe, aaaammjj, millimes sur 10 chiffres, champ « 01 » inexpliqué) est accepté tel quel par la CNAM : AUCUNE spécification publique ; la sœur dépose bien des fichiers Freed sur clé USB [C] ; le code « 71 » est probablement un code d'acte [D, v0.5] ; ne pas promettre d'export compatible tant que non validé | FK 6, 7, OC 2 | S7b |
| H22 | Un dépôt en ligne (E-CNAM, nouvelle version juillet 2026) existe peut-être pour les kinés [C, à confirmer] ; justifie l'interface ADR-019 | FK 7, [C] | S7b |
| H23 | La durée d'un créneau varie selon le patient ou l'acte [C, QO-13] | QT Q3 | S3 |
| H24 | (v0.5) Les séances commencent AVANT la date d'édition du document de PEC (3 à 4 semaines d'écart observées) [O/D] : S4 accepte un rattachement après coup sans signaler « hors accord » à tort ; limite de rétroactivité inconnue [H, QO-44] | OC 1 | S4, S6a |
| H25 | (v0.5) Le cabinet tient un catalogue d'actes (code, nom, durée, prix, remboursable CNAM ou non) avec des actes non CNAM et plusieurs tarifs [O/D] ; périmètre MVP en attente du CEO (décision 5) | OC 2 | S3, S6a, S7b |
| H26 | (v0.5) Un autre type de PEC existe : ATMP [H] ; hors MVP tant que non clarifié (QO-46) | OC 3 | S4 |
| H27 | (v0.5) Les jours fériés sont gérés dans l'agenda (menu Ressources observé [O]) et une série doit les sauter [H, QO-47] | OC 3 | S3 |

Abréviations de sources : OC = `observations-kinepro-complement.md` (section citée).

## 7. Risques

| Risque | Impact | Mitigation |
|---|---|---|
| Réglementaire : hébergement, INPDP, transfert hors Tunisie | Bloque la production avec données réelles | Avis juridique en parallèle ; ADR hébergement ; données fictives d'ici là |
| Process CNAM mal compris ou changé (nouvelle plateforme E-CNAM juillet 2026 [S]) | S4, S6b, S7a inutilisables | Réponses [C] à confirmer par la sœur ; paliers ; champs configurables |
| Fichier CNAM non documenté, format non confirmé [H21] ; S7b est Must | S7b livre un fichier rejeté ; la sœur ne peut pas quitter son outil actuel ; atteinte de crédibilité | Obtenir TÔT le fichier de référence anonymisé (QO-40) ; golden file ; interface ADR-019 ; drapeau de désactivation ; aucune promesse |
| Fiscal : TVA 7 %, numérotation sans trou, facture hors CNAM, reçues du comptable par le CEO mais NON confirmées par écrit ; réponse sur la suppression de facture AMBIGUË | Factures non conformes | Gate de mise en production : confirmation écrite du comptable avant la première vraie facture ; taux paramétrable ; numérotation transactionnelle ; aucune suppression de facture ; QO-42 (mentions légales) au comptable |
| Découpage S6a/S6b mal choisi : le patient hors CNAM sans facture légale lundi, ou S6a trop grosse | « Lundi » raté pour une partie des patients, ou livraison retardée | Décision 4 du CEO ; recommandation PO option A ; mêmes critères quelle que soit l'option |
| Mentions légales de la facture inconnues (QO-42) | S6b livrée mais inutilisable en production | Contenu isolé (gabarit paramétrable) ; développement avec mentions provisoires ; gate de mise en production |
| Séance rattachée à une PEC après avoir été encaissée au tarif plein (rétroactivité, H24) | Reste à charge facturé à tort au patient | Point signalé à l'architecte (`stories.md`, impacts v0.5) ; avertissement « part CNAM à régulariser » proposé, non décidé |
| Coût de changement face à Kine PRO | Pas d'adoption | Simplicité, consentement, bilingue ; import à étudier ; interview sur les raisons de changer (QT B11) |
| Multi-praticiens plus répandu que prévu (H5) | Modèle de données à refaire | `praticien_id` NOT NULL dès la première migration de S3 |
| Secret entre kinés associés | Modèle cabinet-unique insuffisant | Décision actuelle : droits complets ; à demander (QO-14) avant d'ouvrir S1c |
| Nom du patient visible dans le journal d'audit | Fuite de donnée de santé par le journal | Nom calculé à la lecture, jamais stocké ; permission d'audit réservée au KINE ; lecture du journal elle-même tracée |
| Dépendance à un seul retour terrain (la sœur, via le CEO) | Produit sur-mesure | Interviewer 2 à 3 autres kinés avant la sortie publique |
| Propriété intellectuelle : reprendre l'interface ou le contenu clinique de Kine PRO | Litige | Reprendre le flux métier et les champs, pas l'habillage ni les questions de bilan [SY, OC 4] |
| Données réelles dans les échanges de captures/fichiers (dont données bancaires du cabinet visibles sur les captures) | Fuite de données de santé ou bancaires | Consigne d'anonymisation (QT C) ; exemples fictifs seulement ; captures non conservées dans le dépôt ; fichiers Freed du CEO jamais copiés |
| Faible capacité de paiement | Pas de modèle économique | Valider H9 avant les extras |
| Dette de sécurité de S1 non levée avant S2 ou avant donnée réelle | Données de santé exposées | `dette-technique.md` avec seuils de déclenchement ; MFA (S1b) prérequis de toute donnée réelle |

## 8. Jalons de décision avant développement
1. Seule S1 est livrée. Avant S2 : voir « À faire avant S2 » dans `dette-technique.md`. Puis S2 et S3 (plans v0.2 de l'architecte ; l'architecte vérifie la durée de créneau variable dans plan-S3). S4 peut démarrer après S3 (plan S4 v0.2 prêt).
2. Décisions du CEO en attente : voir en tête (S5, S4-12, S2-14, découpage S6a/S6b, catalogue d'actes, jours fériés S3-17) ; autres : fichier de référence S7b (QO-40, version anonymisée à produire par le CEO) et chargement de la liste de bureaux CNAM (plan S4 section 10).
3. Interview de la sœur : voir « À poser à la sœur » dans `questions-ouvertes.md` (15 questions courtes, format WhatsApp, une à la fois).
4. Avis comptable : voir « À poser au comptable » (QO-42 mentions légales de la facture, confirmation écrite de l'interprétation de QO-29, confirmation écrite d'ensemble avant la première vraie facture).
5. Fichier de référence anonymisé et réponse sur l'acceptation CNAM avant de coder S7b.
6. L'architecte produit l'ADR hébergement/sécurité avant tout déploiement hors poste de développement ; il aligne les plans (S3, S4, S6a, S7) sur les critères mis à jour (`stories.md`, impacts v0.5).
