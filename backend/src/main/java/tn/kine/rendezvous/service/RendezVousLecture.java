package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.rendezvous.domain.RendezVousRepository;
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
