-- Table de test uniquement : sert à prouver le comportement de @TenantId (ADR-002). Jamais déployée.
CREATE TABLE tenant_probe (
    id         UUID PRIMARY KEY,
    cabinet_id UUID NOT NULL,
    valeur     VARCHAR(50) NOT NULL
);
GRANT SELECT, INSERT, UPDATE, DELETE ON tenant_probe TO kine_app;
