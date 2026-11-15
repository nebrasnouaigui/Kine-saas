# ADR-013 : Sauvegardes, environnements et données fictives

Statut : ACCEPTÉ pour la méthode ; localisation sous réserve d'ADR-003. Date : 2026-11-15.

## Environnements
| Env | Données | Hébergement |
|---|---|---|
| local / CI | fictives (jeu de test généré, Testcontainers) | machine dev / CI |
| demo | **fictives uniquement**, profil Spring `demo` | libre (aucun transfert de données réelles) |
| prod | réelles, **bloqué par la porte G-DATA** (ADR-003) | ADR-003 |

- Le profil `demo` charge un cabinet fictif « Cabinet Démo » avec patients inventés (noms génériques, CIN et numéros de forme invalide ou clairement fictifs, téléphones `00 000 000`, e-mails `@example.test`). Ce jeu est versionné dans `backend/src/main/resources/demo/` et n'est jamais copié depuis de vraies données.
- Garde-fous : le profil `demo` refuse de démarrer si `kine.env=prod` ; bandeau « DONNÉES FICTIVES » visible dans l'UI en démo ; aucune copie de la base prod vers un autre environnement.

## Sauvegardes (prod)
- Quotidienne : `pg_dump -Fc` chiffré (age ou GPG, clé publique ; clé privée hors serveur), rétention 30 jours quotidiennes + 12 mensuelles. Copie hors site dans le même périmètre légal (ADR-003).
- Objectifs MVP : RPO 24 h, RTO 4 h. Amélioration prévue après MVP : archivage WAL (pgBackRest) pour restauration à l'instant T.
- **Test de restauration** mensuel documenté (restaurer dans un environnement isolé, vérifier le nombre de lignes et le déchiffrement d'un champ). Une sauvegarde non testée n'existe pas.
- Les clés applicatives (ADR-007) sont sauvegardées séparément dans un coffre ; jamais avec les dumps.
- Export et suppression à la demande (droit d'accès/effacement) : stories ultérieures hors S1-S3, dépendent de l'avis juridique ; le modèle l'anticipe (pas de suppression en cascade silencieuse, `patient.archive_le`).

## Conséquences
- Procédure d'exploitation à écrire dans `deploy/RUNBOOK.md` avant G-DATA.
- Les e2e Selenium ne tournent que sur données fictives.
