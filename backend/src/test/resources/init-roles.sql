-- Rôles de test : propriétaire du schéma (Flyway) distinct du rôle applicatif (ADR-006).
CREATE ROLE kine_owner LOGIN PASSWORD 'owner-test';
CREATE ROLE kine_app LOGIN PASSWORD 'app-test';
GRANT ALL ON DATABASE kine_test TO kine_owner;
GRANT CONNECT ON DATABASE kine_test TO kine_app;
ALTER SCHEMA public OWNER TO kine_owner;
GRANT USAGE ON SCHEMA public TO kine_app;
