package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.UUID;

/** Modification d'UN rendez-vous : au moins un parmi {@code debut}, {@code dureeMinutes}, {@code praticienId} ; {@code version} obligatoire. */
public record ModificationRendezVous(Instant debut, Integer dureeMinutes, UUID praticienId, long version) {}
