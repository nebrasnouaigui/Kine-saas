package tn.kine.utilisateur.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.securite.RevocationSessions;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;

/** Connexion, verrouillage et compteur d'échecs (ADR-004). Ne lève jamais d'exception sur échec : la transaction doit committer. */
@Service
public class AuthService {

    public sealed interface ResultatConnexion {
        record Succes(UtilisateurPrincipal principal) implements ResultatConnexion {}

        record Echec() implements ResultatConnexion {}
    }

    private final UtilisateurRepository repository;
    private final PasswordEncoder encoder;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;
    private final RevocationSessions revocation;
    /** Haché factice pour égaliser le temps de réponse quand le compte n'existe pas. */
    private final String hacheFactice;

    public AuthService(UtilisateurRepository repository, PasswordEncoder encoder, CabinetService cabinets, AuditService audit,
                       RevocationSessions revocation, Clock clock) {
        this.repository = repository;
        this.encoder = encoder;
        this.cabinets = cabinets;
        this.audit = audit;
        this.revocation = revocation;
        this.clock = clock;
        this.hacheFactice = encoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public ResultatConnexion connecter(String email, String motDePasse) {
        Optional<Utilisateur> trouve = repository.findByEmailIgnoreCase(email == null ? "" : email.trim().toLowerCase(Locale.ROOT));
        if (trouve.isEmpty()) {
            encoder.matches(motDePasse == null ? "" : motDePasse, hacheFactice);
            // Cabinet inconnu : pas de ligne d'audit possible (cabinet_id obligatoire), aucune énumération de comptes.
            return new ResultatConnexion.Echec();
        }
        Utilisateur u = trouve.get();
        Instant maintenant = clock.instant();
        boolean motDePasseOk = encoder.matches(motDePasse == null ? "" : motDePasse, u.getMotDePasseHash());
        boolean cabinetActif = cabinets.trouver(u.getCabinetId()).map(CabinetInfo::actif).orElse(false);

        if (!u.isActif() || !cabinetActif) {
            journaliserEchec(u, "COMPTE_INACTIF");
            return new ResultatConnexion.Echec();
        }
        if (u.estVerrouille(maintenant)) {
            journaliserEchec(u, "VERROUILLE");
            return new ResultatConnexion.Echec();
        }
        if (!motDePasseOk) {
            comptabiliserEchecMotDePasse(u);
            return new ResultatConnexion.Echec();
        }
        u.enregistrerSucces(maintenant);
        repository.save(u);
        audit.enregistrerPour(u.getCabinetId(), u.getId(), AuditAction.LOGIN, TypeRessource.UTILISATEUR, u.getId(), null, Map.of());
        return new ResultatConnexion.Succes(UtilisateurPrincipal.depuis(u));
    }

    /**
     * Compte un mot de passe erroné comme un échec de connexion (ADR-004) : compteur, audit LOGIN_ECHEC, et au 5e échec
     * verrou 15 min, audit COMPTE_VERROUILLE et révocation des sessions. Utilisé aussi par le changement de mot de passe.
     * Rejoint la transaction de l'appelant (obligatoire) : celle-ci doit committer, sinon le compteur est perdu.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void comptabiliserEchecMotDePasse(Utilisateur u) {
        Instant maintenant = clock.instant();
        if (u.estVerrouille(maintenant)) {
            journaliserEchec(u, "VERROUILLE");
            return;
        }
        boolean verrouille = u.enregistrerEchec(maintenant);
        repository.save(u);
        journaliserEchec(u, "MOT_DE_PASSE");
        if (verrouille) {
            audit.enregistrerPour(u.getCabinetId(), u.getId(), AuditAction.COMPTE_VERROUILLE, TypeRessource.UTILISATEUR,
                    u.getId(), null, Map.of("dureeMinutes", Utilisateur.DUREE_VERROU.toMinutes()));
            revocation.revoquer(u.getId());
        }
    }

    /** Déconnexion volontaire : audite LOGOUT (la session est invalidée par l'appelant). */
    @Transactional
    public void deconnecter(UtilisateurPrincipal p) {
        audit.enregistrerPour(p.cabinetId(), p.utilisateurId(), AuditAction.LOGOUT, TypeRessource.UTILISATEUR, p.utilisateurId(),
                null, Map.of());
    }

    private void journaliserEchec(Utilisateur u, String motif) {
        audit.enregistrerPour(u.getCabinetId(), u.getId(), AuditAction.LOGIN_ECHEC, TypeRessource.UTILISATEUR, u.getId(), null,
                Map.of("motif", motif));
    }
}
