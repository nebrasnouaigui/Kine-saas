package support;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Base des tests S6b lot 1 : PEC accordée avec séances EFFECTUE (aperçu de facture et mémoire de séances). Nettoyage de {@link FacturationE2EBase}. */
public abstract class FacturePecE2EBase extends FacturationE2EBase {

    /** PEC préparée : patient, identifiant, code, identifiants des séances EFFECTUE dans l'accord (ordre chronologique). */
    protected record PecPrete(Patient patient, String id, String code, List<String> rdvIds) {}

    /**
     * PEC accordée pour {@code n} séances (tarif 11,500 DT, fréquence prescrite 3 par semaine), {@code n} séances EFFECTUE rattachées sur les jours
     * {@code jour(0..n-1)}, puis confirmée (CONFIRMEE). {@code horsAccord} séances supplémentaires sont ajoutées HORS accord (dépassement
     * confirmé) sur les jours suivants.
     */
    protected PecPrete pecAvecSeances(int n, int horsAccord) {
        Patient p = patient();
        Map<String, Object> corps = PecApi.corps(p.id(), PecApi.numeroUnique(), Math.max(n, 1));
        corps.put("frequenceParSemaine", 3);
        JsonNode pec = PecApi.creer(kine, corps);
        String id = pec.path("id").asText();
        PecApi.accorder(kine, id, "ACCORDEE", Math.max(n, 1));
        List<String> rdvs = new ArrayList<>();
        for (int i = 0; i < n; i++) rdvs.add(FacturationApi.seanceEffectuee(kine, p.id(), jour(i), id, false).path("id").asText());
        for (int i = 0; i < horsAccord; i++) FacturationApi.seanceEffectuee(kine, p.id(), jour(n + i), id, true);
        if (PecApi.confirmer(kine, id).statut() != 200) throw new IllegalStateException("confirmation refusée");
        return new PecPrete(p, id, PecApi.lire(kine, id).path("code").asText(), rdvs);
    }

    protected static String jourAffiche(java.time.LocalDate d) {
        return String.format("%02d/%02d/%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }

    /** Texte d'un montant sans espaces, comme l'écran l'affiche : 115000 devient « 115,000DT ». */
    protected static String dt(long millimes) {
        return String.format("%d,%03dDT", millimes / 1000, Math.abs(millimes % 1000));
    }

    // ---- S6b lot 2 ----

    /** Dernier numéro de la suite d'ESSAI du cabinet A pour l'année courante (la pile e2e n'active pas la facturation réelle). */
    protected long essaiAvant() {
        return FacturationDb.dernierNumero(cabinetA, "FACTURE_ESSAI", anneeCourante());
    }

    protected String numeroEssai(long n) {
        return String.format("E-%04d/%d", n, anneeCourante());
    }

    /** Numéro affiché normalisé : tiret insécable (U+2011) ou typographique ramené au tiret ASCII, espaces retirés. */
    protected static String norm(String s) {
        return s.replace((char) 0x2011, '-').replace((char) 0x2010, '-').replaceAll("[\s\u00a0\u202f]", "");
    }

    protected static String normMontant(String s) {
        return norm(s).replace((char) 0x2212, '-');
    }

    /** Identifiant d'une facture PEC lu dans l'URL courante /factures-pec/:id. */
    protected String factureIdDeLUrl() {
        String p = chemin();
        return p.substring(p.lastIndexOf('/') + 1);
    }

    /** Rendez-vous du patient le jour donné (non annulé). */
    protected JsonNode rdvDuJour(PecPrete pec, int decalage) {
        return AgendaApi.rendezVousDuPatient(kine, pec.patient().id(), jour(decalage), jour(decalage)).stream()
                .filter(n -> !n.path("statut").asText().equals("ANNULE")).findFirst().orElseThrow();
    }
}
