# Plan S3 : agenda avec série de séances (durée variable)

Version 0.3 (2026-11-15) : aligné sur le PRD v0.4 (QO-13 : durée de créneau variable ; QO-38 : série sans PEC). Remplace la v0.2 ; passages nouveaux ou modifiés marqués (v0.3).
Dépend de : S2 (patient, port `PatientResumeLecture`, `ConflitAvecDetails`) et de la dette `overview.md` section 11 (B1). ADR : 002, 005 (amendement v0.3 : permission `CABINET_PARAMETRER`), 006, 008, 009, 010, 011, 012 (amendement v0.3), 020, **022 (nouveau : durée variable et exclusion sur l'intervalle réel)**. Hypothèses : H5, H5b, H10, H23. Contrat : `openapi.yaml` v0.5.0 (tags agenda, cabinet ; S3-17 jours fériés HORS S3, décision CEO du 2026-11-20, story S3b après S4). Aucune donnée réelle.

## 0. Constat, vérification demandée par le PRD et ce qui change

Dépôt au 2026-11-15 : migration V1 seulement ; `rendezvous` n'est pas codé (variante A de la v0.2 : tout est posé dans `V3`, aucune migration corrective ; la variante B est supprimée de ce plan : S3 n'a jamais été codée).

**Vérification de la durée variable (demandée par le PO) : conclusion.** Le modèle de la v0.2 stockait déjà `debut` et `fin` et une contrainte d'exclusion sur `tstzrange(debut, fin)` : il ne suppose AUCUN pas fixe de 30 minutes. Les trois points faibles trouvés, tous corrigés ici :
1. La v0.2 ne permettait de changer une durée que EN MÊME TEMPS que `debut` (`DeplacerRendezVous.debut` obligatoire) : S3-13 (durée seule) était impossible. `PATCH` accepte désormais `dureeMinutes` seul.
2. `serie_seances.duree_minutes` n'était pas optionnel dans la requête et aucun paramètre du cabinet n'existait (S3-11). Ajout de `cabinet.duree_seance_defaut_minutes` et de `GET/PATCH /cabinet/parametres`.
3. `jours_semaine VARCHAR(40)` était trop court : les sept jours en toutes lettres séparés par des virgules font 56 caractères. Porté à 80.
Aucune de ces vérifications n'a été exécutée (l'architecte ne code) : l'analyse de la contrainte d'exclusion est dans ADR-022 et son script de test (`ContrainteCreneauTest`) est la PREMIÈRE tâche de la story ; s'il échoue sur un point, la migration est corrigée avant tout autre code.

| # | Changement (v0.3) | Critères |
|---|---|---|
| 1 | Durée : défaut du cabinet, par série, par séance ; `fin` seule vérité ; bornes 5 à 480 min | S3-11, 12, 13, 16 |
| 2 | Conflit sur l'intervalle réel `[debut, fin)` ET par praticien, avec les mêmes règles en Java et en base | S3-2, 10, 14 |
| 3 | Contrainte d'exclusion nommée `ex_rendez_vous_creneau` ; `CHECK (fin > debut)` indispensable (intervalle vide) | ADR-022 |
| 4 | Série sans PEC : rien à faire en S3 (`pec_id` est ajouté par la migration de S4) ; aucun compteur ni alerte PEC dans S3 | S3-15 |
| 5 | Paramètres du cabinet : `GET/PATCH /cabinet/parametres`, permission `CABINET_PARAMETRER` | S3-11, 12 |
| 6 | Dépendance `cabinet` -> `audit` (audit des paramètres) : port `FuseauCabinet` dans `audit` pour supprimer `audit` -> `cabinet` | ArchUnit |
| 7 | Prérequis front E-7 : dates et heures affichées dans le fuseau du cabinet | dette avant S3 |
| 8 | `PraticienResolver` vit dans `utilisateur.service` (réutilisé par S4 pour le responsable de PEC) | ADR-020 |

