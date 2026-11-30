package tn.kine.priseencharge.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;

/**
 * Lecture d'une PEC pour le module {@code facturation} (S6a) : l'UNIQUE point par lequel la facturation touche une PEC. Verrouille la ligne
 * ({@code FOR UPDATE}, ordre global des verrous : praticien, PEC, rendez-vous, encaissement, compteur) AVANT que l'ouverture d'un encaissement ne
 * prenne le rendez-vous : le contrôle de clé étrangère de l'insertion prendrait sinon un {@code KEY SHARE} sur la PEC dans l'ordre inverse de
 * {@code RendezVousService#changerStatut} (interblocage). Ne prend JAMAIS le verrou praticien. Aucun audit : l'appelant audite son cas d'usage.
 */
@Service
public class PecLecture {

    /** Cycle de la PEC vu par la facturation (aucune énumération de {@code domain} n'est exposée). */
    public enum CyclePec { BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE }

    /** Accord de la PEC vu par la facturation. */
    public enum AccordPec { EN_ATTENTE, ACCORDEE, REDUITE, REFUSEE }

    /** Compteurs utiles à la facturation : séances faites (hors accord exclues), planifiées, restantes (nul tant que l'accord est EN_ATTENTE). */
    public record CompteursPec(int faites, int planifiees, Integer restantes) {}

    /**
     * Ce que la facturation lit d'une PEC (S6b) : jamais d'affiliation ni de nom d'assuré. {@code autorisees} vaut 0 tant que l'accord est EN_ATTENTE ou REFUSEE.
     * {@code toString()} ne révèle rien.
     */
    public record PecPourFacturation(UUID id, UUID patientId, UUID responsableId, String code, CyclePec cycle, AccordPec accord, int autorisees,
                                     Optional<Millimes> tarifCnam, Integer frequenceParSemaine, CompteursPec compteurs) {
        @Override public String toString() { return "PecPourFacturation[" + id + "]"; }
    }

    /** Ce que le mémoire de séances lit d'une PEC (S7a, lot) : jamais d'affiliation ni de nom d'assuré. {@code toString()} ne révèle rien. */
    public record PecPourMemoire(UUID id, UUID patientId, UUID responsableId, String code, Integer frequenceParSemaine) {
        @Override public String toString() { return "PecPourMemoire[" + id + "]"; }
    }

    private final PriseEnChargeRepository pecs;
    private final CompteursPecService compteurs;

    public PecLecture(PriseEnChargeRepository pecs, CompteursPecService compteurs) {
        this.pecs = pecs;
        this.compteurs = compteurs;
    }

    /**
     * Lit la PEC du cabinet courant pour la facturation (aperçu, mémoire de séances), SANS verrou : lecture seule, l'appelant audite son cas d'usage.
     *
     * @throws RessourceIntrouvable 404 : PEC absente du cabinet courant (identique à un identifiant inconnu)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PecPourFacturation lireFacturation(UUID pecId) {
        UUID cabinetId = TenantContext.courant();
        return pourFacturation(cabinetId, pecs.findByIdAndCabinetId(pecId, cabinetId).orElseThrow(RessourceIntrouvable::new));
    }

    /**
     * Lit PLUSIEURS PEC du cabinet courant pour les mémoires de séances en lot (UNE requête, SANS verrou, sans les compteurs) : patient, responsable, code, fréquence prescrite.
     *
     * @throws RessourceIntrouvable 404 : une PEC absente du cabinet courant (identique à un identifiant inconnu)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public java.util.Map<UUID, PecPourMemoire> lirePourMemoires(java.util.Collection<UUID> pecIds) {
        java.util.Map<UUID, PecPourMemoire> resultat = new java.util.HashMap<>();
        if (pecIds.isEmpty()) return resultat;
        for (PriseEnCharge p : pecs.findByCabinetIdAndIdIn(TenantContext.courant(), pecIds)) {
            resultat.put(p.getId(), new PecPourMemoire(p.getId(), p.getPatientId(), p.getResponsableId(), CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()),
                    p.getFrequenceParSemaine() == null ? null : p.getFrequenceParSemaine().intValue()));
        }
        if (resultat.size() != new java.util.HashSet<>(pecIds).size()) throw new RessourceIntrouvable();
        return resultat;
    }

    /**
     * Verrouille la PEC du cabinet courant ({@code FOR UPDATE}, ordre global des verrous : la PEC, puis le compteur de numérotation) et la lit pour la
     * génération ou l'avoir d'une facture CNAM : les compteurs sont lus APRÈS le verrou, donc cohérents avec l'état que la transaction validera.
     *
     * @throws RessourceIntrouvable 404 : PEC absente du cabinet courant (identique à un identifiant inconnu)
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public PecPourFacturation verrouillerEtLireFacturation(UUID pecId) {
        UUID cabinetId = TenantContext.courant();
        return pourFacturation(cabinetId, pecs.findByIdForUpdate(pecId, cabinetId).orElseThrow(RessourceIntrouvable::new));
    }

    private PecPourFacturation pourFacturation(UUID cabinetId, PriseEnCharge p) {
        Compteurs c = compteurs.de(cabinetId, List.of(p)).get(p.getId()).compteurs();
        Optional<Millimes> tarif = p.getTarifCnamMillimes() == null ? Optional.empty() : Optional.of(Millimes.de(p.getTarifCnamMillimes()));
        Integer frequence = p.getFrequenceParSemaine() == null ? null : p.getFrequenceParSemaine().intValue();
        return new PecPourFacturation(p.getId(), p.getPatientId(), p.getResponsableId(), CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()),
                CyclePec.valueOf(p.getStatutCycle().name()), AccordPec.valueOf(p.getStatutAccord().name()), c.autorisees(), tarif, frequence,
                new CompteursPec(c.faites(), c.planifiees(), c.restantes()));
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
