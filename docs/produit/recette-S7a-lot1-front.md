# Recette S7a lot 1, front (dev-frontend, 2026-11-28)

Branche `story/s7a-lot1`. RIEN n'est commité. Fichiers touchés hors `frontend/` : seulement `docs/` (cette recette, `dette-technique.md` en ajout de D-167 à D-174, `plan-S7a.md` section 18). `backend/`, `docs/architecture/openapi.yaml`, `e2e/`, `poids-initial.json` : non touchés. Le front suit le contrat RÉEL du back (openapi 0.12.0, plan section 17), pas le plan section 7 là où ils diffèrent (section 6).

## 0. Résultat en bref

- `npm run test:ci` : **143 fichiers, 2115 tests verts**. Départ : 131 fichiers, 1895 tests (+12 fichiers, +220 tests). Aucun test supprimé ; des tests existants ont changé (section 5).
- `build:poids` (sans `--consigner`) : **340 849 octets**, limite consignée 340 974 : vert, **marge de 125 octets**, rien consigné, aucune limite relevée (D-167).
- Chrome réel (headless, `ng serve --configuration mock` sur 4302, arrêté ensuite ; 4200, 8080, PG 56432, n8n, job-ops non touchés), `?mock=reel` : kiné et secrétaire, 390 et 1366 px, console sans erreur (section 4).
- 12 mutants sur les gardes de permission, la règle « facture d'essai = pas de bouton principal », l'étape Déclaration du kiné seul et l'état brouillon contre confirmé : 12 tués, dont 2 qui avaient d'abord SURVÉCU et ont obligé à durcir deux tests (section 3).
- NON fait (voir section 7) : tout le lot 2 (confirmer, déposer, terminer, impressions en lot, bouton « Générer fichier », `etapes-declaration`), les e2e (E1, au testeur), l'arabe (clés `TODO_AR`).

## 1. Ce qui est livré

Écrans (`frontend/src/app/features/declaration/`, UN chunk paresseux `declaration-routes`) :

