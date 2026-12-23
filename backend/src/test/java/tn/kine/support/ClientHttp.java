package tn.kine.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Client de test qui se comporte comme le navigateur : garde le cookie SESSION et renvoie le jeton CSRF. */
public class ClientHttp {

    private final MockMvc mvc;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<String, String> cookies = new LinkedHashMap<>();
    private boolean envoyerCsrf = true;

    public ClientHttp(MockMvc mvc) {
        this.mvc = mvc;
    }

    public ClientHttp sansCsrf() {
        this.envoyerCsrf = false;
        return this;
    }

    public ResultActions login(String email, String motDePasse) throws Exception {
        return post("/api/v1/auth/login", Map.of("email", email, "motDePasse", motDePasse));
    }

    public ResultActions get(String url) throws Exception { return envoyer(HttpMethod.GET, url, null); }
    public ResultActions post(String url, Object corps) throws Exception { return envoyer(HttpMethod.POST, url, corps); }
    public ResultActions put(String url, Object corps) throws Exception { return envoyer(HttpMethod.PUT, url, corps); }
    public ResultActions patch(String url, Object corps) throws Exception { return envoyer(HttpMethod.PATCH, url, corps); }
    public ResultActions delete(String url) throws Exception { return envoyer(HttpMethod.DELETE, url, null); }

    public String cookie(String nom) { return cookies.get(nom); }

    public void oublierCookies() { cookies.clear(); }

    private ResultActions envoyer(HttpMethod methode, String url, Object corps) throws Exception {
        MockHttpServletRequestBuilder req = request(methode, url).secure(true).accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        cookies.forEach((k, v) -> req.cookie(new Cookie(k, v)));
        String xsrf = cookies.get("XSRF-TOKEN");
        if (envoyerCsrf && xsrf != null) {
            req.header("X-XSRF-TOKEN", xsrf);
        }
        if (corps != null) {
            req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corps));
        }
        ResultActions resultat = mvc.perform(req);
        for (Cookie c : resultat.andReturn().getResponse().getCookies()) {
            if (c.getMaxAge() == 0 || c.getValue() == null || c.getValue().isEmpty()) {
                cookies.remove(c.getName());
            } else {
                cookies.put(c.getName(), c.getValue());
            }
        }
        return resultat;
    }
}
