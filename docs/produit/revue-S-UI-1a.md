# Revue S-UI-1a (front, jetons, navigation mobile, connexion, accueil)

Reviewer, 2026-11-24, branche `story/s-ui-1a`, diff non commité + fichiers non suivis. Lecture seule ; mutations sur copie hors dépôt (supprimée). e2e NON rejoués (rôle du testeur).

## Verdict : FEU VERT AVEC RESERVES (aucun bloquant, 1 majeur à traiter avant la démo téléphone)

## 1. Honnêteté du rapport du dev
- `npm run test:ci` relancé : **91 fichiers, 1219 tests verts** (conforme au rapport).
- « Aucun test existant modifié » : VRAI. `git status` ne montre aucun `.spec` modifié (seulement des `??`). Le départ réel était 1066 et non 1071 : le dev l'a signalé lui-même (1066 + 153 = 1219).
- Rouge démontré : le rapport reconnaît que le rouge est surtout un rouge de compilation (symboles absents), pas d'assertion. Honnête. Je l'ai complété par mes mutants (section 6).
- U1a.9 e2e : déclarés « compile, non exécuté » : honnête, à confirmer par le testeur.

## 2. MatPaginatorIntl déplacé (patients, impayés, journal)
Les trois composants fournissent `{ provide: MatPaginatorIntl, useClass: PaginatorIntlI18n }` dans leurs `providers` ; plus aucune référence dans `app.config.ts`. Le paginateur est dans leur gabarit, il résout donc l'instance du composant : libellés traduits préservés. Aucun autre écran paginé (grep). Réserve : voir mineur m1 (garde-fou par regex de texte, pas par comportement).

## 3. Garde de routes
- `PrechargementParPermission` : exige session ouverte, mot de passe non temporaire, pas de route à paramètre, et `auth.a(permission)` ; saveData respecté. Aucune route refusée préchargée (testé et muté).
- `accueilParDefautGuard` non modifié (absent du diff). `/accueil` est sous le parent `authGuard`, sans permission (comme la route vide) : correct. `title` = clés de traduction, aucune donnée patient.

## 4. Sécurité
- Aucun changement backend, cookie, CSRF (`csrf.interceptor` inchangé, `withNoXsrfProtection` conservé). Seul ajout intercepteur : `signalerSessionExpiree()` sur 401 hors `/auth/login` et `/auth/me` (testé).
- Drapeau `sessionExpiree` en mémoire uniquement ; `?motif=session` ne fait qu'afficher un message générique ; aucun `console.*` dans le code applicatif ; jeux de test en `@example.test`. Pas de fuite relevée.
- 401 login toujours identique (ADR-004) : pas de distinction verrouillé / identifiants.

## 5. Accessibilité / RTL
`role="alert"` sur l'erreur de connexion, `role="status"` pour le bandeau et la session expirée ; cibles `--kine-cible` = 3rem (48 px) pour boutons, onglets, feuille ; propriétés logiques (`inset-inline`, `margin-inline-*`, `border-block-*`) ; une seule `nav` dans le DOM (`@if (mobile())` bascule `header` / `mat-toolbar`), `aria-current` + graisse + trait en plus de la couleur.

## 6. Mutation (8 mutants sur copie, tous tués)
| Mutant | Résultat |
|---|---|
| Retrait de `data-testid="connexion-submit"` | rouge (T1 testids) |
| Préchargement sans contrôle de permission | rouge (2 tests) |
| `MatPaginatorIntl` remis dans `app.config.ts` | rouge (test poids) |
| `--kine-erreur-texte` trop clair | rouge (2 paires de contraste) |
| `margin-left` dans le shell | rouge (cliquet RTL + fichier touché) |
| `role="alert"` retiré de l'erreur de connexion | rouge |
| Couleur `#b71c1c` en dur | rouge (cliquet couleurs) |
| Menu affiché avec mot de passe temporaire | rouge (2 tests) |

## 7. Poids du bundle
`ng build` vers dossier temporaire puis `npm run build:poids` : **340,68 kB brut** = `poids-initial.json` (340 678 octets) ; départ 654,24 kB (la cause : `MatPaginatorIntl` au démarrage). U1a.8 tenu, cohérent avec D-21. Note : la cible 500 ko de U2.10 est déjà battue.

## Bloquants
Aucun.

## Majeurs
- **M1. Mobile + mot de passe temporaire : aucune déconnexion possible.** `shell.component.ts` : en mobile, `Déconnexion` n'existe que dans la feuille « Plus », et la barre basse est masquée quand `menu()` est vide (mot de passe à changer). Le `header` mobile ne montre que le nom ; la barre haute desktop garde, elle, `deconnexion` en permanence (régression de parité). Sur téléphone partagé, l'utilisateur ne peut pas quitter la session avant d'avoir changé son mot de passe. Correction : afficher un bouton `deconnexion` (cible 48 px) dans le `header` mobile quand `menu()` est vide, avec un test (et un cas e2e).

