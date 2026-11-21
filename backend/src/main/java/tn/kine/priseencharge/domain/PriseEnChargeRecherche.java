package tn.kine.priseencharge.domain;

import java.util.UUID;
import org.springframework.data.domain.Page;

/** Seule liste paginée de PEC : le cabinet est un paramètre OBLIGATOIRE (en plus du filtre {@code @TenantId}) ; filtres facultatifs. */
public interface PriseEnChargeRecherche {

    /** Triées de la plus récente à la plus ancienne. {@code patientId} et {@code cycle} nuls = pas de filtre. */
    Page<PriseEnCharge> rechercher(UUID cabinetId, UUID patientId, StatutCycle cycle, int page, int size);
}
