# ADR-005 : Rôles et permissions

Statut : ACCEPTÉ, mais la matrice dépend de H11 (rôle secrétaire non validé). Date : 2026-11-15. **Amendements : v0.2, v0.3 (2026-11-15), v0.4 (2026-11-21).**

## Contexte
Deux rôles dans le PRD : KINE (propriétaire du cabinet) et SECRETAIRE. Les droits exacts de la secrétaire sont inconnus (questions ouvertes 17).

## Options
1. Rôles codés en dur partout (`hasRole('KINE')`) : rapide, mais changer H11 touche tout.
2. Moteur de permissions configurable en base : surdimensionné.
3. **Rôles fixes en base, permissions nommées dans le code, table de correspondance rôle -> permissions centralisée.**

## Décision
- `utilisateur.role` in (`KINE`, `SECRETAIRE`). Un kiné est administrateur de son cabinet.
- Les endpoints sont protégés par des permissions (`@PreAuthorize("hasAuthority('PATIENT_ECRIRE')")`), jamais par le nom du rôle. Une classe `Permissions` (enum + `Map<Role, Set<Permission>>`) est la seule source de vérité.
- Matrice initiale (hypothèse H11, modifiable en un endroit) :

| Permission | KINE | SECRETAIRE |
|---|---|---|
| UTILISATEUR_GERER, AUDIT_LIRE | oui | non |
| PATIENT_LIRE, PATIENT_ECRIRE, CONSENTEMENT_ECRIRE | oui | oui |
| AGENDA_LIRE, AGENDA_ECRIRE | oui | oui |
| PRISE_EN_CHARGE_LIRE/ECRIRE (S4) | oui | oui (lecture) [H11] |
| CLINIQUE_LIRE/ECRIRE (S5) | oui | non |
| ENCAISSER (S6) | oui | oui [H11] |
| BORDEREAU_GERER (S7) | oui | non |

- Le test de la matrice est paramétré : un test par permission et par rôle, dérivé de la table, pour que le changement de H11 se fasse en modifiant la table et ses tests.
- Un utilisateur ne peut pas modifier son propre rôle ni créer de KINE via l'API MVP (S1 crée uniquement des SECRETAIRE).
- Les permissions sont chargées avec le principal au login (pas de requête par appel).

## Conséquences
- Un nouveau rôle (ex. kiné collaborateur) = nouvelle ligne dans la table.
- Si la secrétaire doit voir les bilans, une ligne change, pas le code des contrôleurs.

## Amendement v0.2 (2026-11-15)
- Plusieurs comptes KINE par cabinet : voir ADR-020 (story S1c conditionnelle). Tous les KINE ont la matrice complète ; un rôle « collaborateur » restreint n'est créé que sur demande, par une nouvelle ligne de `Permissions`.
- Matrice livrée dans `Permissions.java` (vérifiée) : la SECRETAIRE a `PATIENT_LIRE/ECRIRE`, `CONSENTEMENT_ECRIRE`, `AGENDA_LIRE/ECRIRE`, `PRISE_EN_CHARGE_LIRE`, `ENCAISSER`. Les 13 permissions sont listées dans le schéma `Permission` de `openapi.yaml`.
- `GET /praticiens` (S3) est protégé par `AGENDA_LIRE` et non par `UTILISATEUR_GERER`.
- Le contrôle « mot de passe à changer » (403 `MOT_DE_PASSE_A_CHANGER`) précède les contrôles de permission : voir ADR-008, amendement.

