package tn.kine.priseencharge.service;

/**
 * Compteurs d'une PEC (ADR-024), calculés à la lecture, jamais stockés. {@code restantes} et {@code aPlanifier} sont nuls (inconnus) tant que
 * l'accord est EN_ATTENTE.
 */
public record Compteurs(int prescrites, int autorisees, int faites, int horsAccord, int planifiees, Integer restantes, Integer aPlanifier,
                        int depassement, boolean alerte) {}
