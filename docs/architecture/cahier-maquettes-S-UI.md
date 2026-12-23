# Cahier des maquettes M1, M2, M3 (S-UI) : à valider par le CEO sur téléphone avant le code

Version 0.1, 2026-11-24. À réaliser par un dev-frontend (l'architecte ne produit pas les fichiers HTML). Référence : `stories.md` section S-UI (tableau des maquettes), ADR-030 (jetons, composants).

## 1. Format recommandé

Pages HTML statiques, sans framework, sans appel réseau, servies dans `docs/produit/maquettes/` :

- `docs/produit/maquettes/index.html` : trois liens (M1, M2, M3) et un rappel « Données inventées ».
- `m1-agenda.html`, `m2-patient.html`, `m3-facturation.html` : une page par maquette, plusieurs « écrans » empilés verticalement, chacun dans un cadre de 390 px de large (bordure fine, légende au-dessus : « M1.3 Carte en secrétaire »). Ainsi le CEO fait défiler sur son téléphone sans cliquer.
- `maquette.css` : copie VISIBLE des jetons de l'ADR-030 (les mêmes `--kine-*`, mêmes valeurs de départ). Modifier une teinte ici sert à décider les valeurs finales de `_tokens.scss`.
- Aucune dépendance (pas de Material, pas de police web, icônes en SVG inline, une vingtaine de formes). Cadre `max-width: 390px`, `margin-inline: auto`, propriétés logiques uniquement. Chaque page inclut `<meta name="viewport" content="width=device-width, initial-scale=1">`.
- Un petit script facultatif d'une dizaine de lignes bascule `dir="rtl"` pour contrôler le RTL (bouton « Tester RTL », texte français, sans traduction).
- Aucune route Angular : c'est un livrable de conception jetable. Le premier contrôle réel sur téléphone est ensuite la page `/ui` de la tranche 1b (composants vivants).

Pourquoi pas la route `/ui` d'abord : elle n'existe qu'après 1b, alors que M1 doit valider le style et la navigation AVANT 1a. Pourquoi pas des images : pas modifiables, pas de zoom net ni de défilement.

Diffusion sur téléphone sans toucher au cookie `Secure` : ces pages sont statiques et sans session, donc servables en HTTP sur le réseau local (par exemple `python -m http.server` dans `docs/produit/maquettes/`) ou ouvertes depuis un partage de fichiers ; aucune authentification n'est en jeu. Cela ne dispense pas du HTTPS pour la démo de l'application (D3 du plan).

Données (règle commune) : aucune donnée réelle, aucune copie des captures. Noms de fantaisie, e-mails `@example.test`, montants ronds et plausibles mais fictifs. Jeu de personnes à réutiliser dans les trois maquettes :

| Rôle | Nom inventé |
|---|---|
| Kiné (praticien) | Dr Léa Marchetti |
| Secrétaire | Samir Valdès |
| Patients | Camille Aubrac, Noé Delorme, Inès Fontaine, Basile Orsini |
| Cabinet | Cabinet Horizon (fictif) |

Date des maquettes : « jeudi 26 novembre » (fictif). Heures : 09:00, 09:45, 11:00.

## 2. Règles de dessin communes

- Largeur 390 px, hauteur d'écran 844 px (le cadre est plus haut que l'écran si le contenu défile ; marquer par un trait le pli à 844 px).
- Cibles tactiles >= 48 px de haut ; texte courant 16 px ; texte secondaire 14 px ; titre de page 24 px.
- Un seul bouton principal (plein) par carte ; les autres en contour. Libellé du bouton = verbe d'action.
- Statut = mot + icône + nuance (5 nuances, jetons de l'ADR-030). Aucune information portée par la couleur seule.
- Barre basse fixe (64 px + zone de sécurité), onglets : Agenda, Patients, Caisse, Plus ; l'onglet actif a un trait en haut et le mot en gras.
- Bandeau « DONNÉES FICTIVES » : 28 px, nuance Attention, texte centré, visible en haut de chaque écran.
- Pour chaque écran, une ligne de légende « Ce que le CEO valide » reprend la grille de la section 6.

## 3. M1 : Agenda mobile (bloque 1a et 2)

Page `m1-agenda.html`. Rôle par défaut : kiné (Dr Léa Marchetti), sauf indication.

- **M1.1 Agenda, vue Jour, kiné** (390 x 844). En haut : bandeau fictif ; barre fine « Cabinet Horizon · Léa Marchetti » ; titre « Agenda » ; sélecteur de jour (flèches, « jeu. 26 nov. », bouton « Aujourd'hui ») ; bascule « Jour | Semaine » (Jour actif). Trois cartes (hauteur cible <= 220 px chacune) :
  1. 09:00, 30 min, « Camille Aubrac », badge « Prévue » (Neutre, icône horloge), pastille de PEC « PEC en cours » ; bouton principal plein « Marquer comme faite » ; sous « Autres actions » replié ; ligne secondaire de 5 boutons-contour compacts visibles (Absent, Annulé, Déplacer, Durée, Détacher de la PEC) dans la variante « dépliée » (M1.2).
  2. 09:45, 30 min, « Noé Delorme », badge « Faite, à encaisser » (En cours, icône pièce) ; bouton principal « Encaisser » ; « Autres actions ».
  3. 11:00, 45 min, « Inès Fontaine », badge « Annulée » (Neutre, atténuée, nom barré) ; bouton principal « Replanifier » ; « Autres actions ».
  Barre basse : Agenda actif.
- **M1.2 Carte dépliée** : la carte 1 avec « Autres actions » ouvert : montre l'espace pris (cible : <= 220 px replié, <= 330 px déplié). Zone de test : le CEO touche du pouce « Marquer comme faite » sans erreur.
- **M1.3 Même carte en secrétaire (Samir Valdès)** : une séance « Faite, hors accord CNAM » (Attention) pour « Basile Orsini » ; à la place du bouton : texte « À faire par le kiné : valider la séance au-delà de l'accord » ; barre basse : Agenda, Patients, Caisse, Plus.
- **M1.4 Feuille « Plus » ouverte, kiné** : feuille qui monte du bas ; entrées Impayés, Utilisateurs, Journal d'accès, Paramètres, Aide, Déconnexion (48 px chacune, icône + mot) ; fond de page assombri. **M1.5 Feuille « Plus », secrétaire** : Impayés, Aide, Déconnexion seulement.
- **M1.6 Vue Semaine à 390 px** : grille d'une semaine avec défilement horizontal DANS le cadre (pas de la page), en-têtes de jours collants ; montrer comment 3 séances apparaissent compactes (heure + prénom nom + badge court). But : décider si la vue Semaine est supportable sur téléphone ou si elle reste réservée au bureau.
- **M1.7 Accueil** (route `/accueil`) : « Bonjour Léa », « jeudi 26 novembre », liste de 3 séances du jour (heure, « Prénom Nom », badge en mots, lien « Voir dans l'agenda »), raccourcis « Nouveau patient » (principal), « Agenda », « Caisse » ; variante secrétaire : « Bonjour Samir », séances, raccourcis Nouveau patient, Caisse ; variante « aucune séance » : texte « Aucune séance aujourd'hui. Planifiez-en une depuis l'agenda. » + bouton « Planifier une séance ».
- **M1.8 Connexion** (390 x 844) : une colonne, libellés visibles au-dessus des champs, bouton 48 px, message d'erreur sous le formulaire en trois parties (« Identifiants incorrects ou compte temporairement bloqué. / Vérifiez l'e-mail et le mot de passe ; après 5 essais le compte est bloqué 15 minutes. / Si le blocage dure, demandez au kiné. »).

Ce que le CEO valide : style sobre (couleurs et nuances), barre basse, hauteur des cartes, lisibilité au pouce, libellés de statuts, vue Semaine mobile (garder ou non), accueil utile ou non (décision D2).

## 4. M2 : Fiche patient avec « Prochaine action » (bloque 1b, 2, 4a)

Page `m2-patient.html`.

- **M2.1 Fiche de « Camille Aubrac », consentement non recueilli** (kiné) : en-tête avec « Camille Aubrac » (ordre Prénom Nom), badge « Consentement : non recueilli » (Attention, icône alerte), liste « Prises en charge : aucune » ; UN bouton principal « Recueillir le consentement » ; boutons secondaires compacts (Modifier, Archiver) ; sous l'en-tête : rubriques repliables (Coordonnées, Séances, Prises en charge).
- **M2.2 Même patient, consentement recueilli, PEC confirmée** : badge « Consentement recueilli » (Succès) ; carte PEC « PEC en cours » : badges « Accord reçu » (Succès) et « Confirmée (validée par le cabinet) » (Succès) ; compteurs « 6 séances faites sur 10 » ; compteur « 4 séances restantes » (Neutre) ; bouton principal « Planifier une série » (aucune série) ; ligne « Autres actions ». Variante « 0 séance restante » en nuance Attention (jamais rouge).
- **M2.3 Variante secrétaire** : même fiche ; à la place de « Créer la prise en charge » le texte « À faire par le kiné : créer la prise en charge » ; boutons Modifier et « Planifier une série » selon droits.
- **M2.4 Liste des patients vide** (nouveau cabinet) : titre « Patients », champ de recherche, état vide : illustration sobre (forme géométrique, pas de visage), « Vous n'avez pas encore de patient. » « Ajoutez votre premier patient pour planifier des séances et suivre son dossier. » bouton principal « Ajouter un patient » ; variante secrétaire identique (elle peut écrire un patient). Variante « Impayés vides » : « Aucun impayé » ton positif sans bouton.
- **M2.5 Liste de patients en cartes** : 4 cartes (« Prénom Nom », prochaine séance, badge PEC) avec recherche en tête ; un tap ouvre la fiche.
- **M2.6 Aide contextuelle « PEC » ouverte** : feuille depuis le bas : titre « PEC : prise en charge CNAM », texte de 60 mots maximum (inventé : « Une PEC est l'accord de la CNAM pour un nombre de séances prescrit à un patient. Tant que l'accord n'est pas reçu, vous pouvez soigner mais pas facturer la CNAM. »), bouton « Fermer » ; icône d'aide « ? » visible à côté du terme sur la fiche ; indiquer l'ordre de lecture clavier et la fermeture par Échap.
- **M2.7 Checklist « Premiers pas »** (carte en haut de l'accueil d'un nouveau cabinet, kiné) : « 0 sur 5 » ; cinq lignes avec case (vide/pleine : mot « fait » en plus), chacune un lien ; bouton « Masquer » ; variante « 1 sur 5 » ; variante secrétaire (tarif manquant : « Demandez au kiné de renseigner le tarif par défaut dans les paramètres », sans lien).

Ce que le CEO valide : un seul bouton principal, ordre « Prénom Nom », glossaire (« PEC », « Accord reçu », « Confirmée (validée par le cabinet) », « Faite, hors accord CNAM »), ton des états vides et de l'aide, utilité de la checklist (QO-76).

## 5. M3 : Parcours de facturation (bloque 3a et 3b)

Page `m3-facturation.html`.

- **M3.1 Fiche PEC avec stepper à 4 étapes** (kiné), cinq cas empilés (même cadre de 390 px, version verticale compacte) :
  1. Brouillon : Dossier (en cours), Accord CNAM (à venir), Séances faites (à venir), Facture CNAM (à venir) ; bouton « Confirmer ».
  2. Accord en attente : Dossier (fait), Accord CNAM (en attente, texte « Réponse de la CNAM attendue »), pas de bouton principal ; texte neutre.
  3. Prête à facturer : trois étapes faites, Séances faites « 10 sur 10 » (fait), Facture CNAM (en cours) ; bouton « Voir l'aperçu et générer la facture ».
  4. Facturée : quatre étapes faites ; bouton « Imprimer la facture » ; mention « Facture d'essai » si mode essai.
  5. Accord refusé : Accord CNAM (erreur, icône croix), bouton « Corriger l'accord si le refus est une erreur » ; trois blocs hiérarchisés : consentement non recueilli (Attention), accord refusé avec déblocage (Erreur), « 0 séance restante » (Neutre).
  Montrer en outre le stepper en version horizontale à 768 px pour le comparatif (une capture à côté, hors téléphone).
- **M3.2 Aperçu de facturation** : liste « Séances facturées » (6), puis « Séances non facturées » : « Séance du 12 nov. : au-delà de l'accord (la CNAM ne la paie pas ; le patient la règle) », « Séance du 14 nov. : encaissée hors CNAM » ; totaux fictifs ; bouton principal « Générer la facture CNAM » ; cas bloqué : message de déblocage « Impossible de générer : l'accord est en attente. / Enregistrez la réponse de la CNAM dans la fiche de la PEC. / À faire par le kiné. » avec lien.
- **M3.3 Dialogue d'avoir (geste irréversible)** : plein écran à 390 px ; titre « Annuler la facture par un avoir » ; phrase « Un avoir annule la facture n° E-0001/2026. Les 6 séances sont libérées et redeviennent facturables. Cette annulation ne se défait pas. Seul le kiné peut en émettre un. » ; champ « Motif d'annulation » obligatoire (liste) avec message « Choisissez un motif d'annulation » ; boutons « Annuler la facture par un avoir » (principal) et « Retour » ; état « motif manquant » montré.
- **M3.4 Message de déblocage, séance facturée** : en kiné : « Cette séance est sur une facture. / Annulez la facture par un avoir, puis modifiez la séance. / Vous pouvez le faire : [Ouvrir la facture] » ; en secrétaire : « Cette séance est sur une facture. / Demandez au kiné d'annuler la facture par un avoir, puis modifiez la séance. / À faire par le kiné. » (aucun bouton) ; variante « sans issue » : « Cette PEC est déposée ou remboursée : elle ne peut plus être modifiée. Aucune correction n'est possible pour l'instant. » ; bloc DANS la carte de la séance, avec détail replié « Détails pour le support : SEANCE_FACTUREE ».
- **M3.5 Stepper d'encaissement à 3 étapes** : « Séance faite », « Payée », « Document remis » ; cas : reste à payer (bouton « Encaisser le reste »), payée avec facture (« Remettre la facture »), payée avec PEC (« Imprimer le reçu »), abandonné (« Encaissement abandonné », « Rouvrir »), reste à charge 0 (« Rien à payer par le patient », Neutre, sans bouton de paiement). Dialogue d'encaissement plein écran avec clavier numérique (montant en DT, 3 décimales fictives « 11,500 »).
- **M3.6 Variante secrétaire en lecture** de M3.1 : même stepper, texte « À faire par le kiné : confirmer la prise en charge » à la place du bouton.

Ce que le CEO valide : stepper (vertical compact à 390 px, lisible ?), hiérarchie des alertes, messages de déblocage (kiné et secrétaire), formulation des gestes irréversibles, présence du mot « libérées » à la place de « annulées ».

## 6. Grille de validation (à remplir par le CEO, puis par la sœur sur téléphone)

Pour chaque écran : (1) lisible au pouce sans zoom ? (2) je comprends le bouton principal sans lire le reste ? (3) les mots sont-ils ceux que j'emploie (PEC, séance, hors accord, Faite, Prévue) ? (4) la couleur seule ne porte rien d'important ? (5) rien ne déborde sur le côté ? Sortie : un fichier `docs/produit/maquettes/retours.md` (une ligne par écran : OK / à changer + remarque). Les retours sur les mots alimentent QO-69, QO-76, QO-77 et le glossaire (un seul fichier à corriger).

## 7. Critères de livraison des maquettes

- Les trois pages s'ouvrent sur un téléphone sans défilement horizontal de la page.
- Aucune donnée réelle (revue par un second regard avant diffusion à la sœur).
- Les valeurs de teinte de `maquette.css` sont reportées dans `_tokens.scss` après décision ; le test de contraste de la tranche 1a les valide.
- Le CEO a répondu à D1 (plan, section 12) avant le début du code de la tranche concernée.