## 1. Migration Flyway
`V3__agenda_series_rendez_vous.sql` (droits du rôle applicatif explicites, comme V1) :
- `CREATE EXTENSION IF NOT EXISTS btree_gist;` Extension « de confiance » : `kine_owner` a `CREATE` sur la base dans l'image de test (`GRANT ALL ON DATABASE`, `init-roles.sql`) et le propriétaire de Compose est le superutilisateur de l'image : suffisant, à confirmer par le premier démarrage. Si l'hébergeur final l'interdit : S3 bloquée (ADR-003).
- `ALTER TABLE cabinet ADD COLUMN duree_seance_defaut_minutes INT NOT NULL DEFAULT 30 CONSTRAINT ck_cabinet_duree_defaut CHECK (duree_seance_defaut_minutes BETWEEN 5 AND 480)`.
- `serie_seances` : `id`, `cabinet_id`, `patient_id`, `praticien_id UUID NOT NULL`, `nombre SMALLINT CHECK (nombre BETWEEN 1 AND 30)`, `jours_semaine VARCHAR(80)` (valeurs `DayOfWeek` séparées par des virgules), `heure_debut TIME`, `duree_minutes INT NOT NULL CHECK (duree_minutes BETWEEN 5 AND 480)`, `date_debut DATE`, `created_by UUID NOT NULL`, `created_at` ; `UNIQUE (id, cabinet_id)` ; clés étrangères composites `(patient_id, cabinet_id) -> patient(id, cabinet_id)` et `(praticien_id, cabinet_id) -> utilisateur(id, cabinet_id)`.
- `rendez_vous` : `id`, `cabinet_id`, `patient_id`, `praticien_id NOT NULL`, `serie_id` NULL, `debut TIMESTAMPTZ`, `fin TIMESTAMPTZ`, `statut VARCHAR(10) CHECK IN (PLANIFIE, EFFECTUE, ABSENT, ANNULE)`, `created_at`, `updated_at`, `version` ; `CONSTRAINT ck_rdv_fin_apres_debut CHECK (fin > debut)` ; `CONSTRAINT ex_rendez_vous_creneau EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&) WHERE (statut IN ('PLANIFIE','EFFECTUE'))` ; clés étrangères composites (patient, praticien, `(serie_id, cabinet_id) -> serie_seances`) ; `UNIQUE (id, cabinet_id)` et `UNIQUE (id, patient_id, cabinet_id)` (clés étrangères composites de S4 et de S6a) ; index `(cabinet_id, debut)`, `(cabinet_id, praticien_id, debut)`, `(patient_id)`, `(serie_id)`.
- Droits : `serie_seances` SELECT, INSERT ; `rendez_vous` SELECT, INSERT, UPDATE (annuler = statut, jamais DELETE). Test : DELETE refusé.
- Pas de `pec_id` ici (S4).

