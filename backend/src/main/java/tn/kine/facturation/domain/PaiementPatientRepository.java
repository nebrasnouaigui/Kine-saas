package tn.kine.facturation.domain;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte le cabinet en
 * paramètre ET est filtrée par {@code @TenantId}. Aucune requête native. AJOUT SEUL : ni update ni delete (le rôle SQL n'y a pas droit).
 */
public interface PaiementPatientRepository extends Repository<PaiementPatient, UUID> {

    PaiementPatient saveAndFlush(PaiementPatient paiement);

    Optional<PaiementPatient> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /** Le cabinet a-t-il au moins une ligne de ce type ? (premiers pas, S-UI-4a : une question booléenne, aucun montant lu.) */
    boolean existsByCabinetIdAndType(UUID cabinetId, TypePaiement type);

    /** Les paiements et annulations de plusieurs créances (UNE requête), dans l'ordre de saisie. */
    List<PaiementPatient> findByEncaissementIdInAndCabinetIdOrderByCreatedAtAscIdAsc(Collection<UUID> encaissementIds, UUID cabinetId);

    /** Vrai si le paiement a déjà été annulé (une ligne ANNULATION le vise). */
    boolean existsByAnnulePaiementIdAndCabinetId(UUID paiementId, UUID cabinetId);

    /** Total des paiements et des annulations par créance (UNE requête, deux lignes au plus par créance). */
    @Query("select new tn.kine.facturation.domain.TotalPaiement(p.encaissementId, p.type, sum(p.montantMillimes)) from PaiementPatient p"
            + " where p.cabinetId = :cabinetId and p.encaissementId in :ids group by p.encaissementId, p.type")
    List<TotalPaiement> totaux(@Param("ids") Collection<UUID> encaissementIds, @Param("cabinetId") UUID cabinetId);

    /** Les paiements et annulations SAISIS un jour du cabinet (la caisse du jour), dans l'ordre de saisie. */
    List<PaiementPatient> findByCabinetIdAndDatePaiementOrderByCreatedAtAscIdAsc(UUID cabinetId, LocalDate datePaiement);
}
