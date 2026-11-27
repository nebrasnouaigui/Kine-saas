package tn.kine.premierspas;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Calcul PUR des étapes de la checklist « premiers pas » (S-UI-4a, plan S-UI section 7). Entrées : des constats booléens (jamais une donnée de santé) et les
 * droits du demandeur, sous forme de noms de permissions (ADR-005 : le calcul ne connaît pas les rôles). Sortie : des booléens, des codes, des liens de l'interface.
 *
 * <p>Règles : l'étape PEC n'existe que pour un demandeur qui peut écrire une PEC (le kiné). L'étape « tarif » existe pour tous, mais un demandeur sans le droit de
 * paramétrer le cabinet n'a AUCUN lien (étape bloquée : l'interface affiche « Demandez au kiné... ») ; il en va de même de toute étape dont le droit manque.
 */
public final class PremiersPasCalcul {

    public static final String TARIF_DUREE = "TARIF_DUREE";
    public static final String PREMIER_PATIENT = "PREMIER_PATIENT";
    public static final String PREMIERE_PLANIFICATION = "PREMIERE_PLANIFICATION";
    public static final String PREMIERE_PEC = "PREMIERE_PEC";
    public static final String PREMIER_ENCAISSEMENT = "PREMIER_ENCAISSEMENT";

    static final String DROIT_PEC = "PRISE_EN_CHARGE_ECRIRE";

    /** Ce que la base dit du cabinet : une réponse par étape. */
    public record Constats(boolean tarifEtDuree, boolean patient, boolean planification, boolean pec, boolean paiement) {}

    /** {@code lienFront} est nul quand le demandeur n'a pas le droit requis : l'étape est alors informative, jamais cliquable. */
    public record Etape(String code, boolean fait, String droitRequis, String lienFront) {}

    public record Avancement(List<Etape> etapes, int faites, int total) {}

    private PremiersPasCalcul() {}

    public static Avancement calculer(Set<String> droits, Constats constats) {
        List<Etape> etapes = new ArrayList<>();
        etapes.add(etape(droits, TARIF_DUREE, constats.tarifEtDuree(), "CABINET_PARAMETRER", "/parametres"));
        etapes.add(etape(droits, PREMIER_PATIENT, constats.patient(), "PATIENT_ECRIRE", "/patients/nouveau"));
        etapes.add(etape(droits, PREMIERE_PLANIFICATION, constats.planification(), "AGENDA_ECRIRE", "/agenda"));
        if (droits.contains(DROIT_PEC)) {
            etapes.add(etape(droits, PREMIERE_PEC, constats.pec(), DROIT_PEC, "/patients"));
        }
        etapes.add(etape(droits, PREMIER_ENCAISSEMENT, constats.paiement(), "ENCAISSER", "/agenda"));
        int faites = (int) etapes.stream().filter(Etape::fait).count();
        return new Avancement(List.copyOf(etapes), faites, etapes.size());
    }

    private static Etape etape(Set<String> droits, String code, boolean fait, String droitRequis, String lien) {
        return new Etape(code, fait, droitRequis, droits.contains(droitRequis) ? lien : null);
    }
}
