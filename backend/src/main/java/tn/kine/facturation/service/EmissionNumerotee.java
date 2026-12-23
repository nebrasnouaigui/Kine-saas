package tn.kine.facturation.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.kine.commun.numerotation.Numerotation;
import tn.kine.commun.numerotation.PorteeNumerotation;
import tn.kine.commun.numerotation.TypeNumero;

/**
 * Attribution du numéro d'une facture ou d'un avoir, partagée par la facture de séance (S6a) et la facture CNAM (S6b) : UNE suite par cabinet et par année du
 * fuseau du cabinet (jamais UTC), la suite ESSAI tant que le cabinet n'a pas de validation du comptable, la suite réelle ensuite ; l'avoir partage la suite de sa
 * facture. Le compteur est le DERNIER verrou pris (ADR-016) : l'appelant a déjà pris ses verrous métier, dans la MÊME transaction que l'insertion du document.
 */
@Component
class EmissionNumerotee {

    /** Le numéro alloué, l'année de la suite et la date d'émission (jour du cabinet). */
    record Emission(boolean essai, int annee, int numero, LocalDate dateEmission) {}

    private final Numerotation numerotation;

    EmissionNumerotee(Numerotation numerotation) {
        this.numerotation = numerotation;
    }

    /** Numéro d'une nouvelle facture, dans la suite essai ou réelle. */
    @Transactional(propagation = Propagation.MANDATORY)
    Emission emettre(UUID cabinetId, boolean essai, Instant maintenant, ZoneId fuseau) {
        return allouer(cabinetId, essai ? TypeNumero.FACTURE_ESSAI : TypeNumero.FACTURE, essai, maintenant, fuseau);
    }

    /** Numéro d'un avoir : la suite de la facture d'origine (essai ou réelle). */
    @Transactional(propagation = Propagation.MANDATORY)
    Emission emettreAvoir(UUID cabinetId, boolean essaiDeLOrigine, Instant maintenant, ZoneId fuseau) {
        TypeNumero suite = PorteeNumerotation.suiteAvoir(essaiDeLOrigine ? TypeNumero.FACTURE_ESSAI : TypeNumero.FACTURE);
        return allouer(cabinetId, suite, essaiDeLOrigine, maintenant, fuseau);
    }

    private Emission allouer(UUID cabinetId, TypeNumero suite, boolean essai, Instant maintenant, ZoneId fuseau) {
        int numero = numerotation.allouer(cabinetId, suite, PorteeNumerotation.cle(maintenant, fuseau)); // le DERNIER verrou
        return new Emission(essai, PorteeNumerotation.annee(maintenant, fuseau), numero, maintenant.atZone(fuseau).toLocalDate());
    }
}
