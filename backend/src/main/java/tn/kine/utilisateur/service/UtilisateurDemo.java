package tn.kine.utilisateur.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;

/**
 * Création de comptes FICTIFS dans des états variés (désactivé, verrouillé, ancienneté), réservée au chargeur du profil demo
 * (ADR-013). N'existe pas hors du profil demo ; seul {@code tn.kine.demo} peut l'utiliser (règle ArchUnit).
 */
@Service
@Profile("demo")
public class UtilisateurDemo {

    private final UtilisateurRepository repository;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public UtilisateurDemo(UtilisateurRepository repository, PasswordEncoder encoder, Clock clock) {
        this.repository = repository;
        this.encoder = encoder;
        this.clock = clock;
    }

    private static String normaliser(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public Optional<UUID> cabinetDe(String email) {
        return repository.findByEmailIgnoreCase(normaliser(email)).map(Utilisateur::getCabinetId);
    }

    /** Retourne l'id du compte existant ; sinon le crée dans l'état demandé. Idempotent. */
    @Transactional
    public UUID creerSiAbsent(UUID cabinetId, Role role, String email, String nom, String prenom, String motDePasse,
                              boolean doitChangerMdp, boolean actif, boolean verrouille, Instant creeLe, Instant derniereConnexion) {
        Optional<Utilisateur> existant = repository.findByEmailIgnoreCase(normaliser(email));
        if (existant.isPresent()) {
            return existant.get().getId();
        }
        Instant maintenant = clock.instant();
        Utilisateur u = Utilisateur.creer(cabinetId, normaliser(email), nom, prenom, encoder.encode(motDePasse), role, doitChangerMdp, creeLe);
        if (derniereConnexion != null) u.enregistrerSucces(derniereConnexion);
        if (!actif) u.definirActif(false, maintenant);
        if (verrouille) verrouiller(u, maintenant);
        return repository.save(u).getId();
    }

    /** Remet un verrou en cours si celui du compte a expiré (le verrou ne dure que 15 minutes, démonstration relancée plus tard). */
    @Transactional
    public void maintenirVerrou(String email) {
        repository.findByEmailIgnoreCase(normaliser(email)).ifPresent(u -> {
            Instant maintenant = clock.instant();
            if (!u.estVerrouille(maintenant)) {
                verrouiller(u, maintenant);
                repository.save(u);
            }
        });
    }

    private static void verrouiller(Utilisateur u, Instant maintenant) {
        for (int i = 0; i < Utilisateur.MAX_ECHECS; i++) {
            u.enregistrerEchec(maintenant);
        }
    }
}
