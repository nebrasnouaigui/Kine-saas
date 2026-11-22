package tn.kine.facturation.service;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.cabinet.service.ParametresCabinet;
import tn.kine.commun.montant.Millimes;
import tn.kine.commun.numerotation.Numerotation;
import tn.kine.commun.numerotation.PorteeNumerotation;
import tn.kine.commun.numerotation.TypeNumero;
import tn.kine.commun.tenant.TenantContext;
import tn.kine.facturation.domain.Encaissement;
import tn.kine.facturation.domain.EncaissementRepository;
import tn.kine.facturation.domain.Facture;
import tn.kine.facturation.domain.FactureRepository;
import tn.kine.facturation.domain.ModePaiement;
import tn.kine.facturation.domain.MotifAvoir;
import tn.kine.facturation.domain.PaiementPatient;
import tn.kine.facturation.domain.PaiementPatientRepository;
import tn.kine.facturation.domain.Recu;
import tn.kine.facturation.domain.RecuRepository;
import tn.kine.facturation.service.CalculFacture.Ventilation;
import tn.kine.patient.service.PatientDemo;
import tn.kine.patient.service.PatientResume;
import tn.kine.patient.service.PatientResumeLecture;
import tn.kine.priseencharge.service.PecLecture;
import tn.kine.rendezvous.service.RendezVousLecture;
import tn.kine.rendezvous.service.RendezVousLecture.SeancePourEncaissement;

/**
 * Jeu de démonstration FICTIF de l'encaissement (profil demo, ADR-013, plan S6a section 9). Réservé au chargeur de démo (règle ArchUnit R7) ; n'existe pas
 * hors du profil demo. Chargé APRÈS {@code PecDemo} : tenant explicite, horloge injectable (« hier » et « aujourd'hui » au fuseau du cabinet), idempotent,
 * SANS ligne d'audit (le journal de démo reste maîtrisé par AuditAmorcageDemo). Cabinet A en MODE ESSAI (aucune validation du comptable) : les factures
 * portent les numéros {@code E-000n}. Les numéros viennent de {@link Numerotation} comme en usage réel. Cabinet B : rien. Aucune donnée réelle : tarif 26 500
 * millimes, identification fiscale et adresse FICTIVES.
 */
@Service
@Profile("demo")
public class EncaissementDemo {

    static final long TARIF_PAR_DEFAUT = 26_500;
    static final long TARIF_HORS_CNAM = 11_500;

    private enum Jour { HIER, AUJOURDHUI }

    /** Une écriture de la séquence : un paiement (ou une annulation du dernier), une émission de facture ou un avoir. */
    private sealed interface Action permits Payer, AnnulerDernier, Facturer, Avoir {}
    private record Payer(long montant, ModePaiement mode) implements Action {}
    private record AnnulerDernier() implements Action {}
    private record Facturer() implements Action {}
    private record Avoir(MotifAvoir motif) implements Action {}

    /** @param rang rang (0 à n-1, par ordre chronologique) de la séance EFFECTUE du patient ; -1 = la séance hors accord */
    private record Etape(String patient, int rang, Jour jour, long total, List<Action> actions) {}

    private static final List<Etape> ETAPES = List.of(
            new Etape("P01", 0, Jour.HIER, TARIF_PAR_DEFAUT, List.of(new Payer(15_000, ModePaiement.ESPECES))),
            new Etape("P08", 0, Jour.HIER, TARIF_HORS_CNAM, List.of(new Payer(11_500, ModePaiement.ESPECES))),
            new Etape("P08", 1, Jour.HIER, TARIF_HORS_CNAM, List.of(new Payer(11_500, ModePaiement.CHEQUE))),
            new Etape("P09", 0, Jour.HIER, TARIF_HORS_CNAM, List.of(new Payer(11_500, ModePaiement.VIREMENT))),
            new Etape("P18", 0, Jour.HIER, TARIF_PAR_DEFAUT, List.of(new Payer(15_000, ModePaiement.ESPECES))),
            new Etape("P01", 1, Jour.AUJOURDHUI, TARIF_PAR_DEFAUT, List.of(new Payer(10_000, ModePaiement.ESPECES))),
            new Etape("P08", 2, Jour.AUJOURDHUI, TARIF_HORS_CNAM,
                    List.of(new Payer(11_500, ModePaiement.ESPECES), new AnnulerDernier(), new Payer(11_500, ModePaiement.VIREMENT))),
            new Etape("P18", 1, Jour.AUJOURDHUI, TARIF_PAR_DEFAUT, List.of(new Payer(15_000, ModePaiement.ESPECES), new AnnulerDernier())),
            new Etape("P18", 2, Jour.AUJOURDHUI, TARIF_PAR_DEFAUT, List.of(new Payer(5_000, ModePaiement.CHEQUE))),
            new Etape("P09", 1, Jour.AUJOURDHUI, TARIF_HORS_CNAM, List.of(new Facturer(), new Avoir(MotifAvoir.ERREUR_MONTANT))),
            new Etape("P05", -1, Jour.AUJOURDHUI, TARIF_PAR_DEFAUT, List.of()));

