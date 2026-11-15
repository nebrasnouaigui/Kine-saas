# Questions ouvertes à valider avec la sœur kiné

Mise à jour v0.3 (2026-11-15) : correction du statut (seule S1 est livrée ; S2 et S3 ne sont pas codées) et report des décisions du CEO (section « Décisions du CEO » ci-dessous). Les questions bloquantes pour la sœur sont INCHANGÉES. Mise à jour v0.2 : intégration de `docs/recherche/flux-kinepro.md` (captures Kine PRO [O], analyse de 3 fichiers de déclaration [D]). Rien n'est confirmé par la sœur.

Priorité : B = bloquant (à lever avant de coder la story citée) ; I = important (avant la sortie) ; C = confort.
Statut : OUVERTE ; ÉCLAIRÉE (une capture ou un fichier a répondu en partie, à confirmer, la priorité restante est indiquée) ; NOUVELLE (v0.2) ; DÉCIDÉE (tranchée par le CEO, hors réponse de la sœur).
Les numéros Qn renvoient au guide `docs/recherche/questions-terrain.md` (A = générales, B = Kine PRO, C = flux Prestation/PEC/Déclaration/fichier). Consigne : captures et fichiers ANONYMISÉS (noms, n° d'assuré, codes PEC, n° de factures, identifiant prestataire remplacés par des valeurs bidon).

## Décisions du CEO (v0.3, 2026-11-15) : DÉCIDÉ

| # | Décision | Remplace / retire | Effet |
|---|---|---|---|
| D-1 | `praticien_id` OBLIGATOIRE (NOT NULL) sur séries et rendez-vous (S3) et sur le responsable de PEC (S4) ; rempli automatiquement pour un cabinet à un seul kiné ; sélecteur masqué s'il n'y a qu'un praticien. Suit ADR-020 (un NULL contournerait la protection contre la double réservation). | « nullable, défaut = kiné unique » de v0.2 (PRD H5b, stories S3). Ancienne question « décider l'ajout de `praticien_id` » : CLOSE. | S3 critères 8 à 10 ; S4 critère 14 ; posé dès la première migration de S3 (S3 non codée : rien à migrer). |
| D-2 | Un kiné collaborateur a les droits COMPLETS du KINE (S1c). Le rôle restreint est REPORTÉ (à créer seulement si la sœur le demande). | Question « rôle d'un collaborateur : complet ou restreint ? » : CLOSE (ne plus la poser à la sœur sauf demande de sa part). | S1c reste CONDITIONNELLE à QO-14 et QO-37 : la décision porte sur les droits, pas sur le déclenchement. |
| D-3 | Le journal d'audit affiche le nom du patient, champ calculé à la lecture, JAMAIS stocké ; accès réservé par permission (`AUDIT_LIRE`, KINE). | Alternative « afficher seulement l'identifiant » : écartée. | Amendement de S1 (critères 8 à 10) ; impact sur le contrat et l'écran du journal livrés, testable après S2. |
| D-4 | Statut réel : S1 livrée ; S2 et S3 « À faire / prête ». | « Implémentée » pour S2 et S3 : retiré. | PRD, stories, index mis à jour. |

## Process CNAM (S4, S7a)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 1 | Déroulé complet d'une PEC aujourd'hui : qui demande l'accord, sur quel document, délai de réponse, nb de séances accordées ? (Q5) | I (était B) | ÉCLAIRÉE : cycle Brouillon -> Confirmée -> Déposée -> Remboursée observé [O FK 3] ; reste : qui/quand/délai | H2 | S4 |
| 2 | Le médecin contrôleur réduit-il souvent les séances ? Peut-on commencer sans accord, et que se passe-t-il pour les séances avant l'accord ? | B | OUVERTE | H2 | S4 |
| 3 | Statuts exacts d'un dossier ? | I (était B) | ÉCLAIRÉE : statuts de cycle observés [O] ; ne dit pas si un statut d'accord (en attente / accordé / réduit / refusé) existe : voir QO-35 | H2, H14 | S4 |
| 4 | Le bordereau est-il papier ou électronique ? Quels champs ? | I (était B) | ÉCLAIRÉE : Kine PRO produit déclaration, factures et mémoires de séances imprimables, plus un fichier [O FK 5] ; reste : quels documents la CNAM exige réellement | H2 | S7a |
| 5 | Un bordereau par patient/cycle ou global par mois ? | B | ÉCLAIRÉE : déclaration regroupant plusieurs factures (4 sur l'exemple [O]), lots 6 à 12 mois après les séances [D] ; reste : règle de regroupement (voir QO-43) | H2, H16 | S7a |
| 6 | Quels délais de paiement CNAM aujourd'hui ? Rejets, paiements partiels ? | I | ÉCLAIRÉE en partie : ~140 PEC presque toutes « Déposée » [O FK 3] ; rejets non observés (voir QO-36) | H1 | S7a |
| 7 | Existe-t-il une télétransmission ou un portail CNAM utilisé ? | I | ÉCLAIRÉE en partie : plateforme E-CNAM remplacée en juillet 2026 [S] ; usage réel inconnu (voir QO-26) | H2 | S7a, S7b |

## Tarifs et argent (S6a, S6b)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 8 | Tarif réel par séance (conventionné / non conventionné), part CNAM, reste à charge exact en 2026 ? | B | ÉCLAIRÉE en partie : 11,5 DT TTC observé sur une PEC [O FK 3] contre 11 DT en v0.1 ; reste : part patient, non conventionné | H3 | S4, S6a, S6b |
| 9 | Comment le patient paie (espèces, chèque, virement), à chaque séance ou à la fin ? (Q7) | B | OUVERTE | H12 | S6a |
| 10 | Quel document remet-elle au patient (reçu, facture, rien) ? Mention, cachet, régime fiscal ? | I | ÉCLAIRÉE en partie : une facture existe sur la PEC [O] ; reste : le document patient et le hors-CNAM (voir QO-38) | H7 | S6a, S6b |
| 11 | Combien de patients sans CNAM ? | C | OUVERTE | H3 | S6a |

## Utilisation quotidienne (S2, S3, S5)
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 12 | Quelle appli utilise-t-elle (Kine PRO ? [H, non confirmé]) ? Ce qu'elle aime, déteste, prix, ce qui la ferait changer ? Peut-elle exporter ses patients ? (Q2, B1 à B3, B11) | B | OUVERTE, reformulée par la section B du guide | H1, H9 | toutes |
| 13 | Longueur typique d'une série, rythme, durée d'un créneau ? (Q3) | B | ÉCLAIRÉE en partie : fréquence « 3 par semaine, jours cochés » et exemple de 10 séances sur la PEC [O FK 3] | H5 | S3 |
| 14 | Plusieurs praticiens ou salles ? Soins à domicile ? Un kiné associé doit-il voir les patients des autres (secret entre associés) ? | I | ÉCLAIRÉE en partie : champ « responsable » et menus RH [O FK 2] ; reste : son cabinet. PARTIELLEMENT DÉCIDÉE : `praticien_id` obligatoire (D-1) et droits complets d'un collaborateur (D-2) ; S1c reste conditionnelle à cette réponse | H5, H5b | S1c, S3 |
| 15 | Quels champs de la fiche patient sont indispensables ? | I (était B) | ÉCLAIRÉE : champs Kine PRO connus [O FK 1] (CIN/passeport, qualité, adresse, profession) ; le n° d'affiliation est sur la PEC, voir QO-32 | H4, H13 | S2 |
| 16 | Contenu d'un bilan et d'un compte-rendu ? EVA suffit-elle ? | I | ÉCLAIRÉE en partie : « Créer un nouveau bilan » existe [O FK 2], contenu inconnu | H6 | S5 |
| 17 | A-t-elle une secrétaire ? Que doit-elle voir ou pouvoir faire ? (Q1) | B | OUVERTE | H11 | S1, S5, S6a, S6b |
| 18 | Scanner l'ordonnance dès le MVP ? | I | OUVERTE | H4 | hors MVP |

## Sécurité, environnement et marché
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 19 | Où sont stockées les données patients ? Qu'est-ce qui la rassurerait ? (Q9) | I | OUVERTE | H8 | S1, S2 |
| 20 | Connexion internet fiable ? Quel appareil ? | B | OUVERTE | H10 | toutes |
| 21 | Langue souhaitée (FR, AR) pour elle et pour les documents ? (Q10) | I | OUVERTE | - | i18n |
| 22 | Prix mensuel acceptable ? Indispensable pour s'abonner ? Rappels SMS prioritaires ? | I | OUVERTE | H9 | hors MVP |
| 23 | Si une seule fonction magique ? | I | OUVERTE | H1 | priorisation |
| 24 | Peut-elle nous mettre en contact avec 2 ou 3 autres kinés ? | I | OUVERTE | - | risque mono-source |

## NOUVELLES questions (v0.2) issues du flux Kine PRO et des fichiers de déclaration
| # | Question | Prio | Statut | Hyp. | Stories |
|---|---|---|---|---|---|
| 25 | ACCEPTATION CNAM du fichier : le format (largeur fixe, 1 en-tête + 1 ligne par facture) est-il accepté tel quel par la CNAM ou propre à l'éditeur ? Qui l'a demandé, d'où vient le nom ? (C5) Aucune spécification publique [S absence] | B | NOUVELLE | H21 | S7b |
| 26 | PORTAIL DE DÉPÔT : où et comment dépose-t-elle (E-CNAM nouvelle plateforme, bureau régional, support physique) ? À quelle fréquence ? Que signifie « Déposée » ? (C5) | B pour S7b, I pour S7a | NOUVELLE | H2, H16 | S7a, S7b |
| 27 | Sens du code constant « 71 » et du champ « 01 » du fichier ; sens du doublon de HT ; unité du total d'en-tête (centimes ou millimes : les analyses divergent) ? | B | NOUVELLE | H21 | S7b |
| 28 | DÉLAI LÉGAL de dépôt d'une déclaration après les séances ? Pénalité ou refus au-delà ? Les lots de 6 à 12 mois sont-ils normaux ? | I (seuil d'alerte configurable) | NOUVELLE | H16 | S7a |
| 29 | TROU DE NUMÉROTATION : une facture 002 absente d'une déclaration a été observée. Pourquoi (annulation, facture non déposée, saut) ? Numérotation sans trou obligatoire ? Que faire d'une facture annulée ? À valider avec un comptable | B | NOUVELLE | H17 | S6b |
| 30 | TVA : assujettie ? Taux 7 % inclus dans 11,5 DT ? Facturée à la CNAM, au patient ou aux deux ? Déductible ? Aucune source tunisienne publique [FK 4]. Avis comptable. (C7) | B | NOUVELLE | H15 | S6b, S6a (reçu) |
| 31 | BUREAU : le bureau de l'en-tête est-il constant (bureau de dépôt) et celui des lignes le bureau de l'assuré ? Pourquoi le bureau de la déclaration diffère-t-il du code PEC ? Une déclaration regroupe-t-elle par bureau ? (C9) | B | NOUVELLE | H18 | S7a, S7b |
| 32 | N° d'ASSURÉ : un n° par patient ou par PEC (ayant droit, enfant) ? Composition : 12 chiffres dans le fichier contre racine + clé en deux champs à l'écran ? Pourquoi sur la PEC ? (C8) | I pour S4, B pour S7b | NOUVELLE | H13 | S2, S4, S7b |
| 33 | Qualité : patient (assuré / ayant droit) contre PEC (assuré / conjoint) : listes complètes de valeurs et usage ? | I | NOUVELLE | H13 | S2, S4 |
| 34 | PRESTATION contre PEC : cardinalité (une PEC -> une prestation ? plusieurs ? prestation sans PEC ?) ; sens de « Type = Offre » ; quand une prestation passe à « Terminée » ? (C1, C2, C4) | I (B si plusieurs prestations par PEC) | NOUVELLE | H19 | S4, S6b |
| 35 | Sens de « Confirmée » sur la PEC : accord CNAM reçu, ou facture validée ? Un statut d'accord (en attente / accordé / réduit / refusé) existe-t-il à part ? Qui déclenche DEPOSEE et REMBOURSEE ? | B (pour le critère 12 de S4 et la liaison déclaration/PEC) | NOUVELLE | H14 | S4, S7a |
| 36 | REJET : que se passe-t-il quand un dossier ou une déclaration est rejeté ? Motifs fréquents, correction, nouveau n° de facture ? Paiement partiel ? (C6) | I | NOUVELLE | H2 | S7a |
| 37 | PRESTATAIRE : un identifiant prestataire par praticien ? Un cabinet à plusieurs kinés dépose-t-il une déclaration par praticien ? (valeur réelle à ne PAS communiquer) | B si multi-praticiens (déclenche aussi S1c avec QO-14) | NOUVELLE | H20 | S1c, S7a |
| 38 | HORS CNAM : patient payant comptant : prestation sans PEC ? Reçu, facture, ou rien ? (C3) | B | NOUVELLE | H7 | S6a, S6b |
| 39 | « Import Qr code » : que contient le QR (carnet, accord) ? Est-il utilisé ? (C10) | C | NOUVELLE | - | hors MVP |
| 40 | FICHIER DE RÉFÉRENCE : peut-elle fournir un fichier de déclaration dont toutes les valeurs sont remplacées par des valeurs bidon (ou la liste exacte des champs, positions, longueurs, facultatifs) ? | B | NOUVELLE | H21 | S7b |
| 41 | Consentement : recueille-t-elle une autorisation écrite, où ? Le consentement existe-t-il ailleurs que sur la fiche chez Kine PRO ? (C11) | I | NOUVELLE | H8 | S2 |
| 42 | CONTENU DE LA FACTURE : porte-t-elle seulement la part CNAM (séances x 11,5 DT) ou le total (part CNAM + part patient) ? | B | NOUVELLE | H3, H15 | S6b |
| 43 | REGROUPEMENT : qui décide du lot (par mois, par nombre de factures, par date) ? Les déclarations « DEC/mois/année/n° » sont-elles liées au mois de dépôt ? Quelle partie du flux lui prend le plus de temps ? (C12) | B pour les règles automatiques de S7a | NOUVELLE | H16 | S7a |

## Questions bloquantes par story (synthèse)
- S4 : QO-35 (seulement le critère « Confirmée »). Le reste de S4 peut démarrer (après S2 et S3, à coder).
- S6a : aucune bloquante ; QO-38 peut changer la mention du reçu.
- S6b : QO-30, QO-29, QO-42, QO-38, QO-34, QO-8.
- S7a : QO-31, QO-37, QO-43, QO-28, QO-26, QO-36, QO-35 (palier minimal manuel débloquable).
- S7b : QO-25, QO-40, QO-27, QO-26, QO-31, QO-32.
- S1c (comptes KINE multiples, droits complets DÉCIDÉS) : QO-14, QO-37 (condition de déclenchement seulement). S3 n'est plus concernée : `praticien_id` NOT NULL est décidé.
- S1 amendement (nom du patient dans le journal) : aucune question bloquante (décidé) ; testable après S2.

## Questions non destinées à la sœur (à traiter ailleurs)
- Avis juridique tunisien : hébergement des données de santé, autorisation INPDP, transfert hors Tunisie (art. 52), responsabilité kiné / éditeur, durée de conservation, secret médical (y compris l'affichage du nom du patient dans le journal d'audit). Responsable : CEO, puis architecte pour l'ADR. [RG, H8]
- Fiscalité : TVA des actes de kiné, numérotation sans trou, reçu et facture : comptable. [H7, H15, H17, QO-29, QO-30]
- Spécification du fichier et acceptation : CNAM (contact direct), syndicat des kinés, éditeur de Kine PRO si identifié [FK 7, pistes non faites].
