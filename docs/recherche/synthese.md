# Synthèse et recommandation MVP

## Résumé (5 lignes)
1. Un concurrent tunisien existe, Kine PRO (`<cabinet>.kinepro.tn`, probablement l'outil de la sœur [H]). Captures analysées : le flux CNAM complet (PEC -> déclaration -> fichier « Freed ») est déjà couvert. Détail : [flux-kinepro](flux-kinepro.md), [concurrents](concurrents.md) section 0.
2. Le module CNAM est le MINIMUM attendu (parité), pas un différenciateur. Aucune spécification publique du fichier CNAM trouvée : S7 ne peut pas promettre un fichier compatible sans fichier de référence.
3. Douleur terrain sourcée : cycle CNAM lent (accord, bordereau, paiements retardés) et tarif bas.
4. Réglementation : loi 2004-63/INPDP, données de santé sensibles, transfert hors Tunisie à autoriser ; tout à vérifier juridiquement. TVA des actes de kiné en Tunisie : aucune source publique trouvée.
5. MVP : ne PAS figer S6/S7 avant l'interview ; se positionner en alternative plus simple/sûre (consentement, rôles, audit), pas en pionnier.

Détails : [concurrents](concurrents.md), [flux Kine PRO](flux-kinepro.md), [besoins](besoins-kine.md), [réglementation](reglementation.md), [questions](questions-terrain.md).

Note (2026-11-15) : le référentiel des 57 bureaux CNAM (code, nom, code postal) observé dans un export de Kine PRO est consigné dans [ref-bureaux-cnam](ref-bureaux-cnam.md) [O, non officiel, à valider avec la CNAM ou la sœur]. Il alimente le sélecteur de bureau de la PEC (S4) ; anomalies de la source signalées dans ce fichier.

## Impacts de Kine PRO sur le MVP et la différenciation
- Le module CNAM est le ticket d'entrée (parité) : sans déclaration + fichier, on n'est pas un remplaçant crédible [D, d'après les captures].
- Coût de changement (migration, habitudes) = principal frein. Prévoir un import CSV/Excel [H].
- Différenciation possible [H] : (1) simplicité vs ERP ; (2) vitesse et mobile ; (3) arabe/RTL natif ; (4) sécurité/INPDP visible (consentement absent de Kine PRO [O], rôles, audit) ; (5) rappels WhatsApp/SMS ; (6) prix transparent.
- Ne pas copier l'interface ni le code (propriété intellectuelle) ; reprendre le flux métier et les champs, pas l'habillage.

## Impacts du flux observé sur les stories (détail : [flux-kinepro](flux-kinepro.md))
- S2 (fiche patient) : le n° d'affiliation n'est PAS sur la fiche patient chez Kine PRO mais sur le dossier PEC [O]. Il faut décider où il vit : par PEC (cas ayant droit / changement de situation) avec éventuellement une valeur par défaut sur le patient [D, à valider : un n° par patient ou par PEC]. Le champ « qualité » existe côté patient (assuré/ayant droit) et côté PEC (assuré/conjoint) : à clarifier. Garder le consentement (absent chez eux [O]) et ajouter étiquettes, photo optionnelle, « fonction ».
- S4 (PEC) : modèle PEC = bureau + année + n° d'ordre (code unique), qualité, n° d'affiliation (racine + clé), fréquence avec jours, première/dernière séance, statuts Brouillon -> Confirmée -> Déposée -> Remboursée. Nos statuts actuels (EN_ATTENTE/ACCORDEE/REDUITE/REFUSEE) décrivent l'accord, ceux de Kine PRO décrivent le cycle de facturation : probablement DEUX axes distincts à modéliser [D]. Une prestation = toujours une PEC ? À valider [H]. Le bureau se choisit dans une liste de 57 bureaux observée ([ref-bureaux-cnam](ref-bureaux-cnam.md)).
- S6 (facture) : numérotation de facture par année, générée à la demande ; montants HT / TVA / TTC ; TVA déduite à 7 % incluse [D, non sourcée, à faire valider par un comptable]. Cas patient hors CNAM payé comptant : reçu ou facture ? [H]. Notre « reçu, ne tient pas lieu de facture » (H7) est à revoir.
- S7 (déclaration + fichier) : passer de « récap bordereau PDF » à « déclaration » regroupant des factures par bureau/année (code DEC/mois/année/n°, résumé HT/TVA/TTC, impressions déclaration, factures, mémoires de séances), statuts Brouillon -> Confirmée -> Déposée -> Terminée. Export du fichier « Freed » : structure inférée seulement [D], format officiel non confirmé [H], aucune spécification publique [S absence] : livrer d'abord les impressions, et le fichier seulement avec un fichier de référence anonymisé fourni par la sœur.
- Multi-praticiens : la prestation a un « responsable » [O] ; prévoir praticien sur prestation/séance dès le modèle de données, même si le MVP reste « cabinet seul » [D].
- Autres champs à anticiper : compteurs patient (prestations, PEC, bilans, impayé), mémoires de séances imprimables, « Import Qr code » (contenu inconnu [H]).

## Pistes de MVP (tranches verticales, hypothèses à valider)
1. Auth sécurisée (cabinet, rôles) + journal d'audit.
2. Fiche patient (identité, consentement, ordonnance scannée).
3. Agenda avec série de séances.
4. PEC : séances autorisées / faites / restantes, alerte, n° d'affiliation porté par la PEC.
5. Séance + bilan simple (EVA, notes).
6. Facture numérotée (HT/TVA/TTC) + reçu + reste à charge + caisse du jour.
7. Déclaration CNAM (regroupement de factures, impressions) + suivi des paiements ; fichier Freed après validation du format.
8. Rappels SMS/WhatsApp (après validation du coût).
Hors MVP : paiement en ligne, prise de RDV publique, comptabilité, RH, télétransmission CNAM directe (E-CNAM : plateforme de transfert de factures existante [S](https://fr.allafrica.com/stories/202607100491.html), API non connue).

## 3 opportunités
1. Un concurrent existant prouve le marché ; la sœur peut dire précisément ses manques, et le flux observé donne une spécification fonctionnelle de départ.
2. Trésorerie des cabinets tendue par les retards CNAM ([2026](https://fr.allafrica.com/stories/202605170020.html)) : un suivi des déclarations/dossiers « Déposée » en attente de remboursement, avec relances, a une valeur concrète.
3. Positionnement « simple, bilingue FR/AR natif, consentement et sécurité visibles » : Kine PRO n'affiche pas de consentement [O] ; reste peu occupé [H].

## 3 risques
1. Fichier CNAM non documenté publiquement : sans spécification ni fichier de référence, S7 peut livrer une déclaration que la CNAM ne sait pas importer ; coût de changement élevé face à Kine PRO [H].
2. Fiscal/réglementaire : TVA de 7 % seulement déduite, régime réel des actes de kiné inconnu ; INPDP, transfert hors Tunisie, hébergement non clarifiés ; changements CNAM (nouvelle plateforme E-CNAM en 2026).
3. Dépendance à un seul retour terrain (la sœur) ; propriété intellectuelle si on s'inspire trop près de Kine PRO ; manipulation de données de santé réelles lors des échanges de captures (anonymiser).
