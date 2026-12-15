# Recette S-UI-1b : composants communs, glossaire, catalogue `/ui` (dev-frontend, 2026-11-25)

Branche `story/s-ui-1b` (depuis 1a `3b70477`), rien de commité. Aucun écran métier modifié (hors l'ajout du bouton « afficher le mot de passe » sur la connexion, demandé). Back, cookie `Secure`, `e2e/` intacts. Suite e2e NON lancée.

## 0. Résultat en bref

- `npm run test:ci` : **106 fichiers, 1337 tests verts** (départ 1222 sur 92 fichiers : +115 tests, +14 fichiers). Aucun test existant modifié ni supprimé (seuls `amorcage.spec.ts` et `connexion.component.spec.ts` reçoivent des cas AJOUTÉS).
- Chrome réel (headless, `ng serve --configuration mock` sur le port 4300, arrêté ensuite) : `/connexion` et `/ui` s'affichent, console sans erreur ni avertissement, aucun débordement horizontal à 390 et 1366 px.
- Bundle initial : **340 974 octets contre 340 684 : +290 octets (+0,09 %)**. Hausse NON évitée, voir section 3 : le CEO l'a acceptée et a relevé `poids-initial.json` à 340 974 (+290 octets, décision consignée, D-108 soldée) ; `build:poids` vert.

## 1. Par critère

| Critère | Livré | Preuve |
|---|---|---|
| U1b.1 composants | `StatutBadge`, `ProchaineAction`, `Etapes`, `MessageDeblocage`, `EtatVide`, `AideContextuelle` (+ `FeuilleAide` chargée à la demande), `TitrePage`, `CarteObjet` dans `src/app/shared/ui/`, un spec chacun, textes via i18n | 9 specs sous `shared/ui` (72 tests) |
| U1b.2 un seul bouton principal | 1 plein, autres en contour ; ≥ 768 px groupe « Autres actions » toujours déplié dans le DOM ; mobile `<details>` replié, testids présents ; 2 principales = erreur dev (`verifierActions`, inactive hors dev) ; droit manquant = « À faire par le kiné : ... », aucun bouton ; désactivée sans raison = erreur dev | `prochaine-action.component.spec.ts` (14) |
| U1b.3 statut | libellé, nuance (5), icône, `code` (`data-code`) ; vide ou inconnu = le rendu échoue ; mot ET icône testés pour chaque nuance | `statut-badge.component.spec.ts`, `nuances.spec.ts` |
| U1b.4 étapes | `<ol>`, `aria-current="step"` sur la première étape en cours/attente/bloquée, texte lecteur « Étape 2 sur 4 : ..., en attente », mot + icône + forme du repère, horizontal ≥ 768 / vertical mobile, 5e étape par les données | `etapes.component.spec.ts` (13) ; vu dans Chrome (4, 5, 4 étapes, horizontal à 1366 px) |
| U1b.5 déblocage | rôle qui peut = lien ou bouton ; autre rôle = « Demandez au kiné : ... » sans bouton ; `PERSONNE` = variante sans issue ; `role="alert"`, focus à l'apparition (`focus=false` possible), jamais de disparition (horloge simulée 1 h), code seulement dans « Détails pour le support » replié, `data-code`, `data-testid` personnalisable | `message-deblocage.component.spec.ts` (12) ; `core/erreurs/catalogue-deblocage.ts` (squelette : `SEANCE_FACTUREE`, `PEC_VERROUILLEE`) |
| U1b.6 glossaire | section `glossaire` (14 notions, libellé, définition, aide ; PEC avec « prise en charge CNAM ») ; trois « hors accord / sans accord / au-delà de l'accord » en une phrase chacun ; aides ≤ 60 mots ; « créance » interdit hors glossaire | `garde-fous/glossaire.spec.ts` (9) |
| U1b.7 pluriels | `ui.comptage.*.une|plusieurs` + `cleComptage`/`formeComptage` ; aucune NOUVELLE clé « (s) » | `garde-fous/pluriels.spec.ts` (5) |
| U1b.8 catalogue | `/ui` : nuances, prochaine action (avec/sans droit, désactivée), étapes (4, 5, bloquée), déblocage (kiné, secrétaire, sans issue), états vides, aide, titre/carte, glossaire, un exemple de code par section ; route absente en production par `catalogueGuard` (environnement `DEV`/`DEMO`, pas `donneesFictives` ; config non chargée ou inconnue = refus) | `catalogue.component.spec.ts` (12), `catalogue.guard.spec.ts` (6), `app.routes-catalogue.spec.ts` (5, navigation réelle DEV/DEMO affichent, PROD refuse) |
| U1b.9 non-régression | 1222 tests existants verts ; garde-fous testids/contraste/CSS logique/couleurs/icônes verts avec les nouveaux fichiers | `test:ci` complet |

Mot de passe afficher/masquer (a92227e, réappliqué à la main sur la connexion 1a) : bouton `connexion-mot-de-passe-afficher` (suffixe du champ, `aria-pressed`, libellés `auth.motDePasse.afficher|masquer`, `autocapitalize/autocorrect/spellcheck`). Écart assumé avec a92227e : icône via `IconeComponent` (deux icônes `oeil`, `oeilBarre` ajoutées au registre) et non un SVG Material en ligne. Les 5 tests d'origine sont repris, +2. Chrome : bouton 48 x 48, type `password` puis `text` au clic, libellé « Masquer le mot de passe », connexion toujours en une colonne.

## 2. Rouge démontré

- Connexion : 7 tests rouges (sur 17) avant le code, puis 17 verts.
- `statut-badge`, `prochaine-action`, `etapes`, `message-deblocage`, `etat-vide`, `aide-contextuelle`, `titre-page`, `carte-objet`, `catalogue`, `catalogue.guard`, `pluriel.ts` : rouge de compilation (module absent) avant le code ; le rouge d'assertion vient des mutants ci-dessous (même limite que la 1a).
- Route `/ui` : 4 tests rouges sur 5 avant la route.
- Mutants sur le code final (chacun rejoué, puis restauré) : « créance » dans `fr.json` -> 1 rouge ; « (s) » dans une clé de comptage -> 2 rouges ; icône retirée du badge -> 6 rouges ; seuil des deux principales relevé -> 3 rouges ; garde qui laisse tout passer -> 4 rouges ; « Demandez au kiné » remplacé par le bouton pour tous -> 2 rouges ; testid `connexion-mot-de-passe-afficher` renommé -> 2 rouges (référence des testids et connexion).
- Les specs de glossaire et de pluriels ont été écrites après les clés (données de départ) : rouge obtenu par mutation seulement.

## 3. Bundle initial (D-21)

| | Octets |
|---|---|
| Avant (HEAD 3b70477, rebuilt) | 340 684 |
| Après | **340 974** (+290, transfert estimé 94,23 kB contre 93,72) |

Leçon mesurée : un point d'entrée paresseux qui n'importe pas ngx-translate (garde ou routes seules) fait éclater le chunk commun et coûtait +714 à +809 octets ; les routes, la garde et le catalogue sont donc dans UN chunk paresseux (`features/ui/ui.routes.ts`, `loadChildren`), ramené à +290. Reste : entrée de route `ui` (+~110), indicateur `data.preload` et test dans `PrechargementParPermission` (+22), `ConfigService` extrait en petit chunk partagé car la garde paresseuse l'importe (+~100). Tous les composants 1b, la feuille d'aide (`import()` à la demande) et le catalogue sont hors initial (chunk `catalogue-component` 40,75 kB). Hausse jugée inévitable sans modifier du code d'amorçage hors périmètre : **arbitrée : le CEO a relevé `poids-initial.json` à 340 974**.

## 4. Vérification Chrome réel (BUG-1)

`ng serve --configuration mock --port 4300` (http, mock sans backend, données fictives), Chrome headless piloté en CDP, session mock kiné, navigation interne vers `/ui`. Console : 0 erreur, 0 avertissement. `/connexion` : formulaire et bouton œil rendus. `/ui` : titre d'onglet « Catalogue des composants · Kiné », 1 h1, 8 sections, 6 badges avec mot + icône, 0 bouton < 48 px, 3 blocs de déblocage (peut / autre / sans issue, 1 lien, 0 bouton pour les deux autres), feuille d'aide : dialogue nommé « PEC », 36 mots, fermée par Échap, retour d'action visible. Captures consultées (connexion, catalogue, étapes, déblocage). Serveur du port 4300 arrêté ; ports 4200/4201 et serveur du CEO non touchés.

## 5. Écarts, limites, dette (`dette-technique.md` section 15, D-108 à D-113)

- `amorcage.spec.ts` : aucun nouveau provider n'était à ajouter ; ajout d'un second cas qui ouvre `/ui` avec les providers RÉELS d'`app.config.ts` (session, DEMO, 0 erreur console).
- Hors périmètre ou non fait : aucun écran métier migré vers les composants (tranches 2, 3a, 3b) ; catalogue de déblocage limité à 2 codes (3a) ; module de statuts `core/statuts` non créé (seul `nuances.ts`, tranche 2) ; e2e `CatalogueUiE2E` non écrit (plan E1, facultatif) ; arabe masqué, clés `TODO_AR` seulement ; la table de vocabulaire du glossaire attend la relecture de la sœur (QO-69) ; « séance(s) » existants (14 clés) conservés en liste d'exceptions décroissante (3b).
- Exemples de code du catalogue : extraits TypeScript non traduits (documentation, pas du texte d'interface).
- Ajout touchant du code hors composants : `PrechargementParPermission` (ne précharge pas une route `data.preload === false`).
- Incident d'outillage : un `git worktree remove` a supprimé une partie de `node_modules` via une jonction ; réparé par `npm install` (lockfile restauré inchangé). Si le serveur du CEO sur 4200 a rechargé pendant ce laps, un redémarrage peut être nécessaire.

## 6. Corrections après revue (m1, m2)

- **m1** : en cas d'échec de `/config`, `ConfigService` se replie sur `environnement: 'N/A'` (plus `'DEV'`) ; aucun autre code ni test ne dépendait de `'DEV'` (bandeau fictif = `donneesFictives`, inchangé). La garde exige DEV ou DEMO réellement reçu. Rouge avant correction (3 tests : service, garde, navigation réelle `/ui` avec `/config` en 500), vert après. `'N/A'` (3 caractères comme `'DEV'`) laisse le bundle à 340 974 octets : `build:poids` vert, `poids-initial.json` non touché.
- **m2** : test de présence de l'icône de `MessageDeblocage` (3 cas, `aria-hidden`). Mutant « ligne `app-icone` supprimée » : 1 rouge ; restauré : 13 verts.
- `npm run test:ci` : 106 fichiers, 1341 tests verts. Chrome headless (port 4300, arrêté) : `/ui` s'affiche en DEMO (8 sections, 1 h1, aucun débordement).
- Dette : D-108 et D-111 soldées, D-114 à D-117 ajoutées.
