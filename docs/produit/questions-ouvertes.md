# Questions ouvertes à valider avec la sœur kiné et le comptable

Mise à jour v0.7 (2026-11-24) : QO-69 à QO-77 ajoutées pour S-UI (modernisation de l'interface) ; aucune ne bloque S7a (back) ; QO-69 et QO-74 conditionnent le test sur téléphone et le vocabulaire. Mise à jour v0.6 (2026-11-24) : précision de S7a (déclaration CNAM, palier minimal) à partir de la capture de l'écran « Déclaration » de l'outil actuel de la sœur et des règles décidées par le CEO ; QO-59 à QO-68 ajoutées (section dédiée) ; QO-28, QO-31, QO-36, QO-37, QO-43 et QO-58 restent ouvertes et sont rattachées aux hypothèses H7a de `stories.md`. Mise à jour v0.5 (2026-11-20) : report des réponses du CEO obtenues auprès du comptable (QO-29, QO-30, QO-38, marquées « RÉPONDUE le 2026-11-20, source : CEO, à faire confirmer par écrit par le comptable avant la première vraie facture ») et des enseignements des dernières captures de Kine PRO (`docs/recherche/observations-kinepro-complement.md`). Mise à jour v0.4 (2026-11-15) : réponses de terrain du CEO (« RÉPONDUE le 2026-11-15, source : CEO, à confirmer par la sœur kiné »). Rien n'est confirmé directement par la sœur ni, à ce jour, par écrit par le comptable. Mise à jour v0.3 : correction du statut (seule S1 est livrée). Mise à jour v0.2 : intégration de `docs/recherche/flux-kinepro.md`.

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

À envoyer UNE question à la fois. Rappeler à chaque fois : « sans nom, sans numéro, sans montant réel ». Les questions 1 à 6 restent bloquantes ou importantes pour S7a et S7b ; les questions 7 à 14 viennent des captures du 2026-11-15 ; la 15 confirme les réponses du CEO. Les questions issues de l'écran « Déclaration » (QO-59 à QO-68) sont dans la section dédiée plus bas ; elles ne bloquent ni le lot 1 ni le lot 2 de S7a.

1. QO-25 (S7b) : « Le fichier que tu déposes sur la clé USB : c'est la CNAM qui l'impose, ou c'est le logiciel qui le fabrique ? Qui te l'a demandé ? »
2. QO-27 (S7b) : « Dans ce fichier il y a un code fixe, "71" : c'est le code de l'acte de kiné ? Et le total du début, il est en dinars, centimes ou millimes ? »
3. QO-31 (S7a, S7b) : « Sur ta déclaration, l'en-tête porte toujours le bureau où tu déposes, et chaque ligne le bureau du patient, c'est bien ça ? Tu regroupes les dossiers par bureau ? » (à poser avec QO-64 : l'écran « Déclaration » ne montre qu'UN bureau)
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

Retirées de cette liste en v0.5 car RÉPONDUES : QO-38 (hors CNAM : facture avec TVA) et QO-29 partie terrain (règle sans trou obtenue du comptable ; la cause du trou « 002 » n'est plus bloquante, voir tableau ; elle est reposée en QO-62 à partir de l'écran « Déclaration »).

## Questions ajoutées par la précision de S7a (2026-11-24, à poser à la sœur ou au comptable)

Source : capture de l'écran « Déclaration » de l'outil actuel de la sœur (fournie par le CEO le 2026-11-24, [O], aucun nom repris, anonymisation à respecter) et règles décidées par le CEO le même jour. Aucune de ces questions ne bloque le lot 1 ni le lot 2 de S7a : chacune a un défaut codé, nommé H7a-n dans `stories.md` (section S7a), isolé en un endroit. Aucune règle réglementaire n'est affirmée : tout ce qui est légal est une hypothèse à faire confirmer.

| # | Question (à poser une à la fois, sans nom, sans numéro, sans montant réel) | À qui | Défaut retenu par le produit (hypothèse à confirmer) |
|---|---|---|---|
| 59 | « Déposée » : sur ta déclaration, ça veut dire quoi exactement : tu as remis la clé USB au bureau, la CNAM a confirmé la réception, autre ? Peut-on revenir en arrière si tu as cliqué par erreur ? | Sœur | H7a-2 : le kiné atteste avoir remis la déclaration ; les PEC des factures passent au cycle DEPOSEE ; aucun accusé de réception ; pas de retour arrière |
| 60 | « Terminée » : une déclaration devient terminée quand toutes les factures sont remboursées, quand la CNAM a répondu, ou quand tu décides de la clore ? | Sœur | H7a-3 : clôture manuelle par le kiné ; ne change pas le cycle des PEC (elles restent DEPOSEE) ; le suivi du remboursement est hors des lots 1 et 2 |
| 61 | Date de facture : sur ton outil, toutes les factures d'une déclaration portent la date de création de la déclaration [D, OC 1]. La date de la facture est-elle celle du jour où tu la fais (génération) ou celle de la déclaration ? Y a-t-il une obligation sur cette date ? | Sœur (usage), comptable (légal) | H7a-4 : la date de la facture reste sa date d'émission (S6b) ; la déclaration ne la modifie jamais ; si l'outil actuel numérote ou date à la déclaration, ce serait un écart de processus à traiter avec une décision du CEO (modifier une facture émise est exclu : avoir puis nouvelle facture) |
| 62 | Sur la capture, la facture 002 manque entre deux factures de la suite. Que s'est-il passé : facture d'un patient hors CNAM, facture retirée de la déclaration, facture annulée, facture dans une autre déclaration ? (suite de QO-29 ; la règle « sans trou » est répondue, la cause du trou observé ne l'est pas) | Sœur, comptable | Hypothèse [H] : suite unique du cabinet, la déclaration ne reprend que les factures PEC ; la déclaration n'affirme et ne contrôle JAMAIS la continuité des numéros ; un trou observé dans NOTRE suite est une alerte, jamais une correction automatique |
| 63 | Remboursement partiel ou rejet d'une ligne : que fais-tu ? Tu notes le montant reçu par facture ou pour toute la déclaration ? Tu refais une facture (nouveau numéro) ? (précise QO-36) | Sœur | Hors lots 1 et 2 : aucun montant remboursé n'est saisi ; l'erreur sur facture émise reste « avoir puis nouvelle facture » [DC] ; après Déposée, l'avoir est refusé (PEC verrouillée) tant que QO-36 n'est pas traitée |
| 64 | Un seul bureau par déclaration : c'est le bureau où tu déposes, ou le bureau CNAM de tes patients (tu fais une déclaration par bureau de patient) ? Tes patients dépendent de combien de bureaux, en général ? | Sœur | H7a-1 : le bureau de la déclaration est celui de la PEC de chacune de ses factures (toutes les PEC d'une déclaration portent le même bureau) ; en tension avec H18 (en-tête = bureau de dépôt, lignes = bureau de l'assuré) tant que QO-31 n'est pas levée |
| 65 | Erreur de manipulation : peux-tu supprimer une déclaration, la rouvrir après « Confirmée » ou « Déposée », retirer une facture d'une déclaration déjà confirmée ? Dans quels cas ? | Sœur | H7a-10 : aucune suppression ni retour arrière ; retrait de facture seulement en BROUILLON ; une déclaration vide peut rester en brouillon |
| 66 | Total de la déclaration : TTC = somme des lignes, TVA 7 % « extraite du TTC ». Le total de TVA est-il la somme des TVA des factures, ou recalculé sur le total TTC de la déclaration ? (les deux peuvent différer d'un millime) | Comptable (et sœur : comparer sur un cas réel anonymisé) | H7a-5 : somme des HT et des TVA de chaque facture (chaque facture est un document fiscal figé) ; test qui fige ce choix |
| 67 | Code de déclaration `DEC/MM/AAAA/NNN` : attribué dès la création du brouillon ou à la confirmation ? MM = mois de quoi ? Un numéro sauté (brouillon abandonné) gêne-t-il ? NNN repart-il à 1 chaque année ? | Sœur, comptable | H7a-6 : attribué à la CONFIRMATION, MM = mois du cabinet à la confirmation, NNN = suite annuelle par cabinet sans trou (ADR-016, type DECLARATION) ; point de bascule unique, changeable sans migration de données |
| 68 | Colonne « Type » du tableau : quelles valeurs (CNAM seul ? accident du travail ?) ? Une déclaration peut-elle mélanger des types ? (recoupe QO-46) | Sœur | H7a-12 : le MVP n'a qu'un type de PEC ; la colonne est omise tant que S4 ne porte pas de type |
| 28 (suite) | Délai de dépôt : à partir de quelle date court-il (dernière séance, date de facture, date d'édition de la PEC) ? Que se passe-t-il au-delà (refus, pénalité) ? | Sœur, comptable (légal) | H7a-9 : l'alerte « à déclarer » compte les jours depuis la dernière séance, seuil réglable (30 jours par défaut, confort sans portée légale) ; aucune échéance légale affichée |

Rappels : QO-58 (qui prépare les dossiers CNAM quand il y a une secrétaire ou plusieurs kinés) reste ouverte : S7a pose UNE permission `DECLARATION_GERER`, KINE seulement par défaut (D-72 : réglage par cabinet plus tard). QO-37 (identifiant prestataire par praticien) et QO-43 (qui décide du lot) restent ouvertes : aucune contrainte « un praticien par déclaration » ni règle automatique de regroupement dans les lots.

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

## Questions ajoutées par S-UI, modernisation de l'interface (2026-11-24, à poser à la sœur ou au CEO)

Source : décisions du CEO du 2026-11-24, `docs/architecture/workflows-metier.md`, `docs/produit/captures-parcours/LISEZMOI.md`. Chaque question a un défaut codé, modifiable à bas coût. Rien n'est confirmé par la sœur.

| # | Question (une à la fois, sans nom, sans numéro, sans montant réel) | À qui | Défaut retenu (hypothèse) | Tranche |
|---|---|---|---|---|
| 69 | Vocabulaire : « PEC » ou « prise en charge » ? « séance » ou « rendez-vous » ? Trois mots existent pour une séance de trop (« hors accord », « sans accord », « au-delà de l'accord ») : lesquels te parlent, que veulent-ils dire pour toi ? « Confirmée » et « Déposée » : est-ce que tu comprends ces mots tels qu'ils sont écrits ? (trous 9 et 10 de `workflows-metier.md`, QO-59) | Sœur (sur les maquettes) | « PEC » avec « prise en charge CNAM » en aide au premier usage ; « séance » partout à l'écran ; « hors accord » = confirmée au-delà de l'accord, « sans accord » = accord en attente, « au-delà de l'accord » = exclue de la facture CNAM ; « Confirmée (validée par le cabinet) » ; glossaire en un fichier, modifiable | 1b, 2, 4a |
| 70 | Quand la secrétaire est bloquée (séance facturée, séance encaissée, séance au-delà de l'accord), comment demande-t-elle au kiné aujourd'hui (de vive voix, message, papier) ? Un bouton « Demander au kiné » t'aiderait-il, ou le texte « À faire par le kiné » suffit-il ? (trous 2, 11, 12 ; QO-17, QO-52, QO-58) | Sœur, CEO | Texte seul « À faire par le kiné : ... » ; aucune notification ni messagerie (hors périmètre) | 3a |
| 71 | Statut « Déposée » sans retour arrière : en attendant un circuit de correction (QO-36, QO-63, QO-65), quel texte et quelle consigne donner au kiné qui s'est trompé de clic ? À qui s'adresse-t-il (le support n'existe pas) ? (trou 7) | CEO | Message honnête « Aucune correction n'est possible pour l'instant » (variante « sans issue ») ; confirmation explicite avant tout geste irréversible ; aucun chemin inventé | 3a, 3b, S7a |
| 72 | Cabinet de démonstration : (a) environnement de démonstration partagé (profil `demo` existant, comptes fournis, réinitialisation à la demande) ou (b) cabinet bac à sable créé pour chaque nouveau compte ? Dans les deux cas : locataire SÉPARÉ du cabinet réel, mode essai forcé | CEO | (a) pour commencer ; (b) seulement après les prérequis d'exposition (E-1 à E-3, D-1, D-84) ; aucune démonstration à l'intérieur d'un cabinet réel (numérotation sans trou) ; aucune connexion sans identifiants en production | 4b |
| 73 | Budget de taille du bundle initial : 654 ko mesurés (D-21 notait 646 ko) contre 500 ko. Garder 500 ko comme objectif de la tranche 2, ou relever le budget si le design system l'alourdit ? | CEO, architecte | Objectif 500 ko, écart expliqué par écrit sinon, décision du CEO ; aucune hausse en tranche 1a | 1a, 2 |
| 74 | Test sur téléphone : le cookie `Secure` est inchangé, la connexion échoue donc en HTTP sur une adresse du réseau local. Quel accès HTTPS pour la sœur et le CEO (Caddy avec certificat, tunnel, Raspberry Pi de D-84) ? Quels modèles de téléphone et quels navigateurs ? Les données restent fictives pendant ces tests | CEO | Un accès HTTPS de démonstration avec données fictives uniquement ; cookie non assoupli ; référence 390 x 844 sur Chrome ; contrôle final sur le téléphone de la sœur | 1a (démo) |
| 75 | Agenda : ranger les actions secondaires d'une carte (Absent, Annulé, Détacher, Déplacer, Durée) dans un menu déroulant ? Gain de place, mais les e2e devraient ouvrir le menu avant de cliquer (modification des Page Objects, 268 e2e à rejouer) | CEO | NON pour l'instant : mêmes boutons, même `data-testid`, mêmes endroits dans le DOM, présentation compacte ; décision à reprendre après la maquette M1 | 2 |
| 76 | Premiers pas d'un nouveau cabinet : qu'as-tu fait le premier jour avec ton outil actuel, dans quel ordre (régler le cabinet, créer des patients, planifier, encaisser) ? Une liste de premiers pas te servirait-elle ou préfères-tu juste des écrans vides qui expliquent ? Le premier besoin « onboarding » n'est écrit dans aucun fichier de `docs/recherche/` : vient-il de toi ou des cabinets que tu connais ? | Sœur | Checklist de 5 étapes dérivées des données (tarif et durée, patient, série, PEC, encaissement) + états vides + aide ; masquable ; aucune visite guidée | 4a |
| 77 | Ordre du nom du patient à l'écran : « Prénom Nom » (caisse, facture, reçu) ou « Nom Prénom » (agenda, mémoire) ? Quel ordre utilises-tu et sur tes documents ? (D-C4) | Sœur | « Prénom Nom » partout à l'écran ; les documents émis ne changent pas | 2 |

Rappels : S-UI ne modifie aucune règle métier. Les trous 1, 6, 8, 14, 15, 17, 18, 19, 20, 21 et 24 de `workflows-metier.md` restent à décider ailleurs (le trou 17, perte financière silencieuse quand l'accord est réduit après des séances faites, est le plus grave). Aucune de ces questions ne bloque le BACK de S7a ; QO-69 et QO-74 sont à lever avant la tranche 2, QO-72 avant la tranche 4b.

## À poser au comptable

Seulement ce qui reste après les réponses du 2026-11-20.

1. QO-42, contenu légal de la facture (S6b, BLOQUANTE) : « Quelles mentions sont obligatoires sur la facture d'un kiné (identification fiscale du cabinet, date, taux et montant de TVA, etc.) ? Y a-t-il un modèle imposé ? La facture à la CNAM et celle du patient hors CNAM ont-elles le même contenu ? »
2. QO-29 point 2, confirmation écrite de l'interprétation (S6b) : « On ne supprime jamais une facture émise ; une annulation se fait par une facture d'annulation ou un avoir qui reprend les montants en sens inverse, et le numéro de la facture annulée reste utilisé. Est-ce bien ce que vous avez voulu dire par "numérotées sans trou même quand on supprime une facture" ? L'avoir prend-il un numéro dans la même suite que les factures, ou dans une suite à part ? »
3. Confirmation écrite d'ensemble, AVANT la première vraie facture (gate de mise en production, pas une nouvelle question) : TVA de 7 % incluse dans 11,5 DT TTC et facturée à la CNAM (QO-30) ; numérotation sans trou et remise à 1 chaque année (QO-29) ; facture avec TVA pour un patient qui paie tout lui-même (QO-38).
4. (v0.6, S7a) QO-61 (date de la facture : génération ou déclaration, obligation éventuelle), QO-66 (TVA du total d'une déclaration : somme des factures ou recalcul), QO-62 (trou de numéro observé) et QO-28 suite (délai légal de dépôt, point de départ) : voir la section dédiée. Rien n'est affirmé par le produit.

## Décisions du CEO (v0.3, 2026-11-15) : DÉCIDÉ

| # | Décision | Remplace / retire | Effet |
|---|---|---|---|
| D-1 | `praticien_id` OBLIGATOIRE (NOT NULL) sur séries et rendez-vous (S3) et sur le responsable de PEC (S4) ; rempli automatiquement pour un cabinet à un seul kiné. Suit ADR-020. | « nullable » de v0.2. | S3 critères 8 à 10 ; S4 critère 14. |
| D-2 | Un kiné collaborateur a les droits COMPLETS du KINE (S1c). Rôle restreint REPORTÉ. | Question « rôle d'un collaborateur » : CLOSE. | S1c reste CONDITIONNELLE à QO-14 et QO-37. |
| D-3 | Le journal d'audit affiche le nom du patient, calculé à la lecture, JAMAIS stocké ; accès par permission. | Alternative « identifiant seul » : écartée. | Amendement de S1 (critères 8 à 10), testable après S2. |
| D-4 | Statut réel : S1 livrée ; S2 et S3 « À faire / prête ». | « Implémentée » : retiré. | PRD, stories. |

## Décisions du CEO sur la déclaration (2026-11-24) : DÉCIDÉ

Source : CEO, à partir de l'écran « Déclaration » de l'outil actuel de la sœur ; règles de gestion, pas des règles réglementaires.

| # | Décision | Effet |
|---|---|---|
| D-5 | UN bureau CNAM par déclaration. | S7a-L1.4 (refus d'une facture d'un autre bureau). Sens du « bureau » : H7a-1, QO-64. |
| D-6 | Numérotation des factures SANS TROU, suite unique par cabinet ; JAMAIS de suppression de facture ; erreur sur facture émise = avoir puis nouvelle facture. | Confirme ADR-016 et S6b-4, S6b-11, S6b-12 ; S7a ne change jamais un numéro. |
| D-7 | Une facture est dans UNE seule déclaration active. | S7a-L1.5 (index unique partiel). |
| D-8 | Retrait d'une facture d'une déclaration en BROUILLON, sans toucher à son numéro. | S7a-L1.6. |
| D-9 | Les factures d'essai (suite `E-`) ne peuvent PAS être déclarées (garde explicite). | S7a-L1.9. |
| D-10 | Le bouton « Générer fichier » est affiché désactivé (S7b hors périmètre) ; aucune promesse de compatibilité. | S7a-L2.9 ; ADR-019. |
| D-11 | Le produit est un SaaS multi-organisations : permissions posées, KINE seulement par défaut. | S7a-L1.15 ; D-72 ; QO-58. |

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
| 5 | Un bordereau par patient/cycle ou global par mois ? | B | ÉCLAIRÉE : déclaration regroupant plusieurs factures [O], lots 6 à 12 mois après [D] ; reste : règle de regroupement (QO-43). v0.5 [D] : le code `DEC/mois/année/n°` a un n° de séquence ANNUELLE, le mois est celui de création. v0.6 [O2] : l'écran « Déclaration » montre UN bureau par déclaration et les statuts Brouillon, Confirmée, Déposée, Terminée (voir QO-59, QO-60, QO-64, QO-67) | H2, H16 | S7a |
| 6 | Quels délais de paiement CNAM aujourd'hui ? Rejets, paiements partiels ? | I | ÉCLAIRÉE en partie ; rejets : voir QO-36 et QO-63 | H1 | S7a |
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
| 26 | PORTAIL DE DÉPÔT : où et comment dépose-t-elle ? Que signifie « Déposée » ? (C5) | I (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné) : clé USB contenant les fichiers Freed, rien d'autre (pas de papier). Une solution en ligne (E-CNAM, nouvelle version juillet 2026) existe peut-être : à confirmer, non bloquant. Conséquences : S7b Must ; impressions S7a secondaires ; S5 proposé hors MVP (décision du CEO en attente) ; format derrière une interface (ADR-019). Reste : fréquence de dépôt, sens exact de « Déposée » (hypothèse : fichier remis ; voir QO-59) | H2, H16, H22 | S7a, S7b |
| 27 | Sens du code constant « 71 » et du champ « 01 » ; doublon de HT ; unité du total d'en-tête (centimes ou millimes) ? | B | ÉCLAIRÉE en partie (v0.5) : le code « 71 » est PROBABLEMENT le code de l'acte de kinésithérapie du catalogue d'actes [D, recoupe l'acte « Kinésithérapie » de code 71 observé dans le catalogue, à confirmer]. Restent ouverts : champ « 01 », doublon de HT, unité du total | H21, H25 | S7b |
| 28 | DÉLAI LÉGAL de dépôt d'une déclaration après les séances ? Pénalité ou refus au-delà ? | I | OUVERTE, à poser à la sœur ; v0.6 : point de départ du délai à préciser (voir « 28 (suite) » dans la section S7a) ; S7a n'affirme AUCUN délai légal | H16 | S7a |
| 29 | TROU DE NUMÉROTATION (facture 002 absente) ; numérotation sans trou obligatoire ? Que faire d'une facture annulée ? Remise à 1 chaque année ? | B | RÉPONDUE le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : (1) numérotation SANS TROU, y compris quand on « supprime » une facture [réponse AMBIGUË] ; interprétation retenue : on ne supprime jamais une facture, l'annulation se fait par écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé, À CONFIRMER PAR LE COMPTABLE ; (2) OUI, la numérotation repart à 1 chaque année (séquence annuelle, forme observée « n°/année »). Reste (non bloquant) : l'avoir a-t-il sa propre suite ? Cause du trou « 002 » : [H] possible facture non déclarée ou facture d'un patient hors CNAM (une seule suite pour toutes les factures du cabinet, alors que la déclaration ne reprend que celles liées à une PEC) ; reposée en QO-62 à partir de l'écran « Déclaration » | H17 | S6b, S7a |
| 30 | TVA : assujettie ? Taux 7 % inclus dans 11,5 DT ? Facturée à qui ? (C7) | B | RÉPONDUE le 2026-11-15 (CEO, à confirmer par la sœur) puis le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : OUI, 11,5 DT par séance TTC, TVA de 7 % incluse, facturé à la CNAM. Le taux reste un PARAMÈTRE du cabinet (7 % par défaut, mémorisé par facture) ; REMPLACE « jamais de valeur par défaut dans le code ». Impact ADR-017 déjà amendé (v0.3). Reste en gate de mise en production : confirmation écrite du comptable | H15 | S6b, S6a |
| 31 | BUREAU : celui de l'en-tête est-il constant (bureau de dépôt) et celui des lignes le bureau de l'assuré ? Regroupement par bureau ? (C9) | I (était B ; déduit, à confirmer) | ÉCLAIRÉE (v0.5) : le bureau d'en-tête de la déclaration est celui de DÉPÔT du cabinet [D, recoupement avec `ref-bureaux-cnam.md`], le bureau de ligne celui de l'assuré. Reste à confirmer par la sœur ; S7a et S7b peuvent s'appuyer sur H18 en attendant. Reste ouverte : règle de regroupement par bureau. v0.6 : l'écran « Déclaration » de l'outil actuel ne montre qu'UN bureau par déclaration [O2] ; décision du CEO D-5 ; sens à confirmer (QO-64, H7a-1), en tension avec H18 | H18 | S7a, S7b |
| 32 | N° d'ASSURÉ : un n° par patient ou par PEC ? Composition : 12 chiffres dans le fichier contre racine + clé ? (C8) | I pour S4, B pour S7b | ÉCLAIRÉE (v0.5) : n° d'assuré = 12 chiffres = « 00 » + racine (8 chiffres) + clé (2 chiffres, zéro à gauche) [O/D] ; reste : un n° par patient ou par PEC | H13 | S2, S4, S7b |
| 33 | Qualité : patient (assuré / ayant droit) contre PEC (assuré / conjoint) : listes complètes ? | I | ÉCLAIRÉE (v0.5) : sur la PEC la qualité prend au moins « Assuré lui-même » et « Conjoint(e) » [O] ; le MVP retient ASSURE, CONJOINT, AUTRE (S4-20) ; liste complète à obtenir (enfant, ascendant ?) | H13 | S2, S4 |
| 34 | PRESTATION contre PEC : cardinalité ; sens de « Type = Offre » ; quand une prestation passe à « Terminée » ? | I | OUVERTE | H19 | S4, S6b |
| 35 | Sens de « Confirmée » sur la PEC : accord CNAM reçu, ou facture validée ? Statut d'accord à part ? Qui déclenche DEPOSEE et REMBOURSEE ? | B (était B) | RÉPONDUE le 2026-11-15 (source : CEO, à confirmer par la sœur kiné ; déduit de l'historique d'un dossier, confirmé par le CEO) : « Confirmée » = validation interne par le kiné, PAS un accord CNAM. S4 débloquée. Deux axes séparés : suivi interne (Brouillon/Confirmée) ; cycle CNAM (Déposée/Remboursée) ; l'accord reste un statut distinct. Reste en hypothèse : déposer une déclaration passe ses PEC à Déposée (S7a L2.2, H7a-2, QO-59) | H14 | S4, S7a |
| 36 | REJET : que se passe-t-il quand un dossier ou une déclaration est rejeté ? Paiement partiel ? (C6) | I | OUVERTE, à poser à la sœur ; précisée par QO-63 | H2 | S7a |
| 37 | PRESTATAIRE : un identifiant par praticien ? Une déclaration par praticien ? | B si multi-praticiens | OUVERTE ; peu probable (la sœur travaille seule [C]) mais le produit est un SaaS multi-organisations : aucune contrainte « un praticien par déclaration » dans les lots 1 et 2 de S7a | H20 | S1c, S7a |
| 38 | HORS CNAM : patient payant comptant : reçu, facture, ou rien ? (C3) | B | RÉPONDUE le 2026-11-20 (source : CEO, auprès du comptable, à faire confirmer par écrit par le comptable avant la première vraie facture) : on remet TOUJOURS une FACTURE avec TVA, pas un simple reçu. (Le 2026-11-15 : des patients non inscrits à la CNAM existent ; S2 affiliation et qualité facultatifs, S3 série sans PEC, S4 patients avec PEC seulement, S7 ne reprend que les factures liées à une PEC.) Conséquence : le document remis à un patient hors CNAM est une facture numérotée sans trou avec TVA ; le moteur de facture numérotée (S6b) devient prérequis de S6a pour ces patients ; découpage à décider (décision 4). Reste ouvert : QO-42 (contenu légal) | H7 | S6a, S6b |
| 39 | « Import Qr code » : que contient le QR ? Est-il utilisé ? | C | OUVERTE | - | hors MVP |
| 40 | FICHIER DE RÉFÉRENCE : fichier dont toutes les valeurs sont bidon, ou liste exacte des champs ? | B | OUVERTE ; action possible du CEO : version anonymisée de l'un de ses fichiers (rien de réel dans le dépôt) | H21 | S7b |
| 41 | Consentement : recueille-t-elle une autorisation écrite, où ? (C11) | I | OUVERTE | H8 | S2 |
| 42 | CONTENU DE LA FACTURE : (a) mentions légales obligatoires ; (b) part CNAM seule ou total (part CNAM + part patient) ? | B | OUVERTE : (a) à poser au comptable, (b) à poser à la sœur. Seule question qui bloque encore S6b (QO-29, QO-30 et QO-38 répondues) | H3, H15 | S6b |
| 43 | REGROUPEMENT : qui décide du lot (par mois, par nombre de factures, par date) ? Quelle partie du flux lui prend le plus de temps ? (C12) | B pour les règles automatiques de S7a | OUVERTE (non bloquante pour le palier minimal manuel) ; v0.6 : le regroupement des lots 1 et 2 est MANUEL et limité à un bureau par déclaration | H16 | S7a |
| 44 | RÉTROACTIVITÉ : les séances commencent avant la date d'édition de la PEC ; comment sont-elles rattachées après coup ? Y a-t-il une limite de rétroactivité ? | I (non bloquante : S4 accepte le rattachement sans limite) | NOUVELLE v0.5 : [O] première séance 3 à 4 semaines avant l'édition du document sur deux dossiers ; [D] le kiné soigne avant l'édition ; [H] limite à obtenir | H24 | S4, S6a |
| 45 | CATALOGUE D'ACTES : le cabinet vend-il des actes non CNAM avec d'autres prix et durées ? Sens de la colonne « Tax » (6,000 pour tous : pourcentage, montant fixe, timbre ?) ? Plusieurs tarifs par acte ? | I (décide du périmètre, décision 5) | NOUVELLE v0.5 : [O] catalogue (code, nom, description, prix hors taxe, taxe, remboursable CNAM, montant PEC CNAM, durée) ; [D] code 71 = kinésithérapie, 30 min ; [H] « Tax » | H25 | S3, S6a, S7b |
| 46 | ATMP : un autre type de PEC existe-t-il (accidents du travail et maladies professionnelles) : fréquence, flux, payeur ? | I (non bloquante : le MVP ne traite qu'un type de PEC) | NOUVELLE v0.5 : [O] onglet « Actes prise en charge ATMP » dans la fiche cabinet ; [H] ; v0.6 : la colonne « Type » de l'écran « Déclaration » pourrait en dépendre (QO-68) | H26 | S4 |
| 47 | JOURS FÉRIÉS : saisis à la main ? Une séance qui tombe un jour férié est-elle décalée ? | I | NOUVELLE v0.5 : [O] menu Ressources > Jours fériés | H27 | S3 |
| 48 | BILAN PAR RÉGION : nombre de modèles, modèle le plus utilisé, champs obligatoires gênants, spécialité (rééducation abdominale ou périnéale ?) | C (S5 proposé hors MVP) | NOUVELLE v0.5 : [O] bilan « Abdomen » de 4 pages et environ 30 questions ; [D] spécialité probable ; le contenu clinique est à CONCEVOIR avec la sœur, pas à copier | H6 | S5 |
| 49 | DOCUMENT PATIENT : unité de facturation d'un patient hors CNAM (par séance, par paiement, par série) ; document remis pour la part patient d'un patient AVEC PEC (reçu, facture, rien) | I (influence le modèle de S6a/S6b) | NOUVELLE v0.5 (conséquence de la réponse QO-38) | H7 | S6a, S6b |

## Questions bloquantes par story (synthèse v0.6)
- S2 : aucune (QO-15 répondue). QO-41 non bloquante.
- S3 : aucune côté sœur. À FAIRE vérifier par l'architecte : durée variable dans plan-S3 (QO-13). QO-47 non bloquante (S3-17 en attente de décision).
- S4 : AUCUNE (QO-35 répondue). Non bloquantes : QO-32, QO-33, QO-34, QO-44, QO-46.
- S6a : aucune bloquante pour la partie encaissement. Si la facture hors CNAM est livrée avec S6a (options B) ou avant (option A), S6a hérite de QO-42 pour le CONTENU de cette facture ; QO-49 non bloquante.
- S6b : QO-42 SEULEMENT (QO-29, QO-30, QO-38 répondues ; QO-34, QO-8, QO-49 moins critiques). Gate de mise en production : confirmation écrite du comptable avant la première vraie facture.
- S7a (v0.6) : AUCUNE ne bloque le lot 1 ni le lot 2 (palier minimal manuel, hypothèses H7a-1 à H7a-12 nommées dans `stories.md`). À lever avant la première vraie déclaration : QO-59 (sens de « Déposée »), QO-60 (sens de « Terminée »), QO-61 (date de facture, comptable), QO-64 (bureau), QO-66 (TVA du total, comptable). Ouvertes, hors lots : QO-28 et sa suite (délai), QO-36 et QO-63 (rejet, partiel), QO-37, QO-43, QO-58, QO-62, QO-65, QO-67, QO-68.
- S7b (Must) : QO-25, QO-40, QO-27 (en partie éclairée), QO-32 (en partie éclairée). QO-31 déduite (H18) mais en tension avec QO-64, QO-26 levée.
- S1c : QO-14, QO-37 (condition de déclenchement seulement).
- S1 amendement : aucune bloquante ; testable après S2.

## Questions non destinées à la sœur (à traiter ailleurs)
- Avis juridique tunisien : hébergement des données de santé, autorisation INPDP, transfert hors Tunisie (art. 52), responsabilité kiné / éditeur, durée de conservation, secret médical (y compris le nom du patient dans le journal d'audit). Responsable : CEO, puis architecte. [RG, H8]
- Fiscalité : voir « À poser au comptable » ci-dessus. [H7, H15, H17, QO-29, QO-30, QO-38, QO-42, QO-61, QO-66]
- Spécification du fichier et acceptation : CNAM (contact direct), syndicat des kinés, éditeur de Kine PRO si identifié [FK 7, pistes non faites].
- Architecte : format d'affichage du numéro de facture (n°/année observé contre année/n° du plan), type de numérotation pour un avoir (ADR-016 prévoit FACTURE, RECU, DECLARATION), séquence commune aux factures PEC et hors CNAM, vérification de plan-S3 pour la durée variable ; impacts complets dans `stories.md` section « Impacts v0.5 ». v0.6 : impacts de S7a (garde d'avoir sur facture déclarée, passage des PEC à DEPOSEE, suite DECLARATION, permission `DECLARATION_GERER`) dans `stories.md`, section S7a, « Impacts pour l'architecte ».
- Chercheur : consigner dans `docs/recherche/` la capture de l'écran « Déclaration » (structure seulement, anonymisée) ; S7a la cite aujourd'hui comme [O2] fournie par le CEO le 2026-11-24.
