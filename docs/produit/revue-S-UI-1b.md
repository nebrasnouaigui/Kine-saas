# Revue S-UI-1b (reviewer, 2026-11-25)

Branche story/s-ui-1b, diff non commité, contre stories U1b.1 à U1b.9, ADR-030, plan-S-UI, recette-S-UI-1b.md, revue-S-UI-1a.md. Lecture seule sur le dépôt ; mutations sur une copie hors dépôt ; e2e non lancés ; ports 4200/4301 non touchés.

## Verdict : FEU VERT AVEC RESERVES (aucun bloquant, 1 majeur de processus à consigner, mineurs)

## 1. Honnêteté du rapport du dev : conforme
- `npm run test:ci` rejoué : 106 fichiers, 1337 tests verts (compte exact annoncé).
- « Aucun test existant modifié » : confirmé par git diff. `amorcage.spec.ts` (+38 lignes, cas ajouté) et `connexion.component.spec.ts` (+1 import `chargerTraductionsFr`, +1 bloc describe) ne reçoivent que des ajouts ; aucun autre spec existant touché.
- Rouge : le rapport distingue rouge réel (connexion 7/17, route /ui 4/5), rouge de compilation (modules absents) et rouge par mutation seulement (glossaire et pluriels, écrits après les clés : dit explicitement). Pas d'enjolivement relevé. Limite connue depuis 1a : un rouge de compilation n'est pas un rouge de comportement ; les mutants ci-dessous montrent que les assertions mordent presque partout.
- Écart de périmètre : `e2e/pages/ConnexionPage.java` est modifié dans l'arbre (5 méthodes ajoutées pour le bouton œil, horodaté 13:31, après le rapport qui dit « e2e intact » et absent du git status initial). Probablement le testeur ou le CEO ; à inclure sciemment dans le commit ou à écarter.

## 2. Catalogue /ui et garde : fiable
- `catalogueGuard` : décision par `config().environnement` dans DEV ou DEMO, `donneesFictives` jamais lu ; config absente, PROD, STAGING : redirection vers `/`. Testé (6 cas) + navigation réelle avec les routes de l'application (DEV/DEMO affichent, PROD retourne à la racine, catalogue absent du DOM).
- Rien n'est préchargé : `data.preload === false` honoré par `PrechargementParPermission` (test réel de la stratégie).
- Aucune donnée réelle : exemples fictifs, aucun appel API, aucun `console.*` ni stockage dans le code livré.
- Build de production (ng build --configuration production vers le scratchpad hors dépôt) : chunk `ui-routes` (40,96 kB) PRÉSENT mais référencé seulement par l'import dynamique de `main-*.js` ; absent de `index.html` (aucun modulepreload). La garde est dans ce même chunk : en production il est téléchargé si on tape /ui, puis redirection ; sans conséquence (aucun contenu métier, textes i18n non sensibles).
- Réserve : m1 (repli /config en échec = DEV).

## 3. Bundle : mesure confirmée
Build de production hors dépôt puis `node scripts/mesurer-poids.mjs` : 340 974 octets (94,23 kB transfert) = valeur inscrite dans `poids-initial.json` (diff : 340 684 vers 340 974, +290 octets). Attention : `poids-initial.json` est bien modifié dans l'arbre alors que la recette dit « non touché » (relevé, sans doute par le CEO après la recette) ; la décision D4 est donc déjà appliquée, à acter par écrit (voir M1).

## 4. Composants : accessibilité, CSS logiques, i18n
- Conforme : `<ol>` + `aria-current="step"` + texte lecteur (mutant : rouge) ; badge mot + icône ; erreurs de développement (deux principales, désactivée sans raison, badge sans libellé) ; `role="alert"` réservé à MessageDeblocage (le retour du catalogue est `role="status"`) ; focus de la feuille d'aide géré par MatBottomSheet (piège, Échap) + bouton Fermer 48 px ; cibles 48 px par la surcouche Material globale ; CSS 100 % logique ; couleurs par jetons ; aucun texte en dur dans les gabarits (hors extraits de code du catalogue, admis) ; pluriels via `cleComptage`, liste d'exceptions « (s) » décroissante (14 clés, D-109).
- Arabe : 906 valeurs TODO_AR (arabe masqué), cohérent avec 1a.

