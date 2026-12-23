package tn.kine.priseencharge;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.rendezvous.AgendaTestBase;
import tn.kine.support.ClientHttp;

/**
 * Outils communs des tests de la PEC (S4). Données FICTIVES : n° d'assuré 99000001 et clé 12, codes de PEC 13/2026/0001 (bureau CONNU, Ben Arous)
 * ou 99/2026/0001 (bureau INCONNU de référence), tarif 11 500 millimes, e-mails en {@code @example.test}.
 */
public abstract class PecTestBase extends AgendaTestBase {

    protected static final String PEC = "/api/v1/pec";
    protected static final String REFERENTIEL = "/api/v1/referentiels/centres-cnam";

    /** Corps de création complet : bureau, année 2026, n° d'ordre, 10 prescrites, tarif 11 500, assuré 99000001 / 12. */
    protected static Map<String, Object> pec(UUID patientId, String bureau, int numero) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("patientId", patientId.toString());
        m.put("bureauCnam", bureau);
        m.put("annee", 2026);
        m.put("numeroOrdre", numero);
        m.put("nbPrescrites", 10);
        m.put("tarifCnamMillimes", 11_500);
        m.put("affiliationRacine", "99000001");
        m.put("affiliationCle", "12");
        return m;
    }

    protected static Map<String, Object> pec(UUID patientId) {
        return pec(patientId, "13", 1);
    }

    protected ResultActions creerPec(ClientHttp c, Map<String, Object> corps) throws Exception {
        return c.post(PEC, corps);
    }

    protected UUID pecCreee(ClientHttp c, Map<String, Object> corps) throws Exception {
        return UUID.fromString(lire(creerPec(c, corps).andExpect(status().isCreated()), "$.id"));
    }

    /**
     * Corps COMPLET d'un PUT /pec/{id} (remplacement, contrat 0.6.0) : l'état courant lu par GET, puis les surcharges {@code clé, valeur}.
     * Une valeur nulle dans une surcharge ou dans l'état courant est envoyée en {@code null} explicite (elle EFFACE le champ facultatif).
     */
    protected Map<String, Object> remplacement(ClientHttp c, UUID id, Object... surcharges) throws Exception {
        Map<String, Object> actuel = lire(lirePec(c, id).andExpect(status().isOk()), "$");
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : List.of("bureauCnam", "annee", "numeroOrdre", "qualite", "affiliationRacine", "affiliationCle", "nomAssure", "nbPrescrites",
                "tarifCnamMillimes", "frequenceParSemaine", "referenceOrdonnance")) {
            m.put(k, actuel.get(k));
        }
        m.put("version", actuel.get("version"));
        for (int i = 0; i < surcharges.length; i += 2) m.put((String) surcharges[i], surcharges[i + 1]);
        return m;
    }

    protected long versionPec(UUID id) {
        Long v = proprietaire().queryForObject("select version from prise_en_charge where id = ?", Long.class, id);
        return v == null ? 0 : v;
    }

    protected long versionRdv(UUID id) {
        Long v = proprietaire().queryForObject("select version from rendez_vous where id = ?", Long.class, id);
        return v == null ? 0 : v;
    }

    protected ResultActions lirePec(ClientHttp c, UUID id) throws Exception {
        return c.get(PEC + "/" + id);
    }

    protected ResultActions accord(ClientHttp c, UUID id, String decision, Integer nb) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("decision", decision);
        if (nb != null) m.put("nbAutorisees", nb);
        m.put("version", versionPec(id));
        return c.post(PEC + "/" + id + "/accord", m);
    }

    protected ResultActions confirmer(ClientHttp c, UUID id) throws Exception {
        return c.post(PEC + "/" + id + "/confirmation", Map.of("version", versionPec(id)));
    }

    protected ResultActions rouvrir(ClientHttp c, UUID id) throws Exception {
        return c.post(PEC + "/" + id + "/reouverture", Map.of("version", versionPec(id)));
    }

    protected ResultActions statut(ClientHttp c, UUID rdv, String statut, boolean confirmerHorsAccord) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("statut", statut);
        m.put("confirmerHorsAccord", confirmerHorsAccord);
        m.put("version", versionRdv(rdv));
        return c.put(RDV + "/" + rdv + "/statut", m);
    }

    protected ResultActions rattacherRdv(ClientHttp c, UUID rdv, UUID pecId, boolean confirmerHorsAccord) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pecId", pecId == null ? null : pecId.toString());
        m.put("confirmerHorsAccord", confirmerHorsAccord);
        m.put("version", versionRdv(rdv));
        return c.put(RDV + "/" + rdv + "/pec", m);
    }

    protected ResultActions rattacherSerie(ClientHttp c, UUID pecId, UUID serieId, boolean confirmerHorsAccord) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("serieId", serieId.toString());
        m.put("confirmerHorsAccord", confirmerHorsAccord);
        return c.post(PEC + "/" + pecId + "/rattachements", m);
    }

    /** Série de {@code n} séances (lun, mer, ven à 09:00 à partir du 2026-12-07) rattachée à la PEC ; renvoie les rendez-vous dans l'ordre. */
    protected List<UUID> serieAvecPec(ClientHttp c, UUID patient, UUID pecId, int n) throws Exception {
        Map<String, Object> corps = serie(patient, n, LUN_MER_VEN, "09:00", "2026-12-07");
        if (pecId != null) corps.put("pecId", pecId.toString());
        return serieCreee(c, corps);
    }

    protected List<UUID> serieSansPec(ClientHttp c, UUID patient, int n, String dateDebut) throws Exception {
        return serieCreee(c, serie(patient, n, LUN_MER_VEN, "09:00", dateDebut));
    }

    protected UUID serieIdDe(UUID rdv) {
        return proprietaire().queryForObject("select serie_id from rendez_vous where id = ?", UUID.class, rdv);
    }

    /** Passe les {@code n} premiers rendez-vous à EFFECTUE (confirmation hors accord éventuelle fournie). */
    protected void effectuer(ClientHttp c, List<UUID> rdvs, int n) throws Exception {
        for (int i = 0; i < n; i++) statut(c, rdvs.get(i), "EFFECTUE", false).andExpect(status().isOk());
    }

    protected int entier(ResultActions r, String chemin) throws Exception {
        Number n = lire(r, chemin);
        return n.intValue();
    }

    protected List<String> idsEnTexte(List<UUID> ids) {
        List<String> r = new ArrayList<>();
        ids.forEach(i -> r.add(i.toString()));
        return r;
    }

    protected ResultActions compteurs(ClientHttp c, UUID id) throws Exception {
        return lirePec(c, id).andExpect(status().isOk());
    }

    private int nbPatientsCnam;

    /** Patient CNAM assuré principal : le premier a l'affiliation par défaut 99000001/12, les suivants une affiliation distincte (pas de doublon). */
    protected UUID patientCnam(ClientHttp c, String prenom) throws Exception {
        String affiliation = nbPatientsCnam == 0 ? "99000001/12" : String.format("9900%04d/12", nbPatientsCnam + 1);
        nbPatientsCnam++;
        return creer(c, avec(corps("Fictif", prenom), "numeroAffiliation", affiliation, "typeAssure", "ASSURE_PRINCIPAL"));
    }
}
