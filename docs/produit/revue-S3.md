# Revue S3 : agenda, séries, durée variable

Rapport du `reviewer` (lecture seule), enregistré par le CEO. Branche `story/s3-agenda-series`, code non commité au moment de la revue. mvn et npm non relancés par le reviewer (557 et 316 tests verts selon le dev).

## Verdict : FEU VERT AVEC RÉSERVES
Aucun bloquant. Sécurité, isolation, audit, logs, contrainte d'exclusion, fuseau et cycle de modules : conformes. M-1 à corriger avant le commit ; M-2 à M-4 sont latents (S1c et D-15 pas livrées) mais petits : corrigés dans la même branche.

## Majeurs
- **M-1. Aucun test ne prouve que le verrou praticien est pris** (même défaut que S2 M-2). `CoursesCreneauTest`, `SerieService.java:163`, `RendezVousService.java:181`. Le filet 40P01/40001 -> 409 fait passer les tests de course avec ou sans `praticiens.verrouiller(...)` : si le verrou disparaît ou devient un no-op, le deadlock revient en silence en 409. Test déterministe demandé : une connexion propriétaire prend `select ... from utilisateur where id = :kine for update` ; `POST /series` doit rester bloqué (`wait_event_type = 'Lock'`) puis aboutir après le commit ; `POST /series/simulation` ne doit pas bloquer ; idem `PATCH /rendez-vous/{id}`.
- **M-2. Le dialogue de série impose le premier praticien** (`serie-dialog.component.ts:367`, `liste.find(moi) ?? liste[0]`) : la secrétaire doit choisir (S3-9, le back répond 400 `REQUIRED`). Option vide « Choisir… » obligatoire pour la secrétaire, préremplie pour un KINE ; test de composant. Latent jusqu'à S1c.
- **M-3. Durée par défaut périmée puis envoyée explicitement** (`serie-dialog.component.ts:251`) : lue une fois ; si `CabinetStore` n'est pas chargé, le champ affiche 30 et envoie `dureeMinutes: 30` (contredit S3-11). Mettre à jour tant que le champ est pristine, ou n'envoyer la durée que si modifiée.
- **M-4. Patient archivé : résumé vide mal géré** (`rdv-carte.component.ts:35`) : lien vers `/patients/{id}` sans texte. Afficher la clé i18n `patient_indisponible` et ne pas faire de lien quand `nom` est vide.

## Mineurs
- « 31 jours » : `RendezVousService.java:81` accepte 32 jours calendaires ; aligner le contrat (« écart `to - from` ≤ 31 »), pas le code.
- 409 avec `conflits` vide possible (filet 23P01, relecture avant validation du gagnant) : à documenter dans le contrat.
- `SimulationSerie`, `SerieCreee`, `Occurrence` : `required` à poser dans le code et le contrat (rétrocompatible).
- Conflits sans libellé : à conserver (ne pas révéler le patient occupant).
- `ApiExceptionHandler.champDeContrainte` (l. 181) : association par `contains("duree")` fragile ; nommer explicitement les CHECK de `serie_seances` (prochaine migration).
- `ContratOpenApiTest` écarte `pecId`, `pec`, `horsAccord`, `confirmerHorsAccord`, `tauxTvaBp`, `tarifSeanceDefautMillimes` : acceptable, à retirer story par story.
- Tests S1/S2 modifiés : `PatientsE2E` et `SecretaireE2E` acceptent `/` ou `/agenda` après un accès refusé (lâche : vérifier qu'on n'est pas sur l'écran interdit) ; `JournalAuditE2E` cherche dans les 5 lignes les plus récentes.
- `ContrainteCreneauTest.autre_praticien_et_autre_cabinet_acceptes` : la partie « autre cabinet » ne prouve pas la présence de `cabinet_id` dans l'exclusion.
- Accessibilité : boutons d'action des cartes identiques sans `aria-label` de contexte (patient + heure).

## Choix du dev non prévus : acceptés
SAUTER avec tout en conflit -> 409 (à écrire dans le contrat, `surConflit`) ; `details.nombre` = rendez-vous créés ; patient archivé -> résumé vide côté back ; driver `postgresql` en scope compile justifié (`Contraintes` lit le nom de la contrainte).

## Dette à consigner
D-22 (M-2, avant S1c), D-23 (M-3, M-4), D-24 (`PESSIMISTIC_WRITE` sur `utilisateur` : `FOR UPDATE` bloque brièvement les écritures avec FK vers ce praticien ; alternative `pg_advisory_xact_lock`), D-25 (`LIST_RDV` audité à chaque navigation : volume), D-26 (`PatientResumeDto` expose téléphone et date de naissance dans chaque rendez-vous : minimisation), D-27 (relever le contrat à 0.5.1).

## Suggestions
Isoler la lecture de SQLSTATE derrière une interface dans `commun` ; test de page agenda (changement de mode et fuseau) ; rejouer le critère 10 en e2e sur plusieurs tours après le correctif et mettre `recette-S3.md` à jour.

## Points vérifiés conformes
`@TenantId`, FK composites, 404 uniforme ; `@PreAuthorize` partout, `CABINET_PARAMETRER` réservé au KINE ; audit dans la transaction, échec fermé testé, `details` sans donnée patient ; `toString()` neutralisés ; démo 100 % fictive ; contrainte `[debut, fin)` avec `CHECK fin > debut`, seuls PLANIFIE et EFFECTUE occupent, pas de DELETE ; `GenerateurSerie` par `ZoneId` du cabinet ; front : `Intl timeZone`, pas de `process`/`fs` hors tests ; i18n FR/AR à parité (258 clés) ; CSS logiques ; ArchUnit adapté sans affaiblissement.
