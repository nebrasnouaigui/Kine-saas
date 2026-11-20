package tn.kine.rendezvous.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Volontairement basé sur {@link Repository} : ni findById ni findAll ni suppression (règle ArchUnit R6, ADR-002). Chaque lecture porte
 * le cabinet en paramètre ET est filtrée par {@code @TenantId}. Pas de DELETE : annuler = changer le statut (le rôle SQL n'a pas ce droit).
 */
public interface RendezVousRepository extends Repository<RendezVous, UUID>, RendezVousRecherche {

    RendezVous save(RendezVous rendezVous);

    RendezVous saveAndFlush(RendezVous rendezVous);

    Optional<RendezVous> findByIdAndCabinetId(UUID id, UUID cabinetId);

    /** Le cabinet a-t-il déjà un rendez-vous ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);

    /** Rendez-vous ACTIFS (qui occupent le créneau) du praticien dont l'intervalle chevauche [debut, fin) (ADR-022 : {@code r.debut < :fin and r.fin > :debut}). */
    @Query("select r from RendezVous r where r.cabinetId = :cabinetId and r.praticienId = :praticienId and r.statut in :statuts"
            + " and r.debut < :fin and r.fin > :debut order by r.debut, r.id")
    List<RendezVous> chercherChevauchants(@Param("cabinetId") UUID cabinetId, @Param("praticienId") UUID praticienId,
                                          @Param("statuts") List<StatutRendezVous> statuts, @Param("debut") Instant debut, @Param("fin") Instant fin);

    /** Idem, sans le rendez-vous {@code exclu} (déplacement, changement de durée, retour à un statut actif). */
    @Query("select r from RendezVous r where r.cabinetId = :cabinetId and r.praticienId = :praticienId and r.statut in :statuts"
            + " and r.debut < :fin and r.fin > :debut and r.id <> :exclu order by r.debut, r.id")
    List<RendezVous> chercherChevauchantsExcluant(@Param("cabinetId") UUID cabinetId, @Param("praticienId") UUID praticienId,
                                                  @Param("statuts") List<StatutRendezVous> statuts, @Param("debut") Instant debut,
                                                  @Param("fin") Instant fin, @Param("exclu") UUID exclu);

    default List<RendezVous> findOverlapping(UUID cabinetId, UUID praticienId, Instant debut, Instant fin) {
        return chercherChevauchants(cabinetId, praticienId, StatutRendezVous.ACTIFS, debut, fin);
    }

    default List<RendezVous> findOverlappingExcludingId(UUID cabinetId, UUID praticienId, Instant debut, Instant fin, UUID exclu) {
        return chercherChevauchantsExcluant(cabinetId, praticienId, StatutRendezVous.ACTIFS, debut, fin, exclu);
    }
}
