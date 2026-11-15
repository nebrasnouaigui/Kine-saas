# Questions ouvertes à valider avec la sœur kiné

Mise à jour v0.4 (2026-11-15) : report des réponses de terrain du CEO (marquées « RÉPONDUE le 2026-11-15, source : CEO, à confirmer par la sœur kiné »). Rien n'est confirmé directement par la sœur. Mise à jour v0.3 : correction du statut (seule S1 est livrée). Mise à jour v0.2 : intégration de `docs/recherche/flux-kinepro.md`.

Priorité : B = bloquant (à lever avant de coder la story citée) ; I = important (avant la sortie) ; C = confort.
Statut : OUVERTE ; ÉCLAIRÉE (une capture ou un fichier a répondu en partie) ; NOUVELLE (v0.2) ; DÉCIDÉE (tranchée par le CEO) ; RÉPONDUE (réponse du CEO à confirmer par la sœur) ; PARTIELLE (réponse partielle du CEO, reste ouvert indiqué).
Les numéros Qn renvoient au guide `docs/recherche/questions-terrain.md`. Consigne : captures et fichiers ANONYMISÉS ; les fichiers Freed du CEO ne sont jamais copiés dans le dépôt.

## À poser à la sœur (messages WhatsApp, seulement ce qui reste bloquant)

À envoyer une question à la fois. Rappeler : « sans nom, sans numéro, sans montant réel ».

1. QO-25 (S7b) : « Le fichier que tu déposes sur la clé USB : c'est la CNAM qui l'impose, ou c'est le logiciel qui le fabrique ? Qui te l'a demandé ? »
2. QO-27 (S7b) : « Tu sais ce que veulent dire les codes fixes dans ce fichier (par exemple "71" et "01") et si le total du début est en dinars, centimes ou millimes ? Sinon, qui peut le dire ? »
3. QO-31 (S7a, S7b) : « Sur la déclaration, le bureau CNAM c'est celui où tu déposes ou celui du patient ? Tu regroupes les dossiers par bureau ? »
4. QO-28 (S7a) : « Il y a un délai maximum après les séances pour déposer une déclaration ? Au-delà, la CNAM refuse ou pénalise ? »
5. QO-36 (S7a) : « Quand la CNAM rejette un dossier ou ne paie qu'une partie, qu'est-ce que tu fais ? Tu refais une facture avec un nouveau numéro ou la même ? »
6. QO-42 (S6b) : « Sur la facture CNAM, il y a seulement la part CNAM (séances x 11,5) ou aussi la part que paie le patient ? »
7. QO-29, partie terrain (S6b) : « Dans une de tes déclarations il manque une facture dans la suite des numéros (le 2 par exemple). Tu sais pourquoi ? (annulée, pas déposée, autre) »
8. QO-38 restante (S6a) : « Pour un patient qui n'est pas à la CNAM, tu lui donnes quoi quand il paie : un reçu, une facture, rien ? Avec la TVA ou sans ? »
9. À confirmer en une fois (réponses du CEO) : « "Confirmée" sur un dossier, c'est bien toi qui valides en interne, pas la CNAM ? Tu travailles seule ? Tu utilises un PC ? »

## À poser au comptable

1. TVA (QO-30) : « Un kiné libéral en Tunisie facture 11,5 DT TTC à la CNAM, avec 7 % de TVA incluse : c'est exact ? Il est assujetti ? C'est facturé à la CNAM, au patient ou aux deux ? » À obtenir AVANT la première vraie facture (gate de mise en production ; le taux est paramétrable, 7 % par défaut).
2. Numérotation (QO-29) : « Les factures doivent-elles être numérotées sans trou ? Que fait-on d'une facture annulée : le numéro reste utilisé ? La numérotation repart de 1 chaque année ? »
3. Hors CNAM (QO-38 restante) : « Pour un patient qui paie tout lui-même, il faut un reçu ou une facture ? Avec ou sans TVA ? »

