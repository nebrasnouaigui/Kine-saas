package tn.kine.facturation;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import tn.kine.support.ClientHttp;
import tn.kine.utilisateur.domain.Permission;
import tn.kine.utilisateur.domain.Role;

/**
 * Outils communs des tests de la facture CNAM d'une PEC et du mémoire de séances (S6b). Données FICTIVES : patients « Fictif », PEC 13/2026/000n au tarif
 * CNAM 11 500 (affiliation fictive 99000001), séances à partir du lundi 2026-12-07 (lundi, mercredi, vendredi à 09:00 locale = 08:00Z).
 */
public abstract class FacturePecTestBase extends FacturationTestBase {

    protected static final String PEC_API = "/api/v1/pec";

    private int ordrePec = 0;

    /** Une PEC et ses séances : {@code rdvs} dans l'ordre chronologique ; les {@code nbEffectuees} premières sont EFFECTUE. */
    protected record Dossier(UUID patient, UUID pec, List<UUID> rdvs) {}

    /**
     * Patient CNAM, PEC (tarif CNAM 11 500, 10 prescrites) avec l'accord donné (nul = laissé EN_ATTENTE), confirmée si demandé, {@code nbSeances}
     * séances rattachées dont les {@code nbEffectuees} premières sont EFFECTUE sans dépasser l'accord.
     */
    protected Dossier dossier(ClientHttp kine, String prenom, Integer nbAutorisees, boolean confirmee, int nbSeances, int nbEffectuees) throws Exception {
        return dossier(kine, prenom, nbAutorisees, confirmee, nbSeances, nbEffectuees, "2026-12-07");
    }

    /** Idem avec le lundi de départ de la série (deux dossiers d'un même cabinet ne doivent pas se chevaucher). */
    protected Dossier dossier(ClientHttp kine, String prenom, Integer nbAutorisees, boolean confirmee, int nbSeances, int nbEffectuees, String lundiDeDepart)
            throws Exception {
        UUID patient = patientCnam(kine, prenom);
        UUID pec = pecCreee(kine, pec(patient, "13", ++ordrePec));
        if (nbAutorisees != null) accord(kine, pec, "ACCORDEE", nbAutorisees).andExpect(status().isOk());
        if (confirmee) confirmer(kine, pec).andExpect(status().isOk());
        List<UUID> rdvs = List.of();
        if (nbSeances > 0) {
            Map<String, Object> serie = serie(patient, nbSeances, LUN_MER_VEN, "09:00", lundiDeDepart);
            serie.put("pecId", pec.toString());
            rdvs = serieCreee(kine, serie);
        }
        if (nbEffectuees > 0) effectuer(kine, rdvs, nbEffectuees);
        return new Dossier(patient, pec, rdvs);
    }

    protected ResultActions memoire(ClientHttp c, UUID pec) throws Exception {
        return c.get(PEC_API + "/" + pec + "/memoire-seances");
    }

    protected ResultActions facturation(ClientHttp c, UUID pec) throws Exception {
        return c.get(PEC_API + "/" + pec + "/facturation");
    }

    protected static final String FACTURES_PEC = "/api/v1/factures-pec";

    /** POST /pec/{id}/facture avec le nombre et le total de l'aperçu (le front les lit de l'aperçu). */
    protected ResultActions generer(ClientHttp c, UUID pec, Object nbSeances, Object totalTtcMillimes) throws Exception {
        Map<String, Object> corps = new java.util.LinkedHashMap<>();
        if (nbSeances != null) corps.put("nbSeances", nbSeances);
        if (totalTtcMillimes != null) corps.put("totalTtcMillimes", totalTtcMillimes);
        return c.post(PEC_API + "/" + pec + "/facture", corps);
    }

    /** Lit l'aperçu puis génère avec ses valeurs, exactement comme le fait le dialogue du front. */
    protected ResultActions genererDepuisApercu(ClientHttp c, UUID pec) throws Exception {
        String apercu = texte(facturation(c, pec).andExpect(status().isOk()));
        Number nb = com.jayway.jsonpath.JsonPath.read(apercu, "$.seancesFacturables.length()");
        Number total = com.jayway.jsonpath.JsonPath.read(apercu, "$.totalTtcMillimes");
        return generer(c, pec, nb.intValue(), total.longValue());
    }

    protected UUID facturePecGeneree(ClientHttp c, UUID pec) throws Exception {
        return UUID.fromString(lire(genererDepuisApercu(c, pec).andExpect(status().is2xxSuccessful()), "$.id"));
    }

    protected ResultActions lireFacturePec(ClientHttp c, UUID facture) throws Exception {
        return c.get(FACTURES_PEC + "/" + facture);
    }

    protected ResultActions avoirPec(ClientHttp c, UUID facture, String motif) throws Exception {
        return c.post(FACTURES_PEC + "/" + facture + "/avoir", Map.of("motif", motif));
    }

    /** Contrôle de cohérence (alerte du runbook, jamais de correction) : total = somme des lignes et nombre de lignes = nb_seances pour chaque FACTURE PEC. */
    protected List<UUID> ecartsDeCoherence() {
        return proprietaire().queryForList("select f.id from facture f where f.pec_id is not null and f.type = 'FACTURE'"
                + " and (f.total_ttc_millimes <> (select coalesce(sum(s.montant_ttc_millimes), 0) from facture_seance s where s.facture_id = f.id)"
                + " or f.nb_seances <> (select count(*) from facture_seance s where s.facture_id = f.id))", UUID.class);
    }

    protected void archiver(UUID patient) {
        proprietaire().update("update patient set archive_le = now() where id = ?", patient);
    }

    /**
     * Test de PRINCIPE de la matrice (une ligne pour changer) : ajoute la permission au rôle dans l'unique matrice de {@code Permissions} le temps de l'action,
     * puis la retire. Les sessions ouvertes pendant l'action portent la permission.
     */
    @SuppressWarnings("unchecked")
    protected void avecPermissionAjoutee(Role role, Permission permission, Action action) throws Exception {
        java.lang.reflect.Field champ = tn.kine.utilisateur.domain.Permissions.class.getDeclaredField("MATRICE");
        champ.setAccessible(true);
        Map<Role, java.util.Set<Permission>> matrice = (Map<Role, java.util.Set<Permission>>) champ.get(null);
        java.util.Set<Permission> permissions = matrice.get(role);
        boolean ajoutee = permissions.add(permission);
        try {
            action.executer();
        } finally {
            if (ajoutee) permissions.remove(permission);
        }
    }

    /** Le contraire : retire la permission au rôle dans l'unique matrice le temps de l'action (une route à DEUX permissions exige les deux). */
    @SuppressWarnings("unchecked")
    protected void avecPermissionRetiree(Role role, Permission permission, Action action) throws Exception {
        java.lang.reflect.Field champ = tn.kine.utilisateur.domain.Permissions.class.getDeclaredField("MATRICE");
        champ.setAccessible(true);
        Map<Role, java.util.Set<Permission>> matrice = (Map<Role, java.util.Set<Permission>>) champ.get(null);
        java.util.Set<Permission> permissions = matrice.get(role);
        boolean retiree = permissions.remove(permission);
        try {
            action.executer();
        } finally {
            if (retiree) permissions.add(permission);
        }
    }
}
