package tn.kine.patient.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** ADR-015 : normalisation de la colonne recherche et des mots saisis. Données fictives uniquement. */
class NormalisationRechercheTest {

    @Test
    void casse_accents_et_espaces_multiples_donnent_le_meme_resultat() {
        String a = NormalisationRecherche.champRecherche("Ben Salah", "Exemple", "00 000 123");
        String b = NormalisationRecherche.champRecherche("BEN  SALAH", "exemple", "00000123");
        String c = NormalisationRecherche.champRecherche("bén sâlah", "Éxèmple", "00-000-123");
        assertThat(a).isEqualTo("ben salah exemple 00000123");
        assertThat(b).isEqualTo(a);
        assertThat(c).isEqualTo(a);
    }

    @Test
    void le_telephone_est_reduit_aux_chiffres() {
        assertThat(NormalisationRecherche.champRecherche("Nom", "Prenom", "+216 (00) 000.123")).isEqualTo("nom prenom 21600000123");
    }

    @Test
    void les_marques_arabes_tashkeel_et_tatweel_sont_supprimees() {
        String avecMarques = "تَجْرِيبِـي";
        assertThat(NormalisationRecherche.normaliser(avecMarques)).isEqualTo("تجريبي");
        assertThat(NormalisationRecherche.champRecherche("تَجْرِيبِي", "سلمى", "0")).isEqualTo("تجريبي سلمى 0");
    }

    @Test
    void les_mots_saisis_sont_normalises_et_separes() {
        assertThat(NormalisationRecherche.mots("ben sal")).containsExactly("ben", "sal");
        assertThat(NormalisationRecherche.mots("  BÉN   ")).containsExactly("ben");
        assertThat(NormalisationRecherche.mots("")).isEmpty();
        assertThat(NormalisationRecherche.mots(null)).isEmpty();
        assertThat(NormalisationRecherche.mots("   ")).isEmpty();
    }

    @Test
    void un_mot_de_forme_telephone_est_reduit_aux_chiffres() {
        assertThat(NormalisationRecherche.mots("+216 12-345")).containsExactly("216", "12345");
    }

    @Test
    void les_jokers_like_sont_echappes() {
        assertThat(NormalisationRecherche.echapperLike("50%_\\")).isEqualTo("50\\%\\_\\\\");
        assertThat(NormalisationRecherche.mots("100%")).isEqualTo(List.of("100%"));
    }
}
