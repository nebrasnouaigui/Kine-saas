# Plan du DURCISSEMENT (hors S-UI) : trois trous de workflow (trous 1, 17 et 18)

Version 0.1, 2026-11-28. Statut : PROPOSÉ, rien n'est codé. Auteur : architecte. Entrées : `CLAUDE.md`, `workflows-metier.md` (section 4, trous 1, 17, 18), `stories.md`, `questions-ouvertes.md`, `dette-technique.md`, ADR-016, 018, 024, 025, 028, 029, 031, 032, `plan-S7a.md`, plan S6b, code actuel de `priseencharge`, `rendezvous` et `facturation` (lecture seule, citations `fichier:ligne`).
ADR : **ADR-033** (les trois hypothèses recommandées). Contrat : `openapi.yaml` 0.12.0 (S7a) vers **0.13.0** (section 8, NON modifié par ce plan). Aucune donnée réelle : noms inventés (Amel, Karim, Sonia).

Principe commun : ces trois gardes REFUSENT une écriture (ou, pour le trou 17, la confirment puis marquent des séances) ; elles ne modifient JAMAIS une facture, un avoir, un reçu, un paiement ni un numéro. Les documents émis restent immuables (ADR-028 point 3 : seul `statut` de la facture et `liberee` de ses lignes sont modifiables, par l'avoir).

---

## 0. Constats préalables (preuves) et corrections du constat initial

1. **Le trou 1 est une contradiction de documents, pas un simple oubli.** ADR-018 v0.3 (point « Invariant 3 ») écrit « ils se figent à DEPOSEE (et dès qu'une facture active existe, S6b : 409 `FACTURE_ACTIVE`) ». Le plan S6b (section 3.4, ligne 77) et le Javadoc de `GardePecFacturee.java:11-17` écrivent l'inverse : « Modifier l'accord, la fréquence ou la référence d'ordonnance reste permis ». Un test API (`FacturationPecSignauxApiTest.java:60-70` et `:88-97`) et un test e2e (`GardeSeanceFactureeE2E.java:114-144`, nom d'affichage « S6b-4 Accord ou fréquence modifiés après la facture : permis ») figent ce choix. Corriger le trou 1 revient donc à RETOURNER une décision déjà livrée : le CEO doit le dire (question Q1).
2. **Nuance sur le constat « sans signal ».** `workflows-metier.md` dit que l'accord peut passer à refusé ou en attente sans signal. Le code dit autre chose : `PecLecture.java:34` pose `autorisees = 0` pour EN_ATTENTE et REFUSEE, et `FacturePecService.java:131` lève `ACCORD_REDUIT_APRES_FACTURE` dès que `lignes > autorisees` : le signal PARAÎT donc aussi dans ces deux cas, avec un libellé inexact (« réduit »). Le test de caractérisation C1 tranche ; si le signal est confirmé, le trou 1 est « aucune garde et un libellé faux », pas « aucun signal ».
3. **Le trou 17 est bien silencieux côté argent.** `ReglesPec.java:98-105` calcule `depassement = max(0, faites - autorisees)` : il est affiché sur l'écran de la PEC mais relié à rien. `RegularisationCalcul.java:18-32` ne compare que `(pec_id, hors_accord)` : réduire l'accord ne change aucun des deux, donc AUCUN signal « part CNAM à régulariser ». `SelectionSeancesFacturables.java:31-36` exclut ensuite les séances les plus récentes (`AU_DELA_ACCORD`) de la facture CNAM, et le texte de l'aperçu dit « le patient la règle » : c'est faux dans la créance, dont la part CNAM figée n'a pas changé. Exemple chiffré fictif : Amel, tarif total 26,500 DT, part CNAM 11,500 DT, reste à charge 15,000 DT, 10 séances faites et payées 15,000 DT chacune ; le médecin contrôleur réduit l'accord à 8 ; la facture CNAM porte 8 x 11,500 = 92,000 DT ; **2 x 11,500 = 23,000 DT ne sont réclamés à personne**, sans message sur les encaissements.
4. **Le trou 18** : `RendezVousService.java:103-142` (`modifier`) ne contient aucune garde de facturation ; la seule garde du service d'agenda est `garde.verifierQuitterEffectue` (`:188`) et `verifierDetacherDePec` (`:215`). `FactureSeance.java:27` (`date_seance`, `updatable = false`) et `Facture.java:40` (`date_prestation`, `updatable = false`) figent la date ; le mémoire de séances, lui, est recalculé à la demande (ADR-029 point 10) : après un déplacement, le mémoire et la facture divergent. Un seul chemin de production change une date : `RendezVousService.modifierEnTransaction` (`AgendaDemo.java:127` n'est que le semis de démonstration).
5. **Qui peut quoi (code).** Accord : `PRISE_EN_CHARGE_ECRIRE`, KINE seulement (`PecController.java:261-262`, `Permissions.java:14-19`). Avoir : `ENCAISSEMENT_ANNULER` + `FACTURE_PEC_GERER`, KINE seulement (ADR-029 point 7). Déplacer une séance : `AGENDA_ECRIRE`, donc secrétaire incluse (`RendezVousController.java:45-46`). Conséquence : les messages des trous 1 et 17 s'adressent toujours au kiné ; celui du trou 18 s'adresse aussi à la secrétaire et doit dire « À faire par le kiné » (trou 2).

---

## 1. Coordination avec S7a lot 1 (travail en parallèle)

| Sujet | S7a lot 1 (en cours) | Durcissement | Règle |
|---|---|---|---|
| Migrations | `V8__declaration_cnam.sql` ; S-UI-4b prend `V9` (plan S7a section 3) | **aucune migration** (colonnes et index existent) | Si une migration devient nécessaire : `V10`, annoncée au CEO avant écriture. Ne jamais toucher `V1` à `V8` |
| Fichiers communs | `ApiExceptionHandler`, `Contraintes`, `Permission`, `AuditAction`, `FacturePecService.avoirEnTransaction`, `FactureRef`, `openapi.yaml`, `ContratOpenApiTest`, `ArchitectureTest`, `ReglesArchitecture`, `FacturePecTestBase` | `ApiExceptionHandler` (aucun changement attendu : `ConflitAvecDetails` suffit), `openapi.yaml`, `ContratOpenApiTest`, `FacturePecTestBase` (helpers de test), `ArchitectureTest` (règles sur les ports) | **Ne démarrer le code qu'après le merge de S7a lot 1** ; la branche part de `main` à jour. Cette phase de plan n'écrit que des fichiers neufs |
| Ports | `DeclarationDeFacture` (facturation, implémenté par `declaration`), `FacturesPourDeclaration`, `PecPourDeclaration` | étend `GardePecFacturee` (priseencharge) et `GardeStatutSeance` (rendezvous), tous deux implémentés par `facturation` | UN implémenteur par port (règle ArchUnit R9) ; `priseencharge` et `rendezvous` n'appellent jamais `facturation` ni `declaration` |
| Garde d'avoir | `FACTURE_DECLAREE` après `PEC_VERROUILLEE` | message de `FACTURE_ACTIVE` et de `SEANCE_FACTUREE` dit « avoir » ; si la facture est dans une déclaration l'avoir est refusé (`FACTURE_DECLAREE`) | Raison `DECLARATION` ajoutée à `FACTURE_ACTIVE` seulement APRÈS S7a (tranche T1b, optionnelle) |
| Verrous | ordre v0.5 : praticien, PEC (triées), rendez-vous, encaissement, déclaration, compteur | aucun nouveau verrou ; les gardes prennent des verrous déjà dans l'ordre | Test d'ordre déterministe rejoué en T2 |
| Contrat | 0.11.0 vers 0.12.0 | 0.12.0 vers 0.13.0 | Le dernier mergé rebase le numéro de version |

---

## 2. Trou 1 : garde `FACTURE_ACTIVE` sur l'accord de la PEC (story DUR-1)

### 2.1 État actuel (preuve)
- `PecService.java:174-190` `enregistrerAccord` : seule garde de cycle `ReglesPec.accordEnregistrable` (`ReglesPec.java:56-58`) = 409 `PEC_VERROUILLEE` si DEPOSEE ou REMBOURSEE. Aucune lecture de la facture.
- `FACTURE_ACTIVE` n'existe que comme `raison` de `ENCAISSEMENT_NON_CORRIGEABLE` (`EncaissementService.java:222`).
- `GardePecFacturee` ne porte que `verifierReouverture` (`PecService.java:217`).
- Les écritures de facture sérialisent sur le verrou de la PEC (`FacturePecService.java:156` `verrouillerEtLireFacturation`), et `enregistrerAccord` prend le même verrou (`PecService.java:177`) : il n'y a pas de nouvelle course, seulement un contrôle à ajouter sous ce verrou.

### 2.2 Comportement cible
Sous le verrou de la PEC, après `PEC_VERROUILLEE` et avant tout calcul : si la décision change le statut d'accord OU le nombre autorisé calculé (comparaison `ReglesPec.calculerAccord` contre l'état courant) ET qu'une facture CNAM active existe pour la PEC, 409 `FACTURE_ACTIVE`, rien n'est écrit, aucune ligne d'audit. Même valeur = succès sans effet (comme aujourd'hui pour une PEC inchangée). Hypothèse H-DUR-1 option (A) ; option (B) : ne refuser que descente sous le nombre de lignes, EN_ATTENTE, REFUSEE.

