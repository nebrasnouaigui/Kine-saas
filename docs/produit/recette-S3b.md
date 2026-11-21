# Recette S3b : jours fériés du cabinet (saisie, saut dans les séries, bandeau d'agenda)

Date : 2026-11-21. Testeur : agent QA e2e. Branche `story/s3b-jours-feries` (code non commité). Périmètre : critères S3b-1.1 à 9, S3b-2.1 à 11, S3b-3.1 à 6 de `docs/architecture/plan-S3b-jours-feries.md` v0.1 (sections 5 et 8), ADR-027.
Données : aucune donnée de démonstration de férié (la démo n'en précharge pas, vérifié par `critere7_aucun_ferie_precharge`). Chaque test saisit ses propres jours fériés avec des libellés FICTIFS (`Férié fictif Zz<hex>`), à des dates relatives à l'horloge du cabinet (Africa/Tunis : mercredis des semaines 7 à 31 à partir d'aujourd'hui, séries à 20h00 que la démo n'occupe pas). Patients fictifs `Zz<hex>`. Aucune donnée réelle.
Artefacts testés : jar reconstruit (`mvn -q package -DskipTests` dans `backend/`) et front servi par `ng serve` depuis les sources actuelles (configuration par défaut, proxy `/api`), pile NEUVE (PostgreSQL 16 Docker, port 56432, back profil demo, Chrome 157 headless, Selenium 4.52).

## 1. Résultat

- **Suite complète (S1 à S4 + S3b), pile neuve : 171 tests, 167 verts, 0 rouge, 4 ignorés** (RTL arabe : S2, S3, S4 et S3b), BUILD SUCCESS, 28 min. Les 146 tests S1 à S4 sont verts SANS aucune modification de test existant (aucune régression, y compris `AgendaE2E`, `RattachementRetroactifE2E` rejoué sur pile neuve).
- S3b : 25 tests (24 exécutés, tous verts, 1 ignoré) : `JoursFeriesE2E` 8, `SerieJoursFeriesE2E` 10, `AgendaFerieE2E` 4 (dont 1 ignoré), `IsolationJoursFeriesE2E` 3.
- **Aucun bug applicatif trouvé.** Deux échecs de la première exécution (`critere2_doublon_refuse`, `critere4_suppression_avec_confirmation`) étaient des erreurs de MON test (voir 4.2), pas du produit.
- Aucun code applicatif modifié. Seuls des fichiers sous `e2e/` ont changé (ajouts ; `Db` et `SerieDialogPage` étendus sans toucher l'existant).

### 1 bis. Rejeu après les correctifs de la revue S3b (2026-11-21)
Jar reconstruit, pile neuve : **171 tests, 170 verts, 1 rouge intermittent, 4 ignorés** (28 min 46 s). Le rouge est `ParametresCabinetE2E.parametres_duree_hors_bornes_refusee` (S3, ligne 93) : l'assertion `erreurDureeAffichee()` est lue IMMÉDIATEMENT après `enregistrer()`, sans attente explicite, donc dépend de la vitesse de rendu Angular. Relancé seul 3 fois : 3 verts. Course du test existant (non modifié, non assouplie), pas une régression des correctifs ; correctif de test proposé : attendre l'apparition du message d'erreur (`WebDriverWait`) avant l'assertion. Les tests S3b sont tous verts avec les nouveaux testid (`jours-feries-erreur-ajout` pour les erreurs d'ajout et de suppression, `jours-feries-erreur` pour le chargement : seule `JoursFeriesPage` les utilise, aucune autre page ne dépend de l'ancien). Balayage des fériés de test (D-45) ajouté aussi dans `E2EBase.@BeforeAll`.

## 2. Résultats par critère

| Critère | Résultat | Test(s) |
|---|---|---|
| S3b-1.1 la kiné ajoute un férié (date + libellé) : ligne triée par date, audit `CREATE_JOUR_FERIE` `{jour, libelle}` sans patient | OK | `JoursFeriesE2E.critere1_...` : ajout de la date tardive puis de la précoce, ordre d'affichage correct, message « Jour férié ajouté », SQL (2 lignes, libellé), API triée, audit (+2, `details` contient jour et libellé, `patient_id` nul, ressource `JOUR_FERIE`). Une date d'une autre année bascule seule sur cette année |
| S3b-1.2 doublon : 409 `JOUR_FERIE_DEJA_EXISTANT`, rien de plus ; même jour accepté dans un autre cabinet | OK (course simultanée NON TESTÉE en e2e) | `critere2_doublon_refuse` (API 409 + code ; écran : « déjà dans la liste », ancien libellé conservé, 1 ligne SQL, aucun audit de création en plus), `IsolationJoursFeriesE2E.critere6_api_...` (même jour accepté dans B, doublon dans B refusé) |
| S3b-1.3 validations par champ ; arabe relu à l'identique | OK | `critere3_validations` : écran (formulaire vide : erreurs date ET libellé sans appel ; libellé d'espaces refusé), API 400 `VALIDATION_ERROR` pour libellé d'espaces, 81 caractères (`INVALID_LENGTH`), date absente (`REQUIRED`), 1999-12-31 et 2101-01-01 (`OUT_OF_RANGE`), date mal formée ; rien écrit ; 80 caractères acceptés ; libellé arabe relu à l'identique (API et SQL) |
| S3b-1.4 suppression : 204, ligne disparue (SQL), `DELETE_JOUR_FERIE` auditée ; deux fois : 404 | OK | `critere4_suppression_avec_confirmation` : confirmation demandée, Annuler ne supprime rien (SQL, audit inchangé), Confirmer : ligne disparue, message « supprimé », suppression physique, audit `{jour, libelle}` sans patient, 2e `DELETE` : 404, page rechargée sans la ligne |
| S3b-1.5 secrétaire : GET 200, POST et DELETE 403, 401 anonyme, écran refusé | OK | `critere5_secretaire_en_lecture_seule` : lecture API 200, POST et DELETE 403, férié intact, aucune écriture d'audit ; anonyme 401 sur GET, POST, DELETE ; écran : pas de menu Paramètres, `/parametres` redirige vers l'agenda, ni section, ni formulaire, ni bouton « Supprimer » |
| S3b-1.6 deux cabinets : B ne voit rien de A, `DELETE` depuis B : 404 uniforme | OK | `IsolationJoursFeriesE2E.critere6_api_...` (liste de B égale à `[]`, ni libellé ni id de A ; `DELETE` de l'id de A depuis B : 404, même code et même message qu'un UUID inconnu ; ligne de A intacte ; A ne peut pas supprimer celui de B ; journaux séparés, aucun `DELETE_JOUR_FERIE` chez B) et `critere6_ecran_...` (Paramètres de B vide, libellé de A absent de la page, B ajoute le sien, A inchangé, agenda de B sans bandeau pour le jour de A, avec celui de B) |
| S3b-1.7 cabinet neuf / démo : table vide | OK | `critere7_aucun_ferie_precharge` (API, SQL cabinets A et B, écran « Aucun jour férié saisi ») |
| S3b-1.8 `from > to` ou plus de 366 jours : 400 | OK | `critere8_periode_invalide` (400 dans les deux cas, 200 pour 366 jours et pour `from = to`, secrétaire aussi) |
| S3b-1.9 échec d'audit : ajout et suppression échouent | NON TESTABLE en e2e (couvert par le back) | injection d'une panne d'audit impossible par l'interface |
| S3b-2.1 série lun/mer/ven 10 séances avec un férié le mercredi : 10 séances, aucune le férié, férié listé en simulation ET création | OK | `SerieJoursFeriesE2E.critere1_et_11_...` (écran) et `critere1_api_...` : simulation 10 occurrences, `nombreConflits` 0, `joursFeriesSautes = [{jour, libellé}]` ; création 10 rendez-vous, mêmes dates que la simulation, `datesSautees` vide, `joursFeriesSautes` identique ; `serie_seances.nombre` = 10 (SQL), 10 `rendez_vous` ; dernière séance plus tardive que sans férié |
| S3b-2.2 un rendez-vous posé le férié n'est pas un conflit | OK | `critere2_...` (rendez-vous isolé posé le férié avec la case décochée, puis série en `REFUSER` : 201, 10 séances) |
| S3b-2.3 férié + conflit : REFUSER 409 avec le seul conflit ; SAUTER 9 séances | OK | `critere3_ferie_et_conflit` (409 `CRENEAU_OCCUPE`, `conflits` = [le vendredi] seul, rien d'écrit ; SAUTER : 9 séances, `datesSautees` = [vendredi], `joursFeriesSautes` = [férié]) |
| S3b-2.4 `sauterJoursFeries = false` : séance posée le férié, liste vide ; champ absent = vrai | OK | `critere4_et_8_case_decochee_...` (écran), `critere8_rendez_vous_isole_sur_un_ferie_api` (faux : posé le férié, `joursFeriesSautes` vide ; absent : décalé au mercredi suivant) |
| S3b-2.5 férié non demandé, avant le début ou après la fin : non listé, série identique | OK | `critere5_les_feries_hors_serie_ne_sont_pas_listes` (mardi, mercredi précédent, mercredi après la 10e séance : `joursFeriesSautes` vide, mêmes 10 dates qu'un cabinet sans férié) |
| S3b-2.6 cabinet sans férié : série identique à S3 | OK | `critere6_non_regression_sans_ferie` (écran : case cochée, aucune liste de fériés, 10 séances sans conflit ; API : `joursFeriesSautes` tableau vide en simulation et création, dates conformes) + les 146 tests S1 à S4 inchangés et verts |
| S3b-2.7 isolation : une série du cabinet B ne saute pas les fériés de A | OK | `IsolationJoursFeriesE2E.critere7_...` (B : 10 séances dont le mercredi férié chez A, `joursFeriesSautes` vide ; A : saute) |
| S3b-2.8 `nombre = 1` sur un férié : décalé ; case décochée : posé | OK | `critere8_rendez_vous_isole_sur_un_ferie_api`, `critere4_et_8_...` (écran) |
| S3b-2.9 plus de 400 jours de fériés : 400 `TROP_DE_JOURS_FERIES` sans création | OK | `critere9_trop_de_jours_feries` (tous les mercredis sur plus de 400 jours : simulation et création 400, rien d'écrit ; écran : « Trop de jours fériés sur la période... », aucune création ; case décochée : simulation 200) |
| S3b-2.10 férié ajouté ou supprimé après coup : séries et rendez-vous inchangés | OK | `critere10_aucun_effet_retroactif` (ids, débuts, statuts et versions identiques après ajout puis suppression ; 10 rendez-vous, `nombre` 10 ; aucun `UPDATE_RDV` ajouté) ; aussi `JoursFeriesE2E.s3b3_critere4_...` (séances existantes intactes) |
| S3b-2.11 écran de série : case cochée par défaut et décochable, fériés sautés à part des conflits, « 10 séances » inchangé | OK | `critere1_et_11_...` (case cochée, `serie-feries-sautes` avec date et libellé, « aucun conflit » affiché, 10 occurrences, résumé « 10 »), `critere4_et_8_...` (décochée : pas de liste) |
| S3b-3.1 bandeau « Férié : libellé » en texte, vues semaine et jour, nom accessible | OK | `AgendaFerieE2E.critere1_2_3_...` (semaine : texte « Férié : libellé », `role="note"`, section du jour nommée par son titre), `critere1_bandeau_en_vue_jour_puis_suppression` (vue jour sur aujourd'hui ; un seul jour affiché ; bandeau disparu après suppression) |
| S3b-3.2 séances PLANIFIE/EFFECTUE comptées, ABSENT/ANNULE exclues, rien déplacé ni bloqué | OK | `critere1_2_3_...` (4 séances posées le férié dont 1 EFFECTUE, 1 ANNULE, 1 ABSENT : « 2 séances planifiées ce jour » ; toutes restent affichées ; actions « Effectué » et « Déplacer » présentes ; séance non déplacée), `critere4_et_8_...` (« 1 séance planifiée ce jour », changement de statut en EFFECTUE depuis la carte) |
| S3b-3.3 changement de période : fériés rechargés ; échec de chargement ignoré | PARTIEL : rechargement OK, échec NON TESTÉ en e2e | `critere1_2_3_...` (Suivant : bandeau du férié de la semaine suivante, sans compte de séances, celui de la précédente absent ; Précédent : revenu). L'échec du chargement des fériés (panne réseau) n'est pas injectable sans toucher l'application : couvert par `agenda.store.spec` |
| S3b-3.4 ajout d'un férié : « N séances déjà planifiées ce jour : elles ne sont pas modifiées » si N > 0, rien si N = 0 | OK | `JoursFeriesE2E.s3b3_critere4_...` (1 séance : « 1 séance déjà planifiée ce jour : elle n'est pas modifiée » ; jour avec 3 séances dont 1 annulée : « 2 séances déjà planifiées ... » ; 0 séance : aucun avertissement, l'ancien disparaît ; séances, versions et journal de rendez-vous inchangés) |
| S3b-3.5 la secrétaire voit les bandeaux | OK | `AgendaFerieE2E.critere5_la_secretaire_voit_les_bandeaux` (bandeau et « 1 séance planifiée ce jour ») |
| S3b-3.6 arabe actif : `dir=rtl`, bandeau lisible | IGNORÉ | `AgendaFerieE2E.critere6_bandeau_rtl` (`@Disabled` : arabe masqué par `arabeActif = false`, dette D-41, comme S2 à S4 ; couvert par le test de composant du plan, n° 21) |

Étapes de démonstration du plan, section 8, couvertes : étape 1 (ajout un mercredi à plus de trois semaines), étape 2 (secrétaire : simulation lun/mer/ven de 10 séances, férié listé avec son libellé, 10 séances, création, aucune séance le mercredi férié, dernière séance plus tardive), étape 3 (rendez-vous isolé un jour férié, case décochée, bandeau « 1 séance planifiée ce jour », séance actionnable), étape 4 (avertissement « 1 séance déjà planifiée », suppression, plus de bandeau, Paramètres refusé à la secrétaire). Ces étapes sont réparties sur plusieurs tests indépendants (un test = un critère), pas en un seul scénario.

## 3. Cas d'erreur et séparation entre cabinets (récapitulatif)

- Erreurs : doublon (écran et API), formulaire vide, libellé d'espaces ou de 81 caractères, date absente, mal formée ou hors plage, période de lecture invalide, droits (secrétaire 403, anonyme 401), `TROP_DE_JOURS_FERIES` (écran et API), conflit en plus du férié, double suppression (404).
- Séparation : liste, suppression, doublon, journal, agenda et séries de B ne touchent jamais A, et inversement ; le même jour est permis dans les deux cabinets ; un identifiant de A reçoit le même 404 que n'importe quel identifiant inconnu.

## 4. Anomalies

### 4.1 Bugs
Aucun.

### 4.2 Erreurs de test corrigées pendant la rédaction (pas des bugs du produit)
La liste de `/parametres` ne montre QU'UNE année à la fois (l'année courante par défaut, sélecteur `jours-feries-annee`). Mes dates d'avant-test étaient en 2027 et le premier jeu de tests cherchait leur ligne dans la liste de 2026 : échecs de `critere2` et `critere4`. Corrigé par `JoursFeriesPage.afficherAnnee(année)` ; aucun assouplissement d'assertion. Comportement conforme au plan (sélecteur d'année), voir OBS-1.

### 4.3 Observations (pas des bugs)
- OBS-1 : un férié d'une autre année que celle affichée est invisible dans Paramètres tant que l'année n'est pas changée. À l'ajout par l'écran, la liste bascule seule sur l'année de la date saisie (vérifié). Avec la fin d'année proche, une kiné qui saisit des fériés de l'année suivante devra penser à ce sélecteur (confort : lien ou compte par année, à voir avec la sœur, voir D-40).
- OBS-2 : le plan, section 8 étape 1, dit « message “0 séance” », alors que le critère S3b-3.4 dit « rien quand N = 0 ». Le produit suit le critère (aucun avertissement quand il n'y a pas de séance) ; le test vérifie ce comportement. Le plan section 8 est à corriger.
- OBS-3 : les `data-testid` `jour-ferie-<date>` (bandeau) et `jour-ferie-seances-<date>` partagent un préfixe (et `jour-ferie-ligne-<id>` côté Paramètres). Aucun problème avec des sélecteurs exacts ; à garder en tête pour toute recherche par préfixe.
- OBS-4 : l'avertissement du nombre de séances à la saisie lit l'agenda du jour par l'API (donc un `LIST_RDV` dans le journal du kiné, accepté par le plan). Non vérifié dans le journal par l'e2e.
- OBS-5 : le test de l'absence d'avertissement attend 3 secondes (attente explicite bornée, sans `Thread.sleep`) ; les autres absences (bandeau) sont vérifiées avec un témoin positif de la même requête.

## 5. Ce qui n'est pas testé en e2e

- S3b-1.9 : échec de l'audit (couvert par le back). Course de deux créations simultanées du même jour (couverte par l'intégration, plan test 7).
- Fuseau (00:30 locale / 23:30 la veille), exécution sous deux fuseaux de JVM, algorithme de génération en détail (oracle de non-régression) : tests unitaires du back (plan tests 1 et 2). L'e2e vérifie les dates à l'échelle du jour local de Tunis.
- Droits SQL de la migration `V4_2` (UPDATE et TRUNCATE refusés au rôle applicatif), nombre de requêtes de `preparer`, ordre des verrous, rattrapage de course : tests du back (plan tests 6, 11, 12, 13).
- Échec du chargement des fériés dans l'agenda (S3b-3.3, partie échec) : test de store (plan test 17).
- RTL : ignoré tant que l'arabe est masqué.
- Audit de `CREATE_SERIE` : vérifié (`details` contient `joursFeriesSautes` sans libellé ni date du férié) dans `critere1_api_...`.

## 6. Rejouabilité et nettoyage

`JoursFeriesE2EBase` supprime par l'API, avant et après chaque test, tous les jours fériés de libellé `Férié fictif Zz...` des cabinets A et B (un férié résiduel ferait sauter des dates dans les séries des autres tests) ; les rendez-vous créés sont annulés comme en S3. Les tests S3b sont rejouables sur la même pile (les 4 classes ont été exécutées deux fois : une fois isolées, une fois dans la suite complète). Pile arrêtée à la fin (`stack.sh down`) : ports 8080, 4200 et 56432 libres, conteneur `kine-e2e-pg` supprimé.

Commande : `KINE_E2E_PG_PORT=56432 bash e2e/scripts/stack.sh up`, puis `cd e2e && mvn test -De2e.db=jdbc:postgresql://localhost:56432/kine`.
