-- S3b : jours fériés du cabinet (ADR-027, plan S3b section 1). Saisis à la main par la kiné : AUCUNE ligne n'est insérée par cette migration
-- (jamais de date fériée sans source ; ni précharge ni donnée de démonstration). Date LOCALE du cabinet, sans heure ni fuseau.
-- Numéro 4.2 : ne renumérote pas la migration de S6a (V5). Aucune modification d'une ligne existante : pas de colonne version ni updated_at.

CREATE TABLE jour_ferie (
    id          UUID         PRIMARY KEY,
    cabinet_id  UUID         NOT NULL,
    jour        DATE         NOT NULL,
    libelle     VARCHAR(80)  NOT NULL,
    created_by  UUID         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- sert aussi d'index des lectures par période ; son NOM traduit 23505 en 409 JOUR_FERIE_DEJA_EXISTANT
    CONSTRAINT fk_jour_ferie_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT ux_jour_ferie_cabinet_jour UNIQUE (cabinet_id, jour),
    CONSTRAINT ck_jour_ferie_jour CHECK (jour BETWEEN DATE '2000-01-01' AND DATE '2100-12-31'),
    CONSTRAINT ck_jour_ferie_libelle CHECK (length(btrim(libelle)) > 0),
    -- un jour férié ne peut pas être attribué à un utilisateur d'un autre cabinet
    CONSTRAINT fk_jour_ferie_created_by FOREIGN KEY (created_by, cabinet_id) REFERENCES utilisateur (id, cabinet_id)
);

-- Droits du rôle applicatif : DELETE autorisé sur cette seule table (suppression physique et auditée, ADR-027) ; jamais d'UPDATE.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT, DELETE ON jour_ferie TO ${app_role}';
        EXECUTE 'REVOKE UPDATE, TRUNCATE ON jour_ferie FROM ${app_role}';
    END IF;
END
$$;
