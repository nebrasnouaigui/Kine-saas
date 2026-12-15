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
import tn.kine.commun.montant.Millimes;

/**
 * Plan S6a v0.2 section 2 (D8, tranches T1 à T3) : {@code V5__encaissement_facturation.sql}. SQL direct : colonnes du cabinet, validation_facturation
 * (lecture seule pour l'application), compteur_numerotation, encaissement, facture ; contraintes NOMMÉES, clés composites, droits du rôle applicatif.
 * Les tables paiement_patient et recu (tranche T4) sont ajoutées à la même V5 non commitée par la tranche suivante. Données fictives.
 */
class EncaissementFacturationMigrationTest extends FacturationTestBase {

    private UUID patientA1;
    private UUID patientA2;
    private UUID patientB1;
    private UUID rdvA1;
    private UUID rdvA2;
    private UUID rdvB1;

    @BeforeEach
    void preparer() throws Exception {
        patientA1 = patient(connecte(KINE_A), "Amel");
        patientA2 = patient(connecte(KINE_A), "Sami");
        patientB1 = patient(connecte(KINE_B), "Hela");
        rdvA1 = rendezVousUnique(connecte(KINE_A), patientA1, "2026-12-07", "09:00", null);
        rdvA2 = rendezVousUnique(connecte(KINE_A), patientA2, "2026-12-07", "10:00", null);
        rdvB1 = rendezVousUnique(connecte(KINE_B), patientB1, "2026-12-07", "09:00", null);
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

    private UUID insereEncaissement(UUID cabinet, UUID rdv, UUID patient, UUID pec, boolean horsAccord, long total, long part, long reste) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into encaissement (id, cabinet_id, rendez_vous_id, patient_id, pec_id, hors_accord, tarif_total_millimes,"
                + " part_cnam_millimes, reste_a_charge_millimes, statut) values (?, ?, ?, ?, ?, ?, ?, ?, ?, 'OUVERTE')",
                id, cabinet, rdv, patient, pec, horsAccord, total, part, reste);
        return id;
    }

