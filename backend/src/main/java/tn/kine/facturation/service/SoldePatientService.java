package tn.kine.facturation.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.domain.TotalPaiement;
import tn.kine.facturation.domain.TypePaiement;
import tn.kine.facturation.service.VuesFacturation.SoldePatientVue;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Solde d'un patient (S6a T7, S6a-3 et S6a-9) : montant non payé (somme des soldes des créances OUVERTES), nombre d'impayés, séances EFFECTUE sans créance
 * OUVERTE (« à encaisser » : le montant est inconnu tant que la créance n'est pas ouverte) et créances dont la part CNAM est à régulariser (signal calculé).
 * 404 UNIFORME pour un patient inconnu, d'un autre cabinet ou archivé : rien d'audité. Lecture auditée (READ_ENCAISSEMENT, avec le patient) dans la
 * transaction : non {@code readOnly} (ADR-006). Lectures groupées : aucun chargement par créance.
 */
@Service
public class SoldePatientService {

    private final EncaissementRepository encaissements;
    private final PaiementPatientRepository paiements;
    private final RendezVousLecture seances;
    private final PatientResumeLecture patients;
    private final AuditService audit;

    public SoldePatientService(EncaissementRepository encaissements, PaiementPatientRepository paiements, RendezVousLecture seances, PatientResumeLecture patients,
                               AuditService audit) {
        this.encaissements = encaissements;
        this.paiements = paiements;
        this.seances = seances;
        this.patients = patients;
        this.audit = audit;
    }

    @Transactional
    public SoldePatientVue lire(UUID patientId) {
        UUID cabinetId = TenantContext.courant();
        patients.resume(patientId).orElseThrow(RessourceIntrouvable::new);

        List<Encaissement> ouvertes = encaissements.findByPatientIdAndCabinetIdAndStatut(patientId, cabinetId, StatutEncaissement.OUVERTE);
        Map<UUID, SeancePourEncaissement> courantes = seances.pourEncaissement(ouvertes.stream().map(Encaissement::getRendezVousId).toList());
        Map<UUID, Millimes> payeParCreance = new java.util.HashMap<>();
        if (!ouvertes.isEmpty()) {
            for (TotalPaiement t : paiements.totaux(ouvertes.stream().map(Encaissement::getId).toList(), cabinetId)) {
                Millimes m = Millimes.de(t.total());
                payeParCreance.merge(t.encaissementId(), t.type() == TypePaiement.PAIEMENT ? m : m.oppose(), Millimes::plus);
            }
        }
        Millimes totalNonPaye = Millimes.ZERO;
        int impayes = 0;
        int aRegulariser = 0;
        Set<UUID> rdvAvecCreanceOuverte = new HashSet<>();
        for (Encaissement e : ouvertes) {
            rdvAvecCreanceOuverte.add(e.getRendezVousId());
            Millimes solde = Millimes.de(e.getResteAChargeMillimes()).moins(payeParCreance.getOrDefault(e.getId(), Millimes.ZERO));
            if (solde.estPositif()) {
                totalNonPaye = totalNonPaye.plus(solde);
                impayes++;
            }
            SeancePourEncaissement courante = courantes.get(e.getRendezVousId());
            if (courante != null && RegularisationCalcul.evaluer(e.getPecId(), e.isHorsAccord(), courante.pecId(), courante.horsAccord()).requise()) aRegulariser++;
        }
        int aEncaisser = (int) seances.effectuesDuPatient(patientId).stream().filter(id -> !rdvAvecCreanceOuverte.contains(id)).count();

        audit.enregistrer(AuditAction.READ_ENCAISSEMENT, TypeRessource.ENCAISSEMENT, null, patientId, Map.of("vue", "SOLDE_PATIENT"));
        return new SoldePatientVue(totalNonPaye.valeur(), impayes, aEncaisser, aRegulariser);
    }
}
