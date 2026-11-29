# Recette e2e S7a lot 1 : déclaration CNAM, brouillons (testeur, 2026-11-28 et 29)

Branche `story/s7a-lot1`, RIEN commité. Aucun code applicatif touché (`backend/`, `frontend/` intacts ; `ng serve` n'a recompilé rien pendant les runs). Changés : `e2e/` (pages, support, tests) et ce document. Entrées : `recette-S7a-lot1-front.md` (section 8), `plan-S7a.md` (11.4, 12, 17, 18), `recette-S-UI-4a-e2e.md` (méthode).

Toutes les heures sont en UTC (`date -u` ; heure locale = UTC + 1). Journaux dans `e2e/.run/` (ignoré par git).

## 1. Résultat

**Run qui compte (run 2, pile NEUVE) : 329 comptés, 306 verts, 1 rouge, 22 ignorés.** Début 02:38:15 UTC, fin 03:41:10 UTC, 1 h 02. Le rouge est `PremiersPasMobileE2E.kine_mobile_parcours` (clic intercepté sur « Aide » de la feuille « Plus »), **intermittent d'après mes rejeux, à ne pas confondre avec une régression prouvée** : voir 3.2. Les 12 nouveaux e2e du lot 1 sont verts.

| Passe | Début (UTC) | Fin (UTC) | Résultat |
|---|---|---|---|
| 0. `mvn verify` backend COMPLET (pile du CEO arrêtée, jar libéré ; V8 incluse) | 19:32:18 | ~19:57:15 | **1 659 tests, 0 échec, 0 erreur, 0 ignoré, BUILD SUCCESS**, 24 min 57 s ; jar repackagé (`Replacing main artifact ... repackage`). Conforme à l'attendu (≈ 1 659). Journal `mvn-s7a.log` |
| fumée de mes nouveaux tests (pile jetable, NON comptée) | 19:58:43 | 20:13:50 | 9 + 3 comptés : 1 échec de mon test d'isolation, 1 erreur de mon test mobile, corrigés (voir 4.3) |
| 1. suite complète, pile neuve, avant adaptations | 20:14:53 | 02:37:13 (+1 j) | 329 comptés, 306 verts, **1 erreur**, 22 ignorés. Durée affichée 6 h 22 : la machine s'est **mise en veille environ 5 h** pendant `JournalAuditE2E` (20:55 puis 02:06) ; l'erreur est `NoSuchSessionException` (navigateur déconnecté par la veille), pas un défaut de l'application. Journal `full-s7a-run1.log` |
| 2. suite complète, 2e pile neuve | 02:38:15 | 03:41:10 | **329 comptés, 306 verts, 1 rouge, 22 ignorés** (BUILD FAILURE à cause du rouge ci-dessus). Journal `full-s7a-run2.log` |
| rejeux isolés du rouge du run 2 (NON fusionnés dans le run 2) | 03:41:23 | 03:44:15 | `PremiersPasMobileE2E#kine_mobile_parcours` seul, 3 fois : 3 verts |
| 3. captures optionnelles (`-De2e.captures=true`) | 03:44:27 | 03:50:28 | 16 comptés, 16 verts (`CapturesBlocagesE2E` 12, `CapturesParcoursE2E` 4), non relues visuellement |

Compte : 317 (recette S-UI-4a) + 12 nouveaux (9 + 3) = 329. Aucun des deux runs n'est une fusion de rejeux partiels. Pile neuve pour chaque run : conteneur PostgreSQL recréé (port 56432), back `java -jar` du `mvn verify` (profil demo, migrations V1 à V8 appliquées), `ng serve` http sur 4301 lancé avant les runs, journal `front-4301-s7a.log` sans « generation failed » (contrôlé avant chaque run ; pas surveillé pendant les runs).

Ignorés (22), les mêmes qu'en S-UI-4a : 6 RTL (arabe masqué : `AgendaFerieE2E`, `AgendaRtlE2E`, `I18nPatientsE2E`, `PecRtlE2E`, `EncaissementE2E`, `FactureE2E`) et 16 captures (sans le drapeau).

Commande des runs : `mvn -o test -De2e.front=http://localhost:4301 -De2e.frontApi=http://127.0.0.1:4301 -De2e.db=jdbc:postgresql://localhost:56432/kine`.

## 2. Adaptations des e2e existants

**Aucune.** Aucun e2e existant n'est devenu rouge à cause d'un texte, d'un sélecteur ou d'une structure changés, ni à cause d'un changement de comportement. Tableau ancienne/nouvelle assertion : vide. La liste du dev front (recette front, section 8) a été vérifiée classe par classe :

| Classe annoncée à risque | Résultat (runs 1 et 2) | Pourquoi rien n'a bougé |
|---|---|---|
| `MobileShellE2E`, `ShellPage` (feuille « Plus » du kiné 4 puis 5 entrées) | vert | l'assertion vérifie la PRÉSENCE de `menu-impayes`, `menu-utilisateurs`, `menu-audit`, `menu-parametres`, `deconnexion`, jamais leur nombre ; l'ajout d'une 5e entrée est invisible pour elle |
| `FacturePecMobileE2E` (stepper PEC à 5 étapes pour le kiné) | vert | seul `etape-FACTURE` est lu, côté secrétaire (stepper inchangé) |
| `CapturesBlocagesE2E`, `CapturesParcoursE2E` | vert (run avec le drapeau : 16 sur 16) | rien ne lit le nombre d'étapes ni le texte « Étape n sur 5 » |
| `IsolationEncaissementE2E` (routes regroupées en chunk paresseux) | vert | URLs et testids inchangés, chargement paresseux confirmé |
| `PremiersPasE2E`, `PremiersPasMobileE2E` (« 0 sur 4 » secrétaire) | `PremiersPasE2E` vert ; `PremiersPasMobileE2E` : 1 rouge au run 2, voir 3.2 | aucune étape de déclaration dans la checklist |

Ajouts hors adaptation (additifs, aucune assertion existante modifiée) : `ShellPage` gagne `menuDeclarationsPresent`, `pastilleDeclarationsPresente`, `pastilleDeclarations`, `pointPlusPresent` ; `AvoirDialogPage` gagne `attendreErreur`, `codeErreur`, `raisonErreur`, `texteErreur`, `lienDeblocagePresent`, `suivreLienDeblocage`.

Constat sans conséquence : comme `MobileShellE2E` ne compte pas les entrées de la feuille, la 5e entrée « Déclarations » du kiné n'y est jamais vérifiée ; elle l'est par mon nouveau `DeclarationLot1MobileE2E` (feuille complète : Déclarations, Impayés, Utilisateurs, Journal, Paramètres).

## 3. Les rouges

### 3.1 Run 1 : `JournalAuditE2E.critere7_filtre_par_action`
`NoSuchSessionException: invalid session id: session deleted as the browser has closed the connection`, 18 641 s dans le test. Cause : mise en veille de la machine (journal : 21:55 puis 03:06 heure locale). Aucun rapport avec le lot. Vert au run 2 (même code).

### 3.2 Run 2 : `PremiersPasMobileE2E.kine_mobile_parcours` (ligne 50, `ChecklistPage.aideMobileFeuillePlus`)
`ElementClickInterceptedException: element click intercepted: Element is not clickable at point (195, 872)` sur `menu-aide`, dans la feuille « Plus » à 390 x 844. Le point 872 est SOUS la fenêtre (844) : la feuille est encore en train de glisser depuis le bas quand le test clique (`visible("feuille-plus")` rend la main dès que l'élément est visible, pas à la fin de l'animation).

Ce que je sais : vert au run 1, vert au 3 rejeux isolés (03:41, 03:42, 03:43), et les 2 autres classes qui ouvrent la feuille (`MobileShellE2E`, mes tests mobiles) sont vertes aux deux runs. Ce que je ne sais pas : si la 5e entrée (feuille plus haute de 48 px, donc glissement un peu plus long) a augmenté la fréquence de cette course. Je l'ai classé intermittent, sans l'adapter (ce n'est ni un texte ni un sélecteur changé) et sans le déclarer régression (aucun comportement n'a changé : l'entrée « Aide » est là, cliquable, le test passe). **Piste de durcissement, non appliquée** : attendre dans `ChecklistPage.aideMobileFeuillePlus` (et `ShellPage.ouvrirPlus`) que le haut de `feuille-plus` soit à l'intérieur de la fenêtre avant de cliquer (`getBoundingClientRect().bottom <= innerHeight`), comme `FacturePecMobileE2E` centre ses cibles. À arbitrer par le CEO ; un 3e run complet serait nécessaire pour la valider.

## 4. Nouveaux e2e (12 tests, tous verts au run 2)

Pages ajoutées dans `e2e/pages/` : `ADeclarerPage`, `DeclarationsListePage`, `DeclarationDetailPage`, `AjouterFacturesDialogPage`, `BureauDeclarationDialogPage`, `SeuilDeclarationPage`. Support dans `e2e/support/` : `CabinetReel`, `DeclarationApi`, `Affichage`. Sélecteurs `data-testid` uniquement (une seule exception de forme : `By.tagName("body")` pour vérifier qu'un nom de patient n'apparaît nulle part sur une page « introuvable » ; `By.cssSelector` composés sur des préfixes de testid), attentes `WebDriverWait` uniquement, aucun `Thread.sleep`.

**Fixture de facturation RÉELLE** (`CabinetReel`) : la pile démo n'a que des factures d'essai. Chaque test crée son cabinet FICTIF NEUF par la commande d'onboarding du jar (comme `Fixtures.creerCabinetNeuf`), puis pose, SEULEMENT quand il le faut, une ligne `validation_facturation` par SQL avec le rôle propriétaire (`leverModeEssai`) : le test des factures d'essai émet d'abord une facture EN mode essai, lève le mode, puis émet les réelles. Les factures sont celles de l'API de facturation (PEC accordée, 10 séances à 11,500 DT, facture générée : 115,000 TTC, 107,477 HT, 7,523 TVA à 7 %). La seule autre écriture SQL propriétaire est le vieillissement d'une facture (`date_premiere_seance` et `date_derniere_seance` reculées), indispensable pour dépasser le seuil d'alerte (les séances de fixture sont dans le futur). Un cabinet par test (environ 35 s de préparation chacun, d'où ~6 min pour les 9 tests de bureau) : aucune donnée partagée entre tests ni avec la démo. Les cabinets créés restent en base (rien ne se supprime) : pile jetable.

### 4.1 `DeclarationLot1E2E` (1400 x 1000, 9 tests)

| Test | Critère | Vérifie |
|---|---|---|
| `a_declarer_regroupe_par_bureau_avec_alerte_sans_essai_ni_hors_cnam` | L1.2, L1.8 à L1.10 | trois factures réelles (bureaux 13, 13, 99), regroupées par bureau dans l'ordre ; la facture du 99 vieille de 45 jours en alerte (`data-alerte`, « En alerte », « il y a 45 jours »), les autres non ; facture d'essai (émise avant la levée du mode essai) ET facture hors CNAM absentes ; « 1 facture d'essai n'est pas proposée » ; pas de bandeau d'essai ; résumé « À déclarer : 3 ... » ; pastille du menu « 1 » (factures en alerte) ; même chose que l'API (3 items, `nbEssaiIgnorees` 1, `nbEnAlerte` 1) |
| `creer_ajouter_deux_factures_resume_retirer_retour_a_declarer` | L1.1, L1.3, L1.6 | état vide ; « Nouvelle déclaration » (boîte du bureau, choix du 13 dans la liste) ; ouverture immédiate sur « Brouillon du jj/mm/aaaa » (pas de code DEC), statut « Brouillon » ; boîte d'ajout : seules les 2 factures du 13 sont proposées, « 1 autre facture est d'un autre bureau », confirmer désactivé tant que rien n'est coché ; tout sélectionner, « 2 factures choisies » ; résumé **230,000 TTC / 214,954 HT / 15,046 TVA** (écran ET API), « 2 sur 200 factures », 2 liens actifs en base ; « Changer le bureau » disparaît ; « À déclarer » ne propose plus que la facture du 99 ; retrait : 115,000 / 107,477 / 7,523, message « est retirée ... de nouveau à déclarer », facture INCHANGÉE (statut, total, numéro, type relus en SQL), lien CONSERVÉ (2 liens, 1 actif) ; retour dans « À déclarer » avec le même numéro ; liste des déclarations : une ligne `BROUILLON`, « 1 facture », 115,000 |
| `preparer_une_declaration_en_un_clic` | L1.1 | « Préparer une déclaration » du bureau 99 : un clic crée le brouillon et l'ouvre ; bureau hors liste : avertissement non bloquant ; une seule déclaration créée |
| `avoir_refuse_dans_un_brouillon_puis_possible_apres_retrait` | H7a-8 | facture dans un brouillon : l'avoir est refusé DANS la boîte d'avoir avec le message de déblocage (`data-code` FACTURE_DECLAREE, `data-raison` BROUILLON, texte « dans une déclaration en préparation ... retirer ... avoir »), lien « Ouvrir la déclaration » présent ; aucun avoir créé (1 document pour la PEC, facture toujours EMISE) ; le lien mène à la déclaration, retrait ; l'avoir passe ensuite (type « Avoir CNAM », 2 documents, origine ANNULEE) ; la nouvelle facture émise sur la même PEC est la SEULE proposée (ni l'annulée ni l'avoir) |
| `refus_d_ajout_essai_avoir_deja_declaree_et_bureau_different` | L1.4, erreurs | par l'API : facture d'essai 409 `FACTURE_ESSAI_NON_DECLARABLE` ; avoir 409 `FACTURE_NON_DECLARABLE` raison AVOIR ; annulée 409 raison ANNULEE ; autre bureau 409 `BUREAU_DIFFERENT` avec `bureauDeclaration` 13 et `bureauFacture` 99 ; lot mêlé (bonne facture + autre bureau) : 409 et RIEN d'ajouté (tout ou rien, 0 lien) ; déjà dans un brouillon : 409 `FACTURE_DEJA_DECLAREE` raison BROUILLON avec `declarationId` ; bureau d'un brouillon non vide 409 `DECLARATION_NON_VIDE` ; identifiant inconnu 404 ; liste vide 400 ; à l'écran la boîte d'ajout d'un autre brouillon ne propose rien (essai, avoir, annulée, autre bureau, déjà prise exclus) et compte la facture d'un autre bureau |
| `changement_de_bureau_d_un_brouillon_vide` | L1.1 | « Changer le bureau » : saisie libre « 99 » (avertissement non bloquant, API confirme), retour au 13 par la liste ; après l'ajout d'une facture, le bouton disparaît |
| `seuil_d_alerte_dans_parametres` | L1.12, erreurs | seuil 30 par défaut ; la facture de 45 jours est en alerte ; seuil 60 enregistré (API : 60) : plus en alerte, texte « 60 jours », `nbEnAlerte` 0 ; ERREURS : 0 refusé à l'écran (erreur de champ, aucun message d'enregistrement, valeur serveur inchangée), PATCH 0 et 366 : 400, valeur serveur inchangée |
| `secretaire_sans_acces_a_la_declaration` | L1.14, erreurs | secrétaire : pas d'entrée de menu ni de pastille ; `/declarations`, `/declarations/a-declarer`, `/declarations/<id>` : page « accès réservé » ; API : 403 sur liste, à déclarer, résumé, détail, propositions, création, bureau, ajout, retrait ; aucune déclaration créée, aucun lien ; sans session : 401 (liste, à déclarer), création 401 ou 403 ; témoin : le kiné du même cabinet reçoit 200 |
| `isolation_de_deux_cabinets` | L1.13 | deux cabinets réels A et B, dans les DEUX sens : lecture, propositions, changement de bureau, ajout (sa facture à la déclaration de l'autre, la facture de l'autre à sa déclaration), retrait : 404 ; le 404 de B sur la déclaration de A a le même type, statut et mêmes champs qu'un identifiant inconnu et ne contient pas la facture de A ; rien n'est écrit (A garde 1 lien actif, B aucun) ; listes et « À déclarer » indépendantes ; à l'écran, le kiné de B ouvre `/declarations/<id de A>` : état « introuvable », jamais le titre, aucun nom de patient de A ; sa liste ne contient que sa déclaration, son « À déclarer » que sa facture |

### 4.2 `DeclarationLot1MobileE2E` (390 x 844, 3 tests)

| Test | Vérifie |
|---|---|
| `kine_feuille_plus_entree_et_pastille` | point d'alerte sur « Plus » ; « Déclarations » absente de la barre basse, présente dans la feuille avec ses quatre voisines, pastille « 1 » ; clic : `/declarations`, état vide ; aucun défilement horizontal (feuille, liste) |
| `a_declarer_et_detail_en_cartes` | « À déclarer » : groupes 13 et 99, alerte, bouton « Préparer une déclaration » >= 44 px, aucun défilement horizontal ; un clic ouvre le brouillon ; « Ajouter des factures » >= 44 px ; boîte d'ajout sans débordement ; détail en CARTES (pas de tableau), 230,000 / 15,046, « Retirer » >= 44 px ; retrait : 115,000, 1 lien actif ; « À déclarer » retrouve la facture |
| `secretaire_sans_entree_declarations` | feuille « Plus » de la secrétaire : ni « Déclarations », ni pastille, ni point sur « Plus » malgré une facture en alerte dans son cabinet ; Impayés présent ; `/declarations` : « accès réservé » ; aucun défilement horizontal |

### 4.3 Défauts de mes propres tests, corrigés pendant la fumée (aucun défaut de l'application)

- `isolation_de_deux_cabinets` : j'exigeais que le corps du 404 ne contienne pas l'identifiant de la déclaration de A ; le champ `instance` reprend l'URL demandée par B lui-même, ce n'est pas une fuite. Assertion remplacée par : même `type`, même `status`, mêmes champs qu'un identifiant inconnu, aucune trace de la FACTURE de A.
- `a_declarer_et_detail_en_cartes` : la barre basse fixe recouvrait « Retirer » en bas d'écran (clic intercepté). `DeclarationDetailPage.retirer` centre le bouton avant de cliquer.

## 5. Bugs trouvés

**Aucun bug de l'application trouvé par les nouveaux e2e.** Les 12 tests passent du premier coup côté application (hors corrections de mes tests, 4.3). Le seul rouge de run (3.2) est une course de synchronisation dans un helper existant, rejouée 3 fois en vert.

Observations :
1. **`IsolationFacturePecLot2E` n'est toujours jamais exécutée** (son nom ne finit pas par `E2E`, motif de surefire `**/*E2E.java`) : constat de S-UI-4a, inchangé, non touché.
2. **Les PNG de captures sont écrits par défaut dans `docs/produit/captures-*`** (`-De2e.captures.dir` pour changer). Mon run de captures a écrasé 46 PNG suivis par git et en a créé 3 ; j'ai tout rétabli (`git checkout` des deux dossiers, 3 fichiers nouveaux supprimés) après avoir copié mes captures dans `e2e/.run/captures-s7a/{blocages,parcours}`. Constat annexe : les captures régénérées portent d'autres noms que les PNG suivis (`02a-...-page-acces-reserve` contre `...-renvoyee-a-l-agenda`, `03b-...-a-faire-par-le-kine...`), donc les PNG de `docs/` sont en retard sur les captures actuelles (hors lot).
3. La veille de la machine (run 1) a duré environ 5 h : tout run long sur ce poste doit empêcher la mise en veille.

## 6. Limites (ce qui n'est PAS asserté)

- **Fiche PEC du kiné** : l'étape `etape-DECLARATION` du stepper (5 étapes) et le bouton principal « Ajouter à une déclaration » ne sont lus par AUCUN e2e (les e2e existants ne lisent pas ces éléments ; les nouveaux se concentrent sur les écrans de déclaration). Couvert seulement par les unitaires du dev et Chrome mock.
- Refus à l'ÉCRAN des 409 d'ajout (`BUREAU_DIFFERENT`, `FACTURE_DEJA_DECLAREE`, essai, avoir) : impossible à provoquer par l'interface, qui ne propose jamais ces factures ; vérifiés par l'API seulement (la boîte d'ajout est vérifiée pour l'absence de proposition). `DECLARATION_FIGEE` et `DECLARATION_PLEINE` (200 factures, ajouts bornés à 50) non joués (statuts non brouillon et 200 factures hors lot 1 / trop coûteux : une facture = environ 20 appels).
- Facture hors CNAM : absente de « À déclarer » (vérifié) ; son refus 409 `FACTURE_HORS_CNAM` n'est pas joué (le front et le mock ne le produisent pas, D-169).
- Liste des déclarations : pagination, tri, filtre de statut, état d'erreur de chargement non joués. « À déclarer » tronqué à 500 non joué.
- Avoir refusé, variante `FIGEE` (sans issue) : lot 2, non jouable. Lien de déblocage testé en variante `BROUILLON` seulement.
- Arabe et RTL : non joués (langue masquée).
- Concurrence (deux ajouts simultanés de la même facture, L1.5) : couverte par les tests back (`DeclarationConcurrenceTest`), pas en e2e.
- Journal d'audit des déclarations (L1.15) et minimisation (L1.16) : non lus en e2e (tests back).
- Seuil d'alerte : 0 et 366 par l'API, 0 par l'écran ; le bord 365 et 1 ne sont pas joués en e2e.
- Mobile : un seul gabarit (390 x 844) ; pas de 360 ni de tablette.
- Captures du run 3 non relues visuellement.

## 7. État de la pile à la fin

Pile du CEO RESTAURÉE avec le NOUVEAU jar (V8 appliquée) : conteneur `kine-e2e-pg` sur 56432 (base neuve), back sur 8080 (profil demo), `ng serve --proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true --ssl --port 4200` lancé depuis `frontend/` (journal `e2e/.run/front-https.log`, sans « generation failed »). Mon `ng serve` 4301 est arrêté. Vérifié : `https://localhost:4200/` 200, `https://localhost:4200/api/v1/config` 200, `GET /api/v1/factures-a-declarer/resume` avec session kiné (cabinet de démo) 200 `{"seuilJours":30,"nbADeclarer":0,"nbEnAlerte":0,"modeEssai":true}`. Conteneurs n8n et job-ops non touchés.
