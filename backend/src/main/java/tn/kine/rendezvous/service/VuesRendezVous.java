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
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Construit les vues publiques en résolvant patients et praticiens PAR LOT (une requête chacun). Un patient devenu indisponible (archivé)
 * garde son rendez-vous visible avec un résumé vide : le front affiche « patient indisponible ». Un praticien désactivé garde ses
 * rendez-vous visibles (ADR-020).
 */
@Component
class VuesRendezVous {

    private final PatientResumeLecture patients;
    private final Praticiens praticiens;

    VuesRendezVous(PatientResumeLecture patients, Praticiens praticiens) {
        this.patients = patients;
        this.praticiens = praticiens;
    }

    List<RendezVousVue> de(UUID cabinetId, List<RendezVous> rendezVous) {
        if (rendezVous.isEmpty()) return List.of();
        Set<UUID> idsPatients = new HashSet<>();
        Set<UUID> idsPraticiens = new HashSet<>();
        rendezVous.forEach(r -> {
            idsPatients.add(r.getPatientId());
            idsPraticiens.add(r.getPraticienId());
        });
        Map<UUID, PatientResume> resumesPatients = patients.resumes(idsPatients);
        Map<UUID, PraticienResume> resumesPraticiens = praticiens.resumes(cabinetId, idsPraticiens);
        return rendezVous.stream().map(r -> new RendezVousVue(r.getId(), r.getSerieId(),
                resumesPatients.getOrDefault(r.getPatientId(), new PatientResume(r.getPatientId(), "", "", "", null, false, List.of())),
                resumesPraticiens.getOrDefault(r.getPraticienId(), new PraticienResume(r.getPraticienId(), "", null)),
                r.getDebut(), r.getFin(), r.dureeMinutes(), r.getStatut(), r.getVersion())).toList();
    }
}
