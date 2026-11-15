# ADR-012 : Séries de séances matérialisées, conflits par contrainte d'exclusion

Statut : ACCEPTÉ ; deux points à confirmer par le product owner (voir Conséquences). Date : 2026-11-15. Hypothèse : H5.

## Contexte
S3 : créer en une fois N rendez-vous (ex. 10, lun/mer/ven 09:00, 30 min), signaler les conflits, déplacer un seul rendez-vous sans toucher la série. S4 rattachera les rendez-vous à une prise en charge.

## Options
1. Règle de récurrence (type RRULE) évaluée à la volée, exceptions stockées : complexe, déplacements difficiles.
2. **Matérialiser chaque rendez-vous en ligne** ; la série ne garde que ses paramètres de génération (traçabilité).
3. Vérifier les conflits uniquement en Java : condition de course possible.

## Décision
- `serie_seances` (paramètres : patient, praticien, nombre, jours de semaine, heure, durée, date de début) et `rendez_vous` (une ligne par séance, `serie_id` nullable, `debut`, `fin`, `statut`).
- Statuts S3 : `PLANIFIE`, `EFFECTUE`, `ABSENT`, `ANNULE`. « Hors accord » (S4) sera un attribut séparé, pas un statut. Toutes les transitions entre ces 4 statuts sont permises (corrections S4 critère 7), chacune auditée ; un statut « actif » (`PLANIFIE`, `EFFECTUE`) occupe le créneau.
- Conflit : contrainte PostgreSQL `EXCLUDE USING gist (cabinet_id WITH =, praticien_id WITH =, tstzrange(debut, fin) WITH &&) WHERE (statut IN ('PLANIFIE','EFFECTUE'))` (extension `btree_gist`, « trusted » depuis PG 13). Vérifiée aussi en Java avant écriture pour produire la liste des dates en conflit ; la contrainte est le filet contre les courses (violation => 409 `CRENEAU_OCCUPE`, transaction annulée).
- Création de série atomique : tout ou rien. Parcours de conflit : `POST /series/simulation` renvoie les occurrences et leurs conflits sans rien écrire ; `POST /series` avec `surConflit=REFUSER` (défaut, 409 avec la liste) ou `SAUTER` (crée les occurrences libres, renvoie les dates sautées). « Ajuster » = modifier les paramètres puis resimuler ; les dates sautées peuvent être ajoutées plus tard en rendez-vous isolé.
- Génération : à partir de `dateDebut`, première date dont le jour est dans `jours`, puis jours suivants, jusqu'à `nombre` (1 à 30). Heure locale du cabinet, convertie en instant (ADR-009).
- Déplacement : `PATCH /rendez-vous/{id}` change `debut` (et `dureeMinutes`), sans toucher `serie_id` ni les autres rendez-vous.
- Praticien : H5, un agenda par praticien ; `praticien_id` est stocké dès S3 (utilisateur de rôle KINE) pour ne pas migrer plus tard. Si le cabinet n'a qu'un KINE, il est déduit.

## Conséquences
- Les chevauchements sont interdits (pas de double réservation). **À confirmer par le PO** : le kiné double-t-il parfois des créneaux (séances de groupe) ? Sinon, ajouter un champ `surbooking` plus tard.
- **À confirmer par le PO** : sens de « confirmer » dans S3 critère 2 : interprété ici comme « sauter les dates en conflit », pas comme forcer un chevauchement.
- Modifier la série elle-même (ajouter des séances) hors MVP.
- La contrainte d'exclusion complique légèrement les tests (Testcontainers PostgreSQL réel obligatoire, H2 exclu).

## Amendement v0.2 (2026-11-15) : praticien
- `praticien_id` est NOT NULL sur `serie_seances` et `rendez_vous` (ADR-020) : avec NULL la contrainte d'exclusion ne détecterait aucun conflit. Le « kiné unique par défaut » est résolu à la création (`PraticienResolver`), pas stocké comme absence.
- Le conflit est PAR praticien (déjà le cas de la contrainte) ; la simulation de série et le déplacement le calculent chez le praticien cible. `PATCH /rendez-vous/{id}` accepte `praticienId` pour réaffecter.
- Un même patient simultanément chez deux praticiens n'est pas empêché (cas rare, test de documentation).
- S4 ajoutera `pec_id` et `hors_accord` sur `rendez_vous` ; la dépendance se fait par un port `ControleAccord` défini dans `rendezvous` et implémenté par `priseencharge` (pas de cycle de modules).

## Amendement v0.3 (2026-11-15) : durée variable
Voir ADR-022 : durée par défaut du cabinet, par série, par séance ; `fin` est la seule vérité de la durée ; bornes 5 à 480 minutes ; la contrainte d'exclusion est nommée `ex_rendez_vous_creneau` et analysée (intervalle semi-ouvert, intervalle vide, durées différentes dans une série, concurrence), avec ses tests SQL directs. `pec_id` n'est PAS ajouté à `rendez_vous` par S3 (la table `prise_en_charge` n'existe pas) : il l'est par la migration de S4 (voir ADR-024), sans effet sur le contrat de S3 (une série sans PEC reste le cas par défaut, S3-15).
