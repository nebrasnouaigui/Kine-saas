package tn.kine.priseencharge.service;

import java.util.Optional;
import tn.kine.patient.TypeAssure;
import tn.kine.priseencharge.domain.QualitePec;

/** Qualité suggérée à la pré-saisie (S4-20) : seulement pour un assuré principal ; aucune pour un ayant droit ni sans type (listes différentes, QO-33). */
public final class SuggestionQualite {

    private SuggestionQualite() {}

    public static Optional<QualitePec> suggerer(TypeAssure typeAssure) {
        return typeAssure == TypeAssure.ASSURE_PRINCIPAL ? Optional.of(QualitePec.ASSURE) : Optional.empty();
    }
}
