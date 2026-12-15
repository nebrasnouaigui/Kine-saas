package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.cabinet.domain.Cabinet;

/**
 * S7a T1 : {@code V8__declaration_cnam.sql} (plan S7a 3, ADR-031 points 1 et 2). SQL direct : contraintes NOMMÉES exactes (leçon D-28), cohérence statut et dates,
 * unicité du code DEC, droits du rôle applicatif (jamais de DELETE ni de TRUNCATE, UPDATE par colonne seulement), seuil d'alerte du cabinet. Données fictives.
 */
class DeclarationMigrationTest extends DeclarationTestBase {

    private UUID declaration;

    @BeforeEach
    void preparer() {
        declaration = declarationSql(cabinetA.id(), kineA.id(), "99", "BROUILLON");
    }

    private List<String> contraintes(String table) {
        return proprietaire().queryForList("select conname from pg_constraint where conrelid = ?::regclass order by conname", String.class, table);
    }

    private List<String> index(String table) {
        return proprietaire().queryForList("select indexname from pg_indexes where tablename = ? order by indexname", String.class, table);
    }

    @Test
    void les_contraintes_de_la_declaration_sont_nommees_comme_au_plan() {
        assertThat(contraintes("declaration")).contains("pk_declaration", "fk_declaration_cabinet", "ux_declaration_id_cabinet", "ck_declaration_bureau",
                "ck_declaration_statut", "ck_declaration_code", "ux_declaration_code", "fk_declaration_cree_par", "ck_declaration_coherence");
        assertThat(index("declaration")).contains("ix_declaration_statut");
    }

    @Test
    void les_contraintes_du_lien_sont_nommees_comme_au_plan() {
        assertThat(contraintes("declaration_facture")).contains("pk_declaration_facture", "fk_decl_fact_cabinet", "fk_decl_fact_declaration", "fk_decl_fact_facture",
                "ck_decl_fact_type", "ck_decl_fact_essai", "fk_decl_fact_ajoutee_par", "fk_decl_fact_retiree_par", "ck_decl_fact_retrait");
        assertThat(index("declaration_facture")).contains("ux_declaration_facture_active", "ux_declaration_facture_pec_active", "ix_decl_fact_declaration");
        assertThat(contraintes("facture")).contains("ux_facture_declarable");
        assertThat(contraintes("cabinet")).contains("ck_cabinet_seuil_declaration");
    }

    // ------------------------------------------------------------------------------------------------------------------------------- cohérence

    private void insererDeclaration(String statut, String codeAnnee, String codeMois, String codeNumero, String confirmeeLe, String dateDepot, String deposeeLe,
                                    String termineeLe) {
        proprietaire().update("insert into declaration (id, cabinet_id, bureau_cnam, statut, code_annee, code_mois, code_numero, creee_le, cree_par, confirmee_le,"
                + " date_depot, deposee_le, terminee_le) values (?, ?, '13', ?, " + codeAnnee + ", " + codeMois + ", " + codeNumero + ", now(), ?, " + confirmeeLe
                + ", " + dateDepot + ", " + deposeeLe + ", " + termineeLe + ")", UUID.randomUUID(), cabinetA.id(), statut, kineA.id());
    }

    @Test
    void un_brouillon_ne_porte_ni_code_ni_date() {
        insererDeclaration("BROUILLON", "NULL", "NULL", "NULL", "NULL", "NULL", "NULL", "NULL"); // valide
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("BROUILLON", "2026", "12", "1", "NULL", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("BROUILLON", "NULL", "NULL", "NULL", "now()", "NULL", "NULL", "NULL"));
    }

    @Test
    void une_declaration_confirmee_a_un_code_et_une_date_de_confirmation_et_rien_d_autre() {
        insererDeclaration("CONFIRMEE", "2026", "12", "7", "now()", "NULL", "NULL", "NULL"); // valide
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("CONFIRMEE", "NULL", "NULL", "NULL", "now()", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("CONFIRMEE", "2026", "12", "8", "NULL", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("CONFIRMEE", "2026", "12", "9", "now()", "DATE '2026-12-08'", "NULL", "NULL"));
    }

    @Test
    void une_declaration_deposee_a_en_plus_la_date_de_depot_et_l_instant_du_depot() {
        insererDeclaration("DEPOSEE", "2026", "12", "7", "now()", "DATE '2026-12-08'", "now()", "NULL"); // valide
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("DEPOSEE", "2026", "12", "8", "now()", "NULL", "now()", "NULL"));
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("DEPOSEE", "2026", "12", "9", "now()", "DATE '2026-12-08'", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("DEPOSEE", "2026", "12", "10", "now()", "DATE '2026-12-08'", "now()", "now()"));
    }

