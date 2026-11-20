package tn.kine.patient.domain;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** Implémentation du fragment {@link PatientRecherche} (API Criteria, aucune requête native). */
class PatientRechercheImpl implements PatientRecherche {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Page<Patient> rechercher(UUID cabinetId, List<String> mots, Collection<String> pieceBidx, String affiliationBidx, int page, int size) {
        Objects.requireNonNull(cabinetId, "cabinetId");
        CriteriaBuilder cb = em.getCriteriaBuilder();

        CriteriaQuery<Patient> q = cb.createQuery(Patient.class);
        Root<Patient> r = q.from(Patient.class);
        q.select(r).where(filtres(cb, r, cabinetId, mots, pieceBidx, affiliationBidx))
                .orderBy(cb.asc(cb.lower(r.get("nom"))), cb.asc(cb.lower(r.get("prenom"))), cb.asc(r.get("id")));
        List<Patient> contenu = em.createQuery(q).setFirstResult(Math.multiplyExact(page, size)).setMaxResults(size).getResultList();

        CriteriaQuery<Long> c = cb.createQuery(Long.class);
        Root<Patient> rc = c.from(Patient.class);
        c.select(cb.count(rc)).where(filtres(cb, rc, cabinetId, mots, pieceBidx, affiliationBidx));
        long total = em.createQuery(c).getSingleResult();

        return new PageImpl<>(contenu, PageRequest.of(page, size), total);
    }

    private static Predicate[] filtres(CriteriaBuilder cb, Root<Patient> r, UUID cabinetId, List<String> mots, Collection<String> pieceBidx,
                                       String affiliationBidx) {
        List<Predicate> p = new ArrayList<>();
        p.add(cb.equal(r.get("cabinetId"), cabinetId));
        p.add(cb.isNull(r.get("archiveLe")));
        for (String mot : mots) {
            p.add(cb.like(r.get("recherche"), "%" + echapper(mot) + "%", '\\'));
        }
        if (pieceBidx != null && !pieceBidx.isEmpty()) p.add(r.get("pieceBidx").in(pieceBidx));
        if (affiliationBidx != null) p.add(cb.equal(r.get("affiliationBidx"), affiliationBidx));
        return p.toArray(new Predicate[0]);
    }

    /** Jokers de LIKE échappés (même règle que NormalisationRecherche.echapperLike, sans dépendre de la couche service). */
    private static String echapper(String mot) {
        return mot.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
