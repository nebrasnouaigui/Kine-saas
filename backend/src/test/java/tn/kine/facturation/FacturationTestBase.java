package tn.kine.facturation;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.priseencharge.PecTestBase;
import tn.kine.support.ClientHttp;

/**
 * Outils communs des tests de l'encaissement et de la facture (S6a). Données FICTIVES : patients « Fictif », montants 11 500 / 26 500 millimes,
 * PEC 13/2026/000n au tarif CNAM 11 500, e-mails en {@code @example.test}. Aucun identifiant fiscal, adresse ni numéro de compte réel.
 */
public abstract class FacturationTestBase extends PecTestBase {

    protected static final String ENC = "/api/v1/encaissements";
    protected static final String FACTURES = "/api/v1/factures";
    protected static final String PARAMETRES = "/api/v1/cabinet/parametres";

    /** Séance EFFECTUE (sans PEC) d'un patient : un jour et une heure distincts par appel évitent le chevauchement de créneau. */
    protected UUID seanceEffectuee(ClientHttp kine, UUID patient, String jourIso, String heure) throws Exception {
        UUID rdv = rendezVousUnique(kine, patient, jourIso, heure, null);
        statut(kine, rdv, "EFFECTUE", false).andExpect(status().isOk());
        return rdv;
    }

    /** Séance EFFECTUE rattachée à une PEC (accord non renseigné : jamais hors accord). */
    protected UUID seanceEffectueeAvecPec(ClientHttp kine, UUID patient, UUID pec, String jourIso, String heure) throws Exception {
        UUID rdv = rendezVousUnique(kine, patient, jourIso, heure, null);
        rattacherRdv(kine, rdv, pec, false).andExpect(status().isOk());
        statut(kine, rdv, "EFFECTUE", false).andExpect(status().isOk());
        return rdv;
    }

