package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tn.kine.support.ClientHttp;

/**
 * S6b T4 (ADR-029 point 6, ADR-024 v0.4) : une séance sur une facture CNAM active est protégée. (a) sortir d'EFFECTUE : 409 SEANCE_FACTUREE, MÊME sans créance (la
 * garde de S6a retournait tôt) ; (b) détacher la séance de sa PEC : 409 SEANCE_FACTUREE ; (c) rouvrir la PEC : 409 PEC_FACTUREE. Un refus n'écrit rien. Les séances
 * non facturées (planifiées, ou devenues EFFECTUE après la facture) restent libres. Données fictives ; horloge fixée (2026-12-07 à Tunis).
 */
class GardeFacturePecApiTest extends FacturePecTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private String statutRdv(UUID rdv) {
        return sql("select statut from rendez_vous where id = ?", rdv);
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLANIFIE", "ABSENT", "ANNULE"})
    void quitter_effectue_pour_une_seance_facturee_sans_creance_409_seance_facturee_et_rien_n_est_ecrit(String cible) throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, d.pec());
        assertThat(compter("select count(*) from encaissement")).as("aucune créance : la garde de S6a retournait tôt").isZero();
        UUID rdv = d.rdvs().get(1);
        long version = versionRdv(rdv);
        int audits = compterAudit(cabinetA.id(), "UPDATE_RDV");

        statut(kine, rdv, cible, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_FACTUREE"));
        assertThat(statutRdv(rdv)).isEqualTo("EFFECTUE");
        assertThat(versionRdv(rdv)).isEqualTo(version);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(audits);
        assertThat(sql("select hors_accord::text from rendez_vous where id = ?", rdv)).isEqualTo("false");
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(3);
    }

    @Test
    void une_seance_facturee_dont_la_creance_est_payee_donne_seance_facturee_la_facture_cnam_d_abord() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID enc = encaissementOuvert(kine, d.rdvs().get(0), 26_500L);
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        facturePecGeneree(kine, d.pec());
        statut(kine, d.rdvs().get(0), "ABSENT", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_FACTUREE"));
        assertThat(sql("select statut from encaissement where id = ?", enc)).isEqualTo("OUVERTE");
    }

    @Test
    void detacher_une_seance_facturee_de_sa_pec_409_seance_facturee_et_rien_n_est_ecrit() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, d.pec());
        UUID rdv = d.rdvs().get(2);
        long version = versionRdv(rdv);
        int audits = compterAudit(cabinetA.id(), "UPDATE_RDV");
        rattacherRdv(kine, rdv, null, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_FACTUREE"));
        assertThat(sql("select pec_id::text from rendez_vous where id = ?", rdv)).isEqualTo(d.pec().toString());
        assertThat(versionRdv(rdv)).isEqualTo(version);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_RDV")).isEqualTo(audits);
    }

    @Test
    void detacher_une_seance_non_facturee_de_la_meme_pec_reste_possible_200() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 3);
        facturePecGeneree(kine, d.pec());
        rattacherRdv(kine, d.rdvs().get(4), null, false).andExpect(status().isOk());
        assertThat(sql("select coalesce(pec_id::text, 'null') from rendez_vous where id = ?", d.rdvs().get(4))).isEqualTo("null");
    }

    @Test
    void une_seance_devenue_effectuee_apres_la_facture_n_y_entre_pas_et_reste_libre_et_une_regeneration_n_ajoute_aucune_ligne() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 5, 3);
        facturePecGeneree(kine, d.pec());
        statut(kine, d.rdvs().get(3), "EFFECTUE", false).andExpect(status().isOk());
        assertThat(compter("select count(*) from facture_seance where rendez_vous_id = ?", d.rdvs().get(3))).isZero();
        generer(kine, d.pec(), 4, 46_000L).andExpect(status().isOk()).andExpect(jsonPath("$.nbSeances").value(3)).andExpect(jsonPath("$.totalTtcMillimes").value(34_500));
        genererDepuisApercu(kine, d.pec()).andExpect(status().isOk()).andExpect(jsonPath("$.lignes.length()").value(3));
        assertThat(compter("select count(*) from facture_seance")).isEqualTo(3);
        assertThat(compter("select count(*) from facture")).isEqualTo(1);
        // la séance ajoutée après la facture n'est pas protégée : elle quitte EFFECTUE librement
        statut(kine, d.rdvs().get(3), "ABSENT", false).andExpect(status().isOk());
    }

    @Test
    void rouvrir_une_pec_facturee_409_pec_facturee_et_rien_n_est_ecrit_200_sans_facture() throws Exception {
        Dossier sans = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        rouvrir(kine, sans.pec()).andExpect(status().isOk());

        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, d.pec());
        long version = versionPec(d.pec());
        int audits = compterAudit(cabinetA.id(), "UPDATE_PEC");
        rouvrir(kine, d.pec()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PEC_FACTUREE"));
        assertThat(sql("select statut_cycle from prise_en_charge where id = ?", d.pec())).isEqualTo("CONFIRMEE");
        assertThat(versionPec(d.pec())).isEqualTo(version);
        assertThat(compterAudit(cabinetA.id(), "UPDATE_PEC")).isEqualTo(audits);
    }

    @Test
    void une_pec_en_brouillon_garde_son_erreur_de_transition_la_garde_ne_masque_pas_les_autres_refus() throws Exception {
        Dossier brouillon = dossier(kine, "Amel", 10, false, 0, 0);
        rouvrir(kine, brouillon.pec()).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
    }

    @Test
    void modifier_la_frequence_ou_l_accord_d_une_pec_facturee_reste_permis_200_et_la_facture_ne_change_pas() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID facture = facturePecGeneree(kine, d.pec());
        String avant = texte(lireFacturePec(kine, facture).andExpect(status().isOk()));
        Map<String, Object> corps = remplacement(kine, d.pec(), "frequenceParSemaine", 3, "referenceOrdonnance", "ORD-FICTIVE-1");
        kine.put(PEC + "/" + d.pec(), corps).andExpect(status().isOk());
        accord(kine, d.pec(), "ACCORDEE", 5).andExpect(status().isOk());
        assertThat(texte(lireFacturePec(kine, facture).andExpect(status().isOk()))).isEqualTo(avant);
        assertThat(compter("select count(*) from facture_seance where not liberee")).isEqualTo(3);
    }

    @Test
    void les_gardes_de_s6a_restent_actives_sans_facture_cnam() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        UUID enc = encaissementOuvert(kine, d.rdvs().get(0), 26_500L);
        payer(kine, enc, 5_000, "ESPECES").andExpect(status().isCreated());
        statut(kine, d.rdvs().get(0), "ABSENT", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SEANCE_ENCAISSEE"));
        statut(kine, d.rdvs().get(1), "ABSENT", false).andExpect(status().isOk()); // sans créance ni facture : libre
    }

    @Test
    void la_garde_ne_s_applique_qu_a_la_pec_facturee_les_seances_d_une_autre_pec_restent_libres() throws Exception {
        Dossier facturee = dossier(kine, "Amel", 10, true, 3, 3);
        Dossier autre = dossier(kine, "Hela", 10, true, 3, 3, "2027-03-01");
        facturePecGeneree(kine, facturee.pec());
        statut(kine, autre.rdvs().get(0), "ABSENT", false).andExpect(status().isOk());
        rattacherRdv(kine, autre.rdvs().get(1), null, false).andExpect(status().isOk());
        rouvrir(kine, autre.pec()).andExpect(status().isOk());
    }

    @Test
    void une_pec_de_l_autre_cabinet_ne_se_rouvre_pas_et_ne_revele_rien_404() throws Exception {
        Dossier d = dossier(kine, "Amel", 10, true, 3, 3);
        facturePecGeneree(kine, d.pec());
        rouvrir(connecte(KINE_B), d.pec()).andExpect(status().isNotFound());
    }
}
