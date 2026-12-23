package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.EncaissementDetailPage;
import pages.EncaissementDialogPage;
import pages.AgendaEncaissementPage;
import pages.FacturationPecPage;
import pages.PecAgendaPage;
import pages.PecDetailPage;
import support.AgendaApi;
import support.ApiClient;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;
import support.PecApi;

/**
 * S6b lot 2 (T4, critère 4 préalable) : une séance sur une facture CNAM ne peut plus sortir d'EFFECTUE ni être détachée, la PEC facturée ne peut plus être
 * rouverte ; l'avoir lève les gardes. D-69 : l'encaissement indique « facturée à la CNAM ». Signaux du panneau.
 */
class GardeSeanceFactureeE2E extends FacturePecE2EBase {

    private PecAgendaPage agendaAuJour(int decalage) {
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda;
    }

    private long version(PecPrete pec, String rdvId, int decalage) {
        return AgendaApi.lire(kine, pec.patient().id(), rdvId, jour(decalage), jour(decalage)).path("version").asLong();
    }

    @Test
    @DisplayName("S6b-4 Séance facturée : la sortir d'EFFECTUE est refusé (409 SEANCE_FACTUREE, message à l'écran, statut inchangé) ; l'avoir lève la garde")
    void garde_sortie_d_effectue_d_une_seance_facturee() {
        PecPrete pec = pecAvecSeances(3, 0);
        FacturationApi.genererPecOk(kine, pec.id());
        String rdv = pec.rdvIds().get(0);

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(0);
        agenda.changerStatut("PLANIFIE", rdv);
        attente().until(d -> agenda.erreurActionAffichee());
        assertThat(agenda.erreurAction()).contains("sur une facture").contains("avoir");
        assertThat(agenda.statut(rdv)).as("l'écran reste synchronisé").isEqualTo("EFFECTUE");
        assertThat(rdvDuJour(pec, 0).path("statut").asText()).isEqualTo("EFFECTUE");

        ApiClient.Reponse api = PecApi.statutRdv(kine, rdv, version(pec, rdv, 0), "ABSENT", false);
        assertThat(api.statut()).isEqualTo(409);
        assertThat(api.code()).isEqualTo("SEANCE_FACTUREE");
        assertThat(rdvDuJour(pec, 0).path("statut").asText()).as("rien n'est écrit").isEqualTo("EFFECTUE");

        // l'avoir libère les séances : la sortie d'EFFECTUE est de nouveau permise
        String factureId = FacturationDb.texteUn("select id::text from facture where pec_id = ?::uuid and type = 'FACTURE'", pec.id());
        FacturationApi.avoirPecOk(kine, factureId, "SEANCE_NON_REALISEE");
        ApiClient.Reponse libre = PecApi.statutRdv(kine, rdv, version(pec, rdv, 0), "ABSENT", false);
        assertThat(libre.statut()).as("facture annulée par avoir : la sortie est permise").isEqualTo(200);
    }

    @Test
    @DisplayName("S6b-4 Séance facturée : la détacher de la PEC est refusé (409 SEANCE_FACTUREE, message à l'écran, carte inchangée) ; une séance NON facturée de la même PEC se détache")
    void garde_detachement_d_une_seance_facturee() {
        PecPrete pec = pecAvecSeances(3, 1);
        FacturationApi.genererPecOk(kine, pec.id());
        String facturee = pec.rdvIds().get(1);
        String horsAccord = rdvDuJour(pec, 3).path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(0);
        assertThat(agenda.detacherPresent(facturee)).isTrue();
        agenda.cliquerDetacher(facturee);
        attente().until(d -> agenda.erreurActionAffichee());
        assertThat(agenda.erreurAction()).contains("sur une facture");
        assertThat(agenda.detacherPresent(facturee)).as("la carte reste rattachée").isTrue();
        ApiClient.Reponse api = FacturationApi.rattacherRdv(kine, facturee, version(pec, facturee, 1), null, false);
        assertThat(api.statut()).isEqualTo(409);
        assertThat(api.code()).isEqualTo("SEANCE_FACTUREE");
        assertThat(PecApi.lire(kine, pec.id()).path("id").asText()).isEqualTo(pec.id());
        assertThat(FacturationDb.compterLignesRdv(facturee)).isEqualTo(1);

        // la séance hors accord n'est pas sur la facture : elle se détache
        ApiClient.Reponse ok = FacturationApi.rattacherRdv(kine, horsAccord, version(pec, horsAccord, 3), null, false);
        assertThat(ok.statut()).as("séance non facturée de la même PEC : détachement permis " + ok.corps()).isEqualTo(200);
    }

