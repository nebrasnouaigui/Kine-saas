# ADR-014 : Stratégie de tests

Statut : ACCEPTÉ. Date : 2026-11-15.

## Décision
- TDD : test rouge, code minimal, refactor. Un commit par story (CLAUDE.md), mais l'historique de la branche montre l'ordre test puis code si possible.
- Back :
  - Unitaires (JUnit 5 + Mockito, AssertJ) pour la logique de domaine : génération de série, verrouillage, matrice de permissions, normalisation de recherche, chiffrement.
  - Intégration avec **Testcontainers PostgreSQL** (même version que la prod, jamais H2) : migrations Flyway réelles, repositories, contraintes (exclusion), `@WebMvcTest`/`@SpringBootTest` + MockMvc pour contrôleurs et sécurité.
  - Base `AbstractIntegrationTest` : conteneur partagé, deux cabinets A et B, utilisateurs KINE/SECRETAIRE de chacun, helpers de connexion. Tests d'isolation tenant obligatoires pour chaque ressource.
  - ArchUnit : dépendances entre modules (ADR-001), pas de `@Entity` dans les DTO.
  - Contrat : test springdoc contre `openapi.yaml` (ADR-008).
  - Horloge fixée (`Clock.fixed`).
- Front : tests de composants et de services (runner par défaut du CLI à la date d'initialisation, lancés par `npm test`), `HttpTestingController`, tests de guards, test de parité des clés i18n FR/AR.
- E2E : module `e2e/` (Selenium, JUnit 5, Page Objects), contre une pile complète (Compose) avec profil `demo`. Un scénario par démo de story. Propriété du testeur.
- Définition de fini d'une story : `mvn verify` et `npm test` verts, tests e2e de la story verts, revue du reviewer.
- Données de test : fictives, générées dans le code (builders), jamais de capture de données réelles.

## Conséquences
- CI avec Docker disponible (Testcontainers). Les builds sont plus lents qu'avec H2, acceptable.
