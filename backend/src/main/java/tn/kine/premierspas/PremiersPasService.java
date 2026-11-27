package tn.kine.premierspas;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.facturation.service.PresencePaiement;
import tn.kine.patient.service.PresencePatient;
import tn.kine.premierspas.PremiersPasCalcul.Avancement;
import tn.kine.premierspas.PremiersPasCalcul.Constats;
import tn.kine.premierspas.PremiersPasCalcul.Etape;
import tn.kine.priseencharge.service.PresencePec;
import tn.kine.rendezvous.service.PresenceAgenda;

/**
 * Checklist « premiers pas » de l'utilisateur connecté (S-UI-4a). L'avancement est DÉRIVÉ à chaque lecture par des questions booléennes posées aux autres
 * modules avec le cabinet de la session (jamais stocké : leçon du trou 23) ; seule la préférence d'affichage est écrite.
 *
 * <p>Aucune donnée de santé n'est lue ni renvoyée, et RIEN n'est écrit au journal d'audit : lire des booléens n'ouvre aucun dossier, et masquer la checklist est
 * une préférence d'affichage, pas un acte sur une donnée de santé (décision du plan S-UI section 7, à confirmer par le reviewer).
 *
 * <p>Masquage automatique côté serveur : quand toutes les étapes sont faites, la PREMIÈRE lecture mémorise la visite de fin ({@code fin_affichee_le}) et renvoie
 * {@code masquee} = le masquage manuel ; les lectures suivantes renvoient {@code masquee = vrai}. Réafficher remet les deux instants à nul.
 */
@Service
public class PremiersPasService {

    /** Résultat de la lecture : étapes, compteurs et état masqué. */
    public record Vue(List<Etape> etapes, int faites, int total, boolean masquee) {}

    private final CabinetService cabinets;
    private final PresencePatient patients;
    private final PresenceAgenda agenda;
    private final PresencePec pecs;
    private final PresencePaiement paiements;
    private final OnboardingUtilisateurRepository preferences;
    private final Clock clock;

    public PremiersPasService(CabinetService cabinets, PresencePatient patients, PresenceAgenda agenda, PresencePec pecs, PresencePaiement paiements,
                              OnboardingUtilisateurRepository preferences, Clock clock) {
        this.cabinets = cabinets;
        this.patients = patients;
        this.agenda = agenda;
        this.pecs = pecs;
        this.paiements = paiements;
        this.preferences = preferences;
        this.clock = clock;
    }

    /** Pas {@code readOnly} : la visite de fin est mémorisée à la première lecture complète. Aucun audit. */
    @Transactional
    public Vue lire(UUID cabinetId, UUID utilisateurId, Set<String> droits) {
        Constats constats = new Constats(
                cabinets.parametres(cabinetId).tarifSeanceDefautMillimes() != null,
                patients.auMoinsUnNonArchive(cabinetId),
                agenda.auMoinsUneSerieOuUnRendezVousPlanifie(cabinetId),
                droits.contains(PremiersPasCalcul.DROIT_PEC) && pecs.auMoinsUne(cabinetId),
                paiements.auMoinsUn(cabinetId));
        Avancement avancement = PremiersPasCalcul.calculer(droits, constats);
        Optional<OnboardingUtilisateur> preference = preferences.findByCabinetIdAndUtilisateurId(cabinetId, utilisateurId);
        boolean masquee = preference.map(p -> p.getChecklistMasqueeLe() != null).orElse(false);
        boolean terminee = avancement.total() > 0 && avancement.faites() == avancement.total();

        if (terminee) {
            if (preference.map(p -> p.getFinAfficheeLe() != null).orElse(false)) {
                masquee = true;
            } else {
                OnboardingUtilisateur p = preference.orElseGet(() -> new OnboardingUtilisateur(utilisateurId, clock.instant()));
                p.marquerFinAffichee(clock.instant());
                preferences.save(p);
            }
        } else {
            preference.filter(p -> p.getFinAfficheeLe() != null).ifPresent(p -> {
                p.oublierFinAffichee();
                preferences.save(p);
            });
        }
        return new Vue(avancement.etapes(), avancement.faites(), avancement.total(), masquee);
    }

    /** Idempotent. {@code masquee = faux} sans ligne existante n'écrit rien. Aucun audit. */
    @Transactional
    public void masquer(UUID cabinetId, UUID utilisateurId, boolean masquee) {
        Optional<OnboardingUtilisateur> preference = preferences.findByCabinetIdAndUtilisateurId(cabinetId, utilisateurId);
        if (masquee) {
            OnboardingUtilisateur p = preference.orElseGet(() -> new OnboardingUtilisateur(utilisateurId, clock.instant()));
            p.masquer(clock.instant());
            preferences.save(p);
        } else {
            preference.ifPresent(p -> {
                p.reafficher();
                preferences.save(p);
            });
        }
    }
}
