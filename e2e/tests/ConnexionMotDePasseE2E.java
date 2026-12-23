package tests;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import pages.ConnexionPage;
import support.E2EBase;

/** S-UI-1b : bouton afficher/masquer le mot de passe sur la connexion. Additif, sans connexion réelle (aucun compteur d'échecs touché). */
class ConnexionMotDePasseE2E extends E2EBase {

    @Test
    @DisplayName("S-UI-1b : le bouton bascule le champ entre password et text, sans changer la valeur saisie, aria-pressed suit")
    void bascule_afficher_masquer() {
        ConnexionPage page = new ConnexionPage(driver).ouvrir();
        page.saisirMotDePasse("Valeur-Fictive-123");
        assertThat(page.typeChampMotDePasse()).isEqualTo("password");
        assertThat(page.ariaPressedBascule()).isEqualTo("false");

        page.basculerMotDePasse();
        attente().until(d -> "text".equals(page.typeChampMotDePasse()));
        assertThat(page.ariaPressedBascule()).isEqualTo("true");
        assertThat(page.valeurMotDePasse()).isEqualTo("Valeur-Fictive-123");

        page.basculerMotDePasse();
        attente().until(d -> "password".equals(page.typeChampMotDePasse()));
        assertThat(page.ariaPressedBascule()).isEqualTo("false");
        assertThat(page.valeurMotDePasse()).isEqualTo("Valeur-Fictive-123");
    }
}
