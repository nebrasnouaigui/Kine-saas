import { nomPatient } from '../../shared/nom-patient';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { ProblemeDoublon } from '../../core/api/patient.models';

export interface DoublonDialogData {
  probleme: ProblemeDoublon;
  /** Détermine le libellé du bouton de confirmation. */
  mode: 'creation' | 'modification';
}

export type DoublonDialogResultat = { action: 'ouvrir'; id: string } | { action: 'confirmer' };

/**
 * Avertissement de doublon (409 DOUBLON_PATIENT). Un message par champ de `champsEnDoublon` ; le front ne refait pas la règle
 * (c'est le serveur qui décide, y compris l'exception « ayant droit » de S2-9). Deux issues : ouvrir la fiche existante ou confirmer.
 */
@Component({
  selector: 'app-doublon-dialog',
  imports: [MatButtonModule, MatDialogModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="doublon-titre">{{ 'doublon.titre' | translate }}</h2>
    <mat-dialog-content>
      <ul class="messages" data-testid="doublon-messages">
        @for (c of champs(); track c) {
          <li [attr.data-testid]="'doublon-champ-' + c">{{ 'doublon.champ.' + c | translate }}</li>
        } @empty {
          <li data-testid="doublon-champ-generique">{{ 'doublon.generique' | translate }}</li>
        }
      </ul>
      @if (existants().length > 0) {
        <p>{{ 'doublon.existants' | translate }}</p>
        <ul class="existants">
          @for (p of existants(); track p.id) {
            <li data-testid="doublon-existant">
              <span>{{ nom(p) }} ({{ p.telephone }})</span>
              <button mat-stroked-button type="button" (click)="ouvrir(p.id)" [attr.data-testid]="'doublon-ouvrir-' + p.id">
                {{ 'doublon.ouvrir' | translate }}
              </button>
            </li>
          }
        </ul>
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="doublon-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" (click)="confirmer()" data-testid="doublon-confirmer">
        {{ (data.mode === 'creation' ? 'doublon.creerQuandMeme' : 'doublon.enregistrerQuandMeme') | translate }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .messages { padding-inline-start: 1.25rem; }
    .existants { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 0.5rem; }
    .existants li { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 0.5rem; }
  `,
})
export class DoublonDialogComponent {
  protected readonly data = inject<DoublonDialogData>(MAT_DIALOG_DATA);
  protected readonly nom = nomPatient;
  private readonly ref = inject<MatDialogRef<DoublonDialogComponent, DoublonDialogResultat>>(MatDialogRef);
  /** Champs connus seulement ; une valeur inconnue n'a pas de message dédié (repli sur le message générique). */
  protected readonly champs = computed(() => (this.data.probleme.champsEnDoublon ?? []).filter((c) => c === 'PIECE' || c === 'AFFILIATION'));
  protected readonly existants = computed(() => this.data.probleme.patientsExistants ?? []);

  protected ouvrir(id: string): void {
    this.ref.close({ action: 'ouvrir', id });
  }

  protected confirmer(): void {
    this.ref.close({ action: 'confirmer' });
  }
}
