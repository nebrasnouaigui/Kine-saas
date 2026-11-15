package tn.kine.commun.crypto;

import jakarta.persistence.Converter;

/** Nom de l'assuré d'une prise en charge (ADR-021). Contexte figé. */
@Converter
public class NomAssurePecConverter extends ChampChiffreConverter {

    public NomAssurePecConverter(AesGcmCipher cipher) {
        super(cipher);
    }

    @Override
    protected String contexte() {
        return "prise_en_charge.nom_assure";
    }
}
