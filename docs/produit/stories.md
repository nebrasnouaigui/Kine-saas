# User stories du MVP

Voir `PRD.md` (v0.5) pour le contexte, les hypothèses H1...H27 et le hors-MVP. Sources : fichiers de `docs/recherche/` (BK = besoins-kine, RG = reglementation, SY = synthese, CO = concurrents, QT = questions-terrain, FK = flux-kinepro, OC = observations-kinepro-complement, RB = ref-bureaux-cnam). Les questions ouvertes sont numérotées QO-n dans `questions-ouvertes.md`. Dette de S1 : `dette-technique.md`.

Légende : [S] sourcé public, [O] observé sur capture Kine PRO, [D] déduit (y compris des 3 fichiers « Freed » analysés par le CEO), [C] réponse du CEO « à confirmer par la sœur kiné » (source : CEO, 2026-11-15), [CC] réponse du CEO obtenue auprès du comptable (source : CEO, 2026-11-20, « à faire confirmer par écrit par le comptable avant la première vraie facture »), [H] hypothèse à valider. RIEN de [O], [D], [C] ou [CC] n'est confirmé par la sœur kiné ni, pour [CC], par écrit par le comptable. Tous les exemples de ce document sont fictifs. Ajouts v0.6 (S7a) : [O2] = capture de l'écran « Déclaration » de l'outil actuel de la sœur, fournie par le CEO le 2026-11-24 (aucun nom repris) ; [DC] = décision du CEO du 2026-11-24 (règle de gestion, pas une règle réglementaire) ; H7a-n = hypothèse nommée de S7a, à confirmer (table dans la section S7a).

## Journal des changements

### v0.7 (2026-11-24) : S-UI, modernisation de l'interface (mobile d'abord)

| Story | Changement | Pourquoi | Testabilité |
|---|---|---|---|
| S-UI (7 tranches : 1a, 1b, 2, 3a, 3b, 4a, 4b) | Section NOUVELLE, hors des 8 stories du MVP (chantier transverse demandé par le CEO). Aucune story existante modifiée. | Décisions du CEO du 2026-11-24 ; 24 trous de `workflows-metier.md` ; défauts D-C1 à D-C12 des captures ; D-21 ; D-83 | Critères en Given/When/Then, mesurables (viewport 390 x 844, ratios de contraste, ensemble des `data-testid`) |
| Index, couverture | Ligne S-UI ajoutée | Cohérence | - |

### v0.6 (2026-11-24) : S7a précisée (palier minimal, 2 lots)

