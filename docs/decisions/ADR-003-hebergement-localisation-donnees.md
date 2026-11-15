# ADR-003 : Hébergement et localisation des données

Statut : PROPOSÉ. **À VALIDER JURIDIQUEMENT (avocat tunisien + INPDP) avant toute donnée réelle de patient.**
Date : 2026-11-15. Hypothèses concernées : H8 (toutes les stories), H10.

AVERTISSEMENT : ce document est une décision technique conditionnelle, pas un avis juridique. Les références légales viennent de `docs/recherche/reglementation.md` (sources secondaires, « à vérifier »). Ne pas transposer le HDS français par analogie (aucune règle tunisienne équivalente trouvée).

## Contexte
- Les données de santé sont sensibles (loi organique 2004-63). Autorisation préalable INPDP et consentement explicite probables.
- Un transfert de données hors de Tunisie semble soumis à autorisation INPDP préalable (art. 52 [à vérifier]) ; sanction citée : jusqu'à 1 an de prison et 5 000 DT.
- Un cloud étranger (y compris UE) = transfert. Cela vaut aussi pour les **sauvegardes**, les **logs**, les **e-mails transactionnels** et tout service SaaS tiers (monitoring, erreurs) qui recevrait une donnée personnelle.
- Le rôle responsable de traitement (kiné) / sous-traitant (nous) n'est pas tranché. Projet de loi de refonte en cours (adoption non confirmée).
- Les données personnelles incluent aussi les comptes utilisateurs (e-mail, nom) : même sans patient, ne pas mettre de vraies personnes sur un environnement étranger avant l'avis.

## Options
| # | Option | Pour | Contre |
|---|---|---|---|
| A | Hébergeur en Tunisie (data center d'opérateur ou hébergeur local ; offre à identifier, non évaluée), VM(s) + PostgreSQL auto-géré | Pas de transfert à l'étranger, argument commercial de confiance (SY opportunité 3) | Coût, niveau de service et sécurité à vérifier, pas de services managés, nous opérons nous-mêmes les sauvegardes et mises à jour |
| B | Cloud UE (OVH, Scaleway, Hetzner, etc.) | Fiabilité, prix, outillage, services managés | Transfert hors Tunisie : autorisation INPDP (art. 52) probable, délai et issue incertains ; sauvegardes aussi concernées |
| C | Hybride : données de santé en Tunisie, front statique/CDN à l'étranger | Front sans donnée perso | Complexité, latence, surface de fuite (logs CDN) ; peu de gain |
| D | Sur site chez le kiné | Pas de transfert | Inexploitable en SaaS, sécurité et sauvegardes non maîtrisées |

## Décision proposée (sous réserve de l'avis juridique)
1. **Production avec données réelles : option A.** Architecture volontairement portable : Docker Compose, PostgreSQL standard, aucun service managé propriétaire, aucune dépendance SaaS tierce recevant des données personnelles. Si l'avis juridique autorise B (ou après autorisation INPDP), le déménagement vers un hébergeur UE est une opération d'infrastructure, pas de code.
2. **Tant que l'avis n'est pas rendu et la décision d'hébergement prise : DONNÉES FICTIVES UNIQUEMENT** (dev, démo, staging, e-2e), sur n'importe quel hébergeur, y compris étranger. Comptes de démo avec e-mails fictifs (`@example.test`). Voir ADR-013.
3. **Porte « G-DATA »** : aucune donnée réelle sans que soient réunis (a) avis juridique écrit sur hébergement/transfert, (b) formalités INPDP (déclaration/autorisation) faites par le bon responsable, (c) contrat kiné/éditeur (rôles de traitement) et politique de confidentialité FR/AR, (d) MFA activé (ADR-004), (e) chiffrement et sauvegardes testés (ADR-007, ADR-013), (f) texte de consentement validé (S2). Le CEO tient cette checklist.
4. Sauvegardes, logs et supervision restent dans le même périmètre de localisation que la base (copie hors site également en Tunisie, ou hébergeur différent mais tunisien).
5. Les messages d'erreur applicatifs et les logs ne contiennent aucune donnée patient (identifiants techniques UUID seulement).

## Questions à poser au juriste (liste)
- Données de santé d'un kiné libéral : autorisation INPDP requise, par qui (cabinet, éditeur, les deux) ? Délai, coût ?
- Hébergement en Tunisie obligatoire ? Un hébergeur étranger est-il possible avec autorisation art. 52 ? Quels pays ?
- Sauvegardes chiffrées stockées à l'étranger : transfert de « données personnelles » si la clé reste en Tunisie ?
- Secret médical applicable aux kinés, durée de conservation du dossier, droit à l'effacement / à l'export.
- Rôle responsable de traitement / sous-traitant, clauses contractuelles à prévoir.
- Impact du projet de loi de refonte.

## Conséquences
- Charge d'exploitation supérieure à un cloud managé (mises à jour, sauvegardes, supervision) : acceptée, mitigée par la simplicité (une VM, Compose).
- Coût d'hébergement local et disponibilité à valider par devis (action CEO).
- Si aucun hébergeur tunisien acceptable : la seule voie est B avec autorisation INPDP ; le lancement avec données réelles est retardé, pas contourné.
- Contraint le choix d'outillage : pas de service d'envoi d'e-mails/SMS étranger avec données patient ; pas de Sentry cloud sans scrubbing et sans validation.
