# Recette S7a lot 2, front (dev-frontend, 2026-11-30)

Branche `story/s7a-lot2`. RIEN n'est commité. Touché hors `frontend/` : `docs/` seulement (cette recette, `dette-technique.md` en ajout de D-187 à D-195, `plan-S7a.md` section 20). `backend/`, `e2e/`, `docs/architecture/openapi.yaml`, `poids-initial.json` : non touchés. Contrat suivi : openapi 0.13.0 (six routes du lot 2, `RefDeclaration.dateDepot`, `ProblemeDeclarationIncomplete`, `autreBureau` supprimé).

## 0. Résultat en bref
- `npm run test:ci` : **146 fichiers, 2243 tests verts** (départ lot 1 : 143 fichiers, 2115 tests ; +3 fichiers, +128 tests). Aucun test supprimé.
- `build:poids` (sans `--consigner`) : **340 849 octets**, limite consignée 340 974 : vert, marge de 125 octets, rien consigné, aucune limite relevée (D-190).
- Chrome headless réel (`ng serve --configuration mock`, port 4302, arrêté ensuite ; 4200 et 4301 non touchés), `?mock=reel`, 1366 et 390 px : parcours complet, console sans erreur, aucun débordement horizontal.
- 16 mutants sur copie hors dépôt : 16 tués (deux premiers tirs mal ciblés, M3 et M14, ont d'abord « survécu » ou ne se sont pas exécutés ; reciblés, ils sont tués).

## 1. Livré
| Écran ou module | Contenu | Testids clés |
|---|---|---|
| Détail de la déclaration | stepper à 4 étapes, UN seul bouton principal (Ajouter si vide, Confirmer si rempli, Déposer, Terminer, rien si terminée), message avec le code DEC en LTR, section « Documents à imprimer », bouton « Générer fichier » désactivé avec sa raison | `etape-<CODE>`, `declaration-confirmer/deposer/terminer`, `declaration-message-code`, `declaration-documents`, `declaration-imprimer`, `declaration-factures-imprimables`, `declaration-memoires-imprimables`, `declaration-fichier`, `declaration-fichier-raison` |
| Dialogue des gestes irréversibles (`geste-declaration-dialog`) | Confirmer, Déposer (jour du dépôt, défaut jour du cabinet, « définitif » dit), Terminer ; libellés d'action (« Confirmer la déclaration », « Déposer définitivement », « Terminer la déclaration »), jamais « OK » ; liste des factures de `DECLARATION_INCOMPLETE` ; 400 `dateDepot` avec les bornes du serveur ; « Recharger » et suite « ajouter » | `geste-titre`, `geste-explication`, `geste-irreversible`, `geste-date`, `geste-date-erreur`, `geste-erreur`, `geste-incomplete-<id>`, `geste-confirmer`, `geste-annuler` |
| Déclaration récapitulative | un document, une page, totaux du serveur | `decl-doc`, `decl-doc-ligne-<id>`, `decl-doc-ttc/ht/tva/nb`, `decl-doc-imprimer` |
| Factures imprimables | une facture par page, même document que la facture seule | `lot-factures`, `lot-facture-<id>`, `lot-factures-total`, `lot-factures-imprimer` |
| Mémoires imprimables | une mémoire par PEC, une par page | `lot-memoires`, `lot-memoire-<index>`, `lot-memoires-imprimer` |
| `core/statuts/etapes-declaration.ts` | table de décision (statut, nb de factures) ; `actionDeclaration(statut, nb)` reste la source unique | |
| Étape « Déclaration » de la PEC | « Déposée le jj/mm/aaaa » grâce à `RefDeclaration.dateDepot` (repli sans date) | |
| Catalogue de déblocage | `DECLARATION_VIDE`, `DECLARATION_INCOMPLETE` (déjà au lot 1) + variantes `DECLARATION_INCOMPLETE.DEPOT` (sans issue) et `TRANSITION_INTERDITE.DECLARATION` (texte propre à la déclaration) | |
| Mock | `confirmation` (code DEC par année, sans trou), `depot` (PEC « Déposée », fenêtre de date), `cloture` (aucun effet sur les PEC), `factures-imprimables`, `memoires-seances`, `fichier` (404) ; mêmes codes que le serveur : `DECLARATION_VIDE`, `DECLARATION_INCOMPLETE` (liste), `TRANSITION_INTERDITE`, `DECLARATION_FIGEE`, `dateDepot` OUT_OF_RANGE (params min et max) | |
| Routes | `:id/imprimer`, `:id/factures-imprimables`, `:id/memoires-imprimables` dans le chunk paresseux existant ; lots gardés par la permission du document | |
| D-186 | `autreBureau` retiré de `declaration.models.ts`, `mock-declaration.ts`, son spec (absence testée) et `declaration.fixtures.ts` | |
| i18n | clés `declaration.etapes/geste/raisonIncomplete/doc/lot`, `deblocage.*`, `titre.*`, `pec.etapes.declarationDeposeeLe` en fr et `TODO_AR` (parité) ; propriétés logiques, jetons `--kine-*`, aucun `console.*` | |

Refactor : `FacturePecDocumentComponent` et `MemoireSeancesDocumentComponent` extraits des deux imprimables seuls (mêmes testids, même rendu) pour que le lot rende exactement le même document. `testids.reference.txt` régénéré (925 identifiants).

## 2. Tests ajoutés et rouge démontré (vitest)
| Module | Rouge avant le code | Vert |
|---|---|---|
| `statut-declaration` (action par nb de factures) | 4 échecs | oui |
| `etapes-declaration` (table de décision) | 10 échecs (stub vide) | oui |
| `etapes-pec` (`dateDepot`) | 3 échecs | oui |
| `declaration.service` | 5 échecs | 14 |
| mock lot 2 | 14 échecs | 46 |
| catalogue lot 2 | 3 échecs | 34 |
| dialogue des gestes | 15 échecs (clés i18n absentes) | 27 |
| détail lot 2 | 18 échecs | 46 |
| impressions (récap, factures, mémoires) | 19 échecs (stubs vides) | 19 |
| routes (six écrans, garde des lots), amorçage réel (3 URLs de plus), i18n-s7a | écrits avec le code, pas de rouge isolé | oui |

Tests existants modifiés (aucun affaibli) : `statut-declaration.spec` (action par nb), `etapes-pec.spec` (date de dépôt), `declaration-detail.component.spec` (+ lot 2), `filigrane-documents.spec` et `i18n-s6b.spec` (le document facture et le document mémoire sont des fichiers à part), `mock-declaration.spec` (`dateDepot: null` attendu, absence d'`autreBureau`), `app.routes-declaration.spec`, `amorcage.spec`, `i18n-s7a.spec`.

## 3. Mutations (copie hors dépôt, `node_modules` en jonction retirée ; dépôt jamais modifié, `node_modules` vérifié intact)
| Mutant | Résultat |
|---|---|
| M1 brouillon rempli garde « Ajouter » comme principal | tué (7 échecs) |
| M2 bouton de confirmation libellé « OK » | tué (1) |
| M3 « Déposée » devient « Acceptée par la CNAM » | 1er tir mal ciblé (clé `declaration.etapes`) : survécu ; reciblé sur `statut.declaration.DEPOSEE` : tué (4) |
| M4 « Terminée » devient « remboursée » | tué (2) |
| M5 geste sans test de permission (secrétaire) | tué (2) |
| M6 bouton « Générer fichier » actif | tué (1) |
| M7 dépôt sans la date choisie | tué (3) |
| M8 clôture (mock) marque REMBOURSEE | tué (1) |
| M9 raison `DEPOT` non déduite (dépôt avec issue) | tué (1) |
| M10 récap : total sans `dir="ltr"` | tué (1) |
| M11 lot de factures sans saut de page | tué (1) |
| M12 mock : confirmation sans `DECLARATION_VIDE` | tué (1) |
| M13 mock : date de dépôt future acceptée | tué (1) |
| M14 étape PEC : date de dépôt perdue | 1er tir invalide (erreur de compilation, pas de résultat) ; refait en remplaçant la date par une chaîne vide : tué (2) |
| M15 lots : garde de permission retirée de la route | tué (1) |
| M16 « Terminer » retiré du statut déposée | tué (2) |

## 4. Chrome headless réel (1366 et 390 px, `?mock=reel`, console vide)
Brouillon créé depuis « À déclarer » (bureau 99), principal « Ajouter » ; ajout des 2 factures : 230,000 DT, principal « Confirmer » ; dialogue (boutons « Annuler » / « Confirmer la déclaration ») ; code `DEC/11/2026/001` affiché ; dialogue de dépôt (jour = aujourd'hui, « Le dépôt est définitif... ») ; étape « Déposée le 30/11/2026 », principal « Terminer » ; bouton fichier désactivé, 0 requête au clic ; « Terminée (clôturée par vous) », aucun principal ; récap 1 page, factures 2 pages, mémoires 2 pages, aucun mot interdit, aucun débordement. Capture vue (dialogue de dépôt à 390 px) : lisible. NON vérifié en navigateur : la secrétaire sur ces écrans (testée en unité et en amorçage), l'arabe/RTL, 200 factures (D-192).

## 5. Bundle
Première mesure 341 039 (+190, au-dessus de la limite) : `permissionGuard` importé par les routes paresseuses sortait de l'initial dans un chunk partagé. Corrigé par une garde locale (D-189) ; mesure finale 340 849, rien consigné.

## 6. Écarts et limites
- « Confirmer » remplace « Ajouter » comme principal dès qu'une facture est dans le brouillon (D-187).
- `semerFacturesReellesMock` rend la PEC 50…04 « Confirmée » (D-191). Un seul composant de dialogue sert les trois gestes (au lieu de trois fichiers du plan).
- Les lots exigent aussi `FACTURE_PEC_GERER` ou `MEMOIRE_SEANCES_LIRE` : liens et routes gardés ; le serveur reste l'autorité.
- e2e (E2) non écrits (au testeur) : testids stables listés en section 1 ; D-188 pour le cadrage des lots. Le stepper de la PEC et la feuille « Plus » restent ceux du lot 1.

## 7. Corrections de revue (dev-frontend, 2026-11-30)
- MAJEUR : ligne orpheline `:host { padding: 0; }` hors `@media print` supprimée dans `facture-pec-imprimable.component.ts` et `memoire-seances-imprimable.component.ts` (reste de l'extraction : elle écrasait `padding: 1rem` à l'écran). Style restitué comme à HEAD : écran `:host { display: block; padding: 1rem; }`, impression `:host { padding: 0; }` dans `@media print`. Testable en jsdom (styles compilés du composant, `ɵcmp.styles`) : un test par composant (marge d'écran conservée, aucun `padding: 0` hors impression, `padding: 0` en impression). Rouge démontré en réintroduisant la ligne orpheline (2 tests rouges), vert une fois retirée. Les styles de `:host` ne sont pas calculés par jsdom : le test porte sur les règles, pas sur le rendu (rendu vérifié en Chrome, voir plus bas).
- MINEUR 1 : `deblocage.TRANSITION_INTERDITE.DECLARATION.qui` dit « Seul le kiné peut le faire. » (fr ; `TODO_AR` conservé en ar) ; `catalogue-deblocage-s7a.spec.ts` verrouille (contient « kiné », ne contient pas « secrétaire »).
- MINEUR 2 : liste `DECLARATION_INCOMPLETE` du dialogue : le numéro (ou le repère abrégé) est dans `<bdi dir="ltr">` ; les clés `declaration.geste.incomplete` et `incompleteInconnue` ne portent plus le numéro (fr et ar) ; test dans `geste-declaration-dialog.component.spec.ts`.
- Vérifié en Chrome headless réel (`ng serve --configuration mock`, port 4302, arrêté ensuite ; 4200/4301 non touchés), `?mock=reel`, 1366 px, facture seule (`/factures-pec/<id>`) et mémoire seule (`/pec/<id>/memoire`) : `padding` calculé de l'hôte = 16 px à l'écran (display block), 0 en média `print` émulé ; console vide.
- Résultat : `npm run test:ci` **146 fichiers, 2245 tests verts** (+2 : un test de style par composant imprimable ; les tests des deux autres mineurs étendent des tests existants). `build:poids` sans `--consigner` : 340 849 octets (limite 340 974, marge 125 inchangée). Un premier passage complet a montré des délais de 5 s dépassés (encaissement, agenda, PEC détail) sous charge de la machine (build du back en parallèle) ; rejoué seul : tout vert.
- Survivants du reviewer, traités (mutants sur copie hors dépôt, `node_modules` en jonction retirée ensuite) :
  - M12 (bornes min/max inversées du message « jour hors plage ») : assertion de l'ordre exact « entre le 26/11/2026 et le 29/11/2026 » ajoutée (`geste-declaration-dialog.component.spec.ts`). Mutant `{ min: max, max: min }` : TUÉ (1 test rouge).
  - M17 (`<bdi dir="ltr">` retiré sur `declaration-resume-ttc`) : assertion `dir="ltr"` sur TTC, HT et TVA du résumé ajoutée (`declaration-detail.component.spec.ts`). Mutant (bdi remplacé par `span`) : TUÉ.
  - M09 rejugé avec un mutant qui compile (`.map(...).slice(0, 0)` : la liste DECLARATION_INCOMPLETE reste vide) : TUÉ (2 tests rouges, confirmer et déposer).
  - M26 rejugé avec deux mutants qui compilent. M26a (`date: ''` dans `etapes-pec.ts`) : TUÉ (2 tests rouges de `etapes-pec.spec.ts`). M26b (`dateDepot` perdue entre la facture et le stepper, dans `pec-detail.component.ts`) : SURVIVAIT (aucun test de l'écran ne vérifiait la date) ; test ajouté dans `pec-detail.component.spec.ts` (étape Déclaration « fait » avec 27/11/2026) : TUÉ, et vert sans mutation (56/56).
