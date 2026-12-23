# Recette e2e S7a lot 2 : Confirmer, Déposer, Terminer, impressions en lot (testeur, 2026-11-30)

Branche `story/s7a-lot2`, RIEN commité. Aucun code applicatif touché (`backend/` et `frontend/` intacts ; le `ng serve` de test n'a recompilé rien pendant le run). Changés : `e2e/` (pages, support, tests), `docs/produit/dette-technique.md` (D-200 à D-206, ajout seul) et ce document. Entrées : `plan-S7a.md` (11.4, 19, 20), `recette-S7a-lot2-front.md` (testids, D-187, D-188, D-191), `recette-S7a-lot1-e2e.md` (méthode, fixtures).

Toutes les heures sont en UTC (heure locale = UTC + 1). Journaux dans `e2e/.run/` (ignoré par git).

## 1. Résultat

**Run qui compte (pile NEUVE, un seul run, aucun rejeu fusionné) : 341 comptés, 341 verts, 0 rouge, 22 ignorés.** Début 03:01:49, fin 04:12:25, 1 h 10. 329 (lot 1) + 12 nouveaux e2e du lot 2 = 341, conforme à l'attendu.

| Passe | Début (UTC) | Fin (UTC) | Résultat |
|---|---|---|---|
| 0. `mvn verify` backend COMPLET (pile de l'utilisateur coupée, jar libéré ; V8) | 02:22:51 | 02:43:45 | **1 833 tests, 0 échec, 0 erreur, 1 ignoré (`ArchitectureFichierTest`, D-181), BUILD SUCCESS**, 20 min 33 s ; jar repackagé (`Replacing main artifact ... repackage`). Conforme à l'attendu. Journal `mvn-s7a2.log` |
| fumée de mes nouveaux tests (pile jetable, NON comptée) | 02:47:09 | 02:58:24 | 10 verts (`DeclarationLot2E2E`) ; `DeclarationLot2MobileE2E` : 2 erreurs de MES pages (voir 4.3), corrigées, puis 2 verts |
| **1. suite complète, pile neuve** | **03:01:49** | **04:12:25** | **341 comptés, 0 échec, 0 erreur, 22 ignorés, BUILD SUCCESS**, 1 h 10. Journal `full-s7a2-run1.log` |
| 2. captures optionnelles (`-De2e.captures=true`, `-De2e.captures.dir=.run/captures-s7a2`), NON comptées | 04:15 | 04:19 | 16 comptés, 16 verts (`CapturesBlocagesE2E` 12, `CapturesParcoursE2E` 4), **non relues visuellement** |

Ignorés (22), les mêmes qu'au lot 1 : 6 RTL (arabe masqué : `AgendaFerieE2E`, `AgendaRtlE2E`, `EncaissementE2E`, `FactureE2E`, `I18nPatientsE2E`, `PecRtlE2E`) et 16 captures (sans le drapeau).

Pile neuve pour le run compté : conteneur PostgreSQL recréé (port 56432), back `java -jar` du `mvn verify` (profil demo, migrations V1 à V8, pas de V9), `ng serve` http sur 4301 lancé avant le run. **Journal du `ng serve` de test : une seule génération (initiale, 02:33 UTC), aucune occurrence de « generation failed », de `error TS` ni de `[ERROR]`, aucune recompilation pendant le run** (contrôlé avant et après). Un script externe de maintien d'éveil (hors dépôt) a empêché la mise en veille de la machine (le run du lot 1 en avait perdu 5 h) ; arrêté ensuite (D-204).

Commande du run : `mvn -o test -De2e.front=http://localhost:4301 -De2e.frontApi=http://127.0.0.1:4301 -De2e.db=jdbc:postgresql://localhost:56432/kine -De2e.captures.dir=.run/captures-s7a2` (depuis `e2e/`).

`git status docs/` : propre pour les captures (aucun PNG de `docs/produit/captures-*` modifié ou créé) ; seuls les fichiers texte attendus sont modifiés.

## 2. Adaptations des e2e du lot 1 (D-187)

**Aucune adaptation n'a été nécessaire.** Tableau ancienne / nouvelle assertion : vide. D-187 (« Ajouter des factures » devient secondaire dès qu'une facture est dans le brouillon ; en mobile dans « Autres actions » replié) ne touche aucun e2e du lot 1 existant, parce que :
- tous les clics sur `declaration-ajouter` du lot 1 (`DeclarationLot1E2E` lignes 123, 194, 310, 338 ; `DeclarationLot1MobileE2E` ligne 87) se font sur un brouillon VIDE, où « Ajouter » est encore le bouton principal ;
- `ajouterPresent()` n'est utilisé par aucun test du lot 1 après un ajout ; `changerBureauPresent()` n'est lu qu'en bureau (1400 x 1000), où le groupe secondaire est toujours déplié.

L'intention du lot 1 est donc conservée sans toucher une assertion. Le nouveau comportement est couvert par le lot 2 : en bureau, brouillon rempli, « Confirmer » seul principal et « Ajouter » présent (`l2_1`) ; en mobile, « Ajouter » présent dans le DOM, NON affiché tant que « Autres actions » est replié, affiché une fois déplié, >= 44 px (`parcours_confirmation_depot_et_cloture`). Les 9 + 3 e2e du lot 1 sont verts au run compté.

Ajouts additifs (aucune assertion existante modifiée) : `DeclarationDetailPage` (gestes, stepper, documents, fichier, `deplierAutresActions`, `ajouterVisible`, `boutonsPrincipaux`, centrage avant clic), `PecDetailPage` (`etapeDeclarationPresente`, `etatEtapeDeclaration`, `texteEtapeDeclaration`), `FacturePecPage.texteDocument`, `MemoirePage.texteDocument`, `DeclarationApi` (confirmer, déposer, clôturer, lots, fichier, statut), `CabinetReel` (`annulerParSql`, `reculerConfirmation`, `cycleDeLaPec`, `affiliationDeLaPec`).

## 3. Durcissement de `PremiersPasMobileE2E` (clic « Aide » intercepté)

Cause (recette lot 1, 3.2) : la feuille « Plus » glisse depuis le bas ; `visible("feuille-plus")` rendait la main avant la fin de l'animation et le clic tombait sous la fenêtre (y = 872 pour 844). Correction : `ShellPage.attendreFeuillePlusEntierementDansLaFenetre` attend, par un script asynchrone sur deux images, que le haut de la feuille ne bouge plus ET que son bord bas soit dans la fenêtre (`bottom <= innerHeight`). Elle est appelée par `ShellPage.ouvrirPlus` (donc par `MobileShellE2E`, `DeclarationLot1MobileE2E`, `DeclarationLot2MobileE2E`) et par `ChecklistPage.aideMobileFeuillePlus`. Résultat : `PremiersPasMobileE2E` 2 verts, `MobileShellE2E` 6 verts au run compté. **Honnêteté** : la course était intermittente ; un run vert ne PROUVE pas la correction (la cause et le remède sont démontrés par le raisonnement et par la mesure de l'attente, pas par un rouge reproduit puis disparu).

