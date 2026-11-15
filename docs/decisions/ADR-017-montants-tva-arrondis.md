# ADR-017 : Montants, TVA et arrondis (complète ADR-009)

Statut : PROPOSÉ (règles de calcul ACCEPTÉES ; taux et régime TVA NON validés, QO-30). Date : 2026-11-15. Hypothèses : H3, H15. Stories : S4, S6a, S6b, S7a, S7b.

## Contexte
ADR-009 fixe les millimes entiers. Restent : où l'on arrondit, quel mode, sur quoi, et d'où vient le total d'une déclaration. Une TVA de 7 % « incluse » dans 11,500 DT est déduite de fichiers [D, H15], non sourcée. Les écarts d'arrondi entre une facture, une déclaration et le fichier sont le risque principal : le total envoyé doit être cohérent avec les lignes.

## Décision
1. **Unité unique : millimes entiers (`long`, record `Millimes`)** dans le domaine, la base et l'API. Aucune autre unité interne. Les conversions (centimes, 3 décimales, 10 chiffres à zéros) se font à la frontière : affichage (pipe front), PDF, formateur de fichier (ADR-019).
2. **Un seul endroit arrondit : la décomposition TTC -> HT/TVA d'une facture.** Tout le reste est addition ou soustraction exacte d'entiers (reste à charge = tarif - part CNAM ; total = somme).
3. Formule, sur le TOTAL de la facture (pas par séance), mode HALF_UP, entiers seulement :
   `HT = (TTC * 10000 + (10000 + taux_bp) / 2) / (10000 + taux_bp)` (division entière), `TVA = TTC - HT`.
   `taux_bp` = taux en points de base (700 = 7 %), figé sur la facture à sa génération (colonne `taux_tva_bp`) ; un changement de taux n'altère jamais une facture émise.
   Vérifications sur exemples fictifs [D] : TTC 115 000 -> HT 107 477, TVA 7 523 ; TTC 138 000 -> HT 128 972, TVA 9 028 ; TTC 172 500 -> HT 161 215, TVA 11 285.
4. **Le total d'une déclaration est la SOMME des lignes (factures)**, jamais un recalcul global : trois factures de 115 000 donnent TTC 345 000, HT 3 x 107 477 = 322 431, TVA 3 x 7 523 = 22 569 ; un recalcul global donnerait HT 322 430 : faux par rapport aux lignes. Les totaux de la déclaration sont figés à la confirmation (`total_ttc/ht/tva_millimes`) et un test d'invariant vérifie `total = somme(lignes)`.
5. Taux de TVA : paramètre du cabinet `taux_tva_bp`, **sans valeur par défaut dans le code** ; la génération de facture refuse (400 `TVA_NON_CONFIGUREE`) tant qu'il n'est pas renseigné, sauf en profil `demo` (valeur fictive 700 fixée dans le jeu de démo, pas dans le code). Aucun nom de TVA codé en dur dans les libellés : « taxe » configurable.
6. Si le comptable répond « exonéré » : `taux_bp = 0`, HT = TTC, TVA = 0 ; la formule le supporte sans changement.
7. Base de la facture (QO-42 : part CNAM seule ou total) : paramètre de génération `BaseFacturation {PART_CNAM, TOTAL}` isolé dans `CalculFacture` ; la décision n'est pas figée avant la réponse.
8. Part CNAM et reste à charge (S6a) : le tarif TOTAL de la séance et la part CNAM sont des montants saisis ou issus de la PEC (H3, jamais codés en dur) ; le tarif total est figé sur le rendez-vous au passage à EFFECTUE.

## Tests exigés
- `CalculFactureTest` : les trois exemples ci-dessus ; TTC 0 ; TTC 1 ; taux 0 ; propriété `HT + TVA = TTC` sur 10 000 valeurs aléatoires ; HT monotone.
- `TotauxDeclarationTest` : somme des lignes (exemple 345 000 / 322 431 / 22 569) ; une facture annulée est exclue ; invariant après confirmation.
- Test d'architecture : aucune utilisation de `double`, `float` ou `BigDecimal` dans les packages `facturation` et `declaration` (ArchUnit sur types de champs et de retour).

## Conséquences
- Pas d'erreur cumulative ; un test suffit à prouver la cohérence ligne/total.
- Total d'en-tête du fichier (peut-être en centimes) : conversion et arrondi propres au formateur ; voir ADR-019 (question QO-27 : arrondi de la somme en millimes, ou somme des lignes arrondies, à vérifier sur un fichier de référence).
- Changer le mode d'arrondi ou la base de calcul après la première facture réelle est une décision comptable, pas un détail technique.
