import { BreakpointObserver } from '@angular/cdk/layout';
import { InjectionToken, Signal, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { map } from 'rxjs';

/** Sous 768 px : barre basse et feuille « Plus » (ADR-030 décision 3). À partir de 768 px : barre haute d'origine. */
export const REQUETE_MOBILE = '(max-width: 767.98px)';

/**
 * Vrai en mobile. Valeur initiale FAUSSE (bureau) : sans `matchMedia` (jsdom), l'application garde la barre haute d'origine.
 * Les tests mobiles fournissent ce jeton avec un signal.
 */
export const ECRAN_MOBILE = new InjectionToken<Signal<boolean>>('ECRAN_MOBILE', {
  providedIn: 'root',
  factory: () => toSignal(inject(BreakpointObserver).observe(REQUETE_MOBILE).pipe(map((r) => r.matches)), { initialValue: false }),
});
