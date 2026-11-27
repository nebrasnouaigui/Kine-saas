# Recette S-UI-4a, front (dev-frontend, 2026-11-27)

Branche `story/s-ui-4a`. RIEN n'est commité. Back (livré avant), e2e, `poids-initial.json`, `openapi.yaml` : non touchés. Fichiers hors `frontend/` : seulement `docs/` (cette recette, `dette-technique.md` D-146 à D-153, une sous-section « Réalisé (front) » dans `plan-S-UI.md`).

## 0. Résultat en bref

- `npm run test:ci` : **131 fichiers, 1895 tests verts**. Départ : 125 fichiers, 1778 tests (+6 fichiers, +117 tests). Aucun test supprimé ni affaibli ; des tests existants ont changé (section 6).
- `build:poids` (mesure sans `--consigner`) : **340 974 octets**, égal à la limite consignée (340 974) : vert, marge nulle, **aucune consignation, aucune limite relevée**. Le bundle initial n'a pas bougé d'un octet : tout le code neuf est dans des chunks chargés à la demande (+11 279 octets de JavaScript au total, hors initial). Aucun CSS global ajouté.
- Chrome réel (headless, `ng serve --configuration mock` sur 4300 puis arrêté ; 4200, 8080, PG, n8n et job-ops non touchés) : kiné et secrétaire, 390 et 1366 px, cabinet neuf (`?mock=vide`) et cabinet rempli : **0 erreur console**, aucun débordement horizontal, cibles tactiles de la checklist >= 44 px (section 4).
- 29 mutants sur les gardes de permission, la règle secrétaire et lien nul, le masquage, l'état vide selon le droit (section 3), sur une copie du frontend hors dépôt.
- NON fait : e2e de la story (E1 : `PremiersPasE2E`, `IsolationPremiersPasE2E`, au testeur) ; états vides « déclarations » (S7a) ; aide dans les boîtes de dialogue ; arabe (clés `TODO_AR`). Voir section 7.

## 1. Critères

