package tn.kine.patient.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import tn.kine.commun.crypto.Hmac;
import tn.kine.commun.erreur.Exceptions.ErreurChamp;
import tn.kine.patient.service.PolitiquePatient.Exigence;

/** Validation métier d'une fiche (plan S2 2.6) : une erreur par champ, dans l'ordre du formulaire. Codes de champ stables (ADR-008). */
public final class ValidationPatient {

    private static final Pattern FORMAT_TELEPHONE = Pattern.compile("[0-9 +().\\-]{6,30}");
    private static final Pattern ALPHANUMERIQUE = Pattern.compile("[A-Z0-9]+");

    private ValidationPatient() {}

    public static List<ErreurChamp> valider(PolitiquePatient politique, DonneesPatient brut, LocalDate aujourdhui) {
        DonneesPatient d = brut.nettoyees();
        Set<Exigence> obligatoires = politique.obligatoires();
        List<ErreurChamp> e = new ArrayList<>();

        texte(e, "nom", d.nom(), 100, obligatoires.contains(Exigence.NOM));
        texte(e, "prenom", d.prenom(), 100, obligatoires.contains(Exigence.PRENOM));
        if (d.dateNaissance() != null && d.dateNaissance().isAfter(aujourdhui)) e.add(new ErreurChamp("dateNaissance", "DATE_FUTURE"));
        telephone(e, d.telephone(), obligatoires.contains(Exigence.TELEPHONE));
        if (d.adresse() != null && d.adresse().length() > 300) e.add(new ErreurChamp("adresse", "INVALID_LENGTH"));

        boolean pieceObligatoire = obligatoires.contains(Exigence.PIECE_IDENTITE);
        if (d.typePiece() == null && (d.numeroPiece() != null || pieceObligatoire)) e.add(new ErreurChamp("typePiece", "REQUIRED"));
        if (d.numeroPiece() == null) {
            if (d.typePiece() != null || pieceObligatoire) e.add(new ErreurChamp("numeroPiece", "REQUIRED"));
        } else {
            String n = Hmac.normaliser(d.numeroPiece());
            if (!ALPHANUMERIQUE.matcher(n).matches()) e.add(new ErreurChamp("numeroPiece", "INVALID_FORMAT"));
            else if (n.length() < 5 || n.length() > 20) e.add(new ErreurChamp("numeroPiece", "INVALID_LENGTH"));
        }
        if (d.numeroAffiliation() != null && d.numeroAffiliation().length() > 30) {
            e.add(new ErreurChamp("numeroAffiliation", "INVALID_LENGTH"));
        }

        boolean prescripteurOuPathologie = obligatoires.contains(Exigence.PRESCRIPTEUR_OU_PATHOLOGIE);
        boolean aucun = d.medecinPrescripteur() == null && d.pathologie() == null;
        if (d.medecinPrescripteur() != null && d.medecinPrescripteur().length() > 200) {
            e.add(new ErreurChamp("medecinPrescripteur", "INVALID_LENGTH"));
        } else if (prescripteurOuPathologie && aucun) {
            e.add(new ErreurChamp("medecinPrescripteur", "REQUIRED"));
        }
        if (d.pathologie() != null && d.pathologie().length() > 500) {
            e.add(new ErreurChamp("pathologie", "INVALID_LENGTH"));
        } else if (prescripteurOuPathologie && aucun) {
            e.add(new ErreurChamp("pathologie", "REQUIRED"));
        }
        return e;
    }

    private static void texte(List<ErreurChamp> e, String champ, String valeur, int max, boolean obligatoire) {
        if (valeur == null) {
            if (obligatoire) e.add(new ErreurChamp(champ, "REQUIRED"));
        } else if (valeur.length() > max) {
            e.add(new ErreurChamp(champ, "INVALID_LENGTH"));
        }
    }

    private static void telephone(List<ErreurChamp> e, String valeur, boolean obligatoire) {
        if (valeur == null) {
            if (obligatoire) e.add(new ErreurChamp("telephone", "REQUIRED"));
        } else if (valeur.length() > 30) {
            e.add(new ErreurChamp("telephone", "INVALID_LENGTH"));
        } else if (!FORMAT_TELEPHONE.matcher(valeur).matches()) {
            e.add(new ErreurChamp("telephone", "INVALID_FORMAT"));
        }
    }
}
