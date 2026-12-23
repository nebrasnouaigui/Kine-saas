package tn.kine.rendezvous.service;

import java.time.Instant;

/** Un créneau candidat d'une série : intervalle semi-ouvert [debut, fin) et indicateur de conflit (faux à la génération). */
public record Occurrence(Instant debut, Instant fin, boolean conflit) {

    public static Occurrence libre(Instant debut, Instant fin) {
        return new Occurrence(debut, fin, false);
    }

    public Occurrence avecConflit(boolean valeur) {
        return new Occurrence(debut, fin, valeur);
    }
}
