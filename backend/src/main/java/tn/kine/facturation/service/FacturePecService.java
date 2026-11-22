package tn.kine.facturation.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.service.CalculFacture.Ventilation;
import tn.kine.facturation.service.SelectionSeancesFacturables.NonFacturable;
import tn.kine.facturation.service.SelectionSeancesFacturables.Resultat;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturePec.FacturationPecVue;
import tn.kine.facturation.service.VuesFacturePec.LigneFacturePecVue;
import tn.kine.facturation.service.VuesFacturePec.SeanceNonFacturableVue;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeanceEffectuee;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Facture CNAM d'une PEC (S6b, ADR-029). Lot 1 : l'APERÇU seulement, en lecture : rien n'est écrit (ni numéro, ni ligne), aucun verrou. La lecture est auditée
 * (READ_FACTURATION_PEC, avec le patient) dans la même transaction : échec d'audit = échec de la lecture, donc non {@code readOnly} (ADR-006). 404 uniforme pour
 * une PEC inconnue, d'un autre cabinet, ou dont le patient est archivé (rien d'audité). Les montants sont des millimes entiers ; le total est la SOMME des lignes
 * et la TVA est calculée sur le TOTAL (jamais ligne par ligne). Aucun nom ni montant dans l'audit ni dans les logs.
 */
@Service
public class FacturePecService {

    private final PecLecture pecs;
    private final RendezVousLecture seances;
    private final EncaissementRepository encaissements;
    private final PatientResumeLecture patients;
    private final Praticiens praticiens;
    private final CabinetService cabinets;
    private final BaseFacturePec base;
    private final AuditService audit;

    public FacturePecService(PecLecture pecs, RendezVousLecture seances, EncaissementRepository encaissements, PatientResumeLecture patients,
                             Praticiens praticiens, CabinetService cabinets, BaseFacturePec base, AuditService audit) {
        this.pecs = pecs;
        this.seances = seances;
        this.encaissements = encaissements;
        this.patients = patients;
        this.praticiens = praticiens;
        this.cabinets = cabinets;
        this.base = base;
        this.audit = audit;
    }

    /** @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible */
    @Transactional
    public FacturationPecVue apercu(UUID pecId) {
        UUID cabinetId = TenantContext.courant();
        PecPourFacturation pec = pecs.lireFacturation(pecId);
        PatientResume patient = patients.resumes(List.of(pec.patientId())).get(pec.patientId());
        if (patient == null) throw new RessourceIntrouvable(); // fiche archivée ou indisponible : pas d'aperçu avec un nom vide
        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        ZoneId fuseau = ZoneId.of(parametres.fuseau());

        List<SeanceEffectuee> effectuees = seances.effectuesDeLaPec(pecId);
        Set<UUID> horsCnam = new HashSet<>();
        if (!effectuees.isEmpty()) horsCnam.addAll(encaissements.rendezVousSansPec(effectuees.stream().map(SeanceEffectuee::id).toList(), cabinetId));
        Resultat selection = SelectionSeancesFacturables.selectionner(effectuees.stream().map(s -> new Seance(s.id(), s.debut(), s.horsAccord())).toList(),
                pec.autorisees(), horsCnam);

        Millimes tarif = pec.tarifCnam().orElse(Millimes.ZERO);
        Millimes total = Millimes.ZERO;
        List<LigneFacturePecVue> lignes = new ArrayList<>();
        for (Seance s : selection.facturables()) {
            Millimes ligne = base.montantTtc(s, tarif);
            total = total.plus(ligne);
            lignes.add(new LigneFacturePecVue(s.rendezVousId(), jour(s, fuseau), ligne.valeur()));
        }
        List<SeanceNonFacturableVue> exclues = new ArrayList<>();
        for (NonFacturable n : selection.nonFacturables()) exclues.add(new SeanceNonFacturableVue(n.seance().rendezVousId(), jour(n.seance(), fuseau), n.raison()));
        Ventilation v = CalculFacture.depuisTtc(total, parametres.tauxTvaBp());

        Optional<RefusFacturation> refus = ReglesFacturePec.refus(pec.cycle(), pec.accord(), pec.tarifCnam(), lignes.size());
        PraticienResume praticien = praticiens.resumes(cabinetId, List.of(pec.responsableId())).get(pec.responsableId());
        FacturationPecVue vue = new FacturationPecVue(pecId, new PatientNomVue(patient.id(), patient.nom(), patient.prenom()), pec.code(),
                praticien == null ? "" : (praticien.prenom() + " " + praticien.nom()).strip(), base.code(),
                pec.tarifCnam().map(Millimes::valeur).orElse(null), refus.isEmpty(), refus.orElse(null), null, lignes, exclues, v.ttc().valeur(),
                v.ht().valeur(), v.tva().valeur(), parametres.tauxTvaBp(), pec.compteurs().faites(), pec.compteurs().planifiees(), pec.compteurs().restantes(),
                List.of()); // factureActive et signaux : lot 2 (aucune facture n'existe encore)
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("nbFacturables", lignes.size());
        details.put("nbNonFacturables", exclues.size());
        details.put("generable", refus.isEmpty());
        audit.enregistrer(AuditAction.READ_FACTURATION_PEC, TypeRessource.PEC, pecId, pec.patientId(), details);
        return vue;
    }

    private static LocalDate jour(Seance s, ZoneId fuseau) {
        return s.debut().atZone(fuseau).toLocalDate();
    }
}
