package tn.kine.declaration.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerItemVue;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerResumeVue;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerVue;
import tn.kine.declaration.service.VuesDeclaration.LigneVue;
import tn.kine.facturation.service.FacturesPourDeclaration;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;
import tn.kine.priseencharge.service.PecPourDeclaration;
import tn.kine.priseencharge.service.PecPourDeclaration.PecDeclaration;

/**
 * « À déclarer » (S7a lot 1, L1.2 et L1.8 à L1.11) : les factures CNAM réelles, émises, non annulées, qui ne sont dans aucune déclaration active, regroupées par bureau (celui de
 * leur PEC) puis par numéro, avec leur ancienneté (jours depuis la dernière séance, JOUR DU CABINET) et l'alerte (strictement plus que le seuil du cabinet). Le verdict de
 * « déclarable » est celui du port ({@code FactureRepository.PROPOSABLE}) ; une facture d'essai n'est jamais proposée, quel que soit l'état courant du cabinet. Lecture seule,
 * aucun verrou. La liste est auditée (LIST_A_DECLARER, une ligne, aucun nom) ; les comptes de la pastille ne le sont pas.
 */
@Service
public class ADeclarerService {

    /** Au plus 500 éléments par liste (`tronque` le dit) : l'écran n'est pas un export. */
    static final int MAX_LISTE = 500;

    private final FacturesPourDeclaration factures;
    private final PecPourDeclaration pecs;
    private final CabinetService cabinets;
    private final DeclarationRepository declarations;
    private final AuditService audit;
    private final Clock clock;

    public ADeclarerService(FacturesPourDeclaration factures, PecPourDeclaration pecs, CabinetService cabinets, DeclarationRepository declarations, AuditService audit,
                            Clock clock) {
        this.factures = factures;
        this.pecs = pecs;
        this.cabinets = cabinets;
        this.declarations = declarations;
        this.audit = audit;
        this.clock = clock;
    }

    private static LocalDate jourDuCabinet(Clock clock, ParametresCabinet p) {
        return clock.instant().atZone(ZoneId.of(p.fuseau())).toLocalDate();
    }

    /** Toutes les factures à déclarer du cabinet (jusqu'à 500). */
    @Transactional
    public ADeclarerVue lister() {
        ADeclarerVue vue = construire(null);
        audit.enregistrer(AuditAction.LIST_A_DECLARER, TypeRessource.DECLARATION, null, null, detailsAudit(vue));
        return vue;
    }

    /**
     * Les factures à déclarer du bureau d'un brouillon, et le nombre de celles d'un autre bureau (non listées).
     *
     * @throws RessourceIntrouvable 404 : déclaration absente du cabinet
     */
    @Transactional
    public ADeclarerVue proposees(UUID declarationId) {
        Declaration d = declarations.findByIdAndCabinetId(declarationId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        ADeclarerVue vue = construire(d.getBureauCnam());
        Map<String, Object> details = detailsAudit(vue);
        details.put("declarationId", d.getId().toString());
        audit.enregistrer(AuditAction.LIST_A_DECLARER, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue;
    }

    /** Les comptes de la pastille : des nombres seuls, calculés par comptage (aucun nom lu), non audités. */
    @Transactional
    public ADeclarerResumeVue resume() {
        ParametresCabinet p = cabinets.parametres(TenantContext.courant());
        LocalDate limite = jourDuCabinet(clock, p).minusDays(p.seuilAlerteDeclarationJours());
        return new ADeclarerResumeVue(p.seuilAlerteDeclarationJours(), factures.compterProposables(), factures.compterProposablesAvant(limite), !p.facturationReelle());
    }

    private static Map<String, Object> detailsAudit(ADeclarerVue vue) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("nbItems", vue.items().size());
        details.put("tronque", vue.tronque());
        details.put("modeEssai", vue.modeEssai());
        return details;
    }

    /** @param bureau nul pour tout le cabinet ; sinon le bureau du brouillon (les autres sont comptés dans {@code nbAutreBureau}) */
    private ADeclarerVue construire(String bureau) {
        ParametresCabinet p = cabinets.parametres(TenantContext.courant());
        LocalDate jour = jourDuCabinet(clock, p);
        int seuil = p.seuilAlerteDeclarationJours();
        List<FactureDeclarable> proposables = factures.proposables();
        Map<UUID, PecDeclaration> pecsParId = pecs.lire(proposables.stream().map(FactureDeclarable::pecId).distinct().toList());
        List<ADeclarerItemVue> items = new ArrayList<>();
        int autreBureau = 0;
        for (FactureDeclarable f : proposables) {
            PecDeclaration pec = pecsParId.get(f.pecId());
            if (pec == null) continue; // la clé étrangère l'interdit : filet
            if (bureau != null && !ReglesDeclarabilite.bureauCompatible(bureau, pec.bureauCnam())) {
                autreBureau++;
                continue;
            }
            long anciennete = AlerteADeclarer.ancienneteJours(f.dateDerniereSeance(), jour);
            items.add(new ADeclarerItemVue(ligne(f, pec), anciennete, AlerteADeclarer.enAlerte(anciennete, seuil), false));
        }
        // tri STABLE par bureau : l'ordre de départ (année puis numéro, par la requête) est conservé à l'intérieur de chaque bureau
        items.sort(Comparator.comparing((ADeclarerItemVue i) -> i.ligne().bureauCnam()));
        boolean tronque = items.size() > MAX_LISTE;
        List<ADeclarerItemVue> liste = tronque ? List.copyOf(items.subList(0, MAX_LISTE)) : items;
        return new ADeclarerVue(seuil, !p.facturationReelle(), factures.compterEssaiIgnorees(), tronque, bureau == null ? null : autreBureau, liste);
    }

    static LigneVue ligne(FactureDeclarable f, PecDeclaration pec) {
        return new LigneVue(f.id(), f.numeroAffiche(), f.dateEmission(), f.clientNom(), f.pecId(), f.pecCode(), pec.bureauCnam(), f.nbSeances(), f.datePremiereSeance(),
                f.dateDerniereSeance(), pec.frequenceParSemaine(), f.totalTtcMillimes());
    }
}
