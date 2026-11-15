import { HttpErrorResponse } from '@angular/common/http';
import { CODES_ERREUR, CODES_ERREUR_CHAMP, Probleme } from './models';

/** Clé i18n pour une erreur d'API : error.<code> ; repli sur error.UNKNOWN (ADR-008/010). */
export function cleErreur(err: unknown, codesConnus: readonly string[] = []): string {
  const p = problemeDe(err);
  if (p?.code && codesConnus.includes(p.code)) return `error.${p.code}`;
  if (err instanceof HttpErrorResponse && err.status === 0) return 'error.NETWORK';
  return 'error.UNKNOWN';
}

export function problemeDe(err: unknown): Probleme | null {
  if (err instanceof HttpErrorResponse && err.error && typeof err.error === 'object' && 'code' in err.error) {
    return err.error as Probleme;
  }
  return null;
}

/** Clé i18n (validation.<code>) de la première erreur de champ connue du catalogue ; null sinon (code inconnu toléré). */
export function cleErreurChamp(err: unknown): string | null {
  const code = problemeDe(err)?.errors?.map((e) => e.code).find((c) => (CODES_ERREUR_CHAMP as readonly string[]).includes(c));
  return code ? `validation.${code}` : null;
}

export const CODES_CONNUS: readonly string[] = CODES_ERREUR;
