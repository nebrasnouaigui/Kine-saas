package tn.kine.facturation.service;

/** Pourquoi la part CNAM d'un encaissement est à régulariser (la séance a changé de PEC ou de statut « hors accord » depuis l'ouverture). */
public enum MotifRegularisation {
    PEC_AJOUTEE, PEC_RETIREE, PEC_CHANGEE, HORS_ACCORD_MODIFIE
}
