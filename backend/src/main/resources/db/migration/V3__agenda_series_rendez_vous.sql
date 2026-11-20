-- S3 : agenda, séries de séances, rendez-vous de durée variable (ADR-012, ADR-020, ADR-022).
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits limités.
-- Aucune donnée réelle : tout est saisi par l'application ou chargé par le profil demo (données fictives).

-- Opérateur d'égalité sur uuid dans un index GiST (contrainte d'exclusion). Extension « de confiance » depuis PostgreSQL 13.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Durée par défaut d'une nouvelle série (S3-11) : sans effet rétroactif, la durée résolue est stockée sur la série et dans `fin`.
ALTER TABLE cabinet ADD COLUMN duree_seance_defaut_minutes INT NOT NULL DEFAULT 30
    CONSTRAINT ck_cabinet_duree_defaut CHECK (duree_seance_defaut_minutes BETWEEN 5 AND 480);

CREATE TABLE serie_seances (
    id             UUID         PRIMARY KEY,
    cabinet_id     UUID         NOT NULL REFERENCES cabinet (id),
    patient_id     UUID         NOT NULL,
    praticien_id   UUID         NOT NULL,
    nombre         SMALLINT     NOT NULL CONSTRAINT ck_serie_nombre CHECK (nombre BETWEEN 1 AND 30),
    -- Valeurs de java.time.DayOfWeek séparées par des virgules (sept jours en toutes lettres : 56 caractères).
    jours_semaine  VARCHAR(80)  NOT NULL,
    heure_debut    TIME         NOT NULL,
    duree_minutes  INT          NOT NULL CONSTRAINT ck_serie_duree CHECK (duree_minutes BETWEEN 5 AND 480),
    date_debut     DATE         NOT NULL,
    created_by     UUID         NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_serie_id_cabinet UNIQUE (id, cabinet_id),
    CONSTRAINT fk_serie_patient FOREIGN KEY (patient_id, cabinet_id) REFERENCES patient (id, cabinet_id),
    CONSTRAINT fk_serie_praticien FOREIGN KEY (praticien_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT fk_serie_created_by FOREIGN KEY (created_by, cabinet_id) REFERENCES utilisateur (id, cabinet_id)
);
CREATE INDEX ix_serie_patient ON serie_seances (cabinet_id, patient_id);

-- debut et fin (instants) sont la seule vérité de la durée ; la durée en minutes est dérivée, jamais stockée (ADR-022).
CREATE TABLE rendez_vous (
    id            UUID         PRIMARY KEY,
    cabinet_id    UUID         NOT NULL REFERENCES cabinet (id),
    patient_id    UUID         NOT NULL,
    praticien_id  UUID         NOT NULL,
    serie_id      UUID,
    debut         TIMESTAMPTZ  NOT NULL,
    fin           TIMESTAMPTZ  NOT NULL,
    statut        VARCHAR(10)  NOT NULL CONSTRAINT ck_rdv_statut CHECK (statut IN ('PLANIFIE', 'EFFECTUE', 'ABSENT', 'ANNULE')),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version       BIGINT       NOT NULL DEFAULT 0,
    -- Indispensable : tstzrange(x, x) est VIDE et ne chevauche rien, une durée nulle contournerait l'exclusion.
    CONSTRAINT ck_rdv_fin_apres_debut CHECK (fin > debut),
    -- Intervalle semi-ouvert [debut, fin) : deux rendez-vous adjacents ne se chevauchent pas. ABSENT et ANNULE libèrent le créneau.
    CONSTRAINT ex_rendez_vous_creneau EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&)
        WHERE (statut IN ('PLANIFIE', 'EFFECTUE')),
    CONSTRAINT ux_rdv_id_cabinet UNIQUE (id, cabinet_id),
    -- Clés étrangères composites de S4 (PEC) et S6a (séance).
    CONSTRAINT ux_rdv_id_patient_cabinet UNIQUE (id, patient_id, cabinet_id),
    CONSTRAINT fk_rdv_patient FOREIGN KEY (patient_id, cabinet_id) REFERENCES patient (id, cabinet_id),
    CONSTRAINT fk_rdv_praticien FOREIGN KEY (praticien_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT fk_rdv_serie FOREIGN KEY (serie_id, cabinet_id) REFERENCES serie_seances (id, cabinet_id)
);
CREATE INDEX ix_rdv_cabinet_debut ON rendez_vous (cabinet_id, debut);
CREATE INDEX ix_rdv_cabinet_praticien_debut ON rendez_vous (cabinet_id, praticien_id, debut);
CREATE INDEX ix_rdv_patient ON rendez_vous (patient_id);
CREATE INDEX ix_rdv_serie ON rendez_vous (serie_id);

-- Droits du rôle applicatif : jamais de DELETE (annuler = changer le statut, l'historique reste).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT ON serie_seances TO ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON rendez_vous TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON serie_seances, rendez_vous FROM ${app_role}';
    END IF;
END
$$;
