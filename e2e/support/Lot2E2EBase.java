package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Map;
import java.util.UUID;
import pages.AgendaEncaissementPage;
import pages.EncaissementDialogPage;

/**
 * Base des tests S6a lot 2 (paiements, reçu, annulation, caisse, impayés, garde de statut, régularisation). Prépare par l'API des créances
 * (séance EFFECTUE avec PEC ou hors CNAM, encaissement ouvert au tarif demandé) ; le nettoyage SQL (reçus, paiements, avoirs, factures,
 * encaissements, compteurs) est celui de {@link FacturationE2EBase}.
 */
public abstract class Lot2E2EBase extends FacturationE2EBase {

    /** Créance préparée : séance, PEC éventuelle, encaissement ouvert (JSON de l'API), identifiants utiles. */
    protected record Creance(Patient patient, JsonNode rdv, String pecId, JsonNode enc) {
        public String id() { return enc.path("id").asText(); }
        public String rdvId() { return rdv.path("id").asText(); }
    }

    protected void tarifDefaut(long millimes) {
        if (FacturationApi.patcher(kine, Map.of("tarifSeanceDefautMillimes", millimes)).statut() != 200) throw new IllegalStateException("tarif par défaut refusé");
    }

    /** Patient neuf avec une PEC accordée (3 séances, tarif CNAM 11,500) et une séance EFFECTUE ; encaissement ouvert à 26,500 : part 11,500, reste 15,000. */
    protected Creance creancePec(int decalage) {
        Patient p = patient();
        String pec = pecAccordee(p, 3, false);
        return creancePec(p, pec, decalage);
    }

    protected Creance creancePec(Patient p, String pecId, int decalage) {
        JsonNode rdv = FacturationApi.seanceEffectuee(kine, p.id(), jour(decalage), pecId, false);
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdv.path("id").asText(), 26_500);
        return new Creance(p, rdv, pecId, enc);
    }

    /** Patient neuf hors CNAM, séance EFFECTUE, encaissement ouvert au tarif donné (reste = tarif). */
    protected Creance creanceHorsCnam(int decalage, long tarifMillimes) {
        Patient p = patient();
        JsonNode rdv = seanceHorsCnam(p, decalage);
        JsonNode enc = FacturationApi.ouvrirOk(kine, rdv.path("id").asText(), tarifMillimes);
        return new Creance(p, rdv, null, enc);
    }

    /** Connecte (kiné ou secrétaire), va au jour de la séance et ouvre le dialogue « Encaisser » (la séance doit déjà avoir un encaissement ou non). */
    protected EncaissementDialogPage dialogue(boolean secretaire, Creance c, int decalage) {
        if (secretaire) secretaireConnectee(); else kineConnecte();
        return dialogueConnecte(c.rdvId(), decalage);
    }

    protected EncaissementDialogPage dialogueConnecte(String rdvId, int decalage) {
        AgendaEncaissementPage agenda = new AgendaEncaissementPage(driver);
        agenda.attendreCharge();
        agenda.allerAuJour(jour(decalage));
        return agenda.encaisser(rdvId);
    }

    protected JsonNode relire(Creance c) {
        return FacturationApi.lireEncaissement(kine, c.id()).json();
    }

    /** Texte d'un montant en millimes comme l'écran l'affiche, sans espaces : 15000 devient « 15,000DT ». */
    protected static String dt(long millimes) {
        return String.format("%d,%03dDT", millimes / 1000, Math.abs(millimes % 1000));
    }

    protected static String norm(String s) {
        return sansEspaces(s).replace('−', '-');
    }

    protected static UUID uuid(String s) {
        return UUID.fromString(s);
    }
}
