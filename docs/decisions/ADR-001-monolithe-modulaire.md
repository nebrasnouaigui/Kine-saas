# ADR-001 : Monolithe modulaire, monorepo

Statut : ACCEPTÉ. Date : 2026-11-15.

## Contexte
Petite équipe, MVP de 7 stories, un seul cabinet pilote. Besoin de simplicité d'exploitation (hébergement local, ADR-003).

## Options
1. Microservices : coût d'exploitation et de cohérence sans bénéfice à cette échelle.
2. Monolithe en couches techniques (controller/service/repository globaux) : rapide au début, couplage fort ensuite.
3. **Monolithe modulaire, packages par domaine.**

## Décision
- Un seul déploiement Spring Boot, packages par domaine (`tn.kine.<module>`), un seul schéma PostgreSQL.
- Monorepo : `backend/` (Maven), `frontend/` (Angular), `e2e/` (Maven, Selenium), `docs/`, `deploy/`.
- Chaque module a `api` (controllers, DTO), `service` (cas d'usage, interface publique du module), `domain` (entités, repositories). Un module n'accède pas aux repositories ou entités d'un autre : il passe par son `service`. Vérifié par un test ArchUnit.
- Modules : `commun`, `cabinet`, `utilisateur` (auth incluse), `audit`, `patient`, `rendezvous`, puis `priseencharge`, `seance`, `facturation`.
- Références inter-modules par identifiant (UUID), pas par association JPA, sauf à l'intérieur d'un module.

## Conséquences
- Découpage futur possible sans le faire maintenant.
- Les jointures entre modules (agenda affichant le nom du patient) passent par un service de lecture dédié (`PatientResume`), pas par une jointure JPA directe.
- Une règle ArchUnit à maintenir.
