package tn.kine.facturation.service;

import java.util.UUID;

/**
 * Signal « part CNAM à régulariser » (H24, plan S6a 3.5), calcul PUR : compare l'INSTANTANÉ figé de l'encaissement (PEC, hors accord) à l'état COURANT de
 * la séance. Ce qui compte pour la part CNAM est la PEC « effective » : celle de la séance si elle n'est pas hors accord, sinon aucune (part 0 dans les
 * deux cas). Une différence signifie que ce que la CNAM doit au patient n'est plus ce qui a été figé ; rien n'est jamais recalculé tout seul.
 */
public final class RegularisationCalcul {

    private RegularisationCalcul() {}

    private static UUID effective(UUID pec, boolean horsAccord) {
        return horsAccord ? null : pec;
    }

    public static Regularisation evaluer(UUID pecInstantane, boolean horsAccordInstantane, UUID pecCourante, boolean horsAccordCourant) {
        UUID avant = effective(pecInstantane, horsAccordInstantane);
        UUID apres = effective(pecCourante, horsAccordCourant);
        if (java.util.Objects.equals(avant, apres)) return Regularisation.AUCUNE;
        if (avant == null) {
            // la CNAM devient débitrice : nouvelle PEC (jamais rattachée) ou retour dans l'accord (même PEC qu'avant)
            return Regularisation.de(pecInstantane == null ? MotifRegularisation.PEC_AJOUTEE
                    : pecInstantane.equals(pecCourante) ? MotifRegularisation.HORS_ACCORD_MODIFIE : MotifRegularisation.PEC_CHANGEE);
        }
        if (apres == null) {
            return Regularisation.de(pecCourante == null ? MotifRegularisation.PEC_RETIREE
                    : pecCourante.equals(pecInstantane) ? MotifRegularisation.HORS_ACCORD_MODIFIE : MotifRegularisation.PEC_CHANGEE);
        }
        return Regularisation.de(MotifRegularisation.PEC_CHANGEE);
    }
}
