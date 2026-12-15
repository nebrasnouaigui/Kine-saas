package tn.kine.facturation.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import tn.kine.commun.montant.Millimes;
import tn.kine.priseencharge.service.PecLecture.AccordPec;
import tn.kine.priseencharge.service.PecLecture.CyclePec;

/** ADR-029 point 2 : conditions pour générer la facture CNAM d'une PEC (l'accord requis est une HYPOTHÈSE, QO-55). Une règle par refus. */
class ReglesFacturePecTest {

    private static final Optional<Millimes> TARIF = Optional.of(Millimes.de(11_500));

    private static Optional<RefusFacturation> refus(CyclePec c, AccordPec a, Optional<Millimes> t, int n) {
        return ReglesFacturePec.refus(c, a, t, n);
    }

    @Test
    void une_pec_confirmee_accordee_avec_tarif_et_des_seances_est_generable() {
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.ACCORDEE, TARIF, 3)).isEmpty();
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.REDUITE, TARIF, 1)).isEmpty();
    }

    @Test
    void un_brouillon_est_refuse_pec_non_confirmee() {
        assertThat(refus(CyclePec.BROUILLON, AccordPec.ACCORDEE, TARIF, 3)).contains(RefusFacturation.PEC_NON_CONFIRMEE);
    }

    @Test
    void une_pec_deposee_ou_remboursee_est_refusee_pec_verrouillee() {
        assertThat(refus(CyclePec.DEPOSEE, AccordPec.ACCORDEE, TARIF, 3)).contains(RefusFacturation.PEC_VERROUILLEE);
        assertThat(refus(CyclePec.REMBOURSEE, AccordPec.ACCORDEE, TARIF, 3)).contains(RefusFacturation.PEC_VERROUILLEE);
    }

    @Test
    void un_accord_en_attente_ou_refuse_est_refuse_accord_requis() {
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.EN_ATTENTE, TARIF, 3)).contains(RefusFacturation.ACCORD_REQUIS);
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.REFUSEE, TARIF, 3)).contains(RefusFacturation.ACCORD_REQUIS);
    }

    @Test
    void sans_tarif_cnam_la_pec_est_refusee() {
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.ACCORDEE, Optional.empty(), 3)).contains(RefusFacturation.TARIF_PEC_MANQUANT);
    }

    @Test
    void sans_seance_facturable_la_pec_est_refusee() {
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.ACCORDEE, TARIF, 0)).contains(RefusFacturation.AUCUNE_SEANCE_FACTURABLE);
    }

    @Test
    void l_ordre_des_refus_est_cycle_puis_accord_puis_tarif_puis_seances() {
        assertThat(refus(CyclePec.BROUILLON, AccordPec.EN_ATTENTE, Optional.empty(), 0)).contains(RefusFacturation.PEC_NON_CONFIRMEE);
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.EN_ATTENTE, Optional.empty(), 0)).contains(RefusFacturation.ACCORD_REQUIS);
        assertThat(refus(CyclePec.CONFIRMEE, AccordPec.ACCORDEE, Optional.empty(), 0)).contains(RefusFacturation.TARIF_PEC_MANQUANT);
    }
}
