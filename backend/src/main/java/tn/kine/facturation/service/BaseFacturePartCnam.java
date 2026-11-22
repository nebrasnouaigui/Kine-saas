package tn.kine.facturation.service;

import tn.kine.commun.montant.Millimes;
import tn.kine.facturation.service.SelectionSeancesFacturables.Seance;

/** Part CNAM seule : la ligne d'une séance est le tarif CNAM de la PEC (hypothèse QO-42b, ADR-029 point 1). */
public final class BaseFacturePartCnam implements BaseFacturePec {

    @Override public BaseFacturation code() { return BaseFacturation.PART_CNAM; }

    @Override public Millimes montantTtc(Seance seance, Millimes tarifCnamPec) { return tarifCnamPec; }
}
