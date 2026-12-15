package support;

import java.time.LocalDate;

/** Normalisation des textes affichés pour les comparer sans dépendre des espaces insécables ni des tirets typographiques. */
public final class Affichage {
    private Affichage() {}

    /** Espaces (insécables compris) retirés, tirets insécables et typographiques ramenés au tiret ASCII. */
    public static String norm(String s) {
        return s.replace((char) 0x2011, '-').replace((char) 0x2010, '-').replaceAll("[\\s\\u00a0\\u202f]", "");
    }

    /** « 230,000DT » pour 230000 millimes, comme l'écran l'affiche une fois les espaces retirés. */
    public static String dt(long millimes) {
        return String.format("%d,%03dDT", millimes / 1000, Math.abs(millimes % 1000));
    }

    /** « jj/mm/aaaa ». */
    public static String jour(LocalDate d) {
        return String.format("%02d/%02d/%04d", d.getDayOfMonth(), d.getMonthValue(), d.getYear());
    }
}
