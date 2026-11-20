package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import pages.ConnexionPage;
import pages.ShellPage;

/**
 * Base des tests d'agenda (S3) : sessions API du kiné et de la secrétaire du cabinet A, durée par défaut remise à 30 minutes avant chaque test,
 * patients FICTIFS uniques, et NETTOYAGE après chaque test (les rendez-vous créés sont ANNULÉS pour libérer les créneaux ; ceux de la démo ne
 * sont jamais touchés car seuls les identifiants apparus pendant le test sont annulés).
 */
public abstract class AgendaE2EBase extends E2EBase {
    protected static final ZoneId TUNIS = AgendaApi.TUNIS;

    public record Patient(UUID id, String nom, String prenom) {}

    protected ApiClient kine;
    protected ApiClient secretaireApi;
    /** patient -> identifiants de rendez-vous déjà présents au moment où le test a commencé à le suivre. */
    private final Map<UUID, Set<String>> suivis = new LinkedHashMap<>();

    @BeforeEach
    void preparerApiAgenda() {
        kine = Fixtures.kineA();
        secretaireApi = new ApiClient().connecte(Config.SECRETAIRE_A, Config.MDP_DEMO);
        AgendaApi.regler(kine, 30); // état de départ connu, quels que soient les tests précédents
    }

    @AfterEach
    void nettoyerAgenda() {
        ApiClient nettoyeur = Fixtures.kineA();
        AgendaApi.regler(nettoyeur, 30);
        for (Map.Entry<UUID, Set<String>> e : suivis.entrySet()) {
            for (JsonNode n : AgendaApi.rendezVousDuPatient(nettoyeur, e.getKey(), AgendaApi.aujourdhui().minusDays(30), AgendaApi.aujourdhui().plusDays(500))) {
                String statut = n.path("statut").asText();
                if (e.getValue().contains(n.path("id").asText())) continue;
                if (statut.equals("PLANIFIE") || statut.equals("EFFECTUE")) {
                    nettoyeur.ecrire("PUT", "/api/v1/rendez-vous/" + n.path("id").asText() + "/statut",
                            Map.of("statut", "ANNULE", "version", n.path("version").asLong()));
                }
            }
        }
        suivis.clear();
    }

    /** Patient fictif unique (créé par l'API), dont les rendez-vous seront annulés en fin de test. */
    protected Patient patientUnique() {
        String nom = Fixtures.nomUnique();
        JsonNode j = Fixtures.creerPatient(kine, nom, "Seance");
        Patient p = new Patient(UUID.fromString(j.path("id").asText()), nom, "Seance");
        suivis.put(p.id(), Set.of()); // patient neuf : aucun rendez-vous préexistant
        return p;
    }

    /** Suit un patient existant (démo) : seuls les rendez-vous créés après cet appel seront annulés en fin de test. */
    protected void suivre(UUID patientId) {
        Set<String> avant = AgendaApi.rendezVousDuPatient(kine, patientId, AgendaApi.aujourdhui().minusDays(30), AgendaApi.aujourdhui().plusDays(500))
                .stream().map(n -> n.path("id").asText()).collect(Collectors.toSet());
        suivis.put(patientId, avant);
    }

    protected ShellPage secretaireConnectee() {
        return new ConnexionPage(driver).ouvrir().seConnecter(Config.SECRETAIRE_A, Config.MDP_DEMO);
    }

    protected ShellPage kineConnecte() {
        return new ConnexionPage(driver).ouvrir().seConnecter(Config.KINE_A, Config.MDP_DEMO);
    }

    /** Rendez-vous d'un patient (tous statuts), triés par début. */
    protected List<JsonNode> rendezVous(UUID patientId) {
        return rendezVous(kine, patientId);
    }

    protected List<JsonNode> rendezVous(ApiClient api, UUID patientId) {
        List<JsonNode> l = new ArrayList<>(AgendaApi.rendezVousDuPatient(api, patientId, AgendaApi.aujourdhui().minusDays(30), AgendaApi.aujourdhui().plusDays(500)));
        l.sort(Comparator.comparing(n -> Instant.parse(n.path("debut").asText())));
        return l;
    }

    protected static LocalDate jourLocal(JsonNode rdv) {
        return Instant.parse(rdv.path("debut").asText()).atZone(TUNIS).toLocalDate();
    }

    protected static LocalTime heureLocale(JsonNode rdv) {
        return Instant.parse(rdv.path("debut").asText()).atZone(TUNIS).toLocalTime();
    }

    /** Les n premières dates (à partir de {@code debut} inclus) tombant un des jours donnés. */
    protected static List<LocalDate> datesAttendues(LocalDate debut, Set<DayOfWeek> jours, int n) {
        List<LocalDate> res = new ArrayList<>();
        for (LocalDate d = debut; res.size() < n; d = d.plusDays(1)) if (jours.contains(d.getDayOfWeek())) res.add(d);
        return res;
    }

    protected static Set<DayOfWeek> lunMerVen() {
        return new TreeSet<>(Set.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY));
    }

    /** Prochain rendez-vous PLANIFIE de la démo pour un patient (série SA1 : P01). */
    protected JsonNode prochainPlanifie(ApiClient api, String codeDemo) {
        LocalDate auj = AgendaApi.aujourdhui();
        return AgendaApi.lister(api, "from=" + auj + "&to=" + auj.plusDays(28) + "&patientId=" + Fixtures.idDemo(codeDemo)).stream()
                .filter(n -> n.path("statut").asText().equals("PLANIFIE"))
                .min(Comparator.comparing(n -> Instant.parse(n.path("debut").asText()))).orElseThrow();
    }
}
