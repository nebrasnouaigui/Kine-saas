# Revue S4 : prise en charge CNAM, référentiel des bureaux, rattachement rétroactif

Rapport du `reviewer` (lecture seule), enregistré par le CEO (version condensée). Branche `story/s4-prise-en-charge`, code non commité. `npm test` relancé (459 verts) ; backend vérifié par mutation sur copies (A1, B, C, D, E, F, J détectées).

## Verdict : À CORRIGER (pas de feu vert)
Sécurité, isolation, audit, verrous, migrations, ArchUnit et règles métier sont conformes. 4 majeurs prouvés, tous petits.

## Majeurs
- **M-1 (= BUG-1 e2e, S4-11).** `pec-formulaire.component.ts:327-329`, `surErreur` pose `setErrors({serveur})` sur bureau, année et n° d'ordre. L'erreur ne disparaît que lorsque la valeur du MÊME contrôle change : corriger le seul n° d'ordre laisse le formulaire invalide et `enregistrer()` sort en silence. Correctif : un signal `codeEnDouble` (pas de `setErrors`), remis à faux par `valueChanges` des trois champs ; test de composant (409, correction, 2e POST) ; vérifier la modification.
- **M-2. Le PUT ne sait pas effacer une valeur.** `PecService.java:157-167`, `PecController.java:75-90`. `null` = « inchangé » côté back, mais le front envoie `null` pour un champ vidé : l'ancienne valeur revient sans erreur (qualité, fréquence, tarif, référence, nom d'assuré, racine). Décision CEO : option A, PUT = remplacement complet (`bureauCnam`, `annee`, `numeroOrdre`, `nbPrescrites` obligatoires, `null` efface un champ facultatif), le front envoie toujours le corps complet, `PEC_FIGEE` continue de refuser les écarts des champs figés.
- **M-3. Valeur rejetée journalisée par Spring** (DEBUG, `HandlerMethod`, `DispatcherServlet`), même défaut que `FilterChainProxy` en S2. Correctif : épingler à `warn` dans `application.yml` ; étendre `PecConfidentialiteTest` (qualité, décision, `statutCycle` en valeurs fictives).
- **M-4. `PUT /pec/{id}` accepte un bureau vide ou d'espaces.** Correctif : `@NotBlank`/`@Size(min=1)`, CHECK `ck_pec_bureau` dans V4 (non commitée), test API.

## Mineurs
- m-1 `PecResume` sans `bureauCnam` (le front découpe le code) : ajouter le champ (required) maintenant, supprimer `bureauDe`.
- m-2 verrou praticien → PEC sur `POST /series` avec `pecId` non prouvé de façon déterministe ; idem `RendezVousService.rattacher`.
- m-3 assertions creuses dans `VerrouPecPraticienTest` (l. 194 et dernière assertion).
- m-4 garde ArchUnit « jamais `Praticiens.verrouiller` » sans test négatif, non transitive.
- m-5 `RattachementSerie` écrase un `pec_id` déjà posé ; audit émis même si 0 rattaché.
- m-6 `ContratOpenApiTest` : assouplissement allOf/nullable à documenter.
- m-7 `PEC_FIGEE` renvoie `champsManquants` (nom hérité).
- m-8 duplication « verrou + lecture des places » (`PecService.rattacherSerie` / `ControleAccordPec`).
- m-9 `PecDemo` : année 2026 en dur.
- m-10 pas de pagination dans le dialogue de rattachement (suffisant en MVP).

## Choix du dev acceptés
Audit de lecture sans `readOnly` (échec fermé) ; repositories sans accès générique + `findByIdForUpdate` JPQL ; `Propagation.MANDATORY` sur `ControleAccordPec` et `RattachementSerie` ; `PatientRefDto`/`PraticienResumeDto` dans `commun.api` ; mapping par nom de contrainte ; `fk_pec_confirmee_par` ; hors accord exclu de « faites » (ADR-024).

## Observations du testeur : avis
OBS-1 libellé « séance(s) » : dette D-34. OBS-2 hors accord non compté dans « faites » : correct (ADR-024). OBS-3 clic sur le champ prescrites : pas un bug. OBS-4 bouton de rattachement agenda pour la secrétaire : accepté MVP ; le vrai sujet est le « hors accord » confirmé par la secrétaire (D-31).

## Dette à consigner (section 8 de dette-technique.md)
D-31 permissions secrétaire / hors accord (avant donnée réelle, à trancher avec la sœur, QO-17) ; D-32 régularisation d'une séance hors accord ; D-33 mapping des contraintes derrière une interface ; D-34 pluriels (« (s) ») ; D-35 e2e (démo E9 non rejouable, arabe masqué, S4-14 non testable) ; D-36 « quelle séance la CNAM refusera » (avant S6a) ; D-37 valeur rejetée dans les logs (à fermer si M-3 corrigé). Mises à jour : D-24 (verrou KEY SHARE à l'insertion d'une PEC), D-26 (traitée pour agenda et PEC le 2026-11-21 ; reste fiche patient et `PatientResume` de S6a).

## Alignements de documents
`stories.md` S4-19, S4-12, S4-5, S4-6 et la tranche (colonne unique `statut_cycle`) ; `overview.md` R6 → R10 (lignes 5, 159, 176, 209, 264), section V4 (`GRANT UPDATE (pec_id)`, `fk_pec_confirmee_par`), ordre global des verrous ; ADR-026 R6 → R10 (lignes 11, 18, 28) ; contrat 0.6.0 (sémantique du PUT, `bureauCnam` de `PecResume`).

## Suggestion e2e
`AgendaE2E.critere12_et_15` non assoupli à tort ; durcir en vérifiant aussi `pec-ligne-*` vide et `pec-aucune` présent pour P08.
