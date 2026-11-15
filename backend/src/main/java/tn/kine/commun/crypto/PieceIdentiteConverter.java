package tn.kine.commun.crypto;

import jakarta.persistence.Converter;

/** Numéro de pièce d'identité (CIN ou passeport) du patient (ADR-021). Contexte figé. */
@Converter
public class PieceIdentiteConverter extends ChampChiffreConverter {

    public PieceIdentiteConverter(AesGcmCipher cipher) {
        super(cipher);
    }

    @Override
    protected String contexte() {
        return "patient.numero_piece";
    }
}
