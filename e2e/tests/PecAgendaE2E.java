package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.PecAgendaPage;
import support.AgendaApi;
import support.Fixtures;
import support.PecApi;
import support.PecE2EBase;

/** S4 : pastille PEC dans l'agenda (code, restantes, alerte, « sans accord ») et patient hors CNAM sans aucun élément PEC (critères 5, 7, 16). */
class PecAgendaE2E extends PecE2EBase {

    /** Premier rendez-vous (PLANIFIE ou non) d'un patient de démo dans les 4 prochaines semaines, à défaut dans les 4 dernières. */
    private JsonNode unRendezVous(String codeDemo, boolean planifie) {
        UUID id = Fixtures.idDemo(codeDemo);
        LocalDate auj = AgendaApi.aujourdhui();
        return AgendaApi.rendezVousDuPatient(kine, id, auj.minusDays(28), auj.plusDays(28)).stream()
                .filter(n -> !planifie || n.path("statut").asText().equals("PLANIFIE"))
                .filter(n -> !n.path("pec").isNull() && !n.path("pec").isMissingNode())
                .min(Comparator.comparing(n -> n.path("debut").asText())).orElseThrow(() -> new IllegalStateException("aucun rendez-vous avec PEC pour " + codeDemo));
    }

    @Test
    @DisplayName("Pastille (démo) : la carte d'un rendez-vous de P01 affiche le code 13/2026/0001 et les séances restantes ; P04 (2 restantes) est en alerte ; P06 (accord en attente) affiche « sans accord »")
    void pastille_pec_dans_l_agenda() {
        JsonNode r01 = unRendezVous("P01", true);
        JsonNode r04 = unRendezVous("P04", false);
        JsonNode r06 = unRendezVous("P06", false);
        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();

        agenda.allerAuJour(jourLocal(r01));
        String id01 = r01.path("id").asText();
        assertThat(agenda.pastillePresente(id01)).isTrue();
        assertThat(agenda.pastilleCode(id01)).isEqualTo("13/2026/0001");
        assertThat(agenda.pastilleRestantes(id01)).isEqualTo("5 rest.");
        assertThat(agenda.pastilleEnAlerte(id01)).isFalse();

        agenda.allerAuJour(jourLocal(r04));
        String id04 = r04.path("id").asText();
        assertThat(agenda.pastilleCode(id04)).isEqualTo("13/2026/0002");
        assertThat(agenda.pastilleRestantes(id04)).isEqualTo("2 rest.");
        assertThat(agenda.pastilleEnAlerte(id04)).as("S4-5 : alerte visible dans l'agenda").isTrue();

        agenda.allerAuJour(jourLocal(r06));
        String id06 = r06.path("id").asText();
        assertThat(agenda.pastilleCode(id06)).isEqualTo("81/2026/0001");
        assertThat(agenda.pastilleRestantes(id06)).isEqualTo("sans accord");
    }

    @Test
    @DisplayName("Critère 16 : dans l'agenda, un patient sans PEC (hors CNAM, série SA4 de P08) n'a aucune pastille, aucun compteur ni alerte ; seule l'action de rattachement existe")
    void critere16_patient_hors_cnam_dans_l_agenda() {
        LocalDate auj = AgendaApi.aujourdhui();
        JsonNode r = AgendaApi.rendezVousDuPatient(kine, Fixtures.idDemo("P08"), auj, auj.plusDays(28)).stream()
                .filter(n -> n.path("statut").asText().equals("PLANIFIE")).findFirst().orElseThrow();
        String id = r.path("id").asText();
        assertThat(PecApi.pecsDuPatient(kine, Fixtures.idDemo("P08"))).isEmpty();

        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jourLocal(r));
        agenda.attendreCarte(id);
        assertThat(agenda.erreurChargementAffichee()).isFalse();
        assertThat(agenda.erreurActionAffichee()).isFalse();
        assertThat(agenda.pastillePresente(id)).isFalse();
        assertThat(agenda.sansAccordAffiche(id)).isFalse();
        assertThat(agenda.horsAccordAffiche(id)).isFalse();
        assertThat(agenda.elementsPecDansCarte(id)).as("aucun élément PEC dans la carte").isZero();
        assertThat(agenda.statut(id)).isEqualTo("PLANIFIE");
    }

    @Test
    @DisplayName("Pastille (données fraîches) : la pastille reflète la PEC rattachée et disparaît après détachement ; la carte d'un autre patient de la même journée n'est pas touchée")
    void pastille_suit_le_rattachement() {
        Patient p = patientUnique();
        Patient autre = patientUnique();
        String pecId = pec(p.id(), 6).path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 6);
        var corps = AgendaApi.serie(p.id(), 2, LMV, java.time.LocalTime.of(18, 0), 30, lundi(13));
        corps.put("pecId", pecId);
        AgendaApi.creerSerie(kine, corps);
        AgendaApi.creerSerie(kine, AgendaApi.serie(autre.id(), 1, LMV, java.time.LocalTime.of(18, 30), 30, lundi(13)));
        String idP = rendezVous(p.id()).get(0).path("id").asText();
        String idAutre = rendezVous(autre.id()).get(0).path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(lundi(13));
        assertThat(agenda.pastilleCode(idP)).isEqualTo(PecApi.lire(kine, pecId).path("code").asText());
        assertThat(agenda.pastilleRestantes(idP)).isEqualTo("6 rest.");
        assertThat(agenda.pastillePresente(idAutre)).isFalse();
        agenda.detacher(idP).attendreSansPastille(idP);
        assertThat(agenda.pastillePresente(idAutre)).isFalse();
    }
}
