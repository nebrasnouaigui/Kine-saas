-- S6a : encaissement, facture numérotée, mode essai (plan S6a v0.2 section 2.2, ADR-016, ADR-017, ADR-025, ADR-028).
-- Tranches T1 à T3 : paramètres de facturation, validation_facturation, compteur_numerotation, encaissement, facture (et avoir). Ce fichier est FIGÉ à la
-- fin du lot 1 (D8) : après son commit il ne se modifie plus ; la tranche T4 créera V5_1 (tables paiement_patient et recu, droits). Tant que le lot 1 n'est
-- pas commité, il se corrige sur place.
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits explicites et limités (ajout seul là où c'est écrit).
-- Toutes les contraintes sont NOMMÉES (leçon D-28). Montants en MILLIMES (BIGINT, ADR-009), taux de TVA en points de base. Aucune donnée réelle.

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Plafond d'un tarif : 100 000 000 millimes (100 000 DT) = constante Millimes.MAX_TARIF du code ; un test compare les deux.
-- Paramètres de facturation du cabinet (T1). NULL = non renseigné. Le défaut du taux (700 = 7 %) est la constante Cabinet.TVA_DEFAUT_BP du code ;
-- un test compare les deux. UPDATE sur cabinet est déjà accordé (V1) : pas de changement de droits.
ALTER TABLE cabinet ADD COLUMN taux_tva_bp INT NOT NULL DEFAULT 700
    CONSTRAINT ck_cabinet_tva CHECK (taux_tva_bp BETWEEN 0 AND 10000);
ALTER TABLE cabinet ADD COLUMN tarif_seance_defaut_millimes BIGINT
    CONSTRAINT ck_cabinet_tarif CHECK (tarif_seance_defaut_millimes BETWEEN 1 AND 100000000);
ALTER TABLE cabinet ADD COLUMN identifiant_fiscal VARCHAR(40);
ALTER TABLE cabinet ADD COLUMN adresse VARCHAR(200);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Mode essai (ADR-028) : une ligne = la confirmation écrite du comptable pour CE cabinet ; absente = MODE ESSAI (défaut de tous les cabinets).
-- Le rôle applicatif ne peut que LIRE : la ligne est insérée par l'exploitant avec le rôle propriétaire (runbook). La référence décrit la nature de la
-- confirmation (sans identité).
CREATE TABLE validation_facturation (
    cabinet_id    UUID         NOT NULL,
    confirmee_le  DATE         NOT NULL,
    reference     VARCHAR(80)  NOT NULL,
    CONSTRAINT pk_validation_facturation PRIMARY KEY (cabinet_id),
    CONSTRAINT fk_validation_facturation_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT ck_validation_reference CHECK (length(btrim(reference)) > 0)
);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Compteurs de numérotation sans trou (ADR-016) : une ligne par (cabinet, suite, clé = année du fuseau du cabinet). Incrémentée dans la MÊME
-- transaction que le document. L'avoir n'a pas de suite propre : il partage celle de sa facture (ADR-028). FACTURE_ESSAI : suite du mode essai.
CREATE TABLE compteur_numerotation (
    cabinet_id     UUID         NOT NULL,
    type           VARCHAR(20)  NOT NULL,
    cle            VARCHAR(40)  NOT NULL,
    dernier_numero INT          NOT NULL,
    CONSTRAINT pk_compteur_numerotation PRIMARY KEY (cabinet_id, type, cle),
    CONSTRAINT fk_compteur_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT ck_compteur_type CHECK (type IN ('FACTURE', 'FACTURE_ESSAI', 'RECU', 'DECLARATION')),
    CONSTRAINT ck_compteur_dernier CHECK (dernier_numero > 0)
);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Encaissement = créance d'UNE séance, instantané FIGÉ à l'ouverture (ADR-025 : tarif total, part CNAM, reste à charge, PEC et « hors accord » tels
-- qu'ils étaient). Un rattachement ultérieur à une PEC ne modifie rien ici (signal calculé « part CNAM à régulariser »). L'unicité par séance arbitre
-- l'ouverture concurrente. Clés composites : une créance ne peut viser qu'une séance, un patient et une PEC du MÊME cabinet et du MÊME patient.
CREATE TABLE encaissement (
    id                       UUID         NOT NULL,
    cabinet_id               UUID         NOT NULL,
    rendez_vous_id           UUID         NOT NULL,
    patient_id               UUID         NOT NULL,
    pec_id                   UUID,
    hors_accord              BOOLEAN      NOT NULL,
    tarif_total_millimes     BIGINT       NOT NULL,
    part_cnam_millimes       BIGINT       NOT NULL,
    reste_a_charge_millimes  BIGINT       NOT NULL,
    statut                   VARCHAR(10)  NOT NULL,
    created_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version                  BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_encaissement PRIMARY KEY (id),
    CONSTRAINT ux_encaissement_rdv UNIQUE (rendez_vous_id),
    CONSTRAINT ux_encaissement_id_cabinet UNIQUE (id, cabinet_id),
    -- cible de la clé composite de la facture : une facture ne peut viser que le patient de son encaissement
    CONSTRAINT ux_encaissement_id_patient_cabinet UNIQUE (id, patient_id, cabinet_id),
    CONSTRAINT fk_encaissement_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_encaissement_rdv FOREIGN KEY (rendez_vous_id, patient_id, cabinet_id) REFERENCES rendez_vous (id, patient_id, cabinet_id),
    -- MATCH SIMPLE : la clé est ignorée quand pec_id est NULL (patient hors CNAM)
    CONSTRAINT fk_encaissement_pec FOREIGN KEY (pec_id, patient_id, cabinet_id) REFERENCES prise_en_charge (id, patient_id, cabinet_id),
    CONSTRAINT ck_encaissement_statut CHECK (statut IN ('OUVERTE', 'ABANDONNEE')),
    CONSTRAINT ck_encaissement_montants CHECK (tarif_total_millimes BETWEEN 1 AND 100000000 AND part_cnam_millimes >= 0
        AND reste_a_charge_millimes = GREATEST(0, tarif_total_millimes - part_cnam_millimes)),
    -- une part CNAM n'existe que pour une séance rattachée à une PEC et non hors accord
    CONSTRAINT ck_encaissement_part CHECK (part_cnam_millimes = 0 OR (pec_id IS NOT NULL AND NOT hors_accord)),
    CONSTRAINT ck_encaissement_hors_accord CHECK (NOT hors_accord OR pec_id IS NOT NULL)
);
CREATE INDEX ix_encaissement_patient ON encaissement (cabinet_id, patient_id);
CREATE INDEX ix_encaissement_statut ON encaissement (cabinet_id, statut);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Facture ET avoir (ADR-028) : INSTANTANÉ copié à l'émission (taux de TVA, montants, nom du client, identification de l'émetteur) ; un document émis
-- ne change jamais, sauf son statut (EMISE vers ANNULEE quand un avoir l'annule). Un avoir porte les montants de l'origine en NÉGATIF et partage la
-- suite de numéros des factures. essai = document du MODE ESSAI (suite séparée). Motif d'avoir : liste fermée, aucun texte libre.
-- S6b palier 2 AJOUTERA pec_id et relâchera encaissement_id par migration additive.
CREATE TABLE facture (
    id                          UUID         NOT NULL,
    cabinet_id                  UUID         NOT NULL,
    type                        VARCHAR(10)  NOT NULL,
    essai                       BOOLEAN      NOT NULL,
    annee                       SMALLINT     NOT NULL,
    numero                      INT          NOT NULL,
    date_emission               DATE         NOT NULL,
    patient_id                  UUID         NOT NULL,
    encaissement_id             UUID         NOT NULL,
    facture_origine_id          UUID,
    statut                      VARCHAR(10)  NOT NULL,
    motif_avoir                 VARCHAR(30),
    taux_tva_bp                 INT          NOT NULL,
    total_ttc_millimes          BIGINT       NOT NULL,
    total_ht_millimes           BIGINT       NOT NULL,
    total_tva_millimes          BIGINT       NOT NULL,
    date_prestation             DATE         NOT NULL,
    client_nom                  VARCHAR(160) NOT NULL,
    emetteur_nom                VARCHAR(160) NOT NULL,
    emetteur_identifiant_fiscal VARCHAR(40),
    emetteur_adresse            VARCHAR(200),
    cree_par                    UUID         NOT NULL,
    created_at                  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_facture PRIMARY KEY (id),
    CONSTRAINT ux_facture_id_cabinet UNIQUE (id, cabinet_id),
    -- « sans trou » : un numéro n'existe qu'une fois par cabinet, suite (essai ou réelle) et année
    CONSTRAINT ux_facture_numero UNIQUE (cabinet_id, essai, annee, numero),
    CONSTRAINT fk_facture_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_facture_encaissement FOREIGN KEY (encaissement_id, patient_id, cabinet_id) REFERENCES encaissement (id, patient_id, cabinet_id),
    CONSTRAINT fk_facture_origine FOREIGN KEY (facture_origine_id, cabinet_id) REFERENCES facture (id, cabinet_id),
    CONSTRAINT fk_facture_cree_par FOREIGN KEY (cree_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT ck_facture_type CHECK (type IN ('FACTURE', 'AVOIR')),
    CONSTRAINT ck_facture_statut CHECK (statut IN ('EMISE', 'ANNULEE')),
    CONSTRAINT ck_facture_motif CHECK (motif_avoir IS NULL OR motif_avoir IN
        ('ERREUR_MONTANT', 'ERREUR_PATIENT', 'SEANCE_NON_REALISEE', 'REGULARISATION_CNAM', 'AUTRE')),
    CONSTRAINT ck_facture_taux CHECK (taux_tva_bp BETWEEN 0 AND 10000),
    CONSTRAINT ck_facture_numero CHECK (numero > 0),
    -- FACTURE : ni origine ni motif, TTC strictement positif ; AVOIR : origine ET motif, TTC strictement négatif, jamais annulé ; HT + TVA = TTC
    CONSTRAINT ck_facture_forme CHECK (
        (type = 'FACTURE' AND facture_origine_id IS NULL AND motif_avoir IS NULL AND total_ttc_millimes > 0
            AND total_ht_millimes + total_tva_millimes = total_ttc_millimes)
        OR
        (type = 'AVOIR' AND facture_origine_id IS NOT NULL AND motif_avoir IS NOT NULL AND total_ttc_millimes < 0
            AND total_ht_millimes + total_tva_millimes = total_ttc_millimes AND statut = 'EMISE'))
);
-- une seule facture ACTIVE par encaissement (une nouvelle n'est possible qu'après l'avoir de la précédente) ; un seul avoir par facture
CREATE UNIQUE INDEX ux_facture_active ON facture (encaissement_id) WHERE type = 'FACTURE' AND statut = 'EMISE';
CREATE UNIQUE INDEX ux_avoir_origine ON facture (facture_origine_id) WHERE type = 'AVOIR';
CREATE INDEX ix_facture_patient ON facture (cabinet_id, patient_id);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Droits du rôle applicatif, EXPLICITES (comme V3 et V4_2) : jamais de suppression ; la facture n'accepte que la mise à jour de son statut ;
-- validation_facturation est en LECTURE SEULE (l'API ne peut jamais lever le mode essai).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT ON validation_facturation TO ${app_role}';
        EXECUTE 'REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON validation_facturation FROM ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON compteur_numerotation TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON compteur_numerotation FROM ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT, UPDATE ON encaissement TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON encaissement FROM ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT ON facture TO ${app_role}';
        EXECUTE 'GRANT UPDATE (statut) ON facture TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON facture FROM ${app_role}';
    END IF;
END
$$;