## 4. Nouveaux e2e (12 tests, tous verts au run compté)

Pages ajoutées dans `e2e/pages/` : `GesteDeclarationDialogPage`, `DeclarationDocumentsPage` (les trois impressions). Sélecteurs `data-testid` uniquement (exceptions de forme, comme au lot 1 : `By.tagName("body")` pour vérifier l'absence d'un mot ou d'un nom, `By.cssSelector` composés sur des préfixes de testid ou sur un conteneur `lot-facture-<id>` / `lot-memoire-<index>` : D-188), attentes `WebDriverWait` uniquement, aucun `Thread.sleep` (l'unique attente « négative » du bouton « Générer fichier » est un `setTimeout` de 1 s côté navigateur). Chaque test crée son cabinet FICTIF NEUF en facturation réelle (`CabinetReel`, ligne `validation_facturation` posée par SQL propriétaire) ; trois tests en lecture seule partagent un cabinet préparé une fois (`Partage`, D-202). Aucune donnée réelle : noms fictifs, e-mails `@example.test`.

Impressions : le nombre de pages est celui du PDF que Chrome produirait (`PrintsPage`, média print), pas seulement une règle CSS lue (D-201). `window.print` est remplacé par un compteur pour vérifier que « Imprimer » l'appelle une fois.

