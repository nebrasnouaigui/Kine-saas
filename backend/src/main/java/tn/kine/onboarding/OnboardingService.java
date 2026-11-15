package tn.kine.onboarding;

import java.security.SecureRandom;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurService;

/** Création d'un cabinet et de son premier KINE (ADR-004 : aucune inscription publique). */
@Service
public class OnboardingService {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RNG = new SecureRandom();

    private final CabinetService cabinets;
    private final UtilisateurService utilisateurs;

    public OnboardingService(CabinetService cabinets, UtilisateurService utilisateurs) {
        this.cabinets = cabinets;
        this.utilisateurs = utilisateurs;
    }

    /** @return le mot de passe temporaire (à imprimer une seule fois, jamais journalisé). */
    @Transactional
    public String onboarder(String nomCabinet, String fuseau, String emailKine, String nom, String prenom) {
        String temporaire = genererMotDePasse();
        CabinetInfo cabinet = cabinets.creer(nomCabinet, fuseau);
        utilisateurs.creerPourAdministration(cabinet.id(), Role.KINE, emailKine, nom, prenom, temporaire, true);
        return temporaire;
    }

    static String genererMotDePasse() {
        StringBuilder sb = new StringBuilder(20);
        for (int i = 0; i < 20; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
        return sb.toString();
    }
}
