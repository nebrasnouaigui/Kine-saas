# ADR-006 : Journal d'audit des accès

Statut : ACCEPTÉ. Date : 2026-11-15. **Amendements : v0.2, v0.3 (2026-11-15), v0.4 (2026-11-21).** Hypothèses : H8.

## Contexte
O6 : 100 % des lectures/écritures du dossier patient tracées. S1 introduit le journal ; toutes les stories l'alimentent.

## Options
1. Aspect AOP générique sur tous les contrôleurs : peu de code, mais magique, difficile de savoir quoi est tracé et avec quelle ressource.
2. Triggers PostgreSQL : voit les écritures, pas les lectures.
3. **Appel explicite à `AuditService.enregistrer(...)` dans les services applicatifs, dans la même transaction**, plus un test qui vérifie chaque cas d'usage.

## Décision
- Option 3. Le service d'audit est dans le module `audit`, l'interface publique : `enregistrer(AuditAction action, TypeRessource type, UUID ressourceId, UUID patientId, Map<String,Object> details)`. L'utilisateur, le cabinet, l'IP et le `request_id` sont pris dans le contexte de requête.
- Même transaction que l'opération : si l'audit échoue, la lecture/écriture échoue (fail closed). Exception : les échecs de connexion, journalisés dans leur propre transaction car aucune autre n'existe.
- Table `audit_log` en ajout seul : le rôle PostgreSQL de l'application n'a que `INSERT` et `SELECT` sur cette table (`REVOKE UPDATE, DELETE`), documenté dans la migration et testé. Pas de clé étrangère bloquante sur `utilisateur` (on conserve l'historique).
- Contenu : jamais de donnée de santé ni de PII dans `details` (identifiants techniques, noms de champs modifiés, période demandée). Le texte de recherche patient n'est pas enregistré.
- Catalogue d'actions (enum) : `LOGIN`, `LOGIN_ECHEC`, `LOGOUT`, `COMPTE_VERROUILLE`, `CREATE_UTILISATEUR`, `UPDATE_UTILISATEUR`, `READ_AUDIT`, `CREATE_PATIENT`, `READ_PATIENT`, `UPDATE_PATIENT`, `SEARCH_PATIENT`, `CREATE_CONSENTEMENT`, `CREATE_SERIE`, `LIST_RDV`, `UPDATE_RDV`, puis les actions des stories suivantes.
- Consultation : `GET /api/v1/audit-logs`, rôle KINE, filtres date, utilisateur, action ; elle est elle-même auditée (`READ_AUDIT`).
- Rétention : conservation minimale 12 mois par défaut (à valider juridiquement) ; pas de purge en MVP.

## Conséquences
- Chaque nouveau cas d'usage doit appeler l'audit : check-list de revue + test.
- Volume : une ligne par appel d'agenda ou de fiche ; index `(cabinet_id, occurred_at)`.

## Amendement v0.2 (2026-11-15) : libellé lisible des ressources
- Le journal ne stocke toujours AUCUN nom (pas de PII dans `details`, ligne en ajout seul). La réponse de `GET /audit-logs` ajoute `ressourceLibelle`, calculé à la lecture : nom et prénom du patient si `patient_id` est renseigné, sinon nom de l'utilisateur ciblé pour `UTILISATEUR`, sinon nul (cible disparue ou ressource sans nom).
- Mécanisme : le module `audit` définit deux ports de lecture, `NomsUtilisateurs` (existant) et `NomsPatients` (nouveau, implémenté par `patient` en S2, avec `@Lazy` pour éviter le cycle). Une seule requête par port et par page (résolution par lot).
- Conséquence assumée : le journal, lisible par le seul KINE (`AUDIT_LIRE`), affiche des noms de patients ; sa consultation est elle-même auditée (`READ_AUDIT`). À valider par le CEO (point en suspens).
- Nouveaux types de ressources et actions à prévoir avec S4 à S7 (`PEC`, `FACTURE`, `DECLARATION`, `PAIEMENT`, `RECU`, `EXPORT_DECLARATION`...) : le contrat les déclare extensibles, le front tolère une valeur inconnue.
- Filtre `patientId` sur `GET /audit-logs` (« qui a ouvert ce dossier ») : ajout non cassant prévu avec S2 ; l'index `(cabinet_id, patient_id)` existe déjà.

## Amendement v0.3 (2026-11-15) : décision D-3 du CEO, S4, S6a
- **Repli « patient indisponible » (S1-9)** : `NomsPatients.noms(cabinetId, ids)` ne renvoie que les patients du cabinet NON archivés ; un patient archivé ou d'un autre cabinet est simplement absent du résultat, donc `ressourceLibelle = null` pour une ligne qui porte un `patientId`. Le front traduit ce cas en clé i18n `audit.patient_indisponible`. Le serveur ne renvoie jamais de texte traduit. L'implémentation (`PatientNoms`, module `patient`) utilise une requête de projection (nom et prénom seulement, aucune colonne chiffrée chargée) et vérifie `cabinetId == TenantContext.courant()` (échec fermé : carte vide sinon). `NomsPatientsParDefaut` (`@ConditionalOnMissingBean`, sensible à l'ordre de configuration) est SUPPRIMÉE dans la même PR que `PatientNoms`, avec un test « un seul bean NomsPatients ».
- Piège à tester : un cas d'usage de lecture qui audite ne doit PAS être `@Transactional(readOnly = true)` (l'insertion de la ligne d'audit échouerait, la connexion étant en lecture seule) ; `AuditService.enregistrer` exige déjà `Propagation.MANDATORY`.
- Catalogue d'actions ajouté : S4 `CREATE_PEC`, `READ_PEC`, `LIST_PEC`, `UPDATE_PEC` (sous-opération dans `details.operation` : CHAMPS, ACCORD, CONFIRMATION, REOUVERTURE, RATTACHEMENT ; `details` peut porter statuts et nombres de séances, jamais le n° d'assuré) ; S6a `CREATE_ENCAISSEMENT`, `READ_ENCAISSEMENT`, `LIST_IMPAYES`, `CREATE_PAIEMENT`, `CANCEL_PAIEMENT`, `READ_RECU`, `READ_CAISSE` ; paramètres du cabinet `UPDATE_CABINET_PARAMETRES`. Types de ressources ajoutés : `PEC`, `ENCAISSEMENT`, `PAIEMENT`, `RECU`, `CAISSE`, `CABINET`. Toute ligne qui concerne un patient porte `patient_id` (le journal affiche donc son nom).
- `details` peut contenir des valeurs METIER numériques non nominatives pour les paramètres du cabinet (`{champ: {ancien, nouveau}}`) : ce n'est pas une donnée de santé.
- La passage à EFFECTUE d'une séance hors accord est auditée par `UPDATE_RDV` avec `details.horsAccord = true`.
- `AuditService.consulter` gagne le paramètre `patientId` (S2). Il utilise aujourd'hui `JpaSpecificationExecutor` ; le retrait de cette interface (dette M-7) peut se faire dans cette même modification (requête explicite), sans urgence.

## Amendement v0.4 (2026-11-21, plan S6a v0.2, ADR-028) : facture, avoir, correction
- Actions ajoutées : `CREATE_FACTURE` (facture émise, `details` : identifiant, numéro, type, `essai`, montants en millimes, taux), `READ_FACTURE`, `CREATE_AVOIR` (`details` : identifiant de la facture d'origine, numéro de l'avoir, motif par code), `UPDATE_ENCAISSEMENT` (`details.operation = CORRECTION` avec anciens et nouveaux montants ; jamais de nom). Type de ressource ajouté : `FACTURE` (facture et avoir). `patient_id` renseigné sur chacune ; le nom du patient n'est jamais écrit dans `details`.
- Lecture : `READ_ENCAISSEMENT` couvre le détail d'un encaissement et le solde d'un patient ; `LIST_IMPAYES` couvre les impayés et les séances à ouvrir (une ligne par appel, `patient_id` seulement si la liste est filtrée par patient).
- Le motif d'un avoir est un CODE d'une liste fermée (pas de texte libre) : aucune donnée personnelle n'entre dans `details` (leçon D-43).
- Le changement des paramètres de facturation (taux de TVA, tarif par défaut, identifiant fiscal, adresse) est audité par `UPDATE_CABINET_PARAMETRES` avec `{champ: {ancien, nouveau}}` ; l'identifiant fiscal et l'adresse sont des données du cabinet, pas de santé.
- Le levée du mode essai (ligne `validation_facturation`) est un acte d'exploitation hors application : journalisé par le runbook, pas par `audit_log`.
