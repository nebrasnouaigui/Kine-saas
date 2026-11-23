# Tests end-to-end (Selenium, Chrome headless)

Ils testent l'application RÉELLE : front Angular (`ng serve`, configuration par défaut, PAS la config mock) avec le proxy `/api` vers le back Spring Boot (profil `demo`) sur PostgreSQL 16 (Docker). Données FICTIVES uniquement (e-mails `@example.test`).

## Tout relancer (depuis la racine du dépôt)

```bash
bash e2e/scripts/stack.sh up      # base jetable + back (profil demo, qui crée aussi le cabinet B) + ng serve. ~3 min
cd e2e && mvn test                # 171 tests S1 à S3b (4 ignorés : RTL arabe) + 36 tests S6a lot 1 (2 ignorés) + 25 tests S6a lot 2 ; suite complète du 2026-11-22 : 231 comptés, 6 ignorés (RTL), 1 rouge connu (BUG-1 de `recette-S6a-lot2.md` : `AgendaFerieE2E.critere1_bandeau_en_vue_jour...` échoue un dimanche) ; durée environ 40 min
bash e2e/scripts/stack.sh down    # arrête tout (ATTENTION : tue ce qui écoute sur 8080 et 4200, supprime le conteneur kine-e2e-pg)
```

Prérequis : Docker Desktop démarré, Java 21, Maven, Node, Chrome (le chromedriver est téléchargé par Selenium Manager), `backend/target/kine-backend-0.1.0-SNAPSHOT.jar` construit (`cd backend && mvn -DskipTests package`).

Ports : front `127.0.0.1:4200`, back `8080`, PostgreSQL `55432` par défaut (pour ne pas heurter un PostgreSQL local sur 5432). Si ce port est réservé par Windows (`netsh interface ipv4 show excludedportrange protocol=tcp`), définir `KINE_E2E_PG_PORT=56432` pour `stack.sh` ET passer `-De2e.db=jdbc:postgresql://localhost:56432/kine` à `mvn test`. Les mots de passe de la base sont locaux et sans valeur (voir `scripts/stack.sh`).
Les journaux de la pile sont dans `e2e/.run/` (ignoré par git). `stack.sh status` vérifie l'état.

## Organisation

