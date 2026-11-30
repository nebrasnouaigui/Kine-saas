package tn.kine.facturation.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.numerotation.FormatNumeroDocument;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;

/**
 * Port de LECTURE de la facturation pour la déclaration (S7a, ADR-031 point 8) : l'UNIQUE point par lequel le module {@code declaration} lit une facture. Il n'écrit
 * rien et ne prend aucun verrou (le verrou des PEC est pris par {@code PecPourDeclaration}, dans l'ordre global). Aucun audit : l'appelant audite son cas d'usage. Toute
 * lecture est filtrée par cabinet ({@code @TenantId} et paramètre) : une facture d'un autre cabinet est absente, comme une facture inconnue.
 */
@Service
public class FacturesPourDeclaration {

    /**
     * Ce que la déclaration lit d'une facture (jamais d'identité hors le nom copié sur la facture). {@code pecId} est nul pour une facture hors CNAM. {@code toString()}
     * ne révèle ni nom ni montant.
     */
    public record FactureDeclarable(UUID id, UUID pecId, boolean avoir, boolean annulee, boolean essai, String numeroAffiche, int annee, int numero, LocalDate dateEmission,
                                    String clientNom, String pecCode, int nbSeances, LocalDate datePremiereSeance, LocalDate dateDerniereSeance, long totalTtcMillimes,
                                    long totalHtMillimes, long totalTvaMillimes) {
        @Override public String toString() { return "FactureDeclarable[" + id + "]"; }
    }

    private final FactureRepository factures;
    private final FacturePecService facturesPec;
    private final MemoireSeancesService memoires;

    public FacturesPourDeclaration(FactureRepository factures, FacturePecService facturesPec, MemoireSeancesService memoires) {
        this.factures = factures;
        this.facturesPec = facturesPec;
        this.memoires = memoires;
    }

    /**
     * Les factures à IMPRIMER, dans l'ordre des identifiants reçus (S7a T6) : les mêmes données que la lecture individuelle d'une facture CNAM, par un nombre constant de lectures ;
     * UNE ligne d'audit READ_FACTURE par facture (avec le patient), dans la transaction de l'appelant. La permission du document (FACTURE_PEC_GERER) est exigée par la route.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<VuesFacturePec.FacturePecVue> facturesImprimables(List<UUID> ids) {
        return facturesPec.lireLot(ids);
    }

    /**
     * Les mémoires de séances à IMPRIMER (un par PEC), dans l'ordre des identifiants reçus : mêmes données que la lecture individuelle, nombre constant de lectures ; UNE ligne
     * d'audit READ_MEMOIRE_SEANCES par PEC (avec le patient). La permission du document (MEMOIRE_SEANCES_LIRE) est exigée par la route.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<VuesFacturePec.MemoireVue> memoiresImprimables(List<UUID> pecIds) {
        return memoires.lireLot(pecIds);
    }

    /** Les factures du cabinet qu'on peut proposer (voir {@code FactureRepository.PROPOSABLE}), par année puis numéro. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<FactureDeclarable> proposables() {
        return factures.proposables(TenantContext.courant()).stream().map(FacturesPourDeclaration::vue).toList();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public long compterProposables() {
        return factures.compterProposables(TenantContext.courant());
    }

    /** Les proposables dont la dernière séance est STRICTEMENT avant {@code limite}. */
    @Transactional(propagation = Propagation.MANDATORY)
    public long compterProposablesAvant(LocalDate limite) {
        return factures.compterProposablesAvant(TenantContext.courant(), limite);
    }

    /** Les factures CNAM émises ignorées parce qu'elles sont d'essai. */
    @Transactional(propagation = Propagation.MANDATORY)
    public long compterEssaiIgnorees() {
        return factures.compterEssaiIgnorees(TenantContext.courant());
    }

    /** Les factures (ou avoirs) de ces identifiants dans le cabinet courant ; un identifiant inconnu ou d'un autre cabinet est simplement absent du résultat. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<FactureDeclarable> lire(Collection<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return factures.findByCabinetIdAndIdIn(TenantContext.courant(), ids).stream().map(FacturesPourDeclaration::vue).toList();
    }

    /**
     * Les PEC distinctes de ces factures dans le cabinet courant, par PROJECTION (aucune entité de facture n'est chargée) : l'appelant verrouille ces PEC, PUIS relit les factures
     * avec {@link #lire} pour voir leur état validé (une facture annulée par un avoir concurrent). Une facture inconnue, d'un autre cabinet ou hors CNAM n'y figure pas.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<UUID> pecIdsDe(Collection<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        return factures.findPecIds(ids, TenantContext.courant());
    }

    static FactureDeclarable vue(Facture f) {
        return new FactureDeclarable(f.getId(), f.getPecId(), f.getType() == TypeFacture.AVOIR, f.getStatut() == StatutFacture.ANNULEE, f.isEssai(),
                FormatNumeroDocument.facture(f.getAnnee(), f.getNumero(), f.isEssai()), f.getAnnee(), f.getNumero(), f.getDateEmission(), f.getClientNom(), f.getPecCode(),
                f.getNbSeances() == null ? 0 : f.getNbSeances(), f.getDatePremiereSeance(), f.getDateDerniereSeance(), f.getTotalTtcMillimes(), f.getTotalHtMillimes(),
                f.getTotalTvaMillimes());
    }
}
