package tests;

import static org.assertj.core.api.Assertions.assertThat;
import static support.Affichage.dt;
import static support.Affichage.jour;
import static support.Affichage.norm;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import pages.ConnexionPage;
import pages.DeclarationDetailPage;
import pages.DeclarationDocumentsPage;
import pages.GesteDeclarationDialogPage;
import support.CabinetReel;
import support.CabinetReel.Facture;
import support.DeclarationApi;
import support.MobileE2EBase;

/**
 * S7a lot 2 (plan 11.4, E2) à 390 x 844 : parcours Confirmer, Déposer, Terminer par les dialogues irréversibles (dans la fenêtre, cibles >= 44 px, sans
 * défilement horizontal), « Ajouter » replié dans « Autres actions » d'un brouillon rempli (D-187), impressions en lot. Cabinet FICTIF NEUF en facturation
 * réelle (voir {@link CabinetReel}).
 */
class DeclarationLot2MobileE2E extends MobileE2EBase {

    private static int hauteur(WebElement e) {
        return e.getRect().getHeight();
    }

    /** L'élément est ENTIÈREMENT dans la fenêtre (rien n'est coupé à droite ni en bas). */
    private boolean dansLaFenetre(WebElement e) {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript(
                "const r = arguments[0].getBoundingClientRect(); return r.left >= 0 && r.top >= 0 && r.right <= window.innerWidth + 0.5 && r.bottom <= window.innerHeight + 0.5;", e));
    }

    private void connecterKine(CabinetReel c) {
        new ConnexionPage(driver).ouvrir().seConnecter(c.email, c.mdp).attendreCharge();
    }

    @Test
    @DisplayName("Mobile : Confirmer, Déposer et Terminer par les dialogues irréversibles (dans la fenêtre, boutons >= 44 px, jour du dépôt) ; « Ajouter » replié dans « Autres actions » d'un brouillon rempli")
    void parcours_confirmation_depot_et_cloture() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Mobile 1");
        Facture a = c.facture("99");
        Facture b = c.facture("99");
        String declId = DeclarationApi.creerOk(c.kine, "99").path("id").asText();
        DeclarationApi.ajouterOk(c.kine, declId, a.id(), b.id());
        LocalDate aujourdhui = c.aujourdhui();
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(aucunDefilementHorizontal()).as("brouillon rempli sans défilement horizontal").isTrue();
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(hauteur(detail.boutonConfirmer())).as("« Confirmer » >= 44 px").isGreaterThanOrEqualTo(44);
        // D-187 : « Ajouter des factures » est dans « Autres actions », replié sur mobile
        assertThat(detail.ajouterPresent()).isTrue();
        assertThat(detail.ajouterVisible()).as("replié : dans le DOM mais pas affiché").isFalse();
        detail.deplierAutresActions();
        assertThat(detail.ajouterVisible()).as("déplié : affiché").isTrue();
        assertThat(hauteur(detail.boutonAjouter())).as("« Ajouter des factures » (secondaire) >= 44 px").isGreaterThanOrEqualTo(44);
        assertThat(aucunDefilementHorizontal()).isTrue();

        // Confirmer
        GesteDeclarationDialogPage dialogue = detail.ouvrirConfirmer();
        assertThat(dialogue.titre()).isEqualTo("Confirmer la déclaration ?");
        assertThat(dansLaFenetre(dialogue.boutonConfirmer())).as("bouton de confirmation dans la fenêtre").isTrue();
        assertThat(dansLaFenetre(dialogue.boutonAnnuler())).isTrue();
        assertThat(hauteur(dialogue.boutonConfirmer())).isGreaterThanOrEqualTo(44);
        assertThat(hauteur(dialogue.boutonAnnuler())).isGreaterThanOrEqualTo(44);
        assertThat(dialogue.irreversible()).contains("ne peut pas être annulée");
        assertThat(aucunDefilementHorizontal()).as("dialogue de confirmation").isTrue();
        dialogue.confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Confirmée (prête à déposer)");
        LocalDate j = aujourdhui;
        String code = String.format("DEC/%02d/%d/001", j.getMonthValue(), j.getYear());
        assertThat(detail.titre()).isEqualTo(code);
        attente().until(d -> detail.codeMessagePresent());
        assertThat(detail.codeMessage()).isEqualTo(code);
        assertThat(aucunDefilementHorizontal()).as("détail confirmé").isTrue();

        // Déposer : jour du dépôt par défaut = aujourd'hui, dialogue entièrement dans la fenêtre
        assertThat(detail.boutonsPrincipaux()).isEqualTo(1);
        assertThat(hauteur(detail.boutonDeposer())).as("« Déposer » >= 44 px").isGreaterThanOrEqualTo(44);
        dialogue = detail.ouvrirDeposer();
        assertThat(dialogue.titre()).isEqualTo("Déposer la déclaration ?");
        assertThat(dialogue.date()).isEqualTo(aujourdhui.toString());
        assertThat(dansLaFenetre(dialogue.boutonConfirmer())).isTrue();
        assertThat(hauteur(dialogue.boutonConfirmer())).isGreaterThanOrEqualTo(44);
        assertThat(dialogue.irreversible()).contains("Le dépôt est définitif");
        assertThat(aucunDefilementHorizontal()).as("dialogue de dépôt").isTrue();
        dialogue.confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Déposée");
        assertThat(detail.texteEtape("DEPOSEE")).contains("Déposée le " + jour(aujourdhui));
        assertThat(DeclarationApi.statut(c.kine, declId)).isEqualTo("DEPOSEE");
        assertThat(c.cycleDeLaPec(a.pecId())).isEqualTo("DEPOSEE");
        assertThat(c.cycleDeLaPec(b.pecId())).isEqualTo("DEPOSEE");

        // Terminer
        assertThat(hauteur(detail.boutonTerminer())).as("« Terminer » >= 44 px").isGreaterThanOrEqualTo(44);
        dialogue = detail.ouvrirTerminer();
        assertThat(dialogue.titre()).isEqualTo("Terminer la déclaration ?");
        assertThat(dansLaFenetre(dialogue.boutonConfirmer())).isTrue();
        assertThat(dialogue.irreversible()).contains("ne change rien à vos prises en charge");
        assertThat(aucunDefilementHorizontal()).as("dialogue de clôture").isTrue();
        dialogue.confirmer();
        dialogue.attendreFerme();
        detail.attendreStatut("Terminée (clôturée par vous)");
        assertThat(detail.boutonsPrincipaux()).isZero();
        assertThat(c.cycleDeLaPec(a.pecId())).as("la clôture ne touche pas les PEC").isEqualTo("DEPOSEE");
        assertThat(norm(detail.ttc())).isEqualTo(dt(230_000));
        assertThat(aucunDefilementHorizontal()).as("détail terminé").isTrue();
    }

    @Test
    @DisplayName("Mobile : les trois impressions en lot (récapitulative 1 page, factures 2 pages, mémoires 2 pages), sans défilement horizontal ; « Générer fichier » désactivé")
    void impressions_en_lot() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Lot2 Mobile 2");
        Facture a = c.facture("99");
        Facture b = c.facture("99");
        String declId = DeclarationApi.creerOk(c.kine, "99").path("id").asText();
        DeclarationApi.ajouterOk(c.kine, declId, a.id(), b.id());
        DeclarationApi.confirmerOk(c.kine, declId);
        DeclarationApi.deposerOk(c.kine, declId, null);
        connecterKine(c);

        DeclarationDetailPage detail = new DeclarationDetailPage(driver).ouvrir(declId);
        assertThat(detail.documentsAffiches()).isTrue();
        assertThat(hauteur(detail.lienRecap())).as("lien « Déclaration récapitulative » >= 44 px").isGreaterThanOrEqualTo(44);
        assertThat(hauteur(detail.lienFactures())).isGreaterThanOrEqualTo(44);
        assertThat(hauteur(detail.lienMemoires())).isGreaterThanOrEqualTo(44);
        assertThat(detail.fichierActif()).as("« Générer fichier » reste désactivé").isFalse();
        assertThat(detail.raisonFichier()).contains("Pas encore disponible");
        assertThat(aucunDefilementHorizontal()).isTrue();

        DeclarationDocumentsPage recap = detail.ouvrirRecap();
        assertThat(recap.recapAffiche()).isTrue();
        assertThat(norm(recap.recapTtc())).isEqualTo(dt(230_000));
        assertThat(recap.recapDepotPresent()).isTrue();
        assertThat(aucunDefilementHorizontal()).as("récapitulative").isTrue();
        assertThat(hauteur(recap.boutonImprimerRecap())).isGreaterThanOrEqualTo(44);
        assertThat(recap.pagesImprimees()).isEqualTo(1);
        recap.espionnerImpression();
        recap.boutonImprimerRecap().click();
        attente().until(d -> recap.impressionsDemandees() == 1);

        DeclarationDocumentsPage lot = new DeclarationDocumentsPage(driver).ouvrirFactures(declId);
        assertThat(lot.facturesDuLot()).containsExactly(a.id(), b.id());
        assertThat(aucunDefilementHorizontal()).as("factures en lot").isTrue();
        assertThat(hauteur(lot.boutonImprimerFactures())).isGreaterThanOrEqualTo(44);
        assertThat(lot.pagesImprimees()).as("une page par facture").isEqualTo(2);
        lot.espionnerImpression();
        lot.boutonImprimerFactures().click();
        attente().until(d -> lot.impressionsDemandees() == 1);

        DeclarationDocumentsPage memoires = new DeclarationDocumentsPage(driver).ouvrirMemoires(declId);
        assertThat(memoires.nombreMemoires()).isEqualTo(2);
        assertThat(aucunDefilementHorizontal()).as("mémoires en lot").isTrue();
        assertThat(hauteur(memoires.boutonImprimerMemoires())).isGreaterThanOrEqualTo(44);
        assertThat(memoires.pagesImprimees()).as("une page par mémoire").isEqualTo(2);
        memoires.espionnerImpression();
        memoires.boutonImprimerMemoires().click();
        attente().until(d -> memoires.impressionsDemandees() == 1);
    }
}
