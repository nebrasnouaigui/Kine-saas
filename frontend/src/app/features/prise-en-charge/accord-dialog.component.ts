import { Component, computed, inject, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { TranslatePipe } from '@ngx-translate/core';
import { DECISIONS_ACCORD, DecisionAccord, Pec } from '../../core/api/pec.models';
import { entier } from '../agenda/erreurs-agenda';

export interface AccordDialogData {
  pec: Pec;
}

export interface AccordDialogResultat {
  decision: DecisionAccord;
  nbAutorisees: number | null;
}

/**
 * Enregistrer ou corriger l'accord de la CNAM (S4-2) : accordée (avec le nombre de séances autorisées, 1 à 200, prérempli avec les
 * prescrites), refusée ou en attente. Le statut « réduit » est déduit par le serveur. Le dialogue ne fait aucun appel : il rend la
 * décision, l'écran appelant écrit et affiche les erreurs.
 */
@Component({
  selector: 'app-accord-dialog',
  imports: [MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule, TranslatePipe],
  template: `
    <h2 mat-dialog-title data-testid="accord-titre">{{ 'accord.titre' | translate }}</h2>
    <mat-dialog-content [formGroup]="form">
      <p>{{ 'accord.aide' | translate: { n: data.pec.nbPrescrites } }}</p>
      <fieldset class="decisions">
        <legend>{{ 'accord.decision.label' | translate }}</legend>
        @for (d of decisions; track d) {
          <label class="choix" [class.coche]="decision() === d">
            <input type="radio" name="decision" [value]="d" [checked]="decision() === d" (change)="choisir(d)" [attr.data-testid]="'accord-decision-' + d" />
            {{ 'accord.decision.' + d | translate }}
          </label>
        }
      </fieldset>
      @if (decision() === 'ACCORDEE') {
        <mat-form-field subscriptSizing="dynamic" appearance="outline">
          <mat-label>{{ 'accord.nbAutorisees' | translate }}</mat-label>
          <input matInput type="number" inputmode="numeric" min="1" max="200" formControlName="nbAutorisees" data-testid="accord-nb" />
          <mat-hint>{{ 'accord.nbAutoriseesAide' | translate }}</mat-hint>
        </mat-form-field>
        @if (soumis() && form.controls.nbAutorisees.invalid) {
          <p class="erreur" role="alert" data-testid="accord-nb-erreur">{{ (form.controls.nbAutorisees.errors?.['required'] ? 'validation.REQUIRED' : 'validation.OUT_OF_RANGE') | translate }}</p>
        }
      }
    </mat-dialog-content>
    <mat-dialog-actions>
      <button mat-button type="button" mat-dialog-close data-testid="accord-annuler">{{ 'common.annuler' | translate }}</button>
      <button mat-flat-button type="button" (click)="valider()" data-testid="accord-valider">{{ 'accord.valider' | translate }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .decisions { display: flex; flex-wrap: wrap; gap: 0.5rem; border: 0; padding: 0; margin: 0 0 1rem; }
    .decisions legend { margin-block-end: 0.5rem; font-weight: 600; }
    .choix { display: inline-flex; align-items: center; gap: 0.4rem; min-block-size: 2.75rem; padding-inline: 0.9rem; border: 1px solid var(--mat-sys-outline); border-radius: 1.5rem; cursor: pointer; }
    .choix.coche { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); font-weight: 600; }
    .erreur { color: var(--mat-sys-error); }
  `,
})
export class AccordDialogComponent {
  protected readonly data = inject<AccordDialogData>(MAT_DIALOG_DATA);
  private readonly ref = inject<MatDialogRef<AccordDialogComponent, AccordDialogResultat>>(MatDialogRef);
  protected readonly decisions = DECISIONS_ACCORD;

  /** Décision courante : un accord déjà enregistré est repris, sinon « accordée » (cas le plus courant). */
  protected readonly decision = signal<DecisionAccord>(this.data.pec.statutAccord === 'REFUSEE' ? 'REFUSEE' : 'ACCORDEE');
  protected readonly soumis = signal(false);
  protected readonly form = new FormGroup({
    nbAutorisees: new FormControl<number | null>(this.data.pec.nbAutorisees > 0 ? this.data.pec.nbAutorisees : this.data.pec.nbPrescrites || null, [
      Validators.required, Validators.min(1), Validators.max(200), entier,
    ]),
  });
  protected readonly valide = computed(() => this.decision() !== 'ACCORDEE' || this.form.controls.nbAutorisees.valid);

  protected choisir(d: DecisionAccord): void {
    this.decision.set(d);
  }

  protected valider(): void {
    this.soumis.set(true);
    this.form.markAllAsTouched();
    if (this.decision() === 'ACCORDEE' && this.form.controls.nbAutorisees.invalid) return;
    this.ref.close({ decision: this.decision(), nbAutorisees: this.decision() === 'ACCORDEE' ? this.form.controls.nbAutorisees.value : null });
  }
}
