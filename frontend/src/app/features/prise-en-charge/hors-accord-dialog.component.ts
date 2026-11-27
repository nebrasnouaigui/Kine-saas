import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { ComptagePipe } from '../../core/i18n/comptage.pipe';
import { AuthService } from '../../core/auth/auth.service';
import { ErreurMetierComponent } from '../../shared/ui/erreur-metier.component';

export interface HorsAccordDialogData {
  /** Nombre de séances qui deviendraient hors accord (1 pour un rendez-vous, davantage pour une série) ; absent = non communiqué. */
  nbHorsAccord?: number;
}

/**
 * Confirmation explicite « hors accord » (S4-6), ouverte sur un 409 HORS_ACCORD_CONFIRMATION_REQUISE : changement de statut, rattachement
 * d'un rendez-vous ou d'une série. Rien n'a été écrit tant que l'utilisateur n'a pas confirmé. Résultat : `true` = rejouer la requête avec
 * confirmerHorsAccord ; fermeture sans valeur ou `false` = annulation, AUCUNE écriture. Sans le droit de confirmer (secrétaire, U3a.3), le dialogue
 * explique que seul le kiné peut valider et ne propose pas « Confirmer ».
 */
@Component({
  selector: 'app-hors-accord-dialog',
  imports: [ComptagePipe, ErreurMetierComponent, MatButtonModule, MatDialogModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="hors-accord-titre">{{ 'horsAccord.titre' | translate }}</h2>
    <mat-dialog-content>
      <p data-testid="hors-accord-message">
        @if (data.nbHorsAccord) {
          {{ ('horsAccord.message' | comptage: data.nbHorsAccord) | translate: { n: data.nbHorsAccord } }}
        } @else {
          {{ 'horsAccord.messageSansNombre' | translate }}
        }
      </p>
      <p>{{ 'horsAccord.consequence' | translate }}</p>
      @if (!peutConfirmer) {
        <!-- U3a.3 : seul le kiné peut valider au-delà de l'accord (D-31) ; la secrétaire lit qui doit le faire, sans bouton qui mènerait à un 403. -->
        <app-erreur-metier [erreur]="{ code: 'HORS_ACCORD_CONFIRMATION_REQUISE' }" testid="hors-accord-deblocage" [focus]="false" />
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" [mat-dialog-close]="false" data-testid="hors-accord-annuler">{{ (peutConfirmer ? 'common.annuler' : 'common.fermer') | translate }}</button>
      @if (peutConfirmer) {
        <button mat-flat-button type="button" [mat-dialog-close]="true" data-testid="hors-accord-confirmer">{{ 'horsAccord.confirmer' | translate }}</button>
      }
    </mat-dialog-actions>
  `,
})
export class HorsAccordDialogComponent {
  protected readonly data = inject<HorsAccordDialogData>(MAT_DIALOG_DATA, { optional: true }) ?? {};
  /** Confirmer exige `PRISE_EN_CHARGE_ECRIRE` (kiné). Le serveur reste l'autorité (403 pour la secrétaire). */
  protected readonly peutConfirmer = inject(AuthService).a('PRISE_EN_CHARGE_ECRIRE');
}
