# PRD : MVP du SaaS pour kinésithérapeutes libéraux en Tunisie

Version 0.3, 2026-11-15. Auteur : Product Owner.
Entrées : `docs/recherche/` (concurrents, flux-kinepro, besoins-kine, reglementation, questions-terrain, synthese).
Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (dont l'analyse de 3 fichiers de déclaration par le CEO), [H] hypothèse à valider. Rien de [O] ou [D] n'est confirmé par la sœur kiné. Hypothèses numérotées H1...H21 ; chaque story cite celles dont elle dépend (`stories.md`). Aucune donnée réelle dans ce document : tous les exemples sont fictifs.

Statut de validation : le process CNAM réel de la sœur kiné n'est PAS validé, la réglementation n'est PAS vérifiée juridiquement, la TVA et la numérotation des factures n'ont pas été vues par un comptable. Questions ouvertes : `questions-ouvertes.md` (QO-n).

## Journal des changements

### v0.2 -> v0.3 (2026-11-15) : correction du statut et décisions du CEO
- CORRECTION DE STATUT : seule S1 est livrée (back et front). S2 et S3 étaient indûment marquées « Implémentée » : le dépôt ne contient que la migration V1 et aucun code patient ni agenda. Elles repassent à « À faire / prête » (plans v0.2 de l'architecte). Conséquence : l'« amendement S2 » et l'« impact S3 » ne sont plus des modifications de code livré mais des critères à intégrer directement lors du développement.
- DÉCIDÉ (CEO) : `praticien_id` est OBLIGATOIRE (NOT NULL) sur séries et rendez-vous, rempli automatiquement pour un cabinet à un seul kiné ; remplace « nullable » de v0.2 (H5b, S3, S4). Suit ADR-020.
- DÉCIDÉ (CEO) : un kiné collaborateur a les droits complets du KINE (story S1c, toujours conditionnelle à QO-14 et QO-37) ; le rôle restreint est reporté.
- DÉCIDÉ (CEO) : le journal d'audit affiche le nom du patient (champ calculé à la lecture, jamais stocké), accès réservé par permission. Amendement de S1 (critères 8 et 9), impact signalé dans `stories.md`.

### v0.1 -> v0.2
- Concurrent : Kine PRO existe (captures [O]) ; la phrase « aucun outil kiné adapté repéré » de v0.1 est retirée. Le module CNAM devient la PARITÉ minimale, pas un différenciateur seul.
- Flux CNAM : de « un bordereau par cycle » à Patient -> PEC (facture) -> Déclaration en lots -> fichier -> dépôt -> remboursement [O FK 3, 5 ; D FK 6].
- Périmètre : S6 et S7 scindées en paliers (S6a, S6b, S7a, S7b) ; S6b, S7a, S7b bloquées en attente de la sœur ; MVP = 8 stories ; S7b conditionnelle hors compte.
- Hypothèses : H5 revue (multi-praticiens) ; H7 revue (reçu/facture) ; H13 à H21 ajoutées.
- Objectifs : O4 reformulé (déclaration) ; O8, O9 ajoutés.

## 1. Problème

Le kiné libéral tunisien gère des cycles de séances répétitives (10 à 15 [H]) payés en partie par la CNAM, selon un process lent :
- prise en charge (PEC) théoriquement reçue avant de commencer, en pratique en retard ; séances parfois réduites par le médecin contrôleur ; paiement CNAM en retard (délai légal 1 mois, 3 à 4 mois selon le syndicat en 2017, nouveaux retards en 2026) [S : économiste maghrébin 2017, AllAfrica/La Presse 2026] ;
- déclaration des factures à la CNAM en lots, déposés 6 à 12 mois après les séances [D, 3 fichiers analysés, H16] : le risque est d'oublier ou de retarder des factures, avec un éventuel délai légal de dépôt non confirmé [QO-28] ;
- tarif bas (11 à 11,5 DT/séance, TVA 7 % incluse probable [D, H15], reste à charge patient d'environ 15 DT [S partiel]) donc peu de marge d'erreur : une séance non facturée ou hors accord est une perte sèche ;
- trésorerie tendue : besoin de savoir qui doit quoi (patient et CNAM) [S : synthese, opportunité 2].

Aujourd'hui : un concurrent tunisien, Kine PRO, couvre déjà le flux complet (PEC, facture, déclaration, fichier) [O, FK]. Ses faiblesses probables [H] : complexité de type ERP (trois objets et trois jeux de statuts), pas de consentement visible [O], mobile/arabe/rappels inconnus, sécurité non documentée. Le coût de changement (habitudes, historique) est le principal frein.

Hypothèse de valeur centrale [H1] : le suivi de la PEC et de la déclaration CNAM, plus simple, plus sûr (consentement, rôles, audit) et bilingue, est ce qui fait changer le kiné. Positionnement : remplaçant plus simple et plus sûr, pas pionnier.

## 2. Utilisateurs

| Rôle | Description | Statut |
|---|---|---|
| Kiné (propriétaire du cabinet) | Cible principale, cabinet seul ou petit cabinet. Première testeuse : la sœur. Rôle « responsable » d'une PEC. | [S] CLAUDE.md |
| Kiné associé / praticien supplémentaire | Peut exister : Kine PRO a un champ « responsable » et des menus RH [O FK 2]. Le MVP n'est PAS organisé pour lui, mais le modèle de données le prévoit (`praticien_id` obligatoire). DÉCIDÉ : s'il existe, il a les droits complets du KINE (S1c, conditionnelle à QO-14 et QO-37) ; rôle restreint reporté. | [D], H5b, QO-14 |
| Secrétaire | Gère agenda, accueil, encaissement. Existence et périmètre à confirmer. | [H11] |
| Patient | Reçoit un reçu papier/PDF, donne son consentement. Pas d'accès à l'application dans le MVP. | Décision PO |

Les stories ont pour acteur patient uniquement quand un bénéfice patient direct existe (S2 consentement, S6a reçu).

## 3. Objectifs mesurables

Cibles initiales, à recalibrer après l'interview (aucune base de référence mesurée).

| # | Objectif | Mesure | Cible |
|---|---|---|---|
| O1 | Adoption réelle | La sœur utilise l'appli pour tous ses patients d'une semaine complète (« lundi ») | 1 semaine complète sans retour au papier/ancien outil |
| O2 | Zéro séance hors accord non vue | Séances faites au-delà des séances autorisées sans alerte préalable | 0 |
| O3 | Rapidité d'agenda | Créer un patient + une série de 10 séances | moins de 2 min, test utilisateur |
| O4 | Déclaration (remplace « bordereau ») | Créer une déclaration de factures confirmées et imprimer déclaration + factures + mémoires de séances | moins de 2 min pour 10 factures, sans ressaisie [conditionné à S6b, S7a] |
| O5 | Visibilité trésorerie | Montants dus par la CNAM (par déclaration et ancienneté) et par les patients consultables | 100 % des séances faites rattachées à un statut de paiement |
| O6 | Sécurité | Accès à un dossier patient tracé dans le journal d'audit, lisible par le kiné avec le nom du patient | 100 % des lectures/écritures tracées ; 0 accès sans authentification |
| O7 | Intention de payer | Prix mensuel acceptable annoncé par la sœur et 2 autres kinés | à collecter, H9 |
| O8 | Aucune facture oubliée | PEC confirmées avec facture non déclarée depuis plus de N jours (seuil configurable) sans alerte | 0 [S7a] |
| O9 | Fichier accepté (conditionnel, seulement si S7b est lancée) | Fichier généré accepté par la CNAM au premier dépôt | 100 % sur un échantillon de 3 déclarations réelles, mesuré par la sœur |

## 4. Périmètre du MVP

8 stories dans le MVP. Détail, critères Given/When/Then et questions bloquantes dans `stories.md`. L'amendement du journal d'audit (affichage du nom du patient) est un amendement de S1, pas une neuvième story.

| Story | Intitulé | MoSCoW | Statut (état réel du dépôt, 2026-11-15) |
|---|---|---|---|
| S1 | Connexion sécurisée par cabinet, rôles, journal d'audit | Must | LIVRÉE (back et front) ; amendement v0.3 à faire (nom du patient dans le journal) |
| S2 | Fiche patient (identité, affiliation par défaut) + consentement | Must | À faire / prête (plan S2 v0.2) ; amendement v0.2 intégré au périmètre |
| S3 | Agenda avec série de séances | Must | À faire / prête (plan S3 v0.2) ; `praticien_id` NOT NULL décidé |
| S4 | PEC : autorisées / faites / restantes + statuts (accord, cycle) | Must | Prête (après S3) ; « Confirmée » conditionnée à QO-35 |
| S5 | Séance : compte-rendu et bilan simple (EVA, notes) | Should | Prête (après S3) |
| S6a | Encaissement, reçu patient, caisse du jour | Must | Prête sous réserve H7 |
| S6b | Facture PEC numérotée (HT/TVA/TTC), impression facture et mémoires de séances | Must | BLOQUÉE en attente de la sœur |
| S7a | Déclaration CNAM (regroupement de factures, impressions, alerte « à déclarer », suivi dépôt/remboursement) | Must | BLOQUÉE en attente de la sœur ; palier minimal débloquable |
| S7b | Générateur du fichier de déclaration | Could, conditionnel | BLOQUÉE, hors MVP |

Hors compte, conditionnelle : S1c (plusieurs comptes KINE par cabinet, droits complets), seulement après QO-14 et QO-37.

Pourquoi chaque « Must » (une ligne) :
- S1 : sans authentification, rôles et audit, on ne peut pas toucher à des données de santé (non négociable, CLAUDE.md).
- S2 : sans patient rien n'existe, et le consentement tracé est exigé probablement par la loi 2004-63 et distingue l'appli de Kine PRO [O].
- S3 : le quotidien du kiné est une série de séances rapprochées ; sans agenda, l'appli n'est pas utilisable lundi.
- S4 : la PEC est le conteneur CNAM (accord, séances autorisées, n° d'assuré) dont dépendent facture et déclaration, et le suivi « restantes » évite la perte sèche.
- S6a : le patient paie en espèces un reste à charge élevé (~15 DT) ; le kiné doit remettre un reçu et connaître sa caisse.
- S6b : la facture est portée par la PEC et est le prérequis de toute déclaration ; imprimer facture et mémoire de séances est la parité minimale avec Kine PRO.
- S7a : le dépôt en lots et le remboursement tardif sont la douleur n°1 sourcée ; l'alerte « à déclarer » protège la trésorerie.

Pourquoi S5 reste « Should » : utile cliniquement [H6], ne bloque pas la valeur CNAM/trésorerie ; premier à sortir si le périmètre doit se réduire.

S7b, règle de décision : tant que la sœur n'a pas dit comment elle dépose (QO-26) et si le format est accepté (QO-25), S7b reste hors MVP. Si elle dépose un fichier et qu'on n'en génère pas, l'appli n'est pas utilisable pour le dépôt lundi : S7b passe alors Must et S5 sort du MVP pour tenir 8 stories. Aucune promesse d'export « compatible CNAM » sans fichier de référence.

### Paliers de livraison
1. Palier 0 (en cours) : S1 livrée ; reste S2 puis S3 à coder (le socle patient + agenda), puis l'amendement S1 (nom du patient dans le journal, qui n'a de sens qu'une fois S2 livrée).
2. Palier 1 (immédiat après S3) : S4, S5, S6a, et l'impression du mémoire de séances (première partie de S6b).
3. Palier 2 (après réponses sur TVA, numérotation, contenu de la facture) : facture numérotée HT/TVA/TTC (S6b).
4. Palier 3 (après règles de regroupement et de dépôt) : déclaration (S7a), d'abord en regroupement manuel.
5. Palier 4 (après fichier de référence et validation CNAM) : fichier (S7b).

Ordre de livraison conseillé : S1 (livrée), S2, S3, amendement S1, S4, S6a, S5, S6b, S7a, puis S7b si débloquée. Chaque story est une tranche verticale (DB, API, écran) démontrable.

### Exigences non fonctionnelles (transverses)
- Sécurité : HTTPS, chiffrement au repos des données de santé (dont n° d'assuré sur la PEC), mots de passe hachés, expiration de session, verrouillage après échecs, isolation stricte entre cabinets, sauvegardes [H8].
- Audit : toute lecture/écriture d'un dossier patient, d'une PEC, d'une facture ou d'une déclaration est journalisée. DÉCIDÉ : le journal affiche le nom du patient, calculé à la lecture à partir de l'identifiant (jamais stocké dans le journal, pour qu'une fiche archivée ou corrigée ne laisse pas de copie du nom) ; la lecture du journal est réservée à la permission d'audit (KINE).
- i18n/RTL : tous les textes passent par des clés ; FR livré, AR préparé ; livraison de l'arabe hors MVP.
- Montants en dinar tunisien : entiers en millimes, 3 décimales à l'affichage ; arrondis calculés (HT/TVA) documentés et testés.
- Numérotation : toute numérotation légale (factures) est allouée en transaction, sans trou, jamais réattribuée [H17, à valider].
- Compatibilité : navigateur desktop d'abord ; responsive [H10].
- Aucune donnée réelle de patient en production avant validation juridique d'hébergement et de conformité INPDP ; échanges de captures et de fichiers avec la sœur ANONYMISÉS (pas de noms, n° d'assuré, codes PEC, factures, identifiant prestataire).

## 5. HORS MVP (explicitement)

| Exclu | Raison / source |
|---|---|
| Générateur de fichier de déclaration (S7b) | Format non documenté publiquement, acceptation CNAM inconnue [FK 7, H21] ; conditionnel |
| « Import Qr code » | Contenu du QR inconnu [FK 3, H] ; saisie manuelle de la PEC suffit |
| Entité « Prestation » (plan de traitement) distincte de la PEC | Décision H19 : le compteur suit la PEC ; à reconsidérer si QO-34 montre plusieurs prestations par PEC |
| RH, messagerie, suivi d'activité, groupes (menus Kine PRO) | Aucun besoin terrain établi [FK] ; périmètre ERP à éviter |
| Photo, étiquettes, fonction du patient | Idem ; reconsidérer après interview |
| Multi-praticiens complet (agenda par praticien, RH, déclarations par praticien) | MVP = cabinet seul ; le modèle de données porte `praticien_id` NOT NULL (H5b, décidé) ; comptes KINE multiples = S1c, conditionnelle |
| Rôle restreint de « kiné collaborateur » | DÉCIDÉ : reporté ; un collaborateur a les droits complets du KINE ; à reconsidérer seulement si la sœur le demande (une ligne dans la matrice de permissions, ADR-005) |
| Rappels SMS/WhatsApp | Coût et canal non validés |
| Prise de RDV en ligne publique, portail patient | Hors piste MVP |
| Paiement en ligne | Cadre BCT non étudié ; espèces dominantes [H12] |
| Télétransmission CNAM / E-CNAM API | Existence d'une API non démontrée [FK 7, S] |
| Comptabilité, dépenses, déclarations fiscales | Régime fiscal non couvert ; la TVA n'est calculée qu'à titre déduit dans S6b |
| Facture électronique à valeur fiscale certifiée | Cadre légal non trouvé |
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
| H2 | Process CNAM : accord préalable avec nb de séances, séances parfois réduites, dépôt en déclaration ; détails inconnus. ÉCLAIRÉ par captures : statuts et documents imprimés [O] | BK [S 2017], FK 3, 5 | S4, S7a |
| H3 | Tarifs : 11 (v0.1) ou 11,5 DT par séance (observé [O FK 3]), reste à charge ~15 DT ; saisis par séance, jamais codés en dur | BK, FK 3 | S4, S6a, S6b |
| H4 | Champs fiche patient : identité, CIN, pathologie, prescripteur ; ÉCLAIRÉ : le n° d'affiliation est porté par la PEC (H13) | BK, FK 1 | S2, S4 |
| H5 | REVUE : v0.1 posait « un praticien par agenda » ; Kine PRO a un champ « responsable » et des menus RH [O]. Nouvelle formulation : le MVP vise un cabinet seul, mais plusieurs kinés par cabinet sont possibles. Voir H5b | BK, FK 2 | S3, S1 |
| H5b | DÉCIDÉ (CEO, v0.3) : le modèle de données porte `praticien_id` OBLIGATOIRE (NOT NULL) sur série, rendez-vous et PEC (`responsable_id`) dès S3 ; rempli automatiquement pour un cabinet à un seul kiné (praticien par défaut), sélecteur masqué s'il n'y a qu'un praticien. Remplace « nullable » de v0.2 (une valeur vide contournerait la protection contre la double réservation, ADR-012/020). L'identifiant prestataire de la déclaration est par praticien [D, H20]. Comptes KINE multiples : S1c, conditionnelle à QO-14 et QO-37 | FK 2, FK 6 ; ADR-020 | S1, S3, S4, S7a |
| H6 | Bilan simple : EVA 0-10 + notes libres | BK | S5 |
| H7 | REVUE : le reçu est le justificatif de la part payée par le patient, sans valeur de facture ; la facture CNAM est portée par la PEC (S6b). Cas hors CNAM (reçu ou facture) inconnu | RG, FK 3, QT C3 | S6a, S6b |
| H8 | Hébergement, INPDP, rôles responsable de traitement / sous-traitant, consentement : à valider juridiquement | RG | S1, S2 |
| H9 | Capacité et volonté de payer faibles ; prix à définir | SY risque 2 | O7 |
| H10 | Connexion internet fiable au cabinet ; usage PC/tablette | QT Q9 | S1 à S7a |
| H11 | Existence et périmètre du rôle secrétaire | CLAUDE.md, QT Q1 | S1, S5, S6a, S6b |
| H12 | Encaissement principalement en espèces | BK, QT Q7 | S6a |
| H13 | Le n° d'affiliation (racine + clé) est porté par la PEC ; la fiche patient n'en garde qu'une valeur par défaut. Qualité : liste assuré/ayant droit sur le patient, assuré/conjoint sur la PEC [O] | FK 1, 3 | S2, S4 |
| H14 | Une PEC a deux axes de statut : accord (EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE) et cycle (BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE). Alternative : « Confirmée » = accord reçu | FK 3, BK | S4, S7a |
| H15 | TVA de 7 % incluse dans le tarif de 11,5 DT [D : HT = TTC/1,07 ; vérifié sur les exemples] ; régime réel inconnu, aucune source tunisienne publique | FK 4 | S6b, S7a |
| H16 | Les déclarations sont déposées par lots, 6 à 12 mois après les séances [D, 3 fichiers] ; un délai légal de dépôt peut exister (à confirmer) | FK 5, 6 | S7a |
| H17 | Les n° de facture se suivent sur l'année à travers les déclarations [D] ; un trou de numérotation observé (facture 002 absente d'une déclaration) ; exigence de numérotation sans trou à valider avec un comptable | FK 6 | S6b, S7a |
| H18 | Bureau CNAM : l'en-tête du fichier porte un bureau constant (dépôt du cabinet), chaque ligne le bureau de l'assuré [D] ; explique peut-être le bureau de la déclaration différent de celui du PEC [O] | FK 5, 6 | S7a, S7b |
| H19 | Le compteur « restantes » suit la PEC ; la prestation (programmé/affecté/réalisé) n'est pas modélisée au MVP | FK 2, 8 | S4 |
| H20 | L'identifiant prestataire est propre à un praticien ; un cabinet à plusieurs kinés dépose une déclaration par praticien [D, non vérifié] | FK 6 | S1, S7a |
| H21 | Le format de fichier observé (largeur fixe, aaaammjj, millimes sur 10 chiffres, code constant « 71 » et champ « 01 » inexpliqués) est accepté tel quel par la CNAM : AUCUNE spécification publique ; ne pas promettre d'export compatible | FK 6, 7 | S7b |

## 7. Risques

| Risque | Impact | Mitigation |
|---|---|---|
| Réglementaire : hébergement, INPDP, transfert hors Tunisie | Bloque la production avec données réelles | Avis juridique en parallèle ; ADR hébergement ; données fictives d'ici là |
| Process CNAM mal compris ou changé (nouvelle plateforme E-CNAM juillet 2026 [S]) | S4, S6b, S7a inutilisables | Interview avec documents réels avant de débloquer S6b/S7a ; paliers ; champs configurables |
| Fichier CNAM non documenté, format non confirmé [H21] | S7b livre un fichier rejeté ; atteinte de crédibilité | Fichier de référence anonymisé ; golden file ; drapeau de désactivation ; aucune promesse |
| Fiscal : TVA, numérotation sans trou | Factures non conformes | Avis comptable avant S6b ; numérotation transactionnelle ; TVA paramétrable |
| Coût de changement face à Kine PRO | Pas d'adoption | Simplicité, consentement, bilingue ; import à étudier ; interview sur les raisons de changer (QT B11) |
| Multi-praticiens plus répandu que prévu (H5) | Modèle de données à refaire | `praticien_id` NOT NULL dès la première migration de S3 (aucune donnée réelle à migrer, S3 n'étant pas codée) |
| Secret entre kinés associés (un collaborateur voit tous les patients du cabinet) | Modèle cabinet-unique insuffisant | Décision actuelle : droits complets ; à demander (QO-14) avant d'ouvrir S1c |
| Nom du patient visible dans le journal d'audit | Fuite de donnée de santé par le journal | Nom calculé à la lecture, jamais stocké ; permission d'audit réservée au KINE ; lecture du journal elle-même tracée |
| Dépendance à un seul retour terrain | Produit sur-mesure | Interviewer 2 à 3 autres kinés avant la sortie publique |
| Propriété intellectuelle : reprendre l'interface de Kine PRO | Litige | Reprendre le flux métier et les champs, pas l'habillage [SY] |
| Données réelles dans les échanges de captures/fichiers | Fuite de données de santé | Consigne d'anonymisation (QT C) ; exemples fictifs seulement |
| Faible capacité de paiement | Pas de modèle économique | Valider H9 avant les extras |

## 8. Jalons de décision avant développement
1. Seule S1 est livrée. S2 puis S3 sont à coder (plans v0.2 de l'architecte) ; S4, S5 et S6a peuvent démarrer ensuite sans attendre la sœur. Décisions CEO actées (v0.3) : `praticien_id` NOT NULL, droits complets pour un kiné collaborateur, nom du patient dans le journal d'audit.
2. Interview de la sœur, avec ses documents réels et ses captures anonymisées : sections B et C de `questions-terrain.md`. Questions bloquantes par story dans `stories.md` et `questions-ouvertes.md`. Inchangées par la mise à jour v0.3.
3. Avis comptable (TVA, numérotation, reçu/facture) avant S6b.
4. Fichier de référence anonymisé et réponse sur l'acceptation CNAM avant S7b.
5. L'architecte produit l'ADR hébergement/sécurité avant tout déploiement hors poste de développement ; il aligne les plans S2/S3 sur les critères amendés (`stories.md`).
