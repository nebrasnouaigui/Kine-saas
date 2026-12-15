package tn.kine.priseencharge.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;

/**
 * Port de LECTURE de la PEC pour le module {@code declaration} (S7a, ADR-031 points 4 et 8) : l'UNIQUE point par lequel la déclaration touche une PEC (règle ArchUnit : aucune
 * autre classe ne l'utilise). La PEC ne connaît pas la déclaration. Le bureau d'une facture est celui de sa PEC, lu ICI à chaque lecture (jamais copié sur le lien). Aucun audit,
 * aucune donnée d'assuré (ni affiliation ni nom de l'assuré). Filtré par cabinet : une PEC d'un autre cabinet est absente.
 */
@Service
public class PecPourDeclaration {

    /** Ce que la déclaration lit d'une PEC : bureau, code affichable et fréquence prescrite (nulle si non renseignée). {@code toString()} ne révèle rien. */
    public record PecDeclaration(UUID id, String bureauCnam, String code, Integer frequenceParSemaine) {
        @Override public String toString() { return "PecDeclaration[" + id + "]"; }
    }

    private final PriseEnChargeRepository pecs;

    public PecPourDeclaration(PriseEnChargeRepository pecs) {
        this.pecs = pecs;
    }

    /**
     * Verrouille ces PEC du cabinet courant ({@code FOR UPDATE}), TRIÉES par identifiant : DEUXIÈME verrou de l'ordre global (praticien, PEC, rendez-vous, encaissement,
     * déclaration, compteur). Le verrou de la PEC est LE point de sérialisation de l'ajout d'une facture et de son avoir : l'un gagne, l'autre voit l'état validé. Ne prend
     * JAMAIS le verrou praticien. Aucun audit ; l'appelant audite son cas d'usage.
     *
     * @throws RessourceIntrouvable 404 : une PEC absente du cabinet courant
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouiller(Collection<UUID> pecIds) {
        UUID cabinetId = TenantContext.courant();
        for (UUID id : new TreeSet<>(pecIds)) pecs.findByIdForUpdate(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
    }

    /** Les PEC de ces identifiants dans le cabinet courant, SANS verrou ; une PEC inconnue ou d'un autre cabinet est absente de la carte. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<UUID, PecDeclaration> lire(Collection<UUID> pecIds) {
        Map<UUID, PecDeclaration> resultat = new HashMap<>();
        if (pecIds.isEmpty()) return resultat;
        for (PriseEnCharge p : pecs.findByCabinetIdAndIdIn(TenantContext.courant(), pecIds)) {
            resultat.put(p.getId(), new PecDeclaration(p.getId(), p.getBureauCnam().strip(), CodePec.formater(p.getBureauCnam(), p.getAnnee(), p.getNumeroOrdre()),
                    p.getFrequenceParSemaine() == null ? null : p.getFrequenceParSemaine().intValue()));
        }
        return resultat;
    }

    /**
     * Dépose ces PEC (CONFIRMEE vers DEPOSEE), TOUT OU RIEN : chaque PEC est relue sous son verrou (déjà pris par {@link #verrouiller} dans la même transaction, triées), et si UNE
     * SEULE n'est pas déposable ({@code ReglesPec.deposable}) AUCUNE n'est écrite et la liste des PEC refusées est rendue (vide = tout est déposé). La même transaction que la
     * déclaration : si la suite échoue, les PEC sont annulées avec elle. Aucun audit : l'appelant audite la transition. Seul {@code TransitionsDeclarationService} l'appelle
     * (règle ArchUnit).
     *
     * @return les PEC non déposables, triées ; vide si toutes ont été déposées
     * @throws RessourceIntrouvable 404 : une PEC absente du cabinet courant
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<UUID> marquerDeposees(Collection<UUID> pecIds, Instant maintenant) {
        UUID cabinetId = TenantContext.courant();
        List<PriseEnCharge> lues = new ArrayList<>();
        List<UUID> refusees = new ArrayList<>();
        for (UUID id : new TreeSet<>(pecIds)) {
            PriseEnCharge p = pecs.findByIdForUpdate(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
            lues.add(p);
            if (!ReglesPec.deposable(p.getStatutCycle())) refusees.add(id);
        }
        if (!refusees.isEmpty()) return refusees;
        for (PriseEnCharge p : lues) {
            p.deposer(maintenant);
            pecs.saveAndFlush(p);
        }
        return List.of();
    }
}
