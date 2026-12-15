package tn.kine.facturation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.FactureSeanceRepository;
import tn.kine.rendezvous.domain.RendezVousRepository;
import tn.kine.support.ClientHttp;

/**
 * S6b T6 (dette D-76) : les requêtes du lot 1 et du lot 2 portent LE CABINET en paramètre EN PLUS du filtre de session ({@code @TenantId}) : défense en profondeur.
 * Chaque requête est jouée dans les trois cas : le bon cabinet (résultat non vide), un autre cabinet dans la session (le filtre de session suffit), et un autre
 * cabinet DANS LE PARAMÈTRE alors que la session est celle du propriétaire (seul le prédicat explicite refuse : c'est lui que ce test protège, M6 et M6b de la revue).
 * Données fictives.
 */
class FacturationFiltresCabinetTest extends FacturePecTestBase {

    @Autowired RendezVousRepository rendezVous;
    @Autowired EncaissementRepository encaissements;
    @Autowired FactureRepository factures;
    @Autowired FactureSeanceRepository lignes;
    @Autowired TransactionTemplate transaction;

    private UUID rdvB;
    private UUID pecB;
    private UUID factureB;
    private UUID encaissementHorsCnamB;
    private UUID rdvHorsCnamB;

    @BeforeEach
    void preparer() throws Exception {
        fixer(Instant.parse("2026-12-07T10:00:00Z"));
        ClientHttp kineB = connecte(KINE_B);
        UUID patientB = patientCnam(kineB, "Hela");
        pecB = pecCreee(kineB, pec(patientB, "13", 1));
        accord(kineB, pecB, "ACCORDEE", 10).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        confirmer(kineB, pecB).andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
        rdvB = seanceEffectueeAvecPec(kineB, patientB, pecB, "2026-12-07", "09:00");
        factureB = facturePecGeneree(kineB, pecB);
        UUID patientHorsCnam = patient(kineB, "Nour");
        rdvHorsCnamB = seanceEffectuee(kineB, patientHorsCnam, "2026-12-09", "09:00");
        encaissementHorsCnamB = encaissementOuvert(kineB, rdvHorsCnamB, 26_500L);
    }

    private <T> T pour(UUID cabinet, Supplier<T> action) {
        return TenantContext.executerPour(cabinet, () -> transaction.execute(s -> action.get()));
    }

    /** Tableau des trois cas pour une requête : [bon cabinet, session A + paramètre A, session B + paramètre A]. */
    private <T> void troisCas(java.util.function.Function<UUID, T> requete, java.util.function.Predicate<T> nonVide) {
        UUID a = cabinetA.id();
        UUID b = cabinetB.id();
        assertThat(pour(b, () -> requete.apply(b))).as("cabinet B, session B").matches(nonVide);
        assertThat(pour(a, () -> requete.apply(a))).as("paramètre A, session A, données de B : le filtre de session").matches(nonVide.negate());
        assertThat(pour(b, () -> requete.apply(a))).as("session B, paramètre A : le prédicat explicite du paramètre").matches(nonVide.negate());
    }

    @Test
    void effectues_de_la_pec_filtre_le_cabinet_en_parametre() {
        troisCas(c -> rendezVous.effectuesDeLaPec(c, pecB), l -> !l.isEmpty());
    }

    @Test
    void rendez_vous_sans_pec_filtre_le_cabinet_en_parametre() {
        troisCas(c -> encaissements.rendezVousSansPec(List.of(rdvHorsCnamB), c), l -> !l.isEmpty());
    }

    @Test
    void facture_active_de_la_pec_filtre_le_cabinet_en_parametre() {
        troisCas(c -> factures.findActivePec(pecB, c), Optional::isPresent);
    }

    @Test
    void facture_ou_avoir_cnam_par_identifiant_filtre_le_cabinet_en_parametre() {
        troisCas(c -> factures.findPecByIdAndCabinetId(factureB, c), Optional::isPresent);
        troisCas(c -> factures.findPecId(factureB, c), Optional::isPresent);
    }

    @Test
    void une_facture_cnam_n_est_jamais_une_facture_de_seance_et_inversement() {
        UUID b = cabinetB.id();
        assertThat(pour(b, () -> factures.findSeanceByIdAndCabinetId(factureB, b))).isEmpty();
        assertThat(pour(b, () -> factures.findPecByIdAndCabinetId(factureB, b))).isPresent();
    }

    @Test
    void lignes_de_facture_filtre_le_cabinet_en_parametre() {
        troisCas(c -> lignes.findByFactureIdAndCabinetIdOrderByRangAsc(factureB, c), l -> !l.isEmpty());
    }

    @Test
    void seance_facturee_active_filtre_le_cabinet_en_parametre() {
        troisCas(c -> lignes.existeActive(rdvB, c), Boolean::booleanValue);
        troisCas(c -> lignes.findActivesParRendezVous(List.of(rdvB), c), l -> !l.isEmpty());
    }

    @Test
    void factures_actives_par_identifiants_filtre_le_cabinet_en_parametre() {
        Collection<UUID> ids = List.of(factureB);
        troisCas(c -> factures.findActivesParIds(ids, c), l -> !l.isEmpty());
    }
}
