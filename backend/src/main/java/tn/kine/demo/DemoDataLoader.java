package tn.kine.demo;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.kine.audit.service.AuditAmorcageDemo;
import tn.kine.cabinet.service.CabinetService;
import tn.kine.commun.config.EnvironnementKine;
import tn.kine.demo.JournalDemo.Compte;
import tn.kine.demo.JournalDemo.LigneJournal;
import tn.kine.facturation.service.EncaissementDemo;
import tn.kine.patient.service.PatientDemo;
import tn.kine.priseencharge.service.PecDemo;
import tn.kine.rendezvous.service.AgendaDemo;
import tn.kine.utilisateur.domain.Role;
import tn.kine.utilisateur.service.UtilisateurDemo;

/**
 * Jeu de données FICTIVES du profil demo (ADR-013) : deux cabinets, des comptes dans des états variés et un journal d'accès
 * réparti sur 30 jours. Tout est @example.test et inventé ; relançable sans doublon ; reproductible (graine fixe).
 */
@Component
@Profile("demo")
public class DemoDataLoader {

    /** Nom historique du cabinet A, conservé pour ne pas dupliquer les bases de démo déjà chargées. */
    public static final String NOM_CABINET = "Cabinet Démo (données fictives)";
    public static final String NOM_CABINET_B = "Cabinet Démo B (fictif)";
    static final String EMAIL_KINE = "kine@example.test";
    static final String EMAIL_SECRETAIRE = "secretaire@example.test";
    static final String EMAIL_KINE_B = "kine-b@example.test";

    private record Spec(Role role, String email, String nom, String prenom, boolean doitChangerMdp, boolean actif, boolean verrouille) {}

    private static final Map<Compte, Spec> COMPTES = new EnumMap<>(Compte.class);

    static {
        COMPTES.put(Compte.KINE, new Spec(Role.KINE, EMAIL_KINE, "Kiné", "Démo", false, true, false));
        COMPTES.put(Compte.SECRETAIRE, new Spec(Role.SECRETAIRE, EMAIL_SECRETAIRE, "Secrétaire", "Démo", false, true, false));
        COMPTES.put(Compte.SANA, new Spec(Role.SECRETAIRE, "sana.fictive@example.test", "Fictive", "Sana", false, true, false));
        COMPTES.put(Compte.RIM, new Spec(Role.SECRETAIRE, "rim.imaginaire@example.test", "Imaginaire", "Rim", false, true, false));
        COMPTES.put(Compte.DESACTIVEE, new Spec(Role.SECRETAIRE, "hela.inventee@example.test", "Inventée", "Hela", false, false, false));
        COMPTES.put(Compte.VERROUILLEE, new Spec(Role.SECRETAIRE, "mouna.factice@example.test", "Factice", "Mouna", false, true, true));
        COMPTES.put(Compte.TEMPORAIRE, new Spec(Role.SECRETAIRE, "dalel.simulee@example.test", "Simulée", "Dalel", true, true, false));
        COMPTES.put(Compte.KINE_B, new Spec(Role.KINE, EMAIL_KINE_B, "Kiné", "Démo B", false, true, false));
    }

    private final CabinetService cabinets;
    private final UtilisateurDemo utilisateurs;
    private final AuditAmorcageDemo audit;
    private final PatientDemo patients;
    private final AgendaDemo agenda;
    private final PecDemo pecs;
    private final EncaissementDemo encaissements;
    private final PlatformTransactionManager transactions;
    private final Clock clock;
    private final String motDePasse;

    public DemoDataLoader(CabinetService cabinets, UtilisateurDemo utilisateurs, AuditAmorcageDemo audit, PatientDemo patients,
                          AgendaDemo agenda, PecDemo pecs, EncaissementDemo encaissements, PlatformTransactionManager transactions, Clock clock,
                          @Value("${kine.demo.mot-de-passe:Demo-Fictif-2026}") String motDePasse) {
        this.cabinets = cabinets;
        this.utilisateurs = utilisateurs;
        this.audit = audit;
        this.patients = patients;
        this.agenda = agenda;
        this.pecs = pecs;
        this.encaissements = encaissements;
        this.transactions = transactions;
        this.clock = clock;
        this.motDePasse = motDePasse;
    }

    /** Le profil demo refuse de démarrer sauf si kine.env vaut dev, test ou demo (règle partagée, B-1). */
    public static void verifierEnvironnement(String env) {
        if (!EnvironnementKine.lire(env).horsProduction()) {
            throw new IllegalStateException("Le profil demo est interdit sauf si kine.env vaut dev, test ou demo");
        }
    }

