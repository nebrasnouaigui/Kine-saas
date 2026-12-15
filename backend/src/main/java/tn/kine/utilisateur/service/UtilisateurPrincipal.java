package tn.kine.utilisateur.service;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Permissions;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;

/**
 * Principal stocké en session : porte le cabinet et les permissions (chargées une fois au login, ADR-005).
 * Ne contient ni mot de passe ni haché. Son nom d'utilisateur est l'identifiant technique, pas l'e-mail.
 */
public final class UtilisateurPrincipal implements UserDetails, UtilisateurCourant, Serializable {

    @Serial private static final long serialVersionUID = 1L;

    private final UUID id;
    private final UUID cabinetId;
    private final String email;
    private final String nom;
    private final String prenom;
    private final Role role;
    private final boolean doitChangerMdp;
    private final Set<Permission> permissions;

    public UtilisateurPrincipal(UUID id, UUID cabinetId, String email, String nom, String prenom, Role role,
                                boolean doitChangerMdp, Set<Permission> permissions) {
        this.id = id;
        this.cabinetId = cabinetId;
        this.email = email;
        this.nom = nom;
        this.prenom = prenom;
        this.role = role;
        this.doitChangerMdp = doitChangerMdp;
        this.permissions = Set.copyOf(permissions);
    }

    static UtilisateurPrincipal depuis(Utilisateur u) {
        return new UtilisateurPrincipal(u.getId(), u.getCabinetId(), u.getEmail(), u.getNom(), u.getPrenom(), u.getRole(),
                u.isDoitChangerMdp(), Permissions.pour(u.getRole()));
    }

    public UtilisateurPrincipal motDePasseChange() {
        return new UtilisateurPrincipal(id, cabinetId, email, nom, prenom, role, false, permissions);
    }

    @Override public UUID utilisateurId() { return id; }
    @Override public UUID cabinetId() { return cabinetId; }
    @Override public boolean doitChangerMotDePasse() { return doitChangerMdp; }

    public String email() { return email; }
    public String nom() { return nom; }
    public String prenom() { return prenom; }
    public Role role() { return role; }
    public Set<Permission> permissions() { return permissions; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return permissions.stream().map(p -> (GrantedAuthority) new SimpleGrantedAuthority(p.name())).toList();
    }

    @Override public String getPassword() { return null; }
    @Override public String getUsername() { return id.toString(); }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }

    @Override public String toString() { return "UtilisateurPrincipal[" + id + "]"; } // jamais d'e-mail dans les logs
    @Override public boolean equals(Object o) { return o instanceof UtilisateurPrincipal p && p.id.equals(id); }
    @Override public int hashCode() { return id.hashCode(); }

    List<String> nomsPermissions() { return permissions.stream().map(Enum::name).sorted().toList(); }
}
