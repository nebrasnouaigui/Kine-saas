package tn.kine.declaration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tn.kine.support.ClientHttp;

/**
 * S7a T3 (ADR-031 point 2, plan 11.1) : l'INTÉGRITÉ est garantie par la BASE, même si un bug de service laissait passer : un lien ne peut viser ni une facture d'essai,
 * ni un avoir, ni une facture hors CNAM, ni une facture ou une déclaration d'un autre cabinet ; une facture et une PEC ne sont que dans UNE déclaration active ; un lien
 * retiré est conservé et une réadjonction crée un NOUVEAU lien (ajout seul). Chaque test écrit le lien directement en SQL (rôle propriétaire) : aucun service n'intervient.
 */
class MigrationLiensTest extends DeclarationTestBase {

    private static final LocalDate DERNIERE = LocalDate.parse("2026-12-11");

    private UUID patientA;
    private UUID patientB;
    private UUID declarationA;
    private UUID declarationB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(java.time.Instant.parse("2026-12-07T10:00:00Z"));
        patientA = patientDe(connecte(KINE_A), "Amel");
        patientB = patientDe(connecte(KINE_B), "Hela");
        declarationA = declarationSql(cabinetA.id(), kineA.id(), "99", "BROUILLON");
        declarationB = declarationSql(cabinetB.id(), kineB.id(), "99", "BROUILLON");
    }

    private void lienBrut(UUID cabinet, UUID declaration, UUID facture, UUID pec, String type, boolean essai, UUID par) {
        proprietaire().update("insert into declaration_facture (id, cabinet_id, declaration_id, facture_id, pec_id, type_facture, essai, ajoutee_le, ajoutee_par)"
                + " values (?, ?, ?, ?, ?, ?, ?, now(), ?)", UUID.randomUUID(), cabinet, declaration, facture, pec, type, essai, par);
    }

    @Test
    void un_lien_valide_est_accepte() {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        assertThat(liensActifs(declarationA)).isEqualTo(1);
    }

    @Test
    void la_base_refuse_un_lien_vers_une_facture_d_essai_par_la_cle_composite() {
        FactureSql essai = factureCnam(cabinetA.id(), kineA.id(), patientA, "Amel", "99", true, DERNIERE, 115_000, 107_477, 7_523);
        // le lien dit essai = false (le CHECK passe) : la clé composite compare à facture.essai = true et refuse
        refuseParLaBase("23503", "fk_decl_fact_facture", () -> lienBrut(cabinetA.id(), declarationA, essai.id(), essai.pec(), "FACTURE", false, kineA.id()));
    }

    @Test
    void la_base_refuse_un_lien_qui_se_dit_d_essai_par_le_check() {
        FactureSql essai = factureCnam(cabinetA.id(), kineA.id(), patientA, "Amel", "99", true, DERNIERE, 115_000, 107_477, 7_523);
        refuseParLaBase("23514", "ck_decl_fact_essai", () -> lienBrut(cabinetA.id(), declarationA, essai.id(), essai.pec(), "FACTURE", true, kineA.id()));
    }

    @Test
    void la_base_refuse_un_lien_vers_un_avoir_par_la_cle_composite_et_par_le_check() {
        FactureSql origine = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        UUID avoir = avoirSql(cabinetA.id(), kineA.id(), origine, false);
        refuseParLaBase("23503", "fk_decl_fact_facture", () -> lienBrut(cabinetA.id(), declarationA, avoir, origine.pec(), "FACTURE", false, kineA.id()));
        refuseParLaBase("23514", "ck_decl_fact_type", () -> lienBrut(cabinetA.id(), declarationA, avoir, origine.pec(), "AVOIR", false, kineA.id()));
    }

    @Test
    void la_base_refuse_un_lien_vers_une_facture_hors_cnam() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID encaissement = encaissementHorsCnam(kine, "Sami", "2026-12-07", "10:00", 26_500);
        emettreFacture(kine, encaissement);
        UUID factureSeance = proprietaire().queryForObject("select id from facture where cabinet_id = ? and pec_id is null", UUID.class, cabinetA.id());
        // aucune PEC ne peut être citée : la facture n'en a pas (pec_id nul ne correspond à aucune clé)
        UUID pecAutre = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE).pec();
        refuseParLaBase("23503", "fk_decl_fact_facture", () -> lienBrut(cabinetA.id(), declarationA, factureSeance, pecAutre, "FACTURE", false, kineA.id()));
    }

    @Test
    void la_base_refuse_un_lien_entre_deux_cabinets_dans_les_deux_sens() {
        FactureSql fa = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        FactureSql fb = factureReelle(cabinetB.id(), kineB.id(), patientB, "Hela", "99", DERNIERE);
        // déclaration de B, facture de A
        refuseParLaBase("23503", "fk_decl_fact_facture", () -> lienBrut(cabinetB.id(), declarationB, fa.id(), fa.pec(), "FACTURE", false, kineB.id()));
        // déclaration de A, facture de B
        refuseParLaBase("23503", "fk_decl_fact_facture", () -> lienBrut(cabinetA.id(), declarationA, fb.id(), fb.pec(), "FACTURE", false, kineA.id()));
        // lien déclaré chez A mais déclaration de B
        refuseParLaBase("23503", "fk_decl_fact_declaration", () -> lienBrut(cabinetA.id(), declarationB, fa.id(), fa.pec(), "FACTURE", false, kineA.id()));
        // auteur d'un autre cabinet
        refuseParLaBase("23503", "fk_decl_fact_ajoutee_par", () -> lienBrut(cabinetA.id(), declarationA, fa.id(), fa.pec(), "FACTURE", false, kineB.id()));
        assertThat(compter("select count(*) from declaration_facture")).isZero();
    }

    @Test
    void une_facture_ne_peut_etre_que_dans_une_seule_declaration_active() {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        UUID autre = declarationSql(cabinetA.id(), kineA.id(), "99", "BROUILLON");
        lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        refuseParLaBase("23505", "ux_declaration_facture_active", () -> lienSql(cabinetA.id(), kineA.id(), autre, f));
        refuseParLaBase("23505", "ux_declaration_facture_active", () -> lienSql(cabinetA.id(), kineA.id(), declarationA, f));
        assertThat(compter("select count(*) from declaration_facture")).isEqualTo(1);
    }

    @Test
    void une_pec_ne_peut_etre_que_dans_une_seule_declaration_active() {
        FactureSql premiere = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        // seconde facture de la MÊME PEC (la première est annulée par un avoir, la nouvelle est émise) : l'invariant de la PEC joue
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", premiere.id());
        UUID seconde = UUID.randomUUID();
        proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id, statut, taux_tva_bp,"
                + " total_ttc_millimes, total_ht_millimes, total_tva_millimes, client_nom, emetteur_nom, cree_par, pec_id, praticien_id, praticien_nom, pec_code, base,"
                + " nb_seances, date_premiere_seance, date_derniere_seance) values (?, ?, 'FACTURE', false, 2026, 90, DATE '2026-12-08', ?, NULL, 'EMISE', 700,"
                + " 115000, 107477, 7523, 'Fictif Amel', 'Cabinet fictif', ?, ?, ?, 'Kine A', '99/2026/0001', 'PART_CNAM', 10, DATE '2026-11-21', DATE '2026-12-11')",
                seconde, cabinetA.id(), patientA, kineA.id(), premiere.pec(), kineA.id());
        UUID autre = declarationSql(cabinetA.id(), kineA.id(), "99", "BROUILLON");
        lienSql(cabinetA.id(), kineA.id(), declarationA, premiere);
        refuseParLaBase("23505", "ux_declaration_facture_pec_active", () -> lienSql(cabinetA.id(), kineA.id(), autre, new FactureSql(seconde, premiere.pec(), patientA, "0090/2026")));
    }

    @Test
    void un_lien_retire_est_conserve_et_une_readjonction_cree_un_nouveau_lien() {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        UUID ancien = lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        proprietaire().update("update declaration_facture set retiree = true, retiree_le = now(), retiree_par = ? where id = ?", kineA.id(), ancien);
        UUID nouveau = lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        assertThat(nouveau).isNotEqualTo(ancien);
        assertThat(compter("select count(*) from declaration_facture where facture_id = ?", f.id())).isEqualTo(2);
        assertThat(liensActifs(declarationA)).isEqualTo(1);
        // la facture, elle, n'a pas bougé
        assertThat(sql("select statut from facture where id = ?", f.id())).isEqualTo("EMISE");
    }

    @Test
    void un_retrait_porte_toujours_sa_date_et_son_auteur() {
        FactureSql f = factureReelle(cabinetA.id(), kineA.id(), patientA, "Amel", "99", DERNIERE);
        UUID lien = lienSql(cabinetA.id(), kineA.id(), declarationA, f);
        refuseParLaBase("23514", "ck_decl_fact_retrait", () -> proprietaire().update("update declaration_facture set retiree = true where id = ?", lien));
        refuseParLaBase("23514", "ck_decl_fact_retrait", () -> proprietaire().update(
                "update declaration_facture set retiree_le = now(), retiree_par = ? where id = ?", kineA.id(), lien)); // date sans retiree
    }
}
