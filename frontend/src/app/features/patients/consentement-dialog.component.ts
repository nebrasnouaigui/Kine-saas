import { Component, inject, signal } from '@angular/core';
import { FormControl, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { TranslatePipe } from '@ngx-translate/core';
import { cleErreur, problemeDe } from '../../core/api/erreur.util';
import { Consentement, VERSION_TEXTE_CONSENTEMENT } from '../../core/api/patient.models';
import { CODES_ERREUR_PATIENT, PatientsService } from './patients.service';

export interface ConsentementDialogData {
  patientId: string;
  mode: 'donner' | 'retirer';
}

/** Résultat : le consentement créé (mode donner), `true` (mode retirer) ou 'DEJA_ACTIF' (409 : la fiche est à recharger) ; fermeture sans valeur = annulation. */
export type ConsentementDialogResultat = Consentement | true | 'DEJA_ACTIF';

/**
 * Donner ou retirer le consentement. Le texte affiché est un BROUILLON (H8, QO-41) et il est présenté comme tel :
 * la version stockée est `2026-11-BROUILLON`. La case à cocher évite un enregistrement accidentel (geste du patient, pas du clavier).
 */
@Component({
  selector: 'app-consentement-dialog',
  imports: [MatButtonModule, MatCheckboxModule, MatDialogModule, ReactiveFormsModule, TranslatePipe],
  template: `
    @if (data.mode === 'donner') {
      <h2 mat-dialog-title data-testid="consentement-titre">{{ 'consentement.donner.titre' | translate }}</h2>
      <mat-dialog-content>
        <p class="brouillon" data-testid="consentement-brouillon">{{ 'consentement.brouillon' | translate }}</p>
        <p class="texte" data-testid="consentement-texte">{{ 'consentement.texte' | translate }}</p>
        <p class="version">{{ 'consentement.version' | translate: { version: version } }}</p>
        <mat-checkbox [formControl]="accord" data-testid="consentement-accord">{{ 'consentement.accord' | translate }}</mat-checkbox>
        @if (accord.touched && accord.invalid) {
          <p class="erreur" data-testid="consentement-accord-erreur">{{ 'validation.REQUIRED' | translate }}</p>
        }
      </mat-dialog-content>
    } @else {
      <h2 mat-dialog-title data-testid="consentement-titre">{{ 'consentement.retirer.titre' | translate }}</h2>
      <mat-dialog-content>
        <p>{{ 'consentement.retirer.message' | translate }}</p>
      </mat-dialog-content>
    }
    @if (erreur(); as cle) {
      <p class="erreur" role="alert" data-testid="consentement-erreur">{{ cle | translate }}</p>
    }
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="consentement-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" [disabled]="enCours()" (click)="valider()" data-testid="consentement-valider">
        {{ (data.mode === 'donner' ? 'consentement.donner.bouton' : 'consentement.retirer.bouton') | translate }}
      </button>
    </mat-dialog-actions>
  `,
  styles: `
    .brouillon { font-weight: 700; padding: 0.5rem; border-inline-start: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-tertiary-container); }
    .texte { white-space: pre-line; }
    .version { font-size: 0.85rem; opacity: 0.8; }
    .erreur { color: var(--mat-sys-error); margin-inline: 1.5rem; }
  `,
})
export class ConsentementDialogComponent {
  protected readonly data = inject<ConsentementDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<ConsentementDialogComponent, ConsentementDialogResultat>>(MatDialogRef);
  private readonly service = inject(PatientsService);
  protected readonly version = VERSION_TEXTE_CONSENTEMENT;
  protected readonly accord = new FormControl(false, { nonNullable: true, validators: Validators.requiredTrue });
  protected readonly enCours = signal(false);
  protected readonly erreur = signal<string | null>(null);

  protected valider(): void {
    if (this.enCours()) return;
    if (this.data.mode === 'donner' && this.accord.invalid) {
      this.accord.markAsTouched();
      return;
    }
    this.enCours.set(true);
    this.erreur.set(null);
    const surErreur = (e: unknown) => {
      if (problemeDe(e)?.code === 'CONSENTEMENT_DEJA_ACTIF') {
        this.ref.close('DEJA_ACTIF');
        return;
      }
      this.enCours.set(false);
      this.erreur.set(cleErreur(e, CODES_ERREUR_PATIENT));
    };
    if (this.data.mode === 'donner') {
      this.service.donnerConsentement(this.data.patientId, this.version).subscribe({ next: (c) => this.ref.close(c), error: surErreur });
    } else {
      this.service.retirerConsentement(this.data.patientId).subscribe({ next: () => this.ref.close(true), error: surErreur });
    }
  }
}
