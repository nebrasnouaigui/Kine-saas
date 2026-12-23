import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MAT_BOTTOM_SHEET_DATA, MatBottomSheetRef } from '@angular/material/bottom-sheet';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { IconeComponent } from '../../shared/ui/icone.component';
import { EntreeMenu } from './menu';

export interface DonneesFeuillePlus {
  /** Entrées de la zone « plus » que les permissions autorisent (même filtre que la barre haute). */
  entrees: EntreeMenu[];
  /** Comptages des pastilles (S7a) au moment de l'ouverture. */
  pastilles?: { aDeclarer: number };
  deconnecter: () => void;
  /** « Aide » : réaffiche les premiers pas (S-UI-4a). */
  aide: () => void;
}

/**
 * Contenu de la feuille « Plus » (mobile). Chargé à la demande par `import()` au premier toucher : hors du bundle initial.
 * Le dialogue (rôle, piège de focus, Échap, toucher du fond) est fourni par MatBottomSheet. Les `data-testid` sont ceux de la barre haute.
 */
@Component({
  selector: 'app-feuille-plus',
  imports: [RouterLink, TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ul class="liste" data-testid="feuille-plus">
      @for (e of data.entrees; track e.chemin) {
        <li>
          <a class="entree" [routerLink]="e.chemin" (click)="fermer()" [attr.data-testid]="e.testid"><app-icone [nom]="e.icone" /><span>{{ e.cle | translate }}</span>@if (nbPastille(e); as n) {<span class="pastille" [attr.data-testid]="e.testid + '-pastille'" [attr.aria-label]="'menu.declarationsPastille' | translate: { n: n }">{{ n }}</span>}</a>
        </li>
      }
      <li>
        <button type="button" class="entree" data-testid="menu-aide" (click)="aide()"><app-icone nom="aide" /><span>{{ 'menu.aide' | translate }}</span></button>
      </li>
      <li>
        <button type="button" class="entree" data-testid="deconnexion" (click)="deconnecter()"><app-icone nom="deconnexion" /><span>{{ 'auth.deconnexion' | translate }}</span></button>
      </li>
    </ul>
  `,
  styles: `
    .liste { list-style: none; margin: 0; padding: 0; }
    .entree {
      inline-size: 100%; min-block-size: var(--kine-cible); display: flex; align-items: center; gap: var(--kine-espace-3);
      font: inherit; font-weight: 600; color: var(--kine-texte); text-decoration: none; background: none; border: 0;
      border-block-end: 1px solid var(--kine-separateur); cursor: pointer; text-align: start;
    }
    .pastille { margin-inline-start: auto; display: inline-flex; align-items: center; justify-content: center; min-inline-size: 1.5rem; block-size: 1.5rem; padding-inline: 0.4rem; border-radius: var(--kine-rayon-pastille); background: var(--kine-attention-fond); color: var(--kine-attention-texte); border: 1px solid var(--kine-attention-bord); font-size: var(--kine-texte-petit); font-weight: 700; }
    li:last-child .entree { border-block-end: 0; }
  `,
})
export class FeuillePlusComponent {
  protected readonly data = inject<DonneesFeuillePlus>(MAT_BOTTOM_SHEET_DATA);

  protected nbPastille(e: EntreeMenu): number {
    return e.pastille === 'aDeclarer' ? (this.data.pastilles?.aDeclarer ?? 0) : 0;
  }
  private readonly ref = inject(MatBottomSheetRef<FeuillePlusComponent>);

  protected fermer(): void {
    this.ref.dismiss();
  }

  protected aide(): void {
    this.ref.dismiss();
    this.data.aide();
  }

  protected deconnecter(): void {
    this.ref.dismiss();
    this.data.deconnecter();
  }
}
