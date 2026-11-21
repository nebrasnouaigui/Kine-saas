package tn.kine.priseencharge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import tn.kine.support.ClientHttp;

/** Plan S4, tests 12, 15, 17, 22 et 40 (pré-saisie) : chiffrement, journal et logs sans donnée d'assuré, pré-saisie sans écriture, pas de N+1. FICTIF. */
class PecConfidentialiteTest extends PecTestBase {

    @Autowired EntityManagerFactory emf;

    // ---- test 12 (S4-10) : pré-saisie et stockage chiffré ----

    @Test
    void pre_saisie_decoupe_l_affiliation_et_propose_la_qualite_assure_pour_un_assure_principal() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID principal = patientCnam(kine, "Amel");
        kine.get(PEC + "/pre-saisie?patientId=" + principal).andExpect(status().isOk()).andExpect(jsonPath("$.affiliationRacine").value("99000001"))
                .andExpect(jsonPath("$.affiliationCle").value("12")).andExpect(jsonPath("$.qualiteSuggeree").value("ASSURE"))
                .andExpect(jsonPath("$.typeAssure").value("ASSURE_PRINCIPAL")).andExpect(jsonPath("$.patient.id").value(principal.toString()))
                .andExpect(jsonPath("$.responsableParDefaut.id").value(kineA.id().toString()));
    }

    @Test
    void pre_saisie_ayant_droit_ou_hors_cnam_aucune_qualite_et_champs_vides_et_le_patient_n_est_pas_modifie() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID ayantDroit = creer(kine, avec(corps("Fictif", "Sami"), "numeroAffiliation", "99000001/12", "typeAssure", "AYANT_DROIT"));
        UUID horsCnam = patient(kine, "Hela");
        String versionAvant = sql("select version::text from patient where id = ?", ayantDroit);
        String ligneAvant = sql("select p::text from patient p where id = ?", ayantDroit);
        kine.get(PEC + "/pre-saisie?patientId=" + ayantDroit).andExpect(status().isOk()).andExpect(jsonPath("$.qualiteSuggeree").doesNotExist())
                .andExpect(jsonPath("$.affiliationRacine").value("99000001"));
        kine.get(PEC + "/pre-saisie?patientId=" + horsCnam).andExpect(status().isOk()).andExpect(jsonPath("$.affiliationRacine").doesNotExist())
                .andExpect(jsonPath("$.affiliationCle").doesNotExist()).andExpect(jsonPath("$.qualiteSuggeree").doesNotExist());
        assertThat(sql("select version::text from patient where id = ?", ayantDroit)).isEqualTo(versionAvant);
        assertThat(sql("select p::text from patient p where id = ?", ayantDroit)).isEqualTo(ligneAvant);
        assertThat(compter("select count(*) from audit_log where action = 'READ_PEC' and details->>'operation' = 'PRE_SAISIE'")).isEqualTo(2);
    }

    @Test
    void pre_saisie_patient_sans_consentement_porte_le_drapeau_faux() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        kine.get(PEC + "/pre-saisie?patientId=" + patient).andExpect(jsonPath("$.patient.consentementRecueilli").value(false));
    }

    @Test
    void creation_avec_valeurs_modifiees_est_chiffree_indexee_et_le_patient_inchange() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        String patientAvant = sql("select p::text from patient p where id = ?", patient);
        UUID id = pecCreee(kine, avec(pec(patient), "affiliationRacine", "99000777", "affiliationCle", "88", "nomAssure", "Assure-Fictif-Distinct"));
        for (String colonne : List.of("affiliation_racine_chiffree", "affiliation_cle_chiffree", "nom_assure_chiffre")) {
            String brut = sql("select " + colonne + " from prise_en_charge where id = ?", id);
            assertThat(brut).as(colonne).startsWith("v2:").doesNotContain("99000777").doesNotContain("Assure-Fictif-Distinct").isNotEqualTo("88");
        }
        assertThat(sql("select affiliation_bidx from prise_en_charge where id = ?", id)).hasSize(64);
        assertThat(sql("select p::text from patient p where id = ?", patient)).isEqualTo(patientAvant);
        lirePec(kine, id).andExpect(jsonPath("$.affiliationRacine").value("99000777")).andExpect(jsonPath("$.nomAssure").value("Assure-Fictif-Distinct"));
    }

    // ---- test 17 (S4-15) : journal sans donnée d'assuré ----

    @Test
    void les_actions_sur_la_pec_sont_auditees_avec_patient_id_et_sans_aucun_secret_dans_details() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        UUID id = pecCreee(kine, avec(pec(patient), "affiliationRacine", "99000777", "affiliationCle", "88", "nomAssure", "Assure-Fictif-Distinct", "qualite", "CONJOINT"));
        lirePec(kine, id).andExpect(status().isOk());
        kine.get(PEC + "?patientId=" + patient).andExpect(status().isOk());
        kine.put(PEC + "/" + id, remplacement(kine, id, "tarifCnamMillimes", 12_000, "qualite", "AUTRE", "nomAssure", "Autre-Assure-Fictif")).andExpect(status().isOk());
        accord(kine, id, "ACCORDEE", 8).andExpect(status().isOk());
        for (String action : List.of("CREATE_PEC", "READ_PEC", "LIST_PEC", "UPDATE_PEC")) {
            assertThat(compter("select count(*) from audit_log where action = ? and patient_id = ?", action, patient)).as(action).isGreaterThanOrEqualTo(1);
        }
        String tout = String.join(" ", proprietaire().queryForList("select coalesce(details::text, '') from audit_log where ressource_type = 'PEC'", String.class));
        assertThat(tout).doesNotContain("99000777").doesNotContain("affiliationCle").doesNotContain("Assure-Fictif").doesNotContain("Autre-Assure").doesNotContain("CONJOINT")
                .doesNotContain("AUTRE").doesNotContain("Fictif").doesNotContain("Amel");
    }

    @Test
    void les_logs_ne_contiennent_ni_numero_d_assure_ni_nom_d_assure_ni_qualite() throws Exception {
        Logger racine = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        List<String> noms = List.of("tn.kine", "org.springframework.web", "org.springframework.security", "org.springframework.transaction",
                "org.springframework.orm", "org.springframework.data");
        Map<String, Level> niveaux = new HashMap<>();
        for (String n : noms) {
            Logger l = (Logger) LoggerFactory.getLogger(n);
            niveaux.put(n, l.getLevel());
            l.setLevel(Level.DEBUG);
        }
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        racine.addAppender(appender);
        try {
            ClientHttp kine = connecte(KINE_A);
            UUID patient = patientCnam(kine, "Quenelle");
            Map<String, Object> corps = avec(pec(patient), "affiliationRacine", "99000777", "affiliationCle", "88", "nomAssure", "Assure-Secret-Fictif", "qualite", "CONJOINT");
            UUID id = pecCreee(kine, corps);
            creerPec(kine, corps); // 409 code déjà utilisé
            creerPec(kine, avec(corps, "bureauCnam", "")); // 400
            creerPec(kine, avec(corps, "qualite", "ENFANT")); // 400 énumération
            lirePec(kine, id);
            kine.get(PEC + "?patientId=" + patient);
            kine.put(PEC + "/" + id, remplacement(kine, id, "nomAssure", "Assure-Secret-Fictif-2"));
            kine.put(PEC + "/" + id, remplacement(kine, id, "nomAssure", "Assure-Secret-Fictif-3", "version", 99)); // 409 de version
            accord(kine, id, "ACCORDEE", 8);
            confirmer(kine, id);
            kine.get(PEC + "/pre-saisie?patientId=" + patient);
            List<ILoggingEvent> evenements = new ArrayList<>(appender.list);
            assertThat(evenements).isNotEmpty();
            for (ILoggingEvent e : evenements) {
                String tout = e.getFormattedMessage() + " " + e.getMDCPropertyMap() + " " + (e.getThrowableProxy() == null ? "" : e.getThrowableProxy().getMessage());
                assertThat(tout).as("log %s", e.getLoggerName()).doesNotContain("99000777").doesNotContain("Assure-Secret")
                        .doesNotContain("Quenelle").doesNotContain("99000001");
            }
        } finally {
            racine.detachAppender(appender);
            niveaux.forEach((n, v) -> ((Logger) LoggerFactory.getLogger(n)).setLevel(v));
        }
    }

    /**
     * M-3 (revue S4) : une valeur REJETÉE (qualité hors liste, décision inconnue, statutCycle inconnu en paramètre) ne doit figurer dans aucun log,
     * même quand un opérateur monte {@code org.springframework.web} en DEBUG : HandlerMethod et DispatcherServlet sont épinglés à warn.
     */
    @Test
    void les_valeurs_rejetees_ne_sont_jamais_journalisees_meme_avec_spring_web_en_debug() throws Exception {
        Logger racine = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        List<String> noms = List.of("org.springframework.web", "org.springframework.web.servlet", "org.springframework.http", "org.springframework.validation",
                "org.springframework.security");
        Map<String, Level> niveaux = new HashMap<>();
        for (String n : noms) {
            Logger l = (Logger) LoggerFactory.getLogger(n);
            niveaux.put(n, l.getLevel());
            l.setLevel(Level.DEBUG);
        }
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        racine.addAppender(appender);
        try {
            ClientHttp kine = connecte(KINE_A);
            UUID patient = patientCnam(kine, "Amel");
            UUID id = pecCreee(kine, pec(patient));
            creerPec(kine, avec(pec(patient, "13", 2), "qualite", "ENFANT-FICTIF")).andExpect(status().isBadRequest());
            kine.put(PEC + "/" + id, remplacement(kine, id, "qualite", "ENFANT-FICTIF")).andExpect(status().isBadRequest());
            kine.post(PEC + "/" + id + "/accord", Map.of("decision", "VALEUR-FICTIVE", "version", versionPec(id))).andExpect(status().isBadRequest());
            kine.get(PEC + "?statutCycle=VALEUR-FICTIVE").andExpect(status().isBadRequest());
            assertThat(appender.list).isNotEmpty();
            for (ILoggingEvent e : new ArrayList<>(appender.list)) {
                StringBuilder tout = new StringBuilder(e.getFormattedMessage()).append(' ').append(e.getMDCPropertyMap());
                for (var t = e.getThrowableProxy(); t != null; t = t.getCause()) tout.append(' ').append(t.getMessage());
                assertThat(tout.toString()).as("log %s (%s)", e.getLoggerName(), e.getLevel()).doesNotContain("ENFANT-FICTIF").doesNotContain("VALEUR-FICTIVE");
            }
        } finally {
            racine.detachAppender(appender);
            niveaux.forEach((n, v) -> ((Logger) LoggerFactory.getLogger(n)).setLevel(v));
        }
    }

    @Test
    void les_tostring_des_entites_et_dto_de_la_pec_ne_revelent_aucune_donnee() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID patient = patientCnam(kine, "Amel");
        var valeurs = new tn.kine.priseencharge.domain.PriseEnCharge.Valeurs("13", 2026, 1, tn.kine.priseencharge.domain.QualitePec.CONJOINT, "99000777", "88",
                "bidx", "Assure-Secret-Fictif", 10, 11_500L, (short) 3, "ORD-1");
        var entite = tn.kine.priseencharge.domain.PriseEnCharge.creer(UUID.randomUUID(), patient, kineA.id(), valeurs, java.time.Instant.now());
        var donnees = new tn.kine.priseencharge.service.DonneesPec(patient, null, "13", 2026, 1, null, "99000777", "88", "Assure-Secret-Fictif", 10, 11_500L, 3, "ORD-1");
        var affiliation = new tn.kine.priseencharge.service.PrefillAffiliation.Affiliation("99000777", "88");
        for (Object o : List.of(valeurs, entite, donnees, affiliation)) {
            assertThat(o.toString()).as(o.getClass().getSimpleName()).doesNotContain("99000777").doesNotContain("Assure-Secret")
                    .doesNotContain("bidx").doesNotContain("ORD-1");
        }
        UUID id = pecCreee(kine, avec(pec(patient), "affiliationRacine", "99000777", "nomAssure", "Assure-Secret-Fictif"));
        var vue = tn.kine.priseencharge.api.PecController.PecDto.class;
        assertThat(vue).isNotNull();
        String json = texte(lirePec(kine, id));
        assertThat(json).contains("99000777"); // le détail porte bien le n° (lecture autorisée)
        String liste = texte(kine.get(PEC + "?patientId=" + patient));
        assertThat(liste).doesNotContain("99000777").doesNotContain("Assure-Secret");
    }

    // ---- test 22 : pas de N+1 ----

    private long requetes(ClientHttp client, String url) throws Exception {
        var stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        client.get(url).andExpect(status().isOk()); // échauffement
        stats.clear();
        client.get(url).andExpect(status().isOk());
        return stats.getPrepareStatementCount();
    }

    @Test
    void la_liste_de_l_agenda_et_la_liste_des_pec_ont_un_nombre_de_requetes_constant() throws Exception {
        ClientHttp kine = connecte(KINE_A);
        UUID p1 = patientCnam(kine, "Amel");
        UUID p3 = patientCnam(kine, "Sami");
        UUID pec1 = pecCreee(kine, pec(p1, "13", 1));
        UUID pecA = pecCreee(kine, avec(pec(p3, "13", 2), "affiliationRacine", "99000002", "affiliationCle", "34"));
        UUID pecB = pecCreee(kine, avec(pec(p3, "15", 1), "affiliationRacine", "99000003", "affiliationCle", "56"));
        UUID pecC = pecCreee(kine, avec(pec(p3, "81", 1), "affiliationRacine", "99000004", "affiliationCle", "78"));
        // agenda : une semaine avec 1 rendez-vous rattaché, une autre avec 3 PEC distinctes
        creerSerie(kine, avec(serie(p1, 1, "MONDAY", "09:00", "2026-12-07"), "pecId", pec1.toString()));
        int heure = 9;
        for (UUID pec : List.of(pecA, pecB, pecC)) {
            creerSerie(kine, avec(serie(p3, 1, "MONDAY", String.format("%02d:00", heure++), "2026-12-14"), "pecId", pec.toString()));
        }
        long un = requetes(kine, RDV + "?from=2026-12-07&to=2026-12-07");
        long trois = requetes(kine, RDV + "?from=2026-12-14&to=2026-12-14");
        assertThat(trois).as("requêtes de l'agenda : 1 PEC contre 3 PEC").isEqualTo(un);
        // liste des PEC : un patient avec 1 PEC contre un patient avec 3 PEC (3 bureaux, une seule lecture du référentiel)
        long unePec = requetes(kine, PEC + "?patientId=" + p1);
        long troisPec = requetes(kine, PEC + "?patientId=" + p3);
        assertThat(troisPec).as("requêtes de GET /pec").isEqualTo(unePec);
    }
}
