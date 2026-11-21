package tn.kine.rendezvous.service;

import java.time.LocalDate;
import java.util.UUID;
import tn.kine.utilisateur.service.PraticienResume;

/**
 * Une série de séances d'un patient avec ses comptes (S4-19) : sert à choisir la série à rattacher après coup à une PEC. Les comptes portent
 * sur les rendez-vous ACTUELS de la série ; {@code pecId} est la PEC indicative de la série.
 */
public record SerieResumeVue(UUID id, PraticienResume praticien, int nombre, int dureeMinutes, LocalDate dateDebut, UUID pecId, int nbRendezVous,
                             int nbEffectues, int nbSansPec) {}
