# Contraintes réglementaires et légales (Tunisie)

AVERTISSEMENT : recherche non juridique. Tout ce qui suit est « à vérifier » auprès d'un avocat tunisien et de l'INPDP avant mise en production.

## Résumé (5 lignes)
1. Base légale : loi organique n° 2004-63 du 27 juillet 2004 ; INPDP = autorité de contrôle.
2. Les données de santé sont sensibles : consentement explicite et autorisation préalable INPDP probables [à vérifier].
3. Transfert hors Tunisie (donc cloud étranger) : autorisation INPDP préalable (art. 52) [à vérifier] ; hébergement en Tunisie ou conformité à clarifier.
4. Un projet de loi de refonte est devant le Parlement (amendes jusqu'à 200 000 DT), adoption non confirmée.
5. Secret médical, facturation/fiscalité et statut du kiné : non couverts par la recherche, à traiter.

## Faits sourcés
| Sujet | Contenu | Source | Fiabilité |
|---|---|---|---|
| Loi de base | Loi organique 2004-63 reste le texte de base | [DPO Consulting](https://www.dpo-consulting.com/fr-fr/blog/loi-tunisienne-sur-la-protection-des-donnees) | Secondaire, à vérifier |
| Santé | Traitement de données de santé encadré par la loi 2004-63 et une délibération n°4 de l'INPDP (date citée 5 septembre 2018, et ailleurs 2019/5 décembre 2018 : incohérence, à vérifier) | [Conseil de l'Europe](https://rm.coe.int/protection-des-donnees-personnelles-informer-les-patients-2784-3672-19/1680a8dd34), [CoE newsletter](https://www.coe.int/web/tunis/newsletter_paii-t_2) | Moyenne |
| Données sensibles | Consentement explicite et autorisation préalable INPDP | [DPO Consulting](https://www.dpo-consulting.com/fr-fr/blog/loi-tunisienne-sur-la-protection-des-donnees) | Secondaire, sans numéro d'article |
| Déclaration préalable | Art. 7 | idem | À vérifier |
| Transfert à l'étranger | Autorisation INPDP préalable, art. 52 ; sanction jusqu'à 1 an de prison et 5 000 DT pour export non autorisé | [CoE](https://rm.coe.int/protection-des-donnees-personnelles-informer-les-patients-2784-3672-19/1680a8dd34), [DPO Consulting](https://www.dpo-consulting.com/fr-fr/blog/loi-tunisienne-sur-la-protection-des-donnees) | À vérifier |
| Conservation | Destruction ou anonymisation à expiration (art. 45) | DPO Consulting | À vérifier |
| Sécurité | Mesures techniques et organisationnelles raisonnables | DPO Consulting | Générique |
| Projet de loi | Déposé à l'ARP en juillet 2025, amendes jusqu'à 200 000 DT, DPO obligatoire dans le public ; encore en examen en février 2026 | [AllAfrica](https://fr.allafrica.com/stories/202508050456.html), [Business News](https://businessnews.com.tn/2026/02/27/donnees-personnelles-le-parlement-se-penche-sur-la-modernisation-de-la-legislation-tunisienne/1390118/) | Adoption non confirmée |
| Boîte à outils santé | Ressources du CoE pour la protection des données de santé en Tunisie | [Acteurs Publics](https://acteurspublics.fr/articles/une-boite-a-outils-numerique-pour-la-protection-des-donnees-de-sante-en-tunisie) | À consulter |

## Non trouvé (lacunes)
- Aucune règle d'hébergement de données de santé (équivalent HDS français) trouvée pour la Tunisie. Ne pas appliquer HDS français par analogie.
- Secret médical applicable aux kinés (code de déontologie, loi), durée de conservation du dossier médical.
- Facturation : TVA/régime fiscal des professions libérales de santé, mentions des reçus, facture électronique.
- Paiement en ligne : cadre BCT / passerelles (Paymee, Flouci, ClickToPay, etc.) non étudié.

## Implications produit (hypothèses)
- Hébergement : privilégier un hébergeur en Tunisie ou, à défaut, obtenir l'avis de l'INPDP avant d'utiliser un cloud étranger.
- Chiffrement au repos et en transit, journal d'accès, rôles, sauvegardes, export et suppression à la demande.
- Consentement du patient tracé ; politique de confidentialité en FR/AR.
- Déclaration/autorisation INPDP de l'éditeur et du cabinet : à clarifier qui est responsable de traitement (le kiné) et qui est sous-traitant (nous).