## Amendement v0.3 (2026-11-15)
- **Nouvelle permission `CABINET_PARAMETRER`** (S3) : modifier les paramètres du cabinet (durée de séance par défaut ; plus tard taux de TVA, tarif par défaut). KINE seulement : la matrice du KINE est `EnumSet.allOf(Permission)`, donc l'ajout à l'enum suffit ; la SECRETAIRE ne l'a pas (ligne de la matrice et test paramétré à ajouter). La lecture des paramètres passe par `AGENDA_LIRE` (la secrétaire a besoin de la durée par défaut). Le schéma `Permission` du contrat et la constante `PERMISSIONS` du front sont mis à jour dans la même PR (le client ignore une permission inconnue, donc compatible).
- Matrice appliquée aux stories S4 et S6a : créer ou modifier une PEC, enregistrer un accord, confirmer, rouvrir = `PRISE_EN_CHARGE_ECRIRE` (KINE seul aujourd'hui) ; lire une PEC et ses compteurs = `PRISE_EN_CHARGE_LIRE` (KINE et SECRETAIRE) ; rattacher un rendez-vous à une PEC = `AGENDA_ECRIRE` + `PRISE_EN_CHARGE_LIRE` ; encaisser, annuler un paiement, lire la caisse et les impayés = `ENCAISSER` (KINE et SECRETAIRE). (L'annulation est retirée d'`ENCAISSER` par l'amendement v0.4.) La sœur travaille seule (QO-17) : H11 reste provisoire ; changer la matrice est une ligne.
- Règle ArchUnit à ajouter (dette B1 d'`overview.md` section 11) : chaque méthode publique d'un `@RestController`, hors `AuthController` et `ConfigController`, porte `@PreAuthorize`.

## Amendement v0.4 (2026-11-21, plan S6a v0.2, ADR-025 v0.2, ADR-028)
- **Nouvelle permission `ENCAISSEMENT_ANNULER`** : annuler un paiement, émettre un avoir sur une facture, corriger (re-figer) un encaissement. KINE seulement (la matrice du KINE est `allOf`) ; la SECRETAIRE ne l'a pas. Raison : encaisser puis annuler est le schéma classique de détournement d'espèces, et une facture annulée par avoir est un acte comptable. Aucun effet aujourd'hui (la kiné travaille seule, QO-17) ; ouvrir cette permission à la secrétaire = UNE ligne de `Permissions` et son test paramétré. Le schéma `Permission` du contrat et la constante `PERMISSIONS` du front sont mis à jour dans la même PR.
- **`ENCAISSER` (KINE et SECRETAIRE)** couvre : ouvrir un encaissement, enregistrer un paiement, émettre et lire une FACTURE ou un reçu (la secrétaire qui encaisse remet le document), lire la caisse, les impayés et le solde d'un patient. Les factures liées à une PEC (S6b palier 2) auront une permission distincte réservée au KINE.
- **Paramètres du cabinet** (taux de TVA, tarif par défaut, identifiant fiscal, adresse) : lecture `AGENDA_LIRE`, écriture `CABINET_PARAMETRER`. Le mode essai de la facturation (ADR-028) n'est modifiable par AUCUNE permission : seule une écriture SQL d'exploitation le lève.
- **Lien avec la dette D-31** : « hors accord » (S4) change ce que le patient paie. Recommandation : `confirmerHorsAccord = true` exige `PRISE_EN_CHARGE_ECRIRE` (403 sinon). Décision du CEO ; proposée comme tranche T8b du plan S6a, sinon dette à solder avant donnée réelle.
- Test : la matrice paramétrée gagne les lignes `ENCAISSEMENT_ANNULER` ; un test par route d'encaissement vérifie la permission exigée.

## Amendement v0.5 (2026-11-22, plan S6b v0.1, ADR-029 point 7) : documents CNAM et mémoire de séances
- Deux permissions nommées, KINE seulement par défaut (H11, S6b-7) : `FACTURE_PEC_GERER` (état de facturation, génération, lecture et impression d'une facture CNAM) et `MEMOIRE_SEANCES_LIRE` (mémoire de séances). L'avoir d'une facture CNAM exige `ENCAISSEMENT_ANNULER` ET `FACTURE_PEC_GERER`. La facture hors CNAM d'une séance reste accessible à `ENCAISSER` (S6a).
- La matrice vit dans UN fichier (`Permissions`) : ouvrir ces routes à la SECRETAIRE (cabinet où elle prépare les dossiers CNAM) ou à un rôle futur est UNE ligne et sa ligne de test. Aucune règle ne suppose « une seule personne » : kiné seul, avec secrétaire(s), plusieurs kinés. Permissions modulables par cabinet : hors S6b (dette D-72).
- Tests : `PermissionsTest` (2 lignes), un test de principe par route (ajouter la permission à la SECRETAIRE ouvre la route).

## Amendement v0.6 (2026-11-29, plan S7a, ADR-031 point 10) : déclaration CNAM
- Une permission nommée de plus, KINE seulement par défaut : `DECLARATION_GERER` (créer, lire, modifier une déclaration CNAM, lister les factures à déclarer). La SECRETAIRE ne l'a pas ; l'ouvrir à un rôle est UNE ligne de `Permissions` et sa ligne de test (principe inchangé : aucune règle ne suppose « une seule personne »).
- Les impressions en lot (lot 2) exigeront en plus la permission du document (`FACTURE_PEC_GERER` ou `MEMOIRE_SEANCES_LIRE`). Tests : `PermissionsTest`, `DeclarationPermissionsTest`.