    /** Identifiants nécessaires à la suite du chargement (les patients sont écrits après le commit des cabinets et des comptes). */
    private record Cabinets(UUID a, UUID kineA, UUID secretaireA, UUID b, UUID kineB) {}

    /**
     * Comptes et journal dans une première transaction ; puis les patients et l'agenda, par cabinet, chacun sous son tenant et dans sa propre
     * transaction (la session Hibernate fixe le tenant à son ouverture : impossible dans la transaction des comptes). Relançable : chaque
     * étape est idempotente.
     */
    public void charger() {
        Cabinets c = new TransactionTemplate(transactions).execute(statut -> chargerComptesEtJournal());
        patients.charger(c.a(), c.secretaireA(), c.b(), c.kineB());
        agenda.charger(c.a(), c.kineA(), c.b(), c.kineB()); // après les patients : l'agenda les référence
        pecs.charger(c.a(), c.kineA()); // après l'agenda : les PEC rattachent ses séries (S4)
        encaissements.charger(c.a(), c.kineA()); // après les PEC : tarif CNAM et séances hors accord (S6a)
    }

    private Cabinets chargerComptesEtJournal() {
        Instant maintenant = clock.instant();

        UUID cabinetA = utilisateurs.cabinetDe(EMAIL_KINE).orElseGet(() -> cabinets.creer(NOM_CABINET, "Africa/Tunis").id());
        List<LigneJournal> journalA = JournalDemo.generer(maintenant);
        Map<Compte, UUID> idsA = creerComptes(cabinetA, List.of(Compte.KINE, Compte.SECRETAIRE, Compte.SANA, Compte.RIM,
                Compte.DESACTIVEE, Compte.VERROUILLEE, Compte.TEMPORAIRE), journalA, maintenant);
        utilisateurs.maintenirVerrou(COMPTES.get(Compte.VERROUILLEE).email());

        UUID cabinetB = utilisateurs.cabinetDe(EMAIL_KINE_B).orElseGet(() -> cabinets.creer(NOM_CABINET_B, "Africa/Tunis").id());
        List<LigneJournal> journalB = JournalDemo.genererCabinetB(maintenant);
        Map<Compte, UUID> idsB = creerComptes(cabinetB, List.of(Compte.KINE_B), journalB, maintenant);

        ecrireJournal(cabinetA, idsA, journalA);
        ecrireJournal(cabinetB, idsB, journalB);
        return new Cabinets(cabinetA, idsA.get(Compte.KINE), idsA.get(Compte.SECRETAIRE), cabinetB, idsB.get(Compte.KINE_B));
    }

    private Map<Compte, UUID> creerComptes(UUID cabinetId, List<Compte> comptes, List<LigneJournal> journal, Instant maintenant) {
        Map<Compte, UUID> ids = new EnumMap<>(Compte.class);
        for (Compte c : comptes) {
            Spec s = COMPTES.get(c);
            Instant creeLe = journal.stream().filter(l -> l.action() == tn.kine.audit.AuditAction.CREATE_UTILISATEUR && l.cible() == c)
                    .map(LigneJournal::occurredAt).findFirst().orElse(maintenant.minus(Duration.ofDays(30)));
            Instant derniere = journal.stream().filter(l -> l.action() == tn.kine.audit.AuditAction.LOGIN && l.acteur() == c)
                    .map(LigneJournal::occurredAt).reduce((a, b) -> b).orElse(null);
            ids.put(c, utilisateurs.creerSiAbsent(cabinetId, s.role(), s.email(), s.nom(), s.prenom(), motDePasse, s.doitChangerMdp(),
                    s.actif(), s.verrouille(), creeLe, derniere));
        }
        return ids;
    }

    private void ecrireJournal(UUID cabinetId, Map<Compte, UUID> ids, List<LigneJournal> journal) {
        if (audit.dejaAmorce(cabinetId)) {
            return; // idempotent : le journal de démonstration est déjà là
        }
        int n = 0;
        for (LigneJournal l : journal) {
            UUID patientId = l.patient() == null ? null : PatientDemo.idDe(l.patient());
            UUID cible = patientId != null ? patientId : l.cible() == null ? null : ids.get(l.cible());
            audit.ajouter(cabinetId, ids.get(l.acteur()), l.action(), l.type(), cible, patientId, l.occurredAt(), l.ip(),
                    AuditAmorcageDemo.PREFIXE_REQUEST_ID + String.format("%04d", ++n), l.details());
        }
    }
}
