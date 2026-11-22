package pages;

import java.util.List;
import org.openqa.selenium.WebDriver;

/** Panneau « Facturation CNAM » du détail d'une PEC (S6b T2) : aperçu en lecture, bouton de génération désactivé au lot 1. */
public class FacturationPecPage extends BasePage {

    public FacturationPecPage(WebDriver driver) {
        super(driver);
    }

    public FacturationPecPage ouvrir(String pecId) {
        ouvrirUrl("/pec/" + pecId);
        return attendreApercu();
    }

    /** Attend que le panneau ait fini de charger (aperçu ou erreur). */
    public FacturationPecPage attendreApercu() {
        attente.until(d -> present("pec-code") && present("facturation-titre") && !present("facturation-chargement")
                && (present("facturation-ttc") || present("facturation-erreur")));
        return this;
    }

    public boolean panneauPresent() { return present("facturation-titre"); }
    public String base() { return texte("facturation-base"); }
    public String tarif() { return texte("facturation-tarif"); }
    public String faites() { return texte("facturation-faites"); }
    public String planifiees() { return texte("facturation-planifiees"); }
    public String restantes() { return texte("facturation-restantes"); }
    public String ht() { return texte("facturation-ht"); }
    public String tva() { return texte("facturation-tva"); }
    public String ttc() { return texte("facturation-ttc"); }
    public String taux() { return texte("facturation-taux"); }
    public boolean erreurPresente() { return present("facturation-erreur"); }
    public boolean refusPresent() { return present("facturation-refus"); }
    public String refus() { return texte("facturation-refus"); }
    public boolean avertissementRestantesPresent() { return present("facturation-avertissement-restantes"); }
    public String avertissementRestantes() { return texte("facturation-avertissement-restantes"); }
    public boolean aucuneFacturablePresente() { return present("facturation-aucune-facturable"); }
    public boolean factureActivePresente() { return present("facturation-facture-active"); }

    public List<String> facturables() {
        return trouver("facturation-facturable").stream().map(e -> e.getText()).toList();
    }

    public List<String> nonFacturables() {
        return trouver("facturation-non-facturable").stream().map(e -> e.getText()).toList();
    }

    public boolean genererPresent() { return present("facturation-generer"); }
    public boolean genererActif() { return visible("facturation-generer").isEnabled(); }
    public boolean genererAidePresente() { return present("facturation-generer-aide"); }
    public String genererAide() { return texte("facturation-generer-aide"); }
    public String texteGenerer() { return texte("facturation-generer"); }
}
