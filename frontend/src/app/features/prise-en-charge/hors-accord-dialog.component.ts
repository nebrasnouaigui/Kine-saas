import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';

export interface HorsAccordDialogData {
  /** Nombre de séances qui deviendraient hors accord (1 pour un rendez-vous, davantage pour une série) ; absent = non communiqué. */
  nbHorsAccord?: number;
}

/**
 * Confirmation explicite « hors accord » (S4-6), ouverte sur un 409 HORS_ACCORD_CONFIRMATION_REQUISE : changement de statut, rattachement
 * d'un rendez-vous ou d'une série. Rien n'a été écrit tant que l'utilisateur n'a pas confirmé. Résultat : `true` = rejouer la requête avec
 * confirmerHorsAccord ; fermeture sans valeur ou `false` = annulation, AUCUNE écriture.
 */
@Component({
  selector: 'app-hors-accord-dialog',
  imports: [MatButtonModule, MatDialogModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="hors-accord-titre">{{ 'horsAccord.titre' | translate }}</h2>
    <mat-dialog-content>
      <p data-testid="hors-accord-message">
        @if (data.nbHorsAccord) {
          {{ 'horsAccord.message' | translate: { n: data.nbHorsAccord } }}
        } @else {
          {{ 'horsAccord.messageSansNombre' | translate }}
        }
      </p>
      <p>{{ 'horsAccord.consequence' | translate }}</p>
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" [mat-dialog-close]="false" data-testid="hors-accord-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [mat-dialog-close]="true" data-testid="hors-accord-confirmer">{{ 'horsAccord.confirmer' | translate }}</button>
    </mat-dialog-actions>
  `,
})
export class HorsAccordDialogComponent {
  protected readonly data = inject<HorsAccordDialogData>(MAT_DIALOG_DATA, { optional: true }) ?? {};
}