    private final EncaissementRepository encaissements;
    private final PaiementPatientRepository paiements;
    private final RecuRepository recus;
    private final FactureRepository factures;
    private final RendezVousLecture seances;
    private final PecLecture pecs;
    private final PatientResumeLecture patients;
    private final Numerotation numerotation;
    private final CabinetService cabinets;
    private final PlatformTransactionManager transactions;
    private final Clock clock;

    public EncaissementDemo(EncaissementRepository encaissements, PaiementPatientRepository paiements, RecuRepository recus, FactureRepository factures,
                            RendezVousLecture seances, PecLecture pecs, PatientResumeLecture patients, Numerotation numerotation, CabinetService cabinets,
                            PlatformTransactionManager transactions, Clock clock) {
        this.encaissements = encaissements;
        this.paiements = paiements;
        this.recus = recus;
        this.factures = factures;
        this.seances = seances;
        this.pecs = pecs;
        this.patients = patients;
        this.numerotation = numerotation;
        this.cabinets = cabinets;
        this.transactions = transactions;
        this.clock = clock;
    }

    /** À appeler HORS de toute transaction ouverte, APRÈS {@code PecDemo#charger}. Seul le cabinet A reçoit des encaissements. */
    public void charger(UUID cabinetId, UUID kineId) {
        TenantContext.executerPour(cabinetId, () -> {
            if (Boolean.TRUE.equals(new TransactionTemplate(transactions).execute(statut -> encaissements.existsByCabinetId(cabinetId)))) {
                return null; // idempotent : les encaissements de démonstration sont déjà là
            }
            cabinets.parametrerFacturationPourDemo(cabinetId, TARIF_PAR_DEFAUT, "FICTIF-DEMO-0000", "Adresse fictive, Tunis (démo)");
            int[] ordre = {0};
            for (Etape etape : ETAPES) {
                new TransactionTemplate(transactions).executeWithoutResult(statut -> etape(cabinetId, kineId, etape, ordre));
            }
            return null;
        });
    }

