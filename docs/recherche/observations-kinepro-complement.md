# Observations complémentaires sur Kine PRO (captures du CEO, 2026-11-15)

Source : captures d'écran de l'instance d'un cabinet utilisant Kine PRO, fournies par le CEO. Étiquettes : [O] observé, [D] déduit, [H] à valider avec la sœur kiné.
Aucune donnée de patient, aucune donnée personnelle ni bancaire du cabinet n'est consignée ici (les captures en contenaient : elles ne sont pas conservées dans le dépôt).

Complète `flux-kinepro.md`. Les impacts sont à reprendre par le product-owner et l'architecte lors de leur prochaine passe.

## 1. Dossier PEC : séances rétroactives et qualité
- [O] La première séance précède la date d'édition du document de PEC (environ 3 à 4 semaines d'écart sur deux dossiers observés). [D] Le kiné soigne avant que le dossier soit édité : S4 doit accepter des séances rattachées APRÈS COUP à une PEC, sans les signaler « hors accord » (impact sur l'alerte et la règle « séance hors accord facturée plein tarif » de S6a). [H] Existe-t-il une limite de rétroactivité ?
- [O] « Qualité » prend au moins les valeurs « Assuré lui-même » et « Conjoint(e) ». [H] Liste complète à obtenir (enfant, ascendant ?).
- [O] N° d'assuré = 12 chiffres : « 00 » + racine (8 chiffres) + clé (2 chiffres, zéro à gauche). [D] Confirme QO-32.
- [D] Code de déclaration `DEC/mois/année/n°` : le n° est une séquence ANNUELLE (1re déclaration de 2025 en avril, 2e de 2026 en juin) ; mois = mois de création. Toutes les factures d'une déclaration portent la date de création de la déclaration.

## 2. Catalogue d'actes (Configuration > Séances)
- [O] Un catalogue d'actes avec : code, nom, description, prix hors taxe, taxe, case « Remboursable CNAM », montant « PEC CNAM », durée. Une dizaine d'actes : soins non CNAM de bien-être (sport, palper-rouler, couvertures chauffantes, pressothérapie, massage manuel), forfaits combinés (1h30 à 2h), et l'acte « Kinésithérapie » de code 71, 30 minutes.
- [D] Le code constant `71` des lignes du fichier de déclaration est très probablement le CODE DE L'ACTE de kinésithérapie (répond à QO-27, à confirmer).
- [D] Le cabinet vend aussi des actes NON CNAM : explique les patients hors CNAM et impose PLUSIEURS TARIFS par acte (le plan S6a prévoit un seul tarif par défaut) ; la durée dépend de l'acte (conforte S3, durée variable) : piste d'un catalogue d'actes du cabinet (code, nom, durée par défaut, prix, remboursable ou non).
- [H] Sens de la colonne « Tax » (valeur fixe de 6,000 pour tous les actes, ni 7 % ni 19 %) : pourcentage, montant fixe, timbre ? Le prix hors taxe de l'acte 71 ne correspond pas aux 11,5 DT TTC des PEC : le tarif CNAM est réglé ailleurs.

## 3. Fiche du cabinet et menus de configuration
- [O] Onglets du cabinet : informations générales (dont compte bancaire avec option « afficher sur les rapports »), fiche centre, « Paiements KinPRO » (probablement la facturation de l'abonnement de l'éditeur), configuration, « Actes prise en charge ATMP ».
- [H] Un autre type de prise en charge existe : ATMP (accidents du travail et maladies professionnelles). À clarifier : fréquence, flux, payeur.
- [O] Menus : Centre, Séances, Prestations, Bureau CNAM (référentiel, voir `ref-bureaux-cnam.md`), Ressources (Humaines, Équipement, Salles, JOURS FÉRIÉS), Bilan (Bilan, Pages, Questions, Labels, User Input Lines), Comptabilité (Méthodes de paiements).
- Impacts : S3 doit pouvoir sauter les jours fériés dans une série ; S6a a besoin de méthodes de paiement (espèces, chèque, virement, etc.) ; salles et équipements sont des ressources possibles de l'agenda (hors MVP).

## 4. Bilans (Bilan > Pages, Questions)
- [O] Plateforme : Odoo (module de sondages). L'instance contient des restes de données de démonstration de ce module (formulaires d'évaluation d'employés, en anglais) sans rapport avec la kinésithérapie : instance non nettoyée.
- [O] Le bilan « Abdomen » : 4 pages (grossesse ; facteurs de risques concomitants ; examen musculaire ; incapacités), environ 30 questions. Types de question : nombre (avec unité : cm, secondes, score 0 à 5, parfois une norme indiquée dans le libellé), choix unique, choix multiples, texte long. Chaque page se termine par deux zones de texte : « Commentaires » et « Notes personnelles ». Tous les champs sont obligatoires (défaut ergonomique probable). Un type « matrice » n'existe que dans les formulaires de démonstration.
- [D] Spécialité probable : rééducation abdominale et périnéale (souvent post-partum). Les questions précises sont du contenu clinique rédigé par le cabinet ou l'éditeur : ne PAS les recopier ; les modèles de bilan de notre S5 devront être conçus avec la sœur.
- Impacts S5 (hors MVP, voir PRD) : un modèle de bilan par région ou pathologie = pages de questions typées (nombre avec unité et valeur de référence, choix unique, choix multiples, texte long, obligatoire ou non) ; deux notes distinctes (partageable / privée du kiné) ; les mesures numériques répétées dans le temps permettent un graphique d'évolution (piste de différenciation). Les réponses sont des données de santé très sensibles : chiffrement de champ avec AAD (ADR-021), avis juridique avant donnée réelle.

## 5. Questions à ajouter au message de la sœur
- Quand tu commences les séances avant d'avoir le papier de la PEC, comment tu les rattaches ensuite au dossier ? Il y a une limite de rétroactivité ?
- Liste des valeurs de « Qualité » (assuré, conjoint, enfant, ascendant, autre).
- Le code 71 dans le fichier, c'est le code de l'acte de kinésithérapie ? Que veut dire la colonne « Tax » du catalogue d'actes ?
- Tu fais aussi des PEC pour accident du travail (ATMP) ?
- Tes bilans par région : combien de modèles, lequel utilises-tu le plus, les champs obligatoires te gênent-ils ? Tu fais surtout de la rééducation abdominale ou périnéale ?
- Les jours fériés : tu les saisis à la main dans l'agenda ?
