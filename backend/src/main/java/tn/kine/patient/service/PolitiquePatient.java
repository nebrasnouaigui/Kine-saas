package tn.kine.patient.service;

import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * UNE seule classe dit quels champs de la fiche sont OBLIGATOIRES à l'enregistrement et lesquels sont seulement SIGNALÉS
 * (« fiche incomplète », non bloquant). Aucune autre classe ne code cette règle.
 *
 * <p><b>PROVISOIRE : décision du CEO en attente</b> (S2-14, plan S2 section 2.2). Politique actuelle = hypothèse du PO :
 * obligatoires = nom, prénom, téléphone ; signalés = pièce d'identité, prescripteur ou pathologie. Si le CEO rend la pièce et le
 * prescripteur/pathologie obligatoires, déplacer ces deux entrées de {@code SIGNALEES} vers {@code OBLIGATOIRES} (pas de migration).
 */
@Component
public class PolitiquePatient {

    /** Exigences sur la fiche. PIECE_IDENTITE = type et numéro ; PRESCRIPTEUR_OU_PATHOLOGIE = au moins l'un des deux. */
    public enum Exigence { NOM, PRENOM, TELEPHONE, PIECE_IDENTITE, PRESCRIPTEUR_OU_PATHOLOGIE }

    private static final Set<Exigence> OBLIGATOIRES = EnumSet.of(Exigence.NOM, Exigence.PRENOM, Exigence.TELEPHONE);
    private static final Set<Exigence> SIGNALEES = EnumSet.of(Exigence.PIECE_IDENTITE, Exigence.PRESCRIPTEUR_OU_PATHOLOGIE);

    private final Set<Exigence> obligatoires;
    private final Set<Exigence> signalees;

    /** Politique par défaut (provisoire). */
    public PolitiquePatient() {
        this(OBLIGATOIRES, SIGNALEES);
    }

    PolitiquePatient(Set<Exigence> obligatoires, Set<Exigence> signalees) {
        Set<Exigence> o = EnumSet.noneOf(Exigence.class);
        o.addAll(obligatoires);
        Set<Exigence> s = EnumSet.noneOf(Exigence.class);
        s.addAll(signalees);
        if (o.stream().anyMatch(s::contains)) throw new IllegalArgumentException("une exigence est soit obligatoire, soit signalée");
        this.obligatoires = Set.copyOf(o);
        this.signalees = Set.copyOf(s);
    }

    public Set<Exigence> obligatoires() { return obligatoires; }

    public Set<Exigence> signalees() { return signalees; }
}
