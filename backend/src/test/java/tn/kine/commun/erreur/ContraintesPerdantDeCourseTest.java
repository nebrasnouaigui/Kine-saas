package tn.kine.commun.erreur;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;

/** Filet de sécurité du BUG-1 : 40P01 et 40001 comptent comme une course perdue SEULEMENT via perdantDeCourseSurCreneau. */
class ContraintesPerdantDeCourseTest {

    private static Throwable enveloppe(String sqlState) {
        return new CannotAcquireLockException("x", new SQLException("detail sans donnee", sqlState));
    }

    @Test
    void deadlock_et_echec_de_serialisation_sont_une_course_perdue() {
        assertThat(Contraintes.perdantDeCourseSurCreneau(enveloppe("40P01"))).isTrue();
        assertThat(Contraintes.perdantDeCourseSurCreneau(enveloppe("40001"))).isTrue();
    }

    @Test
    void les_autres_erreurs_ne_le_sont_pas_et_creneauOccupe_reste_strict() {
        assertThat(Contraintes.perdantDeCourseSurCreneau(enveloppe("23505"))).isFalse();
        assertThat(Contraintes.perdantDeCourseSurCreneau(new IllegalStateException("x"))).isFalse();
        assertThat(Contraintes.creneauOccupe(enveloppe("40P01"))).isFalse();
        assertThat(Contraintes.perdantDeCourseSurCreneau(new RuntimeException(new SQLException("x", "40P01")))).isTrue();
    }
}
