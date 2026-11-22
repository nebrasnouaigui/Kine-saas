package tn.kine.archi;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Complète la règle ArchUnit {@code aucunTypeDecimal} (ADR-009) : le bytecode ne type pas les variables locales, donc on lit les SOURCES des
 * paquets de montants. Les commentaires et Javadoc sont ignorés (ils peuvent expliquer l'interdiction) ; les chaînes de caractères aussi.
 */
class SourcesSansDecimalTest {

    private static final Pattern INTERDIT = Pattern.compile("\\b(double|float|BigDecimal|Double|Float)\\b");
    private static final List<Path> PAQUETS = List.of(Path.of("src/main/java/tn/kine/facturation"), Path.of("src/main/java/tn/kine/commun/montant"),
            Path.of("src/main/java/tn/kine/commun/numerotation"));

    static String sansCommentairesNiChaines(String source) {
        String sansBlocs = source.replaceAll("(?s)/\\*.*?\\*/", " ");
        StringBuilder sb = new StringBuilder();
        for (String ligne : sansBlocs.split("\n")) {
            int c = ligne.indexOf("//");
            sb.append(c >= 0 ? ligne.substring(0, c) : ligne).append('\n');
        }
        return sb.toString().replaceAll("\"(\\\\.|[^\"\\\\])*\"", "\"\"");
    }

    @Test
    void le_nettoyeur_ignore_commentaires_et_chaines_mais_garde_le_code() {
        String s = "// double ici\n/* float là */ long a = 1; String t = \"BigDecimal\"; double b = 2; /** Javadoc Double */";
        String net = sansCommentairesNiChaines(s);
        assertThat(INTERDIT.matcher(net).results().map(m -> m.group()).toList()).containsExactly("double");
    }

    @Test
    void aucune_source_des_paquets_de_montants_n_utilise_un_type_decimal() throws IOException {
        List<String> violations = new ArrayList<>();
        int fichiers = 0;
        for (Path paquet : PAQUETS) {
            if (!Files.isDirectory(paquet)) continue;
            try (Stream<Path> s = Files.walk(paquet)) {
                for (Path f : s.filter(p -> p.toString().endsWith(".java")).toList()) {
                    fichiers++;
                    String net = sansCommentairesNiChaines(Files.readString(f));
                    INTERDIT.matcher(net).results().forEach(m -> violations.add(f + " : " + m.group()));
                }
            }
        }
        assertThat(fichiers).as("des sources de montants sont bien analysées").isGreaterThan(0);
        assertThat(violations).isEmpty();
    }
}
