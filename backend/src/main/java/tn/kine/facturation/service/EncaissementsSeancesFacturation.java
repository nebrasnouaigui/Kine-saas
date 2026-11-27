package tn.kine.facturation.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.TotalPaiement;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.rendezvous.service.EncaissementResume;
import tn.kine.rendezvous.service.EncaissementResume.Statut;
import tn.kine.rendezvous.service.EncaissementsSeances;

/**
 * Unique implémentation du port {@link EncaissementsSeances} (R9, D-120) : deux requêtes (créances OUVERTES des séances, puis totaux des paiements), toutes deux
 * filtrées par cabinet. Solde par {@link SoldeCalcul}, jamais stocké. Lecture seule, aucun audit (l'agenda audite sa propre lecture).
 */
@Component
class EncaissementsSeancesFacturation implements EncaissementsSeances {

    private final EncaissementRepository encaissements;
    private final PaiementPatientRepository paiements;

    EncaissementsSeancesFacturation(EncaissementRepository encaissements, PaiementPatientRepository paiements) {
        this.encaissements = encaissements;
        this.paiements = paiements;
    }

    @Override
    public Map<UUID, EncaissementResume> resumes(Collection<UUID> rendezVousIds) {
        if (rendezVousIds.isEmpty()) return Map.of();
        UUID cabinetId = TenantContext.courant();
        List<Encaissement> ouvertes = encaissements.findByRendezVousIdInAndCabinetIdAndStatut(rendezVousIds, cabinetId, StatutEncaissement.OUVERTE);
        if (ouvertes.isEmpty()) return Map.of();
        Map<UUID, Long> payes = new HashMap<>();
        Map<UUID, Long> annules = new HashMap<>();
        for (TotalPaiement t : paiements.totaux(ouvertes.stream().map(Encaissement::getId).toList(), cabinetId)) {
            (t.type() == TypePaiement.PAIEMENT ? payes : annules).put(t.encaissementId(), t.total());
        }
        Map<UUID, EncaissementResume> resultat = new HashMap<>();
        for (Encaissement e : ouvertes) {
            Millimes paiement = Millimes.de(payes.getOrDefault(e.getId(), 0L));
            Millimes annulation = Millimes.de(annules.getOrDefault(e.getId(), 0L));
            long solde = SoldeCalcul.solde(Millimes.de(e.getResteAChargeMillimes()), paiement, annulation).valeur();
            Statut statut = solde <= 0 ? Statut.SOLDE : SoldeCalcul.totalPaye(paiement, annulation).estPositif() ? Statut.PARTIEL : Statut.AUCUN;
            resultat.put(e.getRendezVousId(), new EncaissementResume(statut, Math.max(solde, 0)));
        }
        return resultat;
    }
}
