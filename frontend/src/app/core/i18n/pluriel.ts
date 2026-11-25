/** Forme de comptage en français : 0 et 1 au singulier (« 0 séance », « 1 séance »), 2 et plus au pluriel. */
export const formeComptage = (n: number): 'une' | 'plusieurs' => (Math.abs(n) >= 2 ? 'plusieurs' : 'une');

/**
 * Clé i18n d'un libellé de comptage (`ui.comptage.<base>.une|plusieurs`) : remplace les « séance(s) » (U1b.7).
 * Usage : la clé obtenue par cleComptage(base, n) est traduite avec le paramètre { n }.
 */
export const cleComptage = (base: string, n: number): string => `${base}.${formeComptage(n)}`;
