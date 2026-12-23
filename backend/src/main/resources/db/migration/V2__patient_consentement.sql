-- S2 : fiche patient et consentement. Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits limités.
-- Aucune donnée réelle : tout est saisi par l'application ou chargé par le profil demo (données fictives).

-- Clés étrangères composites (patient_id, cabinet_id) : une ligne ne peut jamais viser une ressource d'un autre cabinet.
ALTER TABLE utilisateur ADD CONSTRAINT ux_utilisateur_id_cabinet UNIQUE (id, cabinet_id);

CREATE TABLE patient (
    id                          UUID         PRIMARY KEY,
    cabinet_id                  UUID         NOT NULL REFERENCES cabinet (id),
    nom                         VARCHAR(100) NOT NULL,
    prenom                      VARCHAR(100) NOT NULL,
    date_naissance              DATE,
    telephone                   VARCHAR(30)  NOT NULL,
    adresse                     VARCHAR(300),
    -- Pièce d'identité : type, numéro chiffré (AES-GCM, AAD patient.numero_piece, ADR-021) et index aveugle (HMAC par cabinet et domaine).
    type_piece                  VARCHAR(10)  CHECK (type_piece IN ('CIN', 'PASSEPORT')),
    numero_piece_chiffre        TEXT,
    piece_bidx                  CHAR(64),
    -- Assurance CNAM FACULTATIVE (un patient peut ne pas être inscrit) : valeur PAR DÉFAUT ; l'autorité est la PEC (S4, H13).
    numero_affiliation_chiffre  TEXT,
    affiliation_bidx            CHAR(64),
    type_assure                 VARCHAR(20)  CHECK (type_assure IN ('ASSURE_PRINCIPAL', 'AYANT_DROIT')),
    -- Clinique légère, en clair (protégée par le volume chiffré ; décision juridique H8 en attente).
    medecin_prescripteur        VARCHAR(200),
    pathologie                  VARCHAR(500),
    -- Colonne de recherche normalisée par le code (ADR-015) ; volontairement sans index.
    recherche                   TEXT         NOT NULL,
    archive_le                  TIMESTAMPTZ,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version                     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ux_patient_id_cabinet UNIQUE (id, cabinet_id),
    CONSTRAINT ck_patient_piece CHECK ((type_piece IS NULL) = (numero_piece_chiffre IS NULL)
                                   AND (numero_piece_chiffre IS NULL) = (piece_bidx IS NULL)),
    CONSTRAINT ck_patient_affiliation CHECK ((numero_affiliation_chiffre IS NULL) = (affiliation_bidx IS NULL))
);
COMMENT ON COLUMN patient.numero_affiliation_chiffre IS 'valeur PAR DEFAUT ; l''autorité est la PEC (S4, H13)';
COMMENT ON COLUMN patient.type_assure IS 'valeur PAR DEFAUT ; l''autorité est la PEC (S4, H13)';

-- Index non uniques : le doublon est un avertissement, pas une contrainte. Un index aveugle NULL n'est jamais comparé.
CREATE INDEX ix_patient_cabinet_nom_prenom ON patient (cabinet_id, nom, prenom);
CREATE INDEX ix_patient_cabinet_piece ON patient (cabinet_id, piece_bidx);
CREATE INDEX ix_patient_cabinet_affiliation ON patient (cabinet_id, affiliation_bidx);

CREATE TABLE consentement (
    id             UUID        PRIMARY KEY,
    cabinet_id     UUID        NOT NULL REFERENCES cabinet (id),
    patient_id     UUID        NOT NULL,
    version_texte  VARCHAR(40) NOT NULL,
    recueilli_le   TIMESTAMPTZ NOT NULL,
    recueilli_par  UUID        NOT NULL,
    retire_le      TIMESTAMPTZ,
    retire_par     UUID,
    CONSTRAINT fk_consentement_patient FOREIGN KEY (patient_id, cabinet_id) REFERENCES patient (id, cabinet_id),
    CONSTRAINT fk_consentement_recueilli_par FOREIGN KEY (recueilli_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT fk_consentement_retire_par FOREIGN KEY (retire_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT ck_consentement_retrait CHECK ((retire_le IS NULL) = (retire_par IS NULL))
);
CREATE INDEX ix_consentement_cabinet_patient ON consentement (cabinet_id, patient_id, recueilli_le DESC);
-- Un seul consentement actif (non retiré) par patient : la lecture puis l'écriture du service ne suffit pas face à deux requêtes concurrentes.
CREATE UNIQUE INDEX ux_consentement_actif ON consentement (cabinet_id, patient_id) WHERE retire_le IS NULL;

-- Droits du rôle applicatif. Pas de DELETE : l'effacement d'un patient est une story ultérieure (archive_le sert en attendant).
-- Un consentement est un historique : INSERT, SELECT, et UPDATE des seules colonnes de retrait.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON patient TO ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT ON consentement TO ${app_role}';
        EXECUTE 'GRANT UPDATE (retire_le, retire_par) ON consentement TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON patient, consentement FROM ${app_role}';
    END IF;
END
$$;
