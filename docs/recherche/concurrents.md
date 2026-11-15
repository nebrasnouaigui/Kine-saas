# Concurrents et solutions existantes (kinés, Tunisie / Maghreb / international)

Date de la recherche : 2026-11-15 (mise à jour : ajout Kine PRO, puis fonctionnalités réelles observées). Légende : [S] = sourcé, [H] = hypothèse à vérifier, [O] = observé sur capture, [D] = déduit.

## Résumé (5 lignes)
1. CORRECTION : il existe au moins un logiciel kiné tunisien, Kine PRO (instances `<cabinet>.kinepro.tn`), vu sur des captures du fondateur [O, non publiques]. La précédente affirmation « aucun logiciel tunisien » était fausse.
2. Aucune information publique exploitable sur Kine PRO : le site kinepro.tn renvoie une erreur « certificat expiré » (non contourné). Éditeur, prix, hébergement, clients : inconnus.
3. Les captures montrent un vrai flux CNAM : Patient -> Prestation -> PEC (avec facture) -> Déclaration CNAM -> fichier « Freed » -> dépôt -> remboursement. Le module CNAM est donc la parité minimale, pas un différenciateur. Détail : [flux-kinepro](flux-kinepro.md).
4. Les références françaises (Doctolib, Maiia, Kinépratik, Topaze) restent utiles pour l'ergonomie, pas pour SESAM-Vitale.
5. Priorité : obtenir de la sœur ses retours (questions-terrain.md sections B et C) et un fichier de référence anonymisé avant de figer S7.

## 0. Kine PRO (kinepro.tn)

