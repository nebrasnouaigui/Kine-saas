# Flux de travail observé dans Kine PRO (kinepro.tn)

Date : 2026-11-15. Source des observations : captures d'écran du fondateur (non publiques, non copiées ici).
Légende : [O] observé sur capture, [D] déduit, [H] à valider avec la sœur kiné, [S] source publique avec lien.

Règle de ce document : AUCUNE donnée réelle (patients, n° d'assuré, codes PEC, n° de facture, identifiant prestataire, contenu du fichier Freed). Seulement structure, champs, statuts et exemples entièrement fictifs.

## Résumé (5 lignes)
1. Le flux Kine PRO est : Patient -> Prestation (plan de traitement) -> PEC (dossier de prise en charge CNAM, avec facture) -> Déclaration CNAM (regroupe des factures) -> fichier « Freed » -> dépôt -> remboursement [O].
2. Le n° d'affiliation CNAM vit sur le dossier PEC, pas sur la fiche patient [O] : impact direct sur S2/S4. Aucun consentement n'est visible sur la fiche patient [O].
3. La facture contient une « taxe » qui, par calcul, serait une TVA de 7 % incluse dans le TTC [D] ; aucune source publique tunisienne trouvée, à faire valider par un comptable.
4. Le fichier Freed est un texte à largeur fixe (en-tête + une ligne par facture) [O] ; son découpage est inféré [D] et son statut de format officiel CNAM est une hypothèse [H]. Aucune spécification publique trouvée [S : absence de résultat].
5. Le module CNAM est le minimum attendu : sans déclaration + fichier, pas de parité avec Kine PRO.

Renvoi (2026-11-15) : le référentiel des bureaux CNAM (code à 2 chiffres, nom, code postal ; 57 bureaux) tiré d'un export de Kine PRO est consigné dans [ref-bureaux-cnam](ref-bureaux-cnam.md), avec ses anomalies et son recoupement avec les codes de bureau vus dans des fichiers de déclaration. Il confirme que le bureau d'une PEC et le bureau d'en-tête d'une déclaration sont des codes de cette même liste.

## 1. Patient [O]
Formulaire générique :
- Identité : nom (champ unique), photo, étiquettes, sexe, date de naissance, CIN/passeport, fonction (profession).
- Coordonnées : adresse (pays = Tunisie par défaut), portable, courriel.
- Onglets : Assurance (champ « Qualité » : assuré / ayant droit), Contact, Détails, Prise de notes, Notes internes.
- Compteurs sur la fiche : prestations, PEC, bilans, montant non payé.
- Aucun consentement visible. [O] (à confirmer qu'il n'existe pas ailleurs [H])
- Le n° d'affiliation n'est pas sur la fiche patient mais sur le dossier PEC [O]. [D] Un même patient peut donc avoir un n° différent selon la PEC (ex. assuré vs ayant droit rattaché à un autre assuré). [H] question 8 de la section C de questions-terrain.md.

Exemple fictif : « Patient Test A », femme, née 01/01/1980, CIN fictive 00000000, Tunis, qualité = ayant droit.

## 2. Prestation (plan de traitement) [O]
- Champs : patient, type de prestation, date début, date fin, responsable (praticien), « Type » = « Offre » par défaut (sens inconnu [H]).
- Statuts : Brouillon -> En cours -> Terminée. [H] Qui/quoi déclenche « Terminée » ?
- Boutons : « Générer le numéro de facture », « Créer un nouveau bilan ».
- Bloc financier : facture, nombre de séances, durée totale, montant payé, reste à payer, état de facturation, montant des taxes.
- Onglets : Séances (durée, prix unitaire, nombre programmé / affecté / réalisé), Calendrier, Règlements, Autre information.
- [D] La prestation est le conteneur « clinique + financier » ; la PEC est le conteneur « CNAM ». Action « Créer prestation » depuis la PEC [O] suggère PEC -> prestation (1 PEC -> 1 prestation ?) [H].
- [D] « Programmé / affecté / réalisé » ressemble à S3 (planifié) / lien rendez-vous / S4 (fait). À valider [H].

Exemple fictif : prestation « Rééducation lombaire », 10 séances de 30 min, 11,500 DT l'unité, responsable « Praticien 1 », statut En cours, 4 réalisées.

## 3. PEC : prise en charge CNAM [O]
- Code : forme bureau/année/n° d'ordre (ex. fictif `99/2026/0001`).
- Champs : type ; qualité (assuré / conjoint) ; racine et clé du n° d'affiliation (deux champs) ; bureau CNAM ; année ; n° d'ordre ; nom de l'assuré ; date de remboursement.
- Le bureau CNAM est un code à 2 chiffres tiré d'une liste de bureaux (57 observés : [ref-bureaux-cnam](ref-bureaux-cnam.md)) [O] ; le code PEC contient le bureau de l'assuré [O].
- Facturation : numéro de facture (numérotation par année), date facture, prix unitaire (11,5 DT sur l'exemple), montant CNAM, taxes, total.
- Séances : nombre de séances, date première/dernière séance, fréquence (ex. 3/semaine avec jours cochés).
- Statuts : Brouillon -> Confirmée -> Déposée -> Remboursée.
- Actions : « Est remboursée », « Créer prestation », « Imprimer facture », « Imprimer mémoires de séances ».
- Menus : PEC, PEC (Admin), « Import Qr code », Déclaration CNAM.
- Volume : environ 140 dossiers sur l'exemple, presque tous « Déposée » [O]. [D] Les dossiers restent longtemps en « Déposée » : cohérent avec les retards de paiement CNAM ([La Presse via AllAfrica, 2026](https://fr.allafrica.com/stories/202605170020.html) [S]).
- « Import Qr code » [O] : [H] probablement lecture du QR de l'accord/carnet CNAM pour pré-remplir ; contenu du QR inconnu, aucune spécification publique trouvée.
- [D] « qualité » apparaît à deux endroits (patient : assuré/ayant droit ; PEC : assuré/conjoint) : listes de valeurs différentes [O] ; à clarifier [H].
- [D] Le tarif 11,5 DT/séance est cohérent avec les 11 DT retenus dans stories.md (S4) ; à aligner [H].

Exemple fictif : PEC `99/2026/0001`, type « Kiné », qualité assuré, affiliation racine `00000000` clé `00`, bureau 99, 10 séances, 3/semaine (lun-mer-ven), facture 2026/0001, prix unitaire 11,500, statut Confirmée.

## 4. TVA [D, non sourcée]
Par calcul, la « taxe » serait une TVA de 7 % incluse dans le TTC : HT = TTC / 1,07, TVA = TTC - HT.
- Vérification sur les exemples observés : 138,000 = 128,972 HT + 9,028 TVA (138/1,07 = 128,972) ; 172,500 = 161,215 + 11,285 (172,5/1,07 = 161,215).
- [H] À faire valider par un comptable : ne pas présenter comme règle sourcée. Point notable : en France les actes de kiné pris en charge sont exonérés de TVA ([BOFiP](https://bofip.impots.gouv.fr/bofip/1139-PGP.html/identifiant=BOI-TVA-CHAMP-30-10-20-10-20230208) [S France, pas Tunisie]). Pour la Tunisie, la recherche n'a trouvé AUCUNE source publique sur le régime TVA des actes de kinésithérapie [S : absence de résultat] ; le Code de la TVA tunisien et la DGI sont à consulter [H, non fait].
- [H] Questions : le kiné est-il assujetti ? la TVA est-elle facturée à la CNAM et/ou au patient ? Peut-on la déduire ?

## 5. Déclaration CNAM [O]
- Regroupe des factures (4 sur l'exemple), par bureau et par année.
- Code : DEC/mois/année/n° (ex. fictif `DEC/03/2026/001`).
- Résumé : total HT, TVA, TTC.
- Lignes par dossier : code PEC, type, facture, date facture, première/dernière séance, nombre de séances, fréquence, total.
- Statuts : Brouillon -> Confirmée -> Déposée -> Terminée.
- Actions : Déposer, Imprimer déclaration, Imprimer les factures, Imprimer les mémoires de séances, « Générer fichier Freed ».
- Question ouverte : pourquoi le bureau de la déclaration diffère parfois de celui du code PEC [O] (voir questions-terrain.md). [D] Hypothèses : bureau de dépôt vs bureau de rattachement de l'assuré ; erreur de saisie ; déclaration regroupant plusieurs bureaux [H]. Le recoupement de [ref-bureaux-cnam](ref-bureaux-cnam.md) va dans le sens « bureau d'en-tête = bureau de dépôt, bureau de ligne = bureau de l'assuré » mais ne le prouve pas (QO-31 reste ouverte).
- [D] Statuts PEC et déclaration sont liés : déposer une déclaration passe ses PEC à « Déposée » ; « Terminée » = toutes remboursées ? [H]

Exemple fictif : déclaration `DEC/03/2026/001`, bureau 99, 2026, 4 factures, TTC 400,000 (HT 373,832, TVA 26,168 ; calcul à 7 %), statut Brouillon.

## 6. Fichier « Freed » (structure seulement) [O/D/H]
- Fichier texte à largeur fixe. Ligne d'en-tête (type 1) : année, n° de déclaration, identifiant prestataire, nombre de factures, total TTC. Puis une ligne par facture (type 2) : n° de facture, bureau, référence dossier, n° d'assuré, fréquence, nombre de séances, dates au format aaaammjj (CORRIGÉ : une première lecture disait jjmmaaaa, c'était faux ; vérifié en comparant avec les dates affichées à l'écran et sur un 2e fichier), montants en millimes sur 10 chiffres (TTC, HT, HT, TVA). Sur un 2e fichier [D] : le n° d'assuré fait 12 chiffres, la fréquence 3 chiffres, le nombre de séances 3 chiffres ; le total de l'en-tête égale la somme des TTC des lignes (l'en-tête paraît en centimes, les lignes en millimes) ; les n° de facture se suivent sur l'année à travers les déclarations (ex. la 3e déclaration commence à la facture n° 12).
- Le découpage exact des champs est une INFÉRENCE [D] ; plusieurs champs restent inexpliqués (ex. le HT apparaît deux fois, sens du doublon inconnu). Que ce soit le format officiel CNAM est une hypothèse [H] : il peut s'agir d'un format propre à l'éditeur ou d'un format d'import CNAM.
- Montants en millimes : 1 DT = 1000 millimes ; 11,500 DT = `0000011500` (10 chiffres, zéros à gauche).
- Illustration fictive (positions NON garanties, valeurs inventées, séparées par des espaces pour la lisibilité ; le vrai fichier n'a pas de séparateurs) :

```
1 | 2026 | 001 | <id prestataire> | 001 | 0000115000
2 | 2026/0001 | 99 | <réf dossier> | <n° assuré> | 3/sem | 010 | 20261207 | 20261218 | 0000115000 | 0000107477 | 0000107477 | 0000007523
```
  (Exemple : 1 facture de 10 séances x 11,500 = 115,000 DT TTC, HT 107,477, TVA 7,523 ; l'en-tête reprend donc 1 facture et 115,000 de total.) Cette ligne est une illustration pédagogique, pas une trame réelle.
- Implication produit : à ce stade on ne peut PAS développer un export compatible sans la spécification officielle ou un fichier de référence anonymisé fourni par la sœur/la CNAM [H].

## 7. Recherche web : spécification publique CNAM
Recherches faites le 2026-11-15 (FR, AR, EN). Résultat : AUCUNE documentation publique trouvée sur le format du fichier de déclaration/facturation des prestataires de la CNAM tunisienne, ni sur le nom « Freed » (ou « فريد »). [S : absence de résultat]
Ce qui existe publiquement :
| Fait | Source |
|---|---|
| Plateforme « E-CNAM » : lancée fin 2021, effective mars 2022, permet aux prestataires de transférer électroniquement leurs factures et suivre les registres de patients | [L'Économiste Maghrébin, 2022](https://www.leconomistemaghrebin.com/2022/11/15/appel-a-acceder-a-la-plateforme-e-cnam-pour-beneficier-des-differents-services-proposes-cnam/) [S, via résumé de recherche ; à relire en direct] |
| Juillet 2026 : une nouvelle plateforme numérique E-CNAM remplace l'ancien espace web de suivi des dossiers des prestataires ; transfert de comptes promis | [AllAfrica, juillet 2026](https://fr.allafrica.com/stories/202607100491.html) [S] |
| Pharmaciens : dénonciation de la fermeture de l'ancienne plateforme sans période de transition | [Business News, 2025](https://businessnews.com.tn/2025/10/06/le-syndicat-des-pharmaciens-dofficine-denonce-des-irregularites-dans-les-reglements-de-la-cnam/1366519/) [S] |
| Retards de paiement CNAM aux kinés (2026) | [AllAfrica](https://fr.allafrica.com/stories/202605170020.html) [S] |
| Procédure CNAM de prise en charge des frais de soins (assurés) | [idaraty.tn](https://idaraty.tn/fr/procedures/prise-en-charge-des-frais-de-soins-cnam) [S, non analysée en détail] |
Ce qui n'a PAS été trouvé : spécification du fichier, portail de dépôt exact des kinés, procédure de dépôt des factures de kiné aux bureaux, convention sectorielle des kinés (texte), taux de TVA applicable, lien « Freed »/E-CNAM. Les résultats techniques vus (XSD, fichiers de facturation de kinés) concernent le Luxembourg ([CNS Luxembourg](https://cns.public.lu/en/professionnels-sante/publications/documentations/kinesitherapeutes/fichier-facturation.html)) et ne s'appliquent PAS à la Tunisie ; seulement une inspiration de structure.
Pistes [H, non faites] : site officiel cnam.nat.tn, syndicat des kinés (SNMKT ? nom à vérifier), convention sectorielle au JORT, demande directe à la CNAM, fichier de référence anonymisé de la sœur.

## 8. Synthèse du flux (modèle conceptuel déduit [D])
Patient 1-n Prestation ; Prestation 0..1-1 PEC [H] ; PEC n-1 Déclaration ; Déclaration -> fichier Freed -> dépôt -> remboursement -> PEC « Remboursée ». Facture portée par la PEC (numéro par année) et générée aussi depuis la prestation [O]. Multi-praticiens : champ « responsable » sur la prestation [O].
