# PRD : MVP du SaaS pour kinésithérapeutes libéraux en Tunisie

Version 0.4, 2026-11-15. Auteur : Product Owner.
Entrées : `docs/recherche/` (concurrents, flux-kinepro, besoins-kine, reglementation, questions-terrain, synthese) et réponses de terrain du CEO (v0.4).
Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (dont l'analyse de 3 fichiers de déclaration par le CEO), [C] réponse du CEO « à confirmer par la sœur kiné », [H] hypothèse à valider. Les réponses [C] ne sont PAS encore confirmées par la sœur. Hypothèses numérotées H1...H21 ; chaque story cite celles dont elle dépend (`stories.md`). Aucune donnée réelle dans ce document : tous les exemples sont fictifs.

Statut de validation : le process CNAM réel de la sœur kiné n'est confirmé qu'en partie (réponses [C] du CEO), la réglementation n'est PAS vérifiée juridiquement, la TVA (7 %) et la numérotation des factures n'ont pas été vues par un comptable. Questions ouvertes : `questions-ouvertes.md` (QO-n). Dette technique de S1 : `dette-technique.md`.

## DÉCISION DU CEO EN ATTENTE (v0.4)

**S5 (compte-rendu et bilan simple) : PROPOSÉ HORS MVP, décision du CEO en attente.**
- Règle écrite en v0.3 : si le dépôt se fait par fichier, S7b passe Must et S5 sort du MVP pour tenir 8 stories maximum.
- Fait de terrain [C, QO-26] : la sœur dépose sur une clé USB contenant les fichiers Freed, rien d'autre (pas de papier). S7b est donc Must.
- Compte : sans S5, le MVP = 8 stories (S1, S2, S3, S4, S6a, S6b, S7a, S7b). Avec S5, il en compterait 9, ce qui dépasse la limite de 8.
- Le PO n'a PAS tranché : S5 est marquée « proposé hors MVP » partout, mais son texte reste dans `stories.md` tant que le CEO n'a pas décidé. Options : (a) S5 hors MVP (recommandée, règle appliquée) ; (b) S5 reste et une autre story sort ou fusionne ; (c) relever la limite à 9.

Autres points à valider par le CEO : voir section 8.

## Journal des changements

### v0.3 -> v0.4 (2026-11-15) : réponses de terrain du CEO (à confirmer par la sœur kiné)
- QO-35 RÉPONDUE : « Confirmée » = validation interne par le kiné, PAS un accord CNAM [C, déduit de l'historique d'un dossier]. S4 débloquée ; les deux axes restent séparés (suivi interne : Brouillon / Confirmée ; cycle CNAM : Déposée / Remboursée) ; l'accord (en attente / accordé / réduit / refusé) reste un statut distinct.
- QO-26 RÉPONDUE : dépôt sur clé USB avec les fichiers Freed, pas de papier ; une solution en ligne E-CNAM (nouvelle version juillet 2026) est peut-être proposée, à confirmer. S7b passe COULD -> MUST ; les impressions de S7a deviennent secondaires ; le format reste isolé derrière une interface (ADR-019). S5 : voir encadré ci-dessus.
- QO-30 RÉPONDUE : TVA 7 % confirmée [C ; recoupée par le calcul sur 3 fichiers et des captures]. Devient un PARAMÈTRE du cabinet, 7 % par défaut ; validation par un comptable avant la mise en production (avant la première vraie facture). REMPLACE la règle « jamais de valeur par défaut dans le code ». Impact ADR-017 à signaler à l'architecte (ADR non modifiée).
- QO-38 PARTIELLE : des patients non inscrits à la CNAM existent. S2 : n° d'affiliation et qualité facultatifs ; S3 : série possible sans PEC ; S4 : uniquement les patients avec PEC ; S6a : tous les patients (paiement intégral sans part CNAM) ; S7 : uniquement les factures liées à une PEC. Reste ouvert : reçu ou facture pour un patient hors CNAM, avec ou sans TVA.
- QO-17 : la sœur travaille seule ; rôle secrétaire utile mais non prioritaire (H11 reste provisoire).
- QO-20 : PC d'abord, connexion fiable ; pas de mode hors-ligne dans le MVP.
- QO-13 : durée de créneau variable (par patient ou par acte) : S3 gère une durée par série ou par séance, avec durée par défaut paramétrable au cabinet ; à vérifier par l'architecte (plan-S3).
- QO-15 : champs indispensables de la fiche patient : identité et contact, CIN ou passeport (chiffré), médecin prescripteur ou pathologie. L'assurance CNAM n'est pas indispensable sur la fiche (la valeur qui fait foi est sur la PEC).
- QO-8 (partiel) : tarif observé 11,5 DT par séance, TTC (TVA 7 % incluse) ; reste à confirmer conventionné vs non conventionné.
- Nouveau document : `dette-technique.md`. Nouvelles sections « À poser à la sœur » et « À poser au comptable » dans `questions-ouvertes.md`.

### v0.2 -> v0.3 (2026-11-15) : correction du statut et décisions du CEO
- CORRECTION DE STATUT : seule S1 est livrée (back et front). S2 et S3 étaient indûment marquées « Implémentée » : le dépôt ne contient que la migration V1 et aucun code patient ni agenda. Elles repassent à « À faire / prête » (plans v0.2 de l'architecte). Conséquence : l'« amendement S2 » et l'« impact S3 » ne sont plus des modifications de code livré mais des critères à intégrer directement lors du développement.
- DÉCIDÉ (CEO) : `praticien_id` est OBLIGATOIRE (NOT NULL) sur séries et rendez-vous, rempli automatiquement pour un cabinet à un seul kiné ; remplace « nullable » de v0.2 (H5b, S3, S4). Suit ADR-020.
- DÉCIDÉ (CEO) : un kiné collaborateur a les droits complets du KINE (story S1c, toujours conditionnelle à QO-14 et QO-37) ; le rôle restreint est reporté.
- DÉCIDÉ (CEO) : le journal d'audit affiche le nom du patient (champ calculé à la lecture, jamais stocké), accès réservé par permission. Amendement de S1 (critères 8 et 9), impact signalé dans `stories.md`.

### v0.1 -> v0.2
- Concurrent : Kine PRO existe (captures [O]) ; la phrase « aucun outil kiné adapté repéré » de v0.1 est retirée. Le module CNAM devient la PARITÉ minimale, pas un différenciateur seul.
- Flux CNAM : de « un bordereau par cycle » à Patient -> PEC (facture) -> Déclaration en lots -> fichier -> dépôt -> remboursement [O FK 3, 5 ; D FK 6].
- Périmètre : S6 et S7 scindées en paliers (S6b, S7a, S7b) ; MVP = 8 stories ; S7b conditionnelle hors compte (devenue Must en v0.4).
- Hypothèses : H5 revue (multi-praticiens) ; H7 revue (reçu/facture) ; H13 à H21 ajoutées.
- Objectifs : O4 reformulé (déclaration) ; O8, O9 ajoutés.

## 1. Problème

Le kiné libéral tunisien gère des cycles de séances répétitives (10 à 15 [H]) payés en partie par la CNAM, selon un process lent :
- prise en charge (PEC) théoriquement reçue avant de commencer, en pratique en retard ; séances parfois réduites par le médecin contrôleur ; paiement CNAM en retard (délai légal 1 mois, 3 à 4 mois selon le syndicat en 2017, nouveaux retards en 2026) [S : économiste maghrébin 2017, AllAfrica/La Presse 2026] ;
- déclaration des factures à la CNAM en lots, déposés 6 à 12 mois après les séances [D, 3 fichiers analysés, H16], sur une clé USB contenant les fichiers Freed [C, QO-26] : le risque est d'oublier ou de retarder des factures, avec un éventuel délai légal de dépôt non confirmé [QO-28] ;
- tarif bas (11,5 DT/séance TTC observé, TVA 7 % incluse [C, QO-30 ; QO-8 : conventionné ou non à confirmer], reste à charge patient d'environ 15 DT [S partiel]) donc peu de marge d'erreur : une séance non facturée ou hors accord est une perte sèche ;
- trésorerie tendue : besoin de savoir qui doit quoi (patient et CNAM) [S : synthese, opportunité 2] ;
- une partie des patients n'est pas inscrite à la CNAM [C, QO-38] : ils paient intégralement, sans PEC.

Aujourd'hui : un concurrent tunisien, Kine PRO, couvre déjà le flux complet (PEC, facture, déclaration, fichier) [O, FK]. Ses faiblesses probables [H] : complexité de type ERP (trois objets et trois jeux de statuts), pas de consentement visible [O], mobile/arabe/rappels inconnus, sécurité non documentée. Le coût de changement (habitudes, historique) est le principal frein.

Hypothèse de valeur centrale [H1] : le suivi de la PEC et de la déclaration CNAM, plus simple, plus sûr (consentement, rôles, audit) et bilingue, est ce qui fait changer le kiné. Positionnement : remplaçant plus simple et plus sûr, pas pionnier. Puisque la sœur dépose un fichier sur clé USB, un remplaçant qui ne génère pas ce fichier est inutilisable pour elle : S7b est une condition d'adoption [C].

## 2. Utilisateurs

| Rôle | Description | Statut |
|---|---|---|
| Kiné (propriétaire du cabinet) | Cible principale, cabinet seul ou petit cabinet. Première testeuse : la sœur, qui travaille seule [C, QO-17]. Rôle « responsable » d'une PEC. | [S] CLAUDE.md, [C] |
| Kiné associé / praticien supplémentaire | Peut exister : Kine PRO a un champ « responsable » et des menus RH [O FK 2]. Le MVP n'est PAS organisé pour lui, mais le modèle de données le prévoit (`praticien_id` obligatoire). DÉCIDÉ : s'il existe, il a les droits complets du KINE (S1c, conditionnelle à QO-14 et QO-37) ; rôle restreint reporté. | [D], H5b, QO-14 |
| Secrétaire | Gère agenda, accueil, encaissement. La sœur travaille seule [C, QO-17] : rôle utile mais NON prioritaire ; déjà livré dans S1 ; matrice de permissions (H11) provisoire. | [H11], [C] |
| Patient | Reçoit un reçu papier/PDF, donne son consentement. Pas d'accès à l'application dans le MVP. Certains patients ne sont pas inscrits à la CNAM [C, QO-38]. | Décision PO, [C] |

Les stories ont pour acteur patient uniquement quand un bénéfice patient direct existe (S2 consentement, S6a reçu).

## 3. Objectifs mesurables

Cibles initiales, à recalibrer après l'interview (aucune base de référence mesurée).

| # | Objectif | Mesure | Cible |
|---|---|---|---|
| O1 | Adoption réelle | La sœur utilise l'appli pour tous ses patients d'une semaine complète (« lundi ») | 1 semaine complète sans retour au papier/ancien outil |
| O2 | Zéro séance hors accord non vue | Séances faites au-delà des séances autorisées sans alerte préalable | 0 |
| O3 | Rapidité d'agenda | Créer un patient + une série de 10 séances | moins de 2 min, test utilisateur |
| O4 | Déclaration (remplace « bordereau ») | Créer une déclaration de factures confirmées et en tirer le fichier à copier sur la clé USB (S7b) ; impressions (déclaration, factures, mémoires de séances) secondaires | moins de 2 min pour 10 factures, sans ressaisie [conditionné à S6b, S7a, S7b] |
| O5 | Visibilité trésorerie | Montants dus par la CNAM (par déclaration et ancienneté) et par les patients consultables | 100 % des séances faites rattachées à un statut de paiement |
| O6 | Sécurité | Accès à un dossier patient tracé dans le journal d'audit, lisible par le kiné avec le nom du patient | 100 % des lectures/écritures tracées ; 0 accès sans authentification |
| O7 | Intention de payer | Prix mensuel acceptable annoncé par la sœur et 2 autres kinés | à collecter, H9 |
| O8 | Aucune facture oubliée | PEC confirmées avec facture non déclarée depuis plus de N jours (seuil configurable) sans alerte | 0 [S7a] |
| O9 | Fichier accepté (S7b, Must depuis v0.4) | Fichier généré accepté par la CNAM au premier dépôt | 100 % sur un échantillon de 3 déclarations réelles, mesuré par la sœur |

## 4. Périmètre du MVP

8 stories dans le MVP si S5 sort (décision du CEO en attente, voir en tête). Détail, critères Given/When/Then et questions bloquantes dans `stories.md`. L'amendement du journal d'audit (affichage du nom du patient) est un amendement de S1, pas une neuvième story.

| Story | Intitulé | MoSCoW | Statut (état réel du dépôt, 2026-11-15) |
|---|---|---|---|
| S1 | Connexion sécurisée par cabinet, rôles, journal d'audit | Must | LIVRÉE (back et front) ; amendement v0.3 à faire (nom du patient dans le journal) ; dette : `dette-technique.md` |
| S2 | Fiche patient (identité, CIN/passeport, prescripteur ou pathologie ; affiliation facultative) + consentement | Must | À faire / prête (plan S2 v0.2) ; critères mis à jour v0.4 |
| S3 | Agenda avec série de séances (durée par série ou par séance ; série sans PEC possible) | Must | À faire / prête (plan S3 v0.2, à faire vérifier par l'architecte pour la durée) |
| S4 | PEC : autorisées / faites / restantes + statuts (accord, cycle) ; patients avec PEC seulement | Must | Prête (après S3) ; DÉBLOQUÉE (QO-35 répondue) |
| S5 | Séance : compte-rendu et bilan simple (EVA, notes) | Should | PROPOSÉ HORS MVP, décision du CEO en attente |
| S6a | Encaissement, reçu patient, caisse du jour (tous patients, avec ou sans CNAM) | Must | Prête sous réserve H7 (reçu ou facture hors CNAM, QO-38 restante) |
| S6b | Facture PEC numérotée (HT/TVA/TTC, TVA paramétrable 7 % par défaut), impression facture et mémoires de séances | Must | BLOQUÉE en attente de la sœur et du comptable (QO-29, QO-42) ; TVA levée sous réserve de validation comptable avant mise en production |
| S7a | Déclaration CNAM (regroupement de factures liées à une PEC, alerte « à déclarer », suivi dépôt/remboursement ; impressions secondaires) | Must | BLOQUÉE en attente de la sœur ; palier minimal débloquable |
| S7b | Générateur du fichier de déclaration (clé USB), derrière une interface (ADR-019) | Must (depuis v0.4) | BLOQUÉE en attente du fichier de référence et de QO-25, QO-27, QO-31 |

Hors compte, conditionnelle : S1c (plusieurs comptes KINE par cabinet, droits complets), seulement après QO-14 et QO-37. La sœur travaillant seule [C], S1c est improbable pour le premier cabinet.

Pourquoi chaque « Must » (une ligne) :
- S1 : sans authentification, rôles et audit, on ne peut pas toucher à des données de santé (non négociable, CLAUDE.md).
- S2 : sans patient rien n'existe, et le consentement tracé est exigé probablement par la loi 2004-63 et distingue l'appli de Kine PRO [O].
- S3 : le quotidien du kiné est une série de séances rapprochées ; sans agenda, l'appli n'est pas utilisable lundi.
- S4 : la PEC est le conteneur CNAM (accord, séances autorisées, n° d'assuré) dont dépendent facture et déclaration, et le suivi « restantes » évite la perte sèche.
- S6a : le patient paie en espèces un reste à charge élevé (~15 DT), ou la totalité s'il n'est pas à la CNAM ; le kiné doit remettre un reçu et connaître sa caisse.
- S6b : la facture est portée par la PEC et est le prérequis de toute déclaration ; imprimer facture et mémoire de séances est la parité minimale avec Kine PRO.
- S7a : le dépôt en lots et le remboursement tardif sont la douleur n°1 sourcée ; l'alerte « à déclarer » protège la trésorerie.
- S7b : la sœur dépose sur une clé USB des fichiers Freed et rien d'autre [C, QO-26] ; sans fichier généré, l'appli ne remplace pas son outil actuel.

Pourquoi S5 est « proposé hors MVP » : utile cliniquement [H6], mais ne conditionne ni la valeur CNAM ni la trésorerie ; c'est le premier à sortir quand S7b devient Must (règle v0.3). Décision du CEO en attente.

S7b, règle de décision (appliquée) : la sœur dépose un fichier [C, QO-26] et on doit donc en générer un : S7b est Must et S5 sort pour tenir 8 stories (en attente du CEO). Le format reste isolé derrière une interface (ADR-019) : si la CNAM propose un dépôt en ligne (E-CNAM, version juillet 2026, à confirmer), seule l'implémentation change. S7b reste BLOQUÉE tant que le fichier de référence anonymisé (QO-40) et l'acceptation par la CNAM (QO-25) ne sont pas obtenus. Aucune promesse d'export « compatible CNAM » sans fichier de référence ni validation.

### Paliers de livraison
1. Palier 0 (en cours) : S1 livrée ; dette « avant S2 » (voir `dette-technique.md`), puis S2 et S3 à coder, puis l'amendement S1 (nom du patient dans le journal, qui n'a de sens qu'une fois S2 livrée).
2. Palier 1 (immédiat après S3) : S4 (débloquée), S6a, et l'impression du mémoire de séances (première partie de S6b).
3. Palier 2 (après QO-29 et QO-42 ; TVA 7 % paramétrable) : facture numérotée HT/TVA/TTC (S6b). Validation comptable de la TVA avant la première vraie facture.
4. Palier 3 (après règles de regroupement et de dépôt) : déclaration (S7a), d'abord en regroupement manuel.
5. Palier 4 (après fichier de référence et validation CNAM) : fichier (S7b), qui est maintenant un Must : le fichier de référence (QO-40) est à obtenir tôt, en parallèle des paliers 1 à 3.

Ordre de livraison conseillé : S1 (livrée), S2, S3, amendement S1, S4, S6a, S6b, S7a, S7b. S5 : selon la décision du CEO. Chaque story est une tranche verticale (DB, API, écran) démontrable.

### Exigences non fonctionnelles (transverses)
- Sécurité : HTTPS, chiffrement au repos des données de santé (dont CIN/passeport et n° d'assuré sur la PEC), mots de passe hachés, expiration de session, verrouillage après échecs, isolation stricte entre cabinets, sauvegardes [H8].
- Audit : toute lecture/écriture d'un dossier patient, d'une PEC, d'une facture ou d'une déclaration est journalisée. DÉCIDÉ : le journal affiche le nom du patient, calculé à la lecture à partir de l'identifiant (jamais stocké dans le journal) ; la lecture du journal est réservée à la permission d'audit (KINE).
- i18n/RTL : tous les textes passent par des clés ; FR livré, AR préparé ; livraison de l'arabe hors MVP.
- Montants en dinar tunisien : entiers en millimes, 3 décimales à l'affichage ; arrondis calculés (HT/TVA) documentés et testés.
- TVA : taux paramétrable par cabinet, 7 % par défaut [C, QO-30] ; chaque facture mémorise le taux appliqué à sa création. Cette règle REMPLACE « jamais de valeur par défaut dans le code ». À signaler à l'architecte : impact sur ADR-017 (ADR non modifiée par le PO). Gate de mise en production : validation par un comptable avant la première vraie facture.
- Numérotation : toute numérotation légale (factures) est allouée en transaction, sans trou, jamais réattribuée [H17, à valider].
- Compatibilité : PC d'abord, connexion fiable [C, QO-20] ; AUCUN mode hors-ligne dans le MVP ; responsive en second plan [H10].
- Isolation du format de fichier : le générateur de fichier de déclaration est derrière une interface (ADR-019), pour changer de format ou passer à un dépôt en ligne sans toucher la déclaration.
- Aucune donnée réelle de patient en production avant validation juridique d'hébergement et de conformité INPDP ; échanges de captures et de fichiers avec la sœur ANONYMISÉS (pas de noms, n° d'assuré, codes PEC, factures, identifiant prestataire). Les fichiers Freed du CEO ne sont jamais copiés dans le dépôt : seule leur structure est consignée.

## 5. HORS MVP (explicitement)

| Exclu | Raison / source |
|---|---|
| S5 compte-rendu et bilan simple (PROPOSÉ, décision du CEO en attente) | Règle v0.3 : S7b Must => S5 sort pour tenir 8 stories ; utile cliniquement mais ne conditionne pas la valeur CNAM |
| Mode hors-ligne | PC avec connexion fiable [C, QO-20] |
| « Import Qr code » | Contenu du QR inconnu [FK 3, H] ; saisie manuelle de la PEC suffit |
| Entité « Prestation » (plan de traitement) distincte de la PEC | Décision H19 : le compteur suit la PEC ; à reconsidérer si QO-34 montre plusieurs prestations par PEC |
| RH, messagerie, suivi d'activité, groupes (menus Kine PRO) | Aucun besoin terrain établi [FK] ; périmètre ERP à éviter |
| Photo, étiquettes, fonction du patient | Idem ; reconsidérer après interview |
| Multi-praticiens complet (agenda par praticien, RH, déclarations par praticien) | MVP = cabinet seul [C] ; le modèle de données porte `praticien_id` NOT NULL (H5b, décidé) ; comptes KINE multiples = S1c, conditionnelle |
| Rôle restreint de « kiné collaborateur » | DÉCIDÉ : reporté ; un collaborateur a les droits complets du KINE |
| Évolution du rôle secrétaire (au-delà de S1 et S6a) | Non prioritaire [C, QO-17] |
| Rappels SMS/WhatsApp | Coût et canal non validés |
| Prise de RDV en ligne publique, portail patient | Hors piste MVP |
| Paiement en ligne | Cadre BCT non étudié ; espèces dominantes [H12] |
| Télétransmission CNAM / dépôt en ligne E-CNAM par API | Existence d'une API non démontrée [FK 7, S] ; la nouvelle version E-CNAM (juillet 2026) est à confirmer [C] ; le format de fichier reste derrière une interface (ADR-019) pour l'accueillir plus tard |
| Comptabilité, dépenses, déclarations fiscales | Régime fiscal non couvert ; la TVA n'est calculée que pour la facture (S6b) |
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
| H2 | Process CNAM : accord préalable avec nb de séances, séances parfois réduites, dépôt en déclaration ; détails inconnus. ÉCLAIRÉ par captures : statuts et documents imprimés [O] ; dépôt sur clé USB [C] | BK [S 2017], FK 3, 5 | S4, S7a |
| H3 | Tarifs : 11,5 DT par séance TTC observé [O FK 3, C QO-8], reste à charge ~15 DT ; conventionné vs non conventionné à confirmer ; saisis par séance (paramétrables), jamais codés en dur | BK, FK 3 | S4, S6a, S6b |
| H4 | Champs fiche patient : identité et contact, CIN ou passeport, médecin prescripteur ou pathologie [C, QO-15] ; assurance CNAM facultative ; le n° d'affiliation est porté par la PEC (H13) | BK, FK 1 | S2, S4 |
| H5 | REVUE : le MVP vise un cabinet seul [C] ; plusieurs kinés par cabinet restent possibles. Voir H5b | BK, FK 2 | S3, S1 |
| H5b | DÉCIDÉ (CEO, v0.3) : le modèle de données porte `praticien_id` OBLIGATOIRE (NOT NULL) sur série, rendez-vous et PEC (`responsable_id`) dès S3 ; rempli automatiquement pour un cabinet à un seul kiné, sélecteur masqué. L'identifiant prestataire de la déclaration est par praticien [D, H20]. Comptes KINE multiples : S1c, conditionnelle | FK 2, FK 6 ; ADR-020 | S1, S3, S4, S7a |
| H6 | Bilan simple : EVA 0-10 + notes libres | BK | S5 (proposé hors MVP) |
| H7 | REVUE : le reçu est le justificatif de la part payée par le patient, sans valeur de facture ; la facture CNAM est portée par la PEC (S6b). Cas hors CNAM : le patient existe [C, QO-38] ; reçu ou facture, avec ou sans TVA : inconnu | RG, FK 3, QT C3 | S6a, S6b |
| H8 | Hébergement, INPDP, rôles responsable de traitement / sous-traitant, consentement : à valider juridiquement | RG | S1, S2 |
| H9 | Capacité et volonté de payer faibles ; prix à définir | SY risque 2 | O7 |
| H10 | CONFIRMÉE [C, QO-20] : PC, connexion fiable ; pas de hors-ligne | QT Q9 | S1 à S7b |
| H11 | La sœur travaille seule ; secrétaire utile mais non prioritaire [C, QO-17] ; matrice de permissions provisoire | CLAUDE.md, QT Q1 | S1, S5, S6a, S6b |
| H12 | Encaissement principalement en espèces | BK, QT Q7 | S6a |
| H13 | Le n° d'affiliation (racine + clé) est porté par la PEC ; la fiche patient n'en garde qu'une valeur par défaut FACULTATIVE (patient hors CNAM possible [C]). Qualité : liste assuré/ayant droit sur le patient (facultative), assuré/conjoint sur la PEC [O] | FK 1, 3 | S2, S4 |
| H14 | Une PEC a deux axes de statut, plus l'accord : accord (EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE) ; cycle (BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE). CONFIRMÉE [C, QO-35] : CONFIRMEE = validation interne par le kiné, pas un accord CNAM | FK 3, BK | S4, S7a |
| H15 | TVA de 7 % incluse dans le tarif de 11,5 DT [D : HT = TTC/1,07, vérifié ; C : confirmée par le CEO, QO-30] ; paramètre du cabinet, 7 % par défaut ; régime réel à faire valider par un comptable avant la première vraie facture | FK 4 | S6b, S7a |
| H16 | Les déclarations sont déposées par lots, 6 à 12 mois après les séances [D, 3 fichiers] ; un délai légal de dépôt peut exister (à confirmer) | FK 5, 6 | S7a |
| H17 | Les n° de facture se suivent sur l'année à travers les déclarations [D] ; un trou de numérotation observé (facture 002 absente d'une déclaration) ; exigence de numérotation sans trou à valider avec un comptable | FK 6 | S6b, S7a |
| H18 | Bureau CNAM : l'en-tête du fichier porte un bureau constant (dépôt du cabinet), chaque ligne le bureau de l'assuré [D] | FK 5, 6 | S7a, S7b |
| H19 | Le compteur « restantes » suit la PEC ; la prestation (programmé/affecté/réalisé) n'est pas modélisée au MVP | FK 2, 8 | S4 |
| H20 | L'identifiant prestataire est propre à un praticien ; un cabinet à plusieurs kinés dépose une déclaration par praticien [D, non vérifié] | FK 6 | S1, S7a |
| H21 | Le format de fichier observé (largeur fixe, aaaammjj, millimes sur 10 chiffres, code constant « 71 » et champ « 01 » inexpliqués) est accepté tel quel par la CNAM : AUCUNE spécification publique ; la sœur dépose bien des fichiers Freed sur clé USB [C] ; ne pas promettre d'export compatible tant que non validé | FK 6, 7 | S7b |
| H22 | Un dépôt en ligne (E-CNAM, nouvelle version juillet 2026) existe peut-être pour les kinés [C, à confirmer] ; justifie l'interface ADR-019 | FK 7, [C] | S7b |
| H23 | La durée d'un créneau varie selon le patient ou l'acte [C, QO-13] | QT Q3 | S3 |

## 7. Risques

| Risque | Impact | Mitigation |
|---|---|---|
| Réglementaire : hébergement, INPDP, transfert hors Tunisie | Bloque la production avec données réelles | Avis juridique en parallèle ; ADR hébergement ; données fictives d'ici là |
| Process CNAM mal compris ou changé (nouvelle plateforme E-CNAM juillet 2026 [S]) | S4, S6b, S7a inutilisables | Réponses [C] à confirmer par la sœur ; paliers ; champs configurables |
| Fichier CNAM non documenté, format non confirmé [H21] ; S7b est désormais Must | S7b livre un fichier rejeté ; la sœur ne peut pas quitter son outil actuel ; atteinte de crédibilité | Obtenir TÔT le fichier de référence anonymisé (QO-40) ; golden file ; interface ADR-019 ; drapeau de désactivation ; aucune promesse |
| Fiscal : TVA 7 % par défaut non validée par un comptable ; numérotation sans trou | Factures non conformes | Taux paramétrable ; avis comptable AVANT la première vraie facture ; numérotation transactionnelle |
| Coût de changement face à Kine PRO | Pas d'adoption | Simplicité, consentement, bilingue ; import à étudier ; interview sur les raisons de changer (QT B11) |
| Multi-praticiens plus répandu que prévu (H5) | Modèle de données à refaire | `praticien_id` NOT NULL dès la première migration de S3 |
| Secret entre kinés associés | Modèle cabinet-unique insuffisant | Décision actuelle : droits complets ; à demander (QO-14) avant d'ouvrir S1c |
| Nom du patient visible dans le journal d'audit | Fuite de donnée de santé par le journal | Nom calculé à la lecture, jamais stocké ; permission d'audit réservée au KINE ; lecture du journal elle-même tracée |
| Dépendance à un seul retour terrain (la sœur, via le CEO) | Produit sur-mesure | Interviewer 2 à 3 autres kinés avant la sortie publique |
| Propriété intellectuelle : reprendre l'interface de Kine PRO | Litige | Reprendre le flux métier et les champs, pas l'habillage [SY] |
| Données réelles dans les échanges de captures/fichiers | Fuite de données de santé | Consigne d'anonymisation (QT C) ; exemples fictifs seulement ; fichiers Freed du CEO jamais copiés dans le dépôt |
| Faible capacité de paiement | Pas de modèle économique | Valider H9 avant les extras |
| Dette de sécurité de S1 non levée avant S2 ou avant donnée réelle | Données de santé exposées | `dette-technique.md` avec seuils de déclenchement ; MFA (S1b) prérequis de toute donnée réelle |

## 8. Jalons de décision avant développement
1. Seule S1 est livrée. Avant S2 : voir « À faire avant S2 » dans `dette-technique.md`. Puis S2 et S3 (plans v0.2 de l'architecte ; l'architecte vérifie la durée de créneau variable dans plan-S3). S4 peut démarrer après S3 (QO-35 répondue), ainsi que S6a.
2. Décisions du CEO en attente :
   - S5 : sort du MVP (recommandé) ou reste ? Voir en tête.
   - Critère de complétude de la fiche patient (S2) : CIN/passeport et prescripteur ou pathologie « indispensables » sont-ils obligatoires à l'enregistrement ou seulement signalés « fiche incomplète » ? Proposition PO : obligatoires = nom, prénom, téléphone ; les deux autres signalés.
   - Condition de confirmation d'une PEC (S4 critère 12) : proposition PO = champs complets et séances prescrites > 0, SANS exiger un accord (Confirmée n'est plus un accord).
   - Fichier de référence S7b (QO-40) : le CEO peut produire une version anonymisée de l'un de ses 3 fichiers ; à lui de décider.
3. Interview de la sœur : voir « À poser à la sœur » dans `questions-ouvertes.md` (7 questions courtes, format WhatsApp).
4. Avis comptable : voir « À poser au comptable » (validation TVA 7 % avant la première vraie facture, numérotation, reçu/facture hors CNAM).
5. Fichier de référence anonymisé et réponse sur l'acceptation CNAM avant de coder S7b.
6. L'architecte produit l'ADR hébergement/sécurité avant tout déploiement hors poste de développement ; il aligne les plans S2/S3 sur les critères mis à jour (`stories.md`) et signale l'impact de la TVA par défaut sur ADR-017.
