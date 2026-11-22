package tn.kine.facturation.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.cabinet.service.CabinetInfo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturePec.MemoireVue;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeanceEffectuee;
import tn.kine.utilisateur.service.PraticienResume;
import tn.kine.utilisateur.service.Praticiens;

/**
 * Mémoire de séances d'une PEC (S6b-6, ADR-029 point 10) : document NON numéroté, NON persisté, calculé à la demande, lecture SEULE (aucun verrou, aucune
 * écriture hors l'audit). La lecture est auditée (READ_MEMOIRE_SEANCES, avec le patient) dans la même transaction : échec d'audit = échec de la lecture, donc non
 * {@code readOnly} (ADR-006). 404 uniforme pour une PEC inconnue, d'un autre cabinet, ou dont le patient est archivé (rien d'audité). Aucun nom dans l'audit ni
 * dans les logs. Liste les séances EFFECTUE NON hors accord, en dates locales du cabinet.
 */
@Service
public class MemoireSeancesService {

    private final PecLecture pecs;
    private final RendezVousLecture seances;
    private final PatientResumeLecture patients;
    private final Praticiens praticiens;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;

    public MemoireSeancesService(PecLecture pecs, RendezVousLecture seances, PatientResumeLecture patients, Praticiens praticiens, CabinetService cabinets,
                                 AuditService audit, Clock clock) {
        this.pecs = pecs;
        this.seances = seances;
        this.patients = patients;
        this.praticiens = praticiens;
        this.cabinets = cabinets;
        this.audit = audit;
        this.clock = clock;
    }

    /** @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible */
    @Transactional
    public MemoireVue lire(UUID pecId) {
        UUID cabinetId = TenantContext.courant();
        PecPourFacturation pec = pecs.lireFacturation(pecId);
        PatientResume patient = patients.resumes(List.of(pec.patientId())).get(pec.patientId());
        if (patient == null) throw new RessourceIntrouvable(); // fiche archivée ou indisponible : pas de document avec un nom vide
        CabinetInfo cabinet = cabinets.trouver(cabinetId).orElseThrow(RessourceIntrouvable::new);
        ZoneId fuseau = ZoneId.of(cabinet.fuseau());

        List<LocalDate> dates = new ArrayList<>();
        int horsAccord = 0;
        for (SeanceEffectuee s : seances.effectuesDeLaPec(pecId)) { // déjà triées par début puis identifiant
            if (s.horsAccord()) horsAccord++;
            else dates.add(s.debut().atZone(fuseau).toLocalDate());
        }
        PraticienResume praticien = praticiens.resumes(cabinetId, List.of(pec.responsableId())).get(pec.responsableId());
        MemoireVue vue = new MemoireVue(new PatientNomVue(patient.id(), patient.nom(), patient.prenom()), pec.code(),
                praticien == null ? "" : (praticien.prenom() + " " + praticien.nom()).strip(), cabinet.nom(), clock.instant().atZone(fuseau).toLocalDate(), dates,
                dates.size(), dates.isEmpty() ? null : dates.get(0), dates.isEmpty() ? null : dates.get(dates.size() - 1), pec.frequenceParSemaine(), horsAccord);
        audit.enregistrer(AuditAction.READ_MEMOIRE_SEANCES, TypeRessource.PEC, pecId, pec.patientId(), Map.of("nbSeances", dates.size()));
        return vue;
    }
}
