# Plan S3 : agenda avec série de séances

Version 0.2 (2026-11-15) : ajoute le praticien (impact « S3 » de `stories.md`). Passages nouveaux ou modifiés marqués (v0.2).
Dépend de : S2 (patient). ADR : 002, 005, 006, 008, 009, 010, 011, 012 (amendement), 020. Hypothèses : H5 (revue), H5b, H10. Contrat : `openapi.yaml` (tag agenda). Questions au PO : double réservation et sens de « confirmer » (ADR-012).

## 0. Constat et choix de migration (v0.2)
Dépôt au 2026-11-15 : seule la migration V1 existe ; `rendezvous` n'est pas codé. Deux variantes :
- **Variante A (par défaut, S3 pas encore codée)** : le praticien est posé dans `V3` elle-même (section 1). Aucune migration corrective.
- **Variante B (si S3 a été codée et déployée avec des données)** : migration additive `V4__praticien_non_null.sql` : (1) `ADD COLUMN praticien_id UUID` si absente, NULL autorisé ; (2) remplissage : pour chaque cabinet n'ayant qu'UN KINE actif, `UPDATE ... SET praticien_id = <ce KINE>` sur `serie_seances` et `rendez_vous` ; si un cabinet a plusieurs KINE ou aucun, la migration échoue avec un message listant les cabinets (jamais de choix arbitraire sur des données réelles) ; (3) `ALTER COLUMN praticien_id SET NOT NULL` ; (4) contraintes et index de la section 1. Aucune perte, rejouable en test sur une base préremplie.
Pourquoi NOT NULL et non « nullable » demandé par le PO : voir ADR-020 point 2 (la contrainte d'exclusion ne protégerait pas les lignes sans praticien).

## 1. Migration Flyway
`V3__agenda_series_rendez_vous.sql` :
- `CREATE EXTENSION IF NOT EXISTS btree_gist;` (extension « trusted » : OK pour le propriétaire du schéma ; à vérifier dans l'image Postgres choisie).
- `serie_seances` : `jours_semaine VARCHAR(40)` (liste d'énumérations `DayOfWeek` séparées par des virgules), `nombre` CHECK 1..30, `duree_minutes` CHECK 5..240. (v0.2) `praticien_id UUID NOT NULL`.
- `rendez_vous` : CHECK `fin > debut`, CHECK statut, FK patient, praticien, serie ; contrainte d'exclusion de l'ADR-012 (déjà par `praticien_id`) ; index `(cabinet_id, debut)`, `(patient_id)`, (v0.2) `(cabinet_id, praticien_id, debut)` pour l'agenda filtré. (v0.2) `praticien_id UUID NOT NULL`.
- (v0.2) Clés étrangères composites (ADR-020 point 3, `UNIQUE (id, cabinet_id)` posé en V2 sur `patient` et `utilisateur`) : `FOREIGN KEY (praticien_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id)` et `FOREIGN KEY (patient_id, cabinet_id) REFERENCES patient (id, cabinet_id)` sur `serie_seances` et `rendez_vous`.
- Permissions du rôle applicatif : pas de `DELETE` sur `rendez_vous` (l'annulation est un statut).

## 2. Back : fichiers
- `rendezvous/domain/` : `SerieSeances`, `RendezVous` (`@TenantId`, `@Version`), `StatutRendezVous` (méthode `occupeLeCreneau()`), `RendezVousRepository` (`findOverlapping(praticienId, debut, fin, exclureId)`, `findByPeriode` avec filtres dont `praticienId` facultatif), `SerieSeancesRepository`.
- `rendezvous/service/` : `GenerateurSerie` (fonction pure : paramètres + `ZoneId` => liste d'occurrences, testable sans Spring), `SerieService` (simuler, créer en une transaction, `SAUTER` ou `REFUSER`), `RendezVousService` (lister, déplacer, réaffecter, changer de statut), `PraticienResolver`.
- (v0.2) `PraticienResolver` (règles de l'ADR-020 point 4) s'appuie sur le port `Praticiens` du module `utilisateur` : `Optional<PraticienInfo> actif(UUID id, UUID cabinetId)` et `List<PraticienInfo> actifs(UUID cabinetId)`. `rendezvous` ne touche jamais le repository `utilisateur` (ADR-001, ArchUnit). Erreurs : id inconnu, inactif, autre cabinet ou rôle SECRETAIRE => 400 `VALIDATION_ERROR` avec `praticienId` / `PRATICIEN_INVALIDE` (pas 404 : l'id est dans le corps, pas dans l'URL) ; absent et ambigu => `praticienId` / `REQUIRED`.
- (v0.2) `utilisateur/service/PraticienService` (implémente `Praticiens`) et `utilisateur/api/PraticienController` : `GET /api/v1/praticiens`, permission `AGENDA_LIRE`, renvoie `{id, nom, prenom}` des KINE actifs, triés par nom ; non audité (aucune donnée patient).
- `rendezvous/api/` : `SerieController`, `RendezVousController`, DTO records ; (v0.2) `RendezVous` renvoie `praticien: {id, nom, prenom}` (résolu par lot via `Praticiens`) et un `PatientResume` obtenu via `PatientResumeLecture` (pas de jointure inter-module).
- `commun/erreur/` : traduction de `DataIntegrityViolationException` sur la contrainte d'exclusion en 409 `CRENEAU_OCCUPE` (avec relecture des conflits).
- Permissions : `AGENDA_LIRE`, `AGENDA_ECRIRE` (KINE et SECRETAIRE). Audit : `CREATE_SERIE` (details : nombre, serieId, (v0.2) praticienId), `LIST_RDV` (details : période, (v0.2) praticienId du filtre s'il y en a un), `UPDATE_RDV` (details : ancien/nouveau statut ou déplacement, (v0.2) ancien/nouveau praticienId en cas de réaffectation ; sans nom de patient).
- Règles : `to - from <= 31 jours` ; patient existant et du même cabinet (sinon 404) ; déplacement/retour à un statut actif vérifie la disponibilité CHEZ LE PRATICIEN CIBLE ; passage à ABSENT/ANNULE libère le créneau (hors contrainte) ; la série n'est jamais modifiée par un déplacement. (v0.2) `GET /rendez-vous` sans `praticienId` : tous les praticiens du cabinet ; avec : seulement lui (id d'un autre cabinet => liste vide, pas d'erreur, pas de fuite).
- (v0.2) Réaffectation : `PATCH /rendez-vous/{id}` avec `praticienId` change le praticien de CE rendez-vous (pas de la série) ; sans `debut` changé, le conflit est tout de même vérifié chez le nouveau praticien.
- Horloge `Clock` injectée. Pas d'interdiction de planifier dans le passé (rattrapage de saisie) : décision à confirmer au terrain.

## 3. Tests à écrire en premier
Unitaires (`GenerateurSerieTest`, sans Spring) :
1. Critère 1 : 10 séances, lun/mer/ven, 09:00, 30 min, début 2026-12-07 (un lundi) => 10 occurrences : 7, 9, 11, 14, 16, 18, 21, 23, 25, 28 décembre ; fin = début + 30 min.
2. Début un mardi => première occurrence le mercredi ; un seul jour par semaine ; `nombre=1` ; `nombre=31` rejeté ; jours dupliqués dédoublonnés.
3. Fuseau `Africa/Tunis` : heure locale 09:00 => instant UTC 08:00 ; pas de dépendance au fuseau JVM.
3b. (v0.2) `PraticienResolverTest` (Mockito sur le port `Praticiens`) : un seul KINE actif => lui ; id fourni valide => lui ; id d'une SECRETAIRE, d'un KINE inactif ou d'un autre cabinet => `PRATICIEN_INVALIDE` ; deux KINE + acteur KINE sans id => l'acteur ; deux KINE + acteur SECRETAIRE sans id => `REQUIRED` ; zéro KINE actif => `PRATICIEN_INVALIDE`.
Intégration (Testcontainers, deux cabinets, patients fictifs) :
4. Critère 1 : `POST /series` => 201, 10 rendez-vous PLANIFIE, visibles par `GET /rendez-vous?from&to` ; `CREATE_SERIE` auditée ; (v0.2) chaque rendez-vous porte le praticien déduit (cabinet à un seul KINE, sans `praticienId` dans la requête).
5. Critère 2 : rendez-vous déjà posé le 9 décembre à 09:00 ; `simulation` marque 1 conflit ; `POST /series` (défaut `REFUSER`) => 409 `CRENEAU_OCCUPE` listant la date, **aucune ligne créée** ; avec `SAUTER` => 9 créés et `datesSautees` renseignée ; course simulée (insertion concurrente entre vérification et écriture) => contrainte d'exclusion déclenche 409 et rollback complet.
6. Critère 3 : `PUT statut ABSENT` ou `ANNULE` => reste en base, apparaît avec `inclureInactifs=true`, absent avec `false`, et un nouveau rendez-vous peut prendre le même créneau ; retour à PLANIFIE sur créneau repris => 409.
7. Critère 4 : `PATCH` déplace seulement ce rendez-vous (autres lignes et `serie_seances` inchangées) ; déplacement sur créneau occupé => 409 ; verrou `version` périmé => 409 `VERSION_CONFLICT`.
8. Critère 5 : liste semaine triée par début, contient prénom et nom du patient et `patient.id` (lien vers la fiche) ; période > 31 jours => 400.
9. Critère 6 : cabinet B ne voit rien ; 404 sur `PATCH`, `PUT statut`, création de série avec un `patientId` du cabinet A ; contrainte d'exclusion ne confond pas les cabinets (mêmes heures dans A et B : OK).
10. Permissions : secrétaire peut créer et lister ; non authentifié 401 ; test paramétré par la matrice.
11. Audit : chaque cas d'usage écrit sa ligne ; si l'audit échoue, l'opération échoue.
12. Contrat : OpenAPI agenda à jour (dont `praticien`, `/praticiens`, `praticienId` de `PATCH`).
Nouveaux tests multi-praticiens (v0.2, base avec cabinet A à deux KINE actifs et un KINE inactif) :
13. Conflit par praticien : même créneau chez deux praticiens différents => 201 des deux côtés ; même praticien => 409 ; la simulation de série marque les conflits du praticien demandé seulement ; la contrainte d'exclusion (SQL direct) laisse passer deux praticiens et refuse le même.
14. Filtre : `GET /rendez-vous?praticienId=P1` ne renvoie que P1 ; sans filtre : tous ; `praticienId` d'un autre cabinet => liste vide ; `praticienId` mal formé => 400 `INVALID_FORMAT`.
15. Réaffectation : `PATCH` avec `praticienId=P2` libre => 200, `UPDATE_RDV` avec l'ancien et le nouveau praticien ; P2 occupé => 409 `CRENEAU_OCCUPE` ; P inactif ou d'un autre cabinet => 400 `PRATICIEN_INVALIDE`.
16. `GET /praticiens` : KINE actifs du cabinet seulement (ni la secrétaire, ni l'inactif, ni l'autre cabinet) ; accessible à la secrétaire ; 401 sans session.
17. Création de série par une secrétaire avec deux KINE actifs et sans `praticienId` => 400 `REQUIRED` sur `praticienId` ; par un KINE sans `praticienId` => série à son nom.
18. Intégrité : insertion SQL directe d'un `rendez_vous` avec un `praticien_id` d'un autre cabinet => refusée par la clé étrangère composite. Un praticien désactivé conserve ses rendez-vous passés et futurs visibles ; la création de nouveaux rendez-vous à son nom est refusée.
19. Cas documenté (non empêché) : un même patient à la même heure chez deux praticiens => accepté (test nommé `patient_simultane_chez_deux_praticiens_est_accepte`).
20. Variante B seulement (si activée) : test de migration `V4` sur base préremplie (cabinet à un KINE : rempli ; cabinet à deux KINE : migration échoue avec la liste).

## 4. Front : fichiers
- `core/api/agenda.models.ts` (v0.2 : `PraticienResume`, `RendezVous.praticien`).
- (v0.2) `core/api/praticiens.service.ts` : `GET /praticiens` mis en cache de session (signal), rechargé à la connexion.
- `features/agenda/` :
  - `agenda.store.ts` (signals : période affichée, mode jour/semaine, (v0.2) `praticienFiltre` : `null` = tous, rendez-vous groupés par jour via `computed`, chargement, erreurs). Défaut du filtre : si l'utilisateur est KINE et qu'il y a plusieurs praticiens, lui-même ; sinon `null`.
  - `agenda-page.component.*` (barre : précédent/suivant/aujourd'hui, bascule jour/semaine, bouton « Nouvelle série », (v0.2) sélecteur de praticien affiché SEULEMENT si `praticiens().length > 1`).
  - `agenda-semaine.component.*` et `agenda-jour.component.*` (jours en colonnes ou liste ; chaque rendez-vous : heure, nom du patient en `routerLink` vers `/patients/:id`, pastille de statut, (v0.2) nom du praticien affiché seulement si plusieurs praticiens ; actions via menu : marquer effectué, absent, annulé, déplacer). CSS en propriétés logiques ; en mobile, un jour par écran (H10).
  - `serie-dialog.component.*` (patient via recherche réutilisant `PatientsStore`, nombre, jours de semaine en cases à cocher, heure, durée, date de début, (v0.2) liste « praticien » visible seulement si plusieurs praticiens, présélectionnée sur le praticien du filtre ; bouton « Vérifier » appelant `simulation`, tableau des dates avec conflits en évidence, choix « Ajuster » (retour au formulaire) ou « Créer en sautant les conflits », puis « Créer »).
  - `deplacer-dialog.component.*` (date, heure, (v0.2) praticien si plusieurs ; affiche l'erreur de créneau occupé).
- Routes `/agenda` (par défaut après connexion), garde `AGENDA_LIRE`.
- i18n : `agenda.*`, `serie.*`, `statut.*`, (v0.2) `praticien.*`, `error.PRATICIEN_INVALIDE`, noms de jours via `Intl` selon la locale active.
Tests front d'abord : store (groupement par jour, changement de semaine recharge, (v0.2) changement de filtre praticien recharge avec `praticienId`, `null` n'envoie pas le paramètre), dialogue de série (validation de nombre 1 à 30, affichage des conflits après simulation, aucune création tant que « Créer » n'est pas cliqué, (v0.2) liste de praticiens absente avec un seul praticien et obligatoire pour une secrétaire avec plusieurs), semaine (lien patient correct, ordre des heures), erreur 409 affichée via `error.CRENEAU_OCCUPE`, RTL (test e2e critère 7 : bascule `ar`, `dir=rtl`, pas de débordement horizontal, capture).

## 5. E2E
Scénario démo : se connecter en secrétaire, ouvrir un patient fictif, créer une série de 10 séances (conflit volontaire testé en simulation), voir la semaine, déplacer une séance, marquer une séance ABSENT, basculer en arabe et contrôler l'affichage RTL. (v0.2) Variante « deux praticiens » (profil `demo-2-praticiens` ou jeu de test dédié, données fictives) : même créneau chez deux praticiens accepté ; filtre par praticien ; aucun sélecteur dans le jeu à un seul praticien.

## 6. Ordre des tâches
1. `GenerateurSerie` en TDD (1 à 3), `PraticienResolver` (3b). 2. V3 et entités, `findOverlapping`, contrainte, clés composites (5, 6, 13, 18 en base). 3. Port `Praticiens` + `GET /praticiens` (16), `SerieService` (4, 5, 17), `RendezVousService` (6, 7, 8, 14, 15). 4. Isolation, permissions, audit, contrat (9 à 12, 19). 5. Front en parallèle dès l'étape 1 sur le contrat : store, semaine/jour, dialogue de série, déplacement, sélecteur de praticien. 6. E2E dont RTL. 7. `mvn verify`, `npm test`, revue.

## 7. Définition de fini
Critères 1 à 7 de S3 testés ; tests 13 à 19 verts ; mesure O3 préparée (le formulaire de série permet « patient + série de 10 » en moins de 2 minutes : à chronométrer en test utilisateur) ; ADR-012 questions ouvertes tranchées ou notées ; aucun écran n'affiche de sélecteur de praticien quand il n'y en a qu'un.

## 8. Évolution attendue de S1 (v0.2, détail dans ADR-020 et dans l'addendum de `plan-S1-auth-roles-audit.md`)
S3 n'exige AUCUNE modification de S1 sauf le port `Praticiens` et `GET /praticiens` (module `utilisateur`, livrés avec S3). La création de comptes KINE supplémentaires (S1c) n'est nécessaire qu'à la confirmation du multi-praticiens (QO-14, QO-37) ; jusque-là, un deuxième KINE ne peut être créé que par la commande d'administration ou le jeu de test, ce qui suffit pour tester S3.

## 9. Risques
- Extension `btree_gist` indisponible chez l'hébergeur : à vérifier dans l'ADR-003 (Postgres auto-géré : disponible).
- Évolution S4 : ajout de `pec_id` et `hors_accord` par migration additive ; aucun changement de contrat cassant ; `rendezvous` définit le port `ControleAccord` et `priseencharge` l'implémente (pas de cycle).
- Hypothèse H5 invalide au-delà de « plusieurs praticiens » (salles, matériel partagé) : une salle nécessiterait une seconde dimension d'exclusion ; non planifié.
- (v0.2) Désactivation d'un KINE ayant des rendez-vous futurs : règle de S1c (autorisée, avertissement, réaffectation unitaire) ; en attendant, un KINE ne se désactive que par la commande d'administration.
- (v0.2) Un praticien par défaut implicite peut surprendre quand un cabinet passe de un à deux KINE : à l'ajout du deuxième KINE, les séries existantes gardent leur praticien (stocké), seules les NOUVELLES créations demandent un choix ; message d'information à prévoir à l'écran lors de ce passage.
