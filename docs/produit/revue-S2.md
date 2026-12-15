# Revue S2 : fiche patient et consentement

Rapport du `reviewer` (lecture seule), enregistré par le CEO. Branche `story/s2-patient-consentement`, code non commité au moment de la revue.
Relu : back (module patient, V2, démo, audit, ArchUnit), front (features/patients, mocks, i18n), e2e, `recette-S2.md`, contrat 0.5.0.

## Verdict : FEU VERT AVEC RÉSERVES
Aucun bloquant de sécurité ni de conformité. Deux corrections demandées avant le commit (M-1, M-2) ; M-3 à trancher.
Exécuté par le reviewer : `mvn verify` 391 tests verts (ArchUnit R1 à R9 inclus), `npm test` 191 verts. e2e non rejoués (82 tests du testeur, 2 rouges dus à BUG-1, corrigé depuis).

## Majeurs
- **M-1. Consentement actif non unique en base (course).** `V2__patient_consentement.sql` (l. 59), `ConsentementService.java` (l. 61-64). Le 409 `CONSENTEMENT_DEJA_ACTIF` repose sur « lire puis écrire » sans verrou : deux POST concurrents peuvent créer deux consentements non retirés ; le DELETE ne retire que le plus récent et le patient reste « consentement recueilli » après retrait. Correction : dans V2 (pas encore commitée, donc pas de V3), `CREATE UNIQUE INDEX ux_consentement_actif ON consentement (cabinet_id, patient_id) WHERE retire_le IS NULL;` ; remapper la violation 23505 vers `CONSENTEMENT_DEJA_ACTIF` (sinon `CONFLIT_UNICITE`) ; test dans `MigrationV2Test` ; option `ORDER BY recueilli_le DESC, id` dans le repository.
- **M-2. Le test unitaire du BUG-1 est aveugle.** `patient-detail.component.spec.ts` (l. 119-123), `patients-liste.component.spec.ts` (l. 51-52). `providersTest()` ne charge aucune traduction : le spec attend la clé brute, il passait avec le bug et passe avec le correctif. Correction : fournir une vraie traduction (`setTranslation('fr', …)` ou `fr.json`) et attendre « Pièce d'identité » / « Médecin prescripteur ou pathologie » ; garder `CHAMP_FUTUR` brut ; idem pour l'`aria-label` de la pastille de la liste.
- **M-3. `versionTexte` non contrôlée (ANO-2 du testeur).** `ConsentementService.java` (l. 53-58), `ConsentementController.java`, `ConsentementRequest` du contrat. N'importe quelle chaîne de 40 caractères est acceptée (« inconnue-xyz » donne 201) : on peut stocker une version qui ne correspond à aucun texte présenté. Option (a) liste blanche côté back (422 `VALIDATION_ERROR`), contrat amendé ; option (b) dette « avant donnée réelle ». Avis du reviewer : (a), car le texte est un brouillon et la liste n'a qu'une valeur.

## Mineurs
- m-1 : date de retrait posée avec l'horloge du navigateur (`patient-detail.component.ts` l. 193) ; recharger la fiche ou utiliser la réponse serveur.
- m-2 : `Math.multiplyExact(page, size)` (`PatientRechercheImpl.java` l. 176) lève une exception pour une page très grande, donc 500 ; borner `page` (même motif dans `AuditLogRechercheImpl`).
- m-3 : `numeroPiece` et `numeroAffiliation` de la recherche sans `@Size` (`PatientController.java` l. 166-168) ; ajouter `@Size(max=30)`.
- m-4 : Javadoc et commentaires disent « openapi v0.3 » (deux contrôleurs, `patients.service.ts`, `mock-patients.ts`) ; contrat en 0.5.0.
- m-5 : `ConsentementDto` a tous ses champs `NOT_REQUIRED` alors que le contrat renvoie un consentement complet.
- m-6 : champ téléphone sans `dir="ltr"` (`patient-formulaire.component.ts` l. 87), à faire à l'activation de l'arabe.
- m-7 : texte de consentement traduit FR/AR mais une seule version enregistrée ; à valider avec le texte juridique (H8, ANO-3).
- m-8 : `e2e/README.md` annonce encore 48 tests.

## Dette à consigner (dette-technique.md)
- D-12 (avant donnée réelle) : `pathologie`, `medecin_prescripteur`, `nom`, `prenom`, `telephone`, `adresse` et la colonne `recherche` sont en clair ; conforme ADR-007/021 (volume chiffré en attendant l'avis juridique H8), à confirmer avant donnée réelle.
- D-13 : AAD = colonne seulement (`kine/patient.numero_piece`), sans identité de ligne ni de cabinet ; un chiffré déplacé dans la même colonne se déchiffre ; clé commune à tous les cabinets. Atténué par droits SQL, FK composites, `@TenantId`. À examiner avant exposition publique.
- D-14 : recherche par pièce ou affiliation en GET (valeurs dans l'URL : historique, journaux proxy). Log applicatif neutralisé et testé. Avant exposition publique : POST `/patients/recherche` ou exclure la query string des access logs Caddy.
- D-15 : aucun endpoint d'archivage ni d'effacement (droit à l'effacement, rétention).
- D-16 : doublons concurrents non verrouillés (acceptable : simple avertissement).
- D-17 : arabe masqué, test RTL ignoré (aligné avec E-12).

## Points vérifiés conformes
- Isolation : `@TenantId` sur `Patient` et `Consentement`, `cabinetId` dans toutes les requêtes, repositories sans `findById` ni `delete`, même 404 pour patient inconnu, archivé ou d'un autre cabinet, FK composites.
- Droits : `@PreAuthorize` sur chaque méthode (R1), permissions testées, la secrétaire n'a pas `AUDIT_LIRE`.
- Aucune donnée patient dans les logs ni dans `audit_log.details` ; `toString()` sans donnée ; audit en échec fermé.
- Chiffrement `v2` par colonne avec AAD, index aveugles HMAC par cabinet et domaine, aucune requête native (R3).
- Migration V2 : append-only, droits `kine_app` sans DELETE ni TRUNCATE, UPDATE limité aux colonnes de retrait, CHECK de cohérence, testée.
- Démo : noms inventés, `0000xxxx`, `9900xxxx`, `@example.test`, profil `demo` seul, aucune donnée réelle. « Ben Salah Exemple » : patronyme courant, acceptable.
- Front : standalone, signals, i18n vérifiée par `hygiene.spec.ts`, CSS logiques, aucune donnée en cache navigateur.

## Conditions du feu vert
Corriger M-1 et M-2, relancer `mvn verify` et `npm test` avant le commit ; trancher M-3 ; consigner mineurs et D-12 à D-17.
