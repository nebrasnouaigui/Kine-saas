# Plan S3b : jours fériés du cabinet (ex S3-17)

Version 0.1 (2026-11-21). Branche `story/s3b-jours-feries`, partant de `story/s4-prise-en-charge`. Aucune donnée réelle : dates et libellés de test sont fictifs.
Dépend de : S3 (génération de série, simulation, verrou praticien, paramètres du cabinet), S4 (code livré : `V4`, `V4_1`, ports de PEC). ADR : 002, 005, 006, 008, 010, 012, 020, 022, **027 (nouveau)**. Hypothèse : H27. Question ouverte : QO-47 (non bloquante). Contrat : `openapi.yaml` 0.6.0 vers **0.7.0**.
Sources lues : `stories.md` S3-17 (ligne 224), PRD H27, `questions-ouvertes.md` QO-47, plan S3 v0.3, plan S4 v0.3, ADR-012, 020, 022, 026, `overview.md`, code réel (`GenerateurSerie`, `SerieService`, `SimulationVue`, `SerieCreeeVue`, `ReglesArchitecture` R1 à R10, `ArchitectureTest`, `V3`, `agenda-jour.component.ts`).

## 0. Décisions et constats

Décisions du CEO (appliquées) : saut par défaut, la simulation l'affiche, aucun refus ; saisie manuelle, rien de prérempli ; écriture `CABINET_PARAMETRER`, lecture `AGENDA_LIRE` ; contrat 0.7.0 ; migration au prochain numéro libre.

Décisions de ce plan (motifs dans ADR-027) :
| # | Décision | Confirmation attendue |
|---|---|---|
| D1 | Table `jour_ferie` dans le module `cabinet` (pas de module nouveau), `@TenantId`, unicité `(cabinet_id, jour)` | non |
| D2 | DELETE physique autorisé (audité) ; aucun UPDATE ni PUT | non (voir 11) |
| D3 | Le saut CONSERVE `nombre` : la série génère N séances sur des jours non fériés et se termine plus tard | OUI (CEO, voir 11) |
| D4 | Un férié n'est ni un conflit ni une occurrence ; `datesSautees` reste « conflits sautés » ; fériés sautés renvoyés à part | non |
| D5 | Champ `sauterJoursFeries` (défaut vrai) car un rendez-vous isolé EST une série de 1 (aucun `POST /rendez-vous`) | OUI (CEO, voir 11) |
| D6 | Séances déjà posées sur un nouveau férié : aucune action ; marque dans l'agenda et nombre affiché à la saisie | non |
| D7 | Aucune donnée de démonstration de férié (les séries de démo servent de base aux compteurs S4 et S6a) | non |
| D8 | Migration `V4_2` (voir 1) | petit point |

État du code vérifié le 2026-11-21 :
| Élément | Constat | Conséquence |
|---|---|---|
| `GenerateurSerie.generer(...)` | boucle sur des `LocalDate` depuis `dateDebut`, convertit en instant dans le fuseau du cabinet ; appelée par `SerieService.preparer` (simulation et création) et par 3 classes de test (`GenerateurSerieTest`, `DetecteurConflitsTest`, `DemoCalendrierTest`) | on AJOUTE une méthode `genererAvecFeries` ; `generer` (6 paramètres) reste, délègue, et ses tests existants servent de preuve de non-régression |
| `SerieService.preparer` | un seul chemin pour `simuler`, `creer` et le rattrapage de course (`relireConflits`) | un seul endroit à modifier ; les trois chemins héritent du saut |
| Rendez-vous isolé | n'existe que comme série `nombre = 1` | D5 |
| Migrations | `V1`, `V2`, `V3`, `V4`, `V4_1` ; `V5` est réservée à S6a (plan, pas de code) ; `V9001` et `V9002` dans `db/migration-test` | `V4_2` |
| ArchUnit | R2 : exceptions par CLASSE (`Cabinet`, `Utilisateur`, `AuditLog`) et par paquet `referentiel` ; R6 ne couvre pas `cabinet.domain` ; `cabinet` ne dépend que de `commun` et `audit.service` ; `rendezvous` ne dépend d'aucun `*.domain` d'un autre module | la nouvelle entité passe R2 SEULEMENT avec `@TenantId` ; `rendezvous` appelle `cabinet.service` (déjà le cas) |
| Front | `agenda.store.ts` groupe par jour (`JourAgenda`), `agenda-jour.component.ts` affiche le titre du jour, `serie-dialog.component.ts` fait simulation puis création, `features/cabinet/parametres.component.ts` (route `/parametres`, `CABINET_PARAMETRER`), `mock-agenda.ts` et `mock-backend.interceptor.ts`, i18n `public/i18n/fr.json` et `ar.json` (`TODO_AR`, drapeau `arabeActif` éteint) | extensions, aucun nouvel écran principal |

