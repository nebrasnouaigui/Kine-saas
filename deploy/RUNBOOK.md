# Runbook d'exploitation (extrait S6b)

Contrôles d'ALERTE à lancer avec le rôle propriétaire du schéma. Ils ne corrigent JAMAIS rien automatiquement : une anomalie se traite à la main, par avoir et nouvelle facture, jamais par UPDATE ni DELETE.

## Continuité des numéros de facture (S6a, S6b-11)
Une seule suite par cabinet, par année et par mode (essai ou réel), partagée par les factures de séance, les factures CNAM et les avoirs. Pour chaque (cabinet, essai, année), les numéros doivent être EXACTEMENT 1..max :

    select cabinet_id, essai, annee, count(*) as n, max(numero) as max
      from facture group by cabinet_id, essai, annee having count(*) <> max(numero);

Résultat attendu : aucune ligne. Après une restauration de sauvegarde, vérifier aussi que le compteur (`compteur_numerotation`) n'est pas inférieur au plus grand numéro déjà imprimé (ADR-016).

## Cohérence des lignes d'une facture CNAM (lot 2 de S6b, après la migration V6)
Pour chaque FACTURE CNAM, le total est la somme de ses lignes et le nombre de lignes est `nb_seances` (aucune contrainte SQL ne le garantit : dette D-74) :

    select f.id from facture f join facture_seance l on l.facture_id = f.id
     where f.type = 'FACTURE' and f.pec_id is not null
     group by f.id, f.total_ttc_millimes, f.nb_seances
    having sum(l.montant_ttc_millimes) <> f.total_ttc_millimes or count(*) <> f.nb_seances;

Résultat attendu : aucune ligne. Une facture CNAM sans aucune ligne n'est pas vue par cette jointure : le nombre de lignes se contrôle aussi par `select id from facture f where pec_id is not null and type = 'FACTURE' and not exists (select 1 from facture_seance l where l.facture_id = f.id)` (attendu : aucune ligne). Un avoir n'a pas de ligne ; ses lignes d'origine passent à `liberee`.

## Mode essai
Tant qu'aucune ligne `validation_facturation` n'existe pour un cabinet, ses factures sont des documents d'essai (`E-0001/2026`). Cette ligne est posée par l'exploitant seulement, après la confirmation écrite du comptable (gate de mise en production, QO-42).
