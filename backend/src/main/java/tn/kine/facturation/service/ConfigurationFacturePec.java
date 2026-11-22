package tn.kine.facturation.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Choix de la base de la facture CNAM (ADR-029 point 1) : UNE ligne, une constante, AUCUNE propriété d'environnement (le montant d'une facture ne doit pas
 * dépendre d'un réglage de déploiement). Passer à TOTAL n'est pas un simple changement de cette ligne : voir ADR-029 et {@code BaseFacturePecParDefautTest}.
 */
@Configuration
class ConfigurationFacturePec {

    @Bean
    BaseFacturePec baseFacturePec() {
        return new BaseFacturePartCnam();
    }
}