## 1. Migration Flyway : `V4_2__jours_feries_cabinet.sql`
Numéro : `V4_2`, par la même logique que `V4_1` (S6a garde `V5`, rien à renuméroter). Si S6a était livrée avant S3b sur un environnement partagé, renommer en `V6` avant fusion (aucun environnement de production n'existe : risque nul aujourd'hui). Contraintes TOUTES nommées (leçon D-28).
- Table `jour_ferie` : `id UUID PRIMARY KEY` ; `cabinet_id UUID NOT NULL REFERENCES cabinet (id)` ; `jour DATE NOT NULL` (date locale du cabinet, sans heure ni fuseau) ; `libelle VARCHAR(80) NOT NULL` ; `created_by UUID NOT NULL` ; `created_at TIMESTAMPTZ NOT NULL DEFAULT now()`. Pas de `version`, pas de `updated_at` (aucune modification).
- Contraintes : `ux_jour_ferie_cabinet_jour UNIQUE (cabinet_id, jour)` (sert aussi d'index pour les lectures par période ; son NOM sert à traduire 23505 en 409 `JOUR_FERIE_DEJA_EXISTANT`, comme `ux_pec_code`) ; `ck_jour_ferie_jour CHECK (jour BETWEEN DATE '2000-01-01' AND DATE '2100-12-31')` (même plage que l'année d'une PEC) ; `ck_jour_ferie_libelle CHECK (length(btrim(libelle)) > 0)` ; `fk_jour_ferie_created_by FOREIGN KEY (created_by, cabinet_id) REFERENCES utilisateur (id, cabinet_id)` (clé composite, comme `serie_seances.created_by` : un jour férié ne peut pas être attribué à un utilisateur d'un autre cabinet). C'est la seule référence ; rien ne référence `jour_ferie`, donc pas de `UNIQUE (id, cabinet_id)` inutile.
- Droits du rôle applicatif (bloc `DO` comme V3) : `GRANT SELECT, INSERT, DELETE` ; `REVOKE UPDATE, TRUNCATE`. Raison du DELETE : ADR-027 point 2.
- AUCUN `INSERT` de donnée dans la migration (table vide : D7 et règle « jamais de date fériée sans source »).
- Test de migration (`JourFerieMigrationTest`, SQL direct, Testcontainers) : table vide après migration ; doublon `(cabinet, jour)` refusé (23505 sur `ux_jour_ferie_cabinet_jour`) ; même jour dans deux cabinets accepté ; `created_by` d'un autre cabinet refusé (23503) ; libellé vide ou d'espaces refusé (23514) ; jour hors 2000 à 2100 refusé ; `kine_app` : `UPDATE` refusé (42501), `DELETE` accepté, `TRUNCATE` refusé.

## 2. Back : fichiers

