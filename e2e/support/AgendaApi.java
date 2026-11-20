package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Préparation et vérification des données d'agenda par l'API réelle (S3). Toutes les dates sont CALCULÉES à partir de l'horloge, dans le
 * fuseau du cabinet (Africa/Tunis) ; jamais de date en dur.
 */
public final class AgendaApi {
    private AgendaApi() {}

    public static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    public static LocalDate aujourdhui() {
        return LocalDate.now(TUNIS);
    }

    /** Premier jour de la semaine donnée (lundi, 0 = cette semaine) situé au moins {@code semaines} semaines après aujourd'hui. */
    public static LocalDate lundiDans(int semaines) {
        LocalDate d = aujourdhui().plusWeeks(semaines);
        return d.minusDays(d.getDayOfWeek().getValue() - 1L);
    }

    public static Instant instant(LocalDate jour, LocalTime heure) {
        return ZonedDateTime.of(jour, heure, TUNIS).toInstant();
    }

    /** Corps d'une série (POST /series ou /series/simulation). {@code duree} nulle : durée par défaut du cabinet. */
    public static Map<String, Object> serie(UUID patient, int nombre, List<DayOfWeek> jours, LocalTime heure, Integer duree, LocalDate debut) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("patientId", patient.toString());
        m.put("nombre", nombre);
        m.put("joursSemaine", jours.stream().map(DayOfWeek::name).toList());
        m.put("heureDebut", heure.toString());
        if (duree != null) m.put("dureeMinutes", duree);
        m.put("dateDebut", debut.toString());
        return m;
    }

    /** Crée une série sans conflit attendu ; échoue sinon. Retourne la réponse JSON. */
    public static JsonNode creerSerie(ApiClient api, Map<String, Object> corps) {
        ApiClient.Reponse r = api.ecrire("POST", "/api/v1/series", corps);
        if (r.statut() != 201) throw new IllegalStateException("Création de série refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    /** Rendez-vous d'un patient (tous statuts) entre deux jours inclus. */
    public static List<JsonNode> rendezVousDuPatient(ApiClient api, UUID patient, LocalDate from, LocalDate to) {
        return listerPeriode(api, from, to, "&patientId=" + patient);
    }

    /** L'API limite une requête à 31 jours (OUT_OF_RANGE au-delà) : on découpe en tranches de 30 jours. */
    public static List<JsonNode> listerPeriode(ApiClient api, LocalDate from, LocalDate to, String filtres) {
        List<JsonNode> res = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(31)) {
            LocalDate fin = d.plusDays(30).isAfter(to) ? to : d.plusDays(30);
            res.addAll(lister(api, "from=" + d + "&to=" + fin + filtres));
        }
        return res;
    }

    public static List<JsonNode> lister(ApiClient api, String requete) {
        ApiClient.Reponse r = api.get("/api/v1/rendez-vous?" + requete);
        if (r.statut() != 200) throw new IllegalStateException("Liste des rendez-vous refusée : " + r.statut() + " " + r.corps());
        List<JsonNode> res = new ArrayList<>();
        r.json().forEach(res::add);
        return res;
    }

    public static JsonNode lire(ApiClient api, UUID patient, String rdvId, LocalDate from, LocalDate to) {
        return rendezVousDuPatient(api, patient, from, to).stream().filter(n -> rdvId.equals(n.path("id").asText())).findFirst().orElseThrow();
    }

    /** Annule (libère le créneau) tous les rendez-vous PLANIFIE ou EFFECTUE d'un patient : nettoyage d'après-test, les lignes restent dans l'historique. */
    public static void annulerTout(ApiClient api, UUID patient) {
        LocalDate from = aujourdhui().minusDays(7);
        LocalDate to = aujourdhui().plusDays(400);
        for (JsonNode n : rendezVousDuPatient(api, patient, from, to)) {
            String s = n.path("statut").asText();
            if (s.equals("PLANIFIE") || s.equals("EFFECTUE")) {
                api.ecrire("PUT", "/api/v1/rendez-vous/" + n.path("id").asText() + "/statut",
                        Map.of("statut", "ANNULE", "version", n.path("version").asLong()));
            }
        }
    }

    public static void regler(ApiClient kine, int dureeParDefaut) {
        ApiClient.Reponse r = kine.ecrire("PATCH", "/api/v1/cabinet/parametres", Map.of("dureeSeanceDefautMinutes", dureeParDefaut));
        if (r.statut() != 200) throw new IllegalStateException("Réglage de la durée par défaut refusé : " + r.statut() + " " + r.corps());
    }

    public static int dureeParDefaut(ApiClient api) {
        return api.get("/api/v1/cabinet/parametres").json().path("dureeSeanceDefautMinutes").asInt();
    }
}
