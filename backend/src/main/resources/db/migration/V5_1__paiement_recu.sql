-- S6a T4 : paiements du patient (AJOUT SEUL) et reçus numérotés (plan S6a v0.2 section 2, D8, ADR-016, ADR-025).
-- V5 est GELÉE depuis le commit du lot 1 : les tables paiement_patient et recu vivent ici. L'ordre de version est 5 < 5.1 (aucun renumérotage).
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits explicites et limités.
-- Toutes les contraintes sont NOMMÉES (leçon D-28). Montants en MILLIMES (BIGINT, ADR-009). Aucune donnée réelle.

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Paiement du patient : AJOUT SEUL comme audit_log. Une annulation est une NOUVELLE ligne de type ANNULATION (même montant et même mode, jour de saisie) qui
-- vise le paiement annulé ; jamais d'UPDATE ni de DELETE. Le solde d'une créance = reste à charge - PAIEMENT + ANNULATION.
CREATE TABLE paiement_patient (
    id                 UUID         NOT NULL,
    cabinet_id         UUID         NOT NULL,
    encaissement_id    UUID         NOT NULL,
    type               VARCHAR(10)  NOT NULL,
    montant_millimes   BIGINT       NOT NULL,
    mode               VARCHAR(10)  NOT NULL,
    date_paiement      DATE         NOT NULL,
    annule_paiement_id UUID,
    cree_par           UUID         NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_paiement_patient PRIMARY KEY (id),
    CONSTRAINT ux_paiement_id_cabinet UNIQUE (id, cabinet_id),
    -- cible de la clé composite d'une annulation : elle ne peut viser qu'un paiement de la MÊME créance
    CONSTRAINT ux_paiement_id_encaissement_cabinet UNIQUE (id, encaissement_id, cabinet_id),
    -- un paiement ne s'annule qu'une fois (arbitre de la double annulation)
    CONSTRAINT ux_paiement_annulation UNIQUE (annule_paiement_id),
    CONSTRAINT fk_paiement_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_paiement_encaissement FOREIGN KEY (encaissement_id, cabinet_id) REFERENCES encaissement (id, cabinet_id),
    CONSTRAINT fk_paiement_annule FOREIGN KEY (annule_paiement_id, encaissement_id, cabinet_id) REFERENCES paiement_patient (id, encaissement_id, cabinet_id),
    CONSTRAINT fk_paiement_cree_par FOREIGN KEY (cree_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT ck_paiement_type CHECK (type IN ('PAIEMENT', 'ANNULATION')),
    CONSTRAINT ck_paiement_mode CHECK (mode IN ('ESPECES', 'CHEQUE', 'VIREMENT')),
    CONSTRAINT ck_paiement_montant CHECK (montant_millimes > 0),
    CONSTRAINT ck_paiement_annulation CHECK ((type = 'ANNULATION') = (annule_paiement_id IS NOT NULL))
);
CREATE INDEX ix_paiement_caisse ON paiement_patient (cabinet_id, date_paiement);
CREATE INDEX ix_paiement_encaissement ON paiement_patient (encaissement_id);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Reçu : un par paiement d'un patient AVEC PEC (document non fiscal provisoire, QO-49) ; numéro « R-n°/année » alloué sans trou (suite RECU de
-- compteur_numerotation) dans la MÊME transaction que le paiement. Seul le statut change (EMIS vers ANNULE quand le paiement est annulé ; le numéro reste).
CREATE TABLE recu (
    id          UUID         NOT NULL,
    cabinet_id  UUID         NOT NULL,
    paiement_id UUID         NOT NULL,
    annee       SMALLINT     NOT NULL,
    numero      INT          NOT NULL,
    statut      VARCHAR(10)  NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_recu PRIMARY KEY (id),
    CONSTRAINT ux_recu_paiement UNIQUE (paiement_id),
    CONSTRAINT ux_recu_numero UNIQUE (cabinet_id, annee, numero),
    CONSTRAINT fk_recu_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_recu_paiement FOREIGN KEY (paiement_id, cabinet_id) REFERENCES paiement_patient (id, cabinet_id),
    CONSTRAINT ck_recu_statut CHECK (statut IN ('EMIS', 'ANNULE')),
    CONSTRAINT ck_recu_numero CHECK (numero > 0)
);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Droits du rôle applicatif, EXPLICITES : paiement_patient en SELECT et INSERT seulement (comme audit_log) ; recu : jamais de suppression, UPDATE du seul statut.
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT ON paiement_patient TO ${app_role}';
        EXECUTE 'REVOKE UPDATE, DELETE, TRUNCATE ON paiement_patient FROM ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT ON recu TO ${app_role}';
        EXECUTE 'GRANT UPDATE (statut) ON recu TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON recu FROM ${app_role}';
    END IF;
END
$$;
