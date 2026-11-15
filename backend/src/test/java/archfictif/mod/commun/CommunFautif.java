package archfictif.mod.commun;

import archfictif.mod.alpha.service.AlphaServiceConforme;

/** Fautif : le paquet commun depend dun module. */
public class CommunFautif {
    public Object lire() { return new AlphaServiceConforme(); }
}
