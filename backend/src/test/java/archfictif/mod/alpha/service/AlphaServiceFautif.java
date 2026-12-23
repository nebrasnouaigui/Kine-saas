package archfictif.mod.alpha.service;

import archfictif.mod.beta.domain.BetaEntite;

/** Fautif : touche le domaine dun autre module. */
public class AlphaServiceFautif {
    public Object lire() { return new BetaEntite(); }
}
