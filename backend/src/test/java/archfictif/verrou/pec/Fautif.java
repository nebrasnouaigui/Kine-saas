package archfictif.verrou.pec;

import archfictif.verrou.FauxPraticiens;
import java.util.UUID;

public class Fautif {
    public void agir() { new FauxPraticiens().verrouiller(UUID.randomUUID(), UUID.randomUUID()); }
}
