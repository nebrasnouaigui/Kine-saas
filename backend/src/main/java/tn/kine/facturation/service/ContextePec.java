package tn.kine.facturation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Ce que les documents d'une PEC (mémoire de séances, aperçu, facture CNAM) lisent en commun (dette D-77) : le patient (404 si la fiche est archivée ou
 * indisponible : jamais un document avec un nom vide), le nom du praticien responsable, le cabinet et son fuseau (jamais UTC : les dates sont celles du
 * cabinet). Aucune écriture, aucun verrou, aucun audit : l'appelant audite son propre cas d'usage.
 */
@Component
class ContextePec {

    /** Patient, praticien (nom vide si le responsable est introuvable, D-82), cabinet et fuseau d'une PEC. */
    record Contexte(PecPourFacturation pec, PatientResume patient, String praticienNom, CabinetInfo cabinet, ZoneId fuseau) {
        @Override public String toString() { return "Contexte[" + pec.id() + "]"; }
    }

    private final PatientResumeLecture patients;
    private final Praticiens praticiens;
    private final CabinetService cabinets;

    ContextePec(PatientResumeLecture patients, Praticiens praticiens, CabinetService cabinets) {
        this.patients = patients;
        this.praticiens = praticiens;
        this.cabinets = cabinets;
    }

    /** @throws RessourceIntrouvable 404 : patient archivé ou indisponible, ou cabinet introuvable */
    Contexte de(PecPourFacturation pec) {
        UUID cabinetId = TenantContext.courant();
        PatientResume patient = patients.resumes(List.of(pec.patientId())).get(pec.patientId());
        if (patient == null) throw new RessourceIntrouvable(); // fiche archivée ou indisponible : pas de document avec un nom vide
        CabinetInfo cabinet = cabinets.trouver(cabinetId).orElseThrow(RessourceIntrouvable::new);
        PraticienResume praticien = praticiens.resumes(cabinetId, List.of(pec.responsableId())).get(pec.responsableId());
        String nom = praticien == null ? "" : (praticien.prenom() + " " + praticien.nom()).strip();
        return new Contexte(pec, patient, nom, cabinet, ZoneId.of(cabinet.fuseau()));
    }

    static LocalDate jour(Instant instant, ZoneId fuseau) {
        return instant.atZone(fuseau).toLocalDate();
    }

    static String nomClient(PatientResume p) {
        return (p.prenom() + " " + p.nom()).strip();
    }
}
