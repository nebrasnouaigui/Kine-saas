package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import pages.AgendaEncaissementPage;
import pages.ConnexionPage;
import pages.DeplacerDialogPage;
import pages.EncaissementDetailPage;
import pages.EncaissementDialogPage;
import pages.FacturePage;
import pages.HorsAccordDialogPage;
import pages.JoursFeriesPage;
import pages.PaiementFormPage;
import pages.ParametresFacturationPage;
import pages.PecAgendaPage;
import pages.PecFormulairePage;
import pages.SerieDialogPage;
import support.AgendaApi;
import support.Config;
import support.FacturationApi;
import support.JoursFeriesApi;
import support.Lot2E2EBase;
import support.PecApi;

/**
 * UTILITAIRE de capture d'écran des situations où l'application BLOQUE l'utilisateur (gardes et erreurs). Ce n'est pas un test de la suite :
 * il est désactivé par défaut et ne s'exécute qu'avec {@code -De2e.captures=true}. Il écrit des PNG (1366x900, français) dans
 * {@code docs/produit/captures-blocages/} (répertoire changeable par {@code -De2e.captures.dir=...}). Données FICTIVES uniquement ; le nettoyage
 * est celui de {@link Lot2E2EBase} (encaissements, factures, séances annulées) plus le balayage des jours fériés de test.
 */
@EnabledIfSystemProperty(named = "e2e.captures", matches = "true")
class CapturesBlocagesE2E extends Lot2E2EBase {

    private static final Path DOSSIER = Path.of(System.getProperty("e2e.captures.dir", "../docs/produit/captures-blocages"));

    @BeforeEach
    void fenetre() {
        driver.manage().window().setSize(new Dimension(1366, 900));
    }

    @org.junit.jupiter.api.AfterEach
    void balayerFeries() {
        JoursFeriesApi.balayer(Fixtures_kineA());
    }

    private static support.ApiClient Fixtures_kineA() {
        return support.Fixtures.kineA();
    }

    // ---------------------------------------------------------------- utilitaires

    /** Attente explicite côté navigateur : deux images d'animation puis 600 ms (fin des transitions Material), sans Thread.sleep. */
    private static void stabiliser(WebDriver d) {
        ((JavascriptExecutor) d).executeAsyncScript(
                "const cb = arguments[arguments.length - 1];"
                        + "requestAnimationFrame(() => requestAnimationFrame(() => setTimeout(cb, 600)));");
    }

