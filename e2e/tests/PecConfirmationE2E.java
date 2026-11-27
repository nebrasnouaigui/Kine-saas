package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.PecDetailPage;
import pages.PecFormulairePage;
import support.ApiClient;
import support.Config;
import support.Db;
import support.PecApi;
import support.PecE2EBase;

/** S4 : confirmation (validée par le cabinet), PEC incomplète, refusée, réouverture, champs figés, cycle CNAM non posé par S4 (critères 12 et 17). */
class PecConfirmationE2E extends PecE2EBase {

    @Test
    @DisplayName("Critère 12 : confirmer une PEC complète : suivi CONFIRMEE, accord INCHANGÉ (en attente), cycle CNAM jamais DEPOSEE ni REMBOURSEE")
    void critere12_confirmer_sans_accord_recu() {
        Patient p = patientUnique();
        String pecId = pec(p.id(), 10).path("id").asText();
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.cycle()).isEqualTo("Brouillon");
        assertThat(detail.actionConfirmerPresente()).isTrue();
        detail.confirmer().attendreCycle("Confirmée (validée par le cabinet)");
        assertThat(detail.accord()).as("confirmer n'est pas un accord CNAM").isEqualToIgnoringCase("Réponse de la CNAM attendue");
        assertThat(detail.messagePresent()).isTrue();
        assertThat(detail.erreurPresente()).isFalse();
        JsonNode api = PecApi.lire(kine, pecId);
        assertThat(api.path("statutCycle").asText()).isEqualTo("CONFIRMEE");
        assertThat(api.path("statutAccord").asText()).isEqualTo("EN_ATTENTE");
        assertThat(api.path("nbAutorisees").asInt()).isZero();
        assertThat(detail.actionRouvrirPresente()).isTrue();
        assertThat(detail.actionConfirmerPresente()).isFalse();
    }

    @Test
    @DisplayName("Critère 12 (PEC_INCOMPLETE) : confirmation impossible sans n° d'assuré ni tarif : message et champs à compléter ; compléter par le formulaire puis confirmer")
    void critere12_confirmation_impossible_si_champs_manquants() {
        Patient p = patientUnique();
        Map<String, Object> corps = PecApi.corps(p.id(), PecApi.numeroUnique(), 6);
        corps.remove("affiliationRacine");
        corps.remove("affiliationCle");
        corps.remove("tarifCnamMillimes");
        String pecId = PecApi.creer(kine, corps).path("id").asText();

        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        detail.confirmer().attendreErreur();
        assertThat(detail.erreur()).contains("incomplète");
        assertThat(detail.champManquantPresent("affiliationRacine")).isTrue();
        assertThat(detail.champManquantPresent("affiliationCle")).isTrue();
        assertThat(detail.champManquantPresent("tarifCnamMillimes")).isTrue();
        assertThat(detail.champManquantPresent("nbPrescrites")).isFalse();
        assertThat(detail.cycle()).isEqualTo("Brouillon");
        assertThat(PecApi.lire(kine, pecId).path("statutCycle").asText()).isEqualTo("BROUILLON");

        PecFormulairePage form = detail.modifier();
        assertThat(form.titre()).isEqualTo("Modifier la prise en charge");
        form.racine(PecApi.racineUnique()).cle("19").tarifDt("12.5").enregistrer();
        PecDetailPage apres = form.attendreDetail();
        assertThat(apres.tarif()).isEqualTo("12,500 DT");
        apres.confirmer().attendreCycle("Confirmée (validée par le cabinet)");
    }

    @Test
    @DisplayName("Critère 12 (accord refusé) : une PEC REFUSEE n'est pas confirmable (pas de bouton, message) et l'API répond 409 PEC_REFUSEE")
    void critere12_pec_refusee_non_confirmable() {
        Patient p = patientUnique();
        String pecId = pec(p.id(), 8).path("id").asText();
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        detail.ouvrirAccord().choisir("REFUSEE").valider();
        detail.attendreAccord("Accord refusé");
        assertThat(detail.actionConfirmerPresente()).isFalse();
        assertThat(detail.refuseeInfoPresente()).isTrue();
        ApiClient.Reponse r = PecApi.confirmer(kine, pecId);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("PEC_REFUSEE");
        assertThat(PecApi.lire(kine, pecId).path("statutCycle").asText()).isEqualTo("BROUILLON");
    }

    @Test
    @DisplayName("Critère 12 (réouverture) : une PEC confirmée se rouvre (BROUILLON) et l'action est auditée")
    void critere12_reouverture_auditee() {
        Patient p = patientUnique();
        String pecId = pec(p.id(), 10).path("id").asText();
        long avant = Db.compterAuditPatient("UPDATE_PEC", p.id());
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        detail.confirmer().attendreCycle("Confirmée (validée par le cabinet)");
        detail.rouvrir().attendreCycle("Brouillon");
        assertThat(detail.actionConfirmerPresente()).isTrue();
        assertThat(Db.compterAuditPatient("UPDATE_PEC", p.id())).as("confirmation et réouverture auditées").isGreaterThanOrEqualTo(avant + 2);
        // et on peut modifier les champs de nouveau
        PecFormulairePage form = detail.modifier();
        assertThat(form.actif("pec-nbPrescrites")).isTrue();
        assertThat(form.figeeAffichee()).isFalse();
    }

    @Test
    @DisplayName("Critère 12 (champs figés) : après confirmation, prescrites, tarif, n° d'ordre... sont figés (écran et API 409 PEC_FIGEE) ; fréquence, référence et accord restent modifiables")
    void critere12_champs_figes_apres_confirmation() {
        Patient p = patientUnique();
        String pecId = pec(p.id(), 10).path("id").asText();
        PecApi.confirmer(kine, pecId);

        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirModification(pecId);
        assertThat(form.figeeAffichee()).isTrue();
        for (String champ : new String[] {"pec-numeroOrdre", "pec-annee", "pec-nbPrescrites", "pec-tarif", "pec-affiliationRacine", "pec-affiliationCle", "pec-nomAssure", "pec-qualite"}) {
            assertThat(form.actif(champ)).as(champ + " est figé").isFalse();
        }
        assertThat(form.actif("pec-frequence")).isTrue();
        assertThat(form.actif("pec-reference")).isTrue();
        form.frequence(2).reference("ORD-FICTIVE-1").enregistrer();
        PecDetailPage detail = form.attendreDetail();
        assertThat(detail.cycle()).isEqualTo("Confirmée (validée par le cabinet)");
        JsonNode api = PecApi.lire(kine, pecId);
        assertThat(api.path("frequenceParSemaine").asInt()).isEqualTo(2);
        assertThat(api.path("referenceOrdonnance").asText()).isEqualTo("ORD-FICTIVE-1");

        // API : modifier un champ figé est refusé avec la liste des champs
        Map<String, Object> m = PecApi.remplacement(kine, pecId, Map.of("nbPrescrites", 12, "tarifCnamMillimes", 13_000));
        ApiClient.Reponse r = kine.ecrire("PUT", "/api/v1/pec/" + pecId, m);
        assertThat(r.statut()).isEqualTo(409);
        assertThat(r.code()).isEqualTo("PEC_FIGEE");
        assertThat(r.json().path("champsManquants").toString()).contains("nbPrescrites").contains("tarifCnamMillimes");
        assertThat(PecApi.lire(kine, pecId).path("nbPrescrites").asInt()).isEqualTo(10);

        // l'accord reste enregistrable après confirmation
        detail.ouvrirAccord().choisir("ACCORDEE").saisirNombre(10).valider();
        detail.attendreAccord("Accord reçu");
        assertThat(detail.cycle()).isEqualTo("Confirmée (validée par le cabinet)");
        assertThat(detail.autorisees()).isEqualTo("10");
    }

    @Test
    @DisplayName("Critère 17 : DEPOSEE et REMBOURSEE ne sont pas posés par S4 : aucune action à l'écran, l'API ignore ou refuse toute tentative")
    void critere17_deposee_remboursee_impossibles_depuis_s4() {
        Patient p = patientUnique();
        String pecId = pec(p.id(), 10).path("id").asText();
        PecApi.confirmer(kine, pecId);
        long version = PecApi.lire(kine, pecId).path("version").asLong();

        for (String cible : new String[] {"DEPOSEE", "REMBOURSEE"}) {
            Map<String, Object> m = PecApi.remplacement(kine, pecId, Map.of("statutCycle", cible));
            ApiClient.Reponse put = kine.ecrire("PUT", "/api/v1/pec/" + pecId, m);
            assertThat(put.statut()).as("PUT statutCycle=" + cible).isIn(200, 400, 409);
            assertThat(PecApi.lire(kine, pecId).path("statutCycle").asText()).as("après tentative " + cible).isEqualTo("CONFIRMEE");
            ApiClient.Reponse post = kine.ecrire("POST", "/api/v1/pec/" + pecId + "/" + cible.toLowerCase(), Map.of("version", version));
            assertThat(post.statut()).as("aucun endpoint de dépôt").isIn(404, 405);
        }
        kineConnecte();
        PecDetailPage detail = new PecDetailPage(driver).ouvrir(pecId);
        assertThat(detail.cycle()).isEqualTo("Confirmée (validée par le cabinet)");
        assertThat(detail.cycle()).doesNotContain("Déposée").doesNotContain("Remboursée");
        assertThat(Db.compterAuditPatient("UPDATE_PEC", p.id())).isGreaterThanOrEqualTo(1);
        assertThat(Config.KINE_A).isNotBlank();
    }
}
