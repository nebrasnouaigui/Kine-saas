import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Validateur d'un champ texte numérique (montant en DT, taux en %) : vide accepté seulement si `obligatoire` est faux ;
 * sinon `parser` doit réussir (erreur `format`) et `valide` accepter la valeur convertie (erreur `plage`).
 */
export const nombreSaisi = (parser: (t: string) => number | null, valide: (n: number) => boolean, obligatoire: boolean | (() => boolean)): ValidatorFn =>
  (c: AbstractControl): ValidationErrors | null => {
    const t = String(c.value ?? '').trim();
    if (!t) return (typeof obligatoire === 'function' ? obligatoire() : obligatoire) ? { required: true } : null;
    const n = parser(t);
    if (n === null) return { format: true };
    return valide(n) ? null : { plage: true };
  };

/** Tarif en DT saisi (millimes entiers entre 1 et le plafond) : erreurs `required`, `format`, `plage` (< 1 millime) ou `plafond` (au-delà de 100 000 DT). */
export const tarifSaisi = (parser: (t: string) => number | null, max: number, obligatoire: boolean | (() => boolean)): ValidatorFn => {
  const base = nombreSaisi(parser, (m) => m >= 1, obligatoire);
  return (c: AbstractControl): ValidationErrors | null => {
    const e = base(c);
    if (e) return e;
    const n = parser(String(c.value ?? '').trim());
    return n !== null && n > max ? { plafond: true } : null;
  };
};
