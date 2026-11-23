package tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import pages.AgendaEncaissementPage;
import pages.AvoirDialogPage;
import pages.CaissePage;
import pages.ConnexionPage;
import pages.EncaissementDialogPage;
import pages.FacturationPecPage;
import pages.FacturePecPage;
import pages.GenererFacturePecDialogPage;
import pages.ImpayesPage;
import pages.MemoirePage;
import pages.PecAgendaPage;
import pages.PecDetailPage;
import pages.ShellPage;
import support.ApiClient;
import support.Config;
import support.FacturationApi;
import support.FacturePecE2EBase;

/**
 * UTILITAIRE de capture d'écran du PARCOURS S6b (facture PEC, mémoire de séances, encaissement, avoir, blocages). Comme {@link CapturesBlocagesE2E},
 * ce n'est pas un test de la suite : désactivé sauf {@code -De2e.captures=true}. Écrit des PNG numérotés (1366x1100, français) dans
 * {@code docs/produit/captures-parcours/} (changeable par {@code -De2e.captures.dir=...}) et, à côté des captures, le texte brut de la page dans
 * {@code -De2e.captures.txt} (défaut {@code target/captures-txt}) pour le contrôle des clés i18n brutes. Données FICTIVES uniquement ; nettoyage
 * de {@link FacturePecE2EBase}.
 */
@EnabledIfSystemProperty(named = "e2e.captures", matches = "true")
class CapturesParcoursE2E extends FacturePecE2EBase {

    private static final Path DOSSIER = Path.of(System.getProperty("e2e.captures.dir", "../docs/produit/captures-parcours"));
    private static final Path TEXTES = Path.of(System.getProperty("e2e.captures.txt", "target/captures-txt"));

    @BeforeEach
    void fenetre() {
        driver.manage().window().setSize(new Dimension(1366, 1100));
    }

    // ---------------------------------------------------------------- utilitaires

    private static void stabiliser(WebDriver d) {
        ((JavascriptExecutor) d).executeAsyncScript(
                "const cb = arguments[arguments.length - 1];"
                        + "requestAnimationFrame(() => requestAnimationFrame(() => setTimeout(cb, 600)));");
    }

    private static void centrer(WebDriver d, String testid) {
        var e = new org.openqa.selenium.support.ui.WebDriverWait(d, java.time.Duration.ofSeconds(15))
                .until(org.openqa.selenium.support.ui.ExpectedConditions.visibilityOfElementLocated(By.cssSelector("[data-testid='" + testid + "']")));
        ((JavascriptExecutor) d).executeScript("arguments[0].scrollIntoView({block:'center'})", e);
    }

