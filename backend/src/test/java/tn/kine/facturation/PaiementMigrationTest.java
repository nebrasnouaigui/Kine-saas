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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Plan S6a v0.2 section 2 (D8, tranche T4) : {@code V5_1__paiement_recu.sql} (V5 est gelée). SQL direct : tables paiement_patient (AJOUT SEUL) et recu,
 * contraintes NOMMÉES, clés composites, droits du rôle applicatif. Données fictives.
 */
class PaiementMigrationTest extends FacturationTestBase {

    private UUID encaissementA;
    private UUID encaissementA2;
    private UUID encaissementB;

    @BeforeEach
    void preparer() throws Exception {
        encaissementA = encaissementHorsCnam(connecte(KINE_A), "Amel", "2026-12-07", "09:00", 26_500);
        encaissementA2 = encaissementHorsCnam(connecte(KINE_A), "Sami", "2026-12-07", "10:00", 26_500);
        encaissementB = encaissementHorsCnam(connecte(KINE_B), "Hela", "2026-12-07", "09:00", 26_500);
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

    private UUID inserePaiement(UUID cabinet, UUID encaissement, String type, long montant, String mode, UUID annule, UUID creePar) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into paiement_patient (id, cabinet_id, encaissement_id, type, montant_millimes, mode, date_paiement, annule_paiement_id,"
                + " cree_par) values (?, ?, ?, ?, ?, ?, DATE '2026-12-07', ?, ?)", id, cabinet, encaissement, type, montant, mode, annule, creePar);
        return id;
    }

    private UUID paiementA(UUID encaissement) {
        return inserePaiement(cabinetA.id(), encaissement, "PAIEMENT", 5_000, "ESPECES", null, kineA.id());
    }

