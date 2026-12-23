package archfictif.verrou;

import java.util.UUID;

/** Fixture de la règle « jamais Praticiens.verrouiller » : même signature que le vrai port. */
public class FauxPraticiens {
    public void verrouiller(UUID cabinetId, UUID praticienId) {}
}
