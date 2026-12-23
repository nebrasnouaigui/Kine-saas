# ADR-023 : Documents imprimables rendus par le navigateur (pas de PDF serveur au MVP)

Statut : PROPOSÉ (valable pour le reçu de S6a et la facture hors CNAM ; à revoir si le comptable exige un document figé). Date : 2026-11-15. **Amendement v0.2 : 2026-11-21.** Stories : S6a (critère 2), S6b, S7a (impressions secondaires).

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

## Amendement v0.2 (2026-11-21, plan S6a v0.2, ADR-028) : la facture et l'avoir
- Le principe vaut aussi pour la FACTURE et l'AVOIR : `GET /factures/{id}` (audité `READ_FACTURE`) renvoie les données ; composant front `facture-imprimable` (route `/factures/:id`), mêmes règles d'impression et de RTL. Filigranes : « ESSAI, sans valeur » quand `essai = true` (ADR-028), « ANNULÉE » quand la facture est annulée par un avoir ; un avoir est titré « Avoir ». Le numéro s'affiche en `<bdi dir="ltr">`, les montants en chiffres latins.
- Pourquoi la réimpression est fiable sans PDF serveur : la facture COPIE à l'émission le taux de TVA, les montants, le nom du patient et l'identification de l'émetteur ; la page rendue ne dépend d'aucune donnée modifiable ensuite (fiche patient, adresse du cabinet). La valeur probante reste la base numérotée (ADR-016, ADR-028).
- Les mentions légales (QO-42) sont regroupées dans UN fichier front (`facture-mentions.ts`) et des clés `facture.mentions.*`, PROVISOIRES ; tests nommés `..._a_confirmer`. Question à poser au comptable : un document HTML imprimé ou enregistré en PDF par le navigateur suffit-il, ou faut-il un PDF figé ? Réponse « figé » = nouvelle ADR de génération serveur, le contenu étant déjà défini par l'API.
- Le reçu (patients avec PEC seulement, QO-49 provisoire) reste inchangé : `GET /recus/{id}`, mention « Reçu de paiement, ne tient pas lieu de facture » en clé `recu.mention`, sans TVA.

## Amendement v0.3 (2026-11-22, plan S6b v0.1, ADR-029 point 10) : mémoire de séances
Le mémoire de séances d'une PEC est un document imprimé par le navigateur comme les autres (HTML, `dir` hérité de la langue, aucun PDF serveur ; le critère S6b-6 « PDF » devient « HTML imprimé »). Il n'est NI numéroté NI persisté : il est recalculé à chaque ouverture (`GET /pec/{id}/memoire-seances`, lecture auditée) et n'a pas de valeur probante, il accompagne un dépôt. La facture CNAM copie tout ce qui s'affiche (réimpression identique) ; le mémoire ne copie rien.
