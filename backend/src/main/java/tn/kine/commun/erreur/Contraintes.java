package tn.kine.commun.erreur;

import java.sql.SQLException;
import java.util.Optional;
import org.postgresql.util.PSQLException;

/**
 * Lecture du code SQLSTATE et du NOM de contrainte dans la chaîne de causes d'une exception de persistance (jamais dans le message,
 * qui peut contenir des valeurs : ADR-022 point 6). Les noms de contraintes sont des identifiants stables de V3.
 */
public final class Contraintes {

    /** Contrainte d'exclusion des créneaux d'un praticien (V3, ADR-022). */
    public static final String CRENEAU = "ex_rendez_vous_creneau";
    /** Unicité du code d'une PEC par cabinet (V4, S4-11) : 23505 sur ce nom = 409 CODE_PEC_DEJA_UTILISE. */
    public static final String CODE_PEC = "ux_pec_code";
    /** Unicité d'un jour férié par cabinet (V4_2, S3b) : 23505 sur ce nom = 409 JOUR_FERIE_DEJA_EXISTANT. */
    public static final String JOUR_FERIE_JOUR = "ux_jour_ferie_cabinet_jour";
    /** Une seule créance par séance (V5, S6a) : 23505 sur ce nom = l'ouverture concurrente d'une autre requête a gagné ; l'existante est renvoyée (200). */
    public static final String ENCAISSEMENT_RDV = "ux_encaissement_rdv";
    /** Une seule facture ACTIVE par encaissement (V5) : course entre deux émissions, la perdante relit la gagnante. */
    public static final String FACTURE_ACTIVE = "ux_facture_active";
    /** Un seul avoir par facture d'origine (V5) : course entre deux avoirs, la perdante reçoit FACTURE_DEJA_ANNULEE. */
    public static final String AVOIR_ORIGINE = "ux_avoir_origine";
    /** Une seule facture CNAM ACTIVE par PEC (V6) : course entre deux générations (impossible sous le verrou de la PEC, filet) : la perdante relit la gagnante. */
    public static final String FACTURE_PEC_ACTIVE = "ux_facture_pec_active";
    /** Une séance n'est jamais sur deux factures actives (V6) : filet, jamais atteint sous le verrou de la PEC. */
    public static final String FACTURE_SEANCE_ACTIVE = "ux_facture_seance_active";
    /** Un paiement ne s'annule qu'une fois (V5_1) : course entre deux annulations, la perdante reçoit PAIEMENT_DEJA_ANNULE. */
    public static final String PAIEMENT_ANNULATION = "ux_paiement_annulation";
    /** Une facture n'est que dans UNE déclaration ACTIVE (V8, S7a) : course entre deux ajouts (impossible sous le verrou de la PEC, filet) : la perdante est rejouée et reçoit FACTURE_DEJA_DECLAREE. */
    public static final String DECLARATION_FACTURE_ACTIVE = "ux_declaration_facture_active";
    /** Une PEC n'est que dans UNE déclaration ACTIVE (V8, S7a) : même filet. */
    public static final String DECLARATION_FACTURE_PEC_ACTIVE = "ux_declaration_facture_pec_active";
    /** Le code DEC est unique par cabinet et par année (V8, S7a) : filet du lot 2 (l'allocation est sous verrou). */
    public static final String DECLARATION_CODE = "ux_declaration_code";
    public static final String SQLSTATE_UNICITE = "23505";
    public static final String SQLSTATE_EXCLUSION = "23P01";
    public static final String SQLSTATE_CHECK = "23514";

    private Contraintes() {}

    public static Optional<SQLException> sql(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException s) return Optional.of(s);
        }
        return Optional.empty();
    }

    /** Vrai si l'exception est une violation d'unicité (23505) de la contrainte NOMMÉE donnée. */
    public static boolean violeUnicite(Throwable e, String contrainte) {
        return sql(e).filter(s -> SQLSTATE_UNICITE.equals(s.getSQLState()) && contrainte.equals(nom(s))).isPresent();
    }

    /** Nom de la contrainte violée (renseigné par le serveur PostgreSQL), ou {@code null}. */
    public static String nom(SQLException e) {
        return e instanceof PSQLException p && p.getServerErrorMessage() != null ? p.getServerErrorMessage().getConstraint() : null;
    }

    /** Deadlock détecté par PostgreSQL (deux insertions concurrentes qui s'attendent mutuellement sur la contrainte d'exclusion). */
    public static final String SQLSTATE_DEADLOCK = "40P01";
    /** Échec de sérialisation. */
    public static final String SQLSTATE_SERIALISATION = "40001";

    /** Vrai si l'exception est la violation (SQLSTATE 23P01) de la contrainte d'exclusion des créneaux. */
    public static boolean creneauOccupe(Throwable e) {
        return sql(e).filter(s -> SQLSTATE_EXCLUSION.equals(s.getSQLState()) && CRENEAU.equals(nom(s))).isPresent();
    }

    /**
     * Vrai si l'écriture d'un rendez-vous a perdu une course sur un créneau : violation de la contrainte d'exclusion (23P01) OU deadlock
     * (40P01) / échec de sérialisation (40001) entre deux écritures concurrentes. À n'utiliser QUE dans la création ou le déplacement
     * de rendez-vous : ailleurs, 40P01 et 40001 restent des erreurs inattendues.
     */
    public static boolean perdantDeCourseSurCreneau(Throwable e) {
        return creneauOccupe(e) || sql(e).filter(s -> SQLSTATE_DEADLOCK.equals(s.getSQLState()) || SQLSTATE_SERIALISATION.equals(s.getSQLState())).isPresent();
    }
}
