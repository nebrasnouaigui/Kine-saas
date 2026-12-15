package tn.kine.patient.service;

import java.time.LocalDate;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;

/** Données saisies d'une fiche (entrée des cas d'usage). {@code toString()} ne révèle rien. */
public record DonneesPatient(String nom, String prenom, LocalDate dateNaissance, String telephone, String adresse,
                             TypePiece typePiece, String numeroPiece, String numeroAffiliation, TypeAssure typeAssure,
                             String pathologie, String medecinPrescripteur) {
    @Override public String toString() { return "DonneesPatient[***]"; }

    /** Texte coupé aux espaces ; blanc vaut absent. */
    static String propre(String s) {
        if (s == null) return null;
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    DonneesPatient nettoyees() {
        return new DonneesPatient(propre(nom), propre(prenom), dateNaissance, propre(telephone), propre(adresse), typePiece,
                propre(numeroPiece), propre(numeroAffiliation), typeAssure, propre(pathologie), propre(medecinPrescripteur));
    }
}