    private static void centrer(WebDriver d, String testid) {
        var e = new org.openqa.selenium.support.ui.WebDriverWait(d, java.time.Duration.ofSeconds(15))
                .until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(
                        org.openqa.selenium.By.cssSelector("[data-testid='" + testid + "']")));
        ((JavascriptExecutor) d).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    private static void capturer(WebDriver d, String nom) {
        try {
            stabiliser(d);
            Files.createDirectories(DOSSIER);
            byte[] png = ((TakesScreenshot) d).getScreenshotAs(OutputType.BYTES);
            Files.write(DOSSIER.resolve(nom + ".png"), png);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private PecAgendaPage agendaAuJour(WebDriver d, int decalage) {
        PecAgendaPage agenda = new PecAgendaPage(d);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda;
    }

    // ---------------------------------------------------------------- 1 et 2

    @Test
    @DisplayName("01 Connexion refusée")
    void c01_connexion_refusee() {
        ConnexionPage c = new ConnexionPage(driver).ouvrir();
        c.soumettre(Config.KINE_A, "Mauvais-Mot-De-Passe-Fictif-1");
        attente().until(d -> c.erreurAffichee());
        capturer(driver, "01-connexion-refusee-mauvais-mot-de-passe");
    }

    @Test
    @DisplayName("02 La secrétaire n'a pas accès à /audit ni à /parametres")
    void c02_acces_refuse_secretaire() {
        secretaireConnectee();
        new pages.ShellPage(driver).ouvrirUrl("/audit");
        attente().until(d -> !chemin().startsWith("/audit"));
        new PecAgendaPage(driver).attendreCharge();
        capturer(driver, "02a-secretaire-sur-audit-renvoyee-a-l-agenda");
        new pages.ShellPage(driver).ouvrirUrl("/parametres");
        attente().until(d -> !chemin().startsWith("/parametres"));
        new PecAgendaPage(driver).attendreCharge();
        capturer(driver, "02b-secretaire-sur-parametres-renvoyee-a-l-agenda");
    }

    // ---------------------------------------------------------------- 3

    @Test
    @DisplayName("03 Séance hors accord : confirmation requise puis refus pour la secrétaire")
    void c03_hors_accord() {
        Patient p = patient();
        String pec = pecAccordee(p, 1, false);
        FacturationApi.seanceEffectuee(kine, p.id(), jour(0), pec, false);
        JsonNode hors = FacturationApi.seancePlanifiee(kine, p.id(), jour(1), pec);
        String rdvId = hors.path("id").asText();

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(driver, 1);
        HorsAccordDialogPage dialogue = agenda.changerStatutAvecConfirmation("EFFECTUE", rdvId);
        assertThat(dialogue.ouvert()).isTrue();
        capturer(driver, "03a-hors-accord-confirmation-requise-kine");

        WebDriver second = nouveauNavigateur();
        second.manage().window().setSize(new Dimension(1366, 900));
        new ConnexionPage(second).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        PecAgendaPage agendaSec = agendaAuJour(second, 1);
        HorsAccordDialogPage d2 = agendaSec.changerStatutAvecConfirmation("EFFECTUE", rdvId);
        capturer(second, "03b-hors-accord-confirmation-demandee-a-la-secretaire");
        d2.confirmer();
        attente(second).until(d -> agendaSec.erreurActionAffichee());
        centrer(second, "agenda-erreur-action");
        capturer(second, "03c-hors-accord-refus-pour-la-secretaire");
    }

    // ---------------------------------------------------------------- 4

    @Test
    @DisplayName("04 PEC : bureau, année et numéro déjà utilisés")
    void c04_pec_doublon() {
        Patient premier = patient();
        int numero = PecApi.numeroUnique();
        PecApi.creer(kine, PecApi.corps(premier.id(), numero, 10));
        Patient second = patient();
        kineConnecte();
        PecFormulairePage form = new PecFormulairePage(driver).ouvrirCreation(second.id());
        form.rechercherBureau("13", "13").choisirOptionBureau("13");
        form.numeroOrdre(numero).prescrites(5);
        form.enregistrer();
        form.attendreCodeErreur();
        centrer(driver, "pec-code-erreur");
        capturer(driver, "04-pec-code-en-double-409");
    }

    // ---------------------------------------------------------------- 5

    @Test
    @DisplayName("05 Rendez-vous en conflit de créneau")
    void c05_conflit_de_creneau() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(6);
        AgendaApi.creerSerie(kine, AgendaApi.serie(p.id(), 3, lunMerVen().stream().toList(), LocalTime.of(13, 0), 30, lundi));
        List<JsonNode> rdvs = rendezVous(p.id());
        String idVendredi = rdvs.get(2).path("id").asText();
        kineConnecte();
        PecAgendaPage agenda = new PecAgendaPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(lundi.plusDays(4));
        agenda.attendreCarte(idVendredi);
        DeplacerDialogPage dlg = agenda.deplacer(idVendredi);
        dlg.date(lundi);
        dlg.valider();
        assertThat(dlg.erreur()).contains("déjà occupé");
        capturer(driver, "05-rendez-vous-en-conflit-de-creneau-409");
    }

    // ---------------------------------------------------------------- 6

    @Test
    @DisplayName("06 Jour férié : la série saute le férié ; avertissement à l'ajout d'un férié sur des séances")
    void c06_jour_ferie() {
        Patient p = patientUnique();
        LocalDate lundi = AgendaApi.lundiDans(10);
        LocalDate ferie = lundi.plusDays(2);
        String libelle = JoursFeriesApi.libelleUnique();
        JoursFeriesApi.creerOk(kine, ferie, libelle);

        secretaireConnectee();
        SerieDialogPage d = new pages.ShellPage(driver).ouvrirAgenda().nouvelleSerie();
        d.choisirPatient(p.nom(), p.id());
        d.nombre(10).jours(List.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)).heure(LocalTime.of(20, 0)).duree(30).dateDebut(lundi);
        d.verifier();
        d.attendreSimulation();
        assertThat(d.ferieSauteAffiche(ferie)).isTrue();
        centrer(driver, "serie-ferie-saute-" + ferie);
        capturer(driver, "06a-serie-saute-le-jour-ferie");

        // avertissement : ajouter un férié sur un jour qui contient déjà une séance
        WebDriver second = nouveauNavigateur();
        second.manage().window().setSize(new Dimension(1366, 900));
        new ConnexionPage(second).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        Patient q = patientUnique();
        LocalDate mercredi = AgendaApi.lundiDans(14).plusDays(2);
        AgendaApi.creerSerie(kine, AgendaApi.serie(q.id(), 1, List.of(DayOfWeek.WEDNESDAY), LocalTime.of(20, 0), 30, mercredi));
        JoursFeriesPage page = new JoursFeriesPage(second).ouvrir();
        page.afficherAnnee(mercredi.getYear());
        page.ajouter(mercredi, JoursFeriesApi.libelleUnique());
        page.attendreAvertissement();
        centrer(second, "jours-feries-avertissement");
        capturer(second, "06b-jour-ferie-avertissement-seances-existantes");
    }

    // ---------------------------------------------------------------- 7

    @Test
    @DisplayName("07 Paiement supérieur au solde")
    void c07_paiement_superieur_au_solde() {
        Creance c = creancePec(0);
        EncaissementDialogPage d = dialogue(false, c, 0).ouvrirEtAttendreResume();
        PaiementFormPage f = d.paiement().attendreAffiche();
        f.saisirMontant("15,001").enregistrer();
        f.attendreMontantErreur();
        centrer(driver, "paiement-montant-erreur");
        capturer(driver, "07-paiement-superieur-au-solde");
    }

    // ---------------------------------------------------------------- 8

