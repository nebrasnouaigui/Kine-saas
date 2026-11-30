package archfictif.depot;

/** Fictif : une méthode {@code deposer} que seul l'appelant autorisé peut invoquer, et une valeur d'énumération réservée à une méthode. */
public class Cible {
    public enum Etat { A, DEPOSEE }

    public void deposer() {}

    /** Origine autorisée à référencer {@code Etat.DEPOSEE}. */
    public Etat poser() { return Etat.DEPOSEE; }
}
