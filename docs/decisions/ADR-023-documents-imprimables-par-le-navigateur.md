# ADR-023 : Documents imprimables rendus par le navigateur (pas de PDF serveur au MVP)

Statut : PROPOSÉ (valable pour le reçu de S6a ; à revoir pour la facture S6b si le comptable exige un document figé). Date : 2026-11-15. Stories : S6a (critère 2), S6b, S7a (impressions secondaires).

## Contexte
S6a demande un reçu « en PDF ». Le PRD v0.4 dit que les impressions deviennent secondaires. Les données du reçu sont des données de santé (nom du patient, date de séance). L'interface sera aussi en arabe (RTL).

## Options
1. Bibliothèque PDF côté serveur (OpenPDF, PDFBox) : dépendance de plus, polices arabes et formes contextuelles et sens RTL difficiles, le PDF est une copie de donnée de santé produite et éventuellement conservée côté serveur.
2. Service externe de rendu : transfert de données de santé hors du périmètre, refusé (ADR-003).
3. **Vue HTML « imprimer » dans Angular avec feuille de style d'impression** ; l'utilisateur imprime ou choisit « Enregistrer au format PDF » du navigateur.

## Décision
- Option 3. Le serveur ne livre que les données du document (`GET /recus/{id}`, auditée `READ_RECU`), numéro compris. Le front rend un composant `RecuImprimable` avec `@media print`, polices système, `dir` hérité de la langue (RTL géré par le navigateur), sans en-tête de navigation.
- Le serveur ne stocke et ne génère aucun PDF. Le numéro, le montant et le statut (EMIS ou ANNULE) viennent de la base ; un reçu ANNULE s'affiche avec un filigrane « ANNULÉ ». Une copie imprimée modifiable n'a pas de valeur probante : la valeur est dans la base numérotée sans trou (ADR-016).
- Écart de forme avec la story S6a-2 : « PDF » devient « document imprimable ou enregistrable en PDF par le navigateur ». À valider par le PO ; sans impact sur les données.
- Même principe prévu pour le mémoire de séances (S6b palier 1) et les impressions de S7a.

## Conséquences
- Zéro dépendance, zéro police embarquée, RTL gratuit, aucune donnée de santé supplémentaire côté serveur.
- Si le comptable ou la CNAM exige un PDF figé et signé, une génération serveur sera décidée dans une nouvelle ADR (le contenu du document est déjà défini par l'API, seule la mise en page changerait).
- Test : composant front (contenu du reçu pour un cas payé et un cas annulé, classes d'impression, pas de `left/right`) ; e2e : ouverture de la page d'impression.
