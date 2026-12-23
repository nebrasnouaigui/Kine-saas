package archfictif.verrou.pec;

import archfictif.verrou.Intermediaire;

/** Atteint le verrou par un intermédiaire extérieur au paquet : la règle (directe) ne le détecte pas. */
public class Transitif {
    public void agir() { new Intermediaire().passer(); }
}
