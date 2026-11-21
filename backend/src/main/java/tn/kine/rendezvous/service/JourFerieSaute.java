package tn.kine.rendezvous.service;

import java.time.LocalDate;

/** Un jour férié du cabinet rencontré (et donc sauté) pendant la génération d'une série. Le libellé est un texte saisi par la kiné, pas une donnée de santé. */
public record JourFerieSaute(LocalDate jour, String libelle) {}
