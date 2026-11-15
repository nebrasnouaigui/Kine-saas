# ADR-010 : i18n FR/AR et RTL côté Angular

Statut : ACCEPTÉ. Date : 2026-11-15. Hypothèse : langue des reçus à confirmer (question 21).

## Contexte
FR livré, AR préparé dès le départ (aucun texte en dur, mise en page RTL-compatible, dates et montants localisés).

## Options
1. i18n natif Angular (`$localize`, builds par langue) : traductions à la compilation, un build et un déploiement par langue, changement de langue = rechargement d'une autre URL.
2. **`@ngx-translate/core` (ou équivalent runtime)** : fichiers JSON chargés à l'exécution, changement de langue à chaud, un seul build.

## Décision
- Option 2 : une seule appli, `public/i18n/fr.json` et `ar.json`. Clés hiérarchiques (`patient.form.nom.label`, `error.VALIDATION_ERROR`, `validation.REQUIRED`). Langue par défaut `fr`, `ar` présent dès S1 avec clés copiées en FR marquées `TODO_AR` puis traduites hors MVP ; un test de build vérifie que `ar.json` et `fr.json` ont les mêmes clés.
- `I18nService` (signal `langue`) : applique `lang` et `dir` (`rtl` pour `ar`) sur `<html>`, mémorise le choix (préférence d'affichage uniquement, pas de donnée de santé dans le localStorage).
- RTL : Angular Material gère `dir` ; notre CSS n'utilise que des propriétés logiques (`margin-inline-start`, `padding-inline`, `inset-inline`, `text-align: start`), jamais `left/right`. Règle stylelint et revue. Icônes directionnelles inversées par `:dir(rtl)`.
- Nombres et dates : locales `fr-TN` et `ar-TN` enregistrées ; chiffres latins imposés pour l'arabe (`-u-nu-latn`) pour les montants et dates, afin d'éviter les ambiguïtés de caisse (à confirmer au terrain). Pipe `dt` (millimes -> « 15,000 DT »).
- Police avec glyphes arabes (Noto Sans Arabic ou Cairo) auto-hébergée (pas de CDN : ADR-003, aucun appel tiers).
- Erreurs d'API : traduites depuis `code` et `errors[].code` (ADR-008). Reçus PDF (S6) générés côté serveur, gabarit par langue.
- Test visuel RTL (S3 critère 7) : test e2e qui bascule en `ar`, vérifie `dir="rtl"` et prend une capture comparée (pas de débordement horizontal).

## Conséquences
- Pas de SSR ni SEO : sans objet pour une application authentifiée.
- Discipline : tout texte dans les JSON ; règle de lint contre les chaînes littérales dans les templates.