    @Test
    @DisplayName("08 Quitter EFFECTUE : séance encaissée puis séance facturée")
    void c08_garde_de_statut() {
        Creance c = creancePec(0);
        FacturationApi.payerOk(kine, c.id(), 15_000, "ESPECES");
        Creance f = creanceHorsCnam(1, 11_500);
        FacturationApi.emettreOk(kine, f.id());

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(driver, 0);
        agenda.changerStatut("PLANIFIE", c.rdvId());
        attente().until(d -> agenda.erreurActionAffichee());
        centrer(driver, "agenda-erreur-action");
        capturer(driver, "08a-seance-encaissee-SEANCE_ENCAISSEE");

        driver.navigate().refresh();
        PecAgendaPage agenda2 = agendaAuJour(driver, 1);
        agenda2.changerStatut("ANNULE", f.rdvId());
        attente().until(d -> agenda2.erreurActionAffichee());
        centrer(driver, "agenda-erreur-action");
        capturer(driver, "08b-seance-facturee-SEANCE_FACTUREE");
    }

    // ---------------------------------------------------------------- 9

    @Test
    @DisplayName("09 Annulation de paiement : absente pour la secrétaire")
    void c09_annulation_masquee_secretaire() {
        Creance c = creancePec(0);
        FacturationApi.payerOk(kine, c.id(), 5_000, "ESPECES");
        secretaireConnectee();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(c.id()).attendreLignes(1);
        assertThat(detail.aucuneActionAnnuler()).isTrue();
        capturer(driver, "09a-paiement-sans-bouton-annuler-pour-la-secretaire");

        // pour comparaison : le kiné voit le bouton « Annuler »
        WebDriver second = nouveauNavigateur();
        second.manage().window().setSize(new Dimension(1366, 900));
        new ConnexionPage(second).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
        EncaissementDetailPage detailKine = new EncaissementDetailPage(second).ouvrir(c.id()).attendreLignes(1);
        assertThat(detailKine.aucuneActionAnnuler()).isFalse();
        capturer(second, "09b-comparaison-le-kine-voit-le-bouton-annuler");
    }

    // ---------------------------------------------------------------- 10 et 12

    private void preparerCabinetEssai() {
        assertThat(FacturationApi.patcher(kine, Map.of("tauxTvaBp", 700, "tarifSeanceDefautMillimes", 11_500,
                "identifiantFiscal", "0000000/A/A/M/000", "adresse", "1 rue fictive, 1000 Tunis")).statut()).isEqualTo(200);
    }

    @Test
    @DisplayName("10 Facture d'essai : filigrane et bandeau mode essai")
    void c10_facture_essai() {
        preparerCabinetEssai();
        Creance c = creanceHorsCnam(0, 11_500);
        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage d = agenda.encaisser(c.rdvId());
        d.ouvrirEtAttendreResume();
        if (d.essaiAffiche()) {
            centrer(driver, "encaissement-essai");
            capturer(driver, "10a-dialogue-encaissement-mention-mode-essai");
        }
        FacturePage f = d.emettreFacture();
        assertThat(f.filigraneEssaiPresent()).isTrue();
        capturer(driver, "10b-facture-d-essai-avec-filigrane");
        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        assertThat(page.bandeauEssaiPresent()).isTrue();
        centrer(driver, "parametres-bandeau-essai");
        capturer(driver, "10c-parametres-bandeau-mode-essai");
    }

    @Test
    @DisplayName("11 Correction d'encaissement refusée : un paiement a été enregistré entre-temps")
    void c11_correction_refusee() {
        Creance c = creanceHorsCnam(0, 26_500);
        kineConnecte();
        EncaissementDetailPage detail = new EncaissementDetailPage(driver).ouvrir(c.id());
        assertThat(detail.corrigerPresent()).isTrue();
        // un paiement arrive par ailleurs (autre poste) pendant que l'écran est ouvert
        FacturationApi.payerOk(kine, c.id(), 5_000, "ESPECES");
        pages.CorrigerDialogPage d = detail.corriger();
        d.saisirTarif("30").confirmer();
        // l'écran est périmé (le paiement a changé la version) : le dialogue se ferme et l'écran se recharge avec le motif du refus
        d.attendreFerme();
        centrer(driver, "detail-enc-alerte");
        capturer(driver, "11-correction-refusee-encaissement-non-corrigeable");
    }

    @Test
    @DisplayName("12 Tarif au-dessus du plafond de 100 000 DT")
    void c12_plafond_du_tarif() {
        support.FacturationDb.viderTarifDefaut(cabinetA);
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, 0);
        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage d = agenda.encaisser(rdv.path("id").asText());
        d.saisirTarif("100000,001").ouvrir();
        d.attendreTarifErreur();
        capturer(driver, "12a-tarif-encaissement-au-dessus-du-plafond");

        ParametresFacturationPage page = new ParametresFacturationPage(driver).ouvrir();
        page.saisirTarif("100000,001").enregistrer().attendreErreurTarif();
        centrer(driver, "parametres-tarif-erreur");
        capturer(driver, "12b-tarif-par-defaut-au-dessus-du-plafond");
    }
}