    @Test
    void une_declaration_terminee_a_toutes_les_dates() {
        insererDeclaration("TERMINEE", "2026", "12", "7", "now()", "DATE '2026-12-08'", "now()", "now()"); // valide
        refuseParLaBase("23514", "ck_declaration_coherence", () -> insererDeclaration("TERMINEE", "2026", "12", "8", "now()", "DATE '2026-12-08'", "now()", "NULL"));
    }

    @Test
    void le_statut_le_bureau_et_le_code_ont_leurs_bornes() {
        // un statut hors liste est refusé : PostgreSQL rapporte la première contrainte violée dans l'ordre alphabétique (cohérence avant statut), les deux sont des CHECK nommés
        assertThatThrownBy(() -> insererDeclaration("ANNULEE", "NULL", "NULL", "NULL", "NULL", "NULL", "NULL", "NULL")).satisfies(e -> {
            SQLException s = tn.kine.commun.erreur.Contraintes.sql(e).orElseThrow();
            assertThat(s.getSQLState()).isEqualTo("23514");
            assertThat(tn.kine.commun.erreur.Contraintes.nom(s)).isIn("ck_declaration_statut", "ck_declaration_coherence");
        });
        refuseParLaBase("23514", "ck_declaration_code", () -> insererDeclaration("CONFIRMEE", "2026", "13", "1", "now()", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_code", () -> insererDeclaration("CONFIRMEE", "2026", "0", "1", "now()", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_code", () -> insererDeclaration("CONFIRMEE", "2026", "12", "0", "now()", "NULL", "NULL", "NULL"));
        refuseParLaBase("23514", "ck_declaration_bureau", () -> proprietaire().update(
                "insert into declaration (id, cabinet_id, bureau_cnam, statut, creee_le, cree_par) values (?, ?, '  ', 'BROUILLON', now(), ?)",
                UUID.randomUUID(), cabinetA.id(), kineA.id()));
    }

    @Test
    void le_code_dec_est_unique_par_cabinet_et_par_annee_et_les_brouillons_sans_code_coexistent() {
        insererDeclaration("CONFIRMEE", "2026", "12", "5", "now()", "NULL", "NULL", "NULL");
        refuseParLaBase("23505", "ux_declaration_code", () -> insererDeclaration("CONFIRMEE", "2026", "11", "5", "now()", "NULL", "NULL", "NULL"));
        insererDeclaration("CONFIRMEE", "2027", "1", "5", "now()", "NULL", "NULL", "NULL"); // autre année : permis
        proprietaire().update("insert into declaration (id, cabinet_id, bureau_cnam, statut, code_annee, code_mois, code_numero, creee_le, cree_par, confirmee_le)"
                + " values (?, ?, '13', 'CONFIRMEE', 2026, 12, 5, now(), ?, now())", UUID.randomUUID(), cabinetB.id(), kineB.id()); // autre cabinet : permis
        declarationSql(cabinetA.id(), kineA.id(), "99", "BROUILLON"); // plusieurs brouillons sans code
        assertThat(compter("select count(*) from declaration where statut = 'BROUILLON'")).isEqualTo(2);
    }

    @Test
    void une_declaration_ne_vise_qu_un_createur_du_meme_cabinet() {
        refuseParLaBase("23503", "fk_declaration_cree_par", () -> proprietaire().update(
                "insert into declaration (id, cabinet_id, bureau_cnam, statut, creee_le, cree_par) values (?, ?, '13', 'BROUILLON', now(), ?)",
                UUID.randomUUID(), cabinetA.id(), kineB.id()));
    }

    // ------------------------------------------------------------------------------------------------------------------------------- droits

    @Test
    void l_application_ne_peut_ni_supprimer_ni_vider_les_declarations_et_leurs_liens() throws Exception {
        UUID patient = patientDe(connecte(KINE_A), "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-11"));
        lienSql(cabinetA.id(), kineA.id(), declaration, f);
        refuseParLesDroits("delete from declaration");
        refuseParLesDroits("truncate declaration");
        refuseParLesDroits("delete from declaration_facture");
        refuseParLesDroits("truncate declaration_facture");
        assertThat(compter("select count(*) from declaration")).isEqualTo(1);
        assertThat(compter("select count(*) from declaration_facture")).isEqualTo(1);
    }

