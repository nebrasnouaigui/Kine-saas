package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Préparation et lecture de l'encaissement et des factures (S6a) par l'API réelle. Montants en millimes. */
public final class FacturationApi {
    private FacturationApi() {}

    public static ApiClient.Reponse ouvrir(ApiClient api, String rdvId, Long tarifMillimes) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rendezVousId", rdvId);
        if (tarifMillimes != null) m.put("tarifTotalMillimes", tarifMillimes);
        return api.ecrire("POST", "/api/v1/encaissements", m);
    }

    /** Ouvre l'encaissement et échoue si la réponse n'est pas 200 ou 201. */
    public static JsonNode ouvrirOk(ApiClient api, String rdvId, long tarifMillimes) {
        ApiClient.Reponse r = ouvrir(api, rdvId, tarifMillimes);
        if (r.statut() != 200 && r.statut() != 201) throw new IllegalStateException("Ouverture refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse emettre(ApiClient api, String encaissementId) {
        return api.ecrire("POST", "/api/v1/encaissements/" + encaissementId + "/facture", null);
    }

    public static JsonNode emettreOk(ApiClient api, String encaissementId) {
        ApiClient.Reponse r = emettre(api, encaissementId);
        if (r.statut() != 200 && r.statut() != 201) throw new IllegalStateException("Émission refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse avoir(ApiClient api, String factureId, String motif) {
        return api.ecrire("POST", "/api/v1/factures/" + factureId + "/avoir", Map.of("motif", motif));
    }

    public static JsonNode avoirOk(ApiClient api, String factureId, String motif) {
        ApiClient.Reponse r = avoir(api, factureId, motif);
        if (r.statut() != 201 && r.statut() != 200) throw new IllegalStateException("Avoir refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse lireEncaissement(ApiClient api, String id) {
        return api.get("/api/v1/encaissements/" + id);
    }

    public static ApiClient.Reponse lireFacture(ApiClient api, String id) {
        return api.get("/api/v1/factures/" + id);
    }

    public static JsonNode parametres(ApiClient api) {
        return api.get("/api/v1/cabinet/parametres").json();
    }

    public static ApiClient.Reponse patcher(ApiClient api, Map<String, Object> corps) {
        return api.ecrire("PATCH", "/api/v1/cabinet/parametres", corps);
    }

    /** Séance unique (nombre = 1) à 18h00 le jour donné, marquée EFFECTUE par l'API. Retourne le rendez-vous (id, version). */
    public static JsonNode seanceEffectuee(ApiClient api, UUID patient, LocalDate jour) {
        return seanceEffectuee(api, patient, jour, null, false);
    }

    /** Séance unique à 18h00 le jour donné, éventuellement rattachée à une PEC (accord déjà posé), marquée EFFECTUE. */
    public static JsonNode seanceEffectuee(ApiClient api, UUID patient, LocalDate jour, String pecId, boolean confirmerHorsAccord) {
        JsonNode rdv = seancePlanifiee(api, patient, jour, pecId);
        ApiClient.Reponse r = PecApi.statutRdv(api, rdv.path("id").asText(), rdv.path("version").asLong(), "EFFECTUE", confirmerHorsAccord);
        if (r.statut() != 200) throw new IllegalStateException("EFFECTUE refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static JsonNode seancePlanifiee(ApiClient api, UUID patient, LocalDate jour, String pecId) {
        Map<String, Object> corps = AgendaApi.serie(patient, 1, List.of(jour.getDayOfWeek()), LocalTime.of(18, 0), 30, jour);
        if (pecId != null) corps.put("pecId", pecId);
        AgendaApi.creerSerie(api, corps);
        return AgendaApi.rendezVousDuPatient(api, patient, jour, jour).stream()
                .filter(n -> !n.path("statut").asText().equals("ANNULE")).findFirst().orElseThrow();
    }

    // ---- Lot 2 (T4 à T8) ----

    public static ApiClient.Reponse payer(ApiClient api, String encaissementId, long montantMillimes, String mode, long version) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("montantMillimes", montantMillimes);
        m.put("mode", mode);
        m.put("version", version);
        return api.ecrire("POST", "/api/v1/encaissements/" + encaissementId + "/paiements", m);
    }

    /** Paiement sur la version COURANTE de l'encaissement (relue) ; échoue si la réponse n'est pas 201. Retourne PaiementEmis. */
    public static JsonNode payerOk(ApiClient api, String encaissementId, long montantMillimes, String mode) {
        long version = lireEncaissement(api, encaissementId).json().path("version").asLong();
        ApiClient.Reponse r = payer(api, encaissementId, montantMillimes, mode, version);
        if (r.statut() != 201 && r.statut() != 200) throw new IllegalStateException("Paiement refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse annulerPaiement(ApiClient api, String paiementId) {
        return api.ecrire("POST", "/api/v1/paiements/" + paiementId + "/annulation", null);
    }

    public static JsonNode annulerPaiementOk(ApiClient api, String paiementId) {
        ApiClient.Reponse r = annulerPaiement(api, paiementId);
        if (r.statut() != 200 && r.statut() != 201) throw new IllegalStateException("Annulation refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse lireRecu(ApiClient api, String id) {
        return api.get("/api/v1/recus/" + id);
    }

    public static ApiClient.Reponse caisse(ApiClient api, String dateOuNull) {
        return api.get("/api/v1/caisse" + (dateOuNull == null ? "" : "?date=" + dateOuNull));
    }

    public static ApiClient.Reponse impayes(ApiClient api, String requete) {
        return api.get("/api/v1/encaissements" + (requete == null || requete.isEmpty() ? "" : "?" + requete));
    }

    public static ApiClient.Reponse solde(ApiClient api, UUID patient) {
        return api.get("/api/v1/patients/" + patient + "/solde");
    }

    public static ApiClient.Reponse corriger(ApiClient api, String encaissementId, long version, Long tarifMillimes) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (tarifMillimes != null) m.put("tarifTotalMillimes", tarifMillimes);
        m.put("version", version);
        return api.ecrire("POST", "/api/v1/encaissements/" + encaissementId + "/corriger", m);
    }

    /** Rattache (ou détache avec pecId nul) un rendez-vous à une PEC : PUT /rendez-vous/{id}/pec. */
    public static ApiClient.Reponse rattacherRdv(ApiClient api, String rdvId, long version, String pecId, boolean confirmer) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pecId", pecId);
        m.put("version", version);
        if (confirmer) m.put("confirmerHorsAccord", true);
        return api.ecrire("PUT", "/api/v1/rendez-vous/" + rdvId + "/pec", m);
    }

    // ---- S6b lot 2 : facture sur PEC ----

    public static ApiClient.Reponse apercuPec(ApiClient api, String pecId) {
        return api.get("/api/v1/pec/" + pecId + "/facturation");
    }

    public static ApiClient.Reponse genererPec(ApiClient api, String pecId, long nbSeances, long totalTtcMillimes) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nbSeances", nbSeances);
        m.put("totalTtcMillimes", totalTtcMillimes);
        return api.ecrire("POST", "/api/v1/pec/" + pecId + "/facture", m);
    }

    /** Génère la facture avec nombre et total lus de l'aperçu courant ; échoue si la réponse n'est pas 200 ou 201. */
    public static JsonNode genererPecOk(ApiClient api, String pecId) {
        JsonNode a = apercuPec(api, pecId).json();
        ApiClient.Reponse r = genererPec(api, pecId, a.path("seancesFacturables").size(), a.path("totalTtcMillimes").asLong());
        if (r.statut() != 200 && r.statut() != 201) throw new IllegalStateException("Génération refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static ApiClient.Reponse lireFacturePec(ApiClient api, String id) {
        return api.get("/api/v1/factures-pec/" + id);
    }

    public static ApiClient.Reponse avoirPec(ApiClient api, String factureId, String motif) {
        return api.ecrire("POST", "/api/v1/factures-pec/" + factureId + "/avoir", Map.of("motif", motif));
    }

    public static JsonNode avoirPecOk(ApiClient api, String factureId, String motif) {
        ApiClient.Reponse r = avoirPec(api, factureId, motif);
        if (r.statut() != 201 && r.statut() != 200) throw new IllegalStateException("Avoir PEC refusé : " + r.statut() + " " + r.corps());
        return r.json();
    }
}
