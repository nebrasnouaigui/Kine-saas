package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.CaissePage;
import pages.ShellPage;
import support.AgendaApi;
import support.ApiClient;
import support.Db;
import support.FacturationApi;
import support.FacturationDb;
import support.Lot2E2EBase;

/**
 * S6a T6 : caisse du jour (totaux par mode et général, lignes, annulation en négatif le jour de sa saisie). La démo S6a charge déjà des
 * paiements : tous les contrôles se font par DIFFÉRENCE avec la caisse lue avant, jamais sur une valeur absolue.
 */
class CaisseE2E extends Lot2E2EBase {

    private JsonNode caisse(String date) {
        ApiClient.Reponse r = FacturationApi.caisse(kine, date);
        assertThat(r.statut()).isEqualTo(200);
        return r.json();
    }

    private static long mode(JsonNode caisse, String mode) {
        return caisse.path("totauxParMode").path(mode).asLong();
    }

    @Test
    @DisplayName("S6a-4 / T6 Caisse du jour : totaux par mode (espèces, chèque, virement) et général, une ligne par paiement")
    void totaux_par_mode_et_general() {
        JsonNode avant = caisse(null);
        Creance a = creancePec(0);
        Creance b = creancePec(1);
        String pA = FacturationApi.payerOk(kine, a.id(), 15_000, "ESPECES").path("paiement").path("id").asText();
        String pB1 = FacturationApi.payerOk(kine, b.id(), 6_000, "CHEQUE").path("paiement").path("id").asText();
        String pB2 = FacturationApi.payerOk(kine, b.id(), 4_000, "VIREMENT").path("paiement").path("id").asText();
        long auditAvant = Db.compterAuditAction(cabinetA, "READ_CAISSE");

        JsonNode apres = caisse(null);
        assertThat(mode(apres, "ESPECES") - mode(avant, "ESPECES")).isEqualTo(15_000);
        assertThat(mode(apres, "CHEQUE") - mode(avant, "CHEQUE")).isEqualTo(6_000);
        assertThat(mode(apres, "VIREMENT") - mode(avant, "VIREMENT")).isEqualTo(4_000);
        assertThat(apres.path("totalGeneralMillimes").asLong() - avant.path("totalGeneralMillimes").asLong()).isEqualTo(25_000);

        kineConnecte();
        CaissePage page = new CaissePage(driver).ouvrir();
        assertThat(page.valeurDate()).isEqualTo(AgendaApi.aujourdhui().toString());
        assertThat(norm(page.total("ESPECES"))).isEqualTo(dt(mode(apres, "ESPECES")));
        assertThat(norm(page.total("CHEQUE"))).isEqualTo(dt(mode(apres, "CHEQUE")));
        assertThat(norm(page.total("VIREMENT"))).isEqualTo(dt(mode(apres, "VIREMENT")));
        assertThat(norm(page.totalGeneral())).isEqualTo(dt(apres.path("totalGeneralMillimes").asLong()));
        assertThat(page.ligne(pA)).isTrue();
        assertThat(page.ligne(pB1)).isTrue();
        assertThat(page.ligne(pB2)).isTrue();
        assertThat(page.texteLigne(pA)).contains(a.patient().nom());
        assertThat(norm(page.texteLigne(pB1))).contains("Chèque").contains("6,000DT");
        assertThat(norm(page.texteLigne(pB2))).contains("Virement").contains("4,000DT");
        assertThat(Db.compterAuditAction(cabinetA, "READ_CAISSE")).as("la lecture de la caisse est auditée").isGreaterThan(auditAvant);
    }

