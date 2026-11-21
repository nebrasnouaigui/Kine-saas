package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.HorsAccordDialogPage;
import pages.PecAgendaPage;
import pages.PecDetailPage;
import pages.PecListePage;
import pages.RattacherDialogsPage;
import support.Db;
import support.Fixtures;
import support.PecApi;
import support.PecE2EBase;

/**
 * S4-19 : séances rétroactives. Les séances déjà EFFECTUE sans PEC se rattachent après coup, comptent dans « faites », ne sont JAMAIS hors accord
 * du seul fait de leur date ; seul un vrai dépassement demande la confirmation ; le détachement recalcule et est audité.
 */
class RattachementRetroactifE2E extends PecE2EBase {

    private long auditRdvEtPec(UUID patient) {
        return Db.compterAuditPatient("UPDATE_RDV", patient) + Db.compterAuditPatient("UPDATE_PEC", patient);
    }

    @Test
    @DisplayName("Critère 19 : 3 séances déjà faites sans PEC, PEC créée après coup (accord en attente) : rattacher la série : 3 faites, « sans accord », aucune hors accord ; accord 8 : restantes 5 ; détacher : recalcul audité")
    void critere19_rattacher_une_serie_deja_faite() {
        Patient p = patientUnique();
        serie(p.id(), 3, 10);
        PecApi.effectuerLesPremiers(kine, rendezVous(p.id()), 3, false);
        assertThat(rendezVous(p.id())).allSatisfy(r -> assertThat(r.path("pec").isNull() || r.path("pec").isMissingNode()).isTrue());
        String pecId = pec(p.id(), 8).path("id").asText(); // créée APRÈS les séances, accord EN_ATTENTE
        JsonNode serie = PecApi.series(kine, p.id()).get(0);

        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.faites()).isEqualTo("0");
        RattacherDialogsPage.Serie dialogue = detail.rattacherSerie();
        assertThat(dialogue.optionPresente(serie.path("id").asText())).isTrue();
        assertThat(dialogue.optionTexte(serie.path("id").asText())).contains("3 séance(s)").contains("3 faite(s)").contains("3 sans PEC");
        dialogue.choisir(serie.path("id").asText()).valider();
        dialogue.attendreFerme();
        detail.attendreFaites(3);
        assertThat(detail.messagePresent()).isTrue();
        assertThat(detail.sansAccordPresent()).as("seul signal : « sans accord »").isTrue();
        assertThat(detail.sansAccord()).contains("3 séance");
        assertThat(detail.horsAccordPresent()).as("aucune séance hors accord du seul fait de sa date").isFalse();
        assertThat(detail.depassementPresent()).isFalse();
        assertThat(rendezVous(p.id())).allSatisfy(r -> assertThat(r.path("horsAccord").asBoolean()).isFalse());

        // l'accord arrive : 8 autorisées, 3 rattachées, restantes 5
        detail.ouvrirAccord().choisir("ACCORDEE").saisirNombre(8).valider();
        detail.attendreAccord("Accord reçu");
        assertThat(detail.faites()).isEqualTo("3");
        assertThat(detail.restantes()).isEqualTo("5");
        assertThat(detail.sansAccordPresent()).isFalse();
        assertThat(detail.horsAccordPresent()).isFalse();

