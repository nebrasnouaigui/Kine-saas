package tn.kine.rendezvous.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.utilisateur.service.PraticienResolver;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Rendez-vous (S3) : liste d'une période, modification d'UN rendez-vous (début, durée, praticien) et changement de statut. Toutes les
 * lectures sont filtrées par cabinet (ADR-002). Chaque écriture est auditée dans la même transaction (échec fermé, ADR-006) sans nom
 * de patient. La série n'est JAMAIS modifiée par un déplacement ou un changement de durée. Le conflit est vérifié en Java sur
 * l'intervalle réel chez le praticien CIBLE ; la contrainte de la base reste l'arbitre en cas de course (409 CRENEAU_OCCUPE).
 */
@Service
public class RendezVousService {

    /** Période maximale d'une liste (jours entre {@code from} et {@code to}). */
    public static final int PERIODE_MAX_JOURS = 31;

    private final RendezVousRepository rendezVous;
    private final PraticienResolver resolver;
    private final Praticiens praticiens;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final VuesRendezVous vues;
    private final ControleAccord controleAccord;
    private final GardeStatutSeance garde;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public RendezVousService(RendezVousRepository rendezVous, PraticienResolver resolver, Praticiens praticiens, CabinetService cabinets, AuditService audit,
                             VuesRendezVous vues, ControleAccord controleAccord, GardeStatutSeance garde, PlatformTransactionManager transactions, Clock clock) {
        this.controleAccord = controleAccord;
        this.garde = garde;
        this.rendezVous = rendezVous;
        this.resolver = resolver;
        this.praticiens = praticiens;
        this.cabinets = cabinets;
        this.audit = audit;
        this.vues = vues;
        this.transactions = transactions;
        this.clock = clock;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage agenda sans utilisateur authentifié"));
    }

    // ---- liste ----

