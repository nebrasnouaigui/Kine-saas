package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * S6b T3 : {@code V6__facture_pec.sql} (plan S6b 2.2, ADR-029 point 9). SQL direct : les factures de séance de V5 restent valides, {@code ck_facture_cible}
 * dans les deux sens, clés composites vers la PEC, le praticien et le rendez-vous, unicité de la facture PEC active et de la séance facturée, droits du rôle
 * applicatif (jamais de DELETE, UPDATE de {@code statut} et de {@code liberee} seulement). Données fictives.
 */
class FacturePecMigrationTest extends FacturePecTestBase {

    private UUID patientA1;
    private UUID patientA2;
    private UUID patientB1;
    private UUID rdvA1;
    private UUID rdvA2;
    private UUID rdvB1;
    private UUID pecA1;
    private UUID pecA2;
    private UUID pecB1;

    @BeforeEach
    void preparer() throws Exception {
        patientA1 = patient(connecte(KINE_A), "Amel");
        patientA2 = patient(connecte(KINE_A), "Sami");
        patientB1 = patient(connecte(KINE_B), "Hela");
        rdvA1 = rendezVousUnique(connecte(KINE_A), patientA1, "2026-12-07", "09:00", null);
        rdvA2 = rendezVousUnique(connecte(KINE_A), patientA2, "2026-12-07", "10:00", null);
        rdvB1 = rendezVousUnique(connecte(KINE_B), patientB1, "2026-12-07", "09:00", null);
        pecA1 = inserePec(cabinetA.id(), patientA1, kineA.id(), 1);
        pecA2 = inserePec(cabinetA.id(), patientA2, kineA.id(), 2);
        pecB1 = inserePec(cabinetB.id(), patientB1, kineB.id(), 1);
    }

