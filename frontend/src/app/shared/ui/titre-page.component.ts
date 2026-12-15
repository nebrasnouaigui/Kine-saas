import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';

/**
 * Titre de page (U1b.1) : le seul `h1` de l'écran, un sous-titre facultatif (donnée brute : nom du patient, date) et une zone d'actions
 * (`<button actions>` projeté). Mise en page seulement : rien de métier.
 */
@Component({
  selector: 'app-titre-page',
  imports: [TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="titre">
      <div class="textes">
        <h1 data-testid="titre-page">{{ titreCle() | translate }}</h1>
        @if (sousTitre()) {
          <p class="sous-titre" data-testid="titre-page-sous-titre">{{ sousTitre() }}</p>
        }
      </div>
      <div class="actions" data-testid="titre-page-actions"><ng-content select="[actions]" /></div>
    </header>
  `,
  styles: `
    :host { display: block; }
    .titre { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: var(--kine-espace-2) var(--kine-espace-3); }
    .textes { min-inline-size: 0; }
    h1 { margin: 0; font-size: var(--kine-titre-page); line-height: 1.2; }
    .sous-titre { margin: var(--kine-espace-1) 0 0; color: var(--kine-texte-secondaire); font-size: var(--kine-texte-petit); }
    .actions { display: flex; flex-wrap: wrap; gap: var(--kine-espace-2); }
    .actions:not(:has(*)) { display: none; }
  `,
})
export class TitrePageComponent {
  readonly titreCle = input.required<string>();
  readonly sousTitre = input<string | null>(null);
}
