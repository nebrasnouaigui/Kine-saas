package tests;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ChecklistPage;
import pages.ConnexionPage;
import pages.ShellPage;
import support.ApiClient;
import support.E2EBase;
import support.Fixtures;

/**
 * S-UI-4a (U4a.2 à U4a.4), fenêtre de bureau 1400 x 1000 : checklist « premiers pas » sur l'accueil d'un cabinet VIERGE (créé par l'onboarding du jar),
 * lue du serveur : « 0 sur 5 », ajout d'un patient puis « 1 sur 5 », « Masquer », rechargement (reste masquée), « Aide » la réaffiche ; secrétaire :
 * 4 étapes, tarif sans lien (« Demandez au kiné »). Cas d'erreur : 401, CSRF absent, corps non booléen, échec du masquage à l'écran.
 * Le mobile (390 x 844) est dans PremiersPasMobileE2E, la séparation des cabinets dans IsolationPremiersPasE2E.
 */
class PremiersPasE2E extends E2EBase {
    static final List<String> CINQ = List.of("TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIERE_PEC", "PREMIER_ENCAISSEMENT");
    static final List<String> QUATRE = List.of("TARIF_DUREE", "PREMIER_PATIENT", "PREMIERE_PLANIFICATION", "PREMIER_ENCAISSEMENT");

    /** Connexion puis accueil (la page d'arrivée est l'agenda depuis S3). */
    static ChecklistPage accueil(org.openqa.selenium.WebDriver d, String email, String mdp) {
        ShellPage shell = new ConnexionPage(d).ouvrir().seConnecter(email, mdp);
        shell.ouvrirAccueil();
        return new ChecklistPage(d);
    }

    static boolean masquee(ApiClient api) {
        return api.get("/api/v1/moi/premiers-pas").json().path("masquee").asBoolean();
    }

    @Test
    @DisplayName("U4a.2/U4a.4 kiné, cabinet neuf : 0 sur 5, ajout d'un patient puis 1 sur 5, Masquer, rechargement (reste masquée), « Aide » la réaffiche")
    void kine_cabinet_neuf_parcours_complet() {
        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Premiers Pas Fictif");
        ChecklistPage liste = accueil(driver, cabinet.email(), cabinet.mdp()).attendreAffichee();

        assertThat(liste.progression()).isEqualTo("0 sur 5");
        assertThat(liste.barre()).isEqualTo("0/5");
        assertThat(liste.codesEtapes()).as("ordre fixe du serveur").containsExactlyElementsOf(CINQ);
        for (String code : CINQ) {
            assertThat(liste.etapeFaite(code)).as("étape " + code + " non faite").isFalse();
            assertThat(liste.lienPresent(code)).as("le kiné a un lien pour " + code).isTrue();
        }
        assertThat(liste.hrefLien("TARIF_DUREE")).endsWith("/parametres");
        assertThat(liste.hrefLien("PREMIER_PATIENT")).endsWith("/patients/nouveau");

        // le lien mène à l'écran de l'étape
        liste.ouvrirLien("PREMIER_PATIENT");
        attente().until(d -> liste.chemin().equals("/patients/nouveau"));

        // ajout d'un patient (préparation par l'API du cabinet neuf) puis retour à l'accueil : 1 sur 5
        Fixtures.creerPatient(cabinet.kine(), Fixtures.nomUnique(), "Premier");
        new ShellPage(driver).ouvrirAccueil();
        liste.attendreAffichee();
        attente().until(d -> liste.progression().equals("1 sur 5"));
        assertThat(liste.barre()).isEqualTo("1/5");
        assertThat(liste.etapeFaite("PREMIER_PATIENT")).isTrue();
        assertThat(liste.texteEtape("PREMIER_PATIENT")).contains("Fait");
        assertThat(liste.lienPresent("PREMIER_PATIENT")).as("étape faite : plus de lien").isFalse();
        assertThat(liste.etapeFaite("TARIF_DUREE")).isFalse();

        // masquer, puis rechargement : reste masquée (enregistré côté serveur)
        liste.masquer();
        assertThat(masquee(cabinet.kine())).isTrue();
        driver.navigate().refresh();
        new ShellPage(driver).attendreCharge();
        liste.attendreLectureTerminee();
        assertThat(liste.affichee()).as("checklist masquée après rechargement").isFalse();

        // « Aide » la réaffiche, avec la progression conservée
        liste.aideBureau();
        liste.attendreAffichee();
        assertThat(liste.chemin()).isEqualTo("/accueil");
        assertThat(liste.progression()).isEqualTo("1 sur 5");
        assertThat(masquee(cabinet.kine())).isFalse();
    }

