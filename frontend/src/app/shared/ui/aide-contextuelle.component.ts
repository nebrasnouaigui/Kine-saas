import { ChangeDetectionStrategy, Component, inject, input } from '@angular/core';
import { MatBottomSheet } from '@angular/material/bottom-sheet';
import { MatButtonModule } from '@angular/material/button';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { IconeComponent } from './icone.component';

let compteur = 0;

/**
 * Aide contextuelle (U1b.1) : bouton-icône (zone tactile >= 48 px) à côté d'un terme du glossaire ; ouvre une feuille de <= 60 mots.
 * La feuille est chargée à la demande (`import()`), comme la feuille « Plus » : hors du bundle initial.
 */
@Component({
  selector: 'app-aide-contextuelle',
  imports: [MatButtonModule, TranslatePipe, IconeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <button mat-icon-button type="button" class="aide" (click)="ouvrir()" aria-haspopup="dialog"
      [attr.data-testid]="'aide-' + terme()" [attr.aria-describedby]="idIndice"
      [attr.aria-label]="'ui.aide.ouvrir' | translate: { terme: ('glossaire.' + terme() + '.libelle' | translate) }">
      <app-icone nom="aide" />
    </button>
    <span class="indice" [id]="idIndice">{{ 'ui.aide.indice' | translate }}</span>
  `,
  styles: `
    :host { display: inline-flex; }
    .indice { position: absolute; inline-size: 1px; block-size: 1px; overflow: hidden; clip-path: inset(50%); white-space: nowrap; }
  `,
})
export class AideContextuelleComponent {
  private readonly feuille = inject(MatBottomSheet);
  private readonly translate = inject(TranslateService);

  /** Terme du glossaire : `glossaire.<terme>.libelle` et `glossaire.<terme>.aide`. */
  readonly terme = input.required<string>();
  protected readonly idIndice = `aide-indice-${++compteur}`;

  protected ouvrir(): void {
    const terme = this.terme();
    void import('./feuille-aide.component').then(({ FeuilleAideComponent }) => {
      this.feuille.open(FeuilleAideComponent, { data: { terme }, ariaLabel: this.translate.instant(`glossaire.${terme}.libelle`) });
    });
  }
}
