package archfictif.verrou;

import java.util.UUID;

/** Hors du paquet surveillé : appelle le verrou en son nom (chemin transitif, que la règle ne voit pas). */
public class Intermediaire {
    public void passer() { new FauxPraticiens().verrouiller(UUID.randomUUID(), UUID.randomUUID()); }
}
