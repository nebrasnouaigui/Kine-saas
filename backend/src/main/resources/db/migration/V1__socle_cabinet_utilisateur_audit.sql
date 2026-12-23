-- S1 : cabinet, utilisateur, journal d'audit, sessions Spring Session JDBC.
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits limités.

CREATE TABLE cabinet (
    id          UUID         PRIMARY KEY,
    nom         VARCHAR(200) NOT NULL,
    fuseau      VARCHAR(64)  NOT NULL DEFAULT 'Africa/Tunis',
    actif       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE utilisateur (
    id                 UUID         PRIMARY KEY,
    cabinet_id         UUID         NOT NULL REFERENCES cabinet (id),
    email              VARCHAR(254) NOT NULL,
    nom                VARCHAR(100) NOT NULL,
    prenom             VARCHAR(100),
    mot_de_passe_hash  VARCHAR(100) NOT NULL,
    role               VARCHAR(20)  NOT NULL CHECK (role IN ('KINE', 'SECRETAIRE')),
    actif              BOOLEAN      NOT NULL DEFAULT TRUE,
    doit_changer_mdp   BOOLEAN      NOT NULL DEFAULT FALSE,
    tentatives_echec   INTEGER      NOT NULL DEFAULT 0,
    verrouille_jusqu_a TIMESTAMPTZ,
    mfa_actif          BOOLEAN      NOT NULL DEFAULT FALSE,
    mfa_secret_chiffre TEXT,
    derniere_connexion TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version            BIGINT       NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX ux_utilisateur_email ON utilisateur (lower(email));
CREATE INDEX ix_utilisateur_cabinet ON utilisateur (cabinet_id);

-- Pas de clé étrangère sur utilisateur_id : on conserve l'historique (ADR-006).
CREATE TABLE audit_log (
    id             UUID         PRIMARY KEY,
    cabinet_id     UUID         NOT NULL,
    utilisateur_id UUID,
    action         VARCHAR(40)  NOT NULL,
    ressource_type VARCHAR(40),
    ressource_id   UUID,
    patient_id     UUID,
    occurred_at    TIMESTAMPTZ  NOT NULL,
    ip             VARCHAR(64),
    request_id     VARCHAR(64),
    details        JSONB
);
CREATE INDEX ix_audit_cabinet_date ON audit_log (cabinet_id, occurred_at);
CREATE INDEX ix_audit_cabinet_patient ON audit_log (cabinet_id, patient_id);

-- Schéma officiel Spring Session JDBC (PostgreSQL).
CREATE TABLE spring_session (
    primary_id            CHAR(36) NOT NULL,
    session_id            CHAR(36) NOT NULL,
    creation_time         BIGINT   NOT NULL,
    last_access_time      BIGINT   NOT NULL,
    max_inactive_interval INT      NOT NULL,
    expiry_time           BIGINT   NOT NULL,
    principal_name        VARCHAR(100),
    CONSTRAINT spring_session_pk PRIMARY KEY (primary_id)
);
CREATE UNIQUE INDEX spring_session_ix1 ON spring_session (session_id);
CREATE INDEX spring_session_ix2 ON spring_session (expiry_time);
CREATE INDEX spring_session_ix3 ON spring_session (principal_name);

CREATE TABLE spring_session_attributes (
    session_primary_id CHAR(36)     NOT NULL,
    attribute_name     VARCHAR(200) NOT NULL,
    attribute_bytes    BYTEA        NOT NULL,
    CONSTRAINT spring_session_attributes_pk PRIMARY KEY (session_primary_id, attribute_name),
    CONSTRAINT spring_session_attributes_fk FOREIGN KEY (session_primary_id)
        REFERENCES spring_session (primary_id) ON DELETE CASCADE
);

-- Droits du rôle applicatif. Le journal d'audit est en ajout seul : INSERT et SELECT uniquement (ADR-006).
-- Le bloc est ignoré si le rôle n'existe pas (poste de développement mono-utilisateur).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT, UPDATE, DELETE ON cabinet, utilisateur, spring_session, spring_session_attributes TO ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT ON audit_log TO ${app_role}';
        EXECUTE 'REVOKE UPDATE, DELETE, TRUNCATE ON audit_log FROM ${app_role}';
    END IF;
END
$$;
