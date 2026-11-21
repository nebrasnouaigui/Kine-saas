package tn.kine.cabinet.service;

import java.time.LocalDate;
import java.util.UUID;

/** Un jour férié du cabinet, tel qu'exposé aux autres couches (aucune entité ne sort du module). */
public record JourFerieVue(UUID id, LocalDate jour, String libelle) {}
