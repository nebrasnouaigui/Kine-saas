package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * Minimisation : la fiche d'un patient ARCHIVÉ est indisponible (D-26). Ouvrir, lire et facturer sa créance répondent TOUS 404 (jamais 200 avec un nom
 * vide), sans rien écrire ni consommer de numéro, et sans qu'aucune donnée du patient ne figure dans le corps de l'erreur. Données fictives.
 */
class PatientArchiveFacturationTest extends FacturationTestBase {

    private ClientHttp kine;

    @BeforeEach
    void connecterKine() throws Exception {
        kine = connecte(KINE_A);
    }

    private void archiver(UUID patient) {
        proprietaire().update("update patient set archive_le = now() where id = ?", patient);
    }

    @Test
    void ouvrir_la_creance_d_un_patient_archive_404_sans_rien_ecrire() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        archiver(patient);

        String corps = texte(ouvrir(kine, rdv, 26_500L).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE")));
        assertThat(corps).doesNotContain("Sami").doesNotContain("Fictif");
        assertThat(compter("select count(*) from encaissement")).isZero();
        assertThat(compterAudit(cabinetA.id(), "CREATE_ENCAISSEMENT")).isZero();
    }

    @Test
    void lire_la_creance_d_un_patient_archive_404_et_aucune_lecture_n_est_auditee() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        long lecturesAvant = compterAudit(cabinetA.id(), "READ_ENCAISSEMENT");
        archiver(patient);

        String corps = texte(kine.get(ENC + "/" + enc).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("RESSOURCE_INTROUVABLE")));
        assertThat(corps).doesNotContain("Sami").doesNotContain("Fictif");
        assertThat(compterAudit(cabinetA.id(), "READ_ENCAISSEMENT")).isEqualTo(lecturesAvant);
    }

    @Test
    void rouvrir_une_creance_deja_ouverte_d_un_patient_archive_404_aussi() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID rdv = seanceEffectuee(kine, patient, "2026-12-07", "09:00");
        encaissementOuvert(kine, rdv, 26_500L);
        archiver(patient);
        ouvrir(kine, rdv, null).andExpect(status().isNotFound());
    }

    @Test
    void emettre_la_facture_d_un_patient_archive_404_sans_consommer_de_numero() throws Exception {
        UUID patient = patient(kine, "Sami");
        UUID enc = encaissementOuvert(kine, seanceEffectuee(kine, patient, "2026-12-07", "09:00"), 26_500L);
        archiver(patient);

        emettreFacture(kine, enc).andExpect(status().isNotFound());
        assertThat(compter("select count(*) from facture")).isZero();
        assertThat(compter("select count(*) from compteur_numerotation")).as("aucun numéro consommé").isZero();
    }
}
