# Recette S1 : connexion sécurisée, rôles, journal d'audit

Date : 2026-11-15. Testeur : agent QA e2e. Périmètre : critères 1 à 7 et 10 (partie sans patient) de `docs/produit/stories.md`. Critères 8 et 9 : hors périmètre (exigent S2).
Données : uniquement les comptes fictifs du profil demo et un second cabinet fictif créé par la commande d'onboarding (e-mails `@example.test`). Aucune donnée réelle.

## 1. Résultat réel de la commande de test

Commande : `cd e2e && mvn test` (pile lancée par `bash e2e/scripts/stack.sh up`).

```
Tests run: 38, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Détail par classe : ConnexionE2E 7, IsolationCabinetsE2E 3, JournalAuditE2E 6, SecretaireE2E 8, SessionCsrfE2E 6, StockageSecuriteE2E 6, VerrouillageE2E 2.

Historique honnête des exécutions (aucun échec n'a été masqué) :
- Exécution 1 sur base neuve : 36 tests, 28 verts, 8 échecs (1 failure, 7 erreurs), tous dus à MON code de test (nav vide donc « invisible » pour la secrétaire, overlay du mat-select, nœud DOM périmé, nom de secrétaire en collision avec celui du cabinet B). Corrigés dans les Page Objects et les tests, aucun défaut de l'application.
- Exécution sur base neuve avec 38 tests : 36 verts, 2 échecs de test instables (comparaison de lignes de journal au même horodatage à la seconde ; StaleElementReference). Corrigés.
- Exécution finale (même base, tests rejouables) : 38 sur 38 verts.
Les tests ont été exécutés contre la pile réelle : aucun mock, `ng serve` sans la configuration mock.

Environnement : Windows 10, Chrome 157 headless, Selenium 4.52, JUnit 5.11, Java 21, Docker Desktop 29.9, PostgreSQL 16, back = jar existant `backend/target/kine-backend-0.1.0-SNAPSHOT.jar` (non reconstruit).

## 2. Comment tout relancer

Voir `e2e/README.md`. En bref, depuis la racine :

```
bash e2e/scripts/stack.sh up      # PostgreSQL 16 (Docker, port 55432) + back profil demo (:8080) + cabinet B par onboarding + ng serve --proxy-config proxy.conf.json (127.0.0.1:4200)
cd e2e && mvn test
bash e2e/scripts/stack.sh down
```

## 3. Critères d'acceptation

Légende : PASSÉ, ÉCHOUÉ, NON TESTABLE, PARTIEL.

| # | Critère | Verdict | Tests (classe, méthode) et preuves |
|---|---------|---------|------------------------------------|
| 1 | Connexion valide, session à durée limitée, LOGIN au journal | PASSÉ | `ConnexionE2E.critere1_connexion_valide_session_limitee_et_LOGIN_journalise` : accueil affiché, menus Utilisateurs et Journal présents pour le kiné, +1 ligne LOGIN en base, `spring_session.max_inactive_interval` = 1800 s. Erreurs : `critere1_erreur_mauvais_mot_de_passe` (message, pas de cookie SESSION, LOGIN_ECHEC +1), `critere1_message_identique_email_inconnu_et_mauvais_mot_de_passe` (texte UI identique ; API 401 au corps strictement identique). |
| 2 | 5 mauvais mots de passe : verrou temporaire, chaque échec journalisé | PASSÉ | `VerrouillageE2E.critere2_cinq_echecs_verrouillent_le_compte_et_chaque_echec_est_journalise` : 5 LOGIN_ECHEC + 1 COMPTE_VERROUILLE, `verrouilleJusqua` entre 10 et 16 min, la 6e tentative avec le BON mot de passe est refusée avec le même message (6e LOGIN_ECHEC journalisée), pas de session. `critere2_le_kine_deverrouille_le_compte` : l'écran Utilisateurs affiche « verrouillé », le bouton Déverrouiller fonctionne, la secrétaire se reconnecte. |
| 3 | Le kiné crée une SECRETAIRE ; elle se connecte, ne voit ni utilisateurs ni journal | PASSÉ | `SecretaireE2E.critere3_creation_secretaire_connexion_et_menus_absents` (création par l'écran, première connexion avec mot de passe temporaire = redirection forcée vers le changement, aucun menu avant changement, puis menus Utilisateurs et Journal absents, accès direct par URL renvoyé à l'accueil). `critere3_api_403_pour_la_secretaire_et_mot_de_passe_a_changer` : 403 `MOT_DE_PASSE_A_CHANGER` avant changement, puis 403 `ACCES_REFUSE` sur `GET /utilisateurs`, `POST /utilisateurs`, `GET /audit-logs`. Cas d'erreur : e-mail déjà utilisé (409, message, dialogue conservé), mot de passe court (400), nom contenant du HTML rendu comme texte. Désactivation : `desactivation_invalide_la_session_de_la_secretaire` (second navigateur) et `desactivation_api_session_existante_401`. |
| 4 | Utilisateur du cabinet A visant une ressource du cabinet B : 404/403, rien divulgué | PASSÉ (sur utilisateur et journal ; pas de patients avant S2) | `IsolationCabinetsE2E.critere4_ressource_d_un_autre_cabinet_404_sans_fuite` (PATCH sur un utilisateur de l'autre cabinet : 404 dans les deux sens, même code que pour un identifiant inexistant donc pas d'oracle d'existence, le compte visé est intact, listes disjointes). `critere4_journal_audit_isole_par_cabinet` (total vu par chaque cabinet = total en base de ce cabinet ; filtrer le journal de B par un identifiant utilisateur de A renvoie 0 ligne). `critere4_ecrans_du_cabinet_b_sans_donnees_du_cabinet_a` (écrans Utilisateurs et Journal du kiné B). **L'isolation des patients n'est pas testable avant S2** : à ajouter aux e2e de S2. |
| 5 | Sans jeton valide ou session expirée : 401 et redirection vers la connexion | PASSÉ | `SessionCsrfE2E.critere5_sans_session_401_et_redirection_vers_la_connexion` (401 `application/problem+json` code `NON_AUTHENTIFIE` sur 3 routes ; `/`, `/utilisateurs`, `/audit` redirigent vers `/connexion`). `critere5_session_expiree_par_inactivite_redirige_vers_la_connexion` (session vieillie en base de 2 h, clic sur un menu, 401, redirection, rechargement reste sur la connexion, rejeu du cookie = 401). `critere5_duree_absolue_de_session_depassee` (création il y a 13 h : 401 et redirection). |
| 6 | Mots de passe hachés ; connexion en HTTPS uniquement | PARTIEL | PASSÉ : `StockageSecuriteE2E.critere6_mots_de_passe_haches_en_base` (4 comptes, préfixe `{bcrypt}$2`, aucun clair, sels distincts pour un même mot de passe), `critere6_aucun_secret_dans_les_reponses_api`, `critere6_cookie_secure_et_limite_https` (cookie SESSION `Secure`). **NON TESTABLE en local : « HTTPS uniquement »** : TLS, redirection HTTP vers HTTPS et HSTS sont portés par Caddy, absent de la pile de test. Constat : le back répond en HTTP clair sur :8080 et ne renvoie pas `Strict-Transport-Security` en HTTP (Spring ne l'émet que sur requête sécurisée). À vérifier derrière Caddy (voir recommandations). |
| 7 | Journal : utilisateur, action, ressource, horodatage, filtrable par date | PASSÉ | `JournalAuditE2E.critere7_colonnes_utilisateur_action_ressource_horodatage` (tri décroissant), `critere7_filtre_par_date` (UI et API ; bornes inclusives ; date invalide : 400), `critere7_filtre_par_action` (UI, API, filtre par utilisateur ; action inconnue : 400), `critere7_pagination` (20 lignes par page, page suivante, `size` > 100 ou `page` < 0 : 400). |
| 8 | Nom du patient dans le journal | NON TESTABLE (exige S2, exclu par consigne) | - |
| 9 | Aucun nom de patient en base ; nom résolu à la lecture ; patient introuvable | NON TESTABLE (exige S2) | Seul constat possible aujourd'hui : `StockageSecuriteE2E.journal_en_ajout_seul_et_sans_colonne_de_nom` vérifie qu'`audit_log` n'a aucune colonne de nom. |
| 10 | Secrétaire : 403 sur l'API du journal, aucun nom divulgué ; consultation du journal auditée | PASSÉ (partie sans patient) | `JournalAuditE2E.critere10_secretaire_403_et_consultation_du_journal_auditee` : 403 `ACCES_REFUSE` sans aucun champ du journal dans le corps ; l'ouverture du journal par le kiné ajoute exactement une ligne READ_AUDIT en base et elle apparaît dans le journal. La non-divulgation d'un nom de patient reste à rejouer avec S2. |

Scénario de démo de la story : `JournalAuditE2E.demo_s1_de_bout_en_bout` PASSÉ (création de la secrétaire, changement du mot de passe, ses menus limités, retour du kiné, journal avec création, connexion et déconnexion).

## 4. Points de vigilance prioritaires demandés

1. **CSRF réel front/back : OK.** Après `GET /config` puis `GET /auth/me` (401) le cookie `XSRF-TOKEN` est posé ; une écriture (POST création d'utilisateur, PUT changement de mot de passe) avec cookie et en-tête `X-XSRF-TOKEN` passe (201, 204), aussi bien par l'API que par les écrans (`SessionCsrfE2E.csrf_*`). Sans en-tête ou avec un faux jeton : 403 `CSRF_INVALIDE` (y compris `POST /auth/logout`), la session survit. Le login est bien exempté (200 sans cookie ni en-tête). Dans le navigateur le cookie existe avant la connexion.
2. **Attributs des cookies tels que servis : OK.** Lus en brut sur Tomcat (:8080) et via le proxy (:4200) puis côté navigateur (Selenium) : `SESSION` = `Path=/; Secure; HttpOnly; SameSite=Strict`, non lisible par `document.cookie` ; `XSRF-TOKEN` = `Path=/; Secure; SameSite=Strict`, sans HttpOnly (voulu : le front le lit), lisible. Limite de test : Chrome accepte les cookies `Secure` sur `http://localhost` ; ce n'est pas la preuve que le site fonctionne en HTTPS réel (Caddy non testé).
3. **Flux : OK** (connexion réussie et échouée, message identique, verrouillage, mot de passe temporaire avec redirection et 403 `MOT_DE_PASSE_A_CHANGER`, déconnexion avec LOGOUT et session supprimée en base, expiration, secrétaire sans menus et 403, création, désactivation qui invalide la session, journal filtres et pagination, isolation de deux cabinets, bandeau « DONNÉES FICTIVES » sur la page de connexion).
4. **Critère 6 HTTPS** : voir tableau (partiel).

