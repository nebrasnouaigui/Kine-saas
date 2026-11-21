package tn.kine.referentiel.service;

/** Vue publique d'un centre CNAM (aucune entité exposée, ADR-001). Référentiel public : aucune donnée de patient. */
public record CentreCnamVue(String code, String nom, String codePostal, boolean actif) {}
