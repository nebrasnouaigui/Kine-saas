# ADR-022 : Durée de séance variable et non-chevauchement sur l'intervalle réel

Statut : ACCEPTÉ (complète ADR-012 et ADR-020). Date : 2026-11-15. Hypothèses : H5b, H23. Question : QO-13 (réponse du CEO, à confirmer par la sœur). Stories : S3 (critères 11 à 16, 2, 10), S4.

## Contexte
QO-13 : la durée d'un créneau varie selon le patient ou l'acte. Le PRD v0.4 demande une durée par défaut du cabinet, une durée par série et une durée par séance, avec un conflit calculé sur la durée réelle et par praticien. L'ADR-012 stocke déjà `debut` et `fin` sur `rendez_vous` et une contrainte d'exclusion ; il fallait vérifier qu'elle ne suppose pas un pas fixe de 30 minutes. Vérification faite par lecture du modèle d'ADR-012 et du comportement documenté de PostgreSQL ; elle n'a PAS été exécutée (l'architecte ne code pas) : les tests ci-dessous en sont la preuve et sont la première tâche de S3.

## Décision
1. **Modèle** : `rendez_vous.debut` et `rendez_vous.fin` (`timestamptz`) sont la seule vérité de la durée. La durée en minutes est DÉRIVÉE (`fin - debut`), jamais stockée sur le rendez-vous. `serie_seances.duree_minutes` garde la durée résolue de la série (traçabilité, affichage). `cabinet.duree_seance_defaut_minutes INT NOT NULL DEFAULT 30` est le paramètre du cabinet.
2. **Résolution** : à la création d'une série, durée de la requête, sinon durée par défaut du cabinet. La valeur RÉSOLUE est stockée sur la série et dans `fin` de chaque rendez-vous : changer ensuite le paramètre du cabinet ne modifie rien d'existant (S3-12). Durée par séance : `PATCH /rendez-vous/{id}` avec `dureeMinutes` change `fin` de ce rendez-vous seul (S3-13), conflit recalculé.
3. **Bornes** : minimum 5, maximum 480 minutes (8 h, borne du PRD à confirmer), règle Java unique (`ReglesDuree`) ; filet en base `CHECK (duree_minutes BETWEEN 5 AND 480)` sur la série et `CHECK (fin > debut)` sur le rendez-vous. Valeur nulle, négative ou hors bornes : 400, erreur de champ `dureeMinutes` `OUT_OF_RANGE` (S3-16).
4. **Contrainte d'exclusion inchangée dans sa forme**, nommée explicitement pour le mappage d'erreur :
   `CONSTRAINT ex_rendez_vous_creneau EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&) WHERE (statut IN ('PLANIFIE','EFFECTUE'))`.
5. **Vérification en Java avant écriture** (liste des dates en conflit) avec la MÊME sémantique que la base : deux intervalles semi-ouverts `[debut, fin)` se chevauchent si et seulement si `a.debut < b.fin AND b.debut < a.fin`. Un rendez-vous qui finit à 09:45 et un autre qui commence à 09:45 ne se chevauchent pas (S3-14).
6. **Mappage d'erreur** : SQLSTATE `23P01` (exclusion_violation) sur `ex_rendez_vous_creneau` => 409 `CRENEAU_OCCUPE` avec relecture des conflits ; le nom de la contrainte est lu dans l'exception du pilote, pas dans le message.

## Points de vérification (analyse)
- Bornes : `tstzrange(a, b)` sans argument de bornes est semi-ouvert `[a, b)` ; `&&` est faux pour deux intervalles adjacents. C'est la sémantique voulue par S3-14 (09:00-09:45 puis 09:45 accepté, 09:30 refusé).
- Durées différentes dans une même série : la contrainte compare des lignes, pas des séries ; elle ne voit que `debut` et `fin`. Rallonger la séance 3 d'une série de 30 à 60 minutes est un `UPDATE` ; PostgreSQL ignore la ligne modifiée elle-même pour son propre contrôle, donc seul un autre rendez-vous du même praticien qui chevauche le nouvel intervalle déclenche `23P01`.
- Intervalle vide : `tstzrange(x, x)` est VIDE et ne chevauche rien ; sans `CHECK (fin > debut)` un rendez-vous de durée nulle contournerait la protection. Le CHECK est donc indispensable, pas décoratif. Pour `fin < debut`, `tstzrange` lèverait lui-même une erreur ; le CHECK est évalué avant l'insertion d'index, SQLSTATE attendu `23514` (si le test montre `22000`, mapper aussi ce code en 400).
- Expression indexable : le constructeur `tstzrange(timestamptz, timestamptz)` est IMMUTABLE, utilisable dans une contrainte d'exclusion.
- `btree_gist` : requis pour `=` sur `uuid` dans un index GiST (l'opérateur uuid est fourni par l'extension depuis PostgreSQL 10) ; l'image de test est `postgres:16-alpine`. Si l'hébergeur ne permet pas `CREATE EXTENSION btree_gist`, S3 est bloquée (ADR-003, à vérifier avant G-DATA).
- Statut : le prédicat partiel exclut ABSENT et ANNULE (libèrent le créneau) ; le retour ANNULE -> PLANIFIE ré-évalue la contrainte et peut échouer (409).
- Création concurrente de deux séries : la première transaction qui insère gagne, la seconde reçoit `23P01` sur l'une de ses lignes, toute sa transaction est annulée (série atomique), la réponse relit les conflits.
- Passage de minuit : une durée qui franchit minuit est possible (borne 8 h) ; la contrainte fonctionne sur des instants ; l'agenda groupe par jour de DÉBUT. Pas de règle supplémentaire.
- Autre praticien et autre cabinet : `praticien_id` et `cabinet_id` font partie de la clé d'exclusion ; deux praticiens se chevauchent sans conflit, deux cabinets aussi.

## Tests exigés (écrits avant le code, `ContrainteCreneauTest`, SQL direct sur Testcontainers)
Rendez-vous existant P1 09:00-09:45 : 09:30-10:00 P1 refusé ; 09:45-10:15 P1 accepté ; 08:30-09:00 accepté ; 08:45-09:15 refusé ; 09:10-09:20 (inclus) refusé ; 08:00-12:00 (englobant) refusé ; 09:30-10:00 P2 accepté ; autre cabinet accepté ; existant ANNULE puis nouveau identique accepté, retour de l'ancien à PLANIFIE refusé ; EFFECTUE occupe, ABSENT libère ; `fin = debut` refusé (23514) ; `fin < debut` refusé ; série de 3 rendez-vous lun/mer/ven 09:00 de 30 min : séance 2 portée à 60 min libre accepté, puis portée à 60 min avec un autre rendez-vous P1 à 09:45 refusé, séances 1 et 3 inchangées ; deux transactions concurrentes sur le même créneau : une seule réussit.

## Conséquences
- Aucune migration future si la sœur demande des durées de 20 ou 75 minutes : seule la donnée change.
- Le paramètre du cabinet n'est lu qu'à la création d'une série ; il n'a aucun effet rétroactif (documenté dans l'écran de réglage).
- Un seul endroit (`ReglesDuree`) change si la borne de 8 h est revue ; le CHECK de base est volontairement large.
