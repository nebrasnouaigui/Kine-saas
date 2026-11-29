package tn.kine.cabinet.service;

/**
 * Paramètres du cabinet exposés aux autres modules et à l'API : fuseau (lecture seule), durée par défaut d'une séance (S3), paramètres de facturation
 * (S6a), état du mode essai (lecture seule) et seuil d'alerte « à déclarer » en jours (S7a). {@code tarifSeanceDefautMillimes}, {@code identifiantFiscal} et {@code adresse} sont nuls tant que le
 * cabinet ne les a pas renseignés.
 */
public record ParametresCabinet(String fuseau, int dureeSeanceDefautMinutes, int tauxTvaBp, Long tarifSeanceDefautMillimes, String identifiantFiscal,
                                String adresse, boolean facturationReelle, int seuilAlerteDeclarationJours) {}
