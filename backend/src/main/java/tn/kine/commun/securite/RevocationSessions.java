package tn.kine.commun.securite;

import java.util.UUID;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** Révocation immédiate des sessions d'un utilisateur (désactivation, verrouillage) - ADR-004. */
@Component
public class RevocationSessions {

    private final FindByIndexNameSessionRepository<? extends Session> sessions;

    public RevocationSessions(FindByIndexNameSessionRepository<? extends Session> sessions) {
        this.sessions = sessions;
    }

    public void revoquer(UUID utilisateurId) {
        // L'index de session (principal_name) est l'identifiant technique de l'utilisateur, pas son e-mail. Attention : les attributs
        // de session sérialisés (spring_session_attributes) contiennent le principal complet, donc des données personnelles.
        sessions.findByPrincipalName(utilisateurId.toString()).keySet().forEach(sessions::deleteById);
    }
}
