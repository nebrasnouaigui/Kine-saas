package tn.kine.utilisateur.domain;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/** Seule source de vérité de la matrice rôle -> permissions (ADR-005, hypothèse H11 non validée). */
public final class Permissions {

    private static final Map<Role, Set<Permission>> MATRICE = new EnumMap<>(Role.class);

    static {
        MATRICE.put(Role.KINE, EnumSet.allOf(Permission.class));
        MATRICE.put(Role.SECRETAIRE, EnumSet.of(
                Permission.PATIENT_LIRE, Permission.PATIENT_ECRIRE, Permission.CONSENTEMENT_ECRIRE,
                Permission.AGENDA_LIRE, Permission.AGENDA_ECRIRE,
                Permission.PRISE_EN_CHARGE_LIRE,
                Permission.ENCAISSER));
    }

    private Permissions() {}

    public static Set<Permission> pour(Role role) {
        return Set.copyOf(MATRICE.get(role));
    }
}
