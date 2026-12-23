package tn.kine.facturation.domain;

import java.util.UUID;

/** Total en millimes des lignes d'un type (PAIEMENT ou ANNULATION) d'une créance : projection de lecture, aucune entité. */
public record TotalPaiement(UUID encaissementId, TypePaiement type, Long total) {}
