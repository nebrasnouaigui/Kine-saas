package archfictif.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Classes fictives : jamais chargées par Spring (hors du paquet tn.kine), analysées seulement par ArchUnit. */
public final class FixturesControleurs {
    private FixturesControleurs() {}

    @RestController
    public static class SansPreAuthorize {
        @GetMapping("/x") public String lire() { return "x"; }
    }

    @RestController
    public static class PreAuthorizeSurMethode {
        @GetMapping("/x") @PreAuthorize("hasAuthority('X')") public String lire() { return "x"; }
    }

    @RestController
    @PreAuthorize("hasAuthority('X')")
    public static class PreAuthorizeSurClasse {
        @GetMapping("/x") public String lire() { return "x"; }
    }

    /** Une seule méthode sur deux protégée : doit être détectée. */
    @RestController
    public static class UneMethodeOubliee {
        @GetMapping("/a") @PreAuthorize("hasAuthority('X')") public String a() { return "a"; }
        @GetMapping("/b") public String b() { return "b"; }
    }

    /** Exemptée explicitement (comme AuthController et ConfigController en production). */
    @RestController
    public static class Exemptee {
        @GetMapping("/x") public String lire() { return "x"; }
    }
}
