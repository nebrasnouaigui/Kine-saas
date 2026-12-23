package tn.kine.commun.crypto;

import jakarta.persistence.AttributeConverter;

/**
 * Base des convertisseurs JPA de colonnes chiffrées (ADR-021) : UNE sous-classe par colonne, qui ne fournit que
 * {@link #contexte()} (« table.colonne », figé : le changer après des données réelles impose un rechiffrement).
 * Une sous-classe porte {@code @Converter} (sans autoApply), un constructeur public à un seul paramètre {@link AesGcmCipher},
 * et n'est référencée que par un {@code @Convert(converter = ...)} explicite (règle ArchUnit).
 */
public abstract class ChampChiffreConverter implements AttributeConverter<String, String> {

    private final AesGcmCipher cipher;

    protected ChampChiffreConverter(AesGcmCipher cipher) {
        this.cipher = cipher;
    }

    /** Contexte d'authentification (AAD) de la colonne, de la forme {@code table.colonne}. */
    protected abstract String contexte();

    @Override
    public String convertToDatabaseColumn(String attribut) {
        return cipher.chiffrer(attribut, contexte());
    }

    @Override
    public String convertToEntityAttribute(String colonne) {
        return cipher.dechiffrer(colonne, contexte());
    }
}
