package tn.kine.facturation.service;

import java.time.Clock;
import java.time.Instant;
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
    private final ContextePec contexte;
    private final PatientResumeLecture patientsLecture;
    private final Praticiens praticiens;
    private final CabinetService cabinets;
    private final AuditService audit;
    private final Clock clock;

    public MemoireSeancesService(PecLecture pecs, RendezVousLecture seances, ContextePec contexte, PatientResumeLecture patientsLecture, Praticiens praticiens,
                                 CabinetService cabinets, AuditService audit, Clock clock) {
        this.pecs = pecs;
        this.seances = seances;
        this.contexte = contexte;
        this.patientsLecture = patientsLecture;
        this.praticiens = praticiens;
        this.cabinets = cabinets;
        this.audit = audit;
        this.clock = clock;
    }

    /** @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible */
    @Transactional
    public MemoireVue lire(UUID pecId) {
        PecPourFacturation pec = pecs.lireFacturation(pecId);
        ContextePec.Contexte ctx = contexte.de(pec); // patient (404 si archivé), praticien, cabinet et fuseau : partagés avec l'aperçu et la facture (D-77)
        MemoireVue vue = construire(pec.code(), pec.frequenceParSemaine(), ctx.patient(), ctx.praticienNom(), ctx.cabinet().nom(), ctx.fuseau(), seances.effectuesDeLaPec(pecId),
                clock.instant());
        audit.enregistrer(AuditAction.READ_MEMOIRE_SEANCES, TypeRessource.PEC, pecId, pec.patientId(), Map.of("nbSeances", vue.nbSeances()));
        return vue;
    }

    /**
     * Les mémoires de séances de PLUSIEURS PEC, DANS L'ORDRE des identifiants reçus (S7a T6, impression en lot) : mêmes données que {@link #lire}, construites par la MÊME méthode,
     * avec un nombre CONSTANT de lectures (PEC, patients, praticiens, cabinet, séances : une requête chacune, quel que soit le nombre de PEC). Audit READ_MEMOIRE_SEANCES par PEC (avec
     * le patient), dans la transaction de l'appelant : échec d'audit = échec de la lecture. 404 si une PEC est absente du cabinet ou si la fiche d'un patient est archivée ou
     * indisponible (comme la lecture individuelle : rien n'est servi ni audité).
     */
    @Transactional
    public List<MemoireVue> lireLot(List<UUID> pecIds) {
        if (pecIds.isEmpty()) return List.of();
        UUID cabinetId = TenantContext.courant();
        Map<UUID, PecLecture.PecPourMemoire> pecsLues = pecs.lirePourMemoires(pecIds);
        Map<UUID, PatientResume> patients = patientsLecture.resumes(pecsLues.values().stream().map(PecLecture.PecPourMemoire::patientId).distinct().toList());
        CabinetInfo cabinet = cabinets.trouver(cabinetId).orElseThrow(RessourceIntrouvable::new);
        ZoneId fuseau = ZoneId.of(cabinet.fuseau());
        Map<UUID, PraticienResume> praticiensLus = praticiens.resumes(cabinetId, pecsLues.values().stream().map(PecLecture.PecPourMemoire::responsableId).distinct().toList());
        Map<UUID, List<SeanceEffectuee>> seancesParPec = seances.effectuesDesPec(pecIds);
        Instant maintenant = clock.instant();
        List<MemoireVue> vues = new ArrayList<>();
        for (UUID pecId : pecIds) {
            PecLecture.PecPourMemoire pec = pecsLues.get(pecId);
            PatientResume patient = patients.get(pec.patientId());
            if (patient == null) throw new RessourceIntrouvable(); // fiche archivée ou indisponible : pas de document avec un nom vide
            PraticienResume praticien = praticiensLus.get(pec.responsableId());
            String praticienNom = praticien == null ? "" : (praticien.prenom() + " " + praticien.nom()).strip();
            MemoireVue vue = construire(pec.code(), pec.frequenceParSemaine(), patient, praticienNom, cabinet.nom(), fuseau, seancesParPec.getOrDefault(pecId, List.of()), maintenant);
            vues.add(vue);
            audit.enregistrer(AuditAction.READ_MEMOIRE_SEANCES, TypeRessource.PEC, pecId, pec.patientId(), Map.of("nbSeances", vue.nbSeances()));
        }
        return vues;
    }

    /** UNE seule construction du mémoire (lecture individuelle et lot) : séances EFFECTUE non hors accord en dates du cabinet, hors accord comptées à part. */
    private static MemoireVue construire(String pecCode, Integer frequence, PatientResume patient, String praticienNom, String cabinetNom, ZoneId fuseau,
                                         List<SeanceEffectuee> effectuees, Instant maintenant) {
        List<LocalDate> dates = new ArrayList<>();
        int horsAccord = 0;
        for (SeanceEffectuee s : effectuees) { // déjà triées par début puis identifiant
            if (s.horsAccord()) horsAccord++;
            else dates.add(ContextePec.jour(s.debut(), fuseau));
        }
        return new MemoireVue(new PatientNomVue(patient.id(), patient.nom(), patient.prenom()), pecCode, praticienNom, cabinetNom, ContextePec.jour(maintenant, fuseau), dates, dates.size(),
                dates.isEmpty() ? null : dates.get(0), dates.isEmpty() ? null : dates.get(dates.size() - 1), frequence, horsAccord);
    }
}
