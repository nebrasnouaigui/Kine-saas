package tn.kine.declaration.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.NomsUtilisateurs;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.declaration.domain.Declaration;
import tn.kine.declaration.domain.DeclarationFacture;
import tn.kine.declaration.domain.DeclarationFactureRepository;
import tn.kine.declaration.domain.DeclarationRepository;
import tn.kine.declaration.domain.StatutDeclaration;
import tn.kine.declaration.service.ReglesDeclarabilite.RaisonRefus;
import tn.kine.declaration.service.TotauxDeclaration.Montants;
import tn.kine.declaration.service.VuesDeclaration.AvertissementDeclaration;
import tn.kine.declaration.service.VuesDeclaration.CodeVue;
import tn.kine.declaration.service.VuesDeclaration.DeclarationResumeVue;
import tn.kine.declaration.service.VuesDeclaration.DeclarationVue;
import tn.kine.declaration.service.VuesDeclaration.LigneVue;
import tn.kine.declaration.service.VuesDeclaration.PageDeclarationsVue;
import tn.kine.declaration.service.VuesDeclaration.ResumeVue;
import tn.kine.facturation.service.FacturesPourDeclaration;
import tn.kine.facturation.service.FacturesPourDeclaration.FactureDeclarable;
import tn.kine.priseencharge.service.PecPourDeclaration;
import tn.kine.priseencharge.service.PecPourDeclaration.PecDeclaration;
import tn.kine.referentiel.service.CentreCnamService;

/**
 * Déclaration CNAM (S7a, ADR-031) : créer un brouillon, le lister, le lire, changer son bureau, y AJOUTER et en RETIRER des factures. Toute lecture et toute écriture sont
 * auditées dans la même transaction (échec fermé, donc jamais {@code readOnly}, ADR-006) : UNE ligne par appel, {@code patient_id} nul, des identifiants et des nombres, jamais
 * un nom. 404 uniforme pour une déclaration ou une facture inconnue ou d'un autre cabinet (rien d'audité). Totaux CALCULÉS (somme des factures liées), jamais stockés.
 *
 * <p>ORDRE DES VERROUX (ADR-031 point 9, ADR-024 v0.5) : praticien (jamais ici), les PEC des factures TRIÉES, rendez-vous et encaissement (jamais ici), la DÉCLARATION, le
 * compteur (lot 2). Ajout = PEC puis déclaration ; retrait et changement de bureau = déclaration seule. Une facture est relue APRÈS le verrou de sa PEC : l'ajout et l'avoir
 * se sérialisent, l'un voit l'état validé par l'autre.
 */
@Service
public class DeclarationService {

    static final int BUREAU_MAX = 10;
    /** Au plus 200 factures par déclaration (borne du plan, à valider) : borne les requêtes et le document imprimé du lot 2. */
    static final int MAX_FACTURES_PAR_DECLARATION = 200;
    /** Au plus 50 factures par appel d'ajout. */
    static final int MAX_FACTURES_PAR_AJOUT = 50;

    private final DeclarationRepository declarations;
    private final DeclarationFactureRepository liens;
    private final FacturesPourDeclaration factures;
    private final PecPourDeclaration pecs;
    private final CentreCnamService centres;
    private final NomsUtilisateurs noms;
    private final AuditService audit;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public DeclarationService(DeclarationRepository declarations, DeclarationFactureRepository liens, FacturesPourDeclaration factures, PecPourDeclaration pecs,
                              CentreCnamService centres, NomsUtilisateurs noms, AuditService audit, Clock clock, TransactionTemplate transaction) {
        this.declarations = declarations;
        this.liens = liens;
        this.factures = factures;
        this.pecs = pecs;
        this.centres = centres;
        this.noms = noms;
        this.audit = audit;
        this.clock = clock;
        this.transaction = transaction;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage déclaration sans utilisateur authentifié"));
    }

