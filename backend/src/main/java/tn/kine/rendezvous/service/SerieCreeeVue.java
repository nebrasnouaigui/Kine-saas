package tn.kine.rendezvous.service;

import java.util.List;
import java.util.UUID;

/** Série créée : durée RÉSOLUE, rendez-vous créés et, avec {@code SAUTER}, les occurrences en conflit qui n'ont pas été créées. */
public record SerieCreeeVue(UUID serieId, int dureeMinutes, List<RendezVousVue> rendezVous, List<Occurrence> datesSautees) {}
