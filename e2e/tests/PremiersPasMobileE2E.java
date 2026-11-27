package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ChecklistPage;
import pages.ShellPage;
import support.Fixtures;
import support.MobileE2EBase;

/**
 * S-UI-4a à 390 x 844 (U4a.7) : la checklist « premiers pas » du kiné et de la secrétaire sur un cabinet VIERGE, sans défilement horizontal, cibles
 * tactiles >= 44 px, « Masquer », rechargement, « Aide » par l'icône de la barre haute puis par la feuille « Plus ».
 */
class PremiersPasMobileE2E extends MobileE2EBase {

    @Test
    @DisplayName("U4a.7 kiné à 390 px : 0 sur 5, 5 liens >= 44 px, patient puis 1 sur 5, Masquer, rechargement, Aide (icône de la barre) puis Masquer, Aide (feuille Plus)")
    void kine_mobile_parcours() {
        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Mobile Fictif");
        ChecklistPage liste = PremiersPasE2E.accueil(driver, cabinet.email(), cabinet.mdp()).attendreAffichee();
        assertThat(liste.progression()).isEqualTo("0 sur 5");
        assertThat(liste.codesEtapes()).containsExactlyElementsOf(PremiersPasE2E.CINQ);
        assertThat(aucunDefilementHorizontal()).as("accueil neuf sans défilement horizontal").isTrue();
        for (String code : PremiersPasE2E.CINQ) {
            assertThat(liste.hauteurDe("checklist-lien-" + code)).as("cible tactile " + code).isGreaterThanOrEqualTo(44);
        }

        Fixtures.creerPatient(cabinet.kine(), Fixtures.nomUnique(), "Mobile");
        driver.navigate().refresh();
        liste.attendreAffichee();
        attente().until(d -> liste.progression().equals("1 sur 5"));
        assertThat(liste.etapeFaite("PREMIER_PATIENT")).isTrue();
        assertThat(aucunDefilementHorizontal()).isTrue();

        liste.masquer();
        assertThat(PremiersPasE2E.masquee(cabinet.kine())).isTrue();
        driver.navigate().refresh();
        new ShellPage(driver).attendreCharge();
        liste.attendreLectureTerminee();
        assertThat(liste.affichee()).as("reste masquée après rechargement").isFalse();
        assertThat(aucunDefilementHorizontal()).isTrue();

        liste.aideMobileBarre();
        liste.attendreAffichee();
        assertThat(liste.progression()).isEqualTo("1 sur 5");

        liste.masquer();
        liste.aideMobileFeuillePlus();
        liste.attendreAffichee();
        assertThat(liste.progression()).isEqualTo("1 sur 5");
        assertThat(aucunDefilementHorizontal()).isTrue();
    }

    @Test
    @DisplayName("U4a.3/U4a.7 secrétaire à 390 px : 0 sur 4, pas d'étape PEC, tarif sans lien avec « Demandez au kiné... », sans défilement horizontal")
    void secretaire_mobile() {
        Fixtures.CabinetNeuf cabinet = Fixtures.creerCabinetNeuf("Cabinet Mobile Secretaire Fictif");
        Fixtures.Secretaire sec = Fixtures.creerSecretaireActive(cabinet.kine());
        ChecklistPage liste = PremiersPasE2E.accueil(driver, sec.email(), sec.mdp()).attendreAffichee();
        assertThat(liste.progression()).isEqualTo("0 sur 4");
        assertThat(liste.codesEtapes()).containsExactlyElementsOf(PremiersPasE2E.QUATRE);
        assertThat(liste.lienPresent("TARIF_DUREE")).isFalse();
        assertThat(liste.demande("TARIF_DUREE")).isEqualTo("Demandez au kiné de renseigner le tarif par défaut dans les paramètres");
        assertThat(liste.lienPresent("PREMIER_PATIENT")).isTrue();
        assertThat(aucunDefilementHorizontal()).isTrue();
    }
}
