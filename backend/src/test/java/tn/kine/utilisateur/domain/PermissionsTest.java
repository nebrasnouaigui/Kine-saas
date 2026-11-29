package tn.kine.utilisateur.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static tn.kine.utilisateur.domain.Permission.*;
import static tn.kine.utilisateur.domain.Role.KINE;
import static tn.kine.utilisateur.domain.Role.SECRETAIRE;

import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Matrice ADR-005 (hypothèse H11, provisoire). Pour la changer : modifier Permissions ET ce tableau. */
class PermissionsTest {

    static Stream<Arguments> matrice() {
        return Stream.of(
                Arguments.of(UTILISATEUR_GERER, true, false),
                Arguments.of(AUDIT_LIRE, true, false),
                Arguments.of(PATIENT_LIRE, true, true),
                Arguments.of(PATIENT_ECRIRE, true, true),
                Arguments.of(CONSENTEMENT_ECRIRE, true, true),
                Arguments.of(AGENDA_LIRE, true, true),
                Arguments.of(AGENDA_ECRIRE, true, true),
                Arguments.of(PRISE_EN_CHARGE_LIRE, true, true),
                Arguments.of(PRISE_EN_CHARGE_ECRIRE, true, false),
                Arguments.of(CLINIQUE_LIRE, true, false),
                Arguments.of(CLINIQUE_ECRIRE, true, false),
                Arguments.of(ENCAISSER, true, true),
                Arguments.of(BORDEREAU_GERER, true, false),
                Arguments.of(CABINET_PARAMETRER, true, false),
                // S6a (ADR-005 v0.4, décision du CEO) : annuler un paiement, émettre un avoir, corriger un encaissement = KINE seulement
                Arguments.of(ENCAISSEMENT_ANNULER, true, false),
                // S6b (ADR-005 v0.5, ADR-029 point 7, S6b-7) : documents CNAM et mémoire de séances = KINE seulement. Pour ouvrir ces routes à une secrétaire
                // (cabinet avec secrétaire qui prépare les dossiers CNAM), changer UNE ligne de Permissions et la ligne correspondante de ce tableau.
                Arguments.of(FACTURE_PEC_GERER, true, false),
                Arguments.of(MEMOIRE_SEANCES_LIRE, true, false),
                // S7a (ADR-005 v0.6, ADR-031 point 10, L1.14) : la déclaration CNAM = KINE seulement. Ouvrir ces routes à une secrétaire = UNE ligne de Permissions et cette ligne,
                // sans accorder FACTURE_PEC_GERER ni MEMOIRE_SEANCES_LIRE (les impressions en lot du lot 2 exigent les deux permissions).
                Arguments.of(DECLARATION_GERER, true, false));
    }

    @ParameterizedTest(name = "{0} : kine={1}, secretaire={2}")
    @MethodSource("matrice")
    void matrice_des_permissions(Permission permission, boolean kine, boolean secretaire) {
        assertThat(Permissions.pour(KINE).contains(permission)).as("KINE").isEqualTo(kine);
        assertThat(Permissions.pour(SECRETAIRE).contains(permission)).as("SECRETAIRE").isEqualTo(secretaire);
    }

    @org.junit.jupiter.api.Test
    void la_matrice_couvre_toutes_les_permissions() {
        assertThat(matrice().count()).isEqualTo(Permission.values().length);
    }
}