## Décisions du CEO (v0.3, 2026-11-15) : DÉCIDÉ

| # | Décision | Remplace / retire | Effet |
|---|---|---|---|
| D-1 | `praticien_id` OBLIGATOIRE (NOT NULL) sur séries et rendez-vous (S3) et sur le responsable de PEC (S4) ; rempli automatiquement pour un cabinet à un seul kiné. Suit ADR-020. | « nullable » de v0.2. | S3 critères 8 à 10 ; S4 critère 14. |
| D-2 | Un kiné collaborateur a les droits COMPLETS du KINE (S1c). Rôle restreint REPORTÉ. | Question « rôle d'un collaborateur » : CLOSE. | S1c reste CONDITIONNELLE à QO-14 et QO-37. |
| D-3 | Le journal d'audit affiche le nom du patient, calculé à la lecture, JAMAIS stocké ; accès par permission. | Alternative « identifiant seul » : écartée. | Amendement de S1 (critères 8 à 10), testable après S2. |
| D-4 | Statut réel : S1 livrée ; S2 et S3 « À faire / prête ». | « Implémentée » : retiré. | PRD, stories. |

## Décisions du CEO (v0.4, 2026-11-15) : RÉPONSES DE TERRAIN

Source de toutes les lignes : CEO, à confirmer par la sœur kiné.

| # | Réponse | Effet |
|---|---|---|
| R-1 | QO-35 : « Confirmée » = validation interne par le kiné, pas un accord CNAM. | S4 débloquée ; axes séparés. |
| R-2 | QO-26 : dépôt sur clé USB, fichiers Freed uniquement. | S7b Must ; S5 proposé hors MVP (décision du CEO en attente) ; impressions S7a secondaires ; ADR-019. |
| R-3 | QO-30 : TVA 7 % confirmée ; paramètre cabinet, 7 % par défaut ; validation comptable avant la première vraie facture. | Remplace « jamais de valeur par défaut dans le code » ; impact ADR-017 à signaler à l'architecte. |
| R-4 | QO-38 (partiel) : des patients ne sont pas à la CNAM. | S2, S3, S4, S6a, S7 ajustées ; reste : reçu ou facture hors CNAM. |
| R-5 | QO-17, QO-20, QO-13, QO-15, QO-8 : voir tableaux ci-dessous. | S2, S3, H10, H11. |

## Process CNAM (S4, S7a)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 1 | Déroulé complet d'une PEC aujourd'hui : qui demande l'accord, sur quel document, délai de réponse, nb de séances accordées ? (Q5) | I | ÉCLAIRÉE : cycle observé [O FK 3] ; reste : qui/quand/délai | H2 | S4 |
| 2 | Le médecin contrôleur réduit-il souvent les séances ? Peut-on commencer sans accord, et que se passe-t-il pour les séances avant l'accord ? | B | OUVERTE | H2 | S4 |
| 3 | Statuts exacts d'un dossier ? | I | ÉCLAIRÉE : cycle observé [O] ; l'accord reste un statut distinct (voir QO-35) | H2, H14 | S4 |
| 4 | Le bordereau est-il papier ou électronique ? Quels champs ? | I | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : fichier Freed sur clé USB, pas de papier. Reste : quels documents la CNAM exige réellement (non bloquant) | H2 | S7a, S7b |
| 5 | Un bordereau par patient/cycle ou global par mois ? | B | ÉCLAIRÉE : déclaration regroupant plusieurs factures [O], lots 6 à 12 mois après [D] ; reste : règle de regroupement (QO-43) | H2, H16 | S7a |
| 6 | Quels délais de paiement CNAM aujourd'hui ? Rejets, paiements partiels ? | I | ÉCLAIRÉE en partie ; rejets : voir QO-36 | H1 | S7a |
| 7 | Existe-t-il une télétransmission ou un portail CNAM utilisé ? | I | PARTIELLE : dépôt actuel = clé USB [C] ; plateforme E-CNAM remplacée en juillet 2026 [S], peut-être une solution en ligne (à confirmer ; non bloquant, voir QO-26) | H2, H22 | S7a, S7b |

