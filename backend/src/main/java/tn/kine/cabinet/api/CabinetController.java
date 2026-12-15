package tn.kine.cabinet.api;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ModificationParametres;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.tenant.TenantContext;

/**
 * Paramètres du cabinet (S3, S6a T1). Contrat : openapi.yaml 0.8.0, tag cabinet. Le cabinet est TOUJOURS celui de la session : aucun identifiant
 * de cabinet dans l'URL ni dans le corps. Les bornes (durée 5 à 480, TVA 0 à 10000, tarif supérieur à 0, longueurs) sont appliquées par le service.
 * Le mode essai ({@code facturationReelle}) est en lecture seule : aucune propriété de la requête ne peut le lever.
 */
@RestController
@RequestMapping("/api/v1/cabinet/parametres")
public class CabinetController {

    @Schema(name = "ParametresCabinet")
    public record ParametresCabinetDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String fuseau,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "5", maximum = "480") int dureeSeanceDefautMinutes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0", maximum = "10000", description = "Taux de TVA en points de base (700 = 7 %)") int tauxTvaBp,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "" + Millimes.MAX_TARIF, description = "Tarif total d'une séance proposé à l'encaissement ; nul = saisi à chaque encaissement") Long tarifSeanceDefautMillimes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 40) String identifiantFiscal,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) String adresse,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Lecture seule : faux = MODE ESSAI (aucune confirmation écrite du comptable)") boolean facturationReelle,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "365", example = "30", description = "Une facture est « en alerte » quand sa dernière séance date de plus de ce nombre de jours (S7a, 30 par défaut) ; ne modifie aucune facture") int seuilAlerteDeclarationJours) {
        static ParametresCabinetDto de(ParametresCabinet p) {
            return new ParametresCabinetDto(p.fuseau(), p.dureeSeanceDefautMinutes(), p.tauxTvaBp(), p.tarifSeanceDefautMillimes(), p.identifiantFiscal(),
                    p.adresse(), p.facturationReelle(), p.seuilAlerteDeclarationJours());
        }
    }

    @Schema(name = "ModifierParametresCabinet", description = "Champs absents ou nuls = inchangés. facturationReelle n'est PAS modifiable par l'API.")
    public record ModifierParametresCabinet(
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "5", maximum = "480") Integer dureeSeanceDefautMinutes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "0", maximum = "10000") Integer tauxTvaBp,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "" + Millimes.MAX_TARIF) Long tarifSeanceDefautMillimes,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 40) String identifiantFiscal,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 200) String adresse,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "365") Integer seuilAlerteDeclarationJours) {
        ModificationParametres modification() {
            return new ModificationParametres(dureeSeanceDefautMinutes, tauxTvaBp, tarifSeanceDefautMillimes, identifiantFiscal, adresse, seuilAlerteDeclarationJours);
        }

        /** Ni identifiant fiscal ni adresse dans une trace : ces valeurs sont saisies par le cabinet. */
        @Override public String toString() { return "ModifierParametresCabinet[]"; }
    }

    private final CabinetService service;

    public CabinetController(CabinetService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('AGENDA_LIRE')")
    public ParametresCabinetDto lire() {
        return ParametresCabinetDto.de(service.parametres(TenantContext.courant()));
    }

    @PatchMapping
    @PreAuthorize("hasAuthority('CABINET_PARAMETRER')")
    public ParametresCabinetDto modifier(@RequestBody ModifierParametresCabinet corps) {
        return ParametresCabinetDto.de(service.modifierParametres(TenantContext.courant(), corps.modification()));
    }
}
