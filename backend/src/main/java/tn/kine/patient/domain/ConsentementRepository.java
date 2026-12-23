package tn.kine.patient.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** Pas de suppression (historique, droits SQL) ; chaque lecture porte le cabinet. */
public interface ConsentementRepository extends Repository<Consentement, UUID> {

    Consentement save(Consentement consentement);

    /** Écrit tout de suite : une violation de l'index unique du consentement actif remonte ici et non au commit. */
    Consentement saveAndFlush(Consentement consentement);

    /** Consentement courant : le plus récent non retiré. */
    Optional<Consentement> findFirstByCabinetIdAndPatientIdAndRetireLeIsNullOrderByRecueilliLeDescIdAsc(UUID cabinetId, UUID patientId);

    /** Dernier consentement, retiré ou non (la fiche renvoie le dernier, avec retireLe renseigné après retrait). */
    Optional<Consentement> findFirstByCabinetIdAndPatientIdOrderByRecueilliLeDescIdAsc(UUID cabinetId, UUID patientId);

    List<Consentement> findAllByCabinetIdAndPatientIdOrderByRecueilliLeDescIdAsc(UUID cabinetId, UUID patientId);

    /** Parmi ces patients, ceux qui ont un consentement non retiré. */
    @Query("select distinct c.patientId from Consentement c where c.cabinetId = :cabinetId and c.patientId in :ids and c.retireLe is null")
    List<UUID> patientsAvecConsentement(@Param("cabinetId") UUID cabinetId, @Param("ids") Collection<UUID> ids);
}
