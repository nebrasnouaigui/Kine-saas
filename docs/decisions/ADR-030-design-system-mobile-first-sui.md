# ADR-030 : Design system sobre, navigation mobile, composants communs et garde-fous de non-régression (S-UI)

Statut : PROPOSÉ (en attente du CEO, voir `docs/architecture/plan-S-UI.md` section 12). Date : 2026-11-24. Complète ADR-010 (i18n et RTL) et ADR-011 (architecture front) ; ne les contredit pas. Ne touche ni ADR-004 (cookie `Secure` inchangé) ni aucune règle métier.

## Contexte

- Chantier S-UI (`stories.md`) : mobile d'abord (390 x 844), style médical sobre, un seul bouton principal par objet, statuts en langage clair, messages de déblocage « quoi / comment / qui », onboarding. Les fondations doivent précéder les écrans de S7a.
- État du front (Angular 21, Material 21, ngx-translate, Vitest + jsdom, gabarits inline dans les `.ts`) :
  - `styles.scss` : `mat.theme` M3 (palette `azure`, typographie `system-ui`, densité 0), aucune variable maison, une règle de cibles de 48 px sur les boutons.
  - Couleurs en dur : `app.ts` (bandeau `#b71c1c`), `styles.scss` (impression `#fff`, `#000`) ; ailleurs les composants utilisent les variables `--mat-sys-*`.
  - Navigation : `ShellComponent`, une `mat-toolbar` avec les 7 entrées `MENU` (permissions via `auth.a`), `data-testid` `menu-*`, `utilisateur-courant`, `deconnexion`, `langue-bascule` (masqué tant que `arabeActif` est faux).
  - Aucun `mat-icon`, aucune police d'icônes dans le code (vérifié par recherche) : la règle « pas d'icônes en police » est donc gratuite, il faut seulement l'interdire.
  - Budget : `angular.json` avertit à 500 kB (initial), erreur à 1 MB ; mesure actuelle 654 kB (D-21 : 646 kB). Toutes les routes sont déjà en `loadComponent` : le poids initial vient du shell, de Material, de ngx-translate et des imports communs.
  - 688 `data-testid` dans 48 fichiers ; 104 fichiers e2e (Page Objects), 45 lectures de texte de message repérées dans 31 fichiers e2e ; 1071 tests npm.
  - `accueilParDefautGuard` redirige tout utilisateur qui a `AGENDA_LIRE` (kiné et secrétaire) vers `/agenda` : l'écran `AccueilComponent` n'est jamais affiché aujourd'hui (voir décision 9).
- Contraintes : aucune règle métier nouvelle, `arabeActif` reste faux, propriétés CSS logiques seulement, aucune donnée réelle.

## Décisions

### 1. Jetons de design : un fichier, des variables CSS `--kine-*`

