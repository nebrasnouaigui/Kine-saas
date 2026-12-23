package support;

import java.util.Map;
import java.util.UUID;

/** Préparation des données FICTIVES par l'API réelle (jamais par SQL). */
public final class Fixtures {
    private Fixtures() {}

    public record Secretaire(String id, String email, String mdp) {}

    private static boolean kineBPret;

    /** Cabinet B (créé par la commande d'onboarding) : première connexion avec le mot de passe temporaire puis changement forcé. Idempotent. */
    public static synchronized void preparerKineB() {
        if (kineBPret) return;
        ApiClient api = new ApiClient();
        ApiClient.Reponse r = api.login(Config.KINE_B, Config.MDP_KINE_B);
        if (r.statut() != 200) {
            // Depuis S2, le profil demo crée lui-même le cabinet B (kine-b@example.test, mot de passe de démo) : l'onboarding de stack.sh
            // échoue alors (EMAIL_DEJA_UTILISE). On rejoint le même état final (mot de passe MDP_KINE_B) depuis le mot de passe de démo.
            ApiClient demo = new ApiClient();
            if (demo.login(Config.KINE_B, Config.MDP_DEMO).statut() == 200) {
                ApiClient.Reponse c = demo.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", Config.MDP_DEMO, "nouveau", Config.MDP_KINE_B));
                if (c.statut() != 204) throw new IllegalStateException("Changement mot de passe kiné B (démo) refusé : " + c.statut() + " " + c.corps());
                kineBPret = true;
                return;
            }
            r = api.login(Config.KINE_B, Config.mdpTemporaireKineB());
            if (r.statut() != 200) throw new IllegalStateException("Connexion kiné B impossible : " + r.statut());
            ApiClient.Reponse c = api.ecrire("PUT", "/api/v1/auth/mot-de-passe",
                    Map.of("ancien", Config.mdpTemporaireKineB(), "nouveau", Config.MDP_KINE_B));
            if (c.statut() != 204) throw new IllegalStateException("Changement mot de passe kiné B refusé : " + c.statut() + " " + c.corps());
        }
        kineBPret = true;
    }

    public static ApiClient kineA() {
        return new ApiClient().connecte(Config.KINE_A, Config.MDP_DEMO);
    }

    public static ApiClient kineB() {
        preparerKineB();
        return new ApiClient().connecte(Config.KINE_B, Config.MDP_KINE_B);
    }

    /** Identifiant déterministe d'un patient de démonstration (P01 à P20, B01 à B03), même formule que le chargeur de démo. */
    public static java.util.UUID idDemo(String code) {
        return UUID.nameUUIDFromBytes(("kine-demo-patient:" + code).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Nom de famille unique et fictif : ne heurte jamais les patients de démonstration ni les autres tests. */
    public static String nomUnique() {
        return "Zz" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** Numéro de pièce fictif unique (8 chiffres commençant par 7, jamais utilisé par la démo qui utilise 0000xxxx). */
    public static String pieceUnique() {
        return "7" + String.format("%07d", java.util.concurrent.ThreadLocalRandom.current().nextInt(10_000_000));
    }

    /** Crée un patient fictif par l'API (préparation de données), retourne sa réponse JSON. */
    public static com.fasterxml.jackson.databind.JsonNode creerPatient(ApiClient api, String nom, String prenom) {
        ApiClient.Reponse r = api.ecrire("POST", "/api/v1/patients", Map.of("nom", nom, "prenom", prenom, "telephone", "00 000 999"));
        if (r.statut() != 201) throw new IllegalStateException("Création patient refusée : " + r.statut() + " " + r.corps());
        return r.json();
    }

    public static String emailUnique(String prefixe) {
        return prefixe + "-" + UUID.randomUUID().toString().substring(0, 8) + "@example.test";
    }

    /** Crée une secrétaire (mot de passe temporaire : changement forcé à la première connexion). */
    public static Secretaire creerSecretaire(ApiClient kine) {
        return creerSecretaire(kine, "Fictive");
    }

    public static Secretaire creerSecretaire(ApiClient kine, String nom) {
        String email = emailUnique("secretaire");
        ApiClient.Reponse r = kine.ecrire("POST", "/api/v1/utilisateurs", Map.of(
                "email", email, "nom", nom, "prenom", "Test", "role", "SECRETAIRE", "motDePasseTemporaire", Config.MDP_TEMPORAIRE));
        if (r.statut() != 201) throw new IllegalStateException("Création secrétaire refusée : " + r.statut() + " " + r.corps());
        return new Secretaire(r.json().path("id").asText(), email, Config.MDP_TEMPORAIRE);
    }

    /** Secrétaire dont le mot de passe temporaire a déjà été changé (mot de passe : MDP_SECRETAIRE_FINAL). */
    public static Secretaire creerSecretaireActive(ApiClient kine) {
        return creerSecretaireActive(kine, "Fictive");
    }

    public static Secretaire creerSecretaireActive(ApiClient kine, String nom) {
        Secretaire s = creerSecretaire(kine, nom);
        ApiClient api = new ApiClient().connecte(s.email(), s.mdp());
        ApiClient.Reponse r = api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", s.mdp(), "nouveau", Config.MDP_SECRETAIRE_FINAL));
        if (r.statut() != 204) throw new IllegalStateException("Changement mot de passe refusé : " + r.statut() + " " + r.corps());
        return new Secretaire(s.id(), s.email(), Config.MDP_SECRETAIRE_FINAL);
    }

    public record CabinetNeuf(String email, String mdp) {
        public ApiClient kine() {
            return new ApiClient().connecte(email, mdp);
        }
    }

    /**
     * Cabinet VIERGE (aucun patient, ni série, ni PEC, ni tarif) créé par la commande d'onboarding du jar, comme en production : le mot de passe
     * temporaire est changé aussitôt. Sert aux e2e de la checklist « premiers pas » (S-UI-4a), qui ne se lit que sur un cabinet sans donnée.
     */
    public static CabinetNeuf creerCabinetNeuf(String nomCabinet) {
        String email = emailUnique("kine-neuf");
        JarRunner.Resultat r = JarRunner.onboarding("demo", nomCabinet, email, "Neuf", "Kine");
        if (r.code() != 0 || r.motDePasseTemporaire() == null) throw new IllegalStateException("Onboarding refusé : " + r.sortie());
        ApiClient api = new ApiClient().connecte(email, r.motDePasseTemporaire());
        ApiClient.Reponse c = api.ecrire("PUT", "/api/v1/auth/mot-de-passe", Map.of("ancien", r.motDePasseTemporaire(), "nouveau", Config.MDP_KINE_B));
        if (c.statut() != 204) throw new IllegalStateException("Changement mot de passe refusé : " + c.statut() + " " + c.corps());
        return new CabinetNeuf(email, Config.MDP_KINE_B);
    }
}
