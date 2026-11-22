# Recette S6a lot 1 : paramètres de facturation, ouverture de l'encaissement, facture hors CNAM en mode essai, avoir, impression

Date : 2026-11-21, rejeu après les correctifs de la revue le 2026-11-22. Testeur : agent QA e2e. Branche `story/s6a-encaissement` (code non commité : back 1024 tests verts, front 710 verts selon le CEO). Périmètre : tranches T1, T2 et T3 de `docs/architecture/plan-S6a-encaissement-recu.md` v0.2 (sections 3, 5, 7, 9, 11), ADR-028. Les tranches T4 à T9 (paiements, reçu, annulation de paiement, caisse, impayés, régularisation) ne sont PAS dans ce lot et n'ont pas été testées.
Données : patients FICTIFS uniques `Zz<hex>`, e-mails `@example.test`, identifiant fiscal et adresse d'émetteur fictifs, séances isolées à 18h00 dans les semaines à venir (créneau que la démo n'occupe pas). Aucune donnée réelle.
Artefacts testés : jar reconstruit (`mvn -q package -DskipTests`), front `ng serve` sur les sources actuelles (configuration par défaut, proxy `/api`), PILE NEUVE (PostgreSQL 16 Docker port 56432, V5 modifiée sur place, back profil demo), Chrome headless, Selenium 4.52.

## 1. Résultat

- **REJEU après les correctifs de la revue (back 1047, front 724 ; jar reconstruit, pile NEUVE, jar plus récent que tous les sources) : tests S6a lot 1 : 36 tests, 34 verts, 0 rouge, 2 ignorés** (RTL) : `ParametresFacturationE2E` 8 (+M-1, +M-2), `EncaissementE2E` 13 (+M-2 dialogue ; 1 ignoré), `FactureE2E` 14 (1 ignoré ; titre d'essai ajouté aux tests de facture et d'avoir). Non-régression : 34/34 verts. Total de l'exécution : 70 tests demandés, 69 comptés par surefire (dont 2 ignorés), BUILD SUCCESS. (Première exécution, avant correctifs : 32 tests S6a, 30 verts, 2 ignorés.)
- Nouveaux tests du rejeu : M-1 `t1`/`m1_effacer_identifiant_fiscal_et_adresse_depuis_l_ecran` (champs vidés à l'écran puis enregistrés = effacés en API, SQL et relecture ; tarif vidé = erreur de champ, rien d'écrit), M-2 `m2_plafond_des_montants` (écran Paramètres : 100 000,001 DT refusé ; API 400 OUT_OF_RANGE pour 100 000 001 millimes ; plafond exact 100 000 000 accepté) et `EncaissementE2E.m2_plafond_du_tarif_d_encaissement` (dialogue refusé, API ouvrir 400 OUT_OF_RANGE, 100 000 DT accepté), titre d'essai (`facture-titre-essai` = « d'essai », h1 « Facture d'essai » et « Avoir d'essai » ; `facture-type` garde « Facture »/« Avoir »). Aucun test existant assoupli ni modifié dans ses assertions.
- **Aucun bug applicatif trouvé** dans le périmètre testé. Quatre observations (section 4).
- Échecs de rédaction de MES tests, corrigés (pas des bugs du produit) : clic intercepté par le libellé flottant d'un champ vide (saisie sans clic, comme `PecFormulairePage`) ; le corps d'un 404 reprend le chemin demandé (`instance`), l'assertion « aucune donnée de A » a été affinée (comparaison au 404 d'un identifiant inconnu après normalisation de l'identifiant fourni par l'appelant).
- Non-régression (échantillon, pas la suite complète de 171 tests qui sera rejouée après le lot 2) : voir section 5.
- Aucun code applicatif modifié. Seuls des fichiers sous `e2e/` ont changé (ajouts), plus ce rapport.

## 2. Résultats par critère

