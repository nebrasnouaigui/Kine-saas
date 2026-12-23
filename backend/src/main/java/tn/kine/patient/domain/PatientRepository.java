package tn.kine.patient.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture
 * porte le cabinet en paramètre ET est filtrée par {@code @TenantId}. Pas de DELETE : le rôle SQL applicatif n'y a pas droit.
 */
public interface PatientRepository extends Repository<Patient, UUID>, PatientRecherche {

    Patient save(Patient patient);

    Patient saveAndFlush(Patient patient);

    /** Patient non archivé du cabinet ; vide pour un autre cabinet, un identifiant inconnu ou un patient archivé. */
    Optional<Patient> findByIdAndCabinetIdAndArchiveLeIsNull(UUID id, UUID cabinetId);

    /** Le cabinet a-t-il déjà un patient (archivé ou non) ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);

    /** Le cabinet a-t-il au moins un patient NON archivé ? (premiers pas, S-UI-4a : une question booléenne, aucune ligne chargée). */
    boolean existsByCabinetIdAndArchiveLeIsNull(UUID cabinetId);

    List<Patient> findAllByCabinetIdAndIdInAndArchiveLeIsNull(UUID cabinetId, Collection<UUID> ids);

    List<Patient> findAllByCabinetIdAndPieceBidxAndArchiveLeIsNull(UUID cabinetId, String pieceBidx);

    List<Patient> findAllByCabinetIdAndAffiliationBidxAndArchiveLeIsNull(UUID cabinetId, String affiliationBidx);

    /** Nom et prénom seulement (projection : aucune colonne chiffrée chargée), patients non archivés du cabinet. */
    @Query("select new tn.kine.patient.domain.NomPrenom(p.id, p.nom, p.prenom) from Patient p"
            + " where p.cabinetId = :cabinetId and p.archiveLe is null and p.id in :ids")
    List<NomPrenom> trouverNoms(@Param("cabinetId") UUID cabinetId, @Param("ids") Collection<UUID> ids);
}