| Critère | Livré | Preuve |
|---|---|---|
| U4a.1 (front du contrat) | `PremiersPasService` : `GET /moi/premiers-pas`, `PUT /moi/premiers-pas/masquage` (jeton CSRF par l'intercepteur existant, VÉRIFIÉ : méthode non sûre, même origine, test avec les vrais intercepteurs) ; état lié à l'utilisateur courant (jamais celui d'une session précédente) ; une réponse mal formée est un échec ; deux lectures rapprochées : la dernière gagne | `premiers-pas.service.spec.ts` (8) |
| U4a.2, F1 | `ChecklistComponent` sur l'accueil, au-dessus des séances : « n sur total » et barre `progress` nommée lus du serveur, étapes dans l'ordre du serveur, étape non faite = lien vers son écran, étape faite = « Fait » en mots (pas seulement la couleur) ; cibles >= 48 px | `checklist.component.spec.ts` (15), `accueil.component.spec.ts` (+3) |
| U4a.3, secrétaire | Le front ne déduit AUCUN droit : `lienFront` nul et étape non faite = « Demandez au kiné de renseigner le tarif par défaut dans les paramètres » SANS lien ni bouton ; étape faite à lien nul = rien ; total propre au demandeur (4, sans PEC) | `checklist.component.spec.ts` (4 cas dont les deux sens « le serveur fait autorité »), Chrome |
| U4a.4, F1 | « Masquer » : PUT puis la carte disparaît ; en cas d'échec elle reste et un message (`role=alert`) le dit ; déjà masquée : rien ; fin (faites = total, non masquée) : message de fin à la place des étapes, bouton « Fermer » qui masque ; une SEULE lecture par affichage. Entrée « Aide » : barre haute (>= 768 px : `menu-aide`), barre haute fine mobile (`barre-aide`, icône nommée), feuille « Plus » (`menu-aide`) ; elle écrit `{masquee:false}` PUIS ouvre l'accueil (qui lit) ; déjà sur l'accueil : relit ; pas de bouton sans menu (mot de passe temporaire) | `shell-aide.spec.ts` (9), `checklist.component.spec.ts`, Chrome (390 et 1366) |
| U4a.5, F2 | Table `shared/ui/etats-vides.ts` (5 lignes : patients, agenda de la semaine, PEC d'un patient, caisse du jour, impayés) lue par `EtatVideListeComponent` : titre, 1 à 2 phrases (testé), bouton principal selon le droit ou « À faire par le kiné », impayés positif sans bouton, conteneur au `data-testid` HISTORIQUE + `data-code` ; les 5 écrans l'appellent et n'écrivent plus leur texte | `garde-fous/etats-vides.spec.ts` (42 : table x 3 rôles, attentes écrites à la main), specs des écrans, Chrome |
| U4a.6, F3 | 6 termes (`pec`, `accord`, `confirmee`, `horsAccord`, `memoire`, `avoir`) : texte du glossaire <= 60 mots, liste de mots interdits (conseil médical ou juridique) avec garde-fou du garde-fou, bouton natif focalisable, Échap referme, chaque terme posé dans un écran, aucun terme inconnu du glossaire. `mémoire de séances` ajouté au glossaire (15 notions). Défaut corrigé : l'aide « PEC » de la fiche patient pointait une clé inexistante (D-147) | `garde-fous/aide-contextuelle.spec.ts` (26), specs fiche PEC et factures, Chrome |
| U4a.7 | 390 px : checklist, états vides, aide sans défilement horizontal (Chrome) ; `ar.json` : mêmes clés, `TODO_AR` (parité testée) | Chrome, `i18n.spec.ts` |
| F4 | Routes `moi/premiers-pas` du mock, calquées sur le serveur livré (ordre fixe, étape PEC absente de la secrétaire, lien nul sans droit, fin à la 1re lecture puis masquée, réafficher la remontre une fois, masquage par utilisateur, 400 sur corps non booléen) ; `?mock=vide` démarre un cabinet neuf | `mock-premiers-pas.spec.ts` (9) |
| Garde-fous | testids : 779 identifiants (14 ajoutés, 0 retiré) ; couleurs, CSS logique, aucun `console.*` ni `localStorage` : verts | `npm run test:ci` |

`amorcage.spec.ts` étendu (2 cas, providers RÉELS de `app.config.ts`) : `/accueil` du kiné (checklist, barre `progress` 0 sur 5, entrée « Aide ») et de la secrétaire (4 étapes, tarif sans lien, « Demandez au kiné »), sans NG0200 ni erreur console.

## 2. Rouge démontré (honnête)

- **Rouge d'assertion avant le code** (sortie vitest) : `PremiersPasService` (7 rouges, « Expected one matching request ... found none », sur un squelette qui compile) ; `mock-premiers-pas` (8 rouges ; 1 rouge d'assertion « expected 0 to be 400 », les autres `HttpErrorResponse 0` : la route n'était pas servie) ; `ChecklistComponent` (15 rouges sur un composant vide) ; accueil + checklist (3) ; entrée « Aide » (7) ; état vide piloté par table : rouge sur table vide (TypeError sur `positif`) PUIS rouge d'assertion sur `sansAction` (4) ; les 5 écrans appellent la table (5) ; aide : placement des termes (1, le terme `pec` jamais posé, qui a révélé le défaut de la clé `PEC`) ; réponse mal formée du service (1) ; glossaire « 15 notions » (1).
- **Rouge de compilation seulement** : tous les nouveaux fichiers ont d'abord été lancés sans module (« Could not resolve »), puis remplacés par un squelette pour obtenir le rouge d'assertion ci-dessus.
- **Modules sans rouge propre** : `premiers-pas.models.ts` (types seuls, aucun comportement) ; `etats-vides.ts` (données : couvert par le spec de la table) ; les tests « un texte par terme, 60 mots, mots interdits » de `aide-contextuelle.spec.ts` passent dès l'écriture (le glossaire existait) : ils n'ont pas de rouge d'origine, leur valeur est prouvée par les mutants M23 et M24.
- **Tests écrits après le code** : les 2 cas de `amorcage.spec.ts` (rouge prouvé par le mutant M26), les assertions `data-code` ajoutées aux specs des écrans, `shell-aide` cas « sans menu » (passent dès le départ : tués par le mutant M20).

## 3. Mutants (copie du frontend hors dépôt, `node_modules` en jonction ; mutation appliquée, spec lancé, résultat noté, fichier restauré ; la copie est identique au dépôt à la fin)

| # | Mutant | Rouges |
|---|---|---|
| M1 | lien déduit d'un droit local au lieu de `lienFront` | 1 |
| M2 | lien affiché malgré `lienFront` nul (règle secrétaire) | 2 |
| M3 | « Demandez au kiné » aussi sur une étape FAITE | 1 |
| M4 | masquage décidé par le serveur ignoré | 3 |
| M5 | échec du masquage avalé (aucun message) | 1 |
| M6 | message de fin jamais affiché | 1 |
| M7 | checklist qui lit deux fois | 15 |
| M8 | mock : étape PEC proposée à la secrétaire | 3 |
| M9 | mock : lien donné sans le droit | 2 |
| M10 | mock : fin masquée dès la 1re lecture | 1 |
| M11 | mock : réafficher ne remet pas la fin à zéro | 1 |
| M12 | mock : masquage partagé entre utilisateurs | 2 |
| M13 | table : PEC créée avec le droit PATIENT_ECRIRE | 2 |
| M14 | table : impayés plus positif | 1 |
| M15 | composant : permission de l'action ignorée (bouton pour tous) | 10 |
| M16 | composant : `data-code` supprimé | 30 |
| M17 | « Aide » navigue avant l'enregistrement du masquage | 0, puis 1 après renfort du test (la navigation étant asynchrone, le test regardait trop tôt) |
| M18 | « Aide » sur l'accueil ne relit pas | 1 |
| M19 | entrée « Aide » absente de la feuille « Plus » | 1 |
| M20 | bouton « Aide » visible sans menu (mot de passe temporaire) | 1 |
| M21 | service : garde de séquence retirée (deux lectures) | 1 |
| M22 | service : état non lié à l'utilisateur courant | 1 |
| M23 | glossaire : mot interdit (« traitement ») dans une aide | 1 |
| M24 | glossaire : aide de 70 mots | 1 |
| M25 | aide « avoir » retirée de la facture PEC | 0 avec le seul garde-fou (l'autre facture la pose encore), puis 1 avec le spec de la facture PEC |
| M26 | checklist retirée de l'accueil | 5 (accueil et amorçage) |
| M27 | état vide PEC avec bouton dans la fiche (2e bouton principal) | 3 |
| M28 | « Aide » absente de la barre haute (>= 768 px) | 4 |
| M29 | étape tarif de la secrétaire avec lien, providers réels | 1 |

Témoin sans mutation : 15 verts. Deux mutants (M17, M25) ont d'abord survécu et ont fait renforcer des tests ; les 29 sont tués.

## 4. Chrome réel

Script `cdp.mjs` (protocole DevTools, Chrome 1366 x 768 et 390 x 844 tactile, `ng serve --configuration mock --port 4300`), 4 scénarios x 2 largeurs, console écoutée (`console.error`, exceptions, entrées de journal). Navigation interne par `history.pushState` (l'état du mock reste en mémoire).

| Scénario | Contrôles vérifiés | Résultat |
|---|---|---|
| Kiné, cabinet neuf (`?mock=vide`) | « 0 sur 5 », 5 étapes, 5 liens (`/parametres`, `/patients/nouveau`, `/agenda`, `/patients`, `/agenda`), cibles >= 44 px, Masquer puis Aide (barre haute) puis Masquer puis Aide (feuille « Plus », 390 px seulement), états vides patients, agenda, caisse (bouton « Ouvrir l'agenda »), impayés (positif sans bouton), `data-code` | 17 contrôles à 1366, 18 à 390 : tous OK, 0 erreur console |
| Secrétaire, cabinet neuf | « 0 sur 4 », pas d'étape PEC, tarif SANS lien avec « Demandez au kiné de renseigner le tarif par défaut dans les paramètres », mêmes états vides avec bouton | 19 contrôles à 1366 et à 390 : OK |
| Kiné, cabinet rempli | « 4 sur 5 » lu du serveur ; fiche PEC : 3 aides + mémoire, feuilles de 32, 31, 28 et 37 mots, Échap referme chacune ; patient sans PEC : état vide sans bouton, un seul bouton principal | 15 contrôles à 1366, 15 à 390 : OK |
| Secrétaire, cabinet rempli | « 3 sur 4 », pas de débordement | OK |

Captures lues (390 px) : accueil du kiné neuf, accueil de la secrétaire (texte « Demandez au kiné… » sans lien), feuille d'aide ouverte, caisse vide ; 1366 px : liste de patients vide avec « Aide » dans la barre haute. Défaut esthétique constaté, non corrigé : la ligne « Mots à connaître » de la fiche PEC passe sur deux lignes à 390 px (les trois boutons « ? » de 48 px).

## 5. Fichiers

Créés : `core/api/premiers-pas.models.ts`, `premiers-pas.service.ts`, `mock-premiers-pas.ts` (+ 2 specs) ; `core/layout/checklist.component.ts` (+ spec), `shell-aide.spec.ts` ; `shared/ui/etats-vides.ts`, `etat-vide-liste.component.ts` ; `garde-fous/etats-vides.spec.ts`, `aide-contextuelle.spec.ts`. Modifiés : `accueil`, `shell`, `feuille-plus`, `patients-liste`, `agenda-page`, `pec-liste`, `pec-detail`, `caisse-jour`, `impayes-liste`, `facture-imprimable`, `facture-pec-imprimable`, `mock-backend.interceptor` (+ accesseurs dans `mock-patients`, `mock-agenda`), `fr.json`, `ar.json`, `testids.reference.txt` (regénéré), `amorcage.spec.ts` et les specs d'écrans. `EtatVideComponent`, `AideContextuelleComponent`, `FeuilleAideComponent` (1b) inchangés.

## 6. Tests existants modifiés (aucun affaibli)

- `patient-detail.component.spec.ts` : `aide-PEC` devient `aide-pec` et le libellé est testé EXACTEMENT (« Aide : PEC ») ; avant, le test ne lisait que « Aide » et masquait la clé cassée (D-147).
- `caisse-jour.component.spec.ts` : la session du kiné est ouverte dans `monter` (la route `/caisse` exige ENCAISSER ; sans session l'état vide affichait « À faire par le kiné »).
- `glossaire.spec.ts` : `memoire` ajoutée à la liste des notions (14 puis 15).
- Ajouts seulement (assertions `data-code`, titres) : specs de `agenda-page`, `patients-liste`, `impayes-liste`, `pec-detail`, `facture-imprimable`, `facture-pec-imprimable`, `accueil`.
- Texte : `agenda.vide` devient « Aucun rendez-vous sur cette période. Planifiez une série de séances : chaque séance apparaît ici, prête à être faite puis encaissée. » (la première phrase est conservée ; le spec de l'agenda la lit toujours).

## 7. Ce qui n'est PAS fait, écarts, points ouverts

- **e2e** : aucun écrit ni modifié (règle). Textes de liste vide lus par des e2e existants : `PatientsE2E` ligne 124 (cas recherche, texte inchangé) et `AgendaFicheMobileE2E` ligne 251 (« Rien de prévu », « Planifier une série », inchangés) ; les autres lisent des testids conservés. À rejouer avec le NOUVEAU back : l'accueil d'un cabinet neuf affiche la checklist en tête (D-152). `PremiersPasE2E` et `IsolationPremiersPasE2E` : au testeur.
- **Bouton de l'état vide PEC** : jamais affiché dans la fiche (`sansAction`, un seul bouton principal par écran) : D-146, décision à prendre.
- **Aide dans les boîtes de dialogue** : non posée (D-150). Les 4 aides de la fiche PEC sont une ligne « Mots à connaître » (placement proposé, à valider avec la sœur).
- **Déclarations** (U4a.5, après S7a) : une ligne à ajouter à la table.
- **Back inchangé et non relancé** : l'ancien jar sur 8080 n'a pas la route : la checklist est alors absente (échec silencieux voulu, D-148) ; la vérification contre le vrai back reste à faire avec le nouveau jar.
- **Écarts de comportement connus** : la fin se perd au rechargement (D-149) ; un échec du PUT de l'entrée « Aide » n'est pas dit (D-148).
- **Incident de méthode** : un ancien script `dette.py` resté dans le dossier temporaire d'une session précédente a été lancé par erreur (mon propre script n'avait pas pu être écrit) et a modifié `dette-technique.md` (deux lignes D-21 et D-83 et une section 16 en double). Défaut annulé à la main (`git diff` de ce fichier : seulement les 7 lignes du back D-139 à D-145 et mes 8 lignes D-146 à D-153).
- **Bundle** : marge nulle (D-153) ; la limite n'est pas relevée.
