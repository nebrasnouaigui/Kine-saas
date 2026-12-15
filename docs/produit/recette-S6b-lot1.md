# Recette S6b, lot 1 (mémoire de séances, aperçu de la facture PEC)

Date : 2026-11-22. Branche `story/s6b-facture-pec`, code NON commité. Pile locale `e2e/scripts/stack.sh` (jar reconstruit, profil demo, PostgreSQL 16 sur le port 56432), Chrome headless. Lot 1 = lecture seule : aucune facture PEC n'existe (la génération, T3, est au lot 2). Données fictives, nettoyage SQL après chaque test (`FacturationE2EBase`). Pile arrêtée à la fin.

## Résultat

- 17 nouveaux tests e2e (MemoireSeancesE2E 6, FacturationPecE2E 9, IsolationFacturePecE2E 2) : 17 verts, 0 rouge, 0 ignoré.
- Non-régression ciblée : 101 tests exécutés (PecE2E 13, PecSuiviE2E 9, PecConfirmationE2E 6, PecAgendaE2E 3, IsolationPecE2E 6, RattachementRetroactifE2E 4, ParametresFacturationE2E 8, ParametresCabinetE2E 4, EncaissementE2E 13, FactureE2E 14, PaiementE2E 9, AgendaE2E 12, AgendaFerieE2E 4) : 101 verts, 3 ignorés (EncaissementE2E 1, FactureE2E 1, AgendaFerieE2E 1 : RTL arabe ou cabinet B déjà utilisé, par `Assumptions`). La suite complète sera rejouée après le lot 2.
- Bugs applicatifs : aucun. Anomalies cosmétiques : voir plus bas.
- Un test historique a dû être mis à jour : `PecE2E.critere11_code_en_double_...` attendait un message sur chacun des champs bureau, année et n° d'ordre ; la correction d'interface demandée (un seul message `pec-code-erreur`) l'invalide volontairement. Il vérifie désormais : un seul `pec-code-erreur`, aucun `pec-bureauCnam/annee/numeroOrdre-erreur`, une seule occurrence du texte dans la page, aucune PEC créée. Les tests `critere11 (correction)` et l'utilitaire de captures ont suivi.

## Critères

