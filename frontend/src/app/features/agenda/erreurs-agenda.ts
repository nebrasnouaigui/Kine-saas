import { AbstractControl, FormGroup, ValidationErrors, ValidatorFn } from '@angular/forms';
import { problemeDe } from '../../core/api/erreur.util';
import { CODES_ERREUR_CHAMP } from '../../core/api/models';
import { ErreurMetier } from '../../core/erreurs/erreur-metier';

/** Erreur d'une action de l'agenda, avec la séance qui en est la cause : le message s'affiche DANS sa carte (U2.7, D-C11). `rdvId` nul = pas de carte (message de page). */
export interface ErreurAgenda {
  erreur: ErreurMetier;
  rdvId: string | null;
}

/** Validateur : entier seulement (les bornes sont portées par Validators.min / max). */
export const entier: ValidatorFn = (c: AbstractControl): ValidationErrors | null =>
  c.value === null || c.value === '' || Number.isInteger(c.value) ? null : { entier: true };

/** Clé i18n du message d'un champ invalide (erreur du serveur prioritaire) ; null si valide. */
export function cleChamp(c: AbstractControl): string | null {
  const e = c.errors;
  if (!e) return null;
  const serveur = e['serveur'] as string | undefined;
  if (serveur) return (CODES_ERREUR_CHAMP as readonly string[]).includes(serveur) ? `validation.${serveur}` : 'validation.INVALID';
  if (e['required']) return 'validation.REQUIRED';
  if (e['plafond']) return 'validation.TARIF_PLAFOND';
  if (e['format']) return 'validation.INVALID_FORMAT';
  return 'validation.OUT_OF_RANGE';
}

/**
 * Reporte les erreurs par champ d'un 400 VALIDATION_ERROR sur les contrôles du formulaire (un message par champ).
 * `correspondance` traduit un nom de champ du contrat vers un contrôle (ex. debut -> heure). Renvoie vrai si au moins un champ a été reporté.
 */
export function appliquerErreursServeur(err: unknown, form: FormGroup, correspondance: Record<string, string> = {}): boolean {
  let applique = false;
  for (const e of problemeDe(err)?.errors ?? []) {
    const ctrl = form.get(correspondance[e.field] ?? e.field);
    if (!ctrl) continue;
    ctrl.setErrors({ serveur: e.code });
    ctrl.markAsTouched();
    applique = true;
  }
  return applique;
}
