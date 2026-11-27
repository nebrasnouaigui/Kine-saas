-- S-UI-4a : préférence d'affichage de la checklist « premiers pas » (plan S-UI section 7). La checklist elle-même n'est PAS stockée : elle est calculée à la lecture
-- par des comptages filtrés par cabinet_id. Cette table ne garde que deux instants de préférence par utilisateur : AUCUNE donnée de santé, AUCUNE donnée patient.
-- Clé primaire (cabinet_id, utilisateur_id) et clé étrangère composite vers utilisateur (id, cabinet_id) : une ligne ne peut viser qu'un utilisateur du MÊME cabinet (ADR-002).
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits explicites et limités. Contraintes NOMMÉES (leçon D-28).

CREATE TABLE onboarding_utilisateur (
    cabinet_id            UUID        NOT NULL,
    utilisateur_id        UUID        NOT NULL,
    -- instant où l'utilisateur a masqué la checklist ; NULL = non masquée
    checklist_masquee_le  TIMESTAMPTZ,
    -- instant où la visite de fin (toutes les étapes faites) a été affichée ; sert au masquage automatique côté serveur à la visite suivante
    fin_affichee_le       TIMESTAMPTZ,
    cree_le               TIMESTAMPTZ NOT NULL DEFAULT now(),
    version               BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT pk_onboarding_utilisateur PRIMARY KEY (cabinet_id, utilisateur_id),
    CONSTRAINT fk_onboarding_utilisateur_utilisateur FOREIGN KEY (utilisateur_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id)
);

-- Droits du rôle applicatif : lecture, création et modification ; jamais de suppression ni de TRUNCATE (une préférence se remet à nul, elle ne s'efface pas).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON onboarding_utilisateur TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON onboarding_utilisateur FROM ${app_role}';
    END IF;
END
$$;
