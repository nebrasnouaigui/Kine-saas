package tn.kine.cabinet.service;

/** Paramètres du cabinet exposés aux autres modules et à l'API (S3 : fuseau en lecture seule, durée par défaut d'une séance). */
public record ParametresCabinet(String fuseau, int dureeSeanceDefautMinutes) {}
