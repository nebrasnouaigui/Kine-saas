package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ConnexionPage;
import pages.PatientDetailPage;
import pages.PatientFormulairePage;
import pages.PatientsListePage;
import support.ApiClient;
import support.Config;
import support.E2EBase;
import support.Fixtures;

/**
 * S2, séparation entre cabinets : le kiné de B (patients B01 à B03) ne voit jamais les patients du cabinet A (P01 à P20),
 * et réciproquement. B01 a le même nom et la même pièce que P08 pour prouver l'absence de fuite et de faux doublon.
 */
class IsolationPatientsE2E extends E2EBase {

    private void connecterKineB() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
    }

    @Test
    @DisplayName("Isolation : le kiné de B ouvre /patients/<id d'un patient de A> et obtient « introuvable », identique à un identifiant inexistant")
    void kine_de_b_ouvre_un_patient_de_a_introuvable() {
        connecterKineB();
        PatientDetailPage deA = new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("P01"));
        assertThat(deA.introuvableAffiche()).isTrue();
        assertThat(deA.ficheAffichee()).isFalse();
        String messageA = deA.messageIntrouvable();
        assertThat(deA.boutonModifierPresent()).isFalse();
        // rien de A n'a fuité dans la page
        assertThat(driver.getPageSource()).doesNotContain("Fictif").doesNotContain("Amel").doesNotContain("00000001").doesNotContain("99000001");

        PatientDetailPage inexistant = new PatientDetailPage(driver).ouvrir(UUID.randomUUID());
        assertThat(inexistant.introuvableAffiche()).isTrue();
        assertThat(inexistant.messageIntrouvable()).as("même message que pour un identifiant inexistant").isEqualTo(messageA);

        // la modification d'un patient de A par URL est aussi introuvable
        new PatientDetailPage(driver).ouvrirUrl("/patients/" + Fixtures.idDemo("P01") + "/modifier");
        attente().until(d -> new PatientDetailPage(driver).introuvableAffiche() || !driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='formulaire-erreur-chargement']")).isEmpty());
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector("[data-testid='patient-form']"))).isEmpty();
    }

    @Test
    @DisplayName("Isolation : la liste et la recherche du kiné de B ne contiennent que des patients de B, même pour un nom commun aux deux cabinets")
    void recherche_ne_traverse_pas_les_cabinets() {
        connecterKineB();
        PatientsListePage liste = new PatientsListePage(driver).ouvrir();
        assertThat(liste.noms()).contains("Ben Salah Exemple", "Factice Wafa", "Simulé Yassine")
                .doesNotContain("Fictif Amel", "Imaginaire Sami", "Témoin Salma");
        // « Ben Salah » existe dans les deux cabinets (P08 et B01) : B ne voit que B01
        liste.rechercher("ben sal").attendreNombreLignes(1);
        assertThat(liste.contient("Ben Salah Exemple")).isTrue();
        liste.ouvrirFiche(Fixtures.idDemo("B01"));
        // un nom propre à A n'a aucun résultat
        liste = new PatientsListePage(driver).ouvrir().rechercher("Imaginaire").attendreNombreLignes(0);
        assertThat(liste.messageVideAffiche()).isTrue();
        liste.rechercher("00 000 001").attendreNombreLignes(0); // téléphone de P01
        liste.rechercher("Fictif").attendreNombreLignes(0);
    }

    @Test
    @DisplayName("Isolation : le kiné de A ne voit pas les patients de B (Factice, Wafa)")
    void cabinet_a_ne_voit_pas_b() {
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        PatientsListePage liste = new PatientsListePage(driver).ouvrir().rechercher("Factice").attendreNombreLignes(0);
        assertThat(liste.messageVideAffiche()).isTrue();
        assertThat(new PatientDetailPage(driver).ouvrir(Fixtures.idDemo("B02")).introuvableAffiche()).isTrue();
    }

    @Test
    @DisplayName("Isolation : la même pièce (CIN 00000008 pour P08 et B01) ne déclenche aucun avertissement de doublon entre cabinets")
    void meme_piece_dans_deux_cabinets_pas_de_doublon() {
        // une pièce neuve est d'abord créée dans A (par l'API), puis saisie à l'identique par le kiné de B (par l'écran) : rejouable sur la même base
        String piece = Fixtures.pieceUnique();
        ApiClient.Reponse chezA = Fixtures.kineA().ecrire("POST", "/api/v1/patients",
                Map.of("nom", Fixtures.nomUnique(), "prenom", "ChezA", "telephone", "00 000 881", "typePiece", "CIN", "numeroPiece", piece));
        assertThat(chezA.statut()).isEqualTo(201);
        connecterKineB();
        PatientDetailPage cree = new PatientFormulairePage(driver).ouvrirCreation().nom(Fixtures.nomUnique()).prenom("CabinetB")
                .telephone("00 000 880").typePiece("CIN").numeroPiece(piece).enregistrerEtAttendreFiche();
        assertThat(cree.ficheAffichee()).as("créée directement, sans dialogue de doublon").isTrue();
        assertThat(cree.piece()).contains(piece);
    }

    @Test
    @DisplayName("Isolation (API) : lecture, modification, consentement et recherche par pièce d'un patient de A par le kiné de B donnent 404 / aucun résultat, comme pour un identifiant inexistant")
    void api_kine_de_b_sur_patients_de_a() {
        ApiClient kineB = Fixtures.kineB();
        UUID p01 = Fixtures.idDemo("P01");
        UUID inconnu = UUID.randomUUID();

        ApiClient.Reponse lecture = kineB.get("/api/v1/patients/" + p01);
        ApiClient.Reponse lectureInconnu = kineB.get("/api/v1/patients/" + inconnu);
        assertThat(lecture.statut()).isEqualTo(404);
        assertThat(lecture.code()).isEqualTo(lectureInconnu.code()).isEqualTo("RESSOURCE_INTROUVABLE");
        assertThat(lecture.corps()).doesNotContain("Fictif").doesNotContain("Amel");

        Map<String, Object> corps = Map.of("nom", "Pirate", "prenom", "B", "telephone", "00 000 000", "version", 0);
        assertThat(kineB.ecrire("PUT", "/api/v1/patients/" + p01, corps).statut()).isEqualTo(404);
        assertThat(kineB.ecrire("POST", "/api/v1/patients/" + p01 + "/consentements", Map.of("versionTexte", "2026-11-BROUILLON")).statut()).isEqualTo(404);
        assertThat(kineB.ecrire("DELETE", "/api/v1/patients/" + p01 + "/consentements/courant", Map.of()).statut()).isEqualTo(404);

        // recherche par pièce : « 00000008 » est à la fois dans A (P08) et B (B01) : chacun ne voit que le sien
        ApiClient kineA = Fixtures.kineA();
        var chezB = kineB.get("/api/v1/patients?typePiece=CIN&numeroPiece=00000008").json();
        var chezA = kineA.get("/api/v1/patients?typePiece=CIN&numeroPiece=00000008").json();
        assertThat(chezB.path("totalElements").asLong()).isEqualTo(1);
        assertThat(chezA.path("totalElements").asLong()).isEqualTo(1);
        assertThat(chezB.path("content").get(0).path("id").asText()).isEqualTo(Fixtures.idDemo("B01").toString());
        assertThat(chezA.path("content").get(0).path("id").asText()).isEqualTo(Fixtures.idDemo("P08").toString());
        // pièce propre à A : aucun résultat chez B
        assertThat(kineB.get("/api/v1/patients?typePiece=CIN&numeroPiece=00000004").json().path("totalElements").asLong()).isZero();
        assertThat(kineB.get("/api/v1/patients?numeroAffiliation=99000001").json().path("totalElements").asLong()).isZero();
        // et A n'a rien non plus de B (B02 : pièce 00000102)
        assertThat(kineA.get("/api/v1/patients?typePiece=CIN&numeroPiece=00000102").json().path("totalElements").asLong()).isZero();
    }
}
