# Ma méthode de travail avec l'IA

*Fiche d'une page, tirée de ce projet (SaaS pour kinés).*

## Principe

Je décide, l'IA exécute, un agent indépendant vérifie. Je garde la responsabilité des choix. Je lui demande de la vitesse, pas du jugement.

## Le cycle

1. **Cadrer** : l'IA lit la story, les décisions passées et la dette, puis me montre le plan : tranches, risques, questions bloquantes. **Je dis OK avant toute délégation.**
2. **Découper petit** : une tranche verticale à la fois (base, API, écran), démontrable de bout en bout.
3. **Développer en TDD** : le test d'abord, **le rouge démontré** avec sa sortie, puis le code minimal, puis le refactor.
4. **Vérifier dans le réel** : un test d'amorçage avec les vrais fournisseurs, puis un vrai navigateur. Des tests unitaires verts ne prouvent pas que l'application démarre.
5. **Tester de bout en bout** : les e2e rejoués d'un trait sur une pile neuve. Jamais de « tout vert » obtenu en fusionnant des rejeux partiels.
6. **Faire relire par un agent indépendant** : il relance les tests, fait des mutations sur des copies et contrôle la sécurité et l'honnêteté du compte rendu. Chaque correction repasse par une revue du delta.
7. **Clore** : dette mise à jour, comptes exacts, un seul commit local propre. **Jamais de push ni de fusion sans mon accord explicite.**

## Les rôles

Chercheur, product owner, architecte, développeur back, développeur front, testeur, reviewer. Chacun lit le dossier `docs/` et y écrit son livrable : c'est la seule mémoire partagée.

## Ce que j'exige à chaque étape

- Un résumé en 3 lignes.
- Ce qui n'est **pas** fait, les écarts et les limites, dits franchement.
- Des preuves plutôt que des affirmations : sorties de tests, mesures, chiffres exacts.
- Pour un test adapté après un changement de texte : l'ancienne et la nouvelle assertion, avec la même intention.

## Mes règles permanentes (dans `CLAUDE.md`)

- Données de santé : aucune donnée réelle, noms inventés, rien copié depuis des captures.
- Pas d'affaiblissement de la sécurité (cookie `Secure`, isolation par cabinet).
- Confirmation avant toute action irréversible ou publique.
- Je ne touche pas à mes conteneurs personnels.

## Les garde-fous automatiques

Tests d'architecture, budget de taille du bundle, interdiction de couleurs en dur hors du fichier de jetons, instantané des textes légaux, test de source unique des statuts.

## Mes pièges connus

- L'IA affirme sans avoir vérifié : je demande la preuve.
- Elle adapte un test pour le faire passer au lieu de corriger le code : je compare avant et après.
- Un test dont la mutation ne casse rien est un test creux : j'exige le mutant tué.
- Elle élargit le périmètre : je cadre avant, et je n'accepte pas de chantier annexe non demandé (leçon du tableau de bord).
- Une pile de test qui verrouille un fichier ou une base non fraîche donne de faux rouges : toujours repartir d'une base neuve.

## Ce qui reste humain

- Choisir quoi construire et pourquoi.
- Trancher les compromis : vocabulaire, sécurité, délai.
- Tester avec les vrais utilisateurs, ici ma sœur sur un vrai téléphone.
