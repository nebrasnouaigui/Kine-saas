package tn.kine.facturation.service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.TotalPaiement;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.rendezvous.service.GardeStatutSeance;

/**
 * Unique implémentation du port {@link GardeStatutSeance} (R9, S6a T8). Appelée par la sortie du statut EFFECTUE, APRÈS les verrous de la PEC et du rendez-vous :
 * prend le verrou de la créance ({@code FOR UPDATE}, premier accès : projection de l'identifiant d'abord, jamais d'entité périmée), puis refuse si un paiement non
 * annulé existe (409 SEANCE_ENCAISSEE) ou si une facture active existe (409 SEANCE_FACTUREE), sinon ABANDONNE la créance dans la même transaction (audit
 * UPDATE_ENCAISSEMENT, operation ABANDON). Un refus annule toute la transaction : rien n'est écrit.
 */
@Service
public class GardeStatutSeanceFacturation implements GardeStatutSeance {

    private final EncaissementRepository encaissements;
    private final PaiementPatientRepository paiements;
    private final FactureRepository factures;
    private final AuditService audit;
    private final Clock clock;

    GardeStatutSeanceFacturation(EncaissementRepository encaissements, PaiementPatientRepository paiements, FactureRepository factures, AuditService audit, Clock clock) {
        this.encaissements = encaissements;
        this.paiements = paiements;
        this.factures = factures;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void verifierQuitterEffectue(UUID rendezVousId) {
        UUID cabinetId = TenantContext.courant();
        Optional<UUID> id = encaissements.findIdByRendezVous(rendezVousId, cabinetId);
        if (id.isEmpty()) return; // séance sans créance : aucune garde
        Encaissement e = encaissements.findByIdForUpdate(id.get(), cabinetId).orElseThrow(RessourceIntrouvable::new); // (4)
        if (e.getStatut() != StatutEncaissement.OUVERTE) return; // déjà abandonnée
        long net = 0;
        for (TotalPaiement t : paiements.totaux(List.of(e.getId()), cabinetId)) net += t.type() == TypePaiement.PAIEMENT ? t.total() : -t.total();
        if (net > 0) throw new Conflit("SEANCE_ENCAISSEE");
        if (factures.findActive(e.getId(), cabinetId).isPresent()) throw new Conflit("SEANCE_FACTUREE");
        e.abandonner(clock.instant());
        encaissements.saveAndFlush(e);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "ABANDON");
        details.put("rendezVousId", rendezVousId.toString());
        audit.enregistrer(AuditAction.UPDATE_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, e.getId(), e.getPatientId(), details);
    }
}
