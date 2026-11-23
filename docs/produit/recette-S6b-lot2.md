# Recette S6b, lot 2 (génération de la facture PEC, gardes, avoir, finitions)

Date : 2026-11-23. Branche `story/s6b-facture-pec`, code NON commité. Pile locale `e2e/scripts/stack.sh` (jar reconstruit, profil demo, PostgreSQL 16 port 56432), Chrome headless (`--headless=new`), données fictives, nettoyage SQL après chaque test (factures PEC, lignes `facture_seance`, avoirs, compteurs recalés). Pile arrêtée à la fin.

## Résultat

- 29 nouveaux tests e2e du lot 2 : `FacturePecE2E` 15, `FacturePecAvoirE2E` 3, `GardeSeanceFactureeE2E` 5, `PermissionsFacturePecE2E` 3, `IsolationFacturePecLot2E` 3. Résultat : 29 verts, 0 rouge, 0 ignoré.
- Suite COMPLÈTE en une exécution sur pile neuve : 286 comptés, 268 exécutés, 6 ignorés (RTL arabe masqué, D-41), 12 ignorés (`CapturesBlocagesE2E`, désactivé sans `-De2e.captures=true`), 1 rouge à la première exécution (`GardeStatutE2E.garde_seance_facturee`), rouge DU TEST (voir ci-dessous), corrigé et rejoué SEUL vert (avec `ParametresFacturationE2E` et `FacturePecE2E#s6b2*`, 15/15). Bilan honnête : suite complète = 267 verts + 1 rouge ; le rouge, corrigé dans le test (assertion « sur une facture » et « avoir »), a été rejoué seul ; la suite complète n'a PAS été rejouée après cette correction (D-90 : à relancer avant merge). 18 ignorés expliqués. Aucun test flaky constaté (aucune relance nécessaire).
- Bugs applicatifs : AUCUN. Remarques non bloquantes plus bas.
- Capture 10c refaite et lue : le numéro d'exemple « E‑0001/2026 » s'affiche sur UNE ligne, sans coupure (`docs/produit/captures-blocages/10c-parametres-bandeau-mode-essai.png`). `ParametresFacturationE2E.t1_4` vérifie désormais le tiret insécable (U+2011).

## Tests existants adaptés (changements voulus du lot 2, pas des défauts)

