package tn.kine.priseencharge.domain;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** Implémentation du fragment {@link PriseEnChargeRecherche} (API Criteria, aucune requête native). */
class PriseEnChargeRechercheImpl implements PriseEnChargeRecherche {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Page<PriseEnCharge> rechercher(UUID cabinetId, UUID patientId, StatutCycle cycle, int page, int size) {
        Objects.requireNonNull(cabinetId, "cabinetId");
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<PriseEnCharge> q = cb.createQuery(PriseEnCharge.class);
        Root<PriseEnCharge> r = q.from(PriseEnCharge.class);
        q.select(r).where(filtres(cb, r, cabinetId, patientId, cycle)).orderBy(cb.desc(r.get("createdAt")), cb.asc(r.get("id")));
        List<PriseEnCharge> contenu = em.createQuery(q).setFirstResult(Math.multiplyExact(page, size)).setMaxResults(size).getResultList();

        CriteriaQuery<Long> c = cb.createQuery(Long.class);
        Root<PriseEnCharge> rc = c.from(PriseEnCharge.class);
        c.select(cb.count(rc)).where(filtres(cb, rc, cabinetId, patientId, cycle));
        return new PageImpl<>(contenu, PageRequest.of(page, size), em.createQuery(c).getSingleResult());
    }

    private static Predicate[] filtres(CriteriaBuilder cb, Root<PriseEnCharge> r, UUID cabinetId, UUID patientId, StatutCycle cycle) {
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(r.get("cabinetId"), cabinetId));
        if (patientId != null) p.add(cb.equal(r.get("patientId"), patientId));
        if (cycle != null) p.add(cb.equal(r.get("statutCycle"), cycle));
        return p.toArray(new Predicate[0]);
    }
}
