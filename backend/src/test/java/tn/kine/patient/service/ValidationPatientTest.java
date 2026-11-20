package tn.kine.patient.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.patient.TypeAssure;
import tn.kine.patient.TypePiece;
import tn.kine.patient.service.PolitiquePatient.Exigence;

/** S2-2, S2-12 : validation métier, dont la table des champs obligatoires de PolitiquePatient (provisoire). Données fictives. */
class ValidationPatientTest {

    private static final LocalDate AUJOURDHUI = LocalDate.of(2026, 11, 15);
    private static final PolitiquePatient DEFAUT = new PolitiquePatient();

    private static DonneesPatient complet() {
        return new DonneesPatient("Fictif", "Amel", LocalDate.of(1990, 1, 1), "00 000 101", "1 rue Imaginaire", TypePiece.CIN, "00000001",
                "99000001", TypeAssure.ASSURE_PRINCIPAL, "lombalgie (exemple)", "Dr Imaginaire");
    }

    private static DonneesPatient minimal() {
        return new DonneesPatient("Fictif", "Amel", null, "00000101", null, null, null, null, null, null, null);
    }

    private static List<ErreurChamp> valider(PolitiquePatient p, DonneesPatient d) {
        return ValidationPatient.valider(p, d, AUJOURDHUI);
    }

    private static List<String> codes(List<ErreurChamp> e) {
        return e.stream().map(x -> x.field() + ":" + x.code()).toList();
    }

    @Test
    void une_fiche_complete_et_une_fiche_minimale_sont_valides_avec_la_politique_par_defaut() {
        assertThat(valider(DEFAUT, complet())).isEmpty();
        assertThat(valider(DEFAUT, minimal())).isEmpty();
    }

    /** La politique par défaut exige exactement nom, prénom et téléphone. */
    @ParameterizedTest
    @CsvSource({"NOM,nom", "PRENOM,prenom", "TELEPHONE,telephone"})
    void champs_obligatoires_par_defaut(Exigence exigence, String champ) {
        assertThat(DEFAUT.obligatoires()).containsExactlyInAnyOrder(Exigence.NOM, Exigence.PRENOM, Exigence.TELEPHONE);
        DonneesPatient d = switch (exigence) {
            case NOM -> new DonneesPatient("  ", "Amel", null, "00000101", null, null, null, null, null, null, null);
            case PRENOM -> new DonneesPatient("Fictif", null, null, "00000101", null, null, null, null, null, null, null);
            default -> new DonneesPatient("Fictif", "Amel", null, "", null, null, null, null, null, null, null);
        };
        assertThat(codes(valider(DEFAUT, d))).containsExactly(champ + ":REQUIRED");
    }

    @Test
    void les_trois_champs_manquants_donnent_une_erreur_par_champ_dans_l_ordre() {
        assertThat(codes(valider(DEFAUT, new DonneesPatient(null, null, null, null, null, null, null, null, null, null, null))))
                .containsExactly("nom:REQUIRED", "prenom:REQUIRED", "telephone:REQUIRED");
    }

    @Test
    void piece_prescripteur_et_pathologie_sont_signales_et_non_obligatoires_par_defaut() {
        assertThat(DEFAUT.obligatoires()).doesNotContain(Exigence.PIECE_IDENTITE, Exigence.PRESCRIPTEUR_OU_PATHOLOGIE);
        assertThat(DEFAUT.signalees()).containsExactlyInAnyOrder(Exigence.PIECE_IDENTITE, Exigence.PRESCRIPTEUR_OU_PATHOLOGIE);
    }

    /** Changer la politique casse exactement les cas voulus : pièce et prescripteur/pathologie deviennent obligatoires. */
    @Test
    void si_la_piece_et_le_prescripteur_deviennent_obligatoires() {
        PolitiquePatient stricte = new PolitiquePatient(EnumSet.allOf(Exigence.class), Set.of());
        assertThat(codes(valider(stricte, minimal())))
                .containsExactly("typePiece:REQUIRED", "numeroPiece:REQUIRED", "medecinPrescripteur:REQUIRED", "pathologie:REQUIRED");
        assertThat(valider(stricte, complet())).isEmpty();
        // la pathologie seule suffit à satisfaire « prescripteur ou pathologie »
        DonneesPatient pathologieSeule = new DonneesPatient("Fictif", "Amel", null, "00000101", null, TypePiece.CIN, "00000001", null, null,
                "lombalgie (exemple)", null);
        assertThat(valider(stricte, pathologieSeule)).isEmpty();
    }

