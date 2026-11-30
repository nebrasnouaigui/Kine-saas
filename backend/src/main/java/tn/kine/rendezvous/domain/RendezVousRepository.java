package tn.kine.rendezvous.domain;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Lock;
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

    /**
     * Verrou PARTAGÉ ({@code SELECT ... FOR SHARE}, ordre global : praticien, PEC, rendez-vous, encaissement, compteur) : l'ouverture d'un encaissement
     * relit le statut et la PEC de la séance sans empêcher une autre ouverture, mais en empêchant la séance de quitter EFFECTUE avant la fin de la transaction.
     * À n'appeler que sur une séance pas encore chargée dans la session (sinon l'entité déjà gérée garde son ancien état) : R6 l'autorise nommément.
     */
    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select r from RendezVous r where r.id = :id and r.cabinetId = :cabinetId")
    Optional<RendezVous> findByIdForShare(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Lecture par lot, en projection (UNE requête, aucune entité) : valeurs courantes de séances du cabinet. */
    @Query("select new tn.kine.rendezvous.domain.SeanceLigne(r.id, r.patientId, r.statut, r.pecId, r.horsAccord, r.debut) from RendezVous r"
            + " where r.cabinetId = :cabinetId and r.id in :ids")
    List<SeanceLigne> lireSeances(@Param("cabinetId") UUID cabinetId, @Param("ids") java.util.Collection<UUID> ids);

    /** Séances EFFECTUE d'une PEC (projection, UNE requête), par début puis identifiant (S6b). */
    @Query("select new tn.kine.rendezvous.domain.SeanceLigne(r.id, r.patientId, r.statut, r.pecId, r.horsAccord, r.debut) from RendezVous r"
            + " where r.cabinetId = :cabinetId and r.pecId = :pecId and r.statut = tn.kine.rendezvous.domain.StatutRendezVous.EFFECTUE order by r.debut, r.id")
    List<SeanceLigne> effectuesDeLaPec(@Param("cabinetId") UUID cabinetId, @Param("pecId") UUID pecId);

    /** Séances EFFECTUE de PLUSIEURS PEC (projection, UNE requête, impression en lot), par PEC puis début puis identifiant. */
    @Query("select new tn.kine.rendezvous.domain.SeanceLigne(r.id, r.patientId, r.statut, r.pecId, r.horsAccord, r.debut) from RendezVous r"
            + " where r.cabinetId = :cabinetId and r.pecId in :pecIds and r.statut = tn.kine.rendezvous.domain.StatutRendezVous.EFFECTUE order by r.pecId, r.debut, r.id")
    List<SeanceLigne> effectuesDesPec(@Param("cabinetId") UUID cabinetId, @Param("pecIds") java.util.Collection<UUID> pecIds);

    /** Le cabinet a-t-il déjà un rendez-vous ? Sert à l'idempotence du jeu de démonstration. */
    boolean existsByCabinetId(UUID cabinetId);

    /** Le cabinet a-t-il au moins un rendez-vous dans l'un de ces statuts ? (premiers pas, S-UI-4a : une question booléenne.) */
    boolean existsByCabinetIdAndStatutIn(UUID cabinetId, java.util.Collection<StatutRendezVous> statuts);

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

    /**
     * Verrou d'ÉCRITURE ({@code SELECT ... FOR UPDATE}, ordre global : praticien, PEC, rendez-vous, encaissement, compteur) : posé par la SORTIE du statut EFFECTUE
     * (S6a T8) avant la garde de la créance. Le rendez-vous est déjà chargé dans la session : ce verrou n'actualise pas son état, c'est le {@code @Version} de
     * l'écriture qui détecte une modification concurrente (409 VERSION_CONFLICT). R6 l'autorise nommément.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RendezVous r where r.id = :id and r.cabinetId = :cabinetId")
    Optional<RendezVous> findByIdForUpdate(@Param("id") UUID id, @Param("cabinetId") UUID cabinetId);

    /** Identifiants des séances EFFECTUE d'un patient (projection, aucune entité). */
    @Query("select r.id from RendezVous r where r.cabinetId = :cabinetId and r.patientId = :patientId and r.statut = tn.kine.rendezvous.domain.StatutRendezVous.EFFECTUE")
    List<UUID> idsEffectuesDuPatient(@Param("cabinetId") UUID cabinetId, @Param("patientId") UUID patientId);
}
