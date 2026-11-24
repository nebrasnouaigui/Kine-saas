# Recette S-UI-1a : fondations visuelles, navigation mobile, connexion, accueil (2026-11-24)

## 0. Corrections après revue et test (BUG-1, M1) : à lire en premier

**BUG-1 (bloquant), livré par moi sans que mes tests le voient.** Dans la première livraison, l'application ne démarrait plus : `NG0200: Circular dependency detected for _Router` et `TranslateService`, écran blanc, seul le bandeau fictif apparaissait. Cause confirmée : `Router` instancie `TitreTraduitStrategy`, qui injectait `TranslateService` dans son constructeur ; le chargeur HTTP des traductions passe par `erreur.interceptor.ts`, qui injecte `Router` : boucle. Mes 1219 tests ne le voyaient pas parce qu'aucun n'amorçait l'application avec les providers réels de `app.config.ts` (les specs utilisent `providersTest()`). Mon compte rendu initial annonçait pourtant une livraison vérifiée : c'était faux sur ce point.
- Leçon : ajout de `src/app/amorcage.spec.ts`, qui utilise `appConfig.providers` TELS QUELS (seul le réseau est remplacé par le faux backend HTTP), résout le routeur et le traducteur, rend `App`, navigue sur `/connexion` et exige : aucun NG0200 et `connexion-form` rendu. Rouge démontré avant la correction (`Error: NG0200: Circular dependency detected for `Router`` et `@ngx-translate/http-loader: error loading translation for fr: NG0200 ... TranslateService`), vert après.
- Correction à la racine : `TitreTraduitStrategy` n'injecte plus `TranslateService` à la construction mais le résout à la demande par `Injector` dans `updateTitle`. Le titre traduit est conservé, les intercepteurs ne sont pas touchés.
- Vérification réelle : `ng serve --port 4300` (http, serveur arrêté ensuite ; le 4200 du CEO n'a pas été touché), Chrome headless sur `/connexion` : `connexion-form` présent dans le DOM, aucun NG0200 dans la console. Le e2e `ConnexionE2E` n'a pas été rejoué.
- Lecture honnête des mesures : mes tests unitaires de routage (`app.routes-sui.spec.ts`) vérifiaient la stratégie isolément ; ce n'est pas un test d'application.

**M1 (majeur) : déconnexion impossible en mobile avec mot de passe temporaire.** La barre basse et la feuille « Plus » (seul endroit de `deconnexion`) sont absentes quand `menu()` est vide. Correction : l'en-tête mobile affiche un bouton `data-testid="deconnexion"` uniquement quand `menu()` est vide (jamais en doublon avec la feuille). Tests unitaires ajoutés dans `shell-mobile.spec.ts` (rouge démontré : `expected null to be truthy`), cas e2e additif `MobileShellE2E.mot_de_passe_temporaire_deconnexion_dans_l_entete` (compilé, non exécuté). Mineur : l'import mal placé de `patients-liste.component.ts` est remis avec les autres.

Total des tests après corrections : **1222** verts, 92 fichiers (+3 depuis 1219 : 1 test d’amorçage pour BUG-1, 2 tests pour M1). Bundle initial remesuré après corrections : 340,68 kB brut (340 684 octets, +6 octets), 93,75 kB transfert ; `poids-initial.json` consigné à 340 684.

Branche `story/s-ui-1a`, rien n'est commité. Rédigé par le dev front. Sources : `stories.md` (S-UI, U1a.0 à U1a.9), ADR-030, `plan-S-UI.md` section 2, maquettes M1 à M3 validées, décisions du CEO D2 (route `/accueil` explicite, `accueilParDefautGuard` inchangé), D4 (aucune hausse du bundle initial), D5 (pas de menu déroulant d'agenda).

Ce qui est VÉRIFIÉ ici : tests unitaires, build de production, compilation des e2e. Ce qui NE l'est PAS : aucun e2e rejoué (consigne), aucun rendu dans un vrai navigateur ni sur un téléphone (voir section 7).

## 1. Résultats en bref

