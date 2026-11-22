package tn.kine.cabinet;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.cabinet.domain.Cabinet;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.FacturationReelle;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.FacturationTestBase;

/** S6a T1 : le taux par défaut est UNE constante, la même dans le code et dans la base ; le mode essai se lit par cabinet. */
class CabinetParametresFacturationTest extends FacturationTestBase {

    @Autowired FacturationReelle facturationReelle;
    @Autowired CabinetService service;

    @Test
    void un_cabinet_cree_par_le_service_a_la_tva_par_defaut_de_700() {
        ParametresCabinet p = service.parametres(cabinetA.id());
        assertThat(p.tauxTvaBp()).isEqualTo(Cabinet.TVA_DEFAUT_BP).isEqualTo(700);
        assertThat(p.tarifSeanceDefautMillimes()).isNull();
        assertThat(p.identifiantFiscal()).isNull();
        assertThat(p.adresse()).isNull();
        assertThat(p.facturationReelle()).isFalse();
    }

    @Test
    void le_defaut_de_la_colonne_lu_dans_information_schema_est_la_constante_du_code() {
        String defaut = proprietaire().queryForObject("select column_default from information_schema.columns where table_name = 'cabinet' and column_name = 'taux_tva_bp'",
                String.class);
        assertThat(defaut).isEqualTo(String.valueOf(Cabinet.TVA_DEFAUT_BP));
    }

    @Test
    void le_mode_essai_est_actif_par_defaut_et_se_leve_par_cabinet_seulement() {
        assertThat(TenantContext.executerPour(cabinetA.id(), () -> facturationReelle.reelle())).isFalse();
        leverModeEssai(cabinetA.id());
        assertThat(TenantContext.executerPour(cabinetA.id(), () -> facturationReelle.reelle())).isTrue();
        assertThat(TenantContext.executerPour(cabinetB.id(), () -> facturationReelle.reelle())).as("le cabinet B reste en mode essai").isFalse();
    }

    @Test
    void la_validation_est_lue_a_chaque_appel_pas_mise_en_cache() {
        assertThat(TenantContext.executerPour(cabinetA.id(), () -> facturationReelle.reelle())).isFalse();
        leverModeEssai(cabinetA.id());
        assertThat(TenantContext.executerPour(cabinetA.id(), () -> facturationReelle.reelle())).isTrue();
        proprietaire().update("delete from validation_facturation where cabinet_id = ?", cabinetA.id());
        assertThat(TenantContext.executerPour(cabinetA.id(), () -> facturationReelle.reelle())).isFalse();
    }
}
