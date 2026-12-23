package tn.kine.commun.crypto;

/** Domaine d'un index aveugle (ADR-021) : un CIN et un passeport de même valeur ne sont jamais en doublon. Patient et PEC partagent AFFILIATION. */
public enum DomaineIndex {
    CIN, PASSEPORT, AFFILIATION
}
