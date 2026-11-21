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

    /** Rendez-vous d'une série SANS PEC (tout statut), triés par début puis identifiant : le lot d'un rattachement de série (S4-19). */
    List<RendezVous> findByCabinetIdAndSerieIdAndPecIdIsNullOrderByDebutAscIdAsc(UUID cabinetId, UUID serieId);

    /**
     * Comptes bruts par PEC, en UNE requête groupée (ADR-024) : une ligne par (PEC, statut, hors accord). Colonnes : pecId, statut,
     * horsAccord, nombre, premier début, dernier début.
     */
    @Query("select r.pecId, r.statut, r.horsAccord, count(r), min(r.debut), max(r.debut) from RendezVous r"
            + " where r.cabinetId = :cabinetId and r.pecId in :pecIds group by r.pecId, r.statut, r.horsAccord")
    List<Object[]> compterParPec(@Param("cabinetId") UUID cabinetId, @Param("pecIds") java.util.Collection<UUID> pecIds);

    /** Comptes par série, en UNE requête groupée. Colonnes : serieId, nombre de rendez-vous, nombre EFFECTUE, nombre sans PEC. */
    @Query("select r.serieId, count(r), sum(case when r.statut = tn.kine.rendezvous.domain.StatutRendezVous.EFFECTUE then 1 else 0 end),"
            + " sum(case when r.pecId is null then 1 else 0 end) from RendezVous r where r.cabinetId = :cabinetId and r.serieId in :serieIds"
            + " group by r.serieId")
    List<Object[]> compterParSerie(@Param("cabinetId") UUID cabinetId, @Param("serieIds") java.util.Collection<UUID> serieIds);

    default List<RendezVous> findOverlapping(UUID cabinetId, UUID praticienId, Instant debut, Instant fin) {
        return chercherChevauchants(cabinetId, praticienId, StatutRendezVous.ACTIFS, debut, fin);
    }

    default List<RendezVous> findOverlappingExcludingId(UUID cabinetId, UUID praticienId, Instant debut, Instant fin, UUID exclu) {
        return chercherChevauchantsExcluant(cabinetId, praticienId, StatutRendezVous.ACTIFS, debut, fin, exclu);
    }
}
