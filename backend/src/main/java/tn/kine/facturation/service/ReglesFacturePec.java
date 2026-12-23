package tn.kine.facturation.service;

import java.util.Optional;
import tn.kine.commun.montant.Millimes;
import tn.kine.priseencharge.service.PecLecture.AccordPec;
import tn.kine.priseencharge.service.PecLecture.CyclePec;

/** Conditions pour générer la facture CNAM d'une PEC (ADR-029 point 2). Fonction pure. */
public final class ReglesFacturePec {

    private ReglesFacturePec() {}

    public static Optional<RefusFacturation> refus(CyclePec cycle, AccordPec accord, Optional<Millimes> tarifCnam, int nbFacturables) {
        if (cycle == CyclePec.BROUILLON) return Optional.of(RefusFacturation.PEC_NON_CONFIRMEE);
        if (cycle == CyclePec.DEPOSEE || cycle == CyclePec.REMBOURSEE) return Optional.of(RefusFacturation.PEC_VERROUILLEE);
        if (!accordSuffisant(accord)) return Optional.of(RefusFacturation.ACCORD_REQUIS);
        if (tarifCnam.isEmpty()) return Optional.of(RefusFacturation.TARIF_PEC_MANQUANT);
        if (nbFacturables <= 0) return Optional.of(RefusFacturation.AUCUNE_SEANCE_FACTURABLE);
        return Optional.empty();
    }

    /** HYPOTHÈSE à valider (QO-55) : on ne facture la CNAM que sur un accord ACCORDEE ou REDUITE. UNE méthode pour changer la règle. */
    static boolean accordSuffisant(AccordPec accord) {
        return accord == AccordPec.ACCORDEE || accord == AccordPec.REDUITE;
    }
}
