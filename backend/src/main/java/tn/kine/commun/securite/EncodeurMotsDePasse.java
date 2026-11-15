package tn.kine.commun.securite;

import java.util.HashMap;
import java.util.Map;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** DelegatingPasswordEncoder (préfixe {bcrypt}, migrable) ; coût 12 en production (ADR-004). */
public final class EncodeurMotsDePasse {

    private EncodeurMotsDePasse() {}

    public static PasswordEncoder creer(int coutBcrypt) {
        Map<String, PasswordEncoder> encodeurs = new HashMap<>();
        encodeurs.put("bcrypt", new BCryptPasswordEncoder(coutBcrypt));
        return new DelegatingPasswordEncoder("bcrypt", encodeurs);
    }
}