### 2.3 Règle métier
Une facture active dit à la CNAM « j'ai réalisé N séances dans l'accord de la PEC ». Tant qu'elle est active, l'accord qui la fonde ne change pas. Pour changer l'accord : annuler la facture (avoir, kiné), enregistrer le nouvel accord, générer une nouvelle facture. Fréquence et référence d'ordonnance restent libres (hors sujet de l'accord, `ReglesPec.java:22`).

### 2.4 Numérotation et factures déjà émises
Aucun numéro consommé par le refus. La facture active reste inchangée, son numéro aussi. Le chemin de déblocage consomme : un numéro pour l'avoir (suite commune, ADR-028 point 3), puis un numéro pour la nouvelle facture (ADR-029 point 2) : à dire dans le message (« une nouvelle facture aura un nouveau numéro »). Aucune facture déjà émise n'est modifiée ; les PEC déjà en situation « accord changé après facture » (données antérieures, éventuellement en démonstration) gardent leur signal `ACCORD_REDUIT_APRES_FACTURE`.

### 2.5 Erreur et message de déblocage
| Code | HTTP | Quand | Quoi | Comment | Qui |
|---|---|---|---|---|---|
| `FACTURE_ACTIVE` (extension `raison` : `FACTURE`) | 409 | accord changé avec une facture CNAM active | « Cette PEC a une facture CNAM active : l'accord ne peut plus changer. » | « Annuler la facture par un avoir, enregistrer le nouvel accord, puis générer une nouvelle facture (nouveau numéro). » + lien « Ouvrir la facture CNAM » | KINE |
| `FACTURE_ACTIVE`, `raison = DECLARATION` (T1b, après S7a) | 409 | la facture est dans une déclaration BROUILLON | « ... la facture est dans une déclaration en préparation. » | « La retirer de la déclaration, annuler la facture par un avoir, puis enregistrer le nouvel accord. » | KINE |
| `PEC_VERROUILLEE` | 409 | PEC déposée (inchangé, prioritaire) | existant | « Aucune correction n'est possible pour l'instant. » | PERSONNE |

Clés : `deblocage.FACTURE_ACTIVE.{quoi,comment,qui,lien}` dans `fr.json`, mêmes clés `TODO_AR` dans `ar.json`, entrée dans `catalogue-deblocage.ts` (test de parité existant). Distinguer ce code de la `raison` homonyme de `ENCAISSEMENT_NON_CORRIGEABLE` : deux entrées de catalogue, deux espaces de clés (à écrire dans le test du catalogue).

### 2.6 Migration
Aucune.

### 2.7 Impact sur les tests et e2e existants
- `FacturationPecSignauxApiTest.java:60-70` (`un_accord_reduit_sous_le_nombre_de_lignes...`) : après la facture, `accord(...)` doit répondre 409 `FACTURE_ACTIVE` ; le signal `ACCORD_REDUIT_APRES_FACTURE` est testé par une mise à jour SQL directe de `nb_autorisees` (donnée antérieure simulée) pour garder le code du signal couvert.
- `FacturationPecSignauxApiTest.java:88-97` (`les_deux_signaux_ensemble...`) : même traitement (l'accord est abaissé par SQL).
- `GardeSeanceFactureeE2E.java:114-144` : réécrit. Variante 1 : réduire l'accord après la facture = 409, facture inchangée (SQL avant et après), message de déblocage affiché ; après l'avoir, l'accord passe. Variante 2 : l'accord est relevé à 12 AVANT la génération (déplacer l'appel `accord(.., 12)` avant `genererPecOk`), puis une séance de plus effectuée donne `SEANCES_NON_FACTUREES` (ce signal reste atteignable). La partie « ACCORD_REDUIT_APRES_FACTURE visible dans le panneau » est retirée de l'e2e (couverte par le test API à SQL).
- À auditer en T1 : `FacturePecE2E` (appels `PecApi.accord` avant génération : inchangés), `FacturePecAvoirE2E`, `PermissionsFacturePecE2E`, `CapturesBlocagesE2E` (captures de messages), `PecE2E`.
- Frontend : `mock-pec.ts` et `mock-facture-pec.ts` (le mock doit refuser aussi), `accord-dialog.component.ts` (affiche le message de déblocage), `catalogue-deblocage.spec.ts`, `i18n-s6b.spec.ts`.

### 2.8 Tests d'abord
1. **Caractérisation C1** (T0, verts sur le code actuel) `AccordApresFactureCaracterisationTest` : facture active sur 3 lignes ; `accord ACCORDEE 2`, `accord REFUSEE`, `accord EN_ATTENTE` répondent 200 ; la facture (ligne SQL) et ses lignes ne changent pas ; le signal `ACCORD_REDUIT_APRES_FACTURE` est présent dans les trois cas (confirme ou infirme la nuance du point 0.2) ; le même accord renvoyé est 200.
2. **Rouge** : `ReglesAccordFactureTest` (pur) : table (statut courant, nb courant, décision, facture active) vers autorisé ou refusé, y compris « même valeur » ; `AccordFactureActiveApiTest` : 409 `FACTURE_ACTIVE`, aucune ligne `audit_log` ajoutée, `version` de la PEC inchangée, facture et lignes identiques ; après l'avoir (kiné) l'accord passe et la génération suivante prend un nouveau numéro ; secrétaire = 403 (inchangé) ; autre cabinet = 404 ; PEC sans facture = 200 ; facture déjà annulée (statut ANNULEE) = 200 (l'index actif ne la voit plus) ; PEC DEPOSEE = `PEC_VERROUILLEE` (priorité).
3. **Concurrence** `AccordGenerationConcurrenceTest` : deux threads, génération contre changement d'accord, 20 tours : jamais « facture active ET accord modifié » ; les deux se sérialisent sur le verrou de la PEC (même schéma que `GardeFacturePecConcurrenceTest`).
4. **Architecture** : `PecService` n'importe pas `facturation` ; `GardePecFacturee` garde un seul implémenteur.

### 2.9 Risques de régression
Élevé sur les tests (3 réécrits, section 2.7) ; faible sur le code (une méthode de port, un appel). Risque métier : le kiné ne peut plus noter un accord complémentaire tardif sans avoir ; atténué par l'option (B) (question Q2). Risque de confusion de vocabulaire `FACTURE_ACTIVE` (code contre raison) : couvert par le catalogue.

---

## 3. Trou 18 : déplacer une séance déjà facturée (story DUR-2)

### 3.1 État actuel (preuve)
Voir 0.4. `RendezVousController.java:45-46` : `PATCH /rendez-vous/{id}`, permission `AGENDA_ECRIRE`. `modifierEnTransaction` (`RendezVousService.java:118-142`) verrouille le praticien (`verifierDisponibilite`, `:132`) puis écrit, sans lire facture ni créance. `GardeStatutSeance.java:10-27` n'expose que `verifierQuitterEffectue` et `verifierDetacherDePec`.

### 3.2 Comportement cible
Si la séance est EFFECTUE et que la modification change son JOUR local (fuseau du cabinet, ADR-009), alors, dans la transaction : (1) si elle a une PEC, verrou de la PEC par `controleAccord.verrouillerEtLire` (comme `changerStatut`, `:176` : PEC puis rendez-vous) ; (2) verrou `FOR UPDATE` du rendez-vous (`:187`) ; (3) nouveau port `GardeStatutSeance.verifierDeplacerSeance(UUID rendezVousId)` : ligne `facture_seance` non libérée (facture CNAM active) OU facture de séance active sur sa créance, alors 409 `SEANCE_FACTUREE` (raison `DATE`). Le port prend le verrou de la créance seulement dans le second cas (même ordre que `GardeStatutSeanceFacturation.java:72`). Changement d'heure ou de durée dans le même jour, changement de praticien, séance non EFFECTUE : aucune garde. Option (A) : refuser aussi durée et praticien ; option (C) : refuser aussi si un paiement existe sans facture (`SEANCE_ENCAISSEE`, raison `DATE`).

### 3.3 Règle métier
La date d'une séance facturée est écrite sur un document figé (facture CNAM : `facture_seance.date_seance` ; facture hors CNAM : `date_prestation`) et lue par le mémoire de séances : elle ne change qu'après annulation de la facture. Une PEC déposée ou remboursée verrouille déjà ses séances EFFECTUE (`PEC_VERROUILLEE` par `verrouillerEtLire`), ce qui protège aussi le mémoire des séances non facturées de ce dossier. Une séance encaissée sans facture n'a pas de document qui écrive sa date : pas de garde (H-DUR-2), à confirmer.

### 3.4 Numérotation et factures déjà émises
Aucune facture ni numéro touché. Déblocage : avoir (nouveau numéro de la suite commune), déplacer, nouvelle facture (nouveau numéro). Les factures déjà émises dont la date diverge d'un déplacement passé (données antérieures) ne sont pas corrigées ; elles peuvent être listées par une requête de contrôle (section 7.3).

### 3.5 Erreur et message de déblocage
| Code | HTTP | Quand | Quoi | Comment | Qui |
|---|---|---|---|---|---|
| `SEANCE_FACTUREE` (extension `raison = DATE`) | 409 | jour d'une séance EFFECTUE sur facture active | « Cette séance est sur une facture : on ne peut pas changer son jour. » | « Annuler la facture par un avoir, puis déplacer la séance et refaire la facture (nouveau numéro). » + lien « Ouvrir la facture » | **KINE** (la secrétaire voit « À faire par le kiné ») |
| `PEC_VERROUILLEE` | 409 | PEC déposée, séance EFFECTUE rattachée | existant | « Aucune correction n'est possible pour l'instant. » | PERSONNE |
| `SEANCE_ENCAISSEE` (`raison = DATE`), seulement option (C) | 409 | paiement actif sans facture | variante du message existant | « Annuler le paiement, puis déplacer la séance. » | KINE |

Limite connue, à écrire dans le message de l'écran : si la facture est dans une déclaration, l'avoir recommandé sera lui-même refusé (`FACTURE_DECLAREE`, S7a), message explicite et sans issue si la déclaration est confirmée ; le message de déplacement ne l'anticipe pas (le port de déclaration appartient à `facturation`, pas à `rendezvous`). Variante `lien` du catalogue : `deblocage.SEANCE_FACTUREE.DATE.*` (le catalogue gère déjà des variantes, voir `VERSION_CONFLICT.PEC`).

### 3.6 Migration
Aucune.

### 3.7 Impact sur les tests et e2e existants
Aucun e2e existant ne déplace une séance facturée (les e2e qui utilisent `DeplacerDialogPage` : `AgendaE2E`, `SecretaireE2E`, `CapturesBlocagesE2E`, `AgendaFicheMobileE2E`, `ParametresCabinetE2E` portent sur des séances PLANIFIE ou non facturées : à confirmer en T2 par exécution). Nouveaux e2e : `GardeSeanceFactureeE2E` gagne « déplacer une séance facturée : 409, message, séance inchangée » (kiné et secrétaire), après l'avoir le déplacement passe. Frontend : `deplacer-dialog.component.ts` affiche l'erreur par le composant de déblocage ; `mock-agenda.ts` refuse aussi ; `catalogue-deblocage.ts` et `ar.json` (`TODO_AR`).

### 3.8 Tests d'abord
1. **Caractérisation C3** (T0) `DeplacementSeanceFactureeCaracterisationTest` : séance EFFECTUE facturée (facture CNAM, puis facture de séance hors CNAM) déplacée d'un jour par `PATCH` : 200 ; `facture_seance.date_seance` et la facture inchangées ; `GET memoire-seances` montre le NOUVEAU jour, la facture l'ancien (la divergence est le défaut documenté).
2. **Rouge** : `ReglesDeplacementTest` (pur : jour local comparé, `23:30 UTC` le 31 décembre = 1er janvier à Tunis ; même jour = autorisé) ; `DeplacementSeanceFactureeApiTest` (409, version du rendez-vous et audit inchangés, séance libre = 200, même jour 200, praticien changé 200, séance PLANIFIE 200, après avoir 200, secrétaire 409 avec le même code, autre cabinet 404, PEC déposée `PEC_VERROUILLEE`) ; `DeplacementConcurrenceTest` (génération de facture contre déplacement : la facture porte toujours la date courante de la séance, ou le déplacement est refusé ; jamais de divergence) ; test d'ordre des verrous déterministe (une connexion tient l'encaissement, une seconde tente `FOR UPDATE NOWAIT` sur PEC puis rendez-vous : ADR-024 v0.3 point 7).
3. **Architecture** : `rendezvous` ne dépend pas de `facturation` ; le port garde un seul implémenteur.

### 3.9 Risques de régression
Moyen : on ajoute un verrou de PEC dans `modifier` pour une séance EFFECTUE avec PEC (même coût que `changerStatut`). Risque d'interblocage si l'ordre est inversé : l'appel vient APRÈS `verifierDisponibilite` (praticien d'abord). Risque métier : correction d'une date erronée de séance déjà facturée = avoir puis refaire (coût réel pour le kiné : numéros consommés) ; atténué par le choix de ne refuser que le changement de JOUR.

---

## 4. Trou 17 : accord réduit APRÈS des séances faites (story DUR-3)

### 4.1 État actuel (preuve)
Voir 0.3. Résumé : `PecService.java:182` commente « JAMAIS de recalcul des séances déjà rattachées (ADR-024) » ; `RendezVous.java:82-99` : `hors_accord` n'est posé qu'en entrant en EFFECTUE ou en rattachant ; aucun chemin n'existe pour le poser après coup, hormis détacher puis rattacher une séance avec confirmation (`RendezVousService.java:208-236`).

### 4.2 Test de caractérisation obligatoire (premier acte de la story, T0)
`AccordReduitApresSeancesCaracterisationTest` (nouveau, `backend/src/test/java/tn/kine/facturation/`, marqué `@Tag("caracterisation")`, en-tête : « documente le comportement actuel ; à RÉÉCRIRE, pas à supprimer, par la tranche T3 ») sur le scénario d'Amel (10 séances, accord 10, tarif CNAM 11,500, tarif total 26,500) :
1. Les 10 séances sont EFFECTUE normales (`hors_accord = false`), chacune avec une créance OUVERTE : part CNAM 11 500, reste à charge 15 000 (millimes), payée.
2. `POST /pec/{id}/accord ACCORDEE 8` : **200**, statut REDUITE, aucune confirmation demandée, aucun avertissement.
3. `compteurs` : faites 10, autorisees 8, restantes 0, `depassement 2` ; `hors_accord` de toutes les séances toujours faux (SQL).
4. Encaissement des séances 9 et 10 : `regularisation = AUCUNE` ; part CNAM figée inchangée ; solde 0.
5. `GET /pec/{id}/facturation` : 8 facturables, 2 exclues `AU_DELA_ACCORD` (les deux plus récentes), TTC 92 000 ; génération : facture de 8 lignes.
6. Calcul de la perte : somme des parts CNAM des créances des 2 séances exclues = 23 000 millimes, présente dans AUCUN écran ni signal (assertion : aucune réponse de `/encaissements`, `/patients/{id}/solde` ni `/impayes` ne la mentionne).
7. Variante « accord REFUSEE avec 10 séances faites » : 200, `depassement 10`, mêmes constats ; variante « accord EN_ATTENTE posé après coup » : 200, `depassement` 0 (EN_ATTENTE n'est jamais un dépassement, `ReglesPec.java:99`).
Ce test est vert sur le code actuel, committé SEUL avant toute modification (T0). Il est le filet : la tranche T3 le réécrit pour décrire le nouveau comportement et son diff dans la revue montre exactement ce qui change.

### 4.3 Décision métier manquante : deux options (ADR-033 H-DUR-3)
**Option 1 (recommandée) : confirmer puis marquer hors accord, atomique.** Réduire l'accord de sorte que `faites > nouveau nombre autorisé` (ou refuser avec des séances faites) répond 409 `ACCORD_SOUS_SEANCES_FAITES` avec `nbSeances` (N = faites - nouveau nombre, ou toutes pour REFUSEE) et `partCnamEnJeuMillimes` (N x tarif CNAM). Avec `confirmerDepassement = true`, dans la même transaction et sous le verrou de la PEC : l'accord est enregistré ET les N séances EFFECTUE normales les plus récentes (ordre `debut` puis `id`, le même que `SelectionSeancesFacturables.java:28`) passent `hors_accord = true` (une ligne d'audit `UPDATE_RDV` par séance, `details.horsAccord`, + `UPDATE_PEC` `operation=ACCORD` avec `horsAccordMarques = N`). Ensuite le signal existant « part CNAM à régulariser » (`RegularisationCalcul`, motif `HORS_ACCORD_MODIFIE`) apparaît sur les encaissements concernés et le parcours existant (annuler le paiement, avoir si facture, corriger, ré-encaisser ; trou 13) s'applique : le patient doit alors la part CNAM, ou le kiné décide de l'absorber en laissant le signal ouvert. Avantages : aucune perte silencieuse ; une seule source de vérité ; aucune migration ; la sélection de facture ne rencontre plus `AU_DELA_ACCORD` pour les nouvelles données. Inconvénients : une confirmation dans un cas fréquent (séances faites avant l'accord) ; pas de retour arrière automatique.
**Option 2 : signaler sans marquer.** Pas de confirmation ; l'accord s'enregistre ; un signal calculé `DEPASSEMENT_ACCORD` (nouveau motif de régularisation) apparaît sur les encaissements des séances `AU_DELA_ACCORD` (calcul groupé par page, à écrire sans N+1) ; le kiné doit alors détacher puis rattacher chaque séance avec confirmation (parcours caché) pour la régulariser. Avantage : plus petit côté écriture, réversible. Inconvénients : lecture plus lourde des encaissements, perte toujours possible par inaction, plus d'étapes manuelles.

**Recommandation : option 1**, à condition que le CEO accepte la confirmation supplémentaire (question Q4) ; l'option 2 si la sœur répond (QO-2) que les réductions sont rares et que le cabinet absorbe l'écart.

### 4.4 Règle métier (option 1)
- Déclencheur : décision qui laisse `faites_normales > autorisees` avec accord ACCORDEE, REDUITE ou REFUSEE. Jamais pour EN_ATTENTE ni pour une augmentation. N = max(0, faites - autorisees) ; REFUSEE : autorisees = 0.
- Quelles séances : les N plus récentes parmi les EFFECTUE de la PEC non déjà hors accord (celles que la facture exclurait de toute façon).
- Ordre des gardes de `enregistrerAccord` : `VERSION_CONFLICT`, `PEC_VERROUILLEE`, `FACTURE_ACTIVE` (T1), puis `ACCORD_SOUS_SEANCES_FAITES`. Donc jamais de marquage de séances d'une facture active.
- Pas de promotion automatique (ADR-024 amendement v0.2 point 5) : relever l'accord plus tard ne remet pas les séances dans l'accord. Réparation d'une erreur de saisie : détacher puis rattacher la séance, sauf si facturée (`SEANCE_FACTUREE`). Piste d'une « régularisation » en un clic : dette D-32, non incluse ici.
- Permission : `PRISE_EN_CHARGE_ECRIRE` pour l'accord ET sa confirmation (une seule), donc aucune impasse 409 puis 403 (trou 11).

### 4.5 Numérotation et factures déjà émises
Le marquage n'émet rien. Aucune facture CNAM n'existe au moment du marquage (garde `FACTURE_ACTIVE`). Les suites réalisées par la régularisation existante sont inchangées : le paiement annulé garde son numéro de reçu, un nouveau reçu ou une facture hors CNAM prend le numéro suivant (ADR-025 v0.2, ADR-028). Aucun numéro consommé par le refus 409.

### 4.6 Erreur et message de déblocage
| Code | HTTP | Quand | Quoi | Comment | Qui |
|---|---|---|---|---|---|
| `ACCORD_SOUS_SEANCES_FAITES` (extension `nbSeances`, `partCnamEnJeuMillimes`) | 409 | accord inférieur aux séances faites, sans confirmation | « Cet accord est inférieur au nombre de séances déjà faites : N séances ne seront pas payées par la CNAM. » | « Confirmer : les N séances les plus récentes seront marquées hors accord, et leur part CNAM (X DT) sera à régulariser avec le patient. » | KINE |
| (suite, signal existant) « part CNAM à régulariser » | signal | sur chaque encaissement concerné | existant, motif `HORS_ACCORD_MODIFIE` | parcours d'annulation, d'avoir, de correction | KINE |

### 4.7 Migration
Aucune (option 1 comme option 2). Il n'y a aucune donnée réelle : pas de reprise des PEC antérieures ; une requête de contrôle (7.3) liste les dossiers de démonstration avec `depassement > 0`.

### 4.8 Impact sur les tests et e2e existants
- `PecSuiviE2E.java:215-234` (« 4 séances faites sous accord en attente, puis accord de 2 : dépassement signalé ») : l'appel d'accord exige maintenant la confirmation ; l'assertion `depassement = 2` devient `horsAccord = 2` et `depassement = 0` ; l'indicateur `depassementPresent()` de `PecDetailPage` change de sens (remplacé par le compteur « hors accord »).
- `FacturePecE2E.java:234-240` (« accord réduit à 8 sur 10 : 2 dernières au-delà de l'accord ») : l'accord doit passer par la confirmation ; les 2 séances sont exclues pour la raison `HORS_ACCORD` (« hors accord »), plus `AU_DELA_ACCORD`. Adapter `PecApi.accord` (nouveau paramètre `confirmerDepassement`), `AccordDialogPage` (second temps de confirmation).
- `RattachementRetroactifTest.java:62` et `RattachementRetroactifE2E` : portent sur le rattachement (déjà confirmé) : inchangés.
- `CompteursPecTest`, `ReglesPecTest` (compteurs) : inchangés ; `SelectionSeancesFacturablesTest` : inchangé (le code `AU_DELA_ACCORD` reste).
- `DonneesDemoPecTest.java:70, 79, 136` et `PecDemo.java:97` (démonstration, PEC REDUITE) : vérifier en T3 qu'aucune PEC de démonstration ne descend sous ses séances faites ; sinon le semis passe par le service ou le domaine, pas par l'API.
- Frontend : `accord-dialog.component.ts` (second temps : montant en jeu, bouton de confirmation), `pec-compteurs.component.ts`, `mock-pec.ts` (le mock refuse sans confirmation, marque les séances), `statut-pec.ts` et `etapes-pec.ts` (libellés), `composants.spec.ts`, `catalogue-deblocage.ts`, `fr.json`/`ar.json` (`TODO_AR`).

### 4.9 Tests d'abord (après C2, section 4.2)
1. **Purs (rouges)** : `DepassementAccordTest` (table : faites, nouvel accord, hors accord existants vers N ; EN_ATTENTE vers 0 ; augmentation vers 0 ; REFUSEE vers toutes) ; `ChoixSeancesHorsAccordTest` (les N plus récentes, ordre `debut` puis `id`, exclut les séances déjà hors accord, égalité d'heure stable) ; cohérence croisée avec `SelectionSeancesFacturables` (les séances marquées sont exactement celles qu'il exclurait : test de propriété sur 200 jeux aléatoires).
2. **API** : 409 sans confirmation avec `nbSeances` et `partCnamEnJeuMillimes`, rien d'écrit (SQL : `hors_accord` et accord inchangés, aucune ligne d'audit) ; avec confirmation : accord enregistré, N séances `hors_accord = true`, audit (1 `UPDATE_PEC` + N `UPDATE_RDV`), compteurs `depassement 0` et `horsAccord N` ; signal « à régulariser » sur les encaissements (motif `HORS_ACCORD_MODIFIE`) ; le parcours de correction existant aboutit (annuler, corriger, ré-encaisser : part CNAM 0, reste à charge = tarif total) ; secrétaire 403 ; autre cabinet 404 ; confirmation inutile (pas de dépassement) acceptée sans effet ; REFUSEE avec séances faites ; EN_ATTENTE sans confirmation ; PEC avec facture active = `FACTURE_ACTIVE` (priorité).
3. **Concurrence** : changement d'accord contre `changerStatut` EFFECTUE de la même PEC (même verrou : sérialisés ; le résultat respecte l'invariant `faites_normales <= autorisees`) ; contre un déplacement de séance.
4. **Verrous** : PEC puis lignes de rendez-vous triées par id (jamais l'encaissement ni le praticien) ; test d'ordre déterministe.
5. **Atomicité** : exception simulée au marquage de la k-ième séance : accord et séances inchangés (rollback complet).
6. **Réécriture de C2** : devient `AccordReduitApresSeancesTest` (même scénario, nouvelle attente), en conservant les mêmes noms de méthodes quand c'est possible pour un diff lisible.

### 4.10 Risques de régression
Élevé : touche `PecService.enregistrerAccord`, un nouveau chemin d'écriture sur `rendez_vous` depuis `priseencharge` (dépendance déjà permise : `priseencharge` dépend de `rendezvous`, jamais l'inverse), les compteurs, la sélection de facture, 4 tests API et 2 e2e. Mitigations : tranche séparée en deux commits (noyau pur + API, puis front + e2e) ; C2 committé avant ; revue de la propriété « séances marquées = séances exclues » ; le code `AU_DELA_ACCORD` n'est pas supprimé.

---

## 5. Ordre de livraison (petites tranches verticales)

Une story = une branche = un commit propre (`CLAUDE.md`). Prérequis : S7a lot 1 mergé (section 1).

| Tranche | Contenu | Démontrable | Estimation |
|---|---|---|---|
| **T0** `story/dur-0-caracterisation` | C1, C2, C3 seuls, VERTS sur le code actuel, aucune ligne de production ; `@Tag("caracterisation")` ; document des constats chiffrés dans l'en-tête | on voit en test la perte de 23,000 DT, l'accord changé sous facture, la date divergente | 0,5 jour |
| **T1** `story/dur-1-accord-facture-active` (DUR-1) | méthode de port, `FACTURE_ACTIVE`, messages fr/ar, catalogue, réécriture des 3 tests (2.7), front (dialogue + mock) | le kiné essaie de changer l'accord sous facture : message précis ; après l'avoir il passe | 1 jour |
| **T1b** (optionnelle, après S7a) | `raison = DECLARATION` | facture dans une déclaration brouillon : message qui dit de la retirer | 0,5 jour |
| **T2** `story/dur-2-deplacement-seance-facturee` (DUR-2) | port `verifierDeplacerSeance`, garde dans `modifier`, `raison = DATE`, messages, e2e | la secrétaire essaie de déplacer une séance facturée : message « à faire par le kiné » | 1 jour |
| **T3** `story/dur-3-accord-sous-seances-faites` (DUR-3, après réponse Q3 et Q4) | noyau pur, confirmation 409, marquage atomique, audit, réécriture de C2 ; sans front | API : accord réduit sous 10 séances faites demande la confirmation et marque 2 séances | 1,5 jour |
| **T4** même story, second commit | dialogue de confirmation avec montant, mocks, e2e réécrits (`PecSuiviE2E`, `FacturePecE2E`) | écran : « 2 séances ne seront pas payées : 23,000 DT », confirmer, signal sur l'encaissement | 1 jour |

Ordre : T0 puis T1 et T2 (indépendantes, en parallèle possible, fichiers distincts) puis T3 et T4. T3 vient après T1 car son ordre de gardes en dépend. T1 et T2 peuvent partir sans attendre la décision du CEO sur le trou 17. Chaque tranche : tests rouges d'abord, code minimal, `mvn verify` et `npm test`, revue par le reviewer.

## 6. Fichiers à créer ou modifier (aperçu, tout est à confirmer à l'ouverture de chaque tranche)

### 6.1 Backend (`backend/src/main/java/tn/kine/`)
- `priseencharge/service/GardePecFacturee.java` : ajouter `verifierModificationAccord(UUID pecId)` ; corriger le Javadoc (il affirme encore que l'accord reste permis).
- `facturation/service/GardePecFactureeFacturation.java` : implémenter (même lecture que `:28`, `findActivePec`).
- `priseencharge/service/PecService.java` : `enregistrerAccord` : garde T1 puis calcul T3 (confirmation, marquage).
- `priseencharge/service/ReglesAccord.java` (nouveau, pur) et `DepassementAccord.java` (nouveau, pur).
- `priseencharge/api/PecController.java` / `AccordRequest` : champ `confirmerDepassement` (additif, défaut faux).
- `rendezvous/service/GardeStatutSeance.java` : `verifierDeplacerSeance(UUID)` ; `rendezvous/service/RendezVousService.java` : appel dans `modifierEnTransaction` après `verifierDisponibilite`.
- `rendezvous/domain/RendezVous.java` : méthode de domaine `marquerHorsAccord(Instant)` (réservée à EFFECTUE rattaché ; contrainte `ck` de la base déjà en place) ; port de lecture/écriture appelé par `priseencharge` (à nommer à l'ouverture de T3 : `RendezVousLecture` expose déjà des lectures).
- `facturation/service/GardeStatutSeanceFacturation.java` : implémenter `verifierDeplacerSeance` (facture CNAM : `lignes.existeActive` ; facture de séance : `encaissements` puis `factures.findActive`).
- `commun/erreur/ApiExceptionHandler.java` : aucun changement attendu (`ConflitAvecDetails` existe, `Conflit` aussi).
- Aucune migration.

### 6.2 Tests backend (`backend/src/test/java/tn/kine/`)
`facturation/AccordApresFactureCaracterisationTest`, `facturation/AccordReduitApresSeancesCaracterisationTest`, `facturation/DeplacementSeanceFactureeCaracterisationTest` (T0) ; `priseencharge/service/ReglesAccordTest`, `DepassementAccordTest`, `ChoixSeancesHorsAccordTest` ; `facturation/AccordFactureActiveApiTest`, `AccordGenerationConcurrenceTest`, `DeplacementSeanceFactureeApiTest`, `DeplacementConcurrenceTest`, `priseencharge/AccordSousSeancesFaitesApiTest`, `AccordSousSeancesFaitesConcurrenceTest` ; modifiés : `FacturationPecSignauxApiTest`, `ArchitectureTest`/`ReglesArchitecture` (ports), `ContratOpenApiTest`, `FacturePecTestBase` (helper `accord(..., confirmer)`).

### 6.3 Frontend (`frontend/`)
`core/erreurs/catalogue-deblocage.ts` (+ spec), `public/i18n/fr.json` et `ar.json` (`TODO_AR`, test de parité), `features/prise-en-charge/accord-dialog.component.ts`, `features/agenda/deplacer-dialog.component.ts`, `core/api/mock-pec.ts`, `mock-facture-pec.ts`, `mock-agenda.ts`, `core/api/pec.models.ts`. Règle du projet : les mocks suivent le contrat.

### 6.4 e2e (`e2e/`)
Modifiés : `tests/GardeSeanceFactureeE2E.java` (réécriture 2.7 et ajout du déplacement), `tests/PecSuiviE2E.java`, `tests/FacturePecE2E.java`, `support/PecApi.java` (`accord` avec confirmation), `pages/AccordDialogPage.java`, `pages/PecDetailPage.java`. À rejouer entièrement : suite complète sur pile neuve (D-98).

### 6.5 Documents (à mettre à jour avec les tranches)
`workflows-metier.md` (trous 1, 17, 18 : statut, états, messages ; correction du constat « sans signal »), `openapi.yaml` 0.13.0, amendements d'ADR-018 (point « FACTURE_ACTIVE » implémenté), ADR-024 (point 5, `depassement` traité), ADR-029 (point 6, gardes e et f) ; `stories.md` (S-DUR), `dette-technique.md`, `questions-ouvertes.md`. À ne pas répéter l'oubli de D-165 : écrire les amendements dans le premier commit de documentation de la story.

## 7. Divers

### 7.1 Journal d'audit
Un refus n'écrit aucune ligne (échec fermé, rollback). T3 écrit : `UPDATE_PEC` (`operation=ACCORD`, `statutAccord`, `nbAutorisees`, `horsAccordMarques`) et une ligne `UPDATE_RDV` par séance marquée (`details.horsAccord=true`, `patient_id`). Jamais de nom, jamais de n° d'assuré (ADR-006).

### 7.2 Sécurité et isolation
Toutes les lectures et écritures nouvelles filtrent par `cabinet_id` (ports : `TenantContext.courant()`). Tests d'isolation dans chaque tranche (autre cabinet = 404, aucun effet de bord).

### 7.3 Requêtes de contrôle (runbook, pas de code applicatif)
(a) factures actives dont `date_seance` diffère du jour local du rendez-vous ; (b) PEC avec `depassement > 0` ; (c) PEC avec facture active et `lignes > nb_autorisees`. À exécuter en démonstration avant la première donnée réelle ; résultats attendus : vides après T1 et T2 pour les nouvelles écritures.

### 7.4 i18n
Messages FR d'abord ; mêmes clés en `TODO_AR` (le test de parité l'impose ; trou 22 de `workflows-metier.md`). Aucun message ne porte de donnée personnelle.

## 8. Contrat d'API (fragment pour 0.13.0)

```yaml
# POST /pec/{id}/accord  (AccordRequest)
AccordRequest:
  properties:
    confirmerDepassement:
      type: boolean
      default: false
      description: >
        Confirme que les séances déjà faites au-delà du nouvel accord soient marquées hors accord (409 ACCORD_SOUS_SEANCES_FAITES sinon).
# réponses 409 ajoutées : FACTURE_ACTIVE (extension raison : FACTURE | DECLARATION),
#   ACCORD_SOUS_SEANCES_FAITES (extension nbSeances: integer, partCnamEnJeuMillimes: integer int64)
# PATCH /rendez-vous/{id} : 409 SEANCE_FACTUREE avec extension raison : DATE (et SEANCE_ENCAISSEE si option C)
```
Les extensions passent par `ConflitAvecDetails` (ADR-008). Le contrat reste additif : aucun client existant ne casse.

## 9. Risques globaux et parades

| # | Risque | Parade |
|---|---|---|
| R1 | Retourner la décision « accord permis après facture » (plan S6b) sans que le CEO l'ait compris | Question Q1 explicite ; C1 documente l'existant ; ADR-033 amende ADR-018 |
| R2 | Interblocage (verrous) avec la génération, l'avoir, la déclaration (S7a) | aucun nouveau verrou hors ordre ; tests d'ordre et de concurrence dans T1, T2, T3 |
| R3 | Rebase douloureux avec S7a (fichiers communs) | démarrer après le merge du lot 1 ; contrat versionné à la fin |
| R4 | Faux sentiment de sécurité : les gardes ne couvrent pas les données antérieures | requêtes de contrôle 7.3 ; signaux conservés ; aucune donnée réelle aujourd'hui |
| R5 | Confirmation d'accord trop fréquente (séances faites avant l'accord) | message qui dit l'enjeu en dinars ; option 2 en repli ; question à poser à la sœur (QO-2) |
| R6 | Marquage hors accord à tort (erreur de saisie de l'accord) sans retour arrière | confirmation avec montant ; détacher puis rattacher ; régularisation en un clic proposée en dette (D-32) |
| R7 | Message de déblocage qui renvoie vers un avoir impossible (facture déclarée, PEC déposée) | `PEC_VERROUILLEE` prioritaire ; `raison = DECLARATION` en T1b ; limite écrite en 3.5 |
| R8 | e2e longs et fragiles réécrits en bloc | réécriture par tranche, noms conservés, suite entière rejouée avant merge |

## 10. Questions et décisions pour le CEO

| N° | Décision | Recommandation | Bloque |
|---|---|---|---|
| Q1 | Retourner le choix du plan S6b (« accord modifiable après facture ») et appliquer la garde `FACTURE_ACTIVE` d'ADR-018 ? | Oui | T1 |
| Q2 | Garde stricte (A : tout changement d'accord refusé) ou souple (B : on peut RELEVER l'accord, pas le baisser) ? À demander à la sœur : un accord complémentaire arrive-t-il après la facturation ? | A (simple, ADR-018 littéral) ; B si oui | T1 |
| Q3 | Trou 17 : option 1 (confirmer puis marquer hors accord) ou option 2 (signal seul, marquage manuel) ? À demander à la sœur : le médecin contrôleur réduit-il souvent les séances, et qui supporte la différence ? (QO-2) | Option 1 | T3 |
| Q4 | Accepter une confirmation supplémentaire quand l'accord arrive après des séances déjà faites (cas fréquent, QO-44) ? | Oui, avec le montant en jeu | T3 |
| Q5 | Trou 18 : refuser le changement de JOUR seulement (B) ou toute modification de début, durée ou praticien (A) ? | B | T2 |
| Q6 | Une séance encaissée SANS facture peut-elle être déplacée ? | Oui (aucun document ne porte sa date) | T2 |
| Q7 | La secrétaire qui se heurte à `SEANCE_FACTUREE` : texte « À faire par le kiné » suffit-il (QO-70) ? | Oui | T2 |
| Q8 | Fusionner T1 et T2 dans une seule story, ou garder deux branches (une story = une branche) ? | Deux branches | planning |
| Q9 | Autoriser le démarrage de T0 avant le merge de S7a lot 1 (tests neufs seulement) ? | Non, après le merge | planning |

## 11. Résumé en 3 lignes
1. Trois gardes ajoutées sous les verrous existants, sans migration ni écriture sur un document émis : accord figé par une facture active (DUR-1), jour d'une séance facturée figé (DUR-2), accord réduit sous les séances faites = confirmation puis marquage hors accord (DUR-3).
2. Tranche T0 d'abord : trois tests de caractérisation verts sur le code actuel (dont la perte de 23,000 DT sur 2 séances), puis T1, T2 en parallèle, puis T3 et T4 ; départ après le merge de S7a lot 1.
3. Trois réécritures de tests existants à assumer (`GardeSeanceFactureeE2E`, `FacturationPecSignauxApiTest`, `PecSuiviE2E` et `FacturePecE2E`) ; ADR-033 propose, ne tranche pas.
