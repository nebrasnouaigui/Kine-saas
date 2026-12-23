package tn.kine.utilisateur.service;

import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.NomsUtilisateurs;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.RevocationSessions;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;

/** Cas d'usage utilisateur. Toutes les lectures sont filtrées par cabinet (ADR-002). */
@Service
public class UtilisateurService implements NomsUtilisateurs {

    private final UtilisateurRepository repository;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final RevocationSessions revocation;
    private final AuthService auth;
    private final Clock clock;

    public UtilisateurService(UtilisateurRepository repository, PasswordEncoder encoder, AuditService audit,
                              RevocationSessions revocation, AuthService auth, Clock clock) {
        this.repository = repository;
        this.encoder = encoder;
        this.audit = audit;
        this.revocation = revocation;
        this.auth = auth;
        this.clock = clock;
    }

    private static String normaliser(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    /** Création hors API (onboarding, démo, tests) : pas d'acteur authentifié, donc pas d'audit applicatif. */
    @Transactional
    public UtilisateurInfo creerPourAdministration(UUID cabinetId, Role role, String email, String nom, String prenom,
                                                   String motDePasse, boolean doitChangerMdp) {
        return UtilisateurInfo.de(creer(cabinetId, role, email, nom, prenom, motDePasse, doitChangerMdp, "motDePasse"));
    }

    /** Création d'une secrétaire par le kiné (S1 : jamais de KINE via l'API, ADR-005). */
    @Transactional
    public UtilisateurInfo creerSecretaire(UtilisateurPrincipal acteur, String email, String nom, String prenom, String motDePasseTemporaire) {
        Utilisateur u = creer(acteur.cabinetId(), Role.SECRETAIRE, email, nom, prenom, motDePasseTemporaire, true, "motDePasseTemporaire");
        audit.enregistrer(AuditAction.CREATE_UTILISATEUR, TypeRessource.UTILISATEUR, u.getId(), null, Map.of("role", Role.SECRETAIRE.name()));
        return UtilisateurInfo.de(u);
    }

    private Utilisateur creer(UUID cabinetId, Role role, String email, String nom, String prenom, String motDePasse,
                              boolean doitChangerMdp, String champMotDePasse) {
        String emailNormalise = normaliser(email);
        PolitiqueMotDePasse.verifier(motDePasse, emailNormalise).ifPresent(code -> {
            throw new ValidationMetier(champMotDePasse, code);
        });
        if (repository.existsByEmailIgnoreCase(emailNormalise)) {
            throw new Conflit("EMAIL_DEJA_UTILISE");
        }
        try {
            // saveAndFlush : la violation de l'index unique (création concurrente) doit être vue ici, pas au commit.
            return repository.saveAndFlush(Utilisateur.creer(cabinetId, emailNormalise, nom, prenom, encoder.encode(motDePasse), role,
                    doitChangerMdp, clock.instant()));
        } catch (DataIntegrityViolationException e) {
            throw new Conflit("EMAIL_DEJA_UTILISE");
        }
    }

    @Transactional(readOnly = true)
    public boolean emailExiste(String email) {
        return repository.existsByEmailIgnoreCase(normaliser(email));
    }

    @Transactional(readOnly = true)
    public List<UtilisateurInfo> lister(UUID cabinetId) {
        return repository.findAllByCabinetIdOrderByNomAscPrenomAsc(cabinetId).stream().map(UtilisateurInfo::de).toList();
    }

    @Transactional
    public UtilisateurInfo modifier(UtilisateurPrincipal acteur, UUID id, Boolean actif, Boolean deverrouiller) {
        Utilisateur u = repository.findByIdAndCabinetId(id, acteur.cabinetId()).orElseThrow(RessourceIntrouvable::new);
        List<String> champs = new ArrayList<>();
        if (actif != null && actif != u.isActif()) {
            if (!actif && u.getId().equals(acteur.utilisateurId())) {
                throw new ValidationMetier("actif", "AUTO_DESACTIVATION_INTERDITE");
            }
            u.definirActif(actif, clock.instant());
            champs.add("actif");
            if (!actif) revocation.revoquer(u.getId());
        }
        if (Boolean.TRUE.equals(deverrouiller)) {
            u.deverrouiller();
            champs.add("verrouillage");
        }
        if (champs.isEmpty()) {
            return UtilisateurInfo.de(u); // rien n'a changé : ni écriture ni audit
        }
        repository.save(u);
        audit.enregistrer(AuditAction.UPDATE_UTILISATEUR, TypeRessource.UTILISATEUR, u.getId(), null, Map.of("champs", champs));
        return UtilisateurInfo.de(u);
    }

    /**
     * noRollbackFor : un ancien mot de passe erroné compte comme un échec de connexion (compteur, audit, verrou, révocation,
     * ADR-004) ; ces écritures doivent committer malgré l'exception ValidationMetier. Les autres refus n'écrivent rien.
     */
    @Transactional(noRollbackFor = ValidationMetier.class)
    public void changerMotDePasse(UtilisateurPrincipal acteur, String ancien, String nouveau) {
        Utilisateur u = repository.findByIdAndCabinetId(acteur.utilisateurId(), acteur.cabinetId()).orElseThrow(RessourceIntrouvable::new);
        // Compte verrouillé : refusé même avec le bon ancien mot de passe (le calcul bcrypt est tout de même fait).
        boolean ancienOk = encoder.matches(ancien, u.getMotDePasseHash());
        if (u.estVerrouille(clock.instant()) || !ancienOk) {
            auth.comptabiliserEchecMotDePasse(u);
            throw new ValidationMetier("ancien", "MOT_DE_PASSE_INCORRECT");
        }
        if (u.getTentativesEchec() > 0) {
            u.deverrouiller(); // remise à zéro du compteur, comme à une connexion réussie
        }
        PolitiqueMotDePasse.verifier(nouveau, u.getEmail()).ifPresent(code -> {
            throw new ValidationMetier("nouveau", code);
        });
        if (nouveau.equals(ancien)) {
            throw new ValidationMetier("nouveau", "IDENTIQUE_ANCIEN");
        }
        u.changerMotDePasse(encoder.encode(nouveau), clock.instant());
        repository.save(u);
        audit.enregistrer(AuditAction.UPDATE_UTILISATEUR, TypeRessource.UTILISATEUR, u.getId(), null, Map.of("champs", List.of("motDePasse")));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> noms(UUID cabinetId, Collection<UUID> ids) {
        Map<UUID, String> resultat = new HashMap<>();
        repository.findAllByCabinetIdAndIdIn(cabinetId, ids).forEach(u ->
                resultat.put(u.getId(), u.getNom() + (u.getPrenom() == null ? "" : " " + u.getPrenom())));
        return resultat;
    }
}
