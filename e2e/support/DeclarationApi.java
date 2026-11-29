package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Préparation et lecture des déclarations CNAM (S7a lot 1) par l'API réelle. Données FICTIVES. */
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
}