    @Test
    @DisplayName("S6b-4 PEC facturée : la rouvrir est refusé (409 PEC_FACTUREE, message à l'écran, cycle inchangé) ; après l'avoir, la réouverture passe")
    void garde_reouverture_d_une_pec_facturee() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());

        kineConnecte();
        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        assertThat(fiche.actionRouvrirPresente()).isTrue();
        fiche.rouvrir();
        fiche.attendreErreur();
        assertThat(fiche.erreur()).contains("facture CNAM").contains("avoir");
        assertThat(PecApi.lire(kine, pec.id()).path("statutCycle").asText()).as("cycle inchangé").isEqualTo("CONFIRMEE");
        ApiClient.Reponse api = PecApi.rouvrir(kine, pec.id());
        assertThat(api.statut()).isEqualTo(409);
        assertThat(api.code()).isEqualTo("PEC_FACTUREE");

        FacturationApi.avoirPecOk(kine, f.path("id").asText(), "ERREUR_PATIENT");
        ApiClient.Reponse apres = PecApi.rouvrir(kine, pec.id());
        assertThat(apres.statut()).as("PEC rouvrable après l'avoir").isEqualTo(200);
    }

    @Test
    @DisplayName("S6b-4 Accord ou fréquence modifiés après la facture : permis ; signaux ACCORD_REDUIT_APRES_FACTURE et SEANCES_NON_FACTUREES dans le panneau, la facture n'est pas modifiée (SQL avant et après)")
    void signaux_apres_facture_sans_toucher_la_facture() {
        PecPrete pec = pecAvecSeances(10, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        List<String> avant = FacturationDb.ligneFacture(id);
        long lignes = FacturationDb.compterLignes(id);

        assertThat(PecApi.accord(kine, pec.id(), "ACCORDEE", 8).statut()).as("réduction permise après facture").isEqualTo(200);
        kineConnecte();
        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(panneau.signalPresent("ACCORD_REDUIT_APRES_FACTURE")).isTrue();
        assertThat(panneau.ouvrirFacturePresent()).isTrue();
        assertThat(FacturationDb.ligneFacture(id)).isEqualTo(avant);
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(lignes);

        // accord relevé, une séance de plus effectuée : elle est facturable et pas sur la facture
        assertThat(PecApi.accord(kine, pec.id(), "ACCORDEE", 12).statut()).isEqualTo(200);
        FacturationApi.seanceEffectuee(kine, pec.patient().id(), jour(10), pec.id(), false);
        panneau.actualiser();
        assertThat(panneau.signalPresent("SEANCES_NON_FACTUREES")).isTrue();
        assertThat(panneau.signalPresent("ACCORD_REDUIT_APRES_FACTURE")).isFalse();
        assertThat(FacturationDb.ligneFacture(id)).as("facture inchangée").isEqualTo(avant);
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(lignes);
        // le POST ne régénère pas : même facture, pas de ligne de plus
        ApiClient.Reponse r = FacturationApi.genererPec(kine, pec.id(), 11, 126_500);
        assertThat(r.statut()).isEqualTo(200);
        assertThat(r.json().path("id").asText()).isEqualTo(id);
        assertThat(FacturationDb.compterLignes(id)).isEqualTo(lignes);
    }

    @Test
    @DisplayName("S6b-D69 Encaissement d'une séance facturée à la CNAM : le dialogue et le détail indiquent « facturée à la CNAM, facture n° ... » avec lien (kiné) ; l'indication disparaît après l'avoir ; la secrétaire la voit SANS lien")
    void d69_encaissement_indique_facture_cnam() {
        PecPrete pec = pecAvecSeances(3, 0);
        String rdv = pec.rdvIds().get(0);
        long avant = essaiAvant();
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdv, 26_500);
        String encId = enc.path("id").asText();
        assertThat(FacturationApi.lireEncaissement(kine, encId).json().path("factureCnam").isNull()).as("pas encore facturée à la CNAM").isTrue();
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        assertThat(f.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));
        assertThat(FacturationApi.lireEncaissement(kine, encId).json().path("factureCnam").path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));

        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage dialogue = agenda.encaisser(rdv).ouvrirEtAttendreResume();
        assertThat(dialogue.factureCnamPresente()).isTrue();
        assertThat(dialogue.factureCnam()).contains("facturée à la CNAM");
        assertThat(norm(dialogue.factureCnam())).contains(numeroEssai(avant + 1));
        assertThat(dialogue.factureCnamLienPresent()).isTrue();
        dialogue.fermer();
        dialogue.attendreFerme();

        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(encId);
        assertThat(detail.factureCnamPresente()).isTrue();
        assertThat(norm(detail.factureCnam())).contains(numeroEssai(avant + 1));
        assertThat(detail.factureCnamLienPresent()).isTrue();

        // secrétaire : l'indication, sans lien vers un écran qu'elle ne peut pas ouvrir
        secretaireConnectee();
        EncaissementDetailPage vueSecretaire = new EncaissementDetailPage(driver).ouvrir(encId);
        assertThat(vueSecretaire.factureCnamPresente()).isTrue();
        assertThat(vueSecretaire.factureCnamLienPresent()).isFalse();

        // après l'avoir, plus d'indication
        FacturationApi.avoirPecOk(kine, f.path("id").asText(), "AUTRE");
        assertThat(FacturationApi.lireEncaissement(kine, encId).json().path("factureCnam").isNull()).isTrue();
        kineConnecte();
        assertThat(new EncaissementDetailPage(driver).ouvrir(encId).factureCnamPresente()).isFalse();
    }
}
