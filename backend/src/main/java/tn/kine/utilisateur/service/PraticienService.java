package tn.kine.utilisateur.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.domain.Utilisateur;
import tn.kine.utilisateur.domain.UtilisateurRepository;

/** Implémentation du port {@link Praticiens}. Lecture seule, non auditée (aucune donnée patient). */
@Service
@Transactional(readOnly = true)
public class PraticienService implements Praticiens {

    private final UtilisateurRepository repository;

    public PraticienService(UtilisateurRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<PraticienResume> actifs(UUID cabinetId) {
        return repository.findAllByCabinetIdAndRoleAndActifTrueOrderByNomAscPrenomAsc(cabinetId, Role.KINE).stream()
                .map(PraticienService::resume).toList();
    }

    @Override
    public Map<UUID, PraticienResume> resumes(UUID cabinetId, Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<UUID, PraticienResume> resultat = new LinkedHashMap<>();
        repository.findAllByCabinetIdAndIdIn(cabinetId, ids).stream().filter(u -> u.getRole() == Role.KINE)
                .forEach(u -> resultat.put(u.getId(), resume(u)));
        return resultat;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void verrouiller(UUID cabinetId, UUID praticienId) {
        repository.verrouillerParIdEtCabinet(praticienId, cabinetId);
    }

    private static PraticienResume resume(Utilisateur u) {
        return new PraticienResume(u.getId(), u.getNom(), u.getPrenom());
    }
}
