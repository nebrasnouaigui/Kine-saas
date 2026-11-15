package tn.kine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class) // pas d'utilisateur Spring généré
@ConfigurationPropertiesScan
public class KineApplication {
    public static void main(String[] args) {
        SpringApplication.run(KineApplication.class, args);
    }
}
