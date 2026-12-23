package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
 * S6a T6 (critères S6a-4, S6a-7) : caisse d'un jour du cabinet (fuseau du cabinet, jamais UTC). Totaux par mode et général ; une annulation compte en négatif
 * le jour où elle est SAISIE ; bornes de date ; la secrétaire lit la caisse ; audit READ_CAISSE. Données fictives ; l'horloge est fixée (2026-12-07 à Tunis).
 */
class CaisseApiTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        kine = connecte(KINE_A);
    }

    private UUID paiement(UUID enc, long montant, String mode) throws Exception {
        return idDuPaiement(payer(kine, enc, montant, mode).andExpect(status().isCreated()));
    }

    @Test
    void especes_et_cheque_du_jour_donnent_les_totaux_par_mode_et_le_total_general() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID e2 = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 11_500);
        UUID e3 = encaissementAvecPec(kine, "Hela", "2026-12-07", "11:00", 26_500);
        paiement(e1, 15_000, "ESPECES");
        paiement(e2, 11_500, "ESPECES");
        paiement(e3, 5_000, "CHEQUE");

        kine.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.date").value("2026-12-07"))
                .andExpect(jsonPath("$.totauxParMode.ESPECES").value(26_500))
                .andExpect(jsonPath("$.totauxParMode.CHEQUE").value(5_000))
                .andExpect(jsonPath("$.totauxParMode.VIREMENT").value(0))
                .andExpect(jsonPath("$.totalGeneralMillimes").value(31_500))
                .andExpect(jsonPath("$.lignes.length()").value(3))
                .andExpect(jsonPath("$.lignes[0].paiement.type").value("PAIEMENT"))
                .andExpect(jsonPath("$.lignes[0].paiement.mode").value("ESPECES"))
                .andExpect(jsonPath("$.lignes[0].patient.nom").value("Fictif"))
                .andExpect(jsonPath("$.lignes[0].patient.prenom").value("Amel"))
                .andExpect(jsonPath("$.lignes[2].paiement.mode").value("CHEQUE"));
    }

    @Test
    void le_jour_par_defaut_est_aujourd_hui_au_fuseau_du_cabinet() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        paiement(e1, 15_000, "VIREMENT");
        kine.get(CAISSE).andExpect(status().isOk()).andExpect(jsonPath("$.date").value("2026-12-07")).andExpect(jsonPath("$.totauxParMode.VIREMENT").value(15_000));
    }

    @Test
    void un_paiement_d_un_autre_jour_est_exclu_et_un_jour_sans_paiement_donne_zero() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        paiement(e1, 15_000, "ESPECES");
        kine.get(CAISSE + "?date=2026-12-06").andExpect(status().isOk()).andExpect(jsonPath("$.totalGeneralMillimes").value(0))
                .andExpect(jsonPath("$.totauxParMode.ESPECES").value(0)).andExpect(jsonPath("$.lignes.length()").value(0));
        kine.get(CAISSE + "?date=2026-12-08").andExpect(jsonPath("$.totalGeneralMillimes").value(0));
    }

    @Test
    void limite_de_fuseau_un_paiement_a_23h30_utc_le_31_decembre_est_du_1er_janvier_a_tunis() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        fixer(Instant.parse("2026-12-31T23:30:00Z"));
        paiement(e1, 15_000, "ESPECES");
        kine.get(CAISSE + "?date=2027-01-01").andExpect(jsonPath("$.totalGeneralMillimes").value(15_000)).andExpect(jsonPath("$.lignes.length()").value(1));
        kine.get(CAISSE + "?date=2026-12-31").andExpect(jsonPath("$.totalGeneralMillimes").value(0)).andExpect(jsonPath("$.lignes.length()").value(0));
    }

    @Test
    void une_annulation_d_un_paiement_d_un_autre_jour_compte_en_negatif_le_jour_de_sa_saisie_sans_toucher_le_jour_d_origine() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(e1, 15_000, "ESPECES");
        fixer(Instant.parse("2026-12-08T11:00:00Z"));
        annulerPaiement(kine, p).andExpect(status().isOk());

        kine.get(CAISSE + "?date=2026-12-07").andExpect(jsonPath("$.totauxParMode.ESPECES").value(15_000)).andExpect(jsonPath("$.totalGeneralMillimes").value(15_000))
                .andExpect(jsonPath("$.lignes.length()").value(1));
        kine.get(CAISSE + "?date=2026-12-08").andExpect(jsonPath("$.totauxParMode.ESPECES").value(-15_000)).andExpect(jsonPath("$.totalGeneralMillimes").value(-15_000))
                .andExpect(jsonPath("$.lignes.length()").value(1)).andExpect(jsonPath("$.lignes[0].paiement.type").value("ANNULATION"))
                .andExpect(jsonPath("$.lignes[0].paiement.annulePaiementId").value(p.toString()));
    }

    @Test
    void paiement_et_annulation_le_meme_jour_se_compensent() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        UUID p = paiement(e1, 15_000, "CHEQUE");
        annulerPaiement(kine, p).andExpect(status().isOk());
        kine.get(CAISSE + "?date=2026-12-07").andExpect(jsonPath("$.totauxParMode.CHEQUE").value(0)).andExpect(jsonPath("$.totalGeneralMillimes").value(0))
                .andExpect(jsonPath("$.lignes.length()").value(2));
    }

    @ParameterizedTest
    @ValueSource(strings = {"1999-12-31", "2101-01-01", "0001-01-01"})
    void une_date_hors_2000_2100_est_refusee_400_sur_le_champ_date(String date) throws Exception {
        kine.get(CAISSE + "?date=" + date).andExpect(status().isBadRequest());
        assertThat(compterAudit(cabinetA.id(), "READ_CAISSE")).isZero();
    }

    @Test
    void les_bornes_2000_01_01_et_2100_12_31_sont_acceptees_et_une_date_mal_formee_est_refusee() throws Exception {
        kine.get(CAISSE + "?date=2000-01-01").andExpect(status().isOk());
        kine.get(CAISSE + "?date=2100-12-31").andExpect(status().isOk());
        kine.get(CAISSE + "?date=07/12/2026").andExpect(status().isBadRequest());
        kine.get(CAISSE + "?date=").andExpect(status().isOk()); // paramètre vide = absent : aujourd'hui
    }

    @Test
    void la_secretaire_lit_la_caisse_et_la_reponse_ne_porte_ni_telephone_ni_date_de_naissance() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        paiement(e1, 15_000, "ESPECES");
        ClientHttp secretaire = connecte(SECRETAIRE_A);
        String corps = texte(secretaire.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk()));
        assertThat(corps).contains("Fictif").doesNotContain("telephone").doesNotContain("dateNaissance").doesNotContain("00 000 101");
    }

    @Test
    void sans_session_401() throws Exception {
        ClientHttp anonyme = client();
        anonyme.get(CAISSE).andExpect(status().isUnauthorized());
    }

    @Test
    void la_lecture_est_auditee_read_caisse_avec_le_jour_sans_nom_ni_montant() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        paiement(e1, 15_000, "ESPECES");
        kine.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk());
        Map<String, Object> ligne = proprietaire().queryForMap("select * from audit_log where action = 'READ_CAISSE' and cabinet_id = ?", cabinetA.id());
        assertThat(ligne.get("ressource_type")).isEqualTo("CAISSE");
        assertThat(String.valueOf(ligne.get("details"))).contains("2026-12-07").doesNotContain("Fictif").doesNotContain("Amel");
        assertSansMontant(String.valueOf(ligne.get("details")), 15_000);
    }

    @Test
    void la_caisse_d_un_cabinet_ne_contient_aucune_ligne_d_un_autre_cabinet() throws Exception {
        UUID e1 = encaissementAvecPec(kine, "Amel", "2026-12-07", "09:00", 26_500);
        paiement(e1, 15_000, "ESPECES");
        ClientHttp kineB = connecte(KINE_B);
        kineB.get(CAISSE + "?date=2026-12-07").andExpect(status().isOk()).andExpect(jsonPath("$.totalGeneralMillimes").value(0)).andExpect(jsonPath("$.lignes.length()").value(0));
    }
}
