package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import pages.AccesRefusePage;
import pages.ConnexionPage;
import pages.PatientDetailPage;
import pages.PatientsListePage;
import pages.PecAgendaPage;
import support.AgendaApi;
import support.Config;
import support.FacturationApi;
import support.FacturePecE2EBase;

/**
 * S-UI-3a et S-UI-2 à 390 x 844 (téléphone) : agenda vue Jour avec UNE action principale, message de déblocage d'une séance facturée (kiné et secrétaire),
 * page « Accès réservé », fiche et liste des patients en « Prénom Nom », état vide de l'agenda, séparation des cabinets en cartes.
 * Hérite des fixtures de facturation (nettoyage) : l'émulation du téléphone est donc posée ici (même commande que {@code MobileE2EBase}).
 */
class AgendaFicheMobileE2E extends FacturePecE2EBase {

    @BeforeEach
    void emulerTelephone() {
        ((ChromeDriver) driver).executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of("width", 390, "height", 844, "deviceScaleFactor", 2, "mobile", true));
    }

    private boolean aucunDefilementHorizontal() {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("return document.documentElement.scrollWidth <= window.innerWidth"));
    }

    /** Amène l'élément au centre de l'écran : la barre basse fixe recouvre sinon le bas de page (piège des e2e mobiles). */
    private void centrer(String testid) {
        WebElement e = attente().until(d -> d.findElement(By.cssSelector("[data-testid='" + testid + "']")));
        ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    private By dansCarte(String rdvId, String testid) {
        return By.cssSelector("[data-testid='rdv-" + rdvId + "'] [data-testid='" + testid + "']");
    }

    /** Boutons d'une carte qui ne sont PAS sous « Autres actions » : l'action principale. */
    @SuppressWarnings("unchecked")
    private List<String> boutonsPrincipaux(String rdvId) {
        return (List<String>) ((JavascriptExecutor) driver).executeScript(
                "const c = document.querySelector(\"[data-testid='rdv-\" + arguments[0] + \"']\");"
                        + "return Array.from(c.querySelectorAll('button[data-testid]')).filter(b => !b.closest(\"[data-testid='autres-actions']\")).map(b => b.getAttribute('data-testid'));",
                rdvId);
    }

    // ------------------------------------------------------------------ U2.1, U2.2, U2.3, U2.4

    @Test
    @DisplayName("S-UI-2 U2.1 U2.2 U2.4 à 390 px : l'agenda s'ouvre en vue Jour, la carte d'une séance prévue n'a qu'UNE action principale (Marquer comme faite), les autres sont repliées sous « Autres actions », la carte tient en 220 px, sans défilement horizontal")
    void agenda_vue_jour_une_seule_action_principale() {
        Patient p = patientUnique();
        JsonNode rdv = FacturationApi.seancePlanifiee(kine, p.id(), AgendaApi.aujourdhui(), null);
        String id = rdv.path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        assertThat(driver.findElement(By.cssSelector("[data-testid='agenda-mode-jour']")).getDomAttribute("aria-pressed")).as("vue Jour par défaut sur téléphone").isEqualTo("true");
        agenda.attendreCarte(id);
        centrer("rdv-" + id);

        assertThat(agenda.patient(id)).as("U2.9 : Prénom Nom").isEqualTo(p.prenom() + " " + p.nom());
        assertThat(agenda.codeStatut(id)).isEqualTo("PLANIFIE");
        assertThat(agenda.statutTexte(id)).as("statut en mots").isEqualTo("Prévue");
        assertThat(boutonsPrincipaux(id)).as("une seule action principale").containsExactly("rdv-action-EFFECTUE-" + id);
        assertThat(driver.findElement(By.cssSelector("[data-testid='rdv-action-EFFECTUE-" + id + "']")).getText()).isEqualTo("Marquer comme faite");
        // les autres actions existent (mêmes data-testid) mais sous « Autres actions », replié
        WebElement autres = driver.findElement(dansCarte(id, "autres-actions"));
        assertThat(autres.getTagName()).isEqualTo("details");
        assertThat(autres.getDomAttribute("open")).as("replié").isNull();
        assertThat(driver.findElements(dansCarte(id, "rdv-deplacer-" + id))).hasSize(1);
        assertThat(driver.findElements(dansCarte(id, "rdv-action-ABSENT-" + id))).hasSize(1);
        assertThat(driver.findElements(dansCarte(id, "rdv-action-ANNULE-" + id))).hasSize(1);
        assertThat(agenda.hauteurCarte(id)).as("U2.4 : hauteur de carte à 390 px").isLessThanOrEqualTo(220);
        assertThat(driver.findElement(By.cssSelector("[data-testid='rdv-action-EFFECTUE-" + id + "']")).getSize().getHeight()).as("cible tactile >= 48 px").isGreaterThanOrEqualTo(48);
        assertThat(aucunDefilementHorizontal()).isTrue();

        // le geste principal fonctionne : la séance passe « Faite » et l'action principale devient « Encaisser »
        driver.findElement(By.cssSelector("[data-testid='rdv-action-EFFECTUE-" + id + "']")).click();
        agenda.attendreStatut(id, "EFFECTUE");
        assertThat(agenda.codeStatut(id)).isEqualTo("EFFECTUE");
        attente().until(d -> boutonsPrincipaux(id).equals(List.of("rdv-encaisser-" + id)));
    }

    // ------------------------------------------------------------------ U3a.2, U3a.10, U3a.11

    /** Jour affiché en vue Jour (testid `jour-AAAA-MM-JJ`). */
    private LocalDate jourAffiche() {
        return driver.findElements(By.cssSelector("[data-testid^='jour-']")).stream()
                .map(e -> e.getDomAttribute("data-testid")).filter(t -> t.matches("jour-[0-9]{4}-[0-9]{2}-[0-9]{2}"))
                .map(t -> LocalDate.parse(t.substring("jour-".length()))).findFirst().orElseThrow();
    }

    /**
     * Ouvre l'agenda en vue Jour sur un des jours de séance de la PEC : on atteint la semaine en vue Semaine (seule navigation par semaine), on bascule en
     * vue Jour (le jour de référence est conservé), puis on avance jour par jour jusqu'au plus proche des trois jours de séance. Retourne l'id de la séance.
     */
    private String agendaJourSurSeanceFacturee(PecAgendaPage agenda, PecPrete pec) {
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        agenda.modeJour();
        LocalDate affiche = jourAffiche();
        int cible = 0;
        for (int i = 1; i < 3; i++) {
            if (Math.abs(java.time.temporal.ChronoUnit.DAYS.between(affiche, jour(i))) < Math.abs(java.time.temporal.ChronoUnit.DAYS.between(affiche, jour(cible)))) cible = i;
        }
        for (int pas = 0; pas < 10 && !jourAffiche().equals(jour(cible)); pas++) {
            if (jourAffiche().isBefore(jour(cible))) agenda.suivant(); else agenda.precedent();
        }
        String rdv = pec.rdvIds().get(cible);
        attente().until(d -> agenda.carteAffichee(rdv));
        return rdv;
    }

    private void provoquerSeanceFacturee(PecAgendaPage agenda, String rdv) {
        centrer("rdv-" + rdv);
        driver.findElement(dansCarte(rdv, "autres-actions")).click(); // déplie « Autres actions » (le clic tombe sur le résumé)
        attente().until(d -> d.findElement(dansCarte(rdv, "rdv-action-PLANIFIE-" + rdv)).isDisplayed());
        centrer("rdv-action-PLANIFIE-" + rdv);
        agenda.changerStatut("PLANIFIE", rdv);
        attente().until(d -> agenda.erreurActionAffichee());
    }

    @Test
    @DisplayName("S-UI-3a U3a.2 U3a.10 U3a.11 à 390 px, KINÉ : sortir une séance facturée d'EFFECTUE affiche un message en trois parties DANS la carte (data-code SEANCE_FACTUREE) avec UNE action, sans défilement horizontal")
    void seance_facturee_message_de_deblocage_kine() {
        PecPrete pec = pecAvecSeances(3, 0);
        FacturationApi.genererPecOk(kine, pec.id());

        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        String rdv = agendaJourSurSeanceFacturee(agenda, pec);
        provoquerSeanceFacturee(agenda, rdv);

        By erreur = dansCarte(rdv, "agenda-erreur-action");
        assertThat(driver.findElements(erreur)).as("l'erreur est DANS la carte concernée (U2.7)").hasSize(1);
        WebElement bloc = driver.findElement(erreur);
        assertThat(bloc.getDomAttribute("data-code")).isEqualTo("SEANCE_FACTUREE");
        assertThat(agenda.codeDe("agenda-erreur-action")).isEqualTo("SEANCE_FACTUREE");
        assertThat(bloc.findElement(By.cssSelector("[data-testid='deblocage-quoi']")).getText()).isEqualTo("Cette séance est sur une facture.");
        assertThat(bloc.findElement(By.cssSelector("[data-testid='deblocage-comment']")).getText()).isNotBlank();
        assertThat(bloc.findElements(By.cssSelector("[data-testid='deblocage-action']"))).as("le kiné a UNE action de déblocage").hasSize(1);
        assertThat(agenda.statut(rdv)).as("la séance reste EFFECTUE").isEqualTo("EFFECTUE");
        assertThat(aucunDefilementHorizontal()).isTrue();
    }

    @Test
    @DisplayName("S-UI-3a U3a.2 à 390 px, SECRÉTAIRE : la même séance facturée affiche le même data-code mais « Demandez au kiné » et AUCUNE action ; la séance reste EFFECTUE")
    void seance_facturee_message_de_deblocage_secretaire() {
        PecPrete pec = pecAvecSeances(3, 0);
        FacturationApi.genererPecOk(kine, pec.id());

        secretaireConnectee();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        String rdv = agendaJourSurSeanceFacturee(agenda, pec);
        provoquerSeanceFacturee(agenda, rdv);

        WebElement bloc = driver.findElement(dansCarte(rdv, "agenda-erreur-action"));
        assertThat(bloc.getDomAttribute("data-code")).isEqualTo("SEANCE_FACTUREE");
        assertThat(bloc.findElement(By.cssSelector("[data-testid='deblocage-comment']")).getText()).contains("Demandez au kiné");
        assertThat(bloc.findElements(By.cssSelector("[data-testid='deblocage-action']"))).as("aucun bouton ni lien pour la secrétaire").isEmpty();
        assertThat(agenda.statut(rdv)).isEqualTo("EFFECTUE");
        assertThat(aucunDefilementHorizontal()).isTrue();
    }

    // ------------------------------------------------------------------ U3a.7

    @Test
    @DisplayName("S-UI-3a U3a.7 à 390 px : la secrétaire qui ouvre une page réservée (/parametres, /audit) voit « Cette partie est réservée au kiné » avec un lien vers l'agenda, sans défilement horizontal")
    void acces_refuse_secretaire() {
        secretaireConnectee();
        new pages.ShellPage(driver).ouvrirUrl("/parametres");
        AccesRefusePage refuse = new AccesRefusePage(driver).attendreAffichee();
        assertThat(refuse.titre()).isEqualTo("Cette partie est réservée au kiné");
        assertThat(refuse.explication()).contains("Demandez au kiné");
        assertThat(aucunDefilementHorizontal()).isTrue();
        new pages.ShellPage(driver).ouvrirUrl("/audit");
        new AccesRefusePage(driver).attendreAffichee();
        assertThat(refuse.lienAgendaPresent()).isTrue();
        refuse.retournerALAgenda();
        attente().until(d -> chemin().startsWith("/agenda"));
    }

    // ------------------------------------------------------------------ U2.9

    @Test
    @DisplayName("S-UI-2 U2.9 à 390 px : la fiche et la liste en cartes affichent « Prénom Nom » ; la liste du kiné B ne montre aucun patient du cabinet A")
    void fiche_et_liste_prenom_nom_et_separation_des_cabinets() {
        Patient p = patientUnique();
        kineConnecte();
        PatientDetailPage fiche = new PatientDetailPage(driver).ouvrir(p.id());
        assertThat(fiche.nomComplet()).isEqualTo(p.prenom() + " " + p.nom());
        assertThat(aucunDefilementHorizontal()).isTrue();

        PatientsListePage liste = new PatientsListePage(driver).ouvrir().rechercherSansClic(p.nom()).attendreNombreLignes(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='patients-cartes']"))).as("cartes à 390 px").hasSize(1);
        assertThat(driver.findElements(By.cssSelector("[data-testid='patients-table']"))).as("pas de tableau à 390 px").isEmpty();
        assertThat(liste.noms()).containsExactly(p.prenom() + " " + p.nom());
        assertThat(aucunDefilementHorizontal()).isTrue();

        // séparation des cabinets : le kiné B ne voit ni ce patient ni les patients de démo de A, avec la même mise en page
        WebDriverB b = new WebDriverB();
        PatientsListePage listeB = new PatientsListePage(b.navigateur);
        listeB.ouvrir();
        assertThat(listeB.noms()).contains("Wafa Factice").doesNotContain("Amel Fictif", p.prenom() + " " + p.nom());
        listeB.rechercherSansClic(p.nom()).attendreNombreLignes(0);
        assertThat(listeB.messageVideAffiche()).isTrue();
    }

    /** Second navigateur (kiné du cabinet B) à 390 x 844. */
    private final class WebDriverB {
        final org.openqa.selenium.WebDriver navigateur = nouveauNavigateur();

        WebDriverB() {
            ((ChromeDriver) navigateur).executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of("width", 390, "height", 844, "deviceScaleFactor", 2, "mobile", true));
            support.Fixtures.preparerKineB();
            new ConnexionPage(navigateur).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        }
    }

    // ------------------------------------------------------------------ état vide

    @Test
    @DisplayName("S-UI-2 état vide à 390 px : un jour sans séance affiche « Rien de prévu » avec l'action « Planifier une série » (kiné du cabinet B)")
    void agenda_etat_vide() {
        support.Fixtures.preparerKineB();
        new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_B, Config.MDP_KINE_B);
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        // le jour d'ouverture peut porter des séances de démonstration de B : on avance jusqu'au premier jour vide (borné)
        int pas = 0;
        while (!agenda.vide() && pas++ < 14) {
            agenda.suivant();
        }
        assertThat(agenda.vide()).as("un jour vide existe dans les 14 jours").isTrue();
        assertThat(agenda.texte("agenda-vide")).contains("Rien de prévu").contains("Planifier une série");
        assertThat(aucunDefilementHorizontal()).isTrue();
    }
}
