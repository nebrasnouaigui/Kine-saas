package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S6a T8b (D-31, plan S6a 6, décision CEO D9) : déclarer une séance « hors accord » change ce que le patient paie. {@code confirmerHorsAccord = true} exige donc
 * PRISE_EN_CHARGE_ECRIRE (KINE) : la secrétaire reçoit 403 et rien n'est écrit, sur les deux routes qui acceptent la confirmation (statut et rattachement d'une
 * séance) ; la route de rattachement d'une série l'exigeait déjà. Sans confirmation, la secrétaire garde ses droits d'agenda (S4 inchangé). Données fictives.
 */
class HorsAccordPermissionTest extends PecTestBase {

    private ClientHttp kine;
    private ClientHttp secretaire;

    @BeforeEach
    void connecter() throws Exception {
        kine = connecte(KINE_A);
        secretaire = connecte(SECRETAIRE_A);
    }

    private UUID seanceEffectuee(ClientHttp c, UUID patient, String jour, String heure) throws Exception {
        UUID rdv = rendezVousUnique(c, patient, jour, heure, null);
        statut(c, rdv, "EFFECTUE", false).andExpect(status().isOk());
        return rdv;
    }

    /** Une PEC accordée pour UNE séance et deux séances rattachées : la seconde, passée à EFFECTUE, dépasse l'accord. */
    private List<UUID> deuxSeancesPourUneSeanceAutorisee() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 2);
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        statut(kine, rdvs.get(0), "EFFECTUE", false).andExpect(status().isOk());
        return rdvs;
    }

    @Test
    void la_secretaire_qui_confirme_hors_accord_sur_le_statut_recoit_403_et_rien_n_est_ecrit() throws Exception {
        UUID rdv = deuxSeancesPourUneSeanceAutorisee().get(1);
        long version = versionRdv(rdv);
        statut(secretaire, rdv, "EFFECTUE", true).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCES_REFUSE"));
        assertThat(sql("select statut from rendez_vous where id = ?", rdv)).isEqualTo("PLANIFIE");
        assertThat(sql("select hors_accord::text from rendez_vous where id = ?", rdv)).isEqualTo("false");
        assertThat(versionRdv(rdv)).isEqualTo(version);
    }

    @Test
    void la_secretaire_sans_confirmation_reste_bloquee_par_le_409_habituel_et_le_kine_confirme_normalement() throws Exception {
        UUID rdv = deuxSeancesPourUneSeanceAutorisee().get(1);
        statut(secretaire, rdv, "EFFECTUE", false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE"));
        statut(kine, rdv, "EFFECTUE", true).andExpect(status().isOk());
        assertThat(sql("select hors_accord::text from rendez_vous where id = ?", rdv)).isEqualTo("true");
    }

    @Test
    void la_secretaire_garde_ses_droits_d_agenda_sans_confirmation_dans_l_accord() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> rdvs = serieAvecPec(kine, patient, pec, 2);
        accord(kine, pec, "ACCORDEE", 2).andExpect(status().isOk());
        statut(secretaire, rdvs.get(0), "EFFECTUE", false).andExpect(status().isOk());
        statut(secretaire, rdvs.get(0), "PLANIFIE", false).andExpect(status().isOk());
    }

    @Test
    void la_secretaire_qui_confirme_hors_accord_en_rattachant_une_seance_recoit_403_et_rien_n_est_ecrit() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        accord(kine, pec, "ACCORDEE", 1).andExpect(status().isOk());
        UUID s1 = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        UUID s2 = seanceEffectuee(kine, patient, "2026-12-09", "09:00");
        rattacherRdv(kine, s1, pec, false).andExpect(status().isOk());
        long version = versionRdv(s2);
        rattacherRdv(secretaire, s2, pec, true).andExpect(status().isForbidden());
        assertThat(sql("select pec_id::text from rendez_vous where id = ?", s2)).isNull();
        assertThat(versionRdv(s2)).isEqualTo(version);
        rattacherRdv(secretaire, s2, pec, false).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("HORS_ACCORD_CONFIRMATION_REQUISE"));
        rattacherRdv(kine, s2, pec, true).andExpect(status().isOk());
    }

    @Test
    void la_secretaire_ne_peut_pas_rattacher_une_serie_en_confirmant_deja_exige_avant_ce_lot() throws Exception {
        UUID patient = patientCnam(kine, "Amel");
        UUID pec = pecCreee(kine, pec(patient));
        List<UUID> serie = serieSansPec(kine, patient, 2, "2026-12-07");
        rattacherSerie(secretaire, pec, serieIdDe(serie.get(0)), true).andExpect(status().isForbidden());
    }
}
