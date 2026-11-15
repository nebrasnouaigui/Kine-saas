# ADR-009 : Montants en millimes, dates et fuseau

Statut : ACCEPTÉ (levée de la réserve du PRD « [H : à confirmer avec l'architecte] »). Date : 2026-11-15. Hypothèses : H3.

## Décision
- Montants : entiers `BIGINT` en millimes (1 DT = 1000 millimes), colonnes `*_millimes`. Pas de `DECIMAL` ni de `double`. Type Java `long` encapsulé dans un `record Millimes`. Les tarifs sont saisis par séance (H3), jamais codés en dur.
- API : montants en millimes entiers (`montantMillimes: 15000`). Le front formate en DT avec 3 décimales selon la locale.
- Dates et heures : colonnes `timestamptz` en UTC pour les instants (rendez-vous), `date` pour les dates calendaires (naissance, début de série). Fuseau du cabinet `cabinet.fuseau` (défaut `Africa/Tunis`, UTC+1 sans changement d'heure actuellement, mais on n'en dépend pas). Les calculs de séries se font en `ZonedDateTime` dans le fuseau du cabinet.
- Horloge injectable (`Clock`) dans tous les services pour des tests déterministes.

## Conséquences
- Pas d'erreur d'arrondi ; conversions DT <-> millimes dans un seul utilitaire côté back et un pipe côté front.

## Amendement v0.2 (2026-11-15)
Règles de TVA, d'arrondi (un seul endroit : HT/TVA d'une facture), de total de déclaration (somme des lignes) : ADR-017. Numérotation des documents légaux : ADR-016. L'année d'un numéro de document est celle du fuseau du cabinet.
