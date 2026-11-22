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
}
