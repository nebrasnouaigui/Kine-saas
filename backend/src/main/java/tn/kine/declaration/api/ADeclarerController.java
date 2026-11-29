package tn.kine.declaration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.declaration.service.ADeclarerService;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerItemVue;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerResumeVue;
import tn.kine.declaration.service.VuesDeclaration.ADeclarerVue;
import tn.kine.declaration.service.VuesDeclaration.LigneVue;

/**
 * Factures à déclarer (S7a lot 1). Contrat : openapi.yaml 0.12.0, tag declaration. Chaque méthode porte la permission NOMMÉE {@code DECLARATION_GERER} (règle ArchUnit R1).
 * Lecture seule. Les DTO sont des {@code record} dont {@code toString()} ne révèle ni nom ni montant. Réponses {@code Cache-Control: no-store}.
 */
@RestController
@RequestMapping("/api/v1")
public class ADeclarerController {

    @Schema(name = "ADeclarerItem", description = "Une ligne de LigneDeclaration plus l'ancienneté. `autreBureau` est toujours faux (les propositions d'un brouillon ne listent que son bureau).")
    public record ADeclarerItemDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID factureId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String numeroAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateEmission,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String clientNom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String pecCode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbSeances,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate datePremiereSeance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateDerniereSeance,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Integer frequenceParSemaine,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTtcMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jours entre la dernière séance de la facture et le jour du cabinet (négatif si la dernière séance est dans le futur)") long ancienneteJours,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Vrai si ancienneteJours est STRICTEMENT supérieure au seuil du cabinet") boolean enAlerte,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean autreBureau) {
        static ADeclarerItemDto de(ADeclarerItemVue v) {
            LigneVue l = v.ligne();
            return new ADeclarerItemDto(l.factureId(), l.numeroAffiche(), l.dateEmission(), l.clientNom(), l.pecId(), l.pecCode(), l.bureauCnam(), l.nbSeances(),
                    l.datePremiereSeance(), l.dateDerniereSeance(), l.frequenceParSemaine(), l.totalTtcMillimes(), v.ancienneteJours(), v.enAlerte(), v.autreBureau());
        }

        @Override public String toString() { return "ADeclarerItemDto[" + factureId + "]"; }
    }

    @Schema(name = "ADeclarer")
    public record ADeclarerDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "365") int seuilJours,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Vrai si le cabinet n'a pas de confirmation écrite du comptable : aucune facture n'est déclarable") boolean modeEssai,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", description = "Factures d'essai non proposées") long nbEssaiIgnorees,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Vrai si la liste est limitée à 500 éléments") boolean tronque,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "0", description = "Entier seulement pour GET /declarations/{id}/factures-proposees ; nul pour GET /factures-a-declarer") Integer nbAutreBureau,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Triés par bureau puis par numéro de facture") List<ADeclarerItemDto> items) {
        static ADeclarerDto de(ADeclarerVue v) {
            return new ADeclarerDto(v.seuilJours(), v.modeEssai(), v.nbEssaiIgnorees(), v.tronque(), v.nbAutreBureau(), v.items().stream().map(ADeclarerItemDto::de).toList());
        }

        @Override public String toString() { return "ADeclarerDto[" + items.size() + "]"; }
    }

    @Schema(name = "ADeclarerResume")
    public record ADeclarerResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int seuilJours,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long nbADeclarer,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") long nbEnAlerte,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean modeEssai) {
        static ADeclarerResumeDto de(ADeclarerResumeVue v) {
            return new ADeclarerResumeDto(v.seuilJours(), v.nbADeclarer(), v.nbEnAlerte(), v.modeEssai());
        }
    }

    private final ADeclarerService service;

    public ADeclarerController(ADeclarerService service) {
        this.service = service;
    }

    private static <T> ResponseEntity<T> ok(T corps) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(corps);
    }

    @GetMapping("/factures-a-declarer")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<ADeclarerDto> lister() {
        return ok(ADeclarerDto.de(service.lister()));
    }

    @GetMapping("/factures-a-declarer/resume")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<ADeclarerResumeDto> resume() {
        return ok(ADeclarerResumeDto.de(service.resume()));
    }

    @GetMapping("/declarations/{id}/factures-proposees")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<ADeclarerDto> proposees(@PathVariable UUID id) {
        return ok(ADeclarerDto.de(service.proposees(id)));
    }
}
