package tn.kine.patient.service;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.audit.AuditAction;
import tn.kine.audit.TypeRessource;
import tn.kine.audit.service.AuditService;
import tn.kine.audit.service.NomsUtilisateurs;
import tn.kine.commun.erreur.Exceptions.Conflit;
import tn.kine.commun.erreur.Exceptions.RessourceIntrouvable;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.commun.securite.UtilisateurCourant;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.domain.Consentement;
import tn.kine.patient.domain.ConsentementRepository;
import tn.kine.patient.domain.PatientRepository;

/**
 * Consentement du patient (S2-4). Historique : on ajoute et on retire (colonnes de retrait), on ne supprime jamais.
 * La version du texte est enregistrée avec chaque consentement (texte BROUILLON en attente d'avis juridique, H8).
 */
@Service
public class ConsentementService {

    static final int LONGUEUR_VERSION_MAX = 40;
    private static final String INDEX_CONSENTEMENT_ACTIF = "ux_consentement_actif";

    private final PatientRepository patients;
    private final ConsentementRepository consentements;
    private final AuditService audit;
    private final NomsUtilisateurs nomsUtilisateurs;
    private final Clock clock;

    public ConsentementService(PatientRepository patients, ConsentementRepository consentements, AuditService audit,
                               NomsUtilisateurs nomsUtilisateurs, Clock clock) {
        this.patients = patients;
        this.consentements = consentements;
        this.audit = audit;
        this.nomsUtilisateurs = nomsUtilisateurs;
        this.clock = clock;
    }

    private static UtilisateurCourant utilisateur() {
        return TenantContext.utilisateurCourant().orElseThrow(() -> new IllegalStateException("consentement sans utilisateur authentifié"));
    }

    /** Enregistre un consentement ; 409 CONSENTEMENT_DEJA_ACTIF s'il y en a déjà un courant (le retirer d'abord). */
    @Transactional
    public ConsentementVue enregistrer(UUID patientId, String versionTexte) {
        UtilisateurCourant u = utilisateur();
        UUID cabinetId = u.cabinetId();
        if (versionTexte == null || versionTexte.isBlank()) throw new ValidationMetier("versionTexte", "REQUIRED");
        if (versionTexte.strip().length() > LONGUEUR_VERSION_MAX) throw new ValidationMetier("versionTexte", "INVALID_LENGTH");
        if (!VersionsTexteConsentement.CONNUES.contains(versionTexte.strip())) throw new ValidationMetier("versionTexte", "UNKNOWN_VERSION");
        patients.findByIdAndCabinetIdAndArchiveLeIsNull(patientId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        Instant maintenant = clock.instant();

        if (consentements.findFirstByCabinetIdAndPatientIdAndRetireLeIsNullOrderByRecueilliLeDescIdAsc(cabinetId, patientId).isPresent()) {
            throw new Conflit("CONSENTEMENT_DEJA_ACTIF"); // il faut d'abord retirer le consentement courant
        }
        Consentement c;
        try {
            c = consentements.saveAndFlush(Consentement.recueillir(patientId, versionTexte.strip(), u.utilisateurId(), maintenant));
        } catch (DataIntegrityViolationException e) {
            if (violeIndexConsentementActif(e)) throw new Conflit("CONSENTEMENT_DEJA_ACTIF"); // course : l'index unique tranche
            throw e;
        }
        audit.enregistrer(AuditAction.CREATE_CONSENTEMENT, TypeRessource.CONSENTEMENT, c.getId(), patientId,
                Map.of());
        String nom = nomsUtilisateurs.noms(cabinetId, List.of(u.utilisateurId())).get(u.utilisateurId());
        return new ConsentementVue(c.getId(), c.getVersionTexte(), c.getRecueilliLe(), c.getRecueilliPar(), nom, c.getRetireLe());
    }

    private static boolean violeIndexConsentementActif(Throwable e) {
        for (Throwable t = e; t != null; t = t.getCause() == t ? null : t.getCause()) {
            if (t instanceof SQLException s && "23505".equals(s.getSQLState()) && s.getMessage() != null
                    && s.getMessage().contains(INDEX_CONSENTEMENT_ACTIF)) {
                return true;
            }
        }
        return false;
    }

    /** Retire le consentement courant ; 404 s'il n'y en a pas (ou si le patient est inconnu, archivé ou d'un autre cabinet). */
    @Transactional
    public void retirerCourant(UUID patientId) {
        UtilisateurCourant u = utilisateur();
        UUID cabinetId = u.cabinetId();
        patients.findByIdAndCabinetIdAndArchiveLeIsNull(patientId, cabinetId).orElseThrow(RessourceIntrouvable::new);
        Consentement courant = consentements.findFirstByCabinetIdAndPatientIdAndRetireLeIsNullOrderByRecueilliLeDescIdAsc(cabinetId, patientId)
                .orElseThrow(RessourceIntrouvable::new);
        courant.retirer(clock.instant(), u.utilisateurId());
        consentements.save(courant);
        audit.enregistrer(AuditAction.UPDATE_CONSENTEMENT, TypeRessource.CONSENTEMENT, courant.getId(), patientId, Map.of("retrait", true));
    }
}
