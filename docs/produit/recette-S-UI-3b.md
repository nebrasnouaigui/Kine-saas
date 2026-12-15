# Recette S-UI-3b et front de D-120 (dev-frontend, 2026-11-26)

Branche `story/s-ui-3b`. RIEN n'est commité. Back, cookie `Secure`, e2e (lancement) : non touchés. Fichiers hors périmètre front : seulement `docs/`.

## 0. Résultat en bref

- `npm run test:ci` : **125 fichiers, 1778 tests verts** (départ : 116 fichiers, 1528 tests ; +9 fichiers, +250 tests). Aucun test supprimé ; des tests existants ont changé de TEXTE seulement (section 6).
- `build:poids` (mesure sans `--consigner`) : **340 974 octets**, égal à la valeur consignée (340 974) : vert mais SANS MARGE. Une première mesure donnait 340 988 : la cause était 14 octets de CSS global (`.dialogue-plein-ecran`), retirés. `poids-initial.json` non modifié.
- Chrome réel (headless, `ng serve --configuration mock` sur 4300, arrêté ensuite ; 4200, 8080, PG, n8n et job-ops non touchés) : kiné et secrétaire, 390 et 1366 px : **0 erreur, 0 avertissement console**, aucun débordement horizontal.
- 18 mutants sur les gardes de permission et les règles de statut : tous tués (section 3). Trois ont d'abord survécu et ont fait ajouter des tests.
- NON fait : T9 (hors périmètre), rubriques repliables de la fiche patient (D-126). e2e adaptés et E1 écrits ensuite par le testeur : voir `recette-S-UI-3b-e2e.md` (287 verts, 0 rouge).

## 1. Critères

