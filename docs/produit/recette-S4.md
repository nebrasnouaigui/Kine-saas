# Recette S4 : PEC (prise en charge CNAM), autorisées, faites, restantes

Date : 2026-11-21. Testeur : agent QA e2e. Branche `story/s4-prise-en-charge` (code non commité). Périmètre : critères 1 à 20 de S4 dans `docs/produit/stories.md`, plan `docs/architecture/plan-S4-prise-en-charge.md` v0.3 (sections 5 « démo » et 7 « e2e »).
Données : jeu de démonstration FICTIF (cabinet A : PEC E1 à E9 sur P01 à P18 ; cabinet B : B01 à B03) et patients créés par les tests (noms inventés `Zz<hex>`, e-mails `@example.test`, n° d'assuré générés `99xxxxxx`). Aucune donnée réelle. Années prises à l'horloge (`PecApi.annee()`), dates calculées au fuseau Africa/Tunis (`AgendaApi`), n° d'ordre de PEC uniques par exécution ; seule exception : le code de démo `99/2026/0001` et `13/2026/0001` etc. lus tels que posés par `PecDemo` (année 2026 en dur côté démo).
Artefacts testés : jar reconstruit (`mvn -q package -DskipTests` dans `backend/`) et front servi par `ng serve` depuis les sources actuelles (configuration par défaut, proxy `/api`), pas d'ancien artefact.

## 1. Résultat

Pile réelle (`stack.sh up` : PostgreSQL 16 Docker port 56432, back profil demo, `ng serve`), Chrome 157 headless, Selenium 4.52. Commande : `cd e2e && mvn test -De2e.db=jdbc:postgresql://localhost:56432/kine`.

- **Suite complète (S1 + S2 + S3 + S4), pile NEUVE après les correctifs de la revue S4 (jar reconstruit, base neuve, migration V4 modifiée) : 146 tests, 143 verts, 0 rouge, 3 ignorés** (RTL arabe S2, S3, S4), BUILD SUCCESS, 23 min 30 s.
- **BUG-1 est CORRIGÉ** : `PecE2E.critere11_corriger_le_numero_apres_un_doublon_permet_d_enregistrer` est vert. Aucun bug ouvert.
- Les 103 tests S1 à S3 sont verts. `AgendaE2E.critere12_et_15_...` (S3-15) est adapté à S4 (4.3) et durci : pour P08, aucune ligne `pec-ligne-*` et `pec-aucune` présent. Le PUT /pec étant un remplacement complet, `PecApi.remplacement` est utilisé par `IsolationPecE2E` et `PecConfirmationE2E`.
- S4 : 43 tests (`PecE2E` 13, `PecSuiviE2E` 9, `PecConfirmationE2E` 6, `RattachementRetroactifE2E` 4, `PecAgendaE2E` 3, `IsolationPecE2E` 6, `PecRtlE2E` 2 dont 1 ignoré).
- Historique : la première version de la suite (avant correctifs) avait 1 rouge, le BUG-1 ci-dessous.

## 2. Résultats par critère

| Critère | Résultat | Test(s) |
|---|---|---|
| S4-1 créer une PEC : BROUILLON, 0 autorisée, 0 faite, « accord en attente » | OK | `PecE2E.critere1_...` (P12 : bureau « ben », prescrites 10, tarif 11,500 DT : cycle « Brouillon », accord « Accord en attente », autorisées 0, faites 0, restantes « en attente de l'accord »), `PecSuiviE2E.critere2_...`. NB : l'exemple du critère, `99/2026/0001`, est déjà le code de la PEC de démo E6 ; les tests utilisent des codes `13/<année>/<n° unique>` et un test dédié pour le bureau 99. |
| S4-2 accord réduit : 10 prescrites, 8 autorisées : REDUITE, restantes 8, prescrite 10 conservée | OK | `PecSuiviE2E.critere2_accord_reduit` (écran puis API : `REDUITE`, `nbAutorisees` 8, `nbPrescrites` 10, cycle toujours BROUILLON). Cas d'erreur : `erreur_accord_sans_nombre_valide` (0 et 250 refusés à l'écran, dialogue ouvert, rien enregistré ; API 400) |
| S4-3 3 EFFECTUE : faites 3, restantes = autorisées - faites | OK | `PecSuiviE2E.critere3_et_4_...` (données fraîches, fiche et détail) et `critere3_a_7_donnees_de_demo` (E1 : 3 / 4 / 5 / 1 lus à l'écran) |
| S4-4 faites 3, planifiées 4, restantes 5, à planifier 1 | OK | idem (8 autorisées, série de 7 : 3 EFFECTUE + 4 PLANIFIE : 3 / 4 / 5 / 1, sans alerte) |
| S4-5 restantes <= 2 : alerte visible (agenda et fiche) | OK | `critere5_et_6_...` (pastille de la carte en alerte à « 2 rest. », fiche « 0 séance restante »), `PecAgendaE2E.pastille_pec_dans_l_agenda` (E2 : « 2 rest. », classe `alerte`), `critere3_a_7_...` (E2 alerte dans la fiche). Libellé affiché : « N séance(s) restante(s) » (voir OBS-1) |
| S4-6 restantes = 0 : la séance suivante demande la confirmation « hors accord » ; confirmée : HORS_ACCORD, exclue | OK | `critere5_et_6_...` : dialogue « Séance hors accord » ; Annuler : séance toujours PLANIFIE, compteurs inchangés ; Confirmer : badge `rdv-hors-accord`, `horsAccord` 1, faites 3 (la séance hors accord n'entre pas dans « faites », voir OBS-2). API : sans confirmation 409 `HORS_ACCORD_CONFIRMATION_REQUISE`, rien enregistré (`critere6_api_refus_sans_confirmation`). Démo E3 : 1 hors accord |
| S4-7 EFFECTUE sous accord EN_ATTENTE : comptée et « sans accord » | OK | `critere7_seance_effectuee_sans_accord` (aucune confirmation demandée, carte « sans accord », fiche « 1 séance faite sans accord », faites 1 ; le signal disparaît dès l'accord), démo E4 |
| S4-8 EFFECTUE corrigé en ABSENT : compteurs recalculés et audité | OK | `critere8_correction_effectue_vers_absent` (faites 1 puis 0, restantes 6, 2 lignes `UPDATE_RDV` ajoutées au journal du patient) |
| S4-9 deux PEC du même patient : compteurs et n° propres | OK | `PecE2E.critere9_deux_pec_sans_melange` (démo P07 : E5 et E6, bureaux « 85 (Tunis 3) » et « 99 (bureau inconnu) », compteurs distincts, n° d'assuré différents) |
| S4-10 pré-saisie du n° et de la qualité, modifiables, chiffrés, fiche inchangée | OK | `critere1_...` (P12 : racine pré-remplie, « Assuré lui-même » suggéré, champs modifiables ; `numero_affiliation_chiffre` de la fiche identique avant et après), `critere10_pre_saisie_ayant_droit_et_sans_affiliation` (P02 : racine pré-remplie, aucune qualité ; P11 : champs vides). Le chiffrement au repos de la PEC elle-même n'est pas lu en SQL par l'e2e (vérifié côté back, `DonneesDemoPecTest`) |
| S4-11 code en double dans le cabinet : refusé, message par champ | OK (BUG-1 corrigé après la revue) | `critere11_code_en_double_...` (message « Ce code de PEC existe déjà » sous bureau, année ET n° d'ordre, on reste sur le formulaire, aucune PEC créée), `critere11_corriger_le_numero_...` vert après correction de BUG-1 ; unicité par cabinet : `IsolationPecE2E.le_code_de_pec_est_unique_par_cabinet` |
| S4-12 confirmer : CONFIRMEE, accord inchangé, cycle CNAM vide, champs figés | OK | `PecConfirmationE2E` : `critere12_confirmer_sans_accord_recu` (accord reste « en attente », autorisées 0) ; `..._si_champs_manquants` (PEC_INCOMPLETE : message et champs `affiliationRacine`, `affiliationCle`, `tarifCnamMillimes`, formulaire de modification puis confirmation) ; `..._pec_refusee_non_confirmable` (pas de bouton, message, API 409 `PEC_REFUSEE`) ; `..._reouverture_auditee` (BROUILLON, 2 lignes `UPDATE_PEC`) ; `..._champs_figes_...` (écran : n° d'ordre, année, prescrites, tarif, n° d'assuré, nom, qualité désactivés, fréquence et référence modifiables ; API 409 `PEC_FIGEE` avec la liste des champs ; l'accord reste enregistrable après confirmation, conformément au plan) |
| S4-13 patient sans consentement : avertissement non bloquant avec lien vers la fiche | OK | `critere13_bandeau_consentement_non_bloquant` (P03 : bandeau, lien vers `/patients/<id>` ; PEC créée quand même ; le bandeau reste sur la PEC) |
| S4-14 responsable : un seul kiné : automatique ; plusieurs : obligatoire (secrétaire) | PARTIEL : un seul kiné OK ; plusieurs kinés NON TESTABLE (un seul KINE dans la démo, S1c non livrée) | `critere14_responsable_automatique` (responsable = le kiné, aucun sélecteur ; responsable d'un autre cabinet refusé 400 à 404) |
| S4-15 lecture et modification auditées, n° d'assuré jamais dans les journaux | OK | `critere1_...` (`CREATE_PEC` +1 et `READ_PEC` ajoutés pour le patient ; `audit_log.details` de `CREATE_PEC` et `READ_PEC` ne contiennent pas la racine pré-saisie), réouverture et correction de statut auditées |
| S4-16 patient sans PEC : ni compteur ni alerte ni erreur, « Créer une PEC » dispo | OK | `critere16_patient_hors_cnam_sans_pec` (P10, P11, P13 : « aucune PEC », bouton présent, aucun compteur ni alerte, le formulaire s'ouvre), `PecAgendaE2E.critere16_patient_hors_cnam_dans_l_agenda` (P08 : aucune pastille ni signal dans sa carte) |
| S4-17 DEPOSEE et REMBOURSEE impossibles depuis S4 | OK | `critere17_deposee_remboursee_impossibles_depuis_s4` (aucun endpoint `/deposee`, `/remboursee` : 404 ou 405 ; un PUT avec `statutCycle` laisse la PEC CONFIRMEE ; aucune action à l'écran) |
| S4-18 bureau choisi dans la liste ; « 13 (Ben Arous) » ; code inconnu : avertissement non bloquant ; bureau désactivé | OK sauf le bureau désactivé (NON TESTABLE) | `critere1_...` (« ben » propose « 13 – Ben Arous », la PEC affiche « 13 (Ben Arous) »), `critere18_recherche_de_bureau_insensible_casse_et_accents` (« BEN », « 13 », « beja » trouve « Béja », « BÉJA » filtre), `critere18_bureau_inconnu_...` (99 : avertissement « liste non officielle » dans le formulaire ET sur la PEC, enregistrée et confirmable, pas de nom), `critere18_referentiel_de_57_bureaux_...` (57 bureaux, identiques pour A et B, lecture seule : POST, PUT, PATCH, DELETE refusés). Bureau désactivé : aucun bureau inactif dans les données servies, test d'intégration du back seulement |
| S4-19 séances rétroactives | OK | `RattachementRetroactifE2E` (4 tests, voir 3) |
| S4-20 qualité : liste, facultatif, suggestion | OK | `PecE2E.critere20_liste_qualite_facultative` (options exactes « Non précisée », « Assuré lui-même », « Conjoint(e) », « Autre » ; « Conjoint(e) » affichée sur la PEC ; création sans qualité acceptée) ; suggestion : assuré principal oui (P12), ayant droit non (P02) |

Autres vérifications, toutes vertes :
- Pastille de l'agenda (`PecAgendaE2E`) : code et restantes (E1 « 5 rest. », E2 « 2 rest. » en alerte, E4 « sans accord »), pastille qui apparaît au rattachement et disparaît au détachement, sans toucher la carte d'un autre patient.
- Accord tardif inférieur aux séances déjà faites : 4 faites puis accord de 2 : « 2 séances faites au-delà de l'accord » (`pec-depassement`), restantes 0, alerte (`accord_tardif_inferieur_...`).
- Cas d'erreur : formulaire vide refusé par champ sans appel (`erreur_formulaire_incomplet_refuse`), tarif 0 refusé, accord hors bornes refusé, confirmation PEC incomplète, PEC refusée.
- RTL : l'arabe est masqué (`arabeActif = false`), `PecRtlE2E` constate l'état actuel (français, `dir=ltr`, aucun débordement horizontal sur la PEC et sur la fiche) ; le test arabe est prêt mais IGNORÉ, comme en S2 et S3.

## 3. S4-19 (rattachement rétroactif) en détail

- Série de 3 séances déjà EFFECTUE sans PEC, PEC créée après coup (accord EN_ATTENTE) : « Rattacher une série » liste la série (« 3 séance(s), 3 faite(s), 3 sans PEC »), rattachement : faites 3, signal « 3 séances faites sans accord », AUCUNE séance hors accord (`horsAccord` faux sur chaque rendez-vous), aucun dépassement. Accord de 8 : restantes 5. Détacher un rendez-vous depuis l'agenda : faites 2, restantes 6, action auditée.
- Vrai dépassement : 3 séances faites rattachées à une PEC de 2 autorisées : la confirmation « hors accord » est demandée (« 1 séance »), Annuler ne rattache rien (faites 0), Confirmer : 1 séance hors accord, faites 2, restantes 0.
- Rendez-vous par rendez-vous, depuis l'agenda : « Rattacher à une PEC », choix de la PEC, pastille avec le code ; « Détacher » : pastille retirée, compteurs recalculés.
- **Démo E9** (P09, série SA7 déjà faite, exécutée sur pile NEUVE) : E9 à 0 faite ; « Rattacher une série » : 2 faites « sans accord », aucune hors accord ; accord de 4 : restantes 2 et alerte ; détachement d'un rendez-vous : faites 1. Ce test modifie la démo : il n'est rejouable que sur une pile neuve (sinon ignoré par `Assumptions`, avec la raison). P09 sort bien des patients hors CNAM : aucun test existant ne le supposait (seul S3-15 utilisait P08).

## 4. Anomalies

### 4.1 BUG-1 (moyen, critère S4-11) : CORRIGÉ, test vert. Constat initial : après un refus « code déjà utilisé », corriger le seul n° d'ordre ne permet pas de réenregistrer
- Étapes : kiné connecté ; une PEC existe au code `13/<année>/<n>` ; ouvrir `/patients/<un autre patient>/pec/nouveau` ; choisir le bureau 13 (laisser l'année), saisir le même n° d'ordre `<n>` et 5 séances, cliquer « Enregistrer ». Le formulaire affiche « Ce code de PEC existe déjà » sous bureau, année et n° d'ordre (correct). Saisir alors un n° d'ordre libre et cliquer de nouveau « Enregistrer ».
- Attendu : la PEC est enregistrée (le code n'est plus en double).
- Obtenu : rien ne se passe (aucun appel, aucune PEC créée), les messages restent affichés sous le bureau et l'année ; le formulaire reste invalide tant que l'utilisateur ne retouche pas AUSSI le bureau et l'année.
- Cause probable (lecture du code `pec-formulaire.component.ts`, `surErreur`) : l'erreur serveur est posée par `setErrors({serveur: ...})` sur les trois contrôles `bureauCnam`, `annee` et `numeroOrdre` ; Angular n'efface l'erreur d'un contrôle que lorsque SA valeur change, donc les deux autres contrôles gardent l'erreur et `form.invalid` bloque `enregistrer()`.
- Piste : effacer l'erreur `serveur` des trois contrôles dès que l'un des trois change (ou ne marquer l'erreur que sur le n° d'ordre).
- Impact : l'utilisateur ne comprend pas pourquoi « Enregistrer » ne fait rien ; contournement : retoucher le bureau et l'année. Test : `PecE2E.critere11_corriger_le_numero_apres_un_doublon_permet_d_enregistrer` (vert depuis la correction).

### 4.2 Observations (pas des bugs)
- OBS-1 : l'alerte s'affiche « N séance(s) restante(s) » (et « 0 séance restante : toute nouvelle séance sera hors accord »), alors que le critère S4-5 cite « 2 séances restantes ». Le sens est conforme ; le « (s) » est un libellé à arrêter avec le PO.
- OBS-2 : une séance marquée hors accord n'est PAS comptée dans « faites » (E3 : faites 6, hors accord 1 ; notre cas : faites 3, hors accord 1), donc `depassement` (faites au-delà des autorisées) ne devient non nul que si l'accord est enregistré APRÈS les séances avec moins d'autorisées que de faites (accord tardif). Cohérent avec « exclue du montant dû », mais le critère S4-6 ne précise pas ce choix : à confirmer avec le PO.
- OBS-3 : au premier essai, Selenium n'a pas pu cliquer le champ « Séances prescrites » du formulaire (« le libellé flottant intercepterait le clic »). Un utilisateur à la souris focalise le champ en cliquant le libellé (association `for`), donc pas de blocage constaté ; les tests saisissent désormais sans clic préalable. À surveiller si un utilisateur signale un champ qui « ne réagit pas ».
- OBS-4 : la route directe `/patients/<id>/pec/nouveau` et `/pec/<id>/modifier` est refusée à la secrétaire par la garde de permission (formulaire jamais affiché) ; l'API répond 403 à toutes ses écritures sur les PEC. Le bouton « Rattacher à une PEC » de l'agenda n'a pas été testé avec la secrétaire (la permission d'API demande `AGENDA_ECRIRE` et `PRISE_EN_CHARGE_LIRE`) : à décider avec le PO si la secrétaire doit pouvoir rattacher.

### 4.3 Écart de test S3 corrigé (hors application)
`AgendaE2E.critere12_et_15_...` (S3-15, P08 hors CNAM) comptait tout élément `data-testid` contenant « pec » et le texte « pec » dans l'agenda : avec S4, la démo contient des PEC d'autres patients, le bloc « Prises en charge » existe sur la fiche et l'action « Rattacher à une PEC » existe sur les cartes. Contrôles désormais limités aux cartes de P08 (aucun élément PEC, signal ni « restante » dans la carte) et, sur la fiche, à l'absence de compteur, d'alerte et de dépassement. Aucun code applicatif modifié.

## 5. Séparation entre cabinets et droits (tous verts, `IsolationPecE2E`)

- Écran : le kiné du cabinet B ouvre `/pec/<id de A>` : « introuvable », ni le code ni le patient de A dans la page ; idem fiche du patient de A, formulaire de création pour un patient de A et formulaire de modification.
- API : B reçoit 404 sur lecture, pré-saisie, création pour un patient de A, modification, accord, confirmation, réouverture, rattachement de série et rattachement d'un rendez-vous de A ; la liste de B (avec ou sans `patientId`) ne contient rien de A ; la PEC de A est intacte (même version, mêmes valeurs) ; A ne voit pas les PEC de B.
- Le même code de PEC existe dans les deux cabinets (unicité par cabinet, B reçoit 201 sans fuite) et un doublon dans B est refusé (`CODE_PEC_DEJA_UTILISE`).
- Le kiné de B voit ses PEC dans la fiche de son patient (bureau « 13 (Ben Arous) ») et aucun code de PEC de A dans son agenda.
- Secrétaire (lecture seule) : API 200 sur lecture (bureau avec son nom), 403 sur création, modification, accord, confirmation, réouverture et rattachement, PEC intacte ; écran : bureau « 13 (Ben Arous) » dans la fiche et le détail, compteurs lisibles, aucune action (accord, confirmer, rouvrir, modifier, rattacher) ni « Créer une PEC » ; routes de formulaire refusées.

## 6. Ce qui n'est pas testable ou pas testé

- S4-14 (plusieurs kinés, responsable obligatoire pour la secrétaire, défaut = kiné connecté) : un seul KINE dans la démo (dépend de S1c).
- S4-18, bureau désactivé : aucune donnée de ce type servie (couvert par le test d'intégration du back).
- Chiffrement au repos du n° d'assuré de la PEC et absence dans les logs applicatifs : non lus par l'e2e (seul le journal d'audit est vérifié) ; relèvent des tests du back.
- Arabe et RTL : masqués, test prêt et ignoré.
- Concurrence (verrous, ordre praticien puis PEC) : couverte par les tests du back (plan, test 39), pas par l'e2e.
- Régularisation d'un paiement déjà encaissé lors du rattachement (S6a-12) : hors S4.
- BUG-1 de la recette S3 (création simultanée, 500 au lieu de 409) : intermittent ; verts dans les deux exécutions complètes de cette recette, non corrigé à ma connaissance.

## 7. Rejouabilité et nettoyage

Les rendez-vous créés par les tests sont annulés en fin de test ; les PEC ne se suppriment pas (aucun DELETE) : elles restent en base, avec un n° d'ordre unique par exécution. Seul `critere19_demo_e9_...` n'est pas rejouable sur la même pile. Pile arrêtée à la fin (`stack.sh down`) : ports 8080, 4200 et 56432 libres, conteneur `kine-e2e-pg` supprimé.
