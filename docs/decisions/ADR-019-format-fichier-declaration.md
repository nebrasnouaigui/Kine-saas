# ADR-019 : Format de fichier de déclaration isolé derrière une interface

Statut : PROPOSÉ ; AUCUNE implémentation avant validation CNAM (S7b bloquée, hors MVP). Date : 2026-11-15. Hypothèses : H21. Questions : QO-25, QO-26, QO-27, QO-31, QO-32, QO-40.

## Contexte
Trois fichiers de déclaration ont été analysés [D] : texte à largeur fixe, une ligne d'en-tête et une ligne par facture, dates `aaaammjj`, montants en millimes sur 10 chiffres, total d'en-tête vraisemblablement en centimes (les analyses divergent), constantes inexpliquées (code « 71 », champ « 01 », HT présent deux fois). Aucune spécification publique ; on ignore si le format est officiel CNAM ou propre à un éditeur. Un fichier rejeté ruine la crédibilité ; un format mal compris figé dans le domaine est coûteux à défaire.

## Options
1. Écrire le format directement dans le service de déclaration : rapide, mais le domaine dépend d'un format non validé.
2. **Port `GenerateurFichierDeclaration` dans le domaine, une implémentation isolée et désactivable, pilotée par une description de champs en données.**
3. Attendre sans rien préparer : on perdrait la sécurité de conception, mais zéro risque ; l'option 2 ne coûte rien tant qu'on ne code pas l'implémentation.

## Décision
- Port dans `declaration/fichier/` : `GenerateurFichierDeclaration { FichierGenere generer(DeclarationPourFichier d); }`. `DeclarationPourFichier` est un modèle neutre (records) : en-tête (année, numéro, identifiant prestataire, bureau de dépôt, nombre de lignes, total en `Millimes`) et lignes (n° de facture, bureau de l'assuré, référence PEC, n° d'assuré, fréquence, nombre de séances, dates `LocalDate`, TTC/HT/TVA en `Millimes`). Aucune notion de largeur, de zéro à gauche ni de centimes dans ce modèle.
- Une seule implémentation prévue, `FormatLargeurFixeProvisoire` (nommage neutre ; le nom « Freed » observé chez un concurrent n'apparaît ni dans le code, ni dans l'interface, ni dans le contrat : propriété intellectuelle et QO-25), composée de **descripteurs de champs en données** : `ChampFixe(nom, position, longueur, type)` avec types `NUMERIQUE_ZEROS_GAUCHE`, `ALPHA_ESPACES_DROITE`, `DATE_AAAAMMJJ`, `MILLIMES_10`, `CENTIMES_10`. Toute constante inexpliquée est un champ nommé `CONSTANTE_INCONNUE_71` etc., jamais un littéral enfoui.
- Paramètres du format, tous à confirmer, regroupés dans une classe `ParametresFormat` : unité du total d'en-tête (`MILLIMES` ou `CENTIMES`), jeu de caractères, fin de ligne, présence de la ligne finale. **Pas de valeur par défaut** : sans confirmation, la configuration est invalide et la génération refusée.
- Total d'en-tête en centimes : la conversion est propre au formateur. Deux règles possibles à départager sur un fichier de référence : (a) arrondir la somme en millimes au centime ; (b) sommer les lignes arrondies. Elles peuvent différer d'un centime ; le test golden file décide, pas le code.
- Désactivation : `kine.declaration.fichier.actif=false` par défaut ; désactivé, l'endpoint répond 404 et l'interface n'affiche aucune promesse de compatibilité (S7b critère 6).
- Pré-validation avant génération : déclaration `CONFIRMEE` seulement ; toutes les PEC avec n° d'assuré complet et bureau ; sinon 409 `DECLARATION_INCOMPLETE` avec la liste des PEC incomplètes. Cette validation est dans le domaine (indépendante du format).
- Traçabilité sans stocker le fichier (il contient des données de santé) : table `export_declaration(id, cabinet_id, declaration_id, format_id, genere_par, genere_le, sha256, nb_lignes)`. Le fichier est régénéré à la demande ; une déclaration `CONFIRMEE` étant figée, la régénération est déterministe (même `sha256`, vérifié par test). Génération auditée (`EXPORT_DECLARATION`).
- Test de non-régression : golden file anonymisé fourni par la sœur (QO-40), comparé octet par octet ; tant qu'il n'existe pas, seuls des tests sur un format « d'illustration » fictif existent et le drapeau reste faux.

## Ce qui est interdit avant validation CNAM
Étiqueter une fonction ou un écran « compatible CNAM » ; activer le drapeau en production ; figer le format dans une migration (rien en base ne dépend de la largeur des champs).

## Conséquences
- Le jour où la CNAM publie ou corrige son format, on remplace une classe et un jeu de descripteurs ; ni le modèle de données ni les écrans ne changent.
- Si l'acceptation CNAM est refusée ou si le dépôt est papier (QO-26), S7b disparaît sans laisser de dette.
- Le coût d'avoir préparé le port est une interface et un modèle neutre : à créer seulement quand S7a est livrée.
