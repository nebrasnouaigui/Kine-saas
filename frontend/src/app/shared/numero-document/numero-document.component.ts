import { Component, input } from '@angular/core';

/**
 * Numéro de facture, d'avoir ou de reçu affiché TEL QUEL (E-0001/2026, 0001/2026, R-0001/2026), jamais reformaté.
 * `<bdi dir="ltr">` : le numéro reste lisible de gauche à droite dans une phrase arabe (RTL, ADR-023).
 */
@Component({
  selector: 'app-numero-document',
  template: `<bdi dir="ltr" class="numero">{{ numero() }}</bdi>`,
  styles: `.numero { font-variant-numeric: tabular-nums; unicode-bidi: isolate; }`,
})
export class NumeroDocumentComponent {
  readonly numero = input.required<string>();
}
