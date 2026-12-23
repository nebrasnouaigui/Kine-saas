# Plan d'implémentation S-UI : modernisation de l'interface (v0.1, 2026-11-24)

Sources : `stories.md` section S-UI (tranches 1a, 1b, 2, 3a, 3b, 4a, 4b, règles communes, R1 à R11), `questions-ouvertes.md` QO-69 à QO-77, `workflows-metier.md`, `captures-parcours/LISEZMOI.md`, `dette-technique.md` (D-21, D-83, D-84), ADR-002, 004, 006, 010, 011, 016, 023, 025, 028, 029, code de `frontend/src/app` et `styles.scss`. Décisions de conception : `docs/decisions/ADR-030-design-system-mobile-first-sui.md`. Maquettes : `docs/architecture/cahier-maquettes-S-UI.md`.

Aucune ligne de code n'est écrite ici. Aucune règle métier n'est ajoutée. Cookie `Secure` (ADR-004) inchangé. Arabe masqué (`arabeActif` faux), RTL prêt par construction (CSS logiques, cliquet automatisé).

Convention : « rouge démontré » = le dev écrit le test, le lance, constate qu'il échoue pour la bonne raison (message à joindre au commit), puis écrit le code minimal. Une tranche = une branche `story/s-ui-<tranche>` = un commit propre (règle du projet). Chemins relatifs à la racine du dépôt.

## 0. Constats d'architecture qui changent le plan

1. **L'accueil n'est jamais affiché.** `accueilParDefautGuard` redirige vers `/agenda` quiconque a `AGENDA_LIRE` (kiné et secrétaire). U1a.7 suppose qu'on « arrive sur l'accueil » : impossible sans toucher la garde, que la même story déclare inchangée. Proposition (ADR-030 décision 9) : route explicite `/accueil`, atteinte par le lien de marque ; garde inchangée. À trancher : D2.
2. **Les e2e lisent aussi des libellés de STATUT, pas seulement des messages d'erreur.** La tranche 2 reformule les statuts de l'agenda (« Effectué » devient « Faite, à encaisser »). L'inventaire de U1a.0(c) doit donc couvrir les textes d'erreur (45 lectures repérées dans 31 fichiers e2e) ET les textes de statut. Les migrations vers `data-code` se font dans la tranche qui change le texte.
3. **Le budget de 500 kB est loin** (654 kB). Toutes les routes sont déjà paresseuses : le poids vient du shell, de Material, de ngx-translate et d'`app.config`. Il faudra une analyse de bundle (tranche 2), sans garantie d'atteindre 500 kB : voir D4.
4. **Aucune police d'icônes ni `mat-icon` dans le code.** Il suffit de l'interdire et de fournir `IconeComponent` (SVG inline). Je le place en 1a (la barre basse en a besoin) ; la story le suppose en 1b : écart sans conséquence.
5. **Le front se développe aussi contre un faux serveur** (`core/api/mock-*.ts`, `mock-backend.interceptor`). Toute route nouvelle (4a) doit y avoir son équivalent, avec ses specs.
6. **`/config` en échec donne `donneesFictives = true`.** Le catalogue `/ui` ne doit pas s'en servir pour s'autoriser : on lit `environnement`.
7. **Un paquet backend `tn.kine.onboarding` existe déjà**, mais c'est la commande d'administration qui crée un cabinet et son premier kiné (`OnboardingService`, `OnboardingRunner`, profil `onboarding`, ADR-004). Ce n'est pas l'onboarding utilisateur de 4a : pour éviter la confusion, le nouveau code va dans un paquet distinct `tn.kine.premierspas` (voir tranche 4a).
8. **Réinitialiser un cabinet de démonstration (4b) heurte des garde-fous d'intégrité** : `REVOKE DELETE` prévu sur `facture` et avoir (ADR-016), paiements en ajout seul (ADR-025), journal d'audit en ajout seul (ADR-006). Une réinitialisation par `DELETE` applicatif échouera. Solution proposée en 4b.

## 1. Ordre, branches, dépendances

| Ordre | Tranche | Branche | Taille | Dépend de | Peut avancer en parallèle de |
|---|---|---|---|---|---|
| 0 | Maquettes M1, M2, M3 validées sur téléphone (cahier) | docs | S | - | BACK de S7a |
| 1 | S-UI-1a | `story/s-ui-1a` | M | S6b livrée ; QO-74 (accès HTTPS) pour la démo | BACK S7a |
| 2 | S-UI-1b | `story/s-ui-1b` | M | 1a | BACK S7a ; écrans S7a démarrent après 1b |
| 3 | S-UI-2 | `story/s-ui-2` | L | 1a, 1b, M1, QO-69, QO-74, QO-75, QO-77 | 3a (fichiers communs : `fr.json` seulement) |
| 3 | S-UI-3a | `story/s-ui-3a` | M | 1b | 2 |
| 4 | S-UI-3b | `story/s-ui-3b` | L | 1b, 2, 3a, M3 | écrans S7a |
| 5 | S-UI-4a | `story/s-ui-4a` | M | 1a, 1b, 2, 3a, QO-76 | - |
| 6 | S-UI-4b | `story/s-ui-4b` | M | 4a, QO-72, D-84 avant exposition | - |