| Route | Écran | Testids clés |
|---|---|---|
| `/declarations` | Liste (plus récente d'abord, paginée), « Nouvelle déclaration » (boîte du bureau puis ouverture immédiate), état vide | `declarations-titre`, `declarations-nouvelle`, `declaration-ligne-<id>` (`data-code` = statut), `declarations-vide` |
| `/declarations/a-declarer` | « À déclarer » regroupé par bureau, badge « En alerte », résumé, message mode essai, tronqué à 500, « Préparer une déclaration » par bureau (un clic : crée le brouillon du bureau et l'ouvre) | `a-declarer-bureau-<b>`, `a-declarer-ligne-<id>` (`data-alerte`), `a-declarer-creer-<b>`, `a-declarer-mode-essai`, `a-declarer-vide` |
| `/declarations/:id` | Détail : titre (code DEC ou « Brouillon du jj/mm/aaaa »), statut en mots, bureau, résumé (nombre, TTC, HT, TVA : valeurs du serveur, jamais recalculées), compteur « n sur 200 », tableau des 10 colonnes (cartes sous 768 px), « Ajouter des factures » (principal, désactivé avec sa raison à 200), « Changer le bureau » (brouillon vide), « Retirer » par facture (réversible, sans confirmation), brouillon contre figé | `declaration-titre`, `declaration-statut`, `declaration-resume-ttc/ht/tva/nb`, `declaration-ligne-<id>`, `declaration-carte-<id>`, `declaration-retirer-<id>`, `declaration-ajouter`, `declaration-figee`, `declaration-erreur` |
| boîte « Ajouter des factures » | Factures proposées du bureau, cases à cocher, « Tout sélectionner », bornes 50 par ajout et 200 par déclaration, autres bureaux comptés avec lien, erreurs de déblocage au plus près | `ajout-ligne-<id>`, `ajout-facture-<id>`, `ajout-tout`, `ajout-confirmer`, `ajout-erreur` |
| boîte « Bureau » | Création et changement de bureau (sélecteur S4-18 réutilisé, bureau hors liste = avertissement non bloquant) | `bureau-dialog-confirmer`, `bureau-dialog-erreur`, `bureau-dialog-erreur-metier` |

Autres modifications :
- `core/api/declaration.models.ts` et `features/declaration/declaration.service.ts` : le contrat est isolé là (9 méthodes, aucun DELETE, retrait en POST). `FactureRef.declaration` ajouté.
- `core/statuts/statut-declaration.ts` : UNE table (libellé, nuance, modifiable, action) ; « Déposée » n'est jamais « acceptée », « Terminée (clôturée par vous) » n'est jamais « remboursée ». Un statut inconnu devient « Statut inconnu », jamais modifiable.
- `core/statuts/etapes-pec.ts` : champ optionnel `declaration` ; étape « Déclaration » pour le kiné SEUL ; action `DECLARER` uniquement pour une facture réelle active hors déclaration. `Etapes`, `ProchaineAction`, `MessageDeblocage` : non modifiés. `pec-detail` passe l'entrée seulement si `DECLARATION_GERER` ; `essai` absent du serveur = traité comme essai (jamais « Ajouter » dans le doute).
- `core/erreurs/` : 11 codes du plan 7.1 au catalogue (FACTURE_DECLAREE et FACTURE_DEJA_DECLAREE : variante `BROUILLON` pour le kiné avec lien vers la déclaration, variante `FIGEE` sans issue ; sans raison du serveur, repli sans issue). `erreurMetierDe` déduit le lien (`declarationId` validé comme identifiant) : l'avoir refusé (H7a-8) affiche le message dans la boîte d'avoir existante, sans la modifier.
- Menu : « Déclarations » (zone `plus`, `DECLARATION_GERER`), pastille du nombre de factures en alerte (appel de comptage seulement avec la permission), point sur « Plus » en mobile. Parametres : champ du seuil (1 à 365, PATCH). `shared/ui/etats-vides.ts` : `DECLARATIONS` et `A_DECLARER`. Audit : 6 actions et la ressource `DECLARATION` au journal d'accès (`core/api/audit-declaration.ts`).
- Mock complet (`mock-declaration.ts`) : mêmes codes d'erreur et extensions que le serveur, ordre des refus du contrat ; cabinet de démonstration en mode essai ; `?mock=reel` = facturation réelle avec 3 factures à déclarer (bureaux 99 et 13, une en alerte à 45 jours) et une facture d'essai.
- Routes : UNE entrée paresseuse `declarations` ; compensation du bundle par `features/encaissement/encaissement.routes.ts` (URLs et testids inchangés).
- i18n : clés `declaration.*`, `deblocage.*`, `statut.declaration.*`, `menu.*`, `titre.*`, `pec.etapes.*`, `parametres.seuilDeclaration.*`, `audit.*` en fr et en `TODO_AR` (ar). CSS logique et jetons seulement, aucun `console.*` (tests `i18n-s7a.spec.ts`, garde-fous existants). `testids.reference.txt` régénéré (866 identifiants, 87 ajoutés).

## 2. Tests ajoutés (rouge d'abord, sortie vitest)

| Module | Fichier de test | Rouge démontré (stub ou code absent) | Vert |
|---|---|---|---|
| `statut-declaration` | `statut-declaration.spec.ts` | 9 échecs d'assertion | 9 |
| `etapes-pec` (étendu) | `etapes-pec.spec.ts` | 10 échecs (17 verts déjà) | 27 |
| catalogue de déblocage S7a + liens | `catalogue-deblocage-s7a.spec.ts` | 24 échecs (3 verts) | 27 |
| `DeclarationService` | `declaration.service.spec.ts` | 9 échecs (requêtes absentes) | 10 |
| mock des déclarations | `mock-declaration.spec.ts` | 29 échecs (1 vert) | 31 |
| boîte bureau | `bureau-declaration-dialog.component.spec.ts` | 9 échecs (composant vide) | 9 |
| boîte d'ajout | `ajouter-factures-dialog.component.spec.ts` | 16 échecs (composant vide) | 16 |
| détail | `declaration-detail.component.spec.ts` | 23 échecs (composant vide) | 23 |
| liste | `declarations-liste.component.spec.ts` | 10 échecs (composant vide) | 10 |
| « À déclarer » | `a-declarer-page.component.spec.ts` | 15 échecs (composant vide) | 15 |
| menu et pastille | `core/layout/menu-declaration.spec.ts` | 6 échecs (1 vert) | 7 |
| seuil dans Paramètres | `parametres.component.spec.ts` (+5 tests) | 6 échecs | 39 |
| étape et bouton dans la fiche PEC | `pec-detail.component.spec.ts` (+6 tests) | 4 échecs | 55 |
| routes | `app.routes-declaration.spec.ts` | écrit avec le code des routes (pas de rouge isolé) | 5 |
| i18n et hygiène | `i18n-s7a.spec.ts` | écrit après coup (pas de rouge isolé) : un faux positif de regex corrigé en route | 7 |
| amorçage, providers réels | `amorcage.spec.ts` (+6 tests : 5 URLs, secrétaire) | 4 échecs avant d'ajouter les réponses du serveur factice | 16 |

Rouge NON démontré : `app.routes-declaration.spec.ts` et `i18n-s7a.spec.ts` (écrits avec le code) ; `a-declarer-page`, `declarations-liste` et `declaration-detail` : au premier passage vert quasi complet (une erreur de test corrigée sur le paginateur). Les rouges des composants sont des échecs d'assertion ou de requête attendue absente (stub vide), pas de simples erreurs de compilation, sauf `declaration.service` (requête attendue non trouvée).

## 3. Mutations (sur une COPIE hors dépôt, `node_modules` en jonction, restauration vérifiée octet par octet ; jamais sur l'arbre du `ng serve` 4200)

| Mutant | Résultat |
|---|---|
| M1a garde `permissionGuard` retirée de la route `declarations` | d'abord SURVÉCU (`expect(undefined).toContain(fn)` passe en silence, D-173) ; test durci (`toEqual([permissionGuard])`) : tué (1 échec) |
| M1b fiche PEC : étape Déclaration sans test de permission | tué (2 échecs) |
| M1c détail : « Retirer » sans test de permission | tué (1 échec) |
| M1d menu : comptage de la pastille sans permission | d'abord SURVÉCU (le test consommait la requête avant de vérifier son absence) ; test durci (compteur d'appels) : tué (1 échec) |
| M2a étape : facture d'essai proposée à l'ajout | tué (1 échec) |
| M2b fiche PEC : `essai` absent traité comme réel | tué (2 échecs) |
| M3 secrétaire : étape Déclaration toujours présente | tué (9 échecs) |
| M4a confirmée modifiable | tué (4 échecs) |
| M4b bureau modifiable avec des factures | tué (1 échec) |
| M4c détail : écriture proposée hors brouillon | tué (4 échecs) |
| M5 catalogue : FACTURE_DECLAREE sans raison promet une issue | tué (1 échec) |
| M6 mock : garde d'avoir neutralisée | tué (1 échec) |

## 4. Chrome headless réel (`ng serve --configuration mock --port 4302`, `?mock=reel`, arrêté ensuite)

Script de pilotage par le protocole DevTools. Kiné 1366 x 800 et 390 x 844 : entrée « Déclarations » et pastille « 1 » ; liste vide (état vide `DECLARATIONS`) ; « À déclarer » : 2 groupes (13 « Ben Arous » et 99 « bureau inconnu »), 3 factures dont 1 en alerte, résumé exact ; « Préparer une déclaration » du bureau 99 ouvre le brouillon ; boîte d'ajout : 2 factures proposées et « 1 autre facture est d'un autre bureau » ; ajout des deux : 230,000 TTC / 214,954 HT / 15,046 TVA ; retrait : 115,000 et message « de nouveau à déclarer » ; boutons de retrait de 44 px au moins ; fiche PEC du bureau 13 : 5 étapes, principal « Ajouter à une déclaration », un seul bouton principal ; aucun défilement horizontal nulle part ; console sans erreur. Secrétaire 1366 et 390 : pas d'entrée de menu, `/declarations` renvoie vers « accès réservé », console sans erreur. Captures vues : détail à 390 px et « À déclarer » à 1366 px (lisibles, rien ne déborde).

NON vérifié en Chrome : le message de déblocage de l'avoir refusé (couvert par les tests du mock et du catalogue, pas rejoué dans le navigateur) ; l'arabe/RTL (masqué) ; un détail à 200 lignes (D-174) ; la secrétaire avec la permission ajoutée.

## 5. Tests existants modifiés (aucun affaibli)

- `app.routes.spec.ts` : les quatre routes d'encaissement vivent dans `ENCAISSEMENT_ROUTES` ; la garde ENCAISSER est testée sur l'entrée de groupe ; `caisse` est importée statiquement (`component`).
- `app.routes-sui.spec.ts` : seuil `> 20` devenu `>= 15` (quatre routes sont passées dans un chunk paresseux ; leurs titres sont testés dans `app.routes-declaration.spec.ts`).
- `testing/fixtures.ts` : `KINE` reçoit `DECLARATION_GERER` (comme `/auth/me` du serveur). Conséquences : `pec-detail.component.spec.ts` (5 étapes pour le kiné, `FACTURE` de test explicitement d'essai), `garde-fous/etats-vides.spec.ts` (7 listes), `statuts-source-unique.spec.ts` (`statut.declaration.*`), `parametres.component.spec.ts` (6 champs), `mock-agenda.spec.ts` (le seuil dans la réponse de paramètres), `amorcage.spec.ts` (réponses du serveur factice pour les nouvelles URLs).

## 6. Ce que j'ai dû aligner sur le contrat RÉEL du back (plan section 7 contre openapi 0.12.0)

1. Seuil d'alerte : `PATCH /cabinet/parametres` (le plan disait PUT) ; champ lu dans `GET /cabinet/parametres`.
2. Ajout de factures : réponse 200 (pas 201), la déclaration à jour revient (lignes et résumé) ; le front remplace sa copie par cette réponse et compte les factures ajoutées par différence.
3. Identifiant d'un reçu ou d'une facture inconnue : 404 (le plan 7 prévoyait 409 hors CNAM pour une facture de séance : `FACTURE_HORS_CNAM` est au catalogue, le mock ne le produit pas, D-169).
4. `creeeLe` (trois « e ») partout ; `nbAutreBureau` nul sauf pour `factures-proposees` ; `ancienneteJours` peut être négatif (« aujourd'hui »).
5. `FACTURE_DECLAREE` et `FACTURE_DEJA_DECLAREE` portent `raison` et `declarationId` : le lien vers la déclaration en vient, validé comme identifiant.
6. `RefDeclaration` n'a pas de date de dépôt : l'étape « Déposée le jj/mm/aaaa » du plan 12.2 devient « Déclaration DEC/... déposée » (D-168).
7. Seuls 5 des 6 codes d'audit du plan sont émis par le back au lot 1 : `TRANSITION_DECLARATION` est quand même au journal (tolérant, lot 2).

Aucun écart de forme n'a été trouvé sur les schémas `Declaration`, `DeclarationResume`, `LigneDeclaration`, `ADeclarer`, `ADeclarerItem`, `ADeclarerResume`, `PageDeclarations` : ils étaient déjà alignés sur openapi dès l'écriture. Points ambigus restants à réconcilier avec le back : (a) le code d'erreur de champ `INVALID` annoncé pour `factureIds` n'est pas rendu par le mock et n'a pas de message dédié (repli sur « Valeur invalide ») ; (b) `GET /declarations/{id}/factures-proposees` sur une déclaration non brouillon (lecture seule côté serveur) : la boîte d'ajout n'est jamais ouverte hors brouillon, rien n'est testé de ce côté ; (c) la pagination de `GET /declarations` (tailles 20 et 50 seulement côté écran, le contrat ne borne pas `size`).

## 7. Ce qui n'est PAS fait, écarts, limites

- Lot 2 : confirmer, déposer, terminer, impressions en lot (factures, mémoires, déclaration), bouton « Générer fichier » désactivé, `core/statuts/etapes-declaration.ts` (stepper de la déclaration), dialogues irréversibles. Le détail ne propose AUCUNE de ces actions ; les statuts `CONFIRMEE`, `DEPOSEE`, `TERMINEE` s'affichent seulement (tolérance).
- Pas de vue dédiée « historique des retraits », pas de suppression (contrat).
- « À déclarer » ne propose pas d'ajouter à une déclaration existante (D-171). Pas de filtre de statut ni de tri dans la liste (D-174).
- Étape « Déclaration » : pas de date de dépôt (D-168).
- Arabe : clés `TODO_AR`, langue masquée ; RTL préparé (propriétés logiques, `dir="ltr"` sur codes, numéros, montants) mais non vérifié en navigateur.
- Écart de méthode : `app.routes-declaration.spec.ts` et `i18n-s7a.spec.ts` n'ont pas de rouge isolé ; le garde-fou des états vides a été étendu (donc rouge par compilation) avant la table.

## 8. e2e existants qui liront des textes ou une structure changés (NON modifiés ici)

- `e2e/tests/MobileShellE2E.java` et `e2e/pages/ShellPage.java` : la feuille « Plus » du kiné passe de 4 à 5 entrées (« Déclarations » en plus de Impayés, Utilisateurs, Journal, Paramètres) ; la barre basse garde ses 3 onglets mais un point d'alerte peut s'afficher sur « Plus » (cabinet en facturation réelle seulement).
- `e2e/tests/FacturePecMobileE2E.java` et tout e2e qui lit le stepper de la fiche PEC en KINÉ : 5 étapes au lieu de 4 (texte lecteur « Étape n sur 5 »), nouvelle étape `etape-DECLARATION` (« Une facture d'essai ne se déclare pas » sur la pile démo, factures d'essai). Le bouton principal ne change pas sur la pile démo (factures d'essai). Le stepper de la secrétaire est inchangé (`etape-FACTURE` « gérée par le kiné » intact).
- `e2e/tests/CapturesBlocagesE2E.java`, `CapturesParcoursE2E.java` : à relire si elles ouvrent la fiche PEC du kiné (étape et bouton ci-dessus).
- `e2e/tests/IsolationEncaissementE2E.java` : URLs `/encaissements/:id` et `/recus/:id` inchangées (routes regroupées ; testids inchangés) : à rejouer seulement pour confirmer le chargement paresseux du groupe.
- `PremiersPasE2E`, `PremiersPasMobileE2E` : « 0 sur 4 » (secrétaire) inchangé ; aucune étape de déclaration dans la checklist.
- Le nouveau parcours (E1 : cabinet de test en facturation réelle, trois factures dont une en alerte, ajout, retrait, avoir refusé puis possible, secrétaire refusée) reste à écrire par le testeur ; testids prêts (section 1, `testids.reference.txt`).
