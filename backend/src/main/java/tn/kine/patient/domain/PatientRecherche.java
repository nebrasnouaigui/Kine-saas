package tn.kine.patient.domain;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;

/**
 * Seule recherche paginée de patients : le cabinet est un paramètre OBLIGATOIRE de la signature (en plus du filtre {@code @TenantId}).
 * Les patients archivés sont exclus. Tri : nom, prénom (insensible à la casse), identifiant.
 *
 * @param mots            mots normalisés (ADR-015), tous requis (ET), recherchés dans la colonne {@code recherche}
 * @param pieceBidx       index aveugles de pièce acceptés (vide : pas de filtre)
 * @param affiliationBidx index aveugle d'affiliation (nul : pas de filtre)
 */
public interface PatientRecherche {
    Page<Patient> rechercher(UUID cabinetId, List<String> mots, Collection<String> pieceBidx, String affiliationBidx, int page, int size);
}