1. `GardeStatutE2E.garde_seance_facturee` : le message de `SEANCE_FACTUREE` est devenu neutre (« Cette séance est sur une facture : annulez d'abord la facture par un avoir... », plan T4) ; le test cherchait « a une facture ». Il cherche « sur une facture » et « avoir ».
2. `FacturationPecE2E.s6b5_bouton_generer_desactive` (lot 1) : le bouton est maintenant ACTIF ; remplacé par `s6b5_bouton_generer_actif_ou_desactive_avec_refus` (actif si générable, désactivé avec le refus si PEC non confirmée).
3. `ParametresFacturationE2E.t1_4` : assertion ajoutée sur le tiret insécable.

## Critères

| Critère S6b | Test | Résultat |
|---|---|---|
| 1 Total sur 10 séances à 11,500 : TTC 115,000 / HT 107,477 / TVA 7,523 ; numéro E-xxxx/année en essai ; filigrane et « Facture d'essai » | `FacturePecE2E.s6b1_generation_numero_filigrane_et_montants` (écran, dialogue, SQL, API) | OK |
| 2 Redemande : même facture, aucun numéro de plus (SQL), corps ignoré ; panneau périmé ; 6 générations simultanées : 1 facture, 1 numéro | `s6b2_deuxieme_demande...`, `s6b2_panneau_perime...`, `s6b2_generations_simultanees...` | OK |
| 3 Liste de séances changée : 409 `LISTE_SEANCES_CHANGEE`, rien d'écrit, aperçu relu avec explication, seconde génération à 11 séances (126,500) | `s6b3_liste_changee_409_rien_d_ecrit` | OK |
| 4 Avoir : montants opposés (-115,000 / -107,477 / -7,523), propre numéro, origine ANNULEE avec filigrane et numéro conservé, lignes libérées, nouvelle facture au nouveau numéro, suite sans trou | `FacturePecAvoirE2E.s6b4_avoir_puis_nouvelle_facture_nouveau_numero` | OK |
| 4 Erreurs : second avoir ou avoir d'un avoir 409 `FACTURE_DEJA_ANNULEE`, motif inconnu 400, route des factures de séance 404 | `s6b4_double_avoir_et_routes_croisees` | OK |
| 4 Gardes : sortie d'EFFECTUE refusée (`SEANCE_FACTUREE`, écran et API), détachement refusé (la séance hors facture se détache), réouverture refusée (`PEC_FACTUREE`), tout levé après l'avoir | `GardeSeanceFactureeE2E` (3 tests) | OK |
| 5 Hors accord et au-delà de l'accord non facturés et listés | `s6b5_hors_accord_non_facturee_et_listee`, `s6b5_au_dela_de_l_accord...` (92,000) | OK |
| 5 Accord requis : EN_ATTENTE et REFUSEE refusent avec la raison (API, panneau, dialogue) ; aucune séance facturable ; PEC non confirmée | `s6b5_accord_requis_en_attente_et_refusee`, `s6b5_accord_refuse_pendant_le_dialogue...`, `s6b5_refus_aucune_facturable_et_non_confirmee` | OK |
| 7 Secrétaire : panneau absent, facture CNAM inaccessible, avoir absent, API 403 sur les 4 routes, 401 sans session ; elle facture toujours hors CNAM | `PermissionsFacturePecE2E` (3), `s6b4_secretaire_sans_avoir` | OK |
| 8 Date et année du cabinet (Tunis) | couvert par les tests du back (`s6b8`) ; l'e2e vérifie l'année dans le numéro | OK (partiel) |
| 9 Taux de TVA mémorisé par facture (7 % puis 0 %) | `s6b9_taux_memorise_par_facture` | OK |
| 11 Une seule suite : facture de séance, facture CNAM, facture de séance = 3 numéros consécutifs ; routes croisées 404 | `s6b11_une_seule_suite...` | OK |
| 12 Aucune suppression : DELETE 404/405, DELETE refusé en SQL (rôle applicatif) sur `facture` et `facture_seance`, total = somme des lignes | `s6b12_aucune_suppression_et_coherence` | OK |
| D-69 Encaissement : « facturée à la CNAM, facture n° » (dialogue et détail), lien pour le kiné seulement, disparaît après l'avoir | `GardeSeanceFactureeE2E.d69_...` | OK |
| Impression sans fenêtre (`window.print` remplacé, média `print` émulé : actions masquées, filigranes conservés) | `impression_sans_fenetre_et_feuille_imprimable` | OK |
| Confidentialité (ni téléphone, ni naissance, ni adresse, ni affiliation) | `facture_sans_donnees_inutiles` | OK |
| Séparation entre cabinets : 404 identique à un identifiant inconnu sur génération, lecture, avoir, aperçu et routes de séance, dans les deux sens ; aucune écriture ; suites de numéros indépendantes ; écran | `IsolationFacturePecLot2E` (3) | OK |
| Signaux `ACCORD_REDUIT_APRES_FACTURE` et `SEANCES_NON_FACTUREES`, facture inchangée (SQL) | `GardeSeanceFactureeE2E.signaux_apres_facture...` | OK |

## Bugs

Aucun bug applicatif.

## Remarques (non bloquantes, aucun test rouge)

1. Testabilité front : sur l'avoir, le `data-testid="facture-pec-origine"` est sur le paragraphe, pas sur le lien. Cliquer le paragraphe ne suit pas le lien. Le Page Object `FacturePecPage.suivreOrigine` utilise donc le sélecteur `[data-testid='facture-pec-origine'] a`, seule entorse à la règle « data-testid uniquement ». Suggestion : un testid sur le lien.
2. `POST /pec/{id}/facture` avec `nbSeances = 0` ou `totalTtcMillimes = 0` répond 400 (contrat : minimum 1), pas 409 `AUCUNE_SEANCE_FACTURABLE` ; ce dernier est atteint avec `nbSeances = 1` sur une PEC vide. Conforme au contrat, le front n'envoie jamais 0 (bouton désactivé).
3. Un accord REFUSEE peut être posé sur une PEC déjà confirmée (le test s'appuie dessus) ; le refus de génération se comporte correctement.

## Reproduction

`bash e2e/scripts/stack.sh up` (avec `KINE_E2E_PG_PORT=56432`), puis `cd e2e && mvn test -De2e.db=jdbc:postgresql://localhost:56432/kine` (environ 50 minutes). Lot 2 seul : `-Dtest='FacturePecE2E,FacturePecAvoirE2E,GardeSeanceFactureeE2E,PermissionsFacturePecE2E,IsolationFacturePecLot2E'`.
