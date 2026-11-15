package tn.kine.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.commun.config.EnvironnementKine;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurService;

/** Jeu de données FICTIVES du profil demo (ADR-013) : cabinet, un kiné, une secrétaire, e-mails @example.test. */
@Component
public class DemoDataLoader {

    public static final String NOM_CABINET = "Cabinet Démo (données fictives)";
    static final String EMAIL_KINE = "kine@example.test";
    static final String EMAIL_SECRETAIRE = "secretaire@example.test";

    private final CabinetService cabinets;
    private final UtilisateurService utilisateurs;
    private final String motDePasse;

    public DemoDataLoader(CabinetService cabinets, UtilisateurService utilisateurs,
                          @Value("${kine.demo.mot-de-passe:Demo-Fictif-2026}") String motDePasse) {
        this.cabinets = cabinets;
        this.utilisateurs = utilisateurs;
        this.motDePasse = motDePasse;
    }

    /** Le profil demo refuse de démarrer sauf si kine.env vaut dev, test ou demo (règle partagée, B-1). */
    public static void verifierEnvironnement(String env) {
        if (!EnvironnementKine.lire(env).horsProduction()) {
            throw new IllegalStateException("Le profil demo est interdit sauf si kine.env vaut dev, test ou demo");
        }
    }

    @Transactional
    public void charger() {
        if (utilisateurs.emailExiste(EMAIL_KINE)) {
            return; // idempotent
        }
        CabinetInfo cabinet = cabinets.creer(NOM_CABINET, "Africa/Tunis");
        utilisateurs.creerPourAdministration(cabinet.id(), Role.KINE, EMAIL_KINE, "Kiné", "Démo", motDePasse, false);
        utilisateurs.creerPourAdministration(cabinet.id(), Role.SECRETAIRE, EMAIL_SECRETAIRE, "Secrétaire", "Démo", motDePasse, false);
    }
}
