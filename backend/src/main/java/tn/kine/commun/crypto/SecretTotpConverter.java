package tn.kine.commun.crypto;

import jakarta.persistence.Converter;

/** Secret TOTP de l'utilisateur (ADR-021). Contexte figé. */
@Converter
public class SecretTotpConverter extends ChampChiffreConverter {

    public SecretTotpConverter(AesGcmCipher cipher) {
        super(cipher);
    }

    @Override
    protected String contexte() {
        return "utilisateur.mfa_secret_chiffre";
    }
}