    @Test
    @DisplayName("S6a-7 / T6 Une annulation compte en négatif le jour de sa saisie ; le paiement d'un autre jour n'est pas modifié ; autre date exclue")
    void annulation_en_negatif_le_jour_de_sa_saisie() {
        Creance c = creancePec(0);
        JsonNode emis = FacturationApi.payerOk(kine, c.id(), 15_000, "ESPECES");
        String paiementId = emis.path("paiement").path("id").asText();
        LocalDate aujourdhui = AgendaApi.aujourdhui();
        LocalDate hier = aujourdhui.minusDays(1);
        // le paiement est daté d'hier (préparation SQL par le rôle propriétaire : l'application ne rejoue pas le passé)
        FacturationDb.deplacerPaiement(paiementId, hier);
        JsonNode hierAvant = caisse(hier.toString());
        JsonNode auj0 = caisse(null);
        assertThat(hierAvant.toString()).contains(paiementId);
        assertThat(auj0.toString()).as("un paiement d'hier n'est pas dans la caisse d'aujourd'hui").doesNotContain(paiementId);

        JsonNode annul = FacturationApi.annulerPaiementOk(kine, paiementId);
        String idAnnul = annul.path("paiement").path("id").asText();
        JsonNode auj1 = caisse(null);
        assertThat(mode(auj1, "ESPECES") - mode(auj0, "ESPECES")).as("annulation en négatif aujourd'hui").isEqualTo(-15_000);
        assertThat(auj1.path("totalGeneralMillimes").asLong() - auj0.path("totalGeneralMillimes").asLong()).isEqualTo(-15_000);
        JsonNode hierApres = caisse(hier.toString());
        assertThat(hierApres.path("totalGeneralMillimes").asLong()).as("la caisse d'hier n'a pas bougé").isEqualTo(hierAvant.path("totalGeneralMillimes").asLong());
        assertThat(hierApres.toString()).doesNotContain(idAnnul);

        kineConnecte();
        CaissePage page = new CaissePage(driver).ouvrir();
        assertThat(page.ligne(idAnnul)).isTrue();
        assertThat(norm(page.texteLigne(idAnnul))).contains("Annulation").contains("-15,000DT").contains(c.patient().nom());
        assertThat(norm(page.total("ESPECES"))).isEqualTo(dt(mode(auj1, "ESPECES")));
        assertThat(norm(page.totalGeneral())).isEqualTo(dt(auj1.path("totalGeneralMillimes").asLong()));

        page.precedent();
        assertThat(page.valeurDate()).isEqualTo(hier.toString());
        assertThat(page.ligne(paiementId)).as("le paiement initial reste à sa date").isTrue();
        assertThat(page.ligne(idAnnul)).as("l'annulation n'est pas dans la caisse d'hier").isFalse();
        assertThat(norm(page.totalGeneral())).isEqualTo(dt(hierApres.path("totalGeneralMillimes").asLong()));
        page.suivant();
        assertThat(page.valeurDate()).isEqualTo(aujourdhui.toString());
        assertThat(page.ligne(paiementId)).isFalse();
    }

    @Test
    @DisplayName("S6a-4 / T6 Erreurs : date hors 2000..2100 (400 et message à l'écran), sans session 401")
    void date_invalide_et_sans_session() {
        ApiClient.Reponse r = FacturationApi.caisse(kine, "1999-12-31");
        assertThat(r.statut()).isEqualTo(400);
        assertThat(FacturationApi.caisse(kine, "2101-01-01").statut()).isEqualTo(400);
        assertThat(FacturationApi.caisse(kine, "pas-une-date").statut()).isEqualTo(400);
        assertThat(FacturationApi.caisse(kine, "2000-01-01").statut()).as("borne basse incluse").isEqualTo(200);
        assertThat(FacturationApi.caisse(new ApiClient().demarrer(), null).statut()).isEqualTo(401);

        kineConnecte();
        CaissePage page = new CaissePage(driver).ouvrir();
        page.choisirDate(LocalDate.of(1999, 1, 1));
        assertThat(page.dateErreurAffichee()).isTrue();
    }

    @Test
    @DisplayName("S6a-4 / T6 La secrétaire lit la caisse (menu et écran) ; le menu Caisse et Impayés est visible")
    void la_secretaire_lit_la_caisse() {
        Creance c = creancePec(0);
        String paiementId = FacturationApi.payerOk(kine, c.id(), 15_000, "ESPECES").path("paiement").path("id").asText();
        assertThat(FacturationApi.caisse(secretaireApi, null).statut()).isEqualTo(200);

        ShellPage shell = secretaireConnectee();
        assertThat(shell.menuCaissePresent()).isTrue();
        assertThat(shell.menuImpayesPresent()).isTrue();
        CaissePage page = shell.ouvrirCaisse();
        assertThat(page.ligne(paiementId)).isTrue();
        assertThat(page.erreurAffichee()).isFalse();
    }
}
