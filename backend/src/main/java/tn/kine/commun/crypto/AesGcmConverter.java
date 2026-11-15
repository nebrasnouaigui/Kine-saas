package tn.kine.commun.crypto;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/** Convertisseur JPA des champs chiffrés (CIN, affiliation, secret TOTP) ; instancié par Hibernate via Spring. */
@Converter
public class AesGcmConverter implements AttributeConverter<String, String> {

    private final AesGcmCipher cipher;

    public AesGcmConverter(AesGcmCipher cipher) {
        this.cipher = cipher;
    }

    @Override
    public String convertToDatabaseColumn(String attribut) {
        return cipher.chiffrer(attribut);
    }

    @Override
    public String convertToEntityAttribute(String colonne) {
        return cipher.dechiffrer(colonne);
    }
}
