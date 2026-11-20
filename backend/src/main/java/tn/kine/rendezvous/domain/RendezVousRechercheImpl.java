package tn.kine.rendezvous.domain;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Implémentation du fragment {@link RendezVousRecherche} (API Criteria, aucune requête native). */
class RendezVousRechercheImpl implements RendezVousRecherche {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<RendezVous> parPeriode(UUID cabinetId, Instant debutInclus, Instant finExclue, UUID praticienId, UUID patientId,
                                       boolean inclureInactifs) {
        Objects.requireNonNull(cabinetId, "cabinetId");
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<RendezVous> q = cb.createQuery(RendezVous.class);
        Root<RendezVous> r = q.from(RendezVous.class);
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(r.get("cabinetId"), cabinetId));
        p.add(cb.greaterThanOrEqualTo(r.<Instant>get("debut"), debutInclus));
        p.add(cb.lessThan(r.<Instant>get("debut"), finExclue));
        if (praticienId != null) p.add(cb.equal(r.get("praticienId"), praticienId));
        if (patientId != null) p.add(cb.equal(r.get("patientId"), patientId));
        if (!inclureInactifs) p.add(r.get("statut").in(StatutRendezVous.ACTIFS));
        q.select(r).where(p.toArray(new Predicate[0])).orderBy(cb.asc(r.get("debut")), cb.asc(r.get("id")));
        return em.createQuery(q).getResultList();
    }
}
