package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.rendezvous.domain.RendezVous;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.rendezvous.domain.SeanceLigne;
import tn.kine.rendezvous.domain.SerieSeancesRepository;
import tn.kine.rendezvous.domain.StatutRendezVous;

/**
 * Lecture des comptes bruts de séances par PEC, pour le module {@code priseencharge} (jamais l'inverse). UNE requête groupée par appel,
 * limitée au cabinet courant. Jamais d'audit : l'appelant audite son propre cas d'usage.
 */
@Service
public class RendezVousLecture {

    private final RendezVousRepository rendezVous;
    private final SerieSeancesRepository series;

    public RendezVousLecture(RendezVousRepository rendezVous, SerieSeancesRepository series) {
        this.rendezVous = rendezVous;
        this.series = series;
    }

    /** Séance vue par l'encaissement (S6a) : {@code effectue} vaut vrai pour le statut EFFECTUE ; aucune donnée de santé. */
    public record SeancePourEncaissement(UUID id, UUID patientId, boolean effectue, UUID pecId, boolean horsAccord, Instant debut) {
        @Override public String toString() { return "SeancePourEncaissement[" + id + "]"; }

        static SeancePourEncaissement de(SeanceLigne l) {
            return new SeancePourEncaissement(l.id(), l.patientId(), l.statut() == StatutRendezVous.EFFECTUE, l.pecId(), l.horsAccord(), l.debut());
        }

        static SeancePourEncaissement de(RendezVous r) {
            return new SeancePourEncaissement(r.getId(), r.getPatientId(), r.getStatut() == StatutRendezVous.EFFECTUE, r.getPecId(), r.isHorsAccord(), r.getDebut());
        }
    }

    /** Séance EFFECTUE d'une PEC (S6b) : identifiant, début, hors accord ; aucune donnée de santé. */
    public record SeanceEffectuee(UUID id, Instant debut, boolean horsAccord) {
        @Override public String toString() { return "SeanceEffectuee[" + id + "]"; }
    }

    /** Séances EFFECTUE de la PEC du cabinet courant, par début puis identifiant (UNE requête, sans audit : l'appelant audite son cas d'usage). */
    @Transactional(readOnly = true)
    public List<SeanceEffectuee> effectuesDeLaPec(UUID pecId) {
        return rendezVous.effectuesDeLaPec(TenantContext.courant(), pecId).stream().map(l -> new SeanceEffectuee(l.id(), l.debut(), l.horsAccord())).toList();
    }

    /** Séances EFFECTUE de PLUSIEURS PEC du cabinet courant (UNE requête), groupées par PEC, chacune par début puis identifiant ; une PEC sans séance est absente. Sans audit. */
    @Transactional(readOnly = true)
    public Map<UUID, List<SeanceEffectuee>> effectuesDesPec(Collection<UUID> pecIds) {
        Map<UUID, List<SeanceEffectuee>> resultat = new HashMap<>();
        if (pecIds.isEmpty()) return resultat;
        rendezVous.effectuesDesPec(TenantContext.courant(), pecIds).forEach(l -> resultat.computeIfAbsent(l.pecId(), k -> new java.util.ArrayList<>())
                .add(new SeanceEffectuee(l.id(), l.debut(), l.horsAccord())));
        return resultat;
    }

    /** Valeurs COURANTES de séances du cabinet courant, par lot (UNE requête) ; les identifiants inconnus ou d'un autre cabinet sont absents. Sans audit. */
    @Transactional(readOnly = true)
    public Map<UUID, SeancePourEncaissement> pourEncaissement(Collection<UUID> ids) {
        if (ids.isEmpty()) return Map.of();
        Map<UUID, SeancePourEncaissement> resultat = new HashMap<>();
        rendezVous.lireSeances(TenantContext.courant(), ids).forEach(l -> resultat.put(l.id(), SeancePourEncaissement.de(l)));
        return resultat;
    }

    /** Une séance du cabinet courant, lecture simple (aucun verrou, aucune entité retenue dans la session). */
    @Transactional(readOnly = true)
    public Optional<SeancePourEncaissement> pourEncaissement(UUID id) {
        return Optional.ofNullable(pourEncaissement(List.of(id)).get(id));
    }

    /**
     * Relit la séance sous verrou PARTAGÉ ({@code FOR SHARE}) : statut et PEC faisant foi jusqu'à la fin de la transaction de l'appelant. Ordre global
     * des verrous : à appeler APRÈS le verrou de la PEC. Exige une transaction ouverte.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Optional<SeancePourEncaissement> pourEncaissementVerrouPartage(UUID id) {
        return rendezVous.findByIdForShare(id, TenantContext.courant()).map(SeancePourEncaissement::de);
    }

    /** Identifiants des séances EFFECTUE d'un patient du cabinet courant (projection, sans audit : l'appelant audite son cas d'usage). */
    @Transactional(readOnly = true)
    public List<UUID> effectuesDuPatient(UUID patientId) {
        return rendezVous.idsEffectuesDuPatient(TenantContext.courant(), patientId);
    }

    /** Identifiants des séries d'un patient du cabinet courant (la plus récente d'abord). Lecture seule, sans audit : réservé au chargeur de démonstration. */
    @Transactional(readOnly = true)
    public java.util.List<UUID> seriesDuPatient(UUID patientId) {
        return series.findByCabinetIdAndPatientIdOrderByDateDebutDescCreatedAtDescIdAsc(TenantContext.courant(), patientId).stream()
                .map(tn.kine.rendezvous.domain.SerieSeances::getId).toList();
    }

    /** Comptes de chaque PEC demandée ; une PEC sans rendez-vous est absente de la carte (l'appelant prend {@link ComptagePec#VIDE}). */
    @Transactional(readOnly = true)
    public Map<UUID, ComptagePec> compter(Collection<UUID> pecIds) {
        if (pecIds.isEmpty()) return Map.of();
        record Cumul(int normaux, int horsAccord, int planifies, Instant premier, Instant dernier) {}
        Map<UUID, Cumul> cumuls = new HashMap<>();
        for (Object[] ligne : rendezVous.compterParPec(TenantContext.courant(), pecIds)) {
            UUID pec = (UUID) ligne[0];
            StatutRendezVous statut = (StatutRendezVous) ligne[1];
            boolean horsAccord = (Boolean) ligne[2];
            int nombre = ((Number) ligne[3]).intValue();
            Cumul c = cumuls.getOrDefault(pec, new Cumul(0, 0, 0, null, null));
            int normaux = c.normaux();
            int hors = c.horsAccord();
            int planifies = c.planifies();
            Instant premier = c.premier();
            Instant dernier = c.dernier();
            if (statut == StatutRendezVous.EFFECTUE) {
                if (horsAccord) hors += nombre; else normaux += nombre;
                Instant min = (Instant) ligne[4];
                Instant max = (Instant) ligne[5];
                premier = premier == null || min.isBefore(premier) ? min : premier;
                dernier = dernier == null || max.isAfter(dernier) ? max : dernier;
            } else if (statut == StatutRendezVous.PLANIFIE) {
                planifies += nombre;
            }
            cumuls.put(pec, new Cumul(normaux, hors, planifies, premier, dernier));
        }
        Map<UUID, ComptagePec> resultat = new HashMap<>();
        cumuls.forEach((id, c) -> resultat.put(id, new ComptagePec(c.normaux(), c.horsAccord(), c.planifies(), c.premier(), c.dernier())));
        return resultat;
    }
}
