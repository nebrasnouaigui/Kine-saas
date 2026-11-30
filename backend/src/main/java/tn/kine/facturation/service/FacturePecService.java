package tn.kine.facturation.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.erreur.Contraintes;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.ConflitAvecDetails;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.numerotation.FormatNumeroDocument;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.FactureSeance;
import tn.kine.facturation.domain.FactureSeanceRepository;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.StatutFacture;
import tn.kine.facturation.domain.TypeFacture;
import tn.kine.facturation.service.CalculFacture.Ventilation;
import tn.kine.facturation.service.EmissionNumerotee.Emission;
import tn.kine.facturation.service.VuesFacturation.FactureRefVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturePec.FacturationPecVue;
import tn.kine.facturation.service.VuesFacturePec.FacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.LigneFacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.ResultatGenerationPec;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.priseencharge.service.PecLecture.AccordPec;
import tn.kine.priseencharge.service.PecLecture.CyclePec;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;

/**
 * Facture CNAM d'une PEC (S6b, ADR-029) : l'APERÇU (lecture, rien n'est écrit, aucun verrou), la GÉNÉRATION idempotente, la lecture. Toute lecture et toute
 * écriture sont auditées dans la même transaction (échec fermé, donc jamais {@code readOnly}, ADR-006). 404 uniforme pour une PEC ou une facture inconnue, d'un
 * autre cabinet, ou dont le patient est archivé (rien d'audité). Les montants sont des millimes entiers ; le total est la SOMME des lignes et la TVA est
 * calculée sur le TOTAL (jamais ligne par ligne). Aucun nom ni montant dans l'audit ni dans les logs.
 *
 * <p>ORDRE DES VERROUX (ADR-024 v0.4) : la PEC {@code FOR UPDATE} (tout ce qui change la composition d'une PEC prend ce verrou : un seul des deux gagne), PUIS le
 * compteur de numérotation (le DERNIER verrou). Ni verrou praticien ni verrou de créance ici.
 */
@Service
public class FacturePecService {

    private final PecLecture pecs;
    private final CabinetService cabinets;
    private final BaseFacturePec base;
    private final AuditService audit;
    private final FactureRepository factures;
    private final FactureSeanceRepository lignes;
    private final ContextePec contexte;
    private final CalculFacturePec calcul;
    private final EmissionNumerotee emission;
    private final Clock clock;
    private final TransactionTemplate transaction;
    private final DeclarationDeFacture declarations;

    public FacturePecService(PecLecture pecs, CabinetService cabinets, BaseFacturePec base, AuditService audit, FactureRepository factures,
                             FactureSeanceRepository lignes, ContextePec contexte, CalculFacturePec calcul, EmissionNumerotee emission, Clock clock,
                             TransactionTemplate transaction, DeclarationDeFacture declarations) {
        this.pecs = pecs;
        this.cabinets = cabinets;
        this.base = base;
        this.audit = audit;
        this.factures = factures;
        this.lignes = lignes;
        this.contexte = contexte;
        this.calcul = calcul;
        this.emission = emission;
        this.clock = clock;
        this.transaction = transaction;
        this.declarations = declarations;
    }

