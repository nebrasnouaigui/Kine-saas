package tn.kine.patient.service;

import java.util.Set;

/** Versions du texte de consentement connues du serveur (liste blanche, source unique ; le texte est un BROUILLON en attente d'avis juridique, H8). */
public final class VersionsTexteConsentement {

    public static final String COURANTE = "2026-11-BROUILLON";

    public static final Set<String> CONNUES = Set.of(COURANTE);

    private VersionsTexteConsentement() {}
}
