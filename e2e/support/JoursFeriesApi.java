package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Préparation et lecture des jours fériés du cabinet par l'API réelle (S3b). Aucune date en dur : tout part de l'horloge du cabinet. */
public final class JoursFeriesApi {
    private JoursFeriesApi() {}

    private static final String BASE = "/api/v1/cabinet/jours-feries";

    /** Préfixe de tous les libellés de test (sert au balayage de nettoyage ; libellés FICTIFS). */
    public static final String PREFIXE = "Férié fictif Zz";

    /** Libellé fictif unique. */
    public static String libelleUnique() {
        return PREFIXE + java.util.UUID.randomUUID().toString().substring(0, 6);
    }

    /** Mercredi de la semaine située {@code semaines} semaines après aujourd'hui (lundi de cette semaine + 2 jours). */
    public static LocalDate mercrediDans(int semaines) {
        return AgendaApi.lundiDans(semaines).plusDays(2);
    }

    public static ApiClient.Reponse creer(ApiClient api, LocalDate jour, String libelle) {
        return api.ecrire("POST", BASE, Map.of("jour", jour.toString(), "libelle", libelle));
    }

    /** Crée un jour férié ou échoue ; retourne le JSON {id, jour, libelle}. */
    public static JsonNode creerOk(ApiClient api, LocalDate jour, String libelle) {
        ApiClient.Reponse r = creer(api, jour, libelle);
        if (r.statut() != 201) throw new IllegalStateException("Création du jour férié refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse supprimer(ApiClient api, String id) {
        return api.ecrire("DELETE", BASE + "/" + id, null);
    }

    public static ApiClient.Reponse lire(ApiClient api, LocalDate from, LocalDate to) {
        return api.get(BASE + "?from=" + from + "&to=" + to);
    }

    public static List<JsonNode> lister(ApiClient api, LocalDate from, LocalDate to) {
        ApiClient.Reponse r = lire(api, from, to);
        if (r.statut() != 200) throw new IllegalStateException("Liste des jours fériés refusée : " + r.statut() + " " + r.corps());
        List<JsonNode> res = new ArrayList<>();
        r.json().forEach(res::add);
        return res;
    }

    /** Supprime tous les fériés de test (libellé commençant par {@link #PREFIXE}) d'environ 3 ans ; l'API limite l'écart à 366 jours. */
    public static void balayer(ApiClient api) {
        LocalDate debut = AgendaApi.aujourdhui().minusDays(30);
        for (int i = 0; i < 3; i++) {
            LocalDate from = debut.plusDays(360L * i);
            for (JsonNode n : lister(api, from, from.plusDays(359))) {
                if (n.path("libelle").asText().startsWith(PREFIXE)) supprimer(api, n.path("id").asText());
            }
        }
    }
}
