# Questions ouvertes à valider avec la sœur kiné et le comptable

Mise à jour v0.5 (2026-11-20) : report des réponses du CEO obtenues auprès du comptable (QO-29, QO-30, QO-38, marquées « RÉPONDUE le 2026-11-20, source : CEO, à faire confirmer par écrit par le comptable avant la première vraie facture ») et des enseignements des dernières captures de Kine PRO (`docs/recherche/observations-kinepro-complement.md`). Mise à jour v0.4 (2026-11-15) : réponses de terrain du CEO (« RÉPONDUE le 2026-11-15, source : CEO, à confirmer par la sœur kiné »). Rien n'est confirmé directement par la sœur ni, à ce jour, par écrit par le comptable. Mise à jour v0.3 : correction du statut (seule S1 est livrée). Mise à jour v0.2 : intégration de `docs/recherche/flux-kinepro.md`.

Priorité : B = bloquant (à lever avant de coder la story citée) ; I = important (avant la sortie) ; C = confort.
Statut : OUVERTE ; ÉCLAIRÉE (une capture ou un fichier a répondu en partie) ; NOUVELLE (v0.2 ou plus) ; DÉCIDÉE (tranchée par le CEO) ; RÉPONDUE (réponse du CEO à confirmer) ; PARTIELLE (réponse partielle du CEO, reste ouvert indiqué).
Légende des sources : [O] observé sur capture Kine PRO, [D] déduit, [H] hypothèse à valider, [C] réponse du CEO.
Les numéros Qn renvoient au guide `docs/recherche/questions-terrain.md`. Consigne : captures et fichiers ANONYMISÉS ; les fichiers Freed du CEO ne sont jamais copiés dans le dépôt ; aucune donnée personnelle ou bancaire du cabinet dans le dépôt.

## DÉCISIONS DU CEO EN ATTENTE (v0.5)

Le PO n'en a tranché AUCUNE. Chaque ligne donne les options et, quand il y en a une, la recommandation du PO (non décisionnelle).

