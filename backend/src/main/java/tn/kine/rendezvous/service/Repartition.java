package tn.kine.rendezvous.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Répartition PURE normales / hors accord d'un lot de séances EFFECTUE (ADR-024 amendé, S4-19). Aucune date de PEC en paramètre : hors accord
 * ne dépend QUE du nombre de places normales restantes. L'ordre chronologique n'intervient qu'entre les séances d'un même lot, pour désigner
 * lesquelles sont hors accord (les dernières) ; le compteur ne dépend pas de ce choix.
 */
public final class Repartition {

    private Repartition() {}

    /** @param sansAccord vrai si l'accord est EN_ATTENTE : tout est normal, rien n'est jamais hors accord (signal calculé à l'affichage) */
    public record Resultat(int normales, int horsAccord, boolean sansAccord) {}

    public record Seance(UUID id, Instant debut) {}

    public static Resultat repartir(PlacesPec places, int nbEffectues) {
        if (places.accordEnAttente()) return new Resultat(nbEffectues, 0, true);
        int normales = Math.min(nbEffectues, places.placesNormales());
        return new Resultat(normales, nbEffectues - normales, false);
    }

    /** Identifiants des séances hors accord : les dernières du lot (ordre {@code debut} puis {@code id}) après les {@code normales} premières. */
    public static List<UUID> designerHorsAccord(List<Seance> lot, int normales) {
        return lot.stream().sorted(Comparator.comparing(Seance::debut).thenComparing(Seance::id)).skip(normales).map(Seance::id).toList();
    }
}
