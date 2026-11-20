package tn.kine.patient.service;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * ADR-015 : colonne {@code patient.recherche} et mots saisis normalisés de la même façon (fonction pure). Minuscules, décomposition
 * Unicode NFD, suppression des marques (diacritiques latins, tashkeel arabe) et du tatweel, espaces compactés. Le téléphone est réduit
 * à ses chiffres.
 */
public final class NormalisationRecherche {

    private static final Pattern MARQUES = Pattern.compile("[\\p{M}\\u0640]+");
    private static final Pattern BLANCS = Pattern.compile("\\s+");
    private static final Pattern FORME_TELEPHONE = Pattern.compile("[0-9+().\\-]*[0-9][0-9+().\\-]*");

    private NormalisationRecherche() {}

    public static String normaliser(String texte) {
        if (texte == null) return "";
        String s = Normalizer.normalize(texte, Normalizer.Form.NFD);
        s = MARQUES.matcher(s).replaceAll("");
        s = s.toLowerCase(Locale.ROOT);
        return BLANCS.matcher(s).replaceAll(" ").strip();
    }

    private static String chiffres(String telephone) {
        return telephone == null ? "" : telephone.replaceAll("[^0-9]", "");
    }

    /** {@code nom + ' ' + prenom + ' ' + téléphone (chiffres seuls)}, normalisé. */
    public static String champRecherche(String nom, String prenom, String telephone) {
        return normaliser(normaliser(nom) + " " + normaliser(prenom) + " " + chiffres(telephone));
    }

    /** Mots de la saisie, normalisés ; un mot de forme téléphone est réduit à ses chiffres. */
    public static List<String> mots(String saisie) {
        String n = normaliser(saisie);
        if (n.isEmpty()) return List.of();
        return Arrays.stream(n.split(" ")).map(m -> FORME_TELEPHONE.matcher(m).matches() ? chiffres(m) : m).toList();
    }

    /** Échappe les jokers de LIKE (antislash, pourcent, tiret bas) pour une recherche littérale. */
    public static String echapperLike(String mot) {
        return mot.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
