package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.declaration.domain.StatutDeclaration;
import tn.kine.support.ClientHttp;

/**
 * S7a T5 (L2.4, plan 4) : la machine d'états PAR L'API. Pour chacun des quatre statuts de départ et chacun des trois gestes (confirmer, déposer, terminer) : le geste valide réussit
 * (3 cas), les NEUF autres répondent 409 TRANSITION_INTERDITE sans RIEN écrire (ni déclaration, ni lien, ni PEC, ni facture, ni compteur, ni audit). Les quatre couples « vers
 * BROUILLON » n'ont aucun geste : ils sont couverts par {@code ReglesDeclarationTest} (16 couples). Données fictives.
 */
class TransitionsMachineApiTest extends DeclarationTestBase {

    private enum Geste { CONFIRMER, DEPOSER, TERMINER }

    private ClientHttp kine;
    private UUID patient;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        leverModeEssai(cabinetA.id());
        kine = connecte(KINE_A);
        patient = patientDe(kine, "Amel");
    }

    /** Une déclaration d'une facture, amenée dans le statut demandé par les gestes de l'API. */
    private UUID enEtat(StatutDeclaration statut) throws Exception {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "13", LocalDate.parse("2026-12-01"));
        UUID d = declarationCreee(kine, "13");
        ajouter(kine, d, f.id()).andExpect(status().isOk());
        if (statut == StatutDeclaration.BROUILLON) return d;
        confirmerDeclaration(kine, d).andExpect(status().isOk());
        if (statut == StatutDeclaration.CONFIRMEE) return d;
        deposer(kine, d, null).andExpect(status().isOk());
        if (statut == StatutDeclaration.DEPOSEE) return d;
        cloturer(kine, d).andExpect(status().isOk());
        return d;
    }

    private ResultActions geste(Geste g, UUID d) throws Exception {
        return switch (g) {
            case CONFIRMER -> confirmerDeclaration(kine, d);
            case DEPOSER -> deposer(kine, d, null);
            case TERMINER -> cloturer(kine, d);
        };
    }

    private static StatutDeclaration cible(Geste g) {
        return switch (g) {
            case CONFIRMER -> StatutDeclaration.CONFIRMEE;
            case DEPOSER -> StatutDeclaration.DEPOSEE;
            case TERMINER -> StatutDeclaration.TERMINEE;
        };
    }

    static Stream<Arguments> douzeCombinaisons() {
        return Stream.of(StatutDeclaration.values()).flatMap(de -> Stream.of(Geste.values()).map(g -> Arguments.of(de, g)));
    }

    /** La table du plan, écrite ICI à part de la classe testée : les trois couples valides. */
    private static boolean valide(StatutDeclaration de, StatutDeclaration vers) {
        return (de == StatutDeclaration.BROUILLON && vers == StatutDeclaration.CONFIRMEE) || (de == StatutDeclaration.CONFIRMEE && vers == StatutDeclaration.DEPOSEE)
                || (de == StatutDeclaration.DEPOSEE && vers == StatutDeclaration.TERMINEE);
    }

    @ParameterizedTest(name = "{0} puis {1}")
    @MethodSource("douzeCombinaisons")
    void trois_gestes_reussissent_et_neuf_sont_des_transitions_interdites_sans_aucune_ecriture(StatutDeclaration de, Geste g) throws Exception {
        UUID d = enEtat(de);
        String avant = empreinte();
        if (valide(de, cible(g))) {
            geste(g, d).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(cible(g).name()));
            assertThat(empreinte()).as("un geste valide écrit").isNotEqualTo(avant);
            assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo(cible(g).name());
        } else {
            geste(g, d).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TRANSITION_INTERDITE"));
            assertThat(empreinte()).as("%s puis %s : refusé, RIEN d'écrit ni d'audité", de, g).isEqualTo(avant);
            assertThat(sql("select statut from declaration where id = ?", d)).isEqualTo(de.name());
        }
    }
}