    private static void enTantQueApplication(String sql) throws SQLException {
        try (Connection c = DriverManager.getConnection(POSTGRES.getJdbcUrl(), "kine_app", "app-test"); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static void refuseParLesDroits(String sql) {
        assertThatThrownBy(() -> enTantQueApplication(sql)).isInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e).getSQLState()).as(sql).isEqualTo("42501"));
    }

    private UUID inserePec(UUID cabinet, UUID patient, UUID responsable, int numero) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into prise_en_charge (id, cabinet_id, patient_id, responsable_id, bureau_cnam, annee, numero_ordre, nb_prescrites)"
                + " values (?, ?, ?, ?, '13', 2026, ?, 10)", id, cabinet, patient, responsable, numero);
        return id;
    }

    /** Facture OU avoir CNAM : tous les paramètres du bloc PEC sont ceux du test (nul = absent). */
    private UUID inserePecFacture(UUID cabinet, UUID patient, UUID pec, UUID praticien, String type, int numero, UUID origine, String motif, String statut,
                                  long ttc, long ht, long tva, Integer nbSeances, String premiere, String derniere, UUID creePar) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id, facture_origine_id,"
                + " statut, motif_avoir, taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom, emetteur_nom, cree_par,"
                + " pec_id, praticien_id, praticien_nom, pec_code, base, nb_seances, date_premiere_seance, date_derniere_seance)"
                + " values (?, ?, ?, true, 2026, ?, DATE '2026-12-07', ?, NULL, ?, ?, ?, 700, ?, ?, ?, NULL, 'Fictif Amel', 'Cabinet fictif', ?,"
                + " ?, ?, 'A Kine', '13/2026/0001', 'PART_CNAM', ?, CAST(? AS DATE), CAST(? AS DATE))",
                id, cabinet, type, numero, patient, origine, statut, motif, ttc, ht, tva, creePar, pec, praticien, nbSeances, premiere, derniere);
        return id;
    }

    private UUID factureA1(int numero) {
        return inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", numero, null, null, "EMISE", 115_000, 107_477, 7_523, 10, "2026-12-07",
                "2026-12-28", kineA.id());
    }

    private UUID ligne(UUID facture, UUID cabinet, UUID rdv, UUID patient, int rang, boolean liberee) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into facture_seance (id, cabinet_id, facture_id, rendez_vous_id, patient_id, rang, date_seance, montant_ttc_millimes, liberee)"
                + " values (?, ?, ?, ?, ?, ?, DATE '2026-12-07', 11500, ?)", id, cabinet, facture, rdv, patient, rang, liberee);
        return id;
    }

    @Test
    void la_migration_6_est_appliquee_apres_la_5_et_la_5_1() {
        assertThat(compter("select count(*) from flyway_schema_history where version = '6' and success")).isEqualTo(1);
        assertThat(proprietaire().queryForObject("select checksum from flyway_schema_history where version = '5'", Integer.class)).isNotNull();
    }

    @Test
    void une_facture_de_seance_de_la_v5_reste_valide_sans_reprise_de_donnees() {
        UUID enc = UUID.randomUUID();
        proprietaire().update("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id, pec_id, hors_accord, tarif_total_millimes,"
                + " part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, NULL, false, 26500, 0, 26500, 'OUVERTE')", enc, cabinetA.id(), rdvA1,
                patientA1);
        proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id, statut, taux_tva_bp,"
                + " total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom, emetteur_nom, cree_par)"
                + " values (?, ?, 'FACTURE', true, 2026, 1, DATE '2026-12-07', ?, ?, 'EMISE', 700, 26500, 24766, 1734, DATE '2026-12-07', 'Fictif Amel',"
                + " 'Cabinet fictif', ?)", UUID.randomUUID(), cabinetA.id(), patientA1, enc, kineA.id());
        assertThat(compter("select count(*) from facture where pec_id is null and praticien_id is null and nb_seances is null")).isEqualTo(1);
    }

    @Test
    void les_contraintes_nommees_de_la_v6_existent() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint where conrelid in ('facture'::regclass, 'facture_seance'::regclass)",
                String.class);
        assertThat(noms).contains("ck_facture_cible", "ck_facture_base", "fk_facture_pec", "fk_facture_praticien", "pk_facture_seance",
                "ux_facture_seance_facture_rdv", "ux_facture_seance_facture_rang", "fk_facture_seance_facture", "fk_facture_seance_rdv", "ck_facture_seance_montant",
                "ck_facture_seance_rang");
        assertThat(noms).noneMatch(n -> n.matches(".*_(check|fkey|key|pkey|check[0-9]+|excl)"));
        assertThat(proprietaire().queryForList("select indexname from pg_indexes where tablename in ('facture', 'facture_seance')", String.class))
                .contains("ux_facture_pec_active", "ix_facture_pec", "ux_facture_seance_active", "ix_facture_seance_facture");
    }

    @Test
    void une_facture_pec_et_son_avoir_valides_sont_acceptes_avec_encaissement_et_date_de_prestation_nuls() {
        UUID facture = factureA1(1);
        inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "AVOIR", 2, facture, "ERREUR_MONTANT", "EMISE", -115_000, -107_477, -7_523, 10, "2026-12-07",
                "2026-12-28", kineA.id());
        assertThat(compter("select count(*) from facture where pec_id is not null and encaissement_id is null and date_prestation is null")).isEqualTo(2);
    }

    @Test
    void ck_facture_cible_une_facture_de_seance_ne_porte_aucun_bloc_pec() {
        UUID enc = UUID.randomUUID();
        proprietaire().update("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id, pec_id, hors_accord, tarif_total_millimes,"
                + " part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, NULL, false, 26500, 0, 26500, 'OUVERTE')", enc, cabinetA.id(), rdvA1,
                patientA1);
        String base = "insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id, statut, taux_tva_bp,"
                + " total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom, emetteur_nom, cree_par, %s) values ('%s', '%s', 'FACTURE',"
                + " true, 2026, 1, DATE '2026-12-07', '%s', '%s', 'EMISE', 700, 26500, 24766, 1734, DATE '2026-12-07', 'Fictif', 'Cabinet', '%s', %s)";
        assertThatThrownBy(() -> proprietaire().update(String.format(base, "pec_id", UUID.randomUUID(), cabinetA.id(), patientA1, enc, kineA.id(), "'" + pecA1 + "'")))
                .hasMessageContaining("ck_facture_cible");
        assertThatThrownBy(() -> proprietaire().update(String.format(base, "base", UUID.randomUUID(), cabinetA.id(), patientA1, enc, kineA.id(), "'PART_CNAM'")))
                .hasMessageContaining("ck_facture_cible");
        assertThatThrownBy(() -> proprietaire().update(String.format(base, "nb_seances", UUID.randomUUID(), cabinetA.id(), patientA1, enc, kineA.id(), "3")))
                .hasMessageContaining("ck_facture_cible");
    }

    @Test
    void ck_facture_cible_une_facture_pec_a_tout_son_bloc_et_aucun_encaissement() {
        UUID enc = UUID.randomUUID();
        proprietaire().update("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id, pec_id, hors_accord, tarif_total_millimes,"
                + " part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, NULL, false, 26500, 0, 26500, 'OUVERTE')", enc, cabinetA.id(), rdvA1,
                patientA1);
        // une cible PEC ET un encaissement
        assertThatThrownBy(() -> proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id,"
                + " statut, taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, client_nom, emetteur_nom, cree_par, pec_id, praticien_id,"
                + " praticien_nom, pec_code, base, nb_seances, date_premiere_seance, date_derniere_seance) values (?, ?, 'FACTURE', true, 2026, 1,"
                + " DATE '2026-12-07', ?, ?, 'EMISE', 700, 115000, 107477, 7523, 'Fictif', 'Cabinet', ?, ?, ?, 'A Kine', '13/2026/0001', 'PART_CNAM', 10,"
                + " DATE '2026-12-07', DATE '2026-12-28')", UUID.randomUUID(), cabinetA.id(), patientA1, enc, kineA.id(), pecA1, kineA.id()))
                .hasMessageContaining("ck_facture_cible");
        // aucune cible
        assertThatThrownBy(() -> proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, statut,"
                + " taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, client_nom, emetteur_nom, cree_par) values (?, ?, 'FACTURE', true, 2026,"
                + " 1, DATE '2026-12-07', ?, 'EMISE', 700, 115000, 107477, 7523, 'Fictif', 'Cabinet', ?)", UUID.randomUUID(), cabinetA.id(), patientA1, kineA.id()))
                .hasMessageContaining("ck_facture_cible");
        // une date de prestation sur une facture PEC
        assertThatThrownBy(() -> proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, statut,"
                + " taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation, client_nom, emetteur_nom, cree_par, pec_id,"
                + " praticien_id, praticien_nom, pec_code, base, nb_seances, date_premiere_seance, date_derniere_seance) values (?, ?, 'FACTURE', true, 2026, 1,"
                + " DATE '2026-12-07', ?, 'EMISE', 700, 115000, 107477, 7523, DATE '2026-12-07', 'Fictif', 'Cabinet', ?, ?, ?, 'A Kine', '13/2026/0001',"
                + " 'PART_CNAM', 10, DATE '2026-12-07', DATE '2026-12-28')", UUID.randomUUID(), cabinetA.id(), patientA1, kineA.id(), pecA1, kineA.id()))
                .hasMessageContaining("ck_facture_cible");
    }

    @Test
    void ck_facture_cible_le_nombre_de_seances_et_l_ordre_des_dates_sont_controles() {
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 0,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("ck_facture_cible");
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 201,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("ck_facture_cible");
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-28", "2026-12-07", kineA.id())).hasMessageContaining("ck_facture_cible");
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, null,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("ck_facture_cible");
        inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 200, "2026-12-07", "2026-12-07",
                kineA.id()); // bornes 200 et premiere = derniere acceptées
    }

    @Test
    void ck_facture_base_est_limitee_a_part_cnam_et_total() {
        UUID f = factureA1(1);
        proprietaire().update("update facture set base = 'TOTAL' where id = ?", f);
        assertThatThrownBy(() -> proprietaire().update("update facture set base = 'AUTRE' where id = ?", f)).hasMessageContaining("ck_facture_base");
    }

    @Test
    void les_cles_composites_de_la_facture_pec_refusent_une_pec_un_praticien_ou_un_cabinet_croises() {
        // PEC d'un autre patient du même cabinet
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA2, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("fk_facture_pec");
        // PEC d'un autre cabinet
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecB1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("fk_facture_pec");
        // praticien d'un autre cabinet
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineB.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-07", "2026-12-28", kineA.id())).hasMessageContaining("fk_facture_praticien");
        // facture du cabinet B sur la PEC du cabinet A
        assertThatThrownBy(() -> inserePecFacture(cabinetB.id(), patientB1, pecA1, kineB.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-07", "2026-12-28", kineB.id())).hasMessageContaining("fk_facture_pec");
        // auteur d'un autre cabinet
        assertThatThrownBy(() -> inserePecFacture(cabinetA.id(), patientA1, pecA1, kineA.id(), "FACTURE", 1, null, null, "EMISE", 115_000, 107_477, 7_523, 10,
                "2026-12-07", "2026-12-28", kineB.id())).hasMessageContaining("fk_facture_cree_par");
    }

    @Test
    void une_seule_facture_pec_active_mais_une_nouvelle_apres_annulation_ux_facture_pec_active() {
        UUID premiere = factureA1(1);
        assertThatThrownBy(() -> factureA1(2)).hasMessageContaining("ux_facture_pec_active");
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", premiere);
        factureA1(3);
        // une autre PEC reste libre
        inserePecFacture(cabinetA.id(), patientA2, pecA2, kineA.id(), "FACTURE", 4, null, null, "EMISE", 115_000, 107_477, 7_523, 10, "2026-12-07", "2026-12-28",
                kineA.id());
    }

    @Test
    void les_lignes_d_une_facture_sont_uniques_par_rendez_vous_et_par_rang() {
        UUID f = factureA1(1);
        ligne(f, cabinetA.id(), rdvA1, patientA1, 1, false);
        assertThatThrownBy(() -> ligne(f, cabinetA.id(), rdvA1, patientA1, 2, false)).hasMessageMatching("(?s).*(ux_facture_seance_facture_rdv|ux_facture_seance_active).*");
        assertThatThrownBy(() -> ligne(f, cabinetA.id(), rdvA2, patientA1, 1, false)).hasMessageMatching("(?s).*(ux_facture_seance_facture_rang|fk_facture_seance_rdv).*");
    }

    @Test
    void une_seance_ne_peut_pas_etre_sur_deux_factures_actives_ux_facture_seance_active() {
        UUID premiere = factureA1(1);
        ligne(premiere, cabinetA.id(), rdvA1, patientA1, 1, false);
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", premiere);
        UUID seconde = factureA1(2);
        // la ligne de la première n'est pas libérée : la séance est toujours prise
        assertThatThrownBy(() -> ligne(seconde, cabinetA.id(), rdvA1, patientA1, 1, false)).hasMessageContaining("ux_facture_seance_active");
        // libérée : la séance est de nouveau disponible
        proprietaire().update("update facture_seance set liberee = true where facture_id = ?", premiere);
        ligne(seconde, cabinetA.id(), rdvA1, patientA1, 1, false);
        assertThat(compter("select count(*) from facture_seance where rendez_vous_id = '" + rdvA1 + "'")).isEqualTo(2);
        assertThat(compter("select count(*) from facture_seance where rendez_vous_id = '" + rdvA1 + "' and not liberee")).isEqualTo(1);
    }

    @Test
    void les_cles_composites_d_une_ligne_refusent_une_facture_un_rendez_vous_ou_un_patient_croises() {
        UUID f = factureA1(1);
        // rendez-vous d'un autre patient
        assertThatThrownBy(() -> ligne(f, cabinetA.id(), rdvA2, patientA1, 1, false)).hasMessageContaining("fk_facture_seance_rdv");
        // rendez-vous d'un autre cabinet (le patient B1 n'est pas non plus celui de la facture : l'une ou l'autre clé refuse)
        assertThatThrownBy(() -> ligne(f, cabinetA.id(), rdvB1, patientB1, 1, false)).hasMessageMatching("(?s).*(fk_facture_seance_rdv|fk_facture_seance_facture).*");
        // ligne du cabinet B sur la facture du cabinet A
        assertThatThrownBy(() -> ligne(f, cabinetB.id(), rdvB1, patientB1, 1, false)).hasMessageContaining("fk_facture_seance_facture");
        // ligne d'un autre patient que celui de la facture
        assertThatThrownBy(() -> ligne(f, cabinetA.id(), rdvA2, patientA2, 1, false)).hasMessageContaining("fk_facture_seance_facture");
    }

    @Test
    void le_montant_et_le_rang_d_une_ligne_sont_bornes() {
        UUID f = factureA1(1);
        assertThatThrownBy(() -> proprietaire().update("insert into facture_seance (id, cabinet_id, facture_id, rendez_vous_id, patient_id, rang, date_seance,"
                + " montant_ttc_millimes) values (?, ?, ?, ?, ?, 1, DATE '2026-12-07', 0)", UUID.randomUUID(), cabinetA.id(), f, rdvA1, patientA1))
                .hasMessageContaining("ck_facture_seance_montant");
        assertThatThrownBy(() -> proprietaire().update("insert into facture_seance (id, cabinet_id, facture_id, rendez_vous_id, patient_id, rang, date_seance,"
                + " montant_ttc_millimes) values (?, ?, ?, ?, ?, 0, DATE '2026-12-07', 11500)", UUID.randomUUID(), cabinetA.id(), f, rdvA1, patientA1))
                .hasMessageContaining("ck_facture_seance_rang");
    }

    @Test
    void la_ligne_de_facture_ne_se_supprime_pas_et_seule_liberee_se_modifie_pour_le_role_applicatif() throws Exception {
        UUID f = factureA1(1);
        ligne(f, cabinetA.id(), rdvA1, patientA1, 1, false);
        refuseParLesDroits("delete from facture_seance");
        refuseParLesDroits("truncate facture_seance");
        refuseParLesDroits("update facture_seance set montant_ttc_millimes = 1");
        refuseParLesDroits("update facture_seance set rendez_vous_id = rendez_vous_id");
        refuseParLesDroits("update facture_seance set date_seance = DATE '2020-01-01'");
        refuseParLesDroits("update facture_seance set facture_id = facture_id");
        enTantQueApplication("update facture_seance set liberee = true");
        enTantQueApplication("select count(*) from facture_seance");
    }

    @Test
    void la_facture_pec_ne_se_supprime_pas_et_seul_le_statut_se_modifie_pour_le_role_applicatif() throws Exception {
        factureA1(1);
        refuseParLesDroits("delete from facture");
        refuseParLesDroits("update facture set total_ttc_millimes = 1");
        refuseParLesDroits("update facture set pec_id = null");
        refuseParLesDroits("update facture set nb_seances = 1");
        refuseParLesDroits("update facture set base = 'TOTAL'");
        refuseParLesDroits("update facture set praticien_nom = 'autre'");
        enTantQueApplication("update facture set statut = 'ANNULEE'");
    }

    @Test
    void controle_de_coherence_total_egal_somme_des_lignes_et_nombre_de_lignes_sans_ecart_sur_une_facture_complete() {
        UUID f = factureA1(1);
        for (int i = 0; i < 10; i++) {
            UUID rdv = rendezVousSql(i);
            ligne(f, cabinetA.id(), rdv, patientA1, i + 1, false);
        }
        List<UUID> ecarts = proprietaire().queryForList("select f.id from facture f where f.pec_id is not null and f.type = 'FACTURE'"
                + " and (f.total_ttc_millimes <> (select coalesce(sum(s.montant_ttc_millimes), 0) from facture_seance s where s.facture_id = f.id)"
                + " or f.nb_seances <> (select count(*) from facture_seance s where s.facture_id = f.id))", UUID.class);
        assertThat(ecarts).isEmpty();
        proprietaire().update("update facture set total_ttc_millimes = total_ttc_millimes where id = ?", f);
    }

    private UUID rendezVousSql(int i) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into rendez_vous (id, cabinet_id, patient_id, praticien_id, debut, fin, statut) select ?, cabinet_id, patient_id,"
                + " praticien_id, debut + (? * interval '1 day') + interval '30 days', fin + (? * interval '1 day') + interval '30 days', statut"
                + " from rendez_vous where id = ?", id, i, i, rdvA1);
        return id;
    }
}
