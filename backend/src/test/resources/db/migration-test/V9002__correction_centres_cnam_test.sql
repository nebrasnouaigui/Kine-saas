-- Migration de TEST : prouve qu'une correction du référentiel des bureaux CNAM est une NOUVELLE migration (plan S4, test 27).
-- Désactive le bureau 27 (jamais de DELETE) et ajoute un bureau fictif 97 (source distincte, non vérifié).
UPDATE centre_cnam SET actif = FALSE WHERE code = '27';
INSERT INTO centre_cnam (code, nom, code_postal, actif, source, verifie_officiellement)
VALUES ('97', 'Bureau fictif de test', '0000', TRUE, 'TEST_V9002', FALSE);
