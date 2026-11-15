# ADR-016 : Numérotation sans trou (factures, reçus, déclarations)

Statut : PROPOSÉ (mécanisme ACCEPTÉ ; portée et exigence légale NON validées par un comptable). Date : 2026-11-15. Hypothèses : H17. Questions : QO-29, QO-37, QO-43. Stories : S6a (reçus), S6b (factures), S7a (déclarations).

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
- Le document stocke `annee` et `numero` (entiers) avec `UNIQUE (cabinet_id, type_ou_table, annee, numero)` ; l'affichage « 2026/0001 » est calculé (zéro à gauche sur 4 chiffres).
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
- Reçu et QO-38 : un reçu est numéroté dans la séquence `RECU`. Si la réponse à QO-38 est « le patient hors CNAM reçoit une facture », ses documents devront passer dans la séquence `FACTURE` (continuité légale) ; la décision doit précéder la première vraie facture (ADR-025 point 7, classe isolée `PolitiqueDocumentPatient`).
- Un reçu ANNULE garde son numéro (aucune réattribution) ; le test « annulation » ci-dessus vaut pour les reçus.
