# Recette e2e S-UI-3b et front de D-120 (testeur, 2026-11-26)

Branche `story/s-ui-3b`, RIEN commité. Aucun code applicatif touché (`frontend/`, `backend/` intacts). Seuls `e2e/` et ce document ont changé. Entrée : `recette-S-UI-3b.md` (dev-frontend), section 5.

## 1. Résultat

**Suite complète d'un trait sur pile NEUVE, arbre final (après adaptations) : 309 comptés, 287 exécutés, 287 verts, 0 rouge, 22 ignorés.** Début 10:40:35 UTC, fin 11:36:28 UTC (55 min 53 s, BUILD SUCCESS). Journal : `e2e/.run/full-3b-run2.log`.

Ignorés (22) : 6 RTL (arabe masqué : `AgendaFerieE2E`, `AgendaRtlE2E`, `I18nPatientsE2E`, `PecRtlE2E`, `EncaissementE2E`, `FactureE2E`) et 16 captures (`CapturesBlocagesE2E` 12, `CapturesParcoursE2E` 4, sans `-De2e.captures=true`). Les 16 captures ont ensuite été rejouées à part (section 5).

Historique honnête des passes :

| Passe | Début (UTC) | Résultat | Valeur |
|---|---|---|---|
| 0. `mvn verify` backend complet | 09:15 | 1 405 tests, 0 échec, 0 ignoré, BUILD SUCCESS, 11 min 16 s | voir section 4 |
| 1. SUITE COMPLÈTE, pile neuve, e2e adaptés de la story PAS ENCORE adaptés, mes 4 nouveaux tests inclus | 09:29:59 (fin 10:30:14) | **309 comptés, 273 verts, 14 rouges, 22 ignorés** | VALIDE : sert de diagnostic |
| mise au point | vers 10:32 | les 6 classes concernées (36 tests, 1 ignoré : `RattachementRetroactifE2E.critere19_demo_e9` car pile non neuve) : 35 verts, 0 rouge | non comptée |
| 2. SUITE COMPLÈTE, pile NEUVE de nouveau, après adaptations | 10:40:35 (fin 11:36:28) | **309 comptés, 287 verts, 0 rouge, 22 ignorés** | VALIDE, c'est le résultat final |
| 3. captures optionnelles (16) | 11:36:55 (fin vers 11:43) | 16 comptés, 16 verts | optionnel, voir section 5 |

Les 14 rouges de la passe 1 : 12 sont des attentes de TEXTE devenues fausses sans changement de sens (section 2) ; 2 sont des défauts de MES nouveaux tests (section 3.3). Aucune régression de comportement détectée : les 273 autres tests de la passe 1 étaient verts, et la passe 2 est un run complet distinct (pas de fusion de rejeux).

Méthode : `stack.sh down` du CEO puis `up` avec `KINE_E2E_PG_PORT=56432` (base vierge, jar reconstruit par le `mvn verify` du jour, 10:26 heure locale) ; mon `ng serve` http sur 4301 (`--proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true`, arbre de travail courant) ; `-De2e.front=http://localhost:4301 -De2e.frontApi=http://127.0.0.1:4301 -De2e.db=jdbc:postgresql://localhost:56432/kine`. Le journal du serveur de dev (`e2e/.run/front-4301.log` et `front-4301-b.log`) ne contient aucun « generation failed » ni erreur de compilation avant le lancement des deux suites (je n'ai pas modifié `frontend/` ; je n'ai pas surveillé le journal pendant les 55 minutes de chaque suite). Fenêtre 1400 x 1000 pour les tests existants ; 390 x 844 par émulation CDP pour les nouveaux.

## 2. Tests existants adaptés (texte changé, sens identique)

Règle appliquée : l'intention de chaque assertion est conservée, aucune assertion vidée ni supprimée. Seuls les tests rouges de la passe 1 ont été modifiés. Aucun rouge de comportement.

