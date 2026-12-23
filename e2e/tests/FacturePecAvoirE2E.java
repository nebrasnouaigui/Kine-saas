package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.AvoirDialogPage;
import pages.FacturationPecPage;
import pages.FacturePecPage;
import support.ApiClient;
import support.FacturationApi;
import support.FacturationDb;
import support.FacturePecE2EBase;

/** S6b lot 2 (T5, critère 4) : annulation d'une facture CNAM par un avoir (montants opposés, numéro conservé, séances libérées) puis nouvelle facture. */
class FacturePecAvoirE2E extends FacturePecE2EBase {

    @Test
    @DisplayName("S6b-4 Avoir par l'écran : motif obligatoire, avoir au propre numéro (montants opposés), facture d'origine ANNULEE avec filigrane et numéro conservé, séances libérées ; nouvelle facture avec un NOUVEAU numéro, suite sans trou")
    void s6b4_avoir_puis_nouvelle_facture_nouveau_numero() {
        PecPrete pec = pecAvecSeances(10, 0);
        long avant = essaiAvant();
        JsonNode origine = FacturationApi.genererPecOk(kine, pec.id());
        String origineId = origine.path("id").asText();
        assertThat(origine.path("numeroAffiche").asText()).isEqualTo(numeroEssai(avant + 1));

        kineConnecte();
        FacturePecPage page = new FacturePecPage(driver).ouvrir(origineId);
        assertThat(page.avoirPresent()).isTrue();
        assertThat(page.filigraneAnnuleePresent()).isFalse();
        AvoirDialogPage dialogue = page.annulerParAvoir();
        assertThat(dialogue.titre()).isEqualTo("Annuler la facture par un avoir");
        assertThat(norm(dialogue.numero())).contains(numeroEssai(avant + 1));
        for (String m : List.of("ERREUR_MONTANT", "ERREUR_PATIENT", "SEANCE_NON_REALISEE", "REGULARISATION_CNAM", "AUTRE")) assertThat(dialogue.motifPresent(m)).as(m).isTrue();
        dialogue.confirmer();
        dialogue.attendreMotifErreur();
        assertThat(FacturationDb.compterFacturesPec(pec.id())).as("sans motif : aucun avoir").isEqualTo(1);
        dialogue.choisirMotif("ERREUR_MONTANT").confirmer();
        dialogue.attendreFerme();
        page.attendreCharge();
        attente().until(d -> !factureIdDeLUrl().equals(origineId));
        String avoirId = factureIdDeLUrl();

        // l'avoir : propre numéro, montants opposés, motif, lien vers l'origine, aucune ligne
        assertThat(page.type()).isEqualTo("Avoir CNAM");
        assertThat(norm(page.numero())).contains(numeroEssai(avant + 2));
        assertThat(normMontant(page.ttc())).isEqualTo("-115,000DT");
        assertThat(normMontant(page.ht())).isEqualTo("-107,477DT");
        assertThat(normMontant(page.tva())).isEqualTo("-7,523DT");
        assertThat(page.motifAvoirPresent()).isTrue();
        assertThat(page.motifAvoir()).containsIgnoringCase("montant");
        assertThat(page.origineLienPresent()).isTrue();
        assertThat(page.sansLignePresent()).isTrue();
        assertThat(page.lignes()).isEmpty();
        assertThat(page.avoirPresent()).as("pas d'avoir sur un avoir").isFalse();
        assertThat(page.filigraneEssaiPresent()).isTrue();

        // SQL : origine ANNULEE, numéro conservé, avoir lié ; lignes libérées
        List<String> o = FacturationDb.ligneFacture(origineId);
        assertThat(o.get(2)).isEqualTo("ANNULEE");
        assertThat(o.get(7)).isEqualTo(String.valueOf(avant + 1));
        List<String> a = FacturationDb.ligneFacture(avoirId);
        assertThat(a.subList(0, 9)).containsExactly("AVOIR", "true", "EMISE", "-115000", "-107477", "-7523", "700", String.valueOf(avant + 2), String.valueOf(anneeCourante()));
        assertThat(a.get(9)).isEqualTo(origineId);
        assertThat(a.get(10)).isEqualTo("ERREUR_MONTANT");
        assertThat(FacturationDb.compterLignesLiberees(origineId)).isEqualTo(10);

        // l'origine : filigrane Annulée, numéro conservé, pas d'avoir, proposition de nouvelle facture
        FacturePecPage origineVue = page.suivreOrigine();
        assertThat(factureIdDeLUrl()).isEqualTo(origineId);
        assertThat(origineVue.filigraneAnnuleePresent()).isTrue();
        assertThat(origineVue.filigraneAnnulee()).containsIgnoringCase("annulée");
        assertThat(norm(origineVue.numero())).contains(numeroEssai(avant + 1));
        assertThat(origineVue.avoirPresent()).isFalse();
        assertThat(origineVue.nouvellePresente()).isTrue();
        assertThat(origineVue.lignes()).as("la facture annulée reste lisible, ses lignes aussi").hasSize(10);

        // nouvelle facture : mêmes séances, NOUVEAU numéro
        FacturationPecPage panneau = origineVue.nouvelleFacture();
        assertThat(panneau.ouvrirFacturePresent()).as("plus de facture active").isFalse();
        assertThat(panneau.facturables()).hasSize(10);
        FacturePecPage nouvelle = panneau.generer().confirmer();
        assertThat(norm(nouvelle.numero())).contains(numeroEssai(avant + 3));
        assertThat(nouvelle.lignes()).hasSize(10);
        assertThat(norm(nouvelle.ttc())).isEqualTo("115,000DT");
        assertThat(nouvelle.filigraneAnnuleePresent()).isFalse();
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(3);
        assertThat(FacturationDb.compter("select count(*) from facture_seance where patient_id = ?::uuid and not liberee", pec.patient().id().toString())).isEqualTo(10);

        List<Integer> numeros = FacturationDb.numeros(cabinetA, true, anneeCourante());
        for (int i = 0; i < numeros.size(); i++) assertThat(numeros.get(i)).as("suite sans trou").isEqualTo(i + 1);
        assertThat(essaiAvant()).isEqualTo(avant + 3);
    }

