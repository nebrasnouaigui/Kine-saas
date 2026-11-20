package tn.kine.utilisateur.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Port public du module utilisateur pour l'agenda (S3), les PEC (S4) et les déclarations (S7a) : un praticien est un utilisateur
 * de rôle KINE (ADR-020). Toutes les lectures sont filtrées par cabinet.
 */
public interface Praticiens {

    /** KINE actifs du cabinet, triés par nom puis prénom. */
    List<PraticienResume> actifs(UUID cabinetId);

    /**
     * Résumés par lot, ACTIFS OU NON (un rendez-vous garde son praticien désactivé, ADR-020). Les identifiants inconnus, d'un autre
     * cabinet ou d'un utilisateur qui n'est pas KINE n'apparaissent pas dans la carte.
     */
    Map<UUID, PraticienResume> resumes(UUID cabinetId, Collection<UUID> ids);

    /**
     * Verrou d'écriture, tenu jusqu'à la fin de la transaction en cours, sur le praticien : toute écriture de créneau pour ce praticien
     * l'appelle AVANT de lire les conflits, ce qui sérialise les créations concurrentes (pas de deadlock entre insertions sur la
     * contrainte d'exclusion, ADR-022). Doit être appelé dans une transaction ; sans effet si le praticien n'existe pas dans le cabinet.
     */
    void verrouiller(UUID cabinetId, UUID praticienId);
}