- `pages/` : Page Objects (`ConnexionPage`, `ShellPage`, `ChangerMotDePassePage`, `UtilisateursPage`, `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`, S3 : `AgendaPage`, `SerieDialogPage`, `DeplacerDialogPage`, `DureeDialogPage`, `ParametresPage`, S4 : `PecListePage`, `PecDetailPage`, `PecFormulairePage`, `AccordDialogPage`, `HorsAccordDialogPage`, `RattacherDialogsPage`, `PecAgendaPage`, S3b : `JoursFeriesPage`, `AgendaFeriePage`, S6a : `ParametresFacturationPage`, `AgendaEncaissementPage`, `EncaissementDialogPage`, `FacturePage`, `AvoirDialogPage`), sélecteurs `data-testid` uniquement (une exception documentée : les `mat-option` du filtre d'action, voir `AuditPage`, `PatientsListePage`, `PatientFormulairePage`, `PatientDetailPage`).
- `support/` : `ApiClient` (HTTP réel, cookies gérés à la main car le JDK n'envoie pas un cookie Secure en http), `Db` (lecture SQL de vérification, vieillissement de sessions), `Fixtures`, `AgendaApi` (S3 : séries et rendez-vous par l'API, dates calculées à l'horloge au fuseau de Tunis, nettoyage), `E2EBase`, `AgendaE2EBase` (S3 : annule en fin de test les rendez-vous créés, remet la durée par défaut à 30 min), S3b : `JoursFeriesApi`, `JoursFeriesE2EBase` (balaie avant et après chaque test les jours fériés de test des cabinets A et B), S6a : `FacturationApi`, `FacturationDb`, `FacturationE2EBase` (Chrome headless, `WebDriverWait` uniquement, pas de `Thread.sleep`).
- `tests/` : un test par critère, nommé et décrit d'après le critère (`@DisplayName`).

Les tests créent leurs propres comptes (secrétaires à e-mail unique) et sont rejouables sur la même base ; le cabinet B (`kine-b@example.test`) est créé par le profil demo ; il n'y a plus d'étape d'onboarding dans `stack.sh`.

## S3 (agenda, séries, durée variable)

Quatre classes (21 tests, 1 ignoré) : `AgendaE2E` (12), `IsolationAgendaE2E` (3), `ParametresCabinetE2E` (4), `AgendaRtlE2E` (2 dont 1 ignoré). Voir `docs/produit/recette-S3.md`.
- Les rendez-vous créés par les tests sont ANNULÉS en fin de test (ils restent visibles dans l'agenda avec le statut « Annulé ») ; les tests sont rejouables sur la même base. Les créneaux de test sont à 13h00, 18h00 et après 19h00, que la démo n'occupe pas.
- L'API limite une liste de rendez-vous à 31 jours : `AgendaApi.listerPeriode` découpe en tranches.
- `-De2e.tours10=40` augmente le nombre de tours du test de création simultanée (`AgendaE2E.critere10_...`, défaut 10), qui détecte une anomalie intermittente du back (voir BUG-1 de la recette S3).
- Depuis S3, la page d'arrivée après connexion est l'agenda (`/agenda`) : les tests S1 et S2 qui attendaient l'écran d'accueil ont été mis à jour.

## S4 (prise en charge CNAM)

Sept classes (43 tests, 1 ignoré) : `PecE2E` (13 : création, pré-saisie, bureau et référentiel, doublon, consentement, qualité, hors CNAM), `PecSuiviE2E` (9 : accord, compteurs, alerte, hors accord, sans accord, recalcul), `PecConfirmationE2E` (6 : confirmation, incomplète, refusée, réouverture, champs figés, cycle CNAM), `RattachementRetroactifE2E` (4 : S4-19 dont la démo E9), `PecAgendaE2E` (3 : pastille), `IsolationPecE2E` (6 : cabinet B, secrétaire en lecture seule), `PecRtlE2E` (2 dont 1 ignoré). Voir `docs/produit/recette-S4.md`. Dernière exécution complète sur pile neuve : 146 tests, 143 verts, 3 ignorés. `PecApi.remplacement` construit le corps complet d'un PUT /pec (remplacement).
- `support/PecApi` prépare les PEC, accords et rattachements par l'API ; les numéros d'ordre sont uniques par exécution (le code d'une PEC est unique par cabinet et il n'existe pas de suppression) et l'année vient de l'horloge. Les PEC créées par les tests restent en base (rejouable sur la même pile).
- Les tests qui modifient des données utilisent des patients fictifs UNIQUES (`patientUnique()`) ; les patients de démo ne sont que lus, sauf P12 (reçoit une PEC, démo prévue par le plan) et P09/E9 (`RattachementRetroactifE2E.critere19_demo_e9_...`) : ce dernier rattache la série SA7 et n'est donc rejouable que sur une pile NEUVE (`stack.sh up`) ; sinon il est ignoré (`Assumptions`).
- Les compteurs répétés d'une page (plusieurs PEC dans la fiche, pastille de chaque carte d'agenda) sont lus DANS leur ligne ou leur carte (`pec-ligne-<id>`, `rdv-<id>`), car leurs `data-testid` sont identiques d'une PEC à l'autre.
- Les champs du formulaire de PEC sont saisis sans clic préalable (`PecFormulairePage.saisir`) : le libellé flottant d'un champ vide intercepte le clic de Selenium.

## S3b (jours fériés du cabinet)

Quatre classes (25 tests, 1 ignoré) : `JoursFeriesE2E` (8 : saisie, doublon, validations, suppression avec confirmation, avertissement, secrétaire en lecture seule, périodes, table vide), `SerieJoursFeriesE2E` (10 : saut dans les séries, nombre conservé, conflit plus férié, case décochée, rendez-vous isolé, horizon de 400 jours, non-régression sans férié, aucun effet rétroactif), `AgendaFerieE2E` (4 dont 1 ignoré : bandeau en vues semaine et jour, secrétaire, RTL ignoré), `IsolationJoursFeriesE2E` (3 : cabinet B, séries de B). Voir `docs/produit/recette-S3b.md`.
- La démo ne précharge AUCUN jour férié : chaque test saisit les siens (libellés fictifs `Férié fictif Zz<hex>`, dates relatives à l'horloge : mercredis des semaines 7 à 31 à partir d'aujourd'hui, séries à 20h00). `JoursFeriesE2EBase` supprime par l'API tous les fériés de libellé `Férié fictif Zz...` des cabinets A et B avant ET après chaque test : un férié qui resterait ferait sauter des dates dans les séries des autres tests. Un test interrompu brutalement est donc réparé par le test suivant ; `E2EBase.@BeforeAll` balaie aussi ces fériés une fois au démarrage de chaque classe (dette D-45). Testid : `jours-feries-erreur-ajout` (erreurs d'ajout et de suppression), `jours-feries-erreur` (chargement).
- La liste de `/parametres` ne montre qu'UNE année (l'année courante par défaut) : `JoursFeriesPage.afficherAnnee(année)` choisit l'année d'un férié saisi par l'API ; un ajout par l'écran bascule seul sur l'année de la date ajoutée.
- Les testid `jour-ferie-<date>` (bandeau) et `jour-ferie-seances-<date>` partagent un préfixe : `AgendaFeriePage` n'utilise que des sélecteurs exacts. Une absence de bandeau est vérifiée avec un témoin (un autre férié de la même requête, visible) ; l'absence d'avertissement après un ajout attend 3 secondes (attente explicite bornée).
- Le test RTL est ignoré tant que l'arabe est masqué (D-S3b-2), comme en S2 à S4.

## S6b lot 1 (mémoire de séances, aperçu de la facture PEC, isolation) : LECTURE SEULE, aucune facture PEC n'est créée

Trois classes (17 tests) : `MemoireSeancesE2E` (6 : liste datée, première, dernière, fréquence, séances hors accord et planifiées exclues, impression, PEC vide, secrétaire, audit et minimisation), `FacturationPecE2E` (9 : 115,000 / 107,477 / 7,523, hors accord, au-delà de l'accord, taux 0 %, bouton « Générer la facture » désactivé, séances restantes et refus, aucune facturable, secrétaire, aucun numéro consommé), `IsolationFacturePecE2E` (2 : cabinet B, API 404 et écran). Voir `docs/produit/recette-S6b-lot1.md`. Page Objects : `MemoirePage`, `FacturationPecPage` (+ `lienMemoirePresent` et `ouvrirMemoire` dans `PecDetailPage`, `nombreCodeErreur` et `codeErreurPresent` dans `PecFormulairePage`). Support : `FacturePecE2EBase` (`pecAvecSeances(n, horsAccord)` : PEC accordée, n séances EFFECTUE rattachées, séances hors accord éventuelles, PEC confirmée ; nettoyage de `FacturationE2EBase`).
- Impression du mémoire : `window.print` est remplacé par un compteur (aucune fenêtre d'impression) et le média `print` est émulé par le protocole DevTools pour vérifier la feuille imprimable.
- « Aucune facture consommée » : comptage SQL des factures, encaissements et de la somme des compteurs de numérotation du cabinet avant et après consultation.
- Correction d'interface de ce lot : un code de PEC en double affiche UN seul message (`pec-code-erreur`) ; `PecE2E.critere11_*` a été mis à jour (il attendait un message sur chacun des trois champs) ainsi que l'utilitaire de captures.
- L'utilitaire `CapturesBlocagesE2E` (`-De2e.captures=true`, sélection : `-Dtest='CapturesBlocagesE2E#c04*+c10*+c12*'`) a servi à refaire les captures 04, 10c et 12b.
- Avec `KINE_E2E_PG_PORT=56432`, passer aussi `-De2e.db=jdbc:postgresql://localhost:56432/kine` à `mvn test`.

## S6a lot 2 (paiements, reçu, annulation, caisse, impayés, solde, garde de statut, régularisation, T8b, isolation)

Sept classes, détail et résultats dans `docs/produit/recette-S6a-lot2.md` : `PaiementE2E` (T4 et T5 : reçu R-, facture automatique d'essai au solde nul, partiel, trop-perçu, modes, annulation, secrétaire), `CaisseE2E` (T6), `ImpayesSoldeE2E` (T7), `GardeStatutE2E` (T8 : SEANCE_ENCAISSEE, SEANCE_FACTUREE, abandon et réouverture, correction, T8b avec espion des requêtes du front), `RegularisationE2E` (T8 : signal puis annuler, avoir, corriger, ré-encaisser), `IsolationEncaissementE2E` (T9). Page Objects : `PaiementFormPage`, `RecuPage`, `AnnulerPaiementDialogPage`, `CorrigerDialogPage`, `EncaissementDetailPage`, `CaissePage`, `ImpayesPage`, `SoldePanneauPage` (+ méthodes de paiement dans `EncaissementDialogPage`, menus Caisse et Impayés dans `ShellPage`, panneau de solde dans `PatientDetailPage`). Support : `Lot2E2EBase` (créances préparées par l'API : `creancePec`, `creanceHorsCnam`), `FacturationApi` et `FacturationDb` étendus (paiements, annulation, caisse, impayés, solde, correction, rattachement de séance ; lecture des reçus et paiements).
- NETTOYAGE : `FacturationDb.nettoyer` supprime aussi, par SQL propriétaire, les reçus puis les paiements (annulations d'abord) des patients du test, et recale le compteur `RECU` sur le plus grand numéro restant. Les numéros de reçu attendus sont lus dans la base (précédent + 1).
- La démo S6a charge des paiements AUJOURD'HUI : les contrôles de la caisse se font par DIFFÉRENCE (caisse lue avant et après), jamais sur une valeur absolue. Un paiement d'hier est préparé en SQL (`FacturationDb.deplacerPaiement`) pour tester l'annulation d'un autre jour.
- Ouvrir le dialogue « Encaisser » d'une séance déjà ouverte par l'API affiche d'abord l'étape du tarif : `ouvrirEtAttendreResume()` (idempotent, 200) donne le résumé.
- L'écran des impayés est paginé (20) et la démo en contient : les contrôles d'écran passent par le filtre `?patientId=` (lien du panneau de solde).
- T8b (D-60) : `GardeStatutE2E.t8b_...` installe un espion JavaScript (XMLHttpRequest et fetch) avant le clic et lit les corps des PUT `/statut` envoyés par le front.

## S6a lot 1 (paramètres de facturation, ouverture de l'encaissement, facture hors CNAM en mode essai, avoir, impression)

Trois classes (36 tests, 2 ignorés, rejoués après les correctifs de la revue : M-1 effacement de l'identifiant fiscal et de l'adresse, tarif vidé, M-2 plafond de 100 000 DT, titre « Facture d'essai ») : `ParametresFacturationE2E` (8 : TVA en %, tarif par défaut, identifiant fiscal, adresse, bornes, validations, bandeau essai, secrétaire, isolation), `EncaissementE2E` (13, 1 ignoré : plafond, dialogue, PEC, hors accord, PEC sans tarif, tarif obligatoire, idempotence, instantané, séance non effectuée, secrétaire), `FactureE2E` (14, 1 ignoré : facture d'essai, arrondis, taux mémorisé, numérotation sans trou, idempotence, avoir, nouvelle facture, secrétaire, impression, isolation A/B, confidentialité, E-0001). Voir `docs/produit/recette-S6a-lot1.md`. Ne couvre PAS T4 à T9 (paiements, reçu, caisse, impayés, régularisation) : lot 2.
- Séances de test : une série d'une séance à 18h00 par jour (lundi de la semaine +2 puis +n jours), marquée EFFECTUE par l'API (`FacturationApi.seanceEffectuee`). Les numéros attendus sont lus dans la base (précédent + 1) : les tests restent valables que la démo S6a (factures E-0001 à E-0006) soit chargée ou non (elle ne l'était pas au lot 1).
- NETTOYAGE (`FacturationE2EBase`) : l'application ne supprime jamais rien et une séance encaissée ou facturée ne peut plus quitter EFFECTUE ; après chaque test, AVANT l'annulation des rendez-vous, `FacturationDb.nettoyer` supprime par SQL (rôle propriétaire) les avoirs, factures et encaissements des patients fictifs du test, recale `compteur_numerotation` sur le plus grand numéro restant (suite sans trou) et remet les paramètres de facturation du cabinet A (TVA, tarif par défaut, identifiant fiscal, adresse) à leur valeur d'avant. L'audit n'est jamais touché. Un test interrompu laisse ses factures : relancer le même test les nettoie pour ses propres patients seulement ; en cas de doute, `stack.sh up` (pile neuve).
- Les champs de `/parametres` sont saisis sans clic préalable (libellé flottant, comme `PecFormulairePage`).
- Impression : `window.print` n'est PAS exercé pour de vrai (headless) ; le test le remplace par un compteur, puis émule le média `print` par le protocole DevTools (`Emulation.setEmulatedMedia`) pour vérifier la feuille imprimable (actions masquées, document et filigranes conservés).
- Le test `FactureE2E.premiere_facture_d_essai_est_E_0001` s'exécute sur le cabinet B (cabinet sans facture ni compteur ; ignoré par `Assumptions` sinon) et le nettoie ensuite.
- Tests RTL ignorés tant que l'arabe est masqué (D-41).
- La démo S6a (profil demo, back à jour) charge des encaissements et une facture E-0001 sur les patients de démo du cabinet A : les tests ne les touchent pas (nettoyage limité aux patients `Zz...`) et calculent leur numéro attendu à partir de la base.

## S6b lot 2 (génération de la facture PEC, gardes, avoir, isolation) : 29 tests, voir `docs/produit/recette-S6b-lot2.md`

Cinq classes : `FacturePecE2E` (15 : génération, idempotence, simultanéité, liste changée 409, hors accord, au-delà, accord requis, TVA mémorisée, suite unique, aucune suppression, impression, confidentialité), `FacturePecAvoirE2E` (3), `GardeSeanceFactureeE2E` (5 : SEANCE_FACTUREE, détachement, PEC_FACTUREE, signaux, D-69), `PermissionsFacturePecE2E` (3), `IsolationFacturePecLot2E` (3). Page Objects : `FacturePecPage`, `GenererFacturePecDialogPage` (+ méthodes de génération dans `FacturationPecPage`, `factureCnam*` dans `EncaissementDialogPage` et `EncaissementDetailPage`, `cliquerDetacher` dans `PecAgendaPage`). Support : `FacturationApi` (génération, avoir PEC), `FacturationDb` (lignes `facture_seance`, DELETE en rôle applicatif ; `nettoyer` supprime aussi les lignes), `FacturePecE2EBase` (`essaiAvant`, `numeroEssai`, `norm`).
- Suite complète du 2026-11-23 sur pile neuve : 286 comptés, 267 verts et 1 rouge sur 268 exécutés, 6 ignorés (RTL), 12 ignorés (captures, sans `-De2e.captures=true`). Le rouge (message neutre de SEANCE_FACTUREE) venait du test, corrigé et rejoué seul ; la suite complète n'a pas été rejouée ensuite.
- Le numéro d'exemple du bandeau d'essai de Paramètres utilise un tiret insécable (U+2011) : `norm()` le ramène au tiret ASCII ; `ParametresFacturationE2E.t1_4` le vérifie.
- Seule entorse « data-testid uniquement » : le lien d'origine d'un avoir (`[data-testid='facture-pec-origine'] a`), le testid étant sur le paragraphe.
