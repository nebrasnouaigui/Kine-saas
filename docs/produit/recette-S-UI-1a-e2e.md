# Recette e2e S-UI-1a (2026-11-24), 2e passe après correction de BUG-1 et M1

Rédigé par le testeur. Aucun test modifié, rien commité.

## 1. Historique (honnêteté sur les passes)

| Passe | Début (UTC) | Résultat | Valeur |
|---|---|---|---|
| 1. `MobileShellE2E` et `ConnexionE2E` contre un ancien build | 17:04 à 17:08 | rouges | INVALIDE (ancien build, alerte du CEO) |
| 2. `MobileShellE2E` (5) et `ConnexionE2E` (7), build 17:09 | 17:09:07 | 0/5 et 1/7 | VALIDE : BUG-1 (NG0200, aucune page ne s'affiche), signalé au CEO, corrigé depuis |
| 3. Vérification de `/connexion` sur https://localhost:4200 | 17:24 | aucune erreur NG0200, bandeau traduit « DONNÉES FICTIVES », écran rendu | OK |
| 4. `MobileShellE2E` (6, avec le nouveau cas M1) et `ConnexionE2E` (7), build recompilé 17:24:36 | 17:24:38 | 13 comptés, 12 verts, 1 rouge, 0 ignoré | VALIDE |
| 5. SUITE COMPLÈTE | **17:26:58** (fin 18:19:46) | **296 comptés, 267 verts, 7 rouges (6 échecs + 1 erreur), 22 ignorés** | VALIDE |
| 6. M1 rejoué seul 2 fois | 18:20:19 et 18:20:52 | rouge les 2 fois (même cause que la passe 4) | VALIDE |

Méthode : le serveur du CEO sur 4200 est en https et Chrome des e2e n'accepte pas le certificat auto-signé (`E2EBase` sans `acceptInsecureCerts`, support non modifié). J'ai donc relancé MON `ng serve` en http sur le port 4201 (`--proxy-config proxy.conf.json`), compilé à jour (17:24:36 UTC), avec `-De2e.db=jdbc:postgresql://localhost:56432/kine -De2e.front=http://localhost:4201 -De2e.frontApi=http://127.0.0.1:4201`. Il est ARRÊTÉ à la fin. Fenêtre de Chrome des e2e : 1400 x 1000 (définie par `E2EBase`, inchangée), pas 1366 exactement.

## 2. `MobileShellE2E` (390 x 844) : 5 verts sur 6

Verts : connexion sur une colonne sans défilement horizontal et bouton >= 48 px ; erreur de connexion en trois parties ; kiné (barre basse Agenda/Patients/Caisse/Plus, navigation, entrée active, accueil, feuille « Plus » complète) ; secrétaire (feuille « Plus » sans menus réservés) ; `dir="rtl"` injecté sans débordement.

Rouge : `mot_de_passe_temporaire_deconnexion_dans_l_entete` (M1), `MobileShellE2E.java:90`, reproductible (3 fois sur 4 avec ce message) :
`ElementClickIntercepted : <input data-testid="creation-mdp" ...> is not clickable at point (195, 546). Other element would receive the click: <mat-label>`.
Cause : le test crée une secrétaire par `UtilisateursPage.creerSecretaire` dans la boîte « Créer un utilisateur » à 390 px ; `BasePage.saisir` clique d'abord le champ vide, et son libellé flottant (`mat-label`) intercepte le clic. C'est le piège déjà documenté dans `e2e/README.md` (« champs saisis sans clic préalable », libellé flottant), propre à la largeur mobile (le même Page Object passe à 1400 px dans `UtilisateursE2E`). Ce n'est pas un texte ou un sélecteur changé par S-UI-1a : classification = test fragile à ce viewport (le libellé est cliquable pour un humain). Je n'ai PAS adapté (le correctif revient à changer `UtilisateursPage`/`BasePage` ou à créer la secrétaire par l'API `ApiClient` dans ce test : choix du CEO). Une 4e occurrence, en suite complète, a donné à la place un Timeout sur `utilisateurs-table` (ligne 90 aussi, `attendreCharge`) : intermittent, non élucidé ; à surveiller après le correctif.
Conséquence : le comportement M1 lui-même (Déconnexion dans l'en-tête, pas de barre basse avec mot de passe temporaire) n'est PAS encore démontré par un e2e vert.

## 3. `ConnexionE2E` : 7 verts sur 7 (passe 4 et passe 5).

## 4. Suite complète : 296 comptés, 267 verts, 7 rouges, 22 ignorés (début 17:26:58 UTC)

Ignorés : RTL (arabe masqué), captures sans `-De2e.captures=true`, `Assumptions` sur pile non neuve. Le total (296) dépasse 286 de la dernière suite car il inclut `MobileShellE2E` (+6) et d'autres classes comptées en plus ; ne pas comparer 267 verts à 268.

| Rouge | Valeur attendue / obtenue | Cause |
|---|---|---|
| `AgendaFerieE2E.critere1_2_3_bandeau_en_vue_semaine` | « 2 séances planifiées ce jour » / « 3 ... » | donnée : plus de rendez-vous dans la base qu'attendu |
| `AgendaFerieE2E.critere5_la_secretaire_voit_les_bandeaux` | « 1 séance » / « 2 séances » | idem |
| `I18nPatientsE2E.arabe_non_expose_francais_ltr` | « Consentement non recueilli » / « Consentement recueilli le 23/11/2026 22:13 par Secrétaire Démo » | donnée : le patient de démo P03 a déjà un consentement saisi par la suite du 23/11 |
| `PecAgendaE2E.pastille_pec_dans_l_agenda` | « 5 rest. » / « 4 rest. » | donnée : une séance de plus effectuée sur la PEC de démo |
| `PecE2E.critere13_bandeau_consentement_non_bloquant` | bandeau de consentement attendu présent / absent | donnée : consentement déjà recueilli (même P03) |
| `PecSuiviE2E.critere3_a_7_donnees_de_demo` | « 3 » séances faites / « 4 » | donnée : une séance de plus effectuée |
| `MobileShellE2E.mot_de_passe_temporaire_deconnexion_dans_l_entete` | voir 2 | test fragile à 390 px |

Lecture : les 6 rouges de la suite à 1400 px sont tous des écarts de DONNÉES DE DÉMONSTRATION (compteurs de séances et consentement de P03), pas de textes ni de sélecteurs. Ils sont probablement dus à ce que la base n'est pas neuve (la suite du 23/11 a laissé ces données ; ces tests, comme `RattachementRetroactifE2E`, ne sont garantis que sur pile neuve selon le README et la recette S6b). Cette hypothèse est COHÉRENTE avec les valeurs, mais NON PROUVÉE : il faudrait rejouer ces 6 tests sur une base neuve (`stack.sh down` puis `up`, ce qui coupe le stack du CEO ; non fait). Aucun lien visible avec S-UI-1a : aucun de ces tests ne lit un message ou un libellé que S-UI-1a a changé. Ils ne peuvent pas être comptés comme verts.

Aucune régression S-UI constatée à 1400 px parmi les 289 tests exécutés hors données (267 verts, y compris la connexion, la navigation haute, Paramètres, Caisse, Impayés, factures, isolation entre cabinets).

## 5. À décider par le CEO

1. M1 : choisir le correctif du test (création de la secrétaire par l'API dans ce test, ou saisie sans clic préalable dans `UtilisateursPage`), puis le rejouer. Rien n'a été adapté.
2. Rejouer les 6 rouges de données sur une pile neuve pour les confirmer verts (ou accepter le risque).
3. Non couvert par les e2e : rendu réel sur téléphone, safe-area, défilement ; à voir sur l'appareil.

## 6. Stack

Laissé allumé : PG `kine-e2e-pg` (56432), back 8080, `ng serve` https 4200 du CEO. Mon `ng serve` 4201 est arrêté. Conteneurs n8n et job-ops non touchés. Journal complet : `e2e/.run/full-sui.log`.

## 7. 3e passe : correction du test M1, pile NEUVE, confirmation des 6 rouges de données

Décisions du CEO appliquées. Seul changement de code : `e2e/tests/MobileShellE2E.java`, test M1 : la secrétaire est maintenant créée par l'API (`Fixtures.creerSecretaire`) au lieu de la boîte « Créer un utilisateur » ; ajout d'une assertion explicite que `deconnexion` est visible dans l'en-tête sans barre basse ; le test enchaîne : connexion avec mot de passe temporaire, `/changer-mot-de-passe`, pas de barre basse, pas de défilement horizontal, `deconnexion` affichée, clic = retour à `/connexion`. Aucun code applicatif touché.

Pile NEUVE : `stack.sh down` puis `up` (début 18:23:00 UTC, prête 18:25:47 UTC, base vierge, jar du 23/11 inchangé car le back n'a pas bougé, front en http sur 4200 pour les e2e).

| Run | Début (UTC) | Résultat |
|---|---|---|
| AgendaFerieE2E, I18nPatientsE2E, PecAgendaE2E, PecE2E, PecSuiviE2E, MobileShellE2E (6 cas dont M1 corrigé), ConnexionE2E, pile neuve | 18:25:55 (fin 18:34:08) | **44 comptés, 42 verts, 0 rouge, 2 ignorés (RTL arabe masqué)** |
| M1 seul, 3 rejeux de suite | 18:34:47, 18:35:18, 18:35:48 | 3 verts sur 3, aucun Timeout sur `utilisateurs-table` (plus de passage par cet écran) |

Conclusion : les 6 rouges de la suite complète sont CONFIRMÉS comme des écarts de données de démonstration (base non neuve), pas des régressions S-UI. M1 est démontré par un e2e vert à 390 px. L'intermittence `utilisateurs-table` n'a pas été reproduite ; le chemin qui la produisait n'est plus emprunté par ce test (cause non élucidée, à garder en mémoire). Réserve : la suite COMPLÈTE de 296 n'a pas été rejouée d'un trait sur la pile neuve ; la confirmation porte sur les 7 classes ci-dessus (les 6 cas rouges, mobile, connexion) ; les autres classes étaient vertes à la passe 5.

Remise en service pour le téléphone (18:36:58 UTC) : PG `kine-e2e-pg` (56432) et back 8080 (profil demo) en service ; `ng serve --proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true --ssl --port 4200` lancé depuis `frontend/` (journal `e2e/.run/front-https.log`). `curl -k https://localhost:4200/` : 200 ; `https://localhost:4200/api/v1/config` : 200 ; `http://localhost:8080/api/v1/config` : environnement DEMO. Les e2e ne peuvent plus viser ce serveur en https (certificat auto-signé) ; pour rejouer, repasser par un `ng serve` http sur un autre port. La base est vierge (données de démonstration seules).