    private static void capturer(WebDriver d, String nom) {
        try {
            stabiliser(d);
            Files.createDirectories(DOSSIER);
            Files.createDirectories(TEXTES);
            Files.write(DOSSIER.resolve(nom + ".png"), ((TakesScreenshot) d).getScreenshotAs(OutputType.BYTES));
            String corps = d.findElement(By.tagName("body")).getText();
            String debordement = String.valueOf(((JavascriptExecutor) d).executeScript(
                    "return document.documentElement.scrollWidth > document.documentElement.clientWidth ? 'DEBORDEMENT-HORIZONTAL' : 'ok';"));
            Files.writeString(TEXTES.resolve(nom + ".txt"), "URL: " + d.getCurrentUrl() + "\n" + debordement + "\n\n" + corps, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Observation chiffrée (statut HTTP, numéro...) consignée à côté des textes, pour le LISEZMOI. */
    private static void noter(String ligne) {
        try {
            Files.createDirectories(TEXTES);
            Files.writeString(TEXTES.resolve("_notes.txt"), ligne + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private PecAgendaPage agendaAuJour(WebDriver d, int decalage) {
        PecAgendaPage agenda = new PecAgendaPage(d);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda;
    }

    // ---------------------------------------------------------------- 01 à 09 : parcours PEC

    @Test
    @DisplayName("Parcours PEC : connexion, agenda, fiche PEC, mémoire, aperçu, génération, facture, idempotence")
    void parcours_pec() {
        PecPrete pec = pecAvecSeances(10, 0);
        long avant = essaiAvant();

        ConnexionPage c = new ConnexionPage(driver).ouvrir();
        noter("connexion : bouton arabe present = " + c.boutonArabePresent() + " ; bouton francais present = " + c.boutonFrancaisPresent());
        capturer(driver, "01-connexion-kine");
        c.soumettre(Config.KINE_A, Config.MDP_DEMO);
        ShellPage shell = new ShellPage(driver).attendreCharge();
        noter("shell : bascule de langue presente = " + shell.boutonBasculeLanguePresent());
        new PecAgendaPage(driver).attendreCharge();
        capturer(driver, "02-agenda-apres-connexion");

        PecAgendaPage agenda = agendaAuJour(driver, 0);
        agenda.attendreCarte(pec.rdvIds().get(0));
        ((JavascriptExecutor) driver).executeScript("window.scrollTo(0, 0)");
        capturer(driver, "03a-agenda-semaine-des-seances-effectuees-haut");
        centrer(driver, "rdv-" + pec.rdvIds().get(0));
        capturer(driver, "03b-agenda-carte-seance-effectuee-encaisser");

        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        fiche.attendreFaites(10);
        noter("fiche PEC : cycle = " + fiche.cycle() + " ; faites = " + fiche.faites());
        capturer(driver, "04-fiche-pec-confirmee-10-seances-effectuees");

        MemoirePage memoire = fiche.ouvrirMemoire();
        assertThat(memoire.documentAffiche()).isTrue();
        capturer(driver, "05-memoire-de-seances-imprimable");

        FacturationPecPage panneau = new FacturationPecPage(driver).ouvrir(pec.id());
        centrer(driver, "facturation-titre");
        capturer(driver, "06a-apercu-facturation-pec-haut-du-panneau");
        centrer(driver, "facturation-generer");
        capturer(driver, "06b-apercu-facturation-pec-totaux-et-bouton-generer");

        GenererFacturePecDialogPage dialogue = panneau.generer();
        assertThat(dialogue.modeEssaiPresent()).isTrue();
        capturer(driver, "07-dialogue-generation-mode-essai");

        FacturePecPage f = dialogue.confirmer();
        String id = factureIdDeLUrl();
        noter("facture générée : numero = " + f.numero() + " ; attendu = " + numeroEssai(avant + 1) + " ; titre = " + f.titreComplet());
        capturer(driver, "08-facture-pec-generee");

        // idempotence : la même génération rejouée (API) renvoie la même facture, aucun numéro de plus
        long compteur = essaiAvant();
        ApiClient.Reponse r = FacturationApi.genererPec(kine, pec.id(), 10, 115_000);
        noter("idempotence : rejeu API statut = " + r.statut() + " ; meme id = " + r.json().path("id").asText().equals(id)
                + " ; numero = " + r.json().path("numeroAffiche").asText() + " ; compteur avant/apres = " + compteur + "/" + essaiAvant());
        FacturationPecPage apres = new FacturationPecPage(driver).ouvrir(pec.id());
        assertThat(apres.ouvrirFacturePresent()).isTrue();
        centrer(driver, "facturation-ouvrir-facture");
        capturer(driver, "09-generation-rejouee-meme-facture-aucun-nouveau-numero");
        noter("idempotence : bouton Générer présent après facture = " + apres.genererPresent());
    }

    // ---------------------------------------------------------------- 10 à 14 : encaissement hors CNAM, reçu, caisse, impayés

    @Test
    @DisplayName("Encaissement : séance hors CNAM, paiement partiel, reçu (séance PEC), caisse du jour, impayés")
    void encaissement_paiement_recu_caisse_impayes() {
        // séance PEC : encaissement ouvert à 26,500 (part CNAM 11,500, reste 15,000)
        Patient pPec = patient();
        String pecId = pecAccordee(pPec, 3, false);
        JsonNode rdvPec = FacturationApi.seanceEffectuee(kine, pPec.id(), jour(0), pecId, false);
        FacturationApi.ouvrirOk(kine, rdvPec.path("id").asText(), 26_500);
        // séance hors CNAM : tarif saisi par l'écran
        Patient pHors = patient();
        JsonNode rdvHors = seanceHorsCnam(pHors, 1);

        kineConnecte();
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(1));
        EncaissementDialogPage d = agenda.encaisser(rdvHors.path("id").asText());
        d.saisirTarif("11,500");
        capturer(driver, "10a-encaissement-hors-cnam-saisie-du-tarif");
        d.ouvrirEtAttendreResume();
        capturer(driver, "10b-encaissement-hors-cnam-resume");
        d.paiement().attendreAffiche().saisirMontant("5").choisirMode("ESPECES");
        capturer(driver, "11a-paiement-partiel-saisie");
        d.paiement().enregistrer();
        d.attendreMessagePaiement();
        centrer(driver, "encaissement-message-paiement");
        noter("paiement hors CNAM : message = " + d.messagePaiement() + " ; solde = " + d.solde());
        capturer(driver, "11b-paiement-partiel-enregistre");
        noter("hors CNAM : bouton recu present = " + d.imprimerRecuPresent());
        d.fermer();

        // reçu : séance PEC
        agenda.allerAuJour(jour(0));
        EncaissementDialogPage d2 = agenda.encaisser(rdvPec.path("id").asText()).ouvrirEtAttendreResume();
        d2.paiement().attendreAffiche().saisirMontant("5").choisirMode("ESPECES");
        d2.paiement().enregistrer();
        d2.attendreMessagePaiement();
        pages.RecuPage recu = d2.imprimerRecu();
        noter("recu : numero = " + recu.numero());
        capturer(driver, "12-recu-de-paiement-seance-pec");

        CaissePage caisse = new ShellPage(driver).ouvrirCaisse();
        noter("caisse : total general = " + caisse.totalGeneral());
        capturer(driver, "13-caisse-du-jour");

        ImpayesPage impayes = new ImpayesPage(driver).ouvrir("patientId=" + pHors.id());
        noter("impayés (patient hors CNAM) : lignes = " + impayes.nombreLignes());
        capturer(driver, "14a-impayes-filtre-patient-hors-cnam");
        new ImpayesPage(driver).ouvrir(null);
        capturer(driver, "14b-impayes-liste-complete");
    }

    // ---------------------------------------------------------------- 15 à 18 : avoir

    @Test
    @DisplayName("Avoir sur facture PEC puis séances de nouveau facturables")
    void avoir_puis_nouvelle_facturation() {
        PecPrete pec = pecAvecSeances(3, 0);
        long avant = essaiAvant();
        JsonNode origine = FacturationApi.genererPecOk(kine, pec.id());
        String origineId = origine.path("id").asText();

        kineConnecte();
        FacturePecPage page = new FacturePecPage(driver).ouvrir(origineId);
        AvoirDialogPage dialogue = page.annulerParAvoir();
        capturer(driver, "15a-dialogue-avoir-motif");
        dialogue.confirmer();
        dialogue.attendreMotifErreur();
        noter("avoir sans motif : message = " + dialogue.motifErreur());
        capturer(driver, "15b-dialogue-avoir-motif-obligatoire");
        dialogue.choisirMotif("ERREUR_PATIENT").confirmer();
        dialogue.attendreFerme();
        page.attendreCharge();
        attente().until(d -> !factureIdDeLUrl().equals(origineId));
        noter("avoir : type = " + page.type() + " ; numero = " + page.numero() + " ; ttc = " + page.ttc() + " ; attendu = " + numeroEssai(avant + 2));
        capturer(driver, "16-avoir-pec-emis");

        FacturePecPage origineVue = page.suivreOrigine();
        noter("origine annulée : filigrane annulée = " + origineVue.filigraneAnnuleePresent());
        capturer(driver, "17-facture-pec-annulee-par-l-avoir");

        FacturationPecPage panneau = origineVue.nouvelleFacture();
        panneau.attendreFacturables(3);
        centrer(driver, "facturation-titre");
        capturer(driver, "18-seances-de-nouveau-facturables-apres-avoir");
    }

    // ---------------------------------------------------------------- 19 à 22 : blocages

    @Test
    @DisplayName("Blocages : SEANCE_FACTUREE, PEC_FACTUREE, secrétaire sans accès aux factures PEC")
    void blocages() {
        PecPrete pec = pecAvecSeances(3, 0);
        JsonNode f = FacturationApi.genererPecOk(kine, pec.id());
        String rdv = pec.rdvIds().get(0);

        kineConnecte();
        PecAgendaPage agenda = agendaAuJour(driver, 0);
        agenda.changerStatut("PLANIFIE", rdv);
        attente().until(d -> agenda.erreurActionAffichee());
        noter("SEANCE_FACTUREE : message = " + agenda.erreurAction());
        centrer(driver, "agenda-erreur-action");
        capturer(driver, "19-seance-facturee-non-modifiable-SEANCE_FACTUREE");

        PecDetailPage fiche = new PecDetailPage(driver).ouvrir(pec.id());
        fiche.rouvrir();
        fiche.attendreErreur();
        noter("PEC_FACTUREE : message = " + fiche.erreur());
        centrer(driver, "pec-erreur");
        capturer(driver, "20-pec-facturee-non-rouvrable-PEC_FACTUREE");

        WebDriver second = nouveauNavigateur();
        second.manage().window().setSize(new Dimension(1366, 1100));
        new ConnexionPage(second).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
        PecDetailPage ficheSec = new PecDetailPage(second).ouvrir(pec.id());
        assertThat(ficheSec.affichee()).isTrue();
        assertThat(second.findElements(By.cssSelector("[data-testid='facturation-titre']"))).isEmpty();
        capturer(second, "21-secretaire-fiche-pec-sans-panneau-facturation");

        FacturePecPage pageSec = new FacturePecPage(second);
        pageSec.ouvrirUrl("/factures-pec/" + f.path("id").asText());
        pageSec.attendreErreur();
        noter("secrétaire sur /factures-pec/:id : url finale = " + pageSec.chemin() + " ; document affiché = " + pageSec.documentAffiche());
        capturer(second, "22-secretaire-sur-facture-pec-acces-refuse");
        noter("API secrétaire : GET facturation = " + secretaireApi.get("/api/v1/pec/" + pec.id() + "/facturation").statut());
    }
}
