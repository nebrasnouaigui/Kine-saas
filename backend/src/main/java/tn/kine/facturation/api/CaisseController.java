package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.facturation.api.EncaissementController.PaiementDto;
import tn.kine.facturation.service.CaisseService;
import tn.kine.facturation.service.VuesFacturation.CaisseVue;

/**
 * Caisse d'un jour (S6a T6). Contrat : openapi.yaml 0.8.0, tag encaissement. Lecture seule : ENCAISSER (KINE et SECRETAIRE, à confirmer : D-50). Réponse
 * {@code Cache-Control: no-store} (données financières et noms de patients). Les DTO sont des {@code record} sans téléphone ni date de naissance ; leur
 * {@code toString()} ne révèle rien.
 */
@RestController
@RequestMapping("/api/v1/caisse")
public class CaisseController {

    @Schema(name = "LigneCaisse")
    public record LigneCaisseDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PaiementDto paiement,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID encaissementId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientNomDto patient) {
        @Override public String toString() { return "LigneCaisseDto[" + paiement.id() + "]"; }
    }

    @Schema(name = "TotauxParMode")
    public record TotauxParModeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long ESPECES,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long CHEQUE,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long VIREMENT) {
        @Override public String toString() { return "TotauxParModeDto"; }
    }

    @Schema(name = "Caisse")
    public record CaisseDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate date,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Totaux NETS par mode : une annulation compte en négatif le jour où elle est saisie") TotauxParModeDto totauxParMode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalGeneralMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Journée du cabinet (bornée, non paginée)") List<LigneCaisseDto> lignes) {
        static CaisseDto de(CaisseVue v) {
            return new CaisseDto(v.date(), new TotauxParModeDto(v.especesMillimes(), v.chequeMillimes(), v.virementMillimes()), v.totalGeneralMillimes(),
                    v.lignes().stream().map(l -> new LigneCaisseDto(PaiementDto.de(l.paiement()), l.encaissementId(), PatientNomDto.de(l.patient()))).toList());
        }

        @Override public String toString() { return "CaisseDto[" + date + "]"; }
    }

    private final CaisseService service;

    public CaisseController(CaisseService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<CaisseDto> lire(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(CaisseDto.de(service.lire(date)));
    }
}
