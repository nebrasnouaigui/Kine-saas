# Recette e2e S-UI-3a et S-UI-2 (2026-11-25)

Rédigé par le testeur. Branche `story/s-ui-3a-2`, RIEN commité. Aucun code applicatif touché (`frontend/`, `backend/` intacts). Seuls `e2e/` et ce document ont changé.

## 1. Résultat

**Suite complète d'un trait sur pile NEUVE, arbre final : 305 comptés, 283 exécutés, 283 verts, 0 rouge, 22 ignorés.** Début 16:04:42 UTC, fin 17:00 UTC (55 min 26 s, BUILD SUCCESS). Journal : `e2e/.run/full-suia2.log`.

Ignorés (22) : 6 RTL (arabe masqué : `AgendaFerieE2E`, `AgendaRtlE2E`, `I18nPatientsE2E`, `PecRtlE2E`, `EncaissementE2E`, `FactureE2E`) et 16 captures (`CapturesBlocagesE2E` 12, `CapturesParcoursE2E` 4, sans `-De2e.captures=true`). Les 12 captures de blocages ont ensuite été rejouées à part (section 5).

Historique honnête des passes :

| Passe | Début (UTC) | Résultat | Valeur |
|---|---|---|---|
| 0. mise au point de mes 6 nouveaux tests mobiles (`AgendaFicheMobileE2E`), pile neuve du moment | 15:00 | 1re exécution 3 erreurs (défauts de MES tests : libellé flottant à 390 px, jour affiché en vue Jour), corrigés ; 2e exécution 6/6 verts | mise au point, non comptée |
| 1. SUITE COMPLÈTE, pile neuve, adaptations de la section 2.1 à 2.4 faites | 15:06:50 | **305 comptés, 283 verts, 2 rouges, 22 ignorés** | VALIDE, mais 2 rouges |
| 2. SUITE COMPLÈTE, pile NEUVE de nouveau, après adaptation des 2 rouges | 16:04:42 | **305 comptés, 283 verts, 0 rouge, 22 ignorés** | VALIDE, c'est le résultat final |

Les 2 rouges de la passe 1 étaient des cas de U3a.7 que la recette du dev ne listait pas (`ParametresCabinetE2E.permissions_la_secretaire_ne_peut_pas_modifier_les_parametres`, `PatientsE2E.droits_secretaire_versus_kine`) : même attente « renvoyé à l'agenda » devenue fausse. Adaptés (section 2.1), puis la suite complète a été rejouée d'un trait (pas de fusion de rejeux). Aucune autre régression : les 281 autres tests de la passe 1 étaient déjà verts, et les 283 de la passe 2 le sont.