    @Test
    void l_application_ne_modifie_de_la_declaration_que_les_colonnes_listees() throws Exception {
        enTantQueApplication("update declaration set bureau_cnam = '13', version = version + 1"); // permis
        refuseParLesDroits("update declaration set cabinet_id = cabinet_id");
        refuseParLesDroits("update declaration set cree_par = cree_par");
        refuseParLesDroits("update declaration set creee_le = now()");
        refuseParLesDroits("update declaration set id = id");
    }

    @Test
    void l_application_ne_modifie_du_lien_que_le_retrait_et_jamais_la_facture_visee_ni_l_essai() throws Exception {
        UUID patient = patientDe(connecte(KINE_A), "Amel");
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patient, "Amel", "99", LocalDate.parse("2026-12-11"));
        lienSql(cabinetA.id(), kineA.id(), declaration, f);
        refuseParLesDroits("update declaration_facture set essai = false");
        refuseParLesDroits("update declaration_facture set type_facture = 'FACTURE'");
        refuseParLesDroits("update declaration_facture set facture_id = facture_id");
        refuseParLesDroits("update declaration_facture set pec_id = pec_id");
        refuseParLesDroits("update declaration_facture set cabinet_id = cabinet_id");
        refuseParLesDroits("update declaration_facture set declaration_id = declaration_id");
        enTantQueApplication("update declaration_facture set retiree = true, retiree_le = now(), retiree_par = '" + kineA.id() + "'"); // permis
        assertThat(compter("select count(*) from declaration_facture where retiree")).isEqualTo(1);
    }

    @Test
    void la_migration_n_ouvre_aucun_droit_nouveau_sur_la_facture() {
        refuseParLesDroits("update facture set essai = false");
        refuseParLesDroits("update facture set type = 'FACTURE'");
        refuseParLesDroits("update facture set pec_id = pec_id");
        refuseParLesDroits("delete from facture");
    }

    // ------------------------------------------------------------------------------------------------------------------------------- seuil du cabinet

    @Test
    void le_seuil_d_alerte_du_cabinet_vaut_30_par_defaut_est_borne_de_1_a_365_et_le_defaut_est_la_constante_du_code() {
        assertThat(compter("select seuil_alerte_declaration_jours from cabinet where id = ?", cabinetA.id())).isEqualTo(30);
        String defaut = proprietaire().queryForObject("select column_default from information_schema.columns where table_name = 'cabinet'"
                + " and column_name = 'seuil_alerte_declaration_jours'", String.class);
        assertThat(defaut).isEqualTo(String.valueOf(Cabinet.SEUIL_DECLARATION_DEFAUT_JOURS));
        proprietaire().update("update cabinet set seuil_alerte_declaration_jours = 1 where id = ?", cabinetA.id());
        proprietaire().update("update cabinet set seuil_alerte_declaration_jours = 365 where id = ?", cabinetA.id());
        refuseParLaBase("23514", "ck_cabinet_seuil_declaration", () -> proprietaire().update("update cabinet set seuil_alerte_declaration_jours = 0 where id = ?", cabinetA.id()));
        refuseParLaBase("23514", "ck_cabinet_seuil_declaration", () -> proprietaire().update("update cabinet set seuil_alerte_declaration_jours = 366 where id = ?", cabinetA.id()));
        assertThatThrownBy(() -> proprietaire().update("update cabinet set seuil_alerte_declaration_jours = NULL where id = ?", cabinetA.id()))
                .satisfies(e -> assertThat(((SQLException) tn.kine.commun.erreur.Contraintes.sql(e).orElseThrow()).getSQLState()).isEqualTo("23502"));
    }
}
