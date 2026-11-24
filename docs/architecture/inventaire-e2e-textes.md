# Inventaire des e2e qui lisent un TEXTE affiché (U1a.0 c, S-UI-1a, 2026-11-24)

Livrable de la tranche S-UI-1a pour les tranches 2, 3a et 3b : elles changent des textes de messages et de statuts ; chaque lecture ci-dessous devra passer à `data-code` (méthode `BasePage.codeDe(testid)` à créer par la première tranche qui en a besoin) AU MOMENT où le texte change, jamais en masse avant (ADR-030 décision 7). Aucun e2e n'est modifié par 1a.

## Méthode et bornes

- Recherche dans `e2e/pages`, `e2e/support`, `e2e/tests` de : `texte(`, `getText(`, `textContent`, `.contains("`, `containsIgnoringCase(`, `isEqualTo("`, `startsWith("`. Résultat brut : 915 lignes dans 87 fichiers. C'est une borne HAUTE : la plupart lisent des valeurs métier (montants, dates, numéros, noms) ou le contenu légal des documents (facture, reçu, mémoire de séances), que S-UI ne reformule pas (QO-42, D-57, D-73).
- Les Page Objects contiennent 260 lignes de lecture de texte (une par `data-testid` lisible, `BasePage.texte` comprise). Seules celles qui portent un MESSAGE (erreur, refus, avertissement, aide) ou un STATUT sont à migrer.
- Les assertions sur les codes HTTP (`.statut()` d'un client d'API, `isEqualTo(409)`) ne sont pas des lectures de texte et sont exclues.
- Filtre sur les assertions de test portant sur un message ou un statut : script jetable (heuristique sur une ligne ; les assertions écrites sur plusieurs lignes ou via `norm(...)` peuvent échapper). Les chiffres sont donc une BORNE BASSE : 73 lectures de messages dans 27 fichiers (plan : 45 dans 31) et 52 lectures de statuts dans 19 fichiers. À reconfirmer par chaque tranche avant de modifier un texte (grep du testid concerné).

## 1. Messages d'erreur, de refus, d'avertissement : à migrer par la tranche 3a (déblocage)

Testids concernés (Page Objects) : `connexion-erreur`, `mdp-erreur`, `agenda-erreur-action`, `agenda-message`, `deplacer-erreur`, `duree-erreur`, `duree-valeur-erreur`, `rattacher-serie-erreur`, `rattacher-rdv-erreur`, `hors-accord-message`, `pec-erreur`, `pec-message`, `pec-form-erreur`, `pec-<champ>-erreur`, `accord-nb-erreur`, `encaissement-erreur`, `encaissement-tarif-erreur`, `encaissement-message-paiement`, `paiement-erreur`, `paiement-montant-erreur`, `annulation-erreur`, `avoir-erreur`, `avoir-motif-erreur`, `correction-aide`, `generer-erreur`, `facturation-refus`, `facturation-explication*`, `detail-enc-erreur`, `detail-enc-message`, `facture-erreur`, `facture-pec-erreur`, `recu-erreur`, `caisse-erreur`, `jours-feries-erreur-ajout`, `jours-feries-message`, `serie-erreur`, `serie-<champ>-erreur`, `parametres-tva-erreur`, `parametres-tarif-erreur`, `creation-erreur`, `audit-erreur`, `memoire-erreur`, `erreur-<champ>` (formulaire patient).

Lectures de texte dans les tests (fichier : lignes) :

