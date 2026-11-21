package tn.kine.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import tn.kine.support.AbstractApiTest;

/** Jeu de démonstration enrichi (S1 : écrans Utilisateurs et Journal d'accès). Données fictives uniquement. */
@ActiveProfiles("demo")
class DonneesDemoTest extends AbstractApiTest {

    private static final String MDP_DEMO = "Demo-Fictif-2026";

    @Autowired DemoDataLoader demo;

    private UUID cabinet(String nom) {
        return proprietaire().queryForObject("select id from cabinet where nom = ?", UUID.class, nom);
    }

    private int compter(String sql, Object... args) {
        Integer n = proprietaire().queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    @Test
    void cabinet_a_comptes_varies_et_un_seul_kine() {
        demo.charger();
        UUID a = cabinet(DemoDataLoader.NOM_CABINET);
        List<Map<String, Object>> comptes = proprietaire().queryForList(
                "select email, role, actif, doit_changer_mdp, tentatives_echec, verrouille_jusqu_a from utilisateur where cabinet_id = ?", a);
        assertThat(comptes).extracting(c -> c.get("email").toString()).contains("kine@example.test", "secretaire@example.test")
                .allMatch(e -> e.endsWith("@example.test"));
        assertThat(comptes.stream().filter(c -> "KINE".equals(c.get("role")))).hasSize(1);
        assertThat(comptes.stream().filter(c -> "SECRETAIRE".equals(c.get("role")) && (Boolean) c.get("actif"))).hasSizeGreaterThanOrEqualTo(4);
        assertThat(comptes.stream().filter(c -> !(Boolean) c.get("actif"))).hasSize(1);
        assertThat(comptes.stream().filter(c -> c.get("verrouille_jusqu_a") != null)).hasSize(1);
        assertThat(comptes.stream().filter(c -> (Boolean) c.get("doit_changer_mdp"))).hasSize(1);
        assertThat(compter("select count(*) from utilisateur where cabinet_id = ? and verrouille_jusqu_a > now()", a)).isEqualTo(1);
    }

    @Test
    void cabinet_b_isole_avec_son_kine() {
        demo.charger();
        UUID a = cabinet(DemoDataLoader.NOM_CABINET);
        UUID b = cabinet(DemoDataLoader.NOM_CABINET_B);
        assertThat(proprietaire().queryForList("select email from utilisateur where cabinet_id = ?", String.class, b))
                .containsExactly("kine-b@example.test");
        // Aucune ligne d'audit de A ne désigne un utilisateur de B, et inversement.
        assertThat(compter("select count(*) from audit_log l where l.cabinet_id = ? and (l.utilisateur_id in (select id from utilisateur where cabinet_id = ?) or l.ressource_id in (select id from utilisateur where cabinet_id = ?))", a, b, b)).isZero();
        assertThat(compter("select count(*) from audit_log l where l.cabinet_id = ? and (l.utilisateur_id in (select id from utilisateur where cabinet_id = ?) or l.ressource_id in (select id from utilisateur where cabinet_id = ?))", b, a, a)).isZero();
    }

    @Test
    void journal_a_volumineux_reparti_sur_30_jours_toutes_actions_ips_de_documentation() {
        demo.charger();
        UUID a = cabinet(DemoDataLoader.NOM_CABINET);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ?", a)).isBetween(60, 120);
        assertThat(proprietaire().queryForList("select distinct action from audit_log where cabinet_id = ?", String.class, a))
                .contains("LOGIN", "LOGIN_ECHEC", "LOGOUT", "COMPTE_VERROUILLE", "CREATE_UTILISATEUR", "UPDATE_UTILISATEUR", "READ_AUDIT");
        assertThat(compter("select count(distinct utilisateur_id) from audit_log where cabinet_id = ?", a)).isGreaterThanOrEqualTo(5);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and (occurred_at < now() - interval '31 days' or occurred_at > now())", a)).isZero();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and occurred_at < now() - interval '25 days'", a)).isPositive();
        assertThat(compter("select count(*) from audit_log where cabinet_id = ? and ip !~ '^(192\\.0\\.2|198\\.51\\.100)\\.[0-9]+$'", a)).isZero();
    }

    @Test
    void rechargement_idempotent_et_sans_ecriture_sur_l_existant() {
        demo.charger();
        int utilisateurs = compter("select count(*) from utilisateur");
        int audit = compter("select count(*) from audit_log");
        int cabinets = compter("select count(*) from cabinet");
        List<UUID> ids = proprietaire().queryForList("select id from audit_log order by id", UUID.class);
        demo.charger();
        demo.charger();
        assertThat(compter("select count(*) from utilisateur")).isEqualTo(utilisateurs);
        assertThat(compter("select count(*) from audit_log")).isEqualTo(audit);
        assertThat(compter("select count(*) from cabinet")).isEqualTo(cabinets);
        assertThat(proprietaire().queryForList("select id from audit_log order by id", UUID.class)).isEqualTo(ids);
    }

    @Test
    void jeu_deja_charge_dans_l_ancien_format_est_complete_sans_doublon() {
        // Ancien jeu : cabinet + kiné + secrétaire seulement.
        proprietaire().execute("truncate table audit_log, spring_session_attributes, spring_session, utilisateur, cabinet cascade");
        var c = cabinets.creer(DemoDataLoader.NOM_CABINET, "Africa/Tunis");
        utilisateurs.creerPourAdministration(c.id(), tn.kine.utilisateur.domain.Role.KINE, "kine@example.test", "Kiné", "Démo", MDP_DEMO, false);
        utilisateurs.creerPourAdministration(c.id(), tn.kine.utilisateur.domain.Role.SECRETAIRE, "secretaire@example.test", "Secrétaire", "Démo", MDP_DEMO, false);
        demo.charger();
        assertThat(compter("select count(*) from cabinet where nom = ?", DemoDataLoader.NOM_CABINET)).isEqualTo(1);
        assertThat(compter("select count(*) from utilisateur where email = 'kine@example.test'")).isEqualTo(1);
        assertThat(compter("select count(*) from audit_log where cabinet_id = ?", c.id())).isBetween(60, 120);
    }

    @Test
    void les_comptes_de_demo_se_connectent_sauf_desactive_et_verrouille() throws Exception {
        demo.charger();
        client().login("kine@example.test", MDP_DEMO).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("KINE"));
        client().login("secretaire@example.test", MDP_DEMO).andExpect(status().isOk());
        client().login("kine-b@example.test", MDP_DEMO).andExpect(status().isOk());
        UUID a = cabinet(DemoDataLoader.NOM_CABINET);
        String desactive = proprietaire().queryForObject("select email from utilisateur where cabinet_id = ? and not actif", String.class, a);
        String verrouille = proprietaire().queryForObject("select email from utilisateur where cabinet_id = ? and verrouille_jusqu_a is not null", String.class, a);
        String temporaire = proprietaire().queryForObject("select email from utilisateur where cabinet_id = ? and doit_changer_mdp", String.class, a);
        client().login(desactive, MDP_DEMO).andExpect(status().isUnauthorized());
        client().login(verrouille, MDP_DEMO).andExpect(status().isUnauthorized());
        client().login(temporaire, MDP_DEMO).andExpect(status().isOk()).andExpect(jsonPath("$.doitChangerMotDePasse").value(true));
    }

    @Test
    void le_kine_voit_plus_de_deux_pages_de_journal_sans_donnee_du_cabinet_b() throws Exception {
        demo.charger();
        var kine = client();
        kine.login("kine@example.test", MDP_DEMO).andExpect(status().isOk());
        kine.get("/api/v1/audit-logs?page=2&size=20").andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").isNotEmpty());
        kine.get("/api/v1/audit-logs?size=100").andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.utilisateurNom =~ /.*Cabinet B.*/)]").isEmpty());
        kine.get("/api/v1/utilisateurs").andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.email == 'kine-b@example.test')]").isEmpty());
    }

    /** S3b-1 critère 7 (D7) : aucun jour férié préchargé ni de démonstration, profil demo compris. */
    @Test
    void aucun_jour_ferie_n_est_precharge_par_le_profil_demo() {
        demo.charger();
        assertThat(compter("select count(*) from jour_ferie")).isZero();
        assertThat(compter("select count(*) from audit_log where action in ('CREATE_JOUR_FERIE', 'DELETE_JOUR_FERIE')")).isZero();
    }
}
