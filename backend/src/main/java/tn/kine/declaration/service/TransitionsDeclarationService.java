package tn.kine.declaration.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.numerotation.Numerotation;
import tn.kine.commun.numerotation.PorteeNumerotation;
import tn.kine.commun.numerotation.TypeNumero;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationFacture;
import tn.kine.declaration.domain.DeclarationFactureRepository;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.declaration.domain.StatutDeclaration;
import tn.kine.declaration.service.ReglesDeclaration.FenetreDepot;
import tn.kine.declaration.service.VuesDeclaration.DeclarationVue;
import tn.kine.facturation.service.FacturesPourDeclaration;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;
import tn.kine.priseencharge.service.PecPourDeclaration;
import tn.kine.priseencharge.service.PecPourDeclaration.PecDeclaration;

/**
 * Les gestes qui font changer une déclaration de statut (S7a lot 2, ADR-031 points 6 et 9, ADR-032) : CONFIRMER (T4), DÉPOSER et TERMINER (T5). Chaque geste prend le verrou de la
 * déclaration, RELIT le statut sous ce verrou (le second de deux gestes simultanés voit l'état validé par le premier) et écrit l'audit TRANSITION_DECLARATION dans la même
 * transaction (échec fermé, donc jamais {@code readOnly}). Un refus n'écrit rien, n'audite rien et ne consomme aucun numéro. 404 uniforme hors cabinet. La table des transitions
 * est {@link ReglesDeclaration} (aucun {@code if} de statut ici).
 *
 * <p>ORDRE DES VERROUX (ordre global : praticien, PEC triées, rendez-vous, encaissement, DÉCLARATION, compteur ; jamais praticien, rendez-vous ni encaissement ici) :
 * confirmer = déclaration puis compteur ; déposer = PEC triées PUIS déclaration (les PEC liées d'une déclaration CONFIRMEE sont immuables : elles se lisent sans verrou, avant
 * de prendre les verrous) ; terminer = déclaration seule.
 */
@Service
public class TransitionsDeclarationService {

    private final DeclarationRepository declarations;
    private final DeclarationFactureRepository liens;
    private final FacturesPourDeclaration factures;
    private final PecPourDeclaration pecs;
    private final CabinetService cabinets;
    private final Numerotation numerotation;
    private final DeclarationService vues;
    private final AuditService audit;
    private final Clock clock;

    public TransitionsDeclarationService(DeclarationRepository declarations, DeclarationFactureRepository liens, FacturesPourDeclaration factures, PecPourDeclaration pecs,
                                         CabinetService cabinets, Numerotation numerotation, DeclarationService vues, AuditService audit, Clock clock) {
        this.declarations = declarations;
        this.liens = liens;
        this.factures = factures;
        this.pecs = pecs;
        this.cabinets = cabinets;
        this.numerotation = numerotation;
        this.vues = vues;
        this.audit = audit;
        this.clock = clock;
    }

    static Conflit transitionInterdite() {
        return new Conflit("TRANSITION_INTERDITE");
    }

    private ZoneId fuseau(UUID cabinetId) {
        return ZoneId.of(cabinets.parametres(cabinetId).fuseau());
    }

    // ------------------------------------------------------------------------------------------------------------------------------- confirmer

