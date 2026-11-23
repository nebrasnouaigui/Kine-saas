# Captures du parcours S6b (commit d985fbc, branche story/s6b-facture-pec)

Produites par `e2e/tests/CapturesParcoursE2E.java` (désactivé sauf `-De2e.captures=true`, même modèle que `CapturesBlocagesE2E`). Pile neuve (PostgreSQL 56432, jar reconstruit avec `clean package`), profil démo, Chrome headless 1366x1100, français. Données fictives uniquement (comptes `@example.test`, patients `Zz...`). Aucun code applicatif modifié. Chaque image a été relue ; les textes bruts des pages ont aussi été balayés automatiquement : aucun débordement horizontal, aucune clé i18n brute, aucun `undefined` / `null`.

Commande : `cd e2e && mvn test -Dtest=CapturesParcoursE2E -De2e.captures=true -De2e.db=jdbc:postgresql://localhost:56432/kine`

Contexte à connaître : la pile démo contient déjà 6 factures d'essai (E-0001 à E-0006). La facture générée ici porte donc le numéro **E-0007/2026**, pas E-0001/2026 (voir D-C1). Les séances de test sont dans la semaine du 7/12/2026 ; les cartes « Annulé » barrées sont des restes des exécutions précédentes de la suite (le nettoyage annule les séances, il ne les supprime pas).

## Index

