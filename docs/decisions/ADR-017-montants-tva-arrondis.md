# ADR-017 : Montants, TVA et arrondis (complète ADR-009)

Statut : PROPOSÉ (règles de calcul ACCEPTÉES ; taux 7 % par défaut paramétrable depuis l'amendement v0.3, régime TVA NON validé par un comptable). Date : 2026-11-15. **Amendements : v0.3 (2026-11-15), v0.4 (2026-11-21).** Hypothèses : H3, H15. Stories : S4, S6a, S6b, S7a, S7b.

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
5. (REMPLACÉ par l'amendement v0.3 ci-dessous.) ~~Taux de TVA : paramètre du cabinet `taux_tva_bp`, sans valeur par défaut dans le code ; refus 400 `TVA_NON_CONFIGUREE`.~~ Aucun nom de TVA codé en dur dans les libellés : « taxe » configurable (conservé).
6. Si le comptable répond « exonéré » : `taux_bp = 0`, HT = TTC, TVA = 0 ; la formule le supporte sans changement.
7. Base de la facture (QO-42 : part CNAM seule ou total) : paramètre de génération `BaseFacturation {PART_CNAM, TOTAL}` isolé dans `CalculFacture` ; la décision n'est pas figée avant la réponse.
8. Part CNAM et reste à charge (S6a) : le tarif TOTAL de la séance et la part CNAM sont des montants saisis ou issus de la PEC (H3, jamais codés en dur). (Amendé : le tarif total n'est plus figé sur le rendez-vous au passage à EFFECTUE mais sur la créance d'encaissement à son ouverture, ADR-025.)

## Tests exigés
- `CalculFactureTest` : les trois exemples ci-dessus ; TTC 0 ; TTC 1 ; taux 0 ; propriété `HT + TVA = TTC` sur 10 000 valeurs aléatoires ; HT monotone.
- `TotauxDeclarationTest` : somme des lignes (exemple 345 000 / 322 431 / 22 569) ; une facture annulée est exclue ; invariant après confirmation.
- Test d'architecture : aucune utilisation de `double`, `float` ou `BigDecimal` dans les packages `facturation` et `declaration` (ArchUnit sur types de champs et de retour).

## Conséquences
- Pas d'erreur cumulative ; un test suffit à prouver la cohérence ligne/total.
- Total d'en-tête du fichier (peut-être en centimes) : conversion et arrondi propres au formateur ; voir ADR-019 (question QO-27 : arrondi de la somme en millimes, ou somme des lignes arrondies, à vérifier sur un fichier de référence).
- Changer le mode d'arrondi ou la base de calcul après la première facture réelle est une décision comptable, pas un détail technique.

## Amendement v0.3 (2026-11-15) : TVA paramétrable, 7 % par défaut (réponse QO-30 du CEO, à confirmer par la sœur et un comptable)

Remplace le point 5 ci-dessus (« sans valeur par défaut dans le code », erreur `TVA_NON_CONFIGUREE`) ; les points 1 à 4, 6 et 7 restent valables.
- `cabinet.taux_tva_bp INT NOT NULL DEFAULT 700 CHECK (taux_tva_bp BETWEEN 0 AND 10000)` (700 = 7 %, 0 = exonéré). Colonne ajoutée par la migration de S6a (valeur 700 pour les cabinets existants). Un taux négatif ou supérieur à 100 % est refusé (400 `OUT_OF_RANGE` sur `tauxTvaBp`, S6b-9).
- Valeur par défaut définie à UN seul endroit applicatif : constante `ParametresCabinet.TVA_DEFAUT_BP = 700`, utilisée à la création d'un cabinet ; un test lit `information_schema` et vérifie que le DEFAULT de la colonne vaut la constante (pas de dérive entre migration et code).
- Chaque facture MÉMORISE le taux appliqué (`facture.taux_tva_bp`, point 3 inchangé) ; un reçu mémorisait aussi le taux à l'émission (RETIRÉ par l'amendement v0.4). Modifier le paramètre ne touche jamais un document émis.
- Changement de paramètre audité (`UPDATE_CABINET_PARAMETRES`, `details = {champ: {ancien, nouveau}}` : valeurs métier, aucune donnée de patient).
- Le code `TVA_NON_CONFIGUREE` disparaît ; le profil `demo` n'a plus besoin de fixer 700 dans le jeu de démonstration.
- **Gate de mise en production** : le taux par défaut n'est PAS validé fiscalement. (REMPLACÉ par l'amendement v0.4 : le rappel de runbook seul est remplacé par le mode essai.) ~~Point obligatoire de la liste G-DATA du runbook : « validation de la TVA par un comptable avant la première vraie facture » ; un drapeau de blocage technique a été écarté.~~
- Tests : `ParametresCabinetTest` (défaut 700 à la création, cohérence base/constante, refus de -1 et 10001, acceptation de 0 et 10000) ; `CalculFactureTest` inchangé (le taux est une entrée).

## Amendement v0.4 (2026-11-21, plan S6a v0.2, ADR-028) : gate technique, vérifications, paramètres
- **Le gate devient technique (décision du CEO).** Raison du revirement : la première vraie facture doit être le numéro 1 de l'année, et la première utilisatrice est la sœur ; un simple rappel d'exploitation ne protège pas la suite. Mécanisme : MODE ESSAI (ADR-028 point 4) : sans ligne `validation_facturation` pour le cabinet, factures et avoirs sont `essai`, numérotés dans une suite séparée, avec filigrane ; la ligne est posée par l'exploitant après la confirmation écrite du comptable (TVA 7 % incluse dans 11,5 DT TTC, sans-trou et remise à 1 annuelle, facture avec TVA hors CNAM, contenu légal QO-42). Le gate couvre TOUTES les factures ; la liste G-DATA du runbook garde l'étape d'exploitation.
- **Vérifications supplémentaires** sur le point 3 (exemples fictifs) : TTC 26 500 -> HT 24 766, TVA 1 734 ; TTC 11 500 -> HT 10 748, TVA 752 ; TTC 1 -> HT 1, TVA 0. L'avoir REPREND les montants de l'origine en négatif, sans recalcul (`HT + TVA = TTC` par contrainte).
- `CalculFacture` passe de priorité P2 à P1 (le moteur de facture est livré avant l'encaissement, tranche T1).
- Paramètres du cabinet ajoutés (nullable, saisis, jamais en dur) : `tarif_seance_defaut_millimes` (> 0), `identifiant_fiscal`, `adresse` (copiés sur chaque facture à l'émission, provisoires jusqu'à QO-42). `facturationReelle` exposé en lecture seule.
- Le document d'un patient hors CNAM est une FACTURE : le taux mémorisé du reçu n'a plus d'objet et est supprimé.
