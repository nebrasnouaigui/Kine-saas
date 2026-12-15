package support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Client HTTP réel avec gestion MANUELLE des cookies : le CookieManager du JDK n'enverrait jamais un cookie Secure sur http://.
 * Reproduit la séquence du front : GET /config, GET /auth/me, puis écritures avec X-XSRF-TOKEN = cookie XSRF-TOKEN.
 */
public final class ApiClient {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public record Reponse(int statut, String corps, Map<String, List<String>> entetes, List<String> setCookies) {
        public JsonNode json() {
            try {
                return JSON.readTree(corps);
            } catch (Exception e) {
                throw new IllegalStateException("JSON invalide : " + corps, e);
            }
        }

        public String code() {
            return json().path("code").asText(null);
        }

        public String entete(String nom) {
            return entetes.entrySet().stream().filter(e -> e.getKey().equalsIgnoreCase(nom)).map(e -> String.join(",", e.getValue()))
                    .findFirst().orElse(null);
        }
    }

    private final String base;
    private final Map<String, String> cookies = new LinkedHashMap<>();

    public ApiClient() {
        this(Config.FRONT_API);
    }

    public ApiClient(String base) {
        this.base = base;
    }

    public String cookie(String nom) {
        return cookies.get(nom);
    }

    public void oublierCookie(String nom) {
        cookies.remove(nom);
    }

    public void poserCookie(String nom, String valeur) {
        cookies.put(nom, valeur);
    }

    public Reponse get(String chemin) {
        return envoyer("GET", chemin, null, false, null);
    }

    /** Écriture avec l'en-tête CSRF lu dans le cookie, comme le csrfInterceptor du front. */
    public Reponse ecrire(String methode, String chemin, Object corps) {
        return envoyer(methode, chemin, corps, true, null);
    }

    /** Écriture SANS en-tête CSRF (cookie envoyé quand même). */
    public Reponse ecrireSansCsrf(String methode, String chemin, Object corps) {
        return envoyer(methode, chemin, corps, false, null);
    }

    public Reponse ecrireAvecJeton(String methode, String chemin, Object corps, String jeton) {
        return envoyer(methode, chemin, corps, false, jeton);
    }

    /** Séquence de démarrage du front : GET /config puis GET /auth/me (le cookie XSRF-TOKEN est posé). */
    public ApiClient demarrer() {
        get("/api/v1/config");
        get("/api/v1/auth/me");
        return this;
    }

    /** Connexion comme le front : démarrage puis POST login (exempté de CSRF, donc sans en-tête). */
    public Reponse login(String email, String mdp) {
        demarrer();
        return loginSansDemarrage(email, mdp);
    }

    public Reponse loginSansDemarrage(String email, String mdp) {
        return envoyer("POST", "/api/v1/auth/login", Map.of("email", email, "motDePasse", mdp), false, null);
    }

    public ApiClient connecte(String email, String mdp) {
        Reponse r = login(email, mdp);
        if (r.statut() != 200) throw new IllegalStateException("Connexion API refusée (" + r.statut() + ") pour " + email);
        return this;
    }

    private Reponse envoyer(String methode, String chemin, Object corps, boolean csrf, String jeton) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + chemin)).header("Accept", "application/json");
            if (!cookies.isEmpty()) {
                b.header("Cookie", cookies.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("; ")));
            }
            if (csrf && cookies.containsKey("XSRF-TOKEN")) b.header("X-XSRF-TOKEN", cookies.get("XSRF-TOKEN"));
            if (jeton != null) b.header("X-XSRF-TOKEN", jeton);
            if (corps != null) {
                b.header("Content-Type", "application/json");
                b.method(methode, HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(corps)));
            } else {
                b.method(methode, HttpRequest.BodyPublishers.noBody());
            }
            HttpResponse<String> r = HTTP.send(b.build(), HttpResponse.BodyHandlers.ofString());
            List<String> sc = new ArrayList<>(r.headers().allValues("set-cookie"));
            for (String ligne : sc) retenir(ligne);
            return new Reponse(r.statusCode(), r.body(), r.headers().map(), sc);
        } catch (Exception e) {
            throw new IllegalStateException("Appel " + methode + " " + chemin + " impossible", e);
        }
    }

    private void retenir(String setCookie) {
        String[] parts = setCookie.split(";");
        int eq = parts[0].indexOf('=');
        String nom = parts[0].substring(0, eq).trim();
        String valeur = parts[0].substring(eq + 1).trim();
        boolean supprime = valeur.isEmpty() || setCookie.toLowerCase().contains("max-age=0");
        if (supprime) cookies.remove(nom);
        else cookies.put(nom, valeur);
    }
}
