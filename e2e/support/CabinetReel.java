package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Cabinet FICTIF NEUF pour les e2e de la déclaration CNAM (S7a) : créé par la commande d'onboarding du jar (comme en production), puis, SEULEMENT quand
 * le test le demande, passé en facturation RÉELLE par une ligne {@code validation_facturation} insérée en SQL avec le rôle propriétaire (l'API ne peut
 * jamais lever le mode essai, ADR-028). La pile de démonstration n'a que des factures d'essai : la déclaration ne s'y teste pas.
 * Chaque cabinet est indépendant (aucune donnée partagée avec la démo ni avec les autres tests). Les données restent en base (l'application ne supprime rien).
 */
public final class CabinetReel {
    /** Une facture CNAM préparée : identifiant, numéro affiché, identifiant de la PEC, nom du patient fictif, bureau. */
    public record Facture(String id, String numero, String pecId, String patientNom, String bureau) {}

    public final String email;
    public final String mdp;
    public final UUID id;
    public final ApiClient kine;
    private int decalage;

    private CabinetReel(String email, String mdp, UUID id, ApiClient kine) {
        this.email = email;
        this.mdp = mdp;
        this.id = id;
        this.kine = kine;
    }

    /** Cabinet neuf, EN MODE ESSAI (aucune ligne de validation) : les factures émises à ce stade sont des factures d'essai. */
    public static CabinetReel neufEnEssai(String nom) {
        Fixtures.CabinetNeuf c = Fixtures.creerCabinetNeuf(nom);
        return new CabinetReel(c.email(), c.mdp(), Db.cabinetDe(c.email()), c.kine());
    }

    /** Cabinet neuf déjà en facturation réelle. */
    public static CabinetReel neufReel(String nom) {
        CabinetReel c = neufEnEssai(nom);
        c.leverModeEssai();
        return c;
    }

    /** Insère la confirmation du comptable (fictive) : à partir de maintenant les factures émises sont réelles ; les anciennes d'essai le restent. */
    public void leverModeEssai() {
        executer("insert into validation_facturation (cabinet_id, confirmee_le, reference) values (?::uuid, current_date, 'Confirmation fictive e2e')", id.toString());
    }

    public Fixtures.Secretaire secretaire() {
        return Fixtures.creerSecretaireActive(kine);
    }

    /**
     * Facture CNAM de 10 séances à 11,500 DT (115,000 TTC, 107,477 HT, 7,523 TVA à 7 %) pour un patient fictif unique, PEC au bureau donné, accordée
     * puis confirmée, facture générée par l'API de facturation. Les jours de séance sont distincts d'un dossier à l'autre (créneaux exclusifs du kiné).
     */
    public Facture facture(String bureau) {
        Map<String, Object> pecCorps;
        String nom = Fixtures.nomUnique();
        JsonNode p = Fixtures.creerPatient(kine, nom, "Declare");
        UUID patient = UUID.fromString(p.path("id").asText());
        pecCorps = PecApi.corps(patient, PecApi.numeroUnique(), 10);
        pecCorps.put("bureauCnam", bureau);
        pecCorps.put("frequenceParSemaine", 3);
        String pecId = PecApi.creer(kine, pecCorps).path("id").asText();
        PecApi.accorder(kine, pecId, "ACCORDEE", 10);
        int base = decalage;
        decalage += 12;
        for (int i = 0; i < 10; i++) FacturationApi.seanceEffectuee(kine, patient, AgendaApi.lundiDans(2).plusDays(base + i), pecId, false);
        if (PecApi.confirmer(kine, pecId).statut() != 200) throw new IllegalStateException("confirmation de la PEC refusée");
        JsonNode f = FacturationApi.genererPecOk(kine, pecId);
        return new Facture(f.path("id").asText(), f.path("numeroAffiche").asText(), pecId, nom, bureau);
    }

    /** Facture HORS CNAM (séance sans PEC, encaissement puis facture) : ne doit JAMAIS être proposée à la déclaration. */
    public String factureHorsCnam() {
        String nom = Fixtures.nomUnique();
        JsonNode p = Fixtures.creerPatient(kine, nom, "HorsCnam");
        UUID patient = UUID.fromString(p.path("id").asText());
        int base = decalage;
        decalage += 2;
        JsonNode rdv = FacturationApi.seanceEffectuee(kine, patient, AgendaApi.lundiDans(2).plusDays(base));
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdv.path("id").asText(), 11_500);
        return FacturationApi.emettreOk(kine, enc.path("id").asText()).path("id").asText();
    }

    /**
     * Fait vieillir une facture : sa dernière séance devient celle d'il y a {@code jours} jours (préparation par SQL propriétaire ; la date des séances
     * futures des fixtures ne permettrait pas d'atteindre le seuil d'alerte).
     */
    public void vieillir(String factureId, int jours) {
        executer("update facture set date_premiere_seance = current_date - ?::int - 20, date_derniere_seance = current_date - ?::int where id = ?::uuid", jours, jours, factureId);
    }

    /** Nombre de liens facture-déclaration d'une déclaration (retirés compris). */
    public long liens(String declarationId) {
        return Long.parseLong(texte("select count(*) from declaration_facture where declaration_id = ?::uuid", declarationId));
    }

    /** Nombre de liens NON retirés d'une déclaration. */
    public long liensActifs(String declarationId) {
        return Long.parseLong(texte("select count(*) from declaration_facture where declaration_id = ?::uuid and not retiree", declarationId));
    }

    /** Nombre de factures et d'avoirs de la PEC. */
    public long documentsDeLaPec(String pecId) {
        return Long.parseLong(texte("select count(*) from facture where pec_id = ?::uuid", pecId));
    }

    /** Ligne de facture : statut, total TTC, numéro, type. */
    public List<String> ligneFacture(String factureId) {
        List<String> r = new ArrayList<>();
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement("select statut, total_ttc_millimes::text, numero::text, type from facture where id = ?::uuid")) {
            s.setString(1, factureId);
            try (ResultSet rs = s.executeQuery()) {
                rs.next();
                for (int i = 1; i <= 4; i++) r.add(rs.getString(i));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return r;
    }

    /**
     * Facture « devenue non déclarable » (annulée hors du chemin normal : l'avoir est refusé dans un brouillon), pour provoquer 409 DECLARATION_INCOMPLETE
     * à la confirmation ; même geste que les tests du back (SQL propriétaire).
     */
    public void annulerParSql(String factureId) {
        executer("update facture set statut = 'ANNULEE' where id = ?::uuid", factureId);
    }

    /**
     * Recule d'{@code jours} jours le moment de la confirmation d'une déclaration (SQL propriétaire) : la fenêtre du jour de dépôt (de la confirmation à
     * aujourd'hui) s'ouvre alors, sans quoi le seul jour permis est aujourd'hui.
     */
    public void reculerConfirmation(String declarationId, int jours) {
        executer("update declaration set confirmee_le = confirmee_le - make_interval(days => ?::int) where id = ?::uuid", jours, declarationId);
    }

    /** Statut de cycle CNAM de la PEC, lu par l'API de l'application. */
    public String cycleDeLaPec(String pecId) {
        return PecApi.lire(kine, pecId).path("statutCycle").asText();
    }

    /** Racine du numéro d'affiliation de la PEC (donnée qui ne doit figurer sur aucun document de la déclaration). */
    public String affiliationDeLaPec(String pecId) {
        return PecApi.lire(kine, pecId).path("affiliationRacine").asText();
    }

    public long compterDeclarations() {
        return Long.parseLong(texte("select count(*) from declaration where cabinet_id = ?::uuid", id.toString()));
    }

    public LocalDate aujourdhui() {
        return AgendaApi.aujourdhui();
    }

    private static Connection ouvrir() throws SQLException {
        return DriverManager.getConnection(Config.DB_URL, Config.DB_USER, Config.DB_PASSWORD);
    }

    private static String texte(String sql, Object... params) {
        try (Connection c = ouvrir(); PreparedStatement s = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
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
            for (int i = 0; i < params.length; i++) s.setObject(i + 1, params[i]);
            s.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
