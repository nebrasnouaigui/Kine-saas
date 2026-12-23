package tn.kine.facturation.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Port défini par {@code facturation}, implémenté par {@code declaration} (S7a, ADR-031 point 7, même schéma que {@code GardePecFacturee}) : la facturation ne connaît pas la
 * déclaration et n'importe rien d'elle. UNE seule implémentation (règle ArchUnit R9). Une seule interface pour la GARDE d'avoir (une facture qui est dans une déclaration ne
 * s'annule pas : 409 FACTURE_DECLAREE, hypothèse H7a-8 de l'ADR-032) et pour l'AFFICHAGE ({@code FactureRef.declaration}). Lecture seule, aucun verrou (celui de la PEC est déjà
 * pris par l'appelant de la garde).
 */
public interface DeclarationDeFacture {

    /** La déclaration ACTIVE qui contient la facture : {@code codeAffiche} est nul pour un brouillon, {@code statut} est le nom du statut de la déclaration, {@code dateDepot} le jour de dépôt (nul tant qu'elle n'est ni DEPOSEE ni TERMINEE, D-168). */
    record RefDeclaration(UUID id, String codeAffiche, String statut, LocalDate dateDepot) {
        /** Un brouillon se débloque en retirant la facture ; toute autre déclaration est figée (aucun chemin dans S7a). */
        public boolean figee() { return !"BROUILLON".equals(statut); }

        @Override public String toString() { return "RefDeclaration[" + id + "]"; }
    }

    /** La déclaration active d'une facture du cabinet courant, ou vide. */
    Optional<RefDeclaration> actuelle(UUID factureId);

    /** Idem pour plusieurs factures (UNE requête de liens et UNE de déclarations) : seules les factures dans une déclaration active figurent dans la carte. */
    Map<UUID, RefDeclaration> actuelles(Collection<UUID> factureIds);
}
