package tn.kine.patient.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import tn.kine.patient.ChampManquant;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;

/** Fiche complète renvoyée par les cas d'usage (détail, création, modification). {@code toString()} ne révèle rien. */
public record FichePatient(UUID id, String nom, String prenom, LocalDate dateNaissance, String telephone, String adresse,
                           TypePiece typePiece, String numeroPiece, String numeroAffiliation, TypeAssure typeAssure,
                           String pathologie, String medecinPrescripteur, long version, Instant createdAt,
                           boolean consentementRecueilli, ConsentementVue consentement, List<ChampManquant> champsManquants) {
    @Override public String toString() { return "FichePatient[" + id + "]"; }
}
