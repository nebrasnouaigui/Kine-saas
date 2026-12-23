package tn.kine.rendezvous.service;

import java.util.List;
import tn.kine.utilisateur.service.PraticienResume;

/** Résultat d'une simulation de série : rien n'est écrit ; le conflit est calculé PAR PRATICIEN sur la durée réelle de chaque occurrence.
 * {@code joursFeriesSautes} (S3b) : fériés du cabinet rencontrés et sautés, jamais comptés comme conflits. */
public record SimulationVue(PraticienResume praticien, int dureeMinutes, List<Occurrence> occurrences, int nombreConflits,
                            List<JourFerieSaute> joursFeriesSautes) {}
