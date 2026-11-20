package tn.kine.patient.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.EnumSet;
import org.junit.jupiter.api.Test;
import tn.kine.patient.ChampManquant;
import tn.kine.patient.TypePiece;
import tn.kine.patient.domain.Patient;
import tn.kine.patient.domain.ValeursPatient;
import tn.kine.patient.service.PolitiquePatient.Exigence;

/** S2-14 (politique PROVISOIRE, décision du CEO en attente) et S2-11 : l'affiliation n'est jamais un champ manquant. */
class FicheCompletudeTest {

    private static final PolitiquePatient POLITIQUE = new PolitiquePatient();

    private static Patient fiche(TypePiece type, String piece, String affiliation, String medecin, String pathologie) {
        return Patient.creer(new ValeursPatient("Fictif", "Amel", null, "00000101", null, type, piece, piece == null ? null : "bidx-piece",
                affiliation, affiliation == null ? null : "bidx-aff", null, medecin, pathologie, "fictif amel 00000101"),
                Instant.parse("2026-11-15T10:00:00Z"));
    }

    @Test
    void piece_absente_seule() {
        assertThat(FicheCompletude.champsManquants(fiche(null, null, null, "Dr Imaginaire", null), POLITIQUE))
                .containsExactly(ChampManquant.PIECE_IDENTITE);
    }

    @Test
    void prescripteur_et_pathologie_absents() {
        assertThat(FicheCompletude.champsManquants(fiche(TypePiece.CIN, "00000001", null, null, null), POLITIQUE))
                .containsExactly(ChampManquant.PRESCRIPTEUR_OU_PATHOLOGIE);
    }

    @Test
    void la_pathologie_seule_suffit() {
        assertThat(FicheCompletude.champsManquants(fiche(TypePiece.CIN, "00000001", null, null, "lombalgie (exemple)"), POLITIQUE)).isEmpty();
    }

    @Test
    void le_prescripteur_seul_suffit() {
        assertThat(FicheCompletude.champsManquants(fiche(TypePiece.PASSEPORT, "XX000006", null, "Dr Imaginaire", null), POLITIQUE)).isEmpty();
    }

    @Test
    void les_deux_champs_manquent() {
        assertThat(FicheCompletude.champsManquants(fiche(null, null, null, null, null), POLITIQUE))
                .containsExactly(ChampManquant.PIECE_IDENTITE, ChampManquant.PRESCRIPTEUR_OU_PATHOLOGIE);
    }

    @Test
    void aucun_champ_manquant_quand_tout_est_renseigne() {
        assertThat(FicheCompletude.champsManquants(fiche(TypePiece.CIN, "00000001", "99000001", "Dr Imaginaire", "lombalgie (exemple)"), POLITIQUE))
                .isEmpty();
    }

    @Test
    void l_affiliation_absente_n_est_jamais_un_champ_manquant() {
        var manquants = FicheCompletude.champsManquants(fiche(TypePiece.CIN, "00000001", null, "Dr Imaginaire", "lombalgie (exemple)"), POLITIQUE);
        assertThat(manquants).isEmpty();
        assertThat(ChampManquant.values()).extracting(Enum::name).doesNotContain("AFFILIATION", "NUMERO_AFFILIATION");
    }

    @Test
    void un_champ_devenu_obligatoire_n_est_plus_signale() {
        PolitiquePatient stricte = new PolitiquePatient(
                EnumSet.of(Exigence.NOM, Exigence.PRENOM, Exigence.TELEPHONE, Exigence.PIECE_IDENTITE),
                EnumSet.of(Exigence.PRESCRIPTEUR_OU_PATHOLOGIE));
        assertThat(FicheCompletude.champsManquants(fiche(null, null, null, null, null), stricte))
                .containsExactly(ChampManquant.PRESCRIPTEUR_OU_PATHOLOGIE);
    }
}