| Story | Changement | Pourquoi | Testabilité |
|---|---|---|---|
| S7a | Section MISE À JOUR (pas de duplication) : 2 lots verticaux (lot 1 : déclaration brouillon + alerte « à déclarer » ; lot 2 : transitions Confirmer, Déposer, Terminer + impressions en lot) ; règles du CEO du 2026-11-24 intégrées (un bureau par déclaration, une facture dans une seule déclaration active, retrait en brouillon sans toucher au numéro, jamais de suppression, avoir puis nouvelle facture, factures d'essai `E-` non déclarables) ; anciens critères 1 à 11 réorganisés (correspondance dans la section) ; suivi du remboursement (anciens critères 5, 6, 8) sorti des lots ; 12 hypothèses H7a-1 à H7a-12 marquées à confirmer ; questions QO-59 à QO-68 | Capture de l'écran « Déclaration » de l'outil actuel de la sœur [O2] ; S6b lot 2 livré (factures PEC, `essai`, `facture_seance`) | Critères des deux lots testables sans nouvelle réponse (chaque hypothèse est isolée en un point et nommée) |
| Index, couverture | Ligne S7a mise à jour | Cohérence | - |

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
| S7a | Déclaration CNAM (palier minimal) : regroupement de factures PEC sous UN bureau, alerte « à déclarer », transitions Brouillon, Confirmée, Déposée, Terminée, impressions en lot | Must | PRÉCISÉE le 2026-11-24 en 2 lots, démarrable (S6b lot 2 livré) ; hypothèses H7a-1 à H7a-12 à confirmer ; suivi du remboursement hors des lots | S6b | H2, H16, H17, H18, H20, H7a | FK 5 ; OC 1 ; capture écran Déclaration [O2] ; QT C5, C9 ; SY opportunité 2 ; QO-26 [C] |
| S7b | Générateur du fichier de déclaration (clé USB), derrière une interface ADR-019 | Must (depuis v0.4) | BLOQUÉE (fichier de référence QO-40, QO-25 ; QO-27 et QO-32 en partie éclairées) | S7a | H21, H22 | FK 6, FK 7 ; QT C5 ; QO-26 [C] |
| S-UI | Modernisation de l'interface : fondations, navigation mobile, agenda et patients, messages de déblocage, parcours PEC-facture, onboarding | Must (1a, 1b, 2, 3a), Should (3b, 4a), Could (4b) ; HORS du compte des 8 stories du MVP | PROPOSÉE le 2026-11-24, en attente de validation du CEO et des 3 maquettes ; 1a et 1b AVANT les écrans de S7a | S6b (livrée) ; S7a (écrans) dépend de S-UI-1a et 1b | - | Décisions du CEO 2026-11-24 [DC] ; `workflows-metier.md` ; `captures-parcours/LISEZMOI.md` ; D-21, D-83 |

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

## S7a. Déclaration CNAM (palier minimal) : regroupement de factures sous un bureau, alerte « à déclarer », transitions, impressions en lot
Priorité : Must. Pourquoi : le dépôt des factures en lots à la CNAM et le remboursement tardif sont la douleur n°1 sourcée ; la déclaration est l'entrée de S7b (fichier) ; sans elle la sœur ne peut pas quitter son outil actuel (O1).
Sources : FK 5 ; FK 6 ; OC 1 (code de déclaration, séquence annuelle, date des factures d'une déclaration) ; capture de l'écran « Déclaration » de l'outil actuel de la sœur [O2] (fournie par le CEO le 2026-11-24, aucun nom repris ; PAS ENCORE CONSIGNÉE dans `docs/recherche/` : à consigner par le chercheur, voir `questions-ouvertes.md`) ; BK « Paiement CNAM » [S 2017, S 2026] ; SY opportunité 2 ; QT C5, C9 ; QO-26 [C] ; `facture-cnam-structure-reference.md` ; plan S6b et ADR-029 (factures PEC, `facture_seance`, mode essai) ; ADR-016 (suite DECLARATION), ADR-019 (fichier), ADR-023 (impression). Hypothèses : H2, H16, H17, H18, H20 et H7a-1 à H7a-12 (ci-dessous).
Statut (2026-11-24) : PRÉCISÉE EN 2 LOTS ; démarrable, car S6b lot 2 est livré (factures PEC, `essai`, avoir, gardes de statut). Plus « bloquée » : le palier minimal est manuel, aucune réponse de la sœur n'est nécessaire pour coder ; les réponses ajustent les hypothèses H7a, pas la structure. Aucune règle réglementaire n'est affirmée : tout ce qui est légal ou « de la CNAM » est une hypothèse marquée. Dépend de S6b (factures PEC EMISE non essai, `facture.pec_id`, `facture.essai`).
Une déclaration ne reprend QUE des factures liées à une PEC [C, QO-38 ; S6b-11].
Changement v0.4 conservé : la sœur dépose sur clé USB un fichier Freed, pas de papier [C, QO-26] ; les impressions sont donc SECONDAIRES pour la valeur, mais elles font partie du lot 2 parce que l'écran de référence les propose [O2]. Le fichier est livré par S7b (Must, hors de cette story : le bouton existe, désactivé).
Note v0.5 conservée : le code de déclaration `DEC/mois/année/n°` a un n° de séquence ANNUELLE [D OC 1] ; la suite de numéros de facture étant unique pour le cabinet (S6b-11), les numéros des factures d'une déclaration ne sont pas forcément consécutifs [H] ; aucun contrôle de continuité des numéros n'est fait dans la déclaration.
Correspondance avec les anciens critères (v0.5) : 1 devient L1.3 ; 2 devient L1.5 ; 3 devient L2.1 ; 4 devient L2.2 ; 5, 6 et 8 (remboursement, retard) SORTENT des lots (voir « Hors périmètre ») ; 7 devient L1.11 ; 9 devient L2.6 à L2.8 ; 10 devient L1.14 à L1.16 ; 11 devient L1.10.

En tant que kiné, je veux regrouper mes factures CNAM émises dans une déclaration destinée à UN bureau, la confirmer, la marquer déposée puis terminée, et l'imprimer avec ses factures et ses mémoires de séances, afin de ne jamais oublier ni déclarer deux fois une facture et de savoir à tout moment ce que j'ai déposé auprès de la CNAM.

En tant que secrétaire (seulement si le cabinet me donne la permission `DECLARATION_GERER`, KINE seulement par défaut ; QO-58, D-72), je veux préparer la déclaration, afin que le kiné n'ait plus qu'à la confirmer et la déposer.

### Règles décidées par le CEO le 2026-11-24 [DC] (règles de gestion, pas réglementaires)
1. UN bureau CNAM par déclaration.
2. Numérotation des factures SANS TROU, une suite unique par cabinet ; jamais de suppression de facture ; erreur sur facture émise = avoir puis nouvelle facture.
3. Une facture figure dans UNE seule déclaration active.
4. Une facture se retire d'une déclaration en BROUILLON sans toucher à son numéro.
5. Les factures d'essai (suite `E-`) ne peuvent pas être déclarées (garde explicite, côté serveur).
6. Le bouton « Générer fichier » (S7b, hors périmètre) est affiché désactivé, sans promesse de compatibilité.
7. SaaS multi-organisations : permissions posées, KINE seulement par défaut.

### Ce que montre l'écran de référence [O2] (structure seulement, aucune valeur reprise)
Code `DEC/MM/AAAA/NNN` ; un bureau CNAM ; statut parmi Brouillon, Confirmée, Déposée, Terminée ; résumé (nombre de factures, HT, TVA, TTC : TTC = somme des lignes, TVA 7 % extraite du TTC) ; tableau (patient, code PEC, type, n° et date de facture, première et dernière séance, nombre de séances, fréquence prescrite de la PEC, total) ; boutons Déposer, Imprimer la déclaration, Imprimer les factures (lot), Imprimer les mémoires de séances (lot), Générer fichier. Un trou de numéro de facture (« 002 » absent) y est visible : ouvert (QO-62), le produit ne l'explique pas.

### Hypothèses H7a (toutes À CONFIRMER ; chacune est isolée en un seul point du code et nommée dans les tests, suffixe `_a_confirmer`)

| # | Hypothèse | Pourquoi on la pose | Question |
|---|---|---|---|
| H7a-1 | Le bureau de la déclaration est le bureau CNAM de la PEC de CHACUNE de ses factures : on ne peut pas mélanger deux bureaux. Il est choisi dans la liste de référence (S4-18) et modifiable seulement tant que la déclaration est vide. Tension avec H18 (en-tête = bureau de dépôt du cabinet, lignes = bureau de l'assuré) | Règle [DC] 1 : « un bureau » n'a de sens que comme contrainte sur les lignes | QO-64, QO-31 |
| H7a-2 | « Déposée » = le kiné atteste avoir remis la déclaration à la CNAM (clé USB ou autre) ; aucun accusé de réception ; passer à Déposée fait passer le cycle des PEC de ses factures à DEPOSEE (déjà prévu par S4-17 et FK 5) ; l'axe de suivi interne reste CONFIRMEE | Hypothèse FK 5, QO-35 reste ouverte pour ce point | QO-59 |
| H7a-3 | « Terminée » = clôture manuelle par le kiné d'une déclaration Déposée ; ne modifie pas le cycle des PEC (elles restent DEPOSEE, jamais REMBOURSEE par déduction) | On ne sait pas ce que « terminée » signifie chez la sœur ; ne pas affirmer un remboursement | QO-60 |
| H7a-4 | La date d'une facture reste sa date d'émission (S6b) ; la déclaration ne la change jamais et l'affiche | OC 1 [D] observe l'inverse dans l'outil actuel (date de la déclaration) ; modifier une facture émise est exclu par [DC] 2 | QO-61 |
| H7a-5 | Résumé de la déclaration = SOMME des TTC, des HT et des TVA de chaque facture (aucun recalcul sur le total) ; un recalcul de la TVA sur le total TTC peut différer d'un millime (exemple fictif : 3 x 115,000 donne 322,431 et 22,569 par somme, 322,430 et 22,570 par recalcul global) | Chaque facture est un document figé ; garde l'écran égal à la somme des documents (D-71) | QO-66 |
| H7a-6 | Le code `DEC/MM/AAAA/NNN` est attribué à la CONFIRMATION (un brouillon n'a pas de code, il est identifié par sa date de création) ; MM = mois du cabinet (fuseau cabinet, pas UTC) de la confirmation ; NNN = suite annuelle par cabinet sans trou, zéros à gauche sur 3 chiffres, allouée en transaction (ADR-016, type DECLARATION) | Évite des numéros sautés par des brouillons ; OC 1 dit « mois de création » : écart à lever | QO-67 |
| H7a-7 | « Déclaration active » = le lien facture-déclaration n'est pas retiré ; une facture a au plus UN lien non retiré (index unique partiel) ; le retrait n'est possible qu'en BROUILLON ; le lien retiré est conservé (aucun DELETE) | Traduit [DC] 3 et 4 sans supprimer de trace | - |
| H7a-8 | Tant qu'une facture a un lien non retiré, l'avoir de cette facture est refusé (409) : il faut d'abord la retirer d'un brouillon ; pour une déclaration Confirmée ou plus, pas d'avoir ni de retrait | Évite toute modification d'une facture déjà regroupée ; sens de [DC] 2 « avoir puis nouvelle facture » | QO-63, QO-65 |
| H7a-9 | Alerte « à déclarer » : seuil N en jours depuis la DERNIÈRE séance, réglage du cabinet, valeur par défaut 30 (confort, sans portée légale) ; aucune échéance légale affichée | Aucun délai légal connu (QO-28) | QO-28 et suite |
| H7a-10 | Pas de suppression de déclaration, pas de retour arrière d'un statut ; une déclaration vide peut rester en brouillon | Rien n'a été décidé ; le plus sûr est de ne rien permettre | QO-65 |
| H7a-11 | Une déclaration peut contenir des factures de plusieurs praticiens du cabinet ; aucune contrainte « un praticien par déclaration » ; l'auteur de la création est tracé | QO-37 (identifiant prestataire) ouverte ; ne pas bloquer un cabinet à plusieurs kinés | QO-37 |
| H7a-12 | La colonne « Type » du tableau est omise tant que la PEC (S4) ne porte pas de type (un seul type de PEC dans le MVP) | Pas de donnée source ; ATMP hors MVP | QO-68, QO-46 |

### Découpage en deux lots (chaque lot : DB, API, écran ; démontrable seul)

Lot 1 : créer, lire et modifier une déclaration BROUILLON ; alerte « à déclarer ». Démontrable sans le lot 2.
Lot 2 : transitions Confirmer, Déposer, Terminer ; impressions en lot ; bouton de fichier désactivé. Dépend du lot 1.
Ordre : lot 1 puis lot 2 ; un commit par lot ; rouge démontré avant le vert (leçon D-68, D-75, D-89).

### Lot 1 : déclaration brouillon et alerte « à déclarer »

Tranche : table `declaration` (cabinet, bureau CNAM, statut, code NULL, date de création, auteur, dates de confirmation, de dépôt et de fin NULL) ; table `declaration_facture` (déclaration, facture, cabinet, date d'ajout, `retiree` ; ajout seul sauf `retiree` ; index unique partiel sur la facture pour les liens non retirés ; clés composites vers déclaration et facture du même cabinet ; aucun DELETE pour le rôle applicatif) ; paramètre cabinet « seuil d'alerte à déclarer » (jours) ; permission nommée `DECLARATION_GERER` (KINE seulement par défaut) ; API (routes à définir par l'architecte) : créer, lister, lire, ajouter des factures, retirer une facture, changer le bureau d'une déclaration vide, lister les factures « à déclarer » ; écrans : « À déclarer » (liste, pastille sur le menu), « Déclarations » (liste), détail (résumé, tableau, ajouter, retirer).

Critères d'acceptation (valeurs fictives : bureau « 99 », factures 0001, 0003 et 0004/2026 de PEC du bureau 99, 115,000 DT TTC chacune, HT 107,477, TVA 7,523 ; facture 0002/2026 d'un patient hors CNAM ; facture `E-0001/2026` d'essai) :

L1.1 Création. Given je suis kiné d'un cabinet, When je crée une déclaration en choisissant le bureau « 99 » dans la liste de référence (S4-18), Then elle existe en BROUILLON, sans code DEC, avec sa date de création et son auteur, et son résumé indique 0 facture et 0,000 DT ; Given un bureau absent de la liste, Then l'avertissement non bloquant de S4-18 s'affiche et la création réussit ; Given aucun bureau, Then la création est refusée avec un message par champ (i18n).

L1.2 Sélection. Given les factures PEC 0001, 0003 et 0004/2026 (EMISE, non essai, PEC du bureau 99, non déclarées) et la facture hors CNAM 0002/2026, When j'ouvre « Ajouter des factures » sur un brouillon du bureau 99, Then je vois exactement 0001, 0003 et 0004, avec patient, code PEC, n° et date, première et dernière séance, nombre de séances et total ; la facture 0002 est absente ; aucune alerte de discontinuité n'est affichée (la suite du cabinet n'est pas continue dans une déclaration, H17).

L1.3 Totaux cohérents. Given un brouillon contenant 0001, 0003 et 0004, Then le résumé affiche 3 factures, TTC 345,000, HT 322,431 et TVA 22,569 DT ; TTC = somme des TTC des lignes, HT et TVA = sommes des HT et TVA de chaque facture (H7a-5 : un recalcul global donnerait 322,430 et 22,570, écart d'un millime, non retenu, QO-66) ; HT + TVA = TTC ; Given j'ajoute ou je retire une facture, Then le résumé est recalculé ; Given une facture émise à un autre taux de TVA (par exemple 0 %), Then le résumé reste la somme des lignes (le taux est celui de chaque facture, S6b-9). Un test de cohérence compare le résumé à la somme des factures en base (D-71).

L1.4 Un seul bureau [DC 1, H7a-1]. Given un brouillon du bureau 99 et une facture dont la PEC est du bureau 13, When je l'ajoute (écran ou appel direct de l'API), Then l'ajout est refusé (409 `BUREAU_DIFFERENT`), rien n'est écrit, et la facture n'est pas proposée dans la liste de sélection du brouillon (elle apparaît, grisée, avec la raison « autre bureau », dans « À déclarer » regroupé par bureau) ; Given un brouillon contenant au moins une facture, When je change son bureau, Then c'est refusé (409) ; Given un brouillon vide, When je change son bureau, Then c'est accepté et audité.

L1.5 Une seule déclaration active [DC 3, H7a-7]. Given la facture 0001 dans le brouillon D1, When je crée D2 et ouvre « Ajouter des factures », Then 0001 n'est plus proposée ; When j'essaie de l'ajouter à D2 par un appel direct, Then 409 `FACTURE_DEJA_DECLAREE` ; Given deux ajouts simultanés de la même facture à D1 et D2, Then un seul réussit, l'autre reçoit le 409, et la facture n'a qu'un lien non retiré (garantie de la base, test de concurrence répété).

L1.6 Retrait sans toucher au numéro [DC 4]. Given la facture 0001 dans un brouillon, When je la retire, Then elle disparaît de la déclaration, le résumé est recalculé, elle redevient « à déclarer » et proposable dans une autre déclaration ; son numéro, sa date, son statut, ses montants et ses lignes de séances sont inchangés (comparaison avant et après en base) ; aucun numéro n'est consommé ; le contrôle de continuité des numéros du cabinet ne détecte aucun écart ; le retrait est audité ; Given une déclaration Confirmée, Déposée ou Terminée, When j'essaie de retirer une facture, Then 409 `DECLARATION_FIGEE`, rien n'est écrit (lot 2 pour les états).

L1.7 Jamais de suppression [DC 2]. Given une facture ou un lien facture-déclaration, When je cherche une action « supprimer » (écran ou API), Then elle n'existe pas ; Given une suppression directe en base avec le rôle applicatif, Then elle est refusée ; Given un lien retiré puis la même facture rajoutée au même brouillon, Then un nouveau lien est créé et l'ancien reste conservé.

L1.8 Factures avoirées exclues [DC 2, H7a-8]. Given une facture annulée par un avoir (statut ANNULEE) et l'avoir lui-même (type AVOIR), When j'ouvre la sélection ou « À déclarer », Then ni l'une ni l'autre n'est proposée, et un ajout direct est refusé (409 `FACTURE_NON_DECLARABLE`, raison ANNULEE ou AVOIR) ; Given la nouvelle facture émise après l'avoir (nouveau numéro), Then elle est proposée normalement ; Given une facture présente dans une déclaration (n'importe quel état), When je demande son avoir (S6b-4), Then 409 `FACTURE_DECLAREE` avec le message « retirez d'abord la facture de sa déclaration en brouillon » ; Given la facture retirée d'un brouillon, Then l'avoir est de nouveau possible.

L1.9 Garde mode essai [DC 5]. Given un cabinet en mode essai (aucune validation de facturation) dont les factures PEC portent le numéro `E-0001/2026` (champ `essai` vrai), When j'ouvre « À déclarer » ou la sélection, Then aucune n'est proposée et l'écran affiche « mode essai : les factures d'essai ne se déclarent pas » ; When j'essaie de l'ajouter par un appel direct, Then 409 `FACTURE_ESSAI_NON_DECLARABLE`, rien n'est écrit ; Given le cabinet quitte ensuite le mode essai, Then les anciennes factures `E-` restent non déclarables (la garde lit le champ `essai` de la facture, pas l'état courant du cabinet) ; Given un cabinet hors essai, Then ses factures réelles sont déclarables et ses éventuelles factures `E-` restent exclues.

L1.10 Factures hors CNAM exclues [S6b-11, QO-38]. Given une facture de séance sans PEC (hors CNAM) ou un reçu `R-`, When j'ouvre « À déclarer » ou la sélection, Then ils ne sont jamais proposés ; When j'essaie de les ajouter par un appel direct, Then 409 `FACTURE_HORS_CNAM`.

L1.11 Alerte « à déclarer » [H7a-9]. Given un seuil de 30 jours (valeur par défaut, réglable par le KINE entre 1 et 365, borne à confirmer) et des factures PEC éligibles (EMISE, non essai, non annulée, hors déclaration, PEC réelle) dont la dernière séance date de plus de 30 jours, When j'ouvre « À déclarer », Then elles sont listées, regroupées par bureau, avec l'ancienneté en jours (jour du cabinet moins date de la dernière séance, fuseau du cabinet) et un indicateur d'alerte ; une pastille du menu affiche le nombre de factures en alerte ; Given une facture dont la dernière séance est plus récente, Then elle est listée sans alerte ; Given une facture ajoutée à un brouillon, Then elle sort de « À déclarer » ; Given aucune facture éligible, Then un état vide s'affiche ; aucune échéance légale n'est affichée ni calculée (QO-28 ouverte) ; Given le seuil modifié, Then les alertes se recalculent et aucune donnée n'est modifiée.

L1.12 Liste et détail [O2]. Given des déclarations, When j'ouvre « Déclarations », Then je vois pour chacune son code (ou « Brouillon du jj/mm/aaaa »), son bureau, son statut, le nombre de factures et le TTC ; When j'ouvre le détail, Then je vois le résumé et un tableau trié par numéro de facture avec : patient, code PEC, n° et date de facture, première et dernière séance, nombre de séances, fréquence prescrite de la PEC (valeur courante de la PEC, « - » si absente), total TTC ; la colonne « Type » n'est pas affichée (H7a-12) ; Given deux patients homonymes, Then les lignes restent distinguables par le code PEC.

L1.13 Isolation par cabinet. Given deux cabinets A et B, When B lit, modifie, confirme (lot 2) ou imprime une déclaration de A, Then la réponse est 404 identique à celle d'un identifiant inexistant et rien n'est écrit, dans les deux sens ; When B ajoute à sa propre déclaration une facture de A, Then 404 ; en base, un lien reliant une déclaration de B à une facture de A est refusé par clé composite ; Given le journal d'audit de B, Then il ne contient aucun libellé de A ; les listes « À déclarer » des deux cabinets sont indépendantes et la suite de numéros de déclaration (lot 2) aussi.

L1.14 Permissions [DC 7, D-72]. Given la permission `DECLARATION_GERER`, KINE seulement par défaut, When un KINE appelle chaque route (créer, lister, lire, ajouter, retirer, bureau, « à déclarer », réglage du seuil), Then 200 ou 201 ; When une SECRETAIRE les appelle, Then 403 et le menu « Déclarations » est masqué ; sans session, 401 ; Given la permission ajoutée à la SECRETAIRE dans la matrice (une ligne), Then les routes s'ouvrent à elle sans autre changement de code (test de principe) ; une secrétaire ne gagne PAS pour autant l'accès aux factures ou aux mémoires individuels (permissions `FACTURE_PEC_GERER`, `MEMOIRE_SEANCES_LIRE` inchangées).

L1.15 Audit. Given la création, la consultation (liste et détail), l'ajout, le retrait et le changement de bureau, When ils ont lieu, Then chaque action est auditée dans la même transaction (échec d'audit = échec de l'action) avec l'identifiant de la déclaration, le nombre de factures et les montants en millimes, jamais un nom de patient dans `details` ; Given le journal lu par le KINE, Then la ligne d'une déclaration ne porte pas de nom de patient (une déclaration concerne plusieurs patients) ; l'architecte décide si la lecture du détail audite aussi chaque patient [H : une ligne par déclaration suffit].

L1.16 Minimisation et sécurité. Given les réponses de l'API des déclarations, Then elles ne contiennent ni téléphone, ni date de naissance, ni adresse, ni pièce d'identité, ni n° d'affiliation, ni nom de l'assuré (D-73) ; elles portent `Cache-Control: no-store` ; les logs ne contiennent ni nom ni montant nominatif ; tous les montants sont des entiers en millimes.

Démo lot 1 : le kiné ouvre « À déclarer » et voit une pastille et trois factures PEC dont une en alerte, crée une déclaration pour le bureau « 99 », y ajoute deux factures, voit le résumé (TTC, HT, TVA), constate que la facture hors CNAM et la facture d'essai ne sont pas proposées, retire une facture et la retrouve dans « À déclarer » avec le même numéro.

### Lot 2 : Confirmer, Déposer, Terminer et impressions en lot

Tranche : transitions BROUILLON vers CONFIRMEE (code DEC attribué) vers DEPOSEE (date de dépôt ; cycle des PEC à DEPOSEE) vers TERMINEE ; suite annuelle de codes de déclaration (type DECLARATION de ADR-016) ; gardes (déclaration figée, avoir refusé, retrait refusé) ; 3 impressions HTML (déclaration, factures en lot, mémoires de séances en lot, ADR-023, aucun PDF serveur) ; bouton « Générer fichier » désactivé ; écrans : boutons de transition avec confirmation, aperçus d'impression, état de la déclaration sur la liste.

Critères d'acceptation :

L2.1 Confirmer. Given un brouillon de 3 factures du bureau 99, When je clique « Confirmer » et valide la confirmation, Then le statut passe à CONFIRMEE, le code `DEC/MM/AAAA/NNN` est attribué (MM = mois du cabinet, AAAA = année du cabinet, NNN = suite annuelle du cabinet sur 3 chiffres, sans trou, 1 la première de l'année, fuseau du cabinet et non UTC, H7a-6), la date de confirmation est posée, le résumé est inchangé ; Given une seconde déclaration confirmée la même année, Then son NNN suit sans trou, même avec deux confirmations simultanées ; Given une année qui change (31 décembre 23:30 UTC), Then la suite repart à 001 pour l'année du cabinet ; Given un brouillon vide, Then 409 `DECLARATION_VIDE` ; Given au moment de confirmer une facture devenue non déclarable (annulée, essai, bureau différent), Then 409 `DECLARATION_INCOMPLETE` avec la liste des factures concernées et rien n'est écrit (aucun numéro de code consommé) ; après confirmation, l'ajout, le retrait et le changement de bureau sont refusés (409 `DECLARATION_FIGEE`) et l'avoir d'une facture de la déclaration reste refusé (L1.8).

L2.2 Déposer [H7a-2]. Given une déclaration CONFIRMEE, When je clique « Déposer » et saisis la date de dépôt (par défaut le jour du cabinet ; ni dans le futur ni avant le jour de la confirmation, borne à confirmer), Then le statut passe à DEPOSEE, la date est enregistrée, et le cycle CNAM de chaque PEC de ses factures passe à DEPOSEE dans la même transaction ; le suivi interne (CONFIRMEE) des PEC est inchangé ; les factures, leurs numéros, dates et montants sont inchangés ; Given une PEC dont le cycle ne le permet pas, Then 409 et rien n'est écrit (aucune PEC à moitié déposée) ; Given une date invalide, Then 400 par champ ; l'écran n'écrit nulle part « acceptée » ou « reçue par la CNAM » (le statut dit seulement « Déposée le jj/mm/aaaa »).

L2.3 Terminer [H7a-3]. Given une déclaration DEPOSEE, When je clique « Terminer » et confirme, Then le statut passe à TERMINEE avec sa date, les PEC restent à DEPOSEE (aucune n'est marquée REMBOURSEE par ce geste) et aucune transition n'est plus possible ; l'écran n'affirme aucun remboursement.

L2.4 Machine d'états. Given les quatre états BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE, When j'essaie toute transition autre que BROUILLON vers CONFIRMEE, CONFIRMEE vers DEPOSEE, DEPOSEE vers TERMINEE (saut, retour arrière, répétition), Then 409 `TRANSITION_INTERDITE`, rien n'est écrit (statut, dates, PEC, audit) ; un test piloté par table couvre les 16 couples ; chaque transition réussie est auditée avec l'état de départ et d'arrivée (`details` : identifiants et montants, jamais de nom).

L2.5 Concurrence. Given deux utilisateurs qui cliquent « Déposer » (ou « Confirmer ») en même temps, Then un seul réussit, l'autre reçoit 409 `TRANSITION_INTERDITE`, les PEC sont posées une seule fois et un seul événement d'audit existe ; Given un retrait de facture concurrent d'une confirmation, Then soit la facture est retirée avant (et la confirmation voit le brouillon sans elle), soit la confirmation gagne (et le retrait est refusé) : jamais une déclaration confirmée avec une facture retirée ; test répété.

L2.6 Imprimer la déclaration. Given une déclaration (n'importe quel état, y compris BROUILLON), When je clique « Imprimer la déclaration », Then le navigateur ouvre un document HTML imprimable (ADR-023, `dir` hérité de la langue, montants et numéros en `dir="ltr"`) avec : code (ou « Brouillon »), bureau, statut, dates de confirmation et de dépôt le cas échéant, nom du cabinet, résumé (nombre de factures, HT, TVA, TTC) et le tableau du détail ; les totaux imprimés sont ceux de l'écran (même calcul) ; le document ne contient ni n° d'affiliation, ni téléphone, ni date de naissance, ni la mention « compatible CNAM » ; lecture auditée.

L2.7 Imprimer les factures (lot). Given une déclaration de 3 factures, When je clique « Imprimer les factures », Then un document HTML imprimable contient les 3 factures dans l'ordre des numéros, une par page, chacune identique à sa réimpression individuelle (S6b : la facture copie ce qui a été émis ; aucune facture d'essai n'est présente puisque non déclarable) ; Given une facture de la déclaration annulée depuis (impossible, L1.8), Then ce cas ne se présente pas ; chaque facture lue est auditée (`READ_FACTURE`) ; l'accès exige `DECLARATION_GERER` ET `FACTURE_PEC_GERER` (403 sinon : la déclaration ne donne pas un accès que le rôle n'a pas) ; aucune requête par facture côté base au-delà du lot (compteur de requêtes).

L2.8 Imprimer les mémoires de séances (lot). Given une déclaration de 3 factures de 3 PEC, When je clique « Imprimer les mémoires de séances », Then un document HTML imprimable contient le mémoire de séances de chaque PEC (S6b-6 : dates des séances EFFECTUE non hors accord, nombre, première et dernière, fréquence prescrite, patient), un par page, dans l'ordre des numéros de facture, recalculé à l'ouverture ; chaque lecture est auditée (`READ_MEMOIRE_SEANCES`) ; l'accès exige `DECLARATION_GERER` ET `MEMOIRE_SEANCES_LIRE` ; Given les séances d'une PEC facturée (verrouillées par les gardes S6b), Then le mémoire correspond aux lignes de la facture.

L2.9 Bouton « Générer fichier » désactivé [DC 6, ADR-019]. Given le détail d'une déclaration, When je l'affiche, Then le bouton « Générer fichier » est présent et désactivé, avec l'infobulle « non disponible » ; cliquer ne déclenche AUCUN appel réseau ; aucun texte de l'interface (ni infobulle, ni aide, ni impression) ne contient « compatible », « accepté par la CNAM » ou une promesse de date ; Given le drapeau de configuration du générateur (ADR-019) à faux, When j'appelle la route du fichier, Then 404 ; la story S7b activera le bouton sans modifier S7a.

L2.10 Totaux cohérents à chaque état. Given une déclaration BROUILLON, CONFIRMEE, DEPOSEE ou TERMINEE, Then le résumé affiché et imprimé est égal à la somme des TTC, HT et TVA des factures liées non retirées (test sur chaque état et après chaque transition) ; Given une transition, Then le résumé est strictement inchangé ; Given le contrôle de cohérence de D-71, Then il ne détecte aucun écart sur le jeu de démo.

L2.11 Isolation, permissions et audit du lot 2. Given les routes du lot 2 (confirmer, déposer, terminer, trois impressions), Then L1.13 (404 uniforme, deux sens, aucune écriture), L1.14 (KINE 200, SECRETAIRE 403, sans session 401, test de principe de la matrice) et L1.15 (audit dans la transaction, échec fermé) s'appliquent à chacune ; la suite de codes DEC de B est indépendante de celle de A.

Démo lot 2 : le kiné confirme la déclaration (le code DEC apparaît), tente d'y ajouter ou d'en retirer une facture (refusé), la dépose avec la date du jour (les PEC passent à Déposée), la termine, imprime la déclaration, les factures et les mémoires en lot, et constate que « Générer fichier » est désactivé.

### Hors périmètre de S7a (explicite)
- Génération du fichier de déclaration : S7b (bouton désactivé, aucune promesse de compatibilité ; ADR-019 ; QO-25, QO-40).
- Suivi du remboursement : date et montant reçus, remboursement partiel, passage des PEC à REMBOURSEE, tableau des déclarations « en retard » (anciens critères 5, 6, 8 conservés pour mémoire : PEC DEPOSEE avec date et montant reçu, écart visible, indicateur « partiel », déclarations Déposées depuis plus de N jours) : lot 3 éventuel, après QO-36, QO-60, QO-63 ; ne bloque pas « lundi ».
- Rejet et correction après dépôt (QO-36) ; avoir sur une facture Déposée (refusé, PEC verrouillée) ; retour arrière d'un statut, rouvrir une déclaration, supprimer une déclaration (H7a-10, QO-65).
- Règles automatiques de regroupement par mois, nombre ou date (QO-43) ; création automatique de déclarations ; plusieurs bureaux dans une déclaration ; échéance légale de dépôt (QO-28).
- Déclaration par praticien et identifiant prestataire (QO-37, H20, S1c) : aucune contrainte posée.
- Permissions modulables par cabinet (D-72, QO-58) : seulement `DECLARATION_GERER`, KINE par défaut.
- Journal des factures en écran, export, contrôle de continuité en écran (D-49, D-71) : seul le contrôle de cohérence des totaux est exigé en test.
- PDF produit par le serveur et export CSV (ADR-023) ; colonne « Type » de PEC (H7a-12, ATMP hors MVP) ; modification du montant, de la date ou du numéro d'une facture ; base de facturation TOTAL (D-70, QO-42b) : le résumé somme les factures émises, il ne dépend pas de la base ; n° d'affiliation ou nom de l'assuré dans la déclaration (D-73).

### Questions ouvertes pour la sœur et le comptable (aucune ne bloque un lot ; détail et défaut codé dans `questions-ouvertes.md`)
- Sœur : QO-59 sens de « Déposée » ; QO-60 sens de « Terminée » ; QO-62 trou du n° 002 vu sur la capture ; QO-63 remboursement partiel ou rejet ; QO-64 sens du bureau unique (dépôt ou assuré) avec QO-31 ; QO-65 erreur de manipulation (retour arrière, suppression) ; QO-67 code DEC (création ou confirmation, mois de quoi) ; QO-68 colonne « Type ».
- Comptable : QO-61 date de facture à la déclaration ou à la génération (obligation éventuelle) ; QO-66 TVA du total (somme des factures ou recalcul) ; QO-62 (trou) ; QO-28 et suite : délai légal de dépôt, point de départ (aucun délai n'est affirmé par le produit).
- À lever avant la première vraie déclaration : QO-59, QO-60, QO-61, QO-64, QO-66.

### Impacts pour l'architecte (documents NON modifiés par le PO)
1. Facturation vers déclaration : garde d'avoir `FACTURE_DECLAREE` (L1.8) = nouveau port défini dans `facturation`, implémenté par `declaration`, une seule implémentation (même schéma que `GardePecFacturee`, ADR-029) ; `declaration` lit les factures par un port de lecture de `facturation` (n° d'affiliation et noms hors réponse).
2. Passage des PEC à DEPOSEE (L2.2) : port de `priseencharge` (S4-17 : seul S7a pose DEPOSEE) ; ordre des verrous à fixer avec ADR-024 (déclaration, PEC, facture, compteur) ; atomicité de la transition et des PEC.
3. ADR-016 : suite DECLARATION annuelle par cabinet (H7a-6) ; format `DEC/MM/AAAA/NNN` ; point de bascule création ou confirmation isolé.
4. Matrice de permissions (ADR-005) : `DECLARATION_GERER` ; routes protégées par permission nommée ; impressions en lot exigent aussi les permissions des documents.
5. Index unique partiel sur les liens non retirés (L1.5) et clés composites (L1.13) ; contrôle SQL de cohérence résumé = somme (D-71, D-74).
6. Contrat `openapi.yaml` : routes, codes 409 (`BUREAU_DIFFERENT`, `FACTURE_DEJA_DECLAREE`, `FACTURE_NON_DECLARABLE`, `FACTURE_ESSAI_NON_DECLARABLE`, `FACTURE_HORS_CNAM`, `FACTURE_DECLAREE`, `DECLARATION_FIGEE`, `DECLARATION_VIDE`, `DECLARATION_INCOMPLETE`, `TRANSITION_INTERDITE`), énumérations d'audit.
7. ADR-019 : le générateur reste désactivé ; S7a ne dépend pas de son interface.

---

## S7b. Générateur du fichier de déclaration (clé USB)
Priorité : MUST (depuis v0.4 ; était Could conditionnelle). Pourquoi : la sœur dépose sur une clé USB les fichiers Freed et rien d'autre, pas de papier [C, QO-26] ; sans fichier généré, l'appli ne remplace pas son outil actuel (H1, O1).
Sources : FK 6 (structure du fichier [O/D]) ; FK 7 (aucune spécification publique [S absence]) ; OC 1 et 2 ; RB ; QT C5 ; QO-26 [C, CEO, à confirmer par la sœur]. Hypothèses : H21 (format non confirmé comme officiel CNAM), H22 (dépôt en ligne E-CNAM, à confirmer).
Statut : BLOQUÉE (pas de code avant le fichier de référence), mais PRIORITAIRE : à débloquer en parallèle de S4 à S7a. Aucun nom de fonction « compatible CNAM » dans l'interface tant que QO-25 et QO-40 ne sont pas levées. Le format est ISOLÉ derrière une interface (ADR-019) : un autre format ou un dépôt en ligne se branchent sans toucher S7a. Le bouton « Générer fichier » de la déclaration est livré DÉSACTIVÉ par S7a (lot 2, L2.9) ; S7b l'active.

### Questions bloquantes
- QO-25 Acceptation : le format est-il accepté tel quel par la CNAM ou propre à l'éditeur ?
- QO-40 Fichier de référence : un exemple dont toutes les valeurs sont bidon, ou la liste exacte des champs (positions, longueurs, facultatifs). Piste : version anonymisée de l'un des fichiers du CEO, ses données réelles ne devant jamais entrer dans le dépôt.
- QO-27 Champs inexpliqués : ÉCLAIRÉE EN PARTIE (v0.5) : le code constant « 71 » est PROBABLEMENT le code de l'acte de kinésithérapie du catalogue d'actes [D, OC 2 ; à confirmer]. Restent : champ « 01 », doublon de HT, unité du total d'en-tête (centimes ou millimes : les analyses divergent [D]).
- QO-32 Composition du n° d'assuré : ÉCLAIRÉE EN PARTIE (v0.5) : 12 chiffres = « 00 » + racine (8) + clé (2, zéro à gauche) [O/D OC 1].
Éclairée (v0.5) : QO-31 : bureau d'en-tête = bureau de dépôt du cabinet [D, déduit], à confirmer ; v0.6 : en tension avec l'écran « Déclaration » qui ne montre qu'UN bureau (H7a-1, QO-64) : à lever AVANT d'écrire l'en-tête du fichier.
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

---

## S-UI. Modernisation de l'interface (ergonomie, mobile, onboarding, workflows lisibles)

Nature : chantier transversal, découpé en 7 tranches. Il n'ajoute aucune règle métier. Il ne compte PAS dans les 8 stories du MVP (règle « 6 à 8 stories ») : le CEO l'a demandé avant les écrans de S7a, et chaque tranche est démontrable seule.

Sources. Aucun fichier de `docs/recherche/` ne traite de l'interface ni de l'onboarding (les fichiers de recherche n'ont pas été relus pour cette tâche : le PO s'est limité aux documents désignés par le CEO). Les besoins viennent donc de : [DC] décisions du CEO du 2026-11-24 (mobile d'abord, style médical sobre, fondations avant S7a, un seul bouton « Prochaine action », stepper, statuts en langage clair, chaque erreur dit comment se débloquer et qui peut le faire, onboarding, arabe préparé mais non traduit) ; [WF] `docs/architecture/workflows-metier.md` (24 trous, libellés proposés par objet, légende des 5 couleurs, droits) ; [CAP] `docs/produit/captures-parcours/LISEZMOI.md` (D-C1 à D-C12) ; [DT] `dette-technique.md` (D-21, D-83, D-34, D-17, D-41, D-65). Rien de cela n'est confirmé par la sœur kiné : le vocabulaire, les premiers pas et le cabinet de démonstration passent par les maquettes et par QO-69 à QO-77 (`questions-ouvertes.md`).

### Règles communes de S-UI (critères implicites de chaque tranche)

- Référence mobile : viewport 390 x 844 (minimum accepté 360 x 640), Chrome. Aucun défilement horizontal de la page (largeur du document <= largeur de la fenêtre) sur chaque écran touché. Cibles tactiles >= 48 px. Champs de saisie >= 16 px de corps de texte. Montants : clavier numérique (`inputmode="decimal"`).
- Contraintes NON NÉGOCIABLES : (1) aucun `data-testid` existant ne disparaît ni ne change de rôle (la tranche 1a pose un fichier de référence et un test qui échoue sinon) ; (2) les 1071 tests npm et les 268 e2e restent verts, des tests sont AJOUTÉS, aucun n'est supprimé ni affaibli ; (3) le cookie `Secure` n'est pas touché ; (4) aucune donnée réelle : noms inventés, adresses `@example.test`, rien copié des captures (les captures servent à décrire des défauts, pas de données) ; (5) `arabeActif` reste faux : pas de bouton de langue, pas de traduction.
- Arabe et RTL PRÉPARÉS, pas livrés : propriétés CSS logiques uniquement (`margin-inline`, `padding-block`, `inset-inline`), jamais `left` / `right` ; icônes directionnelles inversables ; aucun texte en dur hors i18n. Vérification automatisée uniquement (voir U1a.3). La validation visuelle en arabe reste dans D-17, D-41 et D-65 (à l'activation de l'arabe).
- Une seule vérité des statuts affichés : les états dérivés (« Faite, à encaisser », « Payé en partie », etc.) sont calculés par UN module côté front, alimenté par les tableaux « Libellés proposés » de `workflows-metier.md` (réponse au trou 23). Les droits sont lus dans la session (`auth.a(permission)`) ; le serveur reste l'autorité (un 403 doit rester géré proprement).
- Droits : un bouton qu'un rôle ne peut pas utiliser n'est JAMAIS affiché grisé sans explication ; il est remplacé par le texte « À faire par le kiné : ... » (réponse aux trous 2, 11, 12).
- Taille des tranches : S (petite), M (moyenne), L (grande), sans durée annoncée.

### Ordre, dépendances

| Tranche | Contenu | Taille | MoSCoW | Dépend de | Bloque |
|---|---|---|---|---|---|
| S-UI-1a | Fondations (jetons), navigation mobile, connexion, accueil | M | Must | - (S6b livrée) | tout le reste ; écrans de S7a |
| S-UI-1b | Composants communs, glossaire, catalogue `/ui` | M | Must | 1a | 2, 3a, 3b, 4a ; écrans de S7a |
| S-UI-2 | Agenda et patients : une « Prochaine action » par objet | L | Must | 1a, 1b | 4a |
| S-UI-3a | Messages de déblocage (qui peut quoi) | M | Must | 1b | 3b, 4a (état vide « tarif ») |
| S-UI-3b | Parcours PEC, séances, facture, encaissement lisible (stepper) | L | Should | 1b, 2 (module de statuts), 3a | étape « Déclaration » du stepper après S7a |
| S-UI-4a | Onboarding : checklist, états vides, aide contextuelle | M | Should | 1a, 1b, 2, 3a | - |
| S-UI-4b | Cabinet de démonstration | M | Could | 4a ; QO-72 ; D-84 | - |

Ordre proposé : 1a, 1b, puis 2 et 3a (peu de fichiers communs hors `fr.json`), puis 3b, 4a, 4b. Le BACK de S7a peut démarrer en parallèle dès maintenant (aucun écran). Les ÉCRANS de S7a démarrent après 1b et utilisent les composants communs (ils ne les réinventent pas). Les tranches 2 à 4 peuvent s'intercaler avec S7a : S7a n'a pas besoin d'elles, sauf l'étape « Déclaration » du stepper (3b) qui s'ajoute après le lot 2 de S7a.

### MoSCoW : pourquoi chaque « Must »

- S-UI-1a (Must) : le CEO exige les fondations AVANT les écrans de S7a ; sans jetons ni navigation mobile, S7a recréerait de la dette visuelle et la sœur teste sur téléphone.
- S-UI-1b (Must) : sans composants communs (badge, étapes, message de déblocage, « Prochaine action »), chaque écran de S7a réinventerait ses statuts et ses erreurs.
- S-UI-2 (Must) : l'agenda est l'écran de tous les jours ; aujourd'hui une carte empile jusqu'à 7 boutons (D-C8), inutilisable au pouce.
- S-UI-3a (Must) : trou 2, impasse réelle : la secrétaire reçoit « annulez la facture par un avoir » alors que seul le kiné le peut.
- Should : 3b (clarifie le parcours mais n'empêche pas de travailler) ; 4a (aide les NOUVEAUX cabinets, pas la sœur lundi). Could : 4b (dépend d'une décision du CEO et des prérequis d'exposition D-84).

---

### S-UI-1a. Fondations visuelles, navigation mobile, connexion, accueil

Priorité : MUST. Taille M. Sources : [DC] mobile d'abord et style médical sobre ; [CAP] capture 01 et 02 (menu à 7 entrées sur une ligne, bandeau rouge plein écran) ; [DT] D-21, E-7.

En tant que kiné ou secrétaire qui ouvre l'application sur mon téléphone, je veux une interface sobre, lisible et navigable au pouce afin d'atteindre l'agenda, les patients et la caisse en deux touches.

Tranche : front (jetons, shell, connexion, accueil) + e2e mobile. Aucune table ni route nouvelle : l'accueil réutilise la lecture d'agenda existante. (Exception assumée à « DB, API, écran » : cette tranche ne touche que l'écran ; la tranche 4a traversera la base.)

Critères d'acceptation :

U1a.0 Garde-fous posés AVANT tout changement visuel (rouge avant vert). Given l'état actuel du front, When la tranche démarre, Then (a) un fichier de référence liste tous les `data-testid` des gabarits et un test échoue si l'un d'eux disparaît (Given un testid retiré à titre d'essai, Then le test est rouge) ; (b) la taille du bundle initial est mesurée et consignée (point de départ : 654 ko selon la demande du CEO, D-21 notait 646 ko) ; (c) l'inventaire des e2e qui lisent un TEXTE affiché (et non un `data-testid`) est dressé et joint au plan, pour la tranche 3a.

U1a.1 Jetons. Given le thème, Then un fichier unique de jetons définit : les 5 nuances sémantiques (Neutre, En cours, Succès, Attention, Erreur, légende de `workflows-metier.md` section 0) avec fond, texte et bordure chacune, une échelle d'espacement, des rayons, deux ou trois tailles de texte et des titres, la hauteur tactile de 48 px ; ils sont exposés en variables CSS `--kine-*` et reliés au thème Angular Material ; Given un fichier touché par la tranche, When on y cherche une couleur écrite en dur (`#...`, `rgb(...)`), Then il n'y en a aucune hors du fichier de jetons (test).

U1a.2 Style sobre et contraste. Given chaque paire texte/fond des jetons, When un test calcule le ratio de contraste, Then il est >= 4,5 pour le texte et >= 3 pour les bordures et icônes d'état ; Given une paire qui descend sous le seuil, Then le test est rouge ; la couleur ne porte jamais seule l'information (mot + icône, vu en U1b.3).

U1a.3 RTL préparé, vérifié automatiquement. Given les fichiers de style et les gabarits touchés, When un test les parcourt, Then il n'y a aucune propriété physique (`margin-left`, `padding-right`, `text-align: left`, `float`, `left:` ou `right:`) hors d'une liste d'exceptions justifiées, et la liste de référence des violations existantes ne grossit pas ; Given le shell, la connexion et l'accueil rendus avec `dir="rtl"` posé à la main (texte français), Then aucun débordement horizontal à 390 px ; `arabeActif` reste faux et aucun bouton de langue n'est visible (inchangé).

U1a.4 Navigation mobile. Given un kiné et un viewport de 390 x 844, When j'ouvre l'application, Then une barre fixe en bas propose Agenda, Patients, Caisse et « Plus » ; « Plus » ouvre une feuille avec Impayés, Utilisateurs, Journal d'accès, Paramètres et Déconnexion, chacune selon les mêmes permissions que `MENU` aujourd'hui ; l'entrée active se voit par un repère et le mot, pas par la couleur seule ; Given une secrétaire, Then ni Utilisateurs, ni Journal d'accès, ni Paramètres ne sont proposés ; Given un viewport >= 768 px, Then la barre haute actuelle est conservée avec tous les `menu-*` visibles et cliquables ; Given n'importe quelle largeur, Then une seule navigation existe dans le DOM (pas deux copies masquées par CSS), de sorte que chaque `data-testid` de menu désigne l'élément visible ; sur mobile, les `menu-*` de la feuille « Plus » existent quand elle est ouverte.

U1a.5 Bandeau « DONNÉES FICTIVES ». Given `donneesFictives` vrai, Then le bandeau reste visible sur chaque écran, avec le même `data-testid`, une hauteur <= 28 px, un style « Attention » lisible (plus la bande rouge pleine largeur actuelle, qui se confond avec une erreur) ; Given `donneesFictives` faux, Then il n'est pas dans le DOM.

U1a.6 Connexion. Given 390 px, Then une colonne, libellés toujours visibles, champ e-mail de type `email`, `autocomplete` correct pour l'identifiant et le mot de passe, bouton >= 48 px ; Given des identifiants faux, Then le message est annoncé (`role="alert"`), placé sous le formulaire, et dit quoi faire ; Given les autres cas d'erreur de connexion existants (compte verrouillé, session expirée, mot de passe à changer), Then chacun a un message en trois parties « ce qui se passe, quoi faire, qui peut le faire » (inventaire des cas par l'architecte, aucune règle de verrouillage nouvelle) ; le comportement de l'écran « changer le mot de passe » est inchangé, seul son style change.

U1a.7 Accueil. Given je me connecte, When j'arrive sur l'accueil, Then je vois « Bonjour <prénom> », la date dans le fuseau du cabinet, la liste des séances du jour (5 au plus, heure, patient, statut en mots, lien vers l'agenda) tirée de l'API d'agenda existante, et 1 à 3 raccourcis selon mes droits (Nouveau patient, Agenda, Caisse) ; Given aucune séance aujourd'hui, Then un texte explique la situation et propose l'action principale de mon rôle ; `accueil-titre` reste stable ; la redirection par défaut selon le rôle (`accueilParDefautGuard`) est inchangée.

U1a.8 Poids. Given `ng build`, Then le bundle initial n'augmente pas par rapport à la mesure de U1a.0 (la cible de 500 ko est traitée en tranche 2, voir U2.10).

U1a.9 Non-régression et e2e mobile. Given la suite, Then les 1071 tests npm sont verts avec des tests ajoutés ; Given les 268 e2e actuels, Then ils restent verts à 1366 px ; Given un nouvel e2e à 390 x 844 (connexion, accueil, navigation basse vers Agenda puis Caisse, absence de défilement horizontal), Then il est vert ; le cookie `Secure` n'est pas modifié (test existant vert).

Démo : sur le téléphone du CEO (voir QO-74 pour l'accès en HTTPS), connexion en kiné puis en secrétaire, accueil, navigation basse, « Plus ».

---

### S-UI-1b. Composants communs, glossaire et catalogue

Priorité : MUST. Taille M. Dépend de 1a. Sources : [DC] un seul bouton « Prochaine action », stepper, statuts en langage clair ; [WF] légende des couleurs, trous 9, 10, 16, 23 ; [CAP] D-C6, D-C7 ; [DT] D-34.

En tant que kiné ou secrétaire, je veux que chaque statut, chaque étape, chaque bouton principal et chaque message d'erreur ait le même aspect et les mêmes mots sur tous les écrans afin de comprendre sans formation.

Tranche : composants Angular standalone (entrées par signaux) + clés i18n + page catalogue `/ui`. Aucun écran métier modifié.

Critères d'acceptation :

U1b.1 Composants. Given le dossier des composants communs, Then il contient `StatutBadge`, `ProchaineAction`, `Etapes` (stepper), `MessageDeblocage`, `EtatVide`, `AideContextuelle`, `TitrePage`, `CarteObjet`, chacun avec un spec isolé et des textes passant tous par i18n.

U1b.2 Un seul bouton principal. Given `ProchaineAction` reçoit une action principale et N actions secondaires, Then une seule est rendue en style principal et les autres en style secondaire, repliables sous « Autres actions » sans retirer leurs `data-testid` du DOM sur >= 768 px ; Given deux actions marquées principales, Then le composant lève une erreur de développement (test rouge) ; Given une action dont le droit manque au rôle courant, Then le texte « À faire par le kiné : <action> » remplace le bouton (pas de bouton grisé muet).

U1b.3 Statut en langage clair. Given `StatutBadge`, Then il exige un libellé, une nuance parmi les 5 et une icône ; Given une nuance sans libellé, Then le test échoue ; le rendu contient toujours le mot ET l'icône (vérifié par test).

U1b.4 Étapes. Given `Etapes` avec 4 étapes et des états fait, en cours, en attente, bloqué, à venir, Then l'étape courante porte `aria-current="step"` et un texte pour lecteur d'écran du type « Étape 2 sur 4 : Accord CNAM, en attente » ; l'affichage est horizontal sur >= 768 px et vertical compact sur 390 px, sans débordement ; l'état n'est jamais porté par la couleur seule ; le composant accepte une étape de plus sans modification (pour « Déclaration » après S7a).

U1b.5 Message de déblocage. Given une erreur avec une cause, un moyen de se débloquer et le rôle qui peut le faire, When le rôle courant est celui-là, Then le moyen est un bouton ou un lien qui mène à l'action ; When le rôle courant est un autre, Then le moyen devient « Demandez au <rôle> : ... » sans bouton ; Given une situation sans issue connue (`PEC_VERROUILLEE`, trou 7), Then une variante « sans issue » dit la vérité (« Aucune correction n'est possible pour l'instant ») sans inventer de chemin ; le bloc est `role="alert"`, reçoit le focus à l'apparition et reste affiché jusqu'à une action de l'utilisateur (pas de disparition automatique).

U1b.6 Glossaire. Given `fr.json`, Then une section `glossaire` fixe UNE forme par notion : PEC (avec « prise en charge CNAM » en aide au premier usage), séance, accord de la CNAM, confirmée, déposée, séance hors accord / sans accord / au-delà de l'accord (trois cas distincts, définis chacun en une phrase), hors CNAM, facture CNAM, facture patient, reçu, avoir, encaissement ; Given une liste de termes interdits (au départ « créance » affiché à l'écran), When un test parcourt les clés, Then aucune occurrence hors glossaire ; la table des choix de vocabulaire est relue par la sœur (QO-69) avant la tranche 2.

U1b.7 Pluriels propres. Given les libellés de comptage (D-34, D-C6), Then deux formes `une` / `plusieurs` existent et aucune clé de `fr.json` ne contient « séance(s) » ou « (s) » (test).

U1b.8 Catalogue `/ui`. Given un build de démonstration ou de développement, When j'ouvre `/ui`, Then tous les composants s'affichent dans leurs 5 nuances et états, à 390 px et à 1366 px ; Given un build de production, Then la route n'existe pas (drapeau d'environnement, test) ; chaque composant a un exemple d'usage dans le catalogue (c'est la documentation à destination de S7a).

U1b.9 Non-régression. Given la tranche, Then aucun écran existant n'est modifié hors shell ; 1071 npm et 268 e2e verts ; poids du bundle initial inchangé ou en baisse (chargement différé du catalogue).

Démo : le CEO ouvre `/ui` sur son téléphone et valide l'aspect des 5 nuances, du stepper, du message de déblocage « kiné » et « secrétaire ».

---

### S-UI-2. Agenda et patients : une « Prochaine action » par objet

Priorité : MUST. Taille L. Dépend de 1a, 1b. Sources : [CAP] D-C4, D-C8, D-C11, captures 02, 03a, 03b ; [WF] 2.3 (libellés des séances), 2.4, trous 11 et 12, 23 ; [DC] un seul bouton par objet métier.

En tant que kiné ou secrétaire, je veux voir sur chaque séance et sur chaque fiche patient UN bouton évident pour la suite logique, et les autres actions rangées à côté, afin de ne pas chercher quoi faire parmi sept boutons.

Tranche : front (agenda, liste et fiche patient) + module de statuts (séance, encaissement, patient) + e2e mobile. Aucune route nouvelle ; aucune règle métier modifiée.

Critères d'acceptation :

U2.1 Mobile. Given 390 px, When j'ouvre l'agenda, Then la vue Jour est la vue par défaut (la vue Semaine reste accessible), la liste des patients est une liste de cartes avec la recherche en tête, et la fiche patient tient en une colonne ; aucun défilement horizontal de la page sur ces trois écrans ; à >= 768 px la vue par défaut est inchangée.

U2.2 Une action principale par carte de séance. Given une séance Prévue (`PLANIFIE`), Then le bouton principal est « Marquer comme faite » (le bouton `Effectué` actuel, même `data-testid`) ; Given une séance faite sans encaissement, Then c'est « Encaisser » ; Given paiement partiel, « Encaisser le reste » ; Given faite et payée d'un patient hors CNAM, « Remettre la facture » ; Given absente ou annulée, « Replanifier » (action `Remettre à planifié` existante) ; les libellés et nuances suivent les tableaux « Libellés proposés » de `workflows-metier.md` 2.3 et 2.4, une ligne de test par ligne de tableau (module de statuts piloté par table).

U2.3 Autres actions conservées, rangées. Given la même carte, Then toutes les actions existantes (Absent, Annulé, Détacher de la PEC, Rattacher à une PEC, Déplacer, Durée, Remettre à planifié) restent disponibles avec leurs `data-testid` inchangés, présentées en style secondaire compact sous « Autres actions » ; à >= 768 px elles restent dans le DOM, visibles et cliquables sans ouvrir de menu (les e2e à 1366 px n'ont rien à changer) ; déplacer les actions dans un menu déroulant est une décision à part (QO-75) qui exigerait de modifier les Page Objects e2e : elle n'est PAS prise ici.

U2.4 Encombrement. Given une séance Prévue d'une PEC, When je mesure la hauteur de la carte, Then elle est <= 200 px à 1366 px en vue Semaine (aujourd'hui environ 375 px, capture 03b) et <= 220 px à 390 px en vue Jour (cibles à confirmer sur la maquette M1) ; Given une séance annulée, Then la carte est atténuée, sa seule action principale est « Replanifier » et ses autres actions sont repliées.

U2.5 Droits. Given une secrétaire et une séance qu'elle ne peut pas valider seule (accord dépassé, trou 11), Then elle voit « À faire par le kiné : valider la séance au-delà de l'accord » au lieu d'un bouton qui mène à un 403 ; Given une secrétaire et une PEC à rattacher en série (droit d'écriture PEC requis), Then le même principe s'applique ; Given un kiné, Then le bouton et le dialogue de confirmation « hors accord » restent inchangés.

U2.6 Statuts en mots. Given les cartes de l'agenda, Then chaque statut est un `StatutBadge` avec le libellé du tableau 2.3 (« Prévue », « Faite, à encaisser », « Faite et payée », « Faite, hors accord CNAM », « Faite, accord en attente », « Patient absent », « Annulée ») ; « 0 séance restante » est une information de nuance Attention (état normal d'une PEC entièrement consommée), jamais de nuance Erreur (D-C7).

U2.7 Erreur à côté de la cause. Given un refus 409 (par exemple `SEANCE_FACTUREE`, capture 19) sur une carte située sous la ligne de flottaison, When il survient, Then le message apparaît DANS la carte concernée, reçoit le focus et est visible dans la fenêtre sans défilement manuel (D-C11) ; le contenu détaillé des messages est dans la tranche 3a.

U2.8 Fiche patient. Given un patient, Then l'en-tête montre le nom, l'état du consentement en mots, la liste de ses PEC avec leur statut en mots, et une seule « Prochaine action » choisie par table de décision : consentement non recueilli, « Recueillir le consentement » ; sinon aucune PEC et patient CNAM déclaré, « Créer la prise en charge » (kiné) ; sinon aucune série planifiée, « Planifier une série » ; sinon « Ouvrir l'agenda » ; la secrétaire voit « À faire par le kiné : créer la prise en charge » à la place du bouton PEC ; les autres actions (Modifier, Archiver s'il existe, etc.) sont secondaires.

U2.9 Nom du patient. Given l'agenda, la fiche, la mémoire, la caisse, les impayés, la facture et le reçu, Then l'ordre d'affichage à l'écran est « Prénom Nom » partout (D-C4, défaut proposé, QO-77) ; les documents imprimés copient ce qui a été émis et ne changent pas.

U2.10 Poids. Given `ng build` à la fin de la tranche, Then le bundle initial est <= 500 ko (budget du projet, D-21), sinon le plan écrit explique l'écart et le CEO décide du nouveau budget (QO-73) ; D-21 est mise à jour dans `dette-technique.md` dans les deux cas.

U2.11 Non-régression. Given la tranche, Then 1071 npm (plus les nouveaux) et 268 e2e verts à 1366 px, le fichier de référence des `data-testid` est respecté (U1a.0), et de nouveaux e2e à 390 x 844 couvrent : marquer une séance faite, encaisser, ouvrir une fiche patient en secrétaire (texte « À faire par le kiné » présent, aucun appel 403).

Démo : sur téléphone, la sœur parcourt sa journée dans l'agenda (une séance prévue, marquée faite, encaissée), puis ouvre une fiche patient et suit le bouton principal.

---

### S-UI-3a. Chaque erreur dit comment se débloquer, et qui peut le faire

Priorité : MUST. Taille M. Dépend de 1b. Sources : [WF] trous 2, 3, 4, 5, 7, 11, 16, 24 et les tableaux de gardes (colonnes « Déblocage » et « Qui peut débloquer ») ; [CAP] D-C3, D-C11, D-C12 ; [DT] D-83 ; [DC] chaque erreur indique comment se débloquer et qui.

En tant que secrétaire, je veux que le message d'erreur me dise s'il faut demander au kiné et quoi lui demander afin de ne plus rester bloquée devant un refus que je ne peux pas lever ; en tant que kiné, je veux un lien direct vers l'action qui débloque.

Tranche : front (catalogue de messages en trois parties, gestion des 403 d'accès, emplacement des erreurs) ; côté API seulement si l'architecte constate qu'une information manque (voir U3a.5). Aucune règle de garde modifiée.

Critères d'acceptation :

U3a.1 Catalogue. Given les 24 codes de l'index de `workflows-metier.md` section 3, Then chacun a dans `fr.json` trois textes : ce qui se passe, comment se débloquer, qui peut le faire (Kiné, Secrétaire, Tous, Personne) ; un test échoue si un code n'a pas ses trois textes ou en contient un vide ; l'arabe garde ses clés en `TODO_AR` (non traduit, parité des clés seulement).

U3a.2 Séance sur facture ou encaissée (trou 2). Given une secrétaire qui tente de changer le statut d'une séance facturée (`SEANCE_FACTUREE`) ou encaissée (`SEANCE_ENCAISSEE`), Then le message dit « Demandez au kiné d'annuler la facture par un avoir (ou le paiement), puis modifiez la séance » sans bouton d'avoir ni d'annulation ; Given un kiné, Then le même message propose le lien qui ouvre la facture ou l'encaissement concerné ; Given `PEC_FACTUREE` à la réouverture, Then même principe ; Given une PEC avec facture active, Then le bouton « Rouvrir » est désactivé AVANT le clic avec la raison affichée à côté (D-C2).

U3a.3 Hors accord (trou 11). Given une secrétaire qui marque une séance faite alors qu'aucune séance autorisée ne reste (409 `HORS_ACCORD_CONFIRMATION_REQUISE`), Then le dialogue explique que seul le kiné peut la valider, ne propose pas « Confirmer », et AUCUN appel avec `confirmer = true` n'est envoyé (test) ; Given un kiné, Then le dialogue actuel est conservé.

U3a.4 Raisons exploitées (trous 3, 4, 5). Given `ENCAISSEMENT_NON_CORRIGEABLE`, Then trois messages distincts selon `raison` (`PAIEMENT_ACTIF`, `FACTURE_ACTIVE`, `ENCAISSEMENT_ABANDONNE`), le dernier disant de rouvrir l'encaissement depuis la séance ; Given `DOCUMENT_NON_FACTURABLE`, Then le message distingue « cette séance donne droit à un reçu » de « rien à facturer au patient, la CNAM prend toute la séance » ; Given `ACCORD_REQUIS`, Then la `raison` (`EN_ATTENTE` ou `REFUSEE`) choisit le message (D-87) ; Given `PAIEMENT_DEJA_ANNULE` sur une ligne d'annulation, Then le message n'affirme pas qu'un paiement est annulé.

U3a.5 Information manquante. Given un cas dont le front ne peut pas choisir le message (par exemple distinguer `DOCUMENT_NON_FACTURABLE` « reçu » de « reste à charge 0 » à partir des données déjà chargées), Then l'architecte ajoute une `raison` au corps de l'erreur (changement de contrat compatible, version du contrat relevée) ; sinon aucun changement d'API.

U3a.6 PEC verrouillée (trou 7). Given `PEC_VERROUILLEE`, Then le message est la variante « sans issue » de U1b.5 : « Cette PEC est déposée ou remboursée : elle ne peut plus être modifiée. Aucune correction n'est possible pour l'instant. » Aucun chemin n'est inventé ; le sujet reste ouvert (QO-78, QO-36, QO-63, QO-65). Ce message est écrit pour être réutilisé par S7a.

U3a.7 Accès refusé (D-83, D-C12). Given une secrétaire qui ouvre `/factures-pec/:id` ou toute route interdite par permission, Then une page « Cette partie est réservée au kiné » avec un lien vers l'agenda s'affiche (`data-testid` dédié) au lieu de la redirection silencieuse ; Given l'accès par défaut `/` ou une route inexistante, Then le comportement actuel de redirection est conservé ; les e2e `SecretaireE2E` qui attendent un retour sur l'agenda sont adaptés dans la même tranche (changement de test justifié par ce critère, vérifié par le reviewer).

U3a.8 Motif d'avoir (D-C3). Given le dialogue d'avoir sans motif, When je valide, Then le message dit « Choisissez un motif d'annulation » à côté du champ.

U3a.9 Conflit de version (trou 16). Given `VERSION_CONFLICT`, Then le message nomme l'objet (PEC, rendez-vous, encaissement) et propose « Recharger » qui recharge CET objet, sans perdre la page ; Given `TRANSITION_INTERDITE`, Then le message dit que l'état a changé et propose de recharger.

U3a.10 Stabilité des tests. Given l'inventaire de U1a.0(c), Then chaque e2e qui lisait un texte de message est migré vers un attribut stable `data-code` posé sur le bloc d'erreur ; le `data-testid` existant du conteneur d'erreur reste ; le `data-code` n'affiche rien à l'écran ; le code technique n'est jamais montré à l'utilisateur hors d'un détail replié « Détails pour le support ».

U3a.11 Mobile et non-régression. Given 390 px, Then chaque message tient sans défilement horizontal et le focus est dessus ; 1071 npm et 268 e2e verts (hors adaptations de U3a.7 et U3a.10, listées).

Démo : en secrétaire sur téléphone, changer une séance facturée (message « Demandez au kiné ... »), puis la même chose en kiné (lien vers la facture).

---

### S-UI-3b. Parcours PEC, séances, facture et encaissement lisibles

Priorité : SHOULD. Taille L. Dépend de 1b, 2 (module de statuts), 3a. Sources : [WF] 2.1, 2.2, 2.4, 2.6, 2.7 (libellés, prochaines actions), trous 13, 14, 23 ; [CAP] D-C2, D-C5, D-C6, D-C7, D-C9, D-C10 ; [DC] stepper PEC, séances, facture, encaissement ; un seul bouton « Prochaine action ».

En tant que kiné, je veux voir où en est une prise en charge (dossier, accord, séances faites, facture) et un seul bouton pour l'étape suivante afin de facturer la CNAM sans me tromper ; en tant que secrétaire, je veux voir le même avancement en lecture et savoir ce que le kiné doit faire.

Tranche : front (fiche PEC, panneau de facturation, facture, reçu, dialogue d'encaissement) ; aucune route nouvelle (les états viennent des lectures existantes : PEC, aperçu de facturation, encaissement, facture active).

Critères d'acceptation :

U3b.1 Stepper de la PEC. Given une fiche PEC, Then un `Etapes` à 4 étapes « Dossier », « Accord CNAM », « Séances faites (x sur y) », « Facture CNAM » ; l'étape courante est la première non terminée dans cet ordre ; une étape qui attend un tiers (réponse de la CNAM) est « en attente » avec un texte, sans bouton principal ; Given la PEC en brouillon complet, accord en attente, kiné, Then « Dossier » en cours, « Accord CNAM » en attente, bouton principal « Confirmer » ; Given PEC confirmée, accord reçu, 10 séances faites sur 10, sans facture, Then « Facture CNAM » en cours, bouton principal « Voir l'aperçu et générer la facture » ; Given une facture active, Then les 4 étapes sont faites et le principal est « Imprimer la facture » (« Ajouter à une déclaration » arrive avec S7a) ; Given un accord refusé, Then « Accord CNAM » en erreur et le principal est « Corriger l'accord si le refus est une erreur » ; Given une secrétaire, Then même stepper en lecture et texte « À faire par le kiné : ... » à la place du bouton.

U3b.2 Statuts de la PEC en mots. Given la PEC, Then les deux axes (accord, cycle) s'affichent avec les libellés des tableaux 2.1 et 2.2 (« Réponse de la CNAM attendue », « Accord reçu », « Accord réduit : X séances sur Y », « Accord refusé », « Brouillon », « Confirmée (validée par le cabinet) ») ; une ligne de test par ligne de tableau.

U3b.3 Alertes hiérarchisées (D-C7). Given une PEC avec consentement non recueilli, accord refusé et 0 séance restante, Then trois blocs de nuances DIFFÉRENTES : consentement en Attention, refus en Erreur avec son déblocage, « 0 séance restante » en information neutre ; jamais trois blocs rouges identiques.

U3b.4 Panneau de facturation au bon temps (D-C2). Given une facture CNAM déjà générée, Then le panneau parle au présent (« Séances facturées », « Facture d'essai ») et plus au futur ; Given l'aperçu, Then les motifs de blocage sont affichés comme `MessageDeblocage` (PEC non confirmée, accord en attente ou refusé, tarif manquant, aucune séance facturable, liste changée) avec la première action de déblocage.

U3b.5 Séances exclues expliquées. Given l'aperçu avec des séances exclues (`HORS_ACCORD`, `AU_DELA_ACCORD`, `ENCAISSEE_HORS_CNAM`), Then chaque exclusion porte sa raison en mots simples (tableau 2.7) et ce que cela change pour le patient.

U3b.6 Stepper de l'encaissement. Given un encaissement, Then un `Etapes` à 3 étapes « Séance faite », « Payée », « Document remis » ; Given reste à payer, Then le principal est « Encaisser » ou « Encaisser le reste » ; Given payée et facture, « Remettre la facture » ; Given payée avec PEC, « Imprimer le reçu » ; Given encaissement abandonné, l'état « Encaissement abandonné » avec « Rouvrir » ; Given reste à charge 0 (trou 15), « Rien à payer par le patient » en nuance Neutre, sans bouton de paiement ; le dialogue d'encaissement s'affiche en plein écran sur 390 px.

U3b.7 Gestes irréversibles. Given un geste qui ne se défait pas (émettre un avoir, et plus tard Déposer, S7a lot 2), Then une confirmation dit en une phrase ce qui change, ce qui ne se défait plus, et qui peut agir ensuite ; le bouton de confirmation a un libellé d'action (« Annuler la facture par un avoir »), jamais « OK » ; Given l'avoir, Then le texte dit que les séances sont « libérées » et redeviennent facturables, pas « annulées » (D-C10).

U3b.8 Documents. Given le mémoire, la facture, l'avoir, le reçu, Then : phrase naturelle au pluriel correct (« 10 séances effectuées », D-C6) ; le reçu affiche le nom du cabinet et la PEC (D-C9) ; le filigrane ne recouvre plus les dates ni le lien d'origine (D-C5, position et opacité seulement) ; AUCUN autre texte de document n'est changé (contenu légal en attente du comptable, QO-42, D-57) ; l'impression reste sans barre de navigation.

U3b.9 Régularisation guidée (COULD, trou 13). Given une alerte « Part CNAM à régulariser » et un kiné, Then un guide en quatre pas (annuler le paiement, avoir si facture, corriger, ré-encaisser) affiche l'étape courante et le bouton correspondant ; Given une secrétaire, Then « À faire par le kiné » ; si ce critère est trop gros, il passe en story à part.

U3b.10 Table unique des statuts. Given le module de statuts du front, Then les états dérivés (`PLANIFIE`, `EFFECTUE` payée ou non, accord, cycle, facture, reçu) sont calculés à UN seul endroit et chaque écran l'appelle ; `workflows-metier.md` est mis à jour quand un libellé change (règle écrite en tête de ce document).

U3b.11 Non-régression. Given la tranche, Then 1071 npm et 268 e2e verts, `data-testid` de référence respectés, nouveaux e2e à 390 x 844 sur le parcours de la capture 04 à 18 (aperçu, génération, avoir, nouvelle facture) en kiné et la lecture seule en secrétaire.

Démo : sur téléphone, le kiné suit le stepper d'une PEC de « Confirmer » jusqu'à la facture et à l'avoir ; la secrétaire ouvre la même fiche et voit ce qu'elle ne peut pas faire.

---

### S-UI-4a. Onboarding : checklist, états vides, aide contextuelle

Priorité : SHOULD. Taille M. Dépend de 1a, 1b, 2, 3a. Sources : [DC] onboarding à la première connexion (checklist, états vides explicatifs, aide contextuelle) ; [WF] trou 10 (termes), message `REQUIRED` du tarif de séance (secrétaire sans tarif par défaut) ; [CAP] capture 13, 14b (listes sans état vide explicatif). Besoin non sourcé dans `docs/recherche/` : à confirmer avec la sœur (QO-76).

En tant que nouveau kiné qui ouvre l'application pour la première fois, je veux une liste courte de premiers pas, des écrans vides qui m'expliquent quoi faire et une aide là où les mots sont techniques, afin de faire ma première séance encaissée le premier jour sans appeler personne.

Tranche : base (table de préférences d'onboarding par utilisateur), API (lecture de l'avancement et masquage), écran (accueil, états vides, aide).

Critères d'acceptation :

U4a.1 Base et API. Given une migration Flyway, Then une table `onboarding_utilisateur` (utilisateur, cabinet, `checklist_masquee_le` NULL, clés composites cabinet-utilisateur, aucune donnée de santé) existe ; Given `GET /moi/onboarding`, Then la réponse contient la liste des étapes avec leur état et le drapeau masquée ; Given `PUT /moi/onboarding/masquage`, Then la préférence est enregistrée pour CET utilisateur ; Given un utilisateur d'un autre cabinet, Then il ne voit ni ne modifie rien (404 uniforme) ; sans session 401. (Noms de routes laissés à l'architecte ; un paquet `onboarding` existe déjà depuis S1 : à vérifier s'il convient.)

U4a.2 Checklist dérivée, pas stockée. Given un kiné sans donnée, When j'ouvre l'accueil, Then la checklist montre au plus 5 étapes avec « 0 sur 5 » : régler le tarif et la durée par défaut du cabinet, ajouter un patient, planifier une série de séances, créer une PEC (si le patient est à la CNAM), encaisser une séance ; Given que j'ai ajouté un patient, Then « Ajouter un patient » passe fait sans autre action et la progression devient « 1 sur 5 » (état calculé à la lecture des données du cabinet, comme le veut la leçon du trou 23) ; chaque étape est un lien vers l'écran concerné.

U4a.3 Par rôle. Given une secrétaire, Then ne sont listées que les étapes dont elle a le droit (patient, série, encaissement) ; Given le tarif par défaut absent, Then la secrétaire voit « Demandez au kiné de renseigner le tarif par défaut dans les paramètres » (message `REQUIRED` en 3a) et non une étape qu'elle ne peut pas faire.

U4a.4 Masquer et retrouver. Given la checklist, When je clique « Masquer », Then elle disparaît, la préférence survit au rechargement et à une autre session du même utilisateur ; When j'ouvre « Aide » (menu Plus ou barre haute), Then je peux la réafficher ; Given toutes les étapes faites, Then la checklist affiche un message de fin puis se masque d'elle-même à la visite suivante.

U4a.5 États vides explicatifs. Given une liste vide parmi : patients, agenda de la semaine, PEC d'un patient, caisse du jour, impayés, déclarations (après S7a), Then l'écran affiche un titre, une à deux phrases qui expliquent à quoi sert la liste, et un bouton principal selon le droit du rôle ; Given les impayés vides, Then le ton est positif (« Aucun impayé ») sans bouton ; Given un rôle sans le droit, Then « À faire par le kiné » remplace le bouton ; un test piloté par table couvre toutes les listes.

U4a.6 Aide contextuelle. Given les 6 termes PEC, accord de la CNAM, confirmée, séance hors accord, mémoire de séances, avoir, When je touche l'icône d'aide à côté du terme, Then une feuille de 60 mots au plus s'ouvre (accessible au clavier, fermeture par Échap et par bouton) avec le texte du glossaire ; le texte n'est pas un conseil médical ni juridique ; son contenu est relu par la sœur (QO-69).

U4a.7 Mobile et non-régression. Given 390 px, Then la checklist, les états vides et l'aide tiennent sans défilement horizontal ; les tests d'isolation des deux cabinets couvrent `onboarding_utilisateur` ; 1071 npm et 268 e2e verts ; aucune donnée réelle dans les fixtures.

Démo : créer un nouveau cabinet de test, se connecter, voir « 0 sur 5 », ajouter un patient (progression 1 sur 5), masquer, recharger.

---

### S-UI-4b. Cabinet de démonstration

Priorité : COULD. Taille M. Dépend de 4a, de la décision QO-72 et, avant toute exposition publique, de D-84 (E-1 à E-3, D-1). Sources : [DC] cabinet de démonstration dans l'onboarding ; [WF] numérotation sans trou et factures d'essai (ADR-016, ADR-028).

En tant que nouveau kiné, je veux essayer l'application sur un cabinet fictif déjà rempli afin de comprendre le parcours sans risquer de mélanger de faux patients et de vrais documents.

Règle de sécurité de la tranche : le cabinet de démonstration est un cabinet SÉPARÉ (locataire distinct) ; il n'est JAMAIS créé à l'intérieur du cabinet réel de l'utilisateur, car une facture de démonstration consommerait un numéro de la suite SANS TROU du vrai cabinet (D-6, ADR-016).

Tranche : base (jeu de données de démonstration chargé par fixture), API (réinitialisation du cabinet de démonstration, réservée à ses comptes), écran (accès et bandeau).

Critères d'acceptation :

U4b.1 Isolation. Given deux cabinets, l'un réel et le cabinet de démonstration, When un utilisateur du cabinet réel lit patients, agenda, factures, journal, Then il ne voit aucune donnée de la démonstration, et inversement (404 uniforme, deux sens) ; Given la suite de numéros du cabinet de démonstration, Then elle est indépendante de celle du cabinet réel (une facture de démonstration ne change pas le prochain numéro du réel, test).

U4b.2 Données fictives. Given le jeu de démonstration, Then tous les noms sont inventés, les adresses finissent par `@example.test`, aucun numéro, montant ni texte n'est repris des captures ou des fichiers du CEO (revue du reviewer) ; il couvre un parcours complet : un patient hors CNAM avec facture, un patient avec PEC confirmée, accord reçu et séances faites prêtes à facturer.

U4b.3 Essai forcé. Given le cabinet de démonstration, Then le mode essai est toujours actif (numéros `E-`, filigrane), ne peut pas être levé (D-51 ne s'applique pas), et le bandeau « DONNÉES FICTIVES » est visible ; Given une facture de démonstration, Then elle n'est jamais proposée à une déclaration (garde S7a L1.9).

U4b.4 Réinitialisation. Given un compte du cabinet de démonstration, When je clique « Recommencer la démonstration », Then les données reviennent à l'état du jeu initial, l'action est auditée, et elle n'existe pas pour un compte d'un cabinet réel (403) ; Given deux personnes qui essaient en même temps, Then la réinitialisation est refusée proprement si une autre est en cours (409 avec message).

U4b.5 Accès. Given QO-72 tranchée, Then l'accès est conforme au choix : (a) environnement de démonstration partagé (profil `demo` existant, comptes fournis, réinitialisation), ou (b) cabinet bac à sable créé par compte ; aucun bouton de connexion sans identifiants n'est ajouté à l'écran de connexion d'un environnement de production tant que D-84 n'est pas soldé (drapeau de configuration, test).

U4b.6 Non-régression. Given la tranche, Then 1071 npm et 268 e2e verts ; l'isolation est ajoutée aux e2e à deux cabinets existants.

Démo : le CEO ouvre la démonstration sur téléphone, génère une facture d'essai, recommence la démonstration.

---

### Hors périmètre de S-UI (explicite)

- Traduction en arabe, activation de `arabeActif`, bouton de langue, validation visuelle en RTL (D-17, D-41, D-65, E-12) : seule la PRÉPARATION (CSS logique, tests automatisés) est livrée.
- Toute correction de règle métier : trous 1, 6, 8, 14, 15, 17, 18, 19, 20, 21, 24 de `workflows-metier.md` et leurs décisions (le front les expose, ne les corrige pas). Le trou 17 (perte financière silencieuse) reste le plus grave : il relève du PO et de l'architecte, pas de S-UI.
- Les écrans de S7a (déclarations, « À déclarer ») : ils sont réalisés dans S7a avec les composants de 1b. L'étape « Déclaration » du stepper s'ajoute après le lot 2 de S7a.
- Une fonction « Demander au kiné » (message, notification, tâche) : S-UI affiche seulement le texte « À faire par le kiné » (QO-70).
- Mode hors ligne, PWA, application native, notifications, SMS (QO-20 : pas de hors-ligne dans le MVP).
- Tableau de bord chiffré, statistiques, thème modifiable par cabinet, mode sombre, animations décoratives.
- Refonte du contenu légal des documents (QO-42, D-57, D-73) : seuls la mise en page (position du filigrane) et les phrases de D-C6, D-C9, D-C10 changent.
- Changement du modèle de permissions (D-72) ; modification du cookie `Secure` ou de toute règle de sécurité.
- Menu déroulant pour les actions secondaires de l'agenda (QO-75), catalogue d'actes, S5.

### Risques

| # | Risque | Effet | Parade |
|---|---|---|---|
| R1 | Un `data-testid` ou un bouton déplacé casse les 268 e2e | Régression | U1a.0 : fichier de référence et test ; actions secondaires gardées dans le DOM ; une seule navigation dans le DOM par largeur (U1a.4) |
| R2 | Des e2e lisent des TEXTES de messages : changer les messages (3a) les casse | Rouge massif | Inventaire dès 1a ; migration vers `data-code` (U3a.10), seul changement de test autorisé avec celui de U3a.7 |
| R3 | Test sur téléphone impossible : le cookie `Secure` est inchangé, donc la connexion échoue en HTTP sur une adresse du réseau local (seul `localhost` est traité comme sûr) | La sœur et le CEO ne peuvent pas tester | Prévoir un accès HTTPS (Caddy ou tunnel), décision du CEO en QO-74 ; ne jamais assouplir le cookie |
| R4 | Budget de bundle : 654 ko contre 500 ko (D-21) ; le thème et les composants peuvent l'alourdir | Avertissement qui devient une erreur | Mesure en 1a, aucune hausse, objectif <= 500 ko en 2 (U2.10), arbitrage du CEO sinon (QO-73) |
| R5 | La table des « Prochaines actions » du front diverge de la vérité du serveur (trou 23) | Bouton principal faux | Module unique piloté par les tableaux de `workflows-metier.md`, un test par ligne, le serveur reste autorité (409 et 403 gérés) |
| R6 | Cabinet de démonstration mélangé au cabinet réel : numérotation sans trou et factures d'essai faussées | Faute comptable | Locataire séparé obligatoire (4b), essai forcé, tests d'isolation |
| R7 | Vocabulaire et premiers pas non confirmés par la sœur | Libellés à refaire | Maquettes et QO-69, QO-76 avant les tranches 2 et 4a ; glossaire en un seul fichier, donc peu coûteux à changer |
| R8 | Les tranches 2 et 3b grossissent (L) et retardent S7a | Retard de S7a | S7a (back) démarre en parallèle ; les écrans de S7a n'attendent que 1a et 1b ; 3b et 3b.9 peuvent être coupées |
| R9 | RTL préparé mais jamais vu en arabe | Surprises à l'activation | Tests automatisés de CSS logique ; revue visuelle déjà portée par D-17, D-41, D-65 |
| R10 | Les écrans cachent une action selon le rôle alors que l'API l'autorise (ou l'inverse) | Incohérence | Les droits viennent de la session ; tests croisés 403 côté API conservés ; le front n'ajoute aucun droit |
| R11 | Mobile testé sur Chrome uniquement ; le téléphone de la sœur est inconnu | Défaut propre à un navigateur | QO-74 demande le modèle et le navigateur ; un contrôle manuel final sur ce téléphone |

### Maquettes à produire pour validation du CEO (avant de coder la tranche concernée)

Trois maquettes, format 390 x 844 (mobile), français, données inventées (noms de fantaisie, `@example.test`), livrées en images statiques ou HTML statique sous `docs/produit/maquettes/` (le PO ne les dessine pas : l'architecte ou le dev front les réalise à partir de cette liste). Chacune montre les deux rôles quand c'est indiqué.

| # | Maquette | Écrans à montrer | Ce que le CEO valide | Bloque |
|---|---|---|---|---|
| M1 | Agenda mobile | Vue Jour avec 3 cartes (Prévue, Faite à encaisser, Annulée) : un bouton principal, « Autres actions » ; barre de navigation basse et feuille « Plus » ; vue Semaine à 390 px (défilement) ; la même carte en secrétaire avec le texte « À faire par le kiné » ; accueil avec séances du jour | Style sobre (couleurs, nuances), navigation basse, hauteur des cartes, lisibilité au pouce, libellés de statuts | 1a, 2 |
| M2 | Fiche patient avec « Prochaine action » | Fiche d'un patient avec consentement non recueilli ; la même avec PEC confirmée ; variante secrétaire ; état vide de la liste des patients ; aide contextuelle ouverte sur « PEC » | Un seul bouton principal, ordre « Prénom Nom », glossaire, ton des états vides et de l'aide | 1b, 2, 4a |
| M3 | Parcours de facturation | Fiche PEC avec stepper à 4 étapes (cas : brouillon, accord en attente, prête à facturer, facturée, accord refusé) ; aperçu de facturation avec séances exclues et raisons ; dialogue d'avoir (geste irréversible) ; message de déblocage en kiné et en secrétaire (séance facturée) ; stepper d'encaissement à 3 étapes ; variante secrétaire en lecture | Stepper (horizontal ou vertical à 390 px), alertes hiérarchisées, messages de déblocage, confirmation des gestes irréversibles | 3a, 3b |

Chaque maquette est validée par le CEO, puis montrée à la sœur sur téléphone (QO-69, QO-76) avant le codage de la tranche. Les composants de 1b sont d'abord visibles dans `/ui` : c'est le premier contrôle réel sur le téléphone.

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
7. S7a, S7b : ne pas asserter la continuité des numéros de facture d'un fichier ; code d'acte « 71 » à isoler comme constante du générateur ; bureau de dépôt = paramètre du cabinet (plan S4 section 13, déjà prévu). v0.6 : voir aussi « Impacts pour l'architecte » dans la section S7a.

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
| Écran « Déclaration » de l'outil actuel : un bureau, statuts, résumé, tableau, impressions en lot, bouton fichier [O2] ; règles du CEO du 2026-11-24 [DC] ; facture CNAM de référence (`facture-cnam-structure-reference.md`) | S7a (lots 1 et 2) ; capture à consigner dans `docs/recherche/` |
| Fichier de déclaration (FK 6, FK 7) ; dépôt sur clé USB (QO-26 [C]) ; code 71 (OC 2) | S7b |
| Catalogue d'actes (OC 2) | Section « Catalogue d'actes » (proposé, hors compte) |
| ATMP, salles, équipements, fiche cabinet étendue (OC 3) ; rappels SMS, ordonnance scannée, exercices, Import QR, RH, hors-ligne | Hors MVP, voir PRD section 5 |
| Décisions du CEO du 2026-11-24 : mobile d'abord, style sobre, fondations avant S7a, une « Prochaine action », stepper, statuts clairs, erreurs avec déblocage, onboarding, arabe préparé ; `workflows-metier.md` (trous 2, 3, 4, 5, 7, 9, 10, 11, 12, 13, 15, 16, 23, 24, libellés par objet) ; `captures-parcours/LISEZMOI.md` (D-C1 à D-C12) ; D-21, D-34, D-83 | S-UI-1a à S-UI-4b |