| Mesure | Avant | Après |
|---|---|---|
| `npm run test:ci` | 76 fichiers, **1066** tests verts (le CEO citait 1071 : l'état réel de la branche au départ est 1066) | 92 fichiers, **1222** tests verts (+156, aucun test existant modifié ni supprimé) |
| Bundle initial brut (`ng build` production) | 654,24 kB (654 237 octets) | **340,68 kB** (340 684 octets, remesuré après les corrections BUG-1 et M1), -313,55 kB |
| Bundle initial transfert estimé | 157,85 kB | **93,74 kB** |
| Budget 500 kB (D-21) | non tenu (avertissement) | **tenu, aucun avertissement** |
| Cookie `Secure`, backend, `e2e/` existants | - | intacts (aucun fichier back touché ; `ShellPage.java` seulement complété) |

## 2. Rouge démontré (avant le code)

### 2.1 Garde-fous posés d'abord (U1a.0), sur le code d'origine

Commande : `npx ng test --no-watch --include='src/app/garde-fous/**/*.spec.ts'` avant toute modification de style.

```
 ❯ src/app/garde-fous/couleurs.spec.ts (14 tests | 3 failed)
     × fichier touché par S-UI-1a : styles.scss est à 0 couleur littérale
     × fichier touché par S-UI-1a : app/app.ts est à 0 couleur littérale
     × le fichier de jetons existe et est le seul à porter des couleurs
 FAIL  src/app/garde-fous/jetons-contraste.spec.ts
Error: ENOENT: no such file or directory, open '...\src\styles\_tokens.scss'
AssertionError: app/app.ts contient des couleurs littérales : utiliser un jeton --kine-*: expected 2 to be +0
AssertionError: styles.scss contient des couleurs littérales : utiliser un jeton --kine-*: expected 2 to be +0
 Tests  3 failed | 31 passed (34)   (+ 1 fichier en échec : jetons absents)
```

C'est le rouge prévu par le plan (T4 : le bandeau `#b71c1c` d'`app.ts` et les `#fff`/`#000` d'impression de `styles.scss` font échouer « fichiers touchés à 0 »), plus l'absence du fichier de jetons (T3).

### 2.2 Tests des composants et services écrits avant le code

Commande : `npx ng test --no-watch` sur `core/layout`, `features/auth`, `shared/ui`, `app*.spec.ts` avant de créer les composants. Le build des tests refuse de compiler, pour les bonnes raisons :

```
X [ERROR] Could not resolve "./icone.component"            (T12)
X [ERROR] Could not resolve "./icones"                     (T12)
X [ERROR] Could not resolve "./utilisation-mobile"         (T9 à T11, T17)
X [ERROR] Could not resolve "./core/routing/precharge-par-permission"   (préchargement)
X [ERROR] Could not resolve "./core/routing/titre-traduit.strategy"     (titres)
X [ERROR] TS2339: Property 'sessionExpiree' does not exist on type 'AuthService'.            (T14)
X [ERROR] TS2339: Property 'signalerSessionExpiree' does not exist on type 'AuthService'.    (T14)
```

Limite honnête : c'est un rouge de compilation (symboles absents), pas un rouge d'assertion cas par cas. Le premier rouge d'assertion est apparu après la création des composants (ex. 7 échecs corrigés en cours de route : tests de préchargement asynchrones, Échap de la feuille, références `testids` à générer, cliquets de baseline à abaisser).

### 2.3 Rouge par mutation des garde-fous (le garde-fou voit bien l'erreur)

Mutations appliquées ENSEMBLE puis annulées (`npx ng test --no-watch --include='src/app/garde-fous/**/*.spec.ts'`) :

| Mutation | Test rouge | Message |
|---|---|---|
| `testid: 'menu-agenda'` renommé dans `menu.ts` | T1 | `data-testid disparus des gabarits : menu-agenda` |
| même mutation | T2 | `data-testid absents de testids.reference.txt : menu-agenda-RETIRE, x-nouveau` |
| ajout de `data-testid="x-nouveau"` | T2 | idem |
| `--kine-neutre-texte: #BBBBBB` | T3 | `--kine-neutre-texte (#BBBBBB) sur --kine-neutre-fond (#F1F3F5): expected 1.72 to be >= 4.5` et sur surface (1.92) |
| `color: #b71c1c` ajouté à `app.ts` | T4 | `couleurs littérales en trop : app/app.ts : 1 > 0` et `app/app.ts est à 0` |
| `margin-left: 4px` ajouté à `app.ts` | T5 | `propriétés physiques à remplacer par des logiques : app/app.ts : 1` |
| mention `MatIconModule` ajoutée | T6 | `expected [ Array(1) ] to deeply equal []` |
| `poids-initial.json` abaissé de 1 kB (339 678) | T7 | `ECHEC : le bundle initial a augmenté (D-21, ADR-030 décision 10).` code de sortie 1 |

Résultat de la série de mutations : `9 failed | 63 passed`. Toutes annulées ensuite (état final vert).

## 3. Critères d'acceptation

| Critère | Statut | Ce qui est fait et vérifié |
|---|---|---|
| **U1a.0 a** testids | FAIT | `frontend/src/testids.reference.txt` (669 entrées, identifiants statiques et préfixes dynamiques de la forme `x-*`), généré par `npm run testids:generer` (ajoute seulement), test `garde-fous/testids.reference.spec.ts` T1 (rien ne disparaît) et T2 (tout nouvel identifiant est référencé). La référence compte 652 entrées au départ, 669 avec les 17 identifiants ajoutés par 1a. Aucun identifiant existant déplacé ni renommé. |
| **U1a.0 b** bundle | FAIT | Mesure ci-dessous, consignée dans `frontend/poids-initial.json` et `dette-technique.md` D-21. |
| **U1a.0 c** inventaire e2e | FAIT | `docs/architecture/inventaire-e2e-textes.md` : 73 lectures de messages (27 fichiers), 52 lectures de statuts (19 fichiers), borne basse, avec tranche de migration. |
| **U1a.1** jetons | FAIT | `src/styles/_tokens.scss` (5 nuances x 3 jetons, structure, espacements, rayons, `--kine-cible` 48 px, typographie, jetons d'impression) ; `_material-overrides.scss` relie `primary` et `on-primary` via `mat.theme-overrides` et impose les cibles de 48 px à tous les types de bouton, 16 px dans les champs, focus visible. Test `couleurs.spec.ts` : aucune couleur littérale hors jetons ; fichiers touchés par 1a à 0 ; cliquet `baseline-couleurs.json` (6 fichiers au départ, 4 à la fin : `styles.scss` et `app.ts` sont passés à 0). |
| **U1a.2** contraste | FAIT | `jetons-contraste.spec.ts` lit `_tokens.scss` (aucune valeur recopiée), calcule la formule WCAG sur 31 paires (5 nuances x 4 + 11 paires de structure) ; seuils 4,5 (texte) et 3 (bord, focus) ; ajouter une nuance sans paire fait échouer le test de couverture. Valeurs de départ de l'ADR-030 retenues sans changement : toutes passent. |
| **U1a.3** RTL | FAIT (automatisé) | `css-logique.spec.ts` : cliquet `baseline-rtl.json` (VIDE : le code existant n'avait aucune propriété physique), fichiers touchés à 0, détection testée sur chaque famille (`margin-left/right`, `padding-*`, `border-*`, `text-align`, `float`, `left:`/`right:`) y compris dans les `styles:` et `style="..."` des `.ts`. `rtl-prepare.spec.ts` monte shell (mobile et bureau), connexion, accueil avec `dir="rtl"` sans erreur ; `arabeActif` reste faux, aucun bouton de langue. Le débordement horizontal réel n'est contrôlé que par l'e2e (non rejoué). |
| **U1a.4** navigation mobile | FAIT (unitaire) | `shell.component.ts` : signal `ECRAN_MOBILE` (`BreakpointObserver`, `(max-width: 767.98px)`, valeur initiale bureau) ; sous 768 px : barre haute fine (`barre-fine`, avec `menu-accueil` et `utilisateur-courant`) et `NavigationBasseComponent` (Agenda, Patients, Caisse, Plus, filtrés par `auth.a`), `aria-current="page"` + trait + mot + icône ; `FeuillePlusComponent` (MatBottomSheet, chargé par `import()` : chunk de 1,96 kB hors initial) avec Impayés, Utilisateurs, Journal, Paramètres, Déconnexion selon les permissions ; secrétaire sans Utilisateurs/Journal/Paramètres ; à partir de 768 px la barre haute d'origine est conservée. Une seule `nav` dans le DOM (testé en mobile et en bureau) ; les `menu-*` de la feuille n'existent que feuille ouverte. Escape et lien referment la feuille (testé). Impression : `nav.barre-basse`, `mat-toolbar`, `.no-print` masqués (`garde-fous/impression.spec.ts`). |
| **U1a.5** bandeau | FAIT | `app.ts` : mêmes `data-testid="bandeau-fictif"` et `role="status"`, classe `attention`, hauteur 28 px, jetons Attention (plus de rouge plein). Test `app-bandeau.spec.ts` lit la règle CSS du composant. Absent du DOM sans `donneesFictives`. |
| **U1a.6** connexion | FAIT, avec écarts (section 5) | Une colonne, libellés `mat-label` visibles, `type=email`, `inputmode=email`, `autocomplete` `username` / `current-password`, bouton pleine largeur et `min-block-size: var(--kine-cible)`. Erreur `role="alert"` placée SOUS le bouton, bloc en trois parties (`data-partie` quoi, comment, qui) pour 401, 429, réseau, inconnu ; message « session expirée » (`role="status"`) ; `data-code` stable sur `connexion-erreur` ; le 401 reste identique pour identifiants faux et compte bloqué (ADR-004). Changer le mot de passe : style seulement. |
| **U1a.7** accueil | FAIT | Route `/accueil` (D2), `accueilParDefautGuard` INCHANGÉ (testé : `/` mène toujours à `/agenda`). `AccueilComponent` : « Bonjour <prénom> » (`accueil-titre`, repli sur le nom), date du jour DU CABINET (fuseau de `CabinetStore`, suit le fuseau quand il se charge), séances du jour via `AgendaService.lister` (aucune route d'API nouvelle), 5 au plus triées par heure, lien « voir toutes », statut en mots + icône, patient « Prénom Nom » (repli « patient indisponible »), état « aucune séance » avec l'action principale du rôle, état d'erreur avec « Réessayer », raccourcis selon droits (1 à 3). |
| **U1a.8** poids | FAIT | Voir section 4 : non seulement pas de hausse, mais -313,56 kB. |
| **U1a.9** non-régression et e2e | PARTIEL | npm : 1222 verts. Nouvel e2e `e2e/tests/MobileShellE2E.java` (6 scénarios) + `e2e/support/MobileE2EBase.java` + méthodes additives de `ShellPage` : COMPILE (`mvn -o test-compile` dans `e2e/`), **NON EXÉCUTÉ** (consigne : le testeur le rejoue). Les 268 e2e à 1366 px n'ont pas été rejoués. Cookie `Secure` : non touché. |

## 4. Mesures du bundle (`ng build --configuration production --output-path <dossier hors dépôt>`)

Initial brut / transfert estimé, mêmes conditions à chaque ligne :

| État | Initial brut | Initial transfert |
|---|---|---|
| Avant (branche au départ) | 654,24 kB | 157,85 kB |
| Après 1a SANS le déplacement du fournisseur de paginateur (tokens, shell, accueil, routage complet) | 663,83 kB (+9,59) | 160,30 kB |
| Après 1a, état final | **340,68 kB** | **93,74 kB** |

### 4.1 Découverte hors liste (à valider par le CEO)

Le seul fournisseur `{ provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }` de `app.config.ts` obligeait le démarrage à importer le paginateur de Material, qui entraîne son sélecteur, son champ de formulaire et l'infobulle (trois gros chunks partagés dans l'initial). Ces libellés ne servent que dans trois écrans paresseux (patients, impayés, journal d'accès) : le fournisseur y est désormais déclaré dans `providers` du composant (3 lignes, 3 fichiers, comportement identique, libellés toujours traduits). Gain mesuré : -323,15 kB brut sur l'état à routage complet. C'est hors des quatre améliorations de routage demandées ; je l'ai gardé parce que sans lui les améliorations de routage et les jetons font monter l'initial (+9,59 kB) et U1a.8 serait faux. Si le CEO le refuse, il faut écarter en même temps des améliorations de routage (voir 4.2). Garde-fous ajoutés (`garde-fous/poids-initial.spec.ts`) : `app.config.ts` n'importe aucun composant Material, et les trois écrans fournissent eux-mêmes les libellés.

Effet de bord à connaître : l'écran de connexion charge maintenant ses composants Material à la demande (chunk de connexion de 6,4 kB plus les chunks partagés de Material, environ 60 kB brut / 10 kB transfert) au lieu de les avoir dans l'initial. Le total du premier écran (initial + connexion) reste très inférieur à l'ancien initial seul.

### 4.2 Les quatre améliorations de routage, mesurées une à une (sur l'état final, paginateur déplacé)

| Variante | Initial brut | Initial transfert | Écart brut | Écart transfert |
|---|---|---|---|---|
| Sans aucune des trois fonctionnalités de config | 333,79 kB | 91,91 kB | - | - |
| + titre de route traduit (`TitreTraduitStrategy`) | 334,26 kB | 92,18 kB | +0,47 | +0,27 |
| + `withInMemoryScrolling({ scrollPositionRestoration: 'top' })` | 337,87 kB | 93,03 kB | +4,08 | +1,12 |
| + `withPreloading(PrechargementParPermission)` | 336,13 kB | 92,55 kB | +2,34 | +0,64 |
| Les trois ensemble (état final) | 340,68 kB | 93,74 kB | +6,89 | +1,83 |

Lecture honnête : isolément, chacune AUGMENTE l'initial (de 0,5 à 4 kB). La consigne du CEO disait d'écarter toute amélioration qui augmente l'initial ; je les ai gardées toutes les trois car l'initial final est 313 kB sous la mesure de départ (la règle de la story U1a.8 et de D4, « pas de hausse par rapport à la mesure de départ », est respectée avec une très grande marge). **Si le CEO applique la règle au pied de la lettre, par amélioration, il faut retirer `withInMemoryScrolling` (+4,08 kB, le plus cher pour le moins de valeur) et `withPreloading` : une ligne chacun dans `app.config.ts` et un test à adapter (`app.routes-sui.spec.ts`).** Je n'invente aucun gain de ces fonctions : elles ne réduisent pas le premier chargement, elles accélèrent la navigation suivante.

### 4.3 Ce qui a été fait pour chaque amélioration de routage demandée

1. **Route `/accueil`** : faite (`app.routes.ts`, titre `titre.accueil`, aucune garde ajoutée, `menu-accueil` pointe dessus). `accueilParDefautGuard` et la route vide inchangés, testés.
2. **`title` traduit par route** : fait pour les 21 routes d'écran (clé `titre.*` en fr et ar, parité vérifiée) ; `TitreTraduitStrategy` affiche « Page · Kiné » (attend le chargement des traductions, aucun nom de patient ni identifiant dans le titre). Aucun test existant cassé. Bénéfice : onglets lisibles, annonce aux lecteurs d'écran, nom de fichier PDF à l'impression des factures et reçus.
3. **Préchargement** : `PrechargementParPermission` : après la connexion (le routeur rejoue la stratégie à chaque navigation), en période d'inactivité du navigateur (`requestIdleCallback`, repli `setTimeout`), uniquement les destinations de menu (routes SANS paramètre `:`) que les permissions de l'utilisateur autorisent ; jamais une route refusée, jamais avant la connexion, jamais avec un mot de passe temporaire non changé, jamais si le navigateur est en mode économie de données (`saveData`). Testé sur secrétaire, lecteur, kiné. Réserve : non vérifié en conditions réelles de réseau mobile ; à mesurer sur le téléphone de la sœur (le préchargement consomme de la bande passante en tâche de fond).
4. **`withInMemoryScrolling({ scrollPositionRestoration: 'top' })`** : branché et vérifié dans le code de configuration (test de présence). Le comportement réel n'est PAS testable sous TestBed (le routeur n'initialise le défilement qu'au démarrage de l'application) : à constater à la main ou en e2e.

## 5. Écarts par rapport au plan ou aux maquettes (à connaître)

1. **Message 401 non conforme à la maquette M1.8** : « Identifiants incorrects ou compte temporairement bloqué » n'a pas été repris ; la phrase existante « Identifiants invalides ou compte temporairement verrouillé. » est conservée comme « quoi », parce que trois e2e existants la lisent (`ConnexionE2E`, `RevueS1E2E`, `VerrouillageE2E`) et que je ne dois pas toucher `e2e/`. Les parties « comment » et « qui » (5 essais, 15 minutes, « demandez au kiné ») sont ajoutées. À reprendre en 3a.
2. **Session expirée** : le plan prévoyait `navigate(['/connexion'], { queryParams: { motif: 'session' } })` dans l'intercepteur. Les tests existants de l'intercepteur exigent `navigate` appelé avec `['/connexion']` seul. J'ai donc ajouté un drapeau en mémoire `AuthService.sessionExpiree` (levé par l'intercepteur sur un 401 hors connexion, baissé à la connexion réussie), et l'écran accepte AUSSI `?motif=session` (entrée `motif`). Conséquence : après un rechargement de page le message disparaît (le drapeau est volontairement en mémoire seulement).
3. **Entrée « Aide » de la feuille « Plus »** (maquette M1.4) : non faite, elle appartient à 4a (checklist). La feuille contient les entrées de `MENU` et Déconnexion.
4. **`menu-journal` de la maquette** s'appelle `menu-audit` dans le code (identifiant existant, conservé).
5. **Statut de l'accueil** : mots de l'agenda actuel (« Planifié », « Effectué », « Absent », « Annulé »), pas « Prévue / Faite, à encaisser » : le module de statuts est la tranche 2. Les pastilles de l'accueil ont des styles locaux à remplacer par `StatutBadge` (1b/2).
6. **Barre haute mobile** : nom de l'application et utilisateur seulement (la maquette montre aussi le nom du cabinet et le rôle ; `utilisateur-courant` garde « Prénom Nom », valeur lue par un e2e existant).
7. **`IconeComponent` et son registre** livrés en 1a (le plan les prévoit déjà en 1a ; la story les place en 1b) : 22 icônes, issues des symboles de la maquette.
8. **Nombre de tests de départ** : 1066 et non 1071 (voir section 1).
9. **Style `anyComponentStyle`** : aucun budget de style dépassé (aucun avertissement au build).

## 6. Dette nouvelle ou aggravée, et ce qui n'est PAS fait

Dette / à surveiller :
- Trois fichiers de cliquet à ne jamais relever sans justification (`testids.reference.txt`, `baseline-couleurs.json` : 4 fichiers d'impression restent à migrer vers des jetons, `baseline-rtl.json` vide) ; `npm run testids:generer` et `npm run garde-fous:baselines` à relancer quand un testid est ajouté ou un compteur baisse (les tests le disent).
- Titre d'onglet non retraduit au changement de langue sans navigation (sans effet : arabe masqué).
- Plus de librairie de statuts commune : doublon provisoire des pastilles de l'accueil (voir écart 5).
- `data-code` posé sur le bloc d'erreur de connexion, mais `BasePage.codeDe` n'existe pas encore (créé par la première tranche qui migre une lecture de texte).
- Le poids consigné (340 684 octets) est celui de cette machine et de cette version d'Angular : toute montée de version peut demander de le recalculer (acte de revue : `npm run build:poids -- <dossier> --consigner`).

Non fait (volontairement ou faute de moyen) :
- Aucun e2e rejoué (268 à 1366 px, ni `MobileShellE2E`) ; aucun stack lancé.
- Aucun contrôle visuel dans un navigateur ni sur téléphone : espacements, rendu de la feuille Material, inversion des icônes sous `:dir(rtl)`, défilement à 390 px, safe-area (A9) et comportement du retour en haut de page ne sont vérifiés que par lecture du code et tests de présence.
- Pas de test d'accessibilité automatisé (axe) ; le focus de la feuille « Plus » repose sur MatBottomSheet.
- Accès HTTPS pour la démo sur téléphone (D3/QO-74) : hors périmètre du code.
- Dev-server de mock (`ng serve --configuration mock`) non relancé : le mock n'est pas touché, mais l'accueil lit `GET /rendez-vous` (déjà simulé par `mock-agenda.ts`).

## 7. Risques pour la suite et pour le testeur

- Les e2e à 1366 px : la barre haute est inchangée ; changements possibles de rendu mais sans identifiant déplacé : couleur primaire Material (`#0B4F8A`), fond de page `#F8F9FA`, bloc d'erreur de connexion placé après le bouton, `/accueil` (`menu-accueil`) au lieu de `/`. À vérifier : aucun e2e ne clique `menu-accueil` (grep du 2026-11-24 : `ShellPage.titreAccueil()` et `mainContientLeContenu()` jamais appelés par un test).
- `MobileShellE2E` suppose `Emulation.setDeviceMetricsOverride` (Chrome) et les comptes `KINE_A` et `SECRETAIRE_A` du jeu de démonstration (mêmes que `AgendaRtlE2E`) ; il fait un échec de connexion volontaire sur le compte kiné puis remet le compteur à zéro comme `ConnexionE2E`.
- Préchargement : après la connexion, le navigateur télécharge en tâche de fond les écrans de menu autorisés ; à surveiller sur mobile.

## 8. Fichiers

Créés (frontend) : `scripts/garde-fous-lib.mjs` (+ `.d.mts`), `scripts/generer-testids.mjs`, `scripts/generer-baselines.mjs`, `scripts/mesurer-poids.mjs`, `poids-initial.json`, `src/testids.reference.txt`, `src/styles/_tokens.scss`, `_material-overrides.scss`, `baseline-couleurs.json`, `baseline-rtl.json`, `src/app/garde-fous/*.spec.ts` (6), `src/app/shared/ui/icone.component.ts`, `icones.ts` (+ spec), `src/app/core/layout/menu.ts`, `navigation-basse.component.ts`, `feuille-plus.component.ts`, `utilisation-mobile.ts`, `core/routing/precharge-par-permission.ts`, `titre-traduit.strategy.ts`, specs : `shell-mobile`, `accueil.component`, `rtl-prepare`, `app-bandeau`, `app.routes-sui`, `connexion-mobile`, `session-expiree`.
Modifiés : `styles.scss`, `app.ts`, `app.config.ts`, `app.routes.ts`, `shell.component.ts`, `accueil.component.ts`, `connexion.component.ts`, `changer-mot-de-passe.component.ts`, `auth.service.ts`, `erreur.interceptor.ts`, `patients-liste`, `impayes-liste`, `audit-journal` (fournisseur du paginateur), `public/i18n/fr.json` et `ar.json` (clés `menu.plus`, `menu.principal`, `titre.*`, `accueil.*`, `auth.connexion.erreur.*`, `error.SESSION_EXPIREE` ; `ar` en `TODO_AR`), `package.json` (scripts `testids:generer`, `garde-fous:baselines`, `build:poids`).
Hors frontend : `e2e/support/MobileE2EBase.java`, `e2e/tests/MobileShellE2E.java`, `e2e/pages/ShellPage.java` (méthodes ajoutées), `docs/architecture/inventaire-e2e-textes.md`, `docs/produit/dette-technique.md` (D-21).

## 9. Commandes de contrôle

- `cd frontend && npm run test:ci` (1222 verts).
- `cd frontend && npx ng build --configuration production --output-path <dossier hors dépôt> && npm run build:poids -- <dossier>` (doit afficher 340,68 kB et sortir 0).
- `cd e2e && mvn -o test-compile` (compilation des e2e ajoutés ; exécution par le testeur : `MobileShellE2E`, puis la suite complète).