Méthode : `bash e2e/scripts/stack.sh down` puis `up` avec `KINE_E2E_PG_PORT=56432` (base vierge, jar existant du 23/11 non reconstruit, le back n'a pas changé) ; mon `ng serve` http sur 4301 (`--proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true`, arbre de travail courant) ; `-De2e.front=http://localhost:4301 -De2e.frontApi=http://127.0.0.1:4301 -De2e.db=jdbc:postgresql://localhost:56432/kine`. Fenêtre 1400 x 1000 pour les tests existants ; 390 x 844 par émulation CDP pour les nouveaux.

## 2. Tests existants adaptés (la story a CHANGÉ le comportement attendu)

Règle appliquée : l'intention de l'assertion est conservée, aucune assertion vidée ni supprimée.

### 2.1 U3a.7 : accès refusé = page `/acces-refuse` (plus de renvoi silencieux à l'agenda)

Nouveau Page Object `e2e/pages/AccesRefusePage.java` (`acces-refuse`, `acces-refuse-titre`, `acces-refuse-texte`, `acces-refuse-lien-agenda`).

| Test | Ancienne assertion | Nouvelle assertion | Pourquoi |
|---|---|---|---|
| `SecretaireE2E` critère 2 (`/utilisateurs`, `/audit`) | `chemin()` égal `/` ou commence par `/agenda` (deux fois) | page `acces-refuse` affichée (URL `/acces-refuse`) ; titre = « Cette partie est réservée au kiné » ; lien vers l'agenda présent ; puis `/audit` : page affichée. L'assertion finale (menu Journal d'accès absent) est conservée | U3a.7 : la garde renvoie vers la page réservée. L'accès EST refusé, plus clairement |
| `JoursFeriesE2E` (secrétaire sur `/parametres`) | URL `/` ou `/agenda...` | page `acces-refuse` ; les assertions « aucune section, aucun formulaire, 0 bouton Supprimer » conservées | idem |
| `ParametresCabinetE2E.permissions_la_secretaire_...` (NON listé par le dev, trouvé par la passe 1) | URL `/` ou `/agenda...` | page `acces-refuse` ; `parametres-duree` toujours absent ; reste du test (403 API) inchangé | idem |
| `PatientsE2E.droits_secretaire_versus_kine` (NON listé, trouvé par la passe 1) | URL `/` ou `/agenda...` après `/audit` | page `acces-refuse` | idem |
| `CapturesBlocagesE2E` c02 | attendait l'agenda après `/audit` et `/parametres`, captures « renvoyee-a-l-agenda » | attend la page `acces-refuse`, captures renommées `02a-...-page-acces-reserve`, `02b-...` | idem |

### 2.2 U3a.3 et U2.5 : la secrétaire n'a plus de bouton « Confirmer » hors accord

| Test | Ancienne assertion | Nouvelle assertion | Pourquoi |
|---|---|---|---|
| `GardeStatutE2E.t8b_...` (partie écran de la secrétaire) | clic sur `rdv-action-EFFECTUE-*`, dialogue hors accord affiché, clic « Confirmer », `agenda-erreur-action` contient « pas le droit », statut PLANIFIE, espion : 2 PUT `/statut` (le 2e avec `confirmerHorsAccord:true`) | pas de bouton `rdv-action-EFFECTUE-*` dans la carte ; `action-reservee` = « À faire par le kiné : valider la séance au-delà de l'accord » ; statut PLANIFIE (écran et API) ; espion : AUCUN PUT `/statut` envoyé (ni sans, ni avec confirmation). Les parties API (409 `HORS_ACCORD_CONFIRMATION_REQUISE`, puis 403 `ACCES_REFUSE` avec confirmation, 403 sur le rattachement) et la partie KINÉ (dialogue, « Confirmer », statut EFFECTUE, `horsAccord` vrai) sont INCHANGÉES | U3a.3 / U2.5 : on ne propose plus à la secrétaire une action qui mène à un refus. L'intention (la secrétaire ne peut pas valider hors accord) est conservée et renforcée (zéro requête) |
| `CapturesBlocagesE2E` c03 (partie secrétaire) | dialogue ouvert, « Confirmer », capture du refus | `action-reservee` contient « À faire par le kiné », capture `03b-hors-accord-a-faire-par-le-kine-pour-la-secretaire` (03c supprimée : plus de refus à capturer) | idem |

### 2.3 U2.9 : ordre « Prénom Nom »

| Test | Ancien | Nouveau |
|---|---|---|
| `AgendaE2E` (carte) | `nom + " " + prenom` | `prenom + " " + nom` |
| `PatientsE2E` critère 1 (fiche et liste) | `nom + " Creation"` | `"Creation " + nom` |
| `PatientsE2E` critère 3 | « Ben Salah Exemple », « Simulé Mariem/Tarek », « Témoin Salma/Bilel », « Bouazza Hédi », « تجريبي سلمى » | « Exemple Ben Salah », « Mariem/Tarek Simulé », « Salma/Bilel Témoin », « Hédi Bouazza », « سلمى تجريبي » |
| `PatientsE2E` doublon | fiche = « Fictif Amel » ; `endsWith(" Deux")` | « Amel Fictif » ; `startsWith("Deux ")` |
| `IsolationPatientsE2E` (kiné B, séparation) | « Ben Salah Exemple », « Factice Wafa », « Simulé Yassine » présents ; « Fictif Amel », « Imaginaire Sami », « Témoin Salma » absents | mêmes personnes, ordre « Prénom Nom » (présence ET absence conservées) |

Les recherches (« ben sal », « simule », « Bouàzza »...) et les lectures `contains(p.nom())` ne changent pas (le nom y figure toujours).

### 2.4 Page Objects (additifs, rien de retiré)

`PatientsListePage` : `attendreCharge` attend aussi `patients-cartes` (mobile) ; `nombreLignes` compte lignes OU cartes ; `rechercherSansClic` (libellé flottant à 390 px). `PecAgendaPage` : `actionReservee`, `actionReserveePresente`, `boutonStatutPresent`. `AccesRefusePage` nouveau. Les modifications de lecture de `data-code` (BasePage, etc.) du dev sont conservées telles quelles et ont servi.

### 2.5 Point d'attention du dev : `GardeSeanceFactureeE2E.garde_reouverture_d_une_pec_facturee`

Vert (en passe 1 et en passe 2). `pec-rouvrir` est `aria-disabled` (cliquable pour Selenium) ; le clic a bien affiché `pec-erreur` contenant « facture CNAM » et « avoir ». Aucune adaptation nécessaire.

## 3. Nouveaux e2e à 390 x 844 (`e2e/tests/AgendaFicheMobileE2E.java`, 6 tests, tous verts en passe 1 et en passe 2)

| Test | Critère | Vérifie |
|---|---|---|
| `agenda_vue_jour_une_seule_action_principale` | U2.1, U2.2, U2.3, U2.4, U2.9 | vue Jour par défaut (`aria-pressed`) ; carte : « Prénom Nom », `data-code` PLANIFIE, « Prévue » ; UNE seule action principale (`rdv-action-EFFECTUE-*`, « Marquer comme faite »), les autres (Déplacer, Absent, Annulé) présentes mais sous `autres-actions` (`details` replié) ; hauteur de carte <= 220 px (tenu) ; cible >= 48 px ; pas de défilement horizontal ; le clic principal passe la séance en EFFECTUE et l'action principale devient `rdv-encaisser-*` |
| `seance_facturee_message_de_deblocage_kine` | U3a.2, U3a.10, U3a.11, U2.7 | séance sur facture CNAM, clic « Remettre à planifié » (replié sous « Autres actions », qu'on déplie) : `agenda-erreur-action` DANS la carte, `data-code=SEANCE_FACTUREE`, « Cette séance est sur une facture. », comment non vide, UNE action `deblocage-action`, séance reste EFFECTUE, pas de débordement |
| `seance_facturee_message_de_deblocage_secretaire` | U3a.2 | même `data-code`, `deblocage-comment` contient « Demandez au kiné », AUCUN `deblocage-action`, séance reste EFFECTUE |
| `acces_refuse_secretaire` | U3a.7 | `/parametres` et `/audit` : « Cette partie est réservée au kiné », texte « Demandez au kiné », lien agenda, clic = retour `/agenda`, pas de débordement |
| `fiche_et_liste_prenom_nom_et_separation_des_cabinets` | U2.9, U2.1, ERREUR/ISOLATION | fiche « Prénom Nom » ; liste en CARTES (`patients-cartes`, pas de tableau), recherche en tête ; kiné du cabinet B (2e navigateur 390 px) : voit « Wafa Factice », ne voit ni « Amel Fictif » ni le patient fictif de A, recherche de ce nom = état vide |
| `agenda_etat_vide` | état vide | kiné B, premier jour vide : « Rien de prévu » et « Planifier une série », sans débordement |

Cas d'erreur couverts : message de déblocage (kiné et secrétaire), accès refusé, hors accord secrétaire (`GardeStatutE2E`, API 403). Séparation entre cabinets : le nouveau test mobile, `IsolationPatientsE2E` adapté et toutes les classes d'isolation (A/B) de la suite, vertes.

Pièges mobiles rencontrés (défauts de mes tests, pas de l'application) : le libellé flottant d'un champ vide intercepte le clic à 390 px (saisie sans clic) ; la vue Jour conserve le jour de référence de la vue Semaine, qui dépend du jour d'exécution, d'où une navigation jusqu'au plus proche des trois jours de séance.

## 4. Bugs trouvés

Aucun bug applicatif. Aucune régression : tous les rouges de la passe 1 étaient des attentes devenues fausses par décision de la story (U3a.7).

À signaler au dev/CEO, hors critères :
- La recette du dev (section 5.2) oubliait deux e2e touchés par U3a.7 (`ParametresCabinetE2E` et `PatientsE2E.droits_secretaire_versus_kine`) ; la passe complète les a trouvés. Aucun autre test de secrétaire ne dépend de l'ancien renvoi (recherche textuelle de `startsWith("/agenda")` faite).
- Les testids `acces-refuse*`, `action-reservee` et `autres-actions` sont désormais utilisés par des e2e : à garder stables.
- Entorses à « data-testid uniquement » : le test mobile lit `[data-testid='rdv-ID'] button[data-testid]` hors `autres-actions` par un script JavaScript (comptage de l'action principale) ; l'ouverture de « Autres actions » se fait par un clic sur le `details` (donc son résumé). Aucun sélecteur de classe ou de tag métier.
- Non couvert par e2e : rendu sur téléphone réel, lecteur d'écran, hauteur de carte en vue Semaine à 1366 px (U2.4, cible 200 px NON tenue selon le dev ; aucun e2e ne l'asserte), « Encaisser le reste » et « Remettre la facture » (non affichés, D-120).

## 5. Captures de blocages

Les 12 captures de `CapturesBlocagesE2E` (ignorées par défaut) ont été rejouées avec `-De2e.captures=true -De2e.captures.dir=.run/captures-suia` (images dans `e2e/.run/captures-suia`, PAS dans `docs/`, pour ne rien modifier de versionné). Résultat : 12 comptés, 12 verts, 0 ignoré (17:00 UTC, 3 min 25 s) ; c02 (page « Accès réservé ») et c03 (« À faire par le kiné » pour la secrétaire) adaptés fonctionnent. Les captures n'ont pas été relues visuellement.

## 6. Remise en service pour le téléphone du CEO

Après la suite (17:00 UTC) : nouvelle pile NEUVE (`stack.sh down` puis `up`, base vierge de toute donnée de test, 17:05 UTC) ; mon `ng serve` 4301 ARRÊTÉ ; le `ng serve` http 4200 lancé par `stack.sh` arrêté et remplacé par `ng serve --proxy-config proxy.conf.json --host 0.0.0.0 --allowed-hosts true --ssl --port 4200` lancé depuis `frontend/` (journal `e2e/.run/front-https.log`).

Vérifié par curl à 17:07 UTC : `https://localhost:4200/` 200 ; `https://localhost:4200/api/v1/config` 200 ; `http://localhost:8080/api/v1/config` : `{"environnement":"DEMO","donneesFictives":true}`. PG `kine-e2e-pg` sur 56432 en service. Conteneurs n8n et job-ops non touchés (toujours « Up »). Les e2e ne peuvent plus viser ce serveur https (certificat auto-signé) : pour rejouer, repasser par un `ng serve` http sur un autre port.
