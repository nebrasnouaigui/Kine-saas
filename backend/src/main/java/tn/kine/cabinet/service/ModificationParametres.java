package tn.kine.cabinet.service;

/**
 * Modification partielle des paramètres : un champ nul est INCHANGÉ. Pour {@code identifiantFiscal} et {@code adresse}, une chaîne vide ou blanche
 * EFFACE la valeur. {@code facturationReelle} n'existe pas ici : l'API ne peut jamais lever le mode essai. {@code toString()} ne révèle rien.
 */
public record ModificationParametres(Integer dureeSeanceDefautMinutes, Integer tauxTvaBp, Long tarifSeanceDefautMillimes, String identifiantFiscal,
                                     String adresse, Integer seuilAlerteDeclarationJours) {
    @Override public String toString() { return "ModificationParametres[]"; }
}
