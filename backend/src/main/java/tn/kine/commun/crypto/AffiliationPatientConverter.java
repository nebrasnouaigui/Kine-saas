package tn.kine.commun.crypto;

import jakarta.persistence.Converter;

/** Numéro d'affiliation du patient (ADR-021). Contexte figé. */
@Converter
public class AffiliationPatientConverter extends ChampChiffreConverter {

    public AffiliationPatientConverter(AesGcmCipher cipher) {
        super(cipher);
    }

    @Override
    protected String contexte() {
        return "patient.numero_affiliation";
    }
}
