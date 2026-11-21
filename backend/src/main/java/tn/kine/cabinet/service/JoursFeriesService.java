package tn.kine.cabinet.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.domain.JourFerie;
import tn.kine.cabinet.domain.JourFerieRepository;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;

/**
 * Jours fériés du cabinet (S3b, ADR-027). Saisie manuelle, aucun jour préchargé. Création et suppression sont auditées DANS la transaction
 * (échec d'audit = échec de l'opération) avec {@code details = {jour, libelle}} : ni patient ni donnée de santé. Aucun effet sur les séries ni
 * les rendez-vous existants. Un jour férié d'un autre cabinet est introuvable (404, identique à un identifiant inexistant).
 */
@Service
public class JoursFeriesService {

    static final String CONFLIT_EXISTE = "JOUR_FERIE_DEJA_EXISTANT";

    private final JourFerieRepository repository;
    private final AuditService audit;
    private final Clock clock;

    public JoursFeriesService(JourFerieRepository repository, AuditService audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("jours fériés sans utilisateur authentifié"));
    }

    /** Jours fériés du cabinet de la session entre deux dates (bornes incluses), par ordre de date. Non audité. */
    @Transactional(readOnly = true)
    public List<JourFerieVue> lister(LocalDate from, LocalDate to) {
        ReglesJourFerie.verifierPeriode(from, to);
        return repository.findByCabinetIdAndJourBetweenOrderByJourAsc(TenantContext.courant(), from, to).stream().map(JoursFeriesService::vue).toList();
    }

    /**
     * Libellé par jour, pour la génération des séries (module rendez-vous) : UNE requête bornée, sans verrou. Le cabinet est un paramètre
     * explicite (en plus du filtre de tenant).
     */
    @Transactional(readOnly = true)
    public Map<LocalDate, String> libellesParJour(UUID cabinetId, LocalDate de, LocalDate a) {
        Map<LocalDate, String> resultat = new LinkedHashMap<>();
        for (JourFerie j : repository.findByCabinetIdAndJourBetweenOrderByJourAsc(cabinetId, de, a)) resultat.put(j.getJour(), j.getLibelle());
        return resultat;
    }

    /** Un seul jour férié par date et par cabinet : contrôle préalable, puis la contrainte unique arbitre les créations simultanées. */
    @Transactional
    public JourFerieVue creer(LocalDate jour, String libelle) {
        UtilisateurCourant u = acteur();
        ReglesJourFerie.verifierJour(jour);
        String normalise = ReglesJourFerie.normaliserLibelle(libelle);
        if (repository.existsByCabinetIdAndJour(u.cabinetId(), jour)) throw new Conflit(CONFLIT_EXISTE);
        JourFerie cree = repository.saveAndFlush(new JourFerie(jour, normalise, u.utilisateurId(), clock.instant()));
        audit.enregistrer(AuditAction.CREATE_JOUR_FERIE, TypeRessource.JOUR_FERIE, cree.getId(), null, details(cree));
        return vue(cree);
    }

    /** Suppression physique et auditée. Aucun effet sur les séries ni les rendez-vous déjà créés. */
    @Transactional
    public void supprimer(UUID id) {
        UtilisateurCourant u = acteur();
        JourFerie existant = repository.findByIdAndCabinetId(id, u.cabinetId()).orElseThrow(RessourceIntrouvable::new);
        Map<String, Object> details = details(existant);
        repository.delete(existant);
        audit.enregistrer(AuditAction.DELETE_JOUR_FERIE, TypeRessource.JOUR_FERIE, id, null, details);
    }

    private static Map<String, Object> details(JourFerie j) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("jour", j.getJour().toString());
        details.put("libelle", j.getLibelle());
        return details;
    }

    private static JourFerieVue vue(JourFerie j) {
        return new JourFerieVue(j.getId(), j.getJour(), j.getLibelle());
    }
}
