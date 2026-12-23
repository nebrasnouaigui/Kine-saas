package tn.kine.patient.service;

import java.util.UUID;
import tn.kine.commun.crypto.DomaineIndex;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.erreur.Exceptions.ValidationMetier;
import tn.kine.patient.TypePiece;
import tn.kine.patient.domain.ValeursPatient;

/**
 * Calcule les index aveugles (par cabinet et par domaine, ADR-021) et la colonne de recherche (ADR-015) d'une fiche : UNE seule
 * implémentation, partagée par les cas d'usage et par le jeu de démonstration (qui écrit donc avec le vrai chiffrement et les vrais index).
 * Pas un bean : l'objet est construit par ses utilisateurs.
 */
final class FabriqueValeurs {

    private final Hmac hmac;

    FabriqueValeurs(Hmac hmac) {
        this.hmac = hmac;
    }

    static DomaineIndex domaine(TypePiece type) {
        return type == TypePiece.CIN ? DomaineIndex.CIN : DomaineIndex.PASSEPORT;
    }

    /** Index aveugle d'une pièce ; nul si la valeur est vide après normalisation. */
    String indexPiece(UUID cabinetId, TypePiece type, String numero) {
        return hmac.indexAveugle(cabinetId, domaine(type), numero);
    }

    String indexAffiliation(UUID cabinetId, String numero) {
        return hmac.indexAveugle(cabinetId, DomaineIndex.AFFILIATION, numero);
    }

    /** Une affiliation sans caractère exploitable est refusée (index impossible, colonne chiffrée sans index interdite par le schéma). */
    ValeursPatient valeurs(UUID cabinetId, DonneesPatient d) {
        String pieceBidx = d.numeroPiece() == null ? null : indexPiece(cabinetId, d.typePiece(), d.numeroPiece());
        String affiliationBidx = d.numeroAffiliation() == null ? null : indexAffiliation(cabinetId, d.numeroAffiliation());
        if (d.numeroAffiliation() != null && affiliationBidx == null) {
            throw new ValidationMetier("numeroAffiliation", "INVALID_FORMAT");
        }
        return new ValeursPatient(d.nom(), d.prenom(), d.dateNaissance(), d.telephone(), d.adresse(), d.typePiece(), d.numeroPiece(), pieceBidx,
                d.numeroAffiliation(), affiliationBidx, d.typeAssure(), d.medecinPrescripteur(), d.pathologie(),
                NormalisationRecherche.champRecherche(d.nom(), d.prenom(), d.telephone()));
    }
}
