package tn.kine.priseencharge.service;

/** Code affiché d'une PEC : {@code bureau/année/numéro sur 4 chiffres} (fictif : 99/2026/0001). */
public final class CodePec {

    private CodePec() {}

    public static String formater(String bureauCnam, int annee, int numeroOrdre) {
        return bureauCnam + "/" + annee + "/" + String.format("%04d", numeroOrdre);
    }
}
