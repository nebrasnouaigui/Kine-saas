package tests;

import static org.assertj.core.api.Assertions.assertThat;
import static support.Affichage.dt;
import static support.Affichage.norm;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.WebElement;
import pages.ADeclarerPage;
import pages.AjouterFacturesDialogPage;
import pages.ConnexionPage;
import pages.DeclarationDetailPage;
import pages.DeclarationsListePage;
import pages.ShellPage;
import support.CabinetReel;
import support.CabinetReel.Facture;
import support.Config;
import support.DeclarationApi;
import support.Fixtures;
import support.MobileE2EBase;

/**
 * S7a lot 1 (plan 11.4, E1) à 390 x 844 : la déclaration dans la feuille « Plus » (entrée et pastille, point sur « Plus »), « À déclarer » et le détail
 * d'un brouillon (cartes, cibles tactiles >= 44 px, aucun défilement horizontal), « Préparer une déclaration » en un clic ; secrétaire sans entrée.
 * Cabinet FICTIF NEUF en facturation réelle (voir {@link CabinetReel}).
 */
class DeclarationLot1MobileE2E extends MobileE2EBase {

    private static int hauteur(WebElement e) {
        return e.getRect().getHeight();
    }

    @Test
    @DisplayName("Mobile kiné : point d'alerte sur « Plus », « Déclarations » dans la feuille avec sa pastille, mène à la liste des déclarations, sans défilement horizontal")
    void kine_feuille_plus_entree_et_pastille() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Mobile 1");
        Facture z = c.facture("99");
        c.vieillir(z.id(), 45);
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(c.email, c.mdp);
        assertThat(shell.barreBassePresente()).isTrue();
        attente().until(d -> shell.pointPlusPresent());
        assertThat(shell.menuDeclarationsPresent()).as("l'entrée est dans la feuille, pas dans la barre basse").isFalse();

        shell.ouvrirPlus();
        assertThat(shell.menuDeclarationsPresent()).isTrue();
        assertThat(shell.menuImpayesPresent()).isTrue();
        assertThat(shell.menuUtilisateursPresent()).isTrue();
        assertThat(shell.menuAuditPresent()).isTrue();
        assertThat(shell.menuParametresPresent()).isTrue();
        assertThat(shell.pastilleDeclarations()).isEqualTo("1");
        assertThat(aucunDefilementHorizontal()).as("feuille « Plus » sans défilement horizontal").isTrue();
        shell.cliquerMenu("menu-declarations");
        shell.attendreFeuillePlusFermee();
        attente().until(d -> shell.chemin().equals("/declarations"));
        DeclarationsListePage liste = new DeclarationsListePage(driver).attendreCharge();
        assertThat(liste.videAffiche()).isTrue();
        assertThat(aucunDefilementHorizontal()).as("liste des déclarations").isTrue();
    }

    @Test
    @DisplayName("Mobile « À déclarer » : groupes par bureau, alerte, bouton « Préparer » >= 44 px ; un clic ouvre le brouillon ; ajout puis cartes avec « Retirer » >= 44 px, sans défilement horizontal")
    void a_declarer_et_detail_en_cartes() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Mobile 2");
        Facture a = c.facture("13");
        Facture b = c.facture("13");
        Facture z = c.facture("99");
        c.vieillir(z.id(), 45);
        new ConnexionPage(driver).ouvrir().seConnecter(c.email, c.mdp);

        ADeclarerPage page = new ADeclarerPage(driver).ouvrir();
        assertThat(page.bureaux()).containsExactly("13", "99");
        assertThat(page.facturesDuBureau("13")).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(page.enAlerte(z.id())).isTrue();
        assertThat(aucunDefilementHorizontal()).as("« À déclarer » sans défilement horizontal").isTrue();
        assertThat(hauteur(page.boutonPreparer("13"))).as("bouton « Préparer une déclaration » >= 44 px").isGreaterThanOrEqualTo(44);

        DeclarationDetailPage detail = page.preparer("13");
        attente().until(d -> detail.chemin().matches("/declarations/[0-9a-f-]{36}"));
        String declId = detail.idDeLUrl();
        assertThat(detail.bureau()).contains("13");
        assertThat(detail.videAffiche()).isTrue();
        assertThat(aucunDefilementHorizontal()).as("détail vide").isTrue();
        assertThat(hauteur(detail.boutonAjouter())).as("bouton « Ajouter des factures » >= 44 px").isGreaterThanOrEqualTo(44);

        AjouterFacturesDialogPage ajout = detail.ajouter();
        assertThat(ajout.propositions()).containsExactlyInAnyOrder(a.id(), b.id());
        assertThat(aucunDefilementHorizontal()).as("boîte d'ajout").isTrue();
        ajout.toutSelectionner().confirmer();
        ajout.attendreFerme();
        detail.attendreNombre(2);
        assertThat(driver.findElements(By.cssSelector("[data-testid='declaration-tableau']"))).as("cartes et non tableau à 390 px").isEmpty();
        assertThat(driver.findElements(By.cssSelector("[data-testid='declaration-carte-" + a.id() + "']"))).hasSize(1);
        assertThat(norm(detail.ttc())).isEqualTo(dt(230_000));
        assertThat(norm(detail.tva())).isEqualTo(dt(15_046));
        assertThat(hauteur(detail.boutonRetirer(a.id()))).as("« Retirer » >= 44 px").isGreaterThanOrEqualTo(44);
        assertThat(aucunDefilementHorizontal()).as("détail en cartes sans défilement horizontal").isTrue();

        detail.retirer(a.id());
        detail.attendreNombre(1);
        assertThat(norm(detail.ttc())).isEqualTo(dt(115_000));
        assertThat(c.liensActifs(declId)).isEqualTo(1);
        assertThat(DeclarationApi.aDeclarer(c.kine).json().path("items")).hasSize(2);
    }

    @Test
    @DisplayName("Mobile secrétaire : la feuille « Plus » n'a pas d'entrée « Déclarations » ni de pastille ; point absent de « Plus »")
    void secretaire_sans_entree_declarations() {
        CabinetReel c = CabinetReel.neufReel("Cabinet Declaration Fictif Mobile 3");
        Facture z = c.facture("99");
        c.vieillir(z.id(), 45);
        Fixtures.Secretaire s = c.secretaire();
        ShellPage shell = new ConnexionPage(driver).ouvrir().seConnecter(s.email(), s.mdp());
        shell.attendreCharge();
        shell.ouvrirPlus();
        assertThat(shell.menuDeclarationsPresent()).isFalse();
        assertThat(shell.pastilleDeclarationsPresente()).isFalse();
        assertThat(shell.pointPlusPresent()).as("aucun point d'alerte pour la secrétaire malgré la facture en alerte du cabinet").isFalse();
        assertThat(shell.menuImpayesPresent()).isTrue();
        assertThat(aucunDefilementHorizontal()).isTrue();
        driver.get(Config.FRONT + "/declarations");
        new pages.AccesRefusePage(driver).attendreAffichee();
        assertThat(aucunDefilementHorizontal()).isTrue();
    }
}
