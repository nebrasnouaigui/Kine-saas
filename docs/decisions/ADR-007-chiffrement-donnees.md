# ADR-007 : Chiffrement en transit et au repos

Statut : ACCEPTÉ ; l'hébergement impacte la gestion des clés (ADR-003). Date : 2026-11-15. Hypothèses : H8.

## Contexte
S1 critère 6 (HTTPS), S2 critère 7 (CIN et n° d'affiliation chiffrés au repos). Exigence générale de chiffrement au repos des données de santé.

## Options
1. Chiffrement de disque/volume seulement : protège contre le vol de disque, pas contre une fuite de dump ou un accès SQL.
2. pgcrypto côté SQL : la clé transite dans les requêtes et les logs SQL.
3. **Combinaison : chiffrement du volume + chiffrement applicatif AES-256-GCM des champs les plus identifiants + sauvegardes chiffrées.**

## Décision
- Transit : TLS 1.2+ au reverse proxy (Caddy ou Nginx), HSTS, redirection HTTP -> HTTPS, cookies `Secure`. Connexion backend -> PostgreSQL en TLS si hors de la même machine.
- Repos, niveau 1 : volume chiffré (LUKS ou équivalent de l'hébergeur) pour la base et les sauvegardes.
- Repos, niveau 2 : champs chiffrés par l'application via `AttributeConverter` JPA, AES-256-GCM, IV aléatoire de 12 octets par valeur, format stocké `v1:<keyId>:<iv>:<ciphertext>` (base64) (REMPLACÉ par `v2` avec AAD : voir l'amendement v0.3 et ADR-021). Champs en MVP : `patient.cin`, `patient.numero_affiliation`, secret TOTP. Les autres champs de santé (pathologie, notes futures) sont protégés par le niveau 1 en MVP ; à reconsidérer selon l'avis juridique.
- Recherche de doublon sur champs chiffrés : index aveugle `*_bidx` = HMAC-SHA256 de la valeur normalisée (trim, majuscules, sans espaces) avec une clé distincte. Pas de recherche partielle sur ces champs.
- Clés : fournies par variables d'environnement / fichier secret monté (`DATA_KEY_V1`, `BIDX_KEY_V1`), jamais dans la base, le dépôt ou les sauvegardes. `keyId` permet une rotation (nouvelle clé pour les écritures, anciennes pour lire, job de rechiffrement). Perte de clé = perte des champs : procédure de séquestre documentée (coffre hors serveur).
- Aucune clé ou donnée chiffrée dans les logs. En dev et test : clés factices fixes dans `application-test.yml`.

## Conséquences
- CIN et affiliation non triables ni cherchables partiellement (accepté).
- Un test d'intégration lit la colonne en SQL brut et vérifie que la valeur ne contient pas le clair.
- Dépendance au secret : à intégrer au plan de sauvegarde (ADR-013).

## Amendement v0.2 (2026-11-15) : composant partagé et nouveaux champs
- Contexte : le n° d'affiliation existe sur la fiche patient (valeur par défaut, S2) ET sur la PEC (autorité, S4 : racine et clé) ; l'identifiant prestataire (S7a) est un troisième champ chiffré. Le mécanisme est déjà hors du paquet `patient` : `commun/crypto` (livré avec S1 : `AesGcmCipher`, `AesGcmConverter`, `Hmac`). Règle : aucun module n'implémente son propre chiffrement ; `patient`, `priseencharge` et `utilisateur` n'utilisent que ce paquet.
- Champs chiffrés (liste mise à jour) : `patient.cin`, `patient.numero_affiliation`, secret TOTP, `prise_en_charge.affiliation_racine` et `affiliation_cle`, `prise_en_charge.nom_assure` (si saisi), `utilisateur.identifiant_prestataire`. Candidats à décider avec le juriste : notes cliniques de S5 (compte-rendu, bilan) ; en attente, volume chiffré seulement.
- Index aveugle : `Hmac.indexAveugle(DomaineIndex domaine, String valeur)` avec séparation de domaine (`CIN`, `AFFILIATION`) : le HMAC porte sur `domaine + ':' + valeur normalisée`, pour qu'un CIN et une affiliation de même valeur ne produisent pas le même index. Patient et PEC partagent volontairement le domaine `AFFILIATION` : la PEC calcule son index sur la concaténation normalisée `racine + cle`, comparable à celui du patient si le patient saisit le n° complet (la composition exacte du n° d'assuré reste ouverte : QO-32). (Signature amendée en v0.3 : ajout du cabinet.)
- Normalisation unique, dans `Hmac` : trim, majuscules (`Locale.ROOT`), suppression de tous les espaces blancs (dont insécable), tirets, barres obliques et points. Le code livré ne retire aujourd'hui que le caractère espace (`"\s+"` est un littéral espace en Java 15+, pas la classe regex) et pas les tirets ni les barres : à corriger AVANT S2 (aucune donnée indexée n'existe encore). (Partiellement corrigé depuis : espaces Unicode et tabulations ; tirets, barres et points restent à faire, tâche 1 de S2.)
- Clés hors production : `CryptoConfig` génère une clé éphémère si `kine.env` n'est pas `prod`. Avec une base persistante (démo), les champs chiffrés deviendraient illisibles au redémarrage : dès S2, les profils `demo` et test fixent des clés FICTIVES stables ; la clé éphémère ne reste que pour un `dev` sans base persistante. Jamais de clé de production dans un fichier versionné.
- Rotation : `keyId` déjà dans le format ; le test de rotation de S2 vaut pour tous les champs.

## Amendement v0.3 (2026-11-15) : AAD, format v2, index par cabinet, pièce d'identité

Voir ADR-021 (décision complète). Résumé : AAD obligatoire par colonne (format `v2:`, un convertisseur par colonne, `v1` supprimé car aucune donnée n'existe) ; `Hmac.indexAveugle(cabinetId, domaine, valeur)` avec domaines `CIN`, `PASSEPORT`, `AFFILIATION` ; la colonne chiffrée du patient est `numero_piece` (CIN OU passeport, PRD v0.4) et non plus `cin`. Liste des champs chiffrés mise à jour : `patient.numero_piece`, `patient.numero_affiliation`, secret TOTP, `prise_en_charge.affiliation_racine`, `prise_en_charge.affiliation_cle`, `prise_en_charge.nom_assure`, `utilisateur.identifiant_prestataire`. Pathologie et prescripteur restent en clair (volume chiffré seulement) en attendant l'avis juridique (H8). Clés fictives stables pour `demo` : dette B3 de `overview.md` section 11.
