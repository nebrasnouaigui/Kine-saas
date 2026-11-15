package support;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/** Lance le jar du back en commande ponctuelle (onboarding) comme le fait stack.sh. Données FICTIVES uniquement. */
public final class JarRunner {
    private JarRunner() {}

    public record Resultat(int code, String sortie, boolean delaiDepasse) {
        /** Mot de passe temporaire affiché une seule fois (dernier mot de la ligne « Mot de passe temporaire ... : xxx »). */
        public String motDePasseTemporaire() {
            for (String l : sortie.split("\\R")) {
                if (l.contains("Mot de passe temporaire")) return l.substring(l.lastIndexOf(':') + 1).trim();
            }
            return null;
        }
    }

    public static final String JAR = System.getProperty("e2e.jar", "../backend/target/kine-backend-0.1.0-SNAPSHOT.jar");

    public static Resultat onboarding(String kineEnv, String cabinet, String email, String nom, String prenom) {
        List<String> cmd = new ArrayList<>(List.of("java", "-jar", Path.of(JAR).toAbsolutePath().toString(),
                "--spring.profiles.active=onboarding", "--cabinet.nom=" + cabinet, "--kine.email=" + email,
                "--kine.nom=" + nom, "--kine.prenom=" + prenom));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        Map<String, String> env = pb.environment();
        env.put("KINE_ENV", kineEnv);
        env.put("KINE_DB_URL", Config.DB_URL);
        env.put("KINE_DB_OWNER_USER", Config.DB_USER);
        env.put("KINE_DB_OWNER_PASSWORD", Config.DB_PASSWORD);
        env.put("KINE_DB_APP_USER", "kine_app");
        env.put("KINE_DB_APP_PASSWORD", "app-local-e2e");
        env.remove("SPRING_PROFILES_ACTIVE");
        try {
            Process p = pb.start();
            byte[] sortie = p.getInputStream().readAllBytes();
            boolean fini = p.waitFor(120, TimeUnit.SECONDS);
            if (!fini) p.destroyForcibly();
            return new Resultat(fini ? p.exitValue() : -1, new String(sortie, StandardCharsets.UTF_8), !fini);
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
