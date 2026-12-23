package tn.kine.facturation.api;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.StatutEncaissement;
import tn.kine.facturation.service.AvertissementEncaissement;
import tn.kine.facturation.service.EncaissementService;
import tn.kine.facturation.service.FactureService;
import tn.kine.facturation.service.VuesFacturation.ResultatEmission;
import tn.kine.facturation.service.MotifRegularisation;
import tn.kine.facturation.service.Regularisation;
import tn.kine.facturation.service.TypeDocument;
import tn.kine.facturation.service.VuesFacturation.EncaissementVue;
import tn.kine.facturation.service.VuesFacturation.FactureRefVue;
import tn.kine.facturation.service.VuesFacturation.PaiementVue;
import tn.kine.facturation.service.VuesFacturation.PageEncaissementsVue;
import tn.kine.facturation.service.VuesFacturation.ResultatOuverture;

/**
 * Encaissement d'une séance (S6a T2). Contrat : openapi.yaml 0.8.0, tag encaissement. Chaque méthode porte sa permission (règle ArchUnit R1) ; les
 * réponses portent {@code Cache-Control: no-store} (données financières et nom du patient). Les DTO sont des {@code record} : aucune entité exposée ;
 * leur {@code toString()} ne révèle ni nom ni montant. La part CNAM n'est JAMAIS acceptée en entrée : le serveur la calcule.
 */
@RestController
@RequestMapping("/api/v1/encaissements")
public class EncaissementController {

