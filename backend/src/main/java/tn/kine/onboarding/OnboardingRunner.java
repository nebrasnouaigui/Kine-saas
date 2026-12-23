package tn.kine.onboarding;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Commande d'administration. Exemple :
 * {@code java -jar kine-backend.jar --spring.profiles.active=onboarding --cabinet.nom="Cabinet X"
 * --kine.email=kine@exemple.tn --kine.nom=Nom --kine.prenom=Prenom [--cabinet.fuseau=Africa/Tunis]}
 * Le profil onboarding ne démarre aucun serveur web (spring.main.web-application-type: none) : il peut donc tourner
 * pendant que le back est en service.
 */
@Component
@Profile("onboarding")
class OnboardingRunner implements ApplicationRunner {

    private final OnboardingService service;
    private final ApplicationContext contexte;
    private final boolean quitterLaJvm;

    OnboardingRunner(OnboardingService service, ApplicationContext contexte,
                     @Value("${kine.onboarding.quitter-la-jvm:true}") boolean quitterLaJvm) {
        this.service = service;
        this.contexte = contexte;
        this.quitterLaJvm = quitterLaJvm;
    }

    private static String requis(ApplicationArguments args, String nom) {
        if (!args.containsOption(nom) || args.getOptionValues(nom).isEmpty()) {
            throw new IllegalArgumentException("argument manquant : --" + nom);
        }
        return args.getOptionValues(nom).get(0);
    }

    /** Écrit en UTF-8 explicite, quel que soit l'encodage par défaut de la console (cosmétique, notamment sous Windows). */
    static void ecrireUtf8(OutputStream sortie, String texte) {
        try {
            sortie.write((texte + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
            sortie.flush();
        } catch (IOException e) {
            throw new IllegalStateException("écriture impossible sur la sortie standard", e);
        }
    }

    @Override
    public void run(ApplicationArguments args) {
        String fuseau = args.containsOption("cabinet.fuseau") ? args.getOptionValues("cabinet.fuseau").get(0) : "Africa/Tunis";
        String mdp = service.onboarder(requis(args, "cabinet.nom"), fuseau, requis(args, "kine.email"),
                requis(args, "kine.nom"), requis(args, "kine.prenom"));
        // Sortie standard volontaire (et non le logger) : le mot de passe temporaire ne doit pas finir dans les logs.
        ecrireUtf8(new FileOutputStream(FileDescriptor.out),
                "Cabinet et kiné créés. Mot de passe temporaire (affiché une seule fois) : " + mdp);
        int code = SpringApplication.exit(contexte);
        if (quitterLaJvm) System.exit(code);
    }
}
