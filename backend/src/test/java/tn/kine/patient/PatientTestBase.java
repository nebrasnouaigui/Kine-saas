package tn.kine.patient;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.AbstractApiTest;
import tn.kine.support.ClientHttp;

/** Outils communs des tests de l'API patient. Toutes les données sont FICTIVES (noms inventés, pièces 0000xxxx, e-mails @example.test). */
public abstract class PatientTestBase extends AbstractApiTest {

    protected static final String API = "/api/v1/patients";

    /** Corps minimal : nom, prénom, téléphone (les trois champs obligatoires de la politique par défaut). */
    protected static Map<String, Object> corps(String nom, String prenom, String telephone) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nom", nom);
        m.put("prenom", prenom);
        m.put("telephone", telephone);
        return m;
    }

    protected static Map<String, Object> corps(String nom, String prenom) {
        return corps(nom, prenom, "00 000 101");
    }

    protected static Map<String, Object> avec(Map<String, Object> base, Object... clesValeurs) {
        Map<String, Object> m = new LinkedHashMap<>(base);
        for (int i = 0; i < clesValeurs.length; i += 2) m.put((String) clesValeurs[i], clesValeurs[i + 1]);
        return m;
    }

    protected static String texte(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected static <T> T lire(ResultActions r, String chemin) throws Exception {
        return JsonPath.read(texte(r), chemin);
    }

    protected UUID creer(ClientHttp client, Map<String, Object> corps) throws Exception {
        ResultActions r = client.post(API, corps).andExpect(status().isCreated());
        return UUID.fromString(lire(r, "$.id"));
    }

    protected static long version(ResultActions r) throws Exception {
        return ((Number) lire(r, "$.version")).longValue();
    }

    protected List<String> actionsAudit(UUID cabinetId) {
        return proprietaire().queryForList("select action from audit_log where cabinet_id = ? order by occurred_at, id", String.class, cabinetId);
    }

    protected int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }
}
