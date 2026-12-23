package tn.kine.rendezvous;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.patient.PatientTestBase;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurInfo;

/**
 * Outils communs des tests de l'agenda (S3). Données FICTIVES. Calendrier : 2026-12-07 est un lundi ; le fuseau du cabinet est Africa/Tunis
 * (UTC+1 en décembre) : 09:00 locale = 08:00Z.
 */
public abstract class AgendaTestBase extends PatientTestBase {

    protected static final String SERIES = "/api/v1/series";
    protected static final String RDV = "/api/v1/rendez-vous";
    protected static final String LUN_MER_VEN = "MONDAY,WEDNESDAY,FRIDAY";

    protected static final String SECRETAIRE_A = "secretaire.a@a.example.test";
    protected static final String KINE_A = "kine.a@a.example.test";
    protected static final String SECRETAIRE_B = "secretaire.b@b.example.test";
    protected static final String KINE_B = "kine.b@b.example.test";

    /** Corps d'une série : jours en toutes lettres séparés par des virgules (ex. {@link #LUN_MER_VEN}). */
    protected static Map<String, Object> serie(UUID patientId, int nombre, String jours, String heure, String dateDebut) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("patientId", patientId.toString());
        m.put("nombre", nombre);
        m.put("joursSemaine", List.of(jours.split(",")));
        m.put("heureDebut", heure);
        m.put("dateDebut", dateDebut);
        return m;
    }

    protected UUID patient(ClientHttp client, String prenom) throws Exception {
        return creer(client, corps("Fictif", prenom));
    }

    protected ResultActions creerSerie(ClientHttp client, Map<String, Object> corps) throws Exception {
        return client.post(SERIES, corps);
    }

    /** Crée la série et renvoie les identifiants de ses rendez-vous, dans l'ordre. */
    protected List<UUID> serieCreee(ClientHttp client, Map<String, Object> corps) throws Exception {
        ResultActions r = creerSerie(client, corps).andExpect(status().isCreated());
        List<String> ids = lire(r, "$.rendezVous[*].id");
        List<UUID> resultat = new ArrayList<>();
        ids.forEach(i -> resultat.add(UUID.fromString(i)));
        return resultat;
    }

    protected ResultActions liste(ClientHttp client, String from, String to, String... complements) throws Exception {
        return client.get(RDV + "?from=" + from + "&to=" + to + String.join("", complements));
    }

    protected static String json(ResultActions r) throws Exception {
        return texte(r);
    }

    protected static <T> T lireDans(String corps, String chemin) {
        return JsonPath.read(corps, chemin);
    }

    protected int nombreRendezVous() {
        return compter("select count(*) from rendez_vous");
    }

    protected int nombreSeries() {
        return compter("select count(*) from serie_seances");
    }

    /** Deuxième KINE actif du cabinet A (scénarios multi-praticiens, ADR-020). */
    protected UtilisateurInfo secondKineA() {
        return utilisateurs.creerPourAdministration(cabinetA.id(), Role.KINE, "kine2.a@a.example.test", "Imaginaire", "Sami", MDP, false);
    }

    /** Un KINE désactivé du cabinet A. */
    protected UtilisateurInfo kineInactifA() {
        UtilisateurInfo u = utilisateurs.creerPourAdministration(cabinetA.id(), Role.KINE, "kine3.a@a.example.test", "Inactif", "Hela", MDP, false);
        proprietaire().update("update utilisateur set actif = false where id = ?", u.id());
        return u;
    }

    protected UUID rendezVousUnique(ClientHttp client, UUID patientId, String jourIso, String heure, Integer duree) throws Exception {
        Map<String, Object> corps = serie(patientId, 1, dayOfWeek(jourIso), heure, jourIso);
        if (duree != null) corps.put("dureeMinutes", duree);
        return serieCreee(client, corps).get(0);
    }

    protected UUID rendezVousUnique(ClientHttp client, UUID patientId, UUID praticienId, String jourIso, String heure, Integer duree) throws Exception {
        Map<String, Object> corps = serie(patientId, 1, dayOfWeek(jourIso), heure, jourIso);
        corps.put("praticienId", praticienId.toString());
        if (duree != null) corps.put("dureeMinutes", duree);
        return serieCreee(client, corps).get(0);
    }

    protected static String dayOfWeek(String jourIso) {
        return java.time.LocalDate.parse(jourIso).getDayOfWeek().name();
    }

    protected String sql(String requete, Object... args) {
        return proprietaire().queryForObject(requete, String.class, args);
    }
}
