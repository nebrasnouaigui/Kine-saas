package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.AbstractIntegrationTest;

/** ADR-021 : Hibernate instancie les convertisseurs avec leur AesGcmCipher ; la colonne SQL ne contient jamais le clair. */
class ConverterJpaTest extends AbstractIntegrationTest {

    static final String CLAIR = "01234567-FICTIF";

    @Autowired ConverterProbeRepository repo;

    @AfterEach
    void nettoyer() {
        proprietaire().update("delete from converter_probe");
    }

    private String brut(String colonne, UUID id) {
        return proprietaire().queryForObject("select " + colonne + " from converter_probe where id = ?", String.class, id);
    }

    @Test
    void colonnes_chiffrees_en_v2_et_relues_en_clair() {
        UUID id = repo.save(new ConverterProbe(CLAIR, "AFF-FICTIVE-1", "TOTP-FICTIF")).getId();
        assertThat(brut("piece", id)).startsWith("v2:").doesNotContain(CLAIR);
        assertThat(brut("affiliation", id)).startsWith("v2:").doesNotContain("AFF-FICTIVE-1");
        assertThat(brut("secret", id)).startsWith("v2:").doesNotContain("TOTP-FICTIF");
        ConverterProbe relu = repo.findById(id).orElseThrow();
        assertThat(relu.getPiece()).isEqualTo(CLAIR);
        assertThat(relu.getAffiliation()).isEqualTo("AFF-FICTIVE-1");
        assertThat(relu.getSecret()).isEqualTo("TOTP-FICTIF");
    }

    @Test
    void valeurs_nulles_restent_nulles() {
        UUID id = repo.save(new ConverterProbe(null, null, null)).getId();
        assertThat(brut("piece", id)).isNull();
        assertThat(repo.findById(id).orElseThrow().getPiece()).isNull();
    }

    @Test
    void un_chiffre_colle_dans_une_autre_colonne_echoue_a_la_lecture() {
        UUID id = repo.save(new ConverterProbe(CLAIR, "AFF-FICTIVE-1", null)).getId();
        proprietaire().update("update converter_probe set affiliation = piece where id = ?", id);
        assertThatThrownBy(() -> repo.findById(id)).hasStackTraceContaining("IllegalStateException")
                .satisfies(e -> assertThat(String.valueOf(e.getMessage())).doesNotContain(CLAIR));
    }

    @Test
    void aucune_donnee_v1_n_existe_en_base() {
        // Contrôle exigé par ADR-021 avant la suppression du décodeur v1 : à rejouer sur toute base de démo persistante existante.
        assertThat(proprietaire().queryForObject("select count(*) from utilisateur where mfa_secret_chiffre like 'v1:%'", Integer.class)).isZero();
        assertThat(proprietaire().queryForObject("select count(*) from converter_probe where piece like 'v1:%' or affiliation like 'v1:%' or secret like 'v1:%'", Integer.class)).isZero();
    }
}