    @Test
    @DisplayName("U4a.3 secrétaire, cabinet neuf : 4 étapes sans PEC, tarif sans lien (« Demandez au kiné... »), les autres étapes avec lien")
    void secretaire_quatre_etapes_tarif_sans_lien() {
        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Secretaire Fictif");
        Fixtures.Secretaire sec = Fixtures.creerSecretaireActive(cabinet.kine());
        ChecklistPage liste = accueil(driver, sec.email(), sec.mdp()).attendreAffichee();

        assertThat(liste.progression()).isEqualTo("0 sur 4");
        assertThat(liste.codesEtapes()).containsExactlyElementsOf(QUATRE);
        assertThat(liste.lienPresent("TARIF_DUREE")).as("aucun lien vers les paramètres").isFalse();
        assertThat(liste.demande("TARIF_DUREE")).isEqualTo("Demandez au kiné de renseigner le tarif par défaut dans les paramètres");
        assertThat(driver.findElements(org.openqa.selenium.By.cssSelector(
                "[data-testid='checklist-etape-TARIF_DUREE'] a, [data-testid='checklist-etape-TARIF_DUREE'] button")))
                .as("ni lien ni bouton sur l'étape bloquée").isEmpty();
        assertThat(liste.lienPresent("PREMIER_PATIENT")).isTrue();
        assertThat(liste.lienPresent("PREMIERE_PLANIFICATION")).isTrue();

        // le même cabinet vu par le kiné : 5 étapes ; le masquage de la secrétaire ne masque pas celui du kiné
        var vueKine = cabinet.kine().get("/api/v1/moi/premiers-pas").json();
        assertThat(vueKine.path("total").asInt()).isEqualTo(5);
        liste.masquer();
        assertThat(masquee(cabinet.kine())).as("masquage propre à la secrétaire").isFalse();
    }

    @Test
    @DisplayName("Contrat, erreurs : sans session 401 ; PUT sans jeton CSRF 403 ; corps non booléen ou absent 400 ; masquage idempotent")
    void erreurs_et_idempotence_de_l_api() {
        assertThat(new ApiClient().demarrer().get("/api/v1/moi/premiers-pas").statut()).as("GET sans session").isEqualTo(401);
        assertThat(new ApiClient().demarrer().ecrire("PUT", "/api/v1/moi/premiers-pas/masquage", Map.of("masquee", true)).statut())
                .as("PUT sans session").isEqualTo(401);

        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Contrat Fictif");
        ApiClient kine = cabinet.kine();
        String masquage = "/api/v1/moi/premiers-pas/masquage";
        assertThat(kine.ecrireSansCsrf("PUT", masquage, Map.of("masquee", true)).statut()).as("sans CSRF").isEqualTo(403);
        assertThat(masquee(kine)).as("le refus n'a rien écrit").isFalse();
        assertThat(kine.ecrire("PUT", masquage, Map.of("masquee", "oui")).statut()).as("chaîne").isEqualTo(400);
        assertThat(kine.ecrire("PUT", masquage, Map.of()).statut()).as("corps vide").isEqualTo(400);
        // NB : le back accepte aussi 1, 2 et "true" (coercition permissive de Jackson) : observation consignée dans la recette, non figée par un test.
        assertThat(masquee(kine)).as("les 400 n'ont rien écrit").isFalse();

        assertThat(kine.ecrire("PUT", masquage, Map.of("masquee", true)).statut()).isEqualTo(200);
        assertThat(kine.ecrire("PUT", masquage, Map.of("masquee", true)).statut()).as("masquer deux fois").isEqualTo(200);
        assertThat(masquee(kine)).isTrue();
        assertThat(kine.ecrire("PUT", masquage, Map.of("masquee", false)).statut()).isEqualTo(200);
        assertThat(kine.ecrire("PUT", masquage, Map.of("masquee", false)).statut()).as("réafficher deux fois").isEqualTo(200);
        assertThat(masquee(kine)).isFalse();
    }

    @Test
    @DisplayName("U4a.4 erreur à l'écran : un masquage refusé (jeton CSRF perdu, 403) laisse la checklist et dit « Impossible d'enregistrer » ; le suivant réussit")
    void masquage_refuse_la_checklist_reste_puis_reussit() {
        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Echec Fictif");
        ChecklistPage liste = accueil(driver, cabinet.email(), cabinet.mdp()).attendreAffichee();

        driver.manage().deleteCookieNamed("XSRF-TOKEN");
        liste.cliquerMasquerSansAttendre();
        assertThat(liste.messageErreur()).isEqualTo("Impossible d'enregistrer. Réessayez.");
        assertThat(liste.affichee()).as("la checklist reste affichée").isTrue();
        assertThat(masquee(cabinet.kine())).as("rien n'a été enregistré").isFalse();

        liste.masquer(); // le serveur a reposé le jeton (réponse 403) : le second essai passe
        assertThat(masquee(cabinet.kine())).isTrue();
    }
}
