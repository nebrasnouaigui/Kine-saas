package tn.kine.priseencharge.service;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;

/**
 * Lecture d'une PEC pour le module {@code facturation} (S6a) : l'UNIQUE point par lequel la facturation touche une PEC. Verrouille la ligne
 * ({@code FOR UPDATE}, ordre global des verrous : praticien, PEC, rendez-vous, encaissement, compteur) AVANT que l'ouverture d'un encaissement ne
 * prenne le rendez-vous : le contrôle de clé étrangère de l'insertion prendrait sinon un {@code KEY SHARE} sur la PEC dans l'ordre inverse de
 * {@code RendezVousService#changerStatut} (interblocage). Ne prend JAMAIS le verrou praticien. Aucun audit : l'appelant audite son cas d'usage.
 */
@Service
public class PecLecture {

    private final PriseEnChargeRepository pecs;

    public PecLecture(PriseEnChargeRepository pecs) {
        this.pecs = pecs;
    }

    /**
     * Verrouille la PEC du cabinet courant et renvoie son tarif CNAM par séance.
     *
     * @return le tarif CNAM, ou vide si la PEC n'en a pas (la part CNAM vaut alors 0 et l'encaissement avertit)
     * @throws RessourceIntrouvable 404 : PEC absente du cabinet courant
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<Millimes> verrouillerEtLireTarif(UUID pecId) {
        Long tarif = pecs.findByIdForUpdate(pecId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new).getTarifCnamMillimes();
        return tarif == null ? Optional.empty() : Optional.of(Millimes.de(tarif));
    }
}
