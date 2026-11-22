# User stories du MVP

Voir `PRD.md` (v0.5) pour le contexte, les hypothèses H1...H27 et le hors-MVP. Sources : fichiers de `docs/recherche/` (BK = besoins-kine, RG = reglementation, SY = synthese, CO = concurrents, QT = questions-terrain, FK = flux-kinepro, OC = observations-kinepro-complement, RB = ref-bureaux-cnam). Les questions ouvertes sont numérotées QO-n dans `questions-ouvertes.md`. Dette de S1 : `dette-technique.md`.

Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (y compris des 3 fichiers « Freed » analysés par le CEO), [C] réponse du CEO « à confirmer par la sœur kiné » (source : CEO, 2026-11-15), [CC] réponse du CEO obtenue auprès du comptable (source : CEO, 2026-11-20, « à faire confirmer par écrit par le comptable avant la première vraie facture »), [H] hypothèse à valider. RIEN de [O], [D], [C] ou [CC] n'est confirmé par la sœur kiné ni, pour [CC], par écrit par le comptable. Tous les exemples de ce document sont fictifs.

## Journal des changements

### v0.5 (2026-11-20) : réponses du comptable (via le CEO) et enseignements des captures Kine PRO

| Story | Changement | Pourquoi | Testabilité |
|---|---|---|---|
| S3 | Critère 17 ajouté : jours fériés sautés dans une série (PROPOSÉ, petit ajout de périmètre, décision du CEO en attente). Durée par défaut : lien avec le catalogue d'actes (décision 5). | OC 3 [O], H27 | Critère 17 testable une fois décidé. |
| S4 | Critère 18 inscrit (bureau choisi dans la liste de référence, code inconnu = avertissement non bloquant, demandé par l'architecte, plan S4 v0.2, ADR-026). Critère 19 ajouté (séances rétroactives : rattachement après coup sans « hors accord » à tort). Critère 20 ajouté (valeurs de qualité). Type de PEC ATMP : hors MVP. | OC 1 [O/D], RB, plan S4 | Critères 18 à 20 testables sans nouvelle réponse. |
| S6a | Encaissement et suivi des paiements : inchangés. Le DOCUMENT remis à un patient hors CNAM est une facture numérotée avec TVA [CC] : critères 2, 6 et 8 réécrits conditionnellement au découpage S6a/S6b (décision 4) ; critère 11 ajouté (méthodes de paiement) ; QO-38 retirée des blocages. | QO-38 [CC] ; OC 3 | Critère 8 : n'est plus « provisoire sur QO-38 », devient dépendant du découpage. |
| S6b | QO-29, QO-30, QO-38 levées [CC] ; bloquée UNIQUEMENT par QO-42 (contenu légal). Critère 1 : format d'affichage n°/année. Critère 4 réécrit (annulation par avoir). Critères 10 à 12 ajoutés (facture hors CNAM, suite unique, aucune suppression). Critères 2, 3, 8 passent de PROVISOIRES à testables. | QO-29, QO-30, QO-38 [CC] | Critères 1 à 12 testables avec mentions provisoires ; la forme finale du gabarit attend QO-42. |
| S7a, S7b | S7a : note sur la suite de numéros (une seule suite pour le cabinet, factures hors CNAM non déclarées). S7b : code « 71 » probablement code d'acte [D] ; bureau d'en-tête = dépôt [D] ; n° d'assuré à 12 chiffres [O/D] ; ne pas asserter la continuité des numéros dans un fichier. | QO-27, QO-31, QO-32, H17 | Inchangée (attend le fichier de référence). |
| S5 | Texte inchangé. Encadré « Enseignements v0.5 » (pistes hors MVP, sans critères). | OC 4 | Aucune. |

### v0.4 (2026-11-15) : réponses de terrain du CEO (à confirmer par la sœur kiné)

| Story | Changement | Pourquoi | Testabilité |
|---|---|---|---|
| S1 | Texte inchangé. Note : la sœur travaille seule, secrétaire non prioritaire (matrice H11 provisoire). | QO-17 [C] | Inchangée. |
| S2 | Champs : CIN OU passeport (chiffré) ; médecin prescripteur ou pathologie ; n° d'affiliation et qualité FACULTATIFS (patient hors CNAM). Critère 7 réécrit (CIN/passeport chiffrés ; affiliation chiffrée si présente) ; critères 11 à 14 ajoutés. | QO-15, QO-38 [C] | Critères 11 à 13 testables dès S2. Critère 14 (indicateur « fiche incomplète ») dépend d'une décision du CEO. Critères 8, 9 inchangés (valables seulement si une affiliation existe). |
| S3 | Durée de créneau par série ou par séance, durée par défaut paramétrable au cabinet ; conflit calculé sur la durée réelle ; série sans PEC possible. Critères 11 à 16 ajoutés. À faire vérifier par l'architecte (plan-S3). | QO-13, QO-38 [C] | Nouveaux critères testables. Critère 2 (conflit) et 10 (concurrence) à rejouer avec des durées différentes. |
| S4 | DÉBLOQUÉE : « Confirmée » = validation interne par le kiné, pas un accord CNAM. Critère 12 RÉÉCRIT (ne dépend plus d'un accord) ; critères 16 et 17 ajoutés (patient sans PEC ; DEPOSEE/REMBOURSEE non posés par S4). | QO-35, QO-38 [C] | Critère 12 devient TESTABLE (était conditionné). |
| S5 | PROPOSÉ HORS MVP, décision du CEO en attente. Texte inchangé. | Règle v0.3 : S7b Must => S5 sort | Aucune. |
| S6a | Tous les patients, avec ou sans CNAM ; critère 6 précisé ; critère 10 ajouté ; critère 1 en 11,5 DT. | QO-38, QO-8 [C] | Critères 6 et 10 testables. |
| S6b | TVA paramétrable, 7 % par défaut ; critère 9 ajouté (paramètre, taux mémorisé par facture). | QO-30 [C] | Critères 1 et 9 testables avec taux paramétré. |
| S7a | Impressions SECONDAIRES (critère 9 passe en « Could » de la story) ; critère 11 ajouté (factures liées à une PEC uniquement) ; « Déposée » = fichier remis sur clé USB (hypothèse). QO-26 retirée des bloquantes. | QO-26, QO-38 [C] | Critère 11 testable. Critère 9 sans impact sur la démo. |
| S7b | COULD -> MUST. QO-26 répondue (clé USB). Critères 8 et 9 ajoutés (interface ADR-019 ; fichier à copier sur clé). | QO-26 [C], ADR-019 | Critères 8 et 9 testables sans le fichier de référence ; critères 1, 2, 5 attendent QO-40. |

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
- Aucune donnée réelle (patients, n° d'assuré, codes PEC, n° de facture, identifiant prestataire, compte bancaire du cabinet, contenu des fichiers Freed) dans le dépôt, les tests ou les démos.
- Le praticien est toujours renseigné (NOT NULL) sur séries, rendez-vous et PEC ; pour un cabinet à un seul kiné il est rempli automatiquement et aucun sélecteur n'est affiché. DÉCIDÉ.
- Un patient peut ne pas être à la CNAM [C, QO-38] : aucune story hors S4 et S7 ne suppose l'existence d'une PEC.
- (v0.5, [CC]) Une facture émise n'est jamais supprimée ni renumérotée ; son numéro reste utilisé même si elle est annulée.

## Index

| # | Story | MoSCoW | Statut | Dépend de | Hypothèses | Sources |
|---|---|---|---|---|---|---|
| S1 | Connexion sécurisée, rôles, audit | Must | LIVRÉE (back et front) ; amendement v0.3 (critères 8-10) à faire ; dette : `dette-technique.md` | - | H8, H10, H11 | RG implications ; SY piste 1 ; QO-17 [C] |
| S1c | Comptes KINE multiples (droits complets) | Conditionnel, hors compte MVP | Droits DÉCIDÉS ; livraison conditionnelle à QO-14 et QO-37 | S1 | H5b, H20 | FK 2, FK 6 ; ADR-020 |
| S2 | Fiche patient + consentement | Must | À faire / prête (critères mis à jour v0.4) | S1 | H4, H8, H13 | BK dossier patient ; RG consentement ; FK 1 ; QO-15, QO-38 [C] |
| S3 | Agenda avec série de séances | Must | À faire / prête ; durée variable à faire vérifier par l'architecte ; S3-17 (jours fériés) en attente de décision | S2 | H5, H5b, H23, H27 | BK agenda ; FK 2 ; OC 3 ; QO-13, QO-38 [C] |
| S4 | PEC : autorisées / faites / restantes + statuts | Must | DÉBLOQUÉE, prête après S3 (plan S4 v0.2) ; critères 18 à 20 ajoutés v0.5 | S3 | H1, H2, H3, H13, H14, H19, H24 | BK prise en charge [S 2017] ; FK 3 ; OC 1 ; RB ; QO-35 [C] |
| S5 | Séance : compte-rendu + bilan simple | Should, PROPOSÉ HORS MVP (décision du CEO en attente) | Prête après S3 si le CEO la garde | S3 | H6 | BK bilans ; SY piste 5 ; OC 4 |
| S6a | Encaissement, suivi des paiements, document remis, caisse du jour | Must | Prête pour l'encaissement ; facture hors CNAM selon le découpage (décision 4) | S3 (S4 pour la part CNAM ; S6b selon découpage) | H3, H7, H11, H12 | BK tarifs ; QT Q7 ; QO-38 [CC] ; OC 3 |
| S6b | Facture numérotée (HT/TVA/TTC), facture PEC et hors CNAM, impressions facture et mémoires de séances | Must | BLOQUÉE UNIQUEMENT PAR QO-42 (contenu légal) ; gate de mise en production : confirmation écrite du comptable | S4 pour la facture PEC ; S3 pour le moteur (selon découpage) | H3, H7, H15, H17 | FK 3, FK 4 ; QT C3, C7 ; QO-29, QO-30, QO-38 [CC] |
| S7a | Déclaration CNAM : regroupement de factures, alerte « à déclarer », suivi dépôt/remboursement ; impressions secondaires | Must | BLOQUÉE en attente de la sœur (palier minimal débloquable) | S6b | H2, H16, H18, H20 | FK 5 ; QT C5, C9 ; SY opportunité 2 ; QO-26 [C] |
| S7b | Générateur du fichier de déclaration (clé USB), derrière une interface ADR-019 | Must (depuis v0.4) | BLOQUÉE (fichier de référence QO-40, QO-25 ; QO-27 et QO-32 en partie éclairées) | S7a | H21, H22 | FK 6, FK 7 ; QT C5 ; QO-26 [C] |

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
14. (À DÉCIDER PAR LE CEO, décision en attente, proposition du PO) Given une fiche sans pièce d'identité ou sans prescripteur/pathologie, When j'ouvre la fiche, Then un indicateur non bloquant « fiche incomplète » liste les champs manquants. Alternative : rendre ces champs obligatoires à l'enregistrement. Raison de la proposition : l'objectif O3 (créer un patient et une série en moins de 2 min) ne supporte pas de blocage à la première visite.

Le tableau d'impact technique est en section « Impacts sur S1 à S3 ».

---

## S3. Agenda avec série de séances
Priorité : Must. Pourquoi : le quotidien du kiné est une série de séances rapprochées, l'agenda est l'écran de travail de lundi.
Sources : BK « Agenda » ; SY piste 3 ; FK 2 (champ « responsable ») ; OC 3 (jours fériés) ; ADR-020 ; QO-13 et QO-38 [C]. Hypothèses : H5 (revue), H5b (décidé : `praticien_id` NOT NULL), H23 (durée variable), H27 (jours fériés).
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

Critère ajouté en v0.5 (PROPOSÉ : petit ajout de périmètre, DÉCISION DU CEO EN ATTENTE, voir questions-ouvertes décision 6) :
17. Given le cabinet a marqué le 2026-12-25 comme jour férié (date et libellé saisis dans une liste du cabinet) et une série de 10 séances dont une date tombe ce jour, When je crée la série, Then cette date n'est PAS planifiée, l'écran la signale (« jour férié : séance non planifiée ») et la séance est décalée au prochain créneau habituel, de sorte que la série compte toujours 10 séances [O OC 3 : menu Jours fériés ; H27, QO-47 : le décalage est une hypothèse, à confirmer par la sœur]. Given aucun jour férié saisi, Then la création est inchangée (critères 1 à 16). Sans décision du CEO, S3 est livrée sans ce critère.

Note (v0.5, catalogue d'actes, décision 5 en attente) : la durée par défaut du cabinet (critères 11 et 12) est le seul mécanisme de durée par défaut du MVP ; si le CEO retient un catalogue d'actes minimal, la durée par défaut deviendrait celle de l'acte choisi (Kine PRO : acte « Kinésithérapie », 30 min [O]). Aucune table d'actes n'est ajoutée à S3 sans cette décision.

Démo : créer une série de 10 séances pour un patient, changer la durée d'une séance, déplacer l'une d'elles, puis créer une série pour un patient sans PEC.

---

## Impacts sur S1 à S3

S1 est livrée ; S2 et S3 ne sont pas codées. Les impacts sur S2 et S3 sont intégrés au développement (critères ci-dessus), sans migration corrective ; seul S1 a un impact sur du code existant.

| Story | Impact | Gravité | Pourquoi |
|---|---|---|---|
| S1 (amendement audit) | DÉCIDÉ. Critères 8 à 10 : le journal affiche le nom du patient, calculé à la lecture (port `NomsPatients` d'`audit`, implémenté par `patient`, ADR-006 amendement), jamais stocké ; lecture réservée à `AUDIT_LIRE`. Impact sur le code livré : (a) la réponse de l'API du journal et l'écran gagnent un champ calculé ; (b) `audit_log` INCHANGÉE ; (c) testable seulement quand S2 est livrée ; (d) contrat `openapi.yaml` du journal : champ ajouté, rétro-compatible ; (e) la consultation du journal est auditée. À faire AVANT ou AVEC S2 : voir `dette-technique.md`. | Faible à moyenne | Décision CEO ; RG « journal d'accès ». |
| S1c | Droits complets du KINE pour un collaborateur ; `RoleCreable` étendu à KINE, garde-fou du dernier KINE actif, MFA obligatoire (S1b). Conditionnelle à QO-14 et QO-37. | Moyenne, seulement si multi-praticiens | FK 2 ; H20 ; ADR-020. |
| S2 | Critère 5 assoupli pour les ayants droit ; v0.4 : affiliation et qualité facultatives, CIN OU passeport, prescripteur ou pathologie (critères 11 à 14). | Faible | n° d'assuré partagé [D] ; QO-15, QO-38 [C]. |
| S3 | `praticien_id` NOT NULL (décidé) ; v0.4 : durée par série et par séance, durée par défaut au cabinet, conflit calculé sur l'intervalle réel, `pec_id` nullable (critères 11 à 16). v0.5 : critère 17 (jours fériés) proposé. | Moyenne (contrainte d'exclusion et modèle de durée) | QO-13 [C] ; ADR-012/020 ; OC 3. |
| TVA (S6b) | v0.4 : le taux de TVA est un paramètre cabinet, 7 % par défaut ; ADR-017 amendé v0.3 par l'architecte. v0.5 : confirmé [CC], facturé à la CNAM. | Faible (S6b non codée) | QO-30 [CC]. |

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
5. (v0.5, LIVRÉ en S3b le 2026-11-21, voir plan-S3b) Table de jours fériés par cabinet (date, libellé), saut à la génération de la série ; jamais de date fériée préremplie par le code sans source.

---

## S4. PEC (prise en charge CNAM) : autorisées, faites, restantes
Priorité : Must. Pourquoi : c'est le cœur du problème CNAM (séance hors accord = perte sèche, médecin contrôleur qui réduit) ET le contenant dont dépendent la facture et la déclaration (S6b, S7a).
Sources : BK « Prise en charge CNAM » [S 2017] et « Tarifs » ; FK 3 (champs et statuts de la PEC [O]) et FK 8 ; OC 1 (séances rétroactives, qualité) ; RB (bureaux) ; `docs/architecture/plan-S4-prise-en-charge.md` v0.2 et ADR-026 ; QO-35 et QO-38 [C, CEO, à confirmer par la sœur]. Hypothèses : H1, H2, H3, H13, H14, H19, H24.
Statut : DÉBLOQUÉE (QO-35 répondue le 2026-11-15) ; prête après S3. Ne concerne que les patients AVEC une PEC ; un patient hors CNAM n'a ni PEC ni compteur. Un seul type de PEC dans le MVP (le type ATMP observé [O/H] est hors MVP tant que QO-46 n'est pas répondue).

### Décisions de modélisation (v0.2, mises à jour v0.4 et v0.5)
- Compteur « restantes » : il suit la PEC [H19]. L'entité « prestation » de Kine PRO n'est PAS créée au MVP : la série de séances (S3) joue le rôle de « programmé », le rendez-vous rattaché à la PEC celui de « affecté », et EFFECTUE celui de « réalisé » [D, QO-34].
- Trois statuts DISTINCTS sur la PEC [H14, v0.4 : QO-35 répondue] :
  (A) accord CNAM : EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE [S 2017] ;
  (B1) suivi interne : BROUILLON, CONFIRMEE. CONFIRMEE = validation interne par le kiné, PAS un accord CNAM [C] ;
  (B2) cycle CNAM : DEPOSEE, REMBOURSEE, posés par S7a (déclaration déposée, remboursement), jamais par S4.
  Les deux axes (suivi interne, cycle CNAM) restent séparés dans le modèle ; l'alternative « Confirmée = accord reçu » est ÉCARTÉE. (Le plan S4 v0.2 les porte par une colonne linéaire ; écart accepté par le PO tant que l'API garde le vocabulaire des deux axes.)
- Une PEC est rattachée à un patient et à un responsable (praticien), OBLIGATOIRE (`responsable_id` NOT NULL), rempli automatiquement pour un cabinet à un seul kiné [H5b, DÉCIDÉ].
- (v0.5) Les séances précèdent souvent la date d'édition du document de PEC [O OC 1] : le rattachement d'un rendez-vous ou d'une série à une PEC se fait à tout moment, y compris après les séances (S4-19).

Tranche : table prise_en_charge (patient, responsable_id NOT NULL, code = bureau_cnam + année + n° d'ordre unique par cabinet, qualité ASSURE/CONJOINT/AUTRE [O, QO-33], n° d'affiliation racine + clé chiffrés avec index aveugle, nom de l'assuré si différent du patient, séances prescrites, séances autorisées, statut_accord, statut_cycle (BROUILLON/CONFIRMEE, puis DEPOSEE/REMBOURSEE posés par S7a), tarif CNAM par séance en millimes, fréquence indicative, référence ordonnance) ; référentiel en lecture seule des 57 bureaux CNAM (ADR-026) ; rendez_vous.pec_id (nullable) ; compteurs calculés ; première et dernière séance calculées [D] ; API ; écran PEC dans la fiche patient et pastille dans l'agenda.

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
12. (RÉÉCRIT v0.4, TESTABLE ; DÉCIDÉ par le CEO le 2026-11-21 : confirmation sans accord requis) Given une PEC BROUILLON complète (code, n° d'assuré, séances prescrites > 0, tarif), When je la confirme, Then le statut de suivi = CONFIRMEE, le statut d'accord est INCHANGÉ (confirmer n'est pas un accord CNAM), le cycle CNAM reste vide, et, après confirmation, le nombre d'autorisées et l'accord restent modifiables tandis que le tarif et les champs figés refusent tout écart (409 PEC_FIGEE). La confirmation n'exige PAS un accord reçu ; l'ancien prérequis « autorisées > 0 » est retiré. Le plan S4 v0.2 ajoute : n° d'assuré complet (racine ET clé), tarif > 0, refus d'une PEC REFUSEE.
13. Given un patient sans consentement, When je crée une PEC, Then un avertissement non bloquant « consentement non recueilli » est affiché avec un lien vers la fiche.
14. Given un cabinet avec un seul kiné, When je crée une PEC, Then le responsable est ce kiné sans saisie (responsable_id jamais vide) ; Given plusieurs kinés, Then le responsable est un champ obligatoire pour une secrétaire et vaut le kiné connecté par défaut pour un KINE [H5b, DÉCIDÉ].
15. Given la lecture ou la modification d'une PEC, When elle a lieu, Then elle est auditée (n° d'assuré chiffré au repos, jamais dans les logs).

Critères ajoutés en v0.4 :
16. Given un patient sans PEC (hors CNAM) [C, QO-38], When j'ouvre sa fiche et son agenda, Then aucun compteur ni alerte PEC n'apparaît, aucune erreur, et l'action « Créer une PEC » reste disponible.
17. Given une PEC CONFIRMEE, When j'essaie depuis S4 de la passer à DEPOSEE ou REMBOURSEE, Then c'est impossible : ces états ne sont posés que par la déclaration (S7a) [C, QO-35 : axes séparés].

Critères ajoutés en v0.5 :
18. (Demandé par l'architecte, plan S4 v0.2, ADR-026 ; source RB, observé non officiel) Given je crée ou modifie une PEC, When je choisis le bureau CNAM, Then je le sélectionne dans la liste de référence des bureaux (57 bureaux, recherche insensible à la casse et aux accents par code ou par nom, par exemple « 13 » ou « ben ») et la PEC affiche le bureau sous la forme « 13 (Ben Arous) » ; Given je saisis un code absent de la liste (par exemple « 99 »), When j'enregistre, Then un avertissement non bloquant « ce bureau n'est pas dans la liste (liste non officielle) : vérifiez le code » s'affiche, la PEC est enregistrée et peut être confirmée (le code seul compte, jamais le nom, pour la déclaration) ; Given un bureau désactivé de la liste, Then son nom reste affiché sur les PEC qui le portent sans avertissement et le sélecteur ne le propose plus. La liste est une donnée de référence en lecture seule, identique pour tous les cabinets, corrigée uniquement par migration.
19. (Séances rétroactives [O/D OC 1, H24, QO-44]) Given un patient dont 3 séances sont déjà EFFECTUE sans PEC (le kiné a soigné avant l'édition du document de PEC) et une PEC créée après coup avec accord EN_ATTENTE, When je rattache la série (ou chaque rendez-vous) à la PEC, Then les 3 séances comptent dans « faites », elles ne sont PAS marquées HORS_ACCORD du seul fait que leur date précède la création ou l'édition de la PEC, et seul le signal « sans accord » de S4-7 s'affiche tant que l'accord est EN_ATTENTE ; Given la PEC accordée avec 8 séances et 3 séances rattachées, Then restantes = 5 ; Given un rattachement qui ferait dépasser les séances autorisées, Then la confirmation « hors accord » de S4-6 est demandée (seul vrai cas hors accord) ; Given une séance rattachée puis détachée, Then les compteurs se recalculent et l'action est auditée. Aucune limite de rétroactivité dans le MVP (QO-44 ouverte) ; aucune comparaison entre la date d'une séance et la date de création de la PEC. Précisions livrées (revue S4) : (a) accord REFUSEE : rattacher ou marquer EFFECTUE demande la confirmation « hors accord » ; (b) un rendez-vous déjà rattaché à une autre PEC doit d'abord être détaché (409 RDV_DEJA_RATTACHE) ; (c) `GET /series?patientId=` liste les séries d'un patient ; (d) série partiellement rattachée : seuls les rendez-vous sans PEC sont touchés ; (e) aucune promotion automatique d'une séance en hors accord ; (f) une séance hors accord n'entre PAS dans « faites » (ADR-024, cf. S4-6).
20. (Qualité [O OC 1, QO-33]) Given le formulaire de PEC, When j'ouvre la liste « Qualité », Then elle propose « Assuré lui-même » (ASSURE), « Conjoint(e) » (CONJOINT) et « Autre » (AUTRE) ; le champ est facultatif ; Given un patient assuré principal, Then « Assuré lui-même » est suggéré ; Given un patient ayant droit, Then aucune suggestion (les listes diffèrent entre fiche patient et PEC). D'autres valeurs (enfant, ascendant) seront ajoutées par migration si la sœur les confirme (QO-33).

Démo : créer une PEC en choisissant le bureau dans la liste, saisir un code inconnu pour voir l'avertissement, rattacher après coup des séances déjà faites, enregistrer un accord réduit, marquer des séances faites, voir l'alerte puis la confirmation de dépassement, confirmer la PEC (validation interne), constater que l'accord n'a pas changé.

Questions bloquantes pour cette story : AUCUNE (QO-35 répondue). Non bloquantes mais à confirmer : QO-32 (n° d'assuré : 12 chiffres = « 00 » + racine + clé [O/D]), QO-33 (listes de qualité), QO-34 (PEC vs prestation), QO-44 (limite de rétroactivité), QO-46 (ATMP, hors MVP), et la confirmation par la sœur du sens de « Confirmée » [C].

---

## S5. Séance : compte-rendu et bilan simple
Priorité : Should. STATUT : PROPOSÉ HORS MVP, DÉCISION DU CEO EN ATTENTE (règle v0.3 : S7b Must => S5 sort pour tenir 8 stories). Le texte ci-dessous est conservé tel quel, sans changement de contenu, au cas où le CEO la garde.
Pourquoi : attendu cliniquement d'un dossier de kiné, mais ne conditionne pas la valeur CNAM/trésorerie.
Sources : BK « Bilans », « Séances » ; SY piste 5 ; CO « dossier patient avec bilans » ; FK 2 ; OC 4. Hypothèses : H6 (EVA + notes suffisent, à confirmer Q4 ; REVUE v0.5 : probablement trop court).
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

### Enseignements v0.5 pour S5 (pistes HORS MVP, aucun critère ; sources OC 4)
- [O] Le bilan de Kine PRO (plateforme Odoo, instance non nettoyée avec des restes de données de démonstration sans rapport) est un modèle PAR RÉGION : par exemple un bilan de 4 pages et environ 30 questions. Types de question : nombre (avec unité et parfois une norme dans le libellé), choix unique, choix multiples, texte long ; obligatoire ou non (tous obligatoires chez eux, défaut ergonomique probable [H]).
- [O] Chaque page se termine par deux notes : une partageable (« Commentaires ») et une privée du kiné (« Notes personnelles »).
- [D] Les mesures numériques répétées dans le temps permettent un graphique d'évolution : piste de différenciation, à tester avec la sœur.
- [D] Spécialité probable du bilan observé : rééducation abdominale et périnéale. Le contenu des questions est du contenu clinique du cabinet ou de l'éditeur : NE PAS LE RECOPIER ; les modèles de notre S5 sont à concevoir avec la sœur (QO-48).
- Sécurité : les réponses sont des données de santé très sensibles : chiffrement de champ avec AAD (ADR-021), avis juridique avant toute donnée réelle.
- Conséquence : S5 « EVA + notes » est sans doute sous-dimensionnée par rapport au bilan attendu ; renforce la recommandation « hors MVP » (décision 1 du CEO).

---

## Proposition de découpage S6a / S6b (v0.5, décision du CEO EN ATTENTE, NON figée)

Constat [CC, QO-38, réponse du 2026-11-20] : pour un patient qui paie tout lui-même (hors CNAM), on remet TOUJOURS une FACTURE avec TVA, pas un simple reçu. Le document du patient hors CNAM est donc une facture numérotée sans trou, annuelle, avec HT/TVA/TTC : c'est le moteur de S6b. S6a (plan v0.1) isolait ce choix derrière `PolitiqueDocumentPatient` (reçu `R-`, BLOQUÉ en attente de QO-38) : la réponse est arrivée, le document n'est plus un reçu pour ce cas.

Trois options, aucune décidée :

| Option | Contenu | Avantages | Inconvénients |
|---|---|---|---|
| A (recommandation du PO, non tranchée) | Premier palier de S6b (« moteur de facture numérotée » : séquence annuelle sans trou, TVA paramétrable mémorisée, avoir, facture d'une séance hors CNAM) livré AVANT S6a. S6a reste « encaissement et suivi des paiements » (paiements, méthodes, caisse, impayés, solde) et remet la facture du palier précédent. S6b palier 2 : facture PEC (CNAM) et mémoires de séances. Ordre : S4, S6b palier 1, S6a, S6b palier 2, S7a, S7b | Un seul moteur de facture pour hors CNAM et PEC ; S6a reste petite ; QO-42 isolée dans un gabarit ; démontrable seule à chaque étape | Retarde l'encaissement (qui existe déjà dans les habitudes de la sœur) d'un palier ; S6b palier 1 ne dépend pas de S4 mais S6a oui |
| B | S6a absorbe la facture hors CNAM (moteur compris) ; S6b = facture PEC + mémoires de séances, réutilisant le moteur | Le « lundi » de la sœur (paiement + bon document) arrive en une story | S6a grossit (risque de non-démontrabilité ; plus grosse tranche du MVP) ; S6b dépendrait d'un moteur livré ailleurs |
| C | S6a livre un justificatif non fiscal provisoire, interdit en production réelle ; S6b suit | S6a rapide | Un patient hors CNAM ne reçoit pas le bon document lundi ; contredit la réponse [CC] ; écartée par le PO |

Dans toutes les options : le MVP reste à 8 stories ; la facture hors CNAM et la facture PEC partagent UNE suite de numéros par cabinet et par année (ADR-016) ; les critères S6b-10 à S6b-12 s'appliquent quelle que soit la story qui livre le moteur ; la mise en production attend QO-42 et la confirmation écrite du comptable. Pour un patient AVEC PEC, le document remis pour sa part (~15 DT) reste à préciser (QO-49) : en attendant, S6a-2 garde un reçu provisoire pour ce seul cas.

---

## S6a. Encaissement, suivi des paiements, document remis et caisse du jour
Priorité : Must. Pourquoi : le reste à charge (~15 DT) est encaissé en espèces à chaque séance, ou la totalité pour un patient hors CNAM ; le kiné doit enregistrer le paiement, remettre le bon document (facture numérotée avec TVA pour un patient hors CNAM [CC], document à préciser pour la part d'un patient avec PEC) et connaître sa caisse.
Sources : BK « Tarifs », « Facturation » ; SY piste 6 ; QT Q7 ; FK 2 (reste à payer, règlements, montant non payé [O]) ; OC 3 (méthodes de paiement [O]) ; QO-38 [CC], QO-8 [C]. Hypothèses : H3, H7, H11, H12.
Statut (lot 2, 2026-11-22) : tranches T1 à T9 LIVRÉES (back, front, recette e2e, revue : feu vert avec réserves, voir `revue-S6a-lot2.md`) ; `GET /encaissements/a-ouvrir` et l'avertissement de rattachement (P2) non livrés (D-58). Prête pour l'encaissement, le suivi et la caisse. Concerne TOUS les patients, avec ou sans CNAM [C, QO-38]. QO-38 est RÉPONDUE [CC] : le document d'un patient hors CNAM est une facture numérotée avec TVA ; sa livraison dépend du découpage (décision 4, section précédente). Plan d'architecte : `docs/architecture/plan-S6a-encaissement-recu.md` v0.2 (journal des écarts : section 15).

En tant que secrétaire, je veux enregistrer le paiement du patient pour une séance effectuée et lui remettre le bon document, afin que le reste à charge (ou le prix complet s'il n'est pas à la CNAM) soit tracé et que la caisse du jour soit juste.

En tant que patient, je veux recevoir un document de ce que j'ai payé (une facture si je ne suis pas à la CNAM), afin d'avoir une preuve de mon paiement.

Tranche : tables paiement_patient (rendez-vous, montant, méthode ESPECES/CHEQUE/VIREMENT, date), calcul du reste à charge = tarif séance - part CNAM (part CNAM = 0 sans PEC) ; document remis (facture S6b pour un patient hors CNAM ; reçu provisoire pour la part d'un patient avec PEC, QO-49) ; API ; écrans encaissement depuis l'agenda, impression du document, caisse du jour.

Critères d'acceptation :
1. Given une séance EFFECTUE d'un patient avec PEC, tarif séance 26,500 DT et part CNAM 11,500 DT (valeurs fictives ; tarif CNAM 11,5 DT TTC [CC, QO-8]), When j'ouvre l'encaissement, Then le reste à charge proposé est 15,000 DT.
2. (RÉÉCRIT v0.5) Given un reste à charge de 15 DT d'un patient AVEC PEC, When j'enregistre 15 DT en espèces, Then un paiement est créé, un reçu numéroté séquentiellement est généré (imprimable) avec nom du patient, date, montant et méthode, et le solde de la séance est 0 [le document exact pour la part d'un patient avec PEC est ouvert, QO-49 : le reçu est PROVISOIRE pour ce seul cas ; le reçu n'est plus valable pour un patient hors CNAM, voir critère 6].
3. Given un paiement partiel de 10 DT, When j'enregistre, Then le solde restant de 5 DT apparaît dans la liste « impayés patients ».
4. Given plusieurs paiements du jour (espèces et chèque), When j'ouvre la caisse du jour, Then je vois le total par méthode de paiement et le total général de la date sélectionnée.
5. Given un paiement saisi par erreur, When je l'annule, Then il n'est pas supprimé : une écriture d'annulation est créée, le document associé est marqué annulé ou compensé selon son type (reçu ANNULE ; pour une facture, jamais supprimée : S6b-4) et l'action est auditée.
6. (RÉÉCRIT v0.5, [CC]) Given un patient sans PEC (hors CNAM) et une séance EFFECTUE de 26,500 DT, When j'ouvre l'encaissement, Then le reste à charge est égal au tarif complet (26,500 DT), aucune part CNAM n'est affichée, le paiement intégral de 26,500 DT solde la séance, ET le document remis est une FACTURE numérotée sans trou avec TVA (HT, TVA, TTC au taux du cabinet, 7 % par défaut), pas un reçu (voir S6b-10). Selon le découpage (décision 4) cette facture est livrée par S6b palier 1 avant S6a (option A) ou par S6a (option B).
7. Given je suis secrétaire, When j'ouvre la caisse, Then j'ai accès à l'encaissement selon le rôle [H11, provisoire] ; les bilans cliniques restent inaccessibles.
8. (RÉÉCRIT v0.5) Given le document imprimé d'un patient hors CNAM, When je l'ouvre, Then il porte la mention « Facture » avec son numéro, et JAMAIS « ne tient pas lieu de facture » ; Given le reçu provisoire d'un patient avec PEC, Then il porte la mention « Reçu de paiement, ne tient pas lieu de facture » [PROVISOIRE : texte et existence de ce reçu dépendent de QO-49 ; le contenu légal de la facture dépend de QO-42].
9. Given un patient dont la PEC a un montant non payé, When j'ouvre sa fiche, Then j'affiche le montant total non payé (équivalent du compteur « montant non payé » de Kine PRO [O FK 1]).
10. (AJOUTÉ v0.4) Given un patient sans PEC et sans tarif préenregistré, When j'ouvre l'encaissement d'une séance, Then le montant est saisi (modifiable) et enregistré ; le tarif d'un patient hors CNAM est inconnu [QO-8, H3] (le cabinet vend aussi des actes non CNAM à d'autres tarifs [O/D OC 2] : le montant saisi les couvre sans catalogue, décision 5).
11. (AJOUTÉ v0.5, [O OC 3 : menu « Méthodes de paiements » ; H12, QO-9]) Given l'écran d'encaissement, When je choisis la méthode de paiement, Then la liste propose Espèces, Chèque, Virement ; Given une méthode, Then elle est enregistrée avec le paiement, apparaît dans la caisse du jour (critère 4) et sur le document. La liste est FIXE dans le MVP ; d'autres méthodes (carte, autre) s'ajoutent par migration si la sœur les cite ; une liste paramétrable par le cabinet est HORS MVP.
12. (À TRANCHER AVEC L'ARCHITECTE, H24) Given une séance encaissée au tarif complet avant d'être rattachée à une PEC (rétroactivité, S4-19), When je la rattache, Then l'application ne modifie pas silencieusement le paiement déjà enregistré ni la facture déjà émise et signale « part CNAM à régulariser » [proposé, non décidé : règle à valider avec le CEO et la sœur].

Démo : encaisser deux séances (une avec PEC, une hors CNAM), obtenir le bon document (reçu provisoire pour la première, facture numérotée pour la seconde), annuler une erreur, lire la caisse du jour.

---

## S6b. Facture numérotée (HT/TVA/TTC), facture PEC et hors CNAM, impressions facture et mémoires de séances
Priorité : Must. Pourquoi : la facture est le document OBLIGATOIRE d'un patient hors CNAM [CC], est portée par la PEC et conditionne toute déclaration à la CNAM (S7a) et le fichier (S7b) ; la numérotation sans trou et la TVA se tiennent en un seul endroit ; l'impression de la facture et du mémoire de séances est le minimum attendu par parité avec Kine PRO.
Sources : FK 3 ; FK 4 (TVA 7 % incluse [D]) ; QT C3, C7 ; QO-29, QO-30, QO-38 [CC, CEO auprès du comptable, 2026-11-20, à faire confirmer par écrit avant la première vraie facture] ; ADR-016, ADR-017. Hypothèses : H3, H7, H15, H17.
Statut : palier 1 (moteur, facture hors CNAM) livré avec S6a ; palier 2 (facture CNAM d'une PEC, mémoire de séances) EN COURS : lot 1 livré (mémoire de séances, aperçu de facturation, lecture seule, contrat 0.9.0), lot 2 à venir (migration V6, génération, avoir, gardes). Plan S6b v0.1, ADR-029. BLOQUÉE EN PRODUCTION UNIQUEMENT PAR QO-42 (contenu légal de la facture, à poser au comptable). QO-29, QO-30 et QO-38 sont RÉPONDUES [CC] et levées. Le développement peut avancer avec un gabarit de mentions PROVISOIRE ; la mise en production attend QO-42 et la confirmation écrite du comptable (gate).

### Réponses obtenues [CC] (RÉPONDUE le 2026-11-20, source : CEO, à faire confirmer par écrit par le comptable avant la première vraie facture)
- QO-30 TVA : OUI, 11,5 DT par séance TTC, TVA de 7 % incluse, facturé à la CNAM. Le taux reste un PARAMÈTRE du cabinet (7 % par défaut, mémorisé par facture). Remplace « jamais de valeur par défaut dans le code » (ADR-017 amendé v0.3).
- QO-29 numérotation : SANS TROU, y compris quand on « supprime » une facture [réponse AMBIGUË]. Interprétation retenue par le PO, À CONFIRMER PAR LE COMPTABLE : on ne supprime jamais une facture ; une annulation se fait par une écriture inverse (avoir ou facture d'annulation) et le numéro reste utilisé. La numérotation repart à 1 chaque année (séquence annuelle ; forme observée « n°/année »).
- QO-38 hors CNAM : pour un patient qui paie tout lui-même, on remet TOUJOURS une facture AVEC TVA, pas un simple reçu.

### Question bloquante restante (à lever avant la mise en production de la facture)
- QO-42 Contenu : (a) mentions légales obligatoires de la facture d'un kiné (au comptable) ; (b) la facture CNAM porte-t-elle seulement la part CNAM (séances x 11,5 DT) ou le total payé (part CNAM + part patient) ? (à la sœur).
Moins critiques, non bloquantes : QO-34 (moment de génération de la facture PEC : le MVP la génère à la demande depuis une PEC CONFIRMEE) ; QO-8 (tarif conventionné vs non conventionné) ; QO-49 (unité de facturation hors CNAM : par séance, par paiement, par série ; document de la part patient d'un patient avec PEC) ; l'avoir a-t-il sa propre suite de numéros (comptable, QO-29 point 2).

### Palier livrable (selon la décision 4 du CEO, voir « Proposition de découpage »)
1. Moteur de facture numérotée (séquence annuelle par cabinet, sans trou, TVA paramétrable mémorisée, avoir) et facture d'un patient hors CNAM (sans PEC) : ne dépend que de S3. Mentions PROVISOIRES jusqu'à QO-42.
2. Facture sur PEC CONFIRMEE (avec S4) et impression du MÉMOIRE DE SÉANCES d'une PEC (liste datée des séances EFFECTUE rattachées ; secondaire depuis que le dépôt se fait par fichier [C, QO-26]). Démontrable seul.

Tranche (provisoire) : table facture (pec_id NULLABLE : une facture hors CNAM n'a pas de PEC ; patient_id ; numéro annuel ; date ; taux_tva appliqué ; montant_ttc, montant_ht, montant_tva ; statut EMISE/ANNULEE ; lien vers l'avoir ou la facture d'annulation) ; compteur de numéros par cabinet et par année, alloué en transaction (ADR-016, séquence FACTURE commune aux factures PEC et hors CNAM) ; paramètre cabinet `taux_tva` (7 % par défaut) ; aucune route de suppression, DELETE retiré au rôle applicatif ; API ; écrans « générer facture », aperçu, impressions facture et mémoire de séances.

Critères d'acceptation :
1. Given une PEC CONFIRMEE avec 10 séances EFFECTUE à 11,500 DT TTC et un taux de TVA du cabinet à 7 %, When je génère la facture, Then le numéro suit le dernier numéro de l'année du cabinet (affichage observé « n°/année », ex. fictif 0001/2026 ; le plan d'architecte affiche 2026/0001 : l'architecte aligne le format, le stockage année + numéro ne change pas), le TTC est 115,000 DT, le HT 107,477 DT et la TVA 7,523 DT (HT = TTC / (1 + taux) arrondi au millime ; TVA = TTC - HT ; calcul sur le total de la facture) [H15, CC]. TESTABLE.
2. Given une facture déjà générée pour une PEC, When je demande à nouveau la génération, Then aucun nouveau numéro n'est consommé et la facture existante s'ouvre (réponse 200, première génération 201). UNE facture ACTIVE par PEC : une séance faite après la facture n'y entre pas (signal « séances non facturées »), la correction est l'avoir puis une nouvelle facture. TESTABLE.
3. Given un numéro 0001/2026 attribué, When je génère la facture suivante de l'année, Then elle reçoit 0002/2026 sans trou, même si deux utilisateurs génèrent en parallèle [CC, H17]. TESTABLE.
4. (RÉÉCRIT v0.5, interprétation « à confirmer par le comptable ») Given une facture émise 0001/2026 générée à tort, When je l'annule, Then une facture d'annulation (avoir) reprenant les montants HT, TVA et TTC en sens inverse est créée avec SON PROPRE numéro, la facture d'origine reste visible avec le statut ANNULEE et conserve son numéro 0001, qui n'est jamais réattribué ; le motif, l'auteur et la date sont tracés ; la PEC ou le patient peut recevoir une nouvelle facture avec un NOUVEAU numéro. [La suite de numéros de l'avoir (même suite que les factures ou suite séparée) est à confirmer par le comptable ; test écrit pour l'option retenue par l'architecte, nom suffixé `_a_confirmer`.]
5. Given une PEC avec des séances HORS_ACCORD, When je génère la facture, Then ces séances sont exclues du montant et listées à part « non facturables » avec leur raison (HORS_ACCORD ; aussi AU_DELA_ACCORD, au-delà des séances autorisées, et ENCAISSEE_HORS_CNAM, séance déjà encaissée hors CNAM). La génération exige un accord ACCORDEE ou REDUITE (hypothèse QO-55). Lot 1 : visible dans l'aperçu.
6. Given une PEC, When je demande « Imprimer mémoires de séances », Then le document imprimé (HTML du navigateur, ADR-023, pas de PDF serveur) liste les dates des séances EFFECTUE NON hors accord, le nombre, la première et la dernière séance, la fréquence PRESCRITE de la PEC et le patient ; non numéroté, recalculé à chaque ouverture. Livré par le lot 1.
7. Given une facture, When l'ouvre le kiné, Then l'accès est audité ; la secrétaire n'y a pas accès [H11] (permissions nommées FACTURE_PEC_GERER et MEMOIRE_SEANCES_LIRE, KINE seulement par défaut, une ligne de la matrice pour changer ; la facture de séance reste accessible à ENCAISSER) (sauf la facture d'un paiement qu'elle encaisse, si le CEO retient l'option B : à trancher).
8. Given une année qui change, When je génère la première facture de janvier (fuseau du cabinet, pas UTC), Then la numérotation repart à 0001 pour la nouvelle année [CC, D FK 3]. TESTABLE.
9. (AJOUTÉ v0.4) Given un cabinet nouvellement créé, When j'ouvre ses paramètres, Then le taux de TVA vaut 7 % ; Given j'ai généré une facture à 7 % puis je règle le taux à 0 %, When je génère une nouvelle facture de 115,000 DT TTC, Then son HT vaut 115,000 DT et sa TVA 0 DT, et la première facture conserve son taux de 7 % (taux mémorisé par facture) ; Given un taux négatif ou supérieur à 100 %, Then le réglage est refusé.
10. (AJOUTÉ v0.5, [CC, QO-38]) Given un patient sans PEC (hors CNAM) dont la séance EFFECTUE de 26,500 DT TTC est encaissée (ERRATUM lot 2 : la facture est ÉMISE AUTOMATIQUEMENT quand le solde de la créance devient nul, ou SUR DEMANDE avant tout paiement ; « payée » n'est donc plus une condition de l'émission, écart 2 du plan S6a section 14), When je génère le document du patient, Then c'est une FACTURE (pas un reçu) numérotée dans la même suite annuelle que les factures PEC, avec TTC 26,500 DT, HT 24,766 DT et TVA 1,734 DT à 7 % (valeurs fictives ; HT = TTC / 1,07 arrondi au millime), le taux 7 % mémorisé, le nom du patient et la date ; Given le patient ne reçoit pas de facture si aucun paiement ni aucune séance effectuée n'existe, Then aucun numéro n'est consommé. [Moment et unité (par séance, par paiement, par série) : QO-49, hypothèse d'implémentation : une facture par séance payée, à valider.]
11. (AJOUTÉ v0.5) Given une facture PEC et une facture hors CNAM émises la même année par le même cabinet, When je consulte les numéros, Then ils forment UNE seule suite continue sans trou (0001, 0002...) [H, suite unique du cabinet] ; Given la déclaration (S7a), Then seule la facture liée à une PEC peut y figurer.
12. (AJOUTÉ v0.5, [CC]) Given une facture émise (ou un avoir), When je cherche une action « supprimer » (écran ou API), Then elle n'existe pas ; Given une tentative de suppression directe en base avec le rôle applicatif, Then elle est refusée (droit DELETE retiré) ; Given un contrôle de continuité des numéros d'un cabinet pour une année, Then aucun trou n'est détecté (alerte sinon, jamais de correction automatique).

Démo (quand débloquée) : générer la facture d'une séance payée par un patient hors CNAM, puis celle d'une PEC de 10 séances faites à 7 %, constater la suite sans trou, annuler une facture par un avoir, changer le taux dans les paramètres et constater que les factures émises ne changent pas.

---

## S7a. Déclaration CNAM : regroupement de factures, alerte « à déclarer », suivi dépôt/remboursement
Priorité : Must. Pourquoi : le dépôt des factures en lots à la CNAM et le remboursement tardif sont la douleur n°1 sourcée ; la déclaration est l'entrée de S7b (fichier).
Sources : FK 5 ; FK 6 ; OC 1 (code de déclaration, séquence annuelle) ; BK « Paiement CNAM » [S 2017, S 2026] ; SY opportunité 2 ; QO-26 [C, CEO, à confirmer par la sœur]. Hypothèses : H2, H16, H18, H20.
Statut : BLOQUÉE EN ATTENTE DES RÉPONSES DE LA SŒUR, avec un palier minimal débloquable. Critères PROVISOIRES. Une déclaration ne reprend QUE des factures liées à une PEC [C, QO-38].
Changement v0.4 : la sœur dépose sur clé USB un fichier Freed, pas de papier [C, QO-26]. Les impressions de la déclaration, des factures et des mémoires de séances deviennent SECONDAIRES (critère 9 : « Could » de la story). Le fichier est livré par S7b (Must).
Note v0.5 : le code de déclaration `DEC/mois/année/n°` a un n° de séquence ANNUELLE, le mois étant celui de création, et toutes les factures d'une déclaration portent la date de création de la déclaration [D OC 1]. La suite de numéros de facture étant unique pour le cabinet (S6b-11), les numéros des factures d'une déclaration ne sont pas forcément consécutifs (les factures hors CNAM n'y figurent pas) [H] ; aucun contrôle de continuité des numéros n'est fait dans la déclaration.

### Questions bloquantes (règles de regroupement et de dépôt)
- QO-31 Bureau : ÉCLAIRÉE (v0.5) : le bureau d'en-tête est celui de DÉPÔT du cabinet, le bureau de ligne celui de l'assuré [D, H18, à confirmer] ; reste la règle de regroupement par bureau ou sans règle.
- QO-37 Prestataire : un identifiant par praticien ? (déclenche aussi S1c ; peu probable, la sœur travaille seule [C])
- QO-43 Regroupement : qui décide du lot (par mois, par nombre de factures, par date de dépôt) ?
- QO-28 Délai légal de dépôt : valeur du seuil d'alerte par défaut.
- QO-36 Rejet : motifs, circuit de correction, nouvelle facture ou même numéro ?
Retirées des bloquantes (v0.4) : QO-26 (dépôt = clé USB avec fichiers Freed [C], une solution en ligne E-CNAM est à confirmer, non bloquant) ; QO-35 (« Confirmée » = validation interne [C]). Reste en hypothèse [H, FK 5] : déposer une déclaration passe ses PEC à DEPOSEE ; « Terminée » = toutes remboursées.

### Palier minimal débloquable sans réponses
Une déclaration = regroupement MANUEL de factures confirmées choisies par le kiné, avec totaux et statuts ; l'alerte « à déclarer » utilise un seuil configurable (défaut à fixer, pas de valeur légale affirmée) ; aucune règle automatique de regroupement. Dépend de S6b (factures), donc S7a n'est livrable qu'après S6b. Les impressions sont facultatives dans ce palier.

Tranche (provisoire) : table declaration (code DEC/mois/année/n°, praticien_id NOT NULL, bureau_depot, statut BROUILLON/CONFIRMEE/DEPOSEE/TERMINEE, date_depot) ; declaration_facture ; pec.statut_cycle passe à DEPOSEE puis REMBOURSEE, pec.date_remboursement et montant reçu (axe cycle CNAM, séparé du suivi interne Brouillon/Confirmée) ; paramètres cabinet : bureau_depot (choisi dans le référentiel des bureaux de S4-18), seuil d'alerte « à déclarer » ; API ; écrans « à déclarer », déclarations, détail ; impressions en second.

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
11. (AJOUTÉ v0.4) Given un patient hors CNAM dont des séances sont payées (facture S6b, ou reçu provisoire S6a) et des patients avec PEC et facture, When j'ouvre « à déclarer » et la sélection de factures d'une déclaration, Then seules les factures liées à une PEC apparaissent ; aucune facture ni paiement hors CNAM n'est jamais proposé [C, QO-38].

Démo (quand débloquée) : créer une déclaration de trois factures, la confirmer, la marquer déposée puis en retard, enregistrer un remboursement ; (secondaire) l'imprimer.

---

## S7b. Générateur du fichier de déclaration (clé USB)
Priorité : MUST (depuis v0.4 ; était Could conditionnelle). Pourquoi : la sœur dépose sur une clé USB les fichiers Freed et rien d'autre, pas de papier [C, QO-26] ; sans fichier généré, l'appli ne remplace pas son outil actuel (H1, O1).
Sources : FK 6 (structure du fichier [O/D]) ; FK 7 (aucune spécification publique [S absence]) ; OC 1 et 2 ; RB ; QT C5 ; QO-26 [C, CEO, à confirmer par la sœur]. Hypothèses : H21 (format non confirmé comme officiel CNAM), H22 (dépôt en ligne E-CNAM, à confirmer).
Statut : BLOQUÉE (pas de code avant le fichier de référence), mais PRIORITAIRE : à débloquer en parallèle de S4 à S7a. Aucun nom de fonction « compatible CNAM » dans l'interface tant que QO-25 et QO-40 ne sont pas levées. Le format est ISOLÉ derrière une interface (ADR-019) : un autre format ou un dépôt en ligne se branchent sans toucher S7a.

### Questions bloquantes
- QO-25 Acceptation : le format est-il accepté tel quel par la CNAM ou propre à l'éditeur ?
- QO-40 Fichier de référence : un exemple dont toutes les valeurs sont bidon, ou la liste exacte des champs (positions, longueurs, facultatifs). Piste : version anonymisée de l'un des fichiers du CEO, ses données réelles ne devant jamais entrer dans le dépôt.
- QO-27 Champs inexpliqués : ÉCLAIRÉE EN PARTIE (v0.5) : le code constant « 71 » est PROBABLEMENT le code de l'acte de kinésithérapie du catalogue d'actes [D, OC 2 ; à confirmer]. Restent : champ « 01 », doublon de HT, unité du total d'en-tête (centimes ou millimes : les analyses divergent [D]).
- QO-32 Composition du n° d'assuré : ÉCLAIRÉE EN PARTIE (v0.5) : 12 chiffres = « 00 » + racine (8) + clé (2, zéro à gauche) [O/D OC 1].
Éclairée (v0.5) : QO-31 : bureau d'en-tête = bureau de dépôt du cabinet [D, déduit], à confirmer.
Retirée des bloquantes (v0.4) : QO-26 (dépôt = clé USB [C]). Reste, non bloquant : une solution en ligne E-CNAM (version juillet 2026) est-elle proposée ? (justifie l'interface ADR-019.)

### Ce qui est déjà déduit [D] et pourra servir de critères une fois validé
Fichier texte à largeur fixe ; 1 ligne d'en-tête + 1 ligne par facture ; dates aaaammjj ; montants en millimes sur 10 chiffres (TTC, HT, HT, TVA) ; compteur de l'en-tête = nombre de lignes ; total de l'en-tête = somme des TTC des lignes ; n° de facture issu de la suite annuelle du cabinet (PAS forcément continu dans le fichier, la suite incluant les factures hors CNAM [H]) ; bureau d'en-tête constant = bureau de dépôt, bureau de ligne = assuré ; n° d'assuré (12 chiffres) pris sur la PEC ; code constant « 71 » : isolé comme constante du générateur, remplacé par le code d'acte du catalogue SI le CEO retient un catalogue (décision 5). Seule la STRUCTURE est consignée ici, jamais le contenu des fichiers du CEO.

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

## Catalogue d'actes du cabinet (v0.5 : PROPOSÉ, décision du CEO en attente)

Aucune story nouvelle : le MVP reste à 8 stories. Cette section consigne l'observation et l'endroit où l'inscrire.

Observation [O OC 2] : Kine PRO tient dans sa configuration un catalogue d'actes (code, nom, description, prix hors taxe, taxe, case « Remboursable CNAM », montant « PEC CNAM », durée), une dizaine d'actes : soins non CNAM de bien-être, forfaits combinés (1h30 à 2h) et l'acte « Kinésithérapie » de code 71, 30 minutes. [D] Le code constant « 71 » du fichier de déclaration est très probablement ce code d'acte (QO-27). [D] Le cabinet vend des actes NON CNAM (explique les patients hors CNAM) et impose PLUSIEURS TARIFS par acte ; la durée dépend de l'acte (conforte H23). [H] Sens de la colonne « Tax » (valeur fixe de 6,000, ni 7 % ni 19 %) ; le prix hors taxe de l'acte 71 ne correspond pas aux 11,5 DT TTC des PEC : le tarif CNAM est réglé ailleurs (QO-45).

| Option | Où | Effet sur le périmètre |
|---|---|---|
| (a) pas de catalogue dans le MVP (recommandation du PO, non tranchée) | S3 : durée par défaut du cabinet (S3-11, S3-12) ; S6a : tarif par défaut du cabinet et montant saisi (S6a-10) ; S7b : code d'acte constant isolé dans le générateur | Aucun ajout ; les actes non CNAM sont des séances à montant saisi |
| (b) catalogue minimal (proposé, décision du CEO en attente) | Table acte du cabinet (code, nom, durée par défaut, prix TTC, remboursable CNAM oui/non, montant PEC) ; S3 : choisir l'acte donne la durée par défaut ; S6a : choisir l'acte donne le prix ; S7b : le code d'acte vient de l'acte | Ajoute une table, un écran de configuration et un choix d'acte dans S3 et S6a ; ne change pas le nombre de stories mais grossit S3 et S6a |

Condition pour passer à (b) : la sœur confirme plusieurs tarifs ou actes non CNAM récurrents (QO-45). Dans tous les cas, le modèle de données ne doit pas empêcher l'ajout ultérieur d'un acte (prévoir une colonne ou une clé étrangère nullable seulement si l'architecte le juge sans coût).

---

## Impacts v0.5 (à traiter par l'architecte, documents NON modifiés par le PO)

1. `docs/architecture/plan-S6a-encaissement-recu.md` : section 0 (`PolitiqueDocumentPatient`, BLOQUÉ QO-38) : la réponse est « facture avec TVA » ; le type de document d'un patient hors CNAM devient FACTURE, dans la séquence FACTURE de `Numerotation` (ADR-016 amendement v0.3, points anticipés) ; le reçu `R-` ne subsiste que pour la part d'un patient avec PEC (QO-49) ; l'affichage de la TVA n'est plus « bloqué ». Révision selon l'option du CEO (A, B, C). Le tarif total figé sur la créance d'encaissement (ADR-025) et une facture par séance, par paiement ou par série : à trancher (QO-49).
2. ADR-016 : une seule suite annuelle FACTURE par cabinet pour factures PEC et hors CNAM ; question du type de numérotation d'un avoir (le CHECK ne prévoit que FACTURE, RECU, DECLARATION) ; format d'affichage « n°/année » observé et confirmé [CC] contre « 2026/0001 » du plan (stockage annee + numero inchangé) ; `REVOKE DELETE` sur `facture` et sur l'avoir ; aucune route de suppression. ADR-016 reste « PROPOSÉ » tant que le comptable n'a pas confirmé par écrit.
3. ADR-017 : amendement v0.3 inchangé ; confirmé [CC] ; QO-42(b) peut encore changer `BaseFacturation` (PART_CNAM ou TOTAL).
4. Plan S4 v0.2 : S4-18 est maintenant dans `stories.md` (plus d'écart à valider) ; S4-19 (rétroactivité) : le rattachement d'un rendez-vous déjà EFFECTUE réévalue déjà le verdict (règle 5 du plan) ; vérifier qu'aucune règle ne compare la date de la séance à la date de la PEC ; `HORS_ACCORD` seulement quand les autorisées sont dépassées ; S4-20 : liste ASSURE, CONJOINT, AUTRE déjà prévue. Section 14 du plan (décisions facturation du 2026-11-16) : cohérente avec les réponses du 2026-11-20 ; la réponse 1 « non reçue en entier » reste à redemander au CEO.
5. Interaction S4 / S6a (H24, S6a-12) : une séance encaissée au tarif complet avant rattachement à une PEC : le plan S6a fige la part CNAM à l'ouverture de l'encaissement (ADR-025) ; prévoir un signal de régularisation, sans modification silencieuse d'un paiement ou d'une facture émise. Décision de règle : CEO.
6. S3 : durée par défaut inchangée ; S3-17 (jours fériés) livré en S3b (décision CEO du 2026-11-21) ; catalogue d'actes uniquement si option (b).
7. S7a, S7b : ne pas asserter la continuité des numéros de facture d'un fichier ; code d'acte « 71 » à isoler comme constante du générateur ; bureau de dépôt = paramètre du cabinet (plan S4 section 13, déjà prévu).

---

## Couverture des sources (traçabilité)

| Besoin source | Story |
|---|---|
| Journal d'accès, rôles, chiffrement (RG) | S1, S2 |
| Journal d'accès lisible avec le patient concerné (RG) ; décision CEO v0.3 | S1 (critères 8-10) |
| Consentement tracé (RG) ; absence chez Kine PRO (FK 1) | S2, S4-13 |
| Dossier patient (BK) ; champs indispensables (QO-15 [C]) ; patients hors CNAM (QO-38 [C]) | S2 |
| Séries de séances (BK) ; durée variable (QO-13 [C]) ; responsable (FK 2) | S3, S1c |
| Jours fériés dans l'agenda (OC 3) | S3-17 (livré en S3b) |
| Séances autorisées/faites, accord réduit, accord tardif (BK S 2017) ; code PEC, qualité, statuts (FK 3) ; sens de « Confirmée » (QO-35 [C]) | S4 |
| Séances commencées avant l'édition de la PEC (OC 1) ; qualité Assuré lui-même / Conjoint(e) (OC 1) | S4-19, S4-20 |
| Liste des bureaux CNAM (RB) ; plan S4 v0.2, ADR-026 | S4-18 |
| Bilans, compte-rendu (BK) ; bilan par région (OC 4) | S5 (proposé hors MVP) |
| Reste à charge, tarif, reçus (BK) ; reste à payer (FK 2) ; patient hors CNAM (QO-38 [C], [CC]) ; méthodes de paiement (OC 3) | S6a |
| Facture numérotée, TVA (FK 3, FK 4 ; QO-30 [CC]) ; numérotation sans trou et annuelle, facture hors CNAM avec TVA (QO-29, QO-38 [CC]) ; mémoires de séances | S6b |
| Déclaration, lots, alerte à déclarer, paiement CNAM retardé (FK 5, FK 6, BK S 2017/2026) ; code de déclaration annuel (OC 1) | S7a |
| Fichier de déclaration (FK 6, FK 7) ; dépôt sur clé USB (QO-26 [C]) ; code 71 (OC 2) | S7b |
| Catalogue d'actes (OC 2) | Section « Catalogue d'actes » (proposé, hors compte) |
| ATMP, salles, équipements, fiche cabinet étendue (OC 3) ; rappels SMS, ordonnance scannée, exercices, Import QR, RH, hors-ligne | Hors MVP, voir PRD section 5 |