    private UUID insereRecu(UUID cabinet, UUID paiement, int numero) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into recu (id, cabinet_id, paiement_id, annee, numero, statut) values (?, ?, ?, 2026, ?, 'EMIS')", id, cabinet, paiement, numero);
        return id;
    }

    @Test
    void la_version_5_1_est_appliquee_et_les_tables_sont_vides() {
        assertThat(compter("select count(*) from flyway_schema_history where version = '5.1' and success")).isEqualTo(1);
        assertThat(compter("select count(*) from paiement_patient")).isZero();
        assertThat(compter("select count(*) from recu")).isZero();
    }

    @Test
    void toutes_les_contraintes_sont_nommees() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint where conrelid in ('paiement_patient'::regclass, 'recu'::regclass)", String.class);
        assertThat(noms).contains("pk_paiement_patient", "ux_paiement_id_cabinet", "ux_paiement_annulation", "fk_paiement_cabinet", "fk_paiement_encaissement",
                "fk_paiement_annule", "fk_paiement_cree_par", "ck_paiement_type", "ck_paiement_mode", "ck_paiement_montant", "ck_paiement_annulation",
                "pk_recu", "ux_recu_paiement", "ux_recu_numero", "fk_recu_cabinet", "fk_recu_paiement", "ck_recu_statut", "ck_recu_numero");
        assertThat(noms).noneMatch(n -> n.matches(".*_(check|fkey|key|pkey|check[0-9]+|excl)"));
    }

    @Test
    void le_montant_doit_etre_strictement_positif_le_type_et_le_mode_sont_des_listes_fermees() {
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", 0, "ESPECES", null, kineA.id())).hasMessageContaining("ck_paiement_montant");
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", -5, "ESPECES", null, kineA.id())).hasMessageContaining("ck_paiement_montant");
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", 5_000, "CARTE", null, kineA.id())).hasMessageContaining("ck_paiement_mode");
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "AUTRE", 5_000, "ESPECES", null, kineA.id())).hasMessageContaining("ck_paiement_type");
        for (String mode : List.of("ESPECES", "CHEQUE", "VIREMENT")) inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", 1, mode, null, kineA.id());
    }

    @Test
    void une_annulation_vise_un_paiement_et_un_paiement_ne_vise_rien() {
        UUID p = paiementA(encaissementA);
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "ANNULATION", 5_000, "ESPECES", null, kineA.id())).hasMessageContaining("ck_paiement_annulation");
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", 5_000, "ESPECES", p, kineA.id())).hasMessageContaining("ck_paiement_annulation");
        inserePaiement(cabinetA.id(), encaissementA, "ANNULATION", 5_000, "ESPECES", p, kineA.id());
    }

    @Test
    void un_paiement_ne_peut_etre_annule_qu_une_fois_ux_paiement_annulation() {
        UUID p = paiementA(encaissementA);
        inserePaiement(cabinetA.id(), encaissementA, "ANNULATION", 5_000, "ESPECES", p, kineA.id());
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "ANNULATION", 5_000, "ESPECES", p, kineA.id())).hasMessageContaining("ux_paiement_annulation");
    }

    @Test
    void une_annulation_ne_peut_viser_qu_un_paiement_de_la_meme_creance() {
        UUID p = paiementA(encaissementA);
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA2, "ANNULATION", 5_000, "ESPECES", p, kineA.id())).hasMessageContaining("fk_paiement_annule");
    }

    @Test
    void les_cles_composites_refusent_une_creance_ou_un_auteur_d_un_autre_cabinet() {
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementB, "PAIEMENT", 5_000, "ESPECES", null, kineA.id())).hasMessageContaining("fk_paiement_encaissement");
        assertThatThrownBy(() -> inserePaiement(cabinetB.id(), encaissementA, "PAIEMENT", 5_000, "ESPECES", null, kineB.id())).hasMessageContaining("fk_paiement_encaissement");
        assertThatThrownBy(() -> inserePaiement(cabinetA.id(), encaissementA, "PAIEMENT", 5_000, "ESPECES", null, kineB.id())).hasMessageContaining("fk_paiement_cree_par");
    }

    @Test
    void un_recu_vise_un_paiement_du_meme_cabinet_un_seul_recu_par_paiement_et_un_numero_unique_par_cabinet_et_annee() {
        UUID pa = paiementA(encaissementA);
        UUID pa2 = paiementA(encaissementA2);
        UUID pb = inserePaiement(cabinetB.id(), encaissementB, "PAIEMENT", 5_000, "ESPECES", null, kineB.id());
        assertThatThrownBy(() -> insereRecu(cabinetA.id(), pb, 1)).hasMessageContaining("fk_recu_paiement");
        insereRecu(cabinetA.id(), pa, 1);
        assertThatThrownBy(() -> insereRecu(cabinetA.id(), pa, 2)).hasMessageContaining("ux_recu_paiement");
        assertThatThrownBy(() -> insereRecu(cabinetA.id(), pa2, 1)).hasMessageContaining("ux_recu_numero");
        insereRecu(cabinetB.id(), pb, 1); // le numéro 1 de l'autre cabinet est indépendant
        assertThatThrownBy(() -> proprietaire().update("update recu set numero = 0 where paiement_id = ?", pa)).hasMessageContaining("ck_recu_numero");
        assertThatThrownBy(() -> proprietaire().update("update recu set statut = 'PERDU' where paiement_id = ?", pa)).hasMessageContaining("ck_recu_statut");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "update paiement_patient set montant_millimes = 1",
            "update paiement_patient set mode = 'CHEQUE'",
            "update paiement_patient set date_paiement = DATE '2020-01-01'",
            "delete from paiement_patient",
            "truncate paiement_patient",
            "delete from recu",
            "truncate recu",
            "update recu set numero = 99",
            "update recu set annee = 2000",
            "update recu set paiement_id = gen_random_uuid()"})
    void le_role_applicatif_ne_peut_ni_modifier_ni_supprimer_un_paiement_et_ne_modifie_du_recu_que_le_statut(String sql) {
        refuseParLesDroits(sql);
    }

    @Test
    void le_role_applicatif_peut_lire_les_paiements_et_les_recus_et_mettre_a_jour_le_statut_du_recu() throws Exception {
        UUID pa = paiementA(encaissementA);
        insereRecu(cabinetA.id(), pa, 1);
        enTantQueApplication("select count(*) from paiement_patient");
        enTantQueApplication("select count(*) from recu");
        enTantQueApplication("update recu set statut = 'ANNULE' where false"); // seul le droit de colonne est testé ici
        assertThat(compter("select count(*) from paiement_patient")).isEqualTo(1);
    }
}
