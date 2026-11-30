package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Préparation et lecture des déclarations CNAM (S7a lots 1 et 2) par l'API réelle. Données FICTIVES. */
public final class DeclarationApi {
    private DeclarationApi() {}

    public static ApiClient.Reponse creer(ApiClient api, String bureau) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (bureau != null) m.put("bureauCnam", bureau);
        return api.ecrire("POST", "/api/v1/declarations", m);
    }

    /** Crée un brouillon et échoue si la réponse n'est pas 201. */
    public static JsonNode creerOk(ApiClient api, String bureau) {
        ApiClient.Reponse r = creer(api, bureau);
        if (r.statut() != 201) throw new IllegalStateException("Création de déclaration refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse lire(ApiClient api, String id) {
        return api.get("/api/v1/declarations/" + id);
    }

    public static ApiClient.Reponse liste(ApiClient api) {
        return api.get("/api/v1/declarations");
    }

    public static ApiClient.Reponse bureau(ApiClient api, String id, String bureau) {
        return api.ecrire("PUT", "/api/v1/declarations/" + id + "/bureau", Map.of("bureauCnam", bureau));
    }

    public static ApiClient.Reponse ajouter(ApiClient api, String id, List<String> factureIds) {
        return api.ecrire("POST", "/api/v1/declarations/" + id + "/factures", Map.of("factureIds", factureIds));
    }

    public static JsonNode ajouterOk(ApiClient api, String id, String... factureIds) {
        ApiClient.Reponse r = ajouter(api, id, List.of(factureIds));
        if (r.statut() != 200) throw new IllegalStateException("Ajout refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse retirer(ApiClient api, String id, String factureId) {
        return api.ecrire("POST", "/api/v1/declarations/" + id + "/factures/" + factureId + "/retrait", null);
    }

    public static ApiClient.Reponse propositions(ApiClient api, String id) {
        return api.get("/api/v1/declarations/" + id + "/factures-proposees");
    }

    public static ApiClient.Reponse aDeclarer(ApiClient api) {
        return api.get("/api/v1/factures-a-declarer");
    }

    public static ApiClient.Reponse resume(ApiClient api) {
        return api.get("/api/v1/factures-a-declarer/resume");
    }

    // ---- lot 2 : gestes irréversibles et impressions en lot -------------------------------------------------------------------------------------

    public static ApiClient.Reponse confirmer(ApiClient api, String id) {
        return api.ecrire("POST", "/api/v1/declarations/" + id + "/confirmation", null);
    }

    public static JsonNode confirmerOk(ApiClient api, String id) {
        ApiClient.Reponse r = confirmer(api, id);
        if (r.statut() != 200) throw new IllegalStateException("Confirmation refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    /** Dépôt ; {@code dateDepot} nul = corps vide (jour du cabinet par défaut). */
    public static ApiClient.Reponse deposer(ApiClient api, String id, String dateDepot) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (dateDepot != null) m.put("dateDepot", dateDepot);
        return api.ecrire("POST", "/api/v1/declarations/" + id + "/depot", m);
    }

    public static JsonNode deposerOk(ApiClient api, String id, String dateDepot) {
        ApiClient.Reponse r = deposer(api, id, dateDepot);
        if (r.statut() != 200) throw new IllegalStateException("Dépôt refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse cloturer(ApiClient api, String id) {
        return api.ecrire("POST", "/api/v1/declarations/" + id + "/cloture", null);
    }

    public static JsonNode cloturerOk(ApiClient api, String id) {
        ApiClient.Reponse r = cloturer(api, id);
        if (r.statut() != 200) throw new IllegalStateException("Clôture refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse facturesImprimables(ApiClient api, String id) {
        return api.get("/api/v1/declarations/" + id + "/factures-imprimables");
    }

    public static ApiClient.Reponse memoires(ApiClient api, String id) {
        return api.get("/api/v1/declarations/" + id + "/memoires-seances");
    }

    public static ApiClient.Reponse fichier(ApiClient api, String id) {
        return api.get("/api/v1/declarations/" + id + "/fichier");
    }

    /** Statut lu sur le serveur (BROUILLON, CONFIRMEE, DEPOSEE, TERMINEE). */
    public static String statut(ApiClient api, String id) {
        return lire(api, id).json().path("statut").asText();
    }
}
