# Recette S3 : agenda avec série de séances, durée variable

Date : 2026-11-20. Testeur : agent QA e2e. Branche `story/s3-agenda-series` (code non commité). Périmètre : critères 1 à 16 de S3 dans `docs/produit/stories.md` (le critère 17, jours fériés, est HORS S3 : non testé). Plan : `docs/architecture/plan-S3-agenda-series.md` (sections 4 et 6).
Données : jeu de démonstration FICTIF (cabinet A : séries SA1 à SA9 sur P01 à P20 ; cabinet B : SB1 sur B01) et patients créés par les tests avec des noms inventés (`Zz<hex>`), e-mails `@example.test`. Aucune donnée réelle. Toutes les dates sont calculées à partir de l'horloge au fuseau Africa/Tunis (`AgendaApi`), jamais en dur.

## 1. Résultat

Pile réelle (`stack.sh up` : PostgreSQL 16 Docker sur le port 56432, back profil demo, `ng serve` sans mock), Chrome 157 headless, Selenium 4.52. Commande : `cd e2e && mvn test -De2e.db=jdbc:postgresql://localhost:56432/kine`.

- Suite complète (S1 + S2 + S3) : **103 tests, 0 rouge, 2 ignorés** (RTL arabe S2 et S3), BUILD SUCCESS, 15 min 55 s.
- S1 + S2 : 82 tests, tous verts, MAIS 5 d'entre eux ont dû être mis à jour (voir 4.2) parce que S3 change la page d'arrivée après connexion.
- S3 : 21 tests (`AgendaE2E` 12, `IsolationAgendaE2E` 3, `ParametresCabinetE2E` 4, `AgendaRtlE2E` 2 dont 1 ignoré).
- **Réserve importante** : un test S3 détecte un bug INTERMITTENT du back (BUG-1, création simultanée : 500 au lieu de 409). Dans la dernière exécution complète, ses 3 tours ont été verts par chance ; il tourne désormais sur 10 tours (défaut) et est ROUGE à chaque exécution isolée sur 10 tours (6 tours en erreur sur 10 à la dernière exécution). Tant que BUG-1 n'est pas corrigé, la suite complète est rouge de façon quasi certaine (1 test).

## 2. Résultats par critère

