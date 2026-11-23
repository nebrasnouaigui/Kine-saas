# Structure de la facture CNAM de référence (outil actuel de la sœur)

Source : un exemple de facture fourni par le CEO le 2026-11-24 (déclaré fictif par le CEO). Ce document ne consigne QUE la structure : aucune valeur nominative, fiscale, bancaire ou de contact n'est reprise. Hypothèse H-F1 : une facture ne prouve pas la règle ; chaque point est à confirmer (sœur pour le métier, comptable pour le légal, QO-42).

## Blocs de la facture
1. **En-tête du cabinet** : nom du cabinet, nom du responsable, n° CNAM du cabinet, matricule fiscal, code CNSS, compte bancaire (CCB), coordonnées (téléphone, e-mail, site, adresse).
2. **Identification de la facture** : numéro au format `NNN/AAAA` (suite annuelle sur 3 chiffres), date d'émission, année des soins, date de début et date de fin de la période.
3. **Assuré et patient** : nom de l'assuré, **qualité** du patient par rapport à l'assuré (assuré lui-même, conjoint(e), enfant, etc.), code CNAM de l'assuré (12 chiffres), CIN, nom du patient, numéro de PEC au format `bureau année numéro`.
4. **Ligne de prestation** (une seule ligne) : code d'acte `71`, désignation « Kinésithérapie », prix unitaire TTC, taux de TVA, nombre de séances, total TTC de la ligne.
5. **Totaux** : total hors taxes, total TVA, total TTC.
6. **Montant en toutes lettres** (dinars et millimes).
7. **Zone « Signature et cachet ».**

## Constats vérifiés par le calcul
- Total TTC = nombre de séances × prix unitaire (QO-42b : cohérent avec la base « part CNAM seule », à confirmer).
- TVA 7 % extraite du TTC : `HT = TTC / 1,07` arrondi au millime, `TVA = TTC - HT` (identique à `CalculFacture.depuisTtc`).
- Le code d'acte `71` est un code d'acte (H21).

## Écarts avec notre facture CNAM (S6b)
| Élément | Notre état | Suite |
|---|---|---|
| Nom de l'assuré, qualité, code CNAM de l'assuré | absents (D-73) | à ajouter après réponse du comptable (QO-42a) |
| CIN | absent | idem |
| Montant en toutes lettres | absent | à ajouter (fr ; arabe plus tard) |
| Signature et cachet | absent | zone à ajouter |
| Matricule fiscal, code CNSS, n° CNAM du cabinet, compte bancaire | à vérifier dans les paramètres du cabinet | ne jamais enregistrer de valeur réelle dans le dépôt |
| Numérotation | suite propre au cabinet (essai `E-`) | confirmer le format avec le comptable (QO-42, QO-51) |
| Une seule ligne par facture | nous listons les séances | confirmer si la CNAM veut une ligne agrégée ou le détail |