| Critère | Test | Résultat |
|---|---|---|
| S6b-6 Mémoire : liste datée des séances EFFECTUE, nombre, première, dernière, fréquence, patient, lien depuis la fiche PEC | `MemoireSeancesE2E.s6b6_memoire_liste_datee_nombre_premiere_derniere_frequence_patient` (10 séances + 1 hors accord : 10 lignes ascendantes numérotées, la séance hors accord absente, information d'écran « 1 séance hors accord non incluse », fréquence 3, aucun montant) | OK |
| S6b-6 PLANIFIE exclues | `s6b6_seances_non_effectuees_exclues` | OK |
| S6b-6 Impression : bouton actif, `window.print` appelé (remplacé, aucune fenêtre), média print émulé : actions, retour et annonce masqués, document, titre, nombre et lignes conservés | `s6b6_impression_rendu_imprimable` | OK |
| S6b-6 PEC sans séance | `s6b6_pec_sans_seance` (message « aucune séance », aucune ligne) | OK |
| S6b-7 Secrétaire : lien absent, route refusée (renvoi hors de `/memoire`), API 403 | `s6b7_secretaire_sans_acces_au_memoire` | OK |
| S6b-7 Audit `READ_MEMOIRE_SEANCES` (+1), `Cache-Control: no-store`, réponse sans téléphone, date de naissance ni adresse, aucune facture ni encaissement créé | `s6b7_memoire_lecture_seule_audit_minimisation` | OK |
| S6b-1 (aperçu) PEC de 10 séances à 11,500 DT, TVA 7 % : TTC 115,000, HT 107,477, TVA 7,523, base « part CNAM » | `FacturationPecE2E.s6b1_apercu_10_seances_ttc_ht_tva` | OK |
| S6b-5 Hors accord exclues du montant et listées « non facturables » avec la raison | `s6b5_hors_accord_exclues_et_listees` | OK |
| S6b-5 Au-delà de l'accord (accord réduit à 8) : 8 facturables, 2 non facturables « au-delà », 92,000 | `s6b5_au_dela_de_l_accord` | OK |
| S6b-9 Taux 0 % : HT = TTC = 115,000, TVA 0,000 | `s6b9_taux_zero_ht_egal_ttc` | OK |
| S6b-5 Bouton « Générer la facture » présent, désactivé, avec son explication | `s6b5_bouton_generer_desactive` | OK |
| S6b-5 Séances prévues : avertissement ; PEC non confirmée : refus affiché, bouton désactivé | `s6b5_avertissement_restantes_et_refus_non_confirmee` | OK |
| S6b-5 Aucune séance facturable | `s6b5_aucune_facturable` | OK |
| S6b-7 Secrétaire : panneau absent, API `/facturation` 403 | `s6b7_secretaire_sans_panneau` | OK |
| Lecture seule : après aperçu (écran et API) et mémoire, nombre de factures, d'encaissements, somme et lignes des compteurs de numérotation inchangés (SQL) | `apercu_et_memoire_ne_consomment_aucun_numero` | OK |
| Isolation : le kiné de B reçoit 404 (code identique à un identifiant inconnu, sans nom ni code de PEC) sur l'aperçu et le mémoire de A | `IsolationFacturePecE2E.cabinet_b_ne_voit_ni_apercu_ni_memoire_de_a_api` | OK |
| Isolation écran : fiche « introuvable », pas de panneau, pas de document mémoire, ni nom ni code de A dans la page | `cabinet_b_ne_voit_rien_de_a_a_l_ecran` | OK |
| Correction d'interface : PEC en double = UN seul message | `PecE2E.critere11_code_en_double_refuse_avec_un_seul_message` | OK |

Les critères 1 (génération), 2, 3, 4, 8, 10, 11, 12 de S6b ne sont pas testables au lot 1 (pas de génération) : lot 2.

## Captures refaites (04, 10c, 12b) et lues

Fichiers dans `docs/produit/captures-blocages/` (1366x900), refaits avec `CapturesBlocagesE2E` (`-De2e.captures=true`).
- 04 (PEC en double) : UN seul message rouge sous la ligne bureau, année, n° d'ordre ; plus de message répété par champ. Les aides « Tapez le code ou le nom du bureau » et « Repris de la fiche patient... » restent dans leur champ, aucun débordement, aucun libellé sur une valeur. OK.
- 10c (Paramètres, mode essai) : les quatre aides (taux, tarif, identifiant, adresse) sont sous leur champ, aucune superposition libellé/valeur. OK.
- 12b (tarif au-dessus du plafond) : champ en rouge, valeur `100000,001` lisible, libellé au-dessus du cadre, aide puis message d'erreur « Le tarif ne peut pas dépasser 100 000 DT » sans chevauchement. OK.
- Défauts bloquants : aucun. Anomalies cosmétiques (non bloquantes, à l'appréciation du reviewer) :
  - COSM-1 (front, 04) : dans le formulaire de PEC, les cases « Année », « N° d'ordre » et « Clé » sont étirées à la hauteur de la case voisine qui porte une aide ; les lignes « Nom de l'assuré » et « Séances prescrites » se touchent (pas d'espace vertical).
  - COSM-2 (front, 10c) : le numéro d'exemple du bandeau d'essai se coupe au tiret (« E- » en fin de ligne, « 0001/2026 » à la suivante). Un `white-space: nowrap` ou un tiret insécable règlerait.

## Remarques

- `FacturationPecE2E.s6b5_au_dela_de_l_accord` s'ignorerait (`Assumptions`) si l'API refusait la réduction d'accord après les séances ; elle l'accepte, le test est vert.
- `AgendaFerieE2E.critere1_bandeau_...` (BUG-1 de `recette-S6a-lot2.md`, rouge un dimanche) est VERT ce dimanche 2026-11-22 : non reproduit ; à ne pas conclure sans rejeu sur plusieurs jours.
- Flaky : aucun test n'a dû être relancé.
- Fichiers ajoutés : pages `MemoirePage`, `FacturationPecPage` ; support `FacturePecE2EBase` ; tests `MemoireSeancesE2E`, `FacturationPecE2E`, `IsolationFacturePecE2E` ; README e2e mis à jour. Rien n'est commité.
