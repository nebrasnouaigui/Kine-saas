package tn.kine.commun.securite;

import java.util.UUID;

/** Vue minimale du principal authentifié, indépendante des modules métier. */
public interface UtilisateurCourant {
    UUID utilisateurId();

    UUID cabinetId();

    boolean doitChangerMotDePasse();
}