| Fichier | Lignes | Tranche |
|---|---|---|
| AgendaE2E | 53, 66, 193, 273, 299, 435, 453, 516 | 3a (messages d'agenda) |
| AgendaFerieE2E | 73, 94, 99, 119, 147 | non concerné (jours fériés : textes de l'agenda, pas de déblocage) sauf si 3a touche `agenda-message` |
| GardeSeanceFactureeE2E | 50, 79, 103 | 3a (U3a.10 explicite) |
| GardeStatutE2E | 54, 90, 117, 125, 179 | 3a |
| PermissionsFacturePecE2E, SecretaireE2E | (assertions sur la page « réservée au kiné », U3a.7) | 3a (U3a.7 : attend la page réservée) |
| PaiementE2E | 45, 90, 124, 135, 151, 182, 253, 261 | 3a |
| FacturePecE2E | 187, 300, 326, 328 | 3a / 3b |
| FacturationPecE2E | 112, 114 | 3a / 3b |
| FactureE2E, EncaissementE2E, RegularisationE2E | 265 ; 136 ; 96 | 3a |
| PecE2E, PecConfirmationE2E, PecSuiviE2E, RattachementRetroactifE2E | 158, 166 ; 55 ; 193 ; 94 | 3a |
| PatientsE2E, IsolationPatientsE2E, IsolationPecE2E, IsolationJoursFeriesE2E, JournalPatientE2E | 77, 395 ; 42 ; 44 ; 107 ; 145, 151 | 3a si l'écran adopte `MessageDeblocage`, sinon inchangé |
| JoursFeriesE2E, SerieJoursFeriesE2E | 65, 110, 198, 243, 248 ; 99, 242, 361 | inchangé (série et jours fériés) sauf décision de 3a |
| ParametresCabinetE2E, ParametresFacturationE2E | 54, 76 ; 85, 123, 125, 126 | inchangé (validation de champ) sauf décision de 3a |
| CapturesBlocagesE2E | 192 | 3a |
| ConnexionE2E, RevueS1E2E, VerrouillageE2E | 46, 78 ; 55, 67, 88, 96, 192 ; 30, 47 | **1a : lecture de « Identifiants invalides » conservée** (voir ci-dessous) |

Cas de la connexion (migrés par 1a sans casser ces lectures) : le message d'échec est devenu un bloc en trois parties (quoi, comment, qui). Le « quoi » reste la phrase existante `error.IDENTIFIANTS_INVALIDES` (« Identifiants invalides ou compte temporairement verrouillé. ») : les trois e2e qui la lisent (`ConnexionE2E` 46, `RevueS1E2E` 55, `VerrouillageE2E` 30) restent donc valides sans modification. La maquette M1.8 proposait « Identifiants incorrects ou compte temporairement bloqué » : cette formulation n'a PAS été retenue en 1a pour ne pas toucher aux e2e. La tranche 3a pourra la reprendre en migrant ces trois lectures vers `data-code="IDENTIFIANTS_INVALIDES"` (déjà posé sur `connexion-erreur`).

## 2. Libellés de STATUT : à migrer par la tranche qui les reformule

Testids concernés : `rdv-statut-<id>` (lu par `AgendaPage.statutTexte`), `pec-pastille-code`, `pec-pastille-restantes`, `pec-cycle`, `pec-accord`, `pec-alerte`, `pec-sans-accord`, `detail-enc-statut`, `solde-total`, `solde-impayes`, `solde-a-encaisser`, `solde-a-regulariser`, `impayes-solde-<id>`, `impayes-reste-<id>`, `facturation-facture-active`, `consentement-etat`, `statut-<email>` (liste des utilisateurs : non reformulé par S-UI).

| Fichier | Lignes | Lit | Tranche |
|---|---|---|---|
| AgendaE2E | 227 (« Absent »), 233 (« Annulé ») | `rdv-statut-*` | 2 (les deux libellés de la table 2.3 changent : « Patient absent », « Annulée ») |
| AgendaFerieE2E | 87 | `data-statut` (valeur technique `ANNULE`) | inchangé : lit déjà un code |
| GardeSeanceFactureeE2E, GardeStatutE2E | 51 ; 55, 180 | statut de séance | 2 |
| PecAgendaE2E, PecRtlE2E | 79 ; 36 | pastille PEC de l'agenda | 2 |
| PecConfirmationE2E, PecSuiviE2E, PecE2E | 28, 60, 123, 139, 161, 162 ; 54, 124, 125, 132, 151, 196 ; 62, 104 | `pec-cycle`, `pec-accord`, compteurs | 3b (statuts de PEC en mots, T2 de 3b) |
| FacturePecE2E | 111 | `facturation-facture-active` | 3b |
| EncaissementE2E, PaiementE2E, ImpayesSoldeE2E, RegularisationE2E, IsolationEncaissementE2E | 82 ; 47, 126, 153, 160, 247 ; 35, 36, 45, 49, 61, 84, 85, 91, 92 ; 63, 73, 78, 97, 134 ; 105 | statut d'encaissement et de solde | 2 (caisse, impayés) ou 3b (stepper d'encaissement) : à arbitrer par la tranche qui touche l'écran |
| PatientsE2E, JournalPatientE2E, I18nPatientsE2E | 138, 154, 194 ; 134, 152 ; 35, 58 | consentement, fiche patient | 2 |
| SecretaireE2E | 30 | `statut-<email>` (Actif, Verrouillé) | inchangé : la liste des utilisateurs n'est pas reformulée |

## 3. Non concerné : lectures à laisser

Montants, dates, numéros de document, noms de patients, codes de PEC, contenu légal des documents (facture, avoir, reçu, mémoire de séances : `facture-*`, `facture-pec-*`, `recu-*`, `memoire-*`, `texteComplet()`), titres de page (`agenda-titre`, `accueil-titre`). Le contenu légal est figé par QO-42, D-57, D-73 et par le test d'instantané prévu en 3b.

## 4. Risques pour les tranches suivantes

- `BasePage.texte(testid)` est la lecture générique : une tranche qui change un texte lu par un test doit d'abord ajouter `data-code` à l'élément ET `codeDe(testid)` au Page Object, migrer la lecture, puis changer le texte (ordre : test, puis code).
- Les lectures `contains("...")` portant sur des fragments de messages longs (PaiementE2E, AgendaE2E) sont les plus fragiles : la tranche 3a doit les rejouer une à une.
- `ShellPage.titreAccueil()` et `mainContientLeContenu()` (accueil) n'étaient appelés par aucun test (grep du 2026-11-24, reconfirmé le jour de 1a) ; `MobileShellE2E` (1a) lit désormais `accueil-titre` sur `/accueil`.
