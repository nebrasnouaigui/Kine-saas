import { DOCUMENT } from '@angular/common';
import { Injectable, inject, signal } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { ARABE_ACTIF } from './langue.config';

export type Langue = 'fr' | 'ar';
export const LANGUES: readonly Langue[] = ['fr', 'ar'];
export const CLE_LANGUE = 'kine.langue'; // préférence d'affichage uniquement (ADR-010)

@Injectable({ providedIn: 'root' })
export class I18nService {
  private readonly translate = inject(TranslateService);
  private readonly doc = inject(DOCUMENT);
  readonly arabeActif = inject(ARABE_ACTIF);
  private readonly _langue = signal<Langue>('fr');
  readonly langue = this._langue.asReadonly();

  init(): void {
    const memo = this.lireMemo();
    // Arabe mémorisé mais non exposé (drapeau off) : repli sur FR.
    this.utiliser(memo === 'ar' && !this.arabeActif ? 'fr' : (memo ?? 'fr'));
  }

  utiliser(langue: Langue): void {
    this._langue.set(langue);
    this.translate.use(langue);
    const html = this.doc.documentElement;
    html.setAttribute('lang', langue);
    html.setAttribute('dir', langue === 'ar' ? 'rtl' : 'ltr');
    try {
      localStorage.setItem(CLE_LANGUE, langue);
    } catch {
      /* stockage indisponible : sans conséquence */
    }
  }

  private lireMemo(): Langue | null {
    try {
      const v = localStorage.getItem(CLE_LANGUE);
      return v === 'fr' || v === 'ar' ? v : null;
    } catch {
      return null;
    }
  }
}
