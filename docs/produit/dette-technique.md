# Dette technique de S1

Version 1, 2026-11-15. Auteur : Product Owner. Source : `revue-S1.md` (revue du 2e passage, « Dette à lever avant toute exposition publique » et « À faire avant S2 ») et `recette-S1.md` (limites de la recette). Aucune donnée réelle. Le PO ne code pas : il classe, l'architecte et les devs planifient.

État de S1 : livrée, feu vert avec réserves du reviewer pour le commit local. Les bloquants B-1 à B-4, M-6 et les mineurs 1 à 8 sont corrigés (non repris ici). Le reste ci-dessous est de la dette.

## Seuils de déclenchement (légende)

| Seuil | Sens |
|---|---|
| AVANT S2 | À faire avant de coder S2 (la première story qui introduit des données de santé en base) ou dans la même branche, avant le merge |
| AVANT S3 | À faire avant S3 |
| AVANT DONNÉE RÉELLE | Avant qu'une seule vraie donnée de patient entre dans l'application, même en test privé. Inclut l'avis juridique d'hébergement (PRD, hors dette technique) |
| AVANT EXPOSITION PUBLIQUE | Avant que l'application soit joignable hors poste local ou réseau privé (domaine public, démo en ligne) |
| AU FIL DE L'EAU | Hygiène, sans échéance ; à glisser dans une branche voisine |

Priorité : P0 = prérequis dur, rien n'avance sans ; P1 = à faire au seuil indiqué sans discussion ; P2 = à faire au seuil indiqué, réductible si le temps manque ; P3 = hygiène.

## 1. À faire AVANT S2 (obligatoire selon la revue)

