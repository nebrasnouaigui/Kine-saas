package tn.kine.patient.service;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import tn.kine.patient.TypeAssure;

/**
 * Règle de doublon (plan S2 2.3), fonction pure sur les index aveugles (qui portent déjà le cabinet et le domaine CIN/PASSEPORT/AFFILIATION).
 * Pièce : même index non nul. Affiliation : comparée seulement si la fiche créée en a une ET n'est pas AYANT_DROIT, et seulement
 * aux fiches existantes non AYANT_DROIT (type inconnu = assuré principal : un avertissement en trop vaut mieux qu'un doublon raté).
 * Une fiche sans affiliation ne déclenche JAMAIS rien (S2-11).
 */
public final class DetecteurDoublon {

    public enum ChampEnDoublon { PIECE, AFFILIATION }

    public record FicheIndexee(UUID id, String pieceBidx, String affiliationBidx, TypeAssure typeAssure) {
        @Override public String toString() { return "FicheIndexee[" + id + "]"; }
    }

    private DetecteurDoublon() {}

    public static Set<ChampEnDoublon> champsEnDoublon(FicheIndexee nouvelle, FicheIndexee existante) {
        Set<ChampEnDoublon> champs = EnumSet.noneOf(ChampEnDoublon.class);
        if (Objects.equals(nouvelle.id(), existante.id())) return champs;
        if (nouvelle.pieceBidx() != null && nouvelle.pieceBidx().equals(existante.pieceBidx())) {
            champs.add(ChampEnDoublon.PIECE);
        }
        if (nouvelle.affiliationBidx() != null && nouvelle.affiliationBidx().equals(existante.affiliationBidx())
                && nouvelle.typeAssure() != TypeAssure.AYANT_DROIT && existante.typeAssure() != TypeAssure.AYANT_DROIT) {
            champs.add(ChampEnDoublon.AFFILIATION);
        }
        return champs;
    }
}
