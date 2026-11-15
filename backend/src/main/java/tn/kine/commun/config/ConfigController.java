package tn.kine.commun.config;

import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Configuration publique du déploiement (contrat v0.2) : aucune donnée sensible. */
@RestController
@RequestMapping("/api/v1/config")
public class ConfigController {

    public enum Environnement { DEV, DEMO, PROD }

    @Schema(name = "ConfigPublique")
    public record ConfigPublique(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) Environnement environnement,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                    description = "Vrai pour DEV et DEMO. Pilote le bandeau DONNÉES FICTIVES.") boolean donneesFictives) {}

    private final ConfigPublique config;

    public ConfigController(@Value("${kine.env:dev}") String env, Environment environment) {
        this.config = calculer(env, environment.acceptsProfiles(Profiles.of("demo")));
    }

    /** Échec visible : tout ce qui n'est pas explicitement PROD est présenté comme données fictives. */
    static ConfigPublique calculer(String env, boolean profilDemo) {
        EnvironnementKine e = EnvironnementKine.lire(env);
        if (e == EnvironnementKine.PROD) return new ConfigPublique(Environnement.PROD, false);
        if (e == EnvironnementKine.DEMO || profilDemo) return new ConfigPublique(Environnement.DEMO, true);
        return new ConfigPublique(Environnement.DEV, true);
    }

    @GetMapping
    public ResponseEntity<ConfigPublique> lire() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(config);
    }
}
