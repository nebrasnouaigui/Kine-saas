# ADR-016 : Numérotation sans trou (factures, reçus, déclarations)

Statut : PROPOSÉ (mécanisme ACCEPTÉ ; portée et exigence légale NON validées par un comptable). Date : 2026-11-15. **Amendements : v0.3 (2026-11-15), v0.4 (2026-11-21).** Hypothèses : H17. Questions : QO-29, QO-37, QO-43. Stories : S6a (reçus, factures hors CNAM), S6b (factures PEC), S7a (déclarations).

## Contexte
Le PRD exige une numérotation « allouée en transaction, sans trou, jamais réattribuée » [H17]. Un trou a été observé dans un fichier réel analysé (facture 002 absente d'une déclaration) : cause inconnue. Une séquence SQL (`SEQUENCE`, `SERIAL`) n'est PAS transactionnelle : un rollback consomme le numéro, donc crée un trou. L'exigence légale tunisienne n'est pas confirmée ; le mécanisme doit être correct dans l'hypothèse stricte (le plus sûr) sans coût notable.

## Options
1. `SEQUENCE` PostgreSQL : simple, sans verrou, mais des trous à chaque échec.
2. `SELECT max(numero)+1` : course entre deux transactions, ou verrou de table.
3. **Table de compteurs, une ligne par (cabinet, type, période) ; incrément dans la MÊME transaction que l'insertion du document.** Le verrou de ligne sérialise les allocations concurrentes ; un rollback annule l'incrément.

## Décision
- Option 3 :
  ```
  compteur_numerotation(cabinet_id, type CHECK(FACTURE|RECU|DECLARATION), cle VARCHAR(40), dernier_numero INT NOT NULL,
                        PRIMARY KEY (cabinet_id, type, cle))
  ```
  Allocation : `INSERT ... (dernier_numero) VALUES (1) ON CONFLICT (cabinet_id, type, cle) DO UPDATE SET dernier_numero = compteur_numerotation.dernier_numero + 1 RETURNING dernier_numero`, exécutée dans la transaction qui insère le document. Une classe `commun/numerotation/Numerotation` (interface `allouer(cabinetId, type, cle)`), requête native paramétrée avec `cabinet_id` (exception ADR-002 documentée et testée).
- `cle` = portée de la numérotation, calculée par une fonction unique `PorteeNumerotation` : par défaut `<annee>` (factures, reçus : repart à 1 en janvier [D FK 3]) ; `<annee>-<mois>` pour les déclarations (code DEC/mois/année/n°, à confirmer QO-43). **Portée par cabinet par défaut. Si la sœur confirme un prestataire par praticien dont chacun numérote sa propre série (QO-37), la portée devient `<praticien>:<annee>` : à décider AVANT la première vraie facture ; changer ensuite casserait la continuité.**
- Année = année de la date du document dans le fuseau du cabinet (ADR-009), jamais UTC.
- Le document stocke `annee` et `numero` (entiers) avec `UNIQUE (cabinet_id, type_ou_table, annee, numero)` ; l'affichage « 2026/0001 » est calculé (zéro à gauche sur 4 chiffres). (Remplacé par l'amendement v0.4 pour la forme d'affichage.)
- Jamais de suppression ni de réattribution : `REVOKE DELETE` sur `facture` et `recu` pour le rôle applicatif. Annulation = statut `ANNULEE` (motif, auteur, date), le numéro reste utilisé ; le remplacement reçoit un NOUVEAU numéro.
- Idempotence : une facture active par PEC (`UNIQUE (pec_id) WHERE statut = 'GENEREE'`) ; la génération relit l'existante AVANT d'allouer (aucun numéro consommé sur une redemande, S6b critère 2).
- Contrôle de continuité : requête d'audit `numeros = 1..max` par (cabinet, année) exécutée dans les tests et exposée au runbook ; un trou détecté est une alerte, jamais corrigé automatiquement.

## Tests exigés (écrits avant le code)
1. 20 threads allouent en parallèle : numéros 1..20 distincts, sans trou.
2. Insertion du document qui échoue après l'allocation (exception simulée) : rollback, le numéro suivant est le même (pas de trou).
3. Nouvelle année (Clock fixe, 31 décembre 23:30 UTC = 1er janvier 00:30 à Tunis) : le numéro repart à 1 selon le fuseau du cabinet.
4. Annulation : numéro conservé, remplacement = numéro suivant.
5. Deux cabinets : compteurs indépendants.

## Conséquences
- Les générations d'un même cabinet et d'une même année sont sérialisées (quelques par jour : négligeable).
- Une restauration de sauvegarde (ADR-013) peut faire réémettre un numéro déjà imprimé si des documents ont été créés après le dump : procédure du runbook (ne pas rouvrir le service avant de comparer avec les documents imprimés ; exigence ops, pas applicative).
- Pas de numérotation « par séquence PostgreSQL » nulle part pour des numéros légaux ou affichés au patient.
- Si le comptable ne demande aucun sans-trou, le mécanisme reste valable (coût nul) : on ne le relâche pas.

## Amendement v0.3 (2026-11-15) : première utilisation par S6a (reçus)
- `compteur_numerotation` et `commun/numerotation/Numerotation` sont créés par la migration et le code de **S6a** (premier consommateur), pas par S6b. La table porte une clé étrangère `cabinet_id -> cabinet(id)` (le `truncate ... cascade` des tests la vide). Le type `RECU` est utilisé par S6a avec la clé `<annee>` ; `FACTURE` et `DECLARATION` figurent déjà dans le CHECK.
- Exception à la règle « pas de requête native » (ADR-002) : la SEULE requête native du code applicatif est celle de `commun.numerotation` ; la règle ArchUnit « aucun `createNativeQuery` ni `JdbcTemplate` dans `main` » l'autorise explicitement par son nom de paquet.
- Reçu et QO-38 : un reçu est numéroté dans la séquence `RECU`. Si la réponse à QO-38 est « le patient hors CNAM reçoit une facture », ses documents devront passer dans la séquence `FACTURE` (continuité légale) ; la décision doit précéder la première vraie facture (ADR-025 point 7, classe isolée `PolitiqueDocumentPatient`). (Résolu par l'amendement v0.4.)
- Un reçu ANNULE garde son numéro (aucune réattribution) ; le test « annulation » ci-dessus vaut pour les reçus.

## Amendement v0.4 (2026-11-21, plan S6a v0.2, ADR-028) : facture hors CNAM, avoir, essai, format
- **QO-38 répondue [CC]** : le patient hors CNAM reçoit une FACTURE, numérotée dans la suite `FACTURE` (clé `<annee>`). Le reçu `RECU` ne subsiste que pour la part d'un patient AVEC PEC (QO-49 provisoire). Une suite annuelle UNIQUE par cabinet pour les factures PEC (S6b) et hors CNAM.
- **CHECK du compteur** : `FACTURE`, `FACTURE_ESSAI`, `RECU`, `DECLARATION`. Le type `FACTURE_ESSAI` numérote les factures du MODE ESSAI (aucune confirmation écrite du comptable : ADR-028) ; la suite `FACTURE` n'est alors jamais touchée, donc la première facture réelle est le numéro 1 de l'année.
- **Avoir** : ligne de `facture` de type AVOIR, numérotée dans la MÊME suite que les factures (essai ou réelle). Hypothèse à confirmer par écrit (QO-29 point 2) ; isolée dans `PorteeNumerotation.suiteAvoir()` ; si la réponse est « suite séparée », un type `AVOIR` s'ajoute par migration, sans reprise tant qu'aucune facture réelle n'existe.
- **Unicité** : `UNIQUE (cabinet_id, essai, annee, numero)` sur `facture` ; `UNIQUE (cabinet_id, annee, numero)` sur `recu`. Idempotence : une facture ACTIVE par encaissement (index unique partiel), relue avant d'allouer.
- **Format d'affichage** (remplace « 2026/0001 ») : `0001/2026` (« n°/année » observé et confirmé [CC]), reçu `R-0001/2026`, essai `E-0001/2026`. Calcul pur dans `FormatNumeroDocument` ; le stockage `annee` + `numero` ne change pas.
- **Ordre des verrous** : le compteur est le DERNIER verrou pris (après praticien, PEC, rendez-vous, encaissement : ADR-024 v0.3).
- **Contrôle de continuité** : par (cabinet, `essai`, année) ; les documents d'essai sont contrôlés dans leur propre suite.
- Tests ajoutés : suites réelle et essai indépendantes, aucune ligne `FACTURE` en mode essai, 20 threads mêlant factures et avoirs, test de nommage `..._suite_avoir_a_confirmer`.

## Amendement v0.5 (2026-11-22, plan S6b v0.1, ADR-029) : facture CNAM d'une PEC
- La facture d'une PEC partage la suite `FACTURE` (ou `FACTURE_ESSAI`) de la facture hors CNAM : UNE suite par cabinet et par année (S6b-11). Portée par cabinet inchangée ; QO-37 (par praticien) à trancher AVANT la première facture réelle ; `praticien_id` est déjà copié sur la facture.
- UNE facture ACTIVE par PEC : index unique partiel `ux_facture_pec_active (pec_id) WHERE type = 'FACTURE' AND statut = 'EMISE'` (lot 2, migration `V6`). Génération idempotente : la facture active est relue AVANT d'allouer le numéro (200, aucun numéro consommé). Le numéro est alloué en DERNIER verrou, dans la transaction de l'INSERT.

## Amendement v0.6 (2026-11-29, plan S7a, ADR-031 point 6) : suite DECLARATION
- La suite `DECLARATION` (déjà dans le CHECK de V5) est ANNUELLE : clé de portée = `<annee>` (et non `<annee>-<mois>` comme le prévoyait le tableau des suites), par cabinet, sans trou ; le mois ne figure que dans le code affiché `DEC/MM/AAAA/NNN`. Année et mois = ceux du cabinet (fuseau du cabinet, jamais UTC) à l'instant de confirmation (lot 2). Numéro alloué en dernier verrou (compteur), dans la transaction de confirmation. Le lot 1 n'alloue aucun numéro DEC (brouillons : code NULL).
