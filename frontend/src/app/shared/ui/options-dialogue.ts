/**
 * Options d'ouverture d'un dialogue Material (U3b.6). Sous 768 px (`ECRAN_MOBILE`), un dialogue qui demande une saisie (l'encaissement) prend TOUT l'écran :
 * à 390 px de large, une boîte flottante de 96 % cache à moitié la page et laisse le bouton de paiement sous le pouce du clavier. À partir de 768 px : la boîte habituelle.
 * La classe `dialogue-plein-ecran` (styles.scss) retire les coins arrondis ; `dvh` suit la barre d'adresse mobile.
 */
export const OPTIONS_DIALOGUE_BUREAU = { width: '42rem', maxWidth: '96vw' } as const;

export const OPTIONS_DIALOGUE_PLEIN_ECRAN = {
  width: '100vw', maxWidth: '100vw', height: '100dvh', maxHeight: '100dvh', panelClass: 'dialogue-plein-ecran',
} as const;

export const optionsDialogue = <M extends boolean>(mobile: M): M extends true ? typeof OPTIONS_DIALOGUE_PLEIN_ECRAN : typeof OPTIONS_DIALOGUE_BUREAU =>
  (mobile ? OPTIONS_DIALOGUE_PLEIN_ECRAN : OPTIONS_DIALOGUE_BUREAU) as never;
