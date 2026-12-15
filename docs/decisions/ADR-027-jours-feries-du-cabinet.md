# ADR-027 : Jours fériés du cabinet, saisis à la main, sautés à la génération d'une série (le nombre de séances est conservé)

Statut : ACCEPTÉ le 2026-11-21 (CEO : nombre de séances conservé, champ `sauterJoursFeries`, DELETE physique audité, aucune donnée préchargée, V4_2). Date : 2026-11-21. Hypothèse : H27. Question : QO-47 (non répondue, sans effet sur ce choix). Story : S3b (ex S3-17). Complète ADR-012 (génération de série), ADR-020 et ADR-022 (verrou praticien, conflit sur l'intervalle réel) ; s'appuie sur ADR-002 (multi-tenant) et ADR-006 (audit).

## Contexte
Une kiné ne travaille pas les jours fériés. Aujourd'hui `GenerateurSerie` place une séance à chaque jour demandé : une série lun/mer/ven de 10 séances tombe sur un férié et la kiné décale à la main (observé chez le concurrent : menu Ressources > Jours fériés, OC 3). Les jours fériés tunisiens, surtout les fêtes religieuses, se décident chaque année par annonce officielle : AUCUNE source fiable n'est disponible dans ce dépôt. Une date fausse préremplie par le code ferait sauter à tort des séances de patients réels : la règle de la story est donc « jamais de date fériée préremplie sans source ».

Une particularité du code actuel change l'analyse : il n'existe pas de `POST /rendez-vous` ; un rendez-vous isolé est une série de `nombre = 1` (S3-14, ADR-012). Un saut sans échappatoire empêcherait de poser volontairement une séance un jour férié (urgence, rattrapage).

## Options et décisions

### 1. Où vit la table
- (a) Dans `rendezvous` : le repository serait sous la règle R6 (`delete.*` interdit) et l'écran vit dans les paramètres du cabinet : rejeté.
- (b) Nouveau module `calendrier` : un module pour une table de deux colonnes : rejeté (« le plus ennuyeux »).
- **(c) Dans `cabinet` (retenu)** : c'est un paramètre du cabinet, comme la durée par défaut. `cabinet` ne dépend que de `commun` et `audit.service` (règle ArchUnit existante) : respecté. `rendezvous` lit par `cabinet.service` (dépendance déjà existante : `CabinetService`), jamais par le repository. R2 : l'exception de `cabinet` est une liste de CLASSES (pas un paquet) : la nouvelle entité DOIT porter `@TenantId`, et le portera. R6 ne couvre pas `cabinet.domain` : pas d'obstacle au DELETE.

### 2. Suppression : DELETE physique
Le reste du projet interdit le DELETE (historique légal, rendez-vous, PEC). Ici : aucune clé étrangère ne référence un jour férié ; aucune donnée de santé ; aucun effet rétroactif (les séries déjà générées ne gardent aucun lien) ; l'usage normal est la correction d'une erreur de saisie. Un « soft delete » (`actif`) imposerait un index unique partiel et un filtre dans chaque lecture pour conserver une ligne sans valeur. **Retenu : DELETE physique** (droit SQL `DELETE` accordé sur cette seule table), tracé par l'audit (`DELETE_JOUR_FERIE` avec date et libellé : l'historique est dans le journal, pas dans la table). Pas de UPDATE non plus : corriger un libellé = supprimer puis recréer (le droit `UPDATE` est refusé en SQL ; pas de `PUT`, pas de `version`).

### 3. Sens de « sauter » et nombre de séances (point à confirmer par le CEO)
- (a) On saute la date et on la perd : une série de 10 séances n'en crée que 9 (comme `SAUTER` pour un conflit).
- **(b) On saute la date et on continue jusqu'à `nombre` séances (retenu).** La série garde ses 10 séances, elle se termine simplement plus tard.
Raisons : la prescription et l'accord CNAM portent sur un nombre de séances (10 prescrites, 10 à faire) ; une série qui en perd une en silence fausse les compteurs de S4 (« à planifier ») et oblige à recréer la séance manquante ; la date du dernier rendez-vous n'a aucune valeur contractuelle. Différence assumée avec un conflit : un créneau occupé est un fait ponctuel que la kiné règle par une séance isolée, un férié est une règle du calendrier.
Garde-fou : la génération est bornée à 400 jours après `dateDebut` ; si `nombre` séances ne tiennent pas dans cet horizon (cas pathologique : tous les jours demandés sont fériés), 400 sur `joursSemaine` avec le code `TROP_DE_JOURS_FERIES`, rien n'est créé. Sans férié, 30 séances un seul jour par semaine tiennent en 204 jours : l'horizon n'a aucun effet sur le comportement actuel.