| Capture | Écran | Ce qu'on voit | Attendu / constaté |
|---|---|---|---|
| 01-connexion-kine | Connexion | Formulaire e-mail + mot de passe, bandeau « DONNÉES FICTIVES » | OK. Aucun bouton de langue (arabe masqué). |
| 02-agenda-apres-connexion | Agenda (semaine du 23/11) | Menu kiné complet (Agenda, Patients, Caisse, Impayés, Utilisateurs, Journal d'accès, Paramètres), cartes de séances avec pastille PEC et « Encaisser » | OK. |
| 03a-agenda-semaine-des-seances-effectuees-haut | Agenda semaine du 7/12 | Séances EFFECTUÉES de la PEC de test (vendredi, samedi), restes annulés barrés | OK, mais écran chargé (D-C8). |
| 03b-agenda-carte-seance-effectuee-encaisser | Agenda, carte d'une séance effectuée | Pastille « 13/2026/6648 0 rest. », bouton « Encaisser » | OK. |
| 04-fiche-pec-confirmee-10-seances-effectuees | Fiche PEC | « Confirmée (validation interne) », compteurs 10 / 10 / 10 / 0 / 0, tarif 11,500 DT, bouton « Imprimer le mémoire de séances », début du panneau « Facturation CNAM » | OK. Trois blocs rouges d'alerte superposés (D-C7). |
| 05-memoire-de-seances-imprimable | Mémoire de séances | Cabinet, patient, PEC, praticien, fréquence, 10 séances numérotées et datées 07 à 16/12/2026, mention « ne remplace pas une facture » | OK. Texte « Mémoire prêt : 10 séance(s) effectuée(s). » (D-C6) ; nom affiché nom-prénom (D-C4). |
| 06a-apercu-facturation-pec-haut-du-panneau | Fiche PEC, panneau Facturation | Compteurs, début de la liste des séances facturables | OK. |
| 06b-apercu-facturation-pec-totaux-et-bouton-generer | Fiche PEC, panneau Facturation | 10 séances à 11,500 DT, bandeau mode essai, HT 107,477 / TVA 7 % 7,523 / TTC 115,000 DT, bouton « Générer la facture » | OK : montants conformes (115,000 = 107,477 + 7,523). |
| 07-dialogue-generation-mode-essai | Dialogue « Générer la facture CNAM » | PEC, 10 séances, HT/TVA/TTC, bandeau « Mode essai : la facture sera une facture d'essai, sans valeur fiscale », rappel « générée une seule fois… un avoir puis une nouvelle facture » | OK (bandeau visible ; le filigrane n'existe que sur la facture, capture 08). Colonne des montants plus étroite que le dialogue (cosmétique). |
| 08-facture-pec-generee | Facture CNAM | « Facture CNAM d'essai », N° E-0007/2026, 10 lignes, TTC 115,000 DT, filigrane diagonal « FACTURE D'ESSAI, SANS VALEUR FISCALE », mentions provisoires | Numéro attendu E-0001 : constaté E-0007 (D-C1). Filigrane qui traverse les dates (D-C5). |
| 09-generation-rejouee-meme-facture-aucun-nouveau-numero | Fiche PEC après génération | Bandeau « Facture CNAM existante : E-0007/2026 (essai, sans valeur fiscale) », bouton « Ouvrir la facture », plus de « Générer » | OK : rejeu API = 200, même identifiant, même numéro, compteur 7 avant et après. Panneau encore libellé « facturables » / « sera une facture d'essai » (D-C2). |
| 10a-encaissement-hors-cnam-saisie-du-tarif | Agenda, dialogue « Encaisser la séance » étape 1 | Champ « Tarif total de la séance (DT) » 11,500, aide « Exemple : 26,500 » | OK. |
| 10b-encaissement-hors-cnam-resume | Dialogue étape 2 | Tarif total 11,500 DT, « Reste à charge du patient » 11,500 DT, « Le document remis au patient est une facture », bandeau essai, montant reçu, modes Espèces / Chèque / Virement | OK. |
| 11a-paiement-partiel-saisie | Même dialogue | Montant reçu 5 saisi, Espèces coché | OK. |
| 11b-paiement-partiel-enregistre | Même dialogue | « Déjà payé 5,000 DT », « Solde restant 6,500 DT », message « Paiement partiel enregistré : il reste à payer le solde. », montant proposé 6,500 | OK. Bandeau « sera une facture d'essai » conservé (D-C2). |
| 12-recu-de-paiement-seance-pec | Reçu (séance avec PEC) | N° R-0006/2026, patient, séance du 07/12/2026 18:00, mode Espèces, 5,000 DT, « Ce reçu ne tient pas lieu de facture. Mention provisoire. » | OK. Pas de nom de cabinet (D-C9). Aucun reçu pour une séance hors CNAM (constaté : bouton absent, conforme à la règle S6a). |
| 13-caisse-du-jour | Caisse du jour 23/11/2026 | Totaux Espèces 20,000 / Chèque 5,000 / Virement 11,500 = 36,500 DT, lignes dont les annulations en rouge (démo) et les 2 paiements du test | OK. Ordre prénom-nom (D-C4). |
| 14a-impayes-filtre-patient-hors-cnam | Impayés filtrés | « Impayés d'un seul patient », reste à charge 11,500, solde 6,500, « Ouvrir », « Voir tous les impayés » | OK. |
| 14b-impayes-liste-complete | Impayés | 7 lignes, soldes, pagination 1 – 7 sur 7 | OK. |
| 15a-dialogue-avoir-motif | Facture, dialogue « Annuler la facture par un avoir » | Facture n° E-0007/2026, explication (rien supprimé, numéro conservé, séances libérées), 5 motifs en liste fermée | OK. |
| 15b-dialogue-avoir-motif-obligatoire | Même dialogue | Validation sans motif : « Champ obligatoire » | Message peu clair (D-C3). |
| 16-avoir-pec-emis | Avoir CNAM | « Avoir CNAM d'essai » E-0008/2026, motif « Erreur de patient », lien vers E-0007/2026, HT -32,243 / TVA -2,257 / TTC -34,500 DT | OK (montants opposés, numéro suivant). Libellés D-C5 et D-C10. |
| 17-facture-pec-annulee-par-l-avoir | Facture d'origine | Filigrane « ANNULÉE » en plus du filigrane d'essai, numéro E-0007/2026 conservé, lignes lisibles, bouton « Générer une nouvelle facture » | OK. |
| 18-seances-de-nouveau-facturables-apres-avoir | Fiche PEC | « Séances facturables (3) », 34,500 DT TTC, bouton « Générer la facture » de retour, plus de facture active | OK : séances libérées. |
| 19-seance-facturee-non-modifiable-SEANCE_FACTUREE | Agenda | Clic sur « Planifié » d'une séance facturée : « Cette séance est sur une facture : annulez d'abord la facture par un avoir avant de modifier la séance. » ; statut inchangé | Refus conforme (409 SEANCE_FACTUREE). Message affiché en haut de l'agenda, loin de la carte (D-C11). |
| 20-pec-facturee-non-rouvrable-PEC_FACTUREE | Fiche PEC | Clic sur « Rouvrir » : « Cette PEC a une facture CNAM : annulez d'abord la facture par un avoir avant de la rouvrir. » ; cycle inchangé | Refus conforme (409 PEC_FACTUREE). Bouton proposé alors qu'il est refusé (D-C2). |
| 21-secretaire-fiche-pec-sans-panneau-facturation | Fiche PEC, session secrétaire | Fiche en lecture, aucun panneau Facturation, aucun bouton Générer / Ouvrir la facture / Mémoire, menu sans Utilisateurs, Journal, Paramètres | OK. API : GET /pec/:id/facturation = 403. |
| 22-secretaire-sur-facture-pec-acces-refuse | /factures-pec/:id, session secrétaire | Retour silencieux sur l'agenda, aucune donnée de la facture | Accès refusé conforme, mais sans explication (D-C12). |

