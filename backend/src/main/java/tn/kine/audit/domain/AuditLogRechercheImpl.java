package tn.kine.audit.domain;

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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import tn.kine.audit.AuditAction;

/** Implémentation du fragment {@link AuditLogRecherche} (API Criteria, aucune requête native). */
class AuditLogRechercheImpl implements AuditLogRecherche {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Page<AuditLog> rechercher(UUID cabinetId, Instant depuis, Instant avant, UUID utilisateurId, UUID patientId, AuditAction action,
                                     int page, int size) {
        Objects.requireNonNull(cabinetId, "cabinetId");
        CriteriaBuilder cb = em.getCriteriaBuilder();

        CriteriaQuery<AuditLog> q = cb.createQuery(AuditLog.class);
        Root<AuditLog> r = q.from(AuditLog.class);
        q.select(r).where(filtres(cb, r, cabinetId, depuis, avant, utilisateurId, patientId, action))
                .orderBy(cb.desc(r.get("occurredAt")), cb.desc(r.get("id")));
        List<AuditLog> contenu = em.createQuery(q).setFirstResult(Math.multiplyExact(page, size)).setMaxResults(size).getResultList();

        CriteriaQuery<Long> c = cb.createQuery(Long.class);
        Root<AuditLog> rc = c.from(AuditLog.class);
        c.select(cb.count(rc)).where(filtres(cb, rc, cabinetId, depuis, avant, utilisateurId, patientId, action));
        long total = em.createQuery(c).getSingleResult();

        return new PageImpl<>(contenu, PageRequest.of(page, size), total);
    }

    private static Predicate[] filtres(CriteriaBuilder cb, Root<AuditLog> r, UUID cabinetId, Instant depuis, Instant avant,
                                       UUID utilisateurId, UUID patientId, AuditAction action) {
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(r.get("cabinetId"), cabinetId));
        if (depuis != null) p.add(cb.greaterThanOrEqualTo(r.get("occurredAt"), depuis));
        if (avant != null) p.add(cb.lessThan(r.get("occurredAt"), avant));
        if (utilisateurId != null) p.add(cb.equal(r.get("utilisateurId"), utilisateurId));
        if (patientId != null) p.add(cb.equal(r.get("patientId"), patientId));
        if (action != null) p.add(cb.equal(r.get("action"), action));
        return p.toArray(new Predicate[0]);
    }
}
