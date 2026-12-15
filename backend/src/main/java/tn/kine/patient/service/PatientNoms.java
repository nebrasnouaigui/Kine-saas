package tn.kine.patient.service;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.service.NomsPatients;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.domain.PatientRepository;

/**
 * Port {@link NomsPatients} du journal d'audit (S1 critères 8 à 10) : « Nom Prénom » calculé à la LECTURE, jamais stocké. Requête de
 * PROJECTION (aucune colonne chiffrée chargée), filtrée par cabinet ET par {@code @TenantId}. Échec fermé : si le cabinet demandé n'est
 * pas celui du contexte courant, la carte est vide. Un patient archivé, inexistant ou d'un autre cabinet est absent de la carte
 * (le journal affiche alors « patient indisponible »). Format identique à {@code NomsUtilisateurs}.
 */
@Service
public class PatientNoms implements NomsPatients {

    private final PatientRepository patients;

    public PatientNoms(PatientRepository patients) {
        this.patients = patients;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> noms(UUID cabinetId, Collection<UUID> patientIds) {
        if (cabinetId == null || patientIds == null || patientIds.isEmpty() || !cabinetId.equals(TenantContext.courant())) {
            return Map.of();
        }
        Map<UUID, String> resultat = new HashMap<>();
        patients.trouverNoms(cabinetId, patientIds).forEach(n -> resultat.put(n.id(), n.nom() + " " + n.prenom()));
        return resultat;
    }
}
