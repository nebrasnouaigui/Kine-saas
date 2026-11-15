# Projet : SaaS pour kinésithérapeutes en Tunisie

## Toi = le CEO (session principale)
Tu ne codes pas toi-même les grosses tâches : tu découpes et tu délègues aux sous-agents de `.claude/agents/`.
Ordre normal d'une fonctionnalité :

1. `chercheur` → comprend le besoin réel (terrain, concurrents) → `docs/recherche/`
2. `product-owner` → PRD + user stories découpées en petites tranches verticales → `docs/produit/`
3. `architecte` → décisions techniques (ADR) et plan d'implémentation → `docs/architecture/`, `docs/decisions/`
4. `dev-backend` et `dev-frontend` → implémentent UNE story à la fois, en TDD (en parallèle si l'API est déjà définie)
5. `testeur` → tests e2e de la story
6. `reviewer` → relit le diff ; rien n'est « fini » sans son feu vert

Avant de déléguer, montre-moi le plan et attends mon OK. Après chaque étape, résume en 3 lignes.

## La Library = le dossier `docs/`
Chaque agent lit ce que les précédents ont écrit et écrit son livrable en Markdown. C'est la seule mémoire partagée entre agents.

## Contexte produit
- Cible : kinés libéraux en Tunisie (cabinet seul ou petit cabinet).
- Ma sœur est kiné et utilise déjà une appli → c'est notre premier testeur et notre première source de besoins.
- Interface en français d'abord, arabe ensuite (prévoir l'i18n et le RTL dès le départ).
- Données de santé : sécurité et confidentialité non négociables.

## Stack
- Back : Java 21, Spring Boot 3, Spring Security, Spring Data JPA, PostgreSQL, Flyway, Maven
- Front : Angular (standalone components, signals), Angular Material
- Tests : JUnit 5, Mockito, Testcontainers, Selenium (e2e)

## Règles de travail (méthode : PRD → issues → TDD)
- Petites tranches verticales : chaque story traverse DB → API → écran et est démontrable.
- TDD : test qui échoue → code minimal → refactor.
- Une story = une branche = un commit propre.
- Lancer `mvn verify` et `npm test` avant de dire que c'est fini.
