package tn.kine.utilisateur.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class VerrouillageTest {

    static final Instant T0 = Instant.parse("2026-11-15T10:00:00Z");

    Utilisateur compte() {
        return Utilisateur.creer(UUID.randomUUID(), "kine@example.test", "Demo", "Kine", "{bcrypt}x", Role.KINE, false, T0);
    }

    @Test
    void quatre_echecs_ne_verrouillent_pas() {
        Utilisateur u = compte();
        for (int i = 0; i < 4; i++) {
            assertThat(u.enregistrerEchec(T0)).isFalse();
        }
        assertThat(u.estVerrouille(T0)).isFalse();
        assertThat(u.getTentativesEchec()).isEqualTo(4);
    }

    @Test
    void le_cinquieme_echec_verrouille_quinze_minutes() {
        Utilisateur u = compte();
        for (int i = 0; i < 4; i++) u.enregistrerEchec(T0);
        assertThat(u.enregistrerEchec(T0)).isTrue();
        assertThat(u.estVerrouille(T0.plusSeconds(1))).isTrue();
        assertThat(u.getVerrouilleJusquA()).isEqualTo(T0.plus(Duration.ofMinutes(15)));
        assertThat(u.estVerrouille(T0.plus(Duration.ofMinutes(14)))).isTrue();
    }

    @Test
    void un_succes_remet_le_compteur_a_zero() {
        Utilisateur u = compte();
        for (int i = 0; i < 4; i++) u.enregistrerEchec(T0);
        u.enregistrerSucces(T0);
        assertThat(u.getTentativesEchec()).isZero();
        assertThat(u.getDerniereConnexion()).isEqualTo(T0);
        for (int i = 0; i < 4; i++) assertThat(u.enregistrerEchec(T0)).isFalse();
    }

    @Test
    void un_verrou_expire_autorise_a_nouveau_la_connexion() {
        Utilisateur u = compte();
        for (int i = 0; i < 5; i++) u.enregistrerEchec(T0);
        assertThat(u.estVerrouille(T0.plus(Duration.ofMinutes(15)).plusSeconds(1))).isFalse();
    }

    @Test
    void deverrouiller_efface_verrou_et_compteur() {
        Utilisateur u = compte();
        for (int i = 0; i < 5; i++) u.enregistrerEchec(T0);
        u.deverrouiller();
        assertThat(u.estVerrouille(T0)).isFalse();
        assertThat(u.getTentativesEchec()).isZero();
    }
}
