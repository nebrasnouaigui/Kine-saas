# User stories du MVP

Voir `PRD.md` (v0.3) pour le contexte, les hypothèses H1...H21 et le hors-MVP. Sources : fichiers de `docs/recherche/` (BK = besoins-kine, RG = reglementation, SY = synthese, CO = concurrents, QT = questions-terrain, FK = flux-kinepro). Les questions ouvertes sont numérotées QO-n dans `questions-ouvertes.md`.

Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (y compris des 3 fichiers « Freed » analysés par le CEO), [H] hypothèse à valider. RIEN de [O] ou [D] n'est confirmé par la sœur kiné. Tous les exemples de ce document sont fictifs.

## Journal des changements

### v0.3 (2026-11-15) : correction du statut et décisions du CEO
Pourquoi : le dépôt ne contient que S1 (migration V1, paquets `commun`, `cabinet`, `utilisateur`, `audit`, `demo`, `onboarding`, front `core`, `auth`, `utilisateurs`, `audit`). Aucun code patient ni agenda.

| Élément | Changement | Pourquoi |
|---|---|---|
| Statut S2, S3 | « Implémentée » RETIRÉ. Elles sont « À faire / prête » (plans S2 et S3 v0.2 de l'architecte). | Constat sur le dépôt ; erreur de statut du PO en v0.2. |
| Amendement S2, impacts S3 | Ne sont plus des changements sur du code livré : les critères sont à intégrer directement dans le développement de S2 et S3. | S2 et S3 ne sont pas codées. |
| S3 | `praticien_id` NOT NULL, rempli par défaut pour un cabinet à un seul kiné ; critères 8 à 10 ajoutés ; texte « nullable » de v0.2 remplacé. DÉCIDÉ (CEO). | ADR-020 : un rendez-vous sans praticien contournerait la contrainte de double réservation. |
| S4 | Critère 14 : responsable obligatoire (NOT NULL), défaut automatique. DÉCIDÉ. | Idem. |
| S1c | Décrite ci-dessous : droits complets du KINE pour un collaborateur ; rôle restreint reporté. Toujours conditionnelle à QO-14 et QO-37. DÉCIDÉ pour les droits. | Décision CEO. |
| S1 | AMENDEMENT : critères 8 et 9 (nom du patient dans le journal, calculé à la lecture, accès par permission). DÉCIDÉ. Impact signalé dans « Impacts sur S1 ». | Décision CEO ; RG journal d'accès. |

### v0.2 (2026-11-15) : intégration du flux Kine PRO et du flux CNAM réel
Pourquoi : les captures de Kine PRO (FK) et l'analyse de 3 fichiers de déclaration montrent que le cycle CNAM réel est Patient -> PEC (avec facture) -> Déclaration regroupant des factures -> fichier -> dépôt -> remboursement, et non « un bordereau par cycle ».

| Story | Changement | Pourquoi |
|---|---|---|
| S1 | Texte NON modifié. Impact signalé : plusieurs comptes KINE par cabinet. | H5 revue : champ « responsable » observé [O FK 2]. |
| S2 | Ajout d'un bloc « Amendement » : le n° d'affiliation du patient devient une valeur PAR DÉFAUT ; l'autorité est la PEC (S4). Qualité assuré/ayant droit confirmée ; consentement conservé comme différenciateur. | Le n° d'assuré est porté par la PEC, pas par la fiche patient [O FK 1, FK 3] ; un ayant droit partage le n° de l'assuré [D]. |
| S3 | Impact signalé : `praticien_id` sur série/rendez-vous, filtre agenda. | H5 revue. |
| S4 | Réécrite : PEC avec code bureau/année/ordre, qualité, n° d'assuré (racine + clé) chiffré, deux axes de statut (accord ; cycle de facturation), responsable. Décision : le compteur « restantes » suit la PEC ; l'entité « prestation » n'est pas créée au MVP. | FK 2, FK 3, FK 8. |
| S5 | Inchangée. | Pas d'impact. |
| S6 | Scindée en S6a (encaissement, reçu, caisse : débloquable) et S6b (facture PEC numérotée HT/TVA/TTC, impression facture et mémoires de séances : BLOQUÉE). | La facture est portée par la PEC [O FK 3] ; TVA, numérotation sans trou et statut du reçu non validés. |
| S7 | Scindée en S7a (déclaration : BLOQUÉE, avec un palier minimal débloquable) et S7b (générateur du fichier : BLOQUÉE, conditionnelle, hors MVP tant que le format n'est pas validé). | Le « bordereau » devient une déclaration en lots [O FK 5, D FK 6] ; format de fichier non documenté publiquement [S absence]. |
| Compte | MVP = 8 stories : S1, S2, S3, S4, S5, S6a, S6b, S7a. S7b est un palier conditionnel hors compte. | Règle PO : 6 à 8 stories. |

### v0.1 (2026-11-15) : version initiale, 7 stories S1 à S7.

## Règles communes (critères implicites, testés dans chaque story concernée)
- Isolation par cabinet : un utilisateur ne voit jamais les données d'un autre cabinet.
- Tout texte affiché passe par une clé i18n ; FR livré, mise en page prête pour RTL.
- Toute lecture/écriture de donnée patient est écrite dans le journal d'audit (introduit en S1).
- Montants en millimes (entier) ; arrondi explicite documenté quand un montant est calculé.
- Aucune donnée réelle (patients, n° d'assuré, codes PEC, n° de facture, identifiant prestataire) dans le dépôt, les tests ou les démos.
- Le praticien est toujours renseigné (NOT NULL) sur séries, rendez-vous et PEC ; pour un cabinet à un seul kiné il est rempli automatiquement et aucun sélecteur n'est affiché. DÉCIDÉ.

## Index

| # | Story | MoSCoW | Statut | Dépend de | Hypothèses | Sources |
|---|---|---|---|---|---|---|
| S1 | Connexion sécurisée, rôles, audit | Must | LIVRÉE (back et front) ; amendement v0.3 (critères 8-9) à faire | - | H8, H10, H11 | RG implications ; SY piste 1 |
| S1c | Comptes KINE multiples (droits complets) | Conditionnel, hors compte MVP | Droits DÉCIDÉS ; livraison conditionnelle à QO-14 et QO-37 | S1 | H5b, H20 | FK 2, FK 6 ; ADR-020 |
| S2 | Fiche patient + consentement | Must | À faire / prête (+ amendement intégré) | S1 | H4, H8, H13 | BK dossier patient ; RG consentement ; FK 1 |
| S3 | Agenda avec série de séances | Must | À faire / prête (`praticien_id` NOT NULL) | S2 | H5 (revue), H5b | BK agenda ; FK 2 |
| S4 | PEC : autorisées / faites / restantes + statuts | Must | Prête (après S3), une zone bloquée (QO-35) | S3 | H1, H2, H3, H13, H14, H19 | BK prise en charge [S 2017] ; FK 3 |
| S5 | Séance : compte-rendu + bilan simple | Should | Prête (après S3) | S3 | H6 | BK bilans ; SY piste 5 |
| S6a | Encaissement, reçu patient, caisse du jour | Must | Prête sous réserve (H7) | S4 | H3, H7, H11, H12 | BK tarifs ; QT Q7 |
| S6b | Facture PEC numérotée (HT/TVA/TTC), impressions facture et mémoires de séances | Must | BLOQUÉE en attente de la sœur | S4 | H3, H15, H17 | FK 3, FK 4 ; QT C3, C7 |
| S7a | Déclaration CNAM : regroupement de factures, impressions, alerte « à déclarer », suivi dépôt/remboursement | Must | BLOQUÉE en attente de la sœur (palier minimal débloquable) | S6b | H2, H16, H18, H20 | FK 5 ; QT C5, C9 ; SY opportunité 2 |
| S7b | Générateur du fichier de déclaration | Could (conditionnel) | BLOQUÉE, hors MVP tant que non validé | S7a | H21 | FK 6, FK 7 ; QT C5 |

Définition de « démontrable seule » : à la fin de la story, une personne peut réaliser le scénario de démo décrit, de l'écran jusqu'à la base, sans autre story non livrée que ses dépendances listées.

---

## S1. Connexion sécurisée, rôles et journal d'audit
Priorité : Must. Pourquoi : sans authentification, rôles et audit on ne peut pas manipuler de données de santé.
Sources : RG « Implications produit » (chiffrement, journal d'accès, rôles) ; SY piste 1. Hypothèses : H8 (cadre légal), H10 (connexion), H11 (rôle secrétaire).
Statut : LIVRÉE (back et front). Critères 1 à 7 inchangés et livrés ; critères 8 et 9 = amendement v0.3 à faire (voir « Impacts sur S1 »).

En tant que kiné, je veux me connecter à mon cabinet avec un compte sécurisé, créer un compte secrétaire aux droits limités, et consulter le journal d'accès, afin de protéger les dossiers de mes patients et de savoir qui a consulté quoi.

Tranche : table cabinet, utilisateur (rôle KINE ou SECRETAIRE), audit_log ; API login/logout, création d'utilisateur, consultation de l'audit ; écran connexion, écran utilisateurs, écran journal.

Critères d'acceptation :
1. Given un cabinet avec un compte kiné actif, When je saisis des identifiants valides, Then je suis connecté, une session à durée limitée est ouverte et l'événement LOGIN est dans le journal.
2. Given un compte existant, When je saisis un mauvais mot de passe 5 fois de suite, Then le compte est temporairement verrouillé et chaque échec est journalisé.
3. Given je suis connecté en kiné, When je crée un utilisateur avec le rôle SECRETAIRE, Then il peut se connecter et ne voit pas l'écran utilisateurs ni le journal d'audit.
4. Given un utilisateur du cabinet A, When il appelle l'API avec l'identifiant d'une ressource du cabinet B, Then il reçoit une réponse 404/403 et rien du cabinet B n'est divulgué.
5. Given une requête sans jeton valide ou avec session expirée, When elle atteint une API protégée, Then la réponse est 401 et l'écran redirige vers la connexion.
6. Given la base de données, When je consulte les mots de passe stockés, Then ils sont hachés (jamais en clair) et la connexion se fait en HTTPS uniquement.
7. Given je suis kiné, When j'ouvre le journal d'audit, Then je vois pour chaque événement l'utilisateur, l'action, la ressource et l'horodatage, filtrables par date.

Critères ajoutés par l'AMENDEMENT v0.3 (DÉCIDÉ par le CEO ; testables dès que S2 existe, car il faut des patients) :
8. Given un événement d'audit lié à un patient (par exemple READ_PATIENT) et un utilisateur ayant la permission de lecture du journal (KINE), When j'ouvre le journal, Then la ligne affiche le nom et le prénom du patient en plus de l'action et de l'horodatage.
9. Given la table d'audit, When je la consulte en base, Then aucun nom de patient n'y est stocké (seul l'identifiant l'est) : le nom est résolu à la lecture ; Given un patient dont la fiche est modifiée, Then le journal affiche le nom courant ; Given un patient introuvable (archivé, hors cabinet), Then la ligne affiche un libellé neutre (« patient indisponible ») sans erreur.
10. Given un utilisateur SANS la permission de lecture du journal (SECRETAIRE), When il appelle l'API du journal, Then la réponse est 403 et aucun nom de patient n'est divulgué ; Given un kiné qui ouvre le journal, Then cette consultation est elle-même auditée.

Démo : je me connecte, je crée une secrétaire, je me connecte avec elle et je vérifie ses accès limités, puis je vois ces connexions dans le journal. (Après amendement : j'ouvre une fiche patient, puis je retrouve la ligne avec le nom du patient dans le journal.)

### S1c. Comptes KINE multiples (conditionnelle, hors compte MVP)
Statut : droits DÉCIDÉS (CEO) ; livraison CONDITIONNELLE à QO-14 (la sœur a-t-elle des associés ?) et QO-37 (prestataire par praticien). Ne pas coder avant les réponses. Sources : FK 2 (champ « responsable », menus RH [O]) ; FK 6 (identifiant prestataire [D]) ; ADR-020. Hypothèses : H5b, H20.

En tant que kiné, je veux créer le compte d'un autre kiné de mon cabinet, afin que chaque praticien ait son agenda et ses PEC.

DÉCIDÉ : un kiné collaborateur a les droits COMPLETS du KINE (y compris gestion des utilisateurs et lecture du journal). Le rôle restreint est REPORTÉ (une ligne dans la matrice de permissions, à créer seulement si la sœur le demande).

Critères d'acceptation provisoires :
1. Given je suis kiné avec la permission de gestion des utilisateurs, When je crée un utilisateur de rôle KINE, Then il se connecte avec les mêmes droits que moi et apparaît dans la liste des praticiens.
2. Given un seul KINE actif dans le cabinet, When j'essaie de le désactiver, Then c'est refusé (le dernier KINE actif ne peut pas être désactivé).
3. Given un KINE désactivé qui a des rendez-vous futurs planifiés, When j'ouvre l'écran, Then le nombre de rendez-vous à réaffecter est affiché (réaffectation unitaire) ; son historique reste valide.
4. Given plusieurs KINE actifs, When je crée un rendez-vous sans préciser le praticien et que je suis KINE, Then le praticien par défaut est moi ; Given je suis secrétaire, Then le praticien est obligatoire.

---

## S2. Fiche patient et consentement
Priorité : Must. Pourquoi : socle de toutes les autres stories, et le consentement tracé est probablement exigé pour des données sensibles ; c'est aussi un différenciateur (aucun consentement visible chez Kine PRO [O FK 1]).
Sources : BK « Dossier patient » ; RG « Consentement du patient tracé » ; FK 1. Hypothèses : H4 (champs), H8 (forme du consentement), H13 (n° d'affiliation : où il vit).
Statut : À FAIRE / PRÊTE (plan : `docs/architecture/plan-S2-patient-consentement.md` v0.2). Non implémentée (le dépôt ne contient aucun code patient). Les critères 8 à 10 de l'amendement ci-dessous sont à intégrer directement ; le critère 5 est écrit dans sa forme finale avec le critère 9.

En tant que secrétaire, je veux créer et retrouver une fiche patient avec son identité, son affiliation CNAM et son consentement, afin d'avoir un dossier fiable dès la première visite.

En tant que patient, je veux que mon consentement au traitement de mes données soit enregistré, afin que ce cabinet ne conserve mes données de santé qu'avec mon accord.

Tranche : table patient (nom, prénom, date de naissance, téléphone, CIN, n° affiliation CNAM optionnel, assuré principal/ayant droit [H], pathologie/médecin prescripteur), consentement (date, version du texte, recueilli par) ; API CRUD + recherche ; écrans liste/recherche, formulaire, détail.

Critères d'acceptation :
1. Given je suis connectée en secrétaire, When je remplis nom, prénom, téléphone et enregistre, Then la fiche est créée dans mon cabinet et l'action CREATE_PATIENT est auditée.
2. Given des champs obligatoires manquants (nom, prénom), When j'enregistre, Then l'enregistrement est refusé avec un message par champ, traduit via i18n.
3. Given 3 patients dont « Ben Salah », When je tape « ben sal » dans la recherche, Then seuls les patients correspondants apparaissent, insensible à la casse et aux accents.
4. Given une fiche sans consentement, When je l'ouvre, Then un bandeau signale « consentement non recueilli » ; When j'enregistre le consentement, Then la date, la version du texte et l'utilisateur sont stockés et le bandeau disparaît.
5. Given un numéro de CIN ou d'affiliation déjà présent dans le cabinet, When je crée un doublon, Then un avertissement propose d'ouvrir la fiche existante (sauf l'exception du critère 9).
6. Given une fiche ouverte, When je la consulte ou la modifie, Then un événement d'audit READ_PATIENT/UPDATE_PATIENT est journalisé.
7. Given les champs CIN et affiliation, When je consulte la base, Then ils sont chiffrés au repos [H8, à valider avec l'architecte].

Démo : créer un patient, enregistrer son consentement, le retrouver par recherche partielle.

### Amendement S2 (v0.2, à intégrer au développement : S2 n'est pas encore codée)
Décision [H13] : DUPLIQUER, ne pas déplacer. Le n° d'affiliation reste sur la fiche patient comme VALEUR PAR DÉFAUT (chiffré) ; la PEC (S4) porte sa propre copie, qui fait foi pour la facturation et la déclaration. Raison : chez Kine PRO le n° est sur la PEC [O FK 1, FK 3], et un ayant droit peut dépendre d'un autre assuré selon la PEC [D FK 1] ; supprimer le champ du patient ferait perdre la pré-saisie. Qualité : la fiche garde « assuré / ayant droit » ; la PEC a sa propre qualité (S4), les deux listes de valeurs étant différentes chez Kine PRO [O] (QO-33).

Critères ajoutés (testables sans nouvelle donnée) :
8. Given une fiche patient avec type « ayant droit » et n° d'affiliation renseigné, When j'ouvre la fiche, Then le libellé du champ indique « n° d'affiliation par défaut (repris dans les nouvelles PEC) ».
9. Given deux membres d'une même famille ayant droit du même assuré avec le même n° d'affiliation, When je crée le second, Then l'avertissement de doublon ne s'affiche pas pour l'affiliation quand le type est « ayant droit » (il reste affiché pour le CIN) [H : un n° d'assuré est partagé dans une famille ; à valider par la sœur, QO-32].
10. Given une fiche sans consentement, When je crée une PEC (S4), Then un avertissement non bloquant le rappelle (le consentement reste un différenciateur, absent chez Kine PRO [O]).

Le critère 10 est porté par S4 (critère S4-13) ; le tableau d'impact technique est en section « Impacts sur S1 à S3 ».

---

## S3. Agenda avec série de séances
Priorité : Must. Pourquoi : le quotidien du kiné est une série de séances rapprochées, l'agenda est l'écran de travail de lundi.
Sources : BK « Agenda » ; SY piste 3 ; FK 2 (champ « responsable ») ; ADR-020. Hypothèses : H5 (revue), H5b (décidé : `praticien_id` NOT NULL).
Statut : À FAIRE / PRÊTE (plan : `docs/architecture/plan-S3-agenda-series.md` v0.2). Non implémentée (aucune table ni code de série ou rendez-vous dans le dépôt).

En tant que secrétaire, je veux planifier en une fois une série de séances pour un patient (par exemple 10 séances, 3 par semaine) et voir l'agenda du jour et de la semaine, afin de ne pas saisir chaque rendez-vous un par un.

Tranche : tables serie_seances, rendez_vous (statut PLANIFIE, EFFECTUE, ABSENT, ANNULE) avec `praticien_id` OBLIGATOIRE (NOT NULL, clé étrangère vers un utilisateur KINE actif du cabinet) ; API de création de série, liste par période, changement de statut et déplacement, `GET /praticiens` (liste des KINE actifs pour les sélecteurs) ; écran agenda jour/semaine, dialogue « nouvelle série ». DÉCIDÉ (CEO) : le praticien est rempli automatiquement pour un cabinet à un seul kiné ; la colonne n'est jamais vide.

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

Démo : créer une série de 10 séances pour un patient et déplacer l'une d'elles.

---

## Impacts sur S1 à S3

S1 est livrée ; S2 et S3 ne sont pas codées. Les impacts sur S2 et S3 sont donc intégrés au développement (critères ci-dessus), sans migration corrective ; seul S1 a un impact sur du code existant.

| Story | Impact | Gravité | Pourquoi |
|---|---|---|---|
| S1 (amendement audit) | DÉCIDÉ. Critères 8 à 10 : le journal affiche le nom du patient, calculé à la lecture (port `NomsPatients` d'`audit`, implémenté par `patient`, ADR-006 amendement), jamais stocké ; lecture réservée à la permission `AUDIT_LIRE`. Impact sur le code livré : (a) la réponse de l'API du journal et l'écran journal gagnent un champ calculé (libellé de la ressource) ; (b) la table `audit_log` est INCHANGÉE (elle porte déjà `patient_id`, aucune migration) ; (c) l'amendement n'est testable que lorsque S2 est livrée, avant elle le champ reste vide ; (d) le contrat `openapi.yaml` du journal change (champ ajouté, rétro-compatible) ; (e) la consultation du journal doit être auditée (critère 10). | Faible à moyenne (contrat d'API et écran du journal à retoucher) | Décision CEO ; RG « journal d'accès ». Risque : le nom est une donnée de santé indirecte, d'où l'accès par permission et l'absence de stockage. |
| S1c (comptes KINE multiples) | DÉCIDÉ pour les droits : un collaborateur a la matrice complète du KINE ; rôle restreint reporté. `RoleCreable` étendu à KINE, garde-fou du dernier KINE actif, MFA obligatoire pour chaque KINE (S1b). Conditionnelle à QO-14 et QO-37 : ne pas coder avant. | Moyenne, seulement si multi-praticiens confirmé | Champ « responsable » [O FK 2] ; identifiant prestataire probablement par praticien [D, H20] ; ADR-020. |
| S2 | Voir « Amendement S2 » : critère 5 (doublon d'affiliation) assoupli pour les ayants droit ; libellé du champ ; plan S2 à compléter par l'architecte (section suivante). | Faible | n° d'assuré partagé dans une famille [D]. |
| S3 | DÉCIDÉ : `praticien_id` NOT NULL sur `serie_seances` et `rendez_vous`, posé dès la première migration de S3 ; praticien par défaut = le kiné unique ; conflit de créneau calculé PAR praticien ; `GET /praticiens`. Remplace « nullable » de v0.2. | Faible (S3 non codée) | ADR-020 : NULL contournerait la contrainte d'exclusion (NULL n'égale jamais NULL). |

### Impacts techniques sur `docs/architecture/plan-S2-patient-consentement.md` (à traiter par l'architecte, document non modifié)
1. Section 1 (migration) : `numero_affiliation_chiffre` et `affiliation_bidx` restent sur `patient` (valeur par défaut). La PEC (S4) réutilise `AesGcmConverter` et `BlindIndex` pour sa propre affiliation (racine + clé) : prévoir un composant partagé hors du paquet `patient`.
2. Section 2 « Doublon » : la règle `affiliation_bidx` ne doit plus bloquer ni avertir pour `type_assure = AYANT_DROIT` (critère S2-9). Alternative : conserver l'avertissement et le rendre purement informatif.
3. Section 2 : `PatientResumeLecture` devra exposer affiliation par défaut et type d'assuré à un futur `pec` pour la pré-saisie, sans exposer l'entité.
4. Section 8 (risques) : ajouter « champ n° d'affiliation : autorité = PEC ; si la sœur confirme qu'il n'y a jamais de n° patient (QO-32), la colonne patient devient dépréciée sans migration destructive ».
5. Champs Kine PRO non repris au MVP : photo, étiquettes, fonction, notes internes [O FK 1]. Pas de besoin terrain établi ; à reconsidérer après interview.
6. (v0.3) Le port `NomsPatients` (nom du patient pour le journal d'audit) est implémenté par le module `patient` : prévoir sa fourniture dans S2 pour que le critère S1-8 soit testable.

---

## S4. PEC (prise en charge CNAM) : autorisées, faites, restantes
Priorité : Must. Pourquoi : c'est le cœur du problème CNAM (séance hors accord = perte sèche, médecin contrôleur qui réduit) ET le contenant dont dépendent la facture et la déclaration (S6b, S7a).
Sources : BK « Prise en charge CNAM » [S 2017] et « Tarifs » ; FK 3 (champs et statuts de la PEC [O]) et FK 8 ; SY « Impacts du flux » S4. Hypothèses : H1, H2, H3, H13, H14 (deux axes de statut), H19 (le compteur suit la PEC).
Statut : prête (après S3) ; la partie « Confirmée » est conditionnée à QO-35.

### Décisions de modélisation (v0.2, mises à jour v0.3)
- Compteur « restantes » : il suit la PEC [H19]. Raison : la limite d'un accord est une limite CNAM, portée par le dossier de prise en charge. L'entité « prestation » de Kine PRO (plan de traitement : programmé / affecté / réalisé [O FK 2]) n'est PAS créée au MVP : la série de séances (S3) joue le rôle de « programmé », le rendez-vous rattaché à la PEC celui de « affecté », et le statut EFFECTUE celui de « réalisé » [D, à valider QO-34]. Si la sœur confirme plusieurs prestations par PEC ou une prestation sans PEC, le compteur reste sur la PEC et on ajoute un lien, pas un second compteur.
- Deux axes de statut distincts [H14] : (A) accord CNAM : EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE (conservé de v0.1, sourcé [S 2017]) ; (B) cycle de facturation observé [O] : BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE. S4 implémente l'axe A complet et, pour l'axe B, BROUILLON et CONFIRMEE seulement ; DEPOSEE et REMBOURSEE sont posés par S7a (déclaration déposée, remboursement). Alternative [D] à vérifier : chez Kine PRO, « Brouillon -> Confirmée » pourrait signifier « avant / après réception de l'accord », ce qui fusionnerait A et B (QO-35, bloquante pour câbler « Confirmée »).
- Une PEC est rattachée à un patient et à un responsable (praticien), OBLIGATOIRE (`responsable_id` NOT NULL), rempli automatiquement pour un cabinet à un seul kiné [H5b, DÉCIDÉ].

Tranche : table prise_en_charge (patient, responsable_id NOT NULL, code = bureau_cnam + année + n° d'ordre unique par cabinet, qualité ASSURE/CONJOINT/AUTRE [H, QO-33], n° d'affiliation racine + clé chiffrés avec index aveugle, nom de l'assuré si différent du patient, séances prescrites, séances autorisées, statut_accord, statut_cycle, tarif CNAM par séance en millimes, fréquence indicative (par semaine, jours), référence ordonnance) ; rendez_vous.pec_id (nullable : un rendez-vous peut ne pas relever d'une PEC) ; compteurs calculés ; première et dernière séance calculées depuis les rendez-vous [D] ; API ; écran PEC dans la fiche patient et pastille dans l'agenda.

Critères d'acceptation :
1. Given un patient, When je crée une PEC de code « 99/2026/0001 » (fictif) avec 10 séances prescrites, statut_accord EN_ATTENTE, tarif CNAM 11 DT, Then elle est enregistrée avec statut_cycle BROUILLON, 0 autorisée, 0 faite et l'écran affiche « accord en attente ».
2. Given une PEC EN_ATTENTE, When j'enregistre l'accord avec 8 séances autorisées (le contrôleur a réduit 10 à 8), Then statut_accord passe à REDUITE, autorisées = 8, restantes = 8 et l'historique conserve la valeur prescrite 10.
3. Given 8 autorisées et 3 rendez-vous marqués EFFECTUE rattachés à cette PEC, When j'ouvre le dossier, Then faites = 3 et restantes = 5 (restantes = autorisées - faites).
4. Given 8 autorisées, 3 EFFECTUE et 4 PLANIFIE rattachés à la PEC, When j'ouvre le dossier, Then j'affiche faites 3, planifiées 4, restantes 5 et « à planifier » 1.
5. Given restantes <= 2, When j'ouvre l'agenda ou la fiche, Then une alerte « 2 séances restantes » est visible.
6. Given restantes = 0, When je marque une 9e séance EFFECTUE, Then l'application demande une confirmation explicite « hors accord » ; si je confirme, la séance est marquée HORS_ACCORD et exclue du montant dû par la CNAM.
7. Given une séance commencée alors que l'accord est EN_ATTENTE, When je la marque EFFECTUE, Then elle est comptée mais signalée « sans accord » (l'accord arrive souvent en retard [S 2017]).
8. Given un rendez-vous marqué EFFECTUE puis corrigé en ABSENT, When j'enregistre, Then les compteurs se recalculent et la modification est auditée.
9. Given deux PEC d'un même patient avec des n° d'affiliation différents, When j'affiche la fiche, Then chacune a ses propres compteurs et son propre n° sans mélange.
10. Given un patient avec n° d'affiliation par défaut et type « ayant droit », When je crée une PEC, Then le n° et la qualité sont pré-remplis mais modifiables, la valeur est enregistrée chiffrée sur la PEC et la fiche patient n'est pas modifiée.
11. Given une PEC existante au code « 99/2026/0001 », When je crée une autre PEC avec le même bureau, année et n° d'ordre dans le même cabinet, Then la création est refusée avec un message par champ.
12. Given une PEC BROUILLON complète (code, n° d'assuré, autorisées > 0, tarif), When je la confirme, Then statut_cycle = CONFIRMEE et la modification des séances autorisées ou du tarif demande ensuite une réouverture auditée [sous réserve de QO-35].
13. Given un patient sans consentement, When je crée une PEC, Then un avertissement non bloquant « consentement non recueilli » est affiché avec un lien vers la fiche.
14. Given un cabinet avec un seul kiné, When je crée une PEC, Then le responsable est ce kiné sans saisie (responsable_id jamais vide) ; Given plusieurs kinés, Then le responsable est un champ obligatoire pour une secrétaire et vaut le kiné connecté par défaut pour un KINE [H5b, DÉCIDÉ].
15. Given la lecture ou la modification d'une PEC, When elle a lieu, Then elle est auditée (n° d'assuré chiffré au repos, jamais dans les logs).

Démo : créer une PEC, enregistrer un accord réduit, marquer des séances faites, voir l'alerte puis la confirmation de dépassement, confirmer la PEC.

Questions bloquantes pour cette story : QO-35 seulement (sens de « Confirmée » ; ne bloque que le critère 12). Non bloquantes mais à confirmer : QO-32 (n° d'assuré par patient ou par PEC, composition de la clé), QO-33 (listes de qualité), QO-34 (PEC vs prestation).

---

## S5. Séance : compte-rendu et bilan simple
Priorité : Should. Pourquoi : attendu cliniquement d'un dossier de kiné, mais ne conditionne pas la valeur CNAM/trésorerie.
Sources : BK « Bilans », « Séances » ; SY piste 5 ; CO « dossier patient avec bilans » ; FK 2 (« Créer un nouveau bilan » existe chez Kine PRO [O]). Hypothèses : H6 (EVA + notes suffisent, à confirmer Q4).
Statut : prête (après S3) ; inchangée en v0.3 ; premier candidat à sortir si on doit tenir 8 stories avec S7b (voir PRD).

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
Priorité : Must. Pourquoi : le reste à charge (~15 DT) est encaissé en espèces à chaque séance, le kiné doit remettre un reçu et connaître sa caisse.
Sources : BK « Tarifs », « Facturation » ; SY piste 6 ; QT Q7 ; FK 2 (reste à payer, règlements, montant non payé [O]). Hypothèses : H3, H7 (revue : le reçu est le justificatif de la part patient ; la facture CNAM est S6b), H11, H12.
Statut : prête, sous réserve H7 (QO-38 : reçu ou facture pour un patient hors CNAM). Indépendante de la TVA tant que le reçu n'affiche qu'un montant total payé.

En tant que secrétaire, je veux enregistrer le paiement du patient pour une séance effectuée et lui remettre un reçu, afin que le reste à charge soit tracé et que la caisse du jour soit juste.

En tant que patient, je veux recevoir un reçu de ce que j'ai payé, afin d'avoir une preuve de mon paiement.

Tranche : tables paiement_patient (rendez-vous, montant, mode ESPECES/CHEQUE/VIREMENT, date), calcul du reste à charge = tarif séance - part CNAM ; numérotation de reçus ; API ; écrans encaissement depuis l'agenda, reçu PDF imprimable, caisse du jour.

Critères d'acceptation :
1. Given une séance EFFECTUE avec tarif patient 26 DT et part CNAM 11 DT, When j'ouvre l'encaissement, Then le reste à charge proposé est 15 DT.
2. Given un reste à charge de 15 DT, When j'enregistre 15 DT en espèces, Then un paiement est créé, un reçu numéroté séquentiellement est généré en PDF avec nom du patient, date, montant et mode, et le solde de la séance est 0.
3. Given un paiement partiel de 10 DT, When j'enregistre, Then le solde restant de 5 DT apparaît dans la liste « impayés patients ».
4. Given plusieurs paiements du jour (espèces et chèque), When j'ouvre la caisse du jour, Then je vois le total par mode de paiement et le total général de la date sélectionnée.
5. Given un paiement saisi par erreur, When je l'annule, Then il n'est pas supprimé : une écriture d'annulation est créée, le reçu est marqué annulé et l'action est auditée.
6. Given un patient sans PEC, When j'encaisse une séance, Then le reste à charge est égal au tarif complet.
7. Given je suis secrétaire, When j'ouvre la caisse, Then j'ai accès à l'encaissement selon le rôle [H11] ; les bilans cliniques restent inaccessibles.
8. Given le reçu PDF, When je l'ouvre, Then il affiche la mention « Reçu de paiement, ne tient pas lieu de facture » [provisoire, H7 : peut changer selon QO-38 et QO-30].
9. Given un patient dont la PEC a un montant non payé, When j'ouvre sa fiche, Then j'affiche le montant total non payé (équivalent du compteur « montant non payé » de la fiche Kine PRO [O FK 1]).

Démo : encaisser deux séances, imprimer un reçu, annuler une erreur, lire la caisse du jour.

---

## S6b. Facture PEC numérotée (HT/TVA/TTC), impressions facture et mémoires de séances
Priorité : Must. Pourquoi : la facture est portée par la PEC et sans elle on ne peut pas déclarer à la CNAM (S7a) ; l'impression de la facture et du mémoire de séances est le minimum attendu par parité avec Kine PRO [O FK 3, SY].
Sources : FK 3 (numéro de facture par année, montant CNAM, taxes, actions « Imprimer facture » et « Imprimer mémoires de séances » [O]) ; FK 4 (TVA 7 % incluse [D]) ; QT C3, C7. Hypothèses : H3, H15 (TVA 7 % incluse dans 11,5 DT), H17 (numérotation sans trou).
Statut : BLOQUÉE EN ATTENTE DES RÉPONSES DE LA SŒUR. Les critères ci-dessous sont PROVISOIRES : ne pas implémenter avant la levée des questions.

### Questions bloquantes (à lever avant tout code de S6b)
- QO-30 TVA : le kiné est-il assujetti ? Le taux de 7 % inclus dans les 11,5 DT est-il exact ? La TVA est-elle facturée à la CNAM, au patient ou aux deux ? Source publique tunisienne introuvable [FK 4] : avis comptable obligatoire.
- QO-29 Numérotation : exigence légale de numérotation SANS TROU ? Une facture 002 absente d'une déclaration a été observée [D] : cause (annulation, facture non déposée, saut volontaire) ? Que fait-on d'une facture annulée ? Validation par un comptable.
- QO-42 Contenu : la facture CNAM porte-t-elle seulement la part CNAM (séances x 11,5 DT) ou le total payé (part CNAM + part patient) ?
- QO-38 Patient hors CNAM payé comptant : reçu, facture, ou rien ? Impacte aussi S6a critère 8.
- QO-34 Origine : la facture est générée depuis la prestation ET depuis la PEC chez Kine PRO [O] : comment fait la sœur, à quel moment (à la confirmation, à la dernière séance, à la demande) ?
- QO-8 Tarif : 11 DT (v0.1) ou 11,5 DT TTC (observé [O FK 3]) ; tarif non conventionné.

### Palier livrable si les questions sont levées dans cet ordre
1. D'abord, sans TVA ni numérotation légale : impression du MÉMOIRE DE SÉANCES d'une PEC (liste datée des séances EFFECTUE rattachées) : seul morceau sans dépendance comptable. Démontrable seul.
2. Ensuite : facture numérotée avec HT/TVA/TTC (après QO-29, QO-30, QO-42).

Tranche (provisoire) : table facture (pec_id, numéro annuel, date, montant_ttc, montant_ht, montant_tva, statut GENEREE/ANNULEE) ; compteur de numéros par cabinet et par année, alloué en transaction (pas une séquence SQL, pour éviter les trous) ; paramètre cabinet `taux_tva` ; API ; écrans « générer facture », aperçu, impressions facture et mémoire de séances (PDF).

Critères d'acceptation PROVISOIRES :
1. Given une PEC CONFIRMEE avec 10 séances EFFECTUE à 11,500 DT TTC, When je génère la facture, Then le numéro suit le dernier numéro de l'année du cabinet (ex. fictif 2026/0001), le TTC est 115,000 DT, le HT 107,477 DT et la TVA 7,523 DT (HT = TTC / 1,07 arrondi au millime ; TVA = TTC - HT ; calcul sur le total de la facture) [H15].
2. Given une facture déjà générée pour une PEC, When je demande à nouveau la génération, Then aucun nouveau numéro n'est consommé et la facture existante s'ouvre.
3. Given un numéro 2026/0001 attribué, When je génère la facture suivante de l'année, Then elle reçoit 2026/0002 sans trou, même si deux utilisateurs génèrent en parallèle [H17].
4. Given une facture générée à tort, When je l'annule, Then son numéro reste utilisé (statut ANNULEE, motif et auteur tracés) et n'est jamais réattribué ; la PEC peut recevoir une nouvelle facture avec un nouveau numéro [H17, à valider avec un comptable].
5. Given une PEC avec des séances HORS_ACCORD, When je génère la facture, Then ces séances sont exclues du montant et listées à part « non facturables ».
6. Given une PEC, When je demande « Imprimer mémoires de séances », Then le PDF liste les dates des séances EFFECTUE, le nombre, la première et la dernière séance, la fréquence et le patient.
7. Given une facture, When l'ouvre le kiné, Then l'accès est audité ; la secrétaire n'y a pas accès [H11].
8. Given une année qui change, When je génère la première facture de janvier, Then la numérotation repart à 0001 pour la nouvelle année [D FK 3].

Démo (quand débloquée) : confirmer une PEC de 10 séances faites, générer la facture, imprimer facture et mémoire de séances.

---

## S7a. Déclaration CNAM : regroupement de factures, impressions, alerte « à déclarer », suivi dépôt/remboursement
Priorité : Must. Pourquoi : le dépôt des factures en lots à la CNAM et le remboursement tardif sont la douleur n°1 sourcée ; sans déclaration on n'a pas la parité avec Kine PRO ni la visibilité de trésorerie.
Sources : FK 5 (déclaration : code DEC/mois/année/n°, résumé HT/TVA/TTC, statuts Brouillon/Confirmée/Déposée/Terminée, impressions [O]) ; FK 6 (lots, bureau [D]) ; BK « Paiement CNAM » [S 2017, S 2026] ; SY opportunité 2. Hypothèses : H2, H16 (lots avec 6 à 12 mois de décalage), H18 (bureau), H20 (prestataire par praticien).
Statut : BLOQUÉE EN ATTENTE DES RÉPONSES DE LA SŒUR, avec un palier minimal débloquable. Critères PROVISOIRES.

### Questions bloquantes (règles de regroupement et de dépôt)
- QO-31 Bureau : l'en-tête porte un bureau constant (bureau de dépôt du cabinet) et chaque ligne le bureau de l'assuré [D]. La déclaration se regroupe-t-elle par bureau de dépôt, par bureau d'assuré, ou sans règle ? Pourquoi le bureau de la déclaration diffère-t-il du code PEC [O] ?
- QO-37 Prestataire : un identifiant prestataire par praticien ? Un cabinet à plusieurs kinés dépose-t-il une déclaration par praticien ?
- QO-43 Regroupement : qui décide du lot (par mois, par nombre de factures, par date de dépôt) ? Les déclarations sont déposées 6 à 12 mois après les séances [D] : est-ce un choix ou une contrainte ?
- QO-28 Délai légal : existe-t-il un délai de dépôt après les séances (au-delà duquel la CNAM refuse) ? Valeur du seuil d'alerte par défaut.
- QO-26 Dépôt : où dépose-t-on (portail E-CNAM, bureau, support physique) ? Que signifie « Déposée » concrètement ?
- QO-36 Rejet : motifs fréquents, circuit de correction, nouvelle facture ou même numéro ?
- QO-35 Lien des statuts : déposer une déclaration passe-t-il ses PEC à « Déposée » ? « Terminée » = toutes remboursées ? [H FK 5]

### Palier minimal débloquable sans réponses
Une déclaration = regroupement MANUEL de factures confirmées choisies par le kiné, avec totaux, impressions et statuts ; l'alerte « à déclarer » utilise un seuil configurable (défaut à fixer, pas de valeur légale affirmée) ; aucune règle automatique de regroupement par bureau ni par prestataire. Dépend de S6b (factures), donc S7a n'est livrable qu'après S6b.

Tranche (provisoire) : table declaration (code DEC/mois/année/n°, praticien_id NOT NULL, bureau_depot, statut BROUILLON/CONFIRMEE/DEPOSEE/TERMINEE, date_depot) ; declaration_facture ; pec.statut_cycle passe à DEPOSEE puis REMBOURSEE, pec.date_remboursement et montant reçu ; paramètres cabinet : bureau_depot, seuil d'alerte « à déclarer » ; API ; écrans « à déclarer », déclarations, détail avec impressions (déclaration, factures, mémoires de séances).

Critères d'acceptation PROVISOIRES :
1. Given trois PEC CONFIRMEE avec une facture chacune de 115,000 DT TTC (HT 107,477, TVA 7,523), When je crée une déclaration et y ajoute ces trois factures, Then le résumé affiche TTC 345,000, HT 322,431 et TVA 22,569 (somme des lignes, sans recalcul global) et le statut est BROUILLON.
2. Given une facture déjà incluse dans une déclaration, When je crée une seconde déclaration, Then cette facture n'est plus proposée (pas de double déclaration).
3. Given une déclaration BROUILLON, When je la confirme, Then ses factures et PEC ne sont plus modifiables et le code DEC/mois/année/n° est attribué.
4. Given une déclaration CONFIRMEE, When je saisis la date de dépôt, Then son statut passe à DEPOSEE et ses PEC passent à statut_cycle DEPOSEE [H FK 5, QO-35].
5. Given une PEC DEPOSEE, When je saisis la date de remboursement et le montant reçu égal au montant facturé, Then la PEC passe à REMBOURSEE ; Given toutes les PEC d'une déclaration REMBOURSEE, Then la déclaration passe à TERMINEE [H].
6. Given un remboursement partiel (par exemple 100 DT reçus sur 115), When je l'enregistre, Then l'écart de 15 DT est visible et la PEC reste DEPOSEE avec un indicateur « partiel » [H, QO-36].
7. Given des PEC CONFIRMEE avec facture non déclarée dont la dernière séance date de plus de N jours (N configurable), When j'ouvre l'écran « à déclarer », Then elles sont listées avec l'ancienneté et un indicateur d'alerte ; aucune échéance légale n'est affichée tant que QO-28 n'est pas levée.
8. Given des déclarations DEPOSEE depuis plus de 30 jours (seuil configurable, délai de paiement 1 mois [S 2017]), When j'ouvre le tableau des paiements en attente, Then elles sont signalées « en retard » avec le nombre de jours et le total dû par la CNAM par ancienneté.
9. Given une déclaration, When je demande « Imprimer la déclaration », « Imprimer les factures » ou « Imprimer les mémoires de séances », Then chaque PDF regroupe toutes ses factures (réutilise S6b).
10. Given la création, la confirmation ou la consultation d'une déclaration, When elle a lieu, Then elle est auditée et l'accès est réservé au kiné.

Démo (quand débloquée) : créer une déclaration de trois factures, la confirmer, imprimer, la marquer déposée puis en retard, enregistrer un remboursement.

---

## S7b. Générateur du fichier de déclaration (conditionnel, hors MVP)
Priorité : Could, conditionnel. Pourquoi : si la sœur dépose aujourd'hui un fichier et non du papier, c'est ce qui rend l'appli utilisable sans Kine PRO ; sinon c'est un confort.
Sources : FK 6 (structure du fichier [O/D], lignes d'en-tête et de facture) ; FK 7 (aucune spécification publique [S absence]) ; QT C5. Hypothèse : H21 (format non confirmé comme officiel CNAM).
Statut : BLOQUÉE ET HORS MVP. Aucun code, aucun nom de fonction « compatible CNAM » dans l'interface tant que QO-25 et QO-40 ne sont pas levées.

### Questions bloquantes
- QO-25 Acceptation : le format est-il accepté tel quel par la CNAM ou propre à l'éditeur ? Qui l'a demandé ?
- QO-40 Fichier de référence : un exemple dont les valeurs sont remplacées par des valeurs bidon, ou la liste exacte des champs (positions, longueurs, champs facultatifs).
- QO-27 Champs inexpliqués : sens du code constant « 71 » et du champ « 01 » ; sens du doublon de HT ; unité du total d'en-tête (centimes ou millimes : les analyses divergent [D]).
- QO-26 Dépôt du fichier : portail, E-CNAM, bureau.
- QO-31 Bureau d'en-tête (dépôt) et de ligne (assuré).
- QO-32 Composition du n° d'assuré à 12 chiffres par rapport à racine + clé.

### Ce qui est déjà déduit [D] et pourra servir de critères une fois validé
Fichier texte à largeur fixe ; 1 ligne d'en-tête + 1 ligne par facture ; dates aaaammjj ; montants en millimes sur 10 chiffres (TTC, HT, HT, TVA) ; compteur de l'en-tête = nombre de lignes ; total de l'en-tête = somme des TTC des lignes ; n° de facture continu sur l'année à travers les déclarations ; bureau d'en-tête constant, bureau de ligne = assuré ; n° d'assuré (12 chiffres) pris sur la PEC.

Critères d'acceptation PROVISOIRES (à réécrire avec le fichier de référence) :
1. Given une déclaration CONFIRMEE de 3 factures, When je génère le fichier, Then il contient 1 ligne d'en-tête et 3 lignes de facture, le compteur d'en-tête vaut 3 et le total d'en-tête vaut la somme des TTC des lignes (dans l'unité confirmée par QO-27).
2. Given une facture de 115,000 DT, When le fichier est généré, Then son montant TTC est écrit `0000115000` (millimes, 10 chiffres, zéros à gauche) et ses dates au format aaaammjj.
3. Given une PEC sans n° d'assuré complet ou sans bureau, When je génère, Then la génération est refusée et liste les PEC incomplètes.
4. Given une déclaration BROUILLON, When je demande le fichier, Then c'est refusé (seule une déclaration CONFIRMEE s'exporte).
5. Given le fichier généré, When je le compare à un fichier de référence anonymisé fourni par la sœur (test de non-régression golden file), Then les octets sont identiques hors valeurs.
6. Given la fonction d'export, When la validation CNAM n'est pas acquise, Then elle est désactivée par un drapeau de configuration et l'interface n'affiche aucune promesse de compatibilité.
7. Given la génération du fichier, When elle a lieu, Then elle est auditée et le fichier contient des données de santé traitées comme telles (pas de stockage durable non chiffré).

Démo (quand débloquée) : générer le fichier d'une déclaration fictive et le comparer au fichier de référence.

---

## Couverture des sources (traçabilité)

| Besoin source | Story |
|---|---|
| Journal d'accès, rôles, chiffrement (RG) | S1, S2 |
| Journal d'accès lisible avec le patient concerné (RG) ; décision CEO v0.3 | S1 (critères 8-10) |
| Consentement tracé (RG) ; absence chez Kine PRO (FK 1) | S2, S4-13 |
| Dossier patient (BK) ; formulaire et n° d'affiliation sur la PEC (FK 1) | S2 + amendement |
| Séries de séances (BK) ; responsable (FK 2) | S3, S1c |
| Séances autorisées/faites, accord réduit, accord tardif (BK S 2017) ; code PEC, qualité, statuts (FK 3) | S4 |
| Bilans, compte-rendu (BK) | S5 |
| Reste à charge, tarif, reçus (BK) ; reste à payer (FK 2) | S6a |
| Facture numérotée, TVA, mémoires de séances (FK 3, FK 4) | S6b |
| Déclaration, lots, alerte à déclarer, paiement CNAM retardé (FK 5, FK 6, BK S 2017/2026) | S7a |
| Fichier de déclaration (FK 6, FK 7) | S7b |
| Rappels SMS, ordonnance scannée, exercices, Import QR, RH | Hors MVP, voir PRD section 5 |
