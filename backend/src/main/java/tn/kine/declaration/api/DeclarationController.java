package tn.kine.declaration.api;

import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.kine.declaration.domain.StatutDeclaration;
import tn.kine.facturation.api.FacturePecDto;
import tn.kine.facturation.api.MemoireSeancesDto;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.declaration.service.ImpressionsDeclarationService;
import tn.kine.declaration.service.DeclarationService;
import tn.kine.declaration.service.TransitionsDeclarationService;
import tn.kine.declaration.service.VuesDeclaration.AvertissementDeclaration;
import tn.kine.declaration.service.VuesDeclaration.CodeVue;
import tn.kine.declaration.service.VuesDeclaration.DeclarationResumeVue;
import tn.kine.declaration.service.VuesDeclaration.DeclarationVue;
import tn.kine.declaration.service.VuesDeclaration.LigneVue;
import tn.kine.declaration.service.VuesDeclaration.PageDeclarationsVue;
import tn.kine.declaration.service.VuesDeclaration.ResumeVue;

/**
 * Déclaration CNAM (S7a). Contrat : openapi.yaml 0.12.0, tag declaration. Chaque méthode porte la permission NOMMÉE {@code DECLARATION_GERER} (jamais un rôle : ouvrir ces
 * routes à un autre rôle est une ligne de {@code Permissions}, règle ArchUnit R1). Aucune route DELETE : un lien retiré est conservé. Les DTO sont des {@code record} :
 * aucune entité exposée ; leur {@code toString()} ne révèle ni nom ni montant. Réponses {@code Cache-Control: no-store}. Le cabinet est TOUJOURS celui de la session.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class DeclarationController {

    @Schema(name = "BureauDeclarationRequest")
    public record BureauDeclarationRequest(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1, maxLength = 10, example = "99", description = "Code du bureau CNAM (espaces de début et de fin ignorés)")
            @NotBlank String bureauCnam) {
        @Override public String toString() { return "BureauDeclarationRequest[]"; }
    }

    @Schema(name = "AjouterFacturesDeclaration")
    public record AjouterFacturesDeclaration(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Identifiants de FACTURES (1 à 50, hors de cet intervalle 400 OUT_OF_RANGE) ; un doublon est compté une fois")
            @NotNull List<UUID> factureIds) {
        @Override public String toString() { return "AjouterFacturesDeclaration[]"; }
    }

    @Schema(name = "DepotDeclarationRequest")
    public record DepotDeclarationRequest(
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Jour du dépôt ; défaut le jour du cabinet ; ni dans le futur ni avant le jour de la confirmation (400 OUT_OF_RANGE, params min et max)")
            LocalDate dateDepot) {
        @Override public String toString() { return "DepotDeclarationRequest[]"; }
    }

    @Schema(name = "CodeDeclaration")
    public record CodeDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "2026") int annee,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", maximum = "12") int mois,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "1", description = "Suite annuelle du cabinet, sans trou") int numero) {
        static CodeDeclarationDto de(CodeVue c) {
            return c == null ? null : new CodeDeclarationDto(c.annee(), c.mois(), c.numero());
        }
    }

    @Schema(name = "ResumeDeclaration", description = "Totaux CALCULÉS à chaque lecture (somme des factures liées non retirées). La TVA est la SOMME des TVA des factures (hypothèse H7a-5 à confirmer).")
    public record ResumeDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int nbFactures,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTtcMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalHtMillimes,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTvaMillimes) {
        static ResumeDeclarationDto de(ResumeVue r) {
            return new ResumeDeclarationDto(r.nbFactures(), r.totalTtcMillimes(), r.totalHtMillimes(), r.totalTvaMillimes());
        }

        @Override public String toString() { return "ResumeDeclarationDto[" + nbFactures + "]"; }
    }

    @Schema(name = "LigneDeclaration", description = "Une facture de la déclaration. `clientNom` est le nom copié sur la facture ; aucune autre donnée du patient.")
    public record LigneDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID factureId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "0001/2026") String numeroAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateEmission,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String clientNom,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID pecId,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, example = "99/2026/0001") String pecCode,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Bureau de la PEC (valeur courante)") String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int nbSeances,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate datePremiereSeance,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) LocalDate dateDerniereSeance,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Fréquence PRESCRITE de la PEC (valeur courante, 1 à 7) ; nulle si non renseignée") Integer frequenceParSemaine,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTtcMillimes) {
        static LigneDeclarationDto de(LigneVue l) {
            return new LigneDeclarationDto(l.factureId(), l.numeroAffiche(), l.dateEmission(), l.clientNom(), l.pecId(), l.pecCode(), l.bureauCnam(), l.nbSeances(),
                    l.datePremiereSeance(), l.dateDerniereSeance(), l.frequenceParSemaine(), l.totalTtcMillimes());
        }

        @Override public String toString() { return "LigneDeclarationDto[" + factureId + "]"; }
    }

    @Schema(name = "Declaration")
    public record DeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Nul tant que la déclaration est BROUILLON (attribué à la confirmation, lot 2)") CodeDeclarationDto code,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, example = "DEC/11/2026/001", description = "DEC/MM/AAAA/NNN ; nul pour un brouillon") String codeAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutDeclaration statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<AvertissementDeclaration> avertissements,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant creeeLe,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED, description = "Nom de l'utilisateur qui a créé la déclaration (nul s'il n'est plus résolu)") String creeParNom,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant confirmeeLe,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) LocalDate dateDepot,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) Instant termineeLe,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) ResumeDeclarationDto resume,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, description = "Triées par numéro de facture (année puis numéro)") List<LigneDeclarationDto> lignes) {
        static DeclarationDto de(DeclarationVue v) {
            return new DeclarationDto(v.id(), CodeDeclarationDto.de(v.code()), v.codeAffiche(), v.statut(), v.bureauCnam(), v.avertissements(), v.creeeLe(), v.creeParNom(),
                    v.confirmeeLe(), v.dateDepot(), v.termineeLe(), ResumeDeclarationDto.de(v.resume()), v.lignes().stream().map(LigneDeclarationDto::de).toList());
        }

        @Override public String toString() { return "DeclarationDto[" + id + "]"; }
    }

    @Schema(name = "DeclarationResume")
    public record DeclarationResumeDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) UUID id,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) CodeDeclarationDto code,
            @Schema(nullable = true, requiredMode = Schema.RequiredMode.NOT_REQUIRED) String codeAffiche,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) StatutDeclaration statut,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) String bureauCnam,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Instant creeeLe,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED, minimum = "0") int nbFactures,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalTtcMillimes) {
        static DeclarationResumeDto de(DeclarationResumeVue v) {
            return new DeclarationResumeDto(v.id(), CodeDeclarationDto.de(v.code()), v.codeAffiche(), v.statut(), v.bureauCnam(), v.creeeLe(), v.nbFactures(), v.totalTtcMillimes());
        }

        @Override public String toString() { return "DeclarationResumeDto[" + id + "]"; }
    }

    @Schema(name = "PageDeclarations")
    public record PageDeclarationsDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<DeclarationResumeDto> content,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int page,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int size,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) long totalElements) {
        static PageDeclarationsDto de(PageDeclarationsVue v) {
            return new PageDeclarationsDto(v.content().stream().map(DeclarationResumeDto::de).toList(), v.page(), v.size(), v.totalElements());
        }
    }

    @Schema(name = "FacturesImprimablesDeclaration", description = "La déclaration (identique à l'écran) et les données de ses factures à imprimer, dans l'ordre des numéros.")
    public record FacturesImprimablesDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) DeclarationDto declaration,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<FacturePecDto> factures) {
        static FacturesImprimablesDeclarationDto de(ImpressionsDeclarationService.FacturesImprimablesVue v) {
            return new FacturesImprimablesDeclarationDto(DeclarationDto.de(v.declaration()), v.factures().stream().map(FacturePecDto::de).toList());
        }

        @Override public String toString() { return "FacturesImprimablesDeclarationDto[" + declaration.id() + "]"; }
    }

    @Schema(name = "MemoiresImprimablesDeclaration", description = "La déclaration (identique à l'écran) et un mémoire de séances par PEC, dans l'ordre des numéros de facture.")
    public record MemoiresImprimablesDeclarationDto(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) DeclarationDto declaration,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) List<MemoireSeancesDto> memoires) {
        static MemoiresImprimablesDeclarationDto de(ImpressionsDeclarationService.MemoiresImprimablesVue v) {
            return new MemoiresImprimablesDeclarationDto(DeclarationDto.de(v.declaration()), v.memoires().stream().map(MemoireSeancesDto::de).toList());
        }

        @Override public String toString() { return "MemoiresImprimablesDeclarationDto[" + declaration.id() + "]"; }
    }

    private final DeclarationService service;
    private final TransitionsDeclarationService transitions;
    private final ImpressionsDeclarationService impressions;

    public DeclarationController(DeclarationService service, TransitionsDeclarationService transitions, ImpressionsDeclarationService impressions) {
        this.service = service;
        this.transitions = transitions;
        this.impressions = impressions;
    }

    private static <T> ResponseEntity<T> ok(T corps) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(corps);
    }

    @PostMapping("/declarations")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    @ApiResponse(responseCode = "201", description = "La déclaration créée (BROUILLON)", content = @Content(schema = @Schema(implementation = DeclarationDto.class)))
    public ResponseEntity<DeclarationDto> creer(@Valid @RequestBody BureauDeclarationRequest corps) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(DeclarationDto.de(service.creer(corps.bureauCnam())));
    }

    @GetMapping("/declarations")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<PageDeclarationsDto> lister(@RequestParam(required = false) StatutDeclaration statut, @RequestParam(defaultValue = "0") @Min(0) @Max(10000) int page,
                                                      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ok(PageDeclarationsDto.de(service.lister(statut, page, size)));
    }

    @GetMapping("/declarations/{id}")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> lire(@PathVariable UUID id) {
        return ok(DeclarationDto.de(service.lire(id)));
    }

    /** Ajout atomique de 1 à 50 factures à un brouillon (tout ou rien) ; 200 avec la déclaration à jour. */
    @PostMapping("/declarations/{id}/factures")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> ajouter(@PathVariable UUID id, @Valid @RequestBody AjouterFacturesDeclaration corps) {
        return ok(DeclarationDto.de(service.ajouter(id, corps.factureIds())));
    }

    /** Aucun verbe DELETE : le lien est conservé, marqué retiré (POST). */
    @PostMapping("/declarations/{id}/factures/{factureId}/retrait")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> retirer(@PathVariable UUID id, @PathVariable UUID factureId) {
        return ok(DeclarationDto.de(service.retirer(id, factureId)));
    }

    @PutMapping("/declarations/{id}/bureau")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> changerBureau(@PathVariable UUID id, @Valid @RequestBody BureauDeclarationRequest corps) {
        return ok(DeclarationDto.de(service.changerBureau(id, corps.bureauCnam())));
    }

    /** BROUILLON vers CONFIRMEE : le code DEC est attribué. Corps vide. */
    @PostMapping("/declarations/{id}/confirmation")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> confirmer(@PathVariable UUID id) {
        return ok(DeclarationDto.de(transitions.confirmer(id)));
    }

    /** CONFIRMEE vers DEPOSEE (hypothèse H7a-2, DÉFINITIF) : les PEC liées passent à DEPOSEE dans la même transaction. Corps facultatif. */
    @PostMapping("/declarations/{id}/depot")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> deposer(@PathVariable UUID id, @RequestBody(required = false) DepotDeclarationRequest corps) {
        return ok(DeclarationDto.de(transitions.deposer(id, corps == null ? null : corps.dateDepot())));
    }

    /** DEPOSEE vers TERMINEE : clôture manuelle (hypothèse H7a-3), aucun effet sur les PEC. */
    @PostMapping("/declarations/{id}/cloture")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    public ResponseEntity<DeclarationDto> cloturer(@PathVariable UUID id) {
        return ok(DeclarationDto.de(transitions.terminer(id)));
    }

    /** Impression en lot des factures : permissions DOUBLES (la déclaration ne donne pas un accès que le rôle n'a pas au document). */
    @GetMapping("/declarations/{id}/factures-imprimables")
    @PreAuthorize("hasAuthority('DECLARATION_GERER') and hasAuthority('FACTURE_PEC_GERER')")
    public ResponseEntity<FacturesImprimablesDeclarationDto> facturesImprimables(@PathVariable UUID id) {
        return ok(FacturesImprimablesDeclarationDto.de(impressions.factures(id)));
    }

    /** Impression en lot des mémoires de séances : permissions DOUBLES. */
    @GetMapping("/declarations/{id}/memoires-seances")
    @PreAuthorize("hasAuthority('DECLARATION_GERER') and hasAuthority('MEMOIRE_SEANCES_LIRE')")
    public ResponseEntity<MemoiresImprimablesDeclarationDto> memoiresSeances(@PathVariable UUID id) {
        return ok(MemoiresImprimablesDeclarationDto.de(impressions.memoires(id)));
    }

    /**
     * Fichier de déclaration (S7b) : TOUJOURS 404 dans S7a. Aucun générateur ni port (ADR-019) n'existe ; le drapeau {@code kine.declaration.fichier.actif} a été retiré (il n'avait
     * aucun effet) et S7b le réintroduira avec le port. Ne lit rien, n'écrit rien, n'audite rien : un 404 identique pour toute déclaration.
     */
    @GetMapping("/declarations/{id}/fichier")
    @PreAuthorize("hasAuthority('DECLARATION_GERER')")
    @ApiResponse(responseCode = "404", description = "Toujours dans S7a (aucun générateur de fichier)")
    public ResponseEntity<Void> fichier(@PathVariable UUID id) {
        throw new RessourceIntrouvable(); // S7b : le port du générateur (ADR-019) remplacera cette ligne
    }
}
