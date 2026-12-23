# Recette e2e S-UI-1b (2026-11-25)

Rédigé par le testeur. Branche `story/s-ui-1b`, rien commité. Aucun test existant modifié ni masqué ; aucun code applicatif touché.

## 1. Méthode

`ng serve` http MIEN sur le port 4301 (`--proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true`, compilé à 12:32 UTC sur l'arbre de travail 1b). Pile du CEO réutilisée sans y toucher (PG 56432, back 8080 profil demo, ng serve https 4200) : `-De2e.front=http://localhost:4301 -De2e.frontApi=http://127.0.0.1:4301 -De2e.db=jdbc:postgresql://localhost:56432/kine`. Base NON neuve. Fenêtre des e2e : 1400 x 1000 (inchangée) ; 390 x 844 par émulation CDP pour les tests mobiles. Mon serveur 4301 est ARRÊTÉ ; 4200, 8080 et 56432 sont toujours en écoute. Journaux : `e2e/.run/s-ui-1b-lot1.log`, `s-ui-1b-cat.log`, `s-ui-1b-echantillon.log`.

## 2. Passes

| Passe | Début (UTC) | Contenu | Résultat |
|---|---|---|---|
| 1 | 12:32:32 | `ConnexionE2E`, `MobileShellE2E`, `CatalogueUiE2E`, `ConnexionMotDePasseE2E` | 16 comptés, 15 verts, 1 rouge, 0 ignoré |
| 2 | 12:35:27 | `CatalogueUiE2E` seul, après correction de MON test (voir 3) | 2 comptés, 2 verts |
| 3 | 12:36:16 (fin 13:06:31) | 20 classes : `SecretaireE2E`, `SessionCsrfE2E`, `VerrouillageE2E`, `StockageSecuriteE2E`, `RevueS1E2E`, `I18nPatientsE2E`, `IsolationCabinetsE2E`, `IsolationPatientsE2E`, `IsolationAgendaE2E`, `JournalAuditE2E`, `PatientsE2E`, `AgendaE2E`, `PecE2E`, `PecSuiviE2E`, `PecAgendaE2E`, `FactureE2E`, `CaisseE2E`, `PaiementE2E`, `ImpayesSoldeE2E`, `ParametresCabinetE2E` | **141 comptés, 139 verts, 0 rouge, 2 ignorés** (BUILD SUCCESS) |

Total honnête, hors rejeu de la passe 2 : 16 + 141 = 157 comptés, 154 verts (le test mobile du catalogue est compté vert à sa 2e exécution), 0 rouge final, 2 ignorés. Un seul rouge est apparu (passe 1), expliqué en 3.

Ignorés (passe 3) : `I18nPatientsE2E` 1 (RTL, arabe masqué) et `FactureE2E` 1 (`Assumptions` de pile : test réservé au cabinet sans compteur). Aucun lien avec 1b.

Classes déjà vertes en passe 1 : `ConnexionE2E` 7/7, `MobileShellE2E` 6/6 (M1 inclus), donc connexion, barre basse, feuille « Plus », RTL injecté et erreur en trois parties sont intacts avec 1b.

Rouges de données connus de la recette 1a (`AgendaFerieE2E`, `PecAgendaE2E` compteur, `PecSuiviE2E`, `PecE2E` consentement, `I18nPatientsE2E` arabe) : ici verts, la base du CEO est donc neuve ou proche (la base avait été rejouée neuve le 24/11). `AgendaFerieE2E` non rejoué (hors échantillon).

## 3. Le seul rouge : `CatalogueUiE2E.catalogue_en_demo_mobile` (passe 1)

`ElementClickIntercepted` : le bouton `aide-pec`, à 390 px, est recouvert par la barre basse fixe (`menu-agenda`) au point (74, 819). Cause : défaut de MON test (Selenium amène l'élément au ras du bas de l'écran, sous la barre ; un humain défile). Ce n'est pas un bug de l'application : le bouton est atteignable en défilant. J'ai corrigé mon propre test (centrage par `scrollIntoView` dans `CataloguePage.ouvrirAide`), puis rejoué : vert. À noter pour le dev : le contenu est sous la barre basse jusqu'à ce qu'on défile ; rien à corriger (le bas de page garde sa marge), mais c'est le piège habituel des e2e mobiles.

## 4. Nouveaux tests (additifs)

- `e2e/tests/CatalogueUiE2E.java` (2 tests, 1400 px et 390 x 844) + `e2e/pages/CataloguePage.java` : connexion kiné DEMO, `/ui` : 8 sections visibles (`nuances, prochaine-action, etapes, deblocage, etat-vide, aide, mise, glossaire`) ; badges avec mot ET icône (SVG) ; déblocage kiné = 1 action, secrétaire = « Demandez au kiné » sans bouton, sans issue = sans bouton ; feuille d'aide `pec` ouverte puis fermée par Échap ; sans défilement horizontal à 390 px. Verts.
- `e2e/tests/ConnexionMotDePasseE2E.java` (1 test) + méthodes dans `ConnexionPage` : `connexion-mot-de-passe-afficher` bascule `password` / `text` / `password`, `aria-pressed` false/true/false, valeur saisie conservée. Vert. Aucune connexion réelle (aucun compteur d'échecs du compte de démo touché).
- Entorse à « data-testid uniquement » : les badges n'ont pas de `data-testid` (le composant pose `data-code`) ; le Page Object les lit par `[data-code]` dans `catalogue-nuances`, avec `.mot` et `app-icone svg` pour le mot et l'icône. Si le CEO préfère, ajouter un testid au badge (changement de code, non fait).

## 5. Limites

- Échantillon de 20 classes (+ 4 de la passe 1), PAS la suite complète : non rejoués `AgendaFerieE2E`, `SerieJoursFeriesE2E`, `JoursFeriesE2E`, `GardeStatutE2E`, `FacturePecE2E` et consorts, `MemoireSeancesE2E`, `Regularisation`, `Encaissement`, `RattachementRetroactif`. Aucun signe de régression du shell dans l'échantillon (navigation, agenda, patients, PEC, facturation, caisse, impayés, isolation entre cabinets, audit, session/CSRF, verrouillage).
- La pile neuve complète reste prévue à la fin du groupe S-UI-2/3a.
- Non couvert par e2e : rendu sur téléphone réel, safe-area, lecteur d'écran, contraste réel.
- Aucun usage de `/ui` en PROD : la route absente en production n'est pas testable sur cette pile (DEMO) ; couverte par `app.routes-catalogue.spec.ts` (unitaire).