## 5. Bouton mot de passe : conforme
`type="button"`, `aria-pressed` + `aria-label` basculant, icône aria-hidden, état local (signal, repart masqué, rien de persisté ni journalisé, aucun console), `autocomplete="current-password"` conservé, `autocapitalize/autocorrect/spellcheck` sur les deux champs, bouton dans le suffixe avec `margin-inline-end` (pas de largeur fixe). Mutants type=button retiré et aria-pressed retiré : rouges. Limite : la cible 48 px n'est testée que par la classe (mesurée en Chrome par le dev, D-112).

## 6. Incident git worktree remove : sans perte
- `git diff --stat -- frontend/package-lock.json frontend/package.json` : vide (lockfile inchangé).
- `git ls-files --deleted` : aucun fichier suivi supprimé. 13 fichiers suivis modifiés, tous attendus (dont ConnexionPage.java, voir 1).
- node_modules : 333 paquets ; suite complète et build de production verts.

## 7. Mutation sur copie (hors dépôt, 11 mutants)
| # | Mutant | Résultat |
|---|---|---|
| M1 | garde inversée | tué (6 rouges) |
| M2 | PROD ajouté aux environnements permis | tué (garde + navigation réelle) |
| M3 | role="alert" retiré du déblocage | tué |
| M4 | couleur littérale #333333 dans un composant | tué (cliquet couleurs) |
| M5 | margin-left dans titre-page | tué (garde-fou CSS logique) |
| M6 | icône du bloc de déblocage retirée | SURVIVANT (12 verts) |
| M7 | aria-pressed retiré (connexion) | tué (2) |
| M8 | data-testid d'une section retiré | tué (référence des testids + catalogue) |
| M9 | aria-current retiré (étapes) | tué |
| M10 | data.preload === false ignoré | tué |
| M11 | type="button" retiré du bouton œil | tué |

## Bloquants
Aucun.

## Majeurs
- M1. Décision de bundle à consigner. `poids-initial.json` est relevé de 290 octets (D-108) alors que la recette dit « non touché ». Acceptable (+0,09 %, justifié : entrée de route, indicateur de non-préchargement, chunk partagé ConfigService), mais c'est un arbitrage CEO écrit (ADR-030 décision 10, D4) : le noter dans le message de commit et passer D-108 en « soldée, relevée de 290 octets » dans `dette-technique.md`.

## Mineurs
- m1. Repli /config en échec = DEV (`core/config/config.service.ts`, catchError) : sur une panne de /config en production, la garde ouvre /ui (catalogue sans donnée, utilisateur authentifié). Faible gravité mais la garde « production refusée » dépend d'un repli permissif (D-111). Correction : le repli annonce `environnement: 'INCONNU'` (le bandeau garde `donneesFictives: true`), ou la garde exige un /config réellement reçu. Test : /config en erreur, la garde refuse.
- m2. Mutant M6 survivant : aucun test ne vérifie l'icône de `MessageDeblocage` (`message-deblocage.component.ts`, ligne de `app-icone`), ni la différence cadenas / erreur selon la variante. Ajouter ce test pour la règle « jamais la couleur seule » sur l'état d'erreur.
- m3. `MessageDeblocage` avec code inconnu hors mode dev affiche les clés brutes `deblocage.<CODE>.quoi` : prévoir un texte générique de repli (avec le catalogue 3a, D-110).
- m4. `aide-contextuelle.component.ts` : `.indice` est en position absolute sans ancêtre positionné ; ajouter `position: relative` à `:host`.
- m5. `carte-objet.component.ts` : `.corps:not(:has(*))` masque un corps réduit à un nœud texte ; utiliser `:empty` ou documenter.
- m6. Trois `role="alert"` statiques dans le catalogue sont annoncés à l'ouverture de /ui par un lecteur d'écran (bruit, sans effet en production).

## Suggestions non bloquantes
1. Écrire le e2e `CatalogueUiE2E` (plan E1) en tranche 2 pour figer la garde sur la pile réelle.
2. Mesurer la cible 48 px par getBoundingClientRect dans le e2e connexion mobile (D-112).
3. Inclure `e2e/pages/ConnexionPage.java` dans le même commit que le bouton œil, avec son cas e2e.

## Dette à ajouter (dette-technique.md, section 15)
| # | Élément | Priorité |
|---|---|---|
| D-114 | Garde du catalogue indépendante du repli /config (m1, relève D-111) avant S-UI-2 | P2 |
| D-115 | Test d'icône des variantes de MessageDeblocage (mutant M6) | P3 |
| D-116 | Texte générique de repli de MessageDeblocage pour un code inconnu en production (m3) | P2, avec 3a |
| D-117 | Petits correctifs de composants (m4 à m6) | P3 |
| D-108 | À mettre à jour : relevé de 290 octets décidé (M1) | - |