| Critère | Résultat | Test(s) |
|---|---|---|
| T1 : le kiné règle TVA (en %), tarif par défaut (en DT), identifiant fiscal, adresse ; relus ; audit `{ancien, nouveau}` | OK | `ParametresFacturationE2E.t1_1_...` : 5 % = 500 points de base, 30,500 DT = 30 500 millimes entiers (API et SQL), relecture après rechargement (« 5 », « 30,500 »), audit `UPDATE_CABINET_PARAMETRES` +1 avec « ancien » et « nouveau », aucun nom de patient dans le détail |
| T1 : bornes de la TVA (0 %, 100 %, 5,25 %) | OK | `t1_2_bornes_de_la_tva` (0, 10 000, 525 points de base ; relu « 0 » et « 5,25 ») |
| T1 : validations par champ (écran et API) | OK | `t1_3_validations_ecran_et_api` : TVA 101 et « abc », tarif 0 et 12,3456 refusés à l'écran, erreur sur le seul champ fautif, rien écrit (SQL) ; API : 400 `OUT_OF_RANGE` (TVA 10 001 et -1, tarif 0), 400 `INVALID_LENGTH` (identifiant fiscal 41, adresse 201) |
| T1 : bandeau « mode essai », `facturationReelle` faux, non modifiable par l'API | OK | `t1_4_bandeau_mode_essai` (bandeau « Mode essai ... sans valeur fiscale », aide TVA « pas validé par un comptable », un `facturationReelle: true` envoyé par le client est sans effet, aucune ligne `validation_facturation`) |
| T1 : la secrétaire ne modifie pas | OK | `t1_5_...` : pas de menu Paramètres, `/parametres` redirige, aucun champ ; GET 200 ; PATCH 403, aucune écriture (SQL) ; 401 sans session |
| T1 : isolation des paramètres A/B | OK | `t1_6_isolation_des_parametres` (B règle 0 %, 40,000 DT et son adresse : A inchangé ; A règle 3 % : B inchangé) |
| T2 / S6a-6, S6a-10 : hors CNAM, tarif par défaut prérempli, reste = tarif complet, aucune part, document facture, essai signalé | OK | `EncaissementE2E.s6a6_...` (tarif « 26,500 » prérempli ; total 26,500 DT, reste 26,500 DT ; part CNAM absente ; « facture d'essai, sans valeur fiscale » avant l'émission ; SQL : pec_id nul, part 0, OUVERTE ; audit `CREATE_ENCAISSEMENT` +1) |
| T2 / S6a-1 : séance avec PEC (CNAM 11,500, séance 26,500) : part 11,500, reste 15,000, reçu, pas de facture | OK | `s6a1_seance_avec_pec` (écran, API `typeDocument = RECU`, SQL 26500/11500/15000, facture refusée : 409 `DOCUMENT_NON_FACTURABLE`, aucune facture écrite) |
| T2 : séance hors accord -> part 0, reste = tarif complet, facture | OK | `seance_hors_accord_est_facturee` |
| T2 : PEC sans tarif -> `TARIF_PEC_MANQUANT`, part 0, reçu | OK | `pec_sans_tarif_avertit` (avertissement à l'écran et dans l'API) |
| T2 : total <= part -> reste 0, « rien à payer », aucun document | OK | `tarif_inferieur_a_la_part_cnam_rien_a_payer` |
| T2 / S6a-10 : sans défaut, tarif obligatoire ; 400 `REQUIRED` sur `tarifTotalMillimes` | OK | `tarif_obligatoire_sans_defaut` (erreur par champ, texte et 0 refusés, aucun appel : rien en base ; API 400 ; saisie « 11,5 » acceptée) |
| T2 : idempotence de l'ouverture | OK | `ouverture_idempotente` (201 puis 200, même id, une ligne SQL, instantané conservé même avec un autre tarif, dialogue rouvert) |
| T2 / S6a-12 : l'instantané n'est pas modifié par un changement ultérieur du tarif du cabinet ou de la PEC | OK | `instantane_non_modifie_...` (SQL identique avant/après) |
| T2 : séance non EFFECTUE : pas de bouton ; 409 `SEANCE_NON_EFFECTUEE` | OK | `seance_non_effectuee_ne_s_encaisse_pas` |
| T2 : saisie du tarif (virgule ou point), abandon sans écriture | OK | `saisie_du_tarif_et_abandon` |
| T2 : la secrétaire encaisse (permission ENCAISSER) | OK | `la_secretaire_ouvre_l_encaissement` |
| T3 : facture hors CNAM 11,500 en mode essai : numéro `E-000n/année`, filigrane, HT 10,748 + TVA 0,752 = TTC 11,500 à 7 %, émetteur et patient copiés, suite réelle non consommée, audits | OK | `FactureE2E.facture_hors_cnam_en_mode_essai` (écran, SQL : essai vrai, EMISE, numéro = précédent + 1, aucune ligne `FACTURE` dans `compteur_numerotation`, `CREATE_FACTURE` +1 et `READ_FACTURE` audités) |
| T3 : calculs et arrondis à 7 % | OK | `calculs_et_arrondis_a_7_pour_cent` : 26,500 -> 24,766 / 1,734 (écran) ; 115 000 -> 107 477 / 7 523 ; 138 000 -> 128 972 / 9 028 ; 172 500 -> 161 215 / 11 285 ; 11 500 -> 10 748 / 752 ; 1 et 999 millimes : HT + TVA = TTC |
| T3 / S6b-9 : taux mémorisé par facture (0 % ensuite, première inchangée) | OK | `taux_memorise_par_facture` (API, SQL, écran) |
| T3 / S6b-8 : numérotation sans trou, avoir dans la même suite | OK | `numerotation_sans_trou` (n+1, n+2, n+3, avoir n+4 ; suite du cabinet 1..max sans trou ; compteur = n+4) |
| T3 : idempotence de l'émission | OK | `emission_idempotente` (201 puis 200, même id, un seul numéro consommé ; dialogue rouvert : « Voir la facture », plus « Émettre ») |
| T3 : séance hors accord facturée ; séance avec PEC refusée sans consommer de numéro | OK | `facture_hors_accord_et_refus_avec_pec` |
| T3 / S6b-4 : avoir par le kiné (motif obligatoire, montants négatifs, propre numéro, lien vers l'origine, origine annulée numéro conservé, audit) | OK | `avoir_par_le_kine` (sans motif : erreur et aucun avoir ; « Erreur de montant » ; TTC -11,500, HT -10,748, TVA -0,752 ; filigrane essai sur l'avoir ; pas d'avoir sur un avoir ; lien d'origine : filigrane « Annulée », plus d'action d'avoir ; SQL ; `CREATE_AVOIR` +1) |
| T3 : nouvelle facture après avoir = nouveau numéro (`..._suite_avoir_a_confirmer`) ; deuxième avoir, avoir d'un avoir, motif inconnu refusés | OK | `nouvelle_facture_apres_avoir_...` (409 `FACTURE_DEJA_ANNULEE` x2, 400 motif inconnu, nouvelle facture par l'écran numéro n+3) |
| T3 : la secrétaire émet et lit, pas d'avoir (403) | OK | `la_secretaire_emet_mais_n_annule_pas` (bouton d'avoir absent, GET 200, POST avoir 403, 401 sans session) |
| T3 : impression | OK avec réserve | `impression_bouton_et_feuille_imprimable` : bouton présent et actif ; clic = appel de `window.print` (REMPLACÉ par un compteur) ; média print émulé (CDP) : actions masquées, document, numéro et filigranes d'essai et d'annulation conservés. **`window.print` réel (boîte d'impression, PDF) NON EXERCÉ** : impossible en headless |
| T3 : isolation A/B (404 uniforme) | OK | `isolation_entre_cabinets` : depuis B, lecture d'encaissement, lecture de facture, émission, avoir, ouverture d'une séance de A : 404, corps identique (après normalisation de l'identifiant demandé) à celui d'un identifiant inconnu ; aucune écriture dans A ni B ; écran de B : erreur, aucun document, ni nom ni numéro de A |
| Confidentialité des réponses | OK | `confidentialite_des_reponses` : encaissement, facture, avoir et relectures sans téléphone, date de naissance, adresse, pièce, affiliation ; l'écran non plus ; le nom du patient figure sur la facture (instantané légal) |
| Première facture d'essai d'un cabinet vierge = E-0001/année | OK | `premiere_facture_d_essai_est_E_0001` (cabinet B, nettoyé ensuite) |
| Arabe : RTL | IGNORÉ | `EncaissementE2E.rtl_dialogue_encaissement`, `FactureE2E.rtl_facture` (`@Disabled` : arabe masqué, dette D-41) |

Non testés (hors lot 1 ou non exerçables par l'interface) : paiements, reçu `R-`, annulation de paiement, caisse, impayés, solde du patient, garde du statut de séance, régularisation, correction (T4 à T8) ; courses d'ouverture simultanée et de numérotation à 20 threads (couvertes par les tests d'intégration du back) ; échec après allocation de numéro (rollback) ; changement de jour à minuit (31 décembre 23:30 UTC) ; levée du mode essai (ligne `validation_facturation`, réservée à l'exploitant) ; impression réelle.

## 3. Cas d'erreur et séparation entre cabinets (récapitulatif)

- Erreurs : TVA hors bornes et non numérique, tarif 0 et à 4 décimales, identifiant fiscal et adresse trop longs, tarif absent sans défaut (`REQUIRED`), séance non effectuée, facture d'un document reçu, deuxième avoir et avoir d'un avoir, motif inconnu, droits (secrétaire 403, anonyme 401).
- Séparation : paramètres de A et B indépendants ; 404 uniforme depuis B sur toutes les routes testées ; aucune écriture croisée ; numérotation de B indépendante (E-0001 chez B alors que A a ses propres numéros) ; l'adresse de l'émetteur de B n'hérite pas de celle de A.

## 4. Anomalies et observations

### 4.1 Bugs
Aucun bug applicatif.

### 4.2 Observations (non bloquantes, à arbitrer)
1. **(Constat de la première exécution ; au rejeu la démo S6a est chargée : 5 encaissements et 1 facture d'essai E-0001 sur les patients de démo, conservés ; le cabinet A n'a toujours pas de tarif par défaut ni d'identifiant fiscal)** Données de démonstration S6a absentes de cette pile (plan section 9 : tarif par défaut 26 500, identifiant fiscal et adresse fictifs, factures E-0001 à E-0006, reçus) : le cabinet A démarre avec TVA 700, SANS tarif par défaut, SANS identifiant fiscal ni adresse, et aucune facture (`compteur_numerotation` vide). `EncaissementDemo` n'est donc pas dans ce lot (plan : T9). Les tests posent eux-mêmes les paramètres dont ils ont besoin et calculent le numéro attendu à partir de l'état de la base (précédent + 1) ; ils resteront valables quand la démo sera chargée.
2. **[BUG CORRIGÉ, M-1, vérifié au rejeu]** Écran Paramètres : un tarif par défaut, un identifiant fiscal ou une adresse VIDÉ n'était jamais envoyé (lecture de `parametres.component.ts`, `champsModifies()` ignore les champs vides ; commentaire « absent ou nul = inchangé »). Pour le tarif c'est conforme au contrat (le tarif ne s'efface pas par l'API) ; pour l'identifiant fiscal et l'adresse, le contrat dit qu'une chaîne vide les EFFACE : l'écran ne permet donc pas de les effacer. Corrigé : l'écran envoie une chaîne vide (effacement) ; le tarif vidé donne une erreur de champ. Vérifié en e2e (M-1).
3. L'URL d'erreur 404 reprend le chemin demandé (`instance`) : sans fuite (c'est l'identifiant fourni par l'appelant), identique pour un identifiant de A ou inconnu.
4. Un cabinet en mode essai n'a pas de chemin de levée par l'interface : voulu (garde-fou QO-42). Les tests ne le lèvent pas.

## 5. Non-régression (échantillon)

Exécutée sur la même pile, après les tests S6a : **34 tests, 34 verts, 0 rouge, 0 ignoré** (BUILD SUCCESS, 6 min 49 s) : `AgendaE2E` 12, `ConnexionE2E` 7 (famille S1), `SecretaireE2E` 8 (famille S2), `ParametresCabinetE2E` 4, `PecAgendaE2E` 3. Aucun test existant modifié. La suite complète (171 tests, 4 ignorés avant S6a) n'a PAS été lancée : à rejouer après le lot 2.

## 6. Méthode, nettoyage et état final de la base

- Chaque test crée ses patients (`patient()`), ses séances (série d'une séance à 18h00, marquée EFFECTUE par l'API) et lit les numéros attendus dans la base.
- Une séance encaissée ou facturée ne peut plus quitter EFFECTUE (garde prévue en T8) et l'application ne supprime jamais rien : `FacturationE2EBase` supprime donc par SQL (rôle propriétaire), après chaque test et AVANT l'annulation des rendez-vous, les avoirs, factures et encaissements des seuls patients fictifs du test, puis recale `compteur_numerotation` sur le plus grand numéro restant (ligne supprimée s'il ne reste rien) : la suite de numéros reste sans trou. Les paramètres de facturation du cabinet A sont remis à leur valeur d'avant le test ; ceux de B aussi dans le test d'isolation. Le journal d'audit n'est jamais modifié.
- État vérifié après le rejeu : seules les données de la démo S6a restent (5 encaissements, 1 facture E-0001, compteur à 1, patients de démo), aucune donnée de test ; avant la démo : 0 encaissement, 0 facture, 0 ligne de compteur, paramètres des cabinets A et B revenus à (700, sans tarif, sans identifiant fiscal, sans adresse).
- Données conservées : patients fictifs `Zz...`, séances annulées, lignes d'audit.

## 7. Fichiers

Tests : `e2e/tests/ParametresFacturationE2E.java`, `EncaissementE2E.java`, `FactureE2E.java`. Page Objects : `e2e/pages/ParametresFacturationPage.java`, `AgendaEncaissementPage.java`, `EncaissementDialogPage.java`, `FacturePage.java`, `AvoirDialogPage.java`. Support : `e2e/support/FacturationApi.java`, `FacturationDb.java`, `FacturationE2EBase.java`.
