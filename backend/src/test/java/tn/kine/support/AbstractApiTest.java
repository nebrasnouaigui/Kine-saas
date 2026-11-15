package tn.kine.support;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import tn.kine.AbstractIntegrationTest;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurInfo;
import tn.kine.utilisateur.service.UtilisateurService;

/** Deux cabinets A et B, un kiné et une secrétaire chacun (ADR-014). Données fictives uniquement. */
@AutoConfigureMockMvc
@Import(HorlogeDeTest.Config.class)
public abstract class AbstractApiTest extends AbstractIntegrationTest {

    public static final String MDP = "Motdepasse-Test-1";

    @Autowired protected MockMvc mvc;
    @Autowired protected CabinetService cabinets;
    @Autowired protected UtilisateurService utilisateurs;
    @Autowired protected HorlogeDeTest horloge;
    @Autowired protected JdbcTemplate jdbcApplication;

    protected CabinetInfo cabinetA;
    protected CabinetInfo cabinetB;
    protected UtilisateurInfo kineA;
    protected UtilisateurInfo secretaireA;
    protected UtilisateurInfo kineB;
    protected UtilisateurInfo secretaireB;

    @BeforeEach
    void preparerDeuxCabinets() {
        horloge.reinitialiser();
        proprietaire().execute("truncate table audit_log, spring_session_attributes, spring_session, utilisateur, cabinet cascade");
        cabinetA = cabinets.creer("Cabinet A (fictif)", "Africa/Tunis");
        cabinetB = cabinets.creer("Cabinet B (fictif)", "Africa/Tunis");
        kineA = utilisateurs.creerPourAdministration(cabinetA.id(), Role.KINE, "kine.a@a.example.test", "Kine", "A", MDP, false);
        secretaireA = utilisateurs.creerPourAdministration(cabinetA.id(), Role.SECRETAIRE, "secretaire.a@a.example.test", "Secretaire", "A", MDP, false);
        kineB = utilisateurs.creerPourAdministration(cabinetB.id(), Role.KINE, "kine.b@b.example.test", "Kine", "B", MDP, false);
        secretaireB = utilisateurs.creerPourAdministration(cabinetB.id(), Role.SECRETAIRE, "secretaire.b@b.example.test", "Secretaire", "B", MDP, false);
    }

    protected ClientHttp client() {
        return new ClientHttp(mvc);
    }

    protected ClientHttp connecte(String email) throws Exception {
        ClientHttp c = client();
        c.login(email, MDP).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        return c;
    }

    protected int compterAudit(UUID cabinetId, String action) {
        Integer n = proprietaire().queryForObject(
                "select count(*) from audit_log where cabinet_id = ? and action = ?", Integer.class, cabinetId, action);
        return n == null ? 0 : n;
    }

    protected List<UUID> idsAudit(UUID cabinetId) {
        return proprietaire().queryForList("select id from audit_log where cabinet_id = ?", UUID.class, cabinetId);
    }

    protected static Instant instant(String iso) {
        return Instant.parse(iso);
    }
}
