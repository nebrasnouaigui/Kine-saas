package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Base64;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** B3 : clés FICTIVES stables pour demo et test, de sorte qu'une base de démo persistante reste lisible après redémarrage. */
class CleFictivesTest {

    private static String lire(String fichier, String propriete) throws Exception {
        for (PropertySource<?> ps : new YamlPropertySourceLoader().load(fichier, new ClassPathResource(fichier))) {
            Object v = ps.getProperty(propriete);
            if (v != null) return v.toString();
        }
        return null;
    }

    @Test
    void le_profil_demo_fixe_des_cles_valides_et_connues_comme_fictives() throws Exception {
        String donnees = lire("application-demo.yml", "kine.crypto.data-key-v1");
        String index = lire("application-demo.yml", "kine.crypto.bidx-key-v1");
        assertThat(donnees).isEqualTo(CleFictives.DONNEES_DEMO);
        assertThat(index).isEqualTo(CleFictives.INDEX_DEMO);
        assertThat(Base64.getDecoder().decode(donnees)).hasSize(32);
        assertThat(Base64.getDecoder().decode(index)).hasSize(32);
        assertThat(donnees).isNotEqualTo(index);
    }

    @Test
    void le_profil_test_fixe_des_cles_connues_comme_fictives() throws Exception {
        assertThat(lire("application-test.yml", "kine.crypto.data-key-v1")).isEqualTo(CleFictives.DONNEES_TEST);
        assertThat(lire("application-test.yml", "kine.crypto.bidx-key-v1")).isEqualTo(CleFictives.INDEX_TEST);
    }

    @Test
    void les_quatre_cles_fictives_sont_toutes_differentes() {
        assertThat(Set.of(CleFictives.DONNEES_DEMO, CleFictives.INDEX_DEMO, CleFictives.DONNEES_TEST, CleFictives.INDEX_TEST)).hasSize(4);
    }

    @Test
    void apres_un_redemarrage_les_champs_chiffres_et_les_index_restent_lisibles() throws Exception {
        String donnees = lire("application-demo.yml", "kine.crypto.data-key-v1");
        String idx = lire("application-demo.yml", "kine.crypto.bidx-key-v1");
        UUID cabinet = UUID.randomUUID();

        CryptoConfig avant = new CryptoConfig();
        String chiffre = avant.aesGcmCipher(donnees, "demo").chiffrer("01234567", "patient.numero_piece");
        String index = avant.hmac(idx, "demo").indexAveugle(cabinet, DomaineIndex.CIN, "01234567");

        CryptoConfig apres = new CryptoConfig(); // « redémarrage » : nouveaux objets, mêmes propriétés
        assertThat(apres.aesGcmCipher(donnees, "demo").dechiffrer(chiffre, "patient.numero_piece")).isEqualTo("01234567");
        assertThat(apres.hmac(idx, "demo").indexAveugle(cabinet, DomaineIndex.CIN, "01234567")).isEqualTo(index);
    }

    @Test
    void les_cles_fictives_sont_reconnues() {
        assertThat(CleFictives.estFictive(CleFictives.DONNEES_DEMO)).isTrue();
        assertThat(CleFictives.estFictive(CleFictives.INDEX_TEST)).isTrue();
        assertThat(CleFictives.estFictive(CryptoTest.CLE)).isFalse();
        assertThat(CleFictives.estFictive(null)).isFalse();
        assertThat(CleFictives.estFictive(" " + CleFictives.DONNEES_DEMO + " ")).isTrue();
    }
}
