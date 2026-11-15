package tn.kine.commun.securite;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.www.BasicAuthenticationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.session.web.http.DefaultCookieSerializer;
import tn.kine.commun.erreur.Problemes;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder(@Value("${kine.securite.bcrypt-cost:12}") int cout) {
        return EncodeurMotsDePasse.creer(cout);
    }

    @Bean
    SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    /** Cookie de session : HttpOnly, Secure, SameSite=Strict (ADR-004). */
    @Bean
    DefaultCookieSerializer cookieSerializer() {
        DefaultCookieSerializer s = new DefaultCookieSerializer();
        s.setCookieName("SESSION");
        s.setUseHttpOnlyCookie(true);
        s.setUseSecureCookie(true);
        s.setSameSite("Strict");
        s.setCookiePath("/");
        return s;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper mapper, Clock clock, SecurityContextRepository contextRepo,
                                    @Value("${kine.securite.session-duree-absolue:12h}") Duration dureeAbsolue) throws Exception {
        CookieCsrfTokenRepository csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookieCustomizer(c -> c.secure(true).sameSite("Strict").path("/"));

        http
            .securityContext(sc -> sc.securityContextRepository(contextRepo))
            .csrf(csrf -> csrf
                    .csrfTokenRepository(csrfRepo)
                    .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                    // La connexion n'a pas de session préalable ; SameSite=Strict couvre le CSRF de connexion.
                    .ignoringRequestMatchers("/api/v1/auth/login"))
            .logout(l -> l.disable())
            .formLogin(f -> f.disable())
            .httpBasic(b -> b.disable())
            .headers(h -> h
                    .contentSecurityPolicy(c -> c.policyDirectives("default-src 'self'; frame-ancestors 'none'"))
                    .frameOptions(f -> f.deny())
                    .httpStrictTransportSecurity(s -> s.includeSubDomains(true).maxAgeInSeconds(31_536_000))
                    .referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
            .authorizeHttpRequests(a -> a
                    .requestMatchers("/api/v1/auth/login", "/api/v1/config").permitAll()
                    .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                    .anyRequest().authenticated())
            .exceptionHandling(e -> e
                    .authenticationEntryPoint((req, res, ex) -> ecrire(mapper, res, HttpStatus.UNAUTHORIZED, "NON_AUTHENTIFIE"))
                    .accessDeniedHandler((req, res, ex) -> ecrire(mapper, res, HttpStatus.FORBIDDEN,
                            ex instanceof org.springframework.security.web.csrf.CsrfException ? "CSRF_INVALIDE" : "ACCES_REFUSE")))
            .addFilterBefore(new Filtres.SessionAbsolue(clock, dureeAbsolue), SecurityContextHolderFilter.class)
            .addFilterAfter(new Filtres.Contexte(), SecurityContextHolderFilter.class)
            .addFilterAfter(new Filtres.MotDePasseAChanger(mapper), Filtres.Contexte.class)
            .addFilterAfter(new Filtres.CookieCsrf(), CsrfFilter.class);
        return http.build();
    }

    private static void ecrire(ObjectMapper mapper, jakarta.servlet.http.HttpServletResponse res, HttpStatus statut, String code)
            throws java.io.IOException {
        res.setStatus(statut.value());
        res.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        mapper.writeValue(res.getOutputStream(), Problemes.creer(statut, code));
    }
}