## Tarifs et argent (S6a, S6b)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 8 | Tarif réel par séance (conventionné / non conventionné), part CNAM, reste à charge exact en 2026 ? | I (était B) | PARTIELLE, RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : 11,5 DT par séance TTC (TVA 7 % incluse). Reste : conventionné vs non conventionné, tarif d'un patient hors CNAM | H3 | S4, S6a, S6b |
| 9 | Comment le patient paie (espèces, chèque, virement), à chaque séance ou à la fin ? (Q7) | B | OUVERTE | H12 | S6a |
| 10 | Quel document remet-elle au patient (reçu, facture, rien) ? | I | PARTIELLE : une facture existe sur la PEC [O] ; reste : le document patient et le hors-CNAM (QO-38) | H7 | S6a, S6b |
| 11 | Combien de patients sans CNAM ? | C | PARTIELLE : il en existe [C, QO-38] ; proportion inconnue | H3 | S6a |

## Utilisation quotidienne (S2, S3, S5)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 12 | Quelle appli utilise-t-elle (Kine PRO ? [H]) ? Ce qu'elle aime, déteste, prix, ce qui la ferait changer ? Peut-elle exporter ses patients ? | B | OUVERTE | H1, H9 | toutes |
| 13 | Longueur typique d'une série, rythme, durée d'un créneau ? (Q3) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : la durée d'un créneau varie selon le patient ou l'acte. S3 gère une durée par série ou par séance, avec durée par défaut paramétrable au cabinet. À faire vérifier par l'architecte (plan-S3). Reste : longueur typique des séries (10 observé [O]) | H5, H23 | S3 |
| 14 | Plusieurs praticiens ou salles ? Soins à domicile ? Un kiné associé doit-il voir les patients des autres ? | I | ÉCLAIRÉE en partie ; PARTIELLEMENT DÉCIDÉE (D-1, D-2). La sœur « travaille seule » [C, QO-17] : S1c improbable ; sens à confirmer (seule = sans secrétaire ET sans associé ?) | H5, H5b | S1c, S3 |
| 15 | Quels champs de la fiche patient sont indispensables ? | I | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : identité et contact, CIN ou passeport (chiffré), médecin prescripteur ou pathologie. L'assurance CNAM n'est PAS indispensable (facultative ; la valeur qui fait foi est sur la PEC). Voir S2 critères 11 à 14 | H4, H13 | S2 |
| 16 | Contenu d'un bilan et d'un compte-rendu ? EVA suffit-elle ? | I | ÉCLAIRÉE en partie ; S5 proposé hors MVP | H6 | S5 |
| 17 | A-t-elle une secrétaire ? Que doit-elle voir ou pouvoir faire ? (Q1) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : elle travaille seule ; rôle secrétaire jugé utile mais non prioritaire (déjà dans S1 ; matrice H11 provisoire) | H11 | S1, S6a |
| 18 | Scanner l'ordonnance dès le MVP ? | I | OUVERTE | H4 | hors MVP |

## Sécurité, environnement et marché
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 19 | Où sont stockées les données patients ? Qu'est-ce qui la rassurerait ? (Q9) | I | OUVERTE | H8 | S1, S2 |
| 20 | Connexion internet fiable ? Quel appareil ? | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : ordinateur, connexion fiable. PC d'abord ; pas de mode hors-ligne dans le MVP | H10 | toutes |
| 21 | Langue souhaitée (FR, AR) pour elle et pour les documents ? (Q10) | I | OUVERTE | - | i18n |
| 22 | Prix mensuel acceptable ? Indispensable pour s'abonner ? Rappels SMS prioritaires ? | I | OUVERTE | H9 | hors MVP |
| 23 | Si une seule fonction magique ? | I | OUVERTE | H1 | priorisation |
| 24 | Peut-elle nous mettre en contact avec 2 ou 3 autres kinés ? | I | OUVERTE | - | risque mono-source |

