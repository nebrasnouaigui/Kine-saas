package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Préparation et vérification des PEC par l'API réelle (S4). Données FICTIVES : n° d'assuré générés, numéros d'ordre uniques par exécution,
 * année prise à l'horloge du cabinet (jamais de date en dur).
 */
public final class PecApi {
    private PecApi() {}

    /** Départ dépendant de l'heure : deux exécutions successives sur la même base ne se heurtent pas (code unique par cabinet). */
    private static final AtomicInteger ORDRE = new AtomicInteger(1000 + (int) (Instant.now().getEpochSecond() % 8000));

    public static int numeroUnique() {
        return ORDRE.incrementAndGet();
    }

    public static int annee() {
        return AgendaApi.aujourdhui().getYear();
    }

    /** « 13/2026/1234 » : bureau, année, n° d'ordre sur 4 chiffres. */
    public static String code(String bureau, int annee, int numero) {
        return bureau + "/" + annee + "/" + String.format("%04d", numero);
    }

    public static String racineUnique() {
        return "99" + String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
    }

    /** Corps d'une PEC complète (racine, clé, prescrites, tarif 11,500 DT) au bureau 13. */
    public static Map<String, Object> corps(UUID patient, int numero, int prescrites) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("patientId", patient.toString());
        m.put("bureauCnam", "13");
        m.put("annee", annee());
        m.put("numeroOrdre", numero);
        m.put("affiliationRacine", racineUnique());
        m.put("affiliationCle", "17");
        m.put("nbPrescrites", prescrites);
        m.put("tarifCnamMillimes", 11_500);
        return m;
    }

    public static JsonNode creer(ApiClient api, Map<String, Object> corps) {
        ApiClient.Reponse r = api.ecrire("POST", "/api/v1/pec", corps);
        if (r.statut() != 201) throw new IllegalStateException("Création de PEC refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    /** PEC complète EN_ATTENTE (BROUILLON), au bureau 13, numéro unique. */
    public static JsonNode creerComplete(ApiClient api, UUID patient, int prescrites) {
        return creer(api, corps(patient, numeroUnique(), prescrites));
    }

    public static JsonNode lire(ApiClient api, String id) {
        ApiClient.Reponse r = api.get("/api/v1/pec/" + id);
        if (r.statut() != 200) throw new IllegalStateException("Lecture de PEC refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    /**
     * Corps COMPLET d'un PUT /pec/{id} (remplacement, contrat 0.6.0) : l'état courant de la PEC (lu avec le client donné) puis les surcharges.
     * Une surcharge à {@code null} efface le champ facultatif correspondant.
     */
    public static Map<String, Object> remplacement(ApiClient api, String id, Map<String, Object> surcharges) {
        JsonNode actuel = lire(api, id);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bureauCnam", actuel.path("bureauCnam").asText());
        m.put("annee", actuel.path("annee").asInt());
        m.put("numeroOrdre", actuel.path("numeroOrdre").asInt());
        m.put("nbPrescrites", actuel.path("nbPrescrites").asInt());
        for (String champ : List.of("qualite", "affiliationRacine", "affiliationCle", "nomAssure", "referenceOrdonnance")) {
            m.put(champ, actuel.path(champ).isNull() || actuel.path(champ).isMissingNode() ? null : actuel.path(champ).asText());
        }
        for (String champ : List.of("tarifCnamMillimes", "frequenceParSemaine")) {
            m.put(champ, actuel.path(champ).isNull() || actuel.path(champ).isMissingNode() ? null : actuel.path(champ).asLong());
        }
        m.put("version", actuel.path("version").asLong());
        m.putAll(surcharges);
        return m;
    }

    public static ApiClient.Reponse accord(ApiClient api, String id, String decision, Integer nb) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("decision", decision);
        if (nb != null) m.put("nbAutorisees", nb);
        m.put("version", lire(api, id).path("version").asLong());
        return api.ecrire("POST", "/api/v1/pec/" + id + "/accord", m);
    }

    public static JsonNode accorder(ApiClient api, String id, String decision, Integer nb) {
        ApiClient.Reponse r = accord(api, id, decision, nb);
        if (r.statut() != 200) throw new IllegalStateException("Accord refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse confirmer(ApiClient api, String id) {
        return api.ecrire("POST", "/api/v1/pec/" + id + "/confirmation", Map.of("version", lire(api, id).path("version").asLong()));
    }

    public static ApiClient.Reponse rouvrir(ApiClient api, String id) {
        return api.ecrire("POST", "/api/v1/pec/" + id + "/reouverture", Map.of("version", lire(api, id).path("version").asLong()));
    }

    public static ApiClient.Reponse rattacherSerie(ApiClient api, String pecId, String serieId, boolean confirmer) {
        return api.ecrire("POST", "/api/v1/pec/" + pecId + "/rattachements", Map.of("serieId", serieId, "confirmerHorsAccord", confirmer));
    }

    public static List<JsonNode> pecsDuPatient(ApiClient api, UUID patient) {
        ApiClient.Reponse r = api.get("/api/v1/pec?patientId=" + patient + "&size=100");
        if (r.statut() != 200) throw new IllegalStateException("Liste de PEC refusée : " + r.statut() + " " + r.corps());
        List<JsonNode> res = new ArrayList<>();
        r.json().path("content").forEach(res::add);
        return res;
    }

    public static List<JsonNode> series(ApiClient api, UUID patient) {
        ApiClient.Reponse r = api.get("/api/v1/series?patientId=" + patient);
        if (r.statut() != 200) throw new IllegalStateException("Liste de séries refusée : " + r.statut() + " " + r.corps());
        List<JsonNode> res = new ArrayList<>();
        r.json().forEach(res::add);
        return res;
    }

    public static ApiClient.Reponse statutRdv(ApiClient api, String rdvId, long version, String statut, boolean confirmer) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("statut", statut);
        m.put("version", version);
        if (confirmer) m.put("confirmerHorsAccord", true);
        return api.ecrire("PUT", "/api/v1/rendez-vous/" + rdvId + "/statut", m);
    }

    /** Marque EFFECTUE (par l'API, préparation de données) les n premiers rendez-vous de la liste (triée par début). */
    public static void effectuerLesPremiers(ApiClient api, List<JsonNode> rdvTries, int n, boolean confirmer) {
        for (int i = 0; i < n; i++) {
            JsonNode r = rdvTries.get(i);
            ApiClient.Reponse rep = statutRdv(api, r.path("id").asText(), r.path("version").asLong(), "EFFECTUE", confirmer);
            if (rep.statut() != 200) throw new IllegalStateException("EFFECTUE refusé : " + rep.statut() + " " + rep.corps());
        }
    }
}
