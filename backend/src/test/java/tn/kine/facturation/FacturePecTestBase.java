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
abstract class FacturePecTestBase extends FacturationTestBase {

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
}