## Vue arabe / RTL

Non réalisable : l'arabe est masqué (`environment.arabeActif = false`), aucun bouton de bascule ni sur la connexion ni dans la barre de navigation (constaté dans le test : bouton arabe absent, bascule absente). Aucune capture RTL ; les tests RTL de la suite restent ignorés (D-41, D-S3b-2).

## Défauts visuels et de texte relevés

Aucun défaut bloquant. Aucune clé i18n brute, aucun texte coupé, aucun débordement horizontal.

| Id | Gravité | Écran | Défaut |
|---|---|---|---|
| D-C1 | Info | Facture (08) | Le numéro demandé E-0001/2026 est inatteignable sur la pile démo : elle charge déjà E-0001 à E-0006 (S6a). Numéro obtenu E-0007/2026. Pas un bug applicatif ; à savoir pour les démonstrations (seul le cabinet B, sans facture, démarre à E-0001). |
| D-C2 | Faible | Fiche PEC facturée (09, 20), dialogue d'encaissement (11b) | Le panneau garde « Séances facturables (10) » et « Mode essai : la facture SERA une facture d'essai » alors que la facture existe déjà (« facturées » et le présent conviendraient). Boutons « Rouvrir », « Enregistrer l'accord » et « Modifier » toujours proposés sur une PEC facturée alors que « Rouvrir » sera refusé : il vaudrait mieux le désactiver avec l'explication. Même formulation au futur dans le dialogue d'encaissement après un paiement. |
| D-C3 | Faible | Dialogue d'avoir (15b) | Motif manquant : « Champ obligatoire », sans dire lequel ni quoi faire. Proposer « Choisissez un motif d'annulation ». |
| D-C4 | Faible | Mémoire (05), agenda, caisse (13), impayés (14b), facture (08) | Ordre du nom du patient incohérent d'un écran à l'autre : « Fictif Amel » (agenda, mémoire : nom prénom) contre « Amel Fictif » (caisse, impayés, facture, reçu : prénom nom). |
| D-C5 | Faible | Facture (08), avoir (16), annulée (17) | Le filigrane diagonal passe sur les dates de séances et sur le lien « E-0007/2026 » de l'avoir (lisible mais gênant, et illisible à l'impression en noir et blanc probablement). L'avoir porte le filigrane « FACTURE D'ESSAI, SANS VALEUR FISCALE » : « avoir » serait plus exact. |
| D-C6 | Cosmétique | Mémoire (05) | « Mémoire prêt : 10 séance(s) effectuée(s). » : pluriel entre parenthèses, hors du document, texte technique à la place d'une phrase naturelle. |
| D-C7 | Cosmétique | Fiche PEC (04, 20) | Trois blocs rouges de même style (consentement non recueilli, erreur de refus, « 0 séance restante : toute nouvelle séance sera hors accord ») : l'erreur du refus ne se distingue pas d'une simple alerte. « 0 séance restante » en rouge alarmant sur une PEC entièrement consommée (état normal avant facturation). |
| D-C8 | Cosmétique | Agenda (03a, 03b) | Chaque carte empile jusqu'à 7 boutons : une semaine de 5 à 6 cartes par jour dépasse deux écrans. Les cartes « Annulé » proposent encore « Effectué » et « Absent ». |
| D-C9 | Faible | Reçu (12) | Le reçu n'indique ni le cabinet ni la PEC, contrairement au mémoire et à la facture. |
| D-C10 | Faible | Avoir (16) | « Les séances de la facture d'origine sont annulées par cet avoir » : le dialogue (15a) dit « libérées ». « Annulées » laisse croire que les séances sont annulées dans l'agenda alors qu'elles redeviennent facturables. |
| D-C11 | Faible | Agenda (19) | Le message de refus SEANCE_FACTUREE s'affiche en haut de page, sous la barre de navigation : si la carte cliquée est plus bas dans la semaine, il est hors de vue (le bouton ne montre rien d'autre). |
| D-C12 | Faible | Accès secrétaire (22) | Redirection silencieuse vers l'agenda quand la secrétaire ouvre une facture PEC : aucun message « accès réservé au kiné ». |
