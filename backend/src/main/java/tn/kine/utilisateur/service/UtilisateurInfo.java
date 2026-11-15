package tn.kine.utilisateur.service;

import java.time.Instant;
import java.util.UUID;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;

/** Vue publique d'un compte (jamais le haché du mot de passe). */
public record UtilisateurInfo(UUID id, UUID cabinetId, String email, String nom, String prenom, Role role, boolean actif,
                              Instant verrouilleJusqua, Instant derniereConnexion) {

    @Override public String toString() { return "UtilisateurInfo[" + id + "]"; }

    static UtilisateurInfo de(Utilisateur u) {
        return new UtilisateurInfo(u.getId(), u.getCabinetId(), u.getEmail(), u.getNom(), u.getPrenom(), u.getRole(), u.isActif(),
                u.getVerrouilleJusquA(), u.getDerniereConnexion());
    }
}