| # | Élément | Détail | Priorité | Pourquoi |
|---|---|---|---|---|
| A-1 | Isolation des patients dans les e2e | Ajouter aux e2e de S2 : un utilisateur du cabinet A qui vise un patient du cabinet B reçoit 404 (même code qu'un identifiant inexistant, pas d'oracle d'existence), dans les deux sens ; l'agenda, la recherche et le journal ne divulguent rien de l'autre cabinet | P0 | Critère S1-4 n'est testé que sur utilisateurs et journal, pas sur les patients (`recette-S1.md`) |
| A-2 | Critères 8, 9 et 10 de S1 complets dans les e2e | Rejouer la recette S1 avec S2 : nom du patient dans le journal (critère 8), aucun nom stocké en base et nom courant après modification (critère 9), 403 sans divulgation de nom pour la secrétaire (critère 10) | P0 | Ces critères attendent S2 ; sans eux l'amendement décidé par le CEO n'est pas vérifié |
| A-3 | Port `NomsPatients` fourni par S2 | Le module `patient` implémente le port défini dans `audit` (ADR-006 amendement) ; résolution à la lecture, jamais stockée | P0 | Prérequis technique des critères S1-8 et S1-9 |
| A-4 | Repli « patient indisponible » | Patient introuvable (archivé, hors cabinet) : libellé neutre, pas d'erreur (critère S1-9), à livrer AVEC S2 | P0 | Revue : « à livrer avec S2 » |
| A-5 | `Hmac` (mineur 1) | Déjà corrigé (`"\\s+"`, test tabulation/saut de ligne) | Fait | Pour mémoire : l'index aveugle de S2 en dépend |

Recommandations du PO avant S2 (ce ne sont pas des exigences de la revue ; à confirmer par l'architecte) :

| # | Élément | Priorité | Pourquoi |
|---|---|---|---|
| A-6 | M-7 règles ArchUnit : repositories `utilisateur`/`audit` non assignables à `CrudRepository`/`JpaRepository` ; `@PreAuthorize` sur chaque méthode publique de `@RestController` hors `auth`/`config` ; aucun `createNativeQuery`/`JdbcTemplate` dans `main` ; retirer `JpaSpecificationExecutor` de `AuditLogRepository` | P1 | S2 introduit les premières ressources patient sans `@TenantId` : les garde-fous doivent exister avant, pas après |
| A-7 | M-3 CI : `npm ci && npm test` puis e2e (règle CLAUDE.md) | P1 | A-1 et A-2 n'ont de valeur que si les e2e tournent à chaque changement |

## 2. AVANT DONNÉE RÉELLE

| # | Élément | Détail | Priorité | Source |
|---|---|---|---|---|
| D-1 | S1b : MFA | Authentification multi-facteurs pour les comptes. PRÉREQUIS DE TOUTE DONNÉE RÉELLE. Obligatoire pour chaque KINE si S1c existe | P0 | Décision de sécurité (données de santé non négociables, CLAUDE.md) ; `stories.md` S1c |
| D-2 | M-4 : changement de mot de passe | Révoquer les autres sessions de l'utilisateur + `changeSessionId`, avec test | P1 | Revue M-4 |
| D-3 | M-5 : job Flyway séparé | Le conteneur applicatif reçoit encore le mot de passe du propriétaire de la base : une compromission pourrait modifier `audit_log`. Séparer Flyway dans un job dédié, ou documenter le risque dans ADR-006. Défauts du compose : `KINE_ENV=demo` par défaut, clés `DATA_KEY_V1` / `BIDX_KEY_V1` sans `:?` (partiellement corrigé) | P1 | Revue M-5 ; l'audit en ajout seul ne vaut que contre le rôle applicatif |
| D-4 | Mineur 14 : e-mail inconnu non audité | Amender ADR-004 et la story, ou ajouter un log technique sans e-mail (IP, `request_id`) | P2 | Revue |
| D-5 | Suggestion 1 : refuser l'absence totale de `KINE_ENV` hors profil dev explicite | Aujourd'hui `application.yml` retombe sur `dev` (clés éphémères, simple WARN), seul Compose protège | P1 | Revue, contrôle des correctifs (réserve B-1) ; données chiffrées illisibles après redémarrage |
| D-6 | Remarque : plafonner la longueur du mot de passe (128) | BCrypt tronque à 72 octets : vérifier et plafonner | P2 | Revue, remarques |
| D-7 | Remarque : désactivation d'un cabinet sans révocation des sessions | Révoquer les sessions à la désactivation du cabinet | P2 | Revue, remarques |
| D-8 | Remarque : pas d'AAD dans AES-GCM | Sans effet avant S2 ; à décider à l'ADR crypto quand les premières données chiffrées arrivent (CIN/passeport en S2). Migration plus simple AVANT les premières données | P2, à traiter pendant S2 | Revue, remarques |
| D-9 | Remarque : jeton CSRF non renouvelé au login | Risque faible | P3 | Revue, remarques |
| D-10 | Chaîne de hachage de l'audit | Peut compléter après le MVP | P3 | Revue, remarques |
| D-11 | Suggestion 2 : test d'intégration `mvn` pour B-2 | API réelle, compteur et audit committés en base malgré le 400 (aujourd'hui test à mocks, preuve par l'e2e seulement) | P2 | Revue, contrôle des correctifs |

## 3. AVANT EXPOSITION PUBLIQUE

| # | Élément | Détail | Priorité | Source |
|---|---|---|---|---|
| E-1 | M-1 : limitation de débit | Caddyfile commenté, module absent de `caddy:2` : image `xcaddy` + module, ou limiteur applicatif (Bucket4j) sur `/auth/login`, avec test. Sinon : déni de service par verrouillage du compte du kiné et force brute entre verrous (ADR-004 et le contrat promettent cette protection) | P0 pour l'exposition | Revue M-1 ; recette S1 section 6 |
| E-2 | M-2 : en-têtes de sécurité du SPA | `Content-Security-Policy`, `frame-ancestors`, nosniff, Referrer-Policy via un bloc `header` global dans Caddy ; `Cache-Control: no-cache` sur `index.html` | P0 pour l'exposition | Revue M-2 |
| E-3 | M-2 (suite) : recette derrière Caddy | Pile Compose complète avec le front compilé : redirection 80 vers 443, HSTS, cookie `Secure` en vrai HTTPS, IP d'audit réelle (`forward-headers-strategy`), volume du front (correction B-4). Clôt le critère S1-6 (aujourd'hui PARTIEL). Lever l'écart entre le dev-backend (pile lancée sur une copie) et le reviewer (jamais exécutée) | P0 pour l'exposition | Revue M-2 ; recette S1 section 7 (recommandation 1) |
| E-4 | M-3 (suite) : e2e en CI | Brancher `mvn test` du module `e2e` dans la CI après le démarrage de la pile | P1 | Recette S1, recommandation 5 |
| E-5 | Suggestion 3 : Compose | Healthcheck postgres + `depends_on: service_healthy` + `restart` ; documenter que la production exige `SPRING_PROFILES_ACTIVE` vide | P1 | Revue |
| E-6 | Mineur 9 : tests faibles | Renforcer le test de rejeu de `AuthApiTest` (assertion non probante) | P2 | Revue |
| E-7 | Mineur 11 : accessibilité, RTL, dates | Pas de repère `<main>` unique (corrigé, N1), mais : boutons FR/AR sans `aria-label`/`lang`, `mat-paginator` sans libellé, formats de date en dur au fuseau du navigateur (ADR-009) | P2 ; la partie « dates et fuseau » est à faire AVANT S3 (l'agenda affiche des heures) | Revue |
| E-8 | Mineur 12 : hygiène | `deploy/init-roles.sh` interpole le mot de passe dans un heredoc non quoté ; pas de `HEALTHCHECK` ni d'attente de la base ; double Javadoc dans `e2e/support/Config.java` ; fichiers temporaires `e2e/.run/` | P2 (le heredoc : P1, c'est de la sécurité) | Revue |
| E-9 | Mineur 13 : `README.md` racine | Partiellement mis à jour ; relire (front, e2e, déploiement, onboarding) | P3 | Revue |
| E-10 | Écarts de contrat à documenter | Code `OUT_OF_RANGE` sur `to` (GET /audit-logs, from > to) ; verrouillage au 5e échec du changement de mot de passe ; `KINE_DEMO_MOT_DE_PASSE` exigé même hors demo | P3 | Revue |
| E-11 | Test de contrat plus complet | Le test de contrat ne couvre que chemins, méthodes, propriétés, `required`, `nullable` : ajouter codes d'erreur et en-têtes | P3 | Revue, remarques |
| E-12 | M-6 (suivi) | Bouton AR masqué : le réactiver seulement quand `ar.json` est traduit ; faire échouer le test de parité sur `TODO_AR` (à vérifier) | P3 | Revue M-6 |

## 4. Ce qui reste hors dette de S1 mais bloque la même échéance

- Avis juridique d'hébergement et de conformité INPDP : prérequis de toute donnée réelle (PRD, risques). Responsable : CEO.
- Validation comptable de la TVA 7 % avant la première vraie facture (S6b) : gate de mise en production, voir `questions-ouvertes.md`.

## 5. Ordre de traitement proposé

1. AVANT S2 : A-1 à A-4 (obligatoires), A-6, A-7 (recommandés), puis D-8 pendant S2.
2. AVANT S3 : E-7 (partie dates et fuseau).
3. AVANT DONNÉE RÉELLE : D-1 (S1b MFA) en tête, puis D-5, D-2, D-3, puis P2.
4. AVANT EXPOSITION PUBLIQUE : E-1, E-2, E-3 d'abord (ensemble, car E-3 est la recette qui vérifie E-1 et E-2), puis E-4, E-5, E-8.
5. AU FIL DE L'EAU : les P3.

À valider par le CEO et l'architecte : l'affectation de A-6, A-7 et D-8 à « avant S2 » est une recommandation du PO, la revue ne les rend pas obligatoires.

## 6. Dette issue de la revue S2 (`revue-S2.md`, 2026-11-20)

Corrigés avant commit : M-1 (index unique `ux_consentement_actif`), M-2 (test des libellés avec vraies traductions), M-3 (liste blanche `versionTexte`, réponse 400 `VALIDATION_ERROR` avec code `UNKNOWN_VERSION`), m-1 à m-6. Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-12 | Données de santé en clair en base | `pathologie`, `medecin_prescripteur`, `nom`, `prenom`, `telephone`, `adresse` et la colonne `recherche` ne sont pas chiffrés (conforme ADR-007 et ADR-021 : volume chiffré en attendant l'avis juridique H8) ; confirmer avec l'avis juridique | AVANT DONNÉE RÉELLE | P0 |
| D-13 | AAD sans identité de ligne | AAD = `kine/patient.numero_piece` (colonne seulement) : un chiffré déplacé dans la même colonne se déchiffre ; clé commune à tous les cabinets ; atténué par droits SQL, FK composites, `@TenantId` ; enrichir l'AAD (cabinet_id + id) ou clé par cabinet | AVANT EXPOSITION PUBLIQUE | P1 |
| D-14 | Recherche par pièce ou affiliation en GET | Valeurs dans l'URL (historique, journaux proxy) ; log applicatif neutralisé et testé ; passer en POST `/patients/recherche` ou exclure la query string des access logs Caddy | AVANT EXPOSITION PUBLIQUE | P1 |
| D-15 | Archivage et effacement | Aucun endpoint d'archivage ni d'effacement (droit à l'effacement, rétention) ; prévoir une story | AVANT DONNÉE RÉELLE | P1 |
| D-16 | Doublons concurrents non verrouillés | Simple avertissement, pas une contrainte | AU FIL DE L'EAU | P3 |
| D-17 | Arabe masqué, test RTL ignoré | Aligné avec E-12 ; activer l'arabe : dir=ltr sur les numéros (téléphone fait), valider le texte de consentement (une version par langue ou texte unique, m-7) | AVANT ARABE | P2 |
| D-18 | Test d'audit fragile | CORRIGÉ le 2026-11-20 : `JournalPatientTest.s1_9` cherchait « 777 » dans des lignes aléatoires ; il cherche maintenant le téléphone complet (« 00 000 777 ») | Fait | P2 |
| D-19 | Test de la date de retrait affichée | Le spec ne vérifie pas la date de retrait (pas de traduction du libellé dans le spec) | AU FIL DE L'EAU | P3 |
| D-20 | Contrat : version non relevée | Amendements S2 (page bornée, maxLength, versionTexte, ConsentementDto requis) restent en 0.5.0 ; relever en 0.5.1 | AU COMMIT S2 | P3 |
| D-21 | Budget du bundle initial (SOLDÉ en 1a, à surveiller) | Mesure du 2026-11-24 : 654,24 kB brut / 157,85 kB transfert avant S-UI-1a (646 kB à l'origine). Cause trouvée : `app.config.ts` importait `MatPaginatorIntl`, ce qui faisait entrer le paginateur, son sélecteur, son champ et l'infobulle dans l'initial. Après S-UI-1a (fournisseur déplacé dans les trois écrans à paginateur, voir `recette-S-UI-1a.md`) : 340,68 kB brut / 93,74 kB transfert, budget de 500 kB tenu, aucun avertissement. Garde : `npm run build:poids -- <dossier de ng build>` compare à `frontend/poids-initial.json` (ne peut que baisser). Reste à surveiller : chaque tranche rejoue la mesure ; mesure du 2026-11-25 après S-UI-3a et S-UI-2 : 340,85 kB (340 849 octets) contre 340 974 consignés (-125 octets), budget de 500 kB tenu (U2.10 satisfait, aucun avertissement). Les écrans, le catalogue de déblocage, `core/statuts` et `ErreurMetier` sont tous dans des chunks paresseux | FAIT en 1a ; GARDE PERMANENTE | P2 |

## 7. Dette issue de la revue S3 (`revue-S3.md`, 2026-11-20)

M-1 à M-4 corrigés avant commit (voir `revue-S3.md`). Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-24 | Verrou `PESSIMISTIC_WRITE` sur la ligne `utilisateur` | Le `FOR UPDATE` bloque brièvement toute écriture avec FK vers ce praticien (création de patient par le kiné, compteur de connexions) ; alternative : `pg_advisory_xact_lock(hash(cabinet, praticien))` ; cas rare de deadlock avec l'audit rattrapé par le filet 40P01 ; l'insertion d'une PEC dont `responsable_id` est un praticien prend un verrou `KEY SHARE` sur sa ligne `utilisateur` et attend brièvement un verrou praticien en cours (sans cycle, plan S4 2.6) | AU FIL DE L'EAU | P3 |
| D-25 | `LIST_RDV` audité à chaque navigation | Volume du journal ; regrouper ou échantillonner | AU FIL DE L'EAU | P3 |
| D-26 | Minimisation : résumé patient dans chaque rendez-vous | TRAITÉE le 2026-11-21 pour l'agenda et la PEC (`PatientRef`, test `RattachementRetroactifTest.les_reponses_de_l_agenda_et_de_la_pec_ne_portent_ni_telephone_ni_date_de_naissance`) ; reste : fiche patient et `PatientResume` de S6a | AVANT DONNÉE RÉELLE | P2 |
| D-27 | Contrat | CORRIGÉ le 2026-11-20 : contrat 0.5.1 (`required`, « 31 jours », `surConflit` SAUTER, 409 à `conflits` vide) | Fait | P3 |
| D-28 | CHECK de `serie_seances` à nommer | CORRIGÉ le 2026-11-20 : `ck_serie_nombre`, `ck_serie_duree`, `ck_rdv_statut`, correspondance exacte par nom | Fait | P3 |
| D-29 | e2e de S1/S2 trop lâches après S3 | `PatientsE2E` et `SecretaireE2E` acceptent `/` ou `/agenda` après un refus : vérifier qu'on n'est PAS sur l'écran interdit ; `JournalAuditE2E` regarde les 5 lignes les plus récentes | AU FIL DE L'EAU | P3 |
| D-30 | Couplage `commun.erreur` au driver PostgreSQL | Isoler la lecture de SQLSTATE et du nom de contrainte derrière une petite interface | AU FIL DE L'EAU | P3 |

## 8. Dette issue de la revue S4 (`revue-S4.md`, 2026-11-21)

M-1 à M-4 et m-1 à m-5, m-8, m-9 corrigés avant commit (PUT = remplacement complet, `ck_pec_bureau`, logs épinglés à `warn`, `bureauCnam` dans `PecResume`). Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-31 | Permissions : secrétaire et « hors accord » | La secrétaire peut marquer EFFECTUE avec `confirmerHorsAccord`, rattacher un rendez-vous et valider un dépassement (décision financière) ; piste : `confirmerHorsAccord = true` exige `PRISE_EN_CHARGE_ECRIRE` (403 sinon) ; l'audit porte déjà `details.horsAccord` ; à trancher avec la sœur (QO-17) | AVANT DONNÉE RÉELLE | P2 |
| D-32 | Pas de « régularisation » d'une séance hors accord | Quand l'accord augmente ou qu'une séance normale est détachée ; action « régulariser » si la sœur le demande | AU FIL DE L'EAU | P3 |
| D-33 | Mapping des contraintes | `Contraintes` / `ApiExceptionHandler.champDeContrainte` : 7 correspondances de plus par nom ; isoler derrière une interface (D-30 grossit) | AU FIL DE L'EAU | P3 |
| D-34 | Libellés au pluriel | `pec.alerte`, `pec.depassement` en « séance(s) » ; clés `une` / `plusieurs` ou ICU, avec l'arabe | AU FIL DE L'EAU | P3 |
| D-35 | e2e | Démo E9 non rejouable sur la même pile ; arabe masqué donc test RTL ignoré (D-17) ; S4-14 « plusieurs kinés » non testable (S1c) | AU FIL DE L'EAU | P3 |
| D-36 | Séance hors accord | Ne dit pas « quelle séance la CNAM refusera » ; H24 / S6a-12 (paiement déjà encaissé) | AVANT S6a | P2 |
| D-37 | Valeur rejetée dans les logs | CORRIGÉ le 2026-11-21 : loggers Spring épinglés à `warn`, test étendu | Fait | P1 |
| D-38 | `PEC_FIGEE` renvoie `champsManquants` | Nom hérité de `PEC_INCOMPLETE` ; renommer `champs` à la prochaine révision du contrat | AU FIL DE L'EAU | P3 |
| D-39 | Migration V4 modifiée avant commit | Une base de dev où V4 est déjà appliquée a un écart de checksum Flyway : la recréer | Fait | P3 |

## 9. Dette issue de la revue S3b (`revue-S3b.md`, 2026-11-21)

Code S3b conforme (aucun majeur). Corrigés avant commit : M-1 (test flaky `PecConfidentialiteTest`), m-1 à m-8. Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-40 | Saisie annuelle répétitive des fériés | Saisie multiple, copie d'une année à l'autre, sélecteur d'année peu visible (QO-47) | Après retour de la sœur | P3 |
| D-41 | Test RTL e2e des jours fériés ignoré | Tant que l'arabe est masqué ; à fusionner avec D-35 | AU FIL DE L'EAU | P3 |
| D-42 | Avertissement « N séances déjà planifiées » | Calculé côté front par une lecture de l'agenda (ligne `LIST_RDV`, échec silencieux) ; endpoint côté `rendezvous` pour le fiabiliser | AU FIL DE L'EAU | P3 |
| D-43 | Libellé libre copié dans `audit_log.details` | Risque de nom propre (« congé Mme X ») ; aide à la saisie « n'y mettez aucun nom de patient » ou liste de libellés | AVANT DONNÉE RÉELLE | P2 |
| D-44 | Test flaky `PecConfidentialiteTest` | CORRIGÉ avant commit | Fait | P1 |
| D-45 | e2e : balayage des fériés de test | `JoursFeriesApi.balayer` n'est appelé que par les classes S3b ; un férié résiduel (classe tuée) décalerait les séries d'`AgendaE2E`/S4 : remonter le balayage dans `E2EBase` ou `stack.sh up` ; `AgendaFerieE2E.critere1` pose un férié « aujourd'hui » (risque minuit) | AU FIL DE L'EAU | P3 |
| D-46 | Migration `V4_2` | SOLDÉE le 2026-11-21 : `V5` (S6a) vient après `V4_2` dans la chaîne réelle, aucun renumérotage | Fait | P3 |
| D-47 | Tests instables corrigés avant commit | `auth.service.spec` (stockage partagé entre specs : `localStorage.clear()` ajouté) ; `ParametresCabinetE2E.parametres_duree_hors_bornes_refusee` (course : attente de l'erreur dans `ParametresPage.erreurDureeAffichee`) | Fait | P2 |

## 10. Dette issue du plan S6a et de la revue du lot 1 (`revue-S6a-lot1.md`, 2026-11-21)

M-1 (écran Paramètres qui n'efface pas) et M-2 (plafond de montants, 100 000 DT) corrigés avant commit, avec les trous de tests O, Q, T1 et E. Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-48 | Minimisation de la facture | Le nom du client est copié sur la facture : conflit possible avec l'effacement d'un patient | AVANT DONNÉE RÉELLE | P2 |
| D-49 | Journal des factures | Liste, export et contrôle de continuité en écran, avec S6b | AVEC S6b | P3 |
| D-50 | Permissions fines de la caisse | Historique réservé au KINE si la secrétaire devient réelle | AU FIL DE L'EAU | P3 |
| D-51 | Lever le mode essai | Outil d'administration audité à la place d'une ligne SQL posée à la main | AVANT PREMIÈRE VRAIE FACTURE | P2 |
| D-52 | Contraintes SQL de cohérence de la facture | Arrondi du HT, année = année de `date_emission`, `essai` d'un avoir = celui de l'origine, `essai = false` exige une validation ; `GRANT UPDATE` colonne par colonne sur `encaissement` ; transitions ANNULEE vers EMISE interdites | AU FIL DE L'EAU | P3 |
| D-53 | Tarif par défaut non effaçable | `PATCH null` = inchangé ; option : `0` pour effacer ou route dédiée | AU FIL DE L'EAU | P3 |
| D-54 | Permissions par route sans test de valeur | R1 vérifie la présence de `@PreAuthorize`, pas son contenu ; à traiter quand un rôle sans ENCAISSER existera | AU FIL DE L'EAU | P3 |
| D-55 | Coercion Jackson des scalaires | `ACCEPT_FLOAT_AS_INT` : 7.5 accepté pour un entier (taux, montants) ; réglage global | AU FIL DE L'EAU | P3 |
| D-56 | Accessibilité du dialogue d'encaissement | Reste après les correctifs : annonces, ordre du focus avancé | AU FIL DE L'EAU | P3 |
| D-57 | Contenu légal de la facture (QO-42) | Texte provisoire isolé (`facture-mentions.ts`) ; confirmation écrite du comptable avant la première vraie facture ; suite de l'avoir à valider | AVANT PREMIÈRE VRAIE FACTURE | P1 |

## 11. Dette issue du lot 2 de S6a et de sa revue (`revue-S6a-lot2.md`, 2026-11-22)

Aucun majeur. Trois mineurs (Javadoc, imports, relecture du détail après 409) corrigés avant commit. Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-58 | `a-ouvrir` et avertissement de rattachement (P2) | `GET /encaissements/a-ouvrir` non livré (`x-livraison` conservé) ; `PART_CNAM_A_REGULARISER` absent de la réponse de `PUT /rendez-vous/{id}/pec` (champ `avertissements` et port `SignalRegularisation` à créer) ; le front n'affiche que le nombre de séances à encaisser | AU FIL DE L'EAU | P2 |
| D-59 | Patient archivé dans les listes | Nom et prénom vides dans les impayés et la caisse (le solde du cabinet reste complet) ; le détail atteint depuis une ligne répond 404. À trancher avec D-48 (effacement) | AVANT DONNÉE RÉELLE | P2 |
| D-60 | 403 de `confirmerHorsAccord` sans nécessité | La secrétaire reçoit 403 dès `confirmerHorsAccord = true`, même si la confirmation n'était pas requise ; le front ne l'envoie qu'après le 409 `HORS_ACCORD_CONFIRMATION_REQUISE` (vérifié en e2e). Règle D-31 à valider avec la sœur (QO-17) | AVANT DONNÉE RÉELLE | P2 |
| D-61 | Ordre des verrous du chemin de garde | `GardeStatutSeanceConcurrenceTest` (RepeatedTest 3, départ par latch) prouve l'état final et l'absence d'interblocage, pas l'ordre ; piste : pause injectée dans le port ou verrou conseil | AU FIL DE L'EAU | P3 |
| D-62 | Méthode de démo dans un service de production | `CabinetService.parametrerFacturationPourDemo` (sans audit) réservée au chargeur de démo ; prévoir un accès sans audit hors profil demo | AU FIL DE L'EAU | P3 |
| D-63 | Total global des impayés | Aucun total fourni par l'API, seulement par page | AU FIL DE L'EAU | P3 |
| D-64 | Net payé calculé à quatre endroits | `PaiementService.solde`, `GardeStatutSeanceFacturation`, `EncaissementService.corriger`, `SoldePatientService` bouclent chacun sur `totaux()` : factoriser dans `SoldeCalcul` ou le repository | AU FIL DE L'EAU | P3 |
| D-65 | RTL des écrans d'encaissement | Non testé (arabe masqué, voir D-35) | AVANT ACTIVATION DE L'ARABE | P3 |
| D-66 | `audit_log` : `patient_id` et montant ensemble | Conforme au plan ; à garder en tête pour S9 (lecture du journal réservée au KINE) | AVEC S9 | P3 |
| D-67 | e2e : dialogue d'une séance déjà ouverte | S'ouvre sur l'étape du tarif (un clic de plus) ; les impayés n'affichent pas une créance payée puis à régulariser ; écriture anonyme sans CSRF répond 403 et non 401 | AU FIL DE L'EAU | P3 |
| D-68 | Tests du lot 2 écrits après le code | T5 à T8 (back) et la plupart des composants front : rouge d'abord non démontré ; compensé par 10 mutants tués (reviewer). Reprendre le rouge d'abord au lot suivant | Méthode | P3 |

Soldées pendant le lot : demandes de contrat du front (`Recu.encaissementId` et `paiementId`, `LigneCaisse.encaissementId`, `raison` énumérée) ; test Q avec rouge démontré (mutation de l'UPSERT) ; test S3b dépendant du jour d'exécution (`AgendaFerieE2E.critere1…`).

## 12. Dette issue du plan S6b et de la revue du lot 1 (`revue-S6b-lot1.md`, 2026-11-22)

M-1 (test de fuseau de l'aperçu) et les défauts cosmétiques COSM-1 et COSM-2 corrigés avant commit. Les dettes proposées par les devs et le reviewer sont renumérotées ici (chacun avait repris D-69). Restent :

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-69 | Séance facturée invisible dans l'agenda | `GET /encaissements/{id}` ne dit pas qu'une séance est sur une facture CNAM ; indication « facturée » à ajouter | AVEC LE LOT 2 | P2 |
| D-70 | Base TOTAL de la facture PEC | Non implémentée (QO-42b) ; basculer sur TOTAL n'est pas une ligne (séance sans créance sans tarif total, double compte avec les reçus `R-`) : 1 à 2 jours | APRÈS RÉPONSE DE LA SŒUR | P2 |
| D-71 | Journal des factures | D-49 couvre deux natures (séance et PEC) ; contrôle de cohérence total = somme des lignes en écran | AVEC S7a | P3 |
| D-72 | Permissions modulables par cabinet | Rôle par cabinet : le produit est un SaaS pour des organisations différentes (QO-17 précisée) ; écran de réglage, défauts sûrs par rôle ; inclut S1c | PROCHAINE STORY APRÈS S6b LOT 1 | P1 |
| D-73 | Facture CNAM sans n° d'affiliation ni nom d'assuré | À confirmer par le comptable (QO-42a) | AVANT PREMIÈRE VRAIE FACTURE | P1 |
| D-74 | Cohérence SQL de la facture PEC | Pas de contrainte total = somme des lignes (voir D-52) | AU FIL DE L'EAU | P3 |
| D-75 | Rouge isolé non démontré (front) | Specs du mock S6b, de `pec-detail`, des routes et de l'i18n : écrites avant le code, rouge non exécuté seul (D-68) | MÉTHODE, LOT 2 | P3 |
| D-76 | Filtres de cabinet sans test de repository | `effectuesDeLaPec` et `rendezVousSansPec` ne sont protégés que par le filtre amont (mutants survivants M6, M6b) | AU FIL DE L'EAU | P3 |
| D-77 | Duplication entre `MemoireSeancesService` et `FacturePecService` | Lecture PEC, 404, fuseau, nom du praticien : helper commun | AU LOT 2 | P3 |
| D-78 | Balayage `subscriptSizing` | Les autres formulaires à `mat-hint` (paiement, encaissement, correction, agenda, patients) n'ont pas été balayés pour le débordement des aides | AU FIL DE L'EAU | P3 |
| D-79 | Aperçu non relu | L'aperçu de facture ne se relit que si `pec.version` change, pas au changement de statut d'une séance dans l'agenda ; bouton « Actualiser » ou relecture à l'ouverture | AU LOT 2 | P3 |
| D-80 | Coquilles avant V6 | `SignalFacturation` et `factureActive` toujours vides tant que V6 n'existe pas | SOLDÉE AU LOT 2 | P3 |
| D-81 | `TARIF_PEC_MANQUANT` atteignable par SQL seulement | La confirmation exige un tarif ; la règle est défensive | AU FIL DE L'EAU | P3 |
| D-82 | Responsable inconnu | `Praticiens.resumes` renvoie un nom vide sans erreur | AU FIL DE L'EAU | P3 |
| D-83 | Accès refusé sans message | SOLDÉE par S-UI-3a (U3a.7) : page « Cette partie est réservée au kiné » (`/acces-refuse`) à la place de la redirection silencieuse ; les e2e touchés sont tous adaptés (D-122 soldée) | - | SOLDÉE |
| D-84 | Exposition publique de la démo | Hébergement sur Raspberry Pi avec IP publique fixe : E-1 à E-3 et D-1 (MFA) avant toute donnée réelle ; démo avec mots de passe changés, clés réelles, port 443 seul, pare-feu et fail2ban | AVANT EXPOSITION | P1 |

## 13. Dette issue du lot 2 de S6b et de sa revue (`revue-S6b-lot2.md`, 2026-11-23)

D-69 (indication « facturée » dans l'agenda) est soldée par le lot 2 pour les séances avec créance ; le reste est en D-85. D-79 et D-80 sont soldées. Numérotation unifiée par le CEO.

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-85 | Carte agenda « facturée » absente | Séance PEC sans créance sur une facture PEC : pas d'indication dans l'agenda | AU FIL DE L'EAU | P3 |
| D-86 | Tests de concurrence T4 | Rouge non déterministe démontré ; front : `essai` annoncé avant génération, corrigé | AU FIL DE L'EAU | P3 |
| D-87 | Requête de contrôle du runbook | `deploy/RUNBOOK.md` : requête de contrôle de la numérotation à valider sur une base réelle ; `raison` d'ACCORD_REQUIS exploitée côté front | AVANT PREMIÈRE VRAIE FACTURE | P3 |
| D-88 | `generable` vrai avec facture active | L'aperçu peut proposer de générer alors qu'une facture est active (le serveur répond 200 idempotent) | AU FIL DE L'EAU | P3 |
| D-89 | Rouge non démontré au lot 2 | Tests écrits avec le code (back et front : i18n-s6b.spec, test de détachement agenda, panneau « après avoir », garde `mat-hint`, deux tests `raison`) ; compensé par 7 mutants tués ; reprendre la méthode au lot suivant | MÉTHODE | P3 |
| D-90 | Suite e2e complète non rejouée après correction | SOLDÉE le 2026-11-23 : suite complète rejouée sur 880eeec, 268 verts, 0 rouge | SOLDÉE | P3 |
| D-91 | `praticien_nom` vide possible sur une facture | `Praticiens.resumes` (D-82) peut renvoyer un nom vide et V6 n'interdit que NULL : refuser en 409 ou `CHECK (length(trim(praticien_nom)) > 0)` | AVANT PREMIÈRE VRAIE FACTURE | P2 |
| D-92 | Empreinte de la liste de séances | `LISTE_SEANCES_CHANGEE` compare nombre et total ; un échange de séance à nombre et total égaux passe : ajouter l'empreinte des `rendezVousId` | AU FIL DE L'EAU | P3 |
| D-93 | Contrat à relire | Texte d'`info` d'openapi mis à jour au lot 2 ; test de contrat aveugle sur le titre | AU FIL DE L'EAU | P3 |
| D-94 | `data-testid` du lien d'origine de l'avoir | Posé sur le `<p>` ; le Page Object cible `... a` | AU FIL DE L'EAU | P3 |
| D-95 | Drapeau `GENERATION_FACTURE_PEC_DISPONIBLE` | Sans utilité depuis que le serveur est l'autorité : à supprimer | AU FIL DE L'EAU | P3 |
| D-96 | Javadoc de `FacturePecService` | Aligner sur l'ADR-024 : sous-ordre PEC puis compteur, pas de verrou praticien ni rendez-vous (une phrase de justification) | AU FIL DE L'EAU | P3 |
| D-97 | 400 au lieu de 409 sur corps vide | `POST /pec/{id}/facture` avec `nbSeances=0` ou `totalTtcMillimes=0` répond 400 (contrat : minimum 1) ; `AUCUNE_SEANCE_FACTURABLE` sort avec `nbSeances=1` | AU FIL DE L'EAU | P3 |


## 14. Dette issue de S-UI-1a et de ses revues (`revue-S-UI-1a.md`, `recette-S-UI-1a-e2e.md`, 2026-11-24)

D-21 (budget du bundle) est soldée en 1a : 654,24 kB à 340,68 kB brut (fournisseur de paginateur déplacé dans les trois écrans paginés).

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-98 | Suite e2e complète non rejouée d'un trait après la correction finale | 267 verts / 7 rouges / 22 ignorés à 17:26 UTC (avant correction du test M1) ; les 7 classes rouges rejouées sur pile neuve : 42 verts, 0 rouge ; reste à rejouer la suite entière sur pile neuve | AVANT MERGE | P2 |
| D-99 | Titre d'onglet : pas de suivi du changement de langue | `TitreTraduitStrategy` ne se met à jour qu'à la navigation | AVANT OUVERTURE DE L'ARABE | P2 |
| D-100 | Test du titre sans traduction réelle | L'assertion ne charge pas les vraies traductions | AU FIL DE L'EAU | P3 |
| D-101 | Garde-fou du paginateur par regex | Texte source lu, pas de test de rendu d'un libellé traduit | AU FIL DE L'EAU | P3 |
| D-102 | Icône dédiée « Utilisateurs » | L'icône `patients` est réutilisée | AU FIL DE L'EAU | P3 |
| D-103 | Message 401 de la maquette M1.8 | SOLDÉE par S-UI-3a : message M1.8 complet (« Identifiants incorrects ou compte temporairement bloqué. » / 5 essais, 15 minutes / « demandez au kiné »), 4 e2e lisent `data-code="IDENTIFIANTS_INVALIDES"` | - | SOLDÉE |
| D-104 | Fenêtre e2e 1400 x 1000 | `E2EBase` n'est pas à 1366 px comme annoncé dans la story | AU FIL DE L'EAU | P3 |
| D-105 | Timeout intermittent sur `utilisateurs-table` | Vu une fois en suite complète (e2e M1 avant correction du test), non élucidé | À SURVEILLER | P3 |
| D-106 | e2e contre un `ng serve` https | Chrome des e2e refuse le certificat auto-signé : les e2e visent un `ng serve` http sur un autre port (`-De2e.front`) | OUTILLAGE | P3 |
| D-107 | Amorçage de l'application sans test avant S-UI-1a | `amorcage.spec.ts` ajouté après BUG-1 (NG0200 livré sans être vu par 1219 tests) ; étendre à d'autres providers au fil des tranches | MÉTHODE | P3 |

## 15. Dette issue de S-UI-1b (`recette-S-UI-1b.md`, 2026-11-25)

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-108 | Bundle initial : +290 octets (340 974 contre 340 684) | Entrée de route `/ui`, indicateur de non-préchargement, ConfigService en chunk partagé. SOLDÉE : le CEO a relevé `poids-initial.json` à 340 974 (décision consignée) | - | SOLDÉE |
| D-109 | Clés « (s) » existantes (14) | SOLDÉE en S-UI-3b : les 14 clés sont écrites en deux formes `une` / `plusieurs` (pipe `comptage`, `ui.comptage.*`) ; la liste d'exceptions de `garde-fous/pluriels.spec.ts` est vide. Trois d'entre elles sont des textes de document (mémoire : « Mémoire prêt : 10 séances effectuées », fréquence, séances hors accord non incluses) : seul le pluriel change (garde-fou `documents-legaux.spec.ts`) | - | SOLDÉE |
| D-110 | `MessageDeblocage` : 2 entrées seulement | SOLDÉE par S-UI-3a : catalogue de 24 codes + 4 codes d'accès / génériques (+ variantes par raison) | - | SOLDÉE |
| D-111 | Garde `/ui` : repli `/config` en échec = `DEV` | SOLDÉE par D-114 | - | SOLDÉE |
| D-112 | Cible 48 px du bouton œil non testée en jsdom | Mesurée dans Chrome (48 x 48) ; le spec ne vérifie que la classe | AU FIL DE L'EAU | P3 |
| D-113 | Barre « dernière action » collante du catalogue | Recouvre le haut des titres au défilement (mobile) | AU FIL DE L'EAU | P3 |
| D-114 | Garde du catalogue indépendante du repli de `/config` | Le repli vaut `environnement: 'N/A'` (aucun autre usage de `'DEV'` dans le code ni les tests) ; la garde exige DEV ou DEMO réellement reçu ; tests : service, garde, navigation réelle. SOLDÉE par cette correction (poids inchangé, 340 974) | - | SOLDÉE |
| D-115 | Icône de `MessageDeblocage` non testée (mutant M6) | Test ajouté (cadenas / croix, décorative) ; mutant tué | - | SOLDÉE |
| D-116 | Code de déblocage inconnu hors dev | SOLDÉE par S-UI-3a : `erreurMetierDe` ramène tout code inconnu au message générique `ERREUR_GENERIQUE` (le code brut reste dans « Détails pour le support ») et `MessageDeblocage` se replie sur ce message hors développement (`resoudreAvecRepli`) | - | SOLDÉE |
| D-117 | Réserves m4 à m6 de la revue 1b | Indice d'aide en `position: absolute` sans ancêtre positionné ; `:not(:has(*))` de `carte-objet` ; trois `role="alert"` statiques dans le catalogue | AU FIL DE L'EAU | P3 |

## 16. Dette issue de S-UI-3a, de S-UI-2 puis de S-UI-3b (`recette-S-UI-3a-2.md`, `recette-S-UI-3b.md`, 2026-11-25 et 2026-11-26)

| # | Élément | Détail | Seuil | Priorité |
|---|---|---|---|---|
| D-118 | Écrans non migrés vers `MessageDeblocage` et clés `error.*` conservées | Seuls les codes du catalogue (24 + accès) passent par `MessageDeblocage`. Les erreurs de champ et les codes hors catalogue (`EMAIL_DEJA_UTILISE`, `DOUBLON_PATIENT`, `CONSENTEMENT_DEJA_ACTIF`, `TROP_DE_JOURS_FERIES`, `JOUR_FERIE_DEJA_EXISTANT`, `MDP_REFUSE`) gardent leurs clés `error.*` et validation.* (audit, utilisateurs, jours fériés, paramètres, formulaires patient et PEC, consentement, chargement de l'agenda). Le test de clés `error.*` orphelines (risque A8) n'est pas écrit | AU FIL DE L'EAU | P3 |
| D-119 | Dialogues de l'agenda : pas de bouton « Recharger » | `VERSION_CONFLICT` dans les dialogues Déplacer, Durée, Rattacher et Nouvelle série nomme l'objet (« rendez-vous ») mais n'a pas de lien « Recharger » (le dialogue n'a pas accès au magasin de l'agenda). Sur la carte et la fiche PEC, le lien existe | AU FIL DE L'EAU | P3 |
| D-120 | L'agenda ne reçoit pas l'état de paiement d'une séance | SOLDÉE en S-UI-3b (back et front) : `RendezVous.encaissement { statut, soldeMillimes }` (contrat 0.10.0) est passé tel quel en entrée `paiement` de `statutSeance` ; la carte affiche « Faite, à encaisser », « Faite, paiement partiel », « Faite et payée » et les actions « Encaisser », « Encaisser le reste », « Remettre la facture » (patient hors CNAM ; avec PEC et payée : aucune action d'encaissement). Le faux serveur (`mock-backend`) expose le champ. RESTE D-127 point 2 (e2e « Encaisser » depuis la carte, au testeur) | - | SOLDÉE |
| D-121 | Hauteur de la carte de séance en vue Semaine à 1366 px | U2.4 vise <= 200 px : mesuré 243 à 272 px (mock, 6 colonnes de 190 px, actions sur 3 lignes) contre environ 375 px avant. Vue Jour à 390 px : 191 à 217 px (cible 220, tenue). Pour descendre : menu des actions secondaires (QO-75, décision D5 écartée ici), ou vue Semaine à 5 colonnes, ou cible relevée à 260 px | DÉCISION CEO | P2 |
| D-122 | e2e à adapter après S-UI-3a et S-UI-2 | SOLDÉE : tous les e2e concernés sont adaptés (`SecretaireE2E`, `JoursFeriesE2E`, `CapturesBlocagesE2E`, `GardeStatutE2E`, `AgendaE2E`, `PatientsE2E` dont `droits_secretaire_versus_kine`, `IsolationPatientsE2E`, `ParametresCabinetE2E`). Suite fraîche rejouée : 283 verts, 0 rouge, 22 ignorés | - | SOLDÉE |
| D-123 | « Rouvrir » une PEC facturée : `aria-disabled`, pas `disabled` ; lien vers la facture approximatif | U3a.2 demande un bouton désactivé AVANT le clic : le bouton est marqué `aria-disabled="true"` avec la raison à côté et reste cliquable (le clic explique au lieu d'appeler le serveur) pour que l'e2e S6b-4 `garde_reouverture_d_une_pec_facturee` reste valide sans modification. Le `RendezVous` ne porte pas l'identifiant de la facture : le lien « Ouvrir la facture » du kiné ouvre la fiche de la PEC (facture CNAM) ou la boîte d'encaissement de la séance. S-UI-3b : NON traité (la fiche PEC porte maintenant « Imprimer la facture », mais la carte de l'agenda n'a toujours pas l'identifiant de la facture : champ additif `RendezVous.factureId` à décider) | AU FIL DE L'EAU | P3 |
| D-124 | « Aucune série planifiée » (U2.8, ligne 3) approximée | La fiche patient ne lit pas les séries : une série planifiée est déduite des compteurs des PEC (`planifiees > 0`) ; patient sans PEC : inconnu, on propose « Planifier une série ». À remplacer par une lecture de séries si le besoin se confirme | AU FIL DE L'EAU | P3 |
| D-125 | `DOCUMENT_NON_FACTURABLE` : raison déduite côté client (U3a.5) | Le serveur n'envoie pas `raison`. Le client déduit « reçu » ou « reste à charge nul » de l'encaissement chargé (`raisonDocumentNonFacturable`) ; si les données ne l'expliquent pas (écran périmé), message neutre. Aucun changement d'API. Une `raison` serveur additive reste possible | AU FIL DE L'EAU | P3 |
| D-126 | Fiche patient : rubriques repliables (M2) et statuts de PEC en mots (U3b.2) | PARTIELLEMENT SOLDÉE en S-UI-3b : la liste des PEC de la fiche affiche les statuts en mots (tableaux 2.1 et 2.2, module `core/statuts/statut-pec.ts`). RESTE : les rubriques repliables de la fiche (M2), qui garde ses cartes ouvertes | AU FIL DE L'EAU | P3 |
| D-127 | e2e à 390 x 844 et couverture agenda restante pour 3a et 2 | Reste réellement à écrire : (1) l'agenda hors vue Jour (vue Semaine, mobile) ; (2) « Remettre la facture » après paiement (« Encaisser » et « Encaisser le reste » sont couverts par `AgendaStatutPaiementE2E`) ; (3) la hauteur de carte en vue Semaine (voir D-121). La page de la liste des patients (`PatientsListePage.attendreCharge`) attend `patients-table`, absent en mobile (cartes) | AVANT LA REVUE | P2 |
| D-128 | Garde de permission dupliquée entre `rdv-carte` et `ProchaineAction` | SOLDÉE en S-UI-3b : la garde vit dans `ProchaineAction` (une action secondaire sans droit est omise ; une principale sans droit devient « À faire par le kiné : ... » sauf `texteSansDroit: false`) ; `rdv-carte` ne filtre plus. Couvert par `prochaine-action.component.spec.ts` (3 cas), `rdv-carte.component.spec.ts` et les mutants M1 et M2 | - | SOLDÉE |
| D-129 | `AgendaE2E` 227 et 233 lisent `data-code` au lieu du mot affiché | Le statut est vérifié par son code technique et non par le libellé (« Prévue », « Faite »...) ; le mot affiché est couvert par `rdv-carte.component.spec.ts` | AU FIL DE L'EAU | P3 |
| D-130 | 4 captures de `CapturesParcoursE2E` non rejouées | Les captures du parcours n'ont pas été régénérées après S-UI-3a et S-UI-2 ; à rejouer avant la prochaine recette visuelle | AVANT LA REVUE | P3 |
| D-131 | Arithmétique de paiement hors `core/statuts` dans les écrans d'encaissement | `soldeMillimes > 0`, `resteAChargeMillimes <= 0`, `totalPayeMillimes > 0` décident encore d'actions et de messages dans `encaissement-detail` (2), `encaissement-dialog` (5), `paiements-annules` (1) et `raison-document` (1). Ce ne sont pas des libellés de statut (ceux-ci viennent de `core/statuts`) mais le risque de divergence demeure. Cliquet dans `statuts-source-unique.spec.ts` : le compteur ne peut que baisser | AU FIL DE L'EAU | P3 |
| D-132 | « Document remis » toujours « en cours » | L'application ne sait pas qu'un document a été remis au patient : après un paiement, l'étape « Document remis » du stepper d'encaissement reste « en cours » (« Facture à remettre » ou « Reçu à remettre »). À résoudre seulement si le besoin se confirme (marque « remis » côté serveur) | AU FIL DE L'EAU | P3 |
| D-133 | Reçu : la PEC et le cabinet ne viennent pas du reçu | Le contrat `Recu` ne porte ni nom de cabinet ni code de PEC. Le front lit le nom du cabinet dans la session et le code de la PEC par deux lectures supplémentaires (`GET /encaissements/{id}` puis `GET /pec/{id}`, silencieuses en cas d'échec). Proposition : champs additifs `cabinetNom` et `pecCode` dans `Recu` (comme `FacturePec.pecCode`) | AU FIL DE L'EAU | P3 |
| D-134 | Stepper de la PEC : « confirmable » et facture partielle | (1) Le front ne recalcule pas si une PEC en brouillon est complète : « Confirmer » est toujours le principal et le serveur répond `PEC_INCOMPLETE` avec la liste. (2) Une facture CNAM active vaut « séances faites » (étape faite) même si des séances faites depuis n'y figurent pas : le panneau de facturation les signale (`SEANCES_NON_FACTUREES`). (3) Pour la secrétaire (ou avant la lecture du panneau), l'étape « Facture CNAM » est « à venir » avec « gérée par le kiné » : le front ne lit pas la facture sans `FACTURE_PEC_GERER`. EXCEPTION À LA DÉCISION D10 (texte « À faire par le kiné ») : l'état de la facture est inconnu de la secrétaire, écrire « À faire : générer la facture » serait faux si elle existe ; à arbitrer par le CEO (pour le texte littéral, il faut une info minimale côté API) | AU FIL DE L'EAU | P3 |
| D-135 | Messages de déblocage de facturation : première action seulement pour deux codes | PEC non confirmée (« Confirmer la PEC ») et accord requis (« Enregistrer l'accord », « Corriger l'accord ») portent un bouton. Tarif manquant, aucune séance facturable et PEC verrouillée n'ont que le texte « comment » (pas d'écran ni d'action unique à proposer) | AU FIL DE L'EAU | P3 |
| D-136 | Guide de régularisation (U3b.9, T9, COULD) non fait | « Part CNAM à régulariser » : le guide en quatre pas n'est pas écrit (hors périmètre de cette livraison). À traiter en story à part | À DÉCIDER | P3 |
| D-137 | e2e à adapter après S-UI-3b | SOLDÉE : e2e adaptés (`PecConfirmationE2E`, `PecE2E`, `PecSuiviE2E`, `RattachementRetroactifE2E`, changements de texte seulement), E1 `FacturePecMobileE2E` et `AgendaStatutPaiementE2E` écrits ; suite fraîche rejouée : 287 verts, 0 rouge, 22 ignorés (`recette-S-UI-3b-e2e.md`). Reste : « Remettre la facture » non assertée dans l'e2e d'agenda | - | SOLDÉE |
| D-138 | Arabe : clés S-UI-3b en `TODO_AR` | Les nouvelles clés (statuts de PEC, stepper, encaissement, exclusions, pluriels, avoir) sont présentes en `ar.json` avec `TODO_AR`, tolérées tant que l'arabe est masqué | AVANT L'ARABE | P3 |
| D-139 | `GET /moi/premiers-pas` écrit à la première lecture complète | La visite de fin (`fin_affichee_le`) est mémorisée par la lecture elle-même, pour que le masquage automatique ne dépende pas du front (plan S-UI section 7). Un GET non idempotent au sens strict, sans effet sur le contrat visible (la 2e lecture masque). Alternative si le reviewer l'exige : un PUT explicite « fin vue » appelé par le front | AU FIL DE L'EAU | P3 |
| D-140 | Course à la toute première écriture de la préférence | Deux requêtes simultanées du MÊME utilisateur qui créent sa ligne `onboarding_utilisateur` : la seconde reçoit 409 `CONFLIT_UNICITE` (filet de `ApiExceptionHandler`), le front relit. Pas d'upsert SQL (règle ArchUnit R3 : aucun SQL natif). Non testé en concurrence : cas rare (un seul utilisateur, deux onglets au même instant) | AU FIL DE L'EAU | P3 |
| D-141 | Étape « tarif et durée » : seul le tarif décide | La durée par défaut du cabinet a toujours une valeur (30 minutes par défaut, colonne non nulle) : l'étape est faite dès que `tarifSeanceDefautMillimes` est renseigné. Si le besoin est de faire CONFIRMER la durée, il faudra une colonne ou un indicateur (changement de contrat) | À DÉCIDER | P3 |
| D-142 | Définition large des étapes 4 et 5 | « Au moins une PEC » compte une PEC de tout statut (brouillon, annulée) ; « au moins un encaissement avec paiement » compte un paiement même annulé ensuite (type PAIEMENT ; une annulation est une ligne distincte). Voulu simple (aide au démarrage, pas un indicateur de gestion) ; à resserrer seulement si la sœur le demande | AU FIL DE L'EAU | P3 |
| D-143 | Filtre `cabinet_id` explicite redondant avec `@TenantId` : mutation vivante | Retirer le filtre `cabinetId` du comptage des patients (requête dérivée sans paramètre) ne casse AUCUN test d'intégration : Hibernate ajoute de toute façon `cabinet_id` via `@TenantId` (défense en profondeur voulue, ADR-002). Le passage du bon cabinet par le service EST couvert (`PremiersPasServiceTest`, mutation tuée : 4 tests rouges). Pas de test d'isolation possible sur ce seul maillon sans contourner `@TenantId` | - | P3 |
| D-144 | Masquage de la checklist non journalisé : décision à confirmer par le reviewer | La lecture ne rouvre aucun dossier et le masquage est une préférence d'affichage, pas un acte sur une donnée de santé : aucune ligne d'audit (garde ArchUnit `suia_premierspas_n_utilise_pas_le_journal`, tests `le_masquage_n_ecrit_rien_au_journal_d_audit` et `lire_une_checklist_incomplete_n_ecrit_ni_ligne_ni_audit`). Si le reviewer demande un audit simple, il suffit d'appeler `AuditService` dans `masquer` et de retirer la garde | À CONFIRMER | P3 |
| D-145 | Tests d'intégration nommés `*Test`, pas `*IT` | Le plan et la demande disaient `*IT` ; le pom n'a pas de plugin failsafe, donc surefire ne lance QUE `*Test` : un `*IT` aurait été ignoré en silence par `mvn verify`. Fichiers livrés : `PremiersPasControllerTest` (B2), `IsolationPremiersPasTest` (B3), `MigrationPremiersPasTest` (B4) | - | P3 |
| D-146 | État vide « PEC d'un patient » sans bouton dans la fiche patient | `pec-liste` appelle `<app-etat-vide-liste code="PEC_PATIENT" sansAction>` : la fiche porte déjà SON bouton principal (« Créer la prise en charge » ou « À faire par le kiné ») et U2 impose un seul bouton principal par écran. La ligne de la table (action `pec-vide-creer`, droit PRISE_EN_CHARGE_ECRIRE) est testée par rôle mais n'est affichée par AUCUN écran aujourd'hui. À trancher : retirer l'action de la table, ou la garder pour un futur écran de PEC | À DÉCIDER | P3 |
| D-147 | Aide « PEC » de la fiche patient cassée depuis 1b | `pec-liste` posait `terme="PEC"` : la clé `glossaire.PEC.libelle` n'existe pas, le bouton se lisait « Aide : glossaire.PEC.libelle » et la feuille s'ouvrait sans texte ; le test d'alors ne vérifiait que le mot « Aide ». Corrigé en 4a (`terme="pec"`, testid `aide-PEC` devenu `aide-pec` : aucun e2e ne le lisait). Le garde-fou `aide-contextuelle.spec.ts` exige désormais que tout `terme` posé dans un écran existe dans le glossaire | - | SOLDÉE |
| D-148 | Échecs de la checklist non dits | Si la lecture de `GET /moi/premiers-pas` échoue ou renvoie une réponse mal formée, la checklist est simplement absente (l'accueil reste utilisable). Si `PUT .../masquage` échoue après un clic sur « Aide », l'utilisateur arrive quand même sur l'accueil mais la checklist reste masquée, sans message (un clic sur « Masquer » en échec, lui, affiche un message). Voulu pour ne jamais bloquer le kiné entre deux patients ; à reprendre si la sœur s'en plaint | AU FIL DE L'EAU | P3 |
| D-149 | Le message de fin ne survit pas à un rechargement | À « faites = total », la première lecture montre la fin et le serveur la mémorise (D-139) : un rechargement (F5) pendant l'affichage, ou une lecture d'un autre onglet, la fait disparaître sans qu'elle ait été lue. « Aide » la remontre une fois. Un PUT explicite « fin vue » (alternative de D-139) supprimerait ce cas | AU FIL DE L'EAU | P3 |
| D-150 | Aide contextuelle : placement et textes à faire valider par la sœur (QO-69, QO-76) | 6 termes posés : PEC (liste des PEC de la fiche patient) ; accord, confirmée, hors accord (ligne « Mots à connaître » de la fiche PEC, visible même sans séance hors accord) ; mémoire de séances (à côté du lien d'impression) ; avoir (à côté du bouton « Annuler par un avoir » des deux écrans de facture). `mémoire de séances` est une NOUVELLE entrée du glossaire (15 notions), texte inventé. AUCUNE aide n'est posée DANS une boîte de dialogue (hors accord, avoir, accord) : une feuille ouverte sur une boîte n'a pas été éprouvée dans Chrome. La liste de mots interdits (conseil médical ou juridique) est une liste de garde, pas une relecture | À CONFIRMER | P3 |
| D-151 | 30 clés `TODO_AR` de plus | S-UI-4a ajoute 30 clés (checklist, entrée « Aide », états vides, glossaire « mémoire », « Mots à connaître ») et modifie le texte de `agenda.vide` ; `ar.json` les porte en `TODO_AR` (parité des clés testée). À traduire avant l'ouverture de l'arabe, avec les autres (M-6) | AVANT OUVERTURE DE L'ARABE | P2 |
| D-152 | e2e de S-UI-4a non écrits ; e2e d'accueil à rejouer avec le NOUVEAU back | `PremiersPasE2E` et `IsolationPremiersPasE2E` (plan E1) restent au testeur. Avec le back livré, l'accueil de tout cabinet neuf affiche la checklist EN TÊTE (les testids existants sont conservés, le contenu descend) : rejouer au moins `MobileShellE2E`, `ConnexionE2E`, `RevueS1E2E`, puis la suite complète. Les e2e qui lisent un TEXTE de liste vide : `PatientsE2E` ligne 124 (« Aucun patient ne correspond à cette recherche. », cas RECHERCHE, inchangé) et `AgendaFicheMobileE2E` ligne 251 (« Rien de prévu », « Planifier une série », inchangés) ; les autres lisent des testids conservés (`patients-vide`, `agenda-vide`, `pec-aucune`, `caisse-vide`, `impayes-vide`). Aucun e2e modifié | AVANT LA REVUE | P2 |
| D-153 | Bundle initial : marge toujours nulle | 4a ne change PAS le bundle initial (340 974 octets mesurés, égal à la limite consignée) : tout le code neuf est dans des chunks chargés à la demande (+11 279 octets de JavaScript au total, hors initial). Marge nulle : le prochain ajout au shell, à `app.config.ts` ou aux routes dépassera ; la limite n'a pas été relevée (D-21) | À DÉCIDER (CEO) | P2 |
| D-154 | `PUT /moi/premiers-pas/masquage` accepte `1`, `2`, `"true"` (coercition Jackson) | Revue S-UI-4a : le simulateur du front annonce 400, le serveur répond 200 et masque. Sans effet de sécurité (préférence propre à l'utilisateur, idempotente, aucune donnée de santé). Correction recommandée : limiter la coercion Boolean par `Jackson2ObjectMapperBuilderCustomizer` (`coercionConfigFor(LogicalType.Boolean)`), valider par `mvn verify` complet, ajouter un test 400 pour `1` et `"true"` ; sinon aligner le simulateur et l'OpenAPI | AU FIL DE L'EAU | P3 |
| D-155 | `IsolationPremiersPasE2E` dépend peut-être de l'état du cabinet de démonstration | Le test lit la progression du kiné du cabinet de démo A ; s'il est à 5 sur 5, ce `GET` écrit la visite de fin (D-139) : dépendance possible à l'ordre d'exécution (hypothèse non vérifiée). À remplacer par deux cabinets neufs (`Fixtures.creerCabinetNeuf`) | AU FIL DE L'EAU | P3 |
| D-156 | 409 `CONFLIT_UNICITE` non décrit dans l'OpenAPI pour les deux routes `moi/premiers-pas` | Voir D-140 (course à la première écriture) ; documenter la réponse et tester la concurrence | AU FIL DE L'EAU | P3 |
| D-157 | `IsolationFacturePecLot2E` n'est jamais exécutée | Son nom ne finit pas par `E2E` : surefire l'ignore (constat du testeur, hors S-UI-4a). À renommer puis rejouer sur pile neuve | AVANT LA REVUE DE LA PROCHAINE STORY FACTURE | P2 |
| D-158 | S7a lot 1 (back) : le cœur du lot 2 n'existe pas | Livré : déclarations vides, liste « À déclarer », ajout et retrait de factures avec totaux, garde d'avoir (`FACTURE_DECLAREE`), `FactureRef.declaration`, seuil d'alerte (T1 à T3). NON fait : confirmer (code DEC), déposer, terminer, impressions en lot, route `fichier`, `PecPourDeclaration.marquerDeposees`, tout le front et les e2e. Les chemins du lot 2 sont au contrat 0.12.0 (`x-livraison: S7a lot 2 ... NON livré`) et absents du code (test de contrat). `AuditAction.TRANSITION_DECLARATION` est au contrat et pas encore dans l'énumération du code | LOT 2 | P1 |
| D-159 | Route du seuil d'alerte : PATCH et non PUT | Le plan S7a (sections 7 et 10) écrit `PUT /cabinet/parametres` ; la route existante, déjà au contrat depuis S3, est `PATCH /cabinet/parametres` : le champ `seuilAlerteDeclarationJours` y a été ajouté (aucune seconde route). À corriger dans `plan-S7a.md` section 7 et `stories.md` L1.14 (déjà signalé en section 14 pour la permission) | ALIGNEMENT DES DOCUMENTS (PLAN SECTION 14) | P3 |
| D-160 | Prédicat de proposition : le JPQL de la facturation nomme l'entité `DeclarationFacture` par son nom | `FactureRepository.PROPOSABLE` contient `not exists (select 1 from DeclarationFacture l ...)` : aucune dépendance de CODE de la facturation vers la déclaration (ArchUnit `s7a_facturation_et_priseencharge_n_importent_rien_de_declaration` passe, Spring Data valide la requête au démarrage), mais un couplage de NOM caché. C'est le moyen retenu par le plan (section 8) pour ne pas charger l'historique des factures déjà déclarées. Si l'entité est renommée, l'application ne démarre plus (détecté, pas silencieux). Alternative propre si cela gêne : une vue SQL `facture_declarable` en V9 | ACCEPTÉ (2026-11-29) : filet = validation Hibernate au démarrage + `ProposablesCoherenceTest`, voir ADR-031 amendement v0.2 | P3 |
| D-161 | `ADeclarerItem.autreBureau` est toujours faux | Le contrat (plan section 7) le porte, mais les propositions d'un brouillon ne listent que son bureau et comptent les autres dans `nbAutreBureau` : le champ n'a aucune valeur utile aujourd'hui (documenté dans le contrat). À retirer du contrat avant que le front ne s'y appuie, ou à utiliser (lister les autres bureaux en grisé) | RETRAIT NON FAIT (2026-11-29) : le front référence le champ (`declaration.models.ts`, `mock-declaration.ts` et son spec, `declaration.fixtures.ts`), pas de changement de contrat sans lui ; à retirer du contrat, du back (`ADeclarerController`, `VuesDeclaration`) et du front ENSEMBLE, au lot 2 | P3 |
| D-162 | La liste « À déclarer » charge toutes les factures proposables avant de tronquer à 500 | Le tri par bureau (celui de la PEC) se fait en mémoire : `proposables()` rend toutes les factures non déclarées du cabinet, bornées par le métier (un kiné libéral : quelques dizaines à quelques centaines), la troncature à 500 ne borne que la réponse. Les comptes de la pastille, eux, sont des `COUNT` SQL. Test de la borne : 501 factures. A revoir si un cabinet accumule des milliers de factures non déclarées | SI UN CABINET DÉPASSE 500 FACTURES NON DÉCLARÉES | P3 |
| D-163 | `ck_decl_fact_retrait` plus strict que le plan | Le plan écrit `CHECK (retiree = (retiree_le IS NOT NULL AND retiree_par IS NOT NULL))` ; V8 ajoute « un lien actif ne porte ni date ni auteur de retrait » (sinon une date sans auteur passait). Aucun effet sur le code (le service pose les trois champs ensemble) ; testé | AUCUNE | P3 |
| D-164 | `ContratOpenApiTest` ne compare pas les types ni les `$ref` d'énumération | `RefDeclaration.statut` est un `String` côté code (la facturation ne peut pas importer `StatutDeclaration`, R4b) et un `$ref: StatutDeclaration` au contrat ; la comparaison des schémas ne regarde que propriétés, `required` et `nullable` (limite connue d'ADR-008). Le front lit le contrat | AU FIL DE L'EAU | P3 |
| D-165 | Amendements ADR (T0) non écrits | Le plan S7a section 1 annonce les amendements d'ADR-016 (clé de la suite DECLARATION = année), ADR-024 (ordre des verrous v0.5 : praticien, PEC triées, rendez-vous, encaissement, déclaration, compteur), ADR-005 (`DECLARATION_GERER`) et ADR-029 (deux ports) pour « le premier commit de documentation » : ils ne sont pas faits par cette livraison back. L'ordre des verrous du code (commentaires de `DeclarationService`, `PecPourDeclaration`, `DeclarationRepository`) est celui de la section 6 du plan | RÉSOLU (2026-11-29) : amendements écrits en fin d'ADR-005, ADR-016, ADR-024, ADR-029 et ADR-031 | P2 |
| D-166 | Le compteur de requêtes mesure les statements d'Hibernate seulement | `DetailRequetesConstantesTest` lit `Statistics.getPrepareStatementCount()` : il ne voit pas les requêtes de `JdbcTemplate` (numérotation, lot 2) ni celles de Spring Session. Suffisant pour le détail et la liste (Spring Data seulement) ; à compléter avec un compteur JDBC (datasource-proxy) pour les impressions en lot du lot 2 | LOT 2 (T6) | P3 |
| D-167 | Front S7a lot 1 : bundle initial, marge de 125 octets seulement | Mesuré 340 849 octets (limite 340 974, rien consigné). La compensation prévue (regrouper caisse, impayés, encaissements/:id et recus/:id) est faite, mais trois détails la rendent fragile : (1) le groupe `{ path: '' }` de `app.routes.ts` DOIT rester la dernière route de la coquille ; (2) la garde ENCAISSER est posée sur le groupe, JAMAIS dans `encaissement.routes.ts` (importer la garde y fait éclater un chunk de 310 octets dans l'initial) ; (3) `CaisseJourComponent` y est importé statiquement (un point d'entrée paresseux sans ngx-translate fait éclater le chunk commun, +430 octets ; même leçon que `ui.routes.ts`). Les actions et la ressource d'audit de la déclaration sont dans `core/api/audit-declaration.ts` pour la même raison (+137 octets sinon). Le lot 2 doit se mesurer avant chaque commit | LOT 2 | P1 |
| D-168 | Étape « Déclaration » du stepper : pas de date de dépôt | `FactureRef.declaration` (`RefDeclaration`) ne porte que `id`, `codeAffiche` et `statut` : l'étape dit « Déclaration DEC/11/2026/001 déposée » au lieu de « Déposée le jj/mm/aaaa » (plan 12.2). Il faut `dateDepot` dans `RefDeclaration` (contrat, lot 2) ou une lecture de la déclaration | LOT 2 (T5) | P2 |
| D-169 | Mock des déclarations : cas du serveur non reproduits | Le mock ne sait pas répondre `FACTURE_HORS_CNAM` (aucune facture de séance hors PEC dans son état) : un identifiant qui n'est pas une facture PEC répond 404. Le mode « facturation réelle » ne s'obtient que par `?mock=reel` (jamais en production : `intercepteursMock` vide). Les ancienneté et alertes du mock suivent la date du jour | si le mock sert aux e2e | P3 |
| D-170 | Pastille du menu Déclarations : relue seulement en entrant ou en sortant de `/declarations` | Après une facture émise ou une déclaration modifiée ailleurs, le nombre reste celui de la dernière lecture (ouverture de session, ou navigation vers ou depuis les écrans de déclaration). Pas d'événement de rafraîchissement depuis la fiche PEC ni la caisse | quand la sœur s'en plaint | P3 |
| D-171 | « À déclarer » : un seul geste (créer le brouillon du bureau) ; pas d'ajout vers une déclaration existante depuis cet écran | Le parcours « ajouter à une déclaration déjà ouverte » passe par le détail de celle-ci (boîte « Ajouter des factures »). `ADeclarerItem.autreBureau` n'est jamais utilisé (toujours faux côté serveur, D-161) ; l'écran regroupe par bureau lui-même | à valider avec la sœur | P3 |
| D-172 | Catalogue de déblocage : textes du lot 2 écrits sans écran | `DECLARATION_VIDE` (lien « Ajouter des factures » sans action fournie), `DECLARATION_INCOMPLETE` (la liste des factures du contrat n'est pas affichée) et `DECLARATION_FIGEE` sont au catalogue d'avance ; `TRANSITION_INTERDITE` garde son texte « l'état de la PEC a changé » : à décliner pour une déclaration (raison fournie par l'écran) avec la confirmation du lot 2 | LOT 2 (T4, T5) | P2 |
| D-173 | Tests `expect(route.canActivate).toContain(permissionGuard)` passent en silence si `canActivate` est absent | Constaté par mutation (garde retirée de la route `declarations` : le test passait). Corrigé pour S7a (`toEqual([permissionGuard])`) ; le même motif reste dans `app.routes.spec.ts` (routes `factures/:id`, `pec/:id/memoire`, `factures-pec/:id`) | prochaine retouche des routes | P2 |
| D-174 | Écrans de déclaration : détail non paginé, colonnes fixes, pas de tri ni de filtre de statut | Jusqu'à 200 factures dans un seul tableau (borne du serveur) ; la liste ne filtre pas par statut (au lot 1 seuls des brouillons existent). Vérifié en Chrome à 390 et 1366 px avec 2 factures seulement ; non mesuré à 200 lignes | LOT 2, retour de la sœur | P3 |
| D-175 | Pastille du menu Déclarations : `<span aria-label>` sans rôle, lecteurs d'écran peu fiables | Un `aria-label` sur un `<span>` sans rôle n'est pas annoncé de façon fiable : remplacer par un texte masqué visuellement (`visually-hidden`) lu par les lecteurs d'écran, et ajouter le test `doitChangerMotDePasse` qui tue le mutant P2 | LOT 2 | P3 |
| D-176 | Pas de test unitaire de `basculer` à 50 | La bascule tableau/cartes ou le seuil de 50 n'est pas testé à la borne : le mutant B5 survit. Ajouter un test unitaire de `basculer` à 50 (juste avant et juste à la borne) | LOT 2 | P3 |
| D-177 | Engagement bundle (complète D-167) : mesurer avant chaque commit du lot 2 | Mesurer le poids (`npm run build:poids`) avant CHAQUE commit du lot 2 ; prévoir une seconde compensation (autre regroupement paresseux) ou un arbitrage écrit du CEO pour relever la limite, la marge n'étant que de 125 octets | LOT 2 (chaque commit) | P2 |
