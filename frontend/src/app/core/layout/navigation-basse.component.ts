import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { IconeComponent } from '../../shared/ui/icone.component';
import { EntreeMenu } from './menu';

/**
 * Barre basse mobile (sous 768 px) : les entrées principales permises, puis « Plus ». C'est LA navigation du DOM en mobile (jamais deux copies).
 * L'entrée active se voit par le trait d'accent, la graisse ET `aria-current="page"` : jamais la couleur seule.
 */
@Component({
  selector: 'app-navigation-basse',
  imports: [RouterLink, RouterLinkActive, TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav class="barre-basse no-print" data-testid="menu" [attr.aria-label]="'menu.principal' | translate">
      @for (e of entrees(); track e.chemin) {
        <a class="onglet" [routerLink]="e.chemin" routerLinkActive #rla="routerLinkActive" [attr.aria-current]="rla.isActive ? 'page' : null" [attr.data-testid]="e.testid">
          <app-icone [nom]="e.icone" grand /><span>{{ e.cle | translate }}</span>
        </a>
      }
      <button type="button" class="onglet" data-testid="menu-plus" aria-haspopup="dialog" [attr.aria-expanded]="ouvert()" [attr.aria-current]="plusCourant() ? 'page' : null" (click)="plus.emit()">
        <app-icone nom="plus" grand /><span>{{ 'menu.plus' | translate }}</span>
        @if (pastillePlus()) {
          <span class="point" data-testid="menu-plus-pastille" aria-hidden="true"></span>
        }
      </button>
    </nav>
  `,
  styles: `
    .barre-basse {
      position: fixed; inset-inline: 0; inset-block-end: 0; z-index: 10;
      display: grid; grid-auto-flow: column; grid-auto-columns: 1fr;
      min-block-size: 4rem; background: var(--kine-surface); border-block-start: 1px solid var(--kine-bord);
      padding-block-end: env(safe-area-inset-bottom);
    }
    .onglet {
      min-block-size: 4rem; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px;
      font: inherit; font-size: 0.8125rem; color: var(--kine-texte-secondaire); text-decoration: none; background: none; border: 0;
      border-block-start: 4px solid transparent; margin-block-start: -1px; cursor: pointer;
    }
    .onglet { position: relative; }
    .point { position: absolute; inset-block-start: 0.5rem; inset-inline-end: calc(50% - 1.25rem); inline-size: 0.6rem; block-size: 0.6rem; border-radius: 50%; background: var(--kine-attention-texte); }
    .onglet[aria-current='page'] { border-block-start-color: var(--kine-primaire); color: var(--kine-primaire); font-weight: 700; }
  `,
})
export class NavigationBasseComponent {
  readonly entrees = input.required<EntreeMenu[]>();
  /** Vrai quand la page affichée est une entrée de la feuille « Plus ». */
  readonly plusCourant = input(false);
  readonly ouvert = input(false);
  /** Un point sur « Plus » quand une entrée de la feuille a une alerte (S7a) : le point ne porte pas seul le sens, la feuille donne le nombre. */
  readonly pastillePlus = input(false);
  readonly plus = output<void>();
}
