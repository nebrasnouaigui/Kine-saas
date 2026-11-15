package tn.kine.utilisateur.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class PolitiqueMotDePasseTest {

    @Test
    void refuse_moins_de_12_caracteres() {
        assertThat(PolitiqueMotDePasse.verifier("Court-123", "a@example.test")).contains("TROP_COURT");
        assertThat(PolitiqueMotDePasse.verifier("onze-chars!", "a@example.test")).contains("TROP_COURT");
    }

    @Test
    void refuse_un_mot_de_passe_egal_a_l_email_sans_tenir_compte_de_la_casse() {
        assertThat(PolitiqueMotDePasse.verifier("Kine.Demo@example.test", "kine.demo@example.test")).contains("EGAL_EMAIL");
    }

    @Test
    void accepte_un_mot_de_passe_conforme() {
        assertThat(PolitiqueMotDePasse.verifier("douze-caracteres-ok", "a@example.test")).isEqualTo(Optional.empty());
    }

    @Test
    void refuse_null_ou_vide() {
        assertThat(PolitiqueMotDePasse.verifier(null, "a@example.test")).contains("TROP_COURT");
    }
}
