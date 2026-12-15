package tn.kine.priseencharge.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Cycle de vie d'une PEC (axe 2, ADR-018 amendé) : BROUILLON, CONFIRMEE (validation interne du kiné, pas un accord CNAM). DEPOSEE et
 * REMBOURSEE ne sont JAMAIS posés par S4 (S7a) : ils sont connus ici pour que la table des transitions et le verrou soient complets.
 * Ce sont les seules références à ces deux valeurs dans le code de production (règle ArchUnit du plan S4, test 26).
 */
public enum StatutCycle {
    BROUILLON, CONFIRMEE, DEPOSEE, REMBOURSEE;

    /** Transitions autorisées (réouverture comprise) ; tout le reste est interdit. */
    private static Set<StatutCycle> suivants(StatutCycle de) {
        return switch (de) {
            case BROUILLON -> EnumSet.of(CONFIRMEE);
            case CONFIRMEE -> EnumSet.of(BROUILLON, DEPOSEE);
            case DEPOSEE -> EnumSet.of(REMBOURSEE);
            case REMBOURSEE -> EnumSet.noneOf(StatutCycle.class);
        };
    }

    public boolean peutPasserA(StatutCycle vers) {
        return suivants(this).contains(vers);
    }

    /** Une PEC déposée ou remboursée ne bouge plus (409 PEC_VERROUILLEE). */
    public boolean verrouille() {
        return this == DEPOSEE || this == REMBOURSEE;
    }
}
