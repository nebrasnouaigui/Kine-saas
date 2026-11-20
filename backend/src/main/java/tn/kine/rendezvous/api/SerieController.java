package tn.kine.rendezvous.api;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.rendezvous.api.AgendaDtos.CreerSerie;
import tn.kine.rendezvous.api.AgendaDtos.SerieCreeeDto;
import tn.kine.rendezvous.api.AgendaDtos.SerieRequest;
import tn.kine.rendezvous.api.AgendaDtos.SimulationSerieDto;
import tn.kine.rendezvous.service.SerieService;

/** Séries de séances (S3). Contrat : openapi.yaml v0.5, tag agenda. Chaque méthode porte sa permission (règle ArchUnit R1). */
@RestController
@RequestMapping("/api/v1/series")
public class SerieController {

    private final SerieService service;

    public SerieController(SerieService service) {
        this.service = service;
    }

    @PostMapping("/simulation")
    @PreAuthorize("hasAuthority('AGENDA_ECRIRE')")
    public SimulationSerieDto simuler(@Valid @RequestBody SerieRequest corps) {
        return SimulationSerieDto.de(service.simuler(corps.demande()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('AGENDA_ECRIRE')")
    public SerieCreeeDto creer(@Valid @RequestBody CreerSerie corps) {
        return SerieCreeeDto.de(service.creer(corps.demande(), corps.conflit()));
    }
}
