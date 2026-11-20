package tn.kine.patient.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.kine.commun.crypto.CleFictives;
import tn.kine.commun.crypto.DomaineIndex;
import tn.kine.commun.crypto.Hmac;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.service.DetecteurDoublon.ChampEnDoublon;
import tn.kine.patient.service.DetecteurDoublon.FicheIndexee;

/** S2-5, S2-8, S2-9, S2-11 : règle de doublon (plan 2.3), une ligne par cas. Aucune donnée réelle. */
class DetecteurDoublonTest {

    private static String nul(String s) {
        return "NUL".equals(s) ? null : s;
    }

    private static TypeAssure type(String s) {
        return nul(s) == null ? null : TypeAssure.valueOf(s);
    }

    private static FicheIndexee fiche(String piece, String affiliation, TypeAssure type) {
        return new FicheIndexee(UUID.randomUUID(), piece, affiliation, type);
    }

    /** nouvelle (pièce, affiliation, type) puis existante (pièce, affiliation, type), champs attendus (vide = aucun), libellé. */
    @ParameterizedTest(name = "[{index}] {7}")
    @CsvSource(delimiter = '|', value = {
            "P1|NUL|NUL|P1|NUL|NUL|PIECE|pièce identique, même type",
            "P1|NUL|NUL|P2|NUL|NUL|NONE|pièces différentes",
            "P1|A1|ASSURE_PRINCIPAL|P2|A1|ASSURE_PRINCIPAL|AFFILIATION|principal contre principal",
            "P1|A1|AYANT_DROIT|P2|A1|ASSURE_PRINCIPAL|NONE|ayant droit contre principal : rien",
            "P1|A1|ASSURE_PRINCIPAL|P2|A1|AYANT_DROIT|NONE|principal contre ayant droit seul : rien",
            "P1|A1|NUL|P2|A1|ASSURE_PRINCIPAL|AFFILIATION|type inconnu contre principal",
            "P1|A1|NUL|P2|A1|AYANT_DROIT|NONE|type inconnu contre ayant droit seul : rien",
            "P1|A1|ASSURE_PRINCIPAL|P2|A1|NUL|AFFILIATION|principal contre type inconnu (traité en principal)",
            "P1|NUL|NUL|P2|NUL|NUL|NONE|affiliation absente des deux : jamais de doublon",
            "P1|NUL|ASSURE_PRINCIPAL|P2|A1|ASSURE_PRINCIPAL|NONE|affiliation absente de la fiche créée : rien",
            "P1|A1|AYANT_DROIT|P1|A1|ASSURE_PRINCIPAL|PIECE|ayant droit de même pièce : la pièce reste signalée",
            "P1|A1|ASSURE_PRINCIPAL|P1|A1|ASSURE_PRINCIPAL|AFFILIATION,PIECE|pièce et affiliation",
            "NUL|NUL|NUL|NUL|NUL|NUL|NONE|aucune pièce des deux côtés : jamais comparées",
            "P1|A1|AYANT_DROIT|P2|A1|AYANT_DROIT|NONE|deux ayants droit de même affiliation",
    })
    void matrice(String pieceN, String affN, String typeN, String pieceE, String affE, String typeE, String attendus, String libelle) {
        Set<ChampEnDoublon> attendu = attendus.equals("NONE") ? Set.of()
                : Arrays.stream(attendus.split(",")).map(ChampEnDoublon::valueOf).collect(Collectors.toSet());
        FicheIndexee nouvelle = fiche(nul(pieceN), nul(affN), type(typeN));
        FicheIndexee existante = fiche(nul(pieceE), nul(affE), type(typeE));
        assertThat(DetecteurDoublon.champsEnDoublon(nouvelle, existante)).as(libelle).isEqualTo(attendu);
    }

    @Test
    void un_cin_et_un_passeport_de_meme_valeur_ne_sont_jamais_en_doublon() {
        Hmac hmac = new Hmac(CleFictives.INDEX_TEST);
        UUID cabinet = UUID.randomUUID();
        FicheIndexee cin = fiche(hmac.indexAveugle(cabinet, DomaineIndex.CIN, "00000001"), null, null);
        FicheIndexee passeport = fiche(hmac.indexAveugle(cabinet, DomaineIndex.PASSEPORT, "00000001"), null, null);
        FicheIndexee cinBis = fiche(hmac.indexAveugle(cabinet, DomaineIndex.CIN, "0000 0001"), null, null);
        assertThat(DetecteurDoublon.champsEnDoublon(cin, passeport)).isEmpty();
        assertThat(DetecteurDoublon.champsEnDoublon(cin, cinBis)).containsExactly(ChampEnDoublon.PIECE);
    }

    @Test
    void une_fiche_n_est_pas_son_propre_doublon() {
        FicheIndexee f = fiche("P1", "A1", TypeAssure.ASSURE_PRINCIPAL);
        assertThat(DetecteurDoublon.champsEnDoublon(f, f)).isEmpty();
    }
}
