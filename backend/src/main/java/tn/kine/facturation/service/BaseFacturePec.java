package tn.kine.facturation.service;

import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;

/** Base de la facture CNAM (ADR-029 point 1) : le montant TTC d'une séance facturable. UNE implémentation active, choisie par un seul @Bean. */
public interface BaseFacturePec {

    BaseFacturation code();

    Millimes montantTtc(Seance seance, Millimes tarifCnamPec);
}