## 2. Back : fichiers
- `cabinet/` (v0.3) : `ParametresCabinet` (record : `fuseau`, `dureeSeanceDefautMinutes`), `CabinetService.parametres(cabinetId)` / `modifierParametres(...)` (audit `UPDATE_CABINET_PARAMETRES`, `details = {champ: {ancien, nouveau}}`), `api/CabinetController` (`GET /cabinet/parametres` `AGENDA_LIRE` ; `PATCH` `CABINET_PARAMETRER`) ; le cabinet est toujours celui du principal (aucun identifiant de cabinet dans l'URL). `Cabinet` gagne le champ et sa validation (`ReglesDuree`).
- `audit/service/FuseauCabinet` (port, une méthode `ZoneId fuseau(UUID cabinetId)`) implémenté par `CabinetService` ; `AuditController` l'utilise à la place de `CabinetService` : supprime le cycle `audit` <-> `cabinet` et permet `cabinet` -> `audit` (règle ArchUnit adaptée : `cabinet` ne dépend que de `commun` et de `audit.service`).
- `utilisateur/` : permission `CABINET_PARAMETRER` ; port `Praticiens` + `PraticienService` + `PraticienController` (`GET /praticiens`, `AGENDA_LIRE`, non audité) ; `service/PraticienResolver` (public, règles d'ADR-020 point 4 : id fourni => KINE actif du cabinet sinon `PRATICIEN_INVALIDE` ; absent => un seul KINE actif : lui ; plusieurs : l'acteur s'il est KINE ; sinon `REQUIRED` sur `praticienId`) ; erreurs en 400 `VALIDATION_ERROR` (pas 404 : l'id est dans le corps).
- `rendezvous/domain/` : `SerieSeances`, `RendezVous` (`@TenantId`, `@Version`), `StatutRendezVous` (`occupeLeCreneau()`), `RendezVousRepository` (`findOverlapping(praticienId, debut, fin)` et variante `...ExcluantId`, JPQL `r.debut < :fin and r.fin > :debut` sur statuts actifs ; `findByPeriode` ; une requête qui charge les rendez-vous actifs du praticien entre le premier début et la dernière fin d'une série, pour détecter tous les conflits en UNE requête), `SerieSeancesRepository`.
- `rendezvous/service/` : `ReglesDuree` (fonction pure : bornes 5 à 480, résolution `requête > défaut du cabinet`), `GenerateurSerie` (fonction pure : paramètres + `ZoneId` => occurrences `(debut, fin)`), `DetecteurConflits` (fonction pure : occurrences x rendez-vous existants => occurrences marquées ; MÊME sémantique `[debut, fin)` que la base, ADR-022), `SerieService` (simuler, créer en une transaction, `SAUTER` ou `REFUSER`), `RendezVousService` (lister, modifier début/durée/praticien, changer de statut).
- Les ports `ControleAccord` et `ResumesPec` (S4) et `GardeStatutSeance` (S6a) ne sont PAS créés en S3 (aucun code mort) : S4 et S6a les ajoutent avec leur implémentation, sans cycle de modules.
- `rendezvous/api/` : `SerieController`, `RendezVousController`, DTO records ; `RendezVous` renvoie `praticien`, `patient` (via `PatientResumeLecture`, une requête par lot), `dureeMinutes` DÉRIVÉE (`fin - debut`, jamais stockée).
- `commun/erreur` : `SQLSTATE 23P01` sur `ex_rendez_vous_creneau` => 409 `CRENEAU_OCCUPE` (nom de la contrainte lu dans l'exception du pilote) avec relecture des conflits via `ConflitAvecDetails` ; `23514` (CHECK) => 400 `VALIDATION_ERROR`. Correctif BUG-1 : `40P01` (deadlock) et `40001` sont traités comme `CRENEAU_OCCUPE` uniquement dans `SerieService` et `RendezVousService` (`Contraintes.perdantDeCourseSurCreneau`), et le deadlock est évité à la source par un verrou JPQL sur le praticien (`Praticiens#verrouiller`) pris avant la lecture des conflits ; voir ADR-022.
- Permissions : `AGENDA_LIRE`, `AGENDA_ECRIRE` (KINE et SECRETAIRE). Audit : `CREATE_SERIE` (`details` : nombre, serieId, praticienId, dureeMinutes), `LIST_RDV` (période, praticienId du filtre), `UPDATE_RDV` (ancien et nouveau statut, déplacement, ancienne et nouvelle durée, ancien et nouveau praticienId ; sans nom de patient).
- Règles : `to - from <= 31 jours` ; patient existant du même cabinet (sinon 404) ; déplacement ou retour à un statut actif vérifie la disponibilité chez le PRATICIEN CIBLE sur la durée RÉELLE ; ABSENT et ANNULE libèrent le créneau ; la série n'est jamais modifiée par un déplacement ou un changement de durée ; `GET /rendez-vous` sans `praticienId` : tous les praticiens ; avec : seulement lui (id d'un autre cabinet => liste vide). `PATCH /rendez-vous/{id}` : au moins un parmi `debut`, `dureeMinutes`, `praticienId` (sinon 400 `corps` `REQUIRED`) ; `debut` seul garde la durée actuelle ; `dureeMinutes` seul garde le début.
- Horloge `Clock` injectée. Pas d'interdiction de planifier dans le passé (rattrapage de saisie).

## 3. Tests à écrire en premier
0. **`ContrainteCreneauTest`** (SQL direct, Testcontainers, avant tout autre code) : la table de cas d'ADR-022 (09:00-09:45 existant ; 09:30 refusé ; 09:45 accepté ; 08:30-09:00 accepté ; chevauchements partiels, inclus, englobant refusés ; autre praticien et autre cabinet acceptés ; ANNULE libère, retour à PLANIFIE refusé ; EFFECTUE occupe, ABSENT libère ; `fin = debut` et `fin < debut` refusés par le CHECK ; allongement de la séance 2 d'une série de 30 à 60 minutes accepté si libre, refusé si un rendez-vous du praticien à 09:45 ; deux transactions concurrentes sur le même créneau : une seule réussit) ; `kine_app` ne peut pas supprimer un rendez-vous ; clé étrangère composite : `praticien_id` d'un autre cabinet refusé.
Unitaires (sans Spring) :
1. `ReglesDureeTest` : 5 et 480 acceptés ; 0, -5, 4, 481 refusés ; absente => durée du cabinet (30, puis 45).
2. `GenerateurSerieTest` : S3-1 (10 séances, lun/mer/ven, 09:00, 30 min, début 2026-12-07 : 7, 9, 11, 14, 16, 18, 21, 23, 25, 28 décembre, fin = début + 30 min) ; même série à 45 min (fin = début + 45) ; début un mardi => première occurrence le mercredi ; un seul jour ; `nombre = 1` ; 31 rejeté ; jours dupliqués dédoublonnés ; 480 min accepté ; fuseau `Africa/Tunis` (09:00 locale = 08:00 UTC, indépendant du fuseau de la JVM).
3. `DetecteurConflitsTest` (durée réelle) : existant mercredi 09:30-10:00 ; série lun/mer/ven 09:00 de 30 min => AUCUN conflit (adjacent) ; la même série à 45 min => conflit le mercredi seulement ; existant 09:00-09:45 : candidat 09:30 de 30 min => conflit, candidat 09:45 de 30 min => pas de conflit (S3-14) ; ABSENT et ANNULE ignorés ; autre praticien ignoré.
4. `PraticienResolverTest` (dans `utilisateur`, port `Praticiens` simulé) : un seul KINE actif => lui ; id valide => lui ; id d'une SECRETAIRE, d'un KINE inactif ou d'un autre cabinet => `PRATICIEN_INVALIDE` ; deux KINE + acteur KINE sans id => l'acteur ; deux KINE + SECRETAIRE sans id => `REQUIRED` ; zéro KINE actif => `PRATICIEN_INVALIDE`.
Intégration (Testcontainers, deux cabinets, patients fictifs) :
5. S3-1 : `POST /series` => 201, 10 rendez-vous PLANIFIE visibles par `GET /rendez-vous?from&to`, `CREATE_SERIE` auditée, praticien déduit (cabinet à un KINE, requête sans `praticienId`).
6. S3-2 : rendez-vous déjà posé le 9 décembre à 09:00 ; `simulation` marque 1 conflit ; `POST /series` par défaut (`REFUSER`) => 409 `CRENEAU_OCCUPE` listant la date, AUCUNE ligne créée ; `SAUTER` => 9 créés et `datesSautees` ; course simulée (insertion concurrente entre vérification et écriture) => contrainte d'exclusion, 409 et rollback complet.
7. S3-3 : ABSENT ou ANNULE => reste en base, visible avec `inclureInactifs=true`, absent avec `false`, créneau reprenable ; retour à PLANIFIE sur créneau repris => 409.
8. S3-4 : `PATCH` déplace seulement ce rendez-vous (autres lignes et `serie_seances` inchangées) ; créneau occupé => 409 ; `version` périmée => 409 `VERSION_CONFLICT`.
9. S3-5 : liste de la semaine triée, avec prénom et nom du patient et `patient.id` ; période > 31 jours => 400.
10. S3-6 : cabinet B ne voit rien ; 404 sur `PATCH` et `PUT statut` d'un rendez-vous de A ; création de série avec `patientId` de A par B => 404 ; mêmes heures dans A et B sans conflit ; `GET /cabinet/parametres` de B ne montre que ses valeurs, modifier la durée de A ne change pas B.
11. **S3-11** : durée par défaut 30 : série sans durée => chaque rendez-vous dure 30 min ; défaut 45 => 45.
12. **S3-12** : série à 45 min => chaque rendez-vous 45 min ; puis défaut du cabinet réglé à 20 : séries et rendez-vous existants INCHANGÉS (SQL), une nouvelle série sans durée => 20.
13. **S3-13** : `PATCH {dureeMinutes: 60, version}` sur le rendez-vous n°3 d'une série de 30 min => seul ce rendez-vous passe à 60 ; les 9 autres et la ligne `serie_seances` sont inchangés ; un autre rendez-vous du praticien à `debut + 30` => 409 `CRENEAU_OCCUPE` ; `UPDATE_RDV` audité avec ancienne et nouvelle durée ; `PATCH` sans aucun champ => 400.
14. **S3-14** (API) : rendez-vous 09:00-09:45 ; créer à 09:30 de 30 min => 409 ; à 09:45 => 201 ; même résultat par la contrainte en SQL direct (cohérence Java/base).
15. **S3-15** : patient sans PEC (tous les patients en S3) : série de 10 => 201 ; la réponse ne contient ni compteur ni champ PEC (`pec` absent en S3, `null` dès S4) ; aucune erreur.
16. **S3-16** : `dureeMinutes` = 0, -10, 4, 481 à la création et au `PATCH` => 400 `VALIDATION_ERROR`, `errors[]` : `dureeMinutes` `OUT_OF_RANGE` (un message par champ) ; absente => durée du cabinet ; réglage du défaut hors bornes => 400 `dureeSeanceDefautMinutes` `OUT_OF_RANGE`.
17. Paramètres : `GET /cabinet/parametres` par la secrétaire => 200 (durée, fuseau) ; `PATCH` par la secrétaire => 403 ; par le KINE => 200 et `UPDATE_CABINET_PARAMETRES` audité avec `{ancien, nouveau}` ; non authentifié 401.
18. Permissions : test paramétré par la matrice (secrétaire crée et liste) ; 401 sans session.
19. Audit : chaque cas d'usage écrit sa ligne ; si l'audit échoue, l'opération échoue.
20. Contrat : `ContratOpenApiTest` étendu aux préfixes `/series`, `/rendez-vous`, `/praticiens`, `/cabinet` et aux schémas agenda (dont `dureeMinutes` dans `RendezVous`, `ModifierRendezVous`, `ParametresCabinet`).
Multi-praticiens (base avec cabinet A à deux KINE actifs et un KINE inactif ; ADR-020) :
21. Conflit par praticien : même créneau chez deux praticiens => 201 des deux côtés ; même praticien => 409 ; la simulation marque les conflits du praticien demandé seulement.
22. Filtre : `?praticienId=P1` ne renvoie que P1 ; sans filtre tous ; `praticienId` d'un autre cabinet => liste vide ; mal formé => 400 `INVALID_FORMAT`.
23. Réaffectation : `PATCH` avec `praticienId=P2` libre => 200 ; P2 occupé => 409 ; P inactif ou d'un autre cabinet => 400 `PRATICIEN_INVALIDE`.
24. `GET /praticiens` : KINE actifs du cabinet seulement, accessible à la secrétaire, 401 sans session.
25. Série par une secrétaire avec deux KINE actifs sans `praticienId` => 400 `REQUIRED` sur `praticienId` ; par un KINE => à son nom.
26. Intégrité : `rendez_vous` avec `praticien_id` d'un autre cabinet en SQL => refusé par la clé étrangère composite ; un praticien désactivé garde ses rendez-vous visibles, aucun nouveau à son nom.
27. Cas documenté : `patient_simultane_chez_deux_praticiens_est_accepte`.
28. ArchUnit : `rendezvous` ne dépend d'aucun repository d'un autre module ; `cabinet` ne dépend que de `commun` et `audit.service` ; `audit` ne dépend plus de `cabinet`.

## 4. Données de démonstration S3 (profil `demo`, fictives)
Chargées par `AgendaDemo` (module `rendezvous`, `@Profile("demo")`, tenant fixé explicitement, idempotent), par `SerieService` pour la génération et par un accès direct de démonstration pour poser les statuts. Cabinet A (un seul KINE, `kine@example.test`, durée par défaut 30 min), patients P01 à P20 de `plan-S2`. DATES RELATIVES à l'horloge : pour chaque série, `dateDebut` est calculée par `DemoCalendrier` pour qu'EXACTEMENT `k` séances soient dans le passé (marquées EFFECTUE) et les autres à venir (PLANIFIE) ; ainsi les compteurs de S4 et de S6a sont identiques quel que soit le jour du lancement (`DemoCalendrierTest`, horloge fixe : un mercredi, un dimanche, le 31 décembre).

| Série | Patient | Jours | Heure | Durée | Nombre | k passées | Particularité |
|---|---|---|---|---|---|---|---|
| SA1 | P01 | lun, mer, ven | 09:00 | 30 (défaut) | 7 | 3 | cas S4 « 3 faites, 4 planifiées » |
| SA2 | P04 | mar, jeu | 10:00 | 45 | 10 | 8 | durée de série différente |
| SA3 | P05 | mar, jeu | 08:00 | 20 | 8 | 7 | durée courte |
| SA4 | P08 (hors CNAM) | lun, mer, ven | 11:00 | 30 | 10 | 4 | SÉRIE DE 10 SANS PEC (S3-15) |
| SA5 | P06 | mer | 15:00 | 45 | 6 | 2 | |
| SA6 | P07 | lun | 14:00 | 60 | 6 | 2 | séance n°4 portée à 90 min (durée par séance, S3-13) |
| SA7 | P09 (hors CNAM) | ven | 14:00 | 60 | 4 | 2 | |
| SA8 | P18 | lun, jeu | 16:00 | 30 | 6 | 3 | |
| SA9 | P17 | mar | 17:00 | 30 | 3 | 1 | |
Rendez-vous isolés : P15 un ABSENT, P16 un ANNULE (créneau libre), P20 un PLANIFIE. Aucun chevauchement entre séries (vérifié par une requête `&&` dans `DonneesDemoAgendaTest`). Scénario de conflit de la démo : le mercredi 09:00-09:30 est occupé par SA1 ; créer un rendez-vous à 09:15 => conflit ; à 09:30 => accepté (adjacence, S3-14).
Cabinet B : patient B01, une série de 5 séances lun/mer 09:00 de 30 min (mêmes créneaux que SA1 : aucun conflit entre cabinets).
Tests : `DonneesDemoAgendaTest` : 9 séries et rendez-vous attendus, k passées par série, séance n°4 de SA6 à 90 min, une série sans aucun lien PEC, aucun chevauchement par praticien, rechargement sans doublon, cabinet B isolé ; `DonneesDemoTest` existant : un seul KINE dans le cabinet A (inchangé).

## 5. Front : fichiers
- Prérequis E-7 : `core/cabinet/cabinet.store.ts` (signals : `fuseau`, `dureeSeanceDefautMinutes`, chargé après la connexion par `GET /cabinet/parametres`) ; `FormatDatePipe` et `formaterDate` utilisent `Intl.DateTimeFormat` avec `timeZone` = fuseau du cabinet (et non les getters du navigateur) ; tests avec exécuteur en UTC ET `Africa/Tunis`.
- `core/api/agenda.models.ts` (`PraticienResume`, `RendezVous` avec `dureeMinutes`, `ModifierRendezVous`, `ParametresCabinet`), `core/api/praticiens.service.ts` (cache de session en signal).
- `features/agenda/` : `agenda.store.ts` (période, mode jour ou semaine, `praticienFiltre`, groupement par jour en `computed`, chargement, erreurs ; défaut du filtre : le KINE connecté si plusieurs praticiens), `agenda-page.component.*` (précédent, suivant, aujourd'hui, bascule jour/semaine, « Nouvelle série », sélecteur de praticien SEULEMENT si plusieurs), `agenda-semaine.component.*` et `agenda-jour.component.*` (heure de début ET durée affichées ; hauteur du bloc proportionnelle à la durée en CSS grid, propriétés logiques ; nom du patient en `routerLink` ; pastille de statut ; actions : effectué, absent, annulé, déplacer, **modifier la durée**), `serie-dialog.component.*` (patient via `PatientsStore`, nombre, jours, heure, **durée préremplie avec la durée par défaut du cabinet, modifiable**, date de début, praticien si plusieurs ; « Vérifier » appelle `simulation`, tableau des dates avec conflits en évidence, « Ajuster » ou « Créer en sautant les conflits », puis « Créer »), `deplacer-dialog.component.*` (date, heure, durée, praticien si plusieurs ; erreur de créneau occupé) et `duree-dialog.component.*` (durée d'une séance, S3-13).
- `features/cabinet/parametres.component.*` : réglage de la durée par défaut (clé d'aide : « ne modifie pas les séries existantes »), visible avec `CABINET_PARAMETRER` ; entrée de menu `menu.parametres` ; route `/parametres`.
- Routes `/agenda` (défaut après connexion), garde `AGENDA_LIRE`. `PERMISSIONS` du front gagne `CABINET_PARAMETRER`.
- i18n : `agenda.*`, `serie.*`, `statut.*`, `praticien.*`, `parametres.*`, `error.CRENEAU_OCCUPE`, `error.PRATICIEN_INVALIDE`, noms de jours via `Intl` selon la locale active.
Tests front d'abord : store (groupement par jour, changement de semaine, filtre praticien) ; dialogue de série (durée préremplie depuis le cabinet, durée hors bornes refusée par champ, nombre 1 à 30, conflits après simulation, aucune création avant « Créer ») ; durée seule d'une séance (`PATCH` sans `debut`) ; semaine (lien patient, ordre des heures, bloc de 45 min plus haut que 30 min) ; erreur 409 affichée via `error.CRENEAU_OCCUPE` ; pipe de date au fuseau du cabinet (UTC et Tunis) ; RTL (bascule `ar`, `dir=rtl`, pas de débordement).

## 6. E2E (testeur)
`AgendaE2E` : en secrétaire, ouvrir P08 (hors CNAM), créer une série de 10 séances à 45 minutes, modifier la durée d'une séance à 60, tenter un rendez-vous à 09:15 puis à 09:30 le mercredi (conflit puis adjacence), déplacer une séance, marquer ABSENT, régler la durée par défaut du cabinet à 20 (en kiné) et constater que les séries existantes ne changent pas ; `AgendaRtlE2E` : arabe, `dir=rtl`, capture ; variante deux praticiens (profil de test dédié) : même créneau chez deux praticiens accepté, aucun sélecteur dans le jeu à un praticien.

## 7. Ordre des tâches
0. Prérequis : dette B1 (règles ArchUnit), E-7 (fuseau front), S2 livrée.
1. `ContrainteCreneauTest` et V3 (point 0 des tests) ; `ReglesDuree`, `GenerateurSerie`, `DetecteurConflits`, `PraticienResolver` (1 à 4).
2. Paramètres du cabinet et port `FuseauCabinet` (17, 28), permission `CABINET_PARAMETRER`.
3. Port `Praticiens` et `GET /praticiens` (24), `SerieService` (5, 6, 11, 12, 15, 16, 25), `RendezVousService` (7, 8, 9, 13, 14, 22, 23).
4. Isolation, permissions, audit, contrat (10, 18 à 20, 21, 26, 27).
5. Données de démo (section 4).
6. Front en parallèle dès l'étape 1 sur `openapi.yaml` (mock) : store, semaine et jour, dialogues, paramètres.
7. E2E dont RTL ; `mvn verify`, `npm test`, revue.

## 8. Définition de fini
Critères 1 à 16 de S3 testés ; `ContrainteCreneauTest` vert (preuve d'ADR-022) ; mesure O3 préparée (chronométrer « patient + série de 10 » en moins de 2 minutes) ; aucun écran n'affiche de sélecteur de praticien quand il n'y en a qu'un ; ADR-012 : les deux questions au PO (double réservation, sens de « confirmer ») restent notées.

## 9. Risques
- `btree_gist` indisponible chez l'hébergeur : S3 bloquée ; vérifier dans ADR-003 avant G-DATA.
- Bornes de durée (5 à 480) : le PRD dit « borne à confirmer » ; constantes dans `ReglesDuree`, CHECK de base volontairement larges (modifier = une constante + un test).
- Évolution S4 : `pec_id` et `hors_accord` par migration additive ; ports `ControleAccord`, `ResumesPec` créés par S4, `GardeStatutSeance` par S6a (aucun cycle de modules).
- Paramètre de durée : aucun effet rétroactif (documenté à l'écran) ; une durée par défaut absurde ne casse rien (bornes).
- Hypothèse H5 invalide au-delà de « plusieurs praticiens » (salles, matériel partagé) : une salle nécessiterait une seconde dimension d'exclusion ; non planifié.
- Désactivation d'un KINE ayant des rendez-vous futurs : règle de S1c ; en attendant, seulement par commande d'administration.
- Un praticien par défaut implicite peut surprendre quand un cabinet passe de un à deux KINE : les séries existantes gardent leur praticien, seules les nouvelles créations demandent un choix.
