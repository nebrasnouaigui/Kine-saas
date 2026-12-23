package tn.kine.facturation.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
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
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.PaiementPatient;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.Recu;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.facturation.service.VuesFacturation.CaisseVue;
import tn.kine.facturation.service.VuesFacturation.LigneCaisseVue;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;

/**
 * Caisse d'un jour du cabinet (S6a T6, S6a-4 et S6a-7) : les paiements et les annulations dont la DATE DE SAISIE est ce jour, au fuseau du cabinet (jamais
 * UTC). Une annulation compte en NÉGATIF le jour où elle est saisie ; le jour du paiement d'origine n'est pas touché. Lecture auditée (READ_CAISSE) dans la
 * transaction (échec fermé), donc non {@code readOnly} (ADR-006). Lectures GROUPÉES : le nombre de requêtes ne dépend pas du nombre de lignes. La journée d'un
 * cabinet est bornée par nature, la liste n'est pas paginée (contrat). Aucun nom ni montant dans l'audit.
 */
@Service
public class CaisseService {

    private static final LocalDate MIN = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX = LocalDate.of(2100, 12, 31);

    private final PaiementPatientRepository paiements;
    private final EncaissementRepository encaissements;
    private final VueurEncaissement vueur;
    private final PatientResumeLecture patients;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;

    public CaisseService(PaiementPatientRepository paiements, EncaissementRepository encaissements, VueurEncaissement vueur, PatientResumeLecture patients,
                         CabinetService cabinets, AuditService audit, Clock clock) {
        this.paiements = paiements;
        this.encaissements = encaissements;
        this.vueur = vueur;
        this.patients = patients;
        this.cabinets = cabinets;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * @param date jour demandé, ou {@code null} pour aujourd'hui (au fuseau du cabinet)
     * @throws ValidationMetier 400 {@code date} OUT_OF_RANGE hors de 2000-01-01 à 2100-12-31 (rien n'est audité)
     */
    @Transactional
    public CaisseVue lire(LocalDate date) {
        UUID cabinetId = TenantContext.courant();
        LocalDate jour = date != null ? date : clock.instant().atZone(cabinets.fuseau(cabinetId)).toLocalDate();
        if (jour.isBefore(MIN) || jour.isAfter(MAX)) throw new ValidationMetier("date", "OUT_OF_RANGE");

        List<PaiementPatient> lignes = paiements.findByCabinetIdAndDatePaiementOrderByCreatedAtAscIdAsc(cabinetId, jour);
        Map<UUID, Recu> recus = vueur.recusParPaiement(lignes);
        Map<UUID, UUID> patientParEncaissement = new HashMap<>();
        Map<UUID, PatientResume> resumes = Map.of();
        if (!lignes.isEmpty()) {
            List<UUID> idsEncaissements = new ArrayList<>(new LinkedHashSet<>(lignes.stream().map(PaiementPatient::getEncaissementId).toList()));
            for (Encaissement e : encaissements.findByIdInAndCabinetId(idsEncaissements, cabinetId)) patientParEncaissement.put(e.getId(), e.getPatientId());
            resumes = patients.resumes(new LinkedHashSet<>(patientParEncaissement.values()));
        }

        Millimes especes = Millimes.ZERO;
        Millimes cheque = Millimes.ZERO;
        Millimes virement = Millimes.ZERO;
        List<LigneCaisseVue> vues = new ArrayList<>();
        for (PaiementPatient p : lignes) {
            Millimes signe = p.getType() == TypePaiement.PAIEMENT ? Millimes.de(p.getMontantMillimes()) : Millimes.de(p.getMontantMillimes()).oppose();
            switch (p.getMode()) {
                case ESPECES -> especes = especes.plus(signe);
                case CHEQUE -> cheque = cheque.plus(signe);
                case VIREMENT -> virement = virement.plus(signe);
            }
            UUID patientId = patientParEncaissement.get(p.getEncaissementId());
            PatientResume r = patientId == null ? null : resumes.get(patientId);
            Recu recu = recus.get(p.getId());
            vues.add(new LigneCaisseVue(VueurEncaissement.vuePaiement(p, recu == null ? null : recu.getId()), p.getEncaissementId(),
                    new PatientNomVue(patientId, r == null ? "" : r.nom(), r == null ? "" : r.prenom())));
        }
        Millimes total = especes.plus(cheque).plus(virement);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("date", jour.toString());
        details.put("lignes", vues.size());
        audit.enregistrer(AuditAction.READ_CAISSE, TypeRessource.CAISSE, null, null, details);
        return new CaisseVue(jour, especes.valeur(), cheque.valeur(), virement.valeur(), total.valeur(), vues);
    }
}
