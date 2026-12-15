import { ChangeDetectionStrategy, Component, booleanAttribute, computed, input } from '@angular/core';
import { Forme, ICONES, NomIcone } from './icones';

type FormeNormalisee =
  | { k: 'p'; d: string }
  | { k: 'c'; cx: number; cy: number; r: number; plein: boolean }
  | { k: 'r'; x: number; y: number; l: number; h: number; rx: number };

const normaliser = (f: Forme): FormeNormalisee =>
  'p' in f ? { k: 'p', d: f.p } : 'c' in f ? { k: 'c', cx: f.c[0], cy: f.c[1], r: f.c[2], plein: f.c[3] === true } : { k: 'r', x: f.r[0], y: f.r[1], l: f.r[2], h: f.r[3], rx: f.r[4] };

/**
 * Icône SVG en ligne, décorative (aria-hidden) : le mot qui l'accompagne porte le sens. `reflechir` inverse l'icône directionnelle sous dir="rtl".
 * Aucune police d'icônes, aucun mat-icon (ADR-030).
 */
@Component({
  selector: 'app-icone',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg viewBox="0 0 24 24" aria-hidden="true" focusable="false" [class.grand]="grand()" [class.reflechir]="reflechir()">
      @for (f of formes(); track $index) {
        @if (f.k === 'p') {
          <path [attr.d]="f.d" />
        } @else if (f.k === 'c') {
          <circle [attr.cx]="f.cx" [attr.cy]="f.cy" [attr.r]="f.r" [attr.fill]="f.plein ? 'currentColor' : null" />
        } @else {
          <rect [attr.x]="f.x" [attr.y]="f.y" [attr.width]="f.l" [attr.height]="f.h" [attr.rx]="f.rx" />
        }
      }
    </svg>
  `,
  styles: `
    :host { display: inline-flex; flex: none; }
    svg { inline-size: 1.25rem; block-size: 1.25rem; fill: none; stroke: currentColor; stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    svg.grand { inline-size: 1.5rem; block-size: 1.5rem; }
    svg.reflechir:dir(rtl) { transform: scaleX(-1); }
  `,
})
export class IconeComponent {
  readonly nom = input.required<NomIcone>();
  /** Icône directionnelle (flèche, chevron) : inversée en lecture de droite à gauche. */
  readonly reflechir = input(false, { transform: booleanAttribute });
  readonly grand = input(false, { transform: booleanAttribute });

  protected readonly formes = computed<FormeNormalisee[]>(() => {
    const formes = (ICONES as Record<string, readonly Forme[]>)[this.nom()];
    if (!formes) throw new Error(`Icône inconnue : « ${this.nom()} » (registre shared/ui/icones.ts)`);
    return formes.map(normaliser);
  });
}
