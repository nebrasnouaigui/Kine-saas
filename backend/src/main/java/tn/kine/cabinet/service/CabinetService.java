package tn.kine.cabinet.service;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.FuseauCabinet;
import tn.kine.cabinet.domain.Cabinet;
import tn.kine.cabinet.domain.CabinetRepository;
import tn.kine.commun.duree.ReglesDuree;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;

@Service
public class CabinetService implements FuseauCabinet {

    private static final ZoneId FUSEAU_DEFAUT = ZoneId.of("Africa/Tunis");
    static final String CHAMP_DUREE = "dureeSeanceDefautMinutes";

    private final CabinetRepository repository;
    private final AuditService audit;
    private final Clock clock;

    public CabinetService(CabinetRepository repository, AuditService audit, Clock clock) {
        this.repository = repository;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public CabinetInfo creer(String nom, String fuseau) {
        try {
            ZoneId.of(fuseau);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("fuseau invalide");
        }
        return versInfo(repository.save(new Cabinet(nom, fuseau, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Optional<CabinetInfo> trouver(UUID id) {
        return repository.findById(id).map(CabinetService::versInfo);
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneId fuseau(UUID cabinetId) {
        return repository.findById(cabinetId).map(c -> ZoneId.of(c.getFuseau())).orElse(FUSEAU_DEFAUT);
    }

    /** Paramètres du cabinet donné (le cabinet du principal : les contrôleurs ne passent jamais un identifiant venu de l'URL). */
    @Transactional(readOnly = true)
    public ParametresCabinet parametres(UUID cabinetId) {
        return repository.findById(cabinetId).map(CabinetService::parametres).orElseThrow(RessourceIntrouvable::new);
    }

    /**
     * Modifie les paramètres. Les champs nuls sont inchangés ; si rien ne change réellement, ni écriture ni audit. La durée par défaut
     * n'affecte aucune série ni aucun rendez-vous existant (elle n'est lue qu'à la création d'une série, ADR-022). Audit
     * UPDATE_CABINET_PARAMETRES : {@code details = {champ: {ancien, nouveau}}}, sans donnée de patient.
     */
    @Transactional
    public ParametresCabinet modifierParametres(UUID cabinetId, Integer dureeSeanceDefautMinutes) {
        Cabinet cabinet = repository.findById(cabinetId).orElseThrow(RessourceIntrouvable::new);
        Map<String, Object> details = new LinkedHashMap<>();
        if (dureeSeanceDefautMinutes != null) {
            int nouvelle = ReglesDuree.verifier(dureeSeanceDefautMinutes, CHAMP_DUREE);
            int ancienne = cabinet.getDureeSeanceDefautMinutes();
            if (nouvelle != ancienne) {
                cabinet.definirDureeSeanceDefautMinutes(nouvelle);
                details.put(CHAMP_DUREE, Map.of("ancien", ancienne, "nouveau", nouvelle));
            }
        }
        if (!details.isEmpty()) {
            repository.save(cabinet);
            audit.enregistrer(AuditAction.UPDATE_CABINET_PARAMETRES, TypeRessource.CABINET, cabinet.getId(), null, details);
        }
        return parametres(cabinet);
    }

    private static ParametresCabinet parametres(Cabinet c) {
        return new ParametresCabinet(c.getFuseau(), c.getDureeSeanceDefautMinutes());
    }

    private static CabinetInfo versInfo(Cabinet c) {
        return new CabinetInfo(c.getId(), c.getNom(), c.getFuseau(), c.isActif());
    }
}
