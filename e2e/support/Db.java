package support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Accès SQL direct (propriétaire du schéma) pour VÉRIFIER l'état en base ; seule exception : vieillissement de sessions. */
public final class Db {
    private Db() {}

    private static Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(Config.DB_URL, Config.DB_USER, Config.DB_PASSWORD);
    }

    public static long compterAudit(String email, String action) {
        return scalaire("select count(*) from audit_log a join utilisateur u on u.id = a.utilisateur_id "
                + "where lower(u.email) = lower(?) and a.action = ?", email, action);
    }

    public static String hash(String email) {
        return texte("select mot_de_passe_hash from utilisateur where lower(email) = lower(?)", email);
    }

    public static UUID cabinetDe(String email) {
        return UUID.fromString(texte("select cabinet_id::text from utilisateur where lower(email) = lower(?)", email));
    }

    public static long compterAuditCabinet(UUID cabinetId) {
        return scalaire("select count(*) from audit_log where cabinet_id = ?::uuid", cabinetId.toString());
    }

    public static List<String> colonnesAudit() {
        List<String> r = new ArrayList<>();
        try (Connection c = ouvrir();
             PreparedStatement s = c.prepareStatement("select column_name from information_schema.columns where table_name = 'audit_log'");
             ResultSet rs = s.executeQuery()) {
            while (rs.next()) r.add(rs.getString(1));
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    public static String detailsAudit(String email, String action) {
        return texte("select string_agg(coalesce(a.details::text,''), ' | ') from audit_log a join utilisateur u on u.id = a.utilisateur_id "
                + "where lower(u.email) = lower(?) and a.action = ?", email, action);
    }

    /** L'identifiant interne de session est le cookie SESSION décodé en base64. */
    private static String idSession(String cookieSession) {
        return new String(Base64.getDecoder().decode(cookieSession));
    }

    /** Simule l'expiration sur inactivité : dernier accès et échéance dans le passé. */
    public static void expirerInactivite(String cookieSession) {
        long passe = System.currentTimeMillis() - 2 * 3600_000L;
        executer("update spring_session set last_access_time = ?, expiry_time = ? where session_id = ?", passe, passe + 1800_000L,
                idSession(cookieSession));
    }

    /** Simule une session plus vieille que la durée absolue (12 h) mais encore active. */
    public static void vieillirCreation(String cookieSession) {
        executer("update spring_session set creation_time = ? where session_id = ?", System.currentTimeMillis() - 13 * 3600_000L,
                idSession(cookieSession));
    }

    public static long dureeInactiviteSecondes(String cookieSession) {
        return scalaire("select max_inactive_interval from spring_session where session_id = ?", idSession(cookieSession));
    }

    public static long compterSessions(String cookieSession) {
        return scalaire("select count(*) from spring_session where session_id = ?", idSession(cookieSession));
    }

    /** Tente un UPDATE sur audit_log avec le rôle applicatif : doit être refusé (ADR-006). Renvoie le SQLState ou AUTORISE. */
    public static String tenterUpdateAuditEnRoleApplicatif() {
        try (Connection c = DriverManager.getConnection(Config.DB_URL, "kine_app", "app-local-e2e");
             PreparedStatement s = c.prepareStatement("update audit_log set ip = 'x'")) {
            s.executeUpdate();
            return "AUTORISE";
        } catch (SQLException e) {
            return e.getSQLState();
        }
    }

    // ---- S2 : patients (lecture de vérification ; seul l'archivage est écrit, car aucun endpoint d'archivage n'existe en S2) ----

    /** Identifiant d'un patient du cabinet de l'e-mail donné, par nom et prénom exacts (le plus récent). */
    public static UUID patientDe(String emailCabinet, String nom, String prenom) {
        String id = texte("select id::text from patient where cabinet_id = ?::uuid and nom = ? and prenom = ? order by created_at desc limit 1",
                cabinetDe(emailCabinet).toString(), nom, prenom);
        return id == null ? null : UUID.fromString(id);
    }

    public static String numeroPieceChiffre(UUID patientId) {
        return texte("select numero_piece_chiffre from patient where id = ?::uuid", patientId.toString());
    }

    public static String numeroAffiliationChiffre(UUID patientId) {
        return texte("select numero_affiliation_chiffre from patient where id = ?::uuid", patientId.toString());
    }

    public static long compterAuditPatient(String action, UUID patientId) {
        return scalaire("select count(*) from audit_log where action = ? and patient_id = ?::uuid", action, patientId.toString());
    }

    /** Consentement le plus récent : version du texte, id de l'utilisateur qui l'a recueilli, présence d'un retrait. */
    public static String consentementCourant(UUID patientId) {
        return texte("select version_texte || '|' || recueilli_par::text || '|' || (retire_le is not null) from consentement "
                + "where patient_id = ?::uuid order by recueilli_le desc limit 1", patientId.toString());
    }

    public static String idUtilisateur(String email) {
        return texte("select id::text from utilisateur where lower(email) = lower(?)", email);
    }

    public static void archiverPatient(UUID patientId) {
        executer("update patient set archive_le = now() where id = ?::uuid", patientId.toString());
    }

    // ---- S3b : jours fériés (lecture de vérification uniquement) ----

    public static long compterJoursFeries(UUID cabinetId) {
        return scalaire("select count(*) from jour_ferie where cabinet_id = ?::uuid", cabinetId.toString());
    }

    /** Nombre de lignes jour_ferie pour ce cabinet et ce jour (0 ou 1 : unicité). */
    public static long compterJourFerie(UUID cabinetId, String jour) {
        return scalaire("select count(*) from jour_ferie where cabinet_id = ?::uuid and jour = ?::date", cabinetId.toString(), jour);
    }

    public static String libelleJourFerie(String jourFerieId) {
        return texte("select libelle from jour_ferie where id = ?::uuid", jourFerieId);
    }

    /** Lignes d'audit d'une action du cabinet : « details | patient_id nul ? », la plus récente d'abord. */
    public static List<String> auditsAction(UUID cabinetId, String action) {
        List<String> r = new ArrayList<>();
        try (Connection c = ouvrir();
             PreparedStatement s = c.prepareStatement("select coalesce(details::text,'') || ' | patientNul=' || (patient_id is null) || ' | ressource=' || coalesce(ressource_type,'') "
                     + "from audit_log where cabinet_id = ?::uuid and action = ? order by occurred_at desc")) {
            s.setObject(1, cabinetId.toString());
            s.setObject(2, action);
            try (ResultSet rs = s.executeQuery()) {
                while (rs.next()) r.add(rs.getString(1));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    public static long compterAuditAction(UUID cabinetId, String action) {
        return scalaire("select count(*) from audit_log where cabinet_id = ?::uuid and action = ?", cabinetId.toString(), action);
    }

    /** Valeur de serie_seances.nombre (nombre de séances DEMANDÉ, que les fériés sautés ne doivent pas réduire). */
    public static long nombreDeLaSerie(String serieId) {
        return scalaire("select nombre from serie_seances where id = ?::uuid", serieId);
    }

    public static long compterRendezVousDeLaSerie(String serieId) {
        return scalaire("select count(*) from rendez_vous where serie_id = ?::uuid", serieId);
    }

    private static long scalaire(String sql, Object... params) {
        return Long.parseLong(texte(sql, params));
    }

    private static String texte(String sql, Object... params) {
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(sql)) {
            lier(s, params);
            try (ResultSet rs = s.executeQuery()) {
                return rs.next() ? rs.getString(1) : null;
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
