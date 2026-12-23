package tn.kine.commun.crypto;

import jakarta.persistence.Converter;

/** Racine du numéro d'assuré d'une prise en charge (ADR-021). Contexte figé. */
@Converter
public class AffiliationRacinePecConverter extends ChampChiffreConverter {

    public AffiliationRacinePecConverter(AesGcmCipher cipher) {
        super(cipher);
    }

    @Override
    protected String contexte() {
        return "prise_en_charge.affiliation_racine";
    }
}
