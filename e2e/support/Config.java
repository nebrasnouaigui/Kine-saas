package support;

import java.nio.file.Files;
import java.nio.file.Path;

/** Configuration de la pile locale (voir e2e/scripts/stack.sh). Données FICTIVES uniquement. */
public final class Config {
    private Config() {}

    /** Front (ng serve + proxy /api). Toutes les actions navigateur passent par là. */
    public static final String FRONT = System.getProperty("e2e.front", "http://localhost:4200");
    /** Back direct, utilisé seulement pour lire les en-têtes tels que servis par Tomcat. */
    /** Même front pour le client HTTP Java (IPv4 explicite : ng serve écoute sur 127.0.0.1). */
    public static final String FRONT_API = System.getProperty("e2e.frontApi", "http://127.0.0.1:4200");
    public static final String BACK = System.getProperty("e2e.back", "http://localhost:8080");
    public static final String DB_URL = System.getProperty("e2e.db", "jdbc:postgresql://localhost:55432/kine");
    public static final String DB_USER = "kine_owner";
    public static final String DB_PASSWORD = "owner-local-e2e"; // base locale jetable

    public static final String KINE_A = "kine@example.test";
    public static final String SECRETAIRE_A = "secretaire@example.test";
    public static final String MDP_DEMO = "Demo-Fictif-2026";

    public static final String KINE_B = "kine-b@example.test";
    public static final String MDP_KINE_B = "Cabinet-B-Fictif-2026";
    public static final String MDP_TEMPORAIRE = "Temporaire-Fictif-2026";
    public static final String MDP_SECRETAIRE_FINAL = "Secretaire-Fictif-2026";

    /** Mot de passe temporaire du kiné B affiché une seule fois par la commande d'onboarding (écrit par stack.sh). */
    public static String mdpTemporaireKineB() {
        try {
            return Files.readString(Path.of(System.getProperty("e2e.run", ".run"), "cabinet-b-mdp-temporaire.txt")).trim();
        } catch (Exception e) {
            throw new IllegalStateException("Lancez d'abord : bash e2e/scripts/stack.sh up", e);
        }
    }
}