| # | Décision à prendre | Options | Recommandation du PO (non tranchée) | Où c'est détaillé |
|---|---|---|---|---|
| 1 | S5 (compte-rendu et bilan) : hors MVP ou non | (a) hors MVP ; (b) S5 reste et une autre story sort ou fusionne ; (c) limite portée à 9 stories | (a). Argument renforcé en v0.5 : les captures montrent que le bilan de Kine PRO est un modèle par région avec pages de questions typées [O], bien plus que « EVA + notes » (H6) : S5 serait un chantier de conception clinique avec la sœur, pas une petite tranche | PRD (encadré) ; `stories.md` S5 |
| 2 | S4-12 : condition de confirmation d'une PEC | Proposition PO : champs complets et séances prescrites > 0, SANS exiger d'accord. Le plan S4 v0.2 (section 10) y ajoute : n° d'assuré complet (racine ET clé), tarif > 0, et refus d'une PEC REFUSEE | Valider la proposition ; c'est la seule décision qui bloque l'écriture des tests de S4 | `stories.md` S4-12 ; plan S4 section 10 |
| 3 | S2-14 : fiche patient incomplète | (a) indicateur non bloquant « fiche incomplète » (pièce d'identité et prescripteur/pathologie signalés) ; (b) champs obligatoires à l'enregistrement | (a), car l'objectif O3 (patient + série en moins de 2 min) ne supporte pas de blocage à la première visite | `stories.md` S2-14 |
| 4 | Découpage S6a / S6b (nouveau, QO-38 RÉPONDUE : le patient hors CNAM reçoit une FACTURE numérotée avec TVA) | A : le moteur de facture numérotée (séquence sans trou, TVA, avoir) et la facture hors CNAM passent en premier palier de S6b, livré AVANT S6a ; S6a reste « encaissement et suivi des paiements ». B : S6a absorbe la facture hors CNAM, S6b garde la facture PEC et les mémoires de séances. C : S6a livre un justificatif non fiscal provisoire, interdit en production, et S6b suit | A, par ordre de préférence ; B possible mais S6a devient grosse ; C écartée (un patient hors CNAM ne serait pas servi « lundi »). Détail et critères dans `stories.md` section « Proposition de découpage S6a / S6b » | `stories.md` ; PRD section 4 |
| 5 | Périmètre du catalogue d'actes du cabinet (code, nom, durée par défaut, prix, remboursable CNAM ou non) | (a) pas de catalogue dans le MVP : durée par défaut (S3-11), tarif par défaut et montant saisi (S6a-10) suffisent ; (b) catalogue minimal utilisé par S3 (durée) et S6a (prix) | (a) pour le MVP, tant que la sœur n'a pas confirmé plusieurs tarifs (QO-45) ; le modèle de données ne doit pas l'empêcher. Ajoute du périmètre : décision du CEO en attente | `stories.md` section « Catalogue d'actes » |
| 6 | (à signaler) S3-17 : jours fériés sautés dans une série | (a) petit ajout au MVP : liste de jours fériés du cabinet saisie à la main et date sautée à la création d'une série ; (b) hors MVP (la sœur décale à la main) | (a) seulement si QO-47 montre que c'est un irritant ; ajoute un peu de périmètre | `stories.md` S3-17 |

Décisions déjà en attente ailleurs, inchangées : fichier de référence anonymisé pour S7b (QO-40, à produire par le CEO) ; chargement tel quel de la liste de 57 bureaux CNAM non officielle (plan S4 section 10) ; réponse 1 de la section 14 du plan S4 (« non reçue en entier », à redemander au CEO).

## À poser à la sœur (messages WhatsApp)

À envoyer UNE question à la fois. Rappeler à chaque fois : « sans nom, sans numéro, sans montant réel ». Les questions 1 à 6 restent bloquantes ou importantes pour S7a et S7b ; les questions 7 à 14 viennent des captures du 2026-11-15 ; la 15 confirme les réponses du CEO.

1. QO-25 (S7b) : « Le fichier que tu déposes sur la clé USB : c'est la CNAM qui l'impose, ou c'est le logiciel qui le fabrique ? Qui te l'a demandé ? »
2. QO-27 (S7b) : « Dans ce fichier il y a un code fixe, "71" : c'est le code de l'acte de kiné ? Et le total du début, il est en dinars, centimes ou millimes ? »
3. QO-31 (S7a, S7b) : « Sur ta déclaration, l'en-tête porte toujours le bureau où tu déposes, et chaque ligne le bureau du patient, c'est bien ça ? Tu regroupes les dossiers par bureau ? »
4. QO-28 (S7a) : « Il y a un délai maximum après les séances pour déposer une déclaration ? Au-delà, la CNAM refuse ou pénalise ? »
5. QO-36 (S7a) : « Quand la CNAM rejette un dossier ou ne paie qu'une partie, qu'est-ce que tu fais ? Tu refais une facture avec un nouveau numéro ou la même ? »
6. QO-42 partie terrain (S6b) : « Sur la facture CNAM, il y a seulement la part CNAM (séances x 11,5) ou aussi la part que paie le patient ? »
7. QO-44 (S4) : « Quand tu commences les séances avant d'avoir le papier de la PEC, comment tu les rattaches ensuite au dossier ? Il y a une limite de rétroactivité ? »
8. QO-33 (S4) : « Sur le dossier CNAM, la "qualité" du patient peut valoir quoi : assuré lui-même, conjoint(e), enfant, ascendant, autre ? »
9. QO-45 (catalogue d'actes) : « Tu fais aussi des soins hors CNAM (bien-être, massage, pressothérapie...) avec d'autres prix et d'autres durées ? Dans ta liste d'actes, la colonne "Tax" veut dire quoi ? »
10. QO-46 (S4) : « Tu fais aussi des prises en charge pour accident du travail (ATMP) ? Souvent ? »
11. QO-47 (S3) : « Les jours fériés, tu les saisis à la main dans l'agenda ? Qu'est-ce que tu fais d'une séance qui tombe un jour férié : tu la décales ? »
12. QO-48 (S5, hors MVP) : « Tes bilans par région : combien de modèles tu as, lequel tu utilises le plus, les champs obligatoires te gênent-ils ? Tu fais surtout de la rééducation abdominale ou périnéale ? »
13. QO-49 (S6a, S6b) : « Pour un patient hors CNAM, tu lui remets une facture à chaque séance ou une pour toute la série ? Et pour un patient CNAM qui paie sa part de 15 DT, tu lui donnes quoi : un reçu, une facture, rien ? »
14. QO-9 (S6a) : « Les patients te paient comment : espèces, chèque, virement, autre ? À chaque séance ou à la fin ? »
15. À confirmer en une fois (réponses du CEO) : « "Confirmée" sur un dossier, c'est bien toi qui valides en interne, pas la CNAM ? Tu travailles seule ? Tu utilises un PC ? »

Retirées de cette liste en v0.5 car RÉPONDUES : QO-38 (hors CNAM : facture avec TVA) et QO-29 partie terrain (règle sans trou obtenue du comptable ; la cause du trou « 002 » n'est plus bloquante, voir tableau).

## Questions ajoutées par le lot 2 de S6a (2026-11-22, à poser à la sœur ou au comptable)

| # | Question | À qui | État du code |
|---|---|---|---|
| 50 | Quand le patient hors CNAM paie en deux fois (acompte puis solde), faut-il un document pour le premier versement, ou seulement la facture au solde ? (QO-49, suite) | Sœur | Aucun document pour un paiement partiel hors CNAM ; facture émise au solde nul ou sur demande (`PolitiqueDocumentPatient.momentEmission()`) |
| 51 | L'avoir prend-il un numéro dans la MÊME suite que les factures ? (QO-29 point 2) ; le numéro de la facture annulée reste utilisé | Comptable | Même suite (`PorteeNumerotation.suiteAvoir()`), à confirmer par écrit AVANT la première facture réelle ; mode essai actif d'ici là |
| 52 | La secrétaire doit-elle pouvoir lire la caisse d'un jour passé, et annuler un paiement ? (D-50) | Sœur | Lecture : oui (ENCAISSER) ; annulation, avoir, correction : KINE seulement (`ENCAISSEMENT_ANNULER`) |
| 53 | Un trop-perçu (le patient donne plus que le reste à charge) : rendu en espèces, ou acompte sur la séance suivante ? | Sœur | Surpaiement refusé (400 `OUT_OF_RANGE`) ; un trop-perçu se traite par annulation puis nouveau paiement |
| 54 | Séance déjà payée puis rattachée à une PEC (H24) : la sœur préfère-t-elle rembourser le patient ou garder la part CNAM à encaisser ? | Sœur | Signal « part CNAM à régulariser » ; parcours annuler le paiement, avoir, corriger, ré-encaisser (aucune modification silencieuse) |

## Questions ajoutées par le plan S6b (2026-11-22, à poser à la sœur, au comptable ou au CEO)

| # | Question | À qui | État du code |
|---|---|---|---|
| 42b | La facture CNAM porte-t-elle seulement la part CNAM (séances x 11,5 DT) ou le total (part CNAM + part patient) ? | Sœur | Part CNAM seule, derrière `BaseFacturePec` (défaut figé par test) ; basculer sur TOTAL : 1 à 2 jours (D-70) |
| 34 | Moment de génération de la facture PEC (QO-34) | CEO | TRANCHÉE pour le MVP : à la demande depuis une PEC CONFIRMÉE |
| 55 | Facture-t-elle la CNAM avant d'avoir reçu l'accord ? | Sœur | Non : accord ACCORDEE ou REDUITE requis (`ReglesFacturePec.accordSuffisant`) |
| 56 | Une facture par PEC en fin de cycle, ou plusieurs en cours de cycle ? Que fait-elle d'une séance faite après la facture ? | Sœur | Une facture active par PEC ; séance faite après : avoir puis nouvelle facture |
| 57 | Le mémoire de séances inclut-il les séances hors accord ? Fréquence de l'ordonnance ou observée ? Autres mentions ? | Sœur | Hors accord exclues ; fréquence prescrite de la PEC |
| 58 | Qui prépare les dossiers CNAM quand il y a une secrétaire ou plusieurs kinés ? | CEO, sœur | KINE seulement ; une ligne de `Permissions` pour changer ; devient un réglage du cabinet (D-72) |

## À poser au comptable

Seulement ce qui reste après les réponses du 2026-11-20.

1. QO-42, contenu légal de la facture (S6b, BLOQUANTE) : « Quelles mentions sont obligatoires sur la facture d'un kiné (identification fiscale du cabinet, date, taux et montant de TVA, etc.) ? Y a-t-il un modèle imposé ? La facture à la CNAM et celle du patient hors CNAM ont-elles le même contenu ? »
2. QO-29 point 2, confirmation écrite de l'interprétation (S6b) : « On ne supprime jamais une facture émise ; une annulation se fait par une facture d'annulation ou un avoir qui reprend les montants en sens inverse, et le numéro de la facture annulée reste utilisé. Est-ce bien ce que vous avez voulu dire par "numérotées sans trou même quand on supprime une facture" ? L'avoir prend-il un numéro dans la même suite que les factures, ou dans une suite à part ? »
3. Confirmation écrite d'ensemble, AVANT la première vraie facture (gate de mise en production, pas une nouvelle question) : TVA de 7 % incluse dans 11,5 DT TTC et facturée à la CNAM (QO-30) ; numérotation sans trou et remise à 1 chaque année (QO-29) ; facture avec TVA pour un patient qui paie tout lui-même (QO-38).

## Décisions du CEO (v0.3, 2026-11-15) : DÉCIDÉ

| # | Décision | Remplace / retire | Effet |
|---|---|---|---|
| D-1 | `praticien_id` OBLIGATOIRE (NOT NULL) sur séries et rendez-vous (S3) et sur le responsable de PEC (S4) ; rempli automatiquement pour un cabinet à un seul kiné. Suit ADR-020. | « nullable » de v0.2. | S3 critères 8 à 10 ; S4 critère 14. |
| D-2 | Un kiné collaborateur a les droits COMPLETS du KINE (S1c). Rôle restreint REPORTÉ. | Question « rôle d'un collaborateur » : CLOSE. | S1c reste CONDITIONNELLE à QO-14 et QO-37. |
| D-3 | Le journal d'audit affiche le nom du patient, calculé à la lecture, JAMAIS stocké ; accès par permission. | Alternative « identifiant seul » : écartée. | Amendement de S1 (critères 8 à 10), testable après S2. |
| D-4 | Statut réel : S1 livrée ; S2 et S3 « À faire / prête ». | « Implémentée » : retiré. | PRD, stories. |

## Réponses du CEO (v0.4, 2026-11-15) : RÉPONSES DE TERRAIN

Source de toutes les lignes : CEO, à confirmer par la sœur kiné.

| # | Réponse | Effet |
|---|---|---|
| R-1 | QO-35 : « Confirmée » = validation interne par le kiné, pas un accord CNAM. | S4 débloquée ; axes séparés. |
| R-2 | QO-26 : dépôt sur clé USB, fichiers Freed uniquement. | S7b Must ; S5 proposé hors MVP (décision du CEO en attente) ; impressions S7a secondaires ; ADR-019. |
| R-3 | QO-30 : TVA 7 % confirmée ; paramètre cabinet, 7 % par défaut ; validation comptable avant la première vraie facture. | Remplace « jamais de valeur par défaut dans le code » ; impact ADR-017 à signaler à l'architecte. |
| R-4 | QO-38 (partiel) : des patients ne sont pas à la CNAM. | S2, S3, S4, S6a, S7 ajustées ; restait : reçu ou facture hors CNAM (RÉPONDU en v0.5, voir R-9). |
| R-5 | QO-17, QO-20, QO-13, QO-15, QO-8 : voir tableaux ci-dessous. | S2, S3, H10, H11. |

## Réponses du CEO obtenues auprès du comptable (v0.5, 2026-11-20) : RÉPONDUE

Source de toutes les lignes : CEO, auprès du comptable, « à faire confirmer par écrit par le comptable avant la première vraie facture ».

| # | Réponse | Effet |
|---|---|---|
| R-6 | QO-30 : OUI, le tarif de 11,5 DT par séance est TTC et inclut une TVA de 7 %, facturé à la CNAM. Le taux reste un paramètre du cabinet (7 % par défaut, mémorisé par facture). | Complète R-3 (qui est facturé). Aucun changement de code. |
| R-7 | QO-29 (règle) : les factures sont numérotées SANS TROU, y compris quand on « supprime » une facture. RÉPONSE AMBIGUË. Interprétation retenue par le PO : on ne supprime JAMAIS une facture ; une annulation se fait par une écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé. À CONFIRMER PAR LE COMPTABLE. | Conforme à ADR-016 (aucun DELETE, annulation qui garde le numéro). S6b-4 réécrit. Recoupe la section 14 du plan S4 (2026-11-16). |
| R-8 | QO-29 (annuel) : OUI, la numérotation repart à 1 chaque année (séquence annuelle ; confirme la forme observée « n°/année »). | ADR-016 inchangé (clé = année). Format d'affichage à aligner (voir S6b-1). |
| R-9 | QO-38 : pour un patient qui paie tout lui-même (hors CNAM), on remet TOUJOURS une FACTURE avec TVA, pas un simple reçu. | Le document remis à un patient hors CNAM est une facture numérotée sans trou avec TVA : le moteur de facture numérotée (S6b) devient un prérequis de S6a pour ces patients. Découpage à décider (décision 4). Reste ouvert : QO-42 (contenu légal). |

## Process CNAM (S4, S7a)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 1 | Déroulé complet d'une PEC aujourd'hui : qui demande l'accord, sur quel document, délai de réponse, nb de séances accordées ? (Q5) | I | ÉCLAIRÉE : cycle observé [O FK 3] ; reste : qui/quand/délai. v0.5 : les séances commencent parfois AVANT la date d'édition du document de PEC (3 à 4 semaines d'écart sur deux dossiers) [O] ; voir QO-44 | H2, H24 | S4 |
| 2 | Le médecin contrôleur réduit-il souvent les séances ? Peut-on commencer sans accord, et que se passe-t-il pour les séances avant l'accord ? | B | OUVERTE ; en partie éclairée par QO-44 : on commence avant le document [O] | H2, H24 | S4 |
| 3 | Statuts exacts d'un dossier ? | I | ÉCLAIRÉE : cycle observé [O] ; l'accord reste un statut distinct (voir QO-35) | H2, H14 | S4 |
| 4 | Le bordereau est-il papier ou électronique ? Quels champs ? | I | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : fichier Freed sur clé USB, pas de papier. Reste : quels documents la CNAM exige réellement (non bloquant) | H2 | S7a, S7b |
| 5 | Un bordereau par patient/cycle ou global par mois ? | B | ÉCLAIRÉE : déclaration regroupant plusieurs factures [O], lots 6 à 12 mois après [D] ; reste : règle de regroupement (QO-43). v0.5 [D] : le code `DEC/mois/année/n°` a un n° de séquence ANNUELLE, le mois est celui de création | H2, H16 | S7a |
| 6 | Quels délais de paiement CNAM aujourd'hui ? Rejets, paiements partiels ? | I | ÉCLAIRÉE en partie ; rejets : voir QO-36 | H1 | S7a |
| 7 | Existe-t-il une télétransmission ou un portail CNAM utilisé ? | I | PARTIELLE : dépôt actuel = clé USB [C] ; plateforme E-CNAM remplacée en juillet 2026 [S], peut-être une solution en ligne (à confirmer ; non bloquant, voir QO-26) | H2, H22 | S7a, S7b |

## Tarifs et argent (S6a, S6b)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 8 | Tarif réel par séance (conventionné / non conventionné), part CNAM, reste à charge exact en 2026 ? | I (était B) | PARTIELLE, RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : 11,5 DT par séance TTC (TVA 7 % incluse) ; CONFIRMÉE le 2026-11-20 (comptable via CEO) : facturé à la CNAM. Reste : conventionné vs non conventionné, tarif d'un patient hors CNAM (le catalogue d'actes [O] montre plusieurs tarifs : voir QO-45) | H3, H25 | S4, S6a, S6b |
| 9 | Comment le patient paie (espèces, chèque, virement, autre), à chaque séance ou à la fin ? (Q7) | B | OUVERTE ; v0.5 : Kine PRO a un menu « Méthodes de paiements » [O] ; le MVP part d'une liste fixe espèces, chèque, virement (S6a-11) | H12 | S6a |
| 10 | Quel document remet-elle au patient (reçu, facture, rien) ? | I | PARTIELLE ; v0.5 : patient HORS CNAM = FACTURE avec TVA, toujours (QO-38, R-9). Reste : le document pour la part patient d'un patient AVEC PEC, l'unité de facturation (séance, paiement, série) : voir QO-49 | H7 | S6a, S6b |
| 11 | Combien de patients sans CNAM ? | C | PARTIELLE : il en existe [C, QO-38] ; v0.5 [D] : le cabinet vend aussi des actes non CNAM (bien-être) [O catalogue] ; proportion inconnue | H3, H25 | S6a |

## Utilisation quotidienne (S2, S3, S5)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 12 | Quelle appli utilise-t-elle (Kine PRO ? [H]) ? Ce qu'elle aime, déteste, prix, ce qui la ferait changer ? Peut-elle exporter ses patients ? | B | OUVERTE | H1, H9 | toutes |
| 13 | Longueur typique d'une série, rythme, durée d'un créneau ? (Q3) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : la durée d'un créneau varie selon le patient ou l'acte. S3 gère une durée par série ou par séance, avec durée par défaut paramétrable au cabinet. À faire vérifier par l'architecte (plan-S3). v0.5 [O] : le catalogue d'actes porte une durée par acte (acte « Kinésithérapie » : 30 min) ; voir décision 5. Reste : longueur typique des séries (10 observé [O]) | H5, H23, H25 | S3 |
| 14 | Plusieurs praticiens ou salles ? Soins à domicile ? Un kiné associé doit-il voir les patients des autres ? | I | ÉCLAIRÉE en partie ; PARTIELLEMENT DÉCIDÉE (D-1, D-2). La sœur « travaille seule » [C, QO-17, confirmé par le CEO le 2026-11-22] MAIS le produit est un SaaS pour des organisations différentes : kiné seul, kiné avec une ou plusieurs secrétaires, plusieurs kinés ensemble. Les rôles, les permissions et le multi-praticien sont donc des exigences produit réelles (S1c n'est plus « improbable »), pas seulement un besoin de la sœur ; la sœur ne peut pas trancher seule les règles de permission (D-31, D-50, QO-52). Salles et équipements : ressources de l'agenda chez Kine PRO [O], hors MVP | H5, H5b | S1c, S3 |
| 15 | Quels champs de la fiche patient sont indispensables ? | I | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : identité et contact, CIN ou passeport (chiffré), médecin prescripteur ou pathologie. L'assurance CNAM n'est PAS indispensable (facultative ; la valeur qui fait foi est sur la PEC). Voir S2 critères 11 à 14 | H4, H13 | S2 |
| 16 | Contenu d'un bilan et d'un compte-rendu ? EVA suffit-elle ? | I | ÉCLAIRÉE ; S5 proposé hors MVP. v0.5 [O] : le bilan de Kine PRO est un modèle par région (pages de questions typées, deux notes dont une privée) ; voir QO-48 | H6 | S5 |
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

## Questions issues du flux Kine PRO et des fichiers de déclaration (v0.2 et suivantes)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 25 | ACCEPTATION CNAM du fichier : accepté tel quel par la CNAM ou propre à l'éditeur ? Qui l'a demandé ? (C5) | B (S7b est Must) | OUVERTE, à poser à la sœur | H21 | S7b |
| 26 | PORTAIL DE DÉPÔT : où et comment dépose-t-elle ? Que signifie « Déposée » ? (C5) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : clé USB contenant les fichiers Freed, rien d'autre (pas de papier). Une solution en ligne (E-CNAM, nouvelle version juillet 2026) existe peut-être : à confirmer, non bloquant. Conséquences : S7b Must ; impressions S7a secondaires ; S5 proposé hors MVP (décision du CEO en attente) ; format derrière une interface (ADR-019). Reste : fréquence de dépôt, sens exact de « Déposée » (hypothèse : fichier remis) | H2, H16, H22 | S7a, S7b |
| 27 | Sens du code constant « 71 » et du champ « 01 » ; doublon de HT ; unité du total d'en-tête (centimes ou millimes) ? | B | ÉCLAIRÉE en partie (v0.5) : le code « 71 » est PROBABLEMENT le code de l'acte de kinésithérapie du catalogue d'actes [D, recoupe l'acte « Kinésithérapie » de code 71 observé dans le catalogue, à confirmer]. Restent ouverts : champ « 01 », doublon de HT, unité du total | H21, H25 | S7b |
| 28 | DÉLAI LÉGAL de dépôt d'une déclaration après les séances ? Pénalité ou refus au-delà ? | I | OUVERTE, à poser à la sœur | H16 | S7a |
| 29 | TROU DE NUMÉROTATION (facture 002 absente) ; numérotation sans trou obligatoire ? Que faire d'une facture annulée ? Remise à 1 chaque année ? | B | RÉPONDUE le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : (1) numérotation SANS TROU, y compris quand on « supprime » une facture [réponse AMBIGUË] ; interprétation retenue : on ne supprime jamais une facture, l'annulation se fait par écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé, À CONFIRMER PAR LE COMPTABLE ; (2) OUI, la numérotation repart à 1 chaque année (séquence annuelle, forme observée « n°/année »). Reste (non bloquant) : l'avoir a-t-il sa propre suite ? Cause du trou « 002 » : [H] possible facture non déclarée ou facture d'un patient hors CNAM (une seule suite pour toutes les factures du cabinet, alors que la déclaration ne reprend que celles liées à une PEC) | H17 | S6b, S7a |
| 30 | TVA : assujettie ? Taux 7 % inclus dans 11,5 DT ? Facturée à qui ? (C7) | B | RÉPONDUE le 2026-11-15 (CEO, à confirmer par la sœur) puis le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : OUI, 11,5 DT par séance TTC, TVA de 7 % incluse, facturé à la CNAM. Le taux reste un PARAMÈTRE du cabinet (7 % par défaut, mémorisé par facture) ; REMPLACE « jamais de valeur par défaut dans le code ». Impact ADR-017 déjà amendé (v0.3). Reste en gate de mise en production : confirmation écrite du comptable | H15 | S6b, S6a |
| 31 | BUREAU : celui de l'en-tête est-il constant (bureau de dépôt) et celui des lignes le bureau de l'assuré ? Regroupement par bureau ? (C9) | I (était B ; déduit, à confirmer) | ÉCLAIRÉE (v0.5) : le bureau d'en-tête de la déclaration est celui de DÉPÔT du cabinet [D, recoupement avec `ref-bureaux-cnam.md`], le bureau de ligne celui de l'assuré. Reste à confirmer par la sœur ; S7a et S7b peuvent s'appuyer sur H18 en attendant. Reste ouverte : règle de regroupement par bureau | H18 | S7a, S7b |
| 32 | N° d'ASSURÉ : un n° par patient ou par PEC ? Composition : 12 chiffres dans le fichier contre racine + clé ? (C8) | I pour S4, B pour S7b | ÉCLAIRÉE (v0.5) : n° d'assuré = 12 chiffres = « 00 » + racine (8 chiffres) + clé (2 chiffres, zéro à gauche) [O/D] ; reste : un n° par patient ou par PEC | H13 | S2, S4, S7b |
| 33 | Qualité : patient (assuré / ayant droit) contre PEC (assuré / conjoint) : listes complètes ? | I | ÉCLAIRÉE (v0.5) : sur la PEC la qualité prend au moins « Assuré lui-même » et « Conjoint(e) » [O] ; le MVP retient ASSURE, CONJOINT, AUTRE (S4-20) ; liste complète à obtenir (enfant, ascendant ?) | H13 | S2, S4 |
| 34 | PRESTATION contre PEC : cardinalité ; sens de « Type = Offre » ; quand une prestation passe à « Terminée » ? | I | OUVERTE | H19 | S4, S6b |
| 35 | Sens de « Confirmée » sur la PEC : accord CNAM reçu, ou facture validée ? Statut d'accord à part ? Qui déclenche DEPOSEE et REMBOURSEE ? | B (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné ; déduit de l'historique d'un dossier, confirmé par le CEO) : « Confirmée » = validation interne par le kiné, PAS un accord CNAM. S4 débloquée. Deux axes séparés : suivi interne (Brouillon/Confirmée) ; cycle CNAM (Déposée/Remboursée) ; l'accord reste un statut distinct. Reste en hypothèse : déposer une déclaration passe ses PEC à Déposée (S7a-4) | H14 | S4, S7a |
| 36 | REJET : que se passe-t-il quand un dossier ou une déclaration est rejeté ? Paiement partiel ? (C6) | I | OUVERTE, à poser à la sœur | H2 | S7a |
| 37 | PRESTATAIRE : un identifiant par praticien ? Une déclaration par praticien ? | B si multi-praticiens | OUVERTE ; peu probable (la sœur travaille seule [C]) | H20 | S1c, S7a |
| 38 | HORS CNAM : patient payant comptant : reçu, facture, ou rien ? (C3) | B | RÉPONDUE le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : on remet TOUJOURS une FACTURE avec TVA, pas un simple reçu. (Le 2026-11-15 : des patients non inscrits à la CNAM existent ; S2 affiliation et qualité facultatifs, S3 série sans PEC, S4 patients avec PEC seulement, S7 ne reprend que les factures liées à une PEC.) Conséquence : le document remis à un patient hors CNAM est une facture numérotée sans trou avec TVA ; le moteur de facture numérotée (S6b) devient prérequis de S6a pour ces patients ; découpage à décider (décision 4). Reste ouvert : QO-42 (contenu légal) | H7 | S6a, S6b |
| 39 | « Import Qr code » : que contient le QR ? Est-il utilisé ? | C | OUVERTE | - | hors MVP |
| 40 | FICHIER DE RÉFÉRENCE : fichier dont toutes les valeurs sont bidon, ou liste exacte des champs ? | B | OUVERTE ; action possible du CEO : version anonymisée de l'un de ses fichiers (rien de réel dans le dépôt) | H21 | S7b |
| 41 | Consentement : recueille-t-elle une autorisation écrite, où ? (C11) | I | OUVERTE | H8 | S2 |
| 42 | CONTENU DE LA FACTURE : (a) mentions légales obligatoires ; (b) part CNAM seule ou total (part CNAM + part patient) ? | B | OUVERTE : (a) à poser au comptable, (b) à poser à la sœur. Seule question qui bloque encore S6b (QO-29, QO-30 et QO-38 répondues) | H3, H15 | S6b |
| 43 | REGROUPEMENT : qui décide du lot (par mois, par nombre de factures, par date) ? Quelle partie du flux lui prend le plus de temps ? (C12) | B pour les règles automatiques de S7a | OUVERTE (non bloquante pour le palier minimal manuel) | H16 | S7a |
| 44 | RÉTROACTIVITÉ : les séances commencent avant la date d'édition de la PEC ; comment sont-elles rattachées après coup ? Y a-t-il une limite de rétroactivité ? | I (non bloquante : S4 accepte le rattachement sans limite) | NOUVELLE v0.5 : [O] première séance 3 à 4 semaines avant l'édition du document sur deux dossiers ; [D] le kiné soigne avant l'édition ; [H] limite à obtenir | H24 | S4, S6a |
| 45 | CATALOGUE D'ACTES : le cabinet vend-il des actes non CNAM avec d'autres prix et durées ? Sens de la colonne « Tax » (6,000 pour tous : pourcentage, montant fixe, timbre ?) ? Plusieurs tarifs par acte ? | I (décide du périmètre, décision 5) | NOUVELLE v0.5 : [O] catalogue (code, nom, description, prix hors taxe, taxe, remboursable CNAM, montant PEC CNAM, durée) ; [D] code 71 = kinésithérapie, 30 min ; [H] « Tax » | H25 | S3, S6a, S7b |
| 46 | ATMP : un autre type de PEC existe-t-il (accidents du travail et maladies professionnelles) : fréquence, flux, payeur ? | I (non bloquante : le MVP ne traite qu'un type de PEC) | NOUVELLE v0.5 : [O] onglet « Actes prise en charge ATMP » dans la fiche cabinet ; [H] | H26 | S4 |
| 47 | JOURS FÉRIÉS : saisis à la main ? Une séance qui tombe un jour férié est-elle décalée ? | I | NOUVELLE v0.5 : [O] menu Ressources > Jours fériés | H27 | S3 |
| 48 | BILAN PAR RÉGION : nombre de modèles, modèle le plus utilisé, champs obligatoires gênants, spécialité (rééducation abdominale ou périnéale ?) | C (S5 proposé hors MVP) | NOUVELLE v0.5 : [O] bilan « Abdomen » de 4 pages et environ 30 questions ; [D] spécialité probable ; le contenu clinique est à CONCEVOIR avec la sœur, pas à copier | H6 | S5 |
| 49 | DOCUMENT PATIENT : unité de facturation d'un patient hors CNAM (par séance, par paiement, par série) ; document remis pour la part patient d'un patient AVEC PEC (reçu, facture, rien) | I (influence le modèle de S6a/S6b) | NOUVELLE v0.5 (conséquence de la réponse QO-38) | H7 | S6a, S6b |

## Questions bloquantes par story (synthèse v0.5)
- S2 : aucune (QO-15 répondue). QO-41 non bloquante.
- S3 : aucune côté sœur. À FAIRE vérifier par l'architecte : durée variable dans plan-S3 (QO-13). QO-47 non bloquante (S3-17 en attente de décision).
- S4 : AUCUNE (QO-35 répondue). Non bloquantes : QO-32, QO-33, QO-34, QO-44, QO-46.
- S6a : aucune bloquante pour la partie encaissement. Si la facture hors CNAM est livrée avec S6a (options B) ou avant (option A), S6a hérite de QO-42 pour le CONTENU de cette facture ; QO-49 non bloquante.
- S6b : QO-42 SEULEMENT (QO-29, QO-30, QO-38 répondues ; QO-34, QO-8, QO-49 moins critiques). Gate de mise en production : confirmation écrite du comptable avant la première vraie facture.
- S7a : QO-43, QO-28, QO-36, QO-37 si multi-praticiens (palier minimal manuel débloquable). QO-31 éclairée (déduite), QO-26 et QO-35 levées.
- S7b (Must) : QO-25, QO-40, QO-27 (en partie éclairée), QO-32 (en partie éclairée). QO-31 déduite (H18), QO-26 levée.
- S1c : QO-14, QO-37 (condition de déclenchement seulement).
- S1 amendement : aucune bloquante ; testable après S2.

## Questions non destinées à la sœur (à traiter ailleurs)
- Avis juridique tunisien : hébergement des données de santé, autorisation INPDP, transfert hors Tunisie (art. 52), responsabilité kiné / éditeur, durée de conservation, secret médical (y compris le nom du patient dans le journal d'audit). Responsable : CEO, puis architecte. [RG, H8]
- Fiscalité : voir « À poser au comptable » ci-dessus. [H7, H15, H17, QO-29, QO-30, QO-38, QO-42]
- Spécification du fichier et acceptation : CNAM (contact direct), syndicat des kinés, éditeur de Kine PRO si identifié [FK 7, pistes non faites].
- Architecte : format d'affichage du numéro de facture (n°/année observé contre année/n° du plan), type de numérotation pour un avoir (ADR-016 prévoit FACTURE, RECU, DECLARATION), séquence commune aux factures PEC et hors CNAM, vérification de plan-S3 pour la durée variable ; impacts complets dans `stories.md` section « Impacts v0.5 ».