    /**
     * BROUILLON vers CONFIRMEE. Verrous : la déclaration, puis (en DERNIER) le compteur de numérotation. Gardes dans l'ordre : 404, TRANSITION_INTERDITE, DECLARATION_VIDE,
     * DECLARATION_INCOMPLETE (liste ; rien d'écrit, aucun numéro consommé). Le résumé ne change pas (les liens ne bougent pas).
     *
     * @throws RessourceIntrouvable 404 ; @throws Conflit 409 TRANSITION_INTERDITE, DECLARATION_VIDE, DECLARATION_INCOMPLETE
     */
    @Transactional
    public DeclarationVue confirmer(UUID declarationId) {
        UUID cabinetId = TenantContext.courant();
        Declaration d = declarations.findByIdForUpdate(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new); // CINQUIÈME verrou
        if (!ReglesDeclaration.transitionAutorisee(d.getStatut(), StatutDeclaration.CONFIRMEE)) throw transitionInterdite();
        List<DeclarationFacture> actifs = liens.liensActifs(declarationId, cabinetId);
        if (actifs.isEmpty()) throw new Conflit("DECLARATION_VIDE");
        List<FactureDeclarable> lues = factures.lire(actifs.stream().map(DeclarationFacture::getFactureId).toList());
        Map<UUID, PecDeclaration> pecsLues = pecs.lire(actifs.stream().map(DeclarationFacture::getPecId).distinct().toList());
        List<Map<String, Object>> incompletes = new ArrayList<>();
        Map<UUID, FactureDeclarable> parId = new HashMap<>();
        lues.forEach(f -> parId.put(f.id(), f));
        for (DeclarationFacture l : actifs) {
            FactureDeclarable f = parId.get(l.getFactureId());
            String raison = f == null ? "HORS_CNAM" : ReglesDeclarabilite.raisonRefus(f).map(Enum::name).orElse(null);
            PecDeclaration pec = pecsLues.get(l.getPecId());
            if (raison == null && (pec == null || !ReglesDeclarabilite.bureauCompatible(d.getBureauCnam(), pec.bureauCnam()))) raison = "BUREAU_DIFFERENT";
            if (raison != null) incompletes.add(refusFacture(l.getFactureId(), raison));
        }
        if (!incompletes.isEmpty()) throw new ConflitAvecDetails("DECLARATION_INCOMPLETE", Map.of("factures", incompletes));

        Instant maintenant = clock.instant();
        ZoneId fuseau = fuseau(cabinetId);
        int numero = numerotation.allouer(cabinetId, TypeNumero.DECLARATION, PorteeNumerotation.cleDeclaration(maintenant, fuseau)); // DERNIER verrou
        d.confirmer(PorteeNumerotation.annee(maintenant, fuseau), PorteeNumerotation.mois(maintenant, fuseau), numero, maintenant);
        declarations.saveAndFlush(d);
        DeclarationVue vue = vues.vue(d);
        Map<String, Object> details = detailsTransition(StatutDeclaration.BROUILLON, StatutDeclaration.CONFIRMEE, vue);
        details.put("code", vue.codeAffiche());
        audit.enregistrer(AuditAction.TRANSITION_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue;
    }

    // ------------------------------------------------------------------------------------------------------------------------------- déposer

    /**
     * CONFIRMEE vers DEPOSEE (H7a-2, DÉFINITIF) : toutes les PEC liées passent à DEPOSEE dans la même transaction, ou aucune. Ordre : le statut (projection, sans verrou), les liens,
     * les PEC TRIÉES {@code FOR UPDATE}, puis la déclaration {@code FOR UPDATE} dont le statut est relu (un dépôt simultané, plus rapide, l'a peut-être déjà fait : TRANSITION_INTERDITE).
     * Gardes dans l'ordre : 404, TRANSITION_INTERDITE, date (400 {@code dateDepot} OUT_OF_RANGE), DECLARATION_INCOMPLETE (une PEC non déposable : rien n'est écrit).
     *
     * @param dateDemandee jour de dépôt ; nul = le jour du cabinet
     * @throws RessourceIntrouvable 404 ; @throws ValidationMetier 400 ; @throws Conflit 409 TRANSITION_INTERDITE, DECLARATION_INCOMPLETE
     */
    @Transactional
    public DeclarationVue deposer(UUID declarationId, LocalDate dateDemandee) {
        UUID cabinetId = TenantContext.courant();
        StatutDeclaration vu = declarations.statutDe(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new); // projection : aucune entité en session
        if (!ReglesDeclaration.transitionAutorisee(vu, StatutDeclaration.DEPOSEE)) throw transitionInterdite();
        // une déclaration CONFIRMEE ne change plus de liens (ajout, retrait refusés) : l'ensemble des PEC se lit AVANT les verrous
        List<DeclarationFacture> actifs = liens.liensActifs(declarationId, cabinetId);
        List<UUID> pecIds = actifs.stream().map(DeclarationFacture::getPecId).distinct().toList();
        pecs.verrouiller(pecIds); // DEUXIÈME verrou de l'ordre global (triées par le port)
        Declaration d = declarations.findByIdForUpdate(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new); // CINQUIÈME verrou
        if (!ReglesDeclaration.transitionAutorisee(d.getStatut(), StatutDeclaration.DEPOSEE)) throw transitionInterdite(); // relu sous le verrou

        Instant maintenant = clock.instant();
        ZoneId fuseau = fuseau(cabinetId);
        LocalDate aujourdhui = maintenant.atZone(fuseau).toLocalDate();
        FenetreDepot fenetre = ReglesDeclaration.fenetreDepot(d.getConfirmeeLe().atZone(fuseau).toLocalDate(), aujourdhui);
        LocalDate jourDepot = dateDemandee == null ? aujourdhui : dateDemandee;
        if (!ReglesDeclaration.dateDepotAcceptable(jourDepot, fenetre)) {
            throw new ValidationMetier(List.of(new ErreurChamp("dateDepot", "OUT_OF_RANGE", Map.of("min", fenetre.min().toString(), "max", fenetre.max().toString()))));
        }
        List<UUID> refusees = pecs.marquerDeposees(pecIds, maintenant);
        if (!refusees.isEmpty()) {
            Set<UUID> refuseesSet = Set.copyOf(refusees);
            List<Map<String, Object>> incompletes = actifs.stream().filter(l -> refuseesSet.contains(l.getPecId())).map(l -> refusFacture(l.getFactureId(), "PEC_NON_DEPOSABLE")).toList();
            throw new ConflitAvecDetails("DECLARATION_INCOMPLETE", Map.of("factures", incompletes));
        }
        d.deposer(jourDepot, maintenant);
        declarations.saveAndFlush(d);
        DeclarationVue vue = vues.vue(d);
        Map<String, Object> details = detailsTransition(StatutDeclaration.CONFIRMEE, StatutDeclaration.DEPOSEE, vue);
        details.put("dateDepot", jourDepot.toString());
        details.put("pecIds", pecIds.stream().sorted().map(UUID::toString).toList());
        audit.enregistrer(AuditAction.TRANSITION_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue;
    }

    // ------------------------------------------------------------------------------------------------------------------------------- terminer

    /**
     * DEPOSEE vers TERMINEE : clôture MANUELLE (H7a-3). N'écrit JAMAIS sur les PEC ni sur les factures (elles restent DEPOSEE et EMISE ; jamais REMBOURSEE). Verrou : la déclaration
     * seule.
     *
     * @throws RessourceIntrouvable 404 ; @throws Conflit 409 TRANSITION_INTERDITE
     */
    @Transactional
    public DeclarationVue terminer(UUID declarationId) {
        UUID cabinetId = TenantContext.courant();
        Declaration d = declarations.findByIdForUpdate(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new); // CINQUIÈME verrou
        if (!ReglesDeclaration.peutTerminer(d.getStatut())) throw transitionInterdite();
        d.terminer(clock.instant());
        declarations.saveAndFlush(d);
        DeclarationVue vue = vues.vue(d);
        Map<String, Object> details = detailsTransition(StatutDeclaration.DEPOSEE, StatutDeclaration.TERMINEE, vue);
        details.put("dateDepot", vue.dateDepot() == null ? null : vue.dateDepot().toString());
        audit.enregistrer(AuditAction.TRANSITION_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue;
    }

    // ------------------------------------------------------------------------------------------------------------------------------- communs

    /** Identifiants, statuts et nombres seulement : jamais un nom ni un montant nominatif. */
    private static Map<String, Object> detailsTransition(StatutDeclaration de, StatutDeclaration vers, DeclarationVue vue) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("de", de.name());
        details.put("vers", vers.name());
        details.put("nbFactures", vue.resume().nbFactures());
        details.put("totalTtcMillimes", vue.resume().totalTtcMillimes());
        return details;
    }

    private static Map<String, Object> refusFacture(UUID factureId, String raison) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("factureId", factureId.toString());
        m.put("raison", raison);
        return m;
    }
}
