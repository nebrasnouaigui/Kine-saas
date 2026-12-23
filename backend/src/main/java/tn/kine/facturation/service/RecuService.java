package tn.kine.facturation.service;

import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.PaiementPatient;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.Recu;
import tn.kine.facturation.domain.RecuRepository;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturation.RecuVue;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Lecture d'un reçu à imprimer (S6a T4), auditée (READ_RECU) dans la même transaction : échec d'audit = échec de la lecture, donc non {@code readOnly}
 * (ADR-006). 404 uniforme pour un reçu inconnu, d'un autre cabinet, ou dont le patient est archivé (rien d'audité).
 */
@Service
public class RecuService {

    private final RecuRepository recus;
    private final PaiementPatientRepository paiements;
    private final EncaissementRepository encaissements;
    private final RendezVousLecture seances;
    private final VueurEncaissement vueur;
    private final AuditService audit;

    public RecuService(RecuRepository recus, PaiementPatientRepository paiements, EncaissementRepository encaissements, RendezVousLecture seances,
                       VueurEncaissement vueur, AuditService audit) {
        this.recus = recus;
        this.paiements = paiements;
        this.encaissements = encaissements;
        this.seances = seances;
        this.vueur = vueur;
        this.audit = audit;
    }

    @Transactional
    public RecuVue lire(UUID id) {
        UUID cabinetId = TenantContext.courant();
        Recu recu = recus.findByIdAndCabinetId(id, cabinetId).orElseThrow(RessourceIntrouvable::new);
        PaiementPatient paiement = paiements.findByIdAndCabinetId(recu.getPaiementId(), cabinetId).orElseThrow(RessourceIntrouvable::new);
        Encaissement e = encaissements.findByIdAndCabinetId(paiement.getEncaissementId(), cabinetId).orElseThrow(RessourceIntrouvable::new);
        PatientNomVue patient = vueur.patientOu404(e.getPatientId());
        SeancePourEncaissement seance = seances.pourEncaissement(e.getRendezVousId()).orElse(null);
        RecuVue vue = PaiementService.vueRecu(recu, paiement, patient, seance);
        audit.enregistrer(AuditAction.READ_RECU, TypeRessource.RECU, recu.getId(), e.getPatientId(), Map.of());
        return vue;
    }
}
