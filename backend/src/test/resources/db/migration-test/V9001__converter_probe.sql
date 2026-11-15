-- Table de test uniquement : prouve que Hibernate instancie les convertisseurs chiffrés avec leur AesGcmCipher (ADR-021). Jamais déployée.
CREATE TABLE converter_probe (
    id          UUID PRIMARY KEY,
    piece       TEXT,
    affiliation TEXT,
    secret      TEXT
);
GRANT SELECT, INSERT, UPDATE, DELETE ON converter_probe TO kine_app;
