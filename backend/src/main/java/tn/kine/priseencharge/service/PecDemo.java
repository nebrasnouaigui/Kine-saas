package tn.kine.priseencharge.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.commun.crypto.DomaineIndex;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.patient.service.PatientDemo;
import tn.kine.priseencharge.domain.DecisionAccord;
import tn.kine.priseencharge.domain.PriseEnCharge;
import tn.kine.priseencharge.domain.PriseEnChargeRepository;
import tn.kine.priseencharge.domain.QualitePec;
import tn.kine.rendezvous.service.ControleAccord;
import tn.kine.rendezvous.service.PlacesPec;
import tn.kine.rendezvous.service.RattachementSerie;
import tn.kine.rendezvous.service.RendezVousLecture;

/**
 * Jeu de démonstration FICTIF des PEC (profil demo, ADR-013, plan S4 section 5). Réservé au chargeur de démo (règle ArchUnit R7) ; n'existe pas
 * hors du profil demo. Chargé APRÈS l'agenda : chiffrement et index aveugle réels (convertisseurs de l'entité), rattachement des séries par
 * {@link ControleAccord} et {@link RattachementSerie} (séances hors accord posées comme en usage réel), SANS ligne d'audit (le journal de démo
 * reste maîtrisé par AuditAmorcageDemo). Bureaux = vrais codes du référentiel, sauf E6 (99, inconnu). N° d'assuré fictifs 9900xxxx + clé 1x.
 * Idempotent. E9 reste volontairement SANS séance rattachée : S4-19 le montre (séries déjà faites, PEC créée après coup).
 */
@Service
@Profile("demo")
public class PecDemo {

    /** @param serie code du patient dont on rattache l'unique série de démonstration, ou nul (aucune séance rattachée) */
    private record Pec(String code, String patient, String serie, String bureau, int numero, int prescrites, DecisionAccord decision, Integer autorisees,
                       boolean confirmee) {}

    private static final List<Pec> PECS_A = List.of(
            new Pec("E1", "P01", "P01", "13", 1, 10, DecisionAccord.ACCORDEE, 8, false),
            new Pec("E2", "P04", "P04", "13", 2, 10, DecisionAccord.ACCORDEE, 10, true),
            new Pec("E3", "P05", "P05", "15", 1, 6, DecisionAccord.ACCORDEE, 6, false),
            new Pec("E4", "P06", "P06", "81", 1, 8, DecisionAccord.EN_ATTENTE, null, false),
            new Pec("E5", "P07", "P07", "85", 1, 6, DecisionAccord.ACCORDEE, 6, true),
            new Pec("E6", "P07", null, "99", 1, 10, DecisionAccord.EN_ATTENTE, null, false),
            new Pec("E7", "P17", "P17", "55", 1, 8, DecisionAccord.REFUSEE, null, false),
            new Pec("E8", "P18", "P18", "13", 3, 8, DecisionAccord.ACCORDEE, 8, true),
            new Pec("E9", "P09", null, "14", 1, 4, DecisionAccord.EN_ATTENTE, null, false));

    private static final long TARIF_MILLIMES = 11_500;

    private final PriseEnChargeRepository pecs;
    private final RendezVousLecture rendezVous;
    private final ControleAccord controleAccord;
    private final RattachementSerie rattachement;
    private final Hmac hmac;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public PecDemo(PriseEnChargeRepository pecs, RendezVousLecture rendezVous, ControleAccord controleAccord, RattachementSerie rattachement, Hmac hmac,
                   PlatformTransactionManager transactions, Clock clock) {
        this.pecs = pecs;
        this.rendezVous = rendezVous;
        this.controleAccord = controleAccord;
        this.rattachement = rattachement;
        this.hmac = hmac;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** À appeler HORS de toute transaction ouverte, APRÈS {@code AgendaDemo#charger}. Seul le cabinet A reçoit des PEC. */
    public void charger(UUID cabinetId, UUID kineId) {
        TenantContext.executerPour(cabinetId, () -> {
            if (Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(statut -> pecs.existsByCabinetId(cabinetId)))) {
                return null; // idempotent : les PEC de démonstration sont déjà là
            }
            for (int i = 0; i < PECS_A.size(); i++) {
                Pec d = PECS_A.get(i);
                int rang = i + 1;
                new TransactionTemplate(transactions).executeWithoutResult(statut -> creer(cabinetId, kineId, d, rang));
            }
            return null;
        });
    }

    private void creer(UUID cabinetId, UUID kineId, Pec d, int rang) {
        Instant maintenant = clock.instant();
        UUID patientId = PatientDemo.idDe(d.patient());
        String racine = String.format("9900%04d", 100 + rang);
        String cle = "1" + (rang % 10);
        String bidx = hmac.indexAveugle(cabinetId, DomaineIndex.AFFILIATION, racine + cle);
        QualitePec qualite = rang % 2 == 1 ? QualitePec.ASSURE : null;
        var valeurs = new PriseEnCharge.Valeurs(d.bureau(), clock.instant().atZone(clock.getZone()).getYear(), d.numero(), qualite, racine, cle, bidx, null, d.prescrites(), TARIF_MILLIMES, (short) 3,
                "ORD-DEMO-" + d.code());
        PriseEnCharge p = PriseEnCharge.creer(UUID.randomUUID(), patientId, kineId, valeurs, maintenant);
        var accord = ReglesPec.calculerAccord(d.decision(), d.autorisees(), d.prescrites());
        p.enregistrerAccord(accord.statut(), accord.nbAutorisees(), maintenant);
        if (d.confirmee()) p.confirmer(kineId, maintenant);
        pecs.saveAndFlush(p);
        if (d.serie() != null) {
            List<UUID> series = rendezVous.seriesDuPatient(patientId);
            PlacesPec places = controleAccord.verrouillerEtLire(p.getId(), patientId);
            for (UUID serie : series) rattachement.rattacher(serie, p.getId(), patientId, places, true);
        }
    }
}