### 2.1 Module `cabinet` (nouveau code)
- `domain/JourFerie` : `@Entity`, `@TenantId` sur `cabinet_id`, toutes les colonnes `updatable = false`, constructeur de création (id, jour, libelle normalisé, createdBy, createdAt), aucun setter, `toString()` sans donnée superflue (identifiant seulement). `domain/JourFerieRepository extends Repository<JourFerie, UUID>` (PAS `JpaRepository`) : `findByCabinetIdAndJourBetweenOrderByJourAsc(cabinetId, de, a)`, `findByIdAndCabinetId(id, cabinetId)`, `existsByCabinetIdAndJour(cabinetId, jour)`, `save`, `delete`. `cabinet.domain` n'étant pas sous R6, le `delete` est possible ; un test d'architecture local verrouille « n'étend pas `CrudRepository` ni `JpaRepository` ».
- `service/JoursFeriesService` (public) : `lister(from, to)` pour l'API, `libellesParJour(cabinetId, de, a): Map<LocalDate, String>` pour `rendezvous` (UNE requête, bornée), `creer(JourFerieEcriture)`, `supprimer(id)`. `creer` : normalise le libellé (trim, au plus 80 CARACTÈRES, l'arabe est accepté), contrôle préalable `existsBy...` PUIS la contrainte comme arbitre des courses (409 `JOUR_FERIE_DEJA_EXISTANT`), audit `CREATE_JOUR_FERIE` (`details = {jour, libelle}`, ressource `JOUR_FERIE`, pas de `patient_id`). `supprimer` : `findByIdAndCabinetId` (404 identique à un identifiant inexistant, y compris pour un jour férié d'un autre cabinet), `delete`, audit `DELETE_JOUR_FERIE` (`details = {jour, libelle}`) ; l'audit est dans la même transaction (échec d'audit = échec de l'opération, règle existante). Utilise `AuditService` (déjà autorisé pour `cabinet`).
- `api/JoursFeriesController` : `GET /cabinet/jours-feries?from&to` (`AGENDA_LIRE`), `POST /cabinet/jours-feries` (`CABINET_PARAMETRER`, 201), `DELETE /cabinet/jours-feries/{id}` (`CABINET_PARAMETRER`, 204) ; `@PreAuthorize` sur chaque méthode (R1) ; DTO records `JourFerieLecture(id, jour, libelle)` et `JourFerieEcriture(jour, libelle)` ; `Cache-Control: no-store` ; le cabinet est celui de la session, jamais dans l'URL. Validation : `jour` `REQUIRED` / `INVALID_FORMAT` / `OUT_OF_RANGE` (2000 à 2100), `libelle` `REQUIRED` / `INVALID_LENGTH` (1 à 80) ; `to - from <= 366 jours` et `from <= to` sinon 400 `OUT_OF_RANGE` sur `to`.
- `audit` : `AuditAction.CREATE_JOUR_FERIE`, `DELETE_JOUR_FERIE`, `TypeRessource.JOUR_FERIE` (et libellé de ressource dans `AuditRessourceLibelleTest`, comme S4) ; énumérations du contrat alignées.
- `commun/erreur` : constante `Contraintes.JOUR_FERIE_JOUR = "ux_jour_ferie_cabinet_jour"` et traduction 23505 en 409 `JOUR_FERIE_DEJA_EXISTANT` par le mécanisme existant de `ux_pec_code` (D-30 : une constante et une ligne de plus, pas de nouveau mécanisme).

### 2.2 Module `rendezvous` (modifications)
- `service/GenerateurSerie` : nouvelle méthode `genererAvecFeries(dateDebut, jours, heure, dureeMinutes, nombre, fuseau, Map<LocalDate, String> joursFeries, boolean sauter)` renvoyant `Generation(List<Occurrence> occurrences, List<JourFerieSaute> joursFeriesSautes)`. Règle : pour chaque `LocalDate` qui tombe un jour demandé, si `sauter` et que la date est dans la map : la date est consignée comme sautée et ne compte pas ; sinon une occurrence est produite ; arrêt à `nombre` occurrences. Horizon : `HORIZON_JOURS = 400` après `dateDebut` ; au-delà sans avoir `nombre` occurrences : `ValidationMetier("joursSemaine", "TROP_DE_JOURS_FERIES")`. Les fériés consignés sont ceux rencontrés AVANT la dernière occurrence (un férié après la dernière occurrence n'est jamais rencontré). `generer` (6 paramètres) conserve sa signature et délègue avec une map vide : comportement et tests actuels inchangés.
- `service/JourFerieSaute` (record : `jour`, `libelle`). `SimulationVue` gagne `joursFeriesSautes` ; `SerieCreeeVue` gagne `joursFeriesSautes` ; `DemandeSerie` gagne `sauterJoursFeries` (défaut vrai quand le champ est absent du JSON).
- `service/SerieService.preparer` : après `cabinets.parametres(...)`, lit les fériés du cabinet entre `dateDebut` et `dateDebut + HORIZON_JOURS` par `JoursFeriesService.libellesParJour` (UNE requête, lecture sans verrou), puis appelle `genererAvecFeries`. Le champ `Plan` porte `joursFeriesSautes`. `ecrire` et `simuler` les renvoient ; `relireConflits` (rattrapage de course) rappelle `preparer` : cohérent. `CREATE_SERIE` : `details` gagne `joursFeriesSautes` (nombre, entier) seulement s'il est supérieur à 0 (aucune date ni libellé dans l'audit de la série). L'ordre des verrous (praticien, PEC, rendez-vous) est INCHANGÉ : aucun verrou n'est pris sur `jour_ferie`.
- `api/AgendaDtos` : `SerieRequest.sauterJoursFeries`, `SimulationDto.joursFeriesSautes`, `SerieCreeeDto.joursFeriesSautes`, record `JourFerieSauteDto(jour, libelle)` ; mappage explicite.
- Rien d'autre : `DetecteurConflits`, `RendezVousService`, contrainte d'exclusion, ports de PEC inchangés. Un déplacement manuel ou un `PATCH` sur un jour férié reste libre (le férié n'est qu'une règle de génération et un signal).

## 3. Contrat d'API 0.7.0 (à reporter dans `openapi.yaml` par la première tâche, avec le retrait des exclusions du `ContratOpenApiTest` si nécessaire)
Ce plan ne modifie PAS `openapi.yaml` (le test de contrat comparerait un contrat en avance sur le code).
| Changement | Détail |
|---|---|
| `GET /cabinet/jours-feries` | tag `cabinet`, `AGENDA_LIRE`, `x-livraison: S3b-1`, paramètres `from` et `to` (dates, obligatoires, écart au plus 366 jours), réponse 200 tableau trié par `jour` de `JourFerie` ; 400, 401, 403 ; non audité |
| `POST /cabinet/jours-feries` | `CABINET_PARAMETRER`, corps `JourFerieEcriture`, 201 `JourFerie`, 400 (`jour`, `libelle` : REQUIRED, INVALID_FORMAT, OUT_OF_RANGE, INVALID_LENGTH), 401, 403, 409 `JOUR_FERIE_DEJA_EXISTANT` ; audit `CREATE_JOUR_FERIE` |
| `DELETE /cabinet/jours-feries/{id}` | `CABINET_PARAMETRER`, 204, 401, 403, 404 ; audit `DELETE_JOUR_FERIE` ; description : suppression physique, aucun effet sur les séries ni rendez-vous existants |
| Schémas | `JourFerie` (id, jour date, libelle ; tous obligatoires), `JourFerieEcriture` (jour, libelle ; obligatoires), `JourFerieSaute` (jour, libelle) |
| `SerieRequest` | + `sauterJoursFeries` booléen, défaut `true`, description : « faux = les jours fériés du cabinet sont ignorés pour cette série ; un rendez-vous isolé est une série de 1 » ; la description de `nombre` précise : « nombre de séances CRÉÉES, les jours fériés sautés allongent la série » |
| `SimulationSerie` et `SerieCreee` | + `joursFeriesSautes` (tableau de `JourFerieSaute`, OBLIGATOIRE, vide si aucun) ; `datesSautees` inchangé (conflits seulement) ; description de `POST /series` : un jour férié n'est ni un conflit ni refusé |
| Erreurs | 400 `VALIDATION_ERROR`, `joursSemaine` `TROP_DE_JOURS_FERIES` sur `POST /series` et `POST /series/simulation` ; 409 `JOUR_FERIE_DEJA_EXISTANT` |
| Audit | énumération des actions : + `CREATE_JOUR_FERIE`, `DELETE_JOUR_FERIE` ; ressource `JOUR_FERIE` |
| `info.version` | 0.7.0 ; piège connu : toute valeur YAML contenant « : » entre guillemets ou en bloc `|` |
`ContratOpenApiTest` étendu : préfixe `/cabinet/jours-feries`, schémas ci-dessus, `joursFeriesSautes` obligatoire dans les deux réponses, `sauterJoursFeries` dans la requête.

## 4. Règles métier (testables)
1. Saut : un jour demandé qui est un férié du cabinet n'est ni une occurrence, ni un conflit, ni un rendez-vous ; la génération continue jusqu'à `nombre` occurrences.
2. `nombre` : la série CRÉE `nombre` séances (`serie_seances.nombre` = valeur demandée) ; `datesSautees` ne contient que des conflits ; `joursFeriesSautes` ne contient que des fériés rencontrés entre `dateDebut` et la dernière occurrence, un jour demandé.
3. Exemple de référence (fictif) : série lun/mer/ven, 10 séances, 09:00, 30 minutes, début lundi 2026-12-07, férié fictif le mercredi 2026-12-09 : occurrences les 7, 11, 14, 16, 18, 21, 23, 25, 28 et 30 décembre (10), `joursFeriesSautes = [2026-12-09]`.
4. Conflit et férié : un rendez-vous existant le 2026-12-09 à 09:00 ne gêne pas (férié sauté) ; un rendez-vous existant le 2026-12-11 donne un conflit : `REFUSER` : 409 listant SEULEMENT le 11 ; `SAUTER` : 9 séances créées (10 occurrences moins le 11), `datesSautees = [11]`, `joursFeriesSautes = [9]`.
5. `sauterJoursFeries = false` : fériés ignorés (séance posée le 9), `joursFeriesSautes` vide.
6. `nombre = 1` sur un férié : décalé à la prochaine date demandée avec le défaut ; posé le jour même avec `sauterJoursFeries = false`.
7. Aucun effet rétroactif : ajouter ou supprimer un férié ne modifie ni série ni rendez-vous (SQL inchangé, aucune ligne `UPDATE_RDV`).
8. Fuseau : le férié est une date locale ; une séance à 00:30 locale (23:30 UTC la veille) le jour férié est sautée ; une séance à 23:30 locale la veille ne l'est pas.
9. Horizon : si `nombre` occurrences ne tiennent pas en 400 jours à cause des fériés : 400 `TROP_DE_JOURS_FERIES`, rien d'écrit.
10. Écriture réservée à `CABINET_PARAMETRER`, lecture `AGENDA_LIRE`, tout filtré par cabinet.

## 5. Stories (tranches verticales, chacune démontrable)
Chaque tranche traverse base, API et écran ; livraison dans l'ordre 1, 2, 3 (la 2 et la 3 dépendent de la 1 ; 2 et 3 sont indépendantes entre elles).

### S3b-1 : la kiné tient la liste des jours fériés de son cabinet
Démo : en kiné, Paramètres, ajouter une date et un libellé, la voir dans la liste, la supprimer ; la secrétaire ne voit aucun bouton d'écriture.
Critères :
1. Given une kiné connectée, When elle ajoute `jour = 2026-12-16` et un libellé de test, Then 201, la ligne apparaît dans la liste triée par date et le journal contient `CREATE_JOUR_FERIE` avec `{jour, libelle}` et sans patient.
2. Given un férié à cette date, When elle ajoute la même date, Then 409 `JOUR_FERIE_DEJA_EXISTANT` et rien de plus en base ; le même jour est acceptable dans un autre cabinet ; deux créations simultanées de la même date : une seule réussit.
3. Given un libellé vide ou d'espaces (code REQUIRED, livré ainsi), de plus de 80 caractères, une date absente, mal formée ou hors 2000 à 2100, Then 400 `VALIDATION_ERROR` avec les erreurs par champ ; un libellé en arabe de 40 caractères est accepté et relu à l'identique.
4. Given un férié existant, When la kiné le supprime, Then 204, la ligne disparaît (SQL), `DELETE_JOUR_FERIE` est auditée avec `{jour, libelle}` ; supprimer deux fois : 404.
5. Given une secrétaire, Then `GET` 200, `POST` et `DELETE` 403 ; non authentifié 401 ; l'écran de gestion n'est pas accessible à la secrétaire (route gardée par `CABINET_PARAMETRER`).
6. Given deux cabinets, Then B ne voit aucun férié de A, `DELETE` d'un férié de A depuis B répond 404 (identique à un identifiant inexistant) sans écriture.
7. Given un cabinet neuf ou la base après migration (profil `demo` compris), Then la table est vide : aucune date préremplie.
8. Given `from > to` ou un écart de plus de 366 jours, Then 400.
9. Given l'échec de l'audit, Then l'ajout et la suppression échouent (aucune ligne créée ou supprimée).

### S3b-2 : une série saute les jours fériés du cabinet
Démo : avec un férié le mercredi, créer une série lun/mer/ven de 10 séances : la simulation indique « jour férié sauté : date, libellé », la série a bien 10 séances, la dernière est reportée.
Critères :
1. Given l'exemple de référence (règle 3), When la secrétaire simule puis crée la série, Then 10 occurrences et 10 rendez-vous, aucun le 9, `joursFeriesSautes = [{2026-12-09, libellé}]` dans la simulation ET dans la réponse de création, `nombreConflits = 0`.
2. Given un rendez-vous posé le 9 à 09:00, Then la série est créée en `REFUSER` sans erreur (le férié n'est pas un conflit).
3. Given un conflit le 11 en plus du férié le 9, Then `REFUSER` : 409 `CRENEAU_OCCUPE` avec le seul 11, aucune ligne créée ; `SAUTER` : 9 séances, `datesSautees = [11]`, `joursFeriesSautes = [9]`.
4. Given `sauterJoursFeries = false`, Then une séance est posée le 9 et `joursFeriesSautes` est vide ; champ absent : même comportement que vrai.
5. Given un férié un jour NON demandé (mardi 8), avant `dateDebut`, ou après la dernière occurrence, Then il n'est pas listé dans `joursFeriesSautes` et la série est identique à celle d'un cabinet sans férié.
6. Given un cabinet SANS férié, Then toute série (simulation et création) est identique à celle de S3 : mêmes dates, mêmes instants, `joursFeriesSautes` vide (preuve de non-régression, voir tests 4 et 5).
7. Given les fériés du cabinet A, Then une série du cabinet B aux mêmes dates ne saute rien (isolation).
8. Given `nombre = 1` sur un férié, Then décalé à la prochaine date demandée ; avec `sauterJoursFeries = false`, posé le jour férié.
9. Given une série dont tous les jours demandés sont fériés sur plus de 400 jours, Then 400 `TROP_DE_JOURS_FERIES` sans création.
10. Given un férié ajouté ou supprimé après la création d'une série, Then les rendez-vous et la série existants sont inchangés (SQL), aucun audit de rendez-vous.
11. Given l'écran de série, Then la case « Sauter les jours fériés du cabinet » est cochée par défaut et décochable, la simulation liste les fériés sautés (date et libellé) à part des conflits, et une série à 10 séances annonce toujours 10 séances.

### S3b-3 : l'agenda montre les jours fériés
Démo : en vue semaine puis jour, le mercredi férié porte un bandeau « Férié : libellé » ; un jour férié qui contient déjà des séances le dit ; à l'ajout d'un férié l'écran prévient du nombre de séances déjà planifiées ce jour.
Critères :
1. Given un férié à une date de la période affichée, Then la colonne (vue semaine) et le titre (vue jour) de ce jour portent un bandeau « Férié : libellé » en texte (pas seulement une couleur), avec le nom accessible correspondant.
2. Given un jour férié qui contient des rendez-vous PLANIFIE ou EFFECTUE, Then ils restent affichés et actionnables, et le bandeau ajoute « N séance(s) planifiée(s) ce jour » ; ABSENT et ANNULE ne comptent pas ; aucun rendez-vous n'est déplacé ni bloqué.
3. Given un changement de période (précédent, suivant, aujourd'hui, jour/semaine), Then les fériés de la nouvelle période sont chargés (une requête) ; si leur chargement échoue, l'agenda s'affiche quand même sans bandeau.
4. Given la kiné qui ajoute un férié, Then l'écran affiche, sans bloquer, « N séance(s) déjà planifiée(s) ce jour : elles ne sont pas modifiées » quand N > 0 (lecture de l'agenda du jour, séances actives), et rien quand N = 0.
5. Given la secrétaire, Then elle voit les bandeaux dans l'agenda.
6. Given l'arabe actif (drapeau de test), Then `dir=rtl`, bandeau lisible, aucun débordement ; les clés `joursFeries.*` ont la même liste en `fr.json` et `ar.json`.

## 6. Tests à écrire en premier (TDD)
Ordre : les tests 1 à 5 (purs) avant tout code ; 6 (migration) avec `V4_2` ; puis intégration ; puis front.
Unitaires, sans Spring :
1. **`GenerateurSerieFeriesTest`** : exemple de référence (règle 3) ; deux fériés consécutifs dans la série ; férié le jour de `dateDebut` ; férié non demandé, avant `dateDebut`, après la dernière occurrence (non listés) ; `nombre = 1` sur un férié ; `sauter = false` ; 30 séances un jour par semaine avec 3 fériés : 30 occurrences, 3 sautés ; fuseau `Africa/Tunis` (00:30 locale sautée, 23:30 la veille non) et exécution sous deux fuseaux de JVM ; horizon : tous les mercredis fériés pendant 400 jours avec jours = mercredi seul => `ValidationMetier("joursSemaine", "TROP_DE_JOURS_FERIES")` ; le test se termine en moins d'une seconde (pas de boucle infinie).
2. **Non-régression par oracle** (`GenerateurSerieSansFerieTest`) : copie figée, dans le test, de l'algorithme actuel de `generer` (la boucle de la v3) ; pour des paramètres déterministes couvrant les 7 jours, les 30 valeurs de `nombre`, durées 5, 30, 45, 480, trois dates de début dont fin d'année et changement d'heure éventuel, `genererAvecFeries(..., Map.of(), true)` ET `genererAvecFeries(..., fériés quelconques, false)` donnent exactement la liste de l'oracle, et `joursFeriesSautes` est vide. Les fichiers `GenerateurSerieTest`, `DetecteurConflitsTest`, `DemoCalendrierTest` restent SANS modification et verts.
3. `JoursFeriesNormalisationTest` : libellé rogné ; arabe 80 caractères accepté ; 81 refusé ; espaces seuls refusés.
4. `SerieRequestDefautTest` (mappage) : champ absent => `sauterJoursFeries = true` ; `false` explicite respecté.
5. Architecture (ajouts à `ArchitectureTest`) : `JourFerie` porte `@TenantId` (R2 le vérifie déjà, un test négatif n'est pas nécessaire) ; `JourFerieRepository` n'étend ni `CrudRepository` ni `JpaRepository` ; `rendezvous` ne dépend ni de `cabinet.domain` ni de `JourFerieRepository` (règle existante, inchangée) ; `cabinet` ne dépend toujours que de `commun` et `audit.service` (pas de `rendezvous` : c'est pourquoi le nombre de séances d'un jour est lu par le front).
Intégration (Testcontainers, deux cabinets A et B, données fictives, nom `JoursFeriesApiTest` pour S3b-1, `SerieJoursFeriesApiTest` pour S3b-2) :
6. `JourFerieMigrationTest` (section 1).
7. S3b-1 critères 1 à 9 : création, doublon, courses (deux threads, une seule ligne), validations par champ, arabe relu, suppression et double suppression, audit (SQL : action, `details`, absence de `patient_id`), échec d'audit, matrice de permissions (KINE, SECRETAIRE, anonyme), période, table vide après démarrage du profil `demo` (`DonneesDemoTest` étendu : zéro jour férié).
8. Isolation (`JoursFeriesIsolationTest`) : A crée, B liste vide ; B `DELETE` de l'id de A => 404 et ligne intacte (SQL) ; même `(jour)` dans A et B sans conflit ; le journal de B ne contient aucune ligne de A ; série de B aux mêmes dates que le férié de A : aucune date sautée ; série de A sautée.
9. S3b-2 critères 1 à 10 : exemple de référence en simulation ET en création (mêmes dates), `serie_seances.nombre = 10`, 10 `rendez_vous` en SQL, aucun le 9 ; férié et rendez-vous existant ; férié plus conflit en `REFUSER` et `SAUTER` ; `sauterJoursFeries` faux et absent ; fériés hors série non listés ; `nombre = 1` ; horizon (400, aucune ligne) ; férié ajouté après coup (lignes `rendez_vous` et `serie_seances` inchangées, aucune ligne `UPDATE_RDV`) ; `CREATE_SERIE.details.joursFeriesSautes` entier seulement, sans date ni libellé.
10. **Non-régression des séries sans férié** : `SerieApiTest`, `CoursesCreneauTest`, `VerrouPraticienTest`, `AgendaIsolationTest`, `DonneesDemoAgendaTest` et les tests de S4 touchant aux séries (`RattachementRetroactifIT`) NON modifiés et verts ; en plus `SerieSansFerieIdentiqueTest` : un cabinet sans férié, mêmes requêtes que `SerieApiTest` (S3-1, S3-2) : réponses identiques champ par champ, avec pour seule différence `joursFeriesSautes: []`.
11. Rattrapage de course : insertion concurrente d'un rendez-vous entre vérification et écriture sur une série qui saute un férié : 409 `CRENEAU_OCCUPE`, rollback complet, `conflits` calculés après le saut du férié (le férié n'y figure pas).
12. Nombre de requêtes : `preparer` ajoute exactement UNE requête (lecture des fériés), constante quel que soit le nombre de fériés du cabinet (0, 5, 50).
13. Ordre des verrous : `VerrouPecPraticienTest` et `VerrouPraticienTest` inchangés et verts ; test explicite : aucune requête `FOR UPDATE` sur `jour_ferie` pendant `POST /series`.
14. Contrat : `ContratOpenApiTest` (section 3). 15. `ToStringAgendaSansDonneesTest` étendu : `JourFerie.toString()` ne contient ni libellé ni date (principe commun ; le libellé n'est pas une donnée de santé mais le test est gratuit).
Front (`npm test`, écrits avant le code) :
16. `jours-feries.service.spec` (appels `GET`, `POST`, `DELETE`, mapping des erreurs 409 et 400) ; `jours-feries.component.spec` : liste triée, ajout (date et libellé obligatoires, libellé 80 caractères), erreur 409 affichée par `error.JOUR_FERIE_DEJA_EXISTANT`, suppression avec confirmation, état vide, absence de formulaire sans `CABINET_PARAMETRER`, message du nombre de séances déjà planifiées (appel de lecture de l'agenda mocké : N = 3 puis N = 0).
17. `agenda.store.spec` : fériés chargés avec la période, `JourAgenda.ferie` renseigné par date (comparaison de chaînes `AAAA-MM-JJ`, aucun `Date` du navigateur), nombre de séances actives un jour férié, ABSENT et ANNULE exclus, échec de chargement des fériés ignoré sans erreur d'agenda.
18. `agenda-jour.component.spec` et `agenda-semaine.component.spec` : bandeau présent avec libellé ; absent sinon ; rendez-vous toujours affichés ; texte (pas seulement une couleur).
19. `serie-dialog.component.spec` : case cochée par défaut ; décochée => requête avec `sauterJoursFeries: false` ; simulation avec `joursFeriesSautes` => liste distincte des conflits, « 10 séances » inchangé ; création non appelée avant « Créer ».
20. `mock-agenda.spec` : le mock reproduit le saut (exemple de référence) pour que front et back convergent.
21. i18n : test existant fr/ar même liste de clés ; `parametres.component.spec` étendu ; RTL : `ar` actif en test, `dir=rtl`, bandeau et formulaire sans débordement.

## 7. Front : fichiers
- `core/api/agenda.models.ts` : `JourFerie`, `JourFerieEcriture`, `JourFerieSaute` ; `SerieRequest.sauterJoursFeries?` ; `SimulationSerie.joursFeriesSautes` et `SerieCreee.joursFeriesSautes`.
- `core/api/jours-feries.service.ts` : `lister(from, to)`, `creer`, `supprimer` ; `mock-agenda.ts` et `mock-backend.interceptor.ts` : routes `/cabinet/jours-feries` et saut dans la simulation du mock ; `core/api/mock-http.ts` si nécessaire.
- `features/cabinet/jours-feries.component.ts` (S3b-1) : section de `parametres.component` (titre, aide « Saisissez vos jours fériés : ils sont sautés dans les nouvelles séries ; les séances déjà planifiées ne bougent pas », sélecteur d'année, liste date + libellé + bouton supprimer, formulaire date + libellé, avertissement du nombre de séances déjà planifiées après ajout). Visible avec `CABINET_PARAMETRER` seulement, comme le reste de l'écran. Aucun nouveau point de menu ni nouvelle route.
- `features/agenda/agenda.store.ts` (S3b-3) : signal des fériés de la période (une requête avec `from` et `to` de l'agenda, lancée avec le chargement des rendez-vous), `JourAgenda.ferie` (libellé ou nul) et `nbSeancesFerie` en `computed` ; `agenda-jour.component.ts` : bandeau texte avec `data-testid="jour-ferie-<date>"` ; la semaine en hérite.
- `features/agenda/serie-dialog.component.ts` (S3b-2) : case `sauterJoursFeries` cochée par défaut, liste « jours fériés sautés » sous la simulation, distincte du tableau des conflits ; le décompte annoncé reste `nombre`.
- i18n (`public/i18n/fr.json`, `ar.json`) : `joursFeries.titre`, `joursFeries.aide`, `joursFeries.jour`, `joursFeries.libelle`, `joursFeries.ajouter`, `joursFeries.supprimer`, `joursFeries.confirmerSuppression`, `joursFeries.vide`, `joursFeries.seancesDejaPlanifiees` (pluriel), `agenda.ferie`, `agenda.ferieAvecSeances` (pluriel), `serie.sauterJoursFeries`, `serie.joursFeriesSautes`, `error.JOUR_FERIE_DEJA_EXISTANT`, `error.TROP_DE_JOURS_FERIES` ; arabe : copie en français marquée `TODO_AR`, masqué par `arabeActif = false` (ADR-010), traduction avec le lot arabe ; dates via `Intl` selon la langue active (`formaterJourLong`), propriétés CSS logiques (`inline-start`), aucune icône directionnelle.

## 8. E2E (testeur)
`JoursFeriesE2E` (jeu de démonstration, dates relatives à l'horloge, libellés fictifs) :
1. En kiné : Paramètres, ajouter un férié fictif un mercredi à plus de trois semaines ; aucun avertissement quand N = 0 (critère S3b-3.4, le produit suit le critère) ; le férié apparaît dans la liste.
2. En secrétaire : ouvrir P08 (hors CNAM), nouvelle série lun/mer/ven, 10 séances, simuler : le mercredi férié apparaît dans « jours fériés sautés » avec son libellé, la série annonce 10 séances ; créer ; vue semaine du férié : bandeau, aucune séance ce mercredi, la dernière séance de la série est plus tard qu'en l'absence de férié.
3. Nouvelle série à 1 séance un mercredi avec la case décochée : la séance est posée le jour férié ; l'agenda affiche le bandeau « 1 séance planifiée ce jour » et la séance reste actionnable.
4. En kiné : ajouter un second férié sur un jour contenant déjà une séance : l'avertissement « 1 séance déjà planifiée » s'affiche ; supprimer les deux fériés ; en secrétaire : plus de bandeau, aucun bouton d'écriture dans Paramètres (route refusée).
RTL : `JoursFeriesRtlE2E` reporté tant que l'arabe est masqué (couvert par le test de composant 21) ; dette D-S3b-2.

## 9. Ordre des tâches et définition de fini
0. Contrat 0.7.0 (`openapi.yaml`) et mock du front : le front peut démarrer.
1. Tests 1 à 5 (purs), `genererAvecFeries`, `JourFerieSaute` ; `GenerateurSerie.generer` délègue ; vérifier que les tests existants restent verts SANS modification.
2. `V4_2` et `JourFerieMigrationTest` ; entité, repository, `JoursFeriesService`, contrôleur, audit, `Contraintes` (tests 6 à 8, 15) : tranche S3b-1 en back.
3. `SerieService.preparer`, DTO (tests 9 à 13) : tranche S3b-2 en back.
4. Front en parallèle : S3b-1 (écran), S3b-2 (dialogue), S3b-3 (agenda) avec les tests 16 à 21.
5. E2E, `mvn verify`, `npm test`, revue.
Fini quand : critères S3b-1.1 à 9, S3b-2.1 à 11, S3b-3.1 à 6 testés ; tests existants de séries, verrous et démo non modifiés et verts ; `DonneesDemoTest` prouve zéro férié ; contrat 0.7.0 et `ContratOpenApiTest` alignés ; `mvn verify` et `npm test` verts ; feu vert du reviewer. Une story = une branche = un commit propre (trois tranches sur la branche, commit unique à la fin, ou un commit par tranche si le CEO préfère).

## 10. Risques et dette
- Dates de fêtes mobiles : la kiné peut oublier ou se tromper de date, et une série est alors générée sur un jour réellement férié. Atténuation : le bandeau dans l'agenda rend la situation visible ; rien n'est bloqué. Aucune source officielle n'est intégrée (règle de la story).
- Saisie annuelle répétitive : dette D-S3b-1 (saisie de plusieurs dates à la suite, copie de l'année précédente), à décider après retour de la sœur (QO-47).
- Série qui s'allonge : la date de fin d'une série change sans que l'utilisateur l'ait demandée ; la simulation l'affiche, la case est décochable. Si la sœur préfère « on perd la séance » (option 3a d'ADR-027), un changement d'une boucle et de deux tests.
- `GET /cabinet/jours-feries` appelé à chaque navigation de l'agenda : requête bornée et indexée par la contrainte d'unicité ; si le coût se voit, cache de session côté front (non fait, YAGNI).
- Le nombre de séances « déjà planifiées » à la saisie dépend d'un appel d'agenda côté front (donc une ligne `LIST_RDV` dans le journal pour la kiné) : acceptable, c'est une lecture de l'agenda par une utilisatrice habilitée ; alternative écartée : dépendance `cabinet` vers `rendezvous` (interdite par ArchUnit).
- Un férié créé entre la simulation et la création n'est pas pris en compte par la simulation déjà affichée : la création relit les fériés (pas de verrou) ; conséquence sans gravité (signal dans l'agenda).
- Migration `V4_2` : renommer en `V6` si S6a (`V5`) était fusionnée avant S3b sur un environnement partagé.
- Pas de RTL e2e tant que l'arabe est masqué (D-S3b-2).
- Hors périmètre : calendrier officiel préchargé, jours de fermeture par praticien (congés), blocage de la prise de rendez-vous un jour férié, déplacement automatique des séances existantes, récurrence annuelle.

## 11. À trancher par le CEO (5 lignes)
1. Nombre de séances (D3, ADR-027 point 3) : confirmer « une série de 10 reste de 10 séances et se termine plus tard » (recommandé : l'accord CNAM compte 10 séances) plutôt que « un férié fait perdre une séance ».
2. Case « sauter les jours fériés » (D5, ADR-027 point 5) : accepter le champ `sauterJoursFeries` (défaut vrai) car un rendez-vous isolé est une série de 1 et il n'existe pas d'autre moyen de poser volontairement une séance un jour férié.
3. Suppression (D2) : accepter le DELETE physique audité sur cette seule table, sans modification d'une ligne existante (corriger un libellé = supprimer et recréer), plutôt que l'archivage habituel.
4. Pas de donnée de démo ni de fériés préchargés (D7) : accepter que la démonstration et l'e2e saisissent eux-mêmes leurs dates ; et `V4_2` comme numéro de migration (D8).
5. Livraison : une branche et un commit final pour les trois tranches S3b-1 à S3b-3, ou un commit par tranche ; et ne pas modifier `openapi.yaml` avant le démarrage du dev (la première tâche le fait).
