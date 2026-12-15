package tn.kine.facturation.service;

/** Signal calculé, jamais stocké : {@code requise} vaut vrai quand le motif est renseigné. */
public record Regularisation(boolean requise, MotifRegularisation motif) {
    public static final Regularisation AUCUNE = new Regularisation(false, null);

    public static Regularisation de(MotifRegularisation motif) {
        return new Regularisation(true, motif);
    }
}
