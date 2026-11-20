package tn.kine.patient.domain;

import java.time.LocalDate;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;

/**
 * Valeurs déjà validées et nettoyées d'une fiche, avec les index aveugles et la colonne de recherche calculés par le service.
 * {@code toString()} ne révèle rien (données de santé et identifiants).
 */
public record ValeursPatient(String nom, String prenom, LocalDate dateNaissance, String telephone, String adresse,
                             TypePiece typePiece, String numeroPiece, String pieceBidx,
                             String numeroAffiliation, String affiliationBidx, TypeAssure typeAssure,
                             String medecinPrescripteur, String pathologie, String recherche) {
    @Override public String toString() { return "ValeursPatient[***]"; }
}
