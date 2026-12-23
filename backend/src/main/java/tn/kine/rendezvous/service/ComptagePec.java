package tn.kine.rendezvous.service;

import java.time.Instant;

/**
 * Comptes bruts des rendez-vous rattachés à une PEC (ADR-024) : EFFECTUE normaux, EFFECTUE hors accord, PLANIFIE, et premier et dernier
 * début des rendez-vous EFFECTUE (nuls s'il n'y en a aucun).
 */
public record ComptagePec(int effectuesNormaux, int effectuesHorsAccord, int planifies, Instant premierEffectue, Instant dernierEffectue) {
    public static final ComptagePec VIDE = new ComptagePec(0, 0, 0, null, null);
}