    @Schema(name = "OuvrirEncaissement")
    public record OuvrirEncaissement(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) @NotNull UUID rendezVousId,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1",
                    maximum = "" + Millimes.MAX_TARIF, description = "Absent = tarif par défaut du cabinet ; sans défaut = 400 REQUIRED ; plafond 100 000 DT") @Min(1) @Max(Millimes.MAX_TARIF) Long tarifTotalMillimes) {
        @Override public String toString() { return "OuvrirEncaissement[" + rendezVousId + "]"; }
    }

    @Schema(name = "Paiement")
    public record PaiementDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"PAIEMENT", "ANNULATION"}) String type,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long montantMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ModePaiement mode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Jour de saisie (fuseau du cabinet)") LocalDate datePaiement,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Renseigné pour une ANNULATION") UUID annulePaiementId,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Reçu du paiement (nul pour une ANNULATION et pour un document FACTURE)") UUID recuId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant createdAt) {
        static PaiementDto de(PaiementVue v) {
            return new PaiementDto(v.id(), v.type(), v.montantMillimes(), v.mode(), v.datePaiement(), v.annulePaiementId(), v.recuId(), v.createdAt());
        }
    }

    @Schema(name = "RefDeclaration", description = "La déclaration active qui contient la facture.")
    public record RefDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Nul pour un brouillon") String codeAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"BROUILLON", "CONFIRMEE", "DEPOSEE", "TERMINEE"}) String statut,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Jour de dépôt de la déclaration ; nul tant qu'elle n'est ni DEPOSEE ni TERMINEE (D-168)") java.time.LocalDate dateDepot) {
        static RefDeclarationDto de(tn.kine.facturation.service.DeclarationDeFacture.RefDeclaration r) {
            return r == null ? null : new RefDeclarationDto(r.id(), r.codeAffiche(), r.statut(), r.dateDepot());
        }
    }

    @Schema(name = "FactureRef")
    public record FactureRefDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "E-0001/2026") String numeroAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"EMISE", "ANNULEE"}) String statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, allowableValues = {"FACTURE", "AVOIR"}) String type,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean essai,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Déclaration ACTIVE qui contient cette facture (S7a, additif) ; nulle sinon, y compris après un retrait") RefDeclarationDto declaration) {
        static FactureRefDto de(FactureRefVue v) {
            return v == null ? null : new FactureRefDto(v.id(), v.numeroAffiche(), v.statut(), v.type(), v.essai(), RefDeclarationDto.de(v.declaration()));
        }
    }

    @Schema(name = "Regularisation")
    public record RegularisationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) boolean requise,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.REQUIRED, description = "Nul si requise est faux") MotifRegularisation motif) {
        static RegularisationDto de(Regularisation r) {
            return new RegularisationDto(r.requise(), r.motif());
        }
    }

    @Schema(name = "Encaissement")
    public record EncaissementDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long version,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID rendezVousId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) PatientNomDto patient,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Figé à l'ouverture ; nul pour un patient hors CNAM") UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Figé à l'ouverture ; séance hors accord (jamais de part CNAM)") boolean horsAccord,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant debutSeance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Figé à l'ouverture") long tarifTotalMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "0 sans PEC ou séance hors accord ; l'écran ne l'affiche que si elle est supérieure à 0") long partCnamMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long resteAChargeMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Paiements moins annulations") long totalPayeMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long soldeMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutEncaissement statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) TypeDocument typeDocument,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<PaiementDto> paiements,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) FactureRefDto facture,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Facture CNAM ACTIVE qui porte la séance (S6b) ; nul si la séance n'est pas facturée à la CNAM, y compris après l'avoir") FactureRefDto factureCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) RegularisationDto regularisation,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AvertissementEncaissement> avertissements) {
        static EncaissementDto de(EncaissementVue v) {
            return new EncaissementDto(v.id(), v.version(), v.rendezVousId(), PatientNomDto.de(v.patient()), v.pecId(), v.horsAccord(), v.debutSeance(),
                    v.tarifTotalMillimes(), v.partCnamMillimes(), v.resteAChargeMillimes(), v.totalPayeMillimes(), v.soldeMillimes(), v.statut(),
                    v.typeDocument(), v.paiements().stream().map(PaiementDto::de).toList(), FactureRefDto.de(v.facture()),
                    FactureRefDto.de(v.factureCnam()), RegularisationDto.de(v.regularisation()), v.avertissements());
        }

        @Override public String toString() { return "EncaissementDto[" + id + "]"; }
    }

    @Schema(name = "PageEncaissement")
    public record PageEncaissementDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<EncaissementDto> content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements) {
        static PageEncaissementDto de(PageEncaissementsVue v) {
            return new PageEncaissementDto(v.content().stream().map(EncaissementDto::de).toList(), v.page(), v.size(), v.totalElements());
        }

        @Override public String toString() { return "PageEncaissementDto[" + page + "]"; }
    }

    @Schema(name = "CorrigerRequest")
    public record CorrigerRequest(
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, minimum = "1", maximum = "" + Millimes.MAX_TARIF, description = "Nul = tarif inchangé") @Min(1) @Max(Millimes.MAX_TARIF) Long tarifTotalMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Version de l'encaissement") @NotNull Long version) {
        @Override public String toString() { return "CorrigerRequest"; }
    }

    private final EncaissementService service;
    private final FactureService factures;

    public EncaissementController(EncaissementService service, FactureService factures) {
        this.service = service;
        this.factures = factures;
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ENCAISSER')")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Déjà ouvert", content = @Content(schema = @Schema(implementation = EncaissementDto.class))),
            @ApiResponse(responseCode = "201", description = "Ouvert (ou rouvert)", content = @Content(schema = @Schema(implementation = EncaissementDto.class)))})
    public ResponseEntity<EncaissementDto> ouvrir(@Valid @RequestBody OuvrirEncaissement corps) {
        ResultatOuverture r = service.ouvrir(corps.rendezVousId(), corps.tarifTotalMillimes());
        return ResponseEntity.status(r.cree() ? HttpStatus.CREATED : HttpStatus.OK).cacheControl(CacheControl.noStore()).body(EncaissementDto.de(r.encaissement()));
    }

    /** Impayés du cabinet (soldeRestant vrai) ou toutes les créances, paginés ; audit LIST_IMPAYES. */
    @GetMapping
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<PageEncaissementDto> lister(@RequestParam(defaultValue = "false") boolean soldeRestant, @RequestParam(required = false) UUID patientId,
                                                      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(PageEncaissementDto.de(service.impayes(soldeRestant, patientId, page, size)));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    public ResponseEntity<EncaissementDto> lire(@PathVariable UUID id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(EncaissementDto.de(service.lire(id)));
    }

    /** Re-fige l'instantané (ENCAISSEMENT_ANNULER) : refusé tant qu'un paiement non annulé ou une facture active existe. */
    @PostMapping("/{id}/corriger")
    @PreAuthorize("hasAuthority('ENCAISSEMENT_ANNULER')")
    public ResponseEntity<EncaissementDto> corriger(@PathVariable UUID id, @Valid @RequestBody CorrigerRequest corps) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(EncaissementDto.de(service.corriger(id, corps.tarifTotalMillimes(), corps.version())));
    }

    /** Émet la facture de la séance (document FACTURE), idempotent : 201 à la première émission, 200 ensuite (aucun numéro consommé). Sans corps. */
    @PostMapping("/{id}/facture")
    @PreAuthorize("hasAuthority('ENCAISSER')")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Déjà émise", content = @Content(schema = @Schema(implementation = FactureDto.class))),
            @ApiResponse(responseCode = "201", description = "Émise", content = @Content(schema = @Schema(implementation = FactureDto.class)))})
    public ResponseEntity<FactureDto> emettreFacture(@PathVariable UUID id) {
        ResultatEmission r = factures.emettre(id);
        return ResponseEntity.status(r.cree() ? HttpStatus.CREATED : HttpStatus.OK).cacheControl(CacheControl.noStore()).body(FactureDto.de(r.facture()));
    }
}