| Critère | Résultat | Test(s) |
|---|---|---|
| S3-1 série de 10 séances lun/mer/ven, aux bonnes dates, visibles dans l'agenda | OK | `AgendaE2E.critere1_et_11_...` (création depuis la fiche patient, simulation sans écriture, 10 rendez-vous aux dates attendues, affichés en semaine à 18:00) |
| S3-2 conflit : signalé, dates listées, rien créé tant que non ajusté ou confirmé | OK | `critere2_conflits_...` : compteur et lignes en conflit (index 0 et 3), aucune création après la simulation, « Ajuster » puis création complète, « Créer en sautant les conflits » (4 sur 6 créées, 2 sautées, message), REFUSER par défaut côté API (409 CRENEAU_OCCUPE avec la liste des conflits, rien créé) |
| S3-3 ABSENT ou ANNULE : reste dans l'historique, libère le créneau | OK | `critere3_absent_et_annule_...` : les deux statuts, cartes conservées, série de 2 séances d'un autre patient sur les mêmes créneaux acceptée sans conflit |
| S3-4 déplacer : seul ce rendez-vous change, la série reste intacte | OK | `critere4_deplacer_...` : date et heure du dialogue préremplies (heure de Tunis), carte déplacée sous le bon jour, autres séances inchangées, même `serieId` ; cas d'erreur : déplacement sur un créneau pris refusé avec message et conflit listé |
| S3-5 semaine groupée par jour, nom du patient et heure, lien vers la fiche | OK | `critere5_semaine_groupee_...` (lien `rdv-patient-<id>` mène à `/patients/<id>`) |
| S3-6 un autre cabinet ne voit aucun de mes rendez-vous | OK | `IsolationAgendaE2E` (3 tests, voir 3) |
| S3-7 RTL (arabe) | NON VALIDÉ : arabe masqué (`arabeActif = false`) | `AgendaRtlE2E.critere7_agenda_rtl` ignoré, raison documentée ; `critere7_arabe_masque...` constate l'état actuel (pas de bouton de bascule, français, `dir=ltr`, aucun débordement horizontal). Même situation que S2 (ANO-4). |
| S3-8 un seul kiné : praticien rempli automatiquement, aucun sélecteur | OK | `critere8_un_seul_kine_...` : ni `agenda-praticien` ni `serie-praticien`, `GET /praticiens` renvoie 1 kiné, rendez-vous créés par la secrétaire sans praticien rattachés au kiné |
| S3-9 plusieurs kinés : refus sans praticien (secrétaire), défaut = soi (kiné) | NON TESTABLE (dépend de S1c, non livrée ; la démo n'a qu'un KINE). Partie testable : praticien inexistant ou d'un autre cabinet refusé en 400, rien créé | `critere9_praticien_invalide_refuse_en_400` OK |
| S3-10 deux praticiens même horaire : pas de conflit ; même praticien chevauchant : refusé même en simultané | PARTIEL : le cas « deux praticiens » est NON TESTABLE (un seul KINE). Création simultanée : **KO INTERMITTENT, BUG-1** (un seul rendez-vous est toujours créé, mais le second reçoit 500 au lieu de 409 dans une part importante des cas) | `AgendaE2E.critere10_creation_simultanee_...` |
| S3-11 durée par défaut 30 min : série sans durée = 30 min | OK | `critere1_et_11` (durée préremplie à 30, résumé « 30 min », rendez-vous de 30 min) ; `ParametresCabinetE2E.critere11_et_12_...` (défaut 20 : préremplie 20, rendez-vous créés de 20 min) |
| S3-12 série à 45 min ; changer le défaut à 20 ne change pas l'existant | OK | `critere12_et_15_...` (10 séances de 45 min, affichées 45 min) ; `critere11_et_12_...` (kiné règle 20 via l'écran Paramètres ; durées de tous les rendez-vous de P01, P04, P05 identiques avant et après ; série de test toujours à 45 min dans l'agenda) |
| S3-13 durée d'une séance portée à 60 : seule cette séance change, conflit recalculé | OK | `critere13_duree_par_seance_...` : 60 min (série 60, 45, 45, 45, mêmes débuts, même série) ; passage à 60 refusé quand le voisin commence à +45 min (message « déjà occupé », durée inchangée) ; 45 min exactement accepté |
| S3-14 09h00-09h30 occupé : 09h15 refusé, 09h30 accepté | OK | `critere14_09h15_...` (séance SA1 de la démo, durée 30 min : le plan fixe 30 min, le critère en prose cite 45 min ; même logique d'adjacence) |
| S3-15 patient SANS PEC : série créée, aucun compteur ni alerte PEC | OK | `critere12_et_15_...` : P08 (hors CNAM) ; aucun `pecId` ni `pec` dans l'API, aucun élément `data-testid` contenant « pec » ni texte « restante » ou « pec » dans l'agenda, rien de tel sur la fiche. NB : S4 n'est pas livrée, l'absence de compteur est donc aussi la conséquence de l'absence de la fonctionnalité ; ce test redeviendra utile pour S4. |
| S3-16 durée nulle, négative ou > 8 h : refusée, message par champ | OK | `critere16_duree_hors_bornes_...` : 0, -5, 481 et 600 refusés à l'écran (message sous le champ durée seul), 0, -5, 481 refusés en 400 par l'API avec le champ `dureeMinutes`, 5 et 480 acceptés, rien créé |
| S3-17 jours fériés | HORS S3 (décision CEO en attente) | non testé |

Autres vérifications S3, toutes vertes :
- Paramètres du cabinet : durée par défaut hors bornes (481, 0) refusée à l'écran, et 0, 4, 481, -10 refusés en 400 par l'API ; valeur inchangée (`parametres_duree_hors_bornes_refusee`).
- Permissions : la secrétaire n'a pas le menu Paramètres, est renvoyée par l'URL directe `/parametres`, reçoit 403 `ACCES_REFUSE` sur la modification (lecture 200) ; elle garde l'agenda et « Nouvelle série » ; le kiné a le menu (`permissions_la_secretaire_ne_peut_pas_modifier_les_parametres`).
- Fuseau : navigateur émulé à Pacific/Honolulu (UTC-10) ; la séance SA1 de 09:00 à Tunis (08:00 UTC) s'affiche 09:00 ; une série saisie à 19:00 est enregistrée à 18:00 UTC (19:00 Tunis) et affichée 19:00 ; l'écran Paramètres indique `Africa/Tunis` (`fuseau_du_cabinet_independant_du_fuseau_du_navigateur`).
- Création depuis la fiche patient (lien `detail-nouvelle-serie` : dialogue prérempli) et depuis l'agenda avec recherche du patient (`serie-patient-recherche`).

## 3. Séparation entre cabinets (tous verts)

`IsolationAgendaE2E` : le kiné du cabinet B, sur la semaine où A a ses séances, n'affiche ni leurs cartes ni le nom du patient de A ; témoin positif : il voit bien ses propres rendez-vous (SB1) ; API : B ne liste rien de A (ni par patient, ni sur la période), A ne liste rien de B ; B reçoit 404 en tentant de changer le statut ou de modifier un rendez-vous de A, 400 ou 404 pour une simulation ou une création de série visant un patient de A ; l'agenda de A reste strictement inchangé (statuts, durées, versions) ; la démo place des créneaux identiques dans les deux cabinets sans aucun conflit.

## 4. Anomalies

### 4.1 BUG-1 (majeur, critère S3-10) : une création simultanée du même créneau renvoie parfois 500 au lieu de 409
- Étapes de reproduction : deux sessions de la secrétaire (`secretaire@example.test`) envoient en même temps `POST /api/v1/series` pour deux patients différents, une séance chacune, même jour, 19:00, 30 min, même praticien (créneau libre). Reproductible avec le test `AgendaE2E.critere10_creation_simultanee_une_seule_passe` ; `mvn test -De2e.tours10=40 -Dtest='AgendaE2E#critere10*'` répète le scénario 40 fois.
- Attendu : exactement un 201 et un 409 `CRENEAU_OCCUPE`.
- Obtenu : un 201 et un **500** dans 26 tours sur 40 à la première mesure et 11 sur 40 à la seconde (intermittent ; le rendez-vous gagnant est toujours seul créé, aucune donnée corrompue : la base protège bien le créneau).
- Cause (journal du back) : `ERROR: deadlock detected ... while checking exclusion constraint on tuple in relation "rendez_vous"` (SQLSTATE 40P01), converti par Spring en `CannotAcquireLockException`, qui n'est pas géré par `ApiExceptionHandler` (« Erreur inattendue »). Le gestionnaire ne traite que le SQLSTATE 23P01 de la contrainte `ex_rendez_vous_creneau` ; avec deux transactions concurrentes, PostgreSQL détecte parfois un interblocage entre les deux vérifications de la contrainte d'exclusion et abandonne l'une des deux avec 40P01.
- Piste de correction : traiter 40P01 (et 40001) comme un conflit de créneau, en relisant les conflits comme pour 23P01, ou réessayer la transaction une fois ; vérifier ensuite que le front affiche `error.CRENEAU_OCCUPE`. Aucune modification de code applicatif n'a été faite par le testeur.
- Impact utilisateur : faible en pratique (deux secrétaires sur le même créneau à la même seconde), mais le critère S3-10 exige que le second soit refusé ; il l'est, avec un message d'erreur générique au lieu du message de conflit.

### 4.2 Écarts de tests S1 et S2 (hors application) : la page d'arrivée est maintenant l'agenda
Un premier passage de la suite complète a donné 8 rouges (3 S3 : 2 écarts de test au 4.3 et BUG-1 ; 5 S1/S2 au 4.2). Les 5 rouges S1/S2 ne sont PAS des bugs : le plan S3 prévoit que `/` redirige vers `/agenda` pour qui a la permission `AGENDA_LIRE` (`accueilParDefautGuard`) et que la consultation de l'agenda est journalisée. Hypothèses périmées corrigées DANS LES TESTS (aucun code applicatif touché) :
- `ConnexionE2E.critere1_...` et `RevueS1E2E.repere_main_unique` attendaient l'écran d'accueil (`accueil-titre`) : ils attendent désormais l'agenda (`agenda-titre`, dans `<main>`).
- `PatientsE2E.droits_secretaire_versus_kine` et `SecretaireE2E.critere3_...` attendaient le chemin `/` après un accès refusé : ils acceptent `/` ou `/agenda`.
- `JournalAuditE2E.critere7_...` attendait la connexion comme ligne la plus récente du journal : la consultation de l'agenda (lecture de rendez-vous, journalisée) est maintenant plus récente ; le test cherche la connexion parmi les 5 lignes les plus récentes.
À signaler à l'architecte : l'écran d'accueil (`accueil-titre`) n'est plus affiché aux utilisateurs qui lisent l'agenda ; si le bandeau « données fictives » ou un message d'accueil y était porté, vérifier qu'il reste visible ailleurs (non testé ici).

### 4.3 Écarts de tests S3 corrigés en cours de recette (rejouabilité)
Les rendez-vous annulés restent dans l'agenda (statut « Annulé », comportement voulu par S3-3). Mes premiers tests supposaient un agenda vierge à chaque jour ; rejoués sur la même base, 2 tests étaient rouges pour cette seule raison (compte d'historique de P08, carte annulée d'un autre patient dans le même jour). Corrigés (comptage des seuls PLANIFIE, assertions « contient »). Une limite de l'API a aussi été découverte : une liste de rendez-vous est limitée à 31 jours (`to` hors limite : 400 `OUT_OF_RANGE`), les tests découpent en tranches.

### 4.4 Constats non bloquants
- Création simultanée : l'écran n'a pas été testé sur le 500 (message affiché à l'utilisateur) ; à vérifier après correction de BUG-1.
- « Créer en sautant les conflits » est désactivé quand toutes les dates sont en conflit (comportement voulu, vérifié côté code et couvert par le test de conflit complet 09h15).
- Critère S3-14 : l'énoncé en prose (09h00-09h45 puis 09h30 de 30 min) et la démo (SA1 : 30 min) diffèrent ; la recette utilise la démo (09h15 refusé, 09h30 accepté). La logique d'adjacence à 45 min est couverte par S3-13 (séance de 45 min portée à 60 min refusée, 45 min acceptée).

## 5. Ce qui n'est pas testable ou pas testé
- S3-7 (RTL arabe) : arabe masqué (`environment.arabeActif = false`) ; le test de bascule est écrit (`AgendaRtlE2E.critere7_agenda_rtl`, ignoré). À réactiver dès que l'arabe est livré.
- S3-9 et S3-10 (plusieurs kinés) : demandent S1c (création d'un second KINE) ; un profil de test à deux praticiens est prévu par le plan (section 6) mais n'existe pas. Aucun KINE supplémentaire n'a été créé dans le cabinet A pour ne pas fausser les autres tests.
- S3-17 : hors S3.
- Compteurs et alertes PEC (S3-15, partie « aucune alerte ») : testés par absence ; ils ne prennent leur sens qu'avec S4.
- Concurrence côté écran, accessibilité fine de l'agenda (navigation clavier, lecteur d'écran), impression, performances : non testés.

## 6. Environnement
- Port PostgreSQL 56432 (`KINE_E2E_PG_PORT=56432`, `-De2e.db=jdbc:postgresql://localhost:56432/kine`), comme pour S2.
- Un `ng serve` du projet (lancé par une exécution e2e précédente) écoutait sur 4200 au départ ; `stack.sh up` l'a arrêté puis relancé.
- Fin de recette : `stack.sh down` exécuté ; ports 8080, 4200 et 56432 libres, conteneur `kine-e2e-pg` supprimé. Journaux de la pile : `e2e/.run/` (ignoré par git).

## 7. Re-recette après correction de BUG-1 (2026-11-20)

Correction côté back : verrou PESSIMISTIC_WRITE sur le praticien, et filet 40P01/40001 converti en 409 (`mvn verify` : 557 tests verts). Pile relancée (profil demo, données fictives, PostgreSQL 56432, jar `kine-backend-0.1.0-SNAPSHOT.jar` postérieur aux sources), 4200 vérifié à l'écoute avant les tests.

- Test de concurrence (critère S3-10) : `mvn test -De2e.tours10=40 -Dtest='AgendaE2E#critere10*'` : **40 tours, 100 % vert** (un 201 et un 409 `CRENEAU_OCCUPE` à chaque tour, aucun 500). Avant correction : 11 à 26 tours en 500 sur 40.
- Suite complète : **103 tests, 0 échec, 0 erreur, 2 ignorés** (RTL arabe S2 et S3, attendus), BUILD SUCCESS.
- **BUG-1 : VÉRIFIÉ CORRIGÉ.** Aucun nouveau bug. Le critère S3-10 est OK sans réserve ; la réserve du paragraphe 1 est levée.
- Fin : `stack.sh down` exécuté ; 8080, 4200 et 56432 sans écoute, conteneur `kine-e2e-pg` supprimé. Aucun code applicatif ni tsconfig modifié, rien de commité ni poussé.

## 8. Re-recette finale après les corrections de la revue (2026-11-20)

Corrections couvertes : V3 modifiée (CHECK nommés), verrou praticien testé, contrat 0.5.1 ; front : option vide « Choisir… » du praticien (`serie-praticien-vide`), durée par défaut suivie tant que non modifiée, aria-label contextuels sur les boutons des cartes, patient indisponible sans lien. Le jar a été RECONSTRUIT (`mvn -q package -DskipTests`, car `stack.sh` ne le fait pas) avant `stack.sh up` ; le front est servi par `ng serve` depuis les sources actuelles ; 4200 vérifié à l'écoute (et `/api/v1/config` joignable via le proxy) avant les tests. Pile : profil demo, données fictives, PostgreSQL 56432.

- Suite COMPLÈTE avec `-De2e.tours10=40` (le test de concurrence S3-10 est inclus et tourne donc à 40 tours) : **103 tests, 0 échec, 0 erreur, 2 ignorés** (RTL arabe S2 et S3, attendus), BUILD SUCCESS. `AgendaE2E` 12/12, `IsolationAgendaE2E` 3/3, `ParametresCabinetE2E` 4/4, `AgendaRtlE2E` 1 + 1 ignoré.
- Aucun test adapté : les `data-testid` existants étant conservés, aucun test ne dépendait des aria-label ou textes modifiés. L'option `serie-praticien-vide` n'a pas de test dédié.
- Aucun nouveau bug ; BUG-1 reste corrigé. Les 21 critères S3 et la séparation entre cabinets restent OK.
- Fin : `stack.sh down` exécuté ; 8080, 4200 et 56432 libres, conteneur `kine-e2e-pg` supprimé. Aucun code applicatif ni tsconfig modifié, rien de commité ni poussé.