    protected ResultActions ouvrir(ClientHttp c, UUID rdv, Long tarif) throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("rendezVousId", rdv.toString());
        if (tarif != null) corps.put("tarifTotalMillimes", tarif);
        return c.post(ENC, corps);
    }

    protected UUID encaissementOuvert(ClientHttp c, UUID rdv, Long tarif) throws Exception {
        return UUID.fromString(lire(ouvrir(c, rdv, tarif).andExpect(status().is2xxSuccessful()), "$.id"));
    }

    /** Un patient hors CNAM, une séance EFFECTUE et un encaissement ouvert au tarif donné ; renvoie l'identifiant de l'encaissement. */
    protected UUID encaissementHorsCnam(ClientHttp kine, String prenom, String jourIso, String heure, long tarif) throws Exception {
        UUID patient = patient(kine, prenom);
        UUID rdv = seanceEffectuee(kine, patient, jourIso, heure);
        return encaissementOuvert(kine, rdv, tarif);
    }

    /** Contrôle de continuité (alerte du runbook, jamais de correction automatique) : les numéros d'une suite et d'une année sont EXACTEMENT 1..max, sans trou ni doublon. */
    protected void assertContinuite(UUID cabinet, boolean essai, int annee) {
        List<Integer> numeros = proprietaire().queryForList("select numero from facture where cabinet_id = ? and essai = ? and annee = ? order by numero",
                Integer.class, cabinet, essai, annee);
        List<Integer> attendus = java.util.stream.IntStream.rangeClosed(1, numeros.size()).boxed().toList();
        org.assertj.core.api.Assertions.assertThat(numeros).as("suite %s %d : continuité 1..max", essai ? "essai" : "réelle", annee).isEqualTo(attendus);
    }

    protected static final String PAIEMENTS_SUFFIXE = "/paiements";
    protected static final String PAIEMENTS = "/api/v1/paiements";
    protected static final String RECUS = "/api/v1/recus";
    protected static final String CAISSE = "/api/v1/caisse";

    private int numeroPecSuivant = 0;

    protected long versionEncaissement(UUID enc) {
        Long v = proprietaire().queryForObject("select version from encaissement where id = ?", Long.class, enc);
        return v == null ? -1 : v;
    }

    /** Paiement avec la version COURANTE de l'encaissement (lue en base). */
    protected ResultActions payer(ClientHttp c, UUID enc, long montant, String mode) throws Exception {
        return payer(c, enc, montant, mode, versionEncaissement(enc));
    }

    protected ResultActions payer(ClientHttp c, UUID enc, long montant, String mode, long version) throws Exception {
        Map<String, Object> corps = new LinkedHashMap<>();
        corps.put("montantMillimes", montant);
        corps.put("mode", mode);
        corps.put("version", version);
        return c.post(ENC + "/" + enc + PAIEMENTS_SUFFIXE, corps);
    }

    protected ResultActions annulerPaiement(ClientHttp c, UUID paiement) throws Exception {
        return c.post(PAIEMENTS + "/" + paiement + "/annulation", Map.of());
    }

    /** Patient CNAM, PEC au tarif CNAM 11 500, séance EFFECTUE rattachée, encaissement ouvert au tarif total donné : part 11 500. */
    protected UUID encaissementAvecPec(ClientHttp kine, String prenom, String jourIso, String heure, long total) throws Exception {
        UUID patient = patientCnam(kine, prenom);
        UUID pec = pecCreee(kine, pec(patient, "13", ++numeroPecSuivant));
        UUID rdv = seanceEffectueeAvecPec(kine, patient, pec, jourIso, heure);
        return encaissementOuvert(kine, rdv, total);
    }

    protected UUID idDuPaiement(ResultActions r) throws Exception {
        return UUID.fromString(lire(r, "$.paiement.id"));
    }

    protected ResultActions emettreFacture(ClientHttp c, UUID encaissement) throws Exception {
        return c.post(ENC + "/" + encaissement + "/facture", Map.of());
    }

    protected ResultActions avoir(ClientHttp c, UUID facture, String motif) throws Exception {
        return c.post(FACTURES + "/" + facture + "/avoir", Map.of("motif", motif));
    }

    protected void definirTarifParDefaut(ClientHttp kine, long millimes) throws Exception {
        kine.patch(PARAMETRES, Map.of("tarifSeanceDefautMillimes", millimes)).andExpect(status().isOk());
    }

    /** Pose la ligne de levée du mode essai comme l'exploitant (rôle propriétaire) : l'API ne le peut pas. */
    protected void leverModeEssai(UUID cabinet) {
        proprietaire().update("insert into validation_facturation (cabinet_id, confirmee_le, reference) values (?, DATE '2026-11-21', ?)",
                cabinet, "confirmation de test (fictive)");
    }

    /**
     * Fixe l'horloge de l'application à un instant (qui continue ensuite d'avancer) ET aligne la date de création des sessions sur cet instant : le filtre de
     * durée absolue (12 h) compare l'horloge de l'application à la création de la session, qui est lue en base ; sans cet alignement, une horloge fixée dans le
     * futur invaliderait toutes les sessions (401). L'expiration par inactivité de Spring Session suit l'heure réelle et n'est pas concernée.
     */
    protected void fixer(java.time.Instant instant) {
        horloge.fixer(instant);
        aligner();
    }

    private void aligner() {
        proprietaire().update("update spring_session set creation_time = ?", horloge.instant().toEpochMilli());
    }

    @Override
    protected ClientHttp connecte(String email) throws Exception {
        ClientHttp c = super.connecte(email);
        aligner(); // une session ouverte alors que l'horloge est fixée dans le futur porte la date réelle : on l'aligne
        return c;
    }

    /**
     * Le montant n'apparaît pas comme valeur ISOLÉE du texte. Une sous-chaîne nue ne convient pas : un montant (chiffres seulement) peut figurer par hasard dans
     * un identifiant UUID ou un horodatage aléatoire (les chiffres sont des chiffres hexadécimaux) et rendrait le test intermittent.
     */
    public static void assertSansMontant(String texte, long montant) {
        org.assertj.core.api.Assertions.assertThat(texte).as("montant %d isolé dans le texte", montant)
                .doesNotContainPattern("(?<![0-9A-Za-z])" + montant + "(?![0-9A-Za-z])");
    }

    /** Corps d'erreur avec les identifiants remplacés (le champ instance reprend l'URL demandée : seul l'identifiant diffère entre un inconnu et un autre cabinet). */
    protected static String sansIdentifiants(String corps) {
        return corps.replaceAll("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", "<id>");
    }

    /** Action pouvant lever une exception contrôlée (appels MockMvc). */
    @FunctionalInterface
    protected interface Action {
        void executer() throws Exception;
    }

    /**
     * Exécute l'action avec les journaux de l'application, de Spring (web, sécurité, transactions, données) et d'Hibernate au niveau DEBUG et
     * renvoie chaque ligne (message formaté, contexte MDC, message d'exception). Sert à prouver qu'aucune valeur rejetée ni donnée de patient n'y figure.
     */
    protected List<String> capturerLogs(Action action) throws Exception {
        ch.qos.logback.classic.Logger racine = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        List<String> noms = List.of("tn.kine", "org.springframework.web", "org.springframework.security", "org.springframework.transaction",
                "org.springframework.orm", "org.springframework.data", "org.hibernate.SQL");
        Map<String, ch.qos.logback.classic.Level> niveaux = new java.util.HashMap<>();
        for (String n : noms) {
            ch.qos.logback.classic.Logger l = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(n);
            niveaux.put(n, l.getLevel());
            l.setLevel(ch.qos.logback.classic.Level.DEBUG);
        }
        ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent> appender = new ch.qos.logback.core.read.ListAppender<>();
        appender.start();
        racine.addAppender(appender);
        try {
            action.executer();
            return new java.util.ArrayList<>(appender.list).stream().map(e -> e.getFormattedMessage() + " " + e.getMDCPropertyMap() + " "
                    + (e.getThrowableProxy() == null ? "" : e.getThrowableProxy().getMessage())).toList();
        } finally {
            racine.detachAppender(appender);
            niveaux.forEach((n, v) -> ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(n)).setLevel(v));
        }
    }

    protected List<Integer> numeros(UUID cabinet, boolean essai, String type) {
        return proprietaire().queryForList("select numero from facture where cabinet_id = ? and essai = ? and type = ? order by numero", Integer.class,
                cabinet, essai, type);
    }
}