### 4.1 `DeclarationLot2E2E` (1400 x 1000, 10 tests, 340,9 s)

| Test | Critère | Vérifie |
|---|---|---|
| `l2_1_confirmer_attribue_le_code_dec_et_fige_la_declaration` | L2.1 | brouillon de 2 factures : UN seul bouton principal « Confirmer la déclaration », « Ajouter » présent mais secondaire (D-187) ; dialogue « Confirmer la déclaration ? » (bureau 99, 2 factures, 230,000 DT, code DEC annoncé, « ne peut pas être annulée », libellé d'action, jamais « OK ») ; abandon : rien d'écrit (BROUILLON, code nul, 0 audit) ; confirmation : code `DEC/11/2026/001` (mois et année du cabinet) en titre et dans le message, statut « Confirmée (prête à déposer) », stepper (Brouillon fait, Confirmée en cours), principal devient « Déposer » ; serveur : CONFIRMEE, code, `confirmeeLe`, résumé 230,000 / 214,954 / 15,046 identique avant et après ; ajout, retrait et changement de bureau refusés à l'écran (boutons absents, bandeau « figée ») ET par l'API (409 `DECLARATION_FIGEE` x 3, 2 liens actifs, aucun lien créé ou retiré, facture inchangée) ; avoir par l'écran refusé `FACTURE_DECLAREE` raison `FIGEE`, sans lien de déblocage, aucun avoir créé |
| `l2_2_deposer_avec_une_date_passe_les_pec_a_deposee_a_la_cnam` | L2.2 | confirmation reculée de 3 jours (SQL propriétaire : la fenêtre du jour s'ouvre) ; avant : fiche PEC « Confirmée (validée par le cabinet) », étape « Déclaration » en cours « Déclaration prête, pas encore déposée » ; dialogue « Déposer la déclaration ? » : « Le dépôt est définitif », libellé « Déposer définitivement », jour par défaut = aujourd'hui, min = jour de la confirmation, max = aujourd'hui, aide « Entre le ... et le ... » ; jour choisi = aujourd'hui moins 2 : statut « Déposée », étape « Déposée le jj/mm/aaaa », message « Déclaration déposée le ... », principal « Terminer » ; serveur : DEPOSEE, `dateDepot` choisie, PEC DEPOSEE, accord et facture inchangés, 2 audits ; **fiche PEC : « Déposée à la CNAM » et étape « Déclaration » faite « Déposée le jj/mm/aaaa »** ; aucun « acceptée », « reçue par la CNAM », « Remboursée » sur ces pages |
| `l2_3_terminer_ne_change_pas_les_pec` | L2.3 | dialogue « Terminer la déclaration ? » (« déposée le ... », « clôture manuelle », « ne change rien à vos prises en charge ni à vos factures ») ; « Terminée (clôturée par vous) », 4 étapes faites, message « Déclaration terminée (clôturée par vous). », plus AUCUN bouton principal ; **PEC toujours DEPOSEE (API) et « Déposée à la CNAM » (fiche), jamais remboursée** (aucun « remboursée » ni « remboursé » sur la page) ; facture inchangée ; les trois gestes ensuite : 409 `TRANSITION_INTERDITE`, aucun audit de plus (3 au total) |
| `l2_4_transitions_interdites` | L2.4 | depuis BROUILLON (dépôt, clôture), CONFIRMEE (confirmation, clôture), DEPOSEE (confirmation, dépôt), TERMINEE (les trois) : 409 `TRANSITION_INTERDITE`, statut inchangé, PEC non déposée par un refus ; exactement 3 audits `TRANSITION_DECLARATION` à la fin ; **page périmée** : le navigateur voit « Déposer », un autre poste dépose, le clic reçoit le refus DANS le dialogue (`data-code` `TRANSITION_INTERDITE`, « L'état de la déclaration a changé »), dialogue resté ouvert, PEC posée une seule fois, aucun audit du second dépôt |
| `l2_1_confirmation_refusee_vide_ou_incomplete_sans_consommer_de_numero` | L2.1, erreurs | déclaration vide : aucun bouton « Confirmer », seul « Ajouter » ; API 409 `DECLARATION_VIDE`, BROUILLON ; déclaration dont une facture est devenue non déclarable (annulée par SQL) : le dialogue montre `DECLARATION_INCOMPLETE` avec la liste `geste-incomplete-<id>` = la seule facture fautive (avec son numéro), BROUILLON et code nul, 0 audit ; après retrait de la fautive, la confirmation donne **`DEC/.../001`** : les deux refus n'ont consommé aucun numéro |
| `l2_6_a_l2_8_les_trois_impressions_une_page_par_element` | L2.6 à L2.8 | cabinet partagé, déclaration confirmée de 3 factures (3 PEC) : **récapitulative** (code, statut, bureau 99, « 3 factures », 345,000 / 322,431 / 22,569, 3 lignes dans l'ordre du serveur, notice ; aucun « compatible », « accepté », « remboursé », aucun n° d'affiliation des 3 PEC ; 1 page ; « Imprimer » appelle l'impression) ; **factures en lot** : 3 conteneurs `lot-facture-<id>` dans l'ordre des numéros, résumé « 3 factures prêtes à imprimer, une par page. », total 345,000, par facture numéro / TTC 115,000 / HT 107,477 / TVA 7,523 / client, **3 pages**, et **le texte de chaque facture du lot est identique à celui de la facture seule** (`/factures-pec/<id>`) ; **mémoires** : 3 `lot-memoire-<index>` (patient de la facture de même rang, 10 séances, code PEC), **3 pages**, et chaque mémoire est identique à celui de la PEC seule (patient, première, dernière) avec 10 dates |
| `l2_9_generer_fichier_desactive_sans_requete` | L2.9 | « Générer fichier » présent, désactivé, avec la raison « Pas encore disponible ... » ; clic Selenium puis clic script : 0 requête XHR, 0 `fetch`, 0 ressource chargée (compteurs posés avant le clic, 1 s d'attente côté navigateur) ; `GET /declarations/{id}/fichier` : 404 ; aucun « compatible » ni « accepté par la CNAM » sur l'écran |
| `l2_11_secretaire_sans_acces_aux_gestes_ni_aux_impressions` | L2.11 | secrétaire : les 6 routes (confirmation, dépôt, clôture, 2 lots, fichier) 403 `ACCES_REFUSE` ; déclaration toujours CONFIRMEE, PEC non déposée, aucun audit de plus ni lecture de facture ; sans session : 401 ou 403 (401 pour le lot de factures) ; à l'écran, page « accès réservé » pour `/declarations/<id>`, `/imprimer`, `/factures-imprimables`, `/memoires-imprimables` |
| `l2_11_isolation_de_deux_cabinets` | L2.11, L1.13 | deux cabinets réels A et B ; pour les 6 routes, B contre la déclaration de A aux quatre états (BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE) : 404 `RESSOURCE_INTROUVABLE` de même type, titre, statut et mêmes champs qu'un identifiant inconnu, rien d'écrit (A reste dans son état, 3 audits de transition, 0 chez B pour A) ; sens inverse (A contre la déclaration confirmée de B) : 404, B intacte ; **suites DEC indépendantes** : A et B ont chacun `.../001` ; PEC de A déposée sans toucher celle de B ; B n'a lu aucune facture de A ; à l'écran, B sur les 4 adresses de la déclaration de A : « introuvable » ou état d'erreur, jamais titre, code DEC, n° de facture ni nom de patient de A ; la liste de B ne contient que sa déclaration |
| `l2_2_jour_de_depot_hors_plage_refuse` | L2.2, erreurs | jour futur et jour avant la confirmation : API 400 `VALIDATION_ERROR`, champ `dateDepot` `OUT_OF_RANGE` avec `params.min` et `params.max` exacts ; écran : le dialogue reste ouvert avec « Le jour du dépôt doit être entre le jj/mm/aaaa et le jj/mm/aaaa. » (bornes dans l'ordre) ; rien n'est déposé (CONFIRMEE, PEC CONFIRMEE, 1 seul audit) ; le jour de la confirmation (borne basse incluse) est accepté, étape « Déposée le ... », PEC DEPOSEE |

Dix tests nommés d'après le critère (`l2_1` à `l2_11`) : L2.5 (concurrence) n'a pas de test e2e (tests du back, D-206) ; L2.10 (totaux cohérents) est vérifié dans `l2_1` (résumé inchangé par la confirmation) et `l2_6` (mêmes totaux à l'écran, imprimés et au serveur).

### 4.2 `DeclarationLot2MobileE2E` (390 x 844, 2 tests, 74,0 s)

| Test | Vérifie |
|---|---|
| `parcours_confirmation_depot_et_cloture` | brouillon rempli : un seul principal « Confirmer » >= 44 px, aucun défilement horizontal ; **D-187 : « Ajouter des factures » présent dans le DOM mais NON affiché tant que « Autres actions » est replié, affiché une fois déplié, >= 44 px** ; dialogue de confirmation entièrement dans la fenêtre (boutons >= 44 px, texte d'irréversibilité, sans défilement horizontal) puis code `DEC/MM/AAAA/001` ; dialogue de dépôt (jour par défaut = aujourd'hui, « Le dépôt est définitif », dans la fenêtre) puis « Déposée le ... », les 2 PEC DEPOSEE ; dialogue de clôture (« ne change rien à vos prises en charge »), « Terminée (clôturée par vous) », plus de principal, PEC toujours DEPOSEE, 230,000 DT |
| `impressions_en_lot` | déclaration déposée de 2 factures : section « Documents à imprimer », 3 liens >= 44 px, « Générer fichier » désactivé avec sa raison ; récapitulative (TTC 230,000, date de dépôt, 1 page, bouton >= 44 px, « Imprimer » appelle l'impression), factures en lot (ordre a puis b, 2 pages), mémoires (2, 2 pages) ; aucun défilement horizontal sur aucun des trois documents |

### 4.3 Défauts de mes propres tests, corrigés pendant la fumée (aucun défaut de l'application)
- Mobile : la barre basse fixe recouvrait « Autres actions » et les liens d'impression quand Selenium les fait défiler « au plus près » (clic intercepté, points y = 817 et 820 sur 844). Remède comme au lot 1 pour « Retirer » : `DeclarationDetailPage.cliquerCentre` centre la cible avant le clic. Ce n'est pas un défaut de l'application : `main.avec-barre` réserve `padding-block-end: calc(4rem + safe-area)`, un utilisateur fait défiler au-dessus de la barre.
- `deplierAutresActions` lisait `getDomProperty("open")` comme un booléen ; Selenium le rend en chaîne (`"true"`).

## 5. Bugs de l'application trouvés

**Aucun.** Les 12 nouveaux e2e passent du premier coup côté application (hors corrections de mes pages, 4.3) ; aucun e2e existant n'est devenu rouge. Conséquence à connaître : **aucun rouge n'a été observé sur l'application, donc la capacité de ces tests à échouer n'est pas démontrée** (D-200 : mutations sur copie à faire).

Observations sans bug :
1. Le lot de factures et le lot de mémoires tiennent bien une page par élément à 1400 px ET à 390 px (PDF de Chrome), et le texte d'une facture du lot est identique à celui de la facture seule : le refactor « document extrait » du dev front est fidèle sur ces données.
2. `IsolationFacturePecLot2E` n'est toujours jamais exécutée (nom ne finissant pas par `E2E`) : D-205.
3. Les PNG de `docs/produit/captures-*` n'ont pas été touchés cette fois (`-De2e.captures.dir`) ; les captures du run 2 sont dans `e2e/.run/captures-s7a2/{blocages,parcours}`, non relues. Le chemin à passer est RELATIF à `e2e/` (`.run/captures-s7a2`) : la valeur `e2e/.run/captures-s7a2` demandée créerait `e2e/e2e/.run/...` depuis ce répertoire.

## 6. Ce qui n'est PAS testé (limites)

- **200 factures** (limite de la déclaration, dépôt et impressions de 200 éléments) : non joué en e2e (une facture = environ 20 appels) ; D-192 côté écran, D-206.
- **Arabe et RTL** : langue masquée, non joué (les 6 e2e RTL restent ignorés). Le `dir="ltr"` des codes et montants n'est pas relu en e2e.
- **Captures** (16) : exécutées, vertes, non relues visuellement.
- **Concurrence** (deux « Déposer » ou « Confirmer » simultanés, retrait contre confirmation, L2.5) : couverte par le back seulement.
- **Audit** des impressions (`READ_FACTURE`, `READ_MEMOIRE_SEANCES`, `READ_DECLARATION`) et contenu de `TRANSITION_DECLARATION` : seuls les NOMBRES de lignes `TRANSITION_DECLARATION` et l'absence de `READ_FACTURE` sur refus sont lus ; le contenu (`details`) ne l'est pas.
- **`DECLARATION_PLEINE`**, **`DECLARATION_INCOMPLETE` au dépôt** (PEC non déposable, variante sans issue D-194) : non joués (aucun moyen propre de rendre une PEC non déposable sans SQL hors modèle). Seule la variante à la confirmation est jouée (facture annulée par SQL, raison `ANNULEE`) ; les raisons `ESSAI`, `BUREAU_DIFFERENT`, `AVOIR`, `HORS_CNAM` ne le sont pas.
- **Sélecteur de date du système** (tablette) : le jour est posé par script (D-203). La saisie clavier n'est pas exercée.
- Impression réelle : la boîte d'impression n'est pas pilotée (`window.print` espionné) ; le contenu des pages du PDF n'est pas relu (nombre de pages seulement, D-201).
- **Fiche PEC de la secrétaire** (pas d'étape « Déclaration ») et le menu de la secrétaire : vérifiés au lot 1, non rejoués.
- Mobile : un seul gabarit (390 x 844) ; pas de 360 ni de tablette ; le dialogue d'`DECLARATION_INCOMPLETE` n'est pas joué en mobile.
- Un seul navigateur (Chrome headless) ; `--lang=fr-FR`.

## 7. Écarts avec la mission

- Aucun test existant n'a été adapté (voir 2) : la demande d'ancienne et de nouvelle assertion reste donc vide.
- `-De2e.captures.dir` : valeur relative à `e2e/` (5, point 3).
- La suite complète a tourné UNE fois sur pile neuve (le run compté) ; la fumée de mes nouveaux tests a eu lieu sur une pile précédente, NON comptée et non fusionnée.
- Les cabinets créés par les e2e restent en base (l'application ne supprime rien) ; la pile est jetable.
- **Base de l'utilisateur** : `stack.sh up` recrée le conteneur PostgreSQL ; la base de téléphone repart donc NEUVE (données de démo de V1 à V8 seulement), comme à la restauration du lot 1.

## 8. État de la pile à la fin

Pile de l'utilisateur RESTAURÉE avec le NOUVEAU jar (V8 appliquée, pas de V9 : « now at version v8 », 11 migrations) : conteneur `kine-e2e-pg` sur 56432, back sur 8080 (profil demo), `ng serve --proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true --ssl --port 4200` lancé depuis `frontend/` (journal `e2e/.run/front-https.log`, sans « generation failed »). Vérifié : `https://localhost:4200/` 200, `https://localhost:4200/api/v1/config` 200, `GET /api/v1/declarations` avec session du kiné de démo 200 (`{"content":[],...}`), `GET /api/v1/declarations/<inconnu>/fichier` et `POST .../confirmation` : 404 `RESSOURCE_INTROUVABLE` (routes du lot 2 présentes), `https://localhost:4200/declarations/x/imprimer` 200 (route de l'application). Mon `ng serve` 4301 et le script de maintien d'éveil sont arrêtés. Conteneurs n8n et job-ops non touchés.
