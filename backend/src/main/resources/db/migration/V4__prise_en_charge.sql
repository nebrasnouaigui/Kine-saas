-- S4 : prise en charge CNAM (PEC), compteurs, séances hors accord, rattachement des séries et rendez-vous (ADR-018, ADR-024).
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits limités.
-- Toutes les contraintes sont NOMMÉES (leçon D-28) : ux_pec_code sert à traduire 23505 en 409 CODE_PEC_DEJA_UTILISE.
-- Aucune donnée réelle : tout est saisi par l'application ou chargé par le profil demo (données fictives).

CREATE TABLE prise_en_charge (
    id                          UUID         PRIMARY KEY,
    cabinet_id                  UUID         NOT NULL REFERENCES cabinet (id),
    patient_id                  UUID         NOT NULL,
    responsable_id              UUID         NOT NULL,
    -- Code de la PEC. SANS clé étrangère vers centre_cnam (ADR-026) : un code inconnu avertit, il ne bloque pas.
    bureau_cnam                 VARCHAR(10)  NOT NULL CONSTRAINT ck_pec_bureau CHECK (btrim(bureau_cnam) <> ''),
    annee                       SMALLINT     NOT NULL CONSTRAINT ck_pec_annee CHECK (annee BETWEEN 2000 AND 2100),
    numero_ordre                INT          NOT NULL CONSTRAINT ck_pec_numero CHECK (numero_ordre > 0),
    -- Assuré (S4-20 : liste à confirmer, QO-33 ; une valeur de plus = migration additive de ck_pec_qualite). Données chiffrées (ADR-021).
    qualite                     VARCHAR(10)  CONSTRAINT ck_pec_qualite CHECK (qualite IN ('ASSURE', 'CONJOINT', 'AUTRE')),
    affiliation_racine_chiffree TEXT,
    affiliation_cle_chiffree    TEXT,
    affiliation_bidx            CHAR(64),
    nom_assure_chiffre          TEXT,
    nb_prescrites               INT          NOT NULL CONSTRAINT ck_pec_prescrites CHECK (nb_prescrites BETWEEN 0 AND 200),
    nb_autorisees               INT          NOT NULL DEFAULT 0 CONSTRAINT ck_pec_autorisees CHECK (nb_autorisees BETWEEN 0 AND 200),
    -- Deux axes (ADR-018 amendé) : l'accord de la CNAM et le cycle interne. DEPOSEE et REMBOURSEE ne sont jamais posés par S4.
    statut_accord               VARCHAR(10)  NOT NULL DEFAULT 'EN_ATTENTE'
                                CONSTRAINT ck_pec_accord CHECK (statut_accord IN ('EN_ATTENTE', 'ACCORDEE', 'REDUITE', 'REFUSEE')),
    statut_cycle                VARCHAR(10)  NOT NULL DEFAULT 'BROUILLON'
                                CONSTRAINT ck_pec_cycle CHECK (statut_cycle IN ('BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'REMBOURSEE')),
    tarif_cnam_millimes         BIGINT       CONSTRAINT ck_pec_tarif CHECK (tarif_cnam_millimes > 0),
    frequence_par_semaine       SMALLINT     CONSTRAINT ck_pec_frequence CHECK (frequence_par_semaine BETWEEN 1 AND 7),
    reference_ordonnance        VARCHAR(60),
    confirmee_le                TIMESTAMPTZ,
    confirmee_par               UUID,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version                     BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ux_pec_code UNIQUE (cabinet_id, bureau_cnam, annee, numero_ordre),
    CONSTRAINT ck_pec_bidx CHECK (affiliation_bidx IS NULL OR (affiliation_racine_chiffree IS NOT NULL AND affiliation_cle_chiffree IS NOT NULL)),
    CONSTRAINT ux_pec_id_cabinet UNIQUE (id, cabinet_id),
    CONSTRAINT ux_pec_id_patient_cabinet UNIQUE (id, patient_id, cabinet_id),
    CONSTRAINT fk_pec_patient FOREIGN KEY (patient_id, cabinet_id) REFERENCES patient (id, cabinet_id),
    CONSTRAINT fk_pec_responsable FOREIGN KEY (responsable_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT fk_pec_confirmee_par FOREIGN KEY (confirmee_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id)
);
CREATE INDEX ix_pec_patient ON prise_en_charge (cabinet_id, patient_id);
CREATE INDEX ix_pec_affiliation_bidx ON prise_en_charge (cabinet_id, affiliation_bidx);

-- Rattachement des séances : une PEC ne reçoit que des rendez-vous et des séries du MÊME patient et du MÊME cabinet (MATCH SIMPLE : la clé
-- est ignorée quand pec_id est NULL, ce qui laisse intactes les lignes de S3).
ALTER TABLE serie_seances ADD COLUMN pec_id UUID;
ALTER TABLE serie_seances ADD CONSTRAINT fk_serie_pec FOREIGN KEY (pec_id, patient_id, cabinet_id)
    REFERENCES prise_en_charge (id, patient_id, cabinet_id);

ALTER TABLE rendez_vous ADD COLUMN pec_id UUID;
ALTER TABLE rendez_vous ADD COLUMN hors_accord BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE rendez_vous ADD CONSTRAINT fk_rdv_pec FOREIGN KEY (pec_id, patient_id, cabinet_id)
    REFERENCES prise_en_charge (id, patient_id, cabinet_id);
ALTER TABLE rendez_vous ADD CONSTRAINT ck_rdv_hors_accord CHECK (NOT hors_accord OR (statut = 'EFFECTUE' AND pec_id IS NOT NULL));
CREATE INDEX ix_rdv_pec ON rendez_vous (pec_id, statut);

-- Droits du rôle applicatif : jamais de DELETE sur la PEC (une PEC saisie par erreur reste BROUILLON). Rattacher une SÉRIE après coup
-- (S4-19) écrit serie_seances.pec_id : droit par COLONNE, aucune autre colonne de la série ne devient modifiable.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON prise_en_charge TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON prise_en_charge FROM ${app_role}';
        EXECUTE 'GRANT UPDATE (pec_id) ON serie_seances TO ${app_role}';
    END IF;
END
$$;
