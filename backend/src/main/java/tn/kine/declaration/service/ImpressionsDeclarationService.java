package tn.kine.declaration.service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.declaration.service.VuesDeclaration.DeclarationVue;
import tn.kine.declaration.service.VuesDeclaration.LigneVue;
import tn.kine.facturation.service.FacturesPourDeclaration;
import tn.kine.facturation.service.VuesFacturePec.FacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.MemoireVue;

/**
 * Impressions EN LOT d'une déclaration (S7a T6, ADR-031 points 11 et 12, ADR-023) : les données des factures et des mémoires de séances de toutes ses factures NON retirées, à
 * n'importe quel statut ; le rendu imprimé est fait par le navigateur. Les mêmes données que les lectures individuelles (les ports de la facturation construisent factures et mémoires
 * par la MÊME méthode que la lecture d'un seul document), dans l'ORDRE des numéros de facture, avec un nombre CONSTANT de lectures. AUDIT dans la même transaction (échec fermé, donc
 * jamais {@code readOnly}) : une ligne READ_DECLARATION (sans patient, identifiants et nombres seulement), plus une ligne READ_FACTURE par facture ou READ_MEMOIRE_SEANCES par PEC
 * (avec le patient) écrites par la facturation. Les permissions DOUBLES (DECLARATION_GERER et celle du document) sont portées par la route. 404 uniforme hors cabinet.
 */
@Service
public class ImpressionsDeclarationService {

    /** La déclaration (identique à l'écran) et ses factures à imprimer. */
    public record FacturesImprimablesVue(DeclarationVue declaration, List<FacturePecVue> factures) {
        @Override public String toString() { return "FacturesImprimablesVue[" + declaration.id() + "]"; }
    }

    /** La déclaration (identique à l'écran) et un mémoire de séances par PEC. */
    public record MemoiresImprimablesVue(DeclarationVue declaration, List<MemoireVue> memoires) {
        @Override public String toString() { return "MemoiresImprimablesVue[" + declaration.id() + "]"; }
    }

    private final DeclarationRepository declarations;
    private final DeclarationService vues;
    private final FacturesPourDeclaration factures;
    private final AuditService audit;

    public ImpressionsDeclarationService(DeclarationRepository declarations, DeclarationService vues, FacturesPourDeclaration factures, AuditService audit) {
        this.declarations = declarations;
        this.vues = vues;
        this.factures = factures;
        this.audit = audit;
    }

    /** @throws RessourceIntrouvable 404 : déclaration absente du cabinet, ou facture illisible */
    @Transactional
    public FacturesImprimablesVue factures(UUID declarationId) {
        Declaration d = declarations.findByIdAndCabinetId(declarationId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        DeclarationVue vue = vues.vue(d);
        List<FacturePecVue> imprimables = factures.facturesImprimables(vue.lignes().stream().map(LigneVue::factureId).toList()); // lignes triées par numéro de facture
        auditer(d, vue, "FACTURES");
        return new FacturesImprimablesVue(vue, imprimables);
    }

    /** @throws RessourceIntrouvable 404 : déclaration absente du cabinet, PEC absente ou fiche patient archivée ou indisponible */
    @Transactional
    public MemoiresImprimablesVue memoires(UUID declarationId) {
        Declaration d = declarations.findByIdAndCabinetId(declarationId, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        DeclarationVue vue = vues.vue(d);
        // une PEC par facture (index unique des liens actifs), dans l'ordre des numéros de facture
        List<UUID> pecIds = List.copyOf(new LinkedHashSet<>(vue.lignes().stream().map(LigneVue::pecId).toList()));
        List<MemoireVue> memoires = factures.memoiresImprimables(pecIds);
        auditer(d, vue, "MEMOIRES");
        return new MemoiresImprimablesVue(vue, memoires);
    }

    private void auditer(Declaration d, DeclarationVue vue, String document) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("statut", d.getStatut().name());
        details.put("nbFactures", vue.resume().nbFactures());
        details.put("totalTtcMillimes", vue.resume().totalTtcMillimes());
        details.put("impression", document);
        audit.enregistrer(AuditAction.READ_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
    }
}