    @Test
    void type_de_piece_sans_numero_et_numero_sans_type_sont_refuses() {
        DonneesPatient typeSeul = new DonneesPatient("Fictif", "Amel", null, "00000101", null, TypePiece.PASSEPORT, null, null, null, null, null);
        DonneesPatient numeroSeul = new DonneesPatient("Fictif", "Amel", null, "00000101", null, null, "XX000006", null, null, null, null);
        assertThat(codes(valider(DEFAUT, typeSeul))).containsExactly("numeroPiece:REQUIRED");
        assertThat(codes(valider(DEFAUT, numeroSeul))).containsExactly("typePiece:REQUIRED");
    }

    @Test
    void un_numero_de_piece_blanc_vaut_absent() {
        DonneesPatient d = new DonneesPatient("Fictif", "Amel", null, "00000101", null, null, "   ", null, null, null, null);
        assertThat(valider(DEFAUT, d)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"1234,INVALID_LENGTH", "123456789012345678901,INVALID_LENGTH", "'12 34-5/6',OK", "12@45678,INVALID_FORMAT"})
    void formats_de_numero_de_piece(String numero, String attendu) {
        DonneesPatient d = new DonneesPatient("Fictif", "Amel", null, "00000101", null, TypePiece.CIN, numero, null, null, null, null);
        if (attendu.equals("OK")) assertThat(valider(DEFAUT, d)).isEmpty();
        else assertThat(codes(valider(DEFAUT, d))).containsExactly("numeroPiece:" + attendu);
    }

    @Test
    void longueurs_maximales() {
        DonneesPatient d = new DonneesPatient("x".repeat(101), "y".repeat(101), null, "0".repeat(31), "a".repeat(301), null, null,
                "9".repeat(31), null, "p".repeat(501), "m".repeat(201));
        assertThat(codes(valider(DEFAUT, d))).containsExactly("nom:INVALID_LENGTH", "prenom:INVALID_LENGTH", "telephone:INVALID_LENGTH",
                "adresse:INVALID_LENGTH", "numeroAffiliation:INVALID_LENGTH", "medecinPrescripteur:INVALID_LENGTH", "pathologie:INVALID_LENGTH");
    }

    @ParameterizedTest
    @CsvSource({"00 000 101,OK", "+216 (71) 000.101,OK", "12345,INVALID_FORMAT", "abcdefgh,INVALID_FORMAT", "0000 0101 x,INVALID_FORMAT"})
    void format_souple_du_telephone(String telephone, String attendu) {
        DonneesPatient d = new DonneesPatient("Fictif", "Amel", null, telephone, null, null, null, null, null, null, null);
        if (attendu.equals("OK")) assertThat(valider(DEFAUT, d)).isEmpty();
        else assertThat(codes(valider(DEFAUT, d))).containsExactly("telephone:" + attendu);
    }

    @Test
    void naissance_dans_le_futur_refusee_aujourd_hui_acceptee() {
        DonneesPatient futur = new DonneesPatient("Fictif", "Amel", AUJOURDHUI.plusDays(1), "00000101", null, null, null, null, null, null, null);
        DonneesPatient aujourdhui = new DonneesPatient("Fictif", "Amel", AUJOURDHUI, "00000101", null, null, null, null, null, null, null);
        assertThat(codes(valider(DEFAUT, futur))).containsExactly("dateNaissance:DATE_FUTURE");
        assertThat(valider(DEFAUT, aujourdhui)).isEmpty();
    }

    @Test
    void l_affiliation_et_le_type_d_assure_restent_facultatifs() {
        DonneesPatient typeSansAffiliation = new DonneesPatient("Fictif", "Amel", null, "00000101", null, null, null, null, TypeAssure.AYANT_DROIT,
                null, null);
        assertThat(valider(DEFAUT, minimal())).isEmpty();
        assertThat(valider(DEFAUT, typeSansAffiliation)).isEmpty();
    }
}
