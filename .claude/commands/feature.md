---
description: Livrer une story ou une tranche de bout en bout, avec points de contrôle humains
argument-hint: <identifiant de la story, ex. S-UI-1b>
---
Story ou tranche à livrer : $ARGUMENTS

Tu es le CEO décrit dans CLAUDE.md. Tu ne codes pas les grosses tâches : tu délègues aux agents de `.claude/agents/`. Suis ces étapes dans l'ordre, sans en sauter.

## 0. Cadrage
- Lis la story dans `docs/produit/stories.md`, son plan dans `docs/architecture/`, les ADR liés, `docs/produit/dette-technique.md` et `docs/produit/questions-ouvertes.md`.
- Vérifie la branche (`story/<id>`, créée depuis la ligne de travail courante) et que l'arbre de travail est propre.
- Montre-moi le plan (tranches, fichiers, risques, questions bloquantes) et ATTENDS MON OK avant toute délégation.

## 1. Développement (TDD)
- Délègue à dev-backend et/ou dev-frontend, UNE story à la fois.
- Exige : tests écrits d'abord, ROUGE DÉMONTRÉ (sortie à l'appui) avant le code, puis code minimal, puis refactor.
- Exige un test d'amorçage réel de l'application (providers réels, sans les court-circuiter) pour tout changement de configuration, de routage, d'injection ou d'intercepteur. Un test unitaire vert ne prouve pas que l'application démarre.
- Exige aussi une vérification dans un vrai navigateur (Chrome headless) que l'écran touché s'affiche, console sans erreur.
- Le dev ne commite pas. Il écrit un compte rendu honnête (ce qui n'est PAS fait, écarts, dette).

## 2. Tests e2e
- Avant de lancer : vérifie que le serveur de dev sert bien le dernier build (le journal ne doit contenir aucune compilation en échec après la dernière modification).
- Délègue au testeur sur une PILE NEUVE (base vierge) : verts, rouges, ignorés, heure de début de chaque run. Jamais de « tout vert » obtenu en fusionnant des rejeux partiels.
- Un rouge n'est adapté que s'il vient d'un texte ou sélecteur changé sans changement de sens ; sinon, c'est une régression à corriger côté code.
- Arrête le stack e2e après les tests (il verrouille le jar), sauf si je l'ai demandé pour tester sur téléphone.

## 3. Revue
- Délègue au reviewer : relance des tests, mutations sur COPIES, sécurité et isolation des cabinets, honnêteté du rapport du dev.
- Chaque correction après revue repasse par une revue du delta. Pas de feu vert implicite.

## 4. Clôture
- Mets à jour `dette-technique.md` (nouvelles lignes numérotées à la suite), la recette, les docs touchés.
- Lance `mvn verify` (si back touché) et `npm test` : donne les comptes exacts.
- UNE story = UNE branche = UN commit propre, avec les trailers d'attribution du projet. Commit local uniquement.
- Ne fusionne dans `main`, ne pousse et ne publie JAMAIS sans mon accord explicite et nominatif.

## Règles permanentes
- Données de santé : aucune donnée réelle, noms inventés, adresses en `@example.test`, rien copié depuis des captures ou fichiers réels.
- Ne pas affaiblir le cookie de session `Secure` (ADR-004). Ne pas toucher à mes conteneurs Docker personnels (n8n, job-ops).
- Après chaque étape, résume en 3 lignes. Signale franchement ce qui échoue ou n'est pas vérifié.
