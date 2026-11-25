import { ChangeDetectionStrategy, Component, booleanAttribute, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ActionUi } from './action-ui';
import { IconeComponent } from './icone.component';
import { ProchaineActionComponent } from './prochaine-action.component';

/**
 * État vide (U1b.1) : un titre, une ou deux phrases et UNE action (ou « À faire par le kiné : ... » selon le droit), via `ProchaineAction`.
 * Variante `positif` (« Aucun impayé ») : ton rassurant, aucun bouton.
 */
@Component({
  selector: 'app-etat-vide',
  imports: [TranslatePipe, IconeComponent, ProchaineActionComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="etat-vide" data-testid="etat-vide" [attr.data-variante]="positif() ? 'positif' : 'neutre'">
      @if (positif()) {
        <span class="forme positif"><app-icone nom="coche" grand /></span>
      } @else {
        <svg class="forme" viewBox="0 0 96 96" aria-hidden="true" focusable="false">
          <circle cx="48" cy="48" r="40" />
          <rect x="30" y="34" width="36" height="28" rx="6" />
          <path d="M30 46h36" />
        </svg>
      }
      <h2 data-testid="etat-vide-titre">{{ titreCle() | translate }}</h2>
      <p data-testid="etat-vide-texte">{{ texteCle() | translate }}</p>
      @if (!positif() && action()) {
        <div class="action"><app-prochaine-action [principale]="action()" /></div>
      }
    </section>
  `,
  styles: `
    :host { display: block; }
    .etat-vide { display: flex; flex-direction: column; align-items: center; text-align: center; gap: var(--kine-espace-3); padding: var(--kine-espace-5) var(--kine-espace-3); }
    .forme { inline-size: 6rem; block-size: 6rem; fill: none; stroke: var(--kine-neutre-bord); stroke-width: 2; stroke-linecap: round; stroke-linejoin: round; }
    .forme.positif { display: inline-flex; align-items: center; justify-content: center; border-radius: 50%; background: var(--kine-succes-fond); color: var(--kine-succes-texte); border: 2px solid var(--kine-succes-bord); }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    p { margin: 0; color: var(--kine-texte-secondaire); }
    .action { inline-size: min(100%, 20rem); }
  `,
})
export class EtatVideComponent {
  readonly titreCle = input.required<string>();
  readonly texteCle = input.required<string>();
  readonly action = input<ActionUi | null>(null);
  readonly positif = input(false, { transform: booleanAttribute });
}