## Questions issues du flux Kine PRO et des fichiers de déclaration (v0.2)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 25 | ACCEPTATION CNAM du fichier : accepté tel quel par la CNAM ou propre à l'éditeur ? Qui l'a demandé ? (C5) | B (S7b est Must) | OUVERTE, à poser à la sœur | H21 | S7b |
| 26 | PORTAIL DE DÉPÔT : où et comment dépose-t-elle ? Que signifie « Déposée » ? (C5) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : clé USB contenant les fichiers Freed, rien d'autre (pas de papier). Une solution en ligne (E-CNAM, nouvelle version juillet 2026) existe peut-être : à confirmer, non bloquant. Conséquences : S7b Must ; impressions S7a secondaires ; S5 proposé hors MVP (décision du CEO en attente) ; format derrière une interface (ADR-019). Reste : fréquence de dépôt, sens exact de « Déposée » (hypothèse : fichier remis) | H2, H16, H22 | S7a, S7b |
| 27 | Sens du code constant « 71 » et du champ « 01 » ; doublon de HT ; unité du total d'en-tête (centimes ou millimes) ? | B | OUVERTE, à poser à la sœur | H21 | S7b |
| 28 | DÉLAI LÉGAL de dépôt d'une déclaration après les séances ? Pénalité ou refus au-delà ? | I | OUVERTE, à poser à la sœur | H16 | S7a |
| 29 | TROU DE NUMÉROTATION (facture 002 absente) ; numérotation sans trou obligatoire ? Que faire d'une facture annulée ? | B | OUVERTE, à poser à la sœur (cause) et au comptable (règle) | H17 | S6b |
| 30 | TVA : assujettie ? Taux 7 % inclus dans 11,5 DT ? Facturée à qui ? (C7) | B (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné ; source publique non précisée, recoupée par le calcul sur 3 fichiers Freed et des captures) : TVA 7 % confirmée. Devient un PARAMÈTRE du cabinet, 7 % par défaut ; REMPLACE « jamais de valeur par défaut dans le code ». Validation par un comptable avant la mise en production (avant la première vraie facture). Impact ADR-017 à signaler à l'architecte (ADR non modifiée) | H15 | S6b, S6a (reçu) |
| 31 | BUREAU : celui de l'en-tête est-il constant (bureau de dépôt) et celui des lignes le bureau de l'assuré ? Regroupement par bureau ? (C9) | B | OUVERTE, à poser à la sœur | H18 | S7a, S7b |
| 32 | N° d'ASSURÉ : un n° par patient ou par PEC ? Composition : 12 chiffres dans le fichier contre racine + clé ? (C8) | I pour S4, B pour S7b | OUVERTE | H13 | S2, S4, S7b |
| 33 | Qualité : patient (assuré / ayant droit) contre PEC (assuré / conjoint) : listes complètes ? | I | OUVERTE | H13 | S2, S4 |
| 34 | PRESTATION contre PEC : cardinalité ; sens de « Type = Offre » ; quand une prestation passe à « Terminée » ? | I | OUVERTE | H19 | S4, S6b |
| 35 | Sens de « Confirmée » sur la PEC : accord CNAM reçu, ou facture validée ? Statut d'accord à part ? Qui déclenche DEPOSEE et REMBOURSEE ? | B (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné ; déduit de l'historique d'un dossier, confirmé par le CEO) : « Confirmée » = validation interne par le kiné, PAS un accord CNAM. S4 débloquée. Deux axes séparés : suivi interne (Brouillon/Confirmée) ; cycle CNAM (Déposée/Remboursée) ; l'accord reste un statut distinct. Reste en hypothèse : déposer une déclaration passe ses PEC à Déposée (S7a-4) | H14 | S4, S7a |
| 36 | REJET : que se passe-t-il quand un dossier ou une déclaration est rejeté ? Paiement partiel ? (C6) | I | OUVERTE, à poser à la sœur | H2 | S7a |
| 37 | PRESTATAIRE : un identifiant par praticien ? Une déclaration par praticien ? | B si multi-praticiens | OUVERTE ; peu probable (la sœur travaille seule [C]) | H20 | S1c, S7a |
| 38 | HORS CNAM : patient payant comptant : reçu, facture, ou rien ? (C3) | B | PARTIELLE, RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : des patients non inscrits à la CNAM existent. Conséquences : S2 affiliation et qualité facultatifs ; S3 série sans PEC ; S4 patients avec PEC seulement ; S6a pour tous (paiement intégral sans part CNAM) ; S7 ne reprend que les factures liées à une PEC. RESTE OUVERT : reçu ou facture pour un patient hors CNAM, avec ou sans TVA | H7 | S6a (critère 8) |
| 39 | « Import Qr code » : que contient le QR ? Est-il utilisé ? | C | OUVERTE | - | hors MVP |
| 40 | FICHIER DE RÉFÉRENCE : fichier dont toutes les valeurs sont bidon, ou liste exacte des champs ? | B | OUVERTE ; action possible du CEO : version anonymisée de l'un de ses fichiers (rien de réel dans le dépôt) | H21 | S7b |
| 41 | Consentement : recueille-t-elle une autorisation écrite, où ? (C11) | I | OUVERTE | H8 | S2 |
| 42 | CONTENU DE LA FACTURE : part CNAM seule ou total (part CNAM + part patient) ? | B | OUVERTE, à poser à la sœur | H3, H15 | S6b |
| 43 | REGROUPEMENT : qui décide du lot (par mois, par nombre de factures, par date) ? Quelle partie du flux lui prend le plus de temps ? (C12) | B pour les règles automatiques de S7a | OUVERTE (non bloquante pour le palier minimal manuel) | H16 | S7a |

