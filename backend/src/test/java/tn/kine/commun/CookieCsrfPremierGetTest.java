package tn.kine.commun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import tn.kine.support.AbstractApiTest;

/** Contrat v0.2 : le cookie XSRF-TOKEN est posé dès le premier GET anonyme, y compris sur une réponse 401. */
class CookieCsrfPremierGetTest extends AbstractApiTest {

    private void verifierCookie(MvcResult r) {
        Cookie c = r.getResponse().getCookie("XSRF-TOKEN");
        assertThat(c).as("cookie XSRF-TOKEN").isNotNull();
        assertThat(c.getValue()).isNotBlank();
        assertThat(c.isHttpOnly()).isFalse();
        assertThat(c.getSecure()).isTrue();
        assertThat(c.getPath()).isEqualTo("/");
        // Spring Security pose SameSite en attribut du Cookie servlet (Tomcat le sérialise) ou en en-tête brut selon la version de l'API.
        String setCookie = String.join(";", r.getResponse().getHeaders("Set-Cookie"));
        boolean sameSiteStrict = "Strict".equals(c.getAttribute("SameSite")) || setCookie.contains("SameSite=Strict");
        assertThat(sameSiteStrict).as("SameSite=Strict").isTrue();
        assertThat(setCookie).doesNotContain("HttpOnly");
    }

    @Test
    void premier_get_auth_me_anonyme_401_pose_xsrf_token() throws Exception {
        verifierCookie(client().get("/api/v1/auth/me").andExpect(status().isUnauthorized()).andReturn());
    }

    @Test
    void premier_get_config_pose_xsrf_token() throws Exception {
        verifierCookie(client().get("/api/v1/config").andExpect(status().isOk()).andReturn());
    }
}
