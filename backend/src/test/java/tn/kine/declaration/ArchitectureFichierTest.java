package tn.kine.declaration;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * S7a T6 (plan 11.1, ADR-019) : la déclaration n'appellera le générateur de fichier que par l'INTERFACE d'ADR-019. Sans objet tant que ce port n'existe pas : S7a ne crée ni le port ni
 * la table {@code export_declaration} ; la route {@code /fichier} répond 404 (voir {@code FichierDesactiveTest}). Test présent mais IGNORÉ, avec renvoi à S7b : il devra interdire à
 * {@code tn.kine.declaration..} toute dépendance à une classe de génération autre que le port.
 */
class ArchitectureFichierTest {

    @Disabled("S7b : le port du générateur de fichier (ADR-019) n'existe pas encore ; règle à écrire avec lui")
    @Test
    void la_declaration_n_appelle_le_generateur_que_par_l_interface_d_adr_019() {
        // à écrire en S7b : noClasses().that().resideInAPackage("tn.kine.declaration..").should().dependOnClassesThat()...(implémentations du générateur)
    }
}