Conflits de fichiers entre 2 et 3a en parallèle : `fr.json`/`ar.json` (merge mécanique, deux sections distinctes `statut.*` et `deblocage.*`), `rdv-carte.component.ts` (2 y change les boutons ; 3a n'y met que l'emplacement du message : faire 2 d'abord si un seul dev). Recommandation : un dev front, séquence 1a, 1b, 3a, 2, 3b, 4a, 4b ; 3a avant 2 parce que le bloc d'erreur dans la carte (U2.7) réutilise `MessageDeblocage`. Cela inverse la numérotation sans rien casser (3a ne dépend que de 1b). Décision D8.

Pour chaque tranche : à la fin, `mvn verify` (si le back est touché, seulement 4a/4b et peut-être 3a), `npm test`, `ng build` (poids consigné), suite e2e complète à 1366 px + nouveaux e2e mobiles, puis revue.

## 2. S-UI-1a : fondations, navigation mobile, connexion, accueil

### Tests à écrire en premier (dans cet ordre, chacun rouge démontré)

| # | Test | Fichier | Rouge démontré |
|---|---|---|---|
| T1 | Garde-fou testids : toute entrée de `testids.reference.txt` est encore produite par un gabarit | `frontend/src/app/garde-fous/testids.reference.spec.ts` | retirer à la main `data-testid="menu-agenda"` d'un gabarit : le test échoue en nommant l'identifiant (à consigner, puis annuler) |
| T2 | Les 688 identifiants actuels sont dans la référence (génération) et un nouvel identifiant non référencé échoue | idem | ajouter un `data-testid="x-nouveau"` hors référence |
| T3 | Contraste : chaque paire (texte/fond, bord/fond page, bord/fond nuance) des jetons >= seuil ; toute nuance a ses paires | `frontend/src/app/garde-fous/jetons-contraste.spec.ts` | mettre une valeur trop claire dans `_tokens.scss` |
| T4 | Couleurs littérales : aucune hors `_tokens.scss`, cliquet par fichier (`baseline-couleurs.json`) ; fichiers touchés par 1a à 0 | `frontend/src/app/garde-fous/couleurs.spec.ts` | le bandeau `#b71c1c` actuel fait échouer le cas « app.ts à 0 » avant migration |
| T5 | CSS logique : cliquet RTL par fichier (`baseline-rtl.json`) ; fichiers touchés à 0 | `frontend/src/app/garde-fous/css-logique.spec.ts` | ajouter `margin-left` à un fichier touché |
| T6 | Interdiction des polices d'icônes (`mat-icon`, `material-icons`, `fonts.googleapis`) | `frontend/src/app/garde-fous/pas-de-police-icones.spec.ts` | ajouter `<mat-icon>` |
| T7 | Poids : `npm run build:poids` compare l'initial à la valeur consignée (`frontend/poids-initial.json`) | `frontend/scripts/mesurer-poids.mjs` (+ test du script sur un stats fictif) | valeur consignée abaissée de 1 kB |
| T8 | Shell bureau : mêmes entrées `menu-*` qu'avant, une seule `nav` dans le DOM (existant à ne pas casser : `shell.component.spec.ts`) | `shell.component.spec.ts` | - (non-régression) |
| T9 | Shell mobile (BreakpointObserver simulé) : barre basse avec Agenda, Patients, Caisse, Plus ; aucune `mat-toolbar` ; une seule `nav` ; entrée active `aria-current="page"` | `frontend/src/app/core/layout/shell-mobile.spec.ts` | avant création du composant |
| T10 | Secrétaire mobile : pas de Utilisateurs/Journal/Paramètres dans la feuille ; Impayés et Déconnexion présents | idem | - |
| T11 | Feuille « Plus » : ouverture, `menu-*` présents feuille ouverte, absents fermée, Échap ferme | `feuille-plus.component.spec.ts` | - |
| T12 | `IconeComponent` : `aria-hidden`, `reflechir` ajoute la classe ; icône inconnue = erreur dev | `frontend/src/app/shared/ui/icone.component.spec.ts` | - |
| T13 | Bandeau fictif : présent avec le même testid quand `donneesFictives`, absent sinon ; hauteur de style <= 28 px (valeur CSS lue du composant) | `frontend/src/app/app.spec.ts` (existant, étendu) | classe « Attention » absente |
| T14 | Connexion : `type=email`, `autocomplete`, libellés visibles, erreur `role="alert"` sous le formulaire, un message en 3 parties par cas (401, 429, réseau, inconnu, session expirée) | `connexion.component.spec.ts` (existant, étendu) | - |
| T15 | Accueil : titre `accueil-titre` stable, « Bonjour <prénom> », date au fuseau du cabinet, 5 séances au plus, raccourcis selon droits (kiné, secrétaire), état « aucune séance » | `frontend/src/app/core/layout/accueil.component.spec.ts` | - |
| T16 | Route `/accueil` existe ; la garde par défaut renvoie encore vers `/agenda` (non-régression `guards.spec.ts`, `app.routes.spec.ts`) | idem | - |
| T17 | Mode RTL manuel : shell, connexion, accueil rendus avec `dir="rtl"` sans erreur de rendu (le débordement réel est testé en e2e) | `rtl-prepare.spec.ts` | - |
| E1 | e2e mobile : connexion, accueil, barre basse vers Agenda puis Caisse, feuille « Plus », kiné puis secrétaire, absence de défilement horizontal, avec `dir="rtl"` injecté | `e2e/tests/MobileShellE2E.java` (+ `e2e/support/MobileE2EBase.java`, `ShellPage` : `ouvrirPlus()`, `aucunDefilementHorizontal()`) | avant la barre basse |

### Fichiers à créer

- `frontend/src/styles/_tokens.scss`, `frontend/src/styles/_material-overrides.scss`, `frontend/src/styles/baseline-rtl.json`, `frontend/src/styles/baseline-couleurs.json`
- `frontend/src/testids.reference.txt`, `frontend/scripts/generer-testids.mjs`, `frontend/scripts/mesurer-poids.mjs`, `frontend/poids-initial.json`
- `frontend/src/app/garde-fous/*.spec.ts` (T1 à T6)
- `frontend/src/app/shared/ui/icone.component.ts` et `icones.ts` (registre SVG)
- `frontend/src/app/core/layout/navigation-basse.component.ts`, `feuille-plus.component.ts` (chargée par `import()`), `utilisation-mobile.ts` (signal `mobile`)
- `e2e/support/MobileE2EBase.java`, `e2e/tests/MobileShellE2E.java`

### Fichiers à modifier

- `frontend/src/styles.scss` (importe jetons et surcouche ; supprime `#fff`/`#000` d'impression au profit de jetons)
- `frontend/src/app/app.ts` (bandeau : classe Attention, <= 28 px, mêmes testid et `role="status"`)
- `frontend/src/app/core/layout/shell.component.ts` (champ `zone` dans `MENU` ; gabarit à `@if (mobile())` ; barre haute mobile fine avec `utilisateur-courant` ; `main` avec marge basse) et `shell.component.spec.ts`
- `frontend/src/app/core/layout/accueil.component.ts` (réécriture, lit `AgendaService`/`AgendaStore` existants, fuseau via `CabinetStore`, aucune route API nouvelle)
- `frontend/src/app/app.routes.ts` (route `/accueil`), `frontend/public/i18n/fr.json` et `ar.json` (clés `accueil.*`, `menu.plus`, `auth.connexion.erreur.*`, parité `TODO_AR`)
- `frontend/src/app/features/auth/connexion.component.ts` (colonne unique, `role="alert"` sous le formulaire, messages en 3 parties) et `changer-mot-de-passe.component.ts` (style seulement)
- `frontend/src/app/core/auth/erreur.interceptor.ts` : à la 401 hors connexion, naviguer vers `/connexion` avec `queryParams: { motif: 'session' }` pour afficher « Votre session a expiré, reconnectez-vous » (aucun changement d'API ; `ConnexionPage` e2e inchangée)
- `frontend/angular.json` : seulement si le budget `anyComponentStyle` doit être ajusté (ne pas relever sans D4)
- `frontend/package.json` : scripts `testids:generer`, `build:poids`
- `docs/produit/dette-technique.md` (D-21 : mesure consignée)
- `e2e/pages/ShellPage.java`, `ConnexionPage.java` (méthodes mobiles, sans toucher aux existantes)

### Inventaire des cas d'erreur de connexion (U1a.6, réponse architecte)

Le serveur répond 401 identique pour identifiants faux ET compte verrouillé (ADR-004, anti-énumération) : l'écran NE PEUT PAS les distinguer et NE DOIT PAS le faire. Cas : (1) 401 : « Identifiants incorrects ou compte temporairement bloqué. Vérifiez l'e-mail et le mot de passe ; après 5 essais le compte est bloqué 15 minutes. Si le blocage dure, demandez au kiné de vérifier votre compte » ; (2) 429 : trop de tentatives, patienter ; (3) réseau (status 0) : vérifier la connexion, réessayer ; (4) 5xx/inconnu : réessayer, puis prévenir le kiné ; (5) session expirée (retour via `motif=session`) ; (6) mot de passe à changer (redirection existante, texte de l'écran inchangé). Qui peut le faire : l'utilisateur, ou le kiné pour un compte de secrétaire ; pour le kiné seul, aucune récupération n'existe dans l'application (hors périmètre : signaler à D-1/MFA).

### Impacts tests

- 1071 npm : le shell reste en mode « bureau » par défaut en jsdom ; `app.spec.ts`, `shell.component.spec.ts`, `accueil` (nouveau spec) seuls touchés. Aucun test supprimé.
- 268 e2e (1366 px) : aucun changement attendu. Risque : la marge basse de `main` ou le changement de cible de `menu-accueil` (`/accueil`) ; vérifier qu'aucun e2e ne clique `menu-accueil`. Le grep du 2026-11-24 ne trouve que `ShellPage.titreAccueil()` et `mainContientLeContenu()`, jamais appelés par un test (à reconfirmer).
- Nouveaux : T1 à T17 (environ 40 cas), E1 (1 classe, 3 à 4 scénarios).

### U1a.0(c) : inventaire à livrer avec la tranche

Fichier `docs/architecture/inventaire-e2e-textes.md` (livrable de 1a) : pour chaque Page Object et test e2e, la liste des appels qui lisent un TEXTE ou comparent à une chaîne (erreurs ET statuts), avec le `data-testid` concerné et la tranche qui devra migrer vers `data-code` (2, 3a ou 3b). Méthode : recherche de `texte(`, `getText`, `contains`, `assertThat(...).contains`, `isEqualTo("` dans `e2e/`. Le chiffre de départ (45 lectures, 31 fichiers) est une borne basse.

## 3. S-UI-1b : composants communs, glossaire, catalogue

### Tests d'abord

| # | Test | Fichier |
|---|---|---|
| T1 | `StatutBadge` rend mot ET icône ; nuance sans libellé = échec (type + test) ; pose `data-code` ; 5 nuances | `shared/ui/statut-badge.component.spec.ts` |
| T2 | `ProchaineAction` : une principale, autres repliées sous « Autres actions » avec leurs `data-testid` dans le DOM ; deux principales lèvent une erreur en dev ; droit manquant = « À faire par le kiné : ... » et aucun `<button>` ; action désactivée sans raison = erreur dev | `prochaine-action.component.spec.ts` |
| T3 | `Etapes` : 4 étapes, 5 états, `aria-current="step"`, texte lecteur d'écran, 5e étape sans modification | `etapes.component.spec.ts` |
| T4 | `MessageDeblocage` : rôle qui peut = bouton ; autre rôle = « Demandez au ... » sans bouton ; `PERSONNE` = variante sans issue ; `role="alert"` ; focus à l'apparition ; pas de disparition automatique (horloge simulée) ; `data-code` | `message-deblocage.component.spec.ts` |
| T5 | `EtatVide`, `AideContextuelle` (clavier, Échap, <= 60 mots par clé), `TitrePage`, `CarteObjet` | un spec chacun |
| T6 | Glossaire : toutes les notions listées ont UNE forme ; termes interdits (« créance » affiché) absents hors section `glossaire` ; les trois « hors accord » définis chacun en une phrase | `frontend/src/app/garde-fous/glossaire.spec.ts` |
| T7 | Pluriels : aucune clé ne contient « séance(s) » ni « (s) » ; formes `une`/`plusieurs` existent | `garde-fous/pluriels.spec.ts` (voir note) |
| T8 | Parité `fr.json` / `ar.json` des nouvelles clés (test existant d'ADR-010 étendu) | existant |
| T9 | Catalogue : toutes les nuances et états rendus ; `catalogueGuard` refuse en production, accepte DEV et DEMO | `features/ui/catalogue.spec.ts`, `catalogue.guard.spec.ts` |
| T10 | Aucun composant 1b n'a de couleur littérale ni de propriété physique (cliquets de 1a, fichiers à 0) | existants |
| E1 | e2e mobile du catalogue : `/ui` ouvert sur DEV/DEMO à 390 px, aucun défilement horizontal ; en profil production simulé, `/ui` redirige | `e2e/tests/CatalogueUiE2E.java` (si le profil de test e2e permet `environnement` production ; sinon couvert en unitaire) |

Note T7 : « séance(s) » existe dans `fr.json` aujourd'hui (D-34, D-C6) : le test démarre avec une liste d'exceptions (clés existantes) qui ne peut que diminuer, et ces clés sont corrigées dans la tranche 3b (documents) ; les nouvelles clés sont à 0.

### Fichiers à créer

`frontend/src/app/shared/ui/` : `statut-badge.component.ts`, `prochaine-action.component.ts`, `action-ui.ts`, `etapes.component.ts`, `message-deblocage.component.ts`, `etat-vide.component.ts`, `aide-contextuelle.component.ts` (+ `feuille-aide.component.ts` chargée à la demande), `titre-page.component.ts`, `carte-objet.component.ts` et leurs specs ; `frontend/src/app/core/erreurs/catalogue-deblocage.ts` (squelette typé, rempli par 3a) ; `frontend/src/app/features/ui/catalogue.component.ts`, `catalogue.guard.ts` ; `frontend/src/app/core/statuts/nuances.ts` (type `Nuance`, correspondance nuance vers icône et jetons).

### Fichiers à modifier

`app.routes.ts` (route `ui` paresseuse sous le shell, gardée), `fr.json` / `ar.json` (section `glossaire`, `ui.*`, pluriels), `testids.reference.txt` (nouveaux identifiants), `dette-technique.md` (poids).

### Impacts tests

1071 npm inchangés plus environ 50 cas. 268 e2e inchangés : aucun écran métier modifié. Poids initial : inchangé (composants consommés seulement par les routes paresseuses ; vérifier que `ProchaineAction`/`Etapes` ne sont pas importés par le shell).

## 4. S-UI-3a : messages de déblocage (en premier devant la 2)

### Tests d'abord

| # | Test | Fichier |
|---|---|---|
| T1 | Catalogue complet : les 24 codes de l'index (section 3 de `workflows-metier.md`) + 4 codes d'accès ont `quoi`, `comment`, `qui` non vides, `qui` dans {Kiné, Secrétaire, Tous, Personne} | `core/erreurs/catalogue-deblocage.spec.ts` |
| T2 | Choix du message par `raison` : `ENCAISSEMENT_NON_CORRIGEABLE` (3 raisons), `ACCORD_REQUIS` (EN_ATTENTE, REFUSEE), `DOCUMENT_NON_FACTURABLE`, `PAIEMENT_DEJA_ANNULE` | idem |
| T3 | Séance facturée en secrétaire : texte « Demandez au kiné... », aucun bouton d'avoir ; en kiné : lien vers la facture ; bouton « Rouvrir » désactivé AVANT clic avec raison | `rdv-carte`/`pec-detail` specs |
| T4 | Hors accord en secrétaire : aucun appel `confirmer=true` (espion HTTP), pas de bouton « Confirmer » ; kiné : dialogue inchangé | `hors-accord-dialog.component.spec.ts` + test d'intégration agenda |
| T5 | `PEC_VERROUILLEE` : variante « sans issue », texte exact de U3a.6 | catalogue |
| T6 | Page « réservée au kiné » : route interdite par permission affiche la page et le lien agenda ; `/` et route inconnue gardent leur redirection | `permission.guard.spec.ts`, `app.routes.spec.ts`, nouveau `acces-refuse.component.spec.ts` |
| T7 | Motif d'avoir manquant : message à côté du champ | `avoir-dialog` spec |
| T8 | `VERSION_CONFLICT` nomme l'objet et « Recharger » recharge cet objet ; `TRANSITION_INTERDITE` | specs de dialogues concernés |
| T9 | `data-code` posé sur chaque bloc d'erreur ; testid de conteneur conservé ; code technique seulement dans `<details>` | specs |
| E1 | `GardeSeanceFactureeE2E`, `PermissionsFacturePecE2E`, `SecretaireE2E` migrés du texte vers `data-code` ; nouveaux e2e mobiles : secrétaire, séance facturée (message « Demandez au kiné »), kiné (lien) | `e2e/tests/...` |

### Fichiers à créer / modifier

Créer : `core/erreurs/catalogue-deblocage.ts` (rempli), `features/acces/acces-refuse.component.ts`. Modifier : `core/auth/permission.guard.ts` (renvoie vers `/acces-refuse` avec la route demandée ; `/` inchangée), `app.routes.ts` (route `acces-refuse`), `core/api/erreur.util.ts` (résolution `code[.raison]`), composants qui affichent aujourd'hui `error.*` : `hors-accord-dialog`, `avoir-dialog`, `corriger-dialog`, `annuler-paiement-dialog`, `encaissement-dialog`, `generer-facture-pec-dialog`, `facturation-pec-panneau`, `pec-detail`, `rdv-carte` / `agenda-page` (emplacement de l'erreur DANS la carte, focus, visible sans défilement), `fr.json`/`ar.json`. e2e : `SecretaireE2E` (U3a.7 : attend la page « réservée », plus l'agenda), `GardeSeanceFactureeE2E`, Page Objects concernés.

API : aucun changement par défaut. À vérifier par le dev back avant le code (U3a.5) : le front sait-il distinguer `DOCUMENT_NON_FACTURABLE` « reçu » de « reste à charge 0 » ? Les données de solde chargées donnent le reste à charge ; si oui, rien à changer. Sinon ajouter `raison` additive (version du contrat relevée, test de contrat).

Impacts : changements de tests justifiés par U3a.7 et U3a.10 uniquement, listés dans le commit. Les clés `error.*` restent (repli).

## 5. S-UI-2 : agenda et patients, une « Prochaine action »

### Tests d'abord

| # | Test | Fichier |
|---|---|---|
| T1 | Module de statuts piloté par table : une ligne par ligne des tableaux 2.3 et 2.4 (Prévue, Faite à encaisser, Payée en partie, Faite et payée, Faite hors accord CNAM, Faite accord en attente, Patient absent, Annulée) avec libellé, nuance, icône, prochaine action | `core/statuts/statut-seance.spec.ts` |
| T2 | Idem patient (consentement, PEC, série) : table de décision U2.8 (4 lignes + variante secrétaire) | `core/statuts/prochaine-action-patient.spec.ts` |
| T3 | Carte : une seule action principale par état ; toutes les autres actions présentes dans le DOM avec leurs `data-testid` (liste exhaustive : `rdv-action-*`, `rdv-detacher-*`, `rdv-rattacher-*`, `rdv-deplacer-*`, `rdv-modifier-duree-*`, `rdv-encaisser-*`) | `rdv-carte.component.spec.ts` (existant, étendu : les assertions existantes restent) |
| T4 | Droits : secrétaire et séance hors accord = « À faire par le kiné » ; secrétaire et rattachement de série = idem | idem |
| T5 | « 0 séance restante » = nuance Attention, jamais Erreur | `pec-compteurs` spec |
| T6 | Nom « Prénom Nom » partout (agenda, fiche, mémoire, caisse, impayés, facture, reçu à l'écran) ; documents émis inchangés | specs des composants concernés ; test de formateur `shared/nom-patient.ts` |
| T7 | Vue Jour par défaut à < 768 px, vue Semaine accessible ; >= 768 px inchangé | `agenda-page.component.spec.ts` |
| T8 | Liste patients en cartes avec recherche en tête (mobile) | `patients-liste.component.spec.ts` |
| T9 | `npm run build:poids` : initial <= 500 kB OU écart justifié dans ce plan (D4) | script |
| E1 | e2e 390 x 844 : marquer faite, encaisser ; fiche patient en secrétaire (texte « À faire par le kiné », aucun 403 intercepté) ; hauteur de carte <= 220 px (jour, 390) et <= 200 px (semaine, 1366) via `getRect()` | `e2e/tests/AgendaMobileE2E.java` |
| E2 | e2e existants migrés du TEXTE de statut vers `data-code` (liste de l'inventaire) | `AgendaPage`, `PecAgendaPage`, etc. |

### Fichiers à créer

`frontend/src/app/core/statuts/` (`statut-seance.ts`, `statut-encaissement.ts`, `statut-pec.ts`, `prochaine-action-patient.ts`, `tables.ts` + specs) ; `frontend/src/app/shared/nom-patient.ts` ; `e2e/tests/AgendaMobileE2E.java`.

### Fichiers à modifier

`features/agenda/rdv-carte.component.ts` (construit des `ActionUi`, utilise `StatutBadge` et `ProchaineAction`, conserve TOUS les testids et `data-statut`), `agenda-jour.component.ts`, `agenda-semaine.component.ts`, `agenda-page.component.ts` (vue par défaut mobile, erreur dans la carte), `features/patients/patients-liste.component.ts`, `patient-detail.component.ts` (en-tête, `ProchaineAction`, statuts de PEC en mots), `prise-en-charge/pec-liste.component.ts`, `pec-pastille.component.ts`, `pec-statuts.component.ts`, `pec-compteurs.component.ts`, `encaissement/caisse-jour.component.ts`, `impayes-liste.component.ts`, `facture-imprimable`, `memoire-seances-imprimable` (ordre d'affichage à l'écran seulement), `fr.json`/`ar.json`, `dette-technique.md` (D-21), `workflows-metier.md` (si un libellé change), `testids.reference.txt`.

Décision à NE PAS prendre ici : menu déroulant des actions secondaires (QO-75). Les actions secondaires restent dans le DOM, visibles et cliquables à >= 768 px.

Impacts : c'est la tranche qui touche le plus d'e2e à cause des libellés de statut. Règle : un e2e n'est modifié que pour passer d'un texte à `data-code`, jamais pour changer une attente métier ; liste dans le commit. Les 268 e2e sont rejoués en entier.

## 6. S-UI-3b : parcours PEC, séances, facture, encaissement (stepper)

### Tests d'abord

| # | Test | Fichier |
|---|---|---|
| T1 | Étapes de la PEC : table de décision (brouillon complet + accord en attente + kiné ; confirmée + 10/10 + sans facture ; facture active ; accord refusé ; secrétaire en lecture) | `core/statuts/etapes-pec.spec.ts` |
| T2 | Statuts de la PEC en mots, une ligne par ligne des tableaux 2.1 et 2.2 | `statut-pec.spec.ts` |
| T3 | Alertes hiérarchisées : consentement Attention, refus Erreur avec déblocage, « 0 séance restante » Neutre ; jamais trois blocs Erreur | `pec-detail.component.spec.ts` |
| T4 | Panneau de facturation au présent ; motifs de blocage en `MessageDeblocage` avec la première action | `facturation-pec-panneau.component.spec.ts` |
| T5 | Séances exclues expliquées (`HORS_ACCORD`, `AU_DELA_ACCORD`, `ENCAISSEE_HORS_CNAM`) | `generer-facture-pec-dialog.component.spec.ts` |
| T6 | Stepper d'encaissement à 3 étapes ; reste à charge 0 = « Rien à payer par le patient » Neutre sans bouton de paiement ; dialogue plein écran sous 768 px | `encaissement-detail`, `encaissement-dialog` specs |
| T7 | Geste irréversible : avoir ; libellé d'action, jamais « OK » ; « libérées » ; phrase sur ce qui ne se défait plus et qui agit ensuite | `avoir-dialog.component.spec.ts` |
| T8 | Documents : pluriel correct, reçu avec nom du cabinet et PEC, filigrane sans recouvrir dates et lien d'origine (CSS : position et opacité), aucun autre texte changé (test d'instantané des textes légaux inchangés : snapshot des clés `document.*` avant/après) | specs des imprimables |
| T9 | (COULD) guide de régularisation en 4 pas | `solde-patient-panneau` spec |
| T10 | Module de statuts : une seule implémentation (aucun écran ne recalcule `PLANIFIE`/payé/partiel hors `core/statuts`) : test de grep sur les imports | `garde-fous/statuts-source-unique.spec.ts` |
| E1 | e2e 390 x 844 du parcours des captures 04 à 18 (aperçu, génération, avoir, nouvelle facture) en kiné ; lecture seule en secrétaire | `e2e/tests/FacturePecMobileE2E.java` |

### Fichiers

Créer : `core/statuts/etapes-pec.ts`, `etapes-encaissement.ts` (+ specs), `e2e/tests/FacturePecMobileE2E.java`. Modifier : `prise-en-charge/pec-detail.component.ts`, `pec-liste.component.ts`, `facture-pec/facturation-pec-panneau.component.ts`, `generer-facture-pec-dialog.component.ts`, `facture-pec-imprimable.component.ts`, `facture/facture-imprimable.component.ts`, `avoir-dialog.component.ts`, `encaissement/encaissement-detail.component.ts`, `encaissement-dialog.component.ts`, `recu-imprimable.component.ts`, `solde-patient-panneau.component.ts`, `memoire-seances-imprimable.component.ts`, `fr.json`/`ar.json`, `workflows-metier.md`, Page Objects concernés pour les textes de statut. Contenu légal des documents inchangé (QO-42, D-57, D-73) : seuls la mise en page du filigrane et les phrases de D-C6, D-C9, D-C10 changent ; `ADR-023` (rendu par le navigateur, impression sans barre) respecté : `@media print` conserve `mat-toolbar` et `.no-print` masqués ET masque la barre basse (`nav`/`.no-print` à poser en 1a, test d'impression ajouté en 1a : T-print).

Étape « Déclaration » du stepper : s'ajoute après le lot 2 de S7a, sans modifier `Etapes`.

## 7. S-UI-4a : onboarding (traverse la base)

### Conception

- **Checklist dérivée, pas stockée** (leçon du trou 23) : la base ne stocke que le masquage. L'avancement est calculé à la lecture par des requêtes de comptage sur les tables du cabinet : (1) tarif et durée par défaut renseignés (paramètres du cabinet), (2) au moins un patient non archivé, (3) au moins une série ou un rendez-vous planifié, (4) au moins une PEC (étape proposée au kiné seulement), (5) au moins un encaissement avec paiement. Les comptages passent par les dépôts existants filtrés par `cabinet_id` (ADR-002) ; aucune donnée de santé n'est lue ni renvoyée : seulement des booléens. Pas d'audit de lecture de dossier (aucun accès à un dossier) ; le masquage est écrit dans le journal ? Non : préférence d'affichage, pas un acte sur une donnée de santé (à confirmer par le reviewer ; sinon audit simple).
- **Paquet** `tn.kine.premierspas` (voir constat 7) : `PremiersPasController`, `PremiersPasService`, `PremiersPasCalcul` (pur, testable), `OnboardingUtilisateurRepository`, entité `OnboardingUtilisateur`.
- **Table** (Flyway, numéro suivant libre au moment du code ; `V7` est probablement pris par S7a) : `onboarding_utilisateur(cabinet_id, utilisateur_id, checklist_masquee_le timestamptz null, cree_le, version)` ; clé primaire `(cabinet_id, utilisateur_id)` ; clé étrangère composite vers `utilisateur(cabinet_id, id)` selon ADR-002 ; aucune donnée de santé ; `REVOKE DELETE` non nécessaire.
- **Routes** (convention ADR-008, `/api/v1`) : `GET /moi/premiers-pas` : `{ etapes: [{ code, fait, droitRequis, lienFront }], faites, total, masquee }` ; `PUT /moi/premiers-pas/masquage` : `{ masquee: boolean }` (idempotent, enregistre `checklist_masquee_le` ou le remet à nul) ; 401 sans session ; l'identité vient de la session (pas d'identifiant dans l'URL, donc pas de 404 inter-cabinet à fabriquer ; le test d'isolation vérifie qu'un utilisateur d'un autre cabinet ne voit pas la préférence). Les étapes renvoyées dépendent des permissions du demandeur (secrétaire : patient, série, encaissement ; si le tarif manque, une étape « bloquée » `REQUIRED` avec le texte « Demandez au kiné... » et AUCUN lien). Le nom `premiers-pas` remplace `onboarding` dans l'URL pour la cohérence de paquet ; la story laisse le choix. À mettre dans l'OpenAPI (`docs/api/openapi.yaml`, version du contrat relevée).
- Masquage automatique à la visite suivante une fois les 5 étapes faites : décidé côté serveur à la lecture (`masquee` renvoyée vraie si `faites == total` ET la visite de fin déjà affichée : champ `fin_affichee_le` nullable ajouté à la table pour ne pas dépendre du front).

### Tests d'abord (back puis front)

| # | Test | Fichier |
|---|---|---|
| B1 | `PremiersPasCalcul` : 0 sur 5 sans données ; 1 sur 5 après un patient ; rôle secrétaire sans l'étape PEC ni le tarif ; tarif manquant | `PremiersPasCalculTest` |
| B2 | API : `GET` renvoie les étapes et `masquee` ; `PUT` enregistre pour CET utilisateur ; survit à une seconde session ; 401 sans session ; CSRF requis sur `PUT` | `PremiersPasControllerIT` (Testcontainers) |
| B3 | Isolation : deux cabinets, deux utilisateurs ; préférence et comptages jamais croisés ; `onboarding_utilisateur` ajouté au test d'isolation existant | `IsolationPremiersPasIT` |
| B4 | Migration : la table existe, clé composite, contrainte de cabinet ; rien de personnel | `MigrationPremiersPasIT` |
| F1 | Checklist : « 0 sur 5 », progression à la lecture, liens, masquer, réafficher par « Aide » (menu Plus et barre haute), message de fin | `core/layout/checklist.component.spec.ts` |
| F2 | États vides par table : patients, agenda de la semaine, PEC d'un patient, caisse du jour, impayés (ton positif sans bouton), déclarations (réservé S7a) ; bouton principal selon droit, « À faire par le kiné » sinon | `garde-fous/etats-vides.spec.ts` (piloté par table) |
| F3 | Aide contextuelle : 6 termes, <= 60 mots chacun, clavier, Échap, pas de conseil médical ou juridique (liste de mots interdits) | `aide-contextuelle` spec |
| F4 | Mock backend : routes `moi/premiers-pas` simulées, specs de `mock-backend.interceptor` étendues | `core/api/mock-premiers-pas.ts` + spec |
| E1 | e2e : nouveau cabinet de test (fixture existante `Fixtures`), « 0 sur 5 », ajout d'un patient, « 1 sur 5 », masquer, recharger, reste masqué ; mobile 390 x 844 | `e2e/tests/PremiersPasE2E.java`, `IsolationPremiersPasE2E.java` |

### Fichiers

Back : `backend/src/main/java/tn/kine/premierspas/*` (5 classes ci-dessus), `backend/src/main/resources/db/migration/V<n>__premiers_pas.sql`, `docs/api/openapi.yaml` (chemin à confirmer, spécification actuelle du projet), tests. Front : `core/api/premiers-pas.service.ts` et `.models.ts`, `core/layout/checklist.component.ts`, `shared/ui/etat-vide` intégré à `patients-liste`, `agenda-page`, `pec-liste`, `caisse-jour`, `impayes-liste` ; `accueil.component.ts` (checklist) ; `shell` (entrée « Aide ») ; `fr.json`/`ar.json`.

Impacts : 1071 npm plus nouveaux ; le test e2e « liste vide » existant, s'il vérifie un texte vide (ex. patients), est à migrer vers `data-code` de l'état vide ; reconfirmer dans l'inventaire. `mvn verify` obligatoire.

### Réalisé (back de S-UI-4a) : écarts avec la conception ci-dessus

- **Migration** `V7__premiers_pas.sql` (V7 était libre) : `onboarding_utilisateur(cabinet_id, utilisateur_id, checklist_masquee_le, fin_affichee_le, cree_le, version)`, PK `pk_onboarding_utilisateur (cabinet_id, utilisateur_id)`, FK composite `fk_onboarding_utilisateur_utilisateur`. Droits du rôle applicatif : SELECT, INSERT, UPDATE ; ni DELETE ni TRUNCATE.
- **Fichiers de test** nommés `*Test` et non `*IT` (le pom n'a pas de failsafe : un `*IT` ne serait pas lancé) : B1 `PremiersPasCalculTest` (+ `PremiersPasServiceTest` Mockito, ajouté : cabinet passé à chaque comptage, masquage automatique), B2 `PremiersPasControllerTest`, B3 `IsolationPremiersPasTest` (dédié : `TenantIdIsolationTest` travaille sur une table de sonde, pas sur les tables métier), B4 `MigrationPremiersPasTest`. Contrat : `ContratOpenApiTest.chemins_methodes_et_schemas_S_UI_4a_conformes_au_contrat`.
- **Comptages** : pas d'accès aux dépôts des autres modules (R4b). Une petite classe de service par module répond à UNE question booléenne : `patient.service.PresencePatient`, `rendezvous.service.PresenceAgenda`, `priseencharge.service.PresencePec`, `facturation.service.PresencePaiement` ; le cabinet vient de `CabinetService.parametres`. `premierspas` est ajouté à `ReglesArchitecture.MODULES` (R4b), à R6, et trois règles ArchUnit nouvelles (`suia_*` : personne ne dépend de `premierspas` ; il ne touche aucun `domain` d'un autre module ; il n'utilise pas le journal).
- **Codes d'étapes** (ordre fixe) : `TARIF_DUREE` (CABINET_PARAMETRER, `/parametres`), `PREMIER_PATIENT` (PATIENT_ECRIRE, `/patients/nouveau`), `PREMIERE_PLANIFICATION` (AGENDA_ECRIRE, `/agenda`), `PREMIERE_PEC` (PRISE_EN_CHARGE_ECRIRE, `/patients`), `PREMIER_ENCAISSEMENT` (ENCAISSER, `/agenda`). Une étape dont le droit manque au demandeur garde `lienFront: null` (c'est la marque « bloquée » : aucun champ `bloquee` n'a été ajouté) ; l'étape PEC n'existe pas sans le droit PRISE_EN_CHARGE_ECRIRE (secrétaire : `total` = 4).
- **Précisions** : « série ou rendez-vous planifié » = série existante OU rendez-vous PLANIFIE ou EFFECTUE ; « tarif et durée » : la durée a toujours une valeur, seul le tarif décide (D-141) ; « encaissement avec paiement » = au moins une ligne de type PAIEMENT. `PUT` répond 200 avec `{ masquee }` ; `masquee: false` remet aussi `fin_affichee_le` à nul (la fin est remontrée une fois). Une checklist redevenue incomplète oublie `fin_affichee_le`.
- **Audit** : aucun (lecture de booléens, préférence d'affichage) ; décision à confirmer par le reviewer (D-144). Contrat 0.11.0.

### Réalisé (front de S-UI-4a) : écarts avec la conception ci-dessus

- **Fichiers** : `core/api/premiers-pas.service.ts` et `.models.ts` ; `core/api/mock-premiers-pas.ts` (le plan disait `core/api/mock-premiers-pas.ts` : conforme) ; `core/layout/checklist.component.ts` ; `shared/ui/etats-vides.ts` (la table) et `etat-vide-liste.component.ts` (le composant qui la lit). `accueil.component.ts`, `shell.component.ts`, `feuille-plus.component.ts`, `patients-liste`, `agenda-page`, `pec-liste`, `caisse-jour`, `impayes-liste`, `pec-detail`, `facture-imprimable`, `facture-pec-imprimable` modifiés. Tout est dans des chunks chargés à la demande : bundle initial inchangé (340 974 octets).
- **Une seule lecture** : à « faites = total », la première lecture montre la fin et le serveur la mémorise. Seul l'accueil lit (`charger()`), une fois par affichage. L'entrée « Aide » écrit `{masquee:false}` puis ouvre l'accueil (qui lit) ; déjà sur l'accueil, elle relit elle-même.
- **Serveur autorité** : le front ne déduit aucun droit pour la checklist : `lienFront` nul = « Demandez au kiné… » sans lien (étape non faite), rien (étape faite).
- **État vide PEC dans la fiche patient** : sans bouton (`sansAction`) : la fiche porte déjà SON bouton principal (« Créer la prise en charge » / « À faire par le kiné ») et U2 impose un seul principal par écran (D-146).
- **Aide contextuelle** : le composant et la feuille existaient depuis 1b. 4e tranche : terme `PEC` de la fiche patient corrigé (`pec`, la clé `glossaire.PEC` n'existait pas), `mémoire de séances` ajouté au glossaire, aides posées sur la fiche PEC (accord, confirmée, hors accord, mémoire) et les deux écrans de facture (avoir).
- **Mock** : `?mock=vide` dans l'adresse démarre un NOUVEAU cabinet (ni patient, ni série, ni PEC, ni tarif) pour voir l'onboarding ; l'avancement du mock est dérivé de l'état des autres mocks.

## 8. S-UI-4b : cabinet de démonstration (traverse la base)

Règle non négociable : cabinet SÉPARÉ, jamais dans le cabinet réel (numérotation sans trou, ADR-016).

### Conception

- **Type de cabinet** : colonne `cabinet.type` (`REEL` par défaut, `DEMO`), CHECK. Un cabinet `DEMO` a ses propres suites de numérotation (clé par `cabinet_id` déjà acquise par ADR-016/028 : à vérifier par un test d'indépendance).
- **Essai forcé** : `ModeEssai` renvoie vrai pour un cabinet `DEMO` quel que soit le drapeau ; l'écriture de la ligne de levée du mode essai est refusée pour un cabinet `DEMO` par une contrainte en base (CHECK ou déclencheur), pas seulement en service (la ligne de levée « que l'application ne peut pas écrire », ADR-028, reste hors de portée). Préfixe `E-`, filigrane, bandeau « DONNÉES FICTIVES » (même testid `bandeau-fictif`) visible. Une facture d'un cabinet `DEMO` n'est jamais proposée à une déclaration (garde à définir dans le plan de S7a : critère L1.9 ; 4b ne fait que le tester).
- **Jeu de données** : fixture SQL/Java `DemoDataset` (profil `demo` existant, ADR-004 et ADR-013) : un praticien, une secrétaire, patients inventés (noms de fantaisie, `@example.test`), un patient hors CNAM avec facture d'essai, un patient avec PEC confirmée, accord reçu et séances faites prêtes à facturer. Aucun numéro, montant ni texte copié des captures (revue du reviewer, grep de motifs réels interdits dans les fixtures).
- **Réinitialisation** (`POST /demo/reinitialisation`, réservée aux comptes d'un cabinet `DEMO`, 403 sinon, audit) : se heurte à `REVOKE DELETE` et aux tables en ajout seul (constat 8). Option recommandée : fonction SQL `reinitialiser_cabinet_demo(cabinet_id)` en `SECURITY DEFINER` (propriétaire = rôle de migration), qui refuse tout cabinet dont `type <> 'DEMO'` puis supprime et rejoue le jeu ; l'application n'a que le droit `EXECUTE`. Alternative écartée : donner `DELETE` à l'application (affaiblit ADR-016/025 pour tout le monde). Alternative simple possible : créer un NOUVEAU cabinet de démonstration à chaque réinitialisation et archiver l'ancien (les données mortes s'accumulent, mais aucun droit supplémentaire) ; à trancher avec le dev back (voir D6). Verrou d'advisory lock PostgreSQL pour le 409 « une autre réinitialisation est en cours ».
- **Accès** (QO-72) : option (a) environnement de démonstration partagé (profil `demo`, comptes fournis, réinitialisation). Aucun bouton de connexion sans identifiants en production (drapeau de configuration `kine.demo.acces-libre=false` par défaut, testé) tant que D-84 n'est pas soldé. Option (b) bac à sable par compte : non recommandée avant D-84.

### Tests d'abord

| # | Test | Fichier |
|---|---|---|
| B1 | Isolation dans les deux sens (patients, agenda, factures, journal) entre cabinet réel et `DEMO` : 404 uniforme | `IsolationDemoIT` |
| B2 | Numérotation : une facture `DEMO` ne change pas le prochain numéro du cabinet réel (et inversement) | `NumerotationDemoIT` |
| B3 | Essai forcé : drapeau levé impossible en base pour `DEMO` (tentative d'écriture échoue) ; numéros `E-` | `ModeEssaiDemoIT` |
| B4 | Réinitialisation : état initial retrouvé ; auditée ; 403 pour un compte réel ; 409 concurrence ; fonction refuse un cabinet `REEL` | `ReinitialisationDemoIT` |
| B5 | Jeu de données : aucun nom ni courriel non fictif (liste de motifs), parcours complet présent | `DemoDatasetTest` |
| B6 | Aucun accès libre en profil production (drapeau) | `DemoAccesConfigTest` |
| F1 | Bandeau fictif et bouton « Recommencer la démonstration » visibles seulement pour le cabinet `DEMO` (le front lit un drapeau de `/auth/me` ou `/config` : ajout additif `cabinetDemo: boolean`) | specs |
| E1 | e2e : isolation à deux cabinets étendue ; facture d'essai générée puis réinitialisation ; mobile 390 x 844 | `IsolationDemoE2E`, `DemoMobileE2E` |

### Fichiers

Back : migration `V<n>__cabinet_type_demo.sql` (colonne, CHECK, fonction de réinitialisation), `ModeEssai` (modifié), `DemoDataset`, `DemoController`, `DemoService`, configuration `kine.demo.*`, OpenAPI. Front : `auth.service.ts` (drapeau), `app.ts` (bandeau inchangé), `shell`/menu « Plus » (entrée « Recommencer la démonstration »), `models.ts`.

Impacts : exposition publique impossible avant D-84 (E-1 à E-3, D-1 MFA). 4b est COULD : à couper si le temps manque.

## 9. Impacts globaux sur les suites de tests

| Suite | Effet attendu | Garde |
|---|---|---|
| 1071 npm | Aucune suppression ni affaiblissement ; environ 250 à 350 cas ajoutés sur les 7 tranches (estimation) | `npm test` à chaque tranche ; le reviewer compare le nombre de cas avant/après |
| 268 e2e (1366 px) | Inchangés en 1a, 1b ; adaptés seulement pour U3a.7, U3a.10 et la migration texte vers `data-code` en 2, 3a, 3b (liste dans chaque commit) | suite complète rejouée à chaque tranche |
| e2e mobiles (390 x 844) | Nouveaux : `MobileShellE2E`, `CatalogueUiE2E`, `AgendaMobileE2E`, `FacturePecMobileE2E`, `PremiersPasE2E`, `DemoMobileE2E` | Chrome seulement (R11) |
| Back (`mvn verify`) | Inchangé en 1a à 3b (3a seulement si U3a.5 oblige) ; 4a et 4b ajoutent migrations, IT d'isolation | `mvn verify` |

Le poids de la suite e2e complète s'alourdit : prévoir de lancer d'abord les e2e du périmètre touché puis la suite entière avant la revue.

## 10. Risques (au-delà de R1 à R11 de `stories.md`)

| # | Risque | Parade |
|---|---|---|
| A1 | Le test des `data-testid` prouve la présence mais pas le rôle de l'élément | e2e à 1366 px en second filet ; règle de revue « jamais déplacer un identifiant » |
| A2 | `BreakpointObserver` indisponible en jsdom ou valeurs divergentes | valeur initiale « bureau » ; tests mobiles simulent le service ; e2e réels à 390 px |
| A3 | `MatBottomSheet` alourdit l'initial | chargement par `import()` ; mesure en 1a ; repli : `<dialog>` natif |
| A4 | Libellés de statut changés (2) cassent des e2e non repérés | inventaire élargi en 1a ; rejouer la suite complète |
| A5 | Cliquets (baselines) deviennent des fichiers qu'on met à jour sans réfléchir | revue : toute augmentation d'un compteur est refusée sans justification écrite |
| A6 | 401 générique de connexion : message qui promet trop (« compte bloqué ») | formuler en « incorrects ou temporairement bloqués » ; pas d'énumération (ADR-004) |
| A7 | Réinitialisation du cabinet de démonstration affaiblit les droits SQL | fonction `SECURITY DEFINER` restreinte aux cabinets `DEMO`, pas de `DELETE` donné à l'application |
| A8 | Clés `error.*` et `deblocage.*` en doublon | nettoyage planifié à la fin de 3a, test de clés orphelines |
| A9 | Navigateurs mobiles différents de Chrome (R11) : 100dvh, `env(safe-area-inset-bottom)` | contrôle manuel sur le téléphone de la sœur (QO-74) |

## 11. Hors S-UI : trou 17 de `workflows-metier.md`

Le trou 17 (Haute, perte financière silencieuse) : quand l'accord est réduit APRÈS des séances faites, ces séances restent « faites » avec une part CNAM comptée, puis sont exclues de la facture CNAM (`AU_DELA_ACCORD`) sans que le signal « part CNAM à régulariser » se déclenche. C'est une règle métier, pas de l'interface : HORS S-UI. S-UI ne fait que l'afficher en mots (étape 3b, séances exclues et leur raison ; guide COULD de 3b.9). À traiter par le PO et l'architecte dans une story à part (probablement avec S4/S6a : relier le dépassement de `ReglesPec` aux créances ouvertes, avec un test de caractérisation préalable, car le constat est déduit de la lecture du code et « à vérifier par un test »). Idem pour les autres trous métier (1, 6, 8, 14, 15, 18, 19, 20, 21, 24).

## 12. Décisions à trancher par le CEO

| # | Décision | Recommandation | Bloque |
|---|---|---|---|
| D1 | Validation des maquettes M1, M2, M3 sur téléphone (format : pages HTML statiques, `cahier-maquettes-S-UI.md`) | Oui, avant 1a pour M1, avant 1b/2 pour M2, avant 3b pour M3 | 1a, 2, 3b |
| D2 | Accueil : (A) route `/accueil` explicite, garde inchangée, l'agenda reste la page d'arrivée ; (B) l'accueil devient la page d'arrivée (adapte les e2e de connexion et `mainContientAgenda`) | A : zéro risque e2e ; l'agenda en vue Jour mobile joue le rôle d'accueil | 1a |
| D3 | Accès HTTPS pour tester sur téléphone (QO-74), sans toucher au cookie `Secure` : Caddy avec certificat de développement, ou tunnel, ou Raspberry Pi (D-84) | Caddy local + certificat d'une autorité locale installée sur les téléphones de test, données fictives uniquement | démo 1a |
| D4 | Budget de bundle (QO-73) : viser 500 kB en tranche 2 ; si l'analyse montre que c'est hors de portée sans sacrifier Material, relever l'avertissement à une valeur mesurée (par exemple 600 kB) avec arbitrage écrit | Viser 500 kB, décider après l'analyse de la tranche 2 ; aucune hausse en 1a | 2 |
| D5 | Menu déroulant des actions secondaires de l'agenda (QO-75) | Non pour l'instant ; reprendre après M1 | 2 |
| D6 | Réinitialisation du cabinet de démonstration : (a) fonction SQL `SECURITY DEFINER` restreinte aux cabinets `DEMO` ; (b) nouveau cabinet à chaque réinitialisation, ancien archivé | (a) ; (b) si le dev back juge (a) trop risqué pour l'intégrité | 4b |
| D7 | Cabinet de démonstration : (a) environnement partagé avec comptes fournis ; (b) bac à sable par compte (QO-72) | (a), sans accès libre avant D-84 | 4b |
| D8 | Ordre 1a, 1b, 3a, 2, 3b, 4a, 4b (3a avant 2, car U2.7 réutilise `MessageDeblocage`) au lieu de 1a, 1b, 2, 3a | Oui, un seul dev front | 2, 3a |
| D9 | Vocabulaire : « PEC » avec « prise en charge CNAM » en aide, « Prénom Nom » partout à l'écran, trois sens de « hors accord » (QO-69, QO-77) | Valider par la sœur sur M2 avant la tranche 2 ; glossaire en un fichier, donc facile à changer | 2 |
| D10 | « Demander au kiné » : texte seul « À faire par le kiné » (QO-70) | Texte seul ; pas de messagerie | 3a |
| D11 | Message pour `PEC_VERROUILLEE` (QO-71) : « Aucune correction n'est possible pour l'instant » | Oui, honnête, aucun chemin inventé | 3a |
| D12 | Priorité : 3b et 4b peuvent être coupées (Should, Could) pour libérer S7a | 3b.9 (guide de régularisation) hors tranche ; 4b après D-84 | planning |
| D13 | Le trou 17 (accord réduit après séances faites) : confier au PO et à l'architecte en story métier, hors S-UI | Oui, avant le premier dépôt réel (S7a) | S7a |