## Mineurs
- m1. Les garde-fous paginateur testent du texte source (regex) et non un rendu : aucun test ne vérifie un libellé traduit (« Éléments par page ») dans un des trois écrans. Ajouter un test de rendu sur un écran.
- m2. `patients-liste.component.ts` : import `PaginatorIntlI18n` placé au milieu du fichier, juste avant `@Component` ; à remonter avec les autres imports.
- m3. `menu.ts` : l'icône `patients` est réutilisée pour Utilisateurs ; prévoir une icône distincte.
- m4. U1a.6 « compte verrouillé » n'a pas de cas propre : assumé (ADR-004, 401 identique), à dire clairement dans la recette.
- m5. U1a.9 : e2e mobile non exécutés par le dev (compilation seule) ; verdict final conditionné au retour du testeur.

## Dette à ajouter (`dette-technique.md`)
1. Test de rendu du paginateur traduit (m1), P3.
2. Déconnexion accessible en mobile hors menu complet (M1) si non corrigée avant la démo, P2.
3. Icône dédiée Utilisateurs (m3), P3.


## Revue du delta (BUG-1, M1, import, e2e M1)

**Verdict final : FEU VERT AVEC RESERVES MINEURES.** Aucun bloquant, M1 et m2 soldés.

Vérifié :
- `npm run test:ci` : 92 fichiers, **1222 tests verts** (compte exact de la recette). `ng build` vers dossier hors dépôt puis `build:poids` : **340 684 octets** = `poids-initial.json`.
- **BUG-1, mutation sur copie** (injection de `TranslateService` remise dans le constructeur de `TitreTraduitStrategy`) : `amorcage.spec.ts` ROUGE (`NG0200: Circular dependency detected for Router`, levé dès `TestBed.inject(Router)`). Avec la correction : vert. Le test utilise `...appConfig.providers` tels quels (routeur, TitleStrategy, traducteur, chargeur HTTP, intercepteurs, initialiseur) et ne remplace que le réseau : il couvre bien les providers réels. Il attend en plus `connexion-form`.
- **Résolution paresseuse** : `injector.get(TranslateService)` est appelé à chaque `updateTitle`, après construction du routeur ; `translate.get(...)` attend le chargement, donc pas de clé brute au premier écran. Le format `page · nom` est conservé.
- **M1** : le bouton `deconnexion` du `header` n'existe que si `menu().length === 0` ; la barre basse (donc la feuille) n'existe que si `menu().length > 0` : exclusion mutuelle, jamais de doublon (tests `querySelectorAll(...).length === 1` et absence quand la barre basse existe). Il appelle la même `deconnecter()` : `POST /auth/logout` via `AuthService.logout()` inchangé, `csrf.interceptor` et cookies non touchés par le delta ; test vérifie l'appel HTTP et la navigation vers `/connexion`.
- **Import** `patients-liste.component.ts` remonté. Reste une ligne vide supprimée avant `@Component` (cosmétique).
- **e2e M1** : non affaibli. Secrétaire créée par `Fixtures.creerSecretaire` (même compte temporaire qu'avant, seule la saisie UI de la création est contournée, cette création est couverte ailleurs), puis connexion réelle, `/changer-mot-de-passe`, absence de barre basse, `isDisplayed()` sur `deconnexion`, clic, retour `/connexion` (attente explicite dans `ShellPage.deconnecter`). Les assertions de comportement sont toutes conservées. Non rejoué par moi (consigne) ; le dev rapporte 3 verts sur 3 et 42 verts sur 44 (2 ignorés RTL arabe).

Réserves (non bloquantes) :
1. Le test de la stratégie de titre (`app.routes-sui.spec.ts`) attend `titre.agenda · app.nom` : avec `providersTest` les clés ne sont pas traduites, donc il ne prouve pas la traduction réelle ; `amorcage.spec.ts` n'asserte pas non plus `document.title`.
2. Changement de langue : `updateTitle` ne s'exécute qu'à la navigation, le titre d'onglet ne suit donc pas un basculement fr/ar sans navigation. Sans effet aujourd'hui (arabe masqué), à traiter à l'ouverture de l'arabe.
3. Les 2 e2e RTL arabe restent ignorés ; la suite complète de 296 n'a pas été rejouée d'un trait sur pile neuve (dit par la recette).

## Dette à ajouter (delta)
1. Test du titre d'onglet avec vraies traductions fr (et ar) rendu par l'amorçage réel, P3.
2. Titre d'onglet réactif au changement de langue (`onLangChange` ou signal), à faire avant l'ouverture de l'arabe, P2.
3. Rejouer la suite e2e complète d'un trait sur pile neuve avant commit de la story, P2.
(La dette 2 de la première revue, M1, est soldée ; m2 soldé ; restent m1 et m3.)
