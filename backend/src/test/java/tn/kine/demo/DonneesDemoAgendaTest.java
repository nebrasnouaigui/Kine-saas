package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import tn.kine.patient.service.PatientDemo;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/**
 * Jeu de démonstration S3 (plan S3 section 4) : 9 séries et 3 rendez-vous isolés au cabinet A, une série au cabinet B, dates RELATIVES à
 * l'horloge (EXACTEMENT k séances passées par série), aucun chevauchement par praticien, rechargement sans doublon. Données FICTIVES.
 */
@ActiveProfiles("demo")
class DonneesDemoAgendaTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";

    @Autowired DemoDataLoader demo;

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private UUID cabinetA() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET); }

    private UUID cabinetB() { return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, DemoDataLoader.NOM_CABINET_B); }

    private void chargerUnMercredi() {
        horloge.fixer(instant("2026-12-02T10:30:00Z")); // un mercredi, 11:30 à Tunis (aucune séance de démo n'est à cet instant)
        demo.charger();
    }

    /**
     * Les sessions HTTP s'expirent sur l'horloge réelle (Spring Session) alors que la durée absolue utilise l'horloge de l'application :
     * on revient à l'heure réelle APRÈS le chargement pour se connecter. Les données restent celles du mercredi fixé.
     */
    private void revenirALHeureReelle() {
        horloge.reinitialiser();
    }

    /** Série du patient de démonstration : (nombre de rendez-vous, durée de série, séances EFFECTUE, séances PLANIFIE). */
    private Map<String, Object> serie(String codePatient) {
        return proprietaire().queryForMap("select s.duree_minutes, s.nombre,"
                + " count(r.id) as rdv, count(r.id) filter (where r.statut = 'EFFECTUE') as effectuees, count(r.id) filter (where r.statut = 'PLANIFIE') as planifiees"
                + " from serie_seances s join rendez_vous r on r.serie_id = s.id and r.cabinet_id = s.cabinet_id"
                + " where s.patient_id = ? and s.cabinet_id = ? group by s.id", PatientDemo.idDe(codePatient), cabinetA());
    }

    private void verifierSerie(String patient, int duree, int rdv, int passees) {
        Map<String, Object> s = serie(patient);
        assertThat(((Number) s.get("duree_minutes")).intValue()).as(patient + " durée").isEqualTo(duree);
        assertThat(((Number) s.get("rdv")).intValue()).as(patient + " séances").isEqualTo(rdv);
        assertThat(((Number) s.get("effectuees")).intValue()).as(patient + " passées").isEqualTo(passees);
        assertThat(((Number) s.get("planifiees")).intValue()).as(patient + " à venir").isEqualTo(rdv - passees);
    }

    @Test
    void neuf_series_avec_la_duree_le_nombre_et_les_seances_passees_du_plan() {
        chargerUnMercredi();
        UUID a = cabinetA();
        assertThat(compter("select count(*) from serie_seances where cabinet_id = ?", a)).isEqualTo(9);
        verifierSerie("P01", 30, 7, 3);   // SA1 : cas S4 « 3 faites, 4 planifiées », durée par défaut du cabinet
        verifierSerie("P04", 45, 10, 8);  // SA2
        verifierSerie("P05", 20, 8, 7);   // SA3
        verifierSerie("P08", 30, 10, 4);  // SA4 : série de 10 SANS PEC (hors CNAM, S3-15)
        verifierSerie("P06", 45, 6, 2);   // SA5
        verifierSerie("P07", 60, 6, 2);   // SA6
        verifierSerie("P09", 60, 4, 2);   // SA7
        verifierSerie("P18", 30, 6, 3);   // SA8
        verifierSerie("P17", 30, 3, 1);   // SA9
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ?", a)).isEqualTo(60 + 3);
        // les séances passées sont EFFECTUE et dans le passé, les autres PLANIFIE et à venir
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ? and statut = 'EFFECTUE' and debut >= ?::timestamptz", a, "2026-12-02T10:30:00Z")).isZero();
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ? and serie_id is not null and statut = 'PLANIFIE' and debut < ?::timestamptz", a, "2026-12-02T10:30:00Z")).isZero();
    }

    @Test
    void la_meme_repartition_quel_que_soit_le_jour_de_lancement() {
        horloge.fixer(instant("2027-01-03T08:00:00Z")); // un dimanche
        demo.charger();
        verifierSerie("P01", 30, 7, 3);
        verifierSerie("P05", 20, 8, 7);
        verifierSerie("P17", 30, 3, 1);
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ? and statut = 'EFFECTUE'", cabinetA())).isEqualTo(32);
    }

    @Test
    void la_seance_4_de_SA6_dure_90_minutes_et_aucune_autre_serie_n_a_de_duree_particuliere() {
        chargerUnMercredi();
        List<Integer> durees = proprietaire().queryForList("select (extract(epoch from r.fin - r.debut) / 60)::int from rendez_vous r"
                + " join serie_seances s on s.id = r.serie_id and s.cabinet_id = r.cabinet_id where s.patient_id = ? order by r.debut", Integer.class, PatientDemo.idDe("P07"));
        assertThat(durees).containsExactly(60, 60, 60, 90, 60, 60);
        // toutes les autres séances ont la durée de leur série
        assertThat(compter("select count(*) from rendez_vous r join serie_seances s on s.id = r.serie_id and s.cabinet_id = r.cabinet_id"
                + " where s.patient_id <> ? and r.cabinet_id = ? and (extract(epoch from r.fin - r.debut) / 60)::int <> s.duree_minutes", PatientDemo.idDe("P07"), cabinetA())).isZero();
    }

    @Test
    void rendez_vous_isoles_absent_annule_et_planifie_aucun_chevauchement_par_praticien() {
        chargerUnMercredi();
        UUID a = cabinetA();
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ? and serie_id is null", a)).isEqualTo(3);
        assertThat(proprietaire().queryForObject("select statut from rendez_vous where patient_id = ?", String.class, PatientDemo.idDe("P15"))).isEqualTo("ABSENT");
        assertThat(proprietaire().queryForObject("select statut from rendez_vous where patient_id = ?", String.class, PatientDemo.idDe("P16"))).isEqualTo("ANNULE");
        assertThat(proprietaire().queryForObject("select statut from rendez_vous where patient_id = ?", String.class, PatientDemo.idDe("P20"))).isEqualTo("PLANIFIE");
        assertThat(compter("select count(*) from rendez_vous x join rendez_vous y on x.id < y.id and x.cabinet_id = y.cabinet_id and x.praticien_id = y.praticien_id"
                + " and tstzrange(x.debut, x.fin) && tstzrange(y.debut, y.fin)"
                + " where x.statut in ('PLANIFIE','EFFECTUE') and y.statut in ('PLANIFIE','EFFECTUE')")).as("aucun chevauchement").isZero();
        // un seul praticien au cabinet A (inchangé) : tout est à son nom
        assertThat(compter("select count(distinct praticien_id) from rendez_vous where cabinet_id = ?", a)).isEqualTo(1);
        assertThat(compter("select count(*) from utilisateur where cabinet_id = ? and role = 'KINE'", a)).isEqualTo(1);
    }

    @Test
    void le_rechargement_ne_cree_aucun_doublon() {
        chargerUnMercredi();
        int rendezVous = compter("select count(*) from rendez_vous");
        int series = compter("select count(*) from serie_seances");
        demo.charger();
        assertThat(compter("select count(*) from rendez_vous")).isEqualTo(rendezVous);
        assertThat(compter("select count(*) from serie_seances")).isEqualTo(series);
    }

    @Test
    void cabinet_B_une_serie_de_5_seances_lundi_mercredi_09h_de_30_minutes_isolee_du_cabinet_A() {
        chargerUnMercredi();
        UUID b = cabinetB();
        assertThat(compter("select count(*) from serie_seances where cabinet_id = ?", b)).isEqualTo(1);
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ?", b)).isEqualTo(5);
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ? and (extract(epoch from fin - debut) / 60)::int = 30", b)).isEqualTo(5);
        assertThat(compter("select count(*) from rendez_vous r join patient p on p.id = r.patient_id and p.cabinet_id = r.cabinet_id where r.cabinet_id = ? and p.nom = 'Ben Salah'", b)).isEqualTo(5);
        assertThat(compter("select count(*) from rendez_vous r join utilisateur u on u.id = r.praticien_id and u.cabinet_id = r.cabinet_id where r.cabinet_id = ? and u.email = 'kine-b@example.test'", b)).isEqualTo(5);
        // mêmes créneaux que SA1 du cabinet A : aucun conflit entre cabinets
        assertThat(compter("select count(*) from rendez_vous where cabinet_id = ?", cabinetA())).isEqualTo(63);
    }

    @Test
    void scenario_de_conflit_de_la_demo_09h15_refuse_09h30_accepte_le_mercredi() throws Exception {
        chargerUnMercredi();
        revenirALHeureReelle();
        ClientHttp kine = client();
        kine.login("kine@example.test", MDP_DEMO).andExpect(status().isOk());
        String patient = PatientDemo.idDe("P13").toString(); // un patient sans série
        // le mercredi 2026-12-09 09:00-09:30 est occupé par SA1 (3 passées avant le 2 décembre 11:00 Tunis : 27/11, 30/11, 2/12)
        Map<String, Object> a0915 = Map.of("patientId", patient, "nombre", 1, "joursSemaine", List.of("WEDNESDAY"), "heureDebut", "09:15", "dateDebut", "2026-12-09");
        kine.post("/api/v1/series", a0915).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CRENEAU_OCCUPE"));
        Map<String, Object> a0930 = Map.of("patientId", patient, "nombre", 1, "joursSemaine", List.of("WEDNESDAY"), "heureDebut", "09:30", "dateDebut", "2026-12-09");
        kine.post("/api/v1/series", a0930).andExpect(status().isCreated());
    }

    @Test
    void les_comptes_de_demo_voient_l_agenda_du_cabinet_et_les_dates_sont_au_fuseau_du_cabinet() throws Exception {
        chargerUnMercredi();
        revenirALHeureReelle();
        ClientHttp secretaire = client();
        secretaire.login("secretaire@example.test", MDP_DEMO).andExpect(status().isOk());
        String corps = secretaire.get("/api/v1/rendez-vous?from=2026-12-07&to=2026-12-07").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // lundi 7 décembre : SA1 (09:00, 08:00Z), SA4 (11:00), SA6 (14:00) et SA8 (16:00), à l'heure de Tunis (UTC+1)
        List<String> debutsSa1 = com.jayway.jsonpath.JsonPath.read(corps, "$[?(@.patient.id == '" + PatientDemo.idDe("P01") + "')].debut");
        assertThat(debutsSa1).containsExactly("2026-12-07T08:00:00Z");
        List<String> tous = com.jayway.jsonpath.JsonPath.read(corps, "$[*].debut");
        assertThat(tous).containsExactly("2026-12-07T08:00:00Z", "2026-12-07T10:00:00Z", "2026-12-07T13:00:00Z", "2026-12-07T15:00:00Z");
        secretaire.get("/api/v1/praticiens").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void aucune_ligne_d_audit_n_est_ajoutee_par_le_chargement_de_l_agenda() {
        chargerUnMercredi();
        assertThat(compter("select count(*) from audit_log where action in ('CREATE_SERIE', 'UPDATE_RDV', 'LIST_RDV')")).isZero();
    }
}
