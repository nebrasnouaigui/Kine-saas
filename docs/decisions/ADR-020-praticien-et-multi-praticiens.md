# ADR-020 : Praticien, plusieurs KINE par cabinet, identifiant prestataire

Statut : PROPOSÉ ; la partie « modèle de données » (praticien_id) est ACCEPTÉE pour S3 et S4 ; la partie « comptes KINE multiples » (S1c) est CONDITIONNELLE à QO-14 et QO-37. Date : 2026-11-15. Hypothèses : H5, H5b, H20. Stories : S1, S3, S4, S7a.

## Contexte
H5 est revue : Kine PRO a un champ « responsable » [O FK 2] ; l'identifiant prestataire d'une déclaration est peut-être propre à chaque praticien [D, H20]. Le MVP reste « cabinet seul ». Constat sur le dépôt (2026-11-15) : seule S1 est codée (migration V1) ; S2 et S3 sont planifiées mais pas codées, donc `praticien_id` peut être posé dès la première migration de S3 sans migration corrective.

## Options
1. Table `praticien` distincte de `utilisateur` (praticien sans compte : remplaçant, associé) : souple, mais deux entités à synchroniser et à auditer.
2. **Praticien = utilisateur de rôle `KINE` actif.** `praticien_id` est une clé étrangère vers `utilisateur`.
3. Pas de `praticien_id` avant confirmation : migration de données réelles plus tard (rejeté par le PO).

## Décision
1. Option 2. Un praticien est un `utilisateur` `role = KINE`, `actif`. Un praticien qui part est désactivé, jamais supprimé : les clés étrangères et l'historique (rendez-vous, PEC, déclarations) restent valides.
2. **`praticien_id UUID NOT NULL`** sur `serie_seances` et `rendez_vous` (S3), `prise_en_charge.responsable_id` (S4), `declaration.praticien_id` (S7a). La demande du PO parlait de « nullable » : NON, pour deux raisons techniques. (a) La contrainte d'exclusion des créneaux (ADR-012) ne détecte aucun conflit quand `praticien_id` est NULL (NULL n'égale jamais NULL) : un rendez-vous sans praticien contournerait la protection contre la double réservation. (b) La valeur par défaut (« le kiné unique ») se résout à la création par `PraticienResolver`, donc la colonne n'a jamais besoin d'être vide. Si des lignes sans praticien existaient déjà (variante B du plan S3), la migration additive les remplit d'abord.
3. Intégrité multi-tenant renforcée (coût faible) : `UNIQUE (id, cabinet_id)` sur `utilisateur` puis clés étrangères composites `(praticien_id, cabinet_id)` et `(patient_id, cabinet_id)` : une ligne ne peut pas référencer un praticien ou un patient d'un autre cabinet, même en cas de bug applicatif (défense en profondeur, ADR-002).
4. Résolution du praticien par défaut (`PraticienResolver`) : id fourni -> doit être KINE actif du cabinet (sinon 400 `PRATICIEN_INVALIDE`) ; absent -> un seul KINE actif : lui ; plusieurs : l'acteur s'il est KINE ; sinon 400 `REQUIRED` sur `praticienId`.
5. Conflits de créneau : PAR praticien (ADR-012 inchangé : la contrainte contient déjà `praticien_id`). Cas volontairement non traité : un même patient dans deux rendez-vous simultanés chez deux praticiens (rare ; à documenter par un test, pas de seconde contrainte).
6. **S1 doit évoluer (story S1c, après décision, pas avant)** :
   - `POST /utilisateurs` accepte `role = KINE` (`RoleCreable` étendu) ; mêmes règles de mot de passe temporaire et d'audit ; toujours par un KINE ayant `UTILISATEUR_GERER`.
   - Garde-fou : on ne peut pas désactiver le dernier KINE actif d'un cabinet (409 `DERNIER_KINE_ACTIF`) ; l'interdiction d'auto-désactivation existe déjà ; le contrôle se fait dans la transaction (deux KINE qui se désactivent mutuellement en parallèle).
   - Désactiver un KINE qui a des rendez-vous futurs PLANIFIE : autorisé, l'écran affiche le nombre à réaffecter (réaffectation unitaire par `PATCH /rendez-vous/{id}` avec `praticienId`). Pas de réaffectation en masse en MVP.
   - Permissions : tous les KINE ont la matrice complète du KINE (y compris `UTILISATEUR_GERER` et `AUDIT_LIRE`). Un rôle « collaborateur » restreint = une ligne dans `Permissions` (ADR-005), à créer seulement si la sœur le demande (décision CEO).
   - MFA (S1b) : obligatoire pour chaque KINE.
7. **Identifiant prestataire et bureau de dépôt** (paramètres de S7a, PAS de migration avant les réponses QO-31, QO-37) :
   - `identifiant_prestataire` sur le PRATICIEN (`utilisateur.identifiant_prestataire_chiffre`, AES-GCM avec le composant partagé d'ADR-007 ; saisie réservée au KINE concerné ou à un KINE ; jamais renvoyé en clair dans les listes ni les logs ; il identifie le prestataire dans le fichier et peut servir à une fraude s'il fuit).
   - `bureau_depot` sur le CABINET (`cabinet.bureau_depot_cnam`) : l'en-tête porte un bureau constant [D H18]. Si la sœur répond que chaque praticien dépose à un bureau différent, on ajoute une colonne nullable `utilisateur.bureau_depot_cnam` qui prend le pas (migration additive).
   - Une déclaration est rattachée à UN praticien (`declaration.praticien_id`) ; ne mélange que les factures de ce praticien (règle activée seulement si QO-37 le confirme ; en palier minimal manuel, le praticien de la déclaration est choisi et les factures proposées sont filtrées par lui).
   - API prévue (S7a) : `PUT /utilisateurs/{id}/prestataire`, `PUT /cabinet/parametres-declaration`. Hors contrat actuel.
8. `GET /praticiens` (S3, permission `AGENDA_LIRE`) : liste des KINE actifs `{id, nom, prenom}` pour les sélecteurs ; la secrétaire ne peut pas appeler `/utilisateurs`.
9. Interface : si un seul praticien actif, aucun sélecteur de praticien n'est affiché nulle part (le MVP reste « cabinet seul » visuellement).

## Conséquences
- Rien à migrer dans S1 aujourd'hui ; S3 pose les colonnes dans V3 ; S4 pose `responsable_id` ; S7a pose l'identifiant prestataire.
- Un praticien sans compte (remplaçant sans login) n'est pas modélisé : on lui crée un compte KINE (ou on réévalue l'option 1 si le besoin est confirmé).
- Les filtres « par praticien » des écrans (agenda, PEC, déclarations) se branchent sur la même liste `GET /praticiens`.
- Risque : si les kinés d'un même cabinet ne doivent PAS voir les patients des autres (secret entre associés), le modèle cabinet-unique ne suffit pas ; cas non établi, à demander (QO-14).
