package tn.kine.declaration.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tn.kine.declaration.domain.StatutDeclaration;
import tn.kine.declaration.service.ReglesDeclaration.FenetreDepot;

/**
 * S7a T5 (plan 4, L2.4) : la table des transitions d'une déclaration, UNE seule classe pure (aucun {@code if} de statut ailleurs). SEIZE couples (de, vers) sur quatre statuts :
 * TROIS valides (BROUILLON vers CONFIRMEE, CONFIRMEE vers DEPOSEE, DEPOSEE vers TERMINEE), TREIZE refusés (saut, retour, répétition, sortie de TERMINEE). Puis la fenêtre de la date de
 * dépôt (jamais dans le futur, jamais avant le jour de la confirmation). Le test d'API des mêmes couples (rien d'écrit ni d'audité) est {@code TransitionsMachineApiTest}.
 */
class ReglesDeclarationTest {

    private static final Set<String> VALIDES = Set.of("BROUILLON>CONFIRMEE", "CONFIRMEE>DEPOSEE", "DEPOSEE>TERMINEE");

    static Stream<Arguments> seizeCouples() {
        return Stream.of(StatutDeclaration.values()).flatMap(de -> Stream.of(StatutDeclaration.values()).map(vers -> Arguments.of(de, vers, VALIDES.contains(de + ">" + vers))));
    }

    @ParameterizedTest(name = "{0} vers {1} : autorisée = {2}")
    @MethodSource("seizeCouples")
    void chacun_des_16_couples_est_autorise_ou_refuse_selon_la_table(StatutDeclaration de, StatutDeclaration vers, boolean attendu) {
        assertThat(ReglesDeclaration.transitionAutorisee(de, vers)).isEqualTo(attendu);
    }

    @Test
    void la_table_compte_exactement_3_couples_valides_et_13_refuses() {
        long valides = seizeCouples().filter(a -> (boolean) a.get()[2]).count();
        assertThat(seizeCouples().count()).isEqualTo(16);
        assertThat(valides).isEqualTo(3);
        long autorises = 0;
        for (StatutDeclaration de : StatutDeclaration.values()) for (StatutDeclaration vers : StatutDeclaration.values()) if (ReglesDeclaration.transitionAutorisee(de, vers)) autorises++;
        assertThat(autorises).isEqualTo(3);
    }

    @Test
    void terminer_n_est_possible_que_depuis_deposee_hypothese_h7a_3_a_confirmer() {
        assertThat(EnumSet.allOf(StatutDeclaration.class).stream().filter(ReglesDeclaration::peutTerminer)).containsExactly(StatutDeclaration.DEPOSEE);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- fenêtre de la date de dépôt

    private static final LocalDate CONFIRMATION = LocalDate.parse("2026-12-03");
    private static final LocalDate AUJOURDHUI = LocalDate.parse("2026-12-07");

    @Test
    void la_fenetre_va_du_jour_de_la_confirmation_a_aujourd_hui_bornes_comprises() {
        FenetreDepot f = ReglesDeclaration.fenetreDepot(CONFIRMATION, AUJOURDHUI);
        assertThat(f.min()).isEqualTo(CONFIRMATION);
        assertThat(f.max()).isEqualTo(AUJOURDHUI);
        assertThat(ReglesDeclaration.dateDepotAcceptable(CONFIRMATION, f)).as("le jour même de la confirmation").isTrue();
        assertThat(ReglesDeclaration.dateDepotAcceptable(AUJOURDHUI, f)).as("aujourd'hui").isTrue();
        assertThat(ReglesDeclaration.dateDepotAcceptable(LocalDate.parse("2026-12-05"), f)).isTrue();
    }

    @Test
    void une_date_avant_la_confirmation_ou_dans_le_futur_est_refusee_a_un_jour_pres() {
        FenetreDepot f = ReglesDeclaration.fenetreDepot(CONFIRMATION, AUJOURDHUI);
        assertThat(ReglesDeclaration.dateDepotAcceptable(CONFIRMATION.minusDays(1), f)).as("la veille de la confirmation").isFalse();
        assertThat(ReglesDeclaration.dateDepotAcceptable(AUJOURDHUI.plusDays(1), f)).as("demain").isFalse();
    }
}
