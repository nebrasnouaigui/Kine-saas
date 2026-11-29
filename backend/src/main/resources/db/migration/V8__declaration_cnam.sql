-- S7a : déclaration CNAM (plan S7a v0.1 section 3, ADR-031 points 1, 2 et 6, ADR-032). Migration ADDITIVE : V1 à V7 sont FIGÉES et ne sont pas touchées. Aucune colonne de facture ni de prise_en_charge n'est
-- modifiée : la déclaration LIE des factures, elle ne les change jamais (documents fiscaux figés, ADR-028). Aucun montant n'est stocké ici : les totaux sont la somme des factures liées, calculée à la lecture.
-- Exécutée par le propriétaire du schéma ; le rôle applicatif (${app_role}) reçoit des droits explicites et limités (ajout seul : jamais de DELETE ni de TRUNCATE). Contraintes NOMMÉES (leçon D-28). Aucune donnée réelle.

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Seuil d'alerte « à déclarer » du cabinet, en jours (H7a-9, à confirmer). Le défaut (30) est la constante Cabinet.SEUIL_DECLARATION_DEFAUT_JOURS du code ; un test compare les deux. UPDATE sur cabinet est déjà accordé (V1).
ALTER TABLE cabinet ADD COLUMN seuil_alerte_declaration_jours INT NOT NULL DEFAULT 30
    CONSTRAINT ck_cabinet_seuil_declaration CHECK (seuil_alerte_declaration_jours BETWEEN 1 AND 365);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Cible de la clé composite du lien : une facture n'est liée qu'avec SON cabinet, SA PEC, SON type et SON caractère d'essai. id est déjà unique : la contrainte ne restreint rien, elle ne sert que de cible. Aucun droit change :
