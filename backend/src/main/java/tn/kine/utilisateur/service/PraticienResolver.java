package tn.kine.utilisateur.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;

/**
 * Résolution du praticien d'une série ou d'un rendez-vous (ADR-020 point 4). Public : réutilisé par S4 pour le responsable de PEC.
 * Les erreurs sont des 400 sur le champ {@code praticienId} (l'identifiant est dans le corps, pas dans l'URL).
 */
@Component
public class PraticienResolver {

    public static final String CHAMP = "praticienId";

    private final Praticiens praticiens;

    public PraticienResolver(Praticiens praticiens) {
        this.praticiens = praticiens;
    }

    /**
     * @param fourni identifiant demandé, ou nul
     * @param acteurId utilisateur qui agit (retenu s'il est un KINE actif quand le cabinet en a plusieurs)
     * @return l'identifiant du praticien retenu
     * @throws ValidationMetier PRATICIEN_INVALIDE (id fourni qui n'est pas un KINE actif du cabinet, ou aucun KINE actif) ou REQUIRED
     *                          (plusieurs KINE actifs, aucun id et l'acteur n'est pas un KINE actif)
     */
    public UUID resoudre(UUID cabinetId, UUID fourni, UUID acteurId) {
        return resoudre(cabinetId, fourni, acteurId, CHAMP);
    }

    /** Idem, avec le nom du champ d'erreur du corps de requête (S4 : {@code responsableId} pour le responsable d'une PEC). */
    public UUID resoudre(UUID cabinetId, UUID fourni, UUID acteurId, String champ) {
        List<PraticienResume> actifs = praticiens.actifs(cabinetId);
        if (fourni != null) {
            if (actifs.stream().noneMatch(p -> p.id().equals(fourni))) throw new ValidationMetier(champ, "PRATICIEN_INVALIDE");
            return fourni;
        }
        if (actifs.isEmpty()) throw new ValidationMetier(champ, "PRATICIEN_INVALIDE");
        if (actifs.size() == 1) return actifs.get(0).id();
        if (actifs.stream().anyMatch(p -> p.id().equals(acteurId))) return acteurId;
        throw new ValidationMetier(champ, "REQUIRED");
    }
}
