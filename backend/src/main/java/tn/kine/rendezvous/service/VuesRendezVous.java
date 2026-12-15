package tn.kine.rendezvous.service;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.StatutRendezVous;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Construit les vues publiques en résolvant patients, praticiens et résumés de PEC PAR LOT (une requête chacun). Un patient devenu
 * indisponible (archivé) garde son rendez-vous visible avec un résumé vide : le front affiche « patient indisponible ». Un praticien
 * désactivé garde ses rendez-vous visibles (ADR-020).
 */
@Component
class VuesRendezVous {

    private final PatientResumeLecture patients;
    private final Praticiens praticiens;
    private final ResumesPec resumesPec;
    private final EncaissementsSeances encaissements;

    VuesRendezVous(PatientResumeLecture patients, Praticiens praticiens, ResumesPec resumesPec, EncaissementsSeances encaissements) {
        this.patients = patients;
        this.praticiens = praticiens;
        this.resumesPec = resumesPec;
        this.encaissements = encaissements;
    }

    List<RendezVousVue> de(UUID cabinetId, List<RendezVous> rendezVous) {
        if (rendezVous.isEmpty()) return List.of();
        Set<UUID> idsPatients = new HashSet<>();
        Set<UUID> idsPraticiens = new HashSet<>();
        Set<UUID> idsPec = new HashSet<>();
        rendezVous.forEach(r -> {
            idsPatients.add(r.getPatientId());
            idsPraticiens.add(r.getPraticienId());
            if (r.getPecId() != null) idsPec.add(r.getPecId());
        });
        Map<UUID, PatientResume> resumesPatients = patients.resumes(idsPatients);
        Map<UUID, PraticienResume> resumesPraticiens = praticiens.resumes(cabinetId, idsPraticiens);
        Map<UUID, ResumePec> pecs = idsPec.isEmpty() ? Map.of() : resumesPec.resumes(idsPec);
        List<UUID> idsEffectues = rendezVous.stream().filter(r -> r.getStatut() == StatutRendezVous.EFFECTUE).map(RendezVous::getId).toList();
        Map<UUID, EncaissementResume> paiements = encaissements.resumes(idsEffectues);
        return rendezVous.stream().map(r -> new RendezVousVue(r.getId(), r.getSerieId(),
                resumesPatients.getOrDefault(r.getPatientId(), new PatientResume(r.getPatientId(), "", "", "", null, false, List.of())),
                resumesPraticiens.getOrDefault(r.getPraticienId(), new PraticienResume(r.getPraticienId(), "", null)),
                r.getDebut(), r.getFin(), r.dureeMinutes(), r.getStatut(), r.getPecId() == null ? null : pecs.get(r.getPecId()),
                r.isHorsAccord(), r.getVersion(), paiements.get(r.getId()))).toList();
    }
}
