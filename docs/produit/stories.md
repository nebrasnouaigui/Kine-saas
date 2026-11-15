# User stories du MVP

Voir `PRD.md` (v0.4) pour le contexte, les hypothèses H1...H23 et le hors-MVP. Sources : fichiers de `docs/recherche/` (BK = besoins-kine, RG = reglementation, SY = synthese, CO = concurrents, QT = questions-terrain, FK = flux-kinepro). Les questions ouvertes sont numérotées QO-n dans `questions-ouvertes.md`. Dette de S1 : `dette-technique.md`.

Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (y compris des 3 fichiers « Freed » analysés par le CEO), [C] réponse du CEO « à confirmer par la sœur kiné » (source : CEO, 2026-11-15), [H] hypothèse à valider. RIEN de [O], [D] ou [C] n'est confirmé par la sœur kiné. Tous les exemples de ce document sont fictifs.

## Journal des changements

### v0.4 (2026-11-15) : réponses de terrain du CEO (à confirmer par la sœur kiné)

| Story | Changement | Pourquoi | Testabilité |
|---|---|---|---|
| S1 | Texte inchangé. Note : la sœur travaille seule, secrétaire non prioritaire (matrice H11 provisoire). | QO-17 [C] | Inchangée. |
| S2 | Champs : CIN OU passeport (chiffré) ; médecin prescripteur ou pathologie ; n° d'affiliation et qualité FACULTATIFS (patient hors CNAM). Critère 7 réécrit (CIN/passeport chiffrés ; affiliation chiffrée si présente) ; critères 11 à 14 ajoutés. | QO-15, QO-38 [C] | Critères 11 à 13 testables dès S2. Critère 14 (indicateur « fiche incomplète ») dépend d'une décision du CEO. Critères 8, 9 inchangés (valables seulement si une affiliation existe). |
| S3 | Durée de créneau par série ou par séance, durée par défaut paramétrable au cabinet ; conflit calculé sur la durée réelle ; série sans PEC possible. Critères 11 à 16 ajoutés. À faire vérifier par l'architecte (plan-S3). | QO-13, QO-38 [C] | Nouveaux critères testables. Critère 2 (conflit) et 10 (concurrence) à rejouer avec des durées différentes. |
| S4 | DÉBLOQUÉE : « Confirmée » = validation interne par le kiné, pas un accord CNAM. Critère 12 RÉÉCRIT (ne dépend plus d'un accord) ; critères 16 et 17 ajoutés (patient sans PEC ; DEPOSEE/REMBOURSEE non posés par S4). | QO-35, QO-38 [C] | Critère 12 devient TESTABLE (était conditionné). |
| S5 | PROPOSÉ HORS MVP, décision du CEO en attente. Texte inchangé. | Règle v0.3 : S7b Must => S5 sort | Aucune. |
| S6a | Tous les patients, avec ou sans CNAM ; critère 6 précisé ; critère 10 ajouté ; critère 1 en 11,5 DT. Critère 8 (mention du reçu) toujours provisoire. | QO-38, QO-8 [C] | Critères 6 et 10 testables. Critère 8 non testable en forme finale tant que QO-38 (reçu ou facture hors CNAM) reste ouverte. |
| S6b | TVA paramétrable, 7 % par défaut ; critère 9 ajouté (paramètre, taux mémorisé par facture). QO-30 retirée des questions bloquantes (reste : validation comptable avant mise en production). Toujours BLOQUÉE par QO-29 et QO-42. | QO-30 [C] | Critères 1 et 9 testables avec taux paramétré. Critères 2 à 4 (numérotation) toujours provisoires. |
| S7a | Impressions SECONDAIRES (critère 9 passe en « Could » de la story) ; critère 11 ajouté (factures liées à une PEC uniquement) ; « Déposée » = fichier remis sur clé USB (hypothèse). QO-26 retirée des bloquantes. | QO-26, QO-38 [C] | Critère 11 testable. Critère 9 sans impact sur la démo. |
| S7b | COULD -> MUST. QO-26 répondue (clé USB). Critères 8 et 9 ajoutés (interface ADR-019 ; fichier à copier sur clé). Toujours BLOQUÉE par QO-25, QO-27, QO-31, QO-32 et le fichier de référence QO-40. | QO-26 [C], ADR-019 | Critères 8 et 9 testables sans le fichier de référence ; critères 1, 2, 5 attendent QO-40. |

### v0.3 (2026-11-15) : correction du statut et décisions du CEO
Pourquoi : le dépôt ne contient que S1 (migration V1, paquets `commun`, `cabinet`, `utilisateur`, `audit`, `demo`, `onboarding`, front `core`, `auth`, `utilisateurs`, `audit`). Aucun code patient ni agenda.

| Élément | Changement | Pourquoi |
|---|---|---|
| Statut S2, S3 | « Implémentée » RETIRÉ. Elles sont « À faire / prête » (plans S2 et S3 v0.2 de l'architecte). | Constat sur le dépôt ; erreur de statut du PO en v0.2. |
| Amendement S2, impacts S3 | Ne sont plus des changements sur du code livré : critères à intégrer directement dans le développement. | S2 et S3 ne sont pas codées. |
| S3 | `praticien_id` NOT NULL ; critères 8 à 10 ajoutés. DÉCIDÉ (CEO). | ADR-020. |
| S4 | Critère 14 : responsable obligatoire (NOT NULL), défaut automatique. DÉCIDÉ. | Idem. |
| S1c | Droits complets du KINE pour un collaborateur ; rôle restreint reporté. Conditionnelle à QO-14 et QO-37. | Décision CEO. |
| S1 | AMENDEMENT : critères 8 et 9 (nom du patient dans le journal). DÉCIDÉ. | Décision CEO ; RG journal d'accès. |

### v0.2 (2026-11-15) : intégration du flux Kine PRO et du flux CNAM réel
Le cycle CNAM réel est Patient -> PEC (avec facture) -> Déclaration regroupant des factures -> fichier -> dépôt -> remboursement. S4 réécrite (code PEC, deux axes de statut) ; S6 scindée en S6a/S6b ; S7 scindée en S7a/S7b ; amendement S2 (affiliation par défaut) ; MVP = 8 stories (S7b hors compte).

### v0.1 (2026-11-15) : version initiale, 7 stories S1 à S7.

## Règles communes (critères implicites, testés dans chaque story concernée)
- Isolation par cabinet : un utilisateur ne voit jamais les données d'un autre cabinet.
- Tout texte affiché passe par une clé i18n ; FR livré, mise en page prête pour RTL.
- Toute lecture/écriture de donnée patient est écrite dans le journal d'audit (introduit en S1).
- Montants en millimes (entier) ; arrondi explicite documenté quand un montant est calculé.
- Aucune donnée réelle (patients, n° d'assuré, codes PEC, n° de facture, identifiant prestataire, contenu des fichiers Freed) dans le dépôt, les tests ou les démos.
- Le praticien est toujours renseigné (NOT NULL) sur séries, rendez-vous et PEC ; pour un cabinet à un seul kiné il est rempli automatiquement et aucun sélecteur n'est affiché. DÉCIDÉ.
- Un patient peut ne pas être à la CNAM [C, QO-38] : aucune story hors S4 et S7 ne suppose l'existence d'une PEC.

## Index

| # | Story | MoSCoW | Statut | Dépend de | Hypothèses | Sources |
|---|---|---|---|---|---|---|
| S1 | Connexion sécurisée, rôles, audit | Must | LIVRÉE (back et front) ; amendement v0.3 (critères 8-9) à faire ; dette : `dette-technique.md` | - | H8, H10, H11 | RG implications ; SY piste 1 ; QO-17 [C] |
| S1c | Comptes KINE multiples (droits complets) | Conditionnel, hors compte MVP | Droits DÉCIDÉS ; livraison conditionnelle à QO-14 et QO-37 | S1 | H5b, H20 | FK 2, FK 6 ; ADR-020 |
| S2 | Fiche patient + consentement | Must | À faire / prête (critères mis à jour v0.4) | S1 | H4, H8, H13 | BK dossier patient ; RG consentement ; FK 1 ; QO-15, QO-38 [C] |
| S3 | Agenda avec série de séances | Must | À faire / prête ; durée variable à faire vérifier par l'architecte | S2 | H5, H5b, H23 | BK agenda ; FK 2 ; QO-13, QO-38 [C] |
| S4 | PEC : autorisées / faites / restantes + statuts | Must | DÉBLOQUÉE (QO-35 répondue), prête après S3 | S3 | H1, H2, H3, H13, H14, H19 | BK prise en charge [S 2017] ; FK 3 ; QO-35 [C] |
| S5 | Séance : compte-rendu + bilan simple | Should, PROPOSÉ HORS MVP (décision du CEO en attente) | Prête après S3 si le CEO la garde | S3 | H6 | BK bilans ; SY piste 5 |
| S6a | Encaissement, reçu patient, caisse du jour | Must | Prête sous réserve (H7, QO-38 restante) | S3 (S4 pour la part CNAM) | H3, H7, H11, H12 | BK tarifs ; QT Q7 ; QO-38 [C] |
| S6b | Facture PEC numérotée (HT/TVA/TTC), impressions facture et mémoires de séances | Must | BLOQUÉE (QO-29, QO-42) ; TVA paramétrable 7 % | S4 | H3, H15, H17 | FK 3, FK 4 ; QT C3, C7 ; QO-30 [C] |
| S7a | Déclaration CNAM : regroupement de factures, alerte « à déclarer », suivi dépôt/remboursement ; impressions secondaires | Must | BLOQUÉE en attente de la sœur (palier minimal débloquable) | S6b | H2, H16, H18, H20 | FK 5 ; QT C5, C9 ; SY opportunité 2 ; QO-26 [C] |
| S7b | Générateur du fichier de déclaration (clé USB), derrière une interface ADR-019 | Must (depuis v0.4) | BLOQUÉE (fichier de référence QO-40, QO-25, QO-27, QO-31, QO-32) | S7a | H21, H22 | FK 6, FK 7 ; QT C5 ; QO-26 [C] |

Définition de « démontrable seule » : à la fin de la story, une personne peut réaliser le scénario de démo décrit, de l'écran jusqu'à la base, sans autre story non livrée que ses dépendances listées.

---

## S1. Connexion sécurisée, rôles et journal d'audit
Priorité : Must. Pourquoi : sans authentification, rôles et audit on ne peut pas manipuler de données de santé.
Sources : RG « Implications produit » (chiffrement, journal d'accès, rôles) ; SY piste 1 ; QO-17 [C]. Hypothèses : H8 (cadre légal), H10 (connexion confirmée [C]), H11 (rôle secrétaire, provisoire).
Statut : LIVRÉE (back et front). Critères 1 à 7 livrés ; critères 8 et 9 = amendement v0.3 à faire (voir « Impacts sur S1 »). Dette de la revue : `dette-technique.md`. La sœur travaillant seule, le rôle secrétaire est utile mais non prioritaire : aucun changement de code.

En tant que kiné, je veux me connecter à mon cabinet avec un compte sécurisé, créer un compte secrétaire aux droits limités, et consulter le journal d'accès, afin de protéger les dossiers de mes patients et de savoir qui a consulté quoi.

Tranche : table cabinet, utilisateur (rôle KINE ou SECRETAIRE), audit_log ; API login/logout, création d'utilisateur, consultation de l'audit ; écran connexion, écran utilisateurs, écran journal.

Critères d'acceptation :
1. Given un cabinet avec un compte kiné actif, When je saisis des identifiants valides, Then je suis connecté, une session à durée limitée est ouverte et l'événement LOGIN est dans le journal.
2. Given un compte existant, When je saisis un mauvais mot de passe 5 fois de suite, Then le compte est temporairement verrouillé et chaque échec est journalisé.
3. Given je suis connecté en kiné, When je crée un utilisateur avec le rôle SECRETAIRE, Then il peut se connecter et ne voit pas l'écran utilisateurs ni le journal d'audit.
4. Given un utilisateur du cabinet A, When il appelle l'API avec l'identifiant d'une ressource du cabinet B, Then il reçoit une réponse 404/403 et rien du cabinet B n'est divulgué.
5. Given une requête sans jeton valide ou avec session expirée, When elle atteint une API protégée, Then la réponse est 401 et l'écran redirige vers la connexion.
6. Given la base de données, When je consulte les mots de passe stockés, Then ils sont hachés (jamais en clair) et la connexion se fait en HTTPS uniquement. (Recette : PARTIEL, « HTTPS uniquement » à vérifier derrière Caddy, voir dette M-2.)
7. Given je suis kiné, When j'ouvre le journal d'audit, Then je vois pour chaque événement l'utilisateur, l'action, la ressource et l'horodatage, filtrables par date.

Critères ajoutés par l'AMENDEMENT v0.3 (DÉCIDÉ par le CEO ; testables dès que S2 existe, car il faut des patients) :
8. Given un événement d'audit lié à un patient (par exemple READ_PATIENT) et un utilisateur ayant la permission de lecture du journal (KINE), When j'ouvre le journal, Then la ligne affiche le nom et le prénom du patient en plus de l'action et de l'horodatage.
9. Given la table d'audit, When je la consulte en base, Then aucun nom de patient n'y est stocké (seul l'identifiant l'est) : le nom est résolu à la lecture ; Given un patient dont la fiche est modifiée, Then le journal affiche le nom courant ; Given un patient introuvable (archivé, hors cabinet), Then la ligne affiche un libellé neutre (« patient indisponible ») sans erreur.
10. Given un utilisateur SANS la permission de lecture du journal (SECRETAIRE), When il appelle l'API du journal, Then la réponse est 403 et aucun nom de patient n'est divulgué ; Given un kiné qui ouvre le journal, Then cette consultation est elle-même auditée.

Démo : je me connecte, je crée une secrétaire, je me connecte avec elle et je vérifie ses accès limités, puis je vois ces connexions dans le journal. (Après amendement : j'ouvre une fiche patient, puis je retrouve la ligne avec le nom du patient dans le journal.)

### S1c. Comptes KINE multiples (conditionnelle, hors compte MVP)
Statut : droits DÉCIDÉS (CEO) ; livraison CONDITIONNELLE à QO-14 (la sœur a-t-elle des associés ? Elle « travaille seule » [C, QO-17] : sens à confirmer) et QO-37 (prestataire par praticien). Ne pas coder avant les réponses. Sources : FK 2 ; FK 6 ; ADR-020. Hypothèses : H5b, H20.

En tant que kiné, je veux créer le compte d'un autre kiné de mon cabinet, afin que chaque praticien ait son agenda et ses PEC.

DÉCIDÉ : un kiné collaborateur a les droits COMPLETS du KINE (y compris gestion des utilisateurs et lecture du journal). Le rôle restreint est REPORTÉ.

Critères d'acceptation provisoires :
1. Given je suis kiné avec la permission de gestion des utilisateurs, When je crée un utilisateur de rôle KINE, Then il se connecte avec les mêmes droits que moi et apparaît dans la liste des praticiens.
2. Given un seul KINE actif dans le cabinet, When j'essaie de le désactiver, Then c'est refusé (le dernier KINE actif ne peut pas être désactivé).
3. Given un KINE désactivé qui a des rendez-vous futurs planifiés, When j'ouvre l'écran, Then le nombre de rendez-vous à réaffecter est affiché (réaffectation unitaire) ; son historique reste valide.
4. Given plusieurs KINE actifs, When je crée un rendez-vous sans préciser le praticien et que je suis KINE, Then le praticien par défaut est moi ; Given je suis secrétaire, Then le praticien est obligatoire.

---

## S2. Fiche patient et consentement
Priorité : Must. Pourquoi : socle de toutes les autres stories, et le consentement tracé est probablement exigé pour des données sensibles ; c'est aussi un différenciateur (aucun consentement visible chez Kine PRO [O FK 1]).
Sources : BK « Dossier patient » ; RG « Consentement du patient tracé » ; FK 1 ; QO-15 et QO-38 [C, CEO, à confirmer par la sœur]. Hypothèses : H4 (champs), H8 (forme du consentement), H13 (n° d'affiliation : où il vit, facultatif).
Statut : À FAIRE / PRÊTE (plan : `docs/architecture/plan-S2-patient-consentement.md` v0.2, à aligner sur les critères v0.4). Non implémentée.

En tant que secrétaire, je veux créer et retrouver une fiche patient avec son identité, ses coordonnées, sa pièce d'identité, son médecin prescripteur ou sa pathologie, et son consentement, afin d'avoir un dossier fiable dès la première visite, que le patient soit ou non inscrit à la CNAM.

En tant que patient, je veux que mon consentement au traitement de mes données soit enregistré, afin que ce cabinet ne conserve mes données de santé qu'avec mon accord.

Tranche : table patient (nom, prénom, date de naissance, téléphone, adresse facultative, type de pièce CIN ou PASSEPORT + numéro de pièce chiffré, médecin prescripteur et/ou pathologie, n° affiliation CNAM FACULTATIF, qualité assuré/ayant droit FACULTATIVE), consentement (date, version du texte, recueilli par) ; API CRUD + recherche ; écrans liste/recherche, formulaire, détail.

Critères d'acceptation :
1. Given je suis connectée en secrétaire, When je remplis nom, prénom, téléphone et enregistre, Then la fiche est créée dans mon cabinet et l'action CREATE_PATIENT est auditée.
2. Given des champs obligatoires manquants (nom, prénom, téléphone), When j'enregistre, Then l'enregistrement est refusé avec un message par champ, traduit via i18n.
3. Given 3 patients dont « Ben Salah », When je tape « ben sal » dans la recherche, Then seuls les patients correspondants apparaissent, insensible à la casse et aux accents.
4. Given une fiche sans consentement, When je l'ouvre, Then un bandeau signale « consentement non recueilli » ; When j'enregistre le consentement, Then la date, la version du texte et l'utilisateur sont stockés et le bandeau disparaît.
5. Given un numéro de pièce (CIN ou passeport) ou d'affiliation déjà présent dans le cabinet, When je crée un doublon, Then un avertissement propose d'ouvrir la fiche existante (sauf l'exception du critère 9).
6. Given une fiche ouverte, When je la consulte ou la modifie, Then un événement d'audit READ_PATIENT/UPDATE_PATIENT est journalisé.
7. (RÉÉCRIT v0.4) Given une fiche avec numéro de pièce (CIN ou passeport), When je consulte la base, Then ce numéro est chiffré au repos ; Given une fiche avec n° d'affiliation renseigné, Then celui-ci est aussi chiffré ; Given une fiche sans n° d'affiliation, Then la colonne est vide sans erreur [H8, à valider avec l'architecte].

Démo : créer un patient, enregistrer son consentement, le retrouver par recherche partielle.

### Amendement S2 (v0.2) : affiliation par défaut, facultative depuis v0.4
Décision [H13] : DUPLIQUER, ne pas déplacer. Le n° d'affiliation reste sur la fiche patient comme VALEUR PAR DÉFAUT (chiffrée, FACULTATIVE depuis v0.4) ; la PEC (S4) porte sa propre copie, qui fait foi pour la facturation et la déclaration [C, QO-15 : l'assurance CNAM n'est pas indispensable sur la fiche]. Qualité : la fiche garde « assuré / ayant droit », facultative ; la PEC a sa propre qualité (S4), les deux listes étant différentes chez Kine PRO [O] (QO-33).

Critères (testables sans nouvelle donnée) :
8. Given une fiche patient avec type « ayant droit » et n° d'affiliation renseigné, When j'ouvre la fiche, Then le libellé du champ indique « n° d'affiliation par défaut (repris dans les nouvelles PEC) ».
9. Given deux membres d'une même famille ayant droit du même assuré avec le même n° d'affiliation, When je crée le second, Then l'avertissement de doublon ne s'affiche pas pour l'affiliation quand le type est « ayant droit » (il reste affiché pour la pièce d'identité) [H : un n° d'assuré est partagé dans une famille ; à valider par la sœur, QO-32].
10. Given une fiche sans consentement, When je crée une PEC (S4), Then un avertissement non bloquant le rappelle (porté par S4-13).

Critères ajoutés en v0.4 :
11. Given un patient non inscrit à la CNAM, When je crée sa fiche sans n° d'affiliation ni qualité, Then la fiche est créée sans erreur et aucun avertissement CNAM n'apparaît [C, QO-38].
12. Given le formulaire, When je choisis le type de pièce « passeport » et saisis un numéro, Then la fiche est enregistrée ; Given aucun type ni numéro de pièce, Then l'enregistrement reste possible (voir critère 14) [C, QO-15].
13. Given une fiche, When j'indique un médecin prescripteur ou une pathologie (au moins l'un des deux), Then la valeur est enregistrée et affichée sur la fiche [C, QO-15].
14. (À DÉCIDER PAR LE CEO, proposition du PO) Given une fiche sans pièce d'identité ou sans prescripteur/pathologie, When j'ouvre la fiche, Then un indicateur non bloquant « fiche incomplète » liste les champs manquants. Alternative : rendre ces champs obligatoires à l'enregistrement. Raison de la proposition : l'objectif O3 (créer un patient et une série en moins de 2 min) ne supporte pas de blocage à la première visite.

Le tableau d'impact technique est en section « Impacts sur S1 à S3 ».

---

## S3. Agenda avec série de séances
Priorité : Must. Pourquoi : le quotidien du kiné est une série de séances rapprochées, l'agenda est l'écran de travail de lundi.
Sources : BK « Agenda » ; SY piste 3 ; FK 2 (champ « responsable ») ; ADR-020 ; QO-13 et QO-38 [C]. Hypothèses : H5 (revue), H5b (décidé : `praticien_id` NOT NULL), H23 (durée variable).
Statut : À FAIRE / PRÊTE (plan : `docs/architecture/plan-S3-agenda-series.md` v0.2). Non implémentée. À FAIRE VÉRIFIER par l'architecte : durée variable par série et par séance, et son effet sur la contrainte de non-chevauchement (ADR-012/020), qui doit se calculer sur l'intervalle réel (début, fin).

En tant que secrétaire, je veux planifier en une fois une série de séances pour un patient (par exemple 10 séances, 3 par semaine), avec la durée adaptée au patient ou à l'acte, et voir l'agenda du jour et de la semaine, afin de ne pas saisir chaque rendez-vous un par un.

Tranche : tables serie_seances (durée en minutes), rendez_vous (statut PLANIFIE, EFFECTUE, ABSENT, ANNULE ; début et durée propres) avec `praticien_id` OBLIGATOIRE (NOT NULL, clé étrangère vers un utilisateur KINE actif du cabinet) ; paramètre cabinet « durée de séance par défaut » ; API de création de série, liste par période, changement de statut et déplacement, `GET /praticiens` ; écran agenda jour/semaine, dialogue « nouvelle série », réglage de la durée par défaut. Une série peut être créée sans PEC (`pec_id` du rendez-vous nullable). DÉCIDÉ (CEO) : le praticien est rempli automatiquement pour un cabinet à un seul kiné.

Critères d'acceptation :
1. Given un patient existant, When je crée une série de 10 séances, 3 par semaine (lundi, mercredi, vendredi) à 09h00 de 30 min à partir du 2026-12-07, Then 10 rendez-vous sont créés aux bonnes dates et visibles dans l'agenda.
2. Given un créneau déjà occupé pour le même praticien, When la série le rencontre, Then la création signale le conflit, liste les dates concernées et ne crée rien tant que je ne les ai pas ajustées ou confirmées.
3. Given un rendez-vous planifié, When je le marque ABSENT ou ANNULE, Then il reste dans l'historique mais libère le créneau.
4. Given un rendez-vous, When je le déplace à une autre date/heure libre, Then seul ce rendez-vous change, la série reste intacte.
5. Given l'agenda de la semaine, When je l'affiche, Then je vois les rendez-vous groupés par jour avec le nom du patient et l'heure ; un lien ouvre la fiche patient.
6. Given un utilisateur d'un autre cabinet, When il consulte mon agenda, Then il ne voit aucun de mes rendez-vous.
7. Given l'application en mode RTL de test, When j'affiche l'agenda, Then la mise en page ne se casse pas (test visuel i18n).
8. Given un cabinet avec un seul kiné actif, When je crée une série sans préciser de praticien, Then la série et ses rendez-vous sont rattachés à ce kiné (praticien_id jamais vide), et aucun sélecteur de praticien n'est affiché. [DÉCIDÉ, ADR-020]
9. Given un cabinet avec plusieurs kinés actifs, When je crée une série sans praticien et que je suis secrétaire, Then la création est refusée avec un message sur le champ praticien ; Given je suis KINE, Then le praticien par défaut est moi. Given un praticien inexistant, désactivé ou d'un autre cabinet, Then la création est refusée (400). [DÉCIDÉ, ADR-020 ; ne s'applique qu'une fois S1c livrée]
10. Given deux rendez-vous de deux praticiens différents au même horaire, When je les crée, Then il n'y a pas de conflit ; Given deux rendez-vous du même praticien qui se chevauchent, Then le second est refusé même en cas de création simultanée (la base protège le créneau). [DÉCIDÉ, ADR-012/020]

Critères ajoutés en v0.4 (durée variable et série sans PEC) :
11. Given le paramètre cabinet « durée par défaut » réglé à 30 min, When je crée une série sans préciser de durée, Then chaque rendez-vous dure 30 min [C, QO-13].
12. Given une série créée avec une durée de 45 min, When j'ouvre ses rendez-vous, Then chacun dure 45 min ; Given je change ensuite la durée par défaut du cabinet à 20 min, Then les séries et rendez-vous existants ne changent pas.
13. Given un rendez-vous d'une série, When je modifie sa durée à 60 min, Then seule cette séance change (durée par séance), la série reste intacte, et le conflit est recalculé.
14. Given un rendez-vous 09h00-09h45 du même praticien, When je crée un rendez-vous à 09h30 de 30 min, Then c'est refusé ; When je le crée à 09h45, Then c'est accepté (le conflit se calcule sur la durée réelle, pas sur une durée fixe).
15. Given un patient SANS PEC, When je crée une série de 10 séances, Then la série est créée, les rendez-vous n'ont pas de PEC, et aucune alerte « séances restantes » ni compteur PEC n'est affiché [C, QO-38].
16. Given une durée nulle, négative ou supérieure à 8 heures (borne à confirmer), When je crée une série, Then la création est refusée avec un message par champ.

Démo : créer une série de 10 séances pour un patient, changer la durée d'une séance, déplacer l'une d'elles, puis créer une série pour un patient sans PEC.

---

## Impacts sur S1 à S3

S1 est livrée ; S2 et S3 ne sont pas codées. Les impacts sur S2 et S3 sont intégrés au développement (critères ci-dessus), sans migration corrective ; seul S1 a un impact sur du code existant.

| Story | Impact | Gravité | Pourquoi |
|---|---|---|---|
| S1 (amendement audit) | DÉCIDÉ. Critères 8 à 10 : le journal affiche le nom du patient, calculé à la lecture (port `NomsPatients` d'`audit`, implémenté par `patient`, ADR-006 amendement), jamais stocké ; lecture réservée à `AUDIT_LIRE`. Impact sur le code livré : (a) la réponse de l'API du journal et l'écran gagnent un champ calculé ; (b) `audit_log` INCHANGÉE ; (c) testable seulement quand S2 est livrée ; (d) contrat `openapi.yaml` du journal : champ ajouté, rétro-compatible ; (e) la consultation du journal est auditée. À faire AVANT ou AVEC S2 : voir `dette-technique.md`. | Faible à moyenne | Décision CEO ; RG « journal d'accès ». |
| S1c | Droits complets du KINE pour un collaborateur ; `RoleCreable` étendu à KINE, garde-fou du dernier KINE actif, MFA obligatoire (S1b). Conditionnelle à QO-14 et QO-37. | Moyenne, seulement si multi-praticiens | FK 2 ; H20 ; ADR-020. |
| S2 | Critère 5 assoupli pour les ayants droit ; v0.4 : affiliation et qualité facultatives, CIN OU passeport, prescripteur ou pathologie (critères 11 à 14). | Faible | n° d'assuré partagé [D] ; QO-15, QO-38 [C]. |
| S3 | `praticien_id` NOT NULL (décidé) ; v0.4 : durée par série et par séance, durée par défaut au cabinet, conflit calculé sur l'intervalle réel, `pec_id` nullable (critères 11 à 16). | Moyenne (contrainte d'exclusion et modèle de durée) | QO-13 [C] ; ADR-012/020. |
| TVA (S6b) | v0.4 : le taux de TVA devient un paramètre cabinet, 7 % par défaut, REMPLAÇANT la règle « jamais de valeur par défaut dans le code ». À signaler à l'architecte : ADR-017 (non modifiée par le PO) à réviser (valeur par défaut à la création du cabinet, taux mémorisé par facture). | Faible (S6b non codée) | QO-30 [C]. |

### Impacts techniques sur `docs/architecture/plan-S2-patient-consentement.md` (à traiter par l'architecte, document non modifié)
1. Section 1 (migration) : `numero_affiliation_chiffre` et `affiliation_bidx` restent sur `patient` (valeur par défaut), NULLABLES. La PEC (S4) réutilise `AesGcmConverter` et `BlindIndex` : composant partagé hors du paquet `patient`.
2. Section 2 « Doublon » : la règle `affiliation_bidx` ne doit plus bloquer ni avertir pour `type_assure = AYANT_DROIT` (S2-9) ; elle ne s'applique pas si l'affiliation est vide.
3. Section 2 : `PatientResumeLecture` expose affiliation par défaut et type d'assuré à un futur `pec`, sans exposer l'entité.
4. Section 8 (risques) : « autorité de l'affiliation = PEC ; si la sœur confirme qu'il n'y a jamais de n° patient (QO-32), la colonne patient devient dépréciée sans migration destructive ».
5. Champs Kine PRO non repris : photo, étiquettes, fonction, notes internes [O FK 1].
6. Le port `NomsPatients` est implémenté par `patient` : à fournir dans S2 pour que S1-8 à S1-10 soient testables, avec le repli « patient indisponible ».
7. (v0.4) Type de pièce CIN ou PASSEPORT + numéro chiffré (avec index aveugle si l'on garde l'avertissement de doublon) ; `type_assure` et affiliation facultatifs ; prescripteur et/ou pathologie ; ajouter un contrôle « au moins un des deux » seulement si le CEO rend ces champs obligatoires (S2-14).

### Impacts techniques sur `docs/architecture/plan-S3-agenda-series.md` (à vérifier par l'architecte, document non modifié)
1. Durée : `serie_seances.duree_minutes` et `rendez_vous` avec début ET fin (ou début + durée) propres, pour permettre une durée par séance.
2. Contrainte de non-chevauchement (ADR-012/020) : doit utiliser l'intervalle réel du rendez-vous (exclusion sur plage par praticien) ; vérifier que la version actuelle ne suppose pas un pas fixe de 30 min.
3. Paramètre cabinet « durée par défaut » (valeur initiale à la création du cabinet) ; changer ce paramètre ne modifie pas l'existant (S3-12).
4. `rendez_vous.pec_id` nullable dès S3 si possible (série sans PEC, S3-15), même si S4 ajoute la contrainte de rattachement.

---

## S4. PEC (prise en charge CNAM) : autorisées, faites, restantes
Priorité : Must. Pourquoi : c'est le cœur du problème CNAM (séance hors accord = perte sèche, médecin contrôleur qui réduit) ET le contenant dont dépendent la facture et la déclaration (S6b, S7a).
Sources : BK « Prise en charge CNAM » [S 2017] et « Tarifs » ; FK 3 (champs et statuts de la PEC [O]) et FK 8 ; QO-35 et QO-38 [C, CEO, à confirmer par la sœur]. Hypothèses : H1, H2, H3, H13, H14, H19.
Statut : DÉBLOQUÉE (QO-35 répondue le 2026-11-15) ; prête après S3. Ne concerne que les patients AVEC une PEC ; un patient hors CNAM n'a ni PEC ni compteur.

### Décisions de modélisation (v0.2, mises à jour v0.4)
- Compteur « restantes » : il suit la PEC [H19]. L'entité « prestation » de Kine PRO n'est PAS créée au MVP : la série de séances (S3) joue le rôle de « programmé », le rendez-vous rattaché à la PEC celui de « affecté », et EFFECTUE celui de « réalisé » [D, QO-34].
- Trois statuts DISTINCTS sur la PEC [H14, v0.4 : QO-35 répondue] :
  (A) accord CNAM : EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE [S 2017] ;
  (B1) suivi interne : BROUILLON, CONFIRMEE. CONFIRMEE = validation interne par le kiné, PAS un accord CNAM [C] ;
  (B2) cycle CNAM : DEPOSEE, REMBOURSEE, posés par S7a (déclaration déposée, remboursement), jamais par S4.
  Les deux axes (suivi interne, cycle CNAM) restent séparés dans le modèle ; l'alternative « Confirmée = accord reçu » est ÉCARTÉE.
- Une PEC est rattachée à un patient et à un responsable (praticien), OBLIGATOIRE (`responsable_id` NOT NULL), rempli automatiquement pour un cabinet à un seul kiné [H5b, DÉCIDÉ].

Tranche : table prise_en_charge (patient, responsable_id NOT NULL, code = bureau_cnam + année + n° d'ordre unique par cabinet, qualité ASSURE/CONJOINT/AUTRE [H, QO-33], n° d'affiliation racine + clé chiffrés avec index aveugle, nom de l'assuré si différent du patient, séances prescrites, séances autorisées, statut_accord, statut_suivi (BROUILLON/CONFIRMEE), statut_cycle (vide, puis DEPOSEE/REMBOURSEE posés par S7a), tarif CNAM par séance en millimes, fréquence indicative, référence ordonnance) ; rendez_vous.pec_id (nullable) ; compteurs calculés ; première et dernière séance calculées [D] ; API ; écran PEC dans la fiche patient et pastille dans l'agenda.

Critères d'acceptation :
1. Given un patient, When je crée une PEC de code « 99/2026/0001 » (fictif) avec 10 séances prescrites, statut_accord EN_ATTENTE, tarif CNAM 11,500 DT, Then elle est enregistrée avec statut de suivi BROUILLON, 0 autorisée, 0 faite et l'écran affiche « accord en attente ».
2. Given une PEC EN_ATTENTE, When j'enregistre l'accord avec 8 séances autorisées (le contrôleur a réduit 10 à 8), Then statut_accord passe à REDUITE, autorisées = 8, restantes = 8 et l'historique conserve la valeur prescrite 10.
3. Given 8 autorisées et 3 rendez-vous marqués EFFECTUE rattachés à cette PEC, When j'ouvre le dossier, Then faites = 3 et restantes = 5 (restantes = autorisées - faites).
4. Given 8 autorisées, 3 EFFECTUE et 4 PLANIFIE rattachés à la PEC, When j'ouvre le dossier, Then j'affiche faites 3, planifiées 4, restantes 5 et « à planifier » 1.
5. Given restantes <= 2, When j'ouvre l'agenda ou la fiche, Then une alerte « 2 séances restantes » est visible.
6. Given restantes = 0, When je marque une 9e séance EFFECTUE, Then l'application demande une confirmation explicite « hors accord » ; si je confirme, la séance est marquée HORS_ACCORD et exclue du montant dû par la CNAM.
7. Given une séance commencée alors que l'accord est EN_ATTENTE, When je la marque EFFECTUE, Then elle est comptée mais signalée « sans accord » (l'accord arrive souvent en retard [S 2017]).
8. Given un rendez-vous marqué EFFECTUE puis corrigé en ABSENT, When j'enregistre, Then les compteurs se recalculent et la modification est auditée.
9. Given deux PEC d'un même patient avec des n° d'affiliation différents, When j'affiche la fiche, Then chacune a ses propres compteurs et son propre n° sans mélange.
10. Given un patient avec n° d'affiliation par défaut et type « ayant droit », When je crée une PEC, Then le n° et la qualité sont pré-remplis mais modifiables, la valeur est enregistrée chiffrée sur la PEC et la fiche patient n'est pas modifiée ; Given un patient SANS affiliation par défaut, Then les champs sont vides et à saisir sur la PEC.
11. Given une PEC existante au code « 99/2026/0001 », When je crée une autre PEC avec le même bureau, année et n° d'ordre dans le même cabinet, Then la création est refusée avec un message par champ.
12. (RÉÉCRIT v0.4, TESTABLE) Given une PEC BROUILLON complète (code, n° d'assuré, séances prescrites > 0, tarif), When je la confirme, Then le statut de suivi = CONFIRMEE, le statut d'accord est INCHANGÉ (confirmer n'est pas un accord CNAM), le cycle CNAM reste vide, et la modification ultérieure des séances autorisées ou du tarif demande une réouverture auditée. Proposition du PO soumise au CEO : la confirmation n'exige PAS un accord reçu ; l'ancien prérequis « autorisées > 0 » est retiré.
13. Given un patient sans consentement, When je crée une PEC, Then un avertissement non bloquant « consentement non recueilli » est affiché avec un lien vers la fiche.
14. Given un cabinet avec un seul kiné, When je crée une PEC, Then le responsable est ce kiné sans saisie (responsable_id jamais vide) ; Given plusieurs kinés, Then le responsable est un champ obligatoire pour une secrétaire et vaut le kiné connecté par défaut pour un KINE [H5b, DÉCIDÉ].
15. Given la lecture ou la modification d'une PEC, When elle a lieu, Then elle est auditée (n° d'assuré chiffré au repos, jamais dans les logs).

Critères ajoutés en v0.4 :
16. Given un patient sans PEC (hors CNAM) [C, QO-38], When j'ouvre sa fiche et son agenda, Then aucun compteur ni alerte PEC n'apparaît, aucune erreur, et l'action « Créer une PEC » reste disponible.
17. Given une PEC CONFIRMEE, When j'essaie depuis S4 de la passer à DEPOSEE ou REMBOURSEE, Then c'est impossible : ces états ne sont posés que par la déclaration (S7a) [C, QO-35 : axes séparés].

Démo : créer une PEC, enregistrer un accord réduit, marquer des séances faites, voir l'alerte puis la confirmation de dépassement, confirmer la PEC (validation interne), constater que l'accord n'a pas changé.

Questions bloquantes pour cette story : AUCUNE (QO-35 répondue). Non bloquantes mais à confirmer : QO-32 (n° d'assuré, clé), QO-33 (listes de qualité), QO-34 (PEC vs prestation), et la confirmation par la sœur du sens de « Confirmée » [C].

---

## S5. Séance : compte-rendu et bilan simple
Priorité : Should. STATUT : PROPOSÉ HORS MVP, DÉCISION DU CEO EN ATTENTE (règle v0.3 : S7b Must => S5 sort pour tenir 8 stories). Le texte ci-dessous est conservé tel quel, sans changement de contenu, au cas où le CEO la garde.
Pourquoi : attendu cliniquement d'un dossier de kiné, mais ne conditionne pas la valeur CNAM/trésorerie.
Sources : BK « Bilans », « Séances » ; SY piste 5 ; CO « dossier patient avec bilans » ; FK 2. Hypothèses : H6 (EVA + notes suffisent, à confirmer Q4).
Statut technique : prête (après S3) si elle reste.

En tant que kiné, je veux noter à chaque séance effectuée une douleur EVA et un compte-rendu libre, et un bilan initial et final, afin de suivre l'évolution du patient et de justifier les séances.

Tranche : table compte_rendu_seance (rendez-vous, EVA 0 à 10, notes, techniques en texte libre), bilan (patient/prise en charge, type INITIAL/FINAL, EVA, notes) ; API ; écrans compte-rendu depuis l'agenda et onglet évolution sur la fiche patient.

Critères d'acceptation :
1. Given un rendez-vous EFFECTUE, When je saisis EVA 6 et une note, Then le compte-rendu est lié au rendez-vous et affiché dans la fiche patient.
2. Given une valeur EVA 11 ou -1, When j'enregistre, Then la saisie est refusée (plage 0 à 10).
3. Given un bilan initial EVA 8 et un bilan final EVA 3, When j'ouvre l'évolution, Then j'affiche les deux valeurs et l'écart de -5.
4. Given je suis secrétaire, When j'ouvre un compte-rendu ou un bilan, Then l'accès est refusé (donnée clinique réservée au kiné) [H11, à confirmer].
5. Given un compte-rendu consulté ou modifié, When l'action a lieu, Then elle est auditée.
6. Given un rendez-vous non EFFECTUE, When j'essaie d'y ajouter un compte-rendu, Then c'est refusé avec un message clair.

Démo : renseigner un bilan initial, trois comptes-rendus, un bilan final, voir la courbe ou le tableau d'évolution.

---

## S6a. Encaissement, reçu patient et caisse du jour
Priorité : Must. Pourquoi : le reste à charge (~15 DT) est encaissé en espèces à chaque séance, ou la totalité pour un patient hors CNAM ; le kiné doit remettre un reçu et connaître sa caisse.
Sources : BK « Tarifs », « Facturation » ; SY piste 6 ; QT Q7 ; FK 2 (reste à payer, règlements, montant non payé [O]) ; QO-38 et QO-8 [C, CEO, à confirmer par la sœur]. Hypothèses : H3, H7 (le reçu est le justificatif de la part patient ; la facture CNAM est S6b), H11, H12.
Statut : prête, sous réserve H7. Concerne TOUS les patients, avec ou sans CNAM [C, QO-38]. Reste ouvert (QO-38) : reçu ou facture pour un patient hors CNAM, avec ou sans TVA ; il ne change que le critère 8 (mention du reçu).

En tant que secrétaire, je veux enregistrer le paiement du patient pour une séance effectuée et lui remettre un reçu, afin que le reste à charge (ou le prix complet s'il n'est pas à la CNAM) soit tracé et que la caisse du jour soit juste.

En tant que patient, je veux recevoir un reçu de ce que j'ai payé, afin d'avoir une preuve de mon paiement.

Tranche : tables paiement_patient (rendez-vous, montant, mode ESPECES/CHEQUE/VIREMENT, date), calcul du reste à charge = tarif séance - part CNAM (part CNAM = 0 sans PEC) ; numérotation de reçus ; API ; écrans encaissement depuis l'agenda, reçu PDF imprimable, caisse du jour.

Critères d'acceptation :
1. Given une séance EFFECTUE d'un patient avec PEC, tarif séance 26,500 DT et part CNAM 11,500 DT (valeurs fictives ; tarif CNAM observé 11,5 DT TTC [QO-8]), When j'ouvre l'encaissement, Then le reste à charge proposé est 15,000 DT.
2. Given un reste à charge de 15 DT, When j'enregistre 15 DT en espèces, Then un paiement est créé, un reçu numéroté séquentiellement est généré en PDF avec nom du patient, date, montant et mode, et le solde de la séance est 0.
3. Given un paiement partiel de 10 DT, When j'enregistre, Then le solde restant de 5 DT apparaît dans la liste « impayés patients ».
4. Given plusieurs paiements du jour (espèces et chèque), When j'ouvre la caisse du jour, Then je vois le total par mode de paiement et le total général de la date sélectionnée.
5. Given un paiement saisi par erreur, When je l'annule, Then il n'est pas supprimé : une écriture d'annulation est créée, le reçu est marqué annulé et l'action est auditée.
6. (PRÉCISÉ v0.4) Given un patient sans PEC (hors CNAM) et une séance EFFECTUE de 26,500 DT, When j'ouvre l'encaissement, Then le reste à charge est égal au tarif complet (26,500 DT), aucune part CNAM n'est affichée, et le paiement intégral de 26,500 DT solde la séance [C, QO-38].
7. Given je suis secrétaire, When j'ouvre la caisse, Then j'ai accès à l'encaissement selon le rôle [H11, provisoire] ; les bilans cliniques restent inaccessibles.
8. Given le reçu PDF, When je l'ouvre, Then il affiche la mention « Reçu de paiement, ne tient pas lieu de facture » [PROVISOIRE : peut changer selon QO-38 (reçu ou facture hors CNAM) ; non testable en forme finale tant que QO-38 est ouverte].
9. Given un patient dont la PEC a un montant non payé, When j'ouvre sa fiche, Then j'affiche le montant total non payé (équivalent du compteur « montant non payé » de Kine PRO [O FK 1]).
10. (AJOUTÉ v0.4) Given un patient sans PEC et sans tarif préenregistré, When j'ouvre l'encaissement d'une séance, Then le montant est saisi (modifiable) et enregistré ; le tarif d'un patient hors CNAM est inconnu [QO-8, H3].

Démo : encaisser deux séances (une avec PEC, une hors CNAM), imprimer un reçu, annuler une erreur, lire la caisse du jour.

---

## S6b. Facture PEC numérotée (HT/TVA/TTC), impressions facture et mémoires de séances
Priorité : Must. Pourquoi : la facture est portée par la PEC et sans elle on ne peut pas déclarer à la CNAM (S7a) ni générer le fichier (S7b) ; l'impression de la facture et du mémoire de séances est le minimum attendu par parité avec Kine PRO.
Sources : FK 3 ; FK 4 (TVA 7 % incluse [D]) ; QT C3, C7 ; QO-30 [C, CEO, à confirmer par la sœur et validation comptable]. Hypothèses : H3, H15 (TVA 7 % confirmée par le CEO), H17.
Statut : BLOQUÉE EN ATTENTE DE LA SŒUR (QO-29 numérotation, QO-42 contenu de la facture). Critères PROVISOIRES. La facture ne concerne que les PEC : un patient hors CNAM n'a pas de facture S6b.

### TVA (v0.4, QO-30 RÉPONDUE le 2026-11-15, source : CEO, à confirmer par la sœur kiné)
- TVA 7 % incluse dans le tarif TTC (11,5 DT), confirmée par le CEO, recoupée par le calcul sur 3 fichiers de déclaration et des captures. Source publique tunisienne toujours introuvable [FK 4].
- Le taux est un PARAMÈTRE du cabinet, 7 % par défaut. Cette règle REMPLACE « jamais de valeur par défaut dans le code ». Impact ADR-017 à signaler à l'architecte (ADR non modifiée).
- Validation par un comptable À FAIRE AVANT LA MISE EN PRODUCTION (avant la première vraie facture) : ce n'est plus un prérequis de développement, c'est un gate de mise en production.

### Questions bloquantes (à lever avant tout code de la facture numérotée)
- QO-29 Numérotation : numérotation SANS TROU obligatoire ? Une facture 002 absente d'une déclaration a été observée [D] : cause ? Que fait-on d'une facture annulée ? Validation par un comptable.
- QO-42 Contenu : la facture CNAM porte-t-elle seulement la part CNAM (séances x 11,5 DT) ou le total payé (part CNAM + part patient) ?
- QO-34 Origine : à quel moment la sœur génère-t-elle la facture (à la confirmation, à la dernière séance, à la demande) ? Moins critique : le MVP la génère à la demande depuis une PEC CONFIRMEE.
- QO-8 (reste) : tarif conventionné vs non conventionné (le tarif 11,5 TTC est observé).
Retirée des bloquantes : QO-30 (TVA, répondue). QO-38 ne concerne plus S6b (pas de facture hors PEC) : il reste ouvert pour le reçu de S6a.

### Palier livrable
1. D'abord, sans numérotation légale : impression du MÉMOIRE DE SÉANCES d'une PEC (liste datée des séances EFFECTUE rattachées). Démontrable seul. (Secondaire depuis que le dépôt se fait par fichier [C, QO-26].)
2. Ensuite : facture numérotée avec HT/TVA/TTC (après QO-29 et QO-42), avec TVA paramétrée à 7 % par défaut.

Tranche (provisoire) : table facture (pec_id, numéro annuel, date, taux_tva appliqué, montant_ttc, montant_ht, montant_tva, statut GENEREE/ANNULEE) ; compteur de numéros par cabinet et par année, alloué en transaction ; paramètre cabinet `taux_tva` (7 % par défaut) ; API ; écrans « générer facture », aperçu, impressions facture et mémoire de séances (PDF).

Critères d'acceptation PROVISOIRES :
1. Given une PEC CONFIRMEE avec 10 séances EFFECTUE à 11,500 DT TTC et un taux de TVA du cabinet à 7 %, When je génère la facture, Then le numéro suit le dernier numéro de l'année du cabinet (ex. fictif 2026/0001), le TTC est 115,000 DT, le HT 107,477 DT et la TVA 7,523 DT (HT = TTC / (1 + taux) arrondi au millime ; TVA = TTC - HT ; calcul sur le total de la facture) [H15]. TESTABLE dès maintenant pour le calcul.
2. Given une facture déjà générée pour une PEC, When je demande à nouveau la génération, Then aucun nouveau numéro n'est consommé et la facture existante s'ouvre.
3. Given un numéro 2026/0001 attribué, When je génère la facture suivante de l'année, Then elle reçoit 2026/0002 sans trou, même si deux utilisateurs génèrent en parallèle [H17].
4. Given une facture générée à tort, When je l'annule, Then son numéro reste utilisé (statut ANNULEE, motif et auteur tracés) et n'est jamais réattribué ; la PEC peut recevoir une nouvelle facture avec un nouveau numéro [H17, à valider avec un comptable].
5. Given une PEC avec des séances HORS_ACCORD, When je génère la facture, Then ces séances sont exclues du montant et listées à part « non facturables ».
6. Given une PEC, When je demande « Imprimer mémoires de séances », Then le PDF liste les dates des séances EFFECTUE, le nombre, la première et la dernière séance, la fréquence et le patient.
7. Given une facture, When l'ouvre le kiné, Then l'accès est audité ; la secrétaire n'y a pas accès [H11].
8. Given une année qui change, When je génère la première facture de janvier, Then la numérotation repart à 0001 pour la nouvelle année [D FK 3].
9. (AJOUTÉ v0.4) Given un cabinet nouvellement créé, When j'ouvre ses paramètres, Then le taux de TVA vaut 7 % ; Given j'ai généré une facture à 7 % puis je règle le taux à 0 %, When je génère une nouvelle facture de 115,000 DT TTC, Then son HT vaut 115,000 DT et sa TVA 0 DT, et la première facture conserve son taux de 7 % (taux mémorisé par facture) ; Given un taux négatif ou supérieur à 100 %, Then le réglage est refusé.

Démo (quand débloquée) : confirmer une PEC de 10 séances faites, générer la facture à 7 %, changer le taux dans les paramètres et constater que les factures émises ne changent pas.

---

## S7a. Déclaration CNAM : regroupement de factures, alerte « à déclarer », suivi dépôt/remboursement
Priorité : Must. Pourquoi : le dépôt des factures en lots à la CNAM et le remboursement tardif sont la douleur n°1 sourcée ; la déclaration est l'entrée de S7b (fichier).
Sources : FK 5 ; FK 6 ; BK « Paiement CNAM » [S 2017, S 2026] ; SY opportunité 2 ; QO-26 [C, CEO, à confirmer par la sœur]. Hypothèses : H2, H16, H18, H20.
Statut : BLOQUÉE EN ATTENTE DES RÉPONSES DE LA SŒUR, avec un palier minimal débloquable. Critères PROVISOIRES. Une déclaration ne reprend QUE des factures liées à une PEC [C, QO-38].
Changement v0.4 : la sœur dépose sur clé USB un fichier Freed, pas de papier [C, QO-26]. Les impressions de la déclaration, des factures et des mémoires de séances deviennent SECONDAIRES (critère 9 : « Could » de la story). Le fichier est livré par S7b (Must).

### Questions bloquantes (règles de regroupement et de dépôt)
- QO-31 Bureau : regroupement par bureau de dépôt, par bureau d'assuré, ou sans règle ? [D]
- QO-37 Prestataire : un identifiant par praticien ? (déclenche aussi S1c ; peu probable, la sœur travaille seule [C])
- QO-43 Regroupement : qui décide du lot (par mois, par nombre de factures, par date de dépôt) ?
- QO-28 Délai légal de dépôt : valeur du seuil d'alerte par défaut.
- QO-36 Rejet : motifs, circuit de correction, nouvelle facture ou même numéro ?
Retirées des bloquantes (v0.4) : QO-26 (dépôt = clé USB avec fichiers Freed [C], une solution en ligne E-CNAM est à confirmer, non bloquant) ; QO-35 (« Confirmée » = validation interne [C]). Reste en hypothèse [H, FK 5] : déposer une déclaration passe ses PEC à DEPOSEE ; « Terminée » = toutes remboursées.

### Palier minimal débloquable sans réponses
Une déclaration = regroupement MANUEL de factures confirmées choisies par le kiné, avec totaux et statuts ; l'alerte « à déclarer » utilise un seuil configurable (défaut à fixer, pas de valeur légale affirmée) ; aucune règle automatique de regroupement. Dépend de S6b (factures), donc S7a n'est livrable qu'après S6b. Les impressions sont facultatives dans ce palier.

Tranche (provisoire) : table declaration (code DEC/mois/année/n°, praticien_id NOT NULL, bureau_depot, statut BROUILLON/CONFIRMEE/DEPOSEE/TERMINEE, date_depot) ; declaration_facture ; pec.statut_cycle passe à DEPOSEE puis REMBOURSEE, pec.date_remboursement et montant reçu (axe cycle CNAM, séparé du suivi interne Brouillon/Confirmée) ; paramètres cabinet : bureau_depot, seuil d'alerte « à déclarer » ; API ; écrans « à déclarer », déclarations, détail ; impressions en second.

Critères d'acceptation PROVISOIRES :
1. Given trois PEC CONFIRMEE avec une facture chacune de 115,000 DT TTC (HT 107,477, TVA 7,523), When je crée une déclaration et y ajoute ces trois factures, Then le résumé affiche TTC 345,000, HT 322,431 et TVA 22,569 (somme des lignes, sans recalcul global) et le statut est BROUILLON.
2. Given une facture déjà incluse dans une déclaration, When je crée une seconde déclaration, Then cette facture n'est plus proposée (pas de double déclaration).
3. Given une déclaration BROUILLON, When je la confirme, Then ses factures et PEC ne sont plus modifiables et le code DEC/mois/année/n° est attribué.
4. Given une déclaration CONFIRMEE, When je saisis la date de dépôt (fichier remis sur clé USB [C, hypothèse]), Then son statut passe à DEPOSEE et ses PEC passent à statut_cycle DEPOSEE ; le suivi interne (CONFIRMEE) est inchangé [H FK 5].
5. Given une PEC DEPOSEE, When je saisis la date de remboursement et le montant reçu égal au montant facturé, Then la PEC passe à REMBOURSEE ; Given toutes les PEC d'une déclaration REMBOURSEE, Then la déclaration passe à TERMINEE [H].
6. Given un remboursement partiel (par exemple 100 DT reçus sur 115), When je l'enregistre, Then l'écart de 15 DT est visible et la PEC reste DEPOSEE avec un indicateur « partiel » [H, QO-36].
7. Given des PEC CONFIRMEE avec facture non déclarée dont la dernière séance date de plus de N jours (N configurable), When j'ouvre l'écran « à déclarer », Then elles sont listées avec l'ancienneté et un indicateur d'alerte ; aucune échéance légale n'est affichée tant que QO-28 n'est pas levée.
8. Given des déclarations DEPOSEE depuis plus de 30 jours (seuil configurable, délai de paiement 1 mois [S 2017]), When j'ouvre le tableau des paiements en attente, Then elles sont signalées « en retard » avec le nombre de jours et le total dû par la CNAM par ancienneté.
9. (SECONDAIRE v0.4, Could) Given une déclaration, When je demande « Imprimer la déclaration », « Imprimer les factures » ou « Imprimer les mémoires de séances », Then chaque PDF regroupe toutes ses factures (réutilise S6b).
10. Given la création, la confirmation ou la consultation d'une déclaration, When elle a lieu, Then elle est auditée et l'accès est réservé au kiné.
11. (AJOUTÉ v0.4) Given un patient hors CNAM dont des séances sont payées (reçu S6a) et des patients avec PEC et facture, When j'ouvre « à déclarer » et la sélection de factures d'une déclaration, Then seules les factures liées à une PEC apparaissent ; aucun reçu ni paiement hors CNAM n'est jamais proposé [C, QO-38].

Démo (quand débloquée) : créer une déclaration de trois factures, la confirmer, la marquer déposée puis en retard, enregistrer un remboursement ; (secondaire) l'imprimer.

---

## S7b. Générateur du fichier de déclaration (clé USB)
Priorité : MUST (depuis v0.4 ; était Could conditionnelle). Pourquoi : la sœur dépose sur une clé USB les fichiers Freed et rien d'autre, pas de papier [C, QO-26] ; sans fichier généré, l'appli ne remplace pas son outil actuel (H1, O1).
Sources : FK 6 (structure du fichier [O/D]) ; FK 7 (aucune spécification publique [S absence]) ; QT C5 ; QO-26 [C, CEO, à confirmer par la sœur]. Hypothèses : H21 (format non confirmé comme officiel CNAM), H22 (dépôt en ligne E-CNAM, à confirmer).
Statut : BLOQUÉE (pas de code avant le fichier de référence), mais PRIORITAIRE : à débloquer en parallèle de S4 à S7a. Aucun nom de fonction « compatible CNAM » dans l'interface tant que QO-25 et QO-40 ne sont pas levées. Le format est ISOLÉ derrière une interface (ADR-019) : un autre format ou un dépôt en ligne se branchent sans toucher S7a.

### Questions bloquantes
- QO-25 Acceptation : le format est-il accepté tel quel par la CNAM ou propre à l'éditeur ?
- QO-40 Fichier de référence : un exemple dont toutes les valeurs sont bidon, ou la liste exacte des champs (positions, longueurs, facultatifs). Piste : version anonymisée de l'un des fichiers du CEO, ses données réelles ne devant jamais entrer dans le dépôt.
- QO-27 Champs inexpliqués : code constant « 71 », champ « 01 », doublon de HT, unité du total d'en-tête (centimes ou millimes : les analyses divergent [D]).
- QO-31 Bureau d'en-tête (dépôt) et de ligne (assuré).
- QO-32 Composition du n° d'assuré à 12 chiffres par rapport à racine + clé.
Retirée des bloquantes (v0.4) : QO-26 (dépôt = clé USB [C]). Reste, non bloquant : une solution en ligne E-CNAM (version juillet 2026) est-elle proposée ? (justifie l'interface ADR-019.)

### Ce qui est déjà déduit [D] et pourra servir de critères une fois validé
Fichier texte à largeur fixe ; 1 ligne d'en-tête + 1 ligne par facture ; dates aaaammjj ; montants en millimes sur 10 chiffres (TTC, HT, HT, TVA) ; compteur de l'en-tête = nombre de lignes ; total de l'en-tête = somme des TTC des lignes ; n° de facture continu sur l'année à travers les déclarations ; bureau d'en-tête constant, bureau de ligne = assuré ; n° d'assuré (12 chiffres) pris sur la PEC. Seule la STRUCTURE est consignée ici, jamais le contenu des fichiers du CEO.

Critères d'acceptation PROVISOIRES (1, 2 et 5 à réécrire avec le fichier de référence) :
1. Given une déclaration CONFIRMEE de 3 factures, When je génère le fichier, Then il contient 1 ligne d'en-tête et 3 lignes de facture, le compteur d'en-tête vaut 3 et le total d'en-tête vaut la somme des TTC des lignes (dans l'unité confirmée par QO-27).
2. Given une facture de 115,000 DT, When le fichier est généré, Then son montant TTC est écrit `0000115000` (millimes, 10 chiffres, zéros à gauche) et ses dates au format aaaammjj.
3. Given une PEC sans n° d'assuré complet ou sans bureau, When je génère, Then la génération est refusée et liste les PEC incomplètes.
4. Given une déclaration BROUILLON, When je demande le fichier, Then c'est refusé (seule une déclaration CONFIRMEE s'exporte).
5. Given le fichier généré, When je le compare à un fichier de référence anonymisé (test de non-régression golden file), Then les octets sont identiques hors valeurs.
6. Given la fonction d'export, When la validation CNAM n'est pas acquise, Then un drapeau de configuration la maintient désactivée en production et l'interface n'affiche aucune promesse de compatibilité ; le drapeau ne bloque pas le développement ni les tests.
7. Given la génération du fichier, When elle a lieu, Then elle est auditée et le fichier contient des données de santé traitées comme telles (pas de stockage durable non chiffré).
8. (AJOUTÉ v0.4, TESTABLE sans le fichier de référence) Given le code de la déclaration (S7a), When je regarde ses dépendances, Then elle n'appelle le générateur que par l'interface de génération (ADR-019) ; Given une seconde implémentation factice de l'interface, When je l'enregistre, Then la déclaration produit le fichier de cette implémentation sans modification de S7a (test d'architecture et test d'intégration).
9. (AJOUTÉ v0.4) Given une déclaration CONFIRMEE, When je clique « Générer le fichier », Then le navigateur me propose le fichier en téléchargement avec un nom explicite que le kiné peut copier sur la clé USB, le fichier n'est pas conservé en clair sur le serveur, et la génération est auditée [C, QO-26].

Démo (quand débloquée) : générer le fichier d'une déclaration fictive, le télécharger, le comparer au fichier de référence.

---

## Couverture des sources (traçabilité)

| Besoin source | Story |
|---|---|
| Journal d'accès, rôles, chiffrement (RG) | S1, S2 |
| Journal d'accès lisible avec le patient concerné (RG) ; décision CEO v0.3 | S1 (critères 8-10) |
| Consentement tracé (RG) ; absence chez Kine PRO (FK 1) | S2, S4-13 |
| Dossier patient (BK) ; champs indispensables (QO-15 [C]) ; patients hors CNAM (QO-38 [C]) | S2 |
| Séries de séances (BK) ; durée variable (QO-13 [C]) ; responsable (FK 2) | S3, S1c |
| Séances autorisées/faites, accord réduit, accord tardif (BK S 2017) ; code PEC, qualité, statuts (FK 3) ; sens de « Confirmée » (QO-35 [C]) | S4 |
| Bilans, compte-rendu (BK) | S5 (proposé hors MVP) |
| Reste à charge, tarif, reçus (BK) ; reste à payer (FK 2) ; patient hors CNAM (QO-38 [C]) | S6a |
| Facture numérotée, TVA (FK 3, FK 4 ; QO-30 [C]), mémoires de séances | S6b |
| Déclaration, lots, alerte à déclarer, paiement CNAM retardé (FK 5, FK 6, BK S 2017/2026) | S7a |
| Fichier de déclaration (FK 6, FK 7) ; dépôt sur clé USB (QO-26 [C]) | S7b |
| Rappels SMS, ordonnance scannée, exercices, Import QR, RH, hors-ligne | Hors MVP, voir PRD section 5 |