### 4. Un férié n'est ni un conflit ni une occurrence
Le saut a lieu DANS `GenerateurSerie` (fonction pure : un `Map<LocalDate, String>` de jours fériés en entrée, une liste des fériés effectivement sautés en sortie), AVANT la détection de conflits : une date fériée n'apparaît pas dans `occurrences`, ne compte pas dans `nombreConflits`, n'est pas dans `datesSautees` (qui reste « conflits sautés » : sens inchangé) et un rendez-vous déjà posé ce jour-là ne bloque pas la série. `REFUSER` et `SAUTER` ne concernent que les conflits, inchangés. Les fériés sautés sont renvoyés à part (`joursFeriesSautes` : date et libellé), seulement ceux compris entre `dateDebut` et la dernière occurrence ET tombant un jour demandé.
La comparaison se fait sur la date LOCALE du cabinet (le générateur boucle déjà sur des `LocalDate` puis convertit en instant) : aucune conversion de fuseau supplémentaire, donc aucun décalage de minuit.

### 5. Échappatoire : `sauterJoursFeries` (point à confirmer par le CEO)
`SerieRequest` gagne un booléen facultatif `sauterJoursFeries`, VRAI par défaut (le défaut est donc bien « on saute » : décision du CEO). Faux : les fériés sont ignorés pour cette série et une séance peut être posée un jour férié (rendez-vous isolé, rattrapage). Coût : un champ et une case à cocher dans le dialogue de série. Sans lui, la seule solution serait de supprimer le férié du tableau, créer la séance, puis ressaisir le férié : mauvaise.

### 6. Aucune date préremplie
La migration crée une table VIDE ; aucun chargeur de démonstration, aucun jeu d'essai du profil `demo` n'insère de jour férié (les séries de démonstration de S3 servent de base aux compteurs de S4 et S6a : un férié les décalerait). Un test garantit table vide après migration et pour un cabinet neuf. Un éventuel calendrier officiel (référentiel global, ADR-026) ne pourra être ajouté que sur source documentée ; hors périmètre.

### 7. Séances déjà posées sur un nouveau férié : aucune action automatique
Ajouter un férié ne modifie, n'annule ni ne déplace aucun rendez-vous (pas d'effet rétroactif, comme la durée par défaut). Signal seulement : l'agenda marque le jour férié ; l'écran de saisie affiche le nombre de séances actives déjà planifiées ce jour, calculé côté front par la lecture de l'agenda (pas de dépendance `cabinet` vers `rendezvous`, interdite par ArchUnit).

### 8. Droits et audit
Écriture : `CABINET_PARAMETRER` (kiné). Lecture : `AGENDA_LIRE` (la secrétaire voit les marques dans l'agenda et les sauts dans la simulation). Audit des écritures seulement (`CREATE_JOUR_FERIE`, `DELETE_JOUR_FERIE`, ressource `JOUR_FERIE`, sans patient) ; la lecture n'est pas auditée (comme `GET /cabinet/parametres`).

## Conséquences
- Une table, une entité, un service, un contrôleur, trois points d'API, une migration (`V4_2`), un paramètre dans la génération : pas de module nouveau, pas de règle ArchUnit nouvelle.
- Les séries d'un cabinet SANS férié sont strictement inchangées (preuve : tests existants de `GenerateurSerie` conservés, test de non-régression par oracle, voir le plan).
- Le dernier rendez-vous d'une série peut tomber plus tard qu'avant ; `serie_seances.nombre` et `date_debut` gardent leur sens (valeurs demandées).
- Un férié ajouté entre la simulation et la création n'est pas verrouillé : la création relit les fériés dans sa transaction ; une séance posée sur un férié créé simultanément est sans conséquence (signal visible dans l'agenda).
- Une saisie par année et à la main est un travail récurrent pour la kiné (fêtes mobiles) : dette D-S3b-1 (saisie multiple, copie d'une année à l'autre) à décider après retour de la sœur.
- Réversible : si la sœur préfère « garder N dates » (option 3a), seul le générateur change (une boucle) ; aucune migration.
