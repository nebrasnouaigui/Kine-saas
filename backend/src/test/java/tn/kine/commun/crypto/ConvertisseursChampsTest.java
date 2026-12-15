package tn.kine.commun.crypto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;

/** ADR-021 point 3 : un convertisseur par colonne, contextes uniques et figés. */
class ConvertisseursChampsTest {

    final AesGcmCipher cipher = new AesGcmCipher("k1", Map.of("k1", CryptoTest.CLE));

    /** Toutes les sous-classes de production, trouvées par balayage du classpath (une nouvelle sous-classe est donc couverte d'office). */
    private List<ChampChiffreConverter> convertisseurs() throws Exception {
        ClassPathScanningCandidateComponentProvider scan = new ClassPathScanningCandidateComponentProvider(false);
        scan.addIncludeFilter(new AssignableTypeFilter(ChampChiffreConverter.class));
        List<ChampChiffreConverter> r = new ArrayList<>();
        for (BeanDefinition d : scan.findCandidateComponents("tn.kine")) {
            Class<?> c = Class.forName(d.getBeanClassName());
            if (Modifier.isAbstract(c.getModifiers())) continue;
            r.add((ChampChiffreConverter) c.getDeclaredConstructor(AesGcmCipher.class).newInstance(cipher));
        }
        return r;
    }

    @Test
    void les_contextes_figes_par_l_adr_existent_et_sont_tous_distincts() throws Exception {
        List<String> contextes = convertisseurs().stream().map(ChampChiffreConverter::contexte).toList();
        assertThat(contextes).doesNotHaveDuplicates().contains("patient.numero_piece", "patient.numero_affiliation",
                "prise_en_charge.affiliation_racine", "prise_en_charge.affiliation_cle", "prise_en_charge.nom_assure",
                "utilisateur.mfa_secret_chiffre");
        assertThat(contextes).allMatch(c -> c.matches("[a-z_]+\\.[a-z_]+"));
    }

    @Test
    void chaque_sous_classe_est_un_convertisseur_jpa_sans_application_automatique() throws Exception {
        List<ChampChiffreConverter> liste = convertisseurs();
        assertThat(liste).isNotEmpty();
        for (ChampChiffreConverter c : liste) {
            jakarta.persistence.Converter a = c.getClass().getAnnotation(jakarta.persistence.Converter.class);
            assertThat(a).as(c.getClass().getName()).isNotNull();
            assertThat(a.autoApply()).as(c.getClass().getName()).isFalse();
        }
    }

    @Test
    void aller_retour_et_valeur_stockee_sans_clair() {
        PieceIdentiteConverter c = new PieceIdentiteConverter(cipher);
        String stocke = c.convertToDatabaseColumn("01234567");
        assertThat(stocke).startsWith("v2:").doesNotContain("01234567");
        assertThat(c.convertToEntityAttribute(stocke)).isEqualTo("01234567");
        assertThat(c.convertToDatabaseColumn(null)).isNull();
        assertThat(c.convertToEntityAttribute(null)).isNull();
    }

    @Test
    void un_chiffre_d_une_colonne_refuse_dans_une_autre() {
        String stocke = new PieceIdentiteConverter(cipher).convertToDatabaseColumn("01234567");
        assertThatThrownBy(() -> new AffiliationPatientConverter(cipher).convertToEntityAttribute(stocke)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new SecretTotpConverter(cipher).convertToEntityAttribute(stocke)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void le_contexte_est_bien_celui_de_la_colonne() {
        assertThat(new PieceIdentiteConverter(cipher).contexte()).isEqualTo("patient.numero_piece");
        String stocke = cipher.chiffrer("x", "patient.numero_piece");
        assertThat(new PieceIdentiteConverter(cipher).convertToEntityAttribute(stocke)).isEqualTo("x");
    }
}
