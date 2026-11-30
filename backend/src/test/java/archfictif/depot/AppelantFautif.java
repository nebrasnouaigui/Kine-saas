package archfictif.depot;

/** Fictif : un appelant NON autorisé (violation), qui référence aussi la valeur réservée hors de la méthode autorisée. */
public class AppelantFautif {
    public void faire(Cible c) { c.deposer(); }
    public Cible.Etat autre() { return Cible.Etat.DEPOSEE; }
}