    @Test
    @DisplayName("S6b-4 Erreurs : deuxième avoir ou avoir d'un avoir = 409 FACTURE_DEJA_ANNULEE sans rien écrire ; avoir par la route des factures de séance = 404 ; motif inconnu = 400")
    void s6b4_double_avoir_et_routes_croisees() {
        PecPrete pec = pecAvecSeances(5, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        ApiClient.Reponse mauvaisMotif = FacturationApi.avoirPec(kine, id, "MOTIF_INVENTE");
        assertThat(mauvaisMotif.statut()).isEqualTo(400);
        assertThat(FacturationApi.avoir(kine, id, "AUTRE").statut()).as("route des factures de séance").isEqualTo(404);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);

        JsonNode avoir = FacturationApi.avoirPecOk(kine, id, "AUTRE");
        long compteur = essaiAvant();
        ApiClient.Reponse deuxieme = FacturationApi.avoirPec(kine, id, "AUTRE");
        assertThat(deuxieme.statut()).isEqualTo(409);
        assertThat(deuxieme.code()).isEqualTo("FACTURE_DEJA_ANNULEE");
        ApiClient.Reponse surAvoir = FacturationApi.avoirPec(kine, avoir.path("id").asText(), "AUTRE");
        assertThat(surAvoir.statut()).isEqualTo(409);
        assertThat(surAvoir.code()).isEqualTo("FACTURE_DEJA_ANNULEE");
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(2);
        assertThat(essaiAvant()).as("aucun numéro consommé par les refus").isEqualTo(compteur);

        JsonNode lu = FacturationApi.lireFacturePec(kine, avoir.path("id").asText()).json();
        assertThat(lu.path("lignes")).isEmpty();
        assertThat(lu.path("factureOrigineNumeroAffiche").asText()).isEqualTo(f.path("numeroAffiche").asText());
        assertThat(lu.path("totalTtcMillimes").asLong()).isEqualTo(-f.path("totalTtcMillimes").asLong());
    }

    @Test
    @DisplayName("S6b-4 Secrétaire : pas de bouton d'avoir (ni d'accès à la facture CNAM) et l'API d'avoir répond 403 ; rien n'est écrit")
    void s6b4_secretaire_sans_avoir() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String id = f.path("id").asText();
        ApiClient.Reponse r = FacturationApi.avoirPec(secretaireApi, id, "AUTRE");
        assertThat(r.statut()).isEqualTo(403);
        assertThat(FacturationDb.compterFacturesPec(pec.id())).isEqualTo(1);
        assertThat(FacturationDb.ligneFacture(id).get(2)).isEqualTo("EMISE");

        secretaireConnectee();
        FacturePecPage page = new FacturePecPage(driver);
        page.ouvrirUrl("/factures-pec/" + id);
        page.attendreErreur();
        assertThat(page.avoirPresent()).isFalse();
        assertThat(page.documentAffiche()).as("la secrétaire n'a pas accès au document").isFalse();
    }
}