| Critère | Livré | Preuve |
|---|---|---|
| D-120 front | `RendezVous.encaissement` (objet, null ou absent) passé tel quel en `paiement` de `statutSeance` ; carte : « Faite, à encaisser », « Faite, paiement partiel », « Faite et payée » ; actions « Encaisser », « Encaisser le reste », « Remettre la facture » (hors CNAM) ; mock étendu (`encaissementDeSeance`, clé toujours présente, nul si abandonnée) ; l'agenda RELIT les séances à la fermeture de la boîte d'encaissement (défaut trouvé dans Chrome : la carte restait « Faite ») | `rdv-carte.component.spec.ts` (+13), `mock-agenda-encaissement.spec.ts` (7), `agenda-page.component.spec.ts`, Chrome |
| D-128 | Garde unique dans `ProchaineAction` (secondaire sans droit omise ; principale : « À faire par » sauf `texteSansDroit: false`) ; la carte ne filtre plus | `prochaine-action.component.spec.ts` (+3), mutants M1, M2 |
| U3b.1 / T1 | `core/statuts/etapes-pec.ts` : 4 étapes, étape courante, attente d'un tiers sans bouton, principal unique (Confirmer, Voir l'aperçu et générer la facture, Imprimer la facture, Corriger l'accord) ; secrétaire : « À faire par le kiné : ... » | `etapes-pec.spec.ts` (14), `pec-detail.component.spec.ts` |
| U3b.2 / T2, D-126 | `core/statuts/statut-pec.ts`, une ligne de test par ligne des tableaux 2.1 et 2.2 ; fiche PEC et liste de la fiche patient | `statut-pec.spec.ts` (16) |
| U3b.3 / T3 | Refus : message de déblocage `PEC_REFUSEE` (Erreur) ; consentement, bureau inconnu, sans accord : Attention ; « 0 séance restante » : Neutre (précise U2.6 sur la fiche PEC, test modifié) ; ordre Erreur, Attention, Neutre ; au plus un bloc rouge | `pec-detail.component.spec.ts`, `composants.spec.ts` |
| U3b.4 / T4 | Panneau au présent (« Séances facturées », « Facture d'essai, sans valeur fiscale ») ; motifs de blocage en message de déblocage (conteneur `facturation-refus` conservé) ; première action pour PEC non confirmée et accord requis (liens du catalogue, fournis par la fiche) | `facturation-pec-panneau.component.spec.ts` (+13) |
| U3b.5 / T5 | `SeancesExcluesComponent` : raison ET conséquence pour le patient, dans l'aperçu et la confirmation de génération | `generer-facture-pec-dialog.component.spec.ts` (+5) |
| U3b.6 / T6 | `core/statuts/etapes-encaissement.ts` ; stepper et statut dans le détail et la boîte ; reste à charge 0 : « Rien à payer par le patient » Neutre, sans bouton ni formulaire ; « Rouvrir » (rappel idempotent de `POST /encaissements`) ; bouton de paiement « Encaisser » ou « Encaisser le reste » ; boîte plein écran sous 768 px (`options-dialogue.ts`, mesuré en Chrome : 390 x 844 = la fenêtre) | specs détail (+11), boîte (+6), `options-dialogue.spec.ts`, `agenda-page` |
| U3b.7 / T7 | Bouton « Annuler la facture par un avoir » ; phrase : ce qui change, ne se défait pas, seul le kiné ; séances « libérées » | `avoir-dialog*.spec.ts` (+6) |
| U3b.8 / T8 | Pluriels via `cleComptage` (pipe `comptage`) ; reçu avec cabinet (session) et PEC (D-133) ; filigrane en bas, derrière le contenu, opacité 0,12 / 0,15 impression, contenu au-dessus ; couleurs en jetons ; instantané des textes légaux | `documents-legaux.spec.ts` (72 textes identiques à HEAD), `filigrane-documents.spec.ts`, `recu-imprimable.component.spec.ts` (+6) |
| U3b.10 / T10 | Aucun code dérivé ni libellé `statut.*` hors `core/statuts` ; chaque écran importe le module ; cliquet sur l'arithmétique de paiement résiduelle (D-131) | `statuts-source-unique.spec.ts` |
| D-109 | Les 14 clés « (s) » corrigées, liste d'exceptions vide | `pluriels.spec.ts`, `comptage.pipe.spec.ts` |
| Garde-fous | testids : 765 ids, 21 ajoutés, 0 retiré ; couleurs littérales : baseline vide (`{}`) ; CSS logique ; aucun `console.*` | `npm run test:ci` |

`amorcage.spec.ts` étendu (3 cas, providers réels : `/pec/:id`, `/encaissements/:id`, `/recus/:id`, sans NG0200 ni erreur console). Aucun provider ni route ajouté.

## 2. Rouge démontré (honnête)

- **Rouge d'assertion avant le code** : D-120 carte (5), `ProchaineAction` D-128 (2), mock (6), statuts PEC dans fiche et liste (6), fiche PEC stepper et alertes (10), panneau (11), exclues (3), détail d'encaissement (10), boîte (6), plein écran (1), avoir (5), pluriels (14 clés listées), textes légaux (4 comptages), filigrane (12), reçu (5), T10 (3), `PecCompteurs` neutre (1).
- **Rouge de compilation seulement** (module absent ou champ de type absent) : `etapes-pec`, `etapes-encaissement`, `statut-pec`, `options-dialogue`, `comptage.pipe`, paramètre `parametres` de `Etapes` (le test d'assertion n'a pas été relancé en rouge).
- **Tests écrits après coup** : agenda « relire après la boîte » (rouge démontré, trouvé dans Chrome) ; reçu `encaissementId` du mock (rouge démontré) ; droits de la carte et du détail (après les mutants M2 et M10).

## 3. Mutants (code modifié, spec lancé, rouge constaté, code restauré : `git diff` sans reliquat)

| # | Mutant | Rouges |
|---|---|---|
| M1 | secondaire sans droit plus omise | 1 |
| M2 | « À faire par » pour toute action sans droit | 0, puis 2 après ajout de tests |
| M3 | paiement plus transmis au module de statuts | 5 |
| M4 | accord refusé sans « corriger l'accord » | 3 |
| M5 | facture inconnue (secrétaire) propose l'aperçu | 2 |
| M6 | accord réduit en Erreur | 3 |
| M7 | reste à charge 0 propose Encaisser | 2 |
| M8 | Confirmer sans permission | 2 |
| M9 | « 0 séance restante » en Attention | 2 |
| M10 | principal Encaisser sans permission | 0, puis 1 après ajout |
| M11 | créance abandonnée exposée à l'agenda | 0, puis 1 après ajout |
| M12 | bouton d'avoir « Émettre l'avoir » | 2 |
| M13 | boîte plus plein écran | 1 |
| M14 | raison d'ACCORD_REQUIS perdue | 2 |
| M15 | filigrane au milieu | 1 |
| M16 | texte légal modifié | 1 |
| M17 | écran nomme un état dérivé | 1 |
| M18 | SOLDE annoncé PARTIEL | 2 |

Pendant les mutations, le `ng serve --ssl 4200` du CEO a pu servir brièvement du code muté (fenêtres d'environ une minute).

## 4. Écarts et limites

- Bundle initial sans marge (340 974 = limite).
- « Rien à payer » : étape Payée « à venir » (suit la maquette M3.5e).
- Document remis : toujours « en cours » (D-132). Facture inconnue pour la secrétaire (D-134). Première action de déblocage seulement pour deux codes (D-135). Reçu : cabinet par la session, PEC par deux lectures (D-133). Le mock du reçu porte désormais `encaissementId` (contrat 0.8.0).
- `pec-reserve-kine` et le texte « À faire par » du stepper coexistent pour la secrétaire en brouillon (deux phrases proches).
- La pastille d'agenda reste en Attention à 0 séance ; la fiche PEC met Neutre.
- T9 non fait (D-136). E1 `FacturePecMobileE2E` écrit depuis par le testeur (voir `recette-S-UI-3b-e2e.md`).
- Les captures `CapturesParcoursE2E` (D-130) non rejouées.
- Textes arabes : `TODO_AR` (D-138).

## 5. e2e qui liront des textes changés (NON modifiés ; au testeur)

- `PecConfirmationE2E` (« Confirmée (validation interne) » devient « Confirmée (validée par le cabinet) » ; « Accord en attente » devient « Réponse de la CNAM attendue »), `PecE2E` 63 et 169, `PecSuiviE2E` (42, 50, 124, 132, 142, 230 : « Accord en attente », « Accord réduit » devient « Accord réduit : X séances sur Y », cycle ; 193 : « dépasseraient » devient « dépasserait » au singulier), `RattachementRetroactifE2E` 46 (« 3 séance(s) », « 3 faite(s) », « 3 sans PEC » devient « 3 séances (faites : 3, sans PEC : 3) »).
- `EncaissementDetailPage.statut()` : « Ouvert » / « Abandonné » deviennent « Rien payé : ... », « Payé », « Encaissement abandonné » (utiliser `data-code`). `EncaissementDialogPage` : le bouton `paiement-enregistrer` s'appelle « Encaisser » ou « Encaisser le reste » ; `encaissement-rien-a-payer` a un autre texte ; `detail-imprimer-recu` et `detail-imprimer-facture` sont maintenant le bouton principal, présents aussi après rechargement (et plus seulement après un paiement dans la session).
- `FacturationPecPage` : `refus()` (`facturation-refus` contient un message de déblocage), `modeEssai()` (facture active : « Facture d'essai, sans valeur fiscale »), `facturables()`, texte des non facturables (ajoute la conséquence), `avertissementRestantes` (« 3 séances prévues : ... »). `EncaissementE2E` 58 et `FacturePecE2E` 47 (mode essai, texte futur inchangé hors facture active).
- Mémoire : « Mémoire prêt : N séances effectuées », fréquence et hors accord au pluriel correct. Avoir : `avoir-confirmer` « Annuler la facture par un avoir ». Agenda : après encaissement, la carte passe à « Faite, paiement partiel » (nouveaux `data-code` `EFFECTUE_A_ENCAISSER`, `EFFECTUE_PARTIEL`, `EFFECTUE_PAYEE`) : `AgendaE2E` qui attendrait `EFFECTUE` après un paiement.

## 6. Tests existants modifiés (changement de TEXTE voulu, aucun assouplissement)

`composants.spec.ts` (statuts, « 0 séance restante » neutre, pluriels), `pec-detail`, `pec-liste`, `pec.service`, `serie-dialog`, `facturation-pec-panneau`, `generer-facture-pec-dialog`, `memoire-seances-imprimable`, `rattacher-serie-dialog`, `hygiene` (clés), `i18n.spec` (clé de comptage = ses deux formes), `i18n-s6b.spec` (liste des composants), `pluriels.spec` (liste d'exceptions vide), `avoir-dialog*` (aide), `agenda-page` (relecture), `amorcage` (réponse 404 du faux serveur), `mock-encaissement-t4-t8`.

## 7. Documents mis à jour

`dette-technique.md` : D-109, D-120, D-128 soldées ; D-126 partielle ; D-123 et D-127 mises à jour ; D-131 à D-138 ajoutées. `workflows-metier.md` : mises en œuvre sous 2.1 à 2.8 et trou 23.
