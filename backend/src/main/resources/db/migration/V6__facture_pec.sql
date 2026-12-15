-- S6b : facture CNAM d'une PEC (plan S6b v0.1 section 2.2, ADR-029 points 5 et 9, ADR-016, ADR-028). Migration ADDITIVE : V5 et V5_1 sont FIGÉES et ne sont pas touchées.
-- La table facture porte aussi la facture adressée à la CNAM pour une PEC (et son avoir) : colonnes AJOUTÉES (toutes NULL pour une facture de séance),
-- encaissement_id et date_prestation deviennent NULLABLES, une contrainte impose EXACTEMENT UNE cible (séance ou PEC). facture_seance lie une facture CNAM aux
-- séances qu'elle couvre : une séance n'est jamais sur deux factures actives ; l'avoir d'une facture libère ses séances (seul UPDATE permis : liberee).
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits explicites et limités. Contraintes NOMMÉES (leçon D-28).
-- Montants en MILLIMES (BIGINT, ADR-009). Aucune donnée réelle.

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- facture : cible séance (V5, inchangée) OU cible PEC.
ALTER TABLE facture ALTER COLUMN encaissement_id DROP NOT NULL;
ALTER TABLE facture ALTER COLUMN date_prestation DROP NOT NULL;
ALTER TABLE facture ADD COLUMN pec_id               UUID;
ALTER TABLE facture ADD COLUMN praticien_id         UUID;
ALTER TABLE facture ADD COLUMN praticien_nom        VARCHAR(160);
ALTER TABLE facture ADD COLUMN pec_code             VARCHAR(40);
ALTER TABLE facture ADD COLUMN base                 VARCHAR(12);
ALTER TABLE facture ADD COLUMN nb_seances           SMALLINT;
ALTER TABLE facture ADD COLUMN date_premiere_seance DATE;
ALTER TABLE facture ADD COLUMN date_derniere_seance DATE;

ALTER TABLE facture ADD CONSTRAINT ck_facture_base CHECK (base IS NULL OR base IN ('PART_CNAM', 'TOTAL'));
-- Exactement une cible. Séance : encaissement et date de prestation, aucun champ PEC. PEC : pec, praticien, code, base, nombre et dates, ni encaissement ni
-- date de prestation. Valable pour une FACTURE ET pour son AVOIR (l'avoir copie le bloc PEC de l'origine).
ALTER TABLE facture ADD CONSTRAINT ck_facture_cible CHECK (
    (encaissement_id IS NOT NULL AND date_prestation IS NOT NULL
        AND pec_id IS NULL AND praticien_id IS NULL AND praticien_nom IS NULL AND pec_code IS NULL AND base IS NULL
        AND nb_seances IS NULL AND date_premiere_seance IS NULL AND date_derniere_seance IS NULL)
    OR
    (encaissement_id IS NULL AND date_prestation IS NULL
        AND pec_id IS NOT NULL AND praticien_id IS NOT NULL AND praticien_nom IS NOT NULL AND pec_code IS NOT NULL AND base IS NOT NULL
        AND nb_seances IS NOT NULL AND nb_seances BETWEEN 1 AND 200 AND date_premiere_seance IS NOT NULL AND date_derniere_seance IS NOT NULL
        AND date_premiere_seance <= date_derniere_seance));
-- Une facture ne vise qu'une PEC du MÊME patient et du MÊME cabinet (cible : ux_pec_id_patient_cabinet, V4) ; le praticien est du même cabinet.
-- MATCH SIMPLE : les clés sont ignorées pour une facture de séance (colonnes nulles).
ALTER TABLE facture ADD CONSTRAINT fk_facture_pec FOREIGN KEY (pec_id, patient_id, cabinet_id) REFERENCES prise_en_charge (id, patient_id, cabinet_id);
ALTER TABLE facture ADD CONSTRAINT fk_facture_praticien FOREIGN KEY (praticien_id, cabinet_id) REFERENCES utilisateur (id, cabinet_id);
-- cible de la clé composite d'une ligne : une ligne ne peut viser que le patient de sa facture
ALTER TABLE facture ADD CONSTRAINT ux_facture_id_patient_cabinet UNIQUE (id, patient_id, cabinet_id);

-- une seule facture CNAM ACTIVE par PEC (une nouvelle n'est possible qu'après l'avoir de la précédente) ; l'index ux_facture_active (par encaissement) ignore les lignes
-- à encaissement_id NULL
CREATE UNIQUE INDEX ux_facture_pec_active ON facture (pec_id) WHERE type = 'FACTURE' AND statut = 'EMISE';
CREATE INDEX ix_facture_pec ON facture (cabinet_id, pec_id);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- facture_seance : les lignes d'une facture CNAM (AJOUT SEUL sauf liberee). Le montant est la ligne de la base (tarif CNAM de la PEC pour PART_CNAM), la date est
-- le jour local du cabinet, le rang fixe l'ordre d'impression. Pas de contrainte « somme des lignes = total » (inter-lignes) : requête de CONTRÔLE au runbook.
CREATE TABLE facture_seance (
    id                   UUID        NOT NULL,
    cabinet_id           UUID        NOT NULL,
    facture_id           UUID        NOT NULL,
    rendez_vous_id       UUID        NOT NULL,
    patient_id           UUID        NOT NULL,
    rang                 SMALLINT    NOT NULL,
    date_seance          DATE        NOT NULL,
    montant_ttc_millimes BIGINT      NOT NULL,
    liberee              BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_facture_seance PRIMARY KEY (id),
    CONSTRAINT ux_facture_seance_facture_rdv UNIQUE (facture_id, rendez_vous_id),
    CONSTRAINT ux_facture_seance_facture_rang UNIQUE (facture_id, rang),
    CONSTRAINT fk_facture_seance_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_facture_seance_facture FOREIGN KEY (facture_id, patient_id, cabinet_id) REFERENCES facture (id, patient_id, cabinet_id),
    CONSTRAINT fk_facture_seance_rdv FOREIGN KEY (rendez_vous_id, patient_id, cabinet_id) REFERENCES rendez_vous (id, patient_id, cabinet_id),
    CONSTRAINT ck_facture_seance_montant CHECK (montant_ttc_millimes BETWEEN 1 AND 100000000),
    CONSTRAINT ck_facture_seance_rang CHECK (rang BETWEEN 1 AND 200)
);
-- une séance n'est JAMAIS sur deux factures actives : seule une ligne libérée (par l'avoir) la rend de nouveau disponible
CREATE UNIQUE INDEX ux_facture_seance_active ON facture_seance (rendez_vous_id) WHERE NOT liberee;
CREATE INDEX ix_facture_seance_facture ON facture_seance (cabinet_id, facture_id);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Droits du rôle applicatif, EXPLICITES : jamais de suppression ; facture n'accepte toujours que UPDATE (statut) (V5, les nouvelles colonnes sont en lecture et
-- insertion seules) ; facture_seance n'accepte que UPDATE (liberee).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT ON facture_seance TO ${app_role}';
        EXECUTE 'GRANT UPDATE (liberee) ON facture_seance TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON facture_seance FROM ${app_role}';
    END IF;
END
$$;