### Fonctionnalités réellement observées [O] (détail : [flux-kinepro](flux-kinepro.md))
| Domaine | Observé |
|---|---|
| Menus | Messagerie, CNAM, Prestations, Ressources humaines, Suivi d'activité, Configuration ; agenda, groupes |
| Patient | Formulaire générique (nom unique, photo, étiquettes, CIN/passeport, adresse, pays Tunisie par défaut, fonction) ; onglets Assurance, Contact, Détails, Prise de notes, Notes internes ; compteurs prestations/PEC/bilans/impayé ; pas de consentement visible |
| Prestation | Plan de traitement : dates, responsable (praticien), statuts Brouillon/En cours/Terminée, génération du n° de facture, création de bilan, séances programmées/affectées/réalisées, règlements, reste à payer, taxes |
| PEC (CNAM) | Code bureau/année/n°, n° d'affiliation (racine + clé) sur le dossier, facture numérotée par année, montant CNAM, taxes, fréquence avec jours cochés ; statuts Brouillon/Confirmée/Déposée/Remboursée ; impression facture et mémoires de séances ; « Import Qr code » |
| Déclaration CNAM | Regroupe des factures par bureau et année, résumé HT/TVA/TTC, statuts Brouillon/Confirmée/Déposée/Terminée, impressions, « Générer fichier Freed » |
| Volume | ~140 PEC sur une instance d'exemple, presque toutes « Déposée » |
Conclusion [D] : outil complet côté administratif CNAM et facturation, orienté cabinet/centre multi-praticiens (responsable, RH, suivi d'activité).

### Points faibles probables [H, à valider avec la sœur]
- Pas de consentement ni de gestion fine des droits visibles sur la fiche patient [O] ; sécurité/INPDP non documentée publiquement.
- Complexité (ERP) : Brouillon -> Confirmée -> Déposée -> Terminée sur trois objets (prestation, PEC, déclaration), champs au sens obscur (« Type = Offre »).
- Bureau de déclaration différent du bureau du code PEC sans explication visible [O].
- Mobile, arabe/RTL, rappels SMS/WhatsApp : inconnus.

### Ce qu'on sait d'autre
| Fait | Statut |
|---|---|
| Instances de type `<cabinet>.kinepro.tn`, logo « Kine PRO », interface en français | [O] captures du fondateur |
| Interface ressemblant à Odoo (multi-instances par sous-domaine) | [H] déduction visuelle ; non confirmé ; hébergement chez l'éditeur probable [H] |
| Probablement l'outil utilisé par la sœur | [H] non confirmé |

### Ce qu'on n'a PAS pu établir
- Éditeur, équipe, société : inconnu. `https://kinepro.tn` et `http://www.kinepro.tn` ont échoué avec « certificate has expired » (non contourné).
- Recherches web : aucun résultat pertinent (le moteur renvoie Kinepolis et des logiciels français).
- Prix, hébergement, sécurité, conformité INPDP, avis, clients, essai, mobile, arabe : aucune donnée publique.
- Homonymes SANS rapport : kine-pro.com (boutique française), la formation « Kiné Pro » ([Kiné Formations](https://www.kine-formations.com/kine-pro-du-raisonnement-clinique-aux-traitements-logiques-en-kinesitherapie)), « CENTRE KINE PRO », cabinet de rééducation à Tunis ([Ween.tn](https://ween.tn/fiche/centre-kine-pro)) [H : lien possible avec l'éditeur, à vérifier].

### Pistes pour combler les trous (hors connexion à une instance privée)
1. Demander à la sœur : éditeur, contrat, prix, support, factures (questions-terrain.md section B).
2. Mentions légales / whois de kinepro.tn (registre ati.tn) et registre du commerce [H, non fait].
3. Pages Facebook/LinkedIn de l'éditeur une fois son nom connu.
4. Démo publique éventuelle, avec un compte créé par nous.

## 1. Tunisie (autres)
| Solution | Ce que c'est | Source | Statut |
|---|---|---|---|
| Docteury | Plateforme de RDV en ligne (synchro agenda cabinet, SMS de rappel), article de 2015 | [webdo.tn](https://www.webdo.tn/fr/actualite/national/tunisie-docteury-plateforme-pour-prendre-rendez-vous-avec-le-medecin-sur-internet/165851/) | Existence actuelle à vérifier [H] |
| Allodoc.tn | Projet de fin d'études (ESEN), gestion patients + RDV + rappels | [memoireonline](https://www.memoireonline.com/03/23/13927/Conception-et-dveloppement-d-une-application-web.html) | Pas un produit commercial avéré |
| Mémoire « application de gestion de centre de kinésie » | Affirme que les applis existantes sont chères pour les centres tunisiens ; cite un logiciel « KIN& » de la société REGEVY, vendu 700 EUR, « plus de 850 kinésithérapeutes » (auto-déclaré, date inconnue) | [memoireonline](https://www.memoireonline.com/07/08/1363/m_conception-realisation-application-gestion-centre-kinesie7.html) | Origine géographique de KIN& non établie ; CNAM non mentionnée ; aucun lien démontré avec Kine PRO ; académique |
| Offres « prêt à l'emploi » locales (fourchette générique) | 500 à 3 000 TND d'entrée, 150 à 500 TND/mois, hébergement chez l'éditeur, SMS 0,04 à 0,08 TND | [Kolonell](https://kolonell.com/fr/blog/logiciel-cabinet-medical-dossier-patient-tunis-2026) | Source = vendeur de sur-mesure, biais ; aucun éditeur nommé |

### Intégrateurs Odoo en Tunisie (base possible de Kine PRO ou de concurrents) [H]
- Partenaires Odoo tunisiens : [Sys-Expert Technology](https://www.odoo.com/fr_FR/partners/sys-expert-technology-17574014), [Info'Lib](https://www.odoo.com/fr_FR/partners/info-lib-10044452) [S : existent ; rien ne les relie à Kine PRO].
- Odoo pour cabinets de physiothérapie : article commercial générique, ni Tunisie ni CNAM ([Dasolo](https://www.dasolo.ai/fr/blog/odoo-par-secteur-8/odoo-cabinets-physiotherapie-rdv-plans-facturation-692)).
- Aucun module Odoo « CNAM tunisienne » public trouvé [S, absence de résultat] : probablement un développement spécifique [H].
- Si Kine PRO est du Odoo personnalisé [H], forces : polyvalence (RH, compta, messagerie) ; faiblesses probables : UX lourde, mobile médiocre, arabe/RTL partiel, maintenance, sécurité dépendant de l'hébergeur.

Autres noms à tester (non sourcés, [H]) : Tabib.tn, Hakim, DabaDoc, Doctena.

## 2. Maghreb
- Cabidoc (Maroc) : logiciel en ligne hébergé au Maroc, conforme loi 09-08 ; généraliste médecin, pas kiné. [Pabau comparatif](https://pabau.com/fr/blog/cabidoc-vs-weda/) (source secondaire, concurrent)

## 3. France / international (inspiration)
| Solution | Fonctions / prix | Source |
|---|---|---|
| Doctolib Pro | À partir d'environ 69 EUR/mois (estimations 35 à 189 EUR selon périmètre), télétransmission, agenda en ligne | [Lona Santé](https://www.lonasante.com/?p=20098), [Indy](https://www.indy.fr/guide/logiciel-kine-comparatif/) |
| Maiia Kiné (Cegedim) | Agenda, facturation CPAM, SESAM-Vitale, dossier patient ; sur devis | [Pabau](https://pabau.com/fr/blog/maiia-kin-prix/) |
| Kinépratik (Equasens) | Logiciel installé, télétransmission, comptabilité, prix non affiché | [La Fabrique du Net](https://www.lafabriquedunet.fr/logiciel/kinepratik) |
| Topaze Air Kiné | Cloud ou local | [Lona Santé](https://www.lonasante.com/topaze/) |
| Physiocab | Logiciel libre (AGPL 3.0) pour kinés, France | [LinuxFr](https://linuxfr.org/news/physiocab-un-logiciel-libre-de-gestion-pour-kinesitherapeutes.epub) |
| Pabau, Physitrack, Writeupp | Solutions internationales : exercices à domicile, suivi, paiement en ligne | [Physitrack](https://www.physitrack.com/fr/insights/best-pt-practice-management-software) |

Prix France : sources comparateurs, à reconfirmer.

## 4. Points faibles observés / hypothèses
- Kine PRO : voir section 0 (points faibles probables), tous à tester auprès de la sœur.
- Prix et hébergement chez l'éditeur sans garantie INPDP [S partiel : Kolonell ne mentionne pas l'INPDP].
- Fonctions d'inspiration à retenir : agenda + rappels SMS, dossier patient avec bilans, exercices à domicile, facturation, statistiques.
