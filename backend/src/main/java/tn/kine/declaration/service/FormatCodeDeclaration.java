package tn.kine.declaration.service;

import java.util.Locale;

/**
 * Code affiché d'une déclaration : {@code DEC/MM/AAAA/NNN} (H7a-6, à confirmer), calculé à partir des trois colonnes stockées (année, mois, numéro de la suite annuelle du
 * cabinet). Mois sur deux chiffres, numéro sur trois chiffres au moins, chiffres latins quelle que soit la locale de la JVM.
 */
public final class FormatCodeDeclaration {

    private FormatCodeDeclaration() {}

    public static String formater(int annee, int mois, int numero) {
        return String.format(Locale.ROOT, "DEC/%02d/%d/%03d", mois, annee, numero);
    }
}