    private static UtilisateurCourant acteur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("cas d'usage facture sans utilisateur authentifié"));
    }

    /** @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible */
    @Transactional
    public FacturationPecVue apercu(UUID pecId) {
        UUID cabinetId = TenantContext.courant();
        PecPourFacturation pec = pecs.lireFacturation(pecId);
        ContextePec.Contexte ctx = contexte.de(pec);
        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        CalculFacturePec.Calcul c = calcul.calculer(pec, ctx.fuseau());
        Ventilation v = CalculFacture.depuisTtc(c.total(), parametres.tauxTvaBp());
        Optional<RefusFacturation> refus = ReglesFacturePec.refus(pec.cycle(), pec.accord(), pec.tarifCnam(), c.lignes().size());
        Optional<Facture> active = factures.findActivePec(pecId, cabinetId);
        FacturationPecVue vue = new FacturationPecVue(pecId, new PatientNomVue(ctx.patient().id(), ctx.patient().nom(), ctx.patient().prenom()), pec.code(),
                ctx.praticienNom(), base.code(), !parametres.facturationReelle(), pec.tarifCnam().map(m -> m.valeur()).orElse(null), refus.isEmpty(), refus.orElse(null),
                active.map(f -> ref(f).avecDeclaration(declarations.actuelle(f.getId()).orElse(null))).orElse(null), c.lignes(), c.exclues(), v.ttc().valeur(), v.ht().valeur(), v.tva().valeur(),
                parametres.tauxTvaBp(), pec.compteurs().faites(), pec.compteurs().planifiees(), pec.compteurs().restantes(),
                active.map(f -> signaux(f, pec, c)).orElse(List.of()));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("nbFacturables", c.lignes().size());
        details.put("nbNonFacturables", c.exclues().size());
        details.put("generable", refus.isEmpty());
        audit.enregistrer(AuditAction.READ_FACTURATION_PEC, TypeRessource.PEC, pecId, pec.patientId(), details);
        return vue;
    }

    /**
     * Signaux CALCULÉS (jamais stockés) d'une PEC qui a une facture active, dans l'ordre du catalogue : une séance facturable ne figure pas sur la facture
     * (SEANCES_NON_FACTUREES) ; la facture porte plus de lignes que de séances autorisées (ACCORD_REDUIT_APRES_FACTURE). La facture ne change jamais.
     */
    private List<SignalFacturation> signaux(Facture active, PecPourFacturation pec, CalculFacturePec.Calcul c) {
        List<FactureSeance> sur = lignes.findByFactureIdAndCabinetIdOrderByRangAsc(active.getId(), TenantContext.courant());
        Set<UUID> surLaFacture = new HashSet<>();
        sur.forEach(l -> surLaFacture.add(l.getRendezVousId()));
        List<SignalFacturation> signaux = new ArrayList<>();
        if (c.facturables().stream().anyMatch(s -> !surLaFacture.contains(s.rendezVousId()))) signaux.add(SignalFacturation.SEANCES_NON_FACTUREES);
        if (sur.size() > pec.autorisees()) signaux.add(SignalFacturation.ACCORD_REDUIT_APRES_FACTURE);
        return signaux;
    }

    /**
     * Génère la facture CNAM de la PEC, ou renvoie celle qui existe déjà (idempotent, aucun numéro consommé). Transaction unique, dans CET ordre : la PEC
     * {@code FOR UPDATE} (404 hors cabinet), la facture active relue AVANT d'allouer, les règles (409), la sélection comparée au corps (409
     * LISTE_SEANCES_CHANGEE), puis le numéro (le DERNIER verrou), la facture, ses lignes et l'audit. Un échec après l'allocation annule l'incrément : même numéro à
     * la reprise, jamais de trou (ADR-016).
     *
     * @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible
     * @throws Conflit              409 PEC_NON_CONFIRMEE, PEC_VERROUILLEE, ACCORD_REQUIS (raison), TARIF_PEC_MANQUANT, AUCUNE_SEANCE_FACTURABLE, LISTE_SEANCES_CHANGEE
     */
    public ResultatGenerationPec generer(UUID pecId, int nbSeancesAttendues, long totalTtcAttenduMillimes) {
        try {
            return transaction.execute(s -> genererEnTransaction(pecId, nbSeancesAttendues, totalTtcAttenduMillimes));
        } catch (DataIntegrityViolationException e) {
            if (!Contraintes.violeUnicite(e, Contraintes.FACTURE_PEC_ACTIVE)) throw e;
            // course sur l'unicité de la facture active (impossible sous le verrou de la PEC, filet) : la gagnante est relue
            return transaction.execute(s -> genererEnTransaction(pecId, nbSeancesAttendues, totalTtcAttenduMillimes));
        }
    }

    private ResultatGenerationPec genererEnTransaction(UUID pecId, int nbSeancesAttendues, long totalTtcAttenduMillimes) {
        UUID cabinetId = TenantContext.courant();
        PecPourFacturation pec = pecs.verrouillerEtLireFacturation(pecId); // le verrou de la PEC, premier accès
        Optional<Facture> active = factures.findActivePec(pecId, cabinetId);
        if (active.isPresent()) {
            FacturePecVue vue = vue(active.get(), lignesDe(active.get()), null);
            audit.enregistrer(AuditAction.READ_FACTURE, TypeRessource.FACTURE, vue.id(), vue.patientId(), Map.of("pecId", pecId.toString()));
            return new ResultatGenerationPec(vue, false);
        }
        ContextePec.Contexte ctx = contexte.de(pec);
        CalculFacturePec.Calcul c = calcul.calculer(pec, ctx.fuseau());
        Optional<RefusFacturation> refus = ReglesFacturePec.refus(pec.cycle(), pec.accord(), pec.tarifCnam(), c.lignes().size());
        if (refus.isPresent()) throw conflit(refus.get(), pec.accord());
        if (c.lignes().size() != nbSeancesAttendues || c.total().valeur() != totalTtcAttenduMillimes) throw new Conflit("LISTE_SEANCES_CHANGEE");

        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        Instant maintenant = clock.instant();
        boolean essai = !parametres.facturationReelle();
        Ventilation v = CalculFacture.depuisTtc(c.total(), parametres.tauxTvaBp()); // TVA sur le TOTAL, jamais ligne par ligne
        Emission numero = emission.emettre(cabinetId, essai, maintenant, ctx.fuseau()); // le DERNIER verrou
        List<LigneFacturePecVue> ls = c.lignes();
        UUID factureId = UUID.randomUUID();
        Facture f = factures.saveAndFlush(Facture.emettrePec(factureId, pecId, pec.patientId(), pec.responsableId(), ctx.praticienNom(), pec.code(),
                base.code().name(), ls.size(), ls.get(0).dateSeance(), ls.get(ls.size() - 1).dateSeance(), essai, numero.annee(), numero.numero(),
                numero.dateEmission(), parametres.tauxTvaBp(), v.ttc().valeur(), v.ht().valeur(), v.tva().valeur(), ContextePec.nomClient(ctx.patient()),
                ctx.cabinet().nom(), parametres.identifiantFiscal(), parametres.adresse(), acteur().utilisateurId(), maintenant));
        List<FactureSeance> enregistrees = new ArrayList<>();
        for (int i = 0; i < ls.size(); i++) {
            LigneFacturePecVue l = ls.get(i);
            enregistrees.add(lignes.saveAndFlush(FactureSeance.de(UUID.randomUUID(), factureId, l.rendezVousId(), pec.patientId(), i + 1, l.dateSeance(),
                    l.montantTtcMillimes(), maintenant)));
        }
        FacturePecVue vue = vue(f, enregistrees, null);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("numeroAffiche", vue.numeroAffiche());
        details.put("essai", essai);
        details.put("pecId", pecId.toString());
        details.put("nbSeances", ls.size());
        details.put("base", base.code().name());
        details.put("totalTtcMillimes", vue.totalTtcMillimes());
        details.put("tauxTvaBp", vue.tauxTvaBp());
        audit.enregistrer(AuditAction.CREATE_FACTURE, TypeRessource.FACTURE, f.getId(), f.getPatientId(), details);
        return new ResultatGenerationPec(vue, true);
    }

    private static Conflit conflit(RefusFacturation refus, AccordPec accord) {
        if (refus == RefusFacturation.ACCORD_REQUIS) {
            return new ConflitAvecDetails(refus.name(), Map.of("raison", accord == AccordPec.REFUSEE ? "REFUSEE" : "EN_ATTENTE"));
        }
        return new Conflit(refus.name());
    }

    /**
     * Annule une facture CNAM par un AVOIR : montants opposés (reprise sans recalcul), SON PROPRE numéro dans la suite de la facture d'origine (essai ou réelle),
     * origine passée à ANNULEE (son numéro reste utilisé), lignes LIBÉRÉES (les séances peuvent figurer sur une nouvelle facture, avec un nouveau numéro), même
     * transaction. Ordre des verrous : la PEC, puis le compteur. Refusé si la PEC est déposée ou remboursée (le rejet et la correction après dépôt relèvent de S7a), puis si la
     * facture est dans une déclaration (S7a, ADR-032).
     *
     * @throws RessourceIntrouvable 404 : facture CNAM absente du cabinet (une facture de séance : 404 aussi)
     * @throws Conflit              409 FACTURE_DEJA_ANNULEE (déjà annulée, ou la ligne visée est un avoir) ; 409 PEC_VERROUILLEE ; 409 FACTURE_DECLAREE (raison BROUILLON ou FIGEE)
     */
    public FacturePecVue avoir(UUID factureId, MotifAvoir motif) {
        try {
            return transaction.execute(s -> avoirEnTransaction(factureId, motif));
        } catch (DataIntegrityViolationException e) {
            if (Contraintes.violeUnicite(e, Contraintes.AVOIR_ORIGINE)) throw new Conflit("FACTURE_DEJA_ANNULEE"); // filet : un seul avoir par facture
            throw e;
        }
    }

    private FacturePecVue avoirEnTransaction(UUID factureId, MotifAvoir motif) {
        UUID cabinetId = TenantContext.courant();
        UUID pecId = factures.findPecId(factureId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        PecPourFacturation pec = pecs.verrouillerEtLireFacturation(pecId); // le verrou de la PEC, puis (plus bas) le compteur
        Facture origine = factures.findPecByIdAndCabinetId(factureId, cabinetId).orElseThrow(RessourceIntrouvable::new); // relue APRÈS le verrou
        if (origine.getType() == TypeFacture.AVOIR || origine.getStatut() == StatutFacture.ANNULEE) throw new Conflit("FACTURE_DEJA_ANNULEE");
        if (pec.cycle() == CyclePec.DEPOSEE || pec.cycle() == CyclePec.REMBOURSEE) throw new Conflit("PEC_VERROUILLEE");
        // S7a (ADR-032, H7a-8) : une facture qui est dans une déclaration ne s'annule pas tant qu'elle n'en est pas retirée ; lue sous le verrou de la PEC (l'ajout le prend aussi)
        declarations.actuelle(factureId).ifPresent(d -> {
            Map<String, Object> ext = new LinkedHashMap<>();
            ext.put("raison", d.figee() ? "FIGEE" : "BROUILLON");
            ext.put("declarationId", d.id().toString());
            if (d.codeAffiche() != null) ext.put("codeAffiche", d.codeAffiche());
            throw new ConflitAvecDetails("FACTURE_DECLAREE", ext);
        });

        ZoneId fuseau = cabinets.fuseau(cabinetId);
        Instant maintenant = clock.instant();
        Emission numero = emission.emettreAvoir(cabinetId, origine.isEssai(), maintenant, fuseau);
        Ventilation oppose = CalculFacture.avoirDe(new Ventilation(Millimes.de(origine.getTotalTtcMillimes()), Millimes.de(origine.getTotalHtMillimes()),
                Millimes.de(origine.getTotalTvaMillimes())));
        Facture f = Facture.avoirDe(UUID.randomUUID(), origine, numero.annee(), numero.numero(), numero.dateEmission(), motif, oppose.ttc().valeur(),
                oppose.ht().valeur(), oppose.tva().valeur(), acteur().utilisateurId(), maintenant);
        origine.annuler();
        f = factures.saveAndFlush(f);
        for (FactureSeance l : lignes.findByFactureIdAndCabinetIdOrderByRangAsc(origine.getId(), cabinetId)) {
            l.liberer(); // les séances redeviennent facturables (ux_facture_seance_active ne porte que sur les lignes non libérées)
            lignes.saveAndFlush(l);
        }
        FacturePecVue vue = vue(f, List.of(), FormatNumeroDocument.facture(origine.getAnnee(), origine.getNumero(), origine.isEssai()));
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("factureOrigineId", origine.getId().toString());
        details.put("pecId", pecId.toString());
        details.put("motif", motif.name());
        details.put("numeroAffiche", vue.numeroAffiche());
        details.put("essai", f.isEssai());
        details.put("totalTtcMillimes", vue.totalTtcMillimes());
        audit.enregistrer(AuditAction.CREATE_AVOIR, TypeRessource.FACTURE, f.getId(), f.getPatientId(), details);
        return vue;
    }

    /** Données d'une facture CNAM ou d'un avoir à imprimer, auditées (READ_FACTURE) dans la transaction : échec d'audit = échec de la lecture. */
    @Transactional
    public FacturePecVue lire(UUID id) {
        UUID cabinetId = TenantContext.courant();
        Facture f = factures.findPecByIdAndCabinetId(id, cabinetId).orElseThrow(RessourceIntrouvable::new); // une facture de séance : 404, elle se lit par /factures
        FacturePecVue vue = vue(f, lignesDe(f), numeroOrigine(f));
        audit.enregistrer(AuditAction.READ_FACTURE, TypeRessource.FACTURE, f.getId(), f.getPatientId(), Map.of("pecId", f.getPecId().toString()));
        return vue;
    }

    /**
     * Les factures CNAM d'une déclaration à imprimer, DANS L'ORDRE DES IDENTIFIANTS reçus (S7a T6) : mêmes données que {@link #lire}, un nombre CONSTANT de lectures (factures,
     * lignes, factures d'origine des avoirs : une requête chacune, quel que soit le nombre de factures). Audit READ_FACTURE par facture (avec le patient), dans la transaction de
     * l'appelant : échec d'audit = échec de la lecture. 404 si un identifiant est inconnu, d'un autre cabinet, ou n'est pas une facture CNAM.
     */
    @Transactional
    public List<FacturePecVue> lireLot(List<UUID> ids) {
        if (ids.isEmpty()) return List.of();
        UUID cabinetId = TenantContext.courant();
        Map<UUID, Facture> parId = new java.util.HashMap<>();
        factures.findPecByIdInAndCabinetId(ids, cabinetId).forEach(f -> parId.put(f.getId(), f));
        if (parId.size() != new HashSet<>(ids).size()) throw new RessourceIntrouvable();
        Map<UUID, List<FactureSeance>> lignesParFacture = new java.util.HashMap<>();
        lignes.findParFactures(parId.keySet(), cabinetId).forEach(l -> lignesParFacture.computeIfAbsent(l.getFactureId(), k -> new ArrayList<>()).add(l));
        Set<UUID> origines = new HashSet<>();
        parId.values().forEach(f -> {
            if (f.getFactureOrigineId() != null) origines.add(f.getFactureOrigineId());
        });
        Map<UUID, String> numerosOrigine = new java.util.HashMap<>();
        if (!origines.isEmpty()) {
            factures.findPecByIdInAndCabinetId(origines, cabinetId).forEach(o -> numerosOrigine.put(o.getId(), FormatNumeroDocument.facture(o.getAnnee(), o.getNumero(), o.isEssai())));
        }
        List<FacturePecVue> vues = new ArrayList<>();
        for (UUID id : ids) {
            Facture f = parId.get(id);
            List<FactureSeance> ls = f.getType() == TypeFacture.AVOIR ? List.of() : lignesParFacture.getOrDefault(id, List.of());
            vues.add(vue(f, ls, f.getFactureOrigineId() == null ? null : numerosOrigine.get(f.getFactureOrigineId())));
            audit.enregistrer(AuditAction.READ_FACTURE, TypeRessource.FACTURE, f.getId(), f.getPatientId(), Map.of("pecId", f.getPecId().toString()));
        }
        return vues;
    }

    private List<FactureSeance> lignesDe(Facture f) {
        if (f.getType() == TypeFacture.AVOIR) return List.of(); // les lignes sont celles de l'origine
        return lignes.findByFactureIdAndCabinetIdOrderByRangAsc(f.getId(), TenantContext.courant());
    }

    private String numeroOrigine(Facture f) {
        if (f.getFactureOrigineId() == null) return null;
        return factures.findPecByIdAndCabinetId(f.getFactureOrigineId(), TenantContext.courant())
                .map(o -> FormatNumeroDocument.facture(o.getAnnee(), o.getNumero(), o.isEssai())).orElse(null);
    }

    static FacturePecVue vue(Facture f, List<FactureSeance> ls, String numeroOrigine) {
        return new FacturePecVue(f.getId(), f.getType(), f.isEssai(), f.getAnnee(), f.getNumero(),
                FormatNumeroDocument.facture(f.getAnnee(), f.getNumero(), f.isEssai()), f.getStatut(), f.getDateEmission(), f.getPecId(), f.getPecCode(),
                f.getPatientId(), f.getClientNom(), f.getPraticienNom(), BaseFacturation.valueOf(f.getBase()), f.getNbSeances(), f.getDatePremiereSeance(),
                f.getDateDerniereSeance(), f.getTauxTvaBp(), f.getTotalTtcMillimes(), f.getTotalHtMillimes(), f.getTotalTvaMillimes(),
                ls.stream().map(l -> new LigneFacturePecVue(l.getRendezVousId(), l.getDateSeance(), l.getMontantTtcMillimes())).toList(), f.getEmetteurNom(),
                f.getEmetteurIdentifiantFiscal(), f.getEmetteurAdresse(), f.getFactureOrigineId(), numeroOrigine, f.getMotifAvoir());
    }

    static FactureRefVue ref(Facture f) {
        return new FactureRefVue(f.getId(), FormatNumeroDocument.facture(f.getAnnee(), f.getNumero(), f.isEssai()), f.getStatut().name(), f.getType().name(),
                f.isEssai());
    }
}