    /**
     * Rendez-vous dont le début est dans [from, to] (jours du cabinet, fuseau du cabinet), triés par début. {@code praticienId} nul : tous
     * les praticiens ; l'identifiant d'un autre cabinet donne une liste vide. Non {@code readOnly} : écrit LIST_RDV dans la même transaction.
     */
    @Transactional
    public List<RendezVousVue> lister(LocalDate from, LocalDate to, UUID praticienId, UUID patientId, boolean inclureInactifs) {
        if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > PERIODE_MAX_JOURS) {
            throw new ValidationMetier("to", "OUT_OF_RANGE");
        }
        UtilisateurCourant u = acteur();
        ZoneId fuseau = ZoneId.of(cabinets.parametres(u.cabinetId()).fuseau());
        List<RendezVous> trouves = rendezVous.parPeriode(u.cabinetId(), from.atStartOfDay(fuseau).toInstant(),
                to.plusDays(1).atStartOfDay(fuseau).toInstant(), praticienId, patientId, inclureInactifs);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("from", from.toString());
        details.put("to", to.toString());
        if (praticienId != null) details.put("praticienId", praticienId.toString());
        audit.enregistrer(AuditAction.LIST_RDV, TypeRessource.RENDEZ_VOUS, null, patientId, details);
        return vues.de(u.cabinetId(), trouves);
    }

    // ---- modification d'un rendez-vous ----

    public RendezVousVue modifier(UUID id, ModificationRendezVous m) {
        if (m.debut() == null && m.dureeMinutes() == null && m.praticienId() == null) {
            throw new ValidationMetier("corps", "REQUIRED");
        }
        if (m.dureeMinutes() != null) ReglesDuree.verifier(m.dureeMinutes(), ReglesDuree.CHAMP_PAR_DEFAUT);
        UtilisateurCourant u = acteur();
        AtomicReference<Occurrence> candidat = new AtomicReference<>();
        try {
            return new TransactionTemplate(transactions).execute(statut -> modifierEnTransaction(u, id, m, candidat));
        } catch (RuntimeException e) {
            if (Contraintes.perdantDeCourseSurCreneau(e) && candidat.get() != null) throw conflit(candidat.get()); // course : la base a tranché
            throw e;
        }
    }

    private RendezVousVue modifierEnTransaction(UtilisateurCourant u, UUID id, ModificationRendezVous m, AtomicReference<Occurrence> candidat) {
        RendezVous r = charger(u.cabinetId(), id, m.version());
        UUID praticien = m.praticienId() == null ? r.getPraticienId() : resolver.resoudre(u.cabinetId(), m.praticienId(), u.utilisateurId());
        Instant debut = m.debut() == null ? r.getDebut() : m.debut();
        Duration duree = m.dureeMinutes() == null ? Duration.between(r.getDebut(), r.getFin()) : Duration.ofMinutes(m.dureeMinutes());
        Instant fin = debut.plus(duree);

        boolean debutChange = !debut.equals(r.getDebut());
        boolean dureeChange = !fin.equals(debut.plus(Duration.between(r.getDebut(), r.getFin())));
        boolean praticienChange = !praticien.equals(r.getPraticienId());
        if (!debutChange && !dureeChange && !praticienChange) {
            return vues.de(u.cabinetId(), List.of(r)).get(0); // rien n'a changé : ni écriture, ni nouvelle version, ni audit
        }
        candidat.set(new Occurrence(debut, fin, true));
        if (r.getStatut().occupeLeCreneau()) verifierDisponibilite(u.cabinetId(), praticien, debut, fin, r.getId());

        Map<String, Object> details = new LinkedHashMap<>();
        if (debutChange) details.put("debut", Map.of("ancien", r.getDebut().toString(), "nouveau", debut.toString()));
        if (dureeChange) details.put("dureeMinutes", Map.of("ancien", r.dureeMinutes(), "nouveau", (int) duree.toMinutes()));
        if (praticienChange) details.put("praticienId", Map.of("ancien", r.getPraticienId().toString(), "nouveau", praticien.toString()));
        r.replanifier(debut, fin, praticien, clock.instant());
        rendezVous.saveAndFlush(r); // flush : une violation de la contrainte d'exclusion est vue ici
        audit.enregistrer(AuditAction.UPDATE_RDV, TypeRessource.RENDEZ_VOUS, r.getId(), r.getPatientId(), details);
        return vues.de(u.cabinetId(), List.of(r)).get(0);
    }

    // ---- statut ----

    /**
     * Change le statut. Un rendez-vous rattaché à une PEC qui entre en EFFECTUE ou en sort verrouille la PEC (port {@link ControleAccord}) APRÈS
     * le verrou praticien (ordre global : praticien, PEC, rendez-vous) ; entrer en EFFECTUE au-delà des séances autorisées exige
     * {@code confirmerHorsAccord} (sinon 409 HORS_ACCORD_CONFIRMATION_REQUISE, rien n'est écrit).
     */
    public RendezVousVue changerStatut(UUID id, StatutRendezVous nouveau, long version, boolean confirmerHorsAccord) {
        UtilisateurCourant u = acteur();
        AtomicReference<Occurrence> candidat = new AtomicReference<>();
        try {
            return new TransactionTemplate(transactions).execute(statut -> changerStatutEnTransaction(u, id, nouveau, version, confirmerHorsAccord, candidat));
        } catch (RuntimeException e) {
            if (Contraintes.perdantDeCourseSurCreneau(e) && candidat.get() != null) throw conflit(candidat.get());
            throw e;
        }
    }

    private RendezVousVue changerStatutEnTransaction(UtilisateurCourant u, UUID id, StatutRendezVous nouveau, long version, boolean confirmerHorsAccord,
                                                     AtomicReference<Occurrence> candidat) {
        RendezVous r = charger(u.cabinetId(), id, version);
        StatutRendezVous ancien = r.getStatut();
        if (ancien == nouveau) {
            return vues.de(u.cabinetId(), List.of(r)).get(0); // inchangé : ni écriture, ni audit
        }
        if (nouveau.occupeLeCreneau() && !ancien.occupeLeCreneau()) {
            // retour à un statut actif : le créneau a pu être repris entre-temps (ADR-022)
            candidat.set(new Occurrence(r.getDebut(), r.getFin(), true));
            verifierDisponibilite(u.cabinetId(), r.getPraticienId(), r.getDebut(), r.getFin(), r.getId());
        }
        boolean horsAccord = false;
        if (r.getPecId() != null && (ancien == StatutRendezVous.EFFECTUE || nouveau == StatutRendezVous.EFFECTUE)) {
            PlacesPec places = controleAccord.verrouillerEtLire(r.getPecId(), r.getPatientId()); // après le verrou praticien ci-dessus
            if (nouveau == StatutRendezVous.EFFECTUE) {
                Repartition.Resultat repartition = Repartition.repartir(places, 1);
                if (repartition.horsAccord() > 0) {
                    if (!confirmerHorsAccord) throw new ConflitAvecDetails("HORS_ACCORD_CONFIRMATION_REQUISE", Map.of("nbHorsAccord", repartition.horsAccord()));
                    horsAccord = true;
                }
            }
        }
        if (ancien == StatutRendezVous.EFFECTUE && nouveau != StatutRendezVous.EFFECTUE) {
            // sortie d'EFFECTUE : (3) la ligne rendez-vous FOR UPDATE, APRES le verrou PEC, PUIS (4) la garde de la créance (ordre global des verrous)
            rendezVous.findByIdForUpdate(id, u.cabinetId());
            garde.verifierQuitterEffectue(id);
        }
        r.changerStatut(nouveau, horsAccord, clock.instant());
        rendezVous.saveAndFlush(r);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("statut", Map.of("ancien", ancien.name(), "nouveau", nouveau.name()));
        if (horsAccord) details.put("horsAccord", true);
        audit.enregistrer(AuditAction.UPDATE_RDV, TypeRessource.RENDEZ_VOUS, r.getId(), r.getPatientId(), details);
        return vues.de(u.cabinetId(), List.of(r)).get(0);
    }

    // ---- rattachement à une PEC (S4-19) ----

    /**
     * Rattache ou détache UN rendez-vous, y compris après la séance (aucune comparaison entre la date du rendez-vous et celle de la PEC).
     * {@code pecId} nul détache (hors_accord remis à faux). Un rendez-vous déjà rattaché à une AUTRE PEC se détache d'abord
     * (409 RDV_DEJA_RATTACHE : jamais deux verrous de PEC). Un rendez-vous EFFECTUE dont le rattachement dépasse les séances autorisées exige
     * {@code confirmerHorsAccord}. Verrou PEC par le port, jamais de verrou praticien ici.
     */
    @Transactional
    public RendezVousVue rattacher(UUID id, UUID pecId, boolean confirmerHorsAccord, long version) {
        UtilisateurCourant u = acteur();
        RendezVous r = charger(u.cabinetId(), id, version);
        UUID ancienne = r.getPecId();
        if (pecId == null) {
            if (ancienne == null) return vues.de(u.cabinetId(), List.of(r)).get(0); // rien à détacher : ni écriture ni audit
            controleAccord.verrouillerEtLire(ancienne, r.getPatientId()); // verrou, PEC_VERROUILLEE
            garde.verifierDetacherDePec(id); // 409 SEANCE_FACTUREE : une séance d'une facture CNAM active ne se détache pas (S6b)
            r.detacher(clock.instant());
            rendezVous.saveAndFlush(r);
            auditerRattachement(r, ancienne, null, false);
            return vues.de(u.cabinetId(), List.of(r)).get(0);
        }
        if (pecId.equals(ancienne)) return vues.de(u.cabinetId(), List.of(r)).get(0); // déjà rattaché à cette PEC
        if (ancienne != null) throw new Conflit("RDV_DEJA_RATTACHE");
        PlacesPec places = controleAccord.verrouillerEtLire(pecId, r.getPatientId());
        boolean horsAccord = false;
        if (r.getStatut() == StatutRendezVous.EFFECTUE) {
            Repartition.Resultat repartition = Repartition.repartir(places, 1);
            if (repartition.horsAccord() > 0) {
                if (!confirmerHorsAccord) throw new ConflitAvecDetails("HORS_ACCORD_CONFIRMATION_REQUISE", Map.of("nbHorsAccord", repartition.horsAccord()));
                horsAccord = true;
            }
        }
        r.rattacher(pecId, horsAccord, clock.instant());
        rendezVous.saveAndFlush(r);
        auditerRattachement(r, null, pecId, horsAccord);
        return vues.de(u.cabinetId(), List.of(r)).get(0);
    }

    private void auditerRattachement(RendezVous r, UUID ancienne, UUID nouvelle, boolean horsAccord) {
        Map<String, Object> pec = new HashMap<>();
        pec.put("ancien", ancienne == null ? null : ancienne.toString());
        pec.put("nouveau", nouvelle == null ? null : nouvelle.toString());
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("pecId", pec);
        details.put("horsAccord", horsAccord);
        audit.enregistrer(AuditAction.UPDATE_RDV, TypeRessource.RENDEZ_VOUS, r.getId(), r.getPatientId(), details);
    }

    // ---- communs ----

    /** 404 si le rendez-vous n'existe pas dans le cabinet ; 409 VERSION_CONFLICT si la version est périmée. */
    private RendezVous charger(UUID cabinetId, UUID id, long version) {
        RendezVous r = rendezVous.findByIdAndCabinetId(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
        if (r.getVersion() == null || r.getVersion() != version) throw new Conflit("VERSION_CONFLICT");
        return r;
    }

    private void verifierDisponibilite(UUID cabinetId, UUID praticienId, Instant debut, Instant fin, UUID exclu) {
        praticiens.verrouiller(cabinetId, praticienId); // sérialise les écritures de créneaux du praticien (pas de deadlock, ADR-022)
        if (!rendezVous.findOverlappingExcludingId(cabinetId, praticienId, debut, fin, exclu).isEmpty()) {
            throw conflit(new Occurrence(debut, fin, true));
        }
    }

    private static ConflitAvecDetails conflit(Occurrence occurrence) {
        return new ConflitAvecDetails("CRENEAU_OCCUPE", Map.of("conflits", List.of(occurrence)));
    }
}
