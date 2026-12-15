package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6b T6 (dette D-80) : l'aperçu de facturation renseigne {@code factureActive} et les SIGNAUX calculés (jamais stockés) dès qu'une facture CNAM active existe :
 * SEANCES_NON_FACTUREES (une séance facturable ne figure pas sur la facture) et ACCORD_REDUIT_APRES_FACTURE (la facture porte plus de lignes que de séances
 * autorisées). La facture ne change jamais. Données fictives ; horloge fixée (2026-12-07 à Tunis).
 */
class FacturationPecSignauxApiTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    @Test
    void sans_facture_aucune_facture_active_et_aucun_signal() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive").isEmpty()).andExpect(jsonPath("$.signaux.length()").value(0));
    }

    @Test
    void avec_une_facture_active_la_reference_est_renseignee_et_aucun_signal_tant_que_tout_est_a_jour() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        facturation(kine, d.pec()).andExpect(status().isOk())
                .andExpect(jsonPath("$.factureActive.id").value(facture.toString()))
                .andExpect(jsonPath("$.factureActive.numeroAffiche").value("E-0001/2026"))
                .andExpect(jsonPath("$.factureActive.statut").value("EMISE"))
                .andExpect(jsonPath("$.factureActive.type").value("FACTURE"))
                .andExpect(jsonPath("$.factureActive.essai").value(true))
                .andExpect(jsonPath("$.signaux.length()").value(0));
    }

    @Test
    void une_seance_devenue_effectuee_apres_la_facture_donne_le_signal_seances_non_facturees_et_la_facture_ne_change_pas() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        String avant = texte(lireFacturePec(kine, facture).andExpect(status().isOk()));
        int lignes = compter("select count(*) from facture_seance");
        statut(kine, d.rdvs().get(3), "EFFECTUE", false).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.signaux.length()").value(1)).andExpect(jsonPath("$.signaux[0]").value("SEANCES_NON_FACTUREES"))
                .andExpect(jsonPath("$.factureActive.id").value(facture.toString())).andExpect(jsonPath("$.seancesFacturables.length()").value(4));
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()))).isEqualTo(avant);
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(lignes);
    }

    @Test
    void un_accord_reduit_sous_le_nombre_de_lignes_donne_le_signal_accord_reduit_apres_facture_et_la_facture_ne_change_pas() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        String avant = texte(lireFacturePec(kine, facture).andExpect(status().isOk()));
        accord(kine, d.pec(), "ACCORDEE", 2).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.signaux.length()").value(1))
                .andExpect(jsonPath("$.signaux[0]").value("ACCORD_REDUIT_APRES_FACTURE")).andExpect(jsonPath("$.seancesFacturables.length()").value(2));
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()))).isEqualTo(avant);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(3);
    }

    @Test
    void l_apercu_annonce_le_mode_essai_avant_la_generation_et_sa_levee() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.essai").value(true));
        leverModeEssai(cabinetA.id());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.essai").value(false));
    }

    @Test
    void generable_reste_calcule_sur_les_regles_meme_avec_une_facture_active_et_la_generation_renvoie_alors_la_meme_facture_200() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.generable").value(true)).andExpect(jsonPath("$.factureActive.id").value(facture.toString()));
        generer(kine, d.pec(), 3, 34_500L).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(facture.toString()));
    }

    @Test
    void les_deux_signaux_ensemble_dans_l_ordre_du_catalogue() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 0);
        for (int i = 2; i <= 4; i++) statut(kine, d.rdvs().get(i), "EFFECTUE", false).andExpect(status().isOk()); // la facture couvre les séances 3, 4 et 5
        facturePecGeneree(kine, d.pec());
        statut(kine, d.rdvs().get(0), "EFFECTUE", false).andExpect(status().isOk()); // une séance PLUS ANCIENNE devient EFFECTUE après la facture
        accord(kine, d.pec(), "ACCORDEE", 2).andExpect(status().isOk()); // 3 lignes sur la facture pour 2 séances autorisées
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.signaux.length()").value(2)).andExpect(jsonPath("$.signaux[0]").value("SEANCES_NON_FACTUREES"))
                .andExpect(jsonPath("$.signaux[1]").value("ACCORD_REDUIT_APRES_FACTURE"));
    }

    @Test
    void apres_l_avoir_il_n_y_a_plus_de_facture_active_ni_de_signal() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        statut(kine, d.rdvs().get(3), "EFFECTUE", false).andExpect(status().isOk());
        avoirPec(kine, facture, "AUTRE").andExpect(status().isCreated());
        facturation(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.factureActive").isEmpty()).andExpect(jsonPath("$.signaux.length()").value(0))
                .andExpect(jsonPath("$.generable").value(true));
    }

    @Test
    void l_apercu_d_une_pec_facturee_ne_consomme_aucun_numero_et_n_ecrit_rien() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, d.pec());
        int numero = compter("select dernier_numero from compteur_numerotation");
        int lignes = compter("select count(*) from facture_seance");
        facturation(kine, d.pec()).andExpect(status().isOk());
        facturation(kine, d.pec()).andExpect(status().isOk());
        assertThat(compter("select dernier_numero from compteur_numerotation")).isEqualTo(numero);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(lignes);
    }

    @Test
    void le_nombre_de_requetes_de_l_apercu_ne_depend_pas_du_nombre_de_lignes_de_la_facture() throws Exception {
        Dossier petit = dossier(kine, "Amel", 10, true, 2, 2);
        Dossier grand = dossier(kine, "Hela", 10, true, 10, 10, "2027-03-01");
        facturePecGeneree(kine, petit.pec());
        facturePecGeneree(kine, grand.pec());
        var stats = emf().unwrap(org.hibernate.SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        facturation(kine, petit.pec()).andExpect(status().isOk());
        stats.clear();
        facturation(kine, petit.pec()).andExpect(status().isOk());
        long requetesPetit = stats.getPrepareStatementCount();
        facturation(kine, grand.pec()).andExpect(status().isOk());
        stats.clear();
        facturation(kine, grand.pec()).andExpect(status().isOk());
        assertThat(stats.getPrepareStatementCount()).isEqualTo(requetesPetit);
    }

    @org.springframework.beans.factory.annotation.Autowired jakarta.persistence.EntityManagerFactory emf;

    private jakarta.persistence.EntityManagerFactory emf() {
        return emf;
    }
}
