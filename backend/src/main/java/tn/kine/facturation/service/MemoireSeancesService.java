package tn.kine.facturation.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.facturation.service.VuesFacturation.PatientNomVue;
import tn.kine.facturation.service.VuesFacturePec.MemoireVue;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.priseencharge.service.PecLecture.PecPourFacturation;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeanceEffectuee;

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
    private final AuditService audit;
    private final Clock clock;

    public MemoireSeancesService(PecLecture pecs, RendezVousLecture seances, ContextePec contexte, AuditService audit, Clock clock) {
        this.pecs = pecs;
        this.seances = seances;
        this.contexte = contexte;
        this.audit = audit;
        this.clock = clock;
    }

    /** @throws RessourceIntrouvable 404 : PEC absente du cabinet, ou patient indisponible */
    @Transactional
    public MemoireVue lire(UUID pecId) {
        PecPourFacturation pec = pecs.lireFacturation(pecId);
        ContextePec.Contexte ctx = contexte.de(pec); // patient (404 si archivé), praticien, cabinet et fuseau : partagés avec l'aperçu et la facture (D-77)
        List<LocalDate> dates = new ArrayList<>();
        int horsAccord = 0;
        for (SeanceEffectuee s : seances.effectuesDeLaPec(pecId)) { // déjà triées par début puis identifiant
            if (s.horsAccord()) horsAccord++;
            else dates.add(ContextePec.jour(s.debut(), ctx.fuseau()));
        }
        MemoireVue vue = new MemoireVue(new PatientNomVue(ctx.patient().id(), ctx.patient().nom(), ctx.patient().prenom()), pec.code(), ctx.praticienNom(),
                ctx.cabinet().nom(), ContextePec.jour(clock.instant(), ctx.fuseau()), dates, dates.size(), dates.isEmpty() ? null : dates.get(0),
                dates.isEmpty() ? null : dates.get(dates.size() - 1), pec.frequenceParSemaine(), horsAccord);
        audit.enregistrer(AuditAction.READ_MEMOIRE_SEANCES, TypeRessource.PEC, pecId, pec.patientId(), Map.of("nbSeances", dates.size()));
        return vue;
    }
}
