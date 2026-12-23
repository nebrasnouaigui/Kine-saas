package tn.kine.rendezvous.api;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.rendezvous.api.AgendaDtos.ChangerStatut;
import tn.kine.rendezvous.api.AgendaDtos.ModifierRendezVous;
import tn.kine.rendezvous.api.AgendaDtos.RattacherRendezVous;
import tn.kine.rendezvous.api.AgendaDtos.RendezVousDto;
import tn.kine.rendezvous.service.RendezVousService;

/** Rendez-vous (S3). Contrat : openapi.yaml v0.5, tag agenda. Chaque méthode porte sa permission (règle ArchUnit R1). */
@RestController
@RequestMapping("/api/v1/rendez-vous")
public class RendezVousController {

    private final RendezVousService service;

    public RendezVousController(RendezVousService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AGENDA_LIRE')")
    public List<RendezVousDto> lister(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) UUID praticienId,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(defaultValue = "true") boolean inclureInactifs) {
        return service.lister(from, to, praticienId, patientId, inclureInactifs).stream().map(RendezVousDto::de).toList();
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('AGENDA_ECRIRE')")
    public RendezVousDto modifier(@PathVariable UUID id, @Valid @RequestBody ModifierRendezVous corps) {
        return RendezVousDto.de(service.modifier(id, corps.modification()));
    }

    @PutMapping("/{id}/statut")
    @PreAuthorize("hasAuthority('AGENDA_ECRIRE') and (!#corps.confirmer() or hasAuthority('PRISE_EN_CHARGE_ECRIRE'))")
    public RendezVousDto changerStatut(@PathVariable UUID id, @Valid @RequestBody ChangerStatut corps) {
        return RendezVousDto.de(service.changerStatut(id, corps.statut(), corps.version(), corps.confirmer()));
    }

    /** S4-19 : rattacher ou détacher UN rendez-vous d'une PEC, y compris après la séance. */
    @PutMapping("/{id}/pec")
    @PreAuthorize("hasAuthority('AGENDA_ECRIRE') and hasAuthority('PRISE_EN_CHARGE_LIRE') and (!#corps.confirmer() or hasAuthority('PRISE_EN_CHARGE_ECRIRE'))")
    public RendezVousDto rattacher(@PathVariable UUID id, @Valid @RequestBody RattacherRendezVous corps) {
        return RendezVousDto.de(service.rattacher(id, corps.pecId(), corps.confirmer(), corps.version()));
    }
}
