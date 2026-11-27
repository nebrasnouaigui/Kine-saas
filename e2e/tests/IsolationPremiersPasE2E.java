package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.WebDriver;
import pages.ChecklistPage;
import support.AgendaApi;
import support.ApiClient;
import support.E2EBase;
import support.Fixtures;

/**
 * S-UI-4a, séparation entre cabinets : la progression (patients, séries du cabinet) et le masquage (par utilisateur) ne sont JAMAIS croisés entre deux
 * cabinets neufs X et Y, ni avec le cabinet de démonstration A ; dans un même cabinet, le masquage reste propre à chaque utilisateur.
 */
class IsolationPremiersPasE2E extends E2EBase {

    private static List<String> faites(ApiClient api) {
        var etapes = api.get("/api/v1/moi/premiers-pas").json().path("etapes");
        List<String> codes = new java.util.ArrayList<>();
        etapes.forEach(e -> {
            if (e.path("fait").asBoolean()) codes.add(e.path("code").asText());
        });
        return codes;
    }

    @Test
    @DisplayName("Isolation : le patient et la série du cabinet X n'avancent pas la checklist du cabinet Y ; le masquage de X ne masque pas Y (écran et API)")
    void progression_et_masquage_jamais_croises_entre_cabinets() {
        Fixtures.CabinetNeuf x = Fixtures.creerCabinetNeuf("Cabinet X Premiers Pas Fictif");
        Fixtures.CabinetNeuf y = Fixtures.creerCabinetNeuf("Cabinet Y Premiers Pas Fictif");
        ApiClient kineX = x.kine();
        ApiClient kineY = y.kine();

        // X avance : un patient et une série (étapes 2 et 3)
        UUID patient = UUID.fromString(Fixtures.creerPatient(kineX, Fixtures.nomUnique(), "Isole").path("id").asText());
        AgendaApi.creerSerie(kineX, AgendaApi.serie(patient, 2, List.of(DayOfWeek.MONDAY), LocalTime.of(10, 0), 30, AgendaApi.lundiDans(2)));
        assertThat(faites(kineX)).containsExactlyInAnyOrder("PREMIER_PATIENT", "PREMIERE_PLANIFICATION");
        assertThat(faites(kineY)).as("API de Y : rien de fait malgré les données de X").isEmpty();
        assertThat(kineY.get("/api/v1/moi/premiers-pas").json().path("faites").asInt()).isZero();

        // à l'écran : deux navigateurs, X puis Y
        WebDriver navY = nouveauNavigateur();
        ChecklistPage listeX = PremiersPasE2E.accueil(driver, x.email(), x.mdp()).attendreAffichee();
        ChecklistPage listeY = PremiersPasE2E.accueil(navY, y.email(), y.mdp()).attendreAffichee();
        assertThat(listeX.progression()).isEqualTo("2 sur 5");
        assertThat(listeY.progression()).as("Y ne voit pas la progression de X").isEqualTo("0 sur 5");
        assertThat(listeY.etapeFaite("PREMIER_PATIENT")).isFalse();
        assertThat(listeY.etapeFaite("PREMIERE_PLANIFICATION")).isFalse();
        assertThat(listeX.etapeFaite("PREMIER_PATIENT")).isTrue();

        // X masque : Y reste affichée (écran, rechargement, API)
        listeX.masquer();
        assertThat(PremiersPasE2E.masquee(kineX)).isTrue();
        assertThat(PremiersPasE2E.masquee(kineY)).as("le masquage de X n'atteint pas Y").isFalse();
        navY.navigate().refresh();
        listeY.attendreAffichee();
        assertThat(listeY.progression()).isEqualTo("0 sur 5");

        // et inversement : Y masque, X réaffiche par « Aide » sans toucher Y
        listeY.masquer();
        listeX.aideBureau();
        listeX.attendreAffichee();
        assertThat(PremiersPasE2E.masquee(kineX)).isFalse();
        assertThat(PremiersPasE2E.masquee(kineY)).as("« Aide » de X ne réaffiche pas Y").isTrue();
        navY.navigate().refresh();
        new pages.ShellPage(navY).attendreCharge();
        listeY.attendreLectureTerminee();
        assertThat(listeY.affichee()).isFalse();
    }

    @Test
    @DisplayName("Isolation : un cabinet neuf ne reprend rien du cabinet de démonstration A (patients, agenda) ; le masquage est propre à chaque utilisateur du même cabinet")
    void cabinet_neuf_independant_de_a_et_masquage_par_utilisateur() {
        Fixtures.CabinetNeuf x = Fixtures.creerCabinetNeuf("Cabinet Z Premiers Pas Fictif");
        ApiClient kineX = x.kine();
        Fixtures.Secretaire secretaire = Fixtures.creerSecretaireActive(kineX);
        ApiClient secX = new ApiClient().connecte(secretaire.email(), secretaire.mdp());
        ApiClient kineA = Fixtures.kineA();

        // le cabinet de démonstration (patients, séries) n'influence pas X ; X n'influence pas A
        assertThat(faites(kineX)).isEmpty();
        assertThat(faites(kineA)).as("A (démo) a des patients et des séries").contains("PREMIER_PATIENT", "PREMIERE_PLANIFICATION");
        int avantA = kineA.get("/api/v1/moi/premiers-pas").json().path("faites").asInt();
        Fixtures.creerPatient(kineX, Fixtures.nomUnique(), "Zed");
        assertThat(kineA.get("/api/v1/moi/premiers-pas").json().path("faites").asInt()).as("un patient de X ne change pas A").isEqualTo(avantA);

        // même cabinet : la progression est commune (1 patient), le masquage est personnel
        assertThat(faites(secX)).containsExactly("PREMIER_PATIENT");
        secX.ecrire("PUT", "/api/v1/moi/premiers-pas/masquage", java.util.Map.of("masquee", true));
        assertThat(PremiersPasE2E.masquee(secX)).isTrue();
        assertThat(PremiersPasE2E.masquee(kineX)).as("la secrétaire n'a pas masqué la liste du kiné").isFalse();
    }
}