        // détacher une séance depuis l'agenda : recalcul, audité
        String id = rendezVous(p.id()).get(0).path("id").asText();
        long auditAvant = auditRdvEtPec(p.id());
        PecAgendaPage agenda = new PecAgendaPage(driver).ouvrirAuJour(lundi(10));
        assertThat(agenda.pastillePresente(id)).isTrue();
        assertThat(agenda.detacherPresent(id)).isTrue();
        agenda.detacher(id).attendreSansPastille(id);
        JsonNode c = PecApi.lire(kine, pecId).path("compteurs");
        assertThat(c.path("faites").asInt()).isEqualTo(2);
        assertThat(c.path("restantes").asInt()).isEqualTo(6);
        assertThat(auditRdvEtPec(p.id())).as("le détachement est audité").isGreaterThan(auditAvant);
        assertThat(new PecDetailPage(driver).ouvrir(pecId).faites()).isEqualTo("2");
    }

    @Test
    @DisplayName("Critère 19 (vrai dépassement) : rattacher 3 séances faites à une PEC de 2 autorisées demande la confirmation « hors accord » ; annuler ne rattache rien, confirmer marque 1 séance hors accord")
    void critere19_rattachement_qui_depasse_demande_confirmation() {
        Patient p = patientUnique();
        serie(p.id(), 3, 11);
        PecApi.effectuerLesPremiers(kine, rendezVous(p.id()), 3, false);
        String pecId = pec(p.id(), 2).path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 2);
        String serieId = PecApi.series(kine, p.id()).get(0).path("id").asText();

        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        RattacherDialogsPage.Serie dialogue = detail.rattacherSerie();
        dialogue.choisir(serieId).valider();
        HorsAccordDialogPage confirmation = new HorsAccordDialogPage(driver).attendreOuvert();
        assertThat(confirmation.message()).contains("1 séance");
        confirmation.annuler();
        confirmation.attendreFerme();
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("faites").asInt()).as("rien n'est rattaché tant qu'on ne confirme pas").isZero();

        // le dialogue de série est resté ouvert : on valide de nouveau puis on confirme
        dialogue.valider();
        new HorsAccordDialogPage(driver).attendreOuvert().confirmer();
        dialogue.attendreFerme();
        detail.attendreFaites(2);
        assertThat(detail.horsAccord()).isEqualTo("1");
        assertThat(detail.restantes()).isEqualTo("0");
        assertThat(rendezVous(p.id()).stream().filter(r -> r.path("horsAccord").asBoolean()).count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Critère 19 (rendez-vous par rendez-vous) : depuis l'agenda, rattacher une séance déjà faite à une PEC, puis la détacher")
    void critere19_rattacher_un_rendez_vous_depuis_l_agenda() {
        Patient p = patientUnique();
        serie(p.id(), 2, 12);
        PecApi.effectuerLesPremiers(kine, rendezVous(p.id()), 1, false);
        String pecId = pec(p.id(), 8).path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 8);
        List<String> ids = rendezVous(p.id()).stream().map(n -> n.path("id").asText()).toList();

        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(lundi(12));
        assertThat(agenda.pastillePresente(ids.get(0))).as("sans PEC : aucune pastille").isFalse();
        assertThat(agenda.rattacherPresent(ids.get(0))).isTrue();
        RattacherDialogsPage.Rdv dialogue = agenda.rattacher(ids.get(0));
        assertThat(dialogue.optionPresente(pecId)).isTrue();
        assertThat(dialogue.optionTexte(pecId)).contains(PecApi.lire(kine, pecId).path("code").asText());
        dialogue.choisir(pecId).valider();
        dialogue.attendreFerme();
        agenda.attendrePastille(ids.get(0));
        assertThat(agenda.pastilleCode(ids.get(0))).isEqualTo(PecApi.lire(kine, pecId).path("code").asText());
        assertThat(agenda.horsAccordAffiche(ids.get(0))).as("séance déjà faite : pas hors accord à cause de sa date").isFalse();
        JsonNode c = PecApi.lire(kine, pecId).path("compteurs");
        assertThat(c.path("faites").asInt()).isEqualTo(1);
        assertThat(c.path("restantes").asInt()).isEqualTo(7);

        agenda.detacher(ids.get(0)).attendreSansPastille(ids.get(0));
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("faites").asInt()).isZero();
    }

    @Test
    @DisplayName("Critère 19 (démo E9) : la série SA7 de P09, déjà faite, se rattache à la PEC E9 : 2 faites « sans accord », aucune hors accord ; accord 4 : restantes ; détacher un rendez-vous")
    void critere19_demo_e9_rattacher_la_serie_sa7() {
        UUID p09 = Fixtures.idDemo("P09");
        JsonNode e9 = PecApi.pecsDuPatient(kine, p09).stream().filter(n -> n.path("code").asText().startsWith("14/")).findFirst().orElse(null);
        Assumptions.assumeTrue(e9 != null, "PEC E9 absente");
        Assumptions.assumeTrue(e9.path("compteurs").path("faites").asInt() == 0 && e9.path("statutAccord").asText().equals("EN_ATTENTE"),
                "E9 déjà rattachée ou modifiée par une exécution précédente (démo à recharger)");
        String pecId = e9.path("id").asText();
        JsonNode sa7 = PecApi.series(kine, p09).stream().filter(s -> s.path("nbSansPec").asInt() > 0).findFirst().orElse(null);
        Assumptions.assumeTrue(sa7 != null, "SA7 déjà rattachée");
        int nbFaites = sa7.path("nbEffectues").asInt();
        assertThat(nbFaites).as("SA7 : séances déjà faites").isEqualTo(2);

        kineConnecte();
        PecListePage liste = new PecListePage(driver).ouvrir(p09);
        assertThat(liste.lignes()).containsExactly(pecId);
        assertThat(liste.bureau(pecId)).startsWith("14");
        assertThat(liste.faites(pecId)).isEqualTo("0");
        PecDetailPage detail = liste.ouvrir(pecId);
        RattacherDialogsPage.Serie dialogue = detail.rattacherSerie();
        dialogue.choisir(sa7.path("id").asText()).valider();
        dialogue.attendreFerme();
        detail.attendreFaites(2);
        assertThat(detail.sansAccordPresent()).isTrue();
        assertThat(detail.sansAccord()).contains("2 séance");
        assertThat(detail.horsAccordPresent()).isFalse();
        assertThat(detail.depassementPresent()).isFalse();

        detail.ouvrirAccord().choisir("ACCORDEE").saisirNombre(4).valider();
        detail.attendreAccord("Accord reçu");
        assertThat(detail.restantes()).isEqualTo("2");
        assertThat(detail.alertePresente()).as("restantes <= 2 : alerte").isTrue();
        assertThat(detail.sansAccordPresent()).isFalse();

        JsonNode rdvFait = rendezVous(p09).stream().filter(r -> r.path("statut").asText().equals("EFFECTUE") && r.path("pec").path("id").asText().equals(pecId))
                .findFirst().orElseThrow();
        PecAgendaPage agenda = new PecAgendaPage(driver).ouvrirAuJour(jourLocal(rdvFait));
        agenda.detacher(rdvFait.path("id").asText()).attendreSansPastille(rdvFait.path("id").asText());
        assertThat(PecApi.lire(kine, pecId).path("compteurs").path("faites").asInt()).isEqualTo(1);
    }
}