## Questions bloquantes par story (synthèse v0.4)
- S2 : aucune (QO-15 répondue). QO-41 non bloquante.
- S3 : aucune côté sœur. À FAIRE vérifier par l'architecte : durée variable dans plan-S3 (QO-13).
- S4 : AUCUNE (QO-35 répondue). Non bloquantes : QO-32, QO-33, QO-34.
- S6a : aucune bloquante ; QO-38 (reçu ou facture hors CNAM) peut changer la mention du reçu (critère 8).
- S6b : QO-29, QO-42 (QO-30 répondue ; QO-34 et QO-8 restantes moins critiques). Gate de mise en production : validation comptable de la TVA avant la première vraie facture.
- S7a : QO-31, QO-43, QO-28, QO-36, QO-37 si multi-praticiens (palier minimal manuel débloquable). QO-26 et QO-35 levées.
- S7b (Must) : QO-25, QO-40, QO-27, QO-31, QO-32. QO-26 levée.
- S1c : QO-14, QO-37 (condition de déclenchement seulement).
- S1 amendement : aucune bloquante ; testable après S2.

## Questions non destinées à la sœur (à traiter ailleurs)
- Avis juridique tunisien : hébergement des données de santé, autorisation INPDP, transfert hors Tunisie (art. 52), responsabilité kiné / éditeur, durée de conservation, secret médical (y compris le nom du patient dans le journal d'audit). Responsable : CEO, puis architecte. [RG, H8]
- Fiscalité : voir « À poser au comptable » ci-dessus. [H7, H15, H17, QO-29, QO-30, QO-38]
- Spécification du fichier et acceptation : CNAM (contact direct), syndicat des kinés, éditeur de Kine PRO si identifié [FK 7, pistes non faites].
- Impact ADR-017 de la TVA par défaut et vérification de plan-S3 pour la durée variable : architecte.