-- essai, type et pec_id de facture restent sans UPDATE (V5, V6), donc ces valeurs sont immuables.
ALTER TABLE facture ADD CONSTRAINT ux_facture_declarable UNIQUE (id, cabinet_id, pec_id, type, essai);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- La déclaration : un bureau CNAM, un statut, un code DEC attribué à la CONFIRMATION (annuel, par cabinet, sans trou : code_annee, code_mois, code_numero ; NULL pour un brouillon). Les gestes de transition sont tous posés par
-- le service (lot 2) ; la base garantit la COHÉRENCE statut / dates (ck_declaration_coherence). Une transition arrière reste possible en SQL propriétaire seulement : l'application ne l'écrit jamais.
CREATE TABLE declaration (
    id            UUID         NOT NULL,
    cabinet_id    UUID         NOT NULL,
    -- même forme que prise_en_charge.bureau_cnam (V4) : SANS clé étrangère vers centre_cnam (ADR-026), un code inconnu avertit, il ne bloque pas
    bureau_cnam   VARCHAR(10)  NOT NULL,
    statut        VARCHAR(10)  NOT NULL DEFAULT 'BROUILLON',
    code_annee    SMALLINT,
    code_mois     SMALLINT,
    code_numero   INT,
    creee_le      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    cree_par      UUID         NOT NULL,
    confirmee_le  TIMESTAMPTZ,
    -- jour saisi par le kiné (jour du cabinet), distinct de l'instant de l'enregistrement
    date_depot    DATE,
    deposee_le    TIMESTAMPTZ,
    terminee_le   TIMESTAMPTZ,
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_declaration PRIMARY KEY (id),
    -- cible des clés composites du lien
    CONSTRAINT ux_declaration_id_cabinet UNIQUE (id, cabinet_id),
    -- le code DEC est unique par cabinet et par année (les brouillons, sans code, ne se heurtent pas : NULL distincts)
    CONSTRAINT ux_declaration_code UNIQUE (cabinet_id, code_annee, code_numero),
    CONSTRAINT fk_declaration_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_declaration_cree_par FOREIGN KEY (cree_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT ck_declaration_bureau CHECK (btrim(bureau_cnam) <> ''),
    CONSTRAINT ck_declaration_statut CHECK (statut IN ('BROUILLON', 'CONFIRMEE', 'DEPOSEE', 'TERMINEE')),
    CONSTRAINT ck_declaration_code CHECK (code_annee BETWEEN 2000 AND 2100 AND code_mois BETWEEN 1 AND 12 AND code_numero > 0),
    -- cohérence statut et dates : BROUILLON n'a ni code ni date ; CONFIRMEE a le code et l'instant de confirmation ; DEPOSEE ajoute le jour et l'instant du dépôt ; TERMINEE ajoute l'instant de la clôture
    CONSTRAINT ck_declaration_coherence CHECK (
        (statut = 'BROUILLON' AND code_annee IS NULL AND code_mois IS NULL AND code_numero IS NULL AND confirmee_le IS NULL
            AND date_depot IS NULL AND deposee_le IS NULL AND terminee_le IS NULL)
        OR
        (statut = 'CONFIRMEE' AND code_annee IS NOT NULL AND code_mois IS NOT NULL AND code_numero IS NOT NULL AND confirmee_le IS NOT NULL
            AND date_depot IS NULL AND deposee_le IS NULL AND terminee_le IS NULL)
        OR
        (statut = 'DEPOSEE' AND code_annee IS NOT NULL AND code_mois IS NOT NULL AND code_numero IS NOT NULL AND confirmee_le IS NOT NULL
            AND date_depot IS NOT NULL AND deposee_le IS NOT NULL AND terminee_le IS NULL)
        OR
        (statut = 'TERMINEE' AND code_annee IS NOT NULL AND code_mois IS NOT NULL AND code_numero IS NOT NULL AND confirmee_le IS NOT NULL
            AND date_depot IS NOT NULL AND deposee_le IS NOT NULL AND terminee_le IS NOT NULL))
);
CREATE INDEX ix_declaration_statut ON declaration (cabinet_id, statut);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Le lien facture-déclaration (AJOUT SEUL sauf le retrait) : une ligne par ajout ; un lien retiré est CONSERVÉ (historique) et une réadjonction crée une NOUVELLE ligne. L'intégrité est garantie par la base, pas seulement par le
-- service : la clé composite vers facture (id, cabinet, pec, type, essai) avec CHECK type = FACTURE et essai = FALSE refuse tout lien vers un avoir, une facture d'essai, une facture hors CNAM (pec_id nul ne correspond à rien) ou une
-- facture d'un autre cabinet.
CREATE TABLE declaration_facture (
    id              UUID         NOT NULL,
    cabinet_id      UUID         NOT NULL,
    declaration_id  UUID         NOT NULL,
    facture_id      UUID         NOT NULL,
    pec_id          UUID         NOT NULL,
    type_facture    VARCHAR(10)  NOT NULL,
    essai           BOOLEAN      NOT NULL,
    ajoutee_le      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    ajoutee_par     UUID         NOT NULL,
    retiree         BOOLEAN      NOT NULL DEFAULT FALSE,
    retiree_le      TIMESTAMPTZ,
    retiree_par     UUID,
    CONSTRAINT pk_declaration_facture PRIMARY KEY (id),
    CONSTRAINT fk_decl_fact_cabinet FOREIGN KEY (cabinet_id) REFERENCES cabinet (id),
    CONSTRAINT fk_decl_fact_declaration FOREIGN KEY (declaration_id, cabinet_id) REFERENCES declaration (id, cabinet_id),
    CONSTRAINT fk_decl_fact_facture FOREIGN KEY (facture_id, cabinet_id, pec_id, type_facture, essai) REFERENCES facture (id, cabinet_id, pec_id, type, essai),
    CONSTRAINT fk_decl_fact_ajoutee_par FOREIGN KEY (ajoutee_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    -- MATCH SIMPLE : la clé est ignorée tant que retiree_par est nul
    CONSTRAINT fk_decl_fact_retiree_par FOREIGN KEY (retiree_par, cabinet_id) REFERENCES utilisateur (id, cabinet_id),
    CONSTRAINT ck_decl_fact_type CHECK (type_facture = 'FACTURE'),
    CONSTRAINT ck_decl_fact_essai CHECK (essai = FALSE),
    -- un retrait porte toujours sa date et son auteur ; un lien actif n'en porte aucun
    CONSTRAINT ck_decl_fact_retrait CHECK (retiree = (retiree_le IS NOT NULL AND retiree_par IS NOT NULL) AND (retiree OR (retiree_le IS NULL AND retiree_par IS NULL)))
);
-- une facture n'est que dans UNE déclaration ACTIVE (filet de la concurrence : deux ajouts simultanés) ; une PEC aussi (invariant de plus, utile au dépôt)
CREATE UNIQUE INDEX ux_declaration_facture_active ON declaration_facture (facture_id) WHERE NOT retiree;
CREATE UNIQUE INDEX ux_declaration_facture_pec_active ON declaration_facture (pec_id) WHERE NOT retiree;
CREATE INDEX ix_decl_fact_declaration ON declaration_facture (cabinet_id, declaration_id);

-- ---------------------------------------------------------------------------------------------------------------------------------------------
-- Droits du rôle applicatif, EXPLICITES (comme V6 et V7) : jamais de suppression ni de TRUNCATE ; UPDATE par COLONNE seulement. La déclaration ne change que son bureau, son statut, son code et ses dates (l'identifiant, le cabinet, le
-- créateur et la date de création sont immuables) ; le lien ne change que son retrait (la facture visée, la PEC, le type et l'essai ne changent jamais).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT, INSERT ON declaration TO ${app_role}';
        EXECUTE 'GRANT UPDATE (bureau_cnam, statut, code_annee, code_mois, code_numero, confirmee_le, deposee_le, terminee_le, date_depot, version) ON declaration TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON declaration FROM ${app_role}';
        EXECUTE 'GRANT SELECT, INSERT ON declaration_facture TO ${app_role}';
        EXECUTE 'GRANT UPDATE (retiree, retiree_le, retiree_par) ON declaration_facture TO ${app_role}';
        EXECUTE 'REVOKE DELETE, TRUNCATE ON declaration_facture FROM ${app_role}';
    END IF;
END
$$;