| Test | Ancienne assertion | Nouvelle assertion | Pourquoi |
|---|---|---|---|
| `PecConfirmationE2E` (5 rouges : `critere12_confirmer_sans_accord_recu`, `critere12_confirmation_impossible_si_champs_manquants`, `critere12_reouverture_auditee`, `critere12_champs_figes_apres_confirmation`, `critere17_deposee_remboursee_impossibles_depuis_s4`), 6 occurrences | cycle `« Confirmée (validation interne) »` (attendreCycle et isEqualTo) | `« Confirmée (validée par le cabinet) »` | U3b.2 : même statut CONFIRMEE, nouveau mot |
| `PecConfirmationE2E.critere12_confirmer_sans_accord_recu` | accord `isEqualToIgnoringCase("Accord en attente")` (« confirmer n'est pas un accord CNAM ») | `isEqualToIgnoringCase("Réponse de la CNAM attendue")` | EN_ATTENTE renommé ; l'intention (la confirmation n'accorde rien) est la même |
| `PecE2E.critere1_creer_une_pec_pour_un_patient_avec_cnam` (ligne 63) | accord « Accord en attente » | « Réponse de la CNAM attendue » | idem |
| `PecE2E.critere18_bureau_inconnu_avertissement_non_bloquant` (ligne 169) | `attendreCycle("Confirmée (validation interne)")` | `attendreCycle("Confirmée (validée par le cabinet)")` | idem |
| `PecSuiviE2E.critere2_accord_reduit` | accord « Accord en attente » (ligne 42) puis `attendreAccord("Accord réduit")` (ligne 50) | « Réponse de la CNAM attendue » puis `attendreAccord("Accord réduit : 8 séances sur 10")` | REDUITE porte maintenant « X séances sur Y » (8 accordées, 10 prescrites dans ce test) |
| `PecSuiviE2E.critere3_a_7_donnees_de_demo` (lignes 124, 132, 142) | `liste.accord(e1)` égal « Accord réduit » ; cycle de e2 « Confirmée (validation interne) » ; accord de d4 « Accord en attente » | « Accord réduit : 8 séances sur 10 » ; « Confirmée (validée par le cabinet) » ; « Réponse de la CNAM attendue » | idem. Les lignes 132 et 142 n'étaient pas encore atteintes quand la ligne 124 a échoué : adaptées avec elle, validées par la passe 2 |
| `PecSuiviE2E.critere5_et_6_alerte_puis_confirmation_hors_accord` (ligne 193) | message de la boîte « hors accord » contient « dépasseraient » | contient « dépasserait » | le message accorde au singulier : « 1 séance dépasserait le nombre de séances accordé par la CNAM. » (une seule séance dépasse dans ce test ; D-109) |
| `PecSuiviE2E.accord_tardif_inferieur_...` (ligne 230) | `attendreAccord("Accord réduit")` | `attendreAccord("Accord réduit : 2 séances sur 6")` | 2 accordées sur 6 prescrites |
| `RattachementRetroactifE2E.critere19_rattacher_une_serie_deja_faite` (ligne 46) | option de série contient « 3 séance(s) », « 3 faite(s) », « 3 sans PEC » | contient « 3 séances », « faites : 3 », « sans PEC : 3 » (texte réel : « Série du 01/02/2027 : 3 séances (faites : 3, sans PEC : 3) ») | pluriels via `comptage` (D-109) |

Le commentaire de classe de `PecConfirmationE2E` suit (« validée par le cabinet »).

### 2.1 Éléments de la liste du dev (section 5) qui n'ont PAS été adaptés : ils sont restés verts

Ils n'ont pas été touchés (règle : on n'adapte que ce qui est rouge). Ces assertions passent telles quelles avec les nouveaux textes, soit parce qu'elles testent par `contains` ou par code, soit parce que la méthode du Page Object n'est pas assertée :
`EncaissementE2E` (ligne 58), `FacturePecE2E` (ligne 47, `contains("facture d'essai")` et « sans valeur fiscale »), `FacturationPecPage.refus()` / `modeEssai()` / `facturables()` / `avertissementRestantes` (`FacturationPecE2E`, `FacturePecE2E`, `IsolationFacturePecE2E`), `EncaissementDetailPage.statut()` (jamais assertée par texte), `EncaissementDialogPage` bouton `paiement-enregistrer` (cliqué par testid, `PaiementE2E`, `CaisseE2E`), `detail-imprimer-recu` et `detail-imprimer-facture` (cliqués après un paiement : présents), `avoir-confirmer` (cliqué par testid), `MemoireSeancesE2E`, agenda `EFFECTUE` (`AgendaE2E`, `SerieJoursFeriesE2E`, `PecSuiviE2E` attendent `data-statut`, qui reste `EFFECTUE`, pas le `data-code`). Conséquence : ces points ne sont pas couverts par une assertion sur le NOUVEAU texte, sauf là où mes nouveaux tests le font (section 3).

## 3. Nouveaux e2e

### 3.1 `e2e/tests/FacturePecMobileE2E.java` (E1, 390 x 844, 3 tests, verts en passe 2)

| Test | Vérifie |
|---|---|
| `kine_apercu_generation_avoir_nouvelle_facture` | KINÉ : aperçu (3 séances facturables, « faites » = 3, aucun refus), sans défilement horizontal ; boîte de génération (mode essai « sans valeur fiscale », sans défilement horizontal) ; facture générée (numéro de la suite d'essai `E-xxxx/année` attendu = compteur + 1, titre d'essai, boutons Imprimer et Avoir) ; avoir : aide non vide ; CAS D'ERREUR : confirmer sans motif = `avoir-motif-erreur` et aucune facture écrite (base : 1) ; motif choisi, avoir émis (type « avoir », 2 factures en base) ; retour à la facture d'origine = filigrane « annulée » ; « nouvelle facture » : 3 séances de nouveau facturables et bouton de génération présent |
| `secretaire_lecture_seule` | SECRÉTAIRE : fiche PEC lisible ; l'étape de facture dit « La facture CNAM est gérée par le kiné. » ; aucun bouton `facturation-titre`, `facturation-generer`, `pec-apercu-facture`, `pec-imprimer-facture`, `pec-confirmer`, aucun `action-reservee` ; `/factures-pec/:id` refusée à l'écran (aucun document, ni le numéro ni le nom du patient) ; API : GET aperçu et POST avoir = 403 ; aucune écriture (nombre de factures et compteur d'essai inchangés) |
| `kine_b_ne_voit_pas_la_facture_de_a` | SÉPARATION DES CABINETS : kiné du cabinet B (2e navigateur, 390 px) ouvre `/factures-pec/<facture de A>` : état d'erreur, aucun document, ni nom du patient, ni code PEC, ni numéro de A ; fiche `/pec/<PEC de A>` : « introuvable » ou erreur de chargement, aucun panneau de facturation, aucun nom ni code |

### 3.2 `e2e/tests/AgendaStatutPaiementE2E.java` (D-120, 390 x 844, 1 test, vert en passe 2)

`carte_agenda_a_encaisser_partiel_payee` : séance faite aujourd'hui d'un patient hors CNAM. Carte : `data-code` EFFECTUE, texte « Faite », bouton « Encaisser » ; ouverture de l'encaissement (tarif 11,500 DT) puis fermeture sans payer : `EFFECTUE_A_ENCAISSER` « Faite, à encaisser », bouton « Encaisser » ; paiement de 5 DT puis fermeture : `EFFECTUE_PARTIEL` « Faite, paiement partiel », bouton « Encaisser le reste » ; paiement de 6,5 DT puis fermeture : `EFFECTUE_PAYEE` « Faite et payée » ; `data-statut` reste `EFFECTUE` ; aucun défilement horizontal. Cela vérifie de bout en bout la relecture de l'agenda à la fermeture de la boîte (défaut trouvé par le dev dans Chrome) avec le nouveau champ `encaissement` du back.

### 3.3 Défauts de MES tests, corrigés avant la passe 2 (pas des bugs de l'application)

1. `AgendaStatutPaiementE2E` : j'attendais le résumé dès l'ouverture de la boîte pour une séance déjà ouverte ; la boîte s'ouvre toujours sur l'étape du tarif (rappel idempotent de `POST /encaissements`). Corrigé par `ouvrirEtAttendreResume()`, comme les e2e S6a existants.
2. `FacturePecMobileE2E.secretaire_lecture_seule` : j'attendais « À faire par le kiné » (`action-reservee`) sur la fiche PEC. Le dev a décidé (D-134, mutant M5) que la facture est INCONNUE de la secrétaire : aucune action n'est proposée, l'étape de facture dit « La facture CNAM est gérée par le kiné. ». Mon attente était fausse ; corrigée, et l'absence de `action-reservee` est désormais assertée. Voir remarque en section 6.

## 4. Backend : `mvn verify` complet (09:15 UTC, 11 min 16 s)

`BUILD SUCCESS`. **1 405 tests, 0 échec, 0 erreur, 0 ignoré** (surefire, tous les tests passent par `test`, aucun test d'intégration séparé). Dont `ArchitectureTest` 39 et `AgendaEncaissementApiTest` 9 (le nouveau champ `encaissement` de `GET /rendez-vous`, 9 verts). Le jar du 26/11 (10:26 heure locale) est celui des deux suites e2e et de la pile remise au CEO.

Vérifié aussi à la main sur la pile remise (section 7) : `GET /api/v1/rendez-vous?from=2026-11-20&to=2026-12-10` renvoie la clé `encaissement` sur les séances EFFECTUE (42 occurrences sur 153 identifiants de la réponse, par exemple `"encaissement":{"statut":"SOLDE","soldeMillimes":0}`).

## 5. Captures optionnelles

`-De2e.captures=true -De2e.captures.dir=.run/captures-3b` (images dans `e2e/.run/captures-3b`, PAS dans `docs/`, rien de versionné touché) : `CapturesBlocagesE2E` 12 verts, `CapturesParcoursE2E` 4 verts (début 11:36:55 UTC, environ 6 min). 48 fichiers écrits. Les captures n'ont pas été relues visuellement. Les captures de `docs/produit/captures-parcours/` ne sont pas régénérées (D-130 reste ouverte).

## 6. Bugs et points d'attention

Aucun bug applicatif trouvé, aucune régression. Les 14 rouges de la passe 1 étaient des textes (12) ou des erreurs de mes tests (2).

À signaler au dev ou au CEO, hors critères :
- La liste du dev (section 5) annonçait des e2e à adapter qui n'ont pas eu à l'être (section 2.1) : 14 rouges réels, dont les 12 de la section 2. Aucun e2e oublié par la liste : tous les rouges y figuraient.
- Secrétaire sur la fiche PEC : à la différence de la carte d'agenda, la fiche ne dit PAS « À faire par le kiné » pour la facture, seulement une phrase d'information dans l'étape (« La facture CNAM est gérée par le kiné. »). Conforme à D-134, mais le plan (E1 : « lecture seule en secrétaire ») et le libellé du CEO pouvaient laisser attendre « À faire par ». À trancher : si on veut le texte « À faire par le kiné », D-134 doit changer.
- Les testids `etape-FACTURE`, `facturation-*`, `facture-pec-*`, `avoir-*`, `rdv-encaisser-*`, `rdv-statut-*` (avec `data-code` `EFFECTUE_A_ENCAISSER`, `EFFECTUE_PARTIEL`, `EFFECTUE_PAYEE`) sont désormais utilisés par des e2e : à garder stables.
- Entorses à « data-testid uniquement » : aucune nouvelle. Les nouveaux tests lisent des éléments par `[data-testid='...']` directement dans la classe de test (pratique déjà présente dans `AgendaFicheMobileE2E`), sans classe CSS ni balise métier.
- Un test à 390 px exige `scrollIntoView` avant chaque clic en bas de page (la barre basse fixe recouvre sinon le bouton) : c'est le piège connu des e2e mobiles, géré dans les nouveaux tests.

## 7. Limites (ce qui n'est PAS asserté)

- Aucun rendu sur téléphone réel ni lecteur d'écran ; l'émulation CDP 390 x 844 n'est pas un navigateur mobile.
- Pas de test RTL des nouvelles pages (arabe masqué, 6 tests ignorés dans la suite).
- L'impression (`window.print`), le filigrane en bas derrière le contenu et son opacité ne sont pas assertés par e2e (couverts en unitaire par le dev).
- Les textes du stepper PEC (« Réponse de la CNAM attendue », attente d'un tiers sans bouton), les alertes Erreur/Attention/Neutre de la fiche PEC, les messages de déblocage `PEC_REFUSEE` et les motifs de blocage du panneau (U3b.3, U3b.4), la raison ET la conséquence des séances exclues (U3b.5) : seuls les composants unitaires les vérifient. Aucun e2e ne les lit sur un vrai back, hors les textes modifiés listés en section 2.
- Boîte d'encaissement plein écran sous 768 px : seule l'absence de débordement horizontal est assertée, pas les dimensions de la boîte.
- « Rien à payer par le patient » (reste à charge 0), « Rouvrir » un encaissement abandonné, « Remettre la facture » (hors CNAM) : non couverts par un e2e de ce passage.
- L'encaissement de l'agenda est testé pour un patient hors CNAM seulement ; la séance avec PEC en attente d'accord (« Faite, accord en attente ») n'est pas rejouée en e2e.
- Le premier test mobile n'imprime ni n'ouvre le document du reçu.
- T9 (hors périmètre du dev) et les rubriques repliables de la fiche patient (D-126) : non testés.

## 8. Remise en service pour le téléphone du CEO

Après les suites : `stack.sh down` puis `up` (pile NEUVE, base vierge de toute donnée de test), avec le NOUVEAU jar ; mon `ng serve` 4301 ARRÊTÉ ; le `ng serve` http 4200 lancé par `stack.sh` arrêté et remplacé par `ng serve --proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true --ssl --port 4200` lancé depuis `frontend/` (journal `e2e/.run/front-https.log`).

Vérifié par curl : `https://localhost:4200/` 200 ; `https://localhost:4200/api/v1/config` 200 ; `http://localhost:8080/api/v1/config` : `{"environnement":"DEMO","donneesFictives":true}` ; `GET /api/v1/rendez-vous` contient la clé `encaissement` (section 4). PG `kine-e2e-pg` sur 56432 en service. Conteneurs n8n et job-ops non touchés (toujours « Up »). Les e2e ne peuvent plus viser ce serveur https (certificat auto-signé) : pour rejouer, repasser par un `ng serve` http sur un autre port.

## 9. Fichiers modifiés ou ajoutés (tous sous `e2e/` sauf ce document)

Ajoutés : `e2e/tests/FacturePecMobileE2E.java`, `e2e/tests/AgendaStatutPaiementE2E.java`. Modifiés : `e2e/tests/PecConfirmationE2E.java`, `PecE2E.java`, `PecSuiviE2E.java`, `RattachementRetroactifE2E.java`. Aucun Page Object modifié.
