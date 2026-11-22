package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/**
 * Base des tests S6a : patients FICTIFS uniques suivis pour le nettoyage. Après chaque test (avant l'annulation des rendez-vous par
 * {@link AgendaE2EBase}, car une séance encaissée ou facturée ne peut plus quitter EFFECTUE) : suppression SQL des encaissements, factures
 * et avoirs des patients du test, recalage des compteurs de numérotation sur les factures restantes (la suite reste sans trou), et remise des
 * paramètres de facturation du cabinet A (TVA, tarif par défaut, identifiant fiscal, adresse) à leur valeur d'avant le test.
 * Le cabinet B est nettoyé de la même façon pour les patients créés par {@link #patientB()}.
 */
public abstract class FacturationE2EBase extends PecE2EBase {
    protected UUID cabinetA;
    protected UUID cabinetB;
    private FacturationDb.Parametres parametresAvant;
    private final List<UUID> patientsA = new ArrayList<>();
    private final List<UUID> patientsB = new ArrayList<>();
    private ApiClient kineBApi;

    @BeforeEach
    void preparerFacturation() {
        cabinetA = Db.cabinetDe(Config.KINE_A);
        cabinetB = Db.cabinetDe(Config.KINE_B);
        parametresAvant = FacturationDb.lireParametres(cabinetA);
    }

    @AfterEach
    void nettoyerFacturation() {
        FacturationDb.nettoyer(cabinetA, patientsA);
        FacturationDb.ecrireParametres(parametresAvant);
        if (!patientsB.isEmpty()) {
            FacturationDb.nettoyer(cabinetB, patientsB);
            // les séances du cabinet B sont annulées pour libérer ses créneaux (les encaissements ont disparu)
            for (UUID p : patientsB) AgendaApi.annulerTout(kineB(), p);
        }
        patientsA.clear();
        patientsB.clear();
    }

    protected ApiClient kineB() {
        if (kineBApi == null) kineBApi = Fixtures.kineB();
        return kineBApi;
    }

    /** Patient fictif unique du cabinet A, nettoyé en fin de test. */
    protected Patient patient() {
        Patient p = patientUnique();
        patientsA.add(p.id());
        return p;
    }

    /** Patient fictif unique du cabinet B (créé par l'API du kiné B). */
    protected Patient patientB() {
        String nom = Fixtures.nomUnique();
        JsonNode j = Fixtures.creerPatient(kineB(), nom, "SeanceB");
        Patient p = new Patient(UUID.fromString(j.path("id").asText()), nom, "SeanceB");
        patientsB.add(p.id());
        return p;
    }

    /** Patient fictif du cabinet A AVEC date de naissance, adresse et téléphone : sert aux contrôles de minimisation. */
    protected Patient patientDetaille(String adresse, String dateNaissance, String telephone) {
        String nom = Fixtures.nomUnique();
        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/patients",
                Map.of("nom", nom, "prenom", "Detaille", "telephone", telephone, "adresse", adresse, "dateNaissance", dateNaissance));
        if (r.statut() != 201) throw new IllegalStateException("Création patient refusée : " + r.statut() + " " + r.corps());
        Patient p = new Patient(UUID.fromString(r.json().path("id").asText()), nom, "Detaille");
        suivre(p.id());
        patientsA.add(p.id());
        return p;
    }

    /** Jour de séance de test : lundi de la semaine +2 puis {@code decalage} jours (séances isolées à 18h00, jamais le même jour dans un test). */
    protected LocalDate jour(int decalage) {
        return lundi(2).plusDays(decalage);
    }

    /** Séance EFFECTUE sans PEC (patient hors CNAM) le jour {@code jour(decalage)} ; retourne le rendez-vous. */
    protected JsonNode seanceHorsCnam(Patient p, int decalage) {
        return FacturationApi.seanceEffectuee(kine, p.id(), jour(decalage));
    }

    /** PEC accordée (ACCORDEE, {@code n} séances) du patient, tarif CNAM 11 500 sauf si {@code sansTarif}. Retourne l'identifiant de la PEC. */
    protected String pecAccordee(Patient p, int n, boolean sansTarif) {
        Map<String, Object> corps = PecApi.corps(p.id(), PecApi.numeroUnique(), n);
        if (sansTarif) corps.remove("tarifCnamMillimes");
        String id = PecApi.creer(kine, corps).path("id").asText();
        PecApi.accorder(kine, id, "ACCORDEE", n);
        return id;
    }

    /** Valeur textuelle d'un montant affiché : espaces (y compris insécables) retirés, pour comparer sans dépendre du séparateur de milliers. */
    protected static String sansEspaces(String s) {
        return s.replaceAll("[\\s\\u00a0\\u202f]", "");
    }

    protected static int anneeCourante() {
        return AgendaApi.aujourdhui().getYear();
    }
}