    private UUID encaissementHorsCnamA1() {
        return insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, false, 26_500, 0, 26_500);
    }

    /** Une ligne de facture ; les montants et l'état sont ceux du test, le reste est neutre (fictif). */
    private UUID insereFacture(UUID cabinet, UUID encaissement, UUID patient, String type, boolean essai, int numero, UUID origine, String motif,
                               String statut, long ttc, long ht, long tva, UUID creePar) {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into facture (id, cabinet_id, type, essai, annee, numero, date_emission, patient_id, encaissement_id,"
                + " facture_origine_id, statut, motif_avoir, taux_tva_bp, total_ttc_millimes, total_ht_millimes, total_tva_millimes, date_prestation,"
                + " client_nom, emetteur_nom, cree_par) values (?, ?, ?, ?, 2026, ?, DATE '2026-12-07', ?, ?, ?, ?, ?, 700, ?, ?, ?, DATE '2026-12-07',"
                + " 'Fictif Amel', 'Cabinet fictif', ?)", id, cabinet, type, essai, numero, patient, encaissement, origine, statut, motif, ttc, ht, tva, creePar);
        return id;
    }

    private UUID factureA1(UUID encaissement, int numero) {
        return insereFacture(cabinetA.id(), encaissement, patientA1, "FACTURE", true, numero, null, null, "EMISE", 26_500, 24_766, 1_734, kineA.id());
    }

    @Test
    void les_tables_sont_vides_apres_migration_et_la_version_5_est_appliquee() {
        for (String table : List.of("validation_facturation", "compteur_numerotation", "encaissement", "facture")) {
            assertThat(compter("select count(*) from " + table)).as(table).isZero();
        }
        assertThat(compter("select count(*) from flyway_schema_history where version = '5' and success")).isEqualTo(1);
    }

    @Test
    void un_cabinet_cree_sans_preciser_le_taux_recoit_700_et_les_colonnes_facultatives_sont_nulles() {
        UUID id = UUID.randomUUID();
        proprietaire().update("insert into cabinet (id, nom, fuseau, created_at) values (?, 'Cabinet fictif C', 'Africa/Tunis', now())", id);
        assertThat(proprietaire().queryForObject("select taux_tva_bp from cabinet where id = ?", Integer.class, id)).isEqualTo(700);
        assertThat(proprietaire().queryForObject("select tarif_seance_defaut_millimes from cabinet where id = ?", Long.class, id)).isNull();
        assertThat(proprietaire().queryForObject("select identifiant_fiscal from cabinet where id = ?", String.class, id)).isNull();
        assertThat(proprietaire().queryForObject("select adresse from cabinet where id = ?", String.class, id)).isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 10_001})
    void le_taux_de_tva_hors_0_a_10000_est_refuse_sur_la_contrainte_nommee(int taux) {
        assertThatThrownBy(() -> proprietaire().update("update cabinet set taux_tva_bp = ? where id = ?", taux, cabinetA.id()))
                .hasMessageContaining("ck_cabinet_tva");
    }

    @Test
    void les_bornes_0_et_10000_du_taux_et_un_tarif_positif_sont_acceptes_un_tarif_nul_ou_negatif_refuse() {
        proprietaire().update("update cabinet set taux_tva_bp = 0 where id = ?", cabinetA.id());
        proprietaire().update("update cabinet set taux_tva_bp = 10000 where id = ?", cabinetA.id());
        proprietaire().update("update cabinet set tarif_seance_defaut_millimes = 1 where id = ?", cabinetA.id());
        assertThatThrownBy(() -> proprietaire().update("update cabinet set tarif_seance_defaut_millimes = 0 where id = ?", cabinetA.id()))
                .hasMessageContaining("ck_cabinet_tarif");
        assertThatThrownBy(() -> proprietaire().update("update cabinet set tarif_seance_defaut_millimes = -5 where id = ?", cabinetA.id()))
                .hasMessageContaining("ck_cabinet_tarif");
        proprietaire().update("update cabinet set tarif_seance_defaut_millimes = ? where id = ?", Millimes.MAX_TARIF, cabinetA.id()); // plafond exact accepté
        assertThatThrownBy(() -> proprietaire().update("update cabinet set tarif_seance_defaut_millimes = ? where id = ?", Millimes.MAX_TARIF + 1, cabinetA.id()))
                .hasMessageContaining("ck_cabinet_tarif");
        assertThatThrownBy(() -> proprietaire().update("update cabinet set tarif_seance_defaut_millimes = 1000000000000000 where id = ?", cabinetA.id()))
                .hasMessageContaining("ck_cabinet_tarif");
    }

    @Test
    void toutes_les_contraintes_des_nouvelles_tables_sont_nommees() {
        List<String> noms = proprietaire().queryForList("select conname from pg_constraint where conrelid in ('validation_facturation'::regclass,"
                + " 'compteur_numerotation'::regclass, 'encaissement'::regclass, 'facture'::regclass)", String.class);
        assertThat(noms).contains("pk_validation_facturation", "fk_validation_facturation_cabinet", "ck_validation_reference",
                "pk_compteur_numerotation", "fk_compteur_cabinet", "ck_compteur_type", "ck_compteur_dernier",
                "pk_encaissement", "ux_encaissement_rdv", "ux_encaissement_id_cabinet", "ux_encaissement_id_patient_cabinet", "fk_encaissement_rdv",
                "fk_encaissement_pec", "fk_encaissement_cabinet", "ck_encaissement_statut", "ck_encaissement_montants", "ck_encaissement_part",
                "ck_encaissement_hors_accord",
                "pk_facture", "ux_facture_numero", "ux_facture_id_cabinet", "fk_facture_cabinet", "fk_facture_encaissement", "fk_facture_origine",
                "fk_facture_cree_par", "ck_facture_type", "ck_facture_statut", "ck_facture_motif", "ck_facture_forme", "ck_facture_taux",
                "ck_facture_numero");
        assertThat(noms).noneMatch(n -> n.matches(".*_(check|fkey|key|pkey|check[0-9]+|excl)"));
        assertThat(proprietaire().queryForList("select indexname from pg_indexes where tablename = 'facture'", String.class))
                .contains("ux_facture_active", "ux_avoir_origine");
    }

    @Test
    void le_type_d_un_compteur_est_limite_aux_suites_connues_et_le_numero_est_positif() {
        proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'FACTURE_ESSAI', '2026', 1)", cabinetA.id());
        assertThatThrownBy(() -> proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'AVOIR', '2026', 1)",
                cabinetA.id())).hasMessageContaining("ck_compteur_type");
        assertThatThrownBy(() -> proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'RECU', '2026', 0)",
                cabinetA.id())).hasMessageContaining("ck_compteur_dernier");
        assertThatThrownBy(() -> proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'FACTURE_ESSAI', '2026', 2)",
                cabinetA.id())).hasMessageContaining("pk_compteur_numerotation");
    }

    @Test
    void la_reference_de_validation_ne_peut_pas_etre_vide() {
        assertThatThrownBy(() -> proprietaire().update("insert into validation_facturation (cabinet_id, confirmee_le, reference) values (?, DATE '2026-11-21', '  ')",
                cabinetA.id())).hasMessageContaining("ck_validation_reference");
        leverModeEssai(cabinetA.id());
        assertThatThrownBy(() -> leverModeEssai(cabinetA.id())).hasMessageContaining("pk_validation_facturation");
    }

    // encaissement

    @Test
    void un_encaissement_valide_est_accepte_et_une_seconde_ouverture_de_la_meme_seance_refusee() {
        insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, false, 26_500, 0, 26_500);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, false, 26_500, 0, 26_500)).hasMessageContaining("ux_encaissement_rdv");
    }

    @Test
    void les_montants_de_l_encaissement_sont_controles_par_la_contrainte_nommee() {
        UUID pec = inserePec(cabinetA.id(), patientA1, kineA.id(), 1);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, false, 0, 0, 0)).hasMessageContaining("ck_encaissement_montants"); // total nul
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, false, 26_500, -1, 26_501)).hasMessageContaining("ck_encaissement_montants"); // part negative
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, false, 26_500, 11_500, 14_999)).hasMessageContaining("ck_encaissement_montants"); // reste faux
        insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, false, 26_500, 11_500, 15_000);
        insereEncaissement(cabinetA.id(), rdvA2, patientA2, null, false, 5_000, 0, 5_000);
    }

    @Test
    void le_tarif_total_d_une_creance_est_plafonne_a_100_000_dt_par_la_contrainte_nommee() {
        insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, false, Millimes.MAX_TARIF, 0, Millimes.MAX_TARIF); // plafond exact accepté
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA2, patientA2, null, false, Millimes.MAX_TARIF + 1, 0, Millimes.MAX_TARIF + 1))
                .hasMessageContaining("ck_encaissement_montants");
    }

    @Test
    void un_total_inferieur_a_la_part_donne_un_reste_nul() {
        UUID pec = inserePec(cabinetA.id(), patientA1, kineA.id(), 1);
        insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, false, 8_000, 11_500, 0);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA2, patientA2, null, false, 8_000, 11_500, -3_500)).hasMessageContaining("ck_encaissement_");
    }

    @Test
    void une_part_cnam_exige_une_pec_et_une_seance_non_hors_accord() {
        UUID pec = inserePec(cabinetA.id(), patientA1, kineA.id(), 1);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, false, 26_500, 11_500, 15_000)).hasMessageContaining("ck_encaissement_part");
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, true, 26_500, 11_500, 15_000)).hasMessageContaining("ck_encaissement_part");
        insereEncaissement(cabinetA.id(), rdvA1, patientA1, pec, true, 26_500, 0, 26_500); // hors accord : part 0
    }

    @Test
    void hors_accord_exige_une_pec() {
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, null, true, 26_500, 0, 26_500)).hasMessageContaining("ck_encaissement_hors_accord");
    }

    @Test
    void le_statut_de_l_encaissement_est_limite_a_ouverte_et_abandonnee() {
        UUID id = encaissementHorsCnamA1();
        proprietaire().update("update encaissement set statut = 'ABANDONNEE' where id = ?", id);
        assertThatThrownBy(() -> proprietaire().update("update encaissement set statut = 'PAYEE' where id = ?", id)).hasMessageContaining("ck_encaissement_statut");
    }

    @Test
    void les_cles_composites_de_l_encaissement_refusent_un_patient_une_pec_ou_un_cabinet_croises() {
        // séance de A1 avec le patient A2 : le triplet (rdv, patient, cabinet) n'existe pas
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA2, null, false, 26_500, 0, 26_500)).hasMessageContaining("fk_encaissement_rdv");
        // séance du cabinet B déclarée dans le cabinet A
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvB1, patientB1, null, false, 26_500, 0, 26_500)).hasMessageContaining("fk_encaissement_rdv");
        // PEC d'un autre patient du même cabinet
        UUID pecDeA2 = inserePec(cabinetA.id(), patientA2, kineA.id(), 2);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pecDeA2, false, 26_500, 11_500, 15_000)).hasMessageContaining("fk_encaissement_pec");
        // PEC d'un autre cabinet
        UUID pecDeB1 = inserePec(cabinetB.id(), patientB1, kineB.id(), 1);
        assertThatThrownBy(() -> insereEncaissement(cabinetA.id(), rdvA1, patientA1, pecDeB1, false, 26_500, 11_500, 15_000)).hasMessageContaining("fk_encaissement_pec");
    }

    // facture

    @Test
    void une_facture_et_un_avoir_valides_sont_acceptes() {
        UUID enc = encaissementHorsCnamA1();
        UUID facture = factureA1(enc, 1);
        insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, facture, "ERREUR_MONTANT", "EMISE", -26_500, -24_766, -1_734, kineA.id());
    }

    @Test
    void la_forme_d_une_facture_et_d_un_avoir_est_controlee_par_ck_facture_forme() {
        UUID enc = encaissementHorsCnamA1();
        UUID facture = factureA1(enc, 1);
        // facture dont HT + TVA différent de TTC
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 2, null, null, "EMISE", 26_500, 24_766, 1_735, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        // facture de TTC nul ou négatif
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 2, null, null, "ANNULEE", 0, 0, 0, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        // facture avec une origine ou un motif
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 2, facture, null, "ANNULEE", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 2, null, "AUTRE", "ANNULEE", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        // avoir sans motif, sans origine, de TTC positif ou annulé
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, facture, null, "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, null, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, facture, "AUTRE", "EMISE", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, facture, "AUTRE", "ANNULEE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ck_facture_forme");
    }

    @Test
    void type_statut_motif_taux_et_numero_hors_liste_sont_refuses_par_leur_contrainte() {
        UUID enc = encaissementHorsCnamA1();
        UUID facture = factureA1(enc, 1);
        // un type inconnu échoue aussi sur ck_facture_forme (évaluée avant, ordre alphabétique) : l'une des deux, toutes deux nommées
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "NOTE", true, 2, null, null, "EMISE", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageMatching("(?s).*(ck_facture_type|ck_facture_forme).*");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 2, null, null, "BROUILLON", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageContaining("ck_facture_statut");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, facture, "TEXTE LIBRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ck_facture_motif");
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 0, facture, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ck_facture_numero");
        assertThatThrownBy(() -> proprietaire().update("update facture set taux_tva_bp = 10001 where id = ?", facture)).hasMessageContaining("ck_facture_taux");
    }

    @Test
    void les_cinq_motifs_d_avoir_de_la_liste_fermee_sont_acceptes() {
        UUID enc = encaissementHorsCnamA1();
        int numero = 1;
        for (String motif : List.of("ERREUR_MONTANT", "ERREUR_PATIENT", "SEANCE_NON_REALISEE", "REGULARISATION_CNAM", "AUTRE")) {
            // une facture d'origine ANNULEE par motif (l'index partiel ne limite que les factures EMISE), puis son avoir
            UUID origine = insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, numero++, null, null, "ANNULEE", 26_500, 24_766, 1_734, kineA.id());
            insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, numero++, origine, motif, "EMISE", -26_500, -24_766, -1_734, kineA.id());
        }
        assertThat(compter("select count(*) from facture where type = 'AVOIR'")).isEqualTo(5);
    }

    @Test
    void le_numero_est_unique_par_cabinet_essai_annee_et_les_suites_essai_et_reelle_sont_independantes() {
        UUID enc = encaissementHorsCnamA1();
        UUID origine = factureA1(enc, 1);
        // même numéro, même suite : refusé
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 1, origine, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ux_facture_numero");
        // même numéro dans la suite réelle (essai = faux) : accepté
        insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", false, 1, origine, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id());
    }

    @Test
    void le_meme_numero_est_accepte_dans_un_autre_cabinet() {
        UUID encA = encaissementHorsCnamA1();
        factureA1(encA, 1);
        UUID encB = insereEncaissement(cabinetB.id(), rdvB1, patientB1, null, false, 26_500, 0, 26_500);
        insereFacture(cabinetB.id(), encB, patientB1, "FACTURE", true, 1, null, null, "EMISE", 26_500, 24_766, 1_734, kineB.id());
        assertThat(compter("select count(*) from facture where numero = 1")).isEqualTo(2);
    }

    @Test
    void une_seule_facture_active_par_encaissement_mais_une_nouvelle_apres_annulation() {
        UUID enc = encaissementHorsCnamA1();
        UUID premiere = factureA1(enc, 1);
        assertThatThrownBy(() -> factureA1(enc, 2)).hasMessageContaining("ux_facture_active");
        proprietaire().update("update facture set statut = 'ANNULEE' where id = ?", premiere);
        factureA1(enc, 3);
    }

    @Test
    void un_avoir_par_facture_d_origine() {
        UUID enc = encaissementHorsCnamA1();
        UUID origine = factureA1(enc, 1);
        insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, origine, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id());
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 3, origine, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("ux_avoir_origine");
    }

    @Test
    void les_cles_composites_de_la_facture_refusent_un_patient_un_cabinet_ou_une_origine_croises() {
        UUID enc = encaissementHorsCnamA1();
        // facture au nom d'un autre patient que celui de l'encaissement
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA2, "FACTURE", true, 1, null, null, "EMISE", 26_500, 24_766, 1_734, kineA.id()))
                .hasMessageContaining("fk_facture_encaissement");
        // facture du cabinet B sur l'encaissement du cabinet A
        assertThatThrownBy(() -> insereFacture(cabinetB.id(), enc, patientA1, "FACTURE", true, 1, null, null, "EMISE", 26_500, 24_766, 1_734, kineB.id()))
                .hasMessageContaining("fk_facture_encaissement");
        // auteur d'un autre cabinet
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "FACTURE", true, 1, null, null, "EMISE", 26_500, 24_766, 1_734, kineB.id()))
                .hasMessageContaining("fk_facture_cree_par");
        // origine d'une facture d'un autre cabinet
        UUID encB = insereEncaissement(cabinetB.id(), rdvB1, patientB1, null, false, 26_500, 0, 26_500);
        UUID factureB = insereFacture(cabinetB.id(), encB, patientB1, "FACTURE", true, 1, null, null, "EMISE", 26_500, 24_766, 1_734, kineB.id());
        assertThatThrownBy(() -> insereFacture(cabinetA.id(), enc, patientA1, "AVOIR", true, 2, factureB, "AUTRE", "EMISE", -26_500, -24_766, -1_734, kineA.id()))
                .hasMessageContaining("fk_facture_origine");
    }

    // droits du rôle applicatif

    @Test
    void validation_facturation_est_en_lecture_seule_pour_le_role_applicatif() throws Exception {
        leverModeEssai(cabinetA.id());
        enTantQueApplication("select count(*) from validation_facturation");
        refuseParLesDroits("insert into validation_facturation (cabinet_id, confirmee_le, reference) values ('" + cabinetB.id() + "', DATE '2026-11-21', 'x')");
        refuseParLesDroits("update validation_facturation set reference = 'modifiee'");
        refuseParLesDroits("delete from validation_facturation");
        refuseParLesDroits("truncate validation_facturation");
    }

    @Test
    void la_facture_ne_se_supprime_pas_et_seul_le_statut_se_modifie() throws Exception {
        UUID enc = encaissementHorsCnamA1();
        factureA1(enc, 1);
        refuseParLesDroits("delete from facture");
        refuseParLesDroits("truncate facture");
        refuseParLesDroits("update facture set total_ttc_millimes = 1");
        refuseParLesDroits("update facture set taux_tva_bp = 0");
        refuseParLesDroits("update facture set numero = 99");
        refuseParLesDroits("update facture set essai = false");
        refuseParLesDroits("update facture set client_nom = 'autre'");
        enTantQueApplication("update facture set statut = 'ANNULEE'");
        enTantQueApplication("select count(*) from facture");
    }

    @Test
    void l_encaissement_se_modifie_mais_ne_se_supprime_pas_et_le_compteur_ne_se_supprime_pas() throws Exception {
        encaissementHorsCnamA1();
        enTantQueApplication("update encaissement set statut = 'ABANDONNEE'");
        refuseParLesDroits("delete from encaissement");
        refuseParLesDroits("truncate encaissement");
        proprietaire().update("insert into compteur_numerotation (cabinet_id, type, cle, dernier_numero) values (?, 'RECU', '2026', 1)", cabinetA.id());
        enTantQueApplication("update compteur_numerotation set dernier_numero = dernier_numero + 1");
        refuseParLesDroits("delete from compteur_numerotation");
        refuseParLesDroits("truncate compteur_numerotation");
    }

    @Test
    void le_role_applicatif_peut_ecrire_les_parametres_de_facturation_du_cabinet() throws Exception {
        enTantQueApplication("update cabinet set taux_tva_bp = 0, tarif_seance_defaut_millimes = 26500, identifiant_fiscal = 'FICTIF-0', adresse = 'Adresse fictive'");
        assertThat(proprietaire().queryForObject("select taux_tva_bp from cabinet where id = ?", Integer.class, cabinetA.id())).isZero();
    }
}
