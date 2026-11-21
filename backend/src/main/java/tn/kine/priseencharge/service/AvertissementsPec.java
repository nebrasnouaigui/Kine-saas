package tn.kine.priseencharge.service;

import java.util.List;
import java.util.Map;
import tn.kine.priseencharge.domain.AvertissementPec;

/** Avertissements non bloquants d'une PEC (ADR-026) : un bureau absent du référentiel AVERTIT, il ne bloque jamais. */
public final class AvertissementsPec {

    private AvertissementsPec() {}

    /** @param nomsConnus nom par code de bureau, pour les codes trouvés dans le référentiel (actifs ou non) */
    public static List<AvertissementPec> pour(String bureauCnam, Map<String, String> nomsConnus) {
        String code = bureauCnam == null ? "" : bureauCnam.trim();
        return code.isEmpty() || !nomsConnus.containsKey(code) ? List.of(AvertissementPec.BUREAU_CNAM_INCONNU) : List.of();
    }
}
