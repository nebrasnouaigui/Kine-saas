package tn.kine.priseencharge.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import tn.kine.priseencharge.domain.DecisionAccord;
import tn.kine.priseencharge.domain.StatutAccord;
import tn.kine.priseencharge.domain.StatutCycle;

/**
 * Règles métier PURES de la PEC (sans Spring ni base) : transitions du cycle, confirmation, accord, champs figés, compteurs (ADR-018,
 * ADR-024). Les noms de champs sont ceux de {@code PecEcriture} (contrat). Aucune référence à DEPOSEE ni REMBOURSEE ici : le verrou passe
 * par {@link StatutCycle#verrouille()}.
 */
public final class ReglesPec {

    /** Seuil unique de l'alerte « presque épuisé » (ADR-024) : vrai quand {@code restantes <= 2}. */
    public static final int SEUIL_ALERTE_RESTANTES = 2;

    /** Champs figés après la confirmation (la réouverture les libère). Libres : frequenceParSemaine, referenceOrdonnance, accord, nbAutorisees. */
    public static final Set<String> CHAMPS_FIGES_APRES_CONFIRMATION = Set.of("responsableId", "bureauCnam", "annee", "numeroOrdre", "qualite",
            "affiliationRacine", "affiliationCle", "nomAssure", "nbPrescrites", "tarifCnamMillimes");

    private ReglesPec() {}

    /** Résultat du calcul d'un accord : statut effectif (REDUITE déduit) et séances autorisées. */
    public record AccordCalcule(StatutAccord statut, int nbAutorisees) {}

    public static boolean transitionAutorisee(StatutCycle de, StatutCycle vers) {
        return de.peutPasserA(vers);
    }

    /**
     * Pourquoi la confirmation est refusée, ou vide si elle est possible côté cycle et accord : {@code TRANSITION_INTERDITE} (le cycle n'est
     * pas BROUILLON) ou {@code PEC_REFUSEE} (accord REFUSEE). Aucun accord reçu n'est exigé (décision du CEO).
     */
    public static Optional<String> refusConfirmation(StatutCycle cycle, StatutAccord accord) {
        if (!transitionAutorisee(cycle, StatutCycle.CONFIRMEE)) return Optional.of("TRANSITION_INTERDITE");
        if (accord == StatutAccord.REFUSEE) return Optional.of("PEC_REFUSEE");
        return Optional.empty();
    }

    /** Champs à compléter avant de confirmer : racine, clé, prescrites > 0, tarif > 0. Ni le bureau ni la qualité ne sont jamais exigés. */
    public static List<String> champsManquantsPourConfirmer(String affiliationRacine, String affiliationCle, int nbPrescrites, Long tarifCnamMillimes) {
        List<String> manquants = new ArrayList<>();
        if (affiliationRacine == null || affiliationRacine.isBlank()) manquants.add("affiliationRacine");
        if (affiliationCle == null || affiliationCle.isBlank()) manquants.add("affiliationCle");
        if (nbPrescrites <= 0) manquants.add("nbPrescrites");
        if (tarifCnamMillimes == null || tarifCnamMillimes <= 0) manquants.add("tarifCnamMillimes");
        return manquants;
    }

    /** L'accord s'enregistre en BROUILLON et en CONFIRMEE, pas quand le cycle est verrouillé. */
    public static boolean accordEnregistrable(StatutCycle cycle) {
        return !cycle.verrouille();
    }

    /**
     * Une PEC est déposable si et seulement si son cycle est CONFIRMEE (ADR-032 H7a-2) : validation interne faite, pas encore déposée. Aucune autre classe ne décide du dépôt
     * (la méthode de domaine {@code PriseEnCharge.deposer} le refuse aussi depuis tout autre cycle).
     */
    public static boolean deposable(StatutCycle cycle) {
        return cycle == StatutCycle.CONFIRMEE;
    }

    public static boolean reouverturePossible(StatutCycle cycle) {
        return transitionAutorisee(cycle, StatutCycle.BROUILLON);
    }

    /**
     * Statut et séances autorisées pour une décision. ACCORDEE exige {@code nbAutorisees >= 1} (le service le valide avant) ; REDUITE est
     * déduit quand {@code nbAutorisees < nbPrescrites}. REFUSEE et EN_ATTENTE : zéro autorisée. {@code nbPrescrites} n'est jamais écrasé.
     */
    public static AccordCalcule calculerAccord(DecisionAccord decision, Integer nbAutorisees, int nbPrescrites) {
        return switch (decision) {
            case REFUSEE -> new AccordCalcule(StatutAccord.REFUSEE, 0);
            case EN_ATTENTE -> new AccordCalcule(StatutAccord.EN_ATTENTE, 0);
            case ACCORDEE -> {
                if (nbAutorisees == null || nbAutorisees < 1) throw new IllegalArgumentException("nbAutorisees >= 1 requis pour ACCORDEE");
                yield new AccordCalcule(nbAutorisees < nbPrescrites ? StatutAccord.REDUITE : StatutAccord.ACCORDEE, nbAutorisees);
            }
        };
    }

    public static boolean modifiable(String champ, StatutCycle cycle) {
        if (cycle.verrouille()) return false;
        return cycle == StatutCycle.BROUILLON || !CHAMPS_FIGES_APRES_CONFIRMATION.contains(champ);
    }

    /** Parmi les champs que la requête modifie réellement, ceux qui sont refusés dans ce cycle (dans l'ordre reçu). */
    public static List<String> champsRefuses(StatutCycle cycle, Collection<String> champsModifies) {
        return champsModifies.stream().filter(c -> !modifiable(c, cycle)).toList();
    }

    /**
     * Séances qui comptent normalement pour de nouveaux EFFECTUE : {@code max(0, autorisees - faites)} pour ACCORDEE et REDUITE ; zéro quand
     * l'accord est EN_ATTENTE (le port le signale à part) ou REFUSEE (toute séance faite est hors accord).
     */
    public static int placesNormales(StatutAccord accord, int nbAutorisees, int faites) {
        if (accord == StatutAccord.EN_ATTENTE || accord == StatutAccord.REFUSEE) return 0;
        return Math.max(0, nbAutorisees - faites);
    }

    public static Compteurs compteurs(StatutAccord accord, int prescrites, int autorisees, int faites, int horsAccord, int planifiees) {
        boolean enAttente = accord == StatutAccord.EN_ATTENTE;
        Integer restantes = enAttente ? null : Math.max(0, autorisees - faites);
        Integer aPlanifier = restantes == null ? null : Math.max(0, restantes - planifiees);
        int depassement = enAttente ? 0 : Math.max(0, faites - autorisees);
        boolean alerte = restantes != null && restantes <= SEUIL_ALERTE_RESTANTES;
        return new Compteurs(prescrites, autorisees, faites, horsAccord, planifiees, restantes, aPlanifier, depassement, alerte);
    }
}
