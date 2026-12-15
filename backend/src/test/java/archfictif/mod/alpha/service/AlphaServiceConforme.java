package archfictif.mod.alpha.service;

import archfictif.mod.alpha.domain.AlphaEntite;
import archfictif.mod.beta.service.BetaService;

/** Conforme : son propre domaine et le service de lautre module. */
public class AlphaServiceConforme {
    public Object lire() { return new AlphaEntite().toString() + new BetaService().lire(); }
}