- Fichier unique `frontend/src/styles/_tokens.scss` (importé par `styles.scss`), seul endroit où une couleur littérale (`#...`) est autorisée. Il déclare des custom properties sur `:root`.
- Couleurs sémantiques : les 5 nuances de la légende de `workflows-metier.md` section 0 (Neutre, En cours, Succès, Attention, Erreur), chacune en 3 jetons : `--kine-<nuance>-fond`, `--kine-<nuance>-texte`, `--kine-<nuance>-bord`. Plus quelques jetons de structure : `--kine-surface`, `--kine-texte`, `--kine-texte-secondaire`, `--kine-bord`, `--kine-focus`, `--kine-imprime-fond`, `--kine-imprime-texte` (remplacent `#fff` / `#000` de l'impression).
- Valeurs de départ (à confirmer par le test de contraste, qui fait foi ; maquettes M1 à M3) : Neutre fond `#F1F3F5` / texte `#343A40` / bord `#6C757D` ; En cours `#E7F1FB` / `#0B4F8A` / `#2B6CB0` ; Succès `#E6F4EA` / `#14532D` / `#2E7D32` ; Attention `#FFF4DB` / `#6B4A00` / `#B26A00` ; Erreur `#FDE8E8` / `#8A1C1C` / `#C62828`. Teintes sobres, pas de rouge plein écran : l'Erreur reste réservée aux blocages réels (D-C7).
- Contraste : texte >= 4,5:1 sur son fond, bord et icône d'état >= 3:1 sur le fond de la page ET sur le fond de la nuance. Calculé par un test (formule WCAG de luminance relative) qui LIT le fichier de jetons (regex sur `--kine-*: #xxxxxx`) et parcourt une liste de paires déclarée dans le test ; ajouter une nuance sans paire déclarée fait échouer un second test (couverture des paires).
- Espacements : échelle de 4 px en `rem` : `--kine-espace-1` (0,25) à `--kine-espace-6` (2). Rayons : `--kine-rayon` (0,5 rem), `--kine-rayon-pastille` (1 rem). Hauteur tactile : `--kine-cible` (3 rem = 48 px). Pas d'ombres décoratives (une seule : `--kine-ombre-feuille` pour la feuille « Plus »).
- Typographie : `system-ui` conservé (aucune police web : rien à télécharger, aucun appel tiers, ADR-003 et ADR-010). Corps `--kine-texte-corps` 1 rem (16 px, requis aussi pour éviter le zoom automatique des champs sur téléphone), `--kine-texte-petit` 0,875 rem (jamais pour un champ saisissable ni une action), `--kine-titre-page` 1,5 rem, `--kine-titre-section` 1,25 rem, graisses 400/600/700. La police arabe auto-hébergée (Noto Sans Arabic, ADR-010) reste à ajouter à l'activation de l'arabe : hors S-UI, déjà portée par D-17.
- Les jetons sont la seule source : un test (cliquet, voir 8) interdit toute couleur littérale ailleurs.

### 2. Angular Material : conserver le thème M3 existant, surcouche minimale

Options : (a) garder `mat.theme` M3 et surcharger avec `mat.theme-overrides` + variables ; (b) construire une palette M3 personnalisée complète ; (c) abandonner Material pour un CSS maison.

Décision : (a). `mat.theme` est conservé tel quel (palette `azure`, sobre et médicale, aucun coût de conception), `mat.theme-overrides` relie quelques jetons système (`primary`, `error`, `surface`) aux valeurs de `_tokens.scss` quand elles diffèrent, et une courte feuille `_material-overrides.scss` impose : cibles 48 px sur tous les types de boutons (le sélecteur actuel ne couvre que `mat-button`, `mat-flat-button`, `mat-raised-button` : ajouter stroked et icon), corps de saisie 16 px dans `mat-form-field`, focus visible. Les nuances sémantiques n'appartiennent PAS à Material : elles sont nos jetons, consommés par nos composants. Pas de `mat-chip` pour le badge (sémantique interactive et poids inutiles) : un `<span>` stylé. Pas de nouveau module Material hors `MatBottomSheet` (décision 3). Pas de thème sombre, pas de thème par cabinet.

Conséquence : changer de palette plus tard = modifier `_tokens.scss` seulement.

### 3. Navigation mobile : barre basse + feuille « Plus », une seule navigation dans le DOM

- Un signal `mobile` dans `ShellComponent` (BreakpointObserver, requête `(max-width: 767.98px)`, valeur initiale FAUX = bureau). Le gabarit choisit par `@if` : barre haute (>= 768 px, markup actuel conservé : mêmes `menu-*`, `menu`, `menu-accueil`) OU barre basse (< 768 px). Jamais les deux dans le DOM (U1a.4). Valeur initiale « bureau » : les 1071 tests jsdom (sans `matchMedia`) continuent de voir le shell actuel.
- `MENU` reçoit un champ `zone: 'principale' | 'plus'` : Agenda, Patients, Caisse en principale ; Impayés, Utilisateurs, Journal d'accès, Paramètres en « plus ». La barre basse affiche les entrées principales PERMISES (même filtre `auth.a`) puis « Plus ». « Plus » est toujours présent (contient Déconnexion). Secrétaire : Agenda, Patients, Caisse, Plus (Impayés, Déconnexion) ; Utilisateurs, Journal et Paramètres absents, comme aujourd'hui. L'entrée « Aide » (réaffichage de la checklist) rejoint « Plus » en 4a.
- La feuille « Plus » est un `MatBottomSheet` (déjà dans la famille CDK Overlay que les dialogues existants utilisent : piège de focus, Échap, ARIA fournis ; le composant de feuille est chargé à la demande par `import()` au premier clic, donc hors du bundle initial). Les entrées de la feuille portent les mêmes `data-testid` `menu-*` et `deconnexion` ; elles n'existent dans le DOM que feuille ouverte.
- L'entrée active : `aria-current="page"` + graisse + repère (trait d'accent en haut de l'onglet) + le mot ; jamais la couleur seule. Cibles >= 48 px, `padding-block-end: env(safe-area-inset-bottom)`. Le contenu `main#contenu` reçoit un `padding-block-end` égal à la hauteur de la barre pour qu'elle ne masque rien.
- Sur mobile, une fine barre haute affiche le nom de l'application et `utilisateur-courant` (le testid reste visible sur les deux largeurs) ; `langue-bascule` garde sa condition `arabeActif`.
- Alternative écartée : deux navigations dans le DOM masquées par CSS (casse les e2e qui cliquent `menu-*`, doublon d'identifiants). Alternative écartée : `mat-sidenav` ou menu hamburger seul (deux touches de plus pour l'agenda).

### 4. Composants communs (`frontend/src/app/shared/ui/`)

Standalone, entrées par `input()`, textes uniquement par clés i18n, spec isolé chacun, un exemple chacun dans le catalogue `/ui`.

| Composant | Rôle et contrat |
|---|---|
| `IconeComponent` | SVG inline (`<svg viewBox="0 0 24 24" aria-hidden="true">`), registre typé `ICONES: Record<NomIcone, string>` (chemins `d`, une vingtaine d'icônes : coche, horloge, alerte, erreur, info, ouvrir, fermer, plus, agenda, patients, caisse, aide, flèche...). Entrée `reflechir` : applique `transform: scaleX(-1)` sous `:dir(rtl)` pour les icônes directionnelles. Interdit : police d'icônes, `mat-icon`, fichiers d'image par icône (un test échoue si `mat-icon`, `material-icons` ou `fonts.googleapis` apparaît dans `src`). |
| `StatutBadgeComponent` | Entrées : `libelleCle` (obligatoire), `nuance` (obligatoire, 1 parmi 5), `icone` (obligatoire, dérivée de la nuance par défaut), `code` (obligatoire). Rend toujours mot ET icône ; pose `data-code="<code>"` (stable pour les e2e, voir 7). |
| `ProchaineActionComponent` | Entrées : `principale: ActionUi | null`, `secondaires: ActionUi[]`. `ActionUi` = `{ id, libelleCle, ariaLabelCle?, testid, permission?, roleLibelleCle?, declencher(): void, desactivee?, raisonCle? }`. Une seule action en style principal (`mat-flat-button`), les autres en `mat-stroked-button` compact sous un conteneur « Autres actions » (élément `<details>` ou région repliable DANS le DOM : sur >= 768 px toujours ouvert, donc visibles et cliquables sans menu, QO-75 = non). Deux actions principales : `throw` en développement (`isDevMode()`), sans effet en production. Droit manquant (`auth.a(permission)` faux) : remplacé par le texte « À faire par le kiné : <action> » (`roleLibelleCle`), jamais de bouton grisé muet ; une action `desactivee` doit fournir `raisonCle` affichée à côté (D-C2). Les `data-testid` existants passent tels quels par `testid`. |
| `EtapesComponent` | Entrées : `etapes: { code, libelleCle, etat: 'fait'|'en_cours'|'attente'|'bloque'|'a_venir', detailCle? }[]`. `<ol>` ; étape courante `aria-current="step"` ; texte pour lecteur d'écran « Étape 2 sur 4 : Accord CNAM, en attente » (clé avec paramètres) ; horizontal >= 768 px, vertical compact < 768 px (conteneur en `grid` logique, aucun débordement) ; état = mot + icône + forme du repère, jamais la couleur seule ; longueur libre (une 5e étape « Déclaration » après S7a sans modifier le composant). |
| `MessageDeblocageComponent` | Voir décision 6. |
| `EtatVideComponent` | `titreCle`, `texteCle`, `action?: ActionUi` ; rend un titre, 1 à 2 phrases, et via `ProchaineAction` le bouton OU le texte « À faire par le kiné » ; variante `positif` (ex. « Aucun impayé », sans bouton). |
| `AideContextuelleComponent` | Bouton-icône (>= 48 px de zone tactile) à côté d'un terme, ouvre une feuille (<= 60 mots) avec le texte `glossaire.<terme>.aide` ; clavier, Échap, bouton Fermer, `aria-describedby`. Même mécanisme de feuille que « Plus » (`MatBottomSheet`). |
| `TitrePageComponent`, `CarteObjetComponent` | Mise en page : titre `h1` + sous-titre + zone d'actions ; carte avec en-tête (titre, `StatutBadge`), corps et pied (`ProchaineAction`). Rien de métier. |

Règle : un écran métier n'écrit plus ses propres pastilles de statut, ses propres blocs d'erreur ni sa propre rangée de boutons principale ; il appelle ces composants. Les composants existants (`pec-pastille`, `pec-statuts`, classes `.pastille`/`.signal` de `rdv-carte`) sont migrés par les tranches 2 et 3b, pas en 1b (1b ne modifie aucun écran métier).

### 5. Une seule vérité des statuts : module pur piloté par tables

`frontend/src/app/core/statuts/` : fonctions pures (aucune injection) `statutSeance(rdv, solde?)`, `statutAccord(pec)`, `statutCycle(pec)`, `statutEncaissement(solde)`, `statutFacture(f)`, qui renvoient `{ code, libelleCle, nuance, icone, prochaineAction }` à partir de TABLES de données (tableaux « Libellés proposés » de `workflows-metier.md` 2.1 à 2.7). Un test paramétré par table : une ligne de table = un cas (rouge démontré en retirant une ligne). Quand un libellé change, `workflows-metier.md` est mis à jour dans le même commit (règle écrite en tête de ce document). Le serveur reste l'autorité : un 409 ou 403 sur l'action proposée est géré par les messages de déblocage. Réponse au trou 23.

### 6. Message de déblocage « quoi / comment / qui » : catalogue de données + composant

- `frontend/src/app/core/erreurs/catalogue-deblocage.ts` : table `code[.raison] -> { roleQuiPeut: 'KINE'|'SECRETAIRE'|'TOUS'|'PERSONNE', lien?: (contexte) => RouterLink|ActionUi }`. Les 24 codes de l'index de `workflows-metier.md` section 3 plus `MOT_DE_PASSE_A_CHANGER`, `IDENTIFIANTS_INVALIDES`, `TROP_DE_TENTATIVES`, `ACCES_REFUSE` (front).
- Textes dans `fr.json` sous `deblocage.<CODE>[.<RAISON>].{quoi,comment,qui}` ; `ar.json` reçoit les mêmes clés en `TODO_AR` (le test de parité d'ADR-010 couvre). Les clés `error.*` existantes sont CONSERVÉES (repli, et tests existants) ; le catalogue les remplace écran par écran en 3a.
- `MessageDeblocageComponent` : entrées `code`, `raison?`, `contexte`. Rôle courant = rôle qui peut : le « comment » devient bouton ou lien (action). Autre rôle : « Demandez au <rôle> : ... » sans bouton. `PERSONNE` : variante « sans issue » qui dit la vérité (PEC_VERROUILLEE, trou 7) sans chemin inventé. `role="alert"`, focus programmatique à l'apparition, aucune disparition automatique. Posé à côté de la cause (dans la carte, D-C11) et visible sans défilement (`scrollIntoView({ block: 'nearest' })` après le focus). Attributs stables : `data-testid` du conteneur d'erreur existant conservé, plus `data-code="<CODE>"` ; le code technique n'est affiché que dans un `<details>` « Détails pour le support ».
- Aucun changement de contrat d'API par défaut. Si le front ne peut pas distinguer deux cas (U3a.5), une `raison` additive est ajoutée au corps d'erreur (compatible) ; décision prise en 3a après examen, pas ici.

### 7. Non-régression des `data-testid` et stratégie e2e

- Fichier de référence `frontend/src/testids.reference.txt` : une entrée par ligne, les identifiants statiques en clair, les dynamiques par préfixe `rdv-*`, `rdv-heure-*`... (un identifiant dynamique est reconnu par le texte avant la première interpolation dans `[attr.data-testid]`). Généré une fois par un script (`npm run testids:generer`, TypeScript Node, hors bundle) ; le script ne fait qu'AJOUTER.
- Test Vitest `testids.reference.spec.ts` (s'exécute dans `npm test`) : lit par `node:fs` tous les `src/app/**/*.ts` hors `*.spec.ts`, extrait les `data-testid` (statiques et dynamiques) et échoue si une entrée de la référence n'est plus produite. Rouge démontré : retirer un `data-testid` d'un gabarit à titre d'essai. Retirer une entrée de la référence est un acte visible en revue (le reviewer exige une justification dans le commit). Un second test vérifie que chaque nouveau `data-testid` du code est ajouté à la référence (le script est rejoué), pour que le filet grandisse.
- Le « rôle » d'un identifiant (élément visible, cliquable, même fonction) n'est pas vérifiable en jsdom : il est couvert par les 268 e2e à 1366 px, qui sont le second filet. Règle de revue : on ne déplace jamais un identifiant sur un autre élément.
- Stratégie e2e : les Page Objects ne lisent plus un TEXTE de message ou de statut ; ils lisent `data-code` (nouvelle méthode `BasePage.codeDe(testid)`). Le `data-code` n'affiche rien. Périmètre RÉEL, plus large que la story : l'inventaire de U1a.0(c) doit couvrir (i) les messages d'erreur (45 lectures dans 31 fichiers au 2026-11-24) ET (ii) les libellés de STATUT (`rdv-statut-*`, pastilles PEC, badges de solde) que la tranche 2 reformule (« Effectué » devient « Faite, à encaisser ») : sans cela, la tranche 2 casse des e2e qui lisent ces textes. Les migrations `texte -> data-code` sont faites PAR la tranche qui change le texte et listées dans son commit (adaptation justifiée, vérifiée par le reviewer), jamais en masse avant.
- Nouveaux e2e mobiles : classe de base `MobileE2EBase` (fenêtre 390 x 844, mêmes comptes de test), un test par tranche (voir le plan), assertion commune `aucunDefilementHorizontal()` (`document.documentElement.scrollWidth <= window.innerWidth`).

### 8. CSS logiques et RTL : cliquet automatisé

- Propriétés logiques uniquement. Test Vitest (`css-logique.spec.ts`) : parcourt `src/**/*.scss` et les `styles:` des `.ts`, détecte `margin-left|right`, `padding-left|right`, `border-left|right`, `text-align: left|right`, `float:`, `left:`/`right:` ; la liste de référence `frontend/src/styles/baseline-rtl.json` (fichier -> nombre d'occurrences existantes) ne peut que DIMINUER (un fichier touché par S-UI doit être à 0). Exceptions justifiées : liste explicite avec commentaire.
- Même cliquet pour les couleurs littérales : `baseline-couleurs.json`, `_tokens.scss` exclu ; tout fichier touché par S-UI à 0.
- Icônes directionnelles inversées par `:dir(rtl)` (`IconeComponent.reflechir`).
- Rendu : un spec de composant monte shell, connexion, accueil avec `dir="rtl"` posé à la main (texte français) et vérifie l'absence de débordement. jsdom ne calcule pas la mise en page : le contrôle de débordement réel est fait par l'e2e mobile (Chrome) avec `dir="rtl"` injecté par script. Jamais de bouton de langue ni de traduction : `arabeActif` reste faux.

### 9. Accueil et garde de route

`accueilParDefautGuard` envoie déjà kiné ET secrétaire vers `/agenda` : l'accueil de U1a.7 ne serait jamais vu. Décision proposée : garde inchangée (les e2e `mainContientAgenda` et la redirection après connexion ne bougent pas), l'accueil devient la route explicite `/accueil`, atteinte par le lien de marque (`menu-accueil`, dont la cible passe de `/` à `/accueil`). Alternative à arbitrer par le CEO : faire de l'accueil la page d'arrivée (adaptations e2e à chiffrer). Voir plan section 8, décision D2.

### 10. Budget de bundle (D-21)

- Mesure et consigne en 1a : `ng build --stats-json` puis lecture du `initial` total ; chiffre inscrit dans le plan et dans `dette-technique.md` D-21 (point de départ 654 kB). Test de garde : script `npm run build:poids` (Node) qui échoue si le bundle initial dépasse le chiffre consigné + 0 (1a : aucune hausse) puis 500 kB visé en tranche 2.
- Tactiques, par ordre de coût : (1) tout nouveau composant d'écran en `loadComponent` ; la feuille « Plus », la feuille d'aide et le catalogue `/ui` chargés par `import()` ; (2) icônes en SVG inline avec registre unique (pas de `mat-icon`, pas de police) ; (3) aucune police web ; (4) pas de nouveau module Material hors `MatBottomSheet` ; (5) en 2 : audit des imports du shell et de `app.config.ts` (ngx-translate http-loader, locales `fr-TN`/`ar-TN` : n'enregistrer `ar` que lorsque `arabeActif`, si cela se révèle sans effet de bord), `ng build --stats-json` + analyse pour trouver les plus gros modules de l'initial, `providers` Material déplacés vers les routes qui les utilisent ; (6) en dernier recours, relever le budget d'avertissement avec arbitrage écrit du CEO (QO-73). Le budget `anyComponentStyle` de 4 kB (avertissement) impose des styles courts : les styles communs vont dans les jetons et `_material-overrides.scss`, pas dans chaque composant.
- Le catalogue `/ui` : route lazy gardée par `catalogueGuard` : autorisée si `ConfigService.config().environnement` n'est pas la production (valeurs à vérifier dans `EnvironnementApi`) ; sinon redirection comme une route inconnue. On N'utilise PAS `donneesFictives()` pour cela (il vaut vrai par défaut quand `/config` échoue). Test : la garde refuse en production et accepte en DEV et DEMO.

### 11. Tests visuels sans navigateur dans Vitest

Aucun outil de capture n'est ajouté. Le filet est : tests unitaires (jetons, contraste, CSS logique, testids, statuts, composants), e2e Selenium à 390 x 844 pour les propriétés de mise en page mesurables (défilement horizontal, hauteurs de carte, taille des cibles `getRect() >= 48`), et la validation humaine sur téléphone (catalogue `/ui`, maquettes).

## Options écartées (résumé)

- Bibliothèque UI tierce (PrimeNG, Tailwind) : poids, double système, aucune valeur pour 2 rôles.
- Menu déroulant pour les actions secondaires de l'agenda : décision QO-75 (non), reprise après M1.
- Application hybride, PWA, hors ligne : hors périmètre (QO-20).
- Génération d'icônes par police ou `mat-icon` : interdit pour le budget (D-21) et la maîtrise du RTL.

## Conséquences

- Positives : un seul endroit pour les couleurs et les mots des statuts ; erreurs actionnables selon le rôle ; e2e plus stables (`data-code`) ; la barre basse n'impacte pas les 268 e2e à 1366 px.
- Coûts : 7 tranches ; la tranche 2 est la plus risquée (changement de libellés lus par des e2e) ; le test des `data-testid` ne prouve que la présence, pas le rôle.
- Dettes créées et assumées : trois fichiers de cliquet (`testids.reference.txt`, `baseline-rtl.json`, `baseline-couleurs.json`) à faire décroître ; clés `error.*` en doublon avec `deblocage.*` jusqu'à la fin de 3a puis nettoyage.
- Sécurité : aucune modification des cookies, de CSRF ni des permissions ; les droits lus côté front restent de confort, le serveur reste l'autorité (403 gérés par `MessageDeblocage`). Les fixtures et maquettes n'emploient que des données inventées.
- À reprendre quand l'arabe sera activé : validation visuelle RTL (D-17, D-41, D-65), police arabe auto-hébergée, traductions `TODO_AR`.
