package archfictif.jpa;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;
import org.hibernate.annotations.TenantId;
import tn.kine.commun.crypto.AesGcmCipher;
import tn.kine.commun.crypto.ChampChiffreConverter;

/** Classes fictives (jamais scannées par JPA : hors du paquet tn.kine), analysées seulement par ArchUnit. */
public final class FixturesJpa {
    private FixturesJpa() {}

    @Entity
    public static class SansTenant { @Id UUID id; }

    @Entity
    public static class AvecTenant {
        @Id UUID id;
        @TenantId @Column(name = "cabinet_id") UUID cabinetId;
    }

    @Entity
    public static class Exceptee { @Id UUID id; }

    @Converter
    public static class BonConverter extends ChampChiffreConverter {
        public BonConverter(AesGcmCipher c) { super(c); }
        @Override protected String contexte() { return "fictif.colonne"; }
    }

    @Converter
    public static class MauvaisConverter implements AttributeConverter<String, String> {
        @Override public String convertToDatabaseColumn(String a) { return a; }
        @Override public String convertToEntityAttribute(String c) { return c; }
    }

    @Converter(autoApply = true)
    public static class AutoApplyConverter extends ChampChiffreConverter {
        public AutoApplyConverter(AesGcmCipher c) { super(c); }
        @Override protected String contexte() { return "fictif.auto"; }
    }

    @Entity
    public static class ConvertBon {
        @Id UUID id;
        @Convert(converter = BonConverter.class) String secret;
    }

    @Entity
    public static class ConvertMauvais {
        @Id UUID id;
        @Convert(converter = MauvaisConverter.class) String secret;
    }

    @Entity
    public static class ConvertSansConverter {
        @Id UUID id;
        @Convert(disableConversion = true) String secret;
    }
}
