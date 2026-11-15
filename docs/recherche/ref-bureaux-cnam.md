# Référentiel des bureaux CNAM (observé, non officiel)

Date : 2026-11-15. Provenance : [O] observé dans un export d'un logiciel concurrent (Kine PRO), fourni par le CEO. Source NON officielle.
Statut : À VALIDER avec une source officielle de la CNAM ou avec la sœur kiné (question ajoutée à `questions-terrain.md`, section C).
Nature des données : référentiel public de bureaux administratifs, aucune donnée de patient. Le fax et le téléphone du fichier d'origine ne sont volontairement PAS repris (inutiles à l'application).

Colonnes du fichier d'origine : External ID, Adresse (vide partout), Bureau CNAM, Code, Code postal, Fax, Président (vide partout), Tél. Le fichier contient 57 bureaux.
Les noms sont reproduits tels que dans le fichier, sans correction d'orthographe ni d'harmonisation (ex. « Hammem Lif » et « Hammame Sousse » s'écrivent différemment ; « Gabes » sans accent, « Béja » avec). Les codes postaux sont reproduits tels que fournis, sans correction.

## Tableau (trié par code)

| Code | Bureau (nom observé) | Code postal |
|---|---|---|
| 10 | Ariana | 2080 |
| 11 | Sidi hsine | 1095 |
| 12 | Manouba | 2086 |
| 13 | Ben Arous | 2013 |
| 14 | Hammem Lif | 2050 |
| 15 | Elmourouj | 2074 |
| 16 | Nabeul | 8000 |
| 17 | Slimane | 8020 |
| 18 | Manzel Tmime | 8080 |
| 19 | Zaghouan | 1100 |
| 20 | Mjaz Elbeb | 7090 |
| 22 | Bizerte | 7000 |
| 23 | Manzel Bourguiba | 7050 |
| 25 | Béja | 9000 |
| 26 | Ras Jbal | 7070 |
| 27 | Eljadida | 1124 |
| 28 | Jandouba | 8100 |
| 29 | Bousalem | 8170 |
| 30 | Hammamet | 3200 (voir anomalie a) |
| 31 | Kef | 7100 |
| 34 | Siliana | 6100 |
| 37 | Kairouan | 3100 |
| 40 | Kasserine | 1200 |
| 43 | Sidi Bouzid | 9100 |
| 44 | Jammel | 5020 |
| 45 | Eljam | 5160 |
| 46 | Sousse | 4000 |
| 47 | Hammame Sousse | 4011 |
| 48 | Msaken | 4070 |
| 49 | Monastir | 5000 |
| 50 | Ksar hlel | 5070 |
| 51 | Jebiniana | 3080 |
| 52 | Mahdia | 5100 |
| 53 | Sfax Nord | 3027 |
| 54 | Mahrès | 3060 |
| 55 | Sfax Ville | 3001 |
| 56 | Sakit Zit | 3021 |
| 58 | Gafsa | 2100 |
| 59 | Métlaoui | 2130 |
| 61 | Tozeur | 2210 |
| 62 | Sfax Ouest | 3052 |
| 64 | Kébili | 4200 |
| 66 | El Hamma | 6013 |
| 67 | Gabes | 6001 |
| 70 | Médenine | 4100 |
| 71 | Djerba | 4180 |
| 72 | Zarzis | 4170 |
| 73 | Tataouine | 3200 (voir anomalie a) |
| 80 | Tunis 2 | 1002 |
| 81 | Tunis 1 | 1002 |
| 82 | Marsa | 2070 |
| 83 | Tunis 4 | 1008 |
| 84 | Bardo | 2000 |
| 85 | Tunis 3 | 1073 |
| 86 | Khair eddine | 2025 |
| 87 | Cité tathamen | 2041 |
| 88 | Manzel | 2093 |

57 lignes. Codes absents entre 10 et 88 (simple constat, sans interprétation) : 21, 24, 32, 33, 35, 36, 38, 39, 41, 42, 57, 60, 63, 65, 68, 69 et 74 à 79. La liste est-elle incomplète, ou ces codes n'existent-ils pas ? Question pour la sœur.

## Anomalies visibles dans le fichier (NON corrigées)

a. Hammamet (30) et Tataouine (73) ont le même code postal (3200), le même fax et le même téléphone dans le fichier. L'une des deux lignes est probablement une copie de l'autre. Nous ne savons pas laquelle, et nous ne corrigeons rien de mémoire : le code postal de ces deux bureaux est à vérifier.
b. Sfax Ville (55) et Sfax Nord (53) partagent le même fax.
c. Tunis 1 (81) a un fax identique à son téléphone.
(b et c ne concernent que des colonnes non reprises ici ; elles sont signalées parce qu'elles jettent un doute sur la fiabilité générale de la source.)

## Recoupement structurel [O]

Les dix codes de bureau observés dans trois fichiers de déclaration (80, 81, 83, 84, 85, 88, 12, 13, 14, 15) et le bureau 13 (Ben Arous) en en-tête de déclaration sont tous présents dans la liste ci-dessus. Le code PEC contient le bureau de l'assuré (exemple : 15 = Elmourouj). Ce recoupement valide la STRUCTURE (un code de bureau à 2 chiffres, présent dans la liste), pas l'exhaustivité ni l'exactitude des noms et des codes postaux. Aucune autre donnée de ces fichiers n'est reprise ici.

## Usage prévu et réserves

- Usage : liste de référence du sélecteur « bureau CNAM » d'une PEC (plan S4) et, plus tard, du bureau de dépôt du cabinet (S7a, QO-31). Voir `docs/decisions/ADR-026-referentiels-globaux-hors-cabinet.md`.
- Réserves : liste non officielle, possiblement incomplète, une anomalie de doublon non élucidée. L'application AVERTIT quand un code de bureau saisi n'est pas dans la liste, elle ne bloque pas.
- Pour passer de « à valider » à « vérifié » : source officielle CNAM, ou confirmation de la sœur ligne par ligne ; le chargement des corrections se fait par migration (voir le plan S4).
