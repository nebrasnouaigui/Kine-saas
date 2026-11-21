package support;

import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base des tests S3b : un jour férié ne se modifie pas et la table de démo est vide (aucun préchargement). Chaque test crée ses propres
 * fériés (libellés fictifs préfixés) et les SUPPRIME en fin de test (et avant, au cas d'un test précédent interrompu) pour ne pas
 * perturber les séries des autres tests (un férié saute les dates des séries de toute la suite).
 */
public abstract class JoursFeriesE2EBase extends AgendaE2EBase {
    protected UUID cabinetA;
    protected UUID cabinetB;

    @BeforeEach
    void preparerFeries() {
        cabinetA = Db.cabinetDe(Config.KINE_A);
        cabinetB = Db.cabinetDe(Config.KINE_B);
        JoursFeriesApi.balayer(kine);
        JoursFeriesApi.balayer(Fixtures.kineB());
    }

    @AfterEach
    void nettoyerFeries() {
        JoursFeriesApi.balayer(Fixtures.kineA());
        JoursFeriesApi.balayer(Fixtures.kineB());
    }
}