    private void etape(UUID cabinetId, UUID kineId, Etape etape, int[] ordre) {
        ParametresCabinet parametres = cabinets.parametres(cabinetId);
        ZoneId fuseau = ZoneId.of(parametres.fuseau());
        Instant maintenant = clock.instant();
        Instant instant = etape.jour() == Jour.HIER ? maintenant.minus(java.time.Duration.ofDays(1)) : maintenant;
        LocalDate date = instant.atZone(fuseau).toLocalDate();

        UUID patientId = PatientDemo.idDe(etape.patient());
        SeancePourEncaissement seance = seance(patientId, etape.rang());
        Optional<Millimes> tarifPec = seance.pecId() == null ? Optional.empty() : pecs.verrouillerEtLireTarif(seance.pecId());
        Millimes total = Millimes.de(etape.total());
        Millimes part = seance.pecId() != null && !seance.horsAccord() ? tarifPec.orElse(Millimes.ZERO) : Millimes.ZERO;
        Millimes reste = ResteAChargeCalcul.reste(total, part);
        Encaissement e = encaissements.saveAndFlush(Encaissement.ouvrir(UUID.randomUUID(), seance.id(), patientId, seance.pecId(), seance.horsAccord(),
                total.valeur(), part.valeur(), reste.valeur(), instant));
        TypeDocument document = PolitiqueDocumentPatient.typeDocument(e.getPecId(), e.isHorsAccord());

        PaiementPatient dernier = null;
        for (Action action : etape.actions()) {
            Instant t = instant.plusMillis(++ordre[0]);
            switch (action) {
                case Payer p -> {
                    dernier = paiements.saveAndFlush(PaiementPatient.payer(UUID.randomUUID(), e.getId(), p.montant(), p.mode(), date, kineId, t));
                    if (document == TypeDocument.RECU) {
                        int numero = numerotation.allouer(cabinetId, TypeNumero.RECU, PorteeNumerotation.cle(t, fuseau));
                        recus.saveAndFlush(Recu.emettre(UUID.randomUUID(), dernier.getId(), PorteeNumerotation.annee(t, fuseau), numero, t));
                    } else if (soldeNul(e) && factures.findActive(e.getId(), cabinetId).isEmpty()) {
                        facturer(cabinetId, kineId, e, seance, patientId, parametres, fuseau, t);
                    }
                }
                case AnnulerDernier a -> {
                    final PaiementPatient cible = dernier;
                    PaiementPatient annulation = paiements.saveAndFlush(PaiementPatient.annulationDe(UUID.randomUUID(), cible, date, kineId, t));
                    recus.findByPaiementIdAndCabinetId(cible.getId(), cabinetId).ifPresent(r -> {
                        r.annuler();
                        recus.saveAndFlush(r);
                    });
                    dernier = annulation;
                }
                case Facturer f -> facturer(cabinetId, kineId, e, seance, patientId, parametres, fuseau, t);
                case Avoir a -> {
                    Facture origine = factures.findActive(e.getId(), cabinetId).orElseThrow();
                    int numero = numerotation.allouer(cabinetId, TypeNumero.FACTURE_ESSAI, PorteeNumerotation.cle(t, fuseau));
                    Ventilation v = CalculFacture.avoirDe(new Ventilation(Millimes.de(origine.getTotalTtcMillimes()), Millimes.de(origine.getTotalHtMillimes()),
                            Millimes.de(origine.getTotalTvaMillimes())));
                    Facture avoir = Facture.avoirDe(UUID.randomUUID(), origine, PorteeNumerotation.annee(t, fuseau), numero, t.atZone(fuseau).toLocalDate(), a.motif(),
                            v.ttc().valeur(), v.ht().valeur(), v.tva().valeur(), kineId, t);
                    origine.annuler();
                    factures.saveAndFlush(origine);
                    factures.saveAndFlush(avoir);
                }
            }
        }
    }

    /** Solde nul à cet instant : calculé depuis les lignes, comme en usage réel. */
    private boolean soldeNul(Encaissement e) {
        long net = 0;
        for (var t : paiements.totaux(List.of(e.getId()), TenantContext.courant())) {
            net += t.type() == tn.kine.facturation.domain.TypePaiement.PAIEMENT ? t.total() : -t.total();
        }
        return e.getResteAChargeMillimes() - net == 0;
    }

    private void facturer(UUID cabinetId, UUID kineId, Encaissement e, SeancePourEncaissement seance, UUID patientId, ParametresCabinet parametres, ZoneId fuseau,
                          Instant t) {
        PatientResume patient = patients.resumes(List.of(patientId)).get(patientId);
        String client = patient == null ? "" : (patient.prenom() + " " + patient.nom()).strip();
        Ventilation v = CalculFacture.depuisTtc(Millimes.de(e.getResteAChargeMillimes()), parametres.tauxTvaBp());
        int numero = numerotation.allouer(cabinetId, TypeNumero.FACTURE_ESSAI, PorteeNumerotation.cle(t, fuseau));
        factures.saveAndFlush(Facture.emettre(UUID.randomUUID(), e.getId(), patientId, true, PorteeNumerotation.annee(t, fuseau), numero, t.atZone(fuseau).toLocalDate(),
                seance.debut().atZone(fuseau).toLocalDate(), parametres.tauxTvaBp(), v.ttc().valeur(), v.ht().valeur(), v.tva().valeur(), client,
                cabinets.trouver(cabinetId).orElseThrow().nom(), parametres.identifiantFiscal(), parametres.adresse(), kineId, t));
    }

    /** La séance EFFECTUE de rang donné (ordre chronologique), ou la séance hors accord si {@code rang} vaut -1. */
    private SeancePourEncaissement seance(UUID patientId, int rang) {
        List<UUID> ids = seances.effectuesDuPatient(patientId);
        Map<UUID, SeancePourEncaissement> lues = seances.pourEncaissement(ids);
        List<SeancePourEncaissement> triees = new ArrayList<>(lues.values());
        triees.sort(Comparator.comparing(SeancePourEncaissement::debut));
        if (rang == -1) return triees.stream().filter(SeancePourEncaissement::horsAccord).findFirst().orElseThrow();
        return triees.get(rang);
    }
}
