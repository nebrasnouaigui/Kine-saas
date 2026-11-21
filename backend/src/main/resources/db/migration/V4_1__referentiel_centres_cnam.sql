-- S4 : référentiel des centres (bureaux) CNAM (ADR-026, plan S4 section 1). Donnée de référence PUBLIQUE, hors cabinet, en lecture seule.
-- Source : docs/recherche/ref-bureaux-cnam.md (observé dans un export d'un logiciel concurrent, NON officiel). Noms et codes postaux
-- reproduits TELS QU'OBSERVÉS (décision du CEO du 2026-11-20) : aucune correction de mémoire (ex. Hammamet 30 et Tataouine 73 : même
-- code postal dans le fichier, anomalie documentée, non corrigée). Le fax, le téléphone et l'adresse du fichier d'origine ne sont pas repris.
-- Règle d'exploitation : toute correction (nom, code postal, bureau ajouté ou désactivé, vérification officielle) = NOUVELLE migration ;
-- jamais de DELETE (un bureau retiré passe actif à FALSE). Numéro 4.1 : ne renumérote pas la migration de S6a (V5).

CREATE TABLE centre_cnam (
    code                   CHAR(2)      PRIMARY KEY CONSTRAINT ck_centre_cnam_code CHECK (code ~ '^[0-9]{2}$'),
    nom                    VARCHAR(80)  NOT NULL,
    code_postal            VARCHAR(10),
    actif                  BOOLEAN      NOT NULL DEFAULT TRUE,
    source                 VARCHAR(60)  NOT NULL,
    verifie_officiellement BOOLEAN      NOT NULL DEFAULT FALSE
);

-- Droits du rôle applicatif : lecture seule (aucune écriture depuis l'application).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${app_role}') THEN
        EXECUTE 'GRANT SELECT ON centre_cnam TO ${app_role}';
        EXECUTE 'REVOKE INSERT, UPDATE, DELETE, TRUNCATE ON centre_cnam FROM ${app_role}';
    END IF;
END
$$;

INSERT INTO centre_cnam (code, nom, code_postal, actif, source, verifie_officiellement) VALUES
    ('10', 'Ariana', '2080', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('11', 'Sidi hsine', '1095', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('12', 'Manouba', '2086', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('13', 'Ben Arous', '2013', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('14', 'Hammem Lif', '2050', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('15', 'Elmourouj', '2074', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('16', 'Nabeul', '8000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('17', 'Slimane', '8020', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('18', 'Manzel Tmime', '8080', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('19', 'Zaghouan', '1100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('20', 'Mjaz Elbeb', '7090', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('22', 'Bizerte', '7000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('23', 'Manzel Bourguiba', '7050', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('25', 'Béja', '9000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('26', 'Ras Jbal', '7070', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('27', 'Eljadida', '1124', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('28', 'Jandouba', '8100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('29', 'Bousalem', '8170', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('30', 'Hammamet', '3200', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('31', 'Kef', '7100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('34', 'Siliana', '6100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('37', 'Kairouan', '3100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('40', 'Kasserine', '1200', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('43', 'Sidi Bouzid', '9100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('44', 'Jammel', '5020', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('45', 'Eljam', '5160', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('46', 'Sousse', '4000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('47', 'Hammame Sousse', '4011', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('48', 'Msaken', '4070', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('49', 'Monastir', '5000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('50', 'Ksar hlel', '5070', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('51', 'Jebiniana', '3080', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('52', 'Mahdia', '5100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('53', 'Sfax Nord', '3027', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('54', 'Mahrès', '3060', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('55', 'Sfax Ville', '3001', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('56', 'Sakit Zit', '3021', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('58', 'Gafsa', '2100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('59', 'Métlaoui', '2130', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('61', 'Tozeur', '2210', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('62', 'Sfax Ouest', '3052', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('64', 'Kébili', '4200', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('66', 'El Hamma', '6013', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('67', 'Gabes', '6001', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('70', 'Médenine', '4100', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('71', 'Djerba', '4180', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('72', 'Zarzis', '4170', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('73', 'Tataouine', '3200', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('80', 'Tunis 2', '1002', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('81', 'Tunis 1', '1002', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('82', 'Marsa', '2070', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('83', 'Tunis 4', '1008', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('84', 'Bardo', '2000', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('85', 'Tunis 3', '1073', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('86', 'Khair eddine', '2025', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('87', 'Cité tathamen', '2041', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE),
    ('88', 'Manzel', '2093', TRUE, 'KINEPRO_EXPORT_2026-11', FALSE);
