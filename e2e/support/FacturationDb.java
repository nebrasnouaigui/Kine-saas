package support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Vérification et NETTOYAGE SQL (rôle propriétaire) des données S6a créées par les tests. L'application ne supprime jamais rien (aucun DELETE
 * pour le rôle applicatif) ; le nettoyage est donc fait ici, sur les seuls patients fictifs uniques des tests, puis les compteurs de numérotation
 * sont recalés sur les factures restantes (la suite reste sans trou). Le journal d'audit n'est jamais touché.
 */
public final class FacturationDb {
    private FacturationDb() {}

    /** Paramètres de facturation d'un cabinet, tels qu'ils étaient avant le test. */
    public record Parametres(UUID cabinetId, int tauxTvaBp, Long tarifMillimes, String identifiantFiscal, String adresse) {}

    private static Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(Config.DB_URL, Config.DB_USER, Config.DB_PASSWORD);
    }

    public static Parametres lireParametres(UUID cabinetId) {
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(
                "select taux_tva_bp, tarif_seance_defaut_millimes, identifiant_fiscal, adresse from cabinet where id = ?::uuid")) {
            s.setString(1, cabinetId.toString());
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                long tarif = rs.getLong(2);
                Long tarifObj = rs.wasNull() ? null : tarif;
                return new Parametres(cabinetId, rs.getInt(1), tarifObj, rs.getString(3), rs.getString(4));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void ecrireParametres(Parametres p) {
        executer("update cabinet set taux_tva_bp = ?, tarif_seance_defaut_millimes = ?, identifiant_fiscal = ?, adresse = ? where id = ?::uuid",
                p.tauxTvaBp(), p.tarifMillimes(), p.identifiantFiscal(), p.adresse(), p.cabinetId().toString());
    }

    public static void viderTarifDefaut(UUID cabinetId) {
        executer("update cabinet set tarif_seance_defaut_millimes = null where id = ?::uuid", cabinetId.toString());
    }

    public static String texteUn(String sql, Object... params) {
        return texte(sql, params);
    }

    public static long compter(String sql, Object... params) {
        return Long.parseLong(texte(sql, params));
    }

    public static long compterEncaissementsRdv(String rdvId) {
        return compter("select count(*) from encaissement where rendez_vous_id = ?::uuid", rdvId);
    }

    public static long compterEncaissementsPatient(UUID patientId) {
        return compter("select count(*) from encaissement where patient_id = ?::uuid", patientId.toString());
    }

    public static long compterFacturesPatient(UUID patientId) {
        return compter("select count(*) from facture where patient_id = ?::uuid", patientId.toString());
    }

    public static long compterFacturesCabinet(UUID cabinetId) {
        return compter("select count(*) from facture where cabinet_id = ?::uuid", cabinetId.toString());
    }

    public static long compterEncaissementsCabinet(UUID cabinetId) {
        return compter("select count(*) from encaissement where cabinet_id = ?::uuid", cabinetId.toString());
    }

    /** Dernier numéro du compteur d'une suite (FACTURE ou FACTURE_ESSAI) pour l'année, 0 si aucune ligne. */
    public static long dernierNumero(UUID cabinetId, String type, int annee) {
        return compter("select coalesce(max(dernier_numero), 0) from compteur_numerotation where cabinet_id = ?::uuid and type = ? and cle = ?",
                cabinetId.toString(), type, String.valueOf(annee));
    }

    public static long compterLignesCompteur(UUID cabinetId, String type) {
        return compter("select count(*) from compteur_numerotation where cabinet_id = ?::uuid and type = ?", cabinetId.toString(), type);
    }

    /** Ligne de facture : type, essai, statut, TTC, HT, TVA, taux, numéro, année, origine (vide si nulle), motif (vide si nul), nom du client. */
    public static List<String> ligneFacture(String factureId) {
        return ligne("select type, essai::text, statut, total_ttc_millimes::text, total_ht_millimes::text, total_tva_millimes::text, taux_tva_bp::text,"
                + " numero::text, annee::text, coalesce(facture_origine_id::text, ''), coalesce(motif_avoir, ''), client_nom from facture where id = ?::uuid", factureId);
    }

    /** Ligne d'encaissement : pec_id (vide si nul), hors_accord, total, part CNAM, reste, statut. */
    public static List<String> ligneEncaissement(String encaissementId) {
        return ligne("select coalesce(pec_id::text, ''), hors_accord::text, tarif_total_millimes::text, part_cnam_millimes::text,"
                + " reste_a_charge_millimes::text, statut from encaissement where id = ?::uuid", encaissementId);
    }

    /** Numéros des factures ET avoirs d'un cabinet pour une suite et une année, triés. Sert au contrôle de continuité 1..max. */
    public static List<Integer> numeros(UUID cabinetId, boolean essai, int annee) {
        List<Integer> r = new ArrayList<>();
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(
                "select numero from facture where cabinet_id = ?::uuid and essai = ? and annee = ? order by numero")) {
            s.setString(1, cabinetId.toString());
            s.setBoolean(2, essai);
            s.setInt(3, annee);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) r.add(rs.getInt(1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    /**
     * Supprime les avoirs, factures et encaissements des patients donnés (créés par le test), puis recale les compteurs FACTURE et
     * FACTURE_ESSAI de leur cabinet sur le plus grand numéro restant (ligne supprimée s'il ne reste rien). Les patients sont fictifs et uniques.
     */
    public static void nettoyer(UUID cabinetId, Collection<UUID> patients) {
        if (patients.isEmpty()) return;
        for (UUID p : patients) {
            String id = p.toString();
            executer("delete from recu where cabinet_id = ?::uuid and paiement_id in (select p.id from paiement_patient p join encaissement e on e.id = p.encaissement_id where e.patient_id = ?::uuid)", cabinetId.toString(), id);
            executer("delete from paiement_patient where type = 'ANNULATION' and encaissement_id in (select id from encaissement where patient_id = ?::uuid)", id);
            executer("delete from paiement_patient where encaissement_id in (select id from encaissement where patient_id = ?::uuid)", id);
            executer("delete from facture_seance where patient_id = ?::uuid and facture_id in (select id from facture where type = 'AVOIR')", id);
            executer("delete from facture where patient_id = ?::uuid and type = 'AVOIR'", id);
            executer("delete from facture_seance where patient_id = ?::uuid", id);
            executer("delete from facture where patient_id = ?::uuid", id);
            executer("delete from encaissement where patient_id = ?::uuid", id);
        }
        recalerCompteurs(cabinetId);
    }

    public static void recalerCompteurs(UUID cabinetId) {
        executer("update compteur_numerotation k set dernier_numero = m.maxi from (select annee, max(numero) as maxi from recu "
                + "where cabinet_id = ?::uuid group by annee) m where k.cabinet_id = ?::uuid and k.type = 'RECU' and k.cle = m.annee::text",
                cabinetId.toString(), cabinetId.toString());
        executer("delete from compteur_numerotation k where k.cabinet_id = ?::uuid and k.type = 'RECU' and not exists "
                + "(select 1 from recu r where r.cabinet_id = k.cabinet_id and r.annee::text = k.cle)", cabinetId.toString());
        for (boolean essai : new boolean[] {true, false}) {
            String type = essai ? "FACTURE_ESSAI" : "FACTURE";
            executer("update compteur_numerotation k set dernier_numero = m.maxi from (select annee, max(numero) as maxi from facture "
                    + "where cabinet_id = ?::uuid and essai = ? group by annee) m "
                    + "where k.cabinet_id = ?::uuid and k.type = ? and k.cle = m.annee::text", cabinetId.toString(), essai, cabinetId.toString(), type);
            executer("delete from compteur_numerotation k where k.cabinet_id = ?::uuid and k.type = ? and not exists "
                    + "(select 1 from facture f where f.cabinet_id = k.cabinet_id and f.essai = ? and f.annee::text = k.cle)", cabinetId.toString(), type, essai);
        }
    }

    // ---- S6b lot 2 : lignes des factures PEC ----

    public static long compterLignes(String factureId) {
        return compter("select count(*) from facture_seance where facture_id = ?::uuid", factureId);
    }

    public static long compterLignesLiberees(String factureId) {
        return compter("select count(*) from facture_seance where facture_id = ?::uuid and liberee", factureId);
    }

    public static long sommeLignes(String factureId) {
        return compter("select coalesce(sum(montant_ttc_millimes), 0) from facture_seance where facture_id = ?::uuid", factureId);
    }

    /** Nombre de lignes de facture PEC (toutes factures) pour un rendez-vous. */
    public static long compterLignesRdv(String rdvId) {
        return compter("select count(*) from facture_seance where rendez_vous_id = ?::uuid", rdvId);
    }

    public static long compterFacturesPec(String pecId) {
        return compter("select count(*) from facture where pec_id = ?::uuid", pecId);
    }

    public static long compterLignesPatient(UUID patientId) {
        return compter("select count(*) from facture_seance where patient_id = ?::uuid", patientId.toString());
    }

    /** Tentative de DELETE d'une ligne d'une table par le rôle applicatif : retourne le message d'erreur (droit refusé) ou null si ça a réussi. */
    public static String tenterSupprimerEnRoleApplicatif(String table, String id) {
        try (Connection c = DriverManager.getConnection(Config.DB_URL, "kine_app", "app-local-e2e"); PreparedStatement s = c.prepareStatement(
                "delete from " + table + " where id = ?::uuid")) {
            s.setString(1, id);
            s.executeUpdate();
            return null;
        } catch (SQLException e) {
            return e.getMessage();
        }
    }

    // ---- Lot 2 ----

    /** Dernier numéro de reçu du cabinet pour l'année, 0 si aucun. */
    public static long dernierRecu(UUID cabinetId, int annee) {
        return compter("select coalesce(max(numero), 0) from recu where cabinet_id = ?::uuid and annee = ?", cabinetId.toString(), annee);
    }

    public static long dernierCompteurRecu(UUID cabinetId, int annee) {
        return compter("select coalesce(max(dernier_numero), 0) from compteur_numerotation where cabinet_id = ?::uuid and type = 'RECU' and cle = ?",
                cabinetId.toString(), String.valueOf(annee));
    }

    public static long compterPaiements(String encaissementId) {
        return compter("select count(*) from paiement_patient where encaissement_id = ?::uuid", encaissementId);
    }

    public static long compterPaiementsPatient(UUID patientId) {
        return compter("select count(*) from paiement_patient p join encaissement e on e.id = p.encaissement_id where e.patient_id = ?::uuid", patientId.toString());
    }

    public static long compterRecusPatient(UUID patientId) {
        return compter("select count(*) from recu r join paiement_patient p on p.id = r.paiement_id join encaissement e on e.id = p.encaissement_id where e.patient_id = ?::uuid",
                patientId.toString());
    }

    /** Ligne de paiement : type, montant, mode, date, annule_paiement_id (vide si nul). */
    public static List<String> lignePaiement(String paiementId) {
        return ligne("select type, montant_millimes::text, mode, date_paiement::text, coalesce(annule_paiement_id::text, '') from paiement_patient where id = ?::uuid", paiementId);
    }

    /** Ligne de reçu : statut, année, numéro. */
    public static List<String> ligneRecu(String recuId) {
        return ligne("select statut, annee::text, numero::text from recu where id = ?::uuid", recuId);
    }

    /** Préparation : date un paiement à un autre jour (rôle propriétaire ; l'application n'écrit jamais dans le passé). */
    public static void deplacerPaiement(String paiementId, java.time.LocalDate jour) {
        executer("update paiement_patient set date_paiement = ?::date where id = ?::uuid", jour.toString(), paiementId);
    }

    public static String statutEncaissement(String encaissementId) {
        return texte("select statut from encaissement where id = ?::uuid", encaissementId);
    }

    /** Tentative d'UPDATE de paiement_patient par le rôle applicatif : retourne le message d'erreur (droit refusé) ou null si ça a réussi. */
    public static String tenterModifierPaiementEnRoleApplicatif(String paiementId) {
        try (Connection c = DriverManager.getConnection(Config.DB_URL, "kine_app", "app-local-e2e"); PreparedStatement s = c.prepareStatement(
                "update paiement_patient set montant_millimes = 1 where id = ?::uuid")) {
            s.setString(1, paiementId);
            s.executeUpdate();
            return null;
        } catch (SQLException e) {
            return e.getMessage();
        }
    }

    private static List<String> ligne(String sql, Object... params) {
        List<String> r = new ArrayList<>();
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(sql)) {
            lier(s, params);
            try (ResultSet rs = s.executeQuery()) {
                if (!rs.next()) throw new IllegalStateException("Aucune ligne pour : " + sql);
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) r.add(rs.getString(i));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    private static String texte(String sql, Object... params) {
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(sql)) {
            lier(s, params);
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                return rs.getString(1);
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void executer(String sql, Object... params) {
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(sql)) {
            lier(s, params);
            s.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void lier(PreparedStatement s, Object[] params) throws SQLException {
        for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
    }
}
