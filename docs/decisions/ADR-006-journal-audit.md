# ADR-006 : Journal d'audit des accès

Statut : ACCEPTÉ. Date : 2026-11-15. Hypothèses : H8.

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