    /** Le bureau saisi, sans ses espaces de début et de fin. @throws ValidationMetier 400 {@code bureauCnam} REQUIRED (vide), INVALID_LENGTH (plus de 10 caractères) */
    static String bureauValide(String saisi) {
        String bureau = saisi == null ? "" : saisi.strip();
        if (bureau.isEmpty()) throw new ValidationMetier("bureauCnam", "REQUIRED");
        if (bureau.length() > BUREAU_MAX) throw new ValidationMetier("bureauCnam", "INVALID_LENGTH");
        return bureau;
    }

    // ------------------------------------------------------------------------------------------------------------------------------- création, lecture

    /** Crée un BROUILLON (ni code, ni facture). Un bureau absent du référentiel avertit sans bloquer. */
    @Transactional
    public DeclarationVue creer(String bureauCnam) {
        String bureau = bureauValide(bureauCnam);
        UtilisateurCourant u = acteur();
        Declaration d = declarations.saveAndFlush(Declaration.creer(UUID.randomUUID(), bureau, u.utilisateurId(), clock.instant()));
        audit.enregistrer(AuditAction.CREATE_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, Map.of("bureauCnam", bureau));
        return vue(d);
    }

    /** Les déclarations du cabinet, la plus récente d'abord ; nombre de factures et total TTC calculés (UNE requête de liens et UNE de factures pour toute la page). */
    @Transactional
    public PageDeclarationsVue lister(StatutDeclaration statut, int page, int size) {
        UUID cabinetId = TenantContext.courant();
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("creeeLe"), Sort.Order.desc("id")));
        Page<Declaration> resultat = statut == null ? declarations.findByCabinetId(cabinetId, pageable) : declarations.findByCabinetIdAndStatut(cabinetId, statut, pageable);
        List<UUID> ids = resultat.stream().map(Declaration::getId).toList();
        Map<UUID, List<UUID>> facturesParDeclaration = new HashMap<>();
        if (!ids.isEmpty()) {
            liens.liensActifsDeDeclarations(ids, cabinetId).forEach(l -> facturesParDeclaration.computeIfAbsent(l.getDeclarationId(), k -> new ArrayList<>()).add(l.getFactureId()));
        }
        Map<UUID, FactureDeclarable> lues = new HashMap<>();
        factures.lire(facturesParDeclaration.values().stream().flatMap(List::stream).distinct().toList()).forEach(f -> lues.put(f.id(), f));
        List<DeclarationResumeVue> contenu = resultat.stream().map(d -> {
            List<Montants> montants = facturesParDeclaration.getOrDefault(d.getId(), List.of()).stream().map(lues::get).filter(java.util.Objects::nonNull).map(DeclarationService::montants).toList();
            ResumeVue r = TotauxDeclaration.somme(montants);
            return new DeclarationResumeVue(d.getId(), code(d), codeAffiche(d), d.getStatut(), d.getBureauCnam(), d.getCreeeLe(), r.nbFactures(), r.totalTtcMillimes());
        }).toList();
        Map<String, Object> details = new LinkedHashMap<>();
        if (statut != null) details.put("statut", statut.name());
        details.put("page", page);
        details.put("size", size);
        details.put("totalElements", resultat.getTotalElements());
        audit.enregistrer(AuditAction.LIST_DECLARATION, TypeRessource.DECLARATION, null, null, details);
        return new PageDeclarationsVue(contenu, page, size, resultat.getTotalElements());
    }

    /** @throws RessourceIntrouvable 404 : déclaration absente du cabinet */
    @Transactional
    public DeclarationVue lire(UUID id) {
        Declaration d = declarations.findByIdAndCabinetId(id, TenantContext.courant()).orElseThrow(RessourceIntrouvable::new);
        DeclarationVue vue = vue(d);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("statut", d.getStatut().name());
        details.put("nbFactures", vue.resume().nbFactures());
        details.put("totalTtcMillimes", vue.resume().totalTtcMillimes());
        audit.enregistrer(AuditAction.READ_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue;
    }

    // ------------------------------------------------------------------------------------------------------------------------------- bureau

    /**
     * Change le bureau d'un brouillon VIDE (H7a-1) : sous le verrou de la déclaration. Si le nouveau bureau est celui d'aujourd'hui, rien n'est écrit ni audité.
     *
     * @throws RessourceIntrouvable 404 ; @throws Conflit 409 DECLARATION_FIGEE (hors BROUILLON), DECLARATION_NON_VIDE (au moins une facture)
     */
    @Transactional
    public DeclarationVue changerBureau(UUID id, String bureauCnam) {
        String nouveau = bureauValide(bureauCnam);
        UUID cabinetId = TenantContext.courant();
        Declaration d = declarations.findByIdForUpdate(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
        if (!d.estBrouillon()) throw figee(d);
        if (!liens.liensActifs(id, cabinetId).isEmpty()) throw new Conflit("DECLARATION_NON_VIDE");
        String ancien = d.getBureauCnam();
        if (!ancien.equals(nouveau)) {
            d.changerBureau(nouveau);
            declarations.saveAndFlush(d);
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("operation", "BUREAU");
            details.put("ancien", ancien);
            details.put("nouveau", nouveau);
            audit.enregistrer(AuditAction.UPDATE_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        }
        return vue(d);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- ajout

    /**
     * Ajoute de 1 à 50 factures à un brouillon, TOUT OU RIEN. Transaction unique, dans CET ordre : les PEC des factures (projection, puis verrou trié), la déclaration
     * {@code FOR UPDATE} (404 hors cabinet), le statut (409 DECLARATION_FIGEE), la relecture des factures APRÈS les verrous (404 pour une inconnue, d'un autre cabinet ou qui n'est pas
     * une facture), les règles pour chaque facture dans l'ordre de la requête, la borne de 200, puis les liens et l'audit. Un doublon dans la requête est compté une fois. La base
     * garde les mêmes invariants (clé composite, index uniques partiels) : si un filet saute malgré les verrous, la requête est rejouée et reçoit le refus précis.
     *
     * @throws ValidationMetier 400 {@code factureIds} OUT_OF_RANGE (vide ou plus de 50), INVALID (élément nul)
     * @throws RessourceIntrouvable 404 ; @throws Conflit 409 DECLARATION_FIGEE, FACTURE_HORS_CNAM, FACTURE_NON_DECLARABLE, FACTURE_ESSAI_NON_DECLARABLE, FACTURE_DEJA_DECLAREE, BUREAU_DIFFERENT, DECLARATION_PLEINE
     */
    public DeclarationVue ajouter(UUID declarationId, List<UUID> factureIds) {
        List<UUID> ids = idsValides(factureIds);
        try {
            return transaction.execute(s -> ajouterEnTransaction(declarationId, ids));
        } catch (DataIntegrityViolationException e) {
            if (!Contraintes.violeUnicite(e, Contraintes.DECLARATION_FACTURE_ACTIVE) && !Contraintes.violeUnicite(e, Contraintes.DECLARATION_FACTURE_PEC_ACTIVE)) throw e;
            // course sur l'unicité du lien actif (impossible sous le verrou de la PEC, filet) : la perdante est rejouée et reçoit le refus précis (FACTURE_DEJA_DECLAREE)
            return transaction.execute(s -> ajouterEnTransaction(declarationId, ids));
        }
    }

    private static List<UUID> idsValides(List<UUID> demandes) {
        if (demandes == null) throw new ValidationMetier("factureIds", "REQUIRED");
        if (demandes.isEmpty() || demandes.size() > MAX_FACTURES_PAR_AJOUT) throw new ValidationMetier("factureIds", "OUT_OF_RANGE");
        if (demandes.contains(null)) throw new ValidationMetier("factureIds", "INVALID");
        return List.copyOf(new LinkedHashSet<>(demandes));
    }

    private DeclarationVue ajouterEnTransaction(UUID declarationId, List<UUID> ids) {
        UUID cabinetId = TenantContext.courant();
        UtilisateurCourant u = acteur();
        pecs.verrouiller(factures.pecIdsDe(ids)); // les PEC des factures, triées : DEUXIÈME verrou de l'ordre global
        Declaration d = declarations.findByIdForUpdate(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new); // CINQUIÈME verrou
        if (!d.estBrouillon()) throw figee(d);
        List<FactureDeclarable> lues = factures.lire(ids); // relues APRÈS le verrou de leur PEC : l'état validé (une facture annulée par un avoir concurrent)
        if (lues.size() != ids.size()) throw new RessourceIntrouvable(); // inconnue, d'un autre cabinet, ou pas une facture (un reçu)
        Map<UUID, FactureDeclarable> parId = new HashMap<>();
        lues.forEach(f -> parId.put(f.id(), f));
        Map<UUID, PecDeclaration> pecsLues = pecs.lire(lues.stream().map(FactureDeclarable::pecId).filter(java.util.Objects::nonNull).distinct().toList());
        Map<UUID, DeclarationFacture> liensExistants = new HashMap<>();
        liens.liensActifsDeFactures(ids, cabinetId).forEach(l -> liensExistants.put(l.getFactureId(), l));
        Map<UUID, Declaration> declarationsLiees = new HashMap<>();
        if (!liensExistants.isEmpty()) {
            declarations.findByCabinetIdAndIdIn(cabinetId, liensExistants.values().stream().map(DeclarationFacture::getDeclarationId).distinct().toList())
                    .forEach(x -> declarationsLiees.put(x.getId(), x));
        }

        for (UUID id : ids) { // dans l'ordre de la requête : le premier refus gagne
            FactureDeclarable f = parId.get(id);
            ReglesDeclarabilite.raisonRefus(f).ifPresent(raison -> {
                throw refus(raison);
            });
            DeclarationFacture existant = liensExistants.get(id);
            if (existant != null) throw dejaDeclaree(declarationsLiees.get(existant.getDeclarationId()));
            PecDeclaration pec = pecsLues.get(f.pecId());
            if (pec == null || !ReglesDeclarabilite.bureauCompatible(d.getBureauCnam(), pec.bureauCnam())) {
                throw new ConflitAvecDetails("BUREAU_DIFFERENT", Map.of("bureauDeclaration", d.getBureauCnam(), "bureauFacture", pec == null ? "" : pec.bureauCnam()));
            }
        }
        if (liens.liensActifs(declarationId, cabinetId).size() + ids.size() > MAX_FACTURES_PAR_DECLARATION) throw new Conflit("DECLARATION_PLEINE");

        Instant maintenant = clock.instant();
        long total = 0;
        for (UUID id : ids) {
            FactureDeclarable f = parId.get(id);
            liens.saveAndFlush(DeclarationFacture.ajouter(UUID.randomUUID(), declarationId, f.id(), f.pecId(), f.essai(), u.utilisateurId(), maintenant));
            total = Math.addExact(total, f.totalTtcMillimes());
        }
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "AJOUT");
        details.put("factureIds", ids.stream().map(UUID::toString).toList());
        details.put("nbFactures", ids.size());
        details.put("totalTtcMillimes", total);
        audit.enregistrer(AuditAction.UPDATE_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue(d);
    }

    private static Conflit refus(RaisonRefus raison) {
        return switch (raison) {
            case HORS_CNAM -> new Conflit("FACTURE_HORS_CNAM");
            case AVOIR -> new ConflitAvecDetails("FACTURE_NON_DECLARABLE", Map.of("raison", "AVOIR"));
            case ANNULEE -> new ConflitAvecDetails("FACTURE_NON_DECLARABLE", Map.of("raison", "ANNULEE"));
            case ESSAI -> new Conflit("FACTURE_ESSAI_NON_DECLARABLE");
        };
    }

    private static Conflit dejaDeclaree(Declaration cible) {
        Map<String, Object> ext = new LinkedHashMap<>();
        ext.put("raison", cible != null && cible.estBrouillon() ? "BROUILLON" : "FIGEE");
        if (cible != null) {
            ext.put("declarationId", cible.getId().toString());
            String code = codeAffiche(cible);
            if (code != null) ext.put("codeAffiche", code);
        }
        return new ConflitAvecDetails("FACTURE_DEJA_DECLAREE", ext);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- retrait

    /**
     * RETIRE une facture d'un brouillon : le lien est CONSERVÉ (marqué retiré, avec sa date et son auteur), jamais supprimé ; la facture, son numéro, ses montants et ses lignes de
     * séances ne changent pas ; aucun numéro n'est consommé ; la facture redevient « à déclarer ». Verrou : la déclaration seule.
     *
     * @throws RessourceIntrouvable 404 : déclaration inconnue, ou facture absente de cette déclaration ; @throws Conflit 409 DECLARATION_FIGEE
     */
    @Transactional
    public DeclarationVue retirer(UUID declarationId, UUID factureId) {
        UUID cabinetId = TenantContext.courant();
        Declaration d = declarations.findByIdForUpdate(declarationId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        if (!d.estBrouillon()) throw figee(d);
        DeclarationFacture lien = liens.lienActif(declarationId, factureId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        lien.retirer(acteur().utilisateurId(), clock.instant());
        liens.saveAndFlush(lien);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("operation", "RETRAIT");
        details.put("factureId", factureId.toString());
        audit.enregistrer(AuditAction.UPDATE_DECLARATION, TypeRessource.DECLARATION, d.getId(), null, details);
        return vue(d);
    }

    // ------------------------------------------------------------------------------------------------------------------------------- vues

    static ConflitAvecDetails figee(Declaration d) {
        return new ConflitAvecDetails("DECLARATION_FIGEE", Map.of("statut", d.getStatut().name()));
    }

    static CodeVue code(Declaration d) {
        return d.getCodeNumero() == null ? null : new CodeVue(d.getCodeAnnee(), d.getCodeMois(), d.getCodeNumero());
    }

    static String codeAffiche(Declaration d) {
        return d.getCodeNumero() == null ? null : FormatCodeDeclaration.formater(d.getCodeAnnee(), d.getCodeMois(), d.getCodeNumero());
    }

    private static Montants montants(FactureDeclarable f) {
        return new Montants(f.totalTtcMillimes(), f.totalHtMillimes(), f.totalTvaMillimes());
    }

    /** La déclaration complète : un nombre CONSTANT de requêtes (déclaration, liens, factures, PEC, auteur, bureau) quel que soit le nombre de factures. */
    private DeclarationVue vue(Declaration d) {
        UUID cabinetId = TenantContext.courant();
        List<UUID> factureIds = liens.liensActifs(d.getId(), cabinetId).stream().map(DeclarationFacture::getFactureId).toList();
        List<FactureDeclarable> lues = new ArrayList<>(factures.lire(factureIds));
        lues.sort(Comparator.comparingInt(FactureDeclarable::annee).thenComparingInt(FactureDeclarable::numero));
        Map<UUID, PecDeclaration> pecsLues = pecs.lire(lues.stream().map(FactureDeclarable::pecId).filter(java.util.Objects::nonNull).distinct().toList());
        List<LigneVue> lignes = new ArrayList<>();
        for (FactureDeclarable f : lues) {
            PecDeclaration pec = pecsLues.get(f.pecId());
            lignes.add(ADeclarerService.ligne(f, pec == null ? new PecDeclaration(f.pecId(), "", f.pecCode(), null) : pec));
        }
        ResumeVue resume = TotauxDeclaration.somme(lues.stream().map(DeclarationService::montants).toList());
        List<AvertissementDeclaration> avertissements = centres.existe(d.getBureauCnam()) ? List.of() : List.of(AvertissementDeclaration.BUREAU_CNAM_INCONNU);
        String creeParNom = noms.noms(cabinetId, List.of(d.getCreePar())).get(d.getCreePar());
        return new DeclarationVue(d.getId(), code(d), codeAffiche(d), d.getStatut(), d.getBureauCnam(), avertissements, d.getCreeeLe(), creeParNom, d.getConfirmeeLe(),
                d.getDateDepot(), d.getTermineeLe(), resume, lignes);
    }
}