Contrôles complémentaires passés : en-têtes de sécurité du back (CSP, X-Frame-Options DENY, nosniff, Referrer-Policy no-referrer, Cache-Control no-store sur /config) ; `actuator` hors `health`, `/v3/api-docs` et `/swagger-ui.html` répondent 401 à un anonyme ; le rôle applicatif ne peut pas `UPDATE` `audit_log` (SQLState 42501) ; politique de mot de passe (trop court, égal à l'e-mail, ancien mot de passe erroné) refusée.

## 5. Bugs trouvés

Aucun défaut bloquant ni majeur dans S1. Écarts mineurs et constats, par ordre d'importance :

**B1 (mineur, sécurité faible, connu de l'architecte) : l'ancien mot de passe erroné au changement de mot de passe ne compte pas dans le verrouillage.**
Reproduction : se connecter (session valide), répéter `PUT /api/v1/auth/mot-de-passe` avec `{"ancien":"faux","nouveau":"<12 caractères>"}` : réponse 400 `MOT_DE_PASSE_INCORRECT` autant de fois qu'on veut, sans verrou (aucune ligne d audit d échec vérifiée en base : à confirmer). Nécessite une session valide, donc risque faible. Voir plan S1 addendum D.

**B2 (mineur, validation) : `GET /api/v1/audit-logs?from=2026-12-01&to=2026-11-01` (début après la fin) répond 200 avec une page vide au lieu de 400.**
Reproduction : kiné connecté, appel ci-dessus. Le contrat v0.2 ne le précise pas ; à trancher (400 `VALIDATION_ERROR` conseillé).

**B3 (mineur, exploitation) : la commande d'onboarding ne démarre pas si le back tourne déjà.**
Reproduction : back lancé sur :8080, puis `java -jar kine-backend.jar --spring.profiles.active=onboarding --cabinet.nom=... --kine.email=... --kine.nom=... --kine.prenom=...` : « Web server failed to start. Port 8080 was already in use. » Contournement utilisé : `--server.port=0`. Le profil `onboarding` ne devrait pas démarrer de serveur web (`spring.main.web-application-type=none`). Le README de la racine ne le dit pas.

**B4 (mineur, exploitation) : sortie de l'onboarding avec accents corrompus sur la console Windows** (`kin� cr��s`), le mot de passe temporaire reste lisible. Cosmétique.

**B5 (information, non-bug) : HSTS absent en HTTP local.** Voir critère 6.

Constats de testabilité (correctif suggéré côté front, non appliqué car hors de mon périmètre) :
- Les `mat-option` du filtre « Action » du journal et les boutons de pagination n'ont pas de `data-testid` ; les Page Objects utilisent une exception documentée (`//mat-option[...]` et classes `mat-mdc-paginator-*` dans le scope `audit-paginator`). Ajouter par exemple `[attr.data-testid]="'audit-action-' + a"`.
- Le `README.md` de la racine indique encore `frontend/` « à venir » et ne documente pas le lancement du front ni de l'e2e.
- `ng serve` n'écoute que sur `::1` sur cette machine : un client Java en `localhost` échoue ; `stack.sh` lance donc `--host 127.0.0.1`.

## 6. Limites de la recette

- Critères 8 et 9, isolation des patients, non-divulgation de noms de patients : attendent S2.
- HTTPS (TLS, redirection HTTP vers HTTPS, HSTS), limitation de débit de connexion (429) : portés par Caddy, non lancé (le module de limitation est de toute façon commenté dans le Caddyfile).
- IP d'audit : en local elle vaut l'adresse de loopback (le proxy de `ng serve` n'ajoute pas d'en-tête de transfert) ; la lecture de l'IP réelle derrière Caddy (`forward-headers-strategy: native`) n'est pas vérifiée.
- Pas de test d'arabe/RTL (hors S1), pas de test de charge, pas d'e2e multi-navigateurs (Chrome seul), pas de MFA (S1b).
- Les temps de session réels (30 min d'inactivité, 12 h absolues) sont simulés en vieillissant la ligne `spring_session` en base (seul accès SQL en écriture des tests) ; la durée configurée est vérifiée en lecture (1800 s).
- Pas de capture d'écran. Pas de rapport de couverture.

## 7. Recommandations

1. Ajouter une recette « derrière Caddy » (pile Compose complète avec le front compilé) pour clore le critère 6 : redirection 80 vers 443, HSTS, cookie Secure en vrai HTTPS, IP d'audit.
2. Rejouer cette suite avec S2 : isolation des patients entre A et B (404), critères 8, 9 et 10 complets.
3. Traiter B2 et B3 (petits correctifs) et décider B1 avec le CEO.
4. Ajouter les `data-testid` manquants (voir 5) pour supprimer l'exception aux sélecteurs.
5. Brancher `mvn test` du module `e2e` dans la CI après le démarrage de la pile.

## 8. Fichiers produits

- `e2e/pom.xml`, `e2e/README.md`, `e2e/scripts/stack.sh`, `e2e/.gitignore`
- `e2e/pages/` : BasePage, ConnexionPage, ShellPage, ChangerMotDePassePage, UtilisateursPage, AuditPage
- `e2e/support/` : Config, ApiClient, Db, Fixtures, E2EBase
- `e2e/tests/` : ConnexionE2E, VerrouillageE2E, SecretaireE2E, IsolationCabinetsE2E, SessionCsrfE2E, StockageSecuriteE2E, JournalAuditE2E

Aucun fichier de `backend/` ni de `frontend/` n'a été modifié.

---

## 9. Re-recette après revue

Date : 2026-11-15. Code testé : back et front RECONSTRUITS après les corrections de `docs/produit/revue-S1.md` (`mvn -DskipTests package`, `ng build`), pile relancée à neuf (`stack.sh down` puis `up`, base neuve). Aucune donnée réelle. Aucun fichier de `backend/` ni de `frontend/` modifié.

### 9.1 Résultat réel

Commande : `cd e2e && mvn test`.

```
Tests run: 48, Failures: 2, Errors: 0, Skipped: 0
BUILD FAILURE
```

- Les 38 tests d'origine passent tous, SANS adaptation : aucun Page Object ne référençait les `data-testid` de langue retirés (`langue-ar`, `langue-fr`, `langue-bascule`). Seule la pile a changé : `stack.sh` n'utilise plus `--server.port=0` pour l'onboarding (ce qui vérifie B-3) ; `KINE_DEMO_MOT_DE_PASSE`, `DATA_KEY_V1` et `BIDX_KEY_V1` ont des valeurs par défaut ou des clés éphémères en profil demo, donc aucune autre variable à fournir.
- Nouvelle classe `tests/RevueS1E2E` : 10 tests, 8 verts, 2 ÉCHECS (vrais défauts, voir 9.3 ; ni masqués ni corrigés côté code des devs).
- Historique : premier passage de la classe = 9 tests, mêmes 2 échecs ; l'un a été scindé en deux tests (API et message d'erreur, puis lignes obsolètes) pour isoler le défaut. Une erreur de compilation de mon propre code (échappement) a été corrigée avant tout run.
- Fichiers : `e2e/tests/RevueS1E2E.java`, `e2e/support/JarRunner.java` (lance l'onboarding comme `stack.sh`), ajouts dans `pages/ConnexionPage` (`boutonArabePresent`, `boutonFrancaisPresent`) et `pages/ShellPage` (`boutonBasculeLanguePresent`, `nombreReperesMain`, `mainContientLeContenu` ; exception documentée à `data-testid` : la balise `main`, qui n'a pas de testid).

### 9.2 Verdict par critère et par correctif

| Élément | Verdict | Preuve |
|---|---|---|
| Critères 1, 2, 3, 5, 7 | PASSÉ (rejoués, inchangés) | 38 tests d'origine verts sur le code final |
| Critère 4 (isolation, utilisateurs et journal) | PASSÉ | `IsolationCabinetsE2E` x3 + `b3_...` : le cabinet C créé par onboarding ne voit rien de A/B et inversement |
| Critère 6 | PARTIEL (inchangé) | hachage et cookie Secure OK ; HTTPS réel NON TESTABLE sans Caddy |
| Critères 8 et 9 | NON TESTABLES (attendent S2) | - |
| Critère 10 (partie sans patient) | PASSÉ | `JournalAuditE2E.critere10_...` |
| B-1 KINE_ENV inconnu | PASSÉ (partie testable) | `b1_kine_env_inconnu_echoue_au_demarrage` : `Production`, `prd` et vide sans clés : code de sortie non nul, aucun mot de passe affiché, aucun compte créé. Non testé : `prod` avec vraies clés. |
| B-2 ancien mot de passe faux compté | PASSÉ | `b2_cinq_anciens_mots_de_passe_faux_verrouillent_le_compte` : 4 x 400, 5e refus ; +5 LOGIN_ECHEC, 1 COMPTE_VERROUILLE, session supprimée en base, `GET /auth/me` 401, login avec le BON mot de passe refusé (API 401, écran « Identifiants invalides »). `b2_ecran_...` : par l'écran, 1 échec compté, pas de verrou. |
| B-3 onboarding sans serveur web | PASSÉ | `b3_onboarding_avec_le_back_en_marche_...` : back en marche, sortie 0, pas de « port already in use », mot de passe temporaire affiché, le back répond toujours ; connexion API, 403 avant changement, changement 204, connexion par l'écran avec menus Utilisateurs et Journal, 1 seul utilisateur, cabinet distinct de A et B, création d'une secrétaire sans fuite croisée. Le cabinet B de `stack.sh` est aussi créé back actif, sans `--server.port=0`. |
| Mineur 2 from > to | PASSÉ côté API ; ÉCHEC partiel côté écran | `mineur2_from_apres_to_400` : 400 `VALIDATION_ERROR`, champ `to`, `OUT_OF_RANGE`, aucune ligne READ_AUDIT ajoutée, bornes égales 200, message d'erreur affiché. Test d'écran des lignes obsolètes en échec : voir N2. |
| Mineur 8 e-mail concurrent | PASSÉ | `mineur8_creation_concurrente_du_meme_email_409` : 6 requêtes simultanées, 1 x 201, 5 x 409, aucun 500 (la course n'est pas garantie à chaque exécution) |
| M-6 bouton AR masqué | PASSÉ | `m6_bouton_arabe_absent` : ni `langue-ar` ni `langue-fr` sur la connexion, ni `langue-bascule` dans le shell |
| Bandeau DONNÉES FICTIVES sur la connexion | PASSÉ | `bandeau_fictif_sur_la_connexion_et_connecte` (aussi après connexion) |
| Repère `<main>` | ÉCHEC | `repere_main_unique` : voir N1 (le contenu est bien dans `<main>`, mais il y en a deux sur l'accueil) |
| GET /config avant /auth/me, mock hors prod, pipe de dates, paginateur traduit | Pas de test dédié | `ng serve` (config par défaut) : connexion et CSRF (`SessionCsrfE2E`) restent verts, ce qui couvre l'ordre /config puis /auth/me indirectement. Contenu du bundle de production et traduction du paginateur non vérifiés par l'e2e. |

### 9.3 Bugs trouvés (nouveaux)

**N1 (mineur, accessibilité) : deux balises `<main>` imbriquées sur l'accueil.**
`shell.component.ts` entoure le `router-outlet` d'un `<main id="contenu">` et `accueil.component.ts:9` contient déjà son propre `<main>`. Une page ne doit avoir qu'un repère `main`.
Reproduction : se connecter en `kine@example.test` (profil demo), à l'accueil : `document.querySelectorAll('main').length` vaut 2 (test `RevueS1E2E.repere_main_unique`, assertion « accueil », attendu 1). Correctif suggéré : remplacer le `<main>` de `AccueilComponent` par un `<div>` ou `<section>`. La connexion (1 main) est correcte.

**N2 (mineur, UX) : filtre du journal invalide : les lignes de la requête précédente restent affichées à côté du message d'erreur.**
`audit-journal.component.ts`, `charger()` : sur erreur, `lignes` n'est pas vidé. L'utilisateur voit une erreur et 20 lignes qui ne correspondent pas au filtre saisi.
Reproduction : kiné connecté, Journal, saisir Du = 2026-12-01 et Au = 2026-11-01, Filtrer : le message d'erreur s'affiche et 20 lignes restent dans le tableau (test `RevueS1E2E.mineur2_interface_pas_de_lignes_obsoletes_a_cote_de_l_erreur`, attendu 0, obtenu 20). Correctif suggéré : `this.lignes.set([]); this.total.set(0);` dans le bloc `error` de `charger()`.

Écarts de la recette initiale : B1 (devenu B-2), B2 (mineur 2, côté API) et B3 (B-3) sont corrigés et vérifiés. B4 (accents corrompus de la console Windows à l'onboarding) non revérifié visuellement ; `JarRunner` lit la sortie en UTF-8 et extrait correctement le mot de passe temporaire.

### 9.4 Toujours non testable

- HTTPS réel derrière Caddy : TLS, redirection 80 vers 443, HSTS, cookie `Secure` en vrai HTTPS, IP d'audit réelle (`forward-headers-strategy`), correction B-4 (volume du front dans Compose). Exige la pile Compose complète.
- Limitation de débit de connexion (M-1), révocation des autres sessions au changement de mot de passe (M-4), règles ArchUnit (M-7) : non couverts ici.
- Critères 8 et 9 et isolation des patients : attendent S2.
- Arabe et RTL : bouton masqué, à rejouer quand l'arabe sera activé.
- Bundle de production sans mock (mineur 10), formats de date via le pipe (ADR-009), paginateur traduit : relèvent de tests unitaires front ou d'une recette sur le build de production.

### 9.5 Hygiène

Pile arrêtée (`stack.sh down`) ; fichiers temporaires de `e2e/.run/` (journaux, mots de passe temporaires fictifs) supprimés en fin de recette.

### 9.6 Passe FINALE (code final)

Date : 2026-11-15. Back (jar à jour, `mvn -DskipTests package` sans changement), front (`ng build` OK ; `ng serve` compile les sources actuelles), pile arrêtée puis relancée à neuf (`stack.sh down` puis `up`, base neuve). Aucun fichier de `backend/` ni de `frontend/` modifié par la QA. Aucune donnée réelle.

Commande : `cd e2e && mvn test`.

```
Tests run: 48, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Détail : ConnexionE2E 7, IsolationCabinetsE2E 3, JournalAuditE2E 6, RevueS1E2E 10, SecretaireE2E 8, SessionCsrfE2E 6, StockageSecuriteE2E 6, VerrouillageE2E 2 : tous verts.

| Bug | Statut final | Preuve |
|---|---|---|
| N1 deux `<main>` sur l'accueil | CORRIGÉ, vérifié | `RevueS1E2E.repere_main_unique` vert |
| N2 lignes obsolètes à côté de l'erreur de filtre | CORRIGÉ, vérifié | `RevueS1E2E.mineur2_interface_pas_de_lignes_obsolètes_a_cote_de_l_erreur` vert |

Les verdicts de 9.2 pour « Repère `<main>` » et « Mineur 2 côté écran » passent donc à PASSÉ. Les limites de 9.4 (HTTPS réel, M-1, M-4, M-7, critères 8 et 9, arabe/RTL, bundle de production) restent inchangées.
