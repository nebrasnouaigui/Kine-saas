import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { MAT_BOTTOM_SHEET_DATA, MatBottomSheetRef } from '@angular/material/bottom-sheet';
import { MatButtonModule } from '@angular/material/button';
import { TranslatePipe } from '@ngx-translate/core';

export interface DonneesFeuilleAide {
  /** Terme du glossaire (`glossaire.<terme>.libelle` et `.aide`). */
  terme: string;
}

/**
 * Contenu de la feuille d'aide (<= 60 mots, testé sur `glossaire.*.aide`). Chargé à la demande par `import()` : hors du bundle initial.
 * Piège de focus, Échap et ARIA : fournis par MatBottomSheet ; bouton « Fermer » explicite pour le tactile.
 */
@Component({
  selector: 'app-feuille-aide',
  imports: [MatButtonModule, TranslatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="feuille" data-testid="feuille-aide">
      <h2 data-testid="feuille-aide-titre">{{ 'glossaire.' + data.terme + '.libelle' | translate }}</h2>
      <p data-testid="feuille-aide-texte">{{ 'glossaire.' + data.terme + '.aide' | translate }}</p>
      <button mat-flat-button type="button" class="fermer" (click)="fermer()" data-testid="feuille-aide-fermer">{{ 'ui.aide.fermer' | translate }}</button>
    </div>
  `,
  styles: `
    .feuille { display: flex; flex-direction: column; gap: var(--kine-espace-3); }
    h2 { margin: 0; font-size: var(--kine-titre-section); }
    p { margin: 0; }
    .fermer { inline-size: 100%; min-block-size: var(--kine-cible); }
  `,
})
export class FeuilleAideComponent {
  protected readonly data = inject<DonneesFeuilleAide>(MAT_BOTTOM_SHEET_DATA);
  private readonly ref = inject(MatBottomSheetRef<FeuilleAideComponent>);

  protected fermer(): void {
    this.ref.dismiss();
  }
}
